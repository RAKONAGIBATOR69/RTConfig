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
            description = "Replace the vanilla title screen with a customizable layout and dynamic backdrops.",
            category = "Main Menu",
            subcategory = "General",
            size = 2
    )
    public static boolean customMenuEnabled = true;

    @Switch(
            name = "Hide Accounts",
            description = "Hide the quick account switcher badge in the top-right corner.",
            category = "Main Menu",
            subcategory = "General"
    )
    public static boolean hideAccountSwitcher = false;

    @Switch(
            name = "Hide Editor",
            description = "Hide the Layout Editor shortcut button in the bottom-right corner.",
            category = "Main Menu",
            subcategory = "General"
    )
    public static boolean hideCustomizeButton = false;

    @Button(
            name = "Menu Layout",
            description = "Drag, resize, align, or hide title screen buttons inside the Layout Editor.",
            text = "Open Editor",
            category = "Main Menu",
            subcategory = "Quick Actions",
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
            subcategory = "Quick Actions",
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

    @Slider(
            name = "Theme Letters",
            description = "Number of leading title letters colored in the active theme color (default: 2 for RT).",
            category = "Main Menu",
            subcategory = "Logo",
            min = 0f,
            max = 16f,
            step = 1
    )
    public static int logoAccentChars = 2;

    @Text(
            name = "Black Letters",
            description = "Custom letters, words, or ranges (e.g. Config or 3-8) rendered in black with a theme shimmer. Leave blank to color all remaining letters.",
            placeholder = "e.g. Config or 3-8",
            category = "Main Menu",
            subcategory = "Logo"
    )
    public static String logoBlackChars = "";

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

    @Dropdown(
            name = "Logo Font",
            description = "Choose the display typography style used for your main menu title.",
            category = "Main Menu",
            subcategory = "Logo",
            options = {"Serif", "Sharp", "Clean"}
    )
    public static int logoFont = 0;

    @Dropdown(
            name = "RT Button",
            description = "Style the featured RTConfig button in white or your active UI theme.",
            category = "Main Menu",
            subcategory = "Buttons",
            options = {"Theme", "White"}
    )
    public static int menuRtButtonStyle = 0;

    @Dropdown(
            name = "Nav Buttons",
            description = "Style main menu buttons in sleek black with a theme enchantment shimmer or theme glass.",
            category = "Main Menu",
            subcategory = "Buttons",
            options = {"Enchant Black", "Theme Glass"}
    )
    public static int menuNavButtonStyle = 0;

    @Dropdown(
            name = "Backdrop FX",
            description = "Choose a luminous ring, halo, or aura behind the Crystal or 3D Block logo.",
            category = "Main Menu",
            subcategory = "Logo",
            options = {"Orbit Ring", "White Halo", "Glow Aura", "None"}
    )
    public static int heroBackdropStyle = 0;

    @Switch(
            name = "Grid Snap",
            description = "Snap dragged and resized elements to the square grid in the Layout Editor.",
            category = "Main Menu",
            subcategory = "Layout Editor"
    )
    public static boolean editorGridSnap = false;

    @Dropdown(
            name = "Grid Size",
            description = "Square snap grid spacing inside the Layout Editor.",
            category = "Main Menu",
            subcategory = "Layout Editor",
            options = {"4px", "8px", "16px"}
    )
    public static int editorGridSize = 1;

    @Switch(
            name = "Hide Hints",
            description = "Hide the right-side controls hint card inside the Layout Editor.",
            category = "Main Menu",
            subcategory = "Layout Editor"
    )
    public static boolean editorHideHints = false;

    @Switch(
            name = "Hide Dock",
            description = "Collapse the bottom settings bar inside the Layout Editor.",
            category = "Main Menu",
            subcategory = "Layout Editor"
    )
    public static boolean editorHideDock = false;

    @Switch(
            name = "Hide Toolbar",
            description = "Hide the top header and undo pills inside the Layout Editor.",
            category = "Main Menu",
            subcategory = "Layout Editor",
            size = 2
    )
    public static boolean editorHideTopBar = false;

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

    @Slider(
            name = "Menu Blur",
            description = "Gaussian blur intensity behind Multiplayer, Singleplayer, Options, and Pause menus.",
            category = "Menus",
            min = 0f,
            max = 100f,
            step = 1
    )
    public static int menuBackdropBlur = 24;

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
                "Glass",
                "Light Redstone",
                "Light Lapis",
                "Light Amethyst",
                "Light Emerald",
                "Paradise Island"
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
            size = 2,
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
                    String clean = RTConfigAssetBridgeImpl.sanitizePickedPath(path);
                    if (clean.isEmpty()) return;
                    File f = new File(clean);
                    if (f.isFile()) {
                        this.enabled = true;
                        customMenuEnabled = true;
                        backgroundPath = f.getAbsolutePath();
                        backgroundPreset = 0;
                        save();
                        RTConfigMainMenuRenderer.INSTANCE.invalidateMedia();
                        Notifications.INSTANCE.send("RTConfig Menu",
                                RTConfigI18n.isRussian() ? "Фон главного меню обновлён!" : "Main menu background updated!");
                    } else {
                        Notifications.INSTANCE.send("RTConfig Menu",
                                RTConfigI18n.isRussian() ? "Не удалось прочитать выбранный файл!" : "Could not read selected image file!");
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
            name = "Background Blur",
            description = "Gaussian blur intensity applied to your main menu wallpaper or 360° panorama.",
            category = "Background",
            min = 0f,
            max = 100f,
            step = 1
    )
    public static int backgroundBlur = 0;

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
            category = "Background",
            size = 1
    )
    public static boolean menuParticlesEnabled = true;

    @Switch(
            name = "Wallpaper Glow",
            description = "Adapt the Hero Crystal and button shimmer colors (including multi-glow) to your custom wallpaper.",
            category = "Background",
            size = 1
    )
    public static boolean menuAdaptiveGlow = true;

    public static String backgroundPath = "";
    public static String lastServerIp = "";
    public static String lastServerName = "";

    // ==================== Better Loading Screen ====================
    @Switch(
            name = "Loading Screen",
            description = "Replace the Mojang splash and world-loading screen with a themed RTConfig screen.",
            category = "Loading",
            subcategory = "Loading",
            size = 2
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
        if (logoFont == 3) {
            logoFont = 2;
        } else if (logoFont < 0 || logoFont > 2) {
            logoFont = 0;
        }
        addDependency("hideAccountSwitcher", "customMenuEnabled");
        addDependency("hideCustomizeButton", "customMenuEnabled");
        addDependency("logoFont", "customMenuEnabled");
        addDependency("logoAccentChars", "customMenuEnabled");
        addDependency("logoBlackChars", "customMenuEnabled");
        addDependency("menuRtButtonStyle", "customMenuEnabled");
        addDependency("menuNavButtonStyle", "customMenuEnabled");
        addDependency("logoBlock", () -> customMenuEnabled && logoStyle == 1);
        addDependency("heroBackdropStyle", () -> customMenuEnabled && logoStyle != 2);
        addDependency("backgroundDim", "customMenuEnabled");
        addDependency("backgroundBlur", "customMenuEnabled");
        addDependency("menuAdaptiveGlow", "customMenuEnabled");
        addDependency("panoramaStyle", "panoramaEnabled");
        addDependency("panoramaSpeed", "panoramaEnabled");
        addDependency("menuAnimationsEnabled", "universalMenusEnabled");
        addDependency("menuBackdropTint", "universalMenusEnabled");
        addDependency("menuBackdropBlur", "universalMenusEnabled");
        addDependency("betterLoadingShowTips", "betterLoadingEnabled");
        addDependency("betterLoadingAccentBar", "betterLoadingEnabled");
        INSTANCE = this;
    }

    public static int getEffectiveGridSize() {
        switch (editorGridSize) {
            case 0:
                return 4;
            case 2:
                return 16;
            default:
                return 8;
        }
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
