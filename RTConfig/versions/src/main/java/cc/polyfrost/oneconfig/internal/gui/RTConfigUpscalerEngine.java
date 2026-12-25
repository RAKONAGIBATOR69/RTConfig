package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.mixin.MinecraftFramebufferAccessor;
import cc.polyfrost.oneconfig.utils.Notifications;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

/**
 * GGTU-style Temporal Upscaler & Frame Generation x2 engine for regular Forge 1.8.9 gameplay
 * (no shader pack required). Uses strict GLSL 1.20 for Desktop OpenGL and Android MojoLauncher/GL4ES.
 *
 * Pipeline:
 * 1) Renders ONLY the 3D world into a low-resolution Framebuffer (40%-100%).
 * 2) Restores the native framebuffer & dimensions immediately after renderWorld().
 * 3) Runs GLSL 1.20 Temporal Accumulation (camera reprojection + 3x3 color clamping),
 *    optional lightweight FXAA, and adaptive CAS/RCAS sharpening to native resolution.
 * 4) When Frame Gen x2 is enabled, alternates real world renders with motion-warped midpoint
 *    frames synthesized from the previous two upscaled world frames.
 * 5) When Upscale HUD is enabled (default), draws the in-game HUD onto a low-resolution
 *    hudFbo over the world (keeping ScaledResolution native and stencil enabled for NanoVG),
 *    then runs a single FXAA + CAS upscale pass across world + HUD with zero ghosting or jitter.
 *    Menus/screens always render at 100% native resolution.
 */
public final class RTConfigUpscalerEngine {

    private static final String FULLSCREEN_VERT =
            "#version 120\n"
            + "varying vec2 vUv;\n"
            + "void main() {\n"
            + "    vUv = gl_MultiTexCoord0.xy;\n"
            + "    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;\n"
            + "}\n";

    // Pass 1: Temporal accumulation + camera reprojection + 3x3 neighborhood color clamping
    private static final String TEMPORAL_FRAG =
            "#version 120\n"
            + "varying vec2 vUv;\n"
            + "uniform sampler2D uCurrTex;\n"
            + "uniform sampler2D uHistTex;\n"
            + "uniform vec2 uCurrUvMax;\n"
            + "uniform vec2 uHistUvMax;\n"
            + "uniform vec2 uCurrTexel;\n"
            + "uniform vec2 uReprojShift;\n"
            + "uniform float uBlendWeight;\n"
            + "uniform float uGhostGuard;\n"
            + "uniform float uHasHistory;\n"
            + "vec3 sampleCurr(vec2 uv) {\n"
            + "    vec2 minUv = vec2(0.001);\n"
            + "    vec2 maxUv = max(minUv, uCurrUvMax - vec2(0.001));\n"
            + "    return texture2D(uCurrTex, clamp(uv, minUv, maxUv)).rgb;\n"
            + "}\n"
            + "vec3 sampleHist(vec2 uv) {\n"
            + "    vec2 minUv = vec2(0.001);\n"
            + "    vec2 maxUv = max(minUv, uHistUvMax - vec2(0.001));\n"
            + "    return texture2D(uHistTex, clamp(uv, minUv, maxUv)).rgb;\n"
            + "}\n"
            + "void main() {\n"
            + "    vec2 cUv = vUv * uCurrUvMax;\n"
            + "    vec3 c = sampleCurr(cUv);\n"
            + "    if (uHasHistory < 0.5 || uBlendWeight <= 0.005) {\n"
            + "        gl_FragColor = vec4(c, 1.0);\n"
            + "        return;\n"
            + "    }\n"
            + "    vec2 reprojUv = vUv + uReprojShift;\n"
            + "    if (reprojUv.x < 0.0 || reprojUv.x > 1.0 || reprojUv.y < 0.0 || reprojUv.y > 1.0) {\n"
            + "        gl_FragColor = vec4(c, 1.0);\n"
            + "        return;\n"
            + "    }\n"
            + "    vec3 h = sampleHist(reprojUv * uHistUvMax);\n"
            + "    if (uGhostGuard > 0.5) {\n"
            + "        vec3 n0 = sampleCurr(cUv + vec2(-uCurrTexel.x, -uCurrTexel.y));\n"
            + "        vec3 n1 = sampleCurr(cUv + vec2(0.0, -uCurrTexel.y));\n"
            + "        vec3 n2 = sampleCurr(cUv + vec2(uCurrTexel.x, -uCurrTexel.y));\n"
            + "        vec3 n3 = sampleCurr(cUv + vec2(-uCurrTexel.x, 0.0));\n"
            + "        vec3 n4 = sampleCurr(cUv + vec2(uCurrTexel.x, 0.0));\n"
            + "        vec3 n5 = sampleCurr(cUv + vec2(-uCurrTexel.x, uCurrTexel.y));\n"
            + "        vec3 n6 = sampleCurr(cUv + vec2(0.0, uCurrTexel.y));\n"
            + "        vec3 n7 = sampleCurr(cUv + vec2(uCurrTexel.x, uCurrTexel.y));\n"
            + "        vec3 mn = min(c, min(min(min(n0, n1), min(n2, n3)), min(min(n4, n5), min(n6, n7))));\n"
            + "        vec3 mx = max(c, max(max(max(n0, n1), max(n2, n3)), max(max(n4, n5), max(n6, n7))));\n"
            + "        h = clamp(h, mn, mx);\n"
            + "    }\n"
            + "    float diff = length(c - h);\n"
            + "    float motionFade = 1.0 - smoothstep(0.08, 0.42, diff);\n"
            + "    float w = clamp(uBlendWeight * (0.35 + 0.65 * motionFade), 0.0, 0.90);\n"
            + "    gl_FragColor = vec4(mix(c, h, w), 1.0);\n"
            + "}\n";

    // Pass 2: Lightweight FXAA-lite edge smoothing (strict GLSL 1.20, fixed taps)
    private static final String FXAA_FRAG =
            "#version 120\n"
            + "varying vec2 vUv;\n"
            + "uniform sampler2D uTex;\n"
            + "uniform vec2 uUvMax;\n"
            + "uniform vec2 uTexel;\n"
            + "float luma(vec3 c) {\n"
            + "    return dot(c, vec3(0.299, 0.587, 0.114));\n"
            + "}\n"
            + "vec3 tap(vec2 uv) {\n"
            + "    vec2 minUv = vec2(0.001);\n"
            + "    vec2 maxUv = max(minUv, uUvMax - vec2(0.001));\n"
            + "    return texture2D(uTex, clamp(uv, minUv, maxUv)).rgb;\n"
            + "}\n"
            + "void main() {\n"
            + "    vec2 uv = vUv * uUvMax;\n"
            + "    vec3 cM = tap(uv);\n"
            + "    vec3 cNW = tap(uv + vec2(-uTexel.x, -uTexel.y));\n"
            + "    vec3 cNE = tap(uv + vec2(uTexel.x, -uTexel.y));\n"
            + "    vec3 cSW = tap(uv + vec2(-uTexel.x, uTexel.y));\n"
            + "    vec3 cSE = tap(uv + vec2(uTexel.x, uTexel.y));\n"
            + "    float lM = luma(cM);\n"
            + "    float lNW = luma(cNW);\n"
            + "    float lNE = luma(cNE);\n"
            + "    float lSW = luma(cSW);\n"
            + "    float lSE = luma(cSE);\n"
            + "    float lMin = min(lM, min(min(lNW, lNE), min(lSW, lSE)));\n"
            + "    float lMax = max(lM, max(max(lNW, lNE), max(lSW, lSE)));\n"
            + "    float contrast = lMax - lMin;\n"
            + "    if (contrast < max(0.0312, lMax * 0.10)) {\n"
            + "        gl_FragColor = vec4(cM, 1.0);\n"
            + "        return;\n"
            + "    }\n"
            + "    vec2 dir;\n"
            + "    dir.x = -((lNW + lNE) - (lSW + lSE));\n"
            + "    dir.y =  ((lNW + lSW) - (lNE + lSE));\n"
            + "    float dirReduce = max((lNW + lNE + lSW + lSE) * 0.03125, 0.0078125);\n"
            + "    float rcpDirMin = 1.0 / (min(abs(dir.x), abs(dir.y)) + dirReduce);\n"
            + "    dir = clamp(dir * rcpDirMin, vec2(-4.0), vec2(4.0)) * uTexel;\n"
            + "    vec3 rgbA = 0.5 * (tap(uv + dir * (1.0 / 3.0 - 0.5)) + tap(uv + dir * (2.0 / 3.0 - 0.5)));\n"
            + "    vec3 rgbB = rgbA * 0.5 + 0.25 * (tap(uv + dir * -0.5) + tap(uv + dir * 0.5));\n"
            + "    float lB = luma(rgbB);\n"
            + "    vec3 outCol = (lB < lMin || lB > lMax) ? rgbA : rgbB;\n"
            + "    gl_FragColor = vec4(outCol, 1.0);\n"
            + "}\n";

    // Pass 3: Adaptive CAS/RCAS sharpening (5-tap cross with ringing guard)
    private static final String CAS_FRAG =
            "#version 120\n"
            + "varying vec2 vUv;\n"
            + "uniform sampler2D uTex;\n"
            + "uniform vec2 uUvMax;\n"
            + "uniform vec2 uTexel;\n"
            + "uniform float uSharpness;\n"
            + "vec3 tap(vec2 uv) {\n"
            + "    vec2 minUv = vec2(0.001);\n"
            + "    vec2 maxUv = max(minUv, uUvMax - vec2(0.001));\n"
            + "    return texture2D(uTex, clamp(uv, minUv, maxUv)).rgb;\n"
            + "}\n"
            + "void main() {\n"
            + "    vec2 uv = vUv * uUvMax;\n"
            + "    vec3 c = tap(uv);\n"
            + "    if (uSharpness <= 0.005) {\n"
            + "        gl_FragColor = vec4(c, 1.0);\n"
            + "        return;\n"
            + "    }\n"
            + "    vec3 n = tap(uv + vec2(0.0, -uTexel.y));\n"
            + "    vec3 s = tap(uv + vec2(0.0, uTexel.y));\n"
            + "    vec3 w = tap(uv + vec2(-uTexel.x, 0.0));\n"
            + "    vec3 e = tap(uv + vec2(uTexel.x, 0.0));\n"
            + "    vec3 mn = min(c, min(min(n, s), min(w, e)));\n"
            + "    vec3 mx = max(c, max(max(n, s), max(w, e)));\n"
            + "    vec3 amp = clamp(min(mn, vec3(1.0) - mx) / max(mx, vec3(0.001)), 0.0, 1.0);\n"
            + "    vec3 weight = -sqrt(max(amp, vec3(0.0001))) * mix(0.04, 0.22, uSharpness);\n"
            + "    vec3 outCol = (c + (n + s + w + e) * weight) / max(vec3(0.05), vec3(1.0) + 4.0 * weight);\n"
            + "    gl_FragColor = vec4(clamp(outCol, mn * 0.96, mx * 1.04), 1.0);\n"
            + "}\n";

    // Pass 4: Motion-warped FG x2 midpoint synthesis (camera delta + lightweight local flow)
    private static final String FRAMEGEN_FRAG =
            "#version 120\n"
            + "varying vec2 vUv;\n"
            + "uniform sampler2D uPrevTex;\n"
            + "uniform sampler2D uCurrTex;\n"
            + "uniform vec2 uPrevUvMax;\n"
            + "uniform vec2 uCurrUvMax;\n"
            + "uniform vec2 uTexel;\n"
            + "uniform vec2 uCamShift;\n"
            + "float luma(vec3 c) {\n"
            + "    return dot(c, vec3(0.299, 0.587, 0.114));\n"
            + "}\n"
            + "vec3 tapPrev(vec2 uv) {\n"
            + "    vec2 minUv = vec2(0.001);\n"
            + "    vec2 maxUv = max(minUv, uPrevUvMax - vec2(0.001));\n"
            + "    return texture2D(uPrevTex, clamp(uv * uPrevUvMax, minUv, maxUv)).rgb;\n"
            + "}\n"
            + "vec3 tapCurr(vec2 uv) {\n"
            + "    vec2 minUv = vec2(0.001);\n"
            + "    vec2 maxUv = max(minUv, uCurrUvMax - vec2(0.001));\n"
            + "    return texture2D(uCurrTex, clamp(uv * uCurrUvMax, minUv, maxUv)).rgb;\n"
            + "}\n"
            + "void main() {\n"
            + "    vec2 baseFlow = uCamShift;\n"
            + "    vec3 curr0 = tapCurr(vUv);\n"
            + "    vec3 prev0 = tapPrev(vUv + baseFlow);\n"
            + "    // Local luminance gradient refinement for subtle moving objects\n"
            + "    vec2 gStep = uTexel * 2.0;\n"
            + "    float gx = luma(tapCurr(vUv + vec2(gStep.x, 0.0))) - luma(tapCurr(vUv - vec2(gStep.x, 0.0)));\n"
            + "    float gy = luma(tapCurr(vUv + vec2(0.0, gStep.y))) - luma(tapCurr(vUv - vec2(0.0, gStep.y)));\n"
            + "    float dt = luma(curr0) - luma(prev0);\n"
            + "    float denom = gx * gx + gy * gy + 0.025;\n"
            + "    vec2 localFlow = clamp((dt * vec2(gx, gy) / denom) * uTexel * 2.5, -uTexel * 6.0, uTexel * 6.0);\n"
            + "    vec2 flow = baseFlow + localFlow * 0.5;\n"
            + "    vec2 uvP = vUv + flow * 0.5;\n"
            + "    vec2 uvC = vUv - flow * 0.5;\n"
            + "    bool oobP = (uvP.x < 0.0 || uvP.x > 1.0 || uvP.y < 0.0 || uvP.y > 1.0);\n"
            + "    bool oobC = (uvC.x < 0.0 || uvC.x > 1.0 || uvC.y < 0.0 || uvC.y > 1.0);\n"
            + "    if (oobP || oobC) {\n"
            + "        gl_FragColor = vec4(curr0, 1.0);\n"
            + "        return;\n"
            + "    }\n"
            + "    vec3 p = tapPrev(uvP);\n"
            + "    vec3 c = tapCurr(uvC);\n"
            + "    float disocc = length(c - p);\n"
            + "    // Favor crisp current frame where disocclusion occurs to avoid tearing/ghosting\n"
            + "    float blendT = mix(0.50, 0.92, smoothstep(0.14, 0.45, disocc));\n"
            + "    gl_FragColor = vec4(mix(p, c, blendT), 1.0);\n"
            + "}\n";

    private static boolean compileAttempted = false;
    private static boolean shadersReady = false;
    private static int temporalProgram = 0;
    private static int fxaaProgram = 0;
    private static int casProgram = 0;
    private static int frameGenProgram = 0;

    private static Framebuffer worldFbo = null;
    private static Framebuffer hudFbo = null;
    private static Framebuffer historyFboA = null;
    private static Framebuffer historyFboB = null;
    private static Framebuffer tempFbo = null;
    private static Framebuffer prevWorldFbo = null;
    private static Framebuffer currWorldFbo = null;

    private static int allocInternalW = 0;
    private static int allocInternalH = 0;
    private static int allocNativeW = 0;
    private static int allocNativeH = 0;
    private static long lastResizeMs = 0L;
    private static boolean historyPingPong = false;
    private static boolean hasHistory = false;
    private static boolean hasPrevWorld = false;
    private static boolean hasCurrWorld = false;
    private static boolean lastIncludeHud = true;

    // Temporary world swap state
    private static boolean worldPassActive = false;
    private static Framebuffer savedMainFbo = null;
    private static int savedDisplayW = 0;
    private static int savedDisplayH = 0;

    // Temporary HUD swap state
    private static boolean hudPassActive = false;
    private static boolean pendingFinalPostProcess = false;
    private static Framebuffer savedHudMainFbo = null;
    private static int savedHudNativeW = 0;
    private static int savedHudNativeH = 0;

    // Camera tracking for reprojection & motion-reset guard
    private static World lastWorldRef = null;
    private static boolean hasLastCamera = false;
    private static float lastYaw = 0f;
    private static float lastPitch = 0f;
    private static double lastPosX = 0.0;
    private static double lastPosY = 0.0;
    private static double lastPosZ = 0.0;
    private static float lastCamShiftU = 0f;
    private static float lastCamShiftV = 0f;

    // Frame Generation x2 state & honest FPS counters
    private static boolean lastFrameWasSynth = false;
    private static boolean skipNextSynth = true;
    private static long fpsWindowStartMs = 0L;
    private static int realFramesInWindow = 0;
    private static int outFramesInWindow = 0;
    private static int reportedRealFps = 0;
    private static int reportedOutFps = 0;
    private static boolean toggleKeyWasDown = false;

    private RTConfigUpscalerEngine() {
    }

    public static void onDisplayResized() {
        lastResizeMs = System.currentTimeMillis();
        resetTemporalState();
    }

    public static void resetTemporalState() {
        hasHistory = false;
        hasPrevWorld = false;
        hasCurrWorld = false;
        hasLastCamera = false;
        lastFrameWasSynth = false;
        pendingFinalPostProcess = false;
        skipNextSynth = true;
        lastCamShiftU = 0f;
        lastCamShiftV = 0f;
    }

    private static boolean shouldIncludeHud(Minecraft mc) {
        return RTConfigOptimizationConfig.upscalerIncludeHud
                && mc != null
                && mc.currentScreen == null
                && mc.gameSettings != null
                && !mc.gameSettings.hideGUI;
    }

    public static boolean wasLastFrameSynthesized() {
        return lastFrameWasSynth;
    }

    public static int getReportedRealFps() {
        return reportedRealFps;
    }

    public static int getReportedOutFps() {
        return reportedOutFps;
    }

    public static boolean isEffectivelyRunning() {
        Minecraft mc = Minecraft.getMinecraft();
        return RTConfigOptimizationConfig.isUpscalerActive()
                && shadersReady
                && mc != null
                && mc.theWorld != null
                && !RTConfigShaderCompat.isShaderActive()
                && OpenGlHelper.isFramebufferEnabled();
    }

    public static void onKeyInput() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.currentScreen != null) {
            toggleKeyWasDown = false;
            return;
        }
        if (RTConfigOptimizationConfig.upscalerToggleKeyBind == null) {
            toggleKeyWasDown = false;
            return;
        }
        boolean down = RTConfigOptimizationConfig.upscalerToggleKeyBind.isActive();
        if (down && !toggleKeyWasDown) {
            RTConfigOptimizationConfig cfg = RTConfigOptimizationConfig.getInstance();
            RTConfigOptimizationConfig.upscalerEnabled = !RTConfigOptimizationConfig.upscalerEnabled;
            cfg.save();
            resetTemporalState();
            boolean ru = RTConfigI18n.isRussian();
            if (RTConfigOptimizationConfig.upscalerEnabled) {
                int pct = Math.round(RTConfigOptimizationConfig.getUpscalerScale() * 100f);
                String fg = RTConfigOptimizationConfig.upscalerFrameGenEnabled ? " · FG x2" : "";
                Notifications.INSTANCE.send(
                        ru ? "Апскейлер включён" : "Upscaler ON",
                        RTConfigOptimizationConfig.getUpscalerPresetName() + " " + pct + "%" + fg
                );
            } else {
                Notifications.INSTANCE.send(
                        ru ? "Апскейлер выключен" : "Upscaler OFF",
                        ru ? "Нативное разрешение 100%" : "Native 100% resolution"
                );
            }
        }
        toggleKeyWasDown = down;
    }

    private static boolean ensureShaders() {
        if (compileAttempted) return shadersReady;
        compileAttempted = true;
        try {
            if (!GLContext.getCapabilities().OpenGL20) {
                shadersReady = false;
                return false;
            }
            temporalProgram = linkProgram(FULLSCREEN_VERT, TEMPORAL_FRAG);
            fxaaProgram = linkProgram(FULLSCREEN_VERT, FXAA_FRAG);
            casProgram = linkProgram(FULLSCREEN_VERT, CAS_FRAG);
            frameGenProgram = linkProgram(FULLSCREEN_VERT, FRAMEGEN_FRAG);
            shadersReady = (temporalProgram != 0 && fxaaProgram != 0 && casProgram != 0 && frameGenProgram != 0);
        } catch (Throwable ignored) {
            shadersReady = false;
        }
        return shadersReady;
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

    private static boolean ensureFramebuffers(int nativeW, int nativeH, int internalW, int internalH) {
        if (nativeW < 128 || nativeH < 128 || internalW < 64 || internalH < 64) return false;
        boolean sizeChanged = (nativeW != allocNativeW || nativeH != allocNativeH
                || internalW != allocInternalW || internalH != allocInternalH);
        if (!sizeChanged && worldFbo != null && hudFbo != null && historyFboA != null && historyFboB != null
                && tempFbo != null && prevWorldFbo != null && currWorldFbo != null) {
            return true;
        }
        if (worldFbo != null && (System.currentTimeMillis() - lastResizeMs) < 90L && (nativeW != allocNativeW || nativeH != allocNativeH)) {
            return false;
        }
        deleteFramebuffers();
        try {
            worldFbo = new Framebuffer(internalW, internalH, true);
            worldFbo.setFramebufferFilter(GL11.GL_LINEAR);

            hudFbo = new Framebuffer(internalW, internalH, true);
            hudFbo.setFramebufferFilter(GL11.GL_LINEAR);
            try {
                if (!hudFbo.isStencilEnabled()) {
                    hudFbo.enableStencil();
                }
            } catch (Throwable ignored) {
            }

            historyFboA = new Framebuffer(nativeW, nativeH, false);
            historyFboA.setFramebufferFilter(GL11.GL_LINEAR);

            historyFboB = new Framebuffer(nativeW, nativeH, false);
            historyFboB.setFramebufferFilter(GL11.GL_LINEAR);

            tempFbo = new Framebuffer(nativeW, nativeH, false);
            tempFbo.setFramebufferFilter(GL11.GL_LINEAR);

            prevWorldFbo = new Framebuffer(nativeW, nativeH, false);
            prevWorldFbo.setFramebufferFilter(GL11.GL_LINEAR);

            currWorldFbo = new Framebuffer(nativeW, nativeH, false);
            currWorldFbo.setFramebufferFilter(GL11.GL_LINEAR);

            allocNativeW = nativeW;
            allocNativeH = nativeH;
            allocInternalW = internalW;
            allocInternalH = internalH;
            resetTemporalState();
            return true;
        } catch (Throwable ignored) {
            deleteFramebuffers();
            return false;
        }
    }

    private static void deleteFramebuffers() {
        worldFbo = deleteOne(worldFbo);
        hudFbo = deleteOne(hudFbo);
        historyFboA = deleteOne(historyFboA);
        historyFboB = deleteOne(historyFboB);
        tempFbo = deleteOne(tempFbo);
        prevWorldFbo = deleteOne(prevWorldFbo);
        currWorldFbo = deleteOne(currWorldFbo);
        allocNativeW = 0;
        allocNativeH = 0;
        allocInternalW = 0;
        allocInternalH = 0;
    }

    private static Framebuffer deleteOne(Framebuffer fb) {
        if (fb != null) {
            try {
                fb.deleteFramebuffer();
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static float wrapAngleDelta(float delta) {
        while (delta > 180f) delta -= 360f;
        while (delta < -180f) delta += 360f;
        return delta;
    }

    private static void updateFpsCounters(boolean isSynth) {
        long now = System.currentTimeMillis();
        if (fpsWindowStartMs == 0L) {
            fpsWindowStartMs = now;
        }
        if (!isSynth) {
            realFramesInWindow++;
        }
        outFramesInWindow++;
        long elapsed = now - fpsWindowStartMs;
        if (elapsed >= 400L) {
            float sec = elapsed / 1000.0f;
            reportedRealFps = Math.max(0, Math.round(realFramesInWindow / sec));
            reportedOutFps = Math.max(0, Math.round(outFramesInWindow / sec));
            realFramesInWindow = 0;
            outFramesInWindow = 0;
            fpsWindowStartMs = now;
        }
    }

    private static void unbindArrayBufferSafe() {
        try {
            if (GLContext.getCapabilities().OpenGL15) {
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void drawFullscreenQuad(int width, int height) {
        unbindArrayBufferSafe();
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0.0f, 0.0f);
        GL11.glVertex2f(0.0f, 0.0f);
        GL11.glTexCoord2f(1.0f, 0.0f);
        GL11.glVertex2f(width, 0.0f);
        GL11.glTexCoord2f(1.0f, 1.0f);
        GL11.glVertex2f(width, height);
        GL11.glTexCoord2f(0.0f, 1.0f);
        GL11.glVertex2f(0.0f, height);
        GL11.glEnd();
    }

    private static float uvMaxX(Framebuffer fb) {
        return fb.framebufferTextureWidth > 0
                ? (float) fb.framebufferWidth / (float) fb.framebufferTextureWidth : 1.0f;
    }

    private static float uvMaxY(Framebuffer fb) {
        return fb.framebufferTextureHeight > 0
                ? (float) fb.framebufferHeight / (float) fb.framebufferTextureHeight : 1.0f;
    }

    private static void beginFullscreenState(int width, int height) {
        GlStateManager.viewport(0, 0, width, height);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0.0D, width, 0.0D, height, -1.0D, 1.0D);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();

        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableLighting();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static void endFullscreenState() {
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
    }

    /**
     * Called at HEAD of EntityRenderer.renderWorld.
     * Returns true if renderWorld should be CANCELLED (synthesized FG x2 frame was presented).
     */
    public static boolean onRenderWorldHead(Minecraft mc, float partialTicks) {
        if (hudPassActive) {
            onRenderHudTail(mc);
        }
        worldPassActive = false;
        lastFrameWasSynth = false;
        pendingFinalPostProcess = false;

        if (mc == null || mc.theWorld == null || mc.displayWidth < 128 || mc.displayHeight < 128) {
            return false;
        }
        if (!RTConfigOptimizationConfig.isUpscalerActive()) {
            if (hasHistory || hasCurrWorld) resetTemporalState();
            return false;
        }
        if (lastIncludeHud != RTConfigOptimizationConfig.upscalerIncludeHud) {
            lastIncludeHud = RTConfigOptimizationConfig.upscalerIncludeHud;
            hasPrevWorld = false;
            hasCurrWorld = false;
            skipNextSynth = true;
        }
        if (!OpenGlHelper.isFramebufferEnabled() || RTConfigShaderCompat.isShaderActive()) {
            resetTemporalState();
            return false;
        }
        if (!ensureShaders()) {
            return false;
        }

        if (mc.theWorld != lastWorldRef) {
            lastWorldRef = mc.theWorld;
            resetTemporalState();
        }

        int nativeW = mc.displayWidth;
        int nativeH = mc.displayHeight;
        float scale = RTConfigOptimizationConfig.getUpscalerScale();
        int internalW = Math.max(64, Math.min(nativeW, Math.round(nativeW * scale)));
        int internalH = Math.max(64, Math.min(nativeH, Math.round(nativeH * scale)));

        if (!ensureFramebuffers(nativeW, nativeH, internalW, internalH)) {
            return false;
        }

        // Track camera delta for reprojection & motion-reset safety
        Entity view = mc.getRenderViewEntity();
        float curYaw = view != null ? (view.prevRotationYaw + (view.rotationYaw - view.prevRotationYaw) * partialTicks) : 0f;
        float curPitch = view != null ? (view.prevRotationPitch + (view.rotationPitch - view.prevRotationPitch) * partialTicks) : 0f;
        double curX = view != null ? (view.prevPosX + (view.posX - view.prevPosX) * partialTicks) : 0.0;
        double curY = view != null ? (view.prevPosY + (view.posY - view.prevPosY) * partialTicks) : 0.0;
        double curZ = view != null ? (view.prevPosZ + (view.posZ - view.prevPosZ) * partialTicks) : 0.0;

        float dYaw = 0f;
        float dPitch = 0f;
        double distSq = 0.0;
        if (hasLastCamera) {
            dYaw = wrapAngleDelta(curYaw - lastYaw);
            dPitch = curPitch - lastPitch;
            double dx = curX - lastPosX;
            double dy = curY - lastPosY;
            double dz = curZ - lastPosZ;
            distSq = dx * dx + dy * dy + dz * dz;
        }
        float fov = mc.gameSettings != null ? Math.max(30f, mc.gameSettings.fovSetting) : 70f;
        float aspect = (float) nativeW / Math.max(1f, (float) nativeH);
        float shiftU = Math.max(-0.25f, Math.min(0.25f, dYaw / Math.max(20f, fov * aspect)));
        float shiftV = Math.max(-0.25f, Math.min(0.25f, -dPitch / Math.max(20f, fov)));

        boolean bigMotion = !hasLastCamera || Math.abs(dYaw) > 18f || Math.abs(dPitch) > 14f || distSq > 2.25;
        if (bigMotion && RTConfigOptimizationConfig.upscalerMotionReset) {
            hasHistory = false;
            skipNextSynth = true;
        }

        // Honest alternating Frame Gen x2: skip real renderWorld on alternate frames when safe
        boolean canSynthesize = RTConfigOptimizationConfig.upscalerFrameGenEnabled
                && !skipNextSynth
                && hasPrevWorld
                && hasCurrWorld
                && mc.currentScreen == null
                && !(mc.isSingleplayer() && mc.isGamePaused())
                && (!RTConfigOptimizationConfig.upscalerMotionReset || !bigMotion);

        if (canSynthesize) {
            Framebuffer mainFbo = mc.getFramebuffer();
            if (mainFbo != null && renderSynthesizedFrame(mainFbo, nativeW, nativeH, lastCamShiftU, lastCamShiftV)) {
                lastFrameWasSynth = true;
                pendingFinalPostProcess = shouldIncludeHud(mc);
                skipNextSynth = true;
                updateFpsCounters(true);
                return true;
            }
        }

        // Save camera state for next real frame
        lastYaw = curYaw;
        lastPitch = curPitch;
        lastPosX = curX;
        lastPosY = curY;
        lastPosZ = curZ;
        hasLastCamera = true;
        lastCamShiftU = shiftU;
        lastCamShiftV = shiftV;
        skipNextSynth = false;

        // Swap Minecraft framebuffer & viewport dimensions strictly for renderWorld()
        savedMainFbo = mc.getFramebuffer();
        savedDisplayW = nativeW;
        savedDisplayH = nativeH;

        ((MinecraftFramebufferAccessor) mc).rtconfig$setFramebuffer(worldFbo);
        mc.displayWidth = internalW;
        mc.displayHeight = internalH;
        worldFbo.framebufferClear();
        worldFbo.bindFramebuffer(true);
        worldPassActive = true;
        return false;
    }

    /**
     * Called at RETURN of EntityRenderer.renderWorld (and as safety net before renderGameOverlay).
     */
    public static void onRenderWorldReturn(Minecraft mc) {
        if (!worldPassActive || mc == null) return;
        worldPassActive = false;

        Framebuffer mainFbo = savedMainFbo;
        int nativeW = savedDisplayW;
        int nativeH = savedDisplayH;
        savedMainFbo = null;

        if (mainFbo != null) {
            ((MinecraftFramebufferAccessor) mc).rtconfig$setFramebuffer(mainFbo);
        }
        if (nativeW > 0 && nativeH > 0) {
            mc.displayWidth = nativeW;
            mc.displayHeight = nativeH;
        }
        if (mainFbo == null || worldFbo == null || nativeW <= 0 || nativeH <= 0) {
            return;
        }

        runReconstructionPipeline(mainFbo, nativeW, nativeH, shouldIncludeHud(mc));
        updateFpsCounters(false);
    }

    /**
     * Called right before GuiIngame.renderGameOverlay when Upscale HUD is enabled.
     * Copies the unsharpened world frame into hudFbo (internalW x internalH), clears depth/stencil,
     * and swaps mc.framebufferMc while keeping mc.displayWidth/Height native so ScaledResolution stays exact.
     */
    public static void onRenderHudHead(Minecraft mc) {
        if (hudPassActive || !pendingFinalPostProcess || mc == null) return;
        Framebuffer mainFbo = mc.getFramebuffer();
        if (mainFbo == null || hudFbo == null || !shadersReady || !RTConfigOptimizationConfig.isUpscalerActive()) {
            pendingFinalPostProcess = false;
            return;
        }
        int nativeW = mc.displayWidth;
        int nativeH = mc.displayHeight;
        if (nativeW < 128 || nativeH < 128) {
            pendingFinalPostProcess = false;
            return;
        }
        if (!shouldIncludeHud(mc)) {
            runDeferredPostProcess(mainFbo, mainFbo, nativeW, nativeH);
            pendingFinalPostProcess = false;
            return;
        }

        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean wasStencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        boolean matricesPushed = false;
        try {
            if (wasScissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if (wasStencil) GL11.glDisable(GL11.GL_STENCIL_TEST);
            beginFullscreenState(hudFbo.framebufferWidth, hudFbo.framebufferHeight);
            matricesPushed = true;
            hudFbo.bindFramebuffer(false);
            GL20.glUseProgram(0);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.bindTexture(mainFbo.framebufferTexture);
            int prevMinFilter = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER);
            try {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                blitFramebufferColor(mainFbo, hudFbo.framebufferWidth, hudFbo.framebufferHeight);
            } finally {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, prevMinFilter);
            }
        } catch (Throwable ignored) {
            pendingFinalPostProcess = false;
            return;
        } finally {
            if (matricesPushed) {
                try {
                    endFullscreenState();
                } catch (Throwable ignored) {
                }
            }
            GL20.glUseProgram(prevProgram);
            if (wasScissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
            if (wasStencil) GL11.glEnable(GL11.GL_STENCIL_TEST);
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.enableAlpha();
            RTConfigShaderCompat.syncGlStateAfterAttribPop();
        }

        savedHudMainFbo = mainFbo;
        savedHudNativeW = nativeW;
        savedHudNativeH = nativeH;

        ((MinecraftFramebufferAccessor) mc).rtconfig$setFramebuffer(hudFbo);
        hudFbo.bindFramebuffer(true);
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_STENCIL_BUFFER_BIT);
        hudPassActive = true;
    }

    /**
     * Called right after GuiIngame.renderGameOverlay and OneConfig HUDs finish drawing.
     * Restores the native framebuffer and runs a single FXAA + CAS upscale pass across world + HUD.
     */
    public static void onRenderHudTail(Minecraft mc) {
        if (!hudPassActive || mc == null) return;
        hudPassActive = false;
        pendingFinalPostProcess = false;

        Framebuffer mainFbo = savedHudMainFbo;
        int nativeW = savedHudNativeW;
        int nativeH = savedHudNativeH;
        savedHudMainFbo = null;

        if (mainFbo != null) {
            ((MinecraftFramebufferAccessor) mc).rtconfig$setFramebuffer(mainFbo);
        }
        if (mainFbo == null || hudFbo == null || nativeW <= 0 || nativeH <= 0) {
            return;
        }
        runDeferredPostProcess(hudFbo, mainFbo, nativeW, nativeH);
    }

    private static void blitFramebufferColor(Framebuffer src, int dstW, int dstH) {
        GlStateManager.bindTexture(src.framebufferTexture);
        unbindArrayBufferSafe();
        float uMax = uvMaxX(src);
        float vMax = uvMaxY(src);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0.0f, 0.0f);
        GL11.glVertex2f(0.0f, 0.0f);
        GL11.glTexCoord2f(uMax, 0.0f);
        GL11.glVertex2f(dstW, 0.0f);
        GL11.glTexCoord2f(uMax, vMax);
        GL11.glVertex2f(dstW, dstH);
        GL11.glTexCoord2f(0.0f, vMax);
        GL11.glVertex2f(0.0f, dstH);
        GL11.glEnd();
    }

    private static void runDeferredPostProcess(Framebuffer srcFbo, Framebuffer dstFbo, int nativeW, int nativeH) {
        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean wasStencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        boolean matricesPushed = false;
        try {
            if (wasScissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if (wasStencil) GL11.glDisable(GL11.GL_STENCIL_TEST);
            beginFullscreenState(nativeW, nativeH);
            matricesPushed = true;
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);

            Framebuffer sharpenSrc = srcFbo;
            if (RTConfigOptimizationConfig.upscalerFxaaEnabled) {
                tempFbo.bindFramebuffer(false);
                GL20.glUseProgram(fxaaProgram);
                GlStateManager.bindTexture(srcFbo.framebufferTexture);
                GL20.glUniform1i(GL20.glGetUniformLocation(fxaaProgram, "uTex"), 0);
                GL20.glUniform2f(GL20.glGetUniformLocation(fxaaProgram, "uUvMax"), uvMaxX(srcFbo), uvMaxY(srcFbo));
                GL20.glUniform2f(GL20.glGetUniformLocation(fxaaProgram, "uTexel"),
                        1.0f / Math.max(1f, srcFbo.framebufferTextureWidth),
                        1.0f / Math.max(1f, srcFbo.framebufferTextureHeight));
                drawFullscreenQuad(nativeW, nativeH);
                sharpenSrc = tempFbo;
            }

            if (sharpenSrc == dstFbo) {
                tempFbo.bindFramebuffer(false);
                GL20.glUseProgram(casProgram);
                GlStateManager.bindTexture(sharpenSrc.framebufferTexture);
                GL20.glUniform1i(GL20.glGetUniformLocation(casProgram, "uTex"), 0);
                GL20.glUniform2f(GL20.glGetUniformLocation(casProgram, "uUvMax"), uvMaxX(sharpenSrc), uvMaxY(sharpenSrc));
                GL20.glUniform2f(GL20.glGetUniformLocation(casProgram, "uTexel"),
                        1.0f / Math.max(1f, sharpenSrc.framebufferTextureWidth),
                        1.0f / Math.max(1f, sharpenSrc.framebufferTextureHeight));
                GL20.glUniform1f(GL20.glGetUniformLocation(casProgram, "uSharpness"),
                        Math.max(0.0f, Math.min(1.0f, RTConfigOptimizationConfig.upscalerSharpness / 100.0f)));
                drawFullscreenQuad(nativeW, nativeH);

                GL20.glUseProgram(0);
                dstFbo.bindFramebuffer(false);
                blitFramebufferColor(tempFbo, nativeW, nativeH);
            } else {
                dstFbo.bindFramebuffer(false);
                GL20.glUseProgram(casProgram);
                GlStateManager.bindTexture(sharpenSrc.framebufferTexture);
                GL20.glUniform1i(GL20.glGetUniformLocation(casProgram, "uTex"), 0);
                GL20.glUniform2f(GL20.glGetUniformLocation(casProgram, "uUvMax"), uvMaxX(sharpenSrc), uvMaxY(sharpenSrc));
                GL20.glUniform2f(GL20.glGetUniformLocation(casProgram, "uTexel"),
                        1.0f / Math.max(1f, sharpenSrc.framebufferTextureWidth),
                        1.0f / Math.max(1f, sharpenSrc.framebufferTextureHeight));
                GL20.glUniform1f(GL20.glGetUniformLocation(casProgram, "uSharpness"),
                        Math.max(0.0f, Math.min(1.0f, RTConfigOptimizationConfig.upscalerSharpness / 100.0f)));
                drawFullscreenQuad(nativeW, nativeH);
            }
        } catch (Throwable ignored) {
            shadersReady = false;
        } finally {
            if (matricesPushed) {
                try {
                    endFullscreenState();
                } catch (Throwable ignored) {
                }
            }
            GL20.glUseProgram(prevProgram);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            dstFbo.bindFramebuffer(true);
            GlStateManager.viewport(0, 0, nativeW, nativeH);
            if (wasScissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
            if (wasStencil) GL11.glEnable(GL11.GL_STENCIL_TEST);
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.enableAlpha();
            RTConfigShaderCompat.syncGlStateAfterAttribPop();
        }
    }

    private static void runReconstructionPipeline(Framebuffer mainFbo, int nativeW, int nativeH, boolean deferPostToHud) {
        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean matricesPushed = false;
        try {
            if (wasScissor) {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
            }
            beginFullscreenState(nativeW, nativeH);
            matricesPushed = true;

            Framebuffer histRead = historyPingPong ? historyFboB : historyFboA;
            Framebuffer histWrite = historyPingPong ? historyFboA : historyFboB;

            // Pass 1: Temporal accumulation -> histWrite (native resolution)
            histWrite.bindFramebuffer(false);
            GL20.glUseProgram(temporalProgram);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.bindTexture(worldFbo.framebufferTexture);
            GL20.glUniform1i(GL20.glGetUniformLocation(temporalProgram, "uCurrTex"), 0);

            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 1);
            GlStateManager.bindTexture(histRead.framebufferTexture);
            GL20.glUniform1i(GL20.glGetUniformLocation(temporalProgram, "uHistTex"), 1);

            GL20.glUniform2f(GL20.glGetUniformLocation(temporalProgram, "uCurrUvMax"), uvMaxX(worldFbo), uvMaxY(worldFbo));
            GL20.glUniform2f(GL20.glGetUniformLocation(temporalProgram, "uHistUvMax"), uvMaxX(histRead), uvMaxY(histRead));
            GL20.glUniform2f(GL20.glGetUniformLocation(temporalProgram, "uCurrTexel"),
                    1.0f / Math.max(1f, worldFbo.framebufferTextureWidth),
                    1.0f / Math.max(1f, worldFbo.framebufferTextureHeight));
            GL20.glUniform2f(GL20.glGetUniformLocation(temporalProgram, "uReprojShift"), lastCamShiftU, lastCamShiftV);
            GL20.glUniform1f(GL20.glGetUniformLocation(temporalProgram, "uBlendWeight"),
                    Math.max(0.0f, Math.min(0.90f, RTConfigOptimizationConfig.upscalerTemporalBlend / 100.0f)));
            GL20.glUniform1f(GL20.glGetUniformLocation(temporalProgram, "uGhostGuard"),
                    RTConfigOptimizationConfig.upscalerGhostGuard ? 1.0f : 0.0f);
            GL20.glUniform1f(GL20.glGetUniformLocation(temporalProgram, "uHasHistory"), hasHistory ? 1.0f : 0.0f);
            drawFullscreenQuad(nativeW, nativeH);

            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 1);
            GlStateManager.bindTexture(0);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);

            historyPingPong = !historyPingPong;
            hasHistory = true;

            boolean storeForFg = RTConfigOptimizationConfig.upscalerFrameGenEnabled;
            Framebuffer targetFbo;
            if (storeForFg) {
                Framebuffer swap = prevWorldFbo;
                prevWorldFbo = currWorldFbo;
                currWorldFbo = swap;
                hasPrevWorld = hasCurrWorld;
                hasCurrWorld = true;
                targetFbo = currWorldFbo;
            } else {
                hasPrevWorld = false;
                hasCurrWorld = false;
                skipNextSynth = true;
                targetFbo = mainFbo;
            }

            if (deferPostToHud) {
                // Keep world pre-FXAA/pre-CAS so a single pass runs over world + HUD in onRenderHudTail
                GL20.glUseProgram(0);
                targetFbo.bindFramebuffer(false);
                blitFramebufferColor(histWrite, nativeW, nativeH);
                if (storeForFg) {
                    mainFbo.bindFramebuffer(false);
                    blitFramebufferColor(currWorldFbo, nativeW, nativeH);
                }
                pendingFinalPostProcess = true;
            } else {
                // Pass 2: Optional FXAA -> tempFbo
                Framebuffer sharpenSrc = histWrite;
                if (RTConfigOptimizationConfig.upscalerFxaaEnabled) {
                    tempFbo.bindFramebuffer(false);
                    GL20.glUseProgram(fxaaProgram);
                    GlStateManager.bindTexture(histWrite.framebufferTexture);
                    GL20.glUniform1i(GL20.glGetUniformLocation(fxaaProgram, "uTex"), 0);
                    GL20.glUniform2f(GL20.glGetUniformLocation(fxaaProgram, "uUvMax"), uvMaxX(histWrite), uvMaxY(histWrite));
                    GL20.glUniform2f(GL20.glGetUniformLocation(fxaaProgram, "uTexel"),
                            1.0f / Math.max(1f, histWrite.framebufferTextureWidth),
                            1.0f / Math.max(1f, histWrite.framebufferTextureHeight));
                    drawFullscreenQuad(nativeW, nativeH);
                    sharpenSrc = tempFbo;
                }

                // Pass 3: Adaptive CAS sharpening -> currWorldFbo (if FG x2 enabled) or straight to mainFbo
                targetFbo.bindFramebuffer(false);
                GL20.glUseProgram(casProgram);
                GlStateManager.bindTexture(sharpenSrc.framebufferTexture);
                GL20.glUniform1i(GL20.glGetUniformLocation(casProgram, "uTex"), 0);
                GL20.glUniform2f(GL20.glGetUniformLocation(casProgram, "uUvMax"), uvMaxX(sharpenSrc), uvMaxY(sharpenSrc));
                GL20.glUniform2f(GL20.glGetUniformLocation(casProgram, "uTexel"),
                        1.0f / Math.max(1f, sharpenSrc.framebufferTextureWidth),
                        1.0f / Math.max(1f, sharpenSrc.framebufferTextureHeight));
                GL20.glUniform1f(GL20.glGetUniformLocation(casProgram, "uSharpness"),
                        Math.max(0.0f, Math.min(1.0f, RTConfigOptimizationConfig.upscalerSharpness / 100.0f)));
                drawFullscreenQuad(nativeW, nativeH);

                if (storeForFg) {
                    GL20.glUseProgram(0);
                    mainFbo.bindFramebuffer(false);
                    blitFramebufferColor(currWorldFbo, nativeW, nativeH);
                }
                pendingFinalPostProcess = false;
            }

        } catch (Throwable ignored) {
            shadersReady = false;
        } finally {
            if (matricesPushed) {
                try {
                    endFullscreenState();
                } catch (Throwable ignored) {
                }
            }
            GL20.glUseProgram(prevProgram);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 1);
            GlStateManager.bindTexture(0);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            mainFbo.bindFramebuffer(true);
            GlStateManager.viewport(0, 0, nativeW, nativeH);
            if (wasScissor) {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
            }
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.enableAlpha();
            RTConfigShaderCompat.syncGlStateAfterAttribPop();
        }
    }

    private static boolean renderSynthesizedFrame(Framebuffer mainFbo, int nativeW, int nativeH, float camShiftU, float camShiftV) {
        if (prevWorldFbo == null || currWorldFbo == null || frameGenProgram == 0) return false;
        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean matricesPushed = false;
        try {
            if (wasScissor) {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
            }
            beginFullscreenState(nativeW, nativeH);
            matricesPushed = true;
            mainFbo.bindFramebuffer(false);
            GL20.glUseProgram(frameGenProgram);

            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.bindTexture(prevWorldFbo.framebufferTexture);
            GL20.glUniform1i(GL20.glGetUniformLocation(frameGenProgram, "uPrevTex"), 0);

            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 1);
            GlStateManager.bindTexture(currWorldFbo.framebufferTexture);
            GL20.glUniform1i(GL20.glGetUniformLocation(frameGenProgram, "uCurrTex"), 1);

            GL20.glUniform2f(GL20.glGetUniformLocation(frameGenProgram, "uPrevUvMax"), uvMaxX(prevWorldFbo), uvMaxY(prevWorldFbo));
            GL20.glUniform2f(GL20.glGetUniformLocation(frameGenProgram, "uCurrUvMax"), uvMaxX(currWorldFbo), uvMaxY(currWorldFbo));
            GL20.glUniform2f(GL20.glGetUniformLocation(frameGenProgram, "uTexel"),
                    1.0f / Math.max(1f, currWorldFbo.framebufferTextureWidth),
                    1.0f / Math.max(1f, currWorldFbo.framebufferTextureHeight));
            GL20.glUniform2f(GL20.glGetUniformLocation(frameGenProgram, "uCamShift"), camShiftU, camShiftV);
            drawFullscreenQuad(nativeW, nativeH);
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (matricesPushed) {
                try {
                    endFullscreenState();
                } catch (Throwable ignored) {
                }
            }
            GL20.glUseProgram(prevProgram);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 1);
            GlStateManager.bindTexture(0);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            mainFbo.bindFramebuffer(true);
            GlStateManager.viewport(0, 0, nativeW, nativeH);
            if (wasScissor) {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
            }
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.enableAlpha();
            RTConfigShaderCompat.syncGlStateAfterAttribPop();
        }
    }
}
