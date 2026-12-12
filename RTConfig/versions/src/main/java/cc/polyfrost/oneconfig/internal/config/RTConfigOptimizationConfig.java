package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.gui.RTConfigOverlayRenderer;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.utils.Notifications;

/**
 * Badlion-style FPS optimization suite where every optimization module
 * can be toggled on/off globally or individually.
 */
public class RTConfigOptimizationConfig extends Config {
    private static RTConfigOptimizationConfig INSTANCE;

    @Switch(
            name = "Master Switch",
            description = "Global toggle for all frame-rate, culling, and render optimizations.",
            category = "Performance",
            subcategory = "Entities"
    )
    public static boolean optimizationsEnabled = true;

    @Switch(
            name = "Background FPS",
            description = "Cap framerate automatically when Minecraft is minimized or in the background.",
            category = "Performance",
            subcategory = "Entities"
    )
    public static boolean unfocusedFpsEnabled = true;

    @Slider(
            name = "Max FPS",
            description = "Maximum FPS allowed while Minecraft window is inactive.",
            category = "Performance",
            subcategory = "Entities",
            min = 5f,
            max = 60f,
            step = 5
    )
    public static int unfocusedFpsLimit = 15;

    @Switch(
            name = "Entity Culling",
            description = "Skip rendering mobs and entities beyond the chosen block radius.",
            category = "Performance",
            subcategory = "Entities"
    )
    public static boolean entityDistanceCulling = true;

    @Slider(
            name = "Entity Distance",
            description = "Maximum block distance for rendering entities.",
            category = "Performance",
            subcategory = "Entities",
            min = 16f,
            max = 128f,
            step = 4
    )
    public static int maxEntityRenderDistance = 48;

    @Switch(
            name = "Cull Players",
            description = "Apply the distance cutoff to remote players in large hubs as well.",
            category = "Performance",
            subcategory = "Entities"
    )
    public static boolean cullPlayers = false;

    @Switch(
            name = "Cull Items",
            description = "Skip rendering dropped items beyond 24 blocks for steadier BedWars FPS.",
            category = "Performance",
            subcategory = "Entities"
    )
    public static boolean itemDistanceCulling = true;

    @Switch(
            name = "Entity Shadows",
            description = "Turn off round ground shadows beneath players and mobs to boost crowded-lobby FPS.",
            category = "Performance",
            subcategory = "Entities"
    )
    public static boolean disableEntityShadows = false;

    @Switch(
            name = "Hide XP",
            description = "Skip drawing dropped experience orbs on the ground.",
            category = "Performance",
            subcategory = "Entities"
    )
    public static boolean hideXpOrbs = false;

    @Switch(
            name = "Armor Stands",
            description = "Skip rendering armor stands in hubs, holograms, and lobbies.",
            category = "Performance",
            subcategory = "Entities"
    )
    public static boolean hideArmorStands = false;

    @Switch(
            name = "Particle Limit",
            description = "Cap simultaneous world particles to prevent spikes during TNT/fireball fights.",
            category = "Performance",
            subcategory = "Particles"
    )
    public static boolean particleLimitEnabled = true;

    @Slider(
            name = "Max Particles",
            description = "Maximum particle count allowed before excess particles are dropped.",
            category = "Performance",
            subcategory = "Particles",
            min = 50f,
            max = 2500f,
            step = 25
    )
    public static int maxParticles = 600;

    @Switch(
            name = "Break Particles",
            description = "Hide block breaking & hitting debris for cleaner vision and higher FPS.",
            category = "Performance",
            subcategory = "Particles"
    )
    public static boolean disableBlockBreakParticles = false;

    @Switch(
            name = "Enchant Glint",
            description = "Disable shimmering glint passes over enchanted gear and tools.",
            category = "Performance",
            subcategory = "Particles"
    )
    public static boolean disableEnchantGlint = false;

    @Switch(
            name = "No Vignette",
            description = "Remove the dark corner vignette shading around the screen edges.",
            category = "Performance",
            subcategory = "World"
    )
    public static boolean disableVignette = true;

    @Switch(
            name = "No Portal",
            description = "Hide the swirling Nether portal screen overlay.",
            category = "Performance",
            subcategory = "World"
    )
    public static boolean disablePortalOverlay = true;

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
            name = "Hide Weather",
            description = "Skip weather precipitation rendering for maximum visibility and FPS.",
            category = "Performance",
            subcategory = "World"
    )
    public static boolean hideRainSnow = false;

    @Switch(
            name = "Auto RAM",
            description = "Automatically trim cached UI resources when JVM heap usage crosses 80%.",
            category = "Performance",
            subcategory = "Memory"
    )
    public static boolean autoMemoryTrim = false;

    @Switch(
            name = "Stutter Guard",
            description = "Reduces net-thread contention and packet queue micro-freezes on servers.",
            category = "Performance",
            subcategory = "Network"
    )
    public static boolean serverStutterFixEnabled = true;

    @Switch(
            name = "TCP NoDelay",
            description = "Applies TCP_NODELAY and priority socket routing to reduce input/packet jitter.",
            category = "Performance",
            subcategory = "Network"
    )
    public static boolean clientPingOptimizationEnabled = true;

    @Switch(
            name = "Potato Mode",
            description = "Automatically disables 360° menu panoramas, halves max particles, and skips heavy shaders/FBO FX.",
            category = "Performance",
            subcategory = "Entities"
    )
    public static boolean lowSpecModeEnabled = false;

    @Switch(
            name = "Micro-Freezes",
            description = "Smooths frame spikes during arena teleports, effect bursts, and crowded entity spawns.",
            category = "Performance",
            subcategory = "Micro-Freezes"
    )
    public static boolean microFreezeOptimizerEnabled = true;

    @Switch(
            name = "Burst Limiter",
            description = "Limits per-tick particle allocation bursts and distant particles to prevent frame drops.",
            category = "Performance",
            subcategory = "Micro-Freezes"
    )
    public static boolean particleBurstLimiter = true;

    @Switch(
            name = "Effect Filter",
            description = "Thins heavy potion swirls, portal mist, and explosion/aura particle spam.",
            category = "Performance",
            subcategory = "Micro-Freezes"
    )
    public static boolean reduceSpellParticles = true;

    @Switch(
            name = "Spike Guard",
            description = "Adapts ground shadows and cluttered ambient entities during sudden spawn spikes.",
            category = "Performance",
            subcategory = "Micro-Freezes"
    )
    public static boolean entitySpikeGuard = true;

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
            name = "Smart Boost",
            description = "Dynamically balances particle bursts, chunk uploads, and entity culling during FPS dips.",
            category = "Performance",
            subcategory = "Boost"
    )
    public static boolean smartFpsBoost = true;

    @Switch(
            name = "Tile Culling",
            description = "Skip rendering distant chests, signs, banners, and skulls beyond set distance.",
            category = "Performance",
            subcategory = "Render"
    )
    public static boolean tileEntityCulling = true;

    @Slider(
            name = "Tile Distance",
            description = "Maximum block radius for rendering block entities.",
            category = "Performance",
            subcategory = "Render",
            min = 16f,
            max = 96f,
            step = 4
    )
    public static int maxTileRenderDistance = 48;

    @Switch(
            name = "Chunk Throttle",
            description = "Limit per-frame chunk mesh upload spikes for smoother frame pacing.",
            category = "Performance",
            subcategory = "Render"
    )
    public static boolean lazyChunkThrottle = true;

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
            subcategory = "Memory",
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
        addDependency("unfocusedFpsEnabled", "optimizationsEnabled");
        addDependency("unfocusedFpsLimit", () -> optimizationsEnabled && unfocusedFpsEnabled);
        addDependency("entityDistanceCulling", "optimizationsEnabled");
        addDependency("maxEntityRenderDistance", () -> optimizationsEnabled && entityDistanceCulling);
        addDependency("cullPlayers", () -> optimizationsEnabled && entityDistanceCulling);
        addDependency("itemDistanceCulling", "optimizationsEnabled");
        addDependency("disableEntityShadows", "optimizationsEnabled");
        addDependency("hideXpOrbs", "optimizationsEnabled");
        addDependency("hideArmorStands", "optimizationsEnabled");
        addDependency("particleLimitEnabled", "optimizationsEnabled");
        addDependency("maxParticles", () -> optimizationsEnabled && particleLimitEnabled);
        addDependency("disableBlockBreakParticles", "optimizationsEnabled");
        addDependency("disableEnchantGlint", "optimizationsEnabled");
        addDependency("disableVignette", "optimizationsEnabled");
        addDependency("disablePortalOverlay", "optimizationsEnabled");
        addDependency("lowFireEnabled", "optimizationsEnabled");
        addDependency("fireHeightOffset", () -> optimizationsEnabled && lowFireEnabled);
        addDependency("hideRainSnow", "optimizationsEnabled");
        addDependency("autoMemoryTrim", "optimizationsEnabled");
        addDependency("serverStutterFixEnabled", "optimizationsEnabled");
        addDependency("clientPingOptimizationEnabled", "optimizationsEnabled");
        addDependency("lowSpecModeEnabled", "optimizationsEnabled");
        addDependency("microFreezeOptimizerEnabled", "optimizationsEnabled");
        addDependency("particleBurstLimiter", () -> optimizationsEnabled && microFreezeOptimizerEnabled);
        addDependency("reduceSpellParticles", () -> optimizationsEnabled && microFreezeOptimizerEnabled);
        addDependency("entitySpikeGuard", () -> optimizationsEnabled && microFreezeOptimizerEnabled);
        addDependency("profilerShowGraph", "profilerOverlayEnabled");
        addDependency("smartFpsBoost", "optimizationsEnabled");
        addDependency("tileEntityCulling", "optimizationsEnabled");
        addDependency("maxTileRenderDistance", () -> optimizationsEnabled && tileEntityCulling);
        addDependency("lazyChunkThrottle", "optimizationsEnabled");
        addDependency("optifineCompatMode", "optimizationsEnabled");
        INSTANCE = this;
    }

    public static boolean isActive() {
        RTConfigOptimizationConfig cfg = getInstance();
        return cfg.enabled && optimizationsEnabled;
    }

    public static RTConfigOptimizationConfig getInstance() {
        return INSTANCE == null ? (INSTANCE = new RTConfigOptimizationConfig()) : INSTANCE;
    }
}
