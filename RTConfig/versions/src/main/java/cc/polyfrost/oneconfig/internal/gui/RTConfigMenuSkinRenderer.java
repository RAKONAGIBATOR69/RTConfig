package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSleepMP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.nio.IntBuffer;
import java.util.WeakHashMap;

/**
 * Universal Custom Menu Skin & Animation Engine for all Minecraft screens (1.8.9 Forge):
 * - Replaces dirt backgrounds across Singleplayer, Multiplayer, Options, Controls, Resource Packs, ModList, etc.
 *   with continuous 360° rotating panorama + themed glass scrim
 * - Styles GuiIngameMenu (Pause screen) with a centered RTConfig glass panel
 * - Skins GuiButton & GuiOptionSlider with animated NanoVG glass controls, hover glow, and GL_SCISSOR_BOX sync
 * - Skins GuiSlot scrollable areas and GuiTextField borders consistently across all vanilla & Forge screens
 */
public final class RTConfigMenuSkinRenderer {

    private static final WeakHashMap<GuiButton, Float> BUTTON_HOVERS = new WeakHashMap<>();
    private static final IntBuffer SCISSOR_BOX = BufferUtils.createIntBuffer(16);

    private static GuiScreen lastScreen = null;
    private static long screenOpenMs = 0L;
    private static long lastButtonTickMs = 0L;

    private RTConfigMenuSkinRenderer() {
    }

    public static void onScreenInit(GuiScreen screen) {
        if (screen == null) return;
        if (screen != lastScreen) {
            lastScreen = screen;
            screenOpenMs = System.currentTimeMillis();
        }
    }

    public static boolean shouldSkinCurrentScreen() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc != null && shouldSkinScreen(mc.currentScreen);
    }

    public static boolean shouldSkinScreen(GuiScreen screen) {
        if (screen == null) return false;
        if (!RTConfigMainMenuConfig.isUniversalMenusActive()) return false;
        if (screen instanceof OneUIScreen) return false;
        if (screen instanceof GuiMainMenu) return false;
        if (screen instanceof GuiChat || screen instanceof GuiSleepMP) return false;
        if (screen instanceof GuiContainer) return false;
        String cls = screen.getClass().getName();
        return !cls.contains(".RTConfig");
    }

    public static float getScreenOpenProgress() {
        if (!RTConfigMainMenuConfig.menuAnimationsEnabled) return 1.0f;
        long elapsed = Math.max(0L, System.currentTimeMillis() - screenOpenMs);
        float t = Math.min(1.0f, elapsed / 220.0f);
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv;
    }

    public static boolean renderWorldBackground(GuiScreen screen) {
        if (!shouldSkinScreen(screen)) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return false;

        ScaledResolution sr = new ScaledResolution(mc);
        int sw = Math.max(1, sr.getScaledWidth());
        int sh = Math.max(1, sr.getScaledHeight());
        int mx = mc.displayWidth > 0 ? (Mouse.getX() * sw / mc.displayWidth) : (sw / 2);
        int my = mc.displayHeight > 0 ? (sh - Mouse.getY() * sh / mc.displayHeight - 1) : (sh / 2);

        if (mc.theWorld != null) {
            float openProg = getScreenOpenProgress();
            int accent = RTConfigTheme.accent();
            int tintPct = Math.max(10, Math.min(90, RTConfigMainMenuConfig.menuBackdropTint));
            float dimAlpha = (tintPct / 100.0f) * openProg;
            int baseBg = RTConfigTheme.blend(RTConfigTheme.bgMain(), 0xFF060408, 0.65f);
            int topCol = RTConfigTheme.withAlpha(baseBg, Math.round(dimAlpha * 215f));
            int botCol = RTConfigTheme.withAlpha(RTConfigTheme.blend(baseBg, accent, 0.12f), Math.round(dimAlpha * 238f));

            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                nvg.drawGradientRoundedRect(vg, 0f, 0f, sw, sh, topCol, botCol, 0f, NanoVGHelper.GradientDirection.DOWN);

                if (screen instanceof GuiIngameMenu) {
                    drawPauseMenuGlassCard(nvg, vg, sw, sh, openProg, accent);
                }
            });
            restoreMinecraftGuiState(false, 0, 0, 0, 0);
            return true;
        } else {
            RTConfigMainMenuRenderer.INSTANCE.renderSubmenuPanoramaLayer(screen.width, screen.height, mx, my);
            restoreMinecraftGuiState(false, 0, 0, 0, 0);
            return true;
        }
    }

    public static boolean renderDirtBackground(GuiScreen screen) {
        if (!shouldSkinScreen(screen)) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return false;
        ScaledResolution sr = new ScaledResolution(mc);
        int sw = Math.max(1, sr.getScaledWidth());
        int sh = Math.max(1, sr.getScaledHeight());
        int mx = mc.displayWidth > 0 ? (Mouse.getX() * sw / mc.displayWidth) : (sw / 2);
        int my = mc.displayHeight > 0 ? (sh - Mouse.getY() * sh / mc.displayHeight - 1) : (sh / 2);

        RTConfigMainMenuRenderer.INSTANCE.renderSubmenuPanoramaLayer(screen.width, screen.height, mx, my);
        restoreMinecraftGuiState(false, 0, 0, 0, 0);
        return true;
    }

    private static void drawPauseMenuGlassCard(NanoVGHelper nvg, long vg, int sw, int sh, float openProg, int accent) {
        float cardW = 236f;
        float cardH = 196f;
        float slideY = (1f - openProg) * 10f;
        float cardX = (sw - cardW) * 0.5f;
        float cardY = Math.max(16f, (sh / 4.0f) - 18f) + slideY;
        boolean transparent = RTConfigTheme.isTransparentTheme();
        int alpha = transparent ? Math.max(12, Math.round(openProg * 36f)) : Math.max(20, Math.round(openProg * 238f));

        int topFill = transparent ? RTConfigTheme.withAlpha(0xFFFFFFFF, alpha) : RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), alpha);
        int botFill = transparent ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.max(8, alpha - 10)) : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), alpha);
        nvg.drawGradientRoundedRect(vg, cardX, cardY, cardW, cardH, topFill, botFill, 13f, NanoVGHelper.GradientDirection.DOWN);
        nvg.drawHollowRoundRect(vg, cardX + 0.5f, cardY + 0.5f, cardW - 1f, cardH - 1f,
                RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.controlBorder(), accent, 0.45f), Math.round(openProg * 210f)),
                13f, 1.1f);

        nvg.drawRoundedRect(vg, cardX + 24f, cardY + 1f, cardW - 48f, 2f,
                RTConfigTheme.withAlpha(accent, Math.round(openProg * 225f)), 1f);
        String badge = RTConfigI18n.isRussian() ? "ПАУЗА  •  RTConfig" : "PAUSED  •  RTConfig";
        nvg.drawSvg(vg, SVGs.ONECONFIG_HEAD_DARK, cardX + 12f, cardY + 9f, 11f, 11f,
                RTConfigTheme.withAlpha(accent, Math.round(openProg * 240f)));
        nvg.drawText(vg, badge, cardX + 27f, cardY + 14.5f,
                RTConfigTheme.withAlpha(RTConfigTheme.text75(), Math.round(openProg * 235f)), 9.5f, Fonts.BOLD);
    }

    public static boolean renderSlotContainerBackground(int left, int top, int right, int bottom) {
        if (!shouldSkinCurrentScreen()) return false;
        int w = right - left;
        int h = bottom - top;
        if (w <= 0 || h <= 0) return false;

        int accent = RTConfigTheme.accent();
        float openProg = getScreenOpenProgress();
        int fillCol = RTConfigTheme.isTransparentTheme()
                ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(openProg * 22f))
                : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), Math.round(openProg * 68f));

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, left, top, w, h, fillCol);
            nvg.drawLine(vg, left, top + 0.5f, right, top + 0.5f, 1f, RTConfigTheme.withAlpha(accent, 90));
            nvg.drawLine(vg, left, bottom - 0.5f, right, bottom - 0.5f, 1f, RTConfigTheme.withAlpha(0xFFFFFFFF, 30));
        });
        restoreMinecraftGuiState(false, 0, 0, 0, 0);
        return true;
    }

    public static boolean renderSlotOverlayBar(int width, int startY, int endY) {
        if (!shouldSkinCurrentScreen()) return false;
        int h = endY - startY;
        if (width <= 0 || h <= 0) return false;

        int barCol = RTConfigTheme.isTransparentTheme()
                ? 0x18FFFFFF
                : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 135);
        int accent = RTConfigTheme.accent();

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0f, startY, width, h, barCol);
            if (startY <= 2) {
                nvg.drawLine(vg, 0f, endY - 0.5f, width, endY - 0.5f, 1f, RTConfigTheme.withAlpha(accent, 85));
            } else {
                nvg.drawLine(vg, 0f, startY + 0.5f, width, startY + 0.5f, 1f, RTConfigTheme.withAlpha(0xFFFFFFFF, 32));
            }
        });
        restoreMinecraftGuiState(false, 0, 0, 0, 0);
        return true;
    }

    public static boolean renderAnimatedButton(GuiButton button, Minecraft mc, int mouseX, int mouseY,
                                               boolean hovered, boolean isSlider, float sliderFraction) {
        if (button == null || !button.visible || mc == null) return false;
        if (!shouldSkinCurrentScreen()) return false;

        final boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int glX = 0, glY = 0, glW = 0, glH = 0;
        if (wasScissor) {
            SCISSOR_BOX.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, SCISSOR_BOX);
            glX = SCISSOR_BOX.get(0);
            glY = SCISSOR_BOX.get(1);
            glW = SCISSOR_BOX.get(2);
            glH = SCISSOR_BOX.get(3);
            if (glW <= 0 || glH <= 0) {
                return true;
            }
        }

        long now = System.currentTimeMillis();
        float dt = lastButtonTickMs == 0L ? 0.016f : Math.min(0.08f, Math.max(0.001f, (now - lastButtonTickMs) / 1000.0f));
        lastButtonTickMs = now;

        float prevHover = BUTTON_HOVERS.containsKey(button) ? BUTTON_HOVERS.get(button) : 0f;
        float targetHover = (button.enabled && hovered) ? 1f : 0f;
        float hoverAnim = prevHover + (targetHover - prevHover) * Math.min(1f, dt * 16f);
        BUTTON_HOVERS.put(button, hoverAnim);

        final float openProg = getScreenOpenProgress();
        final float slideY = wasScissor ? 0f : (1f - openProg) * 7f;
        final float bh = isSlider ? button.height : Math.max(15f, button.height * RTConfigTheme.buttonHeightScale());
        final float bx = button.xPosition;
        final float by = (isSlider ? button.yPosition : (button.yPosition + (button.height - bh) * 0.5f)) + slideY;
        final float bw = button.width;
        final float r = RTConfigTheme.buttonCornerRadiusPx(bh);

        final int accent = RTConfigTheme.accent();
        final int accentLight = RTConfigTheme.accentLight();
        final float alphaScale = wasScissor ? 1f : Math.max(0.15f, openProg);

        final ScaledResolution sr = new ScaledResolution(mc);
        final int sf = Math.max(1, sr.getScaleFactor());
        final float scX = glX / (float) sf;
        final float scW = glW / (float) sf;
        final float scH = glH / (float) sf;
        final float scY = (mc.displayHeight - (glY + glH)) / (float) sf;

        final String rawText = button.displayString == null ? "" : button.displayString;
        final ParsedLabel parsed = parseMinecraftLabel(rawText);
        final boolean singleBtn = RTConfigTheme.isButtonSingleColor();

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            Scissor sc = null;
            if (wasScissor) {
                sc = ScissorHelper.INSTANCE.scissor(vg, scX, scY, scW, scH);
            }

            if (isSlider) {
                float frac = Math.max(0f, Math.min(1f, sliderFraction));
                int bgFill = RTConfigTheme.isTransparentTheme()
                        ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alphaScale * 26f))
                        : RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), Math.round(alphaScale * 195f));
                int hovBg = RTConfigTheme.isTransparentTheme()
                        ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alphaScale * 44f))
                        : RTConfigTheme.withAlpha(RTConfigTheme.blend(bgFill, accent, 0.14f), Math.round(alphaScale * 218f));
                int fill = button.enabled ? RTConfigTheme.blend(bgFill, hovBg, hoverAnim) : RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), Math.round(alphaScale * 140f));
                int border = button.enabled
                        ? RTConfigTheme.blend(RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 185), accent, 0.25f + hoverAnim * 0.65f)
                        : RTConfigTheme.withAlpha(RTConfigTheme.divider(), 120);

                nvg.drawRoundedRect(vg, bx, by, bw, bh, fill, r);
                nvg.drawHollowRoundRect(vg, bx + 0.5f, by + 0.5f, bw - 1f, bh - 1f, border, r, hovered ? 1.15f : 0.95f);

                float padX = 6f;
                float trackW = Math.max(8f, bw - padX * 2f);
                float trackH = Math.max(3.5f, bh - 6f);
                float innerR = Math.max(2f, r - 2f);
                float fillW = Math.max(trackH, trackW * frac);

                nvg.drawRoundedRect(vg, bx + padX, by + 3f, trackW, trackH, RTConfigTheme.withAlpha(0xFF000000, 75), innerR);
                if (frac > 0.005f) {
                    int barCol = RTConfigTheme.withAlpha(accent, Math.round(alphaScale * (110f + hoverAnim * 65f)));
                    nvg.drawRoundedRect(vg, bx + padX, by + 3f, fillW, trackH, barCol, innerR);
                }
                float thumbX = bx + padX + (trackW - 4f) * frac;
                nvg.drawRoundedRect(vg, thumbX, by + 2.5f, 4f, bh - 5f,
                        RTConfigTheme.withAlpha(hovered ? 0xFFFFFFFF : RTConfigTheme.text90(), Math.round(alphaScale * 245f)), 2f);
            } else {
                int restRaw = RTConfigTheme.buttonFill(false, false, false, !button.enabled, false, 0);
                int hovRaw = RTConfigTheme.buttonFill(false, true, false, !button.enabled, false, 0);
                int fillBase = button.enabled ? RTConfigTheme.blend(restRaw, hovRaw, hoverAnim) : restRaw;
                int fill = scaleAlpha(fillBase, alphaScale);

                int borderRest = RTConfigTheme.buttonBorder(false, false, !button.enabled, false);
                int borderHov = RTConfigTheme.buttonBorder(false, true, !button.enabled, false);
                int border = scaleAlpha(button.enabled ? RTConfigTheme.blend(borderRest, borderHov, hoverAnim) : borderRest, alphaScale);

                nvg.drawRoundedRect(vg, bx, by, bw, bh, fill, r);
                if (!singleBtn && button.enabled && !RTConfigTheme.isTransparentTheme()) {
                    nvg.drawGradientRoundedRect(vg, bx + 1f, by + 1f, bw - 2f, Math.min(8f, bh * 0.4f),
                            RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alphaScale * 16f)),
                            0x00FFFFFF, Math.max(1f, r - 1f), NanoVGHelper.GradientDirection.DOWN);
                }
                nvg.drawHollowRoundRect(vg, bx + 0.5f, by + 0.5f, bw - 1f, bh - 1f, border, r,
                        (button.enabled && hovered) ? 1.15f : 0.95f);

                if (!singleBtn && button.enabled && hoverAnim > 0.04f && bw >= 64f) {
                    float barH = bh * (0.36f + hoverAnim * 0.28f);
                    nvg.drawRoundedRect(vg, bx + 3.5f, by + (bh - barH) * 0.5f, 2f, barH,
                            RTConfigTheme.withAlpha(accentLight, Math.round(hoverAnim * alphaScale * 240f)), 1f);
                }
            }

            if (!parsed.cleanText.isEmpty()) {
                int defaultTextCol = isSlider
                        ? (!button.enabled
                                ? RTConfigTheme.withAlpha(RTConfigTheme.text50(), Math.round(alphaScale * 195f))
                                : RTConfigTheme.withAlpha(hovered ? RTConfigTheme.text100() : RTConfigTheme.text90(), Math.round(alphaScale * 255f)))
                        : scaleAlpha(RTConfigTheme.buttonTextColor(false, hovered && button.enabled, !button.enabled, false), alphaScale);
                int finalCol = parsed.hasCustomColor
                        ? RTConfigTheme.withAlpha(parsed.customRgb, Math.round(alphaScale * (button.enabled ? 255f : 150f)))
                        : defaultTextCol;

                float baseFontSize = bh <= 18f ? 9.5f : (bh <= 22f ? 10.5f : 11.2f);
                float fontSize = baseFontSize * RTConfigTheme.buttonFontScale();
                String textToDraw = fitTextToWidth(nvg, vg, parsed.cleanText, Math.max(12f, bw - 12f), fontSize);
                nvg.drawCenteredText(vg, textToDraw, bx + bw * 0.5f, by + bh * 0.5f + 0.5f, finalCol, fontSize, Fonts.SEMIBOLD);
            }

            if (sc != null) {
                ScissorHelper.INSTANCE.resetScissor(vg, sc);
            }
        });

        restoreMinecraftGuiState(wasScissor, glX, glY, glW, glH);
        return true;
    }

    public static void renderTextFieldOutline(int x, int y, int width, int height, boolean focused) {
        if (!shouldSkinCurrentScreen()) return;
        final boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int glX = 0, glY = 0, glW = 0, glH = 0;
        if (wasScissor) {
            SCISSOR_BOX.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, SCISSOR_BOX);
            glX = SCISSOR_BOX.get(0);
            glY = SCISSOR_BOX.get(1);
            glW = SCISSOR_BOX.get(2);
            glH = SCISSOR_BOX.get(3);
            if (glW <= 0 || glH <= 0) return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        final ScaledResolution sr = new ScaledResolution(mc);
        final int sf = Math.max(1, sr.getScaleFactor());
        final float scX = glX / (float) sf;
        final float scW = glW / (float) sf;
        final float scH = glH / (float) sf;
        final float scY = (mc.displayHeight - (glY + glH)) / (float) sf;

        final int border = focused
                ? RTConfigTheme.accent()
                : RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 210);

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            Scissor sc = null;
            if (wasScissor) {
                sc = ScissorHelper.INSTANCE.scissor(vg, scX, scY, scW, scH);
            }
            NanoVGHelper.INSTANCE.drawHollowRoundRect(vg, x - 0.5f, y - 0.5f, width + 1f, height + 1f, border, 3.5f, focused ? 1.5f : 1.15f);
            if (sc != null) {
                ScissorHelper.INSTANCE.resetScissor(vg, sc);
            }
        });

        restoreMinecraftGuiState(wasScissor, glX, glY, glW, glH);
    }

    private static final class ParsedLabel {
        final String cleanText;
        final boolean hasCustomColor;
        final int customRgb;

        ParsedLabel(String cleanText, boolean hasCustomColor, int customRgb) {
            this.cleanText = cleanText;
            this.hasCustomColor = hasCustomColor;
            this.customRgb = customRgb;
        }
    }

    private static ParsedLabel parseMinecraftLabel(String raw) {
        if (raw == null || raw.isEmpty()) return new ParsedLabel("", false, 0xFFFFFFFF);
        if (raw.indexOf('\u00a7') < 0) return new ParsedLabel(raw, false, 0xFFFFFFFF);

        StringBuilder sb = new StringBuilder(raw.length());
        boolean hasColor = false;
        int col = 0xFFFFFFFF;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\u00a7' && i + 1 < raw.length()) {
                char code = Character.toLowerCase(raw.charAt(++i));
                if (code == 'r') {
                    hasColor = false;
                } else {
                    int mcCol = minecraftColorCode(code);
                    if (mcCol != 0) {
                        col = mcCol;
                        hasColor = true;
                    }
                }
            } else {
                sb.append(c);
            }
        }
        return new ParsedLabel(sb.toString(), hasColor, col);
    }

    private static int minecraftColorCode(char code) {
        switch (code) {
            case '0': return 0xFF1A1A1A;
            case '1': return 0xFF3B82F6;
            case '2': return 0xFF22C55E;
            case '3': return 0xFF06B6D4;
            case '4': return 0xFFEF4444;
            case '5': return 0xFFA855F7;
            case '6': return 0xFFF59E0B;
            case '7': return 0xFFB0B0B8;
            case '8': return 0xFF71717A;
            case '9': return 0xFF60A5FA;
            case 'a': return 0xFF4ADE80;
            case 'b': return 0xFF22D3EE;
            case 'c': return 0xFFF87171;
            case 'd': return 0xFFE879F9;
            case 'e': return 0xFFFACC15;
            case 'f': return 0xFFFFFFFF;
            default: return 0;
        }
    }

    private static String fitTextToWidth(NanoVGHelper nvg, long vg, String text, float maxW, float size) {
        if (text.length() <= 3) return text;
        if (nvg.getTextWidth(vg, text, size, Fonts.SEMIBOLD) <= maxW) return text;
        String cut = text;
        while (cut.length() > 3 && nvg.getTextWidth(vg, cut + "...", size, Fonts.SEMIBOLD) > maxW) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }

    private static int scaleAlpha(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int scaled = Math.max(0, Math.min(255, Math.round(a * factor)));
        return (argb & 0x00FFFFFF) | (scaled << 24);
    }

    private static void restoreMinecraftGuiState(boolean wasScissor, int glX, int glY, int glW, int glH) {
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.enableAlpha();
        GlStateManager.disableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        if (wasScissor) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(glX, glY, glW, glH);
        } else {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }
}
