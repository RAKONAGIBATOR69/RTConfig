package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.KeyBind;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.gui.RTConfigOverlayRenderer;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.utils.Notifications;

/**
 * Simplified 3-tier FPS & Network Optimization Suite (Low / Average / Performance)
 * plus Low Fire visuals, live Profiler HUD, and OptiFine coordination.
 */
public class RTConfigOptimizationConfig extends Config {
    private static RTConfigOptimizationConfig INSTANCE;

    public static final int LEVEL_LOW = 0;
    public static final int LEVEL_AVERAGE = 1;
    public static final int LEVEL_PERFORMANCE = 2;

    @Switch(
            name = "Master Switch",
            description = "Global toggle for all frame-rate, culling, and render optimizations.",
            category = "Performance",
            subcategory = "Performance"
    )
    public static boolean optimizationsEnabled = true;

    @Dropdown(
            name = "Optimization Level",
            description = "Choose Low (gentle smoothing), Average (balanced culling & anti-stutter), or Performance (maximum FPS).",
            category = "Performance",
            subcategory = "Performance",
            options = {"Low", "Average", "Performance"}
    )
    public static int optimizationLevel = LEVEL_AVERAGE;

    @Switch(
            name = "Profiler HUD",
            description = "Show live FPS, 1% Low, frame time, CPU/GPU load, and chunk update monitor on screen.",
            category = "Performance",
            subcategory = "Profiler"
    )
    public static boolean profilerOverlayEnabled = false;

    @Switch(
            name = "Frame Graph",
            description = "Display a live frame-time sparkline inside the Profiler HUD.",
            category = "Performance",
            subcategory = "Profiler"
    )
    public static boolean profilerShowGraph = true;

    @Switch(
            name = "OptiFine Sync",
            description = "Automatically coordinate chunk & render optimizations with OptiFine Fast Render and Shaders.",
            category = "Performance",
            subcategory = "Advanced",
            size = 2
    )
    public static boolean optifineCompatMode = true;

    @Button(
            name = "Clear RAM",
            description = "Run JVM cleanup and purge temporary UI caches immediately.",
            text = "Clean Now",
            category = "Performance",
            subcategory = "Advanced",
            size = 2
    )
    public void clearMemoryNow() {
        RTConfigOverlayRenderer.clearCaches();
        System.gc();
        Notifications.INSTANCE.send(
                RTConfigI18n.isRussian() ? "Память очищена" : "Memory Cleaned",
                RTConfigI18n.isRussian() ? "Сборка мусора и сброс кэша выполнены." : "JVM garbage collection and cache flush complete."
        );
    }

    public static final int PRESET_NATIVE_AA = 0;
    public static final int PRESET_ULTRA_QUALITY = 1;
    public static final int PRESET_QUALITY = 2;
    public static final int PRESET_BALANCED = 3;
    public static final int PRESET_PERFORMANCE = 4;
    public static final int PRESET_CUSTOM = 5;

    @Switch(
            name = "Upscaler",
            description = "Render 3D gameplay at lower resolution with temporal upscaling, FXAA, sharpening, and optional FG x2 while keeping menus native.",
            category = "Upscaler",
            subcategory = "General",
            size = 2
    )
    public static boolean upscalerEnabled = false;

    @Switch(
            name = "Upscale HUD",
            description = "Also process and upscale the in-game HUD together with the world (menus stay native).",
            category = "Upscaler",
            subcategory = "General",
            size = 2
    )
    public static boolean upscalerIncludeHud = true;

    @Dropdown(
            name = "Preset",
            description = "Choose an upscaling quality preset or Custom to pick an exact render scale.",
            category = "Upscaler",
            subcategory = "General",
            options = {"Native AA", "Ultra Quality", "Quality", "Balanced", "Performance", "Custom"}
    )
    public static int upscalerPreset = PRESET_QUALITY;

    @Slider(
            name = "Render Scale",
            description = "Internal 3D world resolution percentage when Preset is set to Custom.",
            category = "Upscaler",
            subcategory = "General",
            min = 40f,
            max = 100f,
            step = 1
    )
    public static float upscalerCustomScale = 67f;

    @KeyBind(
            name = "Toggle Hotkey",
            description = "Quickly toggle the upscaler in-game for instant before/after comparison (default: Alt + U).",
            category = "Upscaler",
            subcategory = "General",
            size = 2
    )
    public static OneKeyBind upscalerToggleKeyBind = new OneKeyBind(UKeyboard.KEY_LMENU, UKeyboard.KEY_U);

    @Slider(
            name = "Sharpness",
            description = "Adaptive CAS/RCAS sharpening strength applied to the upscaled world frame.",
            category = "Upscaler",
            subcategory = "Image Quality",
            min = 0f,
            max = 100f,
            step = 1
    )
    public static float upscalerSharpness = 45f;

    @Switch(
            name = "FXAA",
            description = "Apply lightweight edge smoothing before sharpening to reduce jagged block edges.",
            category = "Upscaler",
            subcategory = "Image Quality"
    )
    public static boolean upscalerFxaaEnabled = true;

    @Slider(
            name = "Temporal Blend",
            description = "Amount of previous-frame detail accumulated for stability (lower reduces motion blur).",
            category = "Upscaler",
            subcategory = "Image Quality",
            min = 0f,
            max = 90f,
            step = 1
    )
    public static float upscalerTemporalBlend = 68f;

    @Switch(
            name = "Ghost Guard",
            description = "Clamp accumulated history to local 3x3 neighborhood colors to prevent trails behind players and particles.",
            category = "Upscaler",
            subcategory = "Image Quality"
    )
    public static boolean upscalerGhostGuard = true;

    @Switch(
            name = "Frame Gen x2",
            description = "Alternate real and motion-warped intermediate world frames to double output smoothness in regular gameplay.",
            category = "Upscaler",
            subcategory = "Frame Generation"
    )
    public static boolean upscalerFrameGenEnabled = false;

    @Switch(
            name = "Motion Reset",
            description = "Automatically skip frame synthesis during rapid camera turns, teleports, or open screens to avoid tearing.",
            category = "Upscaler",
            subcategory = "Frame Generation"
    )
    public static boolean upscalerMotionReset = true;

    public RTConfigOptimizationConfig() {
        super(new Mod("Optimizer", ModType.UTIL_QOL, SVGs.FADERS_HORIZONTAL_BOLD.filePath), "rtconfig_optimizer.json");
        initialize();
        addDependency("optimizationLevel", "optimizationsEnabled");
        addDependency("profilerShowGraph", "profilerOverlayEnabled");
        addDependency("optifineCompatMode", "optimizationsEnabled");
        addDependency("upscalerIncludeHud", "upscalerEnabled");
        addDependency("upscalerPreset", "upscalerEnabled");
        addDependency("upscalerCustomScale", "upscalerEnabled");
        addDependency("upscalerSharpness", "upscalerEnabled");
        addDependency("upscalerFxaaEnabled", "upscalerEnabled");
        addDependency("upscalerTemporalBlend", "upscalerEnabled");
        addDependency("upscalerGhostGuard", "upscalerEnabled");
        addDependency("upscalerFrameGenEnabled", "upscalerEnabled");
        addDependency("upscalerMotionReset", "upscalerEnabled");
        INSTANCE = this;
    }

    public static boolean isUpscalerActive() {
        RTConfigOptimizationConfig cfg = getInstance();
        return cfg.enabled && upscalerEnabled;
    }

    public static float getUpscalerScale() {
        switch (upscalerPreset) {
            case PRESET_NATIVE_AA:
                return 1.00f;
            case PRESET_ULTRA_QUALITY:
                return 0.80f;
            case PRESET_QUALITY:
                return 0.67f;
            case PRESET_BALANCED:
                return 0.58f;
            case PRESET_PERFORMANCE:
                return 0.50f;
            case PRESET_CUSTOM:
            default:
                return Math.max(0.40f, Math.min(1.00f, upscalerCustomScale / 100.0f));
        }
    }

    public static String getUpscalerPresetName() {
        boolean ru = RTConfigI18n.isRussian();
        switch (upscalerPreset) {
            case PRESET_NATIVE_AA:
                return ru ? "Натив AA" : "Native AA";
            case PRESET_ULTRA_QUALITY:
                return ru ? "Ультра" : "Ultra Quality";
            case PRESET_QUALITY:
                return ru ? "Качество" : "Quality";
            case PRESET_BALANCED:
                return ru ? "Баланс" : "Balanced";
            case PRESET_PERFORMANCE:
                return ru ? "Производ." : "Performance";
            case PRESET_CUSTOM:
            default:
                return ru ? "Свой" : "Custom";
        }
    }

    public static boolean isActive() {
        RTConfigOptimizationConfig cfg = getInstance();
        return cfg.enabled && optimizationsEnabled;
    }

    public static int getEffectiveLevel() {
        int lvl = optimizationLevel;
        if (lvl < LEVEL_LOW) return LEVEL_LOW;
        if (lvl > LEVEL_PERFORMANCE) return LEVEL_PERFORMANCE;
        return lvl;
    }

    public static boolean isLowSpecMode() {
        return isActive() && getEffectiveLevel() >= LEVEL_PERFORMANCE;
    }

    public static boolean isUnfocusedFpsEnabled() {
        return isActive();
    }

    public static int getUnfocusedFpsLimit() {
        int lvl = getEffectiveLevel();
        if (lvl >= LEVEL_PERFORMANCE) return 10;
        if (lvl == LEVEL_AVERAGE) return 15;
        return 30;
    }

    public static boolean isEntityCulling() {
        return isActive() && getEffectiveLevel() >= LEVEL_AVERAGE;
    }

    public static double getMaxEntityDistance() {
        int lvl = getEffectiveLevel();
        if (lvl >= LEVEL_PERFORMANCE) return 32.0;
        if (lvl == LEVEL_AVERAGE) return 56.0;
        return 96.0;
    }

    public static boolean isCullPlayers() {
        return isActive() && getEffectiveLevel() >= LEVEL_PERFORMANCE;
    }

    public static boolean isItemCulling() {
        return isActive() && getEffectiveLevel() >= LEVEL_AVERAGE;
    }

    public static boolean isDisableEntityShadows() {
        return isActive() && getEffectiveLevel() >= LEVEL_PERFORMANCE;
    }

    public static boolean isHideXpOrbs() {
        return false;
    }

    public static boolean isHideArmorStands() {
        return false;
    }

    public static boolean isParticleLimit() {
        return isActive();
    }

    public static int getMaxParticles() {
        int lvl = getEffectiveLevel();
        if (lvl >= LEVEL_PERFORMANCE) return 220;
        if (lvl == LEVEL_AVERAGE) return 600;
        return 1200;
    }

    public static boolean isDisableBreakParticles() {
        return isActive() && getEffectiveLevel() >= LEVEL_PERFORMANCE;
    }

    public static boolean isDisableEnchantGlint() {
        return false;
    }

    public static boolean isDisableVignette() {
        return isActive() && getEffectiveLevel() >= LEVEL_AVERAGE;
    }

    public static boolean isDisablePortalOverlay() {
        return isActive() && getEffectiveLevel() >= LEVEL_AVERAGE;
    }

    public static boolean isHideWeather() {
        return isActive() && getEffectiveLevel() >= LEVEL_PERFORMANCE;
    }

    public static boolean isAutoMemoryTrim() {
        return isActive() && getEffectiveLevel() >= LEVEL_PERFORMANCE;
    }

    public static boolean isNetworkPingOpt() {
        return isActive();
    }

    public static boolean isServerStutterFix() {
        return isActive();
    }

    public static boolean isMicroFreezeOpt() {
        return isActive();
    }

    public static boolean isBurstLimiter() {
        return isActive() && getEffectiveLevel() >= LEVEL_AVERAGE;
    }

    public static boolean isReduceSpellParticles() {
        return isActive() && getEffectiveLevel() >= LEVEL_AVERAGE;
    }

    public static boolean isEntitySpikeGuard() {
        return isActive() && getEffectiveLevel() >= LEVEL_AVERAGE;
    }

    public static boolean isSmartFpsBoost() {
        return isActive();
    }

    public static boolean isTileCulling() {
        return isActive() && getEffectiveLevel() >= LEVEL_AVERAGE;
    }

    public static double getMaxTileDistance() {
        int lvl = getEffectiveLevel();
        if (lvl >= LEVEL_PERFORMANCE) return 28.0;
        if (lvl == LEVEL_AVERAGE) return 48.0;
        return 96.0;
    }

    public static boolean isLazyChunkThrottle() {
        return isActive() && getEffectiveLevel() >= LEVEL_AVERAGE;
    }

    public static RTConfigOptimizationConfig getInstance() {
        return INSTANCE == null ? (INSTANCE = new RTConfigOptimizationConfig()) : INSTANCE;
    }
}
