package cc.polyfrost.oneconfig.internal.gui.pages;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.elements.BasicElement;
import cc.polyfrost.oneconfig.gui.elements.ColorSelector;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.internal.assets.Images;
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
 * Compact, minimalist Style & Button customization page:
 * - Compact 4x2 Style Presets grid including Full RGB & Fully Transparent
 * - Unified Button Settings card (1-Color toggle, dedicated Button RGBA swatch, Resolution & Corner Radius)
 * - Compact 2x3 Custom UI Palette editor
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

    private static final String[] RES_LABELS = {"Compact", "Normal", "Wide"};
    private static final String[] GLOW_LABELS = {"Enchant", "Soft", "None"};
    private static final String[] MENU_DESIGN_LABELS = {"Old", "Normal", "New"};

    private final BasicElement[] presetButtons = new BasicElement[RTConfigTheme.PRESETS.length];
    private final BasicElement[] colorSwatches = new BasicElement[6];
    private final BasicElement singleColorToggle = new BasicElement(38, 20, false);
    private final BasicElement buttonColorSwatch = new BasicElement(52, 24, false);
    private final BasicElement[] resolutionButtons = new BasicElement[3];
    private final BasicElement[] glowButtons = new BasicElement[3];
    private final BasicElement[] designButtons = new BasicElement[3];
    private final BasicElement blurToggleBtn = new BasicElement(116, 26, false);
    private final BasicElement particlesToggleBtn = new BasicElement(124, 26, false);
    private boolean draggingRadius = false;
    private final BasicButton previewButton = new BasicButton(160, BasicButton.SIZE_36, "Preview", BasicButton.ALIGNMENT_CENTER, ColorPalette.PRIMARY);
    private final BasicButton resetButton = new BasicButton(132, BasicButton.SIZE_32, "Reset", BasicButton.ALIGNMENT_CENTER, ColorPalette.SECONDARY_DESTRUCTIVE);

    private int activeSlot = -1;
    private ColorSelector activeSelector = null;

    public ThemesPage() {
        super("Themes");
        RTConfigThemeConfig.getInstance();
        for (int i = 0; i < presetButtons.length; i++) {
            presetButtons[i] = new BasicElement(244, 58, false);
        }
        for (int i = 0; i < colorSwatches.length; i++) {
            colorSwatches[i] = new BasicElement(48, 24, false);
        }
        for (int i = 0; i < 3; i++) {
            resolutionButtons[i] = new BasicElement(78, 24, false);
            glowButtons[i] = new BasicElement(90, 24, false);
            designButtons[i] = new BasicElement(112, 26, false);
        }
        resetButton.setClickAction(() -> {
            closePicker();
            RTConfigThemeConfig.resetToDefault();
            playClick(0.95f);
        });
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

        int padX = x + 28;
        int fullW = 1000;
        int curY = y + 18;

        // 1. Minimalist Glass Header Strip (54px)
        int headerTop = RTConfigTheme.blend(RTConfigTheme.bgCard(), RTConfigTheme.accent(), 0.08f);
        nvg.drawGradientRoundedRect(vg, padX, curY, fullW, 54, headerTop, RTConfigTheme.bgCard(), 12f, NanoVGHelper.GradientDirection.RIGHT);
        nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, 53, RTConfigTheme.controlBorder(), 12f, 1f);
        nvg.drawRoundedRect(vg, padX + 14, curY + 13, 4f, 28, RTConfigTheme.accent(), 2f);

        String activeName = RTConfigThemeConfig.presetIndex >= 0 && RTConfigThemeConfig.presetIndex < RTConfigTheme.PRESETS.length
                ? RTConfigI18n.tr(RTConfigTheme.PRESETS[RTConfigThemeConfig.presetIndex].name)
                : RTConfigI18n.tr("Custom");
        nvg.drawText(vg, RTConfigI18n.tr("Themes"), padX + 28, curY + 20, RTConfigTheme.text100(), 16f, Fonts.SEMIBOLD);
        nvg.drawText(vg, activeName + "  •  " + RTConfigTheme.toHex(RTConfigTheme.accent()), padX + 28, curY + 38, RTConfigTheme.text60(), 11.5f, Fonts.REGULAR);
        resetButton.draw(vg, padX + fullW - 144, curY + 11, inputHandler);
        curY += 66;

        // 1b. Quick Interface Shell & Effects Strip (V1 Classic / V2 Modern / V3 Glass + Blur + Particles)
        int shellH = 48;
        nvg.drawRoundedRect(vg, padX, curY, fullW, shellH, RTConfigTheme.bgCard(), 11f);
        nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, shellH - 1f, RTConfigTheme.controlBorder(), 11f, 1f);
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
        String modeHint = Preferences.menuDesignVersion == 2
                ? RTConfigI18n.tr("Transparent")
                : (Preferences.menuDesignVersion == 1 ? RTConfigI18n.tr("Normal") : RTConfigI18n.tr("Old"));
        nvg.drawText(vg, modeHint, padX + 802, curY + 24.5f, RTConfigTheme.text55(), 10.5f, Fonts.REGULAR);
        curY += shellH + 14;

        // 2. Compact 4x2 Style Presets Grid
        nvg.drawText(vg, RTConfigI18n.tr("Presets"), padX, curY + 8, RTConfigTheme.text85(), 14f, Fonts.SEMIBOLD);
        curY += 22;

        for (int i = 0; i < RTConfigTheme.PRESETS.length; i++) {
            int col = i % 4;
            int row = i / 4;
            int cardX = padX + col * 252;
            int cardY = curY + row * 66;
            drawPresetCard(nvg, vg, i, cardX, cardY, inputHandler);
        }
        curY += ((RTConfigTheme.PRESETS.length + 3) / 4) * 66 + 12;

        // 3. Dedicated Button Settings Card (1-Color, Button Color, Size, Corner Radius Slider, Preview)
        nvg.drawText(vg, RTConfigI18n.tr("Buttons"), padX, curY + 8, RTConfigTheme.text85(), 14f, Fonts.SEMIBOLD);
        curY += 22;

        int btnCardH = 168;
        nvg.drawRoundedRect(vg, padX, curY, fullW, btnCardH, RTConfigTheme.bgCard(), 12f);
        nvg.drawGradientRoundedRect(vg, padX + 1, curY + 1, fullW - 2, 18, RTConfigTheme.withAlpha(0xFFFFFFFF, 10), 0x00FFFFFF, 11f, NanoVGHelper.GradientDirection.DOWN);
        nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, btnCardH - 1f, RTConfigTheme.controlBorder(), 12f, 1f);

        // Row 1 inside Button Card: 1-Color toggle & Button RGBA picker
        int r1Y = curY + 18;
        nvg.drawText(vg, RTConfigI18n.tr("One Color"), padX + 16, r1Y + 7, RTConfigTheme.text95(), 13f, Fonts.MEDIUM);
        nvg.drawText(vg, RTConfigI18n.tr("Unified button color"), padX + 16, r1Y + 23, RTConfigTheme.text60(), 10.5f, Fonts.REGULAR);

        singleColorToggle.update(padX + 356, r1Y + 6, inputHandler);
        boolean toggleHov = singleColorToggle.isHovered();
        boolean singleOn = RTConfigThemeConfig.buttonSingleColor;
        int swBg = singleOn ? (toggleHov ? RTConfigTheme.accentHover() : RTConfigTheme.accent())
                : (toggleHov ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal());
        nvg.drawRoundedRect(vg, padX + 356, r1Y + 6, 38, 20, swBg, 10f);
        nvg.drawHollowRoundRect(vg, padX + 356, r1Y + 6, 38, 20, singleOn ? RTConfigTheme.accent() : RTConfigTheme.controlBorder(), 10f, 1f);
        nvg.drawCircle(vg, singleOn ? (padX + 384) : (padX + 366), r1Y + 16, 7f, 0xFFFFFFFF);
        if (singleColorToggle.isClicked()) {
            RTConfigThemeConfig.buttonSingleColor = !RTConfigThemeConfig.buttonSingleColor;
            RTConfigThemeConfig.syncToTheme();
            RTConfigThemeConfig.getInstance().save();
            playClick(RTConfigThemeConfig.buttonSingleColor ? 1.15f : 0.92f);
        }

        // Button Color Swatch
        nvg.drawLine(vg, padX + 414, r1Y, padX + 414, r1Y + 34, 1f, RTConfigTheme.divider());
        nvg.drawText(vg, RTConfigI18n.tr("Color"), padX + 432, r1Y + 17, RTConfigTheme.text90(), 12.5f, Fonts.MEDIUM);
        OneColor btnCol = RTConfigThemeConfig.buttonColor;
        String btnHex = "#" + btnCol.getHex();
        nvg.drawRoundedRect(vg, padX + 542, r1Y + 4, 72, 24, RTConfigTheme.bgInput(), 6f);
        nvg.drawCenteredText(vg, btnHex, padX + 578, r1Y + 17, RTConfigTheme.text80(), 11f, Fonts.MEDIUM);

        buttonColorSwatch.update(padX + 622, r1Y + 4, inputHandler);
        boolean btnSwHov = buttonColorSwatch.isHovered();
        nvg.drawHollowRoundRect(vg, padX + 621, r1Y + 3, 54, 26, btnSwHov ? RTConfigTheme.accent() : RTConfigTheme.controlBorder(), 7f, btnSwHov ? 1.5f : 1f);
        nvg.drawRoundImage(vg, Images.ALPHA_GRID.filePath, padX + 624, r1Y + 6, 48, 20, 5f, getClass());
        nvg.drawRoundedRect(vg, padX + 624, r1Y + 6, 48, 20, btnCol.getRGB(), 5f);
        if (buttonColorSwatch.isClicked()) {
            playClick(1.05f);
            openPicker(SLOT_BUTTON, btnCol, inputHandler);
        }

        // Live Button + Mini Module Card Preview on the right side of the card
        nvg.drawLine(vg, padX + 694, curY + 14, padX + 694, curY + btnCardH - 14, 1f, RTConfigTheme.divider());
        nvg.drawCenteredText(vg, RTConfigI18n.tr("Preview"), padX + 847, curY + 20, RTConfigTheme.text60(), 10.5f, Fonts.SEMIBOLD);
        previewButton.draw(vg, padX + 767, curY + 32, inputHandler);

        // Live Mini Module Card reflecting V1/V2/V3 shell, accent, radius, and toggle state
        float mcX = padX + 715f;
        float mcY = curY + 78f;
        float mcW = 264f;
        float mcH = 74f;
        boolean glass = Preferences.isGlassMenu() && !RTConfigTheme.isMinecraftTheme();
        int mcBg = glass
                ? RTConfigTheme.blend(RTConfigTheme.bgMain(), RTConfigTheme.accent(), 0.12f)
                : RTConfigTheme.bgInput();
        nvg.drawRoundedRect(vg, mcX, mcY, mcW, mcH, mcBg, 11f);
        if (glass) {
            nvg.drawGradientRoundedRect(vg, mcX + 1f, mcY + 1f, mcW - 2f, 28f,
                    RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 30), 0x00FFFFFF, 10f, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawRoundedRect(vg, mcX + 1.5f, mcY + 13f, 2.5f, mcH - 26f, RTConfigTheme.accentLight(), 1.25f);
        }
        nvg.drawHollowRoundRect(vg, mcX + 0.5f, mcY + 0.5f, mcW - 1f, mcH - 1f,
                RTConfigTheme.withAlpha(RTConfigTheme.accent(), glass ? 195 : 145), 11f, 1.2f);
        nvg.drawRoundedRect(vg, mcX + 11f, mcY + 12f, 28f, 28f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 42), 7f);
        nvg.drawHollowRoundRect(vg, mcX + 11f, mcY + 12f, 28f, 28f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 140), 7f, 0.9f);
        nvg.drawCircle(vg, mcX + 25f, mcY + 26f, 5.5f, RTConfigTheme.accentLight());
        nvg.drawText(vg, RTConfigI18n.tr("Example"), mcX + 47f, mcY + 21f, RTConfigTheme.text100(), 11.5f, Fonts.SEMIBOLD);
        nvg.drawText(vg, RTConfigI18n.tr(Preferences.menuDesignVersion == 2 ? "New" : (Preferences.menuDesignVersion == 1 ? "Normal" : "Old")),
                mcX + 47f, mcY + 35f, RTConfigTheme.accentLight(), 9.2f, Fonts.MEDIUM);
        if (glass) {
            nvg.drawRoundedRect(vg, mcX + 10f, mcY + 47f, 34f, 18f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 52), 9f);
        }
        nvg.drawRoundedRect(vg, mcX + 12f, mcY + 49f, 30f, 14f, RTConfigTheme.accent(), 7f);
        nvg.drawRoundedRect(vg, mcX + 29f, mcY + 51.5f, 9f, 9f, RTConfigTheme.onAccent(255), 4.5f);
        nvg.drawText(vg, RTConfigI18n.tr("ON"), mcX + 48f, mcY + 56.5f, RTConfigTheme.text95(), 9.5f, Fonts.SEMIBOLD);
        nvg.drawRoundedRect(vg, mcX + mcW - 64f, mcY + 48f, 52f, 16f, RTConfigTheme.bgCard(), 5f);
        nvg.drawHollowRoundRect(vg, mcX + mcW - 64f, mcY + 48f, 52f, 16f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 140), 5f, 0.9f);
        nvg.drawCenteredText(vg, "RSHIFT", mcX + mcW - 38f, mcY + 56.5f, RTConfigTheme.text85(), 8.5f, Fonts.SEMIBOLD);

        // Divider inside button card
        nvg.drawLine(vg, padX + 16, curY + 64, padX + 678, curY + 64, 1f, RTConfigTheme.divider());

        // Row 2 inside Button Card: Size & Numeric Corner Radius Slider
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
            if (sliderHov) {
                draggingRadius = true;
            }
        } else {
            if (draggingRadius) {
                draggingRadius = false;
                RTConfigThemeConfig.getInstance().save();
                playClick(1.0f);
            }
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
            nvg.drawRoundedRect(vg, sliderX, sliderY, Math.max(5f, sliderW * radFrac), sliderH, RTConfigTheme.accent(), 2.5f);
        }
        float knobX = sliderX + sliderW * radFrac;
        nvg.drawCircle(vg, knobX, sliderY + sliderH * 0.5f, (sliderHov || draggingRadius) ? 7.2f : 6.2f, 0xFFFFFFFF);
        nvg.drawRoundedRect(vg, padX + 634, r2Y + 2, 42, 20, RTConfigTheme.bgInput(), 5f);
        nvg.drawCenteredText(vg, RTConfigThemeConfig.buttonRadiusPx + "px", padX + 655, r2Y + 13, RTConfigTheme.text85(), 10.5f, Fonts.SEMIBOLD);

        // Divider + Row 3 inside Button Card: Button Glow Style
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
        String glowHint = RTConfigThemeConfig.buttonGlowStyle == 0
                ? RTConfigI18n.tr("Two-layer shine")
                : (RTConfigThemeConfig.buttonGlowStyle == 1 ? RTConfigI18n.tr("Soft edges") : RTConfigI18n.tr("No glow"));
        nvg.drawText(vg, glowHint, padX + 394, r3Y + 13, RTConfigTheme.text60(), 11f, Fonts.REGULAR);

        curY += btnCardH + 14;

        // 4. Compact 2-Column Custom UI Palette
        nvg.drawText(vg, RTConfigI18n.tr("Custom Palette"), padX, curY + 8, RTConfigTheme.text85(), 14f, Fonts.SEMIBOLD);
        curY += 22;

        int gridH = 16 + 3 * 46;
        nvg.drawRoundedRect(vg, padX, curY, fullW, gridH, RTConfigTheme.bgCard(), 12f);
        nvg.drawGradientRoundedRect(vg, padX + 1, curY + 1, fullW - 2, 16, RTConfigTheme.withAlpha(0xFFFFFFFF, 10), 0x00FFFFFF, 11f, NanoVGHelper.GradientDirection.DOWN);
        nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, gridH - 1f, RTConfigTheme.controlBorder(), 12f, 1f);

        for (int i = 0; i < colorSwatches.length; i++) {
            int col = i % 2;
            int row = i / 2;
            int sx = padX + 18 + col * 494;
            int sy = curY + 14 + row * 46;
            drawColorSlotCell(nvg, vg, i, sx, sy, inputHandler);
            if (col == 0) {
                nvg.drawLine(vg, padX + 494, sy, padX + 494, sy + 28, 1f, RTConfigTheme.divider());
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

    private void drawPresetCard(NanoVGHelper nvg, long vg, int index, int x, int y, InputHandler inputHandler) {
        RTConfigTheme.ThemePreset preset = RTConfigTheme.PRESETS[index];
        BasicElement el = presetButtons[index];
        el.update(x, y, inputHandler);

        boolean selected = RTConfigThemeConfig.presetIndex == index;
        boolean hovered = el.isHovered();
        int accentCol = (index == RTConfigTheme.PRESET_FULL_RGB) ? RTConfigTheme.rainbowColor(0f, 255) : preset.accent;

        int bg = selected ? RTConfigTheme.blend(RTConfigTheme.bgCard(), accentCol, 0.16f)
                : (hovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard());
        int border = selected ? accentCol : (hovered ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());

        nvg.drawRoundedRect(vg, x, y, 244, 58, bg, 11f);
        if (selected || hovered) {
            nvg.drawGradientRoundedRect(vg, x + 1, y + 1, 242, 16,
                    RTConfigTheme.withAlpha(accentCol, selected ? 28 : 14), 0x00FFFFFF, 10f, NanoVGHelper.GradientDirection.DOWN);
        }
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, 243, 57, border, 11f, selected ? 1.6f : 1f);

        // Two-tone mini window preview swatch
        int swatchX = x + 11;
        int swatchY = y + 11;
        if (index == RTConfigTheme.PRESET_FULL_RGB) {
            for (int seg = 0; seg < 4; seg++) {
                int col = RTConfigTheme.rainbowColor(seg * 60f, 255);
                nvg.drawRoundedRect(vg, swatchX + seg * 7.5f, swatchY, 8.5f, 36f, col, seg == 0 || seg == 3 ? 4f : 0f);
            }
            nvg.drawHollowRoundRect(vg, swatchX, swatchY, 31f, 36f, 0x66FFFFFF, 5f, 1f);
        } else if (index == RTConfigTheme.PRESET_TRANSPARENT) {
            nvg.drawRoundImage(vg, Images.ALPHA_GRID.filePath, swatchX, swatchY, 31, 36, 5f, getClass());
            nvg.drawRoundedRect(vg, swatchX, swatchY, 31, 36, 0x26FFFFFF, 5f);
            nvg.drawHollowRoundRect(vg, swatchX, swatchY, 31, 36, 0x88FFFFFF, 5f, 1f);
        } else if (index == RTConfigTheme.PRESET_PARADISE_ISLAND) {
            nvg.drawGradientRoundedRect(vg, swatchX, swatchY, 31, 36, 0xFF38BDF8, 0xFF06B6D4, 5f, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawRoundedRect(vg, swatchX + 3, swatchY + 13, 25, 20, 0xFAFFFDF7, 3.5f);
            nvg.drawRoundedRect(vg, swatchX + 6, swatchY + 21, 19, 8, 0xFFEAB308, 3f);
            nvg.drawCircle(vg, swatchX + 23, swatchY + 7, 3.5f, 0xFFFDE047);
            nvg.drawHollowRoundRect(vg, swatchX, swatchY, 31, 36, 0xFFEAB308, 5f, 1.1f);
        } else {
            nvg.drawRoundedRect(vg, swatchX, swatchY, 31, 36, RTConfigTheme.ensureAlpha(preset.background, 255), 5f);
            nvg.drawRoundedRect(vg, swatchX + 3, swatchY + 3, 9, 30, RTConfigTheme.ensureAlpha(preset.surface, 255), 2.5f);
            nvg.drawRoundedRect(vg, swatchX + 14, swatchY + 21, 13, 8, RTConfigTheme.ensureAlpha(preset.accent, 255), 3f);
            nvg.drawHollowRoundRect(vg, swatchX, swatchY, 31, 36, RTConfigTheme.ensureAlpha(preset.border, 220), 5f, 1f);
        }

        nvg.drawText(vg, RTConfigI18n.tr(preset.name), x + 51, y + 22, RTConfigTheme.text100(), 13f, Fonts.SEMIBOLD);
        nvg.drawText(vg, RTConfigI18n.tr(preset.subtitle), x + 51, y + 40, RTConfigTheme.text60(), 10.5f, Fonts.REGULAR);

        if (selected) {
            nvg.drawCircle(vg, x + 228, y + 17, 5.5f, RTConfigTheme.withAlpha(accentCol, 55));
            nvg.drawCircle(vg, x + 228, y + 17, 3.5f, accentCol);
        }

        if (el.isClicked()) {
            closePicker();
            RTConfigThemeConfig.applyPreset(index);
            playClick(1.12f);
        }
    }

    private void drawSegmentOption(NanoVGHelper nvg, long vg, BasicElement el, int x, int y, int w, int h,
                                   String label, boolean selected, InputHandler inputHandler) {
        el.update(x, y, inputHandler);
        boolean hov = el.isHovered();
        int fill = selected ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), 52)
                : (hov ? RTConfigTheme.controlHover() : RTConfigTheme.bgInput());
        int border = selected ? RTConfigTheme.accent()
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
        int rows = (RTConfigTheme.PRESETS.length + 3) / 4;
        return 570 + rows * 66;
    }

    @Override
    public boolean isBase() {
        return true;
    }
}
