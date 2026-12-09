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
            name = "Custom Vector Cursor",
            description = "Replace the OS pointer inside Minecraft menus with a crisp vector, pixel-art, or PNG cursor.",
            category = "Cursor"
    )
    public static boolean customCursorEnabled = false;

    @Button(
            name = "Cursor Drawing Studio",
            description = "Open the pixel canvas to paint your own 16x16 cursor, adjust click hotspot, or upload PNGs.",
            text = "Open Studio",
            category = "Cursor",
            size = 2
    )
    public void openStudio() {
        RTConfigAssetBridgeImpl.INSTANCE.openCursorEditor();
    }

    @Dropdown(
            name = "Cursor Preset",
            description = "Select a sharp vector pointer, pixel cursor, custom 16x16 canvas, or uploaded PNG.",
            category = "Cursor",
            options = {
                    "Sleek Arrow",
                    "Retro Pixel",
                    "Minimal Ring",
                    "Precision Cross",
                    "Neon Blade",
                    "Studio Canvas (16x16)",
                    "Custom PNG"
            }
    )
    public static int cursorPreset = 0;

    @Slider(
            name = "Cursor Scale",
            description = "Adjust the display size of your custom GUI cursor.",
            category = "Cursor",
            min = 0.5f,
            max = 2.5f
    )
    public static float cursorScale = 1.0f;

    @Switch(
            name = "Click Pulse Feedback",
            description = "Trigger a responsive scale bounce and subtle ripple when clicking.",
            category = "Cursor"
    )
    public static boolean clickAnimation = true;

    @Switch(
            name = "Cursor Soft Shadow",
            description = "Render a crisp drop shadow behind the custom cursor for higher contrast.",
            category = "Cursor"
    )
    public static boolean cursorShadow = true;

    @Switch(
            name = "Sync With Theme Accent",
            description = "Automatically tint the cursor outline to match the active RTConfig theme accent.",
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
