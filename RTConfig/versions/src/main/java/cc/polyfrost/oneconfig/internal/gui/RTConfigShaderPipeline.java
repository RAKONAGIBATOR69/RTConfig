package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

/**
 * 3-Layer GPU Glass & Bloom Pipeline for RTConfig (LWJGL 2 + GLSL 1.20 + Minecraft Framebuffers):
 * - Separable dual-pass Gaussian FBO blur for authentic frosted-glass container backdrops
 * - Analytical SDF rounded-rectangle frosted glass compositor (pixel-aligned across all GUI scales)
 * - Analytical SDF additive radial glow / bloom pass for hovered glass buttons, active cards & crowns
 * - Automatically bypasses safely when OptiFine shaders are active, FBOs are unsupported, or Low-Spec mode is on
 */
public final class RTConfigShaderPipeline {

    private static final String COMMON_VERT =
            "#version 120\n"
            + "varying vec2 vLocalPos;\n"
            + "void main() {\n"
            + "    vLocalPos = gl_MultiTexCoord0.xy;\n"
            + "    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;\n"
            + "}\n";

    private static final String BLUR_FRAG =
            "#version 120\n"
            + "varying vec2 vLocalPos;\n"
            + "uniform sampler2D uTex;\n"
            + "uniform vec2 uTexelDir;\n"
            + "uniform vec2 uUvMax;\n"
            + "void main() {\n"
            + "    vec2 uv = vLocalPos;\n"
            + "    vec2 step1 = uTexelDir * 1.384615;\n"
            + "    vec2 step2 = uTexelDir * 3.230769;\n"
            + "    vec4 sum = texture2D(uTex, clamp(uv, vec2(0.001), uUvMax - 0.001)) * 0.227027;\n"
            + "    sum += texture2D(uTex, clamp(uv + step1, vec2(0.001), uUvMax - 0.001)) * 0.316216;\n"
            + "    sum += texture2D(uTex, clamp(uv - step1, vec2(0.001), uUvMax - 0.001)) * 0.316216;\n"
            + "    sum += texture2D(uTex, clamp(uv + step2, vec2(0.001), uUvMax - 0.001)) * 0.070270;\n"
            + "    sum += texture2D(uTex, clamp(uv - step2, vec2(0.001), uUvMax - 0.001)) * 0.070270;\n"
            + "    gl_FragColor = vec4(sum.rgb, 1.0);\n"
            + "}\n";

    private static final String FROST_FRAG =
            "#version 120\n"
            + "varying vec2 vLocalPos;\n"
            + "uniform sampler2D uBlurTex;\n"
            + "uniform vec2 uScreenSize;\n"
            + "uniform vec2 uUvMax;\n"
            + "uniform vec2 uHalfSize;\n"
            + "uniform float uRadius;\n"
            + "uniform vec4 uTintColor;\n"
            + "uniform float uFrostAlpha;\n"
            + "float sdRoundBox(vec2 p, vec2 b, float r) {\n"
            + "    vec2 q = abs(p) - (b - vec2(r));\n"
            + "    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n"
            + "}\n"
            + "void main() {\n"
            + "    float r = clamp(uRadius, 0.0, min(uHalfSize.x, uHalfSize.y));\n"
            + "    float d = sdRoundBox(vLocalPos, uHalfSize, r);\n"
            + "    float mask = clamp(0.8 - d, 0.0, 1.0);\n"
            + "    if (mask <= 0.002) discard;\n"
            + "    vec2 screenUv = (gl_FragCoord.xy / max(uScreenSize, vec2(1.0))) * uUvMax;\n"
            + "    vec3 blurCol = texture2D(uBlurTex, clamp(screenUv, vec2(0.001), uUvMax - 0.001)).rgb;\n"
            + "    float frostGrain = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) * 0.025;\n"
            + "    vec3 tinted = mix(blurCol + frostGrain, uTintColor.rgb, clamp(uTintColor.a, 0.0, 0.85));\n"
            + "    float innerSheen = smoothstep(-8.0, 0.0, d) * 0.08;\n"
            + "    gl_FragColor = vec4(tinted + innerSheen, mask * uFrostAlpha);\n"
            + "}\n";

    private static final String BLOOM_FRAG =
            "#version 120\n"
            + "varying vec2 vLocalPos;\n"
            + "uniform vec2 uHalfSize;\n"
            + "uniform float uRadius;\n"
            + "uniform vec4 uGlowColor;\n"
            + "uniform vec4 uCoreColor;\n"
            + "uniform vec4 uColorC;\n"
            + "uniform float uColorCount;\n"
            + "uniform float uIntensity;\n"
            + "uniform float uSpread;\n"
            + "float sdRoundBox(vec2 p, vec2 b, float r) {\n"
            + "    vec2 q = abs(p) - (b - vec2(r));\n"
            + "    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n"
            + "}\n"
            + "void main() {\n"
            + "    vec2 p = vLocalPos;\n"
            + "    float r = clamp(uRadius, 0.0, min(uHalfSize.x, uHalfSize.y));\n"
            + "    float d = sdRoundBox(p, uHalfSize, r);\n"
            + "    float sp = max(1.5, uSpread);\n"
            + "    if (d >= sp) discard;\n"
            + "    float outDist = max(0.0, d);\n"
            + "    float edgeFade = 1.0 - smoothstep(sp * 0.45, sp * 0.96, outDist);\n"
            + "    float tightHalo = exp(-(outDist * outDist) / max(1.0, sp * 0.62)) * 0.56;\n"
            + "    float edgeBand = exp(-(d * d) / 1.45) * 0.68;\n"
            + "    float outMask = smoothstep(-0.75, 0.40, d);\n"
            + "    float total = (tightHalo + edgeBand) * outMask * edgeFade * uIntensity;\n"
            + "    float coreMix = clamp(edgeBand * 1.1 + tightHalo * 0.4, 0.0, 1.0);\n"
            + "    vec3 col;\n"
            + "    if (uColorCount > 2.5) {\n"
            + "        float t = clamp(0.5 + (p.x / max(1.0, uHalfSize.x) * 0.36 + p.y / max(1.0, uHalfSize.y) * 0.18), 0.0, 1.0);\n"
            + "        vec3 multiCol = t < 0.5 ? mix(uGlowColor.rgb, uCoreColor.rgb, t * 2.0) : mix(uCoreColor.rgb, uColorC.rgb, (t - 0.5) * 2.0);\n"
            + "        col = mix(multiCol, vec3(1.0), coreMix * 0.30);\n"
            + "    } else if (uColorCount > 1.5) {\n"
            + "        float t = clamp(0.5 + (p.x / max(1.0, uHalfSize.x) * 0.42), 0.0, 1.0);\n"
            + "        vec3 duoCol = mix(uGlowColor.rgb, uCoreColor.rgb, t);\n"
            + "        col = mix(duoCol, vec3(1.0), coreMix * 0.30);\n"
            + "    } else {\n"
            + "        col = mix(uGlowColor.rgb, uCoreColor.rgb, coreMix);\n"
            + "    }\n"
            + "    gl_FragColor = vec4(col, clamp(total, 0.0, 0.85));\n"
            + "}\n";

    private static final String ENCHANT_FRAG =
            "#version 120\n"
            + "varying vec2 vLocalPos;\n"
            + "uniform vec2 uHalfSize;\n"
            + "uniform float uRadius;\n"
            + "uniform vec4 uColorA;\n"
            + "uniform vec4 uColorB;\n"
            + "uniform vec4 uColorC;\n"
            + "uniform vec4 uCoreColor;\n"
            + "uniform float uColorCount;\n"
            + "uniform float uPhase;\n"
            + "uniform float uPulse;\n"
            + "uniform float uIntensity;\n"
            + "float sdRoundBox(vec2 p, vec2 b, float r) {\n"
            + "    vec2 q = abs(p) - (b - vec2(r));\n"
            + "    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n"
            + "}\n"
            + "float glintRibbon(vec2 uv, float phase) {\n"
            + "    float tau = 6.2831853;\n"
            + "    float warp = sin(uv.y * 2.2 - phase * tau) * 0.42 + sin(uv.x * 1.6 + phase * tau) * 0.28;\n"
            + "    float base = 0.5 + 0.5 * sin(uv.x * 3.1 + warp * 1.35 - phase * tau * 2.0);\n"
            + "    float ridge = 0.5 + 0.5 * sin((uv.x * 5.4 - uv.y * 2.3) + warp * 0.95 - phase * tau * 2.0 + 1.4);\n"
            + "    return pow(base, 2.35) * 0.72 + pow(ridge, 4.2) * 0.58;\n"
            + "}\n"
            + "void main() {\n"
            + "    vec2 p = vLocalPos;\n"
            + "    float r = clamp(uRadius, 0.0, min(uHalfSize.x, uHalfSize.y));\n"
            + "    float d = sdRoundBox(p, uHalfSize, r);\n"
            + "    float mask = clamp(0.75 - d, 0.0, 1.0);\n"
            + "    if (mask <= 0.002) discard;\n"
            + "    float tau = 6.2831853;\n"
            + "    vec2 uv = p / 34.0;\n"
            + "    vec2 rotA = vec2(uv.x * 0.8988 + uv.y * 0.4384, -uv.x * 0.4384 + uv.y * 0.8988);\n"
            + "    vec2 rotB = vec2(uv.x * 0.6157 - uv.y * 0.7880,  uv.x * 0.7880 + uv.y * 0.6157);\n"
            + "    float layerA = glintRibbon(rotA * 1.15, uPhase);\n"
            + "    float layerB = glintRibbon(rotB * 1.35 + vec2(1.7, -0.9), 1.0 - uPhase * 0.75);\n"
            + "    float crossSpark = smoothstep(0.32, 1.15, layerA * layerB * 1.85);\n"
            + "    float shimmer = clamp(layerA * 0.68 + layerB * 0.64 + crossSpark * 0.95, 0.0, 1.45);\n"
            + "    float span = max(uHalfSize.x * 2.95, 110.0);\n"
            + "    float bandCenter = -span * 0.52 + span * uPhase;\n"
            + "    float sweepDist = (p.x * 0.91 - p.y * 0.41 - bandCenter) / max(15.0, uHalfSize.x * 0.18);\n"
            + "    float sweep = exp(-sweepDist * sweepDist);\n"
            + "    float edgeGlow = exp(-max(0.0, -d) * 0.28) * (0.28 + 0.34 * uIntensity + 0.10 * uPulse);\n"
            + "    float diagT = clamp(0.5 + (p.x / max(1.0, uHalfSize.x) + p.y / max(1.0, uHalfSize.y)) * 0.34 + 0.16 * sin(uPhase * tau), 0.0, 1.0);\n"
            + "    vec3 ribbonCol;\n"
            + "    if (uColorCount > 2.5) {\n"
            + "        ribbonCol = diagT < 0.5 ? mix(uColorA.rgb, uColorB.rgb, diagT * 2.0) : mix(uColorB.rgb, uColorC.rgb, (diagT - 0.5) * 2.0);\n"
            + "    } else {\n"
            + "        ribbonCol = mix(uColorA.rgb, uColorB.rgb, diagT);\n"
            + "    }\n"
            + "    vec3 crossCol = mix(uColorB.rgb, uCoreColor.rgb, 0.62);\n"
            + "    vec3 foilCol = mix(ribbonCol, crossCol, clamp(layerB * 0.55 + crossSpark * 0.52, 0.0, 1.0));\n"
            + "    foilCol = mix(foilCol, vec3(1.0), clamp(crossSpark * 0.58 + sweep * 0.42 + edgeGlow * 0.18, 0.0, 0.78));\n"
            + "    float washAlpha = 0.075 + 0.025 * uPulse + 0.065 * uIntensity;\n"
            + "    float glintEnergy = shimmer * (0.34 + 0.34 * uIntensity) + sweep * (0.22 + 0.24 * uIntensity) + edgeGlow * 0.22;\n"
            + "    float totalA = clamp((washAlpha + glintEnergy) * mask * uColorA.a, 0.0, 0.92);\n"
            + "    gl_FragColor = vec4(foilCol, totalA);\n"
            + "}\n";

    private static final String TEXTURE_ROUND_FRAG =
            "#version 120\n"
            + "varying vec2 vLocalPos;\n"
            + "uniform sampler2D uTex;\n"
            + "uniform vec2 uHalfSize;\n"
            + "uniform float uRadius;\n"
            + "uniform vec4 uUvRect;\n"
            + "uniform float uAlpha;\n"
            + "float sdRoundBox(vec2 p, vec2 b, float r) {\n"
            + "    vec2 q = abs(p) - (b - vec2(r));\n"
            + "    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n"
            + "}\n"
            + "void main() {\n"
            + "    float r = clamp(uRadius, 0.0, min(uHalfSize.x, uHalfSize.y));\n"
            + "    float d = sdRoundBox(vLocalPos, uHalfSize, r);\n"
            + "    float mask = clamp(0.75 - d, 0.0, 1.0);\n"
            + "    if (mask <= 0.002) discard;\n"
            + "    vec2 norm = clamp((vLocalPos + uHalfSize) / max(uHalfSize * 2.0, vec2(1.0)), 0.0, 1.0);\n"
            + "    vec2 uv = mix(uUvRect.xy, uUvRect.zw, norm);\n"
            + "    vec4 texCol = texture2D(uTex, uv);\n"
            + "    gl_FragColor = vec4(texCol.rgb, texCol.a * mask * uAlpha);\n"
            + "}\n";

    private static boolean compiledAttempted = false;
    private static boolean shadersReady = false;
    private static int blurProgram = 0;
    private static int frostProgram = 0;
    private static int bloomProgram = 0;
    private static int enchantProgram = 0;
    private static int texRoundProgram = 0;

    private static Framebuffer blurFboA = null;
    private static Framebuffer blurFboB = null;
    private static int blurW = 0;
    private static int blurH = 0;
    private static long lastFboResizeMs = 0L;
    private static int pendingResizeW = 0;
    private static int pendingResizeH = 0;

    private static void unbindArrayBufferSafe() {
        try {
            if (GLContext.getCapabilities().OpenGL15) {
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            }
        } catch (Throwable ignored) {
        }
    }

    private RTConfigShaderPipeline() {
    }

    public static void onDisplayResized() {
        lastFboResizeMs = System.currentTimeMillis();
    }

    public static boolean canUseFboShaders() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.displayWidth <= 0 || mc.displayHeight <= 0) return false;
        if (!OpenGlHelper.isFramebufferEnabled()) return false;
        if (RTConfigShaderCompat.isShaderActive()) return false;
        try {
            if (!GLContext.getCapabilities().OpenGL20) return false;
        } catch (Throwable t) {
            return false;
        }
        ensureCompiled();
        return shadersReady;
    }

    public static boolean isAvailable() {
        if (RTConfigOptimizationConfig.isLowSpecMode()) return false;
        return canUseFboShaders();
    }

    private static void ensureCompiled() {
        if (compiledAttempted) return;
        compiledAttempted = true;
        try {
            blurProgram = linkProgram(COMMON_VERT, BLUR_FRAG);
            frostProgram = linkProgram(COMMON_VERT, FROST_FRAG);
            bloomProgram = linkProgram(COMMON_VERT, BLOOM_FRAG);
            enchantProgram = linkProgram(COMMON_VERT, ENCHANT_FRAG);
            texRoundProgram = linkProgram(COMMON_VERT, TEXTURE_ROUND_FRAG);
            shadersReady = (blurProgram != 0 && frostProgram != 0 && bloomProgram != 0 && enchantProgram != 0);
        } catch (Throwable ignored) {
            shadersReady = false;
        }
    }

    private static int linkProgram(String vertSrc, String fragSrc) {
        int vs = compileShader(GL20.GL_VERTEX_SHADER, vertSrc);
        int fs = compileShader(GL20.GL_FRAGMENT_SHADER, fragSrc);
        if (vs == 0 || fs == 0) {
            if (vs != 0) GL20.glDeleteShader(vs);
            if (fs != 0) GL20.glDeleteShader(fs);
            return 0;
        }
        int prog = GL20.glCreateProgram();
        GL20.glAttachShader(prog, vs);
        GL20.glAttachShader(prog, fs);
        GL20.glLinkProgram(prog);
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            GL20.glDeleteProgram(prog);
            return 0;
        }
        return prog;
    }

    private static int compileShader(int type, String src) {
        int shader = GL20.glCreateShader(type);
        if (shader == 0) return 0;
        GL20.glShaderSource(shader, src);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            GL20.glDeleteShader(shader);
            return 0;
        }
        return shader;
    }

    private static boolean ensureBlurFbos(int displayW, int displayH) {
        if (displayW < 64 || displayH < 64) return false;
        int targetW = Math.max(64, displayW / 2);
        int targetH = Math.max(64, displayH / 2);
        if (blurFboA != null && blurFboB != null && blurW == targetW && blurH == targetH) {
            return true;
        }
        long now = System.currentTimeMillis();
        if (targetW != pendingResizeW || targetH != pendingResizeH) {
            pendingResizeW = targetW;
            pendingResizeH = targetH;
            if (blurFboA != null && blurFboB != null) {
                lastFboResizeMs = now;
                return false;
            }
        }
        if (blurFboA != null && blurFboB != null && (now - lastFboResizeMs) < 110L) {
            return false;
        }
        if (blurFboA != null) {
            blurFboA.deleteFramebuffer();
        }
        if (blurFboB != null) {
            blurFboB.deleteFramebuffer();
        }
        blurFboA = new Framebuffer(targetW, targetH, false);
        blurFboA.setFramebufferFilter(GL11.GL_LINEAR);
        blurFboB = new Framebuffer(targetW, targetH, false);
        blurFboB.setFramebufferFilter(GL11.GL_LINEAR);
        blurW = targetW;
        blurH = targetH;
        lastFboResizeMs = now;
        return true;
    }

    /**
     * Captures the active Minecraft framebuffer behind a rounded panel, runs multi-pass GLSL Gaussian blur
     * across downsampled ping-pong FBOs, and composites frosted glass directly onto the active framebuffer.
     */
    public static boolean renderFrostedGlassBackdrop(float x, float y, float w, float h, float radius,
                                                     float blurSpread, int tintArgb, float frostAlpha) {
        if (w <= 2f || h <= 2f || frostAlpha <= 0.01f) return false;
        if (!isAvailable()) return false;

        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer mainFbo = mc.getFramebuffer();
        if (mainFbo == null) return false;

        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        try {
            if (!ensureBlurFbos(mc.displayWidth, mc.displayHeight)) return false;
            if (blurFboA == null || blurFboB == null) return false;

            if (wasScissor) {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
            }

            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableLighting();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.colorMask(true, true, true, true);
            GlStateManager.color(1f, 1f, 1f, 1f);

            float srcU = mainFbo.framebufferTextureWidth > 0
                    ? (float) mainFbo.framebufferWidth / (float) mainFbo.framebufferTextureWidth : 1f;
            float srcV = mainFbo.framebufferTextureHeight > 0
                    ? (float) mainFbo.framebufferHeight / (float) mainFbo.framebufferTextureHeight : 1f;

            // Pass 1: mainFbo -> blurFboA (Horizontal)
            runBlurPass(mainFbo, blurFboA, blurW, blurH, srcU, srcV,
                    (blurSpread / Math.max(1f, blurW)), 0f);

            float blurU = blurFboA.framebufferTextureWidth > 0
                    ? (float) blurFboA.framebufferWidth / (float) blurFboA.framebufferTextureWidth : 1f;
            float blurV = blurFboA.framebufferTextureHeight > 0
                    ? (float) blurFboA.framebufferHeight / (float) blurFboA.framebufferTextureHeight : 1f;

            // Pass 2: blurFboA -> blurFboB (Vertical)
            runBlurPass(blurFboA, blurFboB, blurW, blurH, blurU, blurV,
                    0f, (blurSpread / Math.max(1f, blurH)));

            // Pass 3: Soft 2nd horizontal pass for ultra-creamy frosted glass
            runBlurPass(blurFboB, blurFboA, blurW, blurH, blurU, blurV,
                    (blurSpread * 0.72f / Math.max(1f, blurW)), 0f);
            runBlurPass(blurFboA, blurFboB, blurW, blurH, blurU, blurV,
                    0f, (blurSpread * 0.72f / Math.max(1f, blurH)));

            // Composite blurred result onto mainFbo inside analytical SDF rounded rectangle
            mainFbo.bindFramebuffer(true);
            GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

            GL20.glUseProgram(frostProgram);
            int locTex = GL20.glGetUniformLocation(frostProgram, "uBlurTex");
            int locScreen = GL20.glGetUniformLocation(frostProgram, "uScreenSize");
            int locUvMax = GL20.glGetUniformLocation(frostProgram, "uUvMax");
            int locHalf = GL20.glGetUniformLocation(frostProgram, "uHalfSize");
            int locRad = GL20.glGetUniformLocation(frostProgram, "uRadius");
            int locTint = GL20.glGetUniformLocation(frostProgram, "uTintColor");
            int locAlpha = GL20.glGetUniformLocation(frostProgram, "uFrostAlpha");

            float hw = w * 0.5f;
            float hh = h * 0.5f;
            float r = Math.max(1f, Math.min(radius, Math.min(hw, hh)));

            GL20.glUniform1i(locTex, 0);
            GL20.glUniform2f(locScreen, (float) mc.displayWidth, (float) mc.displayHeight);
            GL20.glUniform2f(locUvMax, blurU, blurV);
            GL20.glUniform2f(locHalf, hw, hh);
            GL20.glUniform1f(locRad, r);
            GL20.glUniform4f(locTint,
                    ((tintArgb >>> 16) & 0xFF) / 255f,
                    ((tintArgb >>> 8) & 0xFF) / 255f,
                    (tintArgb & 0xFF) / 255f,
                    ((tintArgb >>> 24) & 0xFF) / 255f);
            GL20.glUniform1f(locAlpha, Math.max(0f, Math.min(1f, frostAlpha)));

            blurFboB.bindFramebufferTexture();
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(-hw, -hh);
            GL11.glVertex2f(x, y);
            GL11.glTexCoord2f(-hw, hh);
            GL11.glVertex2f(x, y + h);
            GL11.glTexCoord2f(hw, hh);
            GL11.glVertex2f(x + w, y + h);
            GL11.glTexCoord2f(hw, -hh);
            GL11.glVertex2f(x + w, y);
            GL11.glEnd();
            blurFboB.unbindFramebufferTexture();

            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            GL20.glUseProgram(prevProgram);
            if (mainFbo != null) {
                mainFbo.bindFramebuffer(true);
            }
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.bindTexture(0);
            GlStateManager.enableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.enableAlpha();
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (wasScissor) {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
            }
        }
    }

    /**
     * Applies configurable fullscreen multi-pass GLSL Gaussian blur to the active framebuffer
     * before dark/light overlays, particles, and UI cards are drawn.
     */
    public static boolean renderFullscreenBlur(float blurStrength0to100) {
        if (blurStrength0to100 <= 0.5f) return false;
        if (!canUseFboShaders()) return false;

        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer mainFbo = mc.getFramebuffer();
        if (mainFbo == null) return false;

        float strength = Math.max(0f, Math.min(1f, blurStrength0to100 / 100.0f));
        float spread = 0.85f + strength * 3.85f;
        int extraRounds = strength > 0.72f ? 2 : (strength > 0.34f ? 1 : 0);

        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        try {
            if (!ensureBlurFbos(mc.displayWidth, mc.displayHeight)) return false;
            if (blurFboA == null || blurFboB == null) return false;

            if (wasScissor) {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
            }

            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableLighting();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.colorMask(true, true, true, true);
            GlStateManager.color(1f, 1f, 1f, 1f);

            float srcU = mainFbo.framebufferTextureWidth > 0
                    ? (float) mainFbo.framebufferWidth / (float) mainFbo.framebufferTextureWidth : 1f;
            float srcV = mainFbo.framebufferTextureHeight > 0
                    ? (float) mainFbo.framebufferHeight / (float) mainFbo.framebufferTextureHeight : 1f;
            float blurU = blurFboA.framebufferTextureWidth > 0
                    ? (float) blurFboA.framebufferWidth / (float) blurFboA.framebufferTextureWidth : 1f;
            float blurV = blurFboA.framebufferTextureHeight > 0
                    ? (float) blurFboA.framebufferHeight / (float) blurFboA.framebufferTextureHeight : 1f;

            runBlurPass(mainFbo, blurFboA, blurW, blurH, srcU, srcV, spread / Math.max(1f, blurW), 0f);
            runBlurPass(blurFboA, blurFboB, blurW, blurH, blurU, blurV, 0f, spread / Math.max(1f, blurH));

            for (int i = 0; i < extraRounds; i++) {
                float s = spread * (0.85f + i * 0.25f);
                runBlurPass(blurFboB, blurFboA, blurW, blurH, blurU, blurV, s / Math.max(1f, blurW), 0f);
                runBlurPass(blurFboA, blurFboB, blurW, blurH, blurU, blurV, 0f, s / Math.max(1f, blurH));
            }

            // Blit blurred FBO back across the full active framebuffer
            mainFbo.bindFramebuffer(true);
            GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            GlStateManager.ortho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();

            GL20.glUseProgram(0);
            float blendAlpha = Math.min(1f, 0.42f + strength * 2.1f);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.color(1f, 1f, 1f, blendAlpha);

            blurFboB.bindFramebufferTexture();
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(0f, 0f);
            GL11.glVertex2f(0f, 0f);
            GL11.glTexCoord2f(blurU, 0f);
            GL11.glVertex2f(1f, 0f);
            GL11.glTexCoord2f(blurU, blurV);
            GL11.glVertex2f(1f, 1f);
            GL11.glTexCoord2f(0f, blurV);
            GL11.glVertex2f(0f, 1f);
            GL11.glEnd();
            blurFboB.unbindFramebufferTexture();

            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            GL20.glUseProgram(prevProgram);
            if (mainFbo != null) {
                mainFbo.bindFramebuffer(true);
            }
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.bindTexture(0);
            GlStateManager.enableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.enableAlpha();
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (wasScissor) {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
            }
        }
    }

    private static void runBlurPass(Framebuffer src, Framebuffer dst, int dstW, int dstH,
                                    float uMax, float vMax, float dirX, float dirY) {
        dst.bindFramebuffer(false);
        GlStateManager.viewport(0, 0, dstW, dstH);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();

        GL20.glUseProgram(blurProgram);
        GL20.glUniform1i(GL20.glGetUniformLocation(blurProgram, "uTex"), 0);
        GL20.glUniform2f(GL20.glGetUniformLocation(blurProgram, "uTexelDir"), dirX, dirY);
        GL20.glUniform2f(GL20.glGetUniformLocation(blurProgram, "uUvMax"), uMax, vMax);

        src.bindFramebufferTexture();
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0f, 0f);
        GL11.glVertex2f(0f, 0f);
        GL11.glTexCoord2f(uMax, 0f);
        GL11.glVertex2f(1f, 0f);
        GL11.glTexCoord2f(uMax, vMax);
        GL11.glVertex2f(1f, 1f);
        GL11.glTexCoord2f(0f, vMax);
        GL11.glVertex2f(0f, 1f);
        GL11.glEnd();
        src.unbindFramebufferTexture();

        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
    }

    /**
     * Additive GLSL analytical SDF bloom & edge radiance for hovered buttons, active cards & glass frames.
     * Drawn cleanly outside NanoVG begin/end frames.
     */
    public static boolean renderAdditiveBloom(float x, float y, float w, float h, float radius,
                                              int glowArgb, int coreArgb, float intensity, float spread) {
        return renderAdditiveBloom(x, y, w, h, radius, glowArgb, coreArgb, coreArgb, 1, intensity, spread);
    }

    public static boolean renderAdditiveBloom(float x, float y, float w, float h, float radius,
                                              int glowA, int glowB, int glowC, int colorCount,
                                              float intensity, float spread) {
        if (w <= 1f || h <= 1f || intensity <= 0.01f) return false;
        if (!isAvailable()) return false;

        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        try {
            unbindArrayBufferSafe();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.disableTexture2D();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.colorMask(true, true, true, true);
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.color(1f, 1f, 1f, 1f);

            float pad = Math.max(4f, spread);
            float hw = w * 0.5f;
            float hh = h * 0.5f;
            float r = Math.max(0f, Math.min(radius, Math.min(hw, hh)));

            GL20.glUseProgram(bloomProgram);
            GL20.glUniform2f(GL20.glGetUniformLocation(bloomProgram, "uHalfSize"), hw, hh);
            GL20.glUniform1f(GL20.glGetUniformLocation(bloomProgram, "uRadius"), r);
            GL20.glUniform4f(GL20.glGetUniformLocation(bloomProgram, "uGlowColor"),
                    ((glowA >>> 16) & 0xFF) / 255f,
                    ((glowA >>> 8) & 0xFF) / 255f,
                    (glowA & 0xFF) / 255f,
                    1f);
            GL20.glUniform4f(GL20.glGetUniformLocation(bloomProgram, "uCoreColor"),
                    ((glowB >>> 16) & 0xFF) / 255f,
                    ((glowB >>> 8) & 0xFF) / 255f,
                    (glowB & 0xFF) / 255f,
                    1f);
            GL20.glUniform4f(GL20.glGetUniformLocation(bloomProgram, "uColorC"),
                    ((glowC >>> 16) & 0xFF) / 255f,
                    ((glowC >>> 8) & 0xFF) / 255f,
                    (glowC & 0xFF) / 255f,
                    1f);
            GL20.glUniform1f(GL20.glGetUniformLocation(bloomProgram, "uColorCount"), (float) Math.max(1, Math.min(3, colorCount)));
            GL20.glUniform1f(GL20.glGetUniformLocation(bloomProgram, "uIntensity"), Math.max(0f, Math.min(1.6f, intensity)));
            GL20.glUniform1f(GL20.glGetUniformLocation(bloomProgram, "uSpread"), pad);

            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(-hw - pad, -hh - pad);
            GL11.glVertex2f(x - pad, y - pad);
            GL11.glTexCoord2f(-hw - pad, hh + pad);
            GL11.glVertex2f(x - pad, y + h + pad);
            GL11.glTexCoord2f(hw + pad, hh + pad);
            GL11.glVertex2f(x + w + pad, y + h + pad);
            GL11.glTexCoord2f(hw + pad, -hh - pad);
            GL11.glVertex2f(x + w + pad, y - pad);
            GL11.glEnd();
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            GL20.glUseProgram(prevProgram);
            GlStateManager.enableTexture2D();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.enableAlpha();
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    /**
     * Strictly SDF-rounded enchantment glint shimmer pass matching exact button corner radius.
     * Supports 2-stop theme glint or 3-stop wallpaper multi-glow sweep.
     */
    public static boolean renderRoundedEnchantGlint(float x, float y, float w, float h, float radius,
                                                    int colorA, int colorB, int coreColor,
                                                    float phase, float pulse, float intensity, float alpha) {
        return renderRoundedEnchantGlint(x, y, w, h, radius, colorA, colorB, colorB, coreColor, 2, phase, pulse, intensity, alpha);
    }

    public static boolean renderRoundedEnchantGlint(float x, float y, float w, float h, float radius,
                                                    int colorA, int colorB, int colorC, int coreColor, int colorCount,
                                                    float phase, float pulse, float intensity, float alpha) {
        if (w <= 2f || h <= 2f || alpha <= 0.01f) return false;
        if (!isAvailable() || enchantProgram == 0) return false;

        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        try {
            unbindArrayBufferSafe();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.disableTexture2D();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.colorMask(true, true, true, true);
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.color(1f, 1f, 1f, 1f);

            float ix = x + 0.5f;
            float iy = y + 0.5f;
            float iw = Math.max(2f, w - 1.0f);
            float ih = Math.max(2f, h - 1.0f);
            float hw = iw * 0.5f;
            float hh = ih * 0.5f;
            float r = Math.max(0f, Math.min(Math.max(0f, radius - 0.4f), Math.min(hw, hh)));

            GL20.glUseProgram(enchantProgram);
            GL20.glUniform2f(GL20.glGetUniformLocation(enchantProgram, "uHalfSize"), hw, hh);
            GL20.glUniform1f(GL20.glGetUniformLocation(enchantProgram, "uRadius"), r);
            GL20.glUniform4f(GL20.glGetUniformLocation(enchantProgram, "uColorA"),
                    ((colorA >>> 16) & 0xFF) / 255f,
                    ((colorA >>> 8) & 0xFF) / 255f,
                    (colorA & 0xFF) / 255f,
                    Math.max(0f, Math.min(1f, alpha)));
            GL20.glUniform4f(GL20.glGetUniformLocation(enchantProgram, "uColorB"),
                    ((colorB >>> 16) & 0xFF) / 255f,
                    ((colorB >>> 8) & 0xFF) / 255f,
                    (colorB & 0xFF) / 255f,
                    1f);
            GL20.glUniform4f(GL20.glGetUniformLocation(enchantProgram, "uColorC"),
                    ((colorC >>> 16) & 0xFF) / 255f,
                    ((colorC >>> 8) & 0xFF) / 255f,
                    (colorC & 0xFF) / 255f,
                    1f);
            GL20.glUniform4f(GL20.glGetUniformLocation(enchantProgram, "uCoreColor"),
                    ((coreColor >>> 16) & 0xFF) / 255f,
                    ((coreColor >>> 8) & 0xFF) / 255f,
                    (coreColor & 0xFF) / 255f,
                    1f);
            GL20.glUniform1f(GL20.glGetUniformLocation(enchantProgram, "uColorCount"), (float) Math.max(1, Math.min(3, colorCount)));
            GL20.glUniform1f(GL20.glGetUniformLocation(enchantProgram, "uPhase"), phase);
            GL20.glUniform1f(GL20.glGetUniformLocation(enchantProgram, "uPulse"), pulse);
            GL20.glUniform1f(GL20.glGetUniformLocation(enchantProgram, "uIntensity"), Math.max(0f, Math.min(1f, intensity)));

            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(-hw - 1f, -hh - 1f);
            GL11.glVertex2f(ix - 1f, iy - 1f);
            GL11.glTexCoord2f(-hw - 1f, hh + 1f);
            GL11.glVertex2f(ix - 1f, iy + ih + 1f);
            GL11.glTexCoord2f(hw + 1f, hh + 1f);
            GL11.glVertex2f(ix + iw + 1f, iy + ih + 1f);
            GL11.glTexCoord2f(hw + 1f, -hh - 1f);
            GL11.glVertex2f(ix + iw + 1f, iy - 1f);
            GL11.glEnd();
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            GL20.glUseProgram(prevProgram);
            GlStateManager.enableTexture2D();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.enableAlpha();
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    /**
     * Draws an OpenGL texture inside an analytical SDF rounded rectangle with clean cover/fit UVs.
     * Falls back seamlessly to a rectangular OpenGL quad if GLSL shaders are inactive.
     */
    public static void renderTexturedRoundedRect(int texId, float x, float y, float w, float h, float radius,
                                                float u0, float v0, float u1, float v1, float alpha) {
        if (texId == 0 || w <= 0.5f || h <= 0.5f || alpha <= 0.005f) return;
        boolean canUseRounded = false;
        try {
            if (!RTConfigShaderCompat.isShaderActive() && GLContext.getCapabilities().OpenGL20) {
                ensureCompiled();
                canUseRounded = (texRoundProgram != 0 && radius > 0.25f);
            }
        } catch (Throwable ignored) {
            canUseRounded = false;
        }

        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            unbindArrayBufferSafe();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.disableLighting();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.colorMask(true, true, true, true);
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.bindTexture(texId);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

            if (canUseRounded) {
                float hw = w * 0.5f;
                float hh = h * 0.5f;
                float r = Math.max(0.5f, Math.min(radius, Math.min(hw, hh)));
                GlStateManager.color(1f, 1f, 1f, 1f);
                GL20.glUseProgram(texRoundProgram);
                GL20.glUniform1i(GL20.glGetUniformLocation(texRoundProgram, "uTex"), 0);
                GL20.glUniform2f(GL20.glGetUniformLocation(texRoundProgram, "uHalfSize"), hw, hh);
                GL20.glUniform1f(GL20.glGetUniformLocation(texRoundProgram, "uRadius"), r);
                GL20.glUniform4f(GL20.glGetUniformLocation(texRoundProgram, "uUvRect"), u0, v0, u1, v1);
                GL20.glUniform1f(GL20.glGetUniformLocation(texRoundProgram, "uAlpha"), Math.max(0f, Math.min(1f, alpha)));

                GL11.glBegin(GL11.GL_QUADS);
                GL11.glTexCoord2f(-hw, -hh);
                GL11.glVertex2f(x, y);
                GL11.glTexCoord2f(-hw, hh);
                GL11.glVertex2f(x, y + h);
                GL11.glTexCoord2f(hw, hh);
                GL11.glVertex2f(x + w, y + h);
                GL11.glTexCoord2f(hw, -hh);
                GL11.glVertex2f(x + w, y);
                GL11.glEnd();
            } else {
                GL20.glUseProgram(0);
                GlStateManager.color(1f, 1f, 1f, Math.max(0f, Math.min(1f, alpha)));
                GL11.glBegin(GL11.GL_QUADS);
                GL11.glTexCoord2f(u0, v0);
                GL11.glVertex2f(x, y);
                GL11.glTexCoord2f(u0, v1);
                GL11.glVertex2f(x, y + h);
                GL11.glTexCoord2f(u1, v1);
                GL11.glVertex2f(x + w, y + h);
                GL11.glTexCoord2f(u1, v0);
                GL11.glVertex2f(x + w, y);
                GL11.glEnd();
            }
        } catch (Throwable ignored) {
        } finally {
            GL20.glUseProgram(prevProgram);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
            GlStateManager.bindTexture(prevTex);
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.enableAlpha();
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
        }
    }
}
