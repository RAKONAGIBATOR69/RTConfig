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
            description = "Replace the vanilla main menu with customizable buttons and backgrounds.",
            category = "Main Menu"
    )
    public static boolean customMenuEnabled = true;

    @Switch(
            name = "Hide Account Switcher Button",
            description = "Hide the account switcher (IAS) pill in the top-right corner of the main menu.",
            category = "Main Menu"
    )
    public static boolean hideAccountSwitcher = false;

    @Switch(
            name = "Hide Customize Menu Button",
            description = "Hide the Customize Menu button in the bottom-right corner of the main menu.",
            category = "Main Menu"
    )
    public static boolean hideCustomizeButton = false;

    @Button(
            name = "Edit Main Menu Layout",
            description = "Move, resize, or hide buttons directly on the main menu.",
            text = "Open Layout Studio",
            category = "Main Menu",
            size = 2
    )
    public void openEditorStudio() {
        RTConfigAssetBridgeImpl.INSTANCE.openMainMenuEditor();
    }

    @Button(
            name = "Open Account Switcher (IAS)",
            description = "Manage offline and Microsoft accounts and switch sessions without restarting.",
            text = "Open Accounts",
            category = "Main Menu",
            size = 2
    )
    public void openAccountSwitcherModal() {
        RTConfigAssetBridgeImpl.INSTANCE.openAccountSwitcher();
    }

    @Switch(
            name = "Custom Menus Everywhere",
            description = "Apply the RTConfig style to Singleplayer, Multiplayer, Options, Pause, Controls, and Mods menus.",
            category = "Universal Menus"
    )
    public static boolean universalMenusEnabled = true;

    @Switch(
            name = "Smooth Menu Animations",
            description = "Animate screen transitions, cards, and buttons across menus.",
            category = "Universal Menus"
    )
    public static boolean menuAnimationsEnabled = true;

    @Slider(
            name = "Submenu Backdrop Dim (%)",
            description = "Background darkening behind Singleplayer, Multiplayer, Options, and Pause menus.",
            category = "Universal Menus",
            min = 10f,
            max = 90f,
            step = 5
    )
    public static int menuBackdropTint = 55;

    @Dropdown(
            name = "Background Preset",
            description = "Choose a built-in background preset for the main menu.",
            category = "Background",
            options = {
                "Default (Panorama / Gradient)",
                "Nether Vines",
                "Crimson Lava",
                "Amethyst Cave",
                "Warped Forest",
                "Match Active Theme"
            }
    )
    public static int backgroundPreset = 0;

    @Switch(
            name = "360° Moving Panorama",
            description = "Use a rotating 3D 360-degree panorama as the menu background.",
            category = "Background"
    )
    public static boolean panoramaEnabled = true;

    @Dropdown(
            name = "Panorama Style",
            description = "Choose between the vanilla/resource pack 360° skybox and the built-in 360° Nether panorama.",
            category = "Background",
            options = {"Vanilla / ResourcePack 360°", "360° Nether Panorama"}
    )
    public static int panoramaStyle = 0;

    @Slider(
            name = "Panorama Rotation Speed",
            description = "Horizontal rotation speed for the 360° panorama.",
            category = "Background",
            min = 0.2f,
            max = 3.0f
    )
    public static float panoramaSpeed = 1.0f;

    @Button(
            name = "Choose Background Image / GIF",
            description = "Pick a static image (.png/.jpg) or animated .gif for your menu background.",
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
                        backgroundPreset = 0;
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
            description = "Reset custom wallpaper back to the 360° panorama or gradient.",
            text = "Clear",
            category = "Background",
            size = 1
    )
    public void clearBackground() {
        backgroundPath = "";
        backgroundPreset = 0;
        save();
        RTConfigMainMenuRenderer.INSTANCE.invalidateMedia();
    }

    @Slider(
            name = "Background Darkening (%)",
            description = "Overlay darkening above your main menu background.",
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
            description = "Replace the Mojang splash and world-loading screen with a themed RTConfig screen.",
            category = "Loading Screen",
            subcategory = "Loading Screen"
    )
    public static boolean betterLoadingEnabled = true;

    @Switch(
            name = "Show Loading Tips",
            description = "Show short hints on world loading and connection screens.",
            category = "Loading Screen",
            subcategory = "Loading Screen"
    )
    public static boolean betterLoadingShowTips = true;

    @Switch(
            name = "Animated Accent Progress Bar",
            description = "Show an animated progress bar while connecting or loading terrain.",
            category = "Loading Screen",
            subcategory = "Loading Screen"
    )
    public static boolean betterLoadingAccentBar = true;

    public RTConfigMainMenuConfig() {
        super(new Mod("RTConfig Main Menu", ModType.UTIL_QOL, SVGs.LAYOUT_ALT.filePath), "rtconfig_mainmenu.json");
        initialize();
        addDependency("hideAccountSwitcher", "customMenuEnabled");
        addDependency("hideCustomizeButton", "customMenuEnabled");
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
