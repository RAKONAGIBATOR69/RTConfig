package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMainMenuRenderer;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.utils.Notifications;

import java.io.File;

/**
 * Custom Minecraft Main Menu & Universal Menus configuration for RTConfig 1.8.9.
 */
public class RTConfigMainMenuConfig extends Config {
    private static RTConfigMainMenuConfig INSTANCE;

    @Switch(
            name = "Enable Custom Main Menu",
            description = "Replace Minecraft's stock main menu with a customizable RTConfig menu & draggable buttons.",
            category = "Main Menu"
    )
    public static boolean customMenuEnabled = true;

    @Button(
            name = "Edit Main Menu Layout",
            description = "Open interactive studio to move, resize, or toggle buttons.",
            text = "Open Layout Studio",
            category = "Main Menu",
            size = 2
    )
    public void openEditorStudio() {
        RTConfigAssetBridgeImpl.INSTANCE.openMainMenuEditor();
    }

    @Button(
            name = "Open Account Switcher (IAS)",
            description = "Manage cracked and Microsoft OAuth accounts with instant runtime session switching.",
            text = "Open Accounts",
            category = "Main Menu",
            size = 2
    )
    public void openAccountSwitcherModal() {
        RTConfigAssetBridgeImpl.INSTANCE.openAccountSwitcher();
    }

    @Switch(
            name = "Custom Menus Everywhere",
            description = "Restyle Singleplayer, Multiplayer, Options, Pause Menu, Controls, and Mod lists with animated RTConfig glass UI.",
            category = "Universal Menus"
    )
    public static boolean universalMenusEnabled = true;

    @Switch(
            name = "Smooth Menu Animations",
            description = "Animate screen openings, menu cards, buttons, and hover highlights across Minecraft screens.",
            category = "Universal Menus"
    )
    public static boolean menuAnimationsEnabled = true;

    @Slider(
            name = "Submenu Backdrop Dim (%)",
            description = "Control background darkening behind Singleplayer, Multiplayer, Options, and Pause menus.",
            category = "Universal Menus",
            min = 10f,
            max = 90f,
            step = 5
    )
    public static int menuBackdropTint = 55;

    @Dropdown(
            name = "Theme Background Preset",
            description = "Select a high-definition atmospheric theme background for the main menu.",
            category = "Background",
            options = {
                "Default (Panorama / Gradient)",
                "Weeping Nether Vines",
                "Crimson Lava Abyss",
                "Amethyst Glowing Cavern",
                "Warped Forest Teal",
                "Sync With Active UI Theme"
            }
    )
    public static int backgroundPreset = 0;

    @Switch(
            name = "360° Moving Panorama",
            description = "Render a true 3D perspective 360-degree rotating panorama as the menu background.",
            category = "Background"
    )
    public static boolean panoramaEnabled = true;

    @Dropdown(
            name = "Panorama Style",
            description = "Choose between classic 6-face Minecraft/ResourcePack 360° skybox or RTConfig 360° Nether Panorama.",
            category = "Background",
            options = {"Vanilla / ResourcePack 360°", "360° Nether Panorama"}
    )
    public static int panoramaStyle = 0;

    @Slider(
            name = "Panorama Rotation Speed",
            description = "Adjust the continuous 360° horizontal rotation speed.",
            category = "Background",
            min = 0.2f,
            max = 3.0f
    )
    public static float panoramaSpeed = 1.0f;

    @Button(
            name = "Choose Background Image / GIF",
            description = "Pick a static wallpaper (.png/.jpg) or animated .gif background for your Minecraft menus.",
            text = "Choose Media",
            category = "Background",
            size = 1
    )
    public void pickBackground() {
        RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(
                RTConfigI18n.isRussian() ? "Выберите фон главного меню (PNG/JPG/GIF)" : "Select Main Menu Background (PNG/JPG/GIF)",
                new String[]{"png", "jpg", "jpeg", "gif"},
                path -> {
                    if (path != null && new File(path).isFile()) {
                        backgroundPath = path;
                        save();
                        RTConfigMainMenuRenderer.INSTANCE.invalidateMedia();
                        Notifications.INSTANCE.send("RTConfig Menu",
                                RTConfigI18n.isRussian() ? "Фон главного меню обновлён!" : "Main menu background updated!");
                    }
                }
        );
    }

    @Button(
            name = "Clear Background",
            description = "Reset custom wallpaper back to the 360° panorama or RTConfig dark gradient.",
            text = "Clear",
            category = "Background",
            size = 1
    )
    public void clearBackground() {
        backgroundPath = "";
        save();
        RTConfigMainMenuRenderer.INSTANCE.invalidateMedia();
    }

    @Slider(
            name = "Background Darkening (%)",
            description = "Overlay scrim opacity above your main menu background.",
            category = "Background",
            min = 0f,
            max = 85f,
            step = 5
    )
    public static int backgroundDim = 35;

    public static String backgroundPath = "";
    public static String lastServerIp = "";
    public static String lastServerName = "";

    // ==================== Better Loading Screen ====================
    @Switch(
            name = "Better Loading Screen",
            description = "Replace the plain Mojang splash and world-loading banner with a sleek themed RTConfig screen.",
            category = "Loading Screen",
            subcategory = "Loading Screen"
    )
    public static boolean betterLoadingEnabled = true;

    @Switch(
            name = "Show Loading Tips",
            description = "Display helpful PvP & RTConfig shortcut tips on world loading and connection screens.",
            category = "Loading Screen",
            subcategory = "Loading Screen"
    )
    public static boolean betterLoadingShowTips = true;

    @Switch(
            name = "Animated Accent Progress Bar",
            description = "Render an animated accent progress stripe while connecting or loading terrain.",
            category = "Loading Screen",
            subcategory = "Loading Screen"
    )
    public static boolean betterLoadingAccentBar = true;

    public RTConfigMainMenuConfig() {
        super(new Mod("RTConfig Main Menu", ModType.UTIL_QOL, SVGs.LAYOUT_ALT.filePath), "rtconfig_mainmenu.json");
        initialize();
        addDependency("backgroundDim", "customMenuEnabled");
        addDependency("panoramaStyle", "panoramaEnabled");
        addDependency("panoramaSpeed", "panoramaEnabled");
        addDependency("menuAnimationsEnabled", "universalMenusEnabled");
        addDependency("menuBackdropTint", "universalMenusEnabled");
        addDependency("betterLoadingShowTips", "betterLoadingEnabled");
        addDependency("betterLoadingAccentBar", "betterLoadingEnabled");
        INSTANCE = this;
    }

    public static boolean isActive() {
        RTConfigMainMenuConfig cfg = getInstance();
        return cfg.enabled && customMenuEnabled;
    }

    public static boolean isUniversalMenusActive() {
        RTConfigMainMenuConfig cfg = getInstance();
        return cfg.enabled && universalMenusEnabled;
    }

    public static boolean isBetterLoadingActive() {
        RTConfigMainMenuConfig cfg = getInstance();
        return cfg.enabled && betterLoadingEnabled;
    }

    public static RTConfigMainMenuConfig getInstance() {
        return INSTANCE == null ? (INSTANCE = new RTConfigMainMenuConfig()) : INSTANCE;
    }
}
