package cc.polyfrost.oneconfig.internal.theme;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.color.ColorUtils;

import java.awt.*;

/**
 * Runtime theme color & unified minimalist button engine for RTConfig.
 * Supports solid dark/light palettes, Full RGB chromatic mode, Fully Transparent crystal mode,
 * and unified 1-color button styling & resolution scaling.
 */
public final class RTConfigTheme {

    public static final int PRESET_RED_BLACK = 0;
    public static final int PRESET_FULL_RGB = 6;
    public static final int PRESET_TRANSPARENT = 7;
    public static final int PRESET_PARADISE_ISLAND = 12;

    public static final class ThemePreset {
        public final String name;
        public final String subtitle;
        public final int accent;
        public final int background;
        public final int sidebar;
        public final int surface;
        public final int border;
        public final int text;

        public ThemePreset(String name, String subtitle, int accent, int background, int sidebar, int surface, int border, int text) {
            this.name = name;
            this.subtitle = subtitle;
            this.accent = accent;
            this.background = background;
            this.sidebar = sidebar;
            this.surface = surface;
            this.border = border;
            this.text = text;
        }
    }

    public static final ThemePreset[] PRESETS = new ThemePreset[]{
            new ThemePreset(
                    "Redstone",
                    "Dark red",
                    0xFFE11D38,
                    0xFF0E0B0E,
                    0xEB080608,
                    0xFF161115,
                    0xFF332028,
                    0xFFFFFFFF
            ),
            new ThemePreset(
                    "Dark",
                    "Default",
                    0xFFF4F6FA,
                    0xD60A0B0E,
                    0xE608090C,
                    0xCC12141A,
                    0x2AFFFFFF,
                    0xFFFFFFFF
            ),
            new ThemePreset(
                    "Lapis",
                    "Blue frost",
                    0xFF3B82F6,
                    0xFF0B1018,
                    0xEB070B11,
                    0xFF131B26,
                    0xFF243348,
                    0xFFF8FAFC
            ),
            new ThemePreset(
                    "Amethyst",
                    "Dark purple",
                    0xFFA855F7,
                    0xFF0F0B16,
                    0xEB0A0710,
                    0xFF171123,
                    0xFF33234B,
                    0xFFF6F2FF
            ),
            new ThemePreset(
                    "Emerald",
                    "Dark green",
                    0xFF10B981,
                    0xFF08100D,
                    0xEB050B08,
                    0xFF0F1B16,
                    0xFF1D382D,
                    0xFFECFDF5
            ),
            new ThemePreset(
                    "White",
                    "Quartz light",
                    0xFFE11D48,
                    0xFFB0BAC8,
                    0xF0A0ACBC,
                    0xFFBAC4D2,
                    0xFF7D8BA2,
                    0xFF0B1220
            ),
            new ThemePreset(
                    "RGB",
                    "Chroma wave",
                    0xFFFF2A55,
                    0xFF0B0910,
                    0xEB07050A,
                    0xFF14101B,
                    0xFF3A2444,
                    0xFFFFFFFF
            ),
            new ThemePreset(
                    "Transparent",
                    "See-through",
                    0xFF7DD3FC,
                    0x480A101D,
                    0x5E070B14,
                    0x4A131C30,
                    0x48BAE6FD,
                    0xFFFFFFFF
            ),
            new ThemePreset(
                    "Light Redstone",
                    "Rose quartz",
                    0xFFE11D48,
                    0xFFBA9FA8,
                    0xF0AA8E97,
                    0xFFC5ACB5,
                    0xFF8C6B76,
                    0xFF1A0C12
            ),
            new ThemePreset(
                    "Light Lapis",
                    "Frost sapphire",
                    0xFF2563EB,
                    0xFFA4B5CF,
                    0xF094A7C4,
                    0xFFB1C1D9,
                    0xFF6E86AE,
                    0xFF0B1220
            ),
            new ThemePreset(
                    "Light Amethyst",
                    "Pearl violet",
                    0xFF9333EA,
                    0xFFB3A3CA,
                    0xF0A391BD,
                    0xFFBFB0D4,
                    0xFF826CA6,
                    0xFF160C24
            ),
            new ThemePreset(
                    "Light Emerald",
                    "Light mint",
                    0xFF059669,
                    0xFF9EBDB0,
                    0xF08EAE9F,
                    0xFFACC9BC,
                    0xFF668E7D,
                    0xFF081A12
            ),
            new ThemePreset(
                    "Paradise Island",
                    "White & Gold",
                    0xFFE5A918,
                    0xFFBDB090,
                    0xF0AEA07E,
                    0xFFC9BD9E,
                    0xFF967F4B,
                    0xFF1F1608
            )
    };

    private static volatile long revision = 1L;

    // Raw selected colors
    private static int rawAccent = PRESETS[1].accent;
    private static int rawBackground = PRESETS[1].background;
    private static int rawSidebar = PRESETS[1].sidebar;
    private static int rawSurface = PRESETS[1].surface;
    private static int rawBorder = PRESETS[1].border;
    private static int rawText = PRESETS[1].text;

    // Active preset & Button styling state
    private static int activePresetIndex = 1;
    private static int menuOpacityPct = 80;
    private static boolean buttonSingleColor = false;
    private static int customButtonColor = 0xFFFFFFFF;
    private static int buttonResolution = 1; // 0 = Compact, 1 = Standard, 2 = Wide
    private static int buttonCornerRadiusPx = 10; // 0..14 px (default 4px = lightly rounded)
    private static int buttonGlowStyle = 1; // 0 = Enchant, 1 = Soft, 2 = None

    // Derived runtime palette
    private static int accentPrimary;
    private static int accentHover;
    private static int accentPressed;
    private static int accentPressed80;
    private static int accentDark;
    private static int accentLight;

    private static int bgMain;
    private static int bgSidebar;
    private static int bgCard;
    private static int bgInput;
    private static int bgTooltip;

    private static int controlNormal;
    private static int controlHover;
    private static int controlPressed80;
    private static int controlBorder;
    private static int divider;

    private static int text100;
    private static int text95;
    private static int text90;
    private static int text85;
    private static int text80;
    private static int text75;
    private static int text60;
    private static int text50;
    private static int onAccentBase;

    private static volatile int globalFontMode = 0; // 0 = Vanilla/Default, 1 = Serif, 2 = Sharp, 3 = Clean
    private static volatile boolean applyFontToUi = true;
    private static volatile boolean suppressGlobalFontOverride = false;

    static {
        recompute();
    }

    private RTConfigTheme() {
    }

    public static void setGlobalFont(int mode, boolean uiEnabled) {
        globalFontMode = Math.max(0, Math.min(3, mode));
        applyFontToUi = uiEnabled;
        revision++;
    }

    public static int getGlobalFontMode() {
        return globalFontMode;
    }

    public static boolean isApplyFontToUi() {
        return applyFontToUi;
    }

    public static void setSuppressGlobalFontOverride(boolean suppress) {
        suppressGlobalFontOverride = suppress;
    }

    public static boolean isSuppressGlobalFontOverride() {
        return suppressGlobalFontOverride;
    }

    public static long getRevision() {
        return revision;
    }

    public static void setButtonStyle(boolean singleColor, int argb, int resolution, int cornerRadiusPx, int presetIdx) {
        buttonSingleColor = singleColor;
        customButtonColor = argb;
        buttonResolution = Math.max(0, Math.min(2, resolution));
        buttonCornerRadiusPx = Math.max(0, Math.min(14, cornerRadiusPx));
        activePresetIndex = presetIdx;
        revision++;
    }

    public static boolean isButtonSingleColor() {
        return buttonSingleColor;
    }

    public static int getCustomButtonColor() {
        return customButtonColor;
    }

    public static int getButtonResolution() {
        return buttonResolution;
    }

    public static int getButtonCornerRadiusPx() {
        return buttonCornerRadiusPx;
    }

    public static void setButtonGlowStyle(int glowStyle) {
        buttonGlowStyle = Math.max(0, Math.min(2, glowStyle));
        revision++;
    }

    public static int getButtonGlowStyle() {
        return buttonGlowStyle;
    }

    public static void setMenuOpacityPct(int pct) {
        menuOpacityPct = Math.max(25, Math.min(100, pct));
        recompute();
        revision++;
    }

    public static int getMenuOpacityPct() {
        return menuOpacityPct;
    }

    public static boolean isDarkMonoTheme() {
        return activePresetIndex == 1 && !isTransparentTheme() && !isFullRgbTheme();
    }

    public static float buttonWidthScale() {
        switch (buttonResolution) {
            case 0:
                return 0.86f;
            case 2:
                return 1.16f;
            case 1:
            default:
                return 1.0f;
        }
    }

    public static float buttonHeightScale() {
        switch (buttonResolution) {
            case 0:
                return 0.86f;
            case 2:
                return 1.10f;
            case 1:
            default:
                return 1.0f;
        }
    }

    public static float buttonFontScale() {
        switch (buttonResolution) {
            case 0:
                return 0.90f;
            case 2:
                return 1.06f;
            case 1:
            default:
                return 1.0f;
        }
    }

    public static float buttonCornerRadiusPx(float buttonHeight) {
        float h = Math.max(8f, buttonHeight);
        return Math.max(0f, Math.min(buttonCornerRadiusPx, h * 0.5f));
    }

    public static boolean isFullRgbTheme() {
        return activePresetIndex == PRESET_FULL_RGB;
    }

    public static int getActivePresetIndex() {
        return activePresetIndex;
    }

    public static boolean isTransparentTheme() {
        return activePresetIndex == PRESET_TRANSPARENT || ColorUtils.getAlpha(rawBackground) < 100;
    }

    public static boolean isParadiseTheme() {
        return activePresetIndex == PRESET_PARADISE_ISLAND;
    }

    public static String getActivePresetName() {
        if (activePresetIndex >= 0 && activePresetIndex < PRESETS.length) {
            return PRESETS[activePresetIndex].name;
        }
        for (int i = 0; i < PRESETS.length; i++) {
            ThemePreset p = PRESETS[i];
            if ((p.accent & 0x00FFFFFF) == (rawAccent & 0x00FFFFFF)
                    && (p.background & 0x00FFFFFF) == (rawBackground & 0x00FFFFFF)) {
                return p.name;
            }
        }
        return "Custom";
    }

    public static void applyPreset(int index) {
        if (index < 0 || index >= PRESETS.length) index = 0;
        activePresetIndex = index;
        ThemePreset p = PRESETS[index];
        applyColors(p.accent, p.background, p.sidebar, p.surface, p.border, p.text);
    }

    public static void applyColors(OneColor accent, OneColor bg, OneColor sidebar, OneColor surface, OneColor border, OneColor text) {
        applyColors(
                accent != null ? accent.getRGB() : PRESETS[0].accent,
                bg != null ? bg.getRGB() : PRESETS[0].background,
                sidebar != null ? sidebar.getRGB() : PRESETS[0].sidebar,
                surface != null ? surface.getRGB() : PRESETS[0].surface,
                border != null ? border.getRGB() : PRESETS[0].border,
                text != null ? text.getRGB() : PRESETS[0].text
        );
    }

    public static void applyColors(int accent, int bg, int sidebar, int surface, int border, int text) {
        rawAccent = accent;
        rawBackground = bg;
        rawSidebar = sidebar;
        rawSurface = surface;
        rawBorder = border;
        rawText = text;
        recompute();
        revision++;
    }

    private static void recompute() {
        float opScale = Math.max(0.25f, Math.min(1.0f, menuOpacityPct / 100f));
        int bgAlpha = ColorUtils.getAlpha(rawBackground);
        int surfAlpha = ColorUtils.getAlpha(rawSurface);
        int sideAlpha = ColorUtils.getAlpha(rawSidebar);
        int bordAlpha = ColorUtils.getAlpha(rawBorder);
        boolean transparentMode = bgAlpha < 100;
        boolean darkTheme = transparentMode || luminance(rawBackground) < 0.5f;
        boolean monoDark = (activePresetIndex == 1) && darkTheme && !transparentMode;

        accentPrimary = ensureAlpha(rawAccent, 255);
        float accentLum = luminance(accentPrimary);
        accentHover = accentLum > 0.7f
                ? blend(accentPrimary, 0xFF000000, 0.14f)
                : blend(accentPrimary, 0xFFFFFFFF, 0.16f);
        accentPressed = blend(accentPrimary, 0xFF000000, 0.18f);
        accentPressed80 = withAlpha(accentPressed, 204);
        accentDark = blend(accentPrimary, 0xFF000000, 0.45f);
        accentLight = blend(accentPrimary, 0xFFFFFFFF, 0.28f);

        int effBgAlpha = bgAlpha == 0 ? 0 : Math.max(55, Math.min(255, Math.round((monoDark ? 235 : bgAlpha) * (monoDark ? opScale : (0.5f + 0.5f * opScale)))));
        int effSideAlpha = Math.max(60, Math.min(255, Math.round((monoDark ? 242 : sideAlpha) * (monoDark ? opScale : (0.5f + 0.5f * opScale)))));
        int effSurfAlpha = Math.max(40, Math.min(255, Math.round((monoDark ? 205 : surfAlpha) * (monoDark ? Math.min(1f, opScale + 0.08f) : 1f))));

        bgMain = withAlpha(rawBackground, transparentMode ? bgAlpha : effBgAlpha);
        bgSidebar = withAlpha(rawSidebar, transparentMode ? sideAlpha : effSideAlpha);
        bgCard = withAlpha(rawSurface, transparentMode ? surfAlpha : effSurfAlpha);
        bgInput = transparentMode
                ? 0x42162035
                : (monoDark ? 0xB80E1015 : (darkTheme ? blend(bgCard, 0xFFFFFFFF, 0.04f) : blend(bgCard, bgMain, 0.45f)));
        bgTooltip = transparentMode
                ? 0xE60B0F1A
                : (monoDark ? 0xEC0C0E13 : (darkTheme ? blend(bgMain, 0xFFFFFFFF, 0.09f) : blend(bgCard, bgMain, 0.15f)));

        controlNormal = transparentMode
                ? 0x461A253D
                : (monoDark ? 0xA816181F : (darkTheme ? blend(bgMain, bgBorderSafe(rawBorder), 0.55f) : blend(bgMain, bgBorderSafe(rawBorder), 0.65f)));
        controlHover = transparentMode
                ? 0x64273759
                : (monoDark ? 0xCC22252E : (darkTheme ? blend(controlNormal, 0xFFFFFFFF, 0.10f) : blend(controlNormal, 0xFF000000, 0.08f)));
        controlPressed80 = withAlpha(controlHover, 204);
        controlBorder = transparentMode
                ? withAlpha(rawBorder, Math.max(48, bordAlpha))
                : (monoDark ? 0x2EFFFFFF : withAlpha(rawBorder, Math.max(24, bordAlpha)));
        divider = transparentMode ? 0x36BAE6FD : (monoDark ? 0x22FFFFFF : blend(bgMain, controlBorder, 0.65f));

        int baseText = ensureAlpha(rawText, 255);
        text100 = baseText;
        text95 = withAlpha(baseText, 242);
        text90 = withAlpha(baseText, 229);
        text85 = withAlpha(baseText, 217);
        text80 = withAlpha(baseText, 204);
        text75 = withAlpha(baseText, 191);
        text60 = withAlpha(baseText, 153);
        text50 = withAlpha(baseText, 127);

        onAccentBase = accentLum > 0.68f ? 0xFF0B0C10 : 0xFFFFFFFF;
    }

    private static int bgBorderSafe(int border) {
        return ensureAlpha(border, 255);
    }

    public static int accent() {
        if (isFullRgbTheme()) {
            return rainbowColor(0f, 255);
        }
        return accentPrimary;
    }

    public static int accentHover() {
        if (isFullRgbTheme()) {
            return blend(rainbowColor(0f, 255), 0xFFFFFFFF, 0.16f);
        }
        return accentHover;
    }

    public static int accentPressed() {
        if (isFullRgbTheme()) {
            return blend(rainbowColor(0f, 255), 0xFF000000, 0.18f);
        }
        return accentPressed;
    }

    public static int accentPressed80() {
        if (isFullRgbTheme()) {
            return withAlpha(accentPressed(), 204);
        }
        return accentPressed80;
    }

    public static int accentDark() {
        if (isFullRgbTheme()) {
            return blend(rainbowColor(35f, 255), 0xFF000000, 0.45f);
        }
        return accentDark;
    }

    public static int accentLight() {
        if (isFullRgbTheme()) {
            return blend(rainbowColor(35f, 255), 0xFFFFFFFF, 0.25f);
        }
        return accentLight;
    }

    public static int bgMain() {
        return bgMain;
    }

    public static int bgSidebar() {
        return bgSidebar;
    }

    public static int bgCard() {
        return bgCard;
    }

    public static int bgInput() {
        return bgInput;
    }

    public static int bgTooltip() {
        return bgTooltip;
    }

    public static int controlNormal() {
        return controlNormal;
    }

    public static int controlHover() {
        return controlHover;
    }

    public static int controlPressed80() {
        return controlPressed80;
    }

    public static int controlBorder() {
        if (isFullRgbTheme()) {
            return rainbowColor(90f, 185);
        }
        return controlBorder;
    }

    public static int divider() {
        if (isFullRgbTheme()) {
            return rainbowColor(45f, 95);
        }
        return divider;
    }

    /**
     * Unified button fill color respecting 1-Color minimalist mode, custom button RGBA,
     * Full RGB, and Fully Transparent themes.
     */
    public static int buttonFill(boolean active, boolean hovered, boolean pressed, boolean disabled, boolean destructive, int paletteFallback) {
        if (destructive) {
            int base = hovered ? 0xFFEF4444 : 0xFFDC2626;
            return disabled ? withAlpha(base, 115) : base;
        }
        int base;
        if (isTransparentTheme() && !buttonSingleColor && !isFullRgbTheme()) {
            if (active) {
                int ac = accent();
                base = pressed ? withAlpha(blend(ac, 0xFF000000, 0.15f), 215)
                        : (hovered ? withAlpha(blend(ac, 0xFFFFFFFF, 0.18f), 235) : withAlpha(ac, 210));
                return disabled ? withAlpha(ac, 95) : base;
            }
            base = pressed ? 0x5011192B : (hovered ? 0x721E2D4C : 0x52121B2E);
            return disabled ? 0x2E0D1424 : base;
        }
        if (buttonSingleColor) {
            base = isFullRgbTheme() ? rainbowColor(25f, Math.max(150, ColorUtils.getAlpha(customButtonColor))) : customButtonColor;
            int a = ColorUtils.getAlpha(base);
            if (a < 10) a = 220;
            base = withAlpha(base, a);
            if (disabled) {
                return withAlpha(base, Math.max(40, Math.round(a * 0.45f)));
            }
            if (pressed) {
                return blend(base, 0xFF000000, 0.16f);
            }
            if (hovered) {
                return luminance(base) > 0.68f ? blend(base, 0xFF000000, 0.12f) : blend(base, 0xFFFFFFFF, 0.16f);
            }
            return base;
        }
        if (isParadiseTheme() && !buttonSingleColor && paletteFallback == 0) {
            if (active) {
                base = pressed ? 0xFFF59E0B : (hovered ? 0xFFFCD34D : 0xFFFDE68A);
            } else {
                base = pressed ? 0xFFFAE2A2 : (hovered ? 0xFFF4EBD2 : 0xFFECE3C8);
            }
            return disabled ? withAlpha(base, 130) : base;
        }
        if (paletteFallback != 0) {
            return disabled ? withAlpha(paletteFallback, 120) : paletteFallback;
        }
        base = active ? accent() : controlNormal();
        if (disabled) return withAlpha(base, 120);
        if (pressed) return blend(base, 0xFF000000, 0.16f);
        if (hovered) return active ? accentHover() : controlHover();
        return base;
    }

    public static int buttonBorder(boolean active, boolean hovered, boolean disabled, boolean destructive) {
        if (destructive) {
            return hovered ? 0xFFFCA5A5 : 0xAAEF4444;
        }
        if (isFullRgbTheme()) {
            return rainbowColor(140f, disabled ? 95 : 225);
        }
        if (isTransparentTheme()) {
            if (active) return hovered ? 0xE8BAE6FD : 0xC87DD3FC;
            return hovered ? 0xAA7DD3FC : 0x4CBAE6FD;
        }
        if (isParadiseTheme() && !buttonSingleColor) {
            if (disabled) return 0x60D9A93E;
            if (active) return hovered ? 0xFFD97706 : 0xFFE5A918;
            return hovered ? 0xFFEAB308 : 0xFFDCC37E;
        }
        if (buttonSingleColor) {
            int base = customButtonColor;
            int borderCol = luminance(base) > 0.65f ? blend(base, 0xFF000000, 0.25f) : blend(base, 0xFFFFFFFF, 0.22f);
            return withAlpha(borderCol, disabled ? 75 : (hovered ? 220 : 120));
        }
        if (active) return withAlpha(accent(), disabled ? 100 : 210);
        return hovered ? withAlpha(accent(), 200) : controlBorder();
    }

    public static int buttonTextColor(boolean active, boolean hovered, boolean disabled, boolean destructive) {
        if (destructive) {
            return disabled ? 0x88FFFFFF : 0xFFFFFFFF;
        }
        if (isTransparentTheme() && !buttonSingleColor && !isFullRgbTheme()) {
            if (active) {
                return disabled ? withAlpha(onAccentBase, 130) : onAccentBase;
            }
            return disabled ? 0x80FFFFFF : 0xFFFFFFFF;
        }
        if (isParadiseTheme() && !buttonSingleColor) {
            int col = active ? 0xFF422C05 : (hovered ? 0xFF2B2110 : 0xFF4A3714);
            return disabled ? withAlpha(col, 130) : col;
        }
        if (buttonSingleColor && !(isTransparentTheme() && !active)) {
            int base = isFullRgbTheme() ? rainbowColor(25f, 255) : customButtonColor;
            int col = luminance(base) > 0.64f ? 0xFF121014 : 0xFFFFFFFF;
            return disabled ? withAlpha(col, 130) : col;
        }
        if (active) {
            return onAccent(disabled ? 130 : 255);
        }
        if (disabled) return text50();
        return hovered ? text100() : text90();
    }

    public static int text100() {
        return text100;
    }

    public static int text95() {
        return text95;
    }

    public static int text90() {
        return text90;
    }

    public static int text85() {
        return text85;
    }

    public static int text80() {
        return text80;
    }

    public static int text75() {
        return text75;
    }

    public static int text70() {
        return withAlpha(text100, 178);
    }

    public static int text65() {
        return withAlpha(text100, 166);
    }

    public static int text60() {
        return text60;
    }

    public static int text55() {
        return withAlpha(text100, 140);
    }

    public static int text50() {
        return text50;
    }

    public static int text40() {
        return withAlpha(text100, 102);
    }

    public static int onAccent(int alpha) {
        if (isFullRgbTheme()) {
            return withAlpha(0xFFFFFFFF, clampByte(alpha));
        }
        return withAlpha(onAccentBase, clampByte(alpha));
    }

    public static int withAlpha(int rgb, int alpha) {
        return (rgb & 0x00FFFFFF) | (clampByte(alpha) << 24);
    }

    public static int ensureAlpha(int rgb, int alpha) {
        return (rgb & 0x00FFFFFF) | (clampByte(alpha) << 24);
    }

    public static float luminance(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        return 0.2126f * r + 0.7152f * g + 0.0722f * b;
    }

    public static int blend(int colorA, int colorB, float ratio) {
        if (ratio < 0f) ratio = 0f;
        if (ratio > 1f) ratio = 1f;
        float inv = 1f - ratio;
        int a = Math.round(((colorA >> 24) & 0xFF) * inv + ((colorB >> 24) & 0xFF) * ratio);
        int r = Math.round(((colorA >> 16) & 0xFF) * inv + ((colorB >> 16) & 0xFF) * ratio);
        int g = Math.round(((colorA >> 8) & 0xFF) * inv + ((colorB >> 8) & 0xFF) * ratio);
        int b = Math.round((colorA & 0xFF) * inv + (colorB & 0xFF) * ratio);
        return (clampByte(a) << 24) | (clampByte(r) << 16) | (clampByte(g) << 8) | clampByte(b);
    }

    private static int clampByte(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    public static int rainbowColor(float offsetDeg, int alpha) {
        float periodMs = 3200f;
        float hue = ((System.currentTimeMillis() % (long) periodMs) / periodMs + (offsetDeg / 360f)) % 1.0f;
        if (hue < 0f) hue += 1.0f;
        int rgb = Color.HSBtoRGB(hue, 0.85f, 1.0f);
        return (clampByte(alpha) << 24) | (rgb & 0x00FFFFFF);
    }

    public static String toHex(int rgb) {
        return String.format("#%06X", rgb & 0x00FFFFFF);
    }

    public static boolean isMinecraftTheme() {
        return (rawBackground & 0x00FFFFFF) == 0x1E1510 && (rawAccent & 0x00FFFFFF) == 0x47A036;
    }

    public static void drawMinecraftDirtBackground(NanoVGHelper nvg, long vg, float x, float y, float w, float h) {
        nvg.drawRect(vg, x, y, w, h, 0xFF1F1610);
        int darkSoil = 0xFF150E0A;
        int lightSoil = 0xFF2B1E16;
        int pebble = 0xFF38291E;
        for (float gy = y + 4f; gy < y + h; gy += 16f) {
            for (float gx = x + 4f; gx < x + w; gx += 16f) {
                float hash = ((gx * 31.0f + gy * 17.0f) % 19.0f);
                if (hash < 5.0f) {
                    nvg.drawRect(vg, gx, gy, 2f, 2f, darkSoil);
                } else if (hash > 14.0f) {
                    nvg.drawRect(vg, gx + 2f, gy + 1f, 2f, 2f, lightSoil);
                } else if (hash == 9.0f) {
                    nvg.drawRect(vg, gx + 1f, gy + 3f, 3f, 2f, pebble);
                }
            }
        }
        int crackColor = 0x220A0604;
        for (float cy = y + 32f; cy < y + h; cy += 48f) {
            nvg.drawLine(vg, x + 8f, cy, x + w - 8f, cy, 0.8f, crackColor);
        }
    }

    public static void drawMinecraftCobbleButton(NanoVGHelper nvg, long vg, float x, float y, float w, float h, boolean mossy, boolean hovered, boolean disabled) {
        float b = 2.0f;
        int face = mossy
                ? (hovered ? 0xFF465040 : 0xFF3C4438)
                : (hovered ? 0xFF585858 : 0xFF4A4A4A);
        int light = mossy
                ? (hovered ? 0xFF82B06C : 0xFF6F945C)
                : (hovered ? 0xFF9E9E9E : 0xFF888888);
        int dark = mossy
                ? (hovered ? 0xFF1C2816 : 0xFF141C10)
                : (hovered ? 0xFF282828 : 0xFF1C1C1C);

        nvg.drawRect(vg, x, y, w, h, face);
        nvg.drawRect(vg, x, y, w, b, light);
        nvg.drawRect(vg, x, y, b, h, light);
        nvg.drawRect(vg, x, y + h - b, w, b, dark);
        nvg.drawRect(vg, x + w - b, y, b, h, dark);

        int crack = mossy ? 0xFF263222 : 0xFF2B2B2B;
        int crackLight = mossy ? 0xFF526E45 : 0xFF5C5C5C;
        if (w > 20f && h > 14f) {
            nvg.drawLine(vg, x + 6f, y + 4f, x + 11f, y + 8f, 1.0f, crack);
            nvg.drawLine(vg, x + 11f, y + 8f, x + 15f, y + 7f, 1.0f, crackLight);
            nvg.drawLine(vg, x + w - 16f, y + h - 6f, x + w - 10f, y + h - 10f, 1.0f, crack);
        }

        if (mossy) {
            int mossMain = 0xFF52A535;
            int mossDark = 0xFF387625;
            int mossGlow = 0xFF78C946;
            nvg.drawRect(vg, x + b, y + b, 5f, 3f, mossMain);
            nvg.drawRect(vg, x + b + 2f, y + b + 3f, 4f, 2f, mossDark);
            nvg.drawRect(vg, x + b + 1f, y + b + 1f, 2f, 1f, mossGlow);
            if (w > 28f) {
                nvg.drawRect(vg, x + w - b - 7f, y + h - b - 4f, 6f, 3f, mossMain);
                nvg.drawRect(vg, x + w - b - 5f, y + h - b - 6f, 3f, 2f, mossDark);
            }
        }
    }

    public static void drawMinecraftStoneCard(NanoVGHelper nvg, long vg, float x, float y, float width, float height, float scale, int baseBg, int baseBorder) {
        float b = Math.max(1.2f, 1.8f * scale);
        int stoneFace = 0xFF3C3B3C;
        int stoneLight = 0xFF8A888A;
        int stoneDark = 0xFF1C1A1C;

        nvg.drawRect(vg, x, y, width, height, stoneFace);
        nvg.drawRect(vg, x, y, width, b, stoneLight);
        nvg.drawRect(vg, x, y, b, height, stoneLight);
        nvg.drawRect(vg, x, y + height - b, width, b, stoneDark);
        nvg.drawRect(vg, x + width - b, y, b, height, stoneDark);

        int crack = 0xFF222022;
        int rockGlint = 0xFF545254;
        if (width > 22f * scale && height > 10f * scale) {
            float cx = x + 10f * scale;
            float cy = y + 4f * scale;
            nvg.drawLine(vg, cx, cy, cx + 4f * scale, cy + 3f * scale, 1.0f * scale, crack);
            nvg.drawLine(vg, cx + 4f * scale, cy + 3f * scale, cx + 7f * scale, cy + 2f * scale, 1.0f * scale, rockGlint);

            float rx = x + width - 12f * scale;
            float ry = y + height - 5f * scale;
            nvg.drawLine(vg, rx, ry, rx + 4f * scale, ry - 3f * scale, 1.0f * scale, crack);

            nvg.drawRect(vg, x + b + 1f * scale, y + height - b - 3f * scale, 3.5f * scale, 2f * scale, 0xFF4FA036);
            nvg.drawRect(vg, x + b + 2f * scale, y + height - b - 4f * scale, 2f * scale, 1f * scale, 0xFF76C448);
        }
    }
}
