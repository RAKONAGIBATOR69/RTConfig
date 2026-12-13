package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.gui.RTConfigOverlayRenderer;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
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
            name = "Low Fire",
            description = "Lower first-person flames while burning so PvP visibility stays clear.",
            category = "Performance",
            subcategory = "World"
    )
    public static boolean lowFireEnabled = true;

    @Slider(
            name = "Fire Offset",
            description = "Vertical height offset for first-person fire (negative lowers the flame).",
            category = "Performance",
            subcategory = "World",
            min = -0.50f,
            max = 0.0f
    )
    public static float fireHeightOffset = -0.30f;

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
            subcategory = "Advanced"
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

    public RTConfigOptimizationConfig() {
        super(new Mod("Optimizer", ModType.UTIL_QOL, SVGs.FADERS_HORIZONTAL_BOLD.filePath), "rtconfig_optimizer.json");
        initialize();
        addDependency("optimizationLevel", "optimizationsEnabled");
        addDependency("lowFireEnabled", "optimizationsEnabled");
        addDependency("fireHeightOffset", () -> optimizationsEnabled && lowFireEnabled);
        addDependency("profilerShowGraph", "profilerOverlayEnabled");
        addDependency("optifineCompatMode", "optimizationsEnabled");
        INSTANCE = this;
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
