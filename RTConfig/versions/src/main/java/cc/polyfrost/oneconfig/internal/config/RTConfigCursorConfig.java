package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Color;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.RTConfigCursorManager;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.utils.Notifications;

import java.io.File;

/**
 * Custom GUI Cursor configuration & Drawing Studio launcher for RTConfig 1.8.9.
 */
public class RTConfigCursorConfig extends Config {
    private static RTConfigCursorConfig INSTANCE;

    public transient static final int PRESET_VECTOR_ARROW = 0;
    public transient static final int PRESET_CLASSIC_PIXEL = 1;
    public transient static final int PRESET_MINIMAL_RING = 2;
    public transient static final int PRESET_PRECISION_CROSS = 3;
    public transient static final int PRESET_NEON_BLADE = 4;
    public transient static final int PRESET_CUSTOM_DRAWN = 5;
    public transient static final int PRESET_CUSTOM_PNG = 6;

    @Switch(
            name = "Enable Custom Cursor",
            description = "Replace the system mouse cursor inside Minecraft menus with a crisp custom or drawn cursor.",
            category = "Cursor"
    )
    public static boolean customCursorEnabled = false;

    @Button(
            name = "Open Cursor Studio",
            description = "Draw your own 16x16 RGBA pixel cursor, set its click hotspot, pick a preset, or upload a PNG.",
            text = "Cursor Studio",
            category = "Cursor",
            size = 2
    )
    public void openStudio() {
        RTConfigAssetBridgeImpl.INSTANCE.openCursorEditor();
    }

    @Dropdown(
            name = "Cursor Style",
            description = "Choose a crisp built-in vector cursor, your 16x16 drawn cursor, or an uploaded PNG.",
            category = "Cursor",
            options = {
                    "Vector Arrow",
                    "Classic Pixel",
                    "Minimal Ring",
                    "Precision Cross",
                    "Neon Blade",
                    "Custom Drawn (16x16)",
                    "Custom PNG"
            }
    )
    public static int cursorPreset = 0;

    @Slider(
            name = "Cursor Scale",
            description = "Adjust the overall size of the custom cursor in all menus.",
            category = "Cursor",
            min = 0.5f,
            max = 2.5f
    )
    public static float cursorScale = 1.0f;

    @Switch(
            name = "Click Pulse Animation",
            description = "Subtle spring scale & accent click ripple when pressing mouse buttons.",
            category = "Cursor"
    )
    public static boolean clickAnimation = true;

    @Switch(
            name = "Cursor Drop Shadow & Glow",
            description = "Render a soft ambient shadow behind the custom cursor.",
            category = "Cursor"
    )
    public static boolean cursorShadow = true;

    @Switch(
            name = "Follow Active Theme Accent",
            description = "Automatically tint vector cursor outline & glow with the active RTConfig theme accent.",
            category = "Colors",
            subcategory = "Vector & Tint"
    )
    public static boolean followThemeAccent = true;

    @Color(
            name = "Cursor Primary Color",
            description = "Main fill color used for vector cursor styles.",
            category = "Colors",
            subcategory = "Vector & Tint"
    )
    public static OneColor primaryColor = new OneColor(255, 255, 255, 255);

    @Color(
            name = "Cursor Accent / Outline Color",
            description = "Outline and highlight color used when Theme Accent sync is disabled.",
            category = "Colors",
            subcategory = "Vector & Tint"
    )
    public static OneColor outlineColor = new OneColor(225, 29, 46, 255);

    @Button(
            name = "Upload Custom Cursor Image",
            description = "Pick a local .png image file to use as your custom GUI mouse cursor.",
            text = "Upload PNG",
            category = "Custom Art",
            size = 1
    )
    public void uploadCursorPng() {
        RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(
                RTConfigI18n.isRussian() ? "Выберите курсор (PNG)" : "Select Cursor Image (PNG)",
                new String[]{"png"},
                path -> {
                    if (path != null && RTConfigCursorManager.INSTANCE.importCustomPng(new File(path))) {
                        cursorPreset = PRESET_CUSTOM_PNG;
                        customCursorEnabled = true;
                        this.enabled = true;
                        save();
                        Notifications.INSTANCE.send("RTConfig Cursor",
                                RTConfigI18n.isRussian() ? "PNG-курсор загружен!" : "Custom PNG cursor loaded!");
                    }
                }
        );
    }

    @Button(
            name = "Reset Drawn Cursor",
            description = "Restore the default 16x16 pixel pointer inside the Cursor Drawing Studio.",
            text = "Reset Art",
            category = "Custom Art",
            size = 1
    )
    public void resetDrawnArt() {
        RTConfigCursorManager.INSTANCE.resetDrawnArtToDefault();
        Notifications.INSTANCE.send("RTConfig Cursor",
                RTConfigI18n.isRussian() ? "Рисунок курсора сброшен." : "Drawn cursor art reset to default.");
    }

    public RTConfigCursorConfig() {
        super(new Mod("Custom Cursor", ModType.UTIL_QOL, SVGs.PICKER.filePath), "rtconfig_cursor.json");
        initialize();
        addDependency("cursorPreset", "customCursorEnabled");
        addDependency("cursorScale", "customCursorEnabled");
        addDependency("clickAnimation", "customCursorEnabled");
        addDependency("cursorShadow", "customCursorEnabled");
        addDependency("outlineColor", "followThemeAccent", () -> !followThemeAccent);
        INSTANCE = this;
    }

    public static boolean isActive() {
        RTConfigCursorConfig cfg = getInstance();
        return cfg.enabled && customCursorEnabled;
    }

    public static RTConfigCursorConfig getInstance() {
        return INSTANCE == null ? (INSTANCE = new RTConfigCursorConfig()) : INSTANCE;
    }
}
