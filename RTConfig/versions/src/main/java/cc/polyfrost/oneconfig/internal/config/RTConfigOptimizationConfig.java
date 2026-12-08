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
            name = "Enable Optimization Suite",
            description = "Master switch for FPS and render optimizations.",
            category = "Performance",
            subcategory = "FPS & Entities"
    )
    public static boolean optimizationsEnabled = true;

    @Switch(
            name = "Unfocused FPS Limiter",
            description = "Reduce framerate when Minecraft window is minimized or unfocused.",
            category = "Performance",
            subcategory = "FPS & Entities"
    )
    public static boolean unfocusedFpsEnabled = true;

    @Slider(
            name = "Unfocused Max FPS",
            description = "Maximum FPS allowed while Minecraft is unfocused.",
            category = "Performance",
            subcategory = "FPS & Entities",
            min = 5f,
            max = 60f,
            step = 5
    )
    public static int unfocusedFpsLimit = 15;

    @Switch(
            name = "Entity Render Distance Culling",
            description = "Skip rendering entities beyond a chosen block distance.",
            category = "Performance",
            subcategory = "FPS & Entities"
    )
    public static boolean entityDistanceCulling = true;

    @Slider(
            name = "Max Entity Distance",
            description = "Maximum distance in blocks to render entities.",
            category = "Performance",
            subcategory = "FPS & Entities",
            min = 16f,
            max = 128f,
            step = 4
    )
    public static int maxEntityRenderDistance = 48;

    @Switch(
            name = "Also Cull Distant Players",
            description = "Apply entity distance culling to remote players as well.",
            category = "Performance",
            subcategory = "FPS & Entities"
    )
    public static boolean cullPlayers = false;

    @Switch(
            name = "Hide XP Orbs",
            description = "Skip rendering experience orbs on the ground.",
            category = "Performance",
            subcategory = "FPS & Entities"
    )
    public static boolean hideXpOrbs = false;

    @Switch(
            name = "Hide Armor Stands",
            description = "Skip rendering decorative armor stands in hubs and lobbies.",
            category = "Performance",
            subcategory = "FPS & Entities"
    )
    public static boolean hideArmorStands = false;

    @Switch(
            name = "Limit Active Particles",
            description = "Cap the total number of concurrent particles in the world.",
            category = "Performance",
            subcategory = "Particles & Render"
    )
    public static boolean particleLimitEnabled = true;

    @Slider(
            name = "Max Particles",
            description = "Maximum particle count allowed before older particles are dropped.",
            category = "Performance",
            subcategory = "Particles & Render",
            min = 100f,
            max = 3000f,
            step = 50
    )
    public static int maxParticles = 600;

    @Switch(
            name = "Disable Block Break Particles",
            description = "Hide block digging and break particles for higher FPS in BedWars.",
            category = "Performance",
            subcategory = "Particles & Render"
    )
    public static boolean disableBlockBreakParticles = false;

    @Switch(
            name = "Disable Enchantment Glint",
            description = "Disable animated glint shimmer on enchanted armor and weapons.",
            category = "Performance",
            subcategory = "Particles & Render"
    )
    public static boolean disableEnchantGlint = false;

    @Switch(
            name = "Disable Vignette",
            description = "Remove the dark screen-edge vignette overlay.",
            category = "Performance",
            subcategory = "World & Overlays"
    )
    public static boolean disableVignette = true;

    @Switch(
            name = "Disable Portal Overlay",
            description = "Hide the swirling Nether portal screen distortion overlay.",
            category = "Performance",
            subcategory = "World & Overlays"
    )
    public static boolean disablePortalOverlay = true;

    @Switch(
            name = "Low Fire Overlay",
            description = "Lower the first-person fire overlay height when burning.",
            category = "Performance",
            subcategory = "World & Overlays"
    )
    public static boolean lowFireEnabled = true;

    @Slider(
            name = "Fire Vertical Offset",
            description = "Vertical shift of first-person fire (negative lowers the flame).",
            category = "Performance",
            subcategory = "World & Overlays",
            min = -0.50f,
            max = 0.0f
    )
    public static float fireHeightOffset = -0.30f;

    @Switch(
            name = "Hide Rain & Snow",
            description = "Disable weather particle sheets in the world for cleaner visibility & FPS.",
            category = "Performance",
            subcategory = "World & Overlays"
    )
    public static boolean hideRainSnow = false;

    @Switch(
            name = "Auto Memory Trim",
            description = "Automatically trim unused JVM memory when heap usage exceeds 80%.",
            category = "Performance",
            subcategory = "Memory"
    )
    public static boolean autoMemoryTrim = false;

    @Switch(
            name = "Server Micro-Stutter Fix",
            description = "Reduces network thread contention, packet queue spikes, and micro-freezes on multiplayer servers.",
            category = "Performance",
            subcategory = "Network & Latency"
    )
    public static boolean serverStutterFixEnabled = true;

    @Switch(
            name = "Client Ping & Packet Optimization",
            description = "Enables TCP NoDelay on client network sockets, optimizes keep-alive spacing, and reduces latency jitter.",
            category = "Performance",
            subcategory = "Network & Latency"
    )
    public static boolean clientPingOptimizationEnabled = true;

    @Switch(
            name = "Low-Spec Performance Mode",
            description = "Automatically disables heavy animated backgrounds, 360° panoramas, and high-cost FBO effects to maintain stable FPS on weak PCs.",
            category = "Performance",
            subcategory = "FPS & Entities"
    )
    public static boolean lowSpecModeEnabled = false;

    @Button(
            name = "Clear RAM & Run GC",
            description = "Trigger JVM garbage collection and clear temporary UI caches.",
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
        super(new Mod("RTConfig Optimizer", ModType.UTIL_QOL, SVGs.FADERS_HORIZONTAL_BOLD.filePath), "rtconfig_optimizer.json");
        initialize();
        addDependency("unfocusedFpsEnabled", "optimizationsEnabled");
        addDependency("unfocusedFpsLimit", () -> optimizationsEnabled && unfocusedFpsEnabled);
        addDependency("entityDistanceCulling", "optimizationsEnabled");
        addDependency("maxEntityRenderDistance", () -> optimizationsEnabled && entityDistanceCulling);
        addDependency("cullPlayers", () -> optimizationsEnabled && entityDistanceCulling);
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
