package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Locale;

/**
 * RTConfig Performance Engine & Live Profiler (1.8.9 Forge):
 * - Measures real FPS, Frame Time (ms), 1% Low FPS, Chunk Update (ms), CPU load %, and Render/GPU load %
 * - Detects OptiFine safely without reflection overhead per frame
 * - Dynamically throttles chunk upload bursts & renders an optional sleek glass Profiler HUD
 */
public final class RTConfigPerformanceEngine {
    private static final int SAMPLE_CAPACITY = 120;
    private static final float[] FRAME_HISTORY_MS = new float[SAMPLE_CAPACITY];
    private static final float[] SORT_SCRATCH = new float[SAMPLE_CAPACITY];
    private static int historyIndex = 0;
    private static int historyCount = 0;

    private static long lastFrameStartNs = 0L;
    private static long renderPassStartNs = 0L;
    private static float smoothedFrameMs = 16.67f;
    private static float smoothedRenderMs = 4.0f;
    private static float smoothedChunkMs = 0.0f;
    private static long lastChunkRebuildTimestampMs = 0L;

    private static int cachedOnePercentLowFps = 60;
    private static float cachedCpuLoadPct = 0f;
    private static long lastSlowMetricsMs = 0L;
    private static OperatingSystemMXBean osBean = null;
    private static Method processCpuLoadMethod = null;
    private static boolean cpuProbeInitialized = false;

    private static boolean optifineChecked = false;
    private static boolean optifinePresent = false;
    private static Method ofIsFastRenderMethod = null;
    private static Method ofIsShadersMethod = null;
    private static boolean cachedOptifineFastRender = false;
    private static boolean cachedOptifineShaders = false;
    private static long lastOptifinePollMs = 0L;

    private RTConfigPerformanceEngine() {
    }

    public static void onRenderTickStart() {
        long now = System.nanoTime();
        renderPassStartNs = now;
        if (lastFrameStartNs != 0L) {
            long deltaNs = now - lastFrameStartNs;
            if (deltaNs > 100_000L && deltaNs < 2_000_000_000L) {
                float ms = deltaNs / 1_000_000.0f;
                smoothedFrameMs = smoothedFrameMs * 0.86f + ms * 0.14f;
                FRAME_HISTORY_MS[historyIndex] = ms;
                historyIndex = (historyIndex + 1) % SAMPLE_CAPACITY;
                if (historyCount < SAMPLE_CAPACITY) {
                    historyCount++;
                }
            }
        }
        lastFrameStartNs = now;
    }

    public static void onRenderTickEnd() {
        if (renderPassStartNs == 0L) return;
        long elapsedNs = System.nanoTime() - renderPassStartNs;
        if (elapsedNs > 0L && elapsedNs < 1_000_000_000L) {
            float renderMs = elapsedNs / 1_000_000.0f;
            smoothedRenderMs = smoothedRenderMs * 0.85f + renderMs * 0.15f;
        }
    }

    public static void recordChunkRebuildNs(long durationNs) {
        if (durationNs <= 0L || durationNs > 1_000_000_000L) return;
        float ms = durationNs / 1_000_000.0f;
        long now = System.currentTimeMillis();
        if (now - lastChunkRebuildTimestampMs > 1200L) {
            smoothedChunkMs = ms;
        } else {
            smoothedChunkMs = smoothedChunkMs * 0.72f + ms * 0.28f;
        }
        lastChunkRebuildTimestampMs = now;
    }

    public static boolean shouldThrottleChunkUploads() {
        if (!RTConfigOptimizationConfig.isActive()) return false;
        if (RTConfigOptimizationConfig.optifineCompatMode && isOptiFineFastRenderActive()) {
            return false;
        }
        if (RTConfigOptimizationConfig.isLazyChunkThrottle()) {
            return true;
        }
        return RTConfigOptimizationConfig.isSmartFpsBoost() && smoothedFrameMs > 18.0f;
    }

    public static boolean isSmartSpikeGuardActive() {
        return RTConfigOptimizationConfig.isSmartFpsBoost()
                && (smoothedFrameMs > 22.0f || cachedOnePercentLowFps < 35);
    }

    public static boolean isOptiFinePresent() {
        initOptiFineProbe();
        return optifinePresent;
    }

    public static boolean isOptiFineFastRenderActive() {
        pollOptiFineFlags();
        return cachedOptifineFastRender;
    }

    public static boolean isOptiFineShadersActive() {
        pollOptiFineFlags();
        return cachedOptifineShaders;
    }

    private static void initOptiFineProbe() {
        if (optifineChecked) return;
        optifineChecked = true;
        try {
            Class<?> cfgCls = Class.forName("Config");
            optifinePresent = true;
            try {
                ofIsFastRenderMethod = cfgCls.getMethod("isFastRender");
            } catch (Throwable ignored) {
            }
            try {
                ofIsShadersMethod = cfgCls.getMethod("isShaders");
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
            optifinePresent = false;
        }
    }

    private static void pollOptiFineFlags() {
        initOptiFineProbe();
        if (!optifinePresent) return;
        long now = System.currentTimeMillis();
        if (now - lastOptifinePollMs < 1000L) return;
        lastOptifinePollMs = now;
        try {
            if (ofIsFastRenderMethod != null) {
                Object res = ofIsFastRenderMethod.invoke(null);
                cachedOptifineFastRender = Boolean.TRUE.equals(res);
            }
            if (ofIsShadersMethod != null) {
                Object res = ofIsShadersMethod.invoke(null);
                cachedOptifineShaders = Boolean.TRUE.equals(res);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void refreshSlowMetricsIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - lastSlowMetricsMs < 400L) return;
        lastSlowMetricsMs = now;

        // 1% Low FPS from slowest 1% of recent frames
        if (historyCount > 0) {
            System.arraycopy(FRAME_HISTORY_MS, 0, SORT_SCRATCH, 0, historyCount);
            Arrays.sort(SORT_SCRATCH, 0, historyCount);
            int p99Idx = Math.min(historyCount - 1, Math.max(0, (int) Math.floor(historyCount * 0.99)));
            float slowMs = Math.max(0.5f, SORT_SCRATCH[p99Idx]);
            cachedOnePercentLowFps = Math.max(1, Math.round(1000.0f / slowMs));
        }

        // Decay chunk time smoothly when idle
        if (now - lastChunkRebuildTimestampMs > 1500L) {
            smoothedChunkMs *= 0.6f;
            if (smoothedChunkMs < 0.05f) smoothedChunkMs = 0f;
        }

        // Process CPU load via OperatingSystemMXBean
        if (!cpuProbeInitialized) {
            cpuProbeInitialized = true;
            try {
                osBean = ManagementFactory.getOperatingSystemMXBean();
                if (osBean != null) {
                    try {
                        Method m = osBean.getClass().getMethod("getProcessCpuLoad");
                        m.setAccessible(true);
                        processCpuLoadMethod = m;
                    } catch (Throwable ignored) {
                        for (Class<?> itf : osBean.getClass().getInterfaces()) {
                            try {
                                Method m = itf.getMethod("getProcessCpuLoad");
                                m.setAccessible(true);
                                processCpuLoadMethod = m;
                                break;
                            } catch (Throwable ignored2) {
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        if (processCpuLoadMethod != null && osBean != null) {
            try {
                Object val = processCpuLoadMethod.invoke(osBean);
                if (val instanceof Number) {
                    double d = ((Number) val).doubleValue();
                    if (d >= 0.0 && !Double.isNaN(d)) {
                        cachedCpuLoadPct = Math.max(0f, Math.min(100f, (float) (d * 100.0)));
                    }
                }
            } catch (Throwable ignored) {
            }
        } else if (osBean != null) {
            double avg = osBean.getSystemLoadAverage();
            if (avg >= 0.0) {
                int cores = Math.max(1, Runtime.getRuntime().availableProcessors());
                cachedCpuLoadPct = Math.max(0f, Math.min(100f, (float) ((avg / cores) * 100.0)));
            }
        }
    }

    public static float getFrameTimeMs() {
        return Math.max(0.1f, smoothedFrameMs);
    }

    public static int getOnePercentLowFps() {
        refreshSlowMetricsIfNeeded();
        return cachedOnePercentLowFps;
    }

    public static float getCpuLoadPct() {
        refreshSlowMetricsIfNeeded();
        return cachedCpuLoadPct;
    }

    public static float getGpuRenderLoadPct() {
        float frameMs = Math.max(0.5f, smoothedFrameMs);
        return Math.max(1f, Math.min(100f, (smoothedRenderMs / frameMs) * 100.0f));
    }

    public static float getChunkUpdateMs() {
        refreshSlowMetricsIfNeeded();
        return Math.max(0f, smoothedChunkMs);
    }

    public static void renderProfilerOverlay(ScaledResolution sr) {
        if (sr == null) return;
        RTConfigOptimizationConfig cfg = RTConfigOptimizationConfig.getInstance();
        if (!cfg.enabled || !RTConfigOptimizationConfig.profilerOverlayEnabled) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.gameSettings == null || mc.gameSettings.hideGUI) return;
        if (mc.currentScreen != null) return;

        refreshSlowMetricsIfNeeded();

        final int fps = Math.max(Minecraft.getDebugFPS(), Math.round(1000.0f / Math.max(0.5f, smoothedFrameMs)));
        final int low1 = cachedOnePercentLowFps;
        final float frameMs = getFrameTimeMs();
        final float chunkMs = getChunkUpdateMs();
        final int cpuPct = Math.round(cachedCpuLoadPct);
        final int gpuPct = Math.round(getGpuRenderLoadPct());
        final boolean showGraph = RTConfigOptimizationConfig.profilerShowGraph;
        final boolean ru = RTConfigI18n.isRussian();
        final boolean ofFound = isOptiFinePresent();
        final boolean upscalerOn = RTConfigUpscalerEngine.isEffectivelyRunning();
        final boolean fgOn = upscalerOn && RTConfigOptimizationConfig.upscalerFrameGenEnabled;
        final int realFps = RTConfigUpscalerEngine.getReportedRealFps();
        final int outFps = RTConfigUpscalerEngine.getReportedOutFps();
        final int displayFps = (fgOn && outFps > 0) ? outFps : fps;

        final float x = 10f;
        final float y = 10f;
        final float w = 158f;
        final float extraRow = upscalerOn ? 11f : 0f;
        final float h = (showGraph ? 96f : 72f) + extraRow;
        final float r = 7f;

        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        try {
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();

                int bgFill = prof.lightSurface ? 0xE6F1F5F9 : 0xDE12141A;
                int borderCol = prof.lightSurface ? 0xFFCBD5E1 : 0xFF282C38;
                nvg.drawRoundedRect(vg, x, y, w, h, bgFill, r);
                nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, borderCol, r, 1.0f);

                int labelCol = prof.lightSurface ? 0xFF475569 : 0xFF94A3B8;
                int valCol = prof.lightSurface ? 0xFF0F172A : 0xFFF8FAFC;
                int accentCol = RTConfigTheme.withAlpha(prof.primary, 255);

                String header = ofFound ? "PROFILER · OF" : (ru ? "ПРОФАЙЛЕР" : "PROFILER");
                nvg.drawText(vg, header, x + 9f, y + 11.5f, accentCol, 7.6f, Fonts.BOLD);
                String fpsLabel = fgOn ? (displayFps + " OUT") : (displayFps + " FPS");
                nvg.drawText(vg, fpsLabel, x + w - 9f - nvg.getTextWidth(vg, fpsLabel, 8.8f, Fonts.BOLD),
                        y + 11.5f, valCol, 8.8f, Fonts.BOLD);

                drawMetricRow(nvg, vg, x + 9f, y + 25f, w - 18f,
                        ru ? "1% Мин" : "1% Low", low1 + " FPS", labelCol, valCol);
                drawMetricRow(nvg, vg, x + 9f, y + 36f, w - 18f,
                        ru ? "Кадр" : "Frame", String.format(Locale.US, "%.1f ms", frameMs), labelCol, valCol);
                drawMetricRow(nvg, vg, x + 9f, y + 47f, w - 18f,
                        ru ? "Чанк" : "Chunk", String.format(Locale.US, "%.1f ms", chunkMs), labelCol, valCol);
                drawMetricRow(nvg, vg, x + 9f, y + 58f, w - 18f,
                        "CPU / GPU", cpuPct + "% / " + gpuPct + "%", labelCol, valCol);

                if (upscalerOn) {
                    int scalePct = Math.round(RTConfigOptimizationConfig.getUpscalerScale() * 100f);
                    String upVal = fgOn
                            ? (scalePct + "% · " + realFps + "→" + outFps)
                            : (scalePct + "% · " + RTConfigOptimizationConfig.getUpscalerPresetName());
                    drawMetricRow(nvg, vg, x + 9f, y + 69f, w - 18f,
                            ru ? "Апскейл" : "Upscaler", upVal, labelCol, valCol);
                }

                if (showGraph && historyCount > 1) {
                    float gx = x + 9f;
                    float gy = y + 70f + extraRow;
                    float gw = w - 18f;
                    float gh = 19f;
                    nvg.drawRoundedRect(vg, gx, gy, gw, gh, RTConfigTheme.withAlpha(0xFF000000, 72), 3.0f);
                    int bars = Math.min(32, historyCount);
                    float bw = Math.max(1.5f, (gw - 4f) / bars);
                    for (int i = 0; i < bars; i++) {
                        int idx = (historyIndex - bars + i + SAMPLE_CAPACITY) % SAMPLE_CAPACITY;
                        float ms = FRAME_HISTORY_MS[idx];
                        float norm = Math.max(0.12f, Math.min(1.0f, ms / 34.0f));
                        float bh = Math.max(2f, norm * (gh - 4f));
                        int barCol = ms > 24f ? 0xFFEF4444 : (ms > 16.8f ? 0xFFFACC15 : prof.primary);
                        nvg.drawRoundedRect(vg, gx + 2f + i * bw, gy + gh - 2f - bh, Math.max(1.2f, bw - 0.8f), bh,
                                RTConfigTheme.withAlpha(barCol, 220), 0.8f);
                    }
                }
            });
        } finally {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(prevTex == 0 ? 1 : 0);
            GlStateManager.bindTexture(prevTex);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.enableAlpha();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static void drawMetricRow(NanoVGHelper nvg, long vg, float x, float y, float w,
                                      String label, String value, int labelCol, int valCol) {
        nvg.drawText(vg, label, x, y, labelCol, 7.6f, Fonts.MEDIUM);
        float vw = nvg.getTextWidth(vg, value, 7.8f, Fonts.SEMIBOLD);
        nvg.drawText(vg, value, x + w - vw, y, valCol, 7.8f, Fonts.SEMIBOLD);
    }
}
