package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.annotations.Text;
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
            name = "Main Menu",
            description = "Replace the vanilla title screen with the customizable Menu Studio layout and dynamic backdrops.",
            category = "Main Menu"
    )
    public static boolean customMenuEnabled = true;

    @Switch(
            name = "Hide Accounts",
            description = "Hide the quick account switcher badge in the top-right corner.",
            category = "Main Menu"
    )
    public static boolean hideAccountSwitcher = false;

    @Switch(
            name = "Hide Studio",
            description = "Hide the Menu Studio shortcut button in the bottom-right corner.",
            category = "Main Menu"
    )
    public static boolean hideCustomizeButton = false;

    @Button(
            name = "Menu Studio",
            description = "Drag, resize, align, or hide title screen buttons inside Menu Studio.",
            text = "Open Studio",
            category = "Main Menu",
            size = 2
    )
    public void openEditorStudio() {
        RTConfigAssetBridgeImpl.INSTANCE.openMainMenuEditor();
    }

    @Button(
            name = "Accounts",
            description = "Switch between offline and Microsoft accounts instantly without restarting.",
            text = "Manage Accounts",
            category = "Main Menu",
            size = 2
    )
    public void openAccountSwitcherModal() {
        RTConfigAssetBridgeImpl.INSTANCE.openAccountSwitcher();
    }

    @Text(
            name = "Logo Title",
            description = "Main heading text displayed in the custom title screen.",
            placeholder = "RTConfig",
            category = "Main Menu",
            subcategory = "Logo"
    )
    public static String logoTitle = "RTConfig";

    @Text(
            name = "Logo Subtitle",
            description = "Subtitle text shown below the title (leave blank to hide).",
            placeholder = "Minecraft 1.8.9 • Forge",
            category = "Main Menu",
            subcategory = "Logo"
    )
    public static String logoSubtitle = "Minecraft 1.8.9 • Forge";

    @Dropdown(
            name = "Logo Object",
            description = "Choose Crystal spire, rotating 3D Block, or None behind the title.",
            category = "Main Menu",
            subcategory = "Logo",
            options = {"Crystal", "3D Block", "None"}
    )
    public static int logoStyle = 0;

    @Dropdown(
            name = "3D Block",
            description = "Select which rotating 3D Minecraft block renders behind the title.",
            category = "Main Menu",
            subcategory = "Logo",
            options = {"Grass", "Amethyst", "Redstone", "Emerald", "Diamond", "Obsidian"}
    )
    public static int logoBlock = 1;

    @Switch(
            name = "Grid Snap",
            description = "Snap dragged and resized elements to the square grid in Menu Studio.",
            category = "Main Menu",
            subcategory = "Studio"
    )
    public static boolean editorGridSnap = false;

    @Switch(
            name = "Hide Hints",
            description = "Hide the right-side controls hint card inside Menu Studio.",
            category = "Main Menu",
            subcategory = "Studio"
    )
    public static boolean editorHideHints = false;

    @Switch(
            name = "Custom Menus",
            description = "Apply the RTConfig style to Singleplayer, Multiplayer, Options, Pause, Controls, and Mods menus.",
            category = "Menus"
    )
    public static boolean universalMenusEnabled = true;

    @Switch(
            name = "Menu Animations",
            description = "Animate screen transitions, cards, and buttons across menus.",
            category = "Menus"
    )
    public static boolean menuAnimationsEnabled = true;

    @Slider(
            name = "Menu Dim",
            description = "Darkness tint applied behind Singleplayer, Multiplayer, Options, and Pause menus.",
            category = "Menus",
            min = 0f,
            max = 95f,
            step = 1
    )
    public static int menuBackdropTint = 50;

    @Dropdown(
            name = "Backdrop",
            description = "Select a built-in theme backdrop or 360° panorama.",
            category = "Background",
            options = {
                "Default",
                "Emerald",
                "Redstone",
                "Amethyst",
                "Lapis",
                "Theme",
                "Bedrock",
                "White",
                "RGB",
                "Glass"
            }
    )
    public static int backgroundPreset = 0;

    @Switch(
            name = "360° Panorama",
            description = "Render a smooth 360-degree panorama skybox behind the title screen.",
            category = "Background"
    )
    public static boolean panoramaEnabled = true;

    @Dropdown(
            name = "Panorama World",
            description = "Switch between your Resource Pack 360° panorama and the built-in Crimson panorama.",
            category = "Background",
            options = {"Vanilla", "Nether"}
    )
    public static int panoramaStyle = 0;

    @Slider(
            name = "Panorama Speed",
            description = "Orbit speed for the 360° title screen panorama.",
            category = "Background",
            min = 0.2f,
            max = 3.0f
    )
    public static float panoramaSpeed = 1.0f;

    @Button(
            name = "Custom Wallpaper",
            description = "Choose any local .png, .jpg, or animated .gif wallpaper for your main menu.",
            text = "Choose File",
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
            name = "Wallpaper Dim",
            description = "Subtle dark vignette layered over your title screen wallpaper for crisp legibility.",
            category = "Background",
            min = 0f,
            max = 95f,
            step = 1
    )
    public static int backgroundDim = 38;

    @Slider(
            name = "Vignette",
            description = "Adjust dark edge vignette and atmospheric theme mist behind custom menus.",
            category = "Background",
            min = 0f,
            max = 100f,
            step = 1
    )
    public static int menuVignetteIntensity = 58;

    @Switch(
            name = "Theme Particles",
            description = "Render animated ambient particles, sparks, crystals, or fireflies matching your active UI theme.",
            category = "Background"
    )
    public static boolean menuParticlesEnabled = true;

    public static String backgroundPath = "";
    public static String lastServerIp = "";
    public static String lastServerName = "";

    // ==================== Better Loading Screen ====================
    @Switch(
            name = "Loading Screen",
            description = "Replace the Mojang splash and world-loading screen with a themed RTConfig screen.",
            category = "Loading",
            subcategory = "Loading"
    )
    public static boolean betterLoadingEnabled = true;

    @Switch(
            name = "Loading Tips",
            description = "Show short hints on world loading and connection screens.",
            category = "Loading",
            subcategory = "Loading"
    )
    public static boolean betterLoadingShowTips = true;

    @Switch(
            name = "Progress Bar",
            description = "Show an animated progress bar while connecting or loading terrain.",
            category = "Loading",
            subcategory = "Loading"
    )
    public static boolean betterLoadingAccentBar = true;

    public RTConfigMainMenuConfig() {
        super(new Mod("Main Menu", ModType.UTIL_QOL, SVGs.LAYOUT_ALT.filePath), "rtconfig_mainmenu.json");
        initialize();
        addDependency("hideAccountSwitcher", "customMenuEnabled");
        addDependency("hideCustomizeButton", "customMenuEnabled");
        addDependency("logoBlock", () -> customMenuEnabled && logoStyle == 1);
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
