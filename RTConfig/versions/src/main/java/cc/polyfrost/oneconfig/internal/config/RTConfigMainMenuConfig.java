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
            name = "Custom Main Menu",
            description = "Replace the vanilla title screen with the customizable Glass Dock layout and dynamic backdrops.",
            category = "Main Menu"
    )
    public static boolean customMenuEnabled = true;

    @Switch(
            name = "Hide Account Switcher",
            description = "Hide the quick account switcher badge in the top-right corner.",
            category = "Main Menu"
    )
    public static boolean hideAccountSwitcher = false;

    @Switch(
            name = "Hide Studio Button",
            description = "Hide the Layout Studio shortcut button in the bottom-right corner.",
            category = "Main Menu"
    )
    public static boolean hideCustomizeButton = false;

    @Button(
            name = "Glass Dock Layout Studio",
            description = "Drag, resize, align, or hide title screen buttons inside the minimalist Glass Dock Studio.",
            text = "Open Studio",
            category = "Main Menu",
            size = 2
    )
    public void openEditorStudio() {
        RTConfigAssetBridgeImpl.INSTANCE.openMainMenuEditor();
    }

    @Button(
            name = "Account Switcher (IAS)",
            description = "Switch between offline and Microsoft accounts instantly without restarting.",
            text = "Manage Accounts",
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
            name = "Menu Backdrop Dim (%)",
            description = "Darkness tint applied behind Singleplayer, Multiplayer, Options, and Pause menus.",
            category = "Universal Menus",
            min = 10f,
            max = 90f,
            step = 5
    )
    public static int menuBackdropTint = 55;

    @Dropdown(
            name = "Backdrop Preset",
            description = "Select a built-in shader-style gradient or 360° panorama backdrop.",
            category = "Background",
            options = {
                "Default (Panorama / Studio)",
                "Emerald Vines",
                "Volcanic Crimson",
                "Crystal Amethyst",
                "Abyssal Warped",
                "Sync Active Theme"
            }
    )
    public static int backgroundPreset = 0;

    @Switch(
            name = "360° Rotating Panorama",
            description = "Render a smooth 360-degree panorama skybox behind the title screen.",
            category = "Background"
    )
    public static boolean panoramaEnabled = true;

    @Dropdown(
            name = "Panorama World",
            description = "Switch between your Resource Pack 360° panorama and the built-in Crimson panorama.",
            category = "Background",
            options = {"Vanilla / Pack 360°", "Crimson Nether 360°"}
    )
    public static int panoramaStyle = 0;

    @Slider(
            name = "Panorama Rotation Speed",
            description = "Orbit speed for the 360° title screen panorama.",
            category = "Background",
            min = 0.2f,
            max = 3.0f
    )
    public static float panoramaSpeed = 1.0f;

    @Button(
            name = "Custom Wallpaper (Image / GIF)",
            description = "Choose any local .png, .jpg, or animated .gif wallpaper for your main menu.",
            text = "Select Wallpaper",
            category = "Background",
            size = 1
    )
    public void pickBackground() {
        RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(
                RTConfigI18n.isRussian() ? "Выберите фон главного меню (PNG/JPG/GIF)" : "Select Main Menu Background (PNG/JPG/GIF)",
                new String[]{"png", "jpg", "jpeg", "gif", "bmp", "tga"},
                path -> {
                    String clean = path == null ? "" : path.trim().replace("\"", "");
                    if (!clean.isEmpty() && new File(clean).isFile()) {
                        customMenuEnabled = true;
                        backgroundPath = clean;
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
            name = "Reset Wallpaper",
            description = "Clear your custom image/GIF wallpaper and return to the 360° panorama.",
            text = "Reset",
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
            name = "Wallpaper Darkening (%)",
            description = "Subtle dark vignette layered over your title screen wallpaper for crisp legibility.",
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
