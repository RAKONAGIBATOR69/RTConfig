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
import net.minecraft.client.gui.GuiOptionSlider;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenOptionsSounds;
import net.minecraft.client.gui.GuiSleepMP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.lang.reflect.Field;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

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
    private static final WeakHashMap<GuiButton, Float> SLIDER_VALUES = new WeakHashMap<>();
    private static final Map<Class<?>, Field> SLIDER_VALUE_FIELDS = new ConcurrentHashMap<>();
    private static final IntBuffer SCISSOR_BOX = BufferUtils.createIntBuffer(16);

    public static volatile boolean suppressVanillaButtonTextureDraw = false;

    private static GuiScreen lastScreen = null;
    private static long screenOpenMs = 0L;
    private static long lastButtonTickMs = 0L;

    private RTConfigMenuSkinRenderer() {
    }

    public static boolean isSliderButton(GuiButton button, Minecraft mc) {
        if (button == null) return false;
        if (button instanceof IRtSliderAccess || button instanceof GuiOptionSlider) return true;
        if (mc != null && mc.currentScreen instanceof GuiScreenOptionsSounds && button.id != 200) {
            return true;
        }
        String clsName = button.getClass().getName();
        return clsName.contains("GuiScreenOptionsSounds$") || clsName.endsWith("GuiSlider") || clsName.contains("Slider");
    }

    public static float resolveSliderFraction(GuiButton button, Minecraft mc) {
        if (button == null) return 0f;
        if (button instanceof IRtSliderAccess) {
            return Math.max(0f, Math.min(1f, ((IRtSliderAccess) button).rtconfig$getSliderValue()));
        }
        try {
            Class<?> cls = button.getClass();
            Field cached = SLIDER_VALUE_FIELDS.get(cls);
            if (cached == null) {
                Field best = null;
                for (Class<?> c = cls; c != null && c != GuiButton.class && c != Object.class; c = c.getSuperclass()) {
                    for (Field f : c.getDeclaredFields()) {
                        Class<?> t = f.getType();
                        if (t == float.class || t == double.class) {
                            f.setAccessible(true);
                            String fn = f.getName();
                            if ("sliderValue".equals(fn) || "volume".equals(fn) || "field_146156_o".equals(fn)) {
                                best = f;
                                break;
                            }
                            if (best == null) {
                                best = f;
                            }
                        }
                    }
                    if (best != null && ("sliderValue".equals(best.getName()) || "volume".equals(best.getName()) || "field_146156_o".equals(best.getName()))) {
                        break;
                    }
                }
                if (best != null) {
                    SLIDER_VALUE_FIELDS.put(cls, best);
                    cached = best;
                }
            }
            if (cached != null) {
                float val = (cached.getType() == double.class)
                        ? (float) cached.getDouble(button)
                        : cached.getFloat(button);
                if (!Float.isNaN(val) && !Float.isInfinite(val)) {
                    return Math.max(0f, Math.min(1f, val));
                }
            }
        } catch (Throwable ignored) {
        }

        // Fallback: parse percentage from displayString (e.g. "Master Volume: 75%")
        String txt = button.displayString;
        if (txt != null && txt.endsWith("%")) {
            int colon = txt.lastIndexOf(':');
            String tail = (colon >= 0 ? txt.substring(colon + 1) : txt).replace("%", "").trim();
            try {
                return Math.max(0f, Math.min(1f, Float.parseFloat(tail) / 100f));
            } catch (Throwable ignored) {
            }
        }
        return 0f;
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
        float cardW = Math.min(244f, Math.max(188f, sw - 28f));
        float cardH = 198f;
        float slideY = (1f - openProg) * 10f;
        float cardX = (sw - cardW) * 0.5f;
        float cardY = Math.max(14f, (sh / 4.0f) - 18f) + slideY;
        boolean transparent = RTConfigTheme.isTransparentTheme();
        int alpha = transparent ? Math.max(14, Math.round(openProg * 38f)) : Math.max(20, Math.round(openProg * 238f));

        int topFill = transparent ? RTConfigTheme.withAlpha(0xFFFFFFFF, alpha) : RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), alpha);
        int botFill = transparent ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.max(8, alpha - 10)) : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), alpha);
        nvg.drawGradientRoundedRect(vg, cardX, cardY, cardW, cardH, topFill, botFill, 14f, NanoVGHelper.GradientDirection.DOWN);
        nvg.drawLine(vg, cardX + 14f, cardY + 0.9f, cardX + cardW - 14f, cardY + 0.9f, 0.95f,
                RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(openProg * (transparent ? 65f : 38f))));
        nvg.drawHollowRoundRect(vg, cardX + 0.5f, cardY + 0.5f, cardW - 1f, cardH - 1f,
                RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.controlBorder(), accent, 0.45f), Math.round(openProg * 210f)),
                14f, 1.1f);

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
                float targetFrac = Math.max(0f, Math.min(1f, sliderFraction));
                Float prevFracObj = SLIDER_VALUES.get(button);
                boolean draggingNow = button.enabled && org.lwjgl.input.Mouse.isButtonDown(0) && hovered;
                float frac;
                if (prevFracObj == null || draggingNow) {
                    frac = targetFrac;
                } else {
                    float lerp = 1f - (float) Math.exp(-dt * 45.0);
                    frac = prevFracObj + (targetFrac - prevFracObj) * lerp;
                    if (Math.abs(targetFrac - frac) < 0.0015f) frac = targetFrac;
                }
                SLIDER_VALUES.put(button, frac);

                int bgTop = RTConfigTheme.isTransparentTheme()
                        ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alphaScale * (hovered ? 44f : 28f)))
                        : RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgCard(), RTConfigTheme.accent(), hovered ? 0.14f : 0.05f), Math.round(alphaScale * 212f));
                int bgBot = RTConfigTheme.isTransparentTheme()
                        ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alphaScale * (hovered ? 32f : 18f)))
                        : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), Math.round(alphaScale * 218f));
                int disabledFill = RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), Math.round(alphaScale * 145f));
                int border = button.enabled
                        ? RTConfigTheme.blend(RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 190), accent, 0.28f + hoverAnim * 0.65f)
                        : RTConfigTheme.withAlpha(RTConfigTheme.divider(), 120);

                if (button.enabled) {
                    nvg.drawGradientRoundedRect(vg, bx, by, bw, bh, bgTop, bgBot, r, NanoVGHelper.GradientDirection.DOWN);
                    if (!RTConfigTheme.isTransparentTheme()) {
                        nvg.drawGradientRoundedRect(vg, bx + 1f, by + 1f, bw - 2f, Math.min(7f, bh * 0.36f),
                                RTConfigTheme.withAlpha(0xFFFFFFFF, 18),
                                0x00FFFFFF, Math.max(1f, r - 1f), NanoVGHelper.GradientDirection.DOWN);
                    }
                    if (bw > r * 2.2f) {
                        nvg.drawLine(vg, bx + r, by + 0.85f, bx + bw - r, by + 0.85f, 0.8f,
                                RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alphaScale * (18f + hoverAnim * 36f))));
                    }
                } else {
                    nvg.drawRoundedRect(vg, bx, by, bw, bh, disabledFill, r);
                }
                nvg.drawHollowRoundRect(vg, bx + 0.5f, by + 0.5f, bw - 1f, bh - 1f, border, r, hovered ? 1.15f : 0.95f);

                // Soft ambient wash across filled portion of the slider control
                float padX = 9f;
                float trackW = Math.max(12f, bw - padX * 2f);
                if (frac > 0.006f) {
                    float washW = Math.max(4f, (bw - 2f) * frac);
                    nvg.drawGradientRoundedRect(vg, bx + 1f, by + 1f, washW, bh - 2f,
                            RTConfigTheme.withAlpha(accent, Math.round(alphaScale * (22f + hoverAnim * 20f))),
                            RTConfigTheme.withAlpha(accent, Math.round(alphaScale * (8f + hoverAnim * 12f))),
                            Math.max(1f, r - 1f), NanoVGHelper.GradientDirection.RIGHT);
                }

                // Crisp modern slider groove along the bottom third so text stays 100% legible
                float trackH = 3.6f;
                float trackY = by + bh - 5.4f;
                nvg.drawRoundedRect(vg, bx + padX, trackY, trackW, trackH, RTConfigTheme.withAlpha(0xFF000000, 125), 1.8f);
                nvg.drawHollowRoundRect(vg, bx + padX, trackY, trackW, trackH, RTConfigTheme.withAlpha(0xFFFFFFFF, 26), 1.8f, 0.7f);
                if (frac > 0.004f) {
                    float fillW = Math.max(trackH, trackW * frac);
                    nvg.drawGradientRoundedRect(vg, bx + padX, trackY, fillW, trackH,
                            RTConfigTheme.withAlpha(RTConfigTheme.accentDark(), Math.round(alphaScale * 245f)),
                            RTConfigTheme.withAlpha(accentLight, Math.round(alphaScale * 255f)),
                            1.8f, NanoVGHelper.GradientDirection.RIGHT);
                }

                float thumbCx = bx + padX + trackW * frac;
                float thumbCy = trackY + trackH * 0.5f;
                if (button.enabled && hoverAnim > 0.04f) {
                    nvg.drawCircle(vg, thumbCx, thumbCy, 5.8f + hoverAnim * 1.5f,
                            RTConfigTheme.withAlpha(accent, Math.round(hoverAnim * alphaScale * 82f)));
                }
                float knobR = button.enabled ? (3.5f + hoverAnim * 0.7f) : 2.9f;
                nvg.drawCircle(vg, thumbCx, thumbCy, knobR,
                        RTConfigTheme.withAlpha(hovered ? 0xFFFFFFFF : RTConfigTheme.text95(), Math.round(alphaScale * 250f)));
                nvg.drawCircle(vg, thumbCx, thumbCy, knobR * 0.45f,
                        RTConfigTheme.withAlpha(accent, Math.round(alphaScale * 245f)));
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
                            RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alphaScale * (14f + hoverAnim * 14f))),
                            0x00FFFFFF, Math.max(1f, r - 1f), NanoVGHelper.GradientDirection.DOWN);
                }
                if (!singleBtn && button.enabled && bw > r * 2.2f) {
                    nvg.drawLine(vg, bx + r, by + 0.85f, bx + bw - r, by + 0.85f, 0.85f,
                            RTConfigTheme.withAlpha(accentLight, Math.round(alphaScale * (14f + hoverAnim * 50f))));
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
                                : RTConfigTheme.withAlpha(hovered ? RTConfigTheme.text100() : RTConfigTheme.text95(), Math.round(alphaScale * 255f)))
                        : scaleAlpha(RTConfigTheme.buttonTextColor(false, hovered && button.enabled, !button.enabled, false), alphaScale);
                int finalCol = parsed.hasCustomColor
                        ? RTConfigTheme.withAlpha(parsed.customRgb, Math.round(alphaScale * (button.enabled ? 255f : 150f)))
                        : defaultTextCol;

                float baseFontSize = bh <= 18f ? 9.0f : (bh <= 22f ? 9.8f : 10.6f);
                float fontSize = baseFontSize * RTConfigTheme.buttonFontScale();
                float labelBy = isSlider ? (by - 2.0f) : by;
                float labelBh = isSlider ? Math.max(10f, bh - 4.5f) : bh;
                Scissor innerTextSc = ScissorHelper.INSTANCE.scissor(vg, bx + 3f, by + 1f, Math.max(4f, bw - 6f), Math.max(4f, bh - 2f));
                drawWrappedButtonLabel(nvg, vg, parsed.cleanText, bx, labelBy, bw, labelBh, finalCol, fontSize);
                ScissorHelper.INSTANCE.resetScissor(vg, innerTextSc);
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

    private static void drawWrappedButtonLabel(NanoVGHelper nvg, long vg, String text,
                                               float bx, float by, float bw, float bh, int color, float preferredSize) {
        float maxW = Math.max(10f, bw - 12f);
        float centerX = bx + bw * 0.5f;
        float centerY = by + bh * 0.5f + 0.5f;

        if (nvg.getTextWidth(vg, text, preferredSize, Fonts.SEMIBOLD) <= maxW) {
            nvg.drawCenteredText(vg, text, centerX, centerY, color, preferredSize, Fonts.SEMIBOLD);
            return;
        }

        // Try slightly smaller single-line font first so standard option strings stay on one crisp line
        float shrunkSingle = Math.max(7.8f, preferredSize * 0.84f);
        if (nvg.getTextWidth(vg, text, shrunkSingle, Fonts.SEMIBOLD) <= maxW) {
            nvg.drawCenteredText(vg, text, centerX, centerY, color, shrunkSingle, Fonts.SEMIBOLD);
            return;
        }

        // Word-wrap into up to 2 clean centered lines when a button label is long
        if (bh >= 17f) {
            float wrapSize = Math.max(7.2f, Math.min(8.4f, preferredSize * 0.78f));
            List<String> lines = wrapTextLines(nvg, vg, text, maxW, wrapSize, 2);
            if (lines.size() > 1) {
                float lineStep = Math.min(wrapSize + 1.4f, (bh - 3f) / lines.size());
                float startY = centerY - ((lines.size() - 1) * lineStep) * 0.5f;
                for (int i = 0; i < lines.size(); i++) {
                    String ln = fitTextToWidth(nvg, vg, lines.get(i), maxW, wrapSize);
                    nvg.drawCenteredText(vg, ln, centerX, startY + i * lineStep, color, wrapSize, Fonts.SEMIBOLD);
                }
                return;
            }
        }

        String fitted = fitTextToWidth(nvg, vg, text, maxW, shrunkSingle);
        nvg.drawCenteredText(vg, fitted, centerX, centerY, color, shrunkSingle, Fonts.SEMIBOLD);
    }

    private static List<String> wrapTextLines(NanoVGHelper nvg, long vg, String text, float maxW, float size, int maxLines) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        String[] words = text.trim().split("\\s+");
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (w.isEmpty()) continue;
            if (current.length() == 0) {
                current.append(w);
            } else {
                String candidate = current + " " + w;
                if (nvg.getTextWidth(vg, candidate, size, Fonts.SEMIBOLD) <= maxW) {
                    current.append(' ').append(w);
                } else {
                    out.add(current.toString());
                    current.setLength(0);
                    current.append(w);
                    if (out.size() >= maxLines - 1) {
                        for (int j = i + 1; j < words.length; j++) {
                            current.append(' ').append(words[j]);
                        }
                        break;
                    }
                }
            }
        }
        if (current.length() > 0) {
            out.add(current.toString());
        }
        return out;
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
        GlStateManager.setActiveTexture(net.minecraft.client.renderer.OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(0);
        GlStateManager.disableBlend();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.disableAlpha();
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.disableLighting();
        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        if (wasScissor) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(glX, glY, glW, glH);
        } else {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }
}
