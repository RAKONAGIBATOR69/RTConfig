package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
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
            + "void main() {\n"
            + "    gl_TexCoord[0] = gl_MultiTexCoord0;\n"
            + "    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;\n"
            + "}\n";

    private static final String BLUR_FRAG =
            "#version 120\n"
            + "uniform sampler2D uTex;\n"
            + "uniform vec2 uTexelDir;\n"
            + "uniform vec2 uUvMax;\n"
            + "void main() {\n"
            + "    vec2 uv = gl_TexCoord[0].xy;\n"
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
            + "    vec2 localPos = gl_TexCoord[0].xy;\n"
            + "    float d = sdRoundBox(localPos, uHalfSize, uRadius);\n"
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
            + "uniform vec2 uHalfSize;\n"
            + "uniform float uRadius;\n"
            + "uniform vec4 uGlowColor;\n"
            + "uniform vec4 uCoreColor;\n"
            + "uniform float uIntensity;\n"
            + "uniform float uSpread;\n"
            + "float sdRoundBox(vec2 p, vec2 b, float r) {\n"
            + "    vec2 q = abs(p) - (b - vec2(r));\n"
            + "    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n"
            + "}\n"
            + "void main() {\n"
            + "    vec2 p = gl_TexCoord[0].xy;\n"
            + "    float d = sdRoundBox(p, uHalfSize, uRadius);\n"
            + "    float sp = max(1.5, uSpread);\n"
            + "    float outDist = max(0.0, d);\n"
            + "    float tightHalo = exp(-(outDist * outDist) / max(1.0, sp * 0.58)) * 0.52;\n"
            + "    float edgeBand = exp(-(d * d) / 1.35) * 0.66;\n"
            + "    float outMask = smoothstep(-0.75, 0.45, d);\n"
            + "    float total = (tightHalo + edgeBand) * outMask * uIntensity;\n"
            + "    float coreMix = clamp(edgeBand * 1.1 + tightHalo * 0.4, 0.0, 1.0);\n"
            + "    vec3 col = mix(uGlowColor.rgb, uCoreColor.rgb, coreMix);\n"
            + "    gl_FragColor = vec4(col, clamp(total, 0.0, 0.85));\n"
            + "}\n";

    private static boolean compiledAttempted = false;
    private static boolean shadersReady = false;
    private static int blurProgram = 0;
    private static int frostProgram = 0;
    private static int bloomProgram = 0;

    private static Framebuffer blurFboA = null;
    private static Framebuffer blurFboB = null;
    private static int blurW = 0;
    private static int blurH = 0;
    private static long lastFboResizeMs = 0L;
    private static int pendingResizeW = 0;
    private static int pendingResizeH = 0;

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
            shadersReady = (blurProgram != 0 && frostProgram != 0 && bloomProgram != 0);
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
        if (w <= 1f || h <= 1f || intensity <= 0.01f) return false;
        if (!isAvailable()) return false;

        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        try {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.disableTexture2D();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.color(1f, 1f, 1f, 1f);

            float pad = Math.max(4f, spread);
            float hw = w * 0.5f;
            float hh = h * 0.5f;
            float r = Math.max(1f, Math.min(radius, Math.min(hw, hh)));

            GL20.glUseProgram(bloomProgram);
            GL20.glUniform2f(GL20.glGetUniformLocation(bloomProgram, "uHalfSize"), hw, hh);
            GL20.glUniform1f(GL20.glGetUniformLocation(bloomProgram, "uRadius"), r);
            GL20.glUniform4f(GL20.glGetUniformLocation(bloomProgram, "uGlowColor"),
                    ((glowArgb >>> 16) & 0xFF) / 255f,
                    ((glowArgb >>> 8) & 0xFF) / 255f,
                    (glowArgb & 0xFF) / 255f,
                    1f);
            GL20.glUniform4f(GL20.glGetUniformLocation(bloomProgram, "uCoreColor"),
                    ((coreArgb >>> 16) & 0xFF) / 255f,
                    ((coreArgb >>> 8) & 0xFF) / 255f,
                    (coreArgb & 0xFF) / 255f,
                    1f);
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
}
