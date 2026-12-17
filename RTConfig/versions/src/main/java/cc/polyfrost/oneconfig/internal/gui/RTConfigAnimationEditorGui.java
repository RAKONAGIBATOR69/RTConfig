package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;

import java.io.IOException;

/**
 * Pure OneConfig NanoVG Animation Studio GUI for Chat & Tab animations:
 * - Chat/Tab mode switcher pills, Reset, Done
 * - NanoVG Speed / Duration, Distance & Line-Slide sliders
 * - Smooth multi-segment Easing Curve graph drawn with NanoVG lines
 * - Live animated BedWars Chat & Tab NanoVG preview + timeline scrubber
 */
public class RTConfigAnimationEditorGui extends GuiScreen {
    private static final int MODE_CHAT = 0;
    private static final int MODE_TAB = 1;

    private static final int PANEL_W = 548;
    private static final int PANEL_H = 336;

    private static final int SLIDER_NONE = -1;
    private static final int SLIDER_DURATION = 0;
    private static final int SLIDER_DISTANCE = 1;
    private static final int SLIDER_LINE_SLIDE = 2;
    private static final int SLIDER_SCRUBBER = 3;

    private final GuiScreen parentScreen;
    private int mode;
    private int activeSlider = SLIDER_NONE;

    private boolean autoLoop = true;
    private boolean playing = true;
    private float previewProgress = 0f;
    private long lastFrameMs = 0L;
    private long pauseHoldMs = 0L;

    public RTConfigAnimationEditorGui(GuiScreen parentScreen, int initialMode) {
        this.parentScreen = parentScreen;
        this.mode = initialMode == MODE_TAB ? MODE_TAB : MODE_CHAT;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
    }

    private void closeStudio() {
        RTConfigInterfaceConfig.getInstance().save();
        this.mc.displayGuiScreen(parentScreen);
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        RTConfigInterfaceConfig.getInstance().save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            closeStudio();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private void stepPreviewTimer() {
        long now = System.currentTimeMillis();
        long dt = lastFrameMs == 0L ? 16L : Math.min(80L, Math.max(1L, now - lastFrameMs));
        lastFrameMs = now;
        if (!playing || activeSlider == SLIDER_SCRUBBER) return;

        int dur = Math.max(60, mode == MODE_CHAT ? RTConfigInterfaceConfig.chatOpenDurationMs : RTConfigInterfaceConfig.tabOpenDurationMs);
        if (previewProgress < 1f) {
            previewProgress = Math.min(1f, previewProgress + (float) dt / (float) dur);
            pauseHoldMs = 0L;
        } else if (autoLoop) {
            pauseHoldMs += dt;
            if (pauseHoldMs >= 550L) {
                previewProgress = 0f;
                pauseHoldMs = 0L;
            }
        }
    }

    private float uiScale() {
        return RTConfigStudioWidgets.computeStudioScale(this.width, this.height, PANEL_W, PANEL_H, 24f);
    }

    private int localX(int rawX) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawX, RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, s), s);
    }

    private int localY(int rawY) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawY, RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, s), s);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        stepPreviewTimer();

        final boolean ru = RTConfigI18n.isRussian();
        final int accent = RTConfigTheme.accent();
        final float scale = uiScale();
        final float tx = RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, scale);
        final float ty = RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, scale);
        final int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, tx, scale);
        final int my = RTConfigStudioWidgets.toStudioMouse(mouseY, ty, scale);
        final int left = 0;
        final int top = 0;

        final boolean enabled = (mode == MODE_CHAT) ? RTConfigInterfaceConfig.animatedChat : RTConfigInterfaceConfig.animatedTab;
        final int duration = (mode == MODE_CHAT) ? RTConfigInterfaceConfig.chatOpenDurationMs : RTConfigInterfaceConfig.tabOpenDurationMs;
        final int distance = (mode == MODE_CHAT) ? RTConfigInterfaceConfig.chatSlideOffsetPx : RTConfigInterfaceConfig.tabSlideOffsetPx;
        final int easing = (mode == MODE_CHAT) ? RTConfigInterfaceConfig.chatEasing : RTConfigInterfaceConfig.tabEasing;
        final int dir = (mode == MODE_CHAT) ? RTConfigInterfaceConfig.chatOpenDirection : RTConfigInterfaceConfig.tabOpenDirection;
        final boolean fade = (mode == MODE_CHAT) ? RTConfigInterfaceConfig.chatFadeAlpha : RTConfigInterfaceConfig.tabFadeAlpha;
        final boolean scalePop = (mode == MODE_CHAT) ? RTConfigInterfaceConfig.chatScalePop : RTConfigInterfaceConfig.tabScalePop;
        final float eased = RTConfigOverlayRenderer.applyEasing(previewProgress, easing);

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0x9E060508);
            nvg.translate(vg, tx, ty);
            nvg.scale(vg, scale, scale);

            RTConfigStudioWidgets.drawStudioPanel(vg, left, top, PANEL_W, PANEL_H, 16f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 248), RTConfigTheme.controlBorder());

            // Header
            nvg.drawRoundedRect(vg, left + 16, top + 14, 28, 28, RTConfigTheme.withAlpha(accent, 34), 8f);
            nvg.drawHollowRoundRect(vg, left + 16, top + 14, 28, 28, RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 120), 8f, 1.0f);
            nvg.drawSvg(vg, SVGs.FADERS_HORIZONTAL_BOLD, left + 22, top + 20, 16, 16, RTConfigTheme.accentLight());
            nvg.drawText(vg, ru ? "Редактор анимаций" : "Animation Editor", left + 54, top + 28, RTConfigTheme.text100(), 13.5f, Fonts.SEMIBOLD);

            // Top Mode Tabs + Reset + Done
            boolean hChat = inBox(mx, my, left + 190, top + 15, 86, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, left + 190, top + 15, 86, 24, 7f,
                    ru ? "Чат" : "Chat", 11f, Fonts.SEMIBOLD, true, hChat,
                    RTConfigStudioWidgets.smoothHover("an_mchat", hChat), mode == MODE_CHAT, false);

            boolean hTab = inBox(mx, my, left + 282, top + 15, 86, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, left + 282, top + 15, 86, 24, 7f,
                    "Tab", 11f, Fonts.SEMIBOLD, true, hTab,
                    RTConfigStudioWidgets.smoothHover("an_mtab", hTab), mode == MODE_TAB, false);

            boolean hReset = inBox(mx, my, left + PANEL_W - 166, top + 15, 68, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, left + PANEL_W - 166, top + 15, 68, 24, 7f,
                    ru ? "Сброс" : "Reset", 10.5f, Fonts.MEDIUM, true, hReset,
                    RTConfigStudioWidgets.smoothHover("an_rst", hReset), false, true);

            boolean hDone = inBox(mx, my, left + PANEL_W - 92, top + 15, 76, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, left + PANEL_W - 92, top + 15, 76, 24, 7f,
                    ru ? "Готово" : "Done", 11f, Fonts.SEMIBOLD, true, hDone,
                    RTConfigStudioWidgets.smoothHover("an_done", hDone), true, false);

            nvg.drawLine(vg, left, top + 52, left + PANEL_W, top + 52, 1f, RTConfigTheme.divider());

            // Left Column Controls
            int lx = left + 18;
            int lw = 252;
            int cy = top + 64;

            // Enable Row with Studio Switch
            RTConfigStudioWidgets.drawStudioCard(vg, lx, cy, lw, 26, 7f, RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());
            nvg.drawText(vg, mode == MODE_CHAT ? (ru ? "Анимация чата" : "Animated Chat") : (ru ? "Анимация Tab" : "Animated Tab"),
                    lx + 10, cy + 13.5f, RTConfigTheme.text95(), 11f, Fonts.SEMIBOLD);
            boolean hEn = inBox(mx, my, lx, cy, lw, 26);
            RTConfigStudioWidgets.drawStudioSwitch(vg, lx + lw - 44, cy + 4, enabled, hEn);
            cy += 34;

            // Duration Slider
            nvg.drawText(vg, ru ? "Длительность" : "Open Duration", lx, cy + 5, RTConfigTheme.text85(), 10.5f, Fonts.MEDIUM);
            nvg.drawText(vg, duration + " ms", lx + lw - nvg.getTextWidth(vg, duration + " ms", 10.5f, Fonts.SEMIBOLD),
                    cy + 5, RTConfigTheme.accentLight(), 10.5f, Fonts.SEMIBOLD);
            boolean hDur = inBox(mx, my, lx - 4, cy + 12, lw + 8, 16);
            RTConfigStudioWidgets.drawStudioSlider(vg, lx, cy + 12, lw, cy + 20,
                    (duration - 60f) / 740f, hDur, activeSlider == SLIDER_DURATION);
            cy += 34;

            // Distance Slider
            nvg.drawText(vg, ru ? "Дистанция сдвига" : "Slide Distance", lx, cy + 5, RTConfigTheme.text85(), 10.5f, Fonts.MEDIUM);
            nvg.drawText(vg, distance + " px", lx + lw - nvg.getTextWidth(vg, distance + " px", 10.5f, Fonts.SEMIBOLD),
                    cy + 5, RTConfigTheme.accentLight(), 10.5f, Fonts.SEMIBOLD);
            boolean hDist = inBox(mx, my, lx - 4, cy + 12, lw + 8, 16);
            RTConfigStudioWidgets.drawStudioSlider(vg, lx, cy + 12, lw, cy + 20,
                    distance / 120f, hDist, activeSlider == SLIDER_DISTANCE);
            cy += 34;

            // Incoming Line Slide (Chat) or Tip (Tab)
            if (mode == MODE_CHAT) {
                String lsVal = RTConfigInterfaceConfig.chatLineSlideMs == 0 ? (ru ? "Выкл" : "Off") : (RTConfigInterfaceConfig.chatLineSlideMs + " ms");
                nvg.drawText(vg, ru ? "Выезд новых строк" : "Incoming Line Slide", lx, cy + 5, RTConfigTheme.text85(), 10.5f, Fonts.MEDIUM);
                nvg.drawText(vg, lsVal, lx + lw - nvg.getTextWidth(vg, lsVal, 10.5f, Fonts.SEMIBOLD),
                        cy + 5, RTConfigTheme.accentLight(), 10.5f, Fonts.SEMIBOLD);
                boolean hLs = inBox(mx, my, lx - 4, cy + 12, lw + 8, 16);
                RTConfigStudioWidgets.drawStudioSlider(vg, lx, cy + 12, lw, cy + 20,
                        RTConfigInterfaceConfig.chatLineSlideMs / 600f, hLs, activeSlider == SLIDER_LINE_SLIDE);
            } else {
                RTConfigStudioWidgets.drawStudioCard(vg, lx, cy + 2, lw, 24, 6f, RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());
                nvg.drawCenteredText(vg, ru ? "Тяните ползунки для плавности Tab" : "Tune sliders to adjust Tab smoothness",
                        lx + lw * 0.5f, cy + 14.5f, RTConfigTheme.text60(), 9.8f, Fonts.REGULAR);
            }
            cy += 34;

            // Easing Curve Pills
            nvg.drawText(vg, ru ? "Кривая (Easing):" : "Easing Curve:", lx, cy + 4, RTConfigTheme.text80(), 10f, Fonts.MEDIUM);
            cy += 13;
            String[] easeShort = {"Expo", "Quad", "Cubic", "Back", "Lin"};
            int pillW = (lw - 12) / 5;
            for (int i = 0; i < 5; i++) {
                int px = lx + i * (pillW + 3);
                boolean hov = inBox(mx, my, px, cy, pillW, 19);
                RTConfigStudioWidgets.drawStudioButton(vg, px, cy, pillW, 19, 5.5f, easeShort[i], 9.8f, Fonts.SEMIBOLD,
                        true, hov, RTConfigStudioWidgets.smoothHover("an_e_" + i, hov), easing == i, false);
            }
            cy += 25;

            // Direction Selector Pills
            nvg.drawText(vg, ru ? "Направление:" : "Direction:", lx, cy + 4, RTConfigTheme.text80(), 10f, Fonts.MEDIUM);
            cy += 13;
            String[] dirNames = mode == MODE_CHAT
                    ? (ru ? new String[]{"Снизу", "Слева", "Сверху", "Центр"} : new String[]{"Up", "Right", "Down", "Pop"})
                    : (ru ? new String[]{"Сверху", "Снизу", "Центр", "Слева"} : new String[]{"Down", "Up", "Scale", "Right"});
            int dirW = (lw - 9) / 4;
            for (int i = 0; i < 4; i++) {
                int px = lx + i * (dirW + 3);
                boolean hov = inBox(mx, my, px, cy, dirW, 19);
                RTConfigStudioWidgets.drawStudioButton(vg, px, cy, dirW, 19, 5.5f, dirNames[i], 9.8f, Fonts.SEMIBOLD,
                        true, hov, RTConfigStudioWidgets.smoothHover("an_d_" + i, hov), dir == i, false);
            }
            cy += 25;

            // Fade & Scale Pop toggles
            int halfW = (lw - 6) / 2;
            boolean hFade = inBox(mx, my, lx, cy, halfW, 20);
            RTConfigStudioWidgets.drawStudioButton(vg, lx, cy, halfW, 20, 6f,
                    (ru ? "Альфа: " : "Fade: ") + (fade ? "ON" : "OFF"), 9.8f, Fonts.SEMIBOLD,
                    true, hFade, RTConfigStudioWidgets.smoothHover("an_fade", hFade), fade, false);

            boolean hPop = inBox(mx, my, lx + halfW + 6, cy, halfW, 20);
            RTConfigStudioWidgets.drawStudioButton(vg, lx + halfW + 6, cy, halfW, 20, 6f,
                    "Scale Pop: " + (scalePop ? "ON" : "OFF"), 9.8f, Fonts.SEMIBOLD,
                    true, hPop, RTConfigStudioWidgets.smoothHover("an_pop", hPop), scalePop, false);
            cy += 26;

            // Quick Speed Presets
            int p3W = (lw - 6) / 3;
            String[] pLabels = {
                    ru ? "Резко 130" : "Snap 130",
                    ru ? "Баланс 200" : "Balance 200",
                    ru ? "Шёлк 340" : "Silky 340"
            };
            for (int i = 0; i < 3; i++) {
                int px = lx + i * (p3W + 3);
                boolean hov = inBox(mx, my, px, cy, p3W, 20);
                RTConfigStudioWidgets.drawStudioButton(vg, px, cy, p3W, 20, 6f, pLabels[i], 9.5f, Fonts.MEDIUM,
                        true, hov, RTConfigStudioWidgets.smoothHover("an_p_" + i, hov), false, false);
            }

            // Right Column: Graph + Live Preview + Scrubber
            int rx = left + 286;
            int rw = 244;
            int ry = top + 64;

            // Easing Curve Plot Card
            int graphH = 106;
            RTConfigStudioWidgets.drawStudioCard(vg, rx, ry, rw, graphH, 10f, RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());
            nvg.drawText(vg, ru ? "График плавности" : "Smoothness Curve", rx + 10, ry + 13, RTConfigTheme.text85(), 10.5f, Fonts.SEMIBOLD);

            float gx = rx + 14f;
            float gy = ry + 26f;
            float gw = rw - 28f;
            float gh = graphH - 38f;
            nvg.drawLine(vg, gx, gy + gh, gx + gw, gy + gh, 1.0f, RTConfigTheme.withAlpha(0xFFFFFFFF, 50));
            nvg.drawLine(vg, gx, gy, gx, gy + gh, 1.0f, RTConfigTheme.withAlpha(0xFFFFFFFF, 50));

            // Multi-segment smooth curve plotted cleanly via nvg.drawLine
            int steps = 36;
            float prevPx = gx;
            float prevPy = gy + gh - RTConfigOverlayRenderer.applyEasing(0f, easing) * gh;
            for (int i = 1; i <= steps; i++) {
                float t = (float) i / (float) steps;
                float e = RTConfigOverlayRenderer.applyEasing(t, easing);
                float nextPx = gx + t * gw;
                float nextPy = gy + gh - e * gh;
                nvg.drawLine(vg, prevPx, prevPy, nextPx, nextPy, 2.2f, accent);
                prevPx = nextPx;
                prevPy = nextPy;
            }
            float dotX = gx + previewProgress * gw;
            float dotY = gy + gh - eased * gh;
            nvg.drawCircle(vg, dotX, dotY, 4.5f, RTConfigTheme.withAlpha(accent, 90));
            nvg.drawCircle(vg, dotX, dotY, 3.0f, 0xFFFFFFFF);

            // Live Preview Box
            int py = ry + graphH + 10;
            int ph = 114;
            RTConfigStudioWidgets.drawStudioCard(vg, rx, py, rw, ph, 10f, 0xFF131926, RTConfigTheme.controlBorder());
            nvg.drawText(vg, (ru ? "Превью (" : "Live Preview (") + Math.round(eased * 100f) + "%)",
                    rx + 10, py + 13, RTConfigTheme.text85(), 10.5f, Fonts.SEMIBOLD);
            drawLivePreviewNanoVG(nvg, vg, rx + 10, py + 24, rw - 20, ph - 32, eased, dir, distance, fade, scalePop, enabled);

            // Timeline Scrubber & Play/Loop
            int sy = py + ph + 10;
            boolean hPlay = inBox(mx, my, rx, sy, 50, 20);
            RTConfigStudioWidgets.drawStudioButton(vg, rx, sy, 50, 20, 6f,
                    playing ? (ru ? "Пауза" : "Pause") : (ru ? "Старт" : "Play"), 9.8f, Fonts.SEMIBOLD,
                    true, hPlay, RTConfigStudioWidgets.smoothHover("an_play", hPlay), playing, false);

            boolean hLoop = inBox(mx, my, rx + 54, sy, 46, 20);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + 54, sy, 46, 20, 6f,
                    ru ? "Цикл" : "Loop", 9.8f, Fonts.SEMIBOLD,
                    true, hLoop, RTConfigStudioWidgets.smoothHover("an_loop", hLoop), autoLoop, false);

            float barX = rx + 106f;
            float barW = rw - 106f;
            boolean hScrub = inBox(mx, my, barX - 4, sy, barW + 8, 20);
            RTConfigStudioWidgets.drawStudioSlider(vg, barX, sy, barW, sy + 10f,
                    previewProgress, hScrub, activeSlider == SLIDER_SCRUBBER);
            nvg.resetTransform(vg);
        });

        GlStateManager.color(1f, 1f, 1f, 1f);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawLivePreviewNanoVG(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                       float eased, int dir, int distance, boolean fade, boolean scalePop, boolean enabled) {
        float t = enabled ? eased : 1f;
        float inv = 1f - t;
        float dx = 0f;
        float dy = 0f;
        float scale = 1f;
        float scaledDist = distance * 0.4f;

        if (enabled) {
            if (mode == MODE_CHAT) {
                if (dir == 0) dy = scaledDist * inv;
                else if (dir == 1) dx = -scaledDist * inv;
                else if (dir == 2) dy = -scaledDist * inv;
                if (scalePop) scale = 0.88f + 0.12f * t;
            } else {
                if (dir == 0) dy = -scaledDist * inv;
                else if (dir == 1) dy = scaledDist * inv;
                else if (dir == 2) scale = 0.80f + 0.20f * t;
                else if (dir == 3) dx = -scaledDist * inv;
                if (scalePop && dir != 2) scale = 0.90f + 0.10f * t;
            }
        }

        int alpha = (enabled && fade) ? Math.max(25, Math.min(255, Math.round(t * 255f))) : 255;
        int bgColor = RTConfigTheme.withAlpha(0xFF0A080C, Math.round(alpha * 0.72f));
        float cx = mode == MODE_CHAT ? x + 4f : x + w * 0.5f;
        float cy = mode == MODE_CHAT ? y + h - 4f : y + 4f;

        if (mode == MODE_CHAT) {
            float rawBx = x + 6f;
            float rawBh = 56f;
            float rawBy = y + h - rawBh - 2f;
            float rawBw = w - 12f;

            float bx = cx + dx + (rawBx - cx) * scale;
            float by = cy + dy + (rawBy - cy) * scale;
            float bw = rawBw * scale;
            float bh = rawBh * scale;
            float fSize = 9.5f * scale;

            nvg.drawRoundedRect(vg, bx, by, bw, bh, bgColor, 6f * scale);
            nvg.drawText(vg, "[BEDWARS] Bed destroyed!", bx + 7f * scale, by + 13f * scale, RTConfigTheme.withAlpha(0xFFFF7A7A, alpha), fSize, Fonts.SEMIBOLD);
            nvg.drawText(vg, "[VIP] Alex: inc mid!", bx + 7f * scale, by + 28f * scale, RTConfigTheme.withAlpha(0xFF8CFF9E, alpha), fSize, Fonts.MEDIUM);
            nvg.drawText(vg, "Steve: gg wp [x2]", bx + 7f * scale, by + 43f * scale, RTConfigTheme.withAlpha(0xFF9ED8FF, alpha), fSize, Fonts.MEDIUM);
        } else {
            float rawBx = x + 10f;
            float rawBy = y + 6f;
            float rawBw = w - 20f;
            float rawBh = 62f;

            float bx = cx + dx + (rawBx - cx) * scale;
            float by = cy + dy + (rawBy - cy) * scale;
            float bw = rawBw * scale;
            float bh = rawBh * scale;
            float fSize = 9.8f * scale;

            nvg.drawRoundedRect(vg, bx, by, bw, bh, bgColor, 6f * scale);
            nvg.drawText(vg, "Steve", bx + 9f * scale, by + 13f * scale, RTConfigTheme.withAlpha(0xFFFFFFFF, alpha), fSize, Fonts.MEDIUM);
            nvg.drawText(vg, "24ms", bx + bw - 36f * scale, by + 13f * scale, RTConfigTheme.withAlpha(0xFF55FF55, alpha), fSize, Fonts.SEMIBOLD);
            nvg.drawText(vg, "Alex", bx + 9f * scale, by + 30f * scale, RTConfigTheme.withAlpha(0xFFFFFFFF, alpha), fSize, Fonts.MEDIUM);
            nvg.drawText(vg, "68ms", bx + bw - 36f * scale, by + 30f * scale, RTConfigTheme.withAlpha(0xFF55FF55, alpha), fSize, Fonts.SEMIBOLD);
            nvg.drawText(vg, "Enemy", bx + 9f * scale, by + 47f * scale, RTConfigTheme.withAlpha(0xFFFF7A7A, alpha), fSize, Fonts.MEDIUM);
            nvg.drawText(vg, "142ms", bx + bw - 40f * scale, by + 47f * scale, RTConfigTheme.withAlpha(0xFFFFFF55, alpha), fSize, Fonts.SEMIBOLD);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton != 0) return;

        int mx = localX(mouseX);
        int my = localY(mouseY);
        int left = 0;
        int top = 0;

        // Top mode & action buttons
        if (inBox(mx, my, left + 190, top + 15, 86, 24)) {
            mode = MODE_CHAT;
            previewProgress = 0f;
            pauseHoldMs = 0L;
            return;
        }
        if (inBox(mx, my, left + 282, top + 15, 86, 24)) {
            mode = MODE_TAB;
            previewProgress = 0f;
            pauseHoldMs = 0L;
            return;
        }
        if (inBox(mx, my, left + PANEL_W - 166, top + 15, 68, 24)) {
            if (mode == MODE_CHAT) {
                RTConfigInterfaceConfig.chatOpenDurationMs = 200;
                RTConfigInterfaceConfig.chatEasing = 0;
                RTConfigInterfaceConfig.chatOpenDirection = 0;
                RTConfigInterfaceConfig.chatSlideOffsetPx = 24;
                RTConfigInterfaceConfig.chatFadeAlpha = true;
                RTConfigInterfaceConfig.chatScalePop = false;
                RTConfigInterfaceConfig.chatLineSlideMs = 160;
            } else {
                RTConfigInterfaceConfig.tabOpenDurationMs = 190;
                RTConfigInterfaceConfig.tabEasing = 0;
                RTConfigInterfaceConfig.tabOpenDirection = 0;
                RTConfigInterfaceConfig.tabSlideOffsetPx = 22;
                RTConfigInterfaceConfig.tabFadeAlpha = true;
                RTConfigInterfaceConfig.tabScalePop = true;
            }
            RTConfigInterfaceConfig.getInstance().save();
            previewProgress = 0f;
            return;
        }
        if (inBox(mx, my, left + PANEL_W - 92, top + 15, 76, 24)) {
            closeStudio();
            return;
        }

        int lx = left + 18;
        int lw = 252;
        int cy = top + 64;

        // Enable toggle
        if (inBox(mx, my, lx, cy, lw, 26)) {
            if (mode == MODE_CHAT) RTConfigInterfaceConfig.animatedChat = !RTConfigInterfaceConfig.animatedChat;
            else RTConfigInterfaceConfig.animatedTab = !RTConfigInterfaceConfig.animatedTab;
            previewProgress = 0f;
            return;
        }
        cy += 34;

        // Duration bar
        if (inBox(mx, my, lx - 4, cy + 12, lw + 8, 16)) {
            activeSlider = SLIDER_DURATION;
            applySliderDrag(mx);
            return;
        }
        cy += 34;

        // Distance bar
        if (inBox(mx, my, lx - 4, cy + 12, lw + 8, 16)) {
            activeSlider = SLIDER_DISTANCE;
            applySliderDrag(mx);
            return;
        }
        cy += 34;

        // Line slide bar
        if (mode == MODE_CHAT && inBox(mx, my, lx - 4, cy + 12, lw + 8, 16)) {
            activeSlider = SLIDER_LINE_SLIDE;
            applySliderDrag(mx);
            return;
        }
        cy += 34;

        // Easing pills
        cy += 13;
        int pillW = (lw - 12) / 5;
        for (int i = 0; i < 5; i++) {
            int px = lx + i * (pillW + 3);
            if (inBox(mx, my, px, cy, pillW, 19)) {
                if (mode == MODE_CHAT) RTConfigInterfaceConfig.chatEasing = i;
                else RTConfigInterfaceConfig.tabEasing = i;
                previewProgress = 0f;
                return;
            }
        }
        cy += 25;

        // Direction pills
        cy += 13;
        int dirW = (lw - 9) / 4;
        for (int i = 0; i < 4; i++) {
            int px = lx + i * (dirW + 3);
            if (inBox(mx, my, px, cy, dirW, 19)) {
                if (mode == MODE_CHAT) RTConfigInterfaceConfig.chatOpenDirection = i;
                else RTConfigInterfaceConfig.tabOpenDirection = i;
                previewProgress = 0f;
                return;
            }
        }
        cy += 25;

        // Fade & Scale Pop
        int halfW = (lw - 6) / 2;
        if (inBox(mx, my, lx, cy, halfW, 20)) {
            if (mode == MODE_CHAT) RTConfigInterfaceConfig.chatFadeAlpha = !RTConfigInterfaceConfig.chatFadeAlpha;
            else RTConfigInterfaceConfig.tabFadeAlpha = !RTConfigInterfaceConfig.tabFadeAlpha;
            previewProgress = 0f;
            return;
        }
        if (inBox(mx, my, lx + halfW + 6, cy, halfW, 20)) {
            if (mode == MODE_CHAT) RTConfigInterfaceConfig.chatScalePop = !RTConfigInterfaceConfig.chatScalePop;
            else RTConfigInterfaceConfig.tabScalePop = !RTConfigInterfaceConfig.tabScalePop;
            previewProgress = 0f;
            return;
        }
        cy += 26;

        // Presets
        int p3W = (lw - 6) / 3;
        int[] presetDurs = {130, 200, 340};
        int[] presetEasings = {0, 0, 2};
        for (int i = 0; i < 3; i++) {
            int px = lx + i * (p3W + 3);
            if (inBox(mx, my, px, cy, p3W, 20)) {
                if (mode == MODE_CHAT) {
                    RTConfigInterfaceConfig.animatedChat = true;
                    RTConfigInterfaceConfig.chatOpenDurationMs = presetDurs[i];
                    RTConfigInterfaceConfig.chatEasing = presetEasings[i];
                } else {
                    RTConfigInterfaceConfig.animatedTab = true;
                    RTConfigInterfaceConfig.tabOpenDurationMs = presetDurs[i];
                    RTConfigInterfaceConfig.tabEasing = presetEasings[i];
                }
                previewProgress = 0f;
                return;
            }
        }

        // Right column scrubber & buttons
        int rx = left + 286;
        int rw = 244;
        int sy = top + 64 + 106 + 10 + 114 + 10;
        if (inBox(mx, my, rx, sy, 50, 20)) {
            playing = !playing;
            if (playing && previewProgress >= 0.99f) previewProgress = 0f;
            return;
        }
        if (inBox(mx, my, rx + 54, sy, 46, 20)) {
            autoLoop = !autoLoop;
            return;
        }
        float barX = rx + 106f;
        float barW = rw - 106f;
        if (inBox(mx, my, barX - 4f, sy, barW + 8f, 20f)) {
            activeSlider = SLIDER_SCRUBBER;
            applySliderDrag(mx);
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        if (clickedMouseButton == 0 && activeSlider != SLIDER_NONE) {
            applySliderDrag(localX(mouseX));
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        if (activeSlider != SLIDER_NONE) {
            activeSlider = SLIDER_NONE;
            RTConfigInterfaceConfig.getInstance().save();
        }
    }

    private void applySliderDrag(int localMouseX) {
        int left = 0;
        int lx = left + 18;
        int lw = 252;

        if (activeSlider == SLIDER_SCRUBBER) {
            int rx = left + 286;
            int rw = 244;
            float barX = rx + 106f;
            float barW = rw - 106f;
            previewProgress = Math.max(0f, Math.min(1f, (localMouseX - barX) / Math.max(1f, barW)));
            return;
        }

        float norm = Math.max(0f, Math.min(1f, (float) (localMouseX - lx) / (float) lw));
        if (activeSlider == SLIDER_DURATION) {
            int val = Math.round((60f + norm * 740f) / 10f) * 10;
            if (mode == MODE_CHAT) RTConfigInterfaceConfig.chatOpenDurationMs = val;
            else RTConfigInterfaceConfig.tabOpenDurationMs = val;
        } else if (activeSlider == SLIDER_DISTANCE) {
            int val = Math.round((norm * 120f) / 2f) * 2;
            if (mode == MODE_CHAT) RTConfigInterfaceConfig.chatSlideOffsetPx = val;
            else RTConfigInterfaceConfig.tabSlideOffsetPx = val;
        } else if (activeSlider == SLIDER_LINE_SLIDE) {
            RTConfigInterfaceConfig.chatLineSlideMs = Math.round((norm * 600f) / 10f) * 10;
        }
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
