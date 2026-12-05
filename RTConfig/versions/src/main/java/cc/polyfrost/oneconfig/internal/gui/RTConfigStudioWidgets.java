package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Font;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Shared OneConfig-styled NanoVG UI primitives, buttons, cards, sliders, switches,
 * and inputs for all RTConfig studios, Radio, Main Menu, and editors.
 */
public final class RTConfigStudioWidgets {

    private RTConfigStudioWidgets() {
    }

    public static class RTConfigStudioButton extends GuiButton {
        private boolean activeHighlight = false;
        private boolean destructive = false;
        private float cornerRadius = 8.0f;
        private float hoverAnim = 0.0f;
        private long lastFrameMs = 0L;

        public RTConfigStudioButton(int buttonId, int x, int y, int widthIn, int heightIn, String buttonText) {
            super(buttonId, x, y, widthIn, heightIn, buttonText);
        }

        public RTConfigStudioButton setActiveHighlight(boolean active) {
            this.activeHighlight = active;
            return this;
        }

        public RTConfigStudioButton setDestructive(boolean destructive) {
            this.destructive = destructive;
            return this;
        }

        public RTConfigStudioButton setCornerRadius(float radius) {
            this.cornerRadius = Math.max(2.0f, radius);
            return this;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (!this.visible || mc == null) return;

            final float x = this.xPosition;
            final float h = Math.max(16f, this.height * RTConfigTheme.buttonHeightScale());
            final float y = this.yPosition + (this.height - h) * 0.5f;
            final float w = this.width;
            this.hovered = mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h;

            long now = System.currentTimeMillis();
            float dt = lastFrameMs == 0L ? 0.016f : Math.min(0.08f, Math.max(0.001f, (now - lastFrameMs) / 1000.0f));
            lastFrameMs = now;
            float targetHover = (this.enabled && this.hovered) ? 1.0f : 0.0f;
            hoverAnim += (targetHover - hoverAnim) * Math.min(1.0f, dt * 14.0f);

            final float r = RTConfigTheme.buttonCornerRadiusPx(h);
            final String label = this.displayString == null ? "" : this.displayString;
            final float fontSize = (this.height <= 20f ? 10.5f : (this.height <= 24f ? 11.5f : 13.0f)) * RTConfigTheme.buttonFontScale();

            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                drawStudioButton(vg, x, y, w, h, r, label, fontSize, Fonts.SEMIBOLD,
                        this.enabled, this.hovered, hoverAnim, activeHighlight, destructive);
            });
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        }

        @Override
        public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
            if (!this.enabled || !this.visible) return false;
            float h = Math.max(16f, this.height * RTConfigTheme.buttonHeightScale());
            float y = this.yPosition + (this.height - h) * 0.5f;
            return mouseX >= this.xPosition && mouseY >= y && mouseX < this.xPosition + this.width && mouseY < y + h;
        }
    }

    /**
     * Renders an OneConfig-styled window/panel with rounded container fill and crisp border.
     */
    public static void drawStudioPanel(long vg, float x, float y, float w, float h, float radius, int fillArgb, int borderArgb) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float r = Math.max(0f, Math.min(radius, Math.min(w, h) * 0.5f));
        nvg.drawRoundedRect(vg, x, y, w, h, fillArgb, r);
        if (((borderArgb >>> 24) & 0xFF) > 0) {
            nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, borderArgb, r, 1.15f);
        }
    }

    /**
     * Renders an OneConfig sub-card inside a panel.
     */
    public static void drawStudioCard(long vg, float x, float y, float w, float h, float radius, int fillArgb, int borderArgb) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float r = Math.max(0f, Math.min(radius, Math.min(w, h) * 0.5f));
        nvg.drawRoundedRect(vg, x, y, w, h, fillArgb, r);
        if (((borderArgb >>> 24) & 0xFF) > 0) {
            nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, borderArgb, r, 1.0f);
        }
    }

    /**
     * Renders an OneConfig vector button inside an active NanoVG frame.
     */
    public static void drawStudioButton(long vg, float x, float y, float w, float h, float radius,
                                        String text, float fontSize, Font font,
                                        boolean enabled, boolean hovered, float hoverAnim,
                                        boolean activeHighlight, boolean destructive) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float r = Math.max(2f, Math.min(RTConfigTheme.buttonCornerRadiusPx(h), Math.min(w, h) * 0.5f));
        int baseBg = RTConfigTheme.buttonFill(activeHighlight, false, false, !enabled, destructive, 0);
        int hoverBg = RTConfigTheme.buttonFill(activeHighlight, true, false, !enabled, destructive, 0);
        int fill = enabled ? RTConfigTheme.blend(baseBg, hoverBg, Math.max(0f, Math.min(1f, hoverAnim))) : baseBg;
        int border = RTConfigTheme.buttonBorder(activeHighlight, hovered && enabled, !enabled, destructive);

        nvg.drawRoundedRect(vg, x, y, w, h, fill, r);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, 1.05f);

        int textColor = RTConfigTheme.buttonTextColor(activeHighlight, hovered && enabled, !enabled, destructive);
        if (text != null && !text.isEmpty()) {
            nvg.drawCenteredText(vg, text, x + w * 0.5f, y + h * 0.5f + 0.5f, textColor, fontSize * RTConfigTheme.buttonFontScale(), font == null ? Fonts.SEMIBOLD : font);
        }
    }

    /**
     * Renders an OneConfig slider track + glowing active bar + circular white thumb.
     */
    public static void drawStudioSlider(long vg, float x, float y, float w, float trackY, float fraction, boolean hovered, boolean dragging) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float frac = Math.max(0f, Math.min(1f, fraction));
        float trackH = 4.5f;
        float r = trackH * 0.5f;
        int accent = RTConfigTheme.accent();

        nvg.drawRoundedRect(vg, x, trackY - r, w, trackH, RTConfigTheme.controlNormal(), r);
        float fillW = Math.max(trackH, w * frac);
        if (frac > 0.005f) {
            nvg.drawRoundedRect(vg, x, trackY - r, fillW, trackH, accent, r);
        }

        float thumbX = x + w * frac;
        float thumbR = (hovered || dragging) ? 6.5f : 5.5f;
        if (hovered || dragging) {
            nvg.drawCircle(vg, thumbX, trackY, thumbR + 2.5f, RTConfigTheme.withAlpha(accent, 75));
        }
        nvg.drawCircle(vg, thumbX, trackY, thumbR, 0xFFFFFFFF);
    }

    /**
     * Renders an OneConfig toggle switch pill.
     */
    public static void drawStudioSwitch(long vg, float x, float y, boolean checked, boolean hovered) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float w = 36f;
        float h = 18f;
        int bg = checked
                ? (hovered ? RTConfigTheme.accentHover() : RTConfigTheme.accent())
                : (hovered ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal());
        nvg.drawRoundedRect(vg, x, y, w, h, bg, h * 0.5f);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f,
                checked ? RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 210) : RTConfigTheme.controlBorder(),
                h * 0.5f, 1.0f);
        float knobX = checked ? (x + w - 9f) : (x + 9f);
        nvg.drawCircle(vg, knobX, y + h * 0.5f, 6.2f, 0xFFFFFFFF);
    }

    /**
     * Renders an OneConfig rounded input field with optional placeholder and caret.
     */
    public static void drawStudioTextField(long vg, float x, float y, float w, float h, String value, String placeholder,
                                           boolean focused, boolean showCaret) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float r = 7f;
        int border = focused ? RTConfigTheme.accent() : RTConfigTheme.controlBorder();
        nvg.drawRoundedRect(vg, x, y, w, h, RTConfigTheme.bgInput(), r);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, focused ? 1.3f : 1.0f);

        String shown = value == null ? "" : value;
        boolean empty = shown.isEmpty();
        String text = empty ? (placeholder == null ? "" : placeholder) : shown;
        int color = empty ? RTConfigTheme.text50() : RTConfigTheme.text95();
        float fontSize = 11.5f;
        float textX = x + 9f;
        float textY = y + h * 0.5f + 0.5f;

        if (!text.isEmpty()) {
            // Trim left edge visually if text overflows
            float maxTextW = w - 20f;
            while (!empty && text.length() > 1 && nvg.getTextWidth(vg, text, fontSize, Fonts.MEDIUM) > maxTextW) {
                text = text.substring(1);
            }
            nvg.drawText(vg, text, textX, textY, color, fontSize, Fonts.MEDIUM);
        }

        if (focused && showCaret) {
            float tw = empty ? 0f : nvg.getTextWidth(vg, text, fontSize, Fonts.MEDIUM);
            float cx = Math.min(x + w - 8f, textX + tw + 1.5f);
            nvg.drawLine(vg, cx, y + 5f, cx, y + h - 5f, 1.3f, RTConfigTheme.text100());
        }
    }

    /**
     * Standalone convenience wrappers (for existing Studio GUI calls outside a batch NanoVG pass).
     */
    public static void drawRoundedPanel(float x, float y, float w, float h, float radius, int fillArgb, int borderArgb) {
        if (w <= 0f || h <= 0f) return;
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            drawStudioCard(vg, x, y, w, h, radius, fillArgb, borderArgb);
        });
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void drawRoundedRect(float x, float y, float w, float h, float radius, int argb) {
        if (w <= 0f || h <= 0f) return;
        if (((argb >>> 24) & 0xFF) <= 0) return;
        float r = Math.max(0f, Math.min(radius, Math.min(w, h) * 0.5f));
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> NanoVGHelper.INSTANCE.drawRoundedRect(vg, x, y, w, h, argb, r));
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void drawHollowRoundedRect(float x, float y, float w, float h, float radius, float lineWidth, int argb) {
        if (w <= 0f || h <= 0f) return;
        if (((argb >>> 24) & 0xFF) <= 0) return;
        float r = Math.max(0f, Math.min(radius, Math.min(w, h) * 0.5f));
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> NanoVGHelper.INSTANCE.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, argb, r, lineWidth));
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void drawGradientRoundedPanel(float x, float y, float w, float h, float radius, int topArgb, int bottomArgb, int borderArgb) {
        if (w <= 0f || h <= 0f) return;
        float r = Math.max(0f, Math.min(radius, Math.min(w, h) * 0.5f));
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawGradientRoundedRect(vg, x, y, w, h, topArgb, bottomArgb, r, NanoVGHelper.GradientDirection.DOWN);
            if (((borderArgb >>> 24) & 0xFF) > 0) {
                nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, borderArgb, r, 1.05f);
            }
        });
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void drawClientPill(float x, float y, float w, float h, float radius, boolean selected, String text, FontRenderer fr) {
        float r = Math.max(2f, Math.min(radius, Math.min(w, h) * 0.5f));
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            drawStudioPill(vg, x, y, w, h, r, selected, text, 10.5f);
        });
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void drawStudioPill(long vg, float x, float y, float w, float h, float radius, boolean selected, String text, float fontSize) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float r = Math.max(2f, Math.min(radius, Math.min(w, h) * 0.5f));
        int accent = RTConfigTheme.accent();
        int fill = selected ? accent : RTConfigTheme.controlNormal();
        int border = selected ? RTConfigTheme.withAlpha(0xFFFFFFFF, 190) : RTConfigTheme.controlBorder();
        nvg.drawRoundedRect(vg, x, y, w, h, fill, r);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, 1.0f);
        if (text != null && !text.isEmpty()) {
            nvg.drawCenteredText(vg, text, x + w * 0.5f, y + h * 0.5f + 0.5f,
                    selected ? RTConfigTheme.onAccent(255) : RTConfigTheme.text85(), fontSize, Fonts.SEMIBOLD);
        }
    }

    private static final java.util.Map<String, Float> HOVER_MAP = new java.util.HashMap<>();
    private static long lastHoverTickMs = 0L;

    public static float smoothHover(String key, boolean hovered) {
        long now = System.currentTimeMillis();
        float dt = lastHoverTickMs == 0L ? 0.016f : Math.min(0.08f, Math.max(0.001f, (now - lastHoverTickMs) / 1000.0f));
        lastHoverTickMs = now;
        float cur = HOVER_MAP.containsKey(key) ? HOVER_MAP.get(key) : 0f;
        float target = hovered ? 1.0f : 0.0f;
        float next = cur + (target - cur) * Math.min(1.0f, dt * 16.0f);
        HOVER_MAP.put(key, next);
        return next;
    }

    public static void drawStudioHeader(long vg, float x, float y, float w, cc.polyfrost.oneconfig.renderer.asset.SVG icon, String title, String subtitle) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        int accent = RTConfigTheme.accent();
        nvg.drawRoundedRect(vg, x + 16, y + 14, 28, 28, RTConfigTheme.withAlpha(accent, 35), 8f);
        if (icon != null) {
            nvg.drawSvg(vg, icon, x + 22, y + 20, 16, 16, accent);
        }
        nvg.drawText(vg, title, x + 54, y + 22, RTConfigTheme.text100(), 14f, Fonts.SEMIBOLD);
        if (subtitle != null && !subtitle.isEmpty()) {
            nvg.drawText(vg, subtitle, x + 54, y + 36, RTConfigTheme.text60(), 10.5f, Fonts.REGULAR);
        }
        nvg.drawLine(vg, x, y + 54, x + w, y + 54, 1f, RTConfigTheme.divider());
    }

    public static float computeStudioScale(int screenW, int screenH, float panelW, float panelH, float margin) {
        float availW = Math.max(120f, screenW - margin);
        float availH = Math.max(100f, screenH - margin);
        float s = Math.min(1.0f, Math.min(availW / Math.max(1f, panelW), availH / Math.max(1f, panelH)));
        return Math.max(0.35f, Math.min(1.0f, s));
    }

    public static float computeStudioOriginX(int screenW, float panelW, float scale) {
        return (screenW - panelW * scale) * 0.5f;
    }

    public static float computeStudioOriginY(int screenH, float panelH, float scale) {
        return (screenH - panelH * scale) * 0.5f;
    }

    public static int toStudioMouse(int rawMouseCoord, float originCoord, float scale) {
        float s = scale <= 0.001f ? 1.0f : scale;
        return Math.round((rawMouseCoord - originCoord) / s);
    }
}
