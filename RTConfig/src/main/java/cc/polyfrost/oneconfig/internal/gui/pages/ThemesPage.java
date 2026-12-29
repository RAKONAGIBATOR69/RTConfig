package cc.polyfrost.oneconfig.internal.gui.pages;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.elements.BasicElement;
import cc.polyfrost.oneconfig.gui.elements.ColorSelector;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.internal.assets.Images;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.config.RTConfigThemeConfig;
import cc.polyfrost.oneconfig.internal.gui.BlurHandler;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.RenderTickDelay;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;

/**
 * Themes & Appearance page styled after the monochrome obsidian reference:
 * - Current Theme preview card with miniature horizon art and Reset pill
 * - All Themes 3-column grid (Dark, Light, Purple, Blue, Red, Green first + all remaining presets)
 * - Theme Settings card with 9 square Accent Color swatches and Menu Opacity slider (25..100%)
 * - Preserves Menu Design, Blur, Particles, Button Settings, and Custom Palette below
 */
public class ThemesPage extends Page {

    private static final int SLOT_ACCENT = 0;
    private static final int SLOT_BACKGROUND = 1;
    private static final int SLOT_SIDEBAR = 2;
    private static final int SLOT_SURFACE = 3;
    private static final int SLOT_BORDER = 4;
    private static final int SLOT_TEXT = 5;
    private static final int SLOT_BUTTON = 6;

    private static final String[] SLOT_NAMES = {
            "Accent Color",
            "Window Background",
            "Sidebar Background",
            "Card Surface",
            "Borders",
            "Primary Text"
    };

    private static final boolean[] SLOT_ALPHA = {
            false,
            true,
            true,
            true,
            true,
            false,
            true
    };

    private static final int[] QUICK_ACCENTS = {
            0xFFDCE4F2,
            0xFF3B82F6,
            0xFF8B5CF6,
            0xFFEC4899,
            0xFFEF4444,
            0xFFD97706,
            0xFFEAB308,
            0xFF22C55E,
            0xFF06B6D4
    };

    private static final String[] RES_LABELS = {"Compact", "Normal", "Wide"};
    private static final String[] GLOW_LABELS = {"Enchant", "Soft", "None"};
    private static final String[] MENU_DESIGN_LABELS = {"Old", "Normal", "New"};

    private final BasicElement[] presetButtons = new BasicElement[RTConfigTheme.PRESETS.length];
    private final int[] presetOrder;
    private final BasicElement[] quickAccentBtns = new BasicElement[QUICK_ACCENTS.length];
    private final BasicElement[] colorSwatches = new BasicElement[6];
    private final BasicElement singleColorToggle = new BasicElement(38, 20, false);
    private final BasicElement buttonColorSwatch = new BasicElement(52, 24, false);
    private final BasicElement[] resolutionButtons = new BasicElement[3];
    private final BasicElement[] glowButtons = new BasicElement[3];
    private final BasicElement[] designButtons = new BasicElement[3];
    private final BasicElement blurToggleBtn = new BasicElement(116, 26, false);
    private final BasicElement particlesToggleBtn = new BasicElement(124, 26, false);
    private final BasicElement resetPillBtn = new BasicElement(128, 34, false);
    private boolean draggingOpacity = false;
    private boolean draggingRadius = false;
    private final BasicButton previewButton = new BasicButton(160, BasicButton.SIZE_36, "Preview", BasicButton.ALIGNMENT_CENTER, ColorPalette.PRIMARY);

    private int activeSlot = -1;
    private ColorSelector activeSelector = null;

    public ThemesPage() {
        super("Themes");
        RTConfigThemeConfig.getInstance();
        // Order first 6 presets identically to reference: Dark (1), Light (5), Purple (3), Blue (2), Red (0), Green (4)
        int total = RTConfigTheme.PRESETS.length;
        int[] head = {1, 5, 3, 2, 0, 4};
        presetOrder = new int[total];
        int pos = 0;
        for (int idx : head) {
            if (idx >= 0 && idx < total) {
                presetOrder[pos++] = idx;
            }
        }
        for (int i = 0; i < total; i++) {
            boolean used = false;
            for (int k = 0; k < pos; k++) {
                if (presetOrder[k] == i) {
                    used = true;
                    break;
                }
            }
            if (!used && pos < total) {
                presetOrder[pos++] = i;
            }
        }

        for (int i = 0; i < presetButtons.length; i++) {
            presetButtons[i] = new BasicElement(312, 74, false);
        }
        for (int i = 0; i < quickAccentBtns.length; i++) {
            quickAccentBtns[i] = new BasicElement(28, 28, false);
        }
        for (int i = 0; i < colorSwatches.length; i++) {
            colorSwatches[i] = new BasicElement(48, 24, false);
        }
        for (int i = 0; i < 3; i++) {
            resolutionButtons[i] = new BasicElement(78, 24, false);
            glowButtons[i] = new BasicElement(90, 24, false);
            designButtons[i] = new BasicElement(112, 26, false);
        }
    }

    private static void playClick(float pitch) {
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        if (bridge != null) {
            bridge.playUiSound(pitch);
        }
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        RTConfigThemeConfig.getInstance();
        boolean ru = RTConfigI18n.isRussian();
        boolean monoDark = RTConfigTheme.isDarkMonoTheme();

        int padX = x + 30;
        int fullW = 996;
        int curY = y + 20;

        // 0. Page Header (Palette icon + "Темы" + subtitle "Оформление клиента")
        nvg.drawSvg(vg, SVGs.BRUSH, padX, curY + 5, 28, 28, monoDark ? 0xFFEAECEF : RTConfigTheme.accentLight());
        nvg.drawText(vg, RTConfigI18n.tr("Themes"), padX + 40, curY + 13, RTConfigTheme.text100(), 20f, Fonts.SEMIBOLD);
        nvg.drawText(vg, ru ? "Оформление клиента" : "Client appearance",
                padX + 40, curY + 33, RTConfigTheme.text60(), 12f, Fonts.REGULAR);
        curY += 54;

        // 1. Current Theme Card
        int curCardH = 82;
        int cardFill = monoDark ? 0xCC111319 : RTConfigTheme.bgCard();
        int cardBorder = monoDark ? 0x26FFFFFF : RTConfigTheme.controlBorder();
        nvg.drawRoundedRect(vg, padX, curY, fullW, curCardH, cardFill, 14f);
        nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, curCardH - 1f, cardBorder, 14f, 1.0f);

        int activeIdx = RTConfigThemeConfig.presetIndex;
        boolean validPreset = activeIdx >= 0 && activeIdx < RTConfigTheme.PRESETS.length;
        String activeName = validPreset
                ? getDisplayPresetName(activeIdx, ru)
                : (ru ? "Своя тема" : "Custom");
        String activeSub = validPreset
                ? getDisplayPresetDesc(activeIdx, ru)
                : RTConfigTheme.toHex(RTConfigTheme.accent());

        drawThemeMiniArt(nvg, vg, padX + 16f, curY + 13f, 128f, 56f, activeIdx, 9f);

        nvg.drawRoundedRect(vg, padX + 160f, curY + 18f, 3.5f, 22f,
                monoDark ? 0xFFB8C4DC : RTConfigTheme.accent(), 1.75f);
        nvg.drawText(vg, ru ? "Текущая тема" : "Current Theme", padX + 174f, curY + 28f, RTConfigTheme.text90(), 13f, Fonts.MEDIUM);
        nvg.drawText(vg, activeName, padX + 162f, curY + 49f, RTConfigTheme.text100(), 14.5f, Fonts.SEMIBOLD);
        nvg.drawText(vg, activeSub, padX + 162f, curY + 65f, RTConfigTheme.text60(), 11.2f, Fonts.REGULAR);

        // Right-aligned Reset pill button
        int rx = padX + fullW - 148;
        int ry = curY + 24;
        resetPillBtn.update(rx, ry, inputHandler);
        boolean rHov = resetPillBtn.isHovered();
        if (monoDark && rHov) {
            nvg.drawHollowRoundRect(vg, rx - 1.5f, ry - 1.5f, 131f, 37f, 0x22FFFFFF, 12f, 1.5f);
        }
        nvg.drawRoundedRect(vg, rx, ry, 128f, 34f, rHov ? (monoDark ? 0x26FFFFFF : RTConfigTheme.controlHover()) : (monoDark ? 0x14FFFFFF : RTConfigTheme.bgInput()), 10f);
        nvg.drawHollowRoundRect(vg, rx + 0.5f, ry + 0.5f, 127f, 33f, rHov ? (monoDark ? 0xDDFFFFFF : RTConfigTheme.accent()) : (monoDark ? 0x3AFFFFFF : RTConfigTheme.controlBorder()), 10f, 1.0f);
        nvg.drawSvg(vg, SVGs.ARROWS_CLOCKWISE_BOLD, rx + 18f, ry + 9.5f, 15f, 15f, rHov ? 0xFFFFFFFF : RTConfigTheme.text85());
        nvg.drawText(vg, ru ? "Сбросить" : "Reset", rx + 42f, ry + 17.5f, rHov ? 0xFFFFFFFF : RTConfigTheme.text95(), 12.5f, Fonts.MEDIUM);
        if (resetPillBtn.isClicked()) {
            closePicker();
            RTConfigThemeConfig.resetToDefault();
            playClick(0.95f);
        }
        curY += curCardH + 16;

        // 2. All Themes 3-Column Grid Card
        int rows = (presetOrder.length + 2) / 3;
        int gridCardH = 54 + rows * 86;
        nvg.drawRoundedRect(vg, padX, curY, fullW, gridCardH, cardFill, 14f);
        nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, gridCardH - 1f, cardBorder, 14f, 1.0f);

        nvg.drawSvg(vg, SVGs.MENU_MODS, padX + 18f, curY + 15f, 16f, 16f, RTConfigTheme.text85());
        nvg.drawText(vg, ru ? "Все темы" : "All Themes", padX + 42f, curY + 23.5f, RTConfigTheme.text95(), 13.5f, Fonts.SEMIBOLD);

        int gridStartY = curY + 46;
        int colW = 312;
        int colGap = 14;
        for (int pos = 0; pos < presetOrder.length; pos++) {
            int pIdx = presetOrder[pos];
            int col = pos % 3;
            int row = pos / 3;
            int cx = padX + 16 + col * (colW + colGap);
            int cy = gridStartY + row * 86;
            drawPresetTile(nvg, vg, pIdx, cx, cy, colW, 74, ru, monoDark, inputHandler);
        }
        curY += gridCardH + 16;

        // 3. Theme Settings Card (Accent Color square swatches + Menu Opacity slider)
        int setCardH = 128;
        nvg.drawRoundedRect(vg, padX, curY, fullW, setCardH, cardFill, 14f);
        nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, setCardH - 1f, cardBorder, 14f, 1.0f);

        nvg.drawSvg(vg, SVGs.PAINT_BRUSH_BROAD_FILL, padX + 18f, curY + 14f, 16f, 16f, RTConfigTheme.text85());
        nvg.drawText(vg, ru ? "Настройки темы" : "Theme Settings", padX + 42f, curY + 22.5f, RTConfigTheme.text95(), 13.5f, Fonts.SEMIBOLD);
        nvg.drawLine(vg, padX + 16f, curY + 40f, padX + fullW - 16f, curY + 40f, 1f, monoDark ? 0x18FFFFFF : RTConfigTheme.divider());

        // Row 1: Accent Color Swatches
        int swRowY = curY + 50;
        nvg.drawText(vg, ru ? "Акцентный цвет" : "Accent Color", padX + 18f, swRowY + 14f, RTConfigTheme.text90(), 13f, Fonts.MEDIUM);
        int curAccentRgb = RTConfigThemeConfig.accentColor.getRGB() & 0x00FFFFFF;
        for (int i = 0; i < QUICK_ACCENTS.length; i++) {
            int sx = padX + 356 + i * 44;
            int sy = swRowY;
            quickAccentBtns[i].update(sx, sy, inputHandler);
            boolean hov = quickAccentBtns[i].isHovered();
            int swRgb = QUICK_ACCENTS[i] & 0x00FFFFFF;
            boolean sel = colorClose(curAccentRgb, swRgb);
            if (sel) {
                nvg.drawHollowRoundRect(vg, sx - 1.5f, sy - 1.5f, 31f, 31f, 0x38FFFFFF, 7.5f, 1.4f);
            } else if (hov) {
                nvg.drawHollowRoundRect(vg, sx - 1.2f, sy - 1.2f, 30.4f, 30.4f, 0x66FFFFFF, 7f, 1.0f);
            }
            nvg.drawRoundedRect(vg, sx, sy, 28f, 28f, QUICK_ACCENTS[i], 6f);
            if (quickAccentBtns[i].isClicked()) {
                RTConfigThemeConfig.accentColor.setFromOneColor(new OneColor(QUICK_ACCENTS[i]));
                RTConfigThemeConfig.syncToTheme();
                RTConfigThemeConfig.getInstance().save();
                playClick(1.12f);
            }
        }

        // Row 2: Menu Opacity Slider (25%..100%)
        int opRowY = curY + 96;
        nvg.drawText(vg, ru ? "Прозрачность меню" : "Menu Opacity", padX + 18f, opRowY + 4f, RTConfigTheme.text90(), 13f, Fonts.MEDIUM);
        float opX = padX + 356f;
        float opW = 540f;
        float opH = 6.0f;
        boolean opHov = inputHandler.isAreaHovered(opX - 8f, opRowY - 10f, opW + 16f, 24f);
        if (inputHandler.isMouseDown(0)) {
            if (opHov) draggingOpacity = true;
        } else if (draggingOpacity) {
            draggingOpacity = false;
            RTConfigThemeConfig.getInstance().save();
            playClick(1.02f);
        }
        if (draggingOpacity || inputHandler.isAreaClicked(opX - 8f, opRowY - 10f, opW + 16f, 24f)) {
            float frac = Math.max(0f, Math.min(1f, (inputHandler.mouseX() - opX) / opW));
            int newPct = Math.round(25f + frac * 75f);
            if (newPct != RTConfigThemeConfig.menuOpacityPct) {
                RTConfigThemeConfig.menuOpacityPct = newPct;
                RTConfigTheme.setMenuOpacityPct(newPct);
                if (!draggingOpacity) {
                    RTConfigThemeConfig.getInstance().save();
                    playClick(1.02f);
                }
            }
        }
        float opFrac = Math.max(0f, Math.min(1f, (RTConfigThemeConfig.menuOpacityPct - 25f) / 75f));
        nvg.drawRoundedRect(vg, opX, opRowY, opW, opH, monoDark ? 0x26FFFFFF : RTConfigTheme.bgInput(), 3.0f);
        if (opFrac > 0.01f) {
            nvg.drawRoundedRect(vg, opX, opRowY, Math.max(6f, opW * opFrac), opH, monoDark ? 0xFFF4F6FA : RTConfigTheme.accent(), 3.0f);
        }
        float opKnobX = opX + opW * opFrac;
        float opKnobR = (opHov || draggingOpacity) ? 9.2f : 8.4f;
        nvg.drawCircle(vg, opKnobX, opRowY + opH * 0.5f, opKnobR + 1.5f, 0x1EFFFFFF);
        nvg.drawCircle(vg, opKnobX, opRowY + opH * 0.5f, opKnobR, 0xFFFFFFFF);
        nvg.drawText(vg, RTConfigThemeConfig.menuOpacityPct + "%", padX + fullW - 62f, opRowY + 4f, RTConfigTheme.text95(), 13.5f, Fonts.MEDIUM);
        curY += setCardH + 22;

        // 4. Interface Shell & Visual FX Strip (kept scrollable below the clean reference layout)
        int shellH = 48;
        nvg.drawRoundedRect(vg, padX, curY, fullW, shellH, cardFill, 12f);
        nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, shellH - 1f, cardBorder, 12f, 1f);
        nvg.drawText(vg, RTConfigI18n.tr("Menu Design"), padX + 16, curY + 24.5f, RTConfigTheme.text90(), 12.5f, Fonts.SEMIBOLD);
        for (int i = 0; i < 3; i++) {
            int dx = padX + 148 + i * 118;
            drawSegmentOption(nvg, vg, designButtons[i], dx, curY + 11, 112, 26, RTConfigI18n.tr(MENU_DESIGN_LABELS[i]),
                    Preferences.menuDesignVersion == i, inputHandler);
            if (designButtons[i].isClicked()) {
                playClick(i == 2 ? 1.16f : (i == 1 ? 1.05f : 0.94f));
                Preferences.setMenuDesignVersion(i);
            }
        }
        nvg.drawLine(vg, padX + 516, curY + 10, padX + 516, curY + shellH - 10, 1f, RTConfigTheme.divider());
        drawSegmentOption(nvg, vg, blurToggleBtn, padX + 536, curY + 11, 116, 26,
                RTConfigI18n.tr("Blur") + ": " + RTConfigI18n.tr(Preferences.enableBlur ? "ON" : "OFF"),
                Preferences.enableBlur, inputHandler);
        if (blurToggleBtn.isClicked()) {
            Preferences.enableBlur = !Preferences.enableBlur;
            BlurHandler.INSTANCE.reloadBlur(Platform.getGuiPlatform().getCurrentScreen());
            Preferences.getInstance().save();
            playClick(Preferences.enableBlur ? 1.12f : 0.90f);
        }
        drawSegmentOption(nvg, vg, particlesToggleBtn, padX + 662, curY + 11, 124, 26,
                RTConfigI18n.tr("Particles") + ": " + RTConfigI18n.tr(Preferences.configParticlesEnabled ? "ON" : "OFF"),
                Preferences.configParticlesEnabled, inputHandler);
        if (particlesToggleBtn.isClicked()) {
            Preferences.configParticlesEnabled = !Preferences.configParticlesEnabled;
            Preferences.getInstance().save();
            playClick(Preferences.configParticlesEnabled ? 1.12f : 0.90f);
        }
        curY += shellH + 16;

        // 5. Button Settings Card
        nvg.drawText(vg, RTConfigI18n.tr("Buttons"), padX, curY + 8, RTConfigTheme.text85(), 14f, Fonts.SEMIBOLD);
        curY += 22;

        int btnCardH = 168;
        nvg.drawRoundedRect(vg, padX, curY, fullW, btnCardH, cardFill, 12f);
        nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, btnCardH - 1f, cardBorder, 12f, 1f);

        int r1Y = curY + 18;
        nvg.drawText(vg, RTConfigI18n.tr("One Color"), padX + 16, r1Y + 7, RTConfigTheme.text95(), 13f, Fonts.MEDIUM);
        nvg.drawText(vg, RTConfigI18n.tr("Unified button color"), padX + 16, r1Y + 23, RTConfigTheme.text60(), 10.5f, Fonts.REGULAR);

        singleColorToggle.update(padX + 356, r1Y + 6, inputHandler);
        boolean toggleHov = singleColorToggle.isHovered();
        boolean singleOn = RTConfigThemeConfig.buttonSingleColor;
        int swBg = singleOn ? (monoDark ? 0x46FFFFFF : (toggleHov ? RTConfigTheme.accentHover() : RTConfigTheme.accent()))
                : (toggleHov ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal());
        nvg.drawRoundedRect(vg, padX + 356, r1Y + 6, 38, 20, swBg, 10f);
        nvg.drawHollowRoundRect(vg, padX + 356, r1Y + 6, 38, 20, singleOn ? (monoDark ? 0xCCFFFFFF : RTConfigTheme.accent()) : RTConfigTheme.controlBorder(), 10f, 1f);
        nvg.drawCircle(vg, singleOn ? (padX + 384) : (padX + 366), r1Y + 16, 7f, 0xFFFFFFFF);
        if (singleColorToggle.isClicked()) {
            RTConfigThemeConfig.buttonSingleColor = !RTConfigThemeConfig.buttonSingleColor;
            RTConfigThemeConfig.syncToTheme();
            RTConfigThemeConfig.getInstance().save();
            playClick(RTConfigThemeConfig.buttonSingleColor ? 1.15f : 0.92f);
        }

        nvg.drawLine(vg, padX + 414, r1Y, padX + 414, r1Y + 34, 1f, RTConfigTheme.divider());
        nvg.drawText(vg, RTConfigI18n.tr("Color"), padX + 432, r1Y + 17, RTConfigTheme.text90(), 12.5f, Fonts.MEDIUM);
        OneColor btnCol = RTConfigThemeConfig.buttonColor;
        nvg.drawRoundedRect(vg, padX + 542, r1Y + 4, 72, 24, RTConfigTheme.bgInput(), 6f);
        nvg.drawCenteredText(vg, "#" + btnCol.getHex(), padX + 578, r1Y + 17, RTConfigTheme.text80(), 11f, Fonts.MEDIUM);

        buttonColorSwatch.update(padX + 622, r1Y + 4, inputHandler);
        boolean btnSwHov = buttonColorSwatch.isHovered();
        nvg.drawHollowRoundRect(vg, padX + 621, r1Y + 3, 54, 26, btnSwHov ? RTConfigTheme.accent() : RTConfigTheme.controlBorder(), 7f, btnSwHov ? 1.5f : 1f);
        nvg.drawRoundImage(vg, Images.ALPHA_GRID.filePath, padX + 624, r1Y + 6, 48, 20, 5f, getClass());
        nvg.drawRoundedRect(vg, padX + 624, r1Y + 6, 48, 20, btnCol.getRGB(), 5f);
        if (buttonColorSwatch.isClicked()) {
            playClick(1.05f);
            openPicker(SLOT_BUTTON, btnCol, inputHandler);
        }

        nvg.drawLine(vg, padX + 694, curY + 14, padX + 694, curY + btnCardH - 14, 1f, RTConfigTheme.divider());
        nvg.drawCenteredText(vg, RTConfigI18n.tr("Preview"), padX + 845, curY + 28, RTConfigTheme.text60(), 10.5f, Fonts.SEMIBOLD);
        previewButton.draw(vg, padX + 765, curY + 48, inputHandler);

        nvg.drawLine(vg, padX + 16, curY + 64, padX + 678, curY + 64, 1f, RTConfigTheme.divider());
        int r2Y = curY + 80;
        nvg.drawText(vg, RTConfigI18n.tr("Size"), padX + 16, r2Y + 13, RTConfigTheme.text90(), 12.5f, Fonts.MEDIUM);
        for (int i = 0; i < 3; i++) {
            int bx = padX + 94 + i * 84;
            drawSegmentOption(nvg, vg, resolutionButtons[i], bx, r2Y, 78, 24, RTConfigI18n.tr(RES_LABELS[i]),
                    RTConfigThemeConfig.buttonResolution == i, inputHandler);
            if (resolutionButtons[i].isClicked()) {
                RTConfigThemeConfig.buttonResolution = i;
                RTConfigThemeConfig.syncToTheme();
                RTConfigThemeConfig.getInstance().save();
                playClick(1.08f);
            }
        }

        nvg.drawText(vg, RTConfigI18n.tr("Radius"), padX + 368, r2Y + 13, RTConfigTheme.text90(), 12.5f, Fonts.MEDIUM);
        float sliderX = padX + 432f;
        float sliderY = r2Y + 10f;
        float sliderW = 192f;
        float sliderH = 5f;
        boolean sliderHov = inputHandler.isAreaHovered(sliderX - 6f, sliderY - 8f, sliderW + 12f, 20f);
        if (inputHandler.isMouseDown(0)) {
            if (sliderHov) draggingRadius = true;
        } else if (draggingRadius) {
            draggingRadius = false;
            RTConfigThemeConfig.getInstance().save();
            playClick(1.0f);
        }
        if (draggingRadius || inputHandler.isAreaClicked(sliderX - 6f, sliderY - 8f, sliderW + 12f, 20f)) {
            float frac = Math.max(0f, Math.min(1f, (inputHandler.mouseX() - sliderX) / sliderW));
            int newR = Math.round(frac * 14f);
            if (newR != RTConfigThemeConfig.buttonRadiusPx) {
                RTConfigThemeConfig.buttonRadiusPx = newR;
                RTConfigThemeConfig.syncToTheme();
                if (!draggingRadius) {
                    RTConfigThemeConfig.getInstance().save();
                    playClick(1.0f);
                }
            }
        }
        float radFrac = Math.max(0f, Math.min(1f, RTConfigThemeConfig.buttonRadiusPx / 14f));
        nvg.drawRoundedRect(vg, sliderX, sliderY, sliderW, sliderH, RTConfigTheme.bgInput(), 2.5f);
        if (radFrac > 0.01f) {
            nvg.drawRoundedRect(vg, sliderX, sliderY, Math.max(5f, sliderW * radFrac), sliderH, monoDark ? 0xFFF4F6FA : RTConfigTheme.accent(), 2.5f);
        }
        nvg.drawCircle(vg, sliderX + sliderW * radFrac, sliderY + sliderH * 0.5f, (sliderHov || draggingRadius) ? 7.2f : 6.2f, 0xFFFFFFFF);
        nvg.drawRoundedRect(vg, padX + 634, r2Y + 2, 42, 20, RTConfigTheme.bgInput(), 5f);
        nvg.drawCenteredText(vg, RTConfigThemeConfig.buttonRadiusPx + "px", padX + 655, r2Y + 13, RTConfigTheme.text85(), 10.5f, Fonts.SEMIBOLD);

        nvg.drawLine(vg, padX + 16, curY + 116, padX + 678, curY + 116, 1f, RTConfigTheme.divider());
        int r3Y = curY + 129;
        nvg.drawText(vg, RTConfigI18n.tr("Glow"), padX + 16, r3Y + 13, RTConfigTheme.text90(), 12.5f, Fonts.MEDIUM);
        for (int i = 0; i < 3; i++) {
            int gx = padX + 94 + i * 96;
            drawSegmentOption(nvg, vg, glowButtons[i], gx, r3Y, 90, 24, RTConfigI18n.tr(GLOW_LABELS[i]),
                    RTConfigThemeConfig.buttonGlowStyle == i, inputHandler);
            if (glowButtons[i].isClicked()) {
                RTConfigThemeConfig.buttonGlowStyle = i;
                RTConfigThemeConfig.syncToTheme();
                RTConfigThemeConfig.getInstance().save();
                playClick(1.1f);
            }
        }
        curY += btnCardH + 18;

        // 6. Custom Palette Card
        nvg.drawText(vg, RTConfigI18n.tr("Custom Palette"), padX, curY + 8, RTConfigTheme.text85(), 14f, Fonts.SEMIBOLD);
        curY += 22;

        int gridH = 16 + 3 * 46;
        nvg.drawRoundedRect(vg, padX, curY, fullW, gridH, cardFill, 12f);
        nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, gridH - 1f, cardBorder, 12f, 1f);
        for (int i = 0; i < colorSwatches.length; i++) {
            int col = i % 2;
            int row = i / 2;
            int sx = padX + 18 + col * 492;
            int sy = curY + 14 + row * 46;
            drawColorSlotCell(nvg, vg, i, sx, sy, inputHandler);
            if (col == 0) {
                nvg.drawLine(vg, padX + 492, sy, padX + 492, sy + 28, 1f, RTConfigTheme.divider());
            }
        }

        // Sync live edits from open ColorSelector
        if (OneConfigGui.INSTANCE != null) {
            if (OneConfigGui.INSTANCE.currentColorSelector != activeSelector) {
                if (activeSlot != -1) {
                    RTConfigThemeConfig.getInstance().save();
                }
                activeSelector = null;
                activeSlot = -1;
            } else if (activeSlot != -1 && activeSelector != null) {
                OneColor picked = OneConfigGui.INSTANCE.getColor();
                if (picked != null) {
                    OneColor target = getSlotColor(activeSlot);
                    if (!picked.equals(target)) {
                        target.setFromOneColor(picked);
                        target.setChromaSpeed(picked.getDataBit());
                        if (activeSlot != SLOT_BUTTON) {
                            RTConfigThemeConfig.presetIndex = -1;
                        }
                        RTConfigThemeConfig.syncToTheme();
                    }
                }
            }
        }
    }

    private void drawPresetTile(NanoVGHelper nvg, long vg, int presetIdx, int x, int y, int w, int h,
                                boolean ru, boolean monoDark, InputHandler inputHandler) {
        BasicElement el = presetButtons[presetIdx];
        el.update(x, y, inputHandler);

        boolean selected = (RTConfigThemeConfig.presetIndex == presetIdx);
        boolean hovered = el.isHovered();

        if (selected) {
            nvg.drawHollowRoundRect(vg, x - 1.2f, y - 1.2f, w + 2.4f, h + 2.4f, 0x2EFFFFFF, 13.2f, 1.4f);
        } else if (hovered) {
            nvg.drawHollowRoundRect(vg, x - 1.0f, y - 1.0f, w + 2.0f, h + 2.0f, 0x1CFFFFFF, 13.0f, 1.2f);
        }

        int bg = selected ? (monoDark ? 0xCC181B24 : RTConfigTheme.blend(RTConfigTheme.bgCard(), RTConfigTheme.accent(), 0.14f))
                : (hovered ? (monoDark ? 0xCC161821 : RTConfigTheme.controlHover()) : (monoDark ? 0xB80E1015 : RTConfigTheme.bgCard()));
        int border = selected ? 0xF5FFFFFF : (hovered ? 0x77FFFFFF : (monoDark ? 0x28FFFFFF : RTConfigTheme.divider()));

        nvg.drawRoundedRect(vg, x, y, w, h, bg, 12f);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, 12f, selected ? 1.55f : 1.0f);

        drawThemeMiniArt(nvg, vg, x + 10f, y + 10f, 78f, h - 20f, presetIdx, 8f);

        nvg.drawText(vg, getDisplayPresetName(presetIdx, ru), x + 102f, y + 29f, 0xFFF8FAFC, 14f, Fonts.SEMIBOLD);
        nvg.drawText(vg, getDisplayPresetDesc(presetIdx, ru), x + 102f, y + 48f, 0xFFB0B6C2, 10.6f, Fonts.REGULAR);

        if (selected) {
            float cx = x + w - 20f;
            float cy = y + 20f;
            nvg.drawCircle(vg, cx, cy, 9.5f, 0x28FFFFFF);
            nvg.drawHollowRoundRect(vg, cx - 9.5f, cy - 9.5f, 19f, 19f, 0xE6FFFFFF, 9.5f, 1.25f);
            nvg.drawLine(vg, cx - 4.0f, cy + 0.2f, cx - 1.2f, cy + 3.0f, 1.6f, 0xFFFFFFFF);
            nvg.drawLine(vg, cx - 1.2f, cy + 3.0f, cx + 4.2f, cy - 2.8f, 1.6f, 0xFFFFFFFF);
        }

        if (el.isClicked()) {
            closePicker();
            RTConfigThemeConfig.applyPreset(presetIdx);
            playClick(1.12f);
        }
    }

    private void drawThemeMiniArt(NanoVGHelper nvg, long vg, float x, float y, float w, float h, int presetIdx, float r) {
        int skyTop;
        int skyBot;
        int hillCol;
        int moonCol;
        if (presetIdx == RTConfigTheme.PRESET_FULL_RGB) {
            for (int seg = 0; seg < 4; seg++) {
                int col = RTConfigTheme.rainbowColor(seg * 60f, 255);
                nvg.drawRoundedRect(vg, x + seg * (w * 0.25f), y, w * 0.25f + 1f, h, col, (seg == 0 || seg == 3) ? r : 0f);
            }
            nvg.drawHollowRoundRect(vg, x, y, w, h, 0x55FFFFFF, r, 0.9f);
            return;
        }
        if (presetIdx == RTConfigTheme.PRESET_TRANSPARENT) {
            nvg.drawRoundImage(vg, Images.ALPHA_GRID.filePath, x, y, w, h, r, getClass());
            nvg.drawRoundedRect(vg, x, y, w, h, 0x22FFFFFF, r);
            nvg.drawHollowRoundRect(vg, x, y, w, h, 0x66FFFFFF, r, 0.9f);
            return;
        }
        switch (presetIdx) {
            case 1: // Dark
                skyTop = 0xFF0A0B0F; skyBot = 0xFF232732; hillCol = 0xFF0F1117; moonCol = 0xFFEAECEF; break;
            case 5: // Light
                skyTop = 0xFF38BDF8; skyBot = 0xFF93C5FD; hillCol = 0xFF3F7D2E; moonCol = 0xFFF8FAFC; break;
            case 3: // Purple
                skyTop = 0xFF2E1065; skyBot = 0xFF7E22CE; hillCol = 0xFF1E0A3C; moonCol = 0xFFE9D5FF; break;
            case 2: // Blue
                skyTop = 0xFF0C1E4A; skyBot = 0xFF2563EB; hillCol = 0xFF081430; moonCol = 0xFFBFDBFE; break;
            case 0: // Red
                skyTop = 0xFF3B0A14; skyBot = 0xFFB91C1C; hillCol = 0xFF1E060B; moonCol = 0xFFFECACA; break;
            case 4: // Green
                skyTop = 0xFF052E16; skyBot = 0xFF16A34A; hillCol = 0xFF041D0E; moonCol = 0xFFBBF7D0; break;
            default:
                RTConfigTheme.ThemePreset p = (presetIdx >= 0 && presetIdx < RTConfigTheme.PRESETS.length)
                        ? RTConfigTheme.PRESETS[presetIdx] : RTConfigTheme.PRESETS[1];
                skyTop = RTConfigTheme.ensureAlpha(p.background, 255);
                skyBot = RTConfigTheme.blend(skyTop, RTConfigTheme.ensureAlpha(p.accent, 255), 0.55f);
                hillCol = RTConfigTheme.blend(skyTop, 0xFF000000, 0.35f);
                moonCol = RTConfigTheme.ensureAlpha(p.accent, 255);
                break;
        }
        nvg.drawGradientRoundedRect(vg, x, y, w, h, skyTop, skyBot, r, NanoVGHelper.GradientDirection.DOWN);
        // Subtle cloud bands & soft horizon mist matching the atmospheric landscape thumbnails
        nvg.drawRoundedRect(vg, x + w * 0.12f, y + h * 0.16f, w * 0.24f, Math.max(3f, h * 0.08f), 0x18FFFFFF, 1.5f);
        nvg.drawRoundedRect(vg, x + w * 0.42f, y + h * 0.24f, w * 0.18f, Math.max(2.5f, h * 0.06f), 0x14FFFFFF, 1.5f);
        float mSz = Math.max(7f, Math.min(13f, h * 0.22f));
        float mx = x + w * 0.66f;
        float my = y + h * 0.22f;
        nvg.drawCircle(vg, mx + mSz * 0.5f, my + mSz * 0.5f, mSz * 1.15f, RTConfigTheme.withAlpha(moonCol, 42));
        nvg.drawRoundedRect(vg, mx, my, mSz, mSz, moonCol, 1.5f);
        // Layered blocky horizon hills + water reflection glint
        int farHill = RTConfigTheme.blend(skyBot, hillCol, 0.55f);
        nvg.drawRoundedRect(vg, x + w * 0.16f, y + h * 0.58f, w * 0.48f, h * 0.42f, farHill, 1.5f);
        nvg.drawRoundedRect(vg, x, y + h * 0.64f, w * 0.38f, h * 0.36f, hillCol, 2f);
        nvg.drawRoundedRect(vg, x + w * 0.60f, y + h * 0.52f, w * 0.40f, h * 0.48f, hillCol, 2f);
        nvg.drawRoundedRect(vg, x + w * 0.26f, y + h * 0.78f, w * 0.48f, h * 0.22f, RTConfigTheme.blend(skyBot, 0xFF000000, 0.22f), 1f);
        nvg.drawRoundedRect(vg, mx - 3f, y + h * 0.84f, mSz + 6f, 2f, RTConfigTheme.withAlpha(moonCol, 110), 1f);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, 0x36FFFFFF, r, 0.9f);
    }

    private static String getDisplayPresetName(int idx, boolean ru) {
        switch (idx) {
            case 1: return "Dark";
            case 5: return "Light";
            case 3: return "Purple";
            case 2: return "Blue";
            case 0: return "Red";
            case 4: return "Green";
            default:
                return (idx >= 0 && idx < RTConfigTheme.PRESETS.length)
                        ? RTConfigI18n.tr(RTConfigTheme.PRESETS[idx].name)
                        : (ru ? "Своя" : "Custom");
        }
    }

    private static String getDisplayPresetDesc(int idx, boolean ru) {
        switch (idx) {
            case 1: return ru ? "По умолчанию" : "Default";
            case 5: return ru ? "Светлая тема" : "Light theme";
            case 3: return ru ? "Фиолетовая тема" : "Purple theme";
            case 2: return ru ? "Голубая тема" : "Blue theme";
            case 0: return ru ? "Красная тема" : "Red theme";
            case 4: return ru ? "Зелёная тема" : "Green theme";
            default:
                return (idx >= 0 && idx < RTConfigTheme.PRESETS.length)
                        ? RTConfigI18n.tr(RTConfigTheme.PRESETS[idx].subtitle)
                        : "";
        }
    }

    private static boolean colorClose(int a, int b) {
        int dr = Math.abs(((a >>> 16) & 0xFF) - ((b >>> 16) & 0xFF));
        int dg = Math.abs(((a >>> 8) & 0xFF) - ((b >>> 8) & 0xFF));
        int db = Math.abs((a & 0xFF) - (b & 0xFF));
        return dr + dg + db < 18;
    }

    private void drawSegmentOption(NanoVGHelper nvg, long vg, BasicElement el, int x, int y, int w, int h,
                                   String label, boolean selected, InputHandler inputHandler) {
        el.update(x, y, inputHandler);
        boolean hov = el.isHovered();
        boolean monoDark = RTConfigTheme.isDarkMonoTheme();
        int fill = selected ? (monoDark ? 0x2CFFFFFF : RTConfigTheme.withAlpha(RTConfigTheme.accent(), 52))
                : (hov ? (monoDark ? 0x1EFFFFFF : RTConfigTheme.controlHover()) : RTConfigTheme.bgInput());
        int border = selected ? (monoDark ? 0xF0FFFFFF : RTConfigTheme.accent())
                : (hov ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());
        nvg.drawRoundedRect(vg, x, y, w, h, fill, 6f);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, 6f, selected ? 1.3f : 1f);
        nvg.drawCenteredText(vg, label, x + w * 0.5f, y + h * 0.5f + 0.5f,
                selected ? RTConfigTheme.text100() : RTConfigTheme.text75(), 11f, Fonts.SEMIBOLD);
    }

    private void drawColorSlotCell(NanoVGHelper nvg, long vg, int slot, int x, int y, InputHandler inputHandler) {
        OneColor color = getSlotColor(slot);
        BasicElement swatch = colorSwatches[slot];

        nvg.drawText(vg, RTConfigI18n.tr(SLOT_NAMES[slot]), x, y + 14, RTConfigTheme.text90(), 12.5f, Fonts.MEDIUM);

        String hexLabel = "#" + color.getHex();
        nvg.drawRoundedRect(vg, x + 318, y + 2, 74, 24, RTConfigTheme.bgInput(), 6f);
        nvg.drawCenteredText(vg, hexLabel, x + 355, y + 15, RTConfigTheme.text75(), 11f, Fonts.MEDIUM);

        swatch.update(x + 402, y + 2, inputHandler);
        boolean hovered = swatch.isHovered();
        nvg.drawHollowRoundRect(vg, x + 401, y + 1, 50, 26, hovered ? RTConfigTheme.accent() : RTConfigTheme.controlBorder(), 7f, hovered ? 1.5f : 1f);
        nvg.drawRoundImage(vg, Images.ALPHA_GRID.filePath, x + 404, y + 4, 44, 20, 5f, getClass());
        nvg.drawRoundedRect(vg, x + 404, y + 4, 44, 20, color.getRGB(), 5f);

        if (swatch.isClicked()) {
            playClick(1.05f);
            openPicker(slot, color, inputHandler);
        }
    }

    private void openPicker(int slot, OneColor color, InputHandler inputHandler) {
        if (OneConfigGui.INSTANCE == null) return;
        if (activeSlot == slot && activeSelector != null) return;
        OneColor initial = new OneColor(color.getHue(), color.getSaturation(), color.getBrightness(), color.getAlpha(),
                color.getDataBit() == -1 ? -1 : color.getDataBit() * 1000);
        new RenderTickDelay(() -> {
            if (OneConfigGui.INSTANCE == null) return;
            activeSlot = slot;
            activeSelector = new ColorSelector(initial, inputHandler.mouseX(), inputHandler.mouseY(), SLOT_ALPHA[slot], inputHandler);
            OneConfigGui.INSTANCE.initColorSelector(activeSelector);
        }, 1);
    }

    private void closePicker() {
        if (OneConfigGui.INSTANCE != null && activeSelector != null) {
            OneConfigGui.INSTANCE.closeColorSelector();
        }
        activeSelector = null;
        activeSlot = -1;
    }

    private static OneColor getSlotColor(int slot) {
        switch (slot) {
            case SLOT_ACCENT:
                return RTConfigThemeConfig.accentColor;
            case SLOT_BACKGROUND:
                return RTConfigThemeConfig.backgroundColor;
            case SLOT_SIDEBAR:
                return RTConfigThemeConfig.sidebarColor;
            case SLOT_SURFACE:
                return RTConfigThemeConfig.surfaceColor;
            case SLOT_BORDER:
                return RTConfigThemeConfig.borderColor;
            case SLOT_BUTTON:
                return RTConfigThemeConfig.buttonColor;
            case SLOT_TEXT:
            default:
                return RTConfigThemeConfig.textColor;
        }
    }

    @Override
    public void finishUpAndClose() {
        super.finishUpAndClose();
        closePicker();
        RTConfigThemeConfig.getInstance().save();
    }

    @Override
    public int getMaxScrollHeight() {
        int rows = (presetOrder.length + 2) / 3;
        return 760 + rows * 86;
    }

    @Override
    public boolean isBase() {
        return true;
    }
}
