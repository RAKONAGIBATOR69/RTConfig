package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigPalette;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Font;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;

import java.awt.Color;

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
     * Renders an OneConfig-styled window/panel adapting to V1 Classic / V2 Modern / V3 Glass.
     */
    public static void drawStudioPanel(long vg, float x, float y, float w, float h, float radius, int fillArgb, int borderArgb) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        boolean glass = Preferences.isGlassMenu() && !RTConfigTheme.isMinecraftTheme();
        boolean classic = Preferences.isClassicMenu() && !RTConfigTheme.isMinecraftTheme();
        float r = classic ? Math.min(4f, radius) : Math.max(0f, Math.min(radius, Math.min(w, h) * 0.5f));
        nvg.drawRoundedRect(vg, x, y, w, h, fillArgb, r);
        if (glass && w > 24f && h > 28f && (((fillArgb >>> 24) & 0xFF) > 20)) {
            nvg.drawGradientRoundedRect(vg, x + 1f, y + 1f, w - 2f, Math.min(64f, h * 0.35f),
                    RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 24), 0x00FFFFFF, Math.max(1f, r - 1f),
                    NanoVGHelper.GradientDirection.DOWN);
        }
        if (!classic && w > r * 2.4f && h > 16f && (((fillArgb >>> 24) & 0xFF) > 20)) {
            nvg.drawLine(vg, x + r, y + 0.9f, x + w - r, y + 0.9f, 0.9f,
                    RTConfigTheme.withAlpha(glass ? RTConfigTheme.accentLight() : 0xFFFFFFFF,
                            glass ? 76 : (RTConfigTheme.isTransparentTheme() ? 64 : 34)));
        }
        if (((borderArgb >>> 24) & 0xFF) > 0) {
            int usedBorder = glass ? RTConfigTheme.blend(borderArgb, RTConfigTheme.accentLight(), 0.25f) : borderArgb;
            nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, usedBorder, r, glass ? 1.2f : 1.15f);
        }
    }

    /**
     * Renders an OneConfig sub-card adapting to V1 Classic / V2 Modern / V3 Glass.
     */
    public static void drawStudioCard(long vg, float x, float y, float w, float h, float radius, int fillArgb, int borderArgb) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        boolean glass = Preferences.isGlassMenu() && !RTConfigTheme.isMinecraftTheme();
        boolean classic = Preferences.isClassicMenu() && !RTConfigTheme.isMinecraftTheme();
        float r = classic ? Math.min(4f, radius) : Math.max(0f, Math.min(radius, Math.min(w, h) * 0.5f));
        nvg.drawRoundedRect(vg, x, y, w, h, fillArgb, r);
        if (glass && w > 24f && h > 22f && (((fillArgb >>> 24) & 0xFF) > 16)) {
            nvg.drawGradientRoundedRect(vg, x + 1f, y + 1f, w - 2f, Math.min(26f, h * 0.45f),
                    RTConfigTheme.withAlpha(0xFFFFFFFF, 16), 0x00FFFFFF, Math.max(1f, r - 1f),
                    NanoVGHelper.GradientDirection.DOWN);
        }
        if (!classic && w > r * 2.4f && h > 14f && (((fillArgb >>> 24) & 0xFF) > 16)) {
            nvg.drawLine(vg, x + r, y + 0.85f, x + w - r, y + 0.85f, 0.85f,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, glass ? 54 : (RTConfigTheme.isTransparentTheme() ? 48 : 24)));
        }
        if (((borderArgb >>> 24) & 0xFF) > 0) {
            nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, borderArgb, r, 1.0f);
        }
    }

    /**
     * Renders an OneConfig vector button inside an active NanoVG frame with Fresnel specular rim & safe label fitting.
     */
    public static void drawStudioButton(long vg, float x, float y, float w, float h, float radius,
                                        String text, float fontSize, Font font,
                                        boolean enabled, boolean hovered, float hoverAnim,
                                        boolean activeHighlight, boolean destructive) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float r = Math.max(2f, Math.min(RTConfigTheme.buttonCornerRadiusPx(h), Math.min(w, h) * 0.5f));
        float ha = enabled ? Math.max(0f, Math.min(1f, hoverAnim)) : 0f;
        int baseBg = RTConfigTheme.buttonFill(activeHighlight, false, false, !enabled, destructive, 0);
        int hoverBg = RTConfigTheme.buttonFill(activeHighlight, true, false, !enabled, destructive, 0);
        int fill = enabled ? RTConfigTheme.blend(baseBg, hoverBg, ha) : baseBg;
        int border = RTConfigTheme.buttonBorder(activeHighlight, hovered && enabled, !enabled, destructive);

        int glowStyle = RTConfigTheme.getButtonGlowStyle();
        float glowPow = enabled ? (activeHighlight ? Math.max(0.45f, ha) : ha) : 0f;
        if (glowStyle != 2 && glowPow > 0.04f && !RTConfigTheme.isButtonSingleColor()) {
            int bloomCol = destructive ? 0xFFEF4444 : RTConfigTheme.accent();
            nvg.drawRoundedRect(vg, x - 2.5f, y - 2.5f, w + 5f, h + 5f,
                    RTConfigTheme.withAlpha(bloomCol, Math.round(glowPow * 34f)), r + 2.5f);
            nvg.drawRoundedRect(vg, x - 1.0f, y - 1.0f, w + 2f, h + 2f,
                    RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), Math.round(glowPow * 48f)), r + 1.0f);
        }

        nvg.drawRoundedRect(vg, x, y, w, h, fill, r);
        if (enabled && glowStyle == 0 && glowPow > 0.04f && w >= 20f && h >= 14f) {
            long nowMs = System.currentTimeMillis();
            int seed = (text == null ? 0 : Math.abs(text.hashCode()) % 17);
            float phase = (float) (((nowMs + seed * 290L) % 3100L) / 3100.0);
            float pulse = 0.5f + 0.5f * (float) Math.sin((nowMs / 1000.0) * 2.1 + seed);
            int glintA = destructive ? 0xFFEF4444 : RTConfigTheme.accent();
            int glintB = destructive ? 0xFFF97316 : RTConfigTheme.accentLight();
            int glintC = RTConfigTheme.blend(glintA, 0xFFA855F7, 0.35f);
            int glintCore = RTConfigTheme.blend(glintB, 0xFFFFFFFF, 0.45f);
            nvg.drawEnchantGlintOverlay(vg, x, y, w, h, r, glintA, glintB, glintC, glintCore, 3,
                    phase, pulse, ha, activeHighlight ? 0.85f : 0.72f * glowPow);
        }
        if (enabled && !RTConfigTheme.isButtonSingleColor() && h >= 14f) {
            nvg.drawGradientRoundedRect(vg, x + 1f, y + 1f, Math.max(2f, w - 2f), Math.min(10f, h * 0.42f),
                    RTConfigTheme.withAlpha(0xFFFFFFFF, activeHighlight ? 32 : Math.round(12f + ha * 16f)),
                    0x00FFFFFF, Math.max(1f, r - 1f), NanoVGHelper.GradientDirection.DOWN);
            if (w > r * 2.4f) {
                nvg.drawLine(vg, x + r, y + 0.85f, x + w - r, y + 0.85f, 0.85f,
                        RTConfigTheme.withAlpha(activeHighlight ? 0xFFFFFFFF : RTConfigTheme.accentLight(),
                                activeHighlight ? 64 : Math.round(14f + ha * 54f)));
            }
        }
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, (activeHighlight || (hovered && enabled)) ? 1.15f : 1.0f);

        int textColor = RTConfigTheme.buttonTextColor(activeHighlight, hovered && enabled, !enabled, destructive);
        if (text != null && !text.isEmpty()) {
            Font usedFont = font == null ? Fonts.SEMIBOLD : font;
            float fSize = fontSize * RTConfigTheme.buttonFontScale();
            float maxTextW = Math.max(10f, w - Math.min(14f, w * 0.2f));
            String drawn = fitStudioText(nvg, vg, text, maxTextW, fSize, usedFont);
            nvg.drawCenteredText(vg, drawn, x + w * 0.5f, y + h * 0.5f + 0.45f, textColor, fSize, usedFont);
        }
    }

    /**
     * Renders an OneConfig slider track + gradient active fill + ringed circular thumb.
     */
    public static void drawStudioSlider(long vg, float x, float y, float w, float trackY, float fraction, boolean hovered, boolean dragging) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float frac = Math.max(0f, Math.min(1f, fraction));
        float trackH = (hovered || dragging) ? 5.2f : 4.6f;
        float r = trackH * 0.5f;
        int accent = RTConfigTheme.accent();
        int accentLight = RTConfigTheme.accentLight();

        nvg.drawRoundedRect(vg, x, trackY - r, w, trackH, RTConfigTheme.bgInput(), r);
        nvg.drawHollowRoundRect(vg, x, trackY - r, w, trackH, RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 145), r, 0.75f);

        float fillW = Math.max(trackH, w * frac);
        if (frac > 0.005f) {
            nvg.drawGradientRoundedRect(vg, x, trackY - r, fillW, trackH,
                    RTConfigTheme.accentDark(), accentLight, r, NanoVGHelper.GradientDirection.RIGHT);
        }

        float thumbX = x + w * frac;
        float thumbR = dragging ? 6.6f : (hovered ? 6.2f : 5.4f);
        if (hovered || dragging) {
            nvg.drawCircle(vg, thumbX, trackY, thumbR + 3.0f, RTConfigTheme.withAlpha(accent, dragging ? 90 : 62));
        }
        nvg.drawCircle(vg, thumbX, trackY, thumbR, 0xFFFFFFFF);
        nvg.drawHollowRoundRect(vg, thumbX - thumbR, trackY - thumbR, thumbR * 2f, thumbR * 2f,
                (hovered || dragging) ? accentLight : RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 190), thumbR, 0.9f);
        nvg.drawCircle(vg, thumbX, trackY, thumbR * 0.42f, accent);
    }

    /**
     * Renders an OneConfig toggle switch pill with V3 Glass halo and tactile ring contrast.
     */
    public static void drawStudioSwitch(long vg, float x, float y, boolean checked, boolean hovered) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        boolean glass = Preferences.isGlassMenu() && !RTConfigTheme.isMinecraftTheme();
        float w = 36f;
        float h = 18f;
        if (glass && checked) {
            nvg.drawRoundedRect(vg, x - 2f, y - 2f, w + 4f, h + 4f,
                    RTConfigTheme.withAlpha(RTConfigTheme.accent(), hovered ? 70 : 42), (h + 4f) * 0.5f);
        }
        int bg = checked
                ? (hovered ? RTConfigTheme.accentHover() : RTConfigTheme.accent())
                : (hovered ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal());
        nvg.drawRoundedRect(vg, x, y, w, h, bg, h * 0.5f);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f,
                checked ? RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 220) : RTConfigTheme.controlBorder(),
                h * 0.5f, 1.0f);
        float knobX = checked ? (x + w - 9f) : (x + 9f);
        if (hovered) {
            nvg.drawCircle(vg, knobX, y + h * 0.5f, 8.2f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), checked ? 60 : 32));
        }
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
        boolean glass = Preferences.isGlassMenu() && !RTConfigTheme.isMinecraftTheme();
        boolean classic = Preferences.isClassicMenu() && !RTConfigTheme.isMinecraftTheme();
        float r = classic ? Math.min(4f, radius) : Math.max(2f, Math.min(radius, Math.min(w, h) * 0.5f));
        int accent = RTConfigTheme.accent();
        if (glass && selected) {
            nvg.drawRoundedRect(vg, x - 1.5f, y - 1.5f, w + 3f, h + 3f, RTConfigTheme.withAlpha(accent, 42), r + 1.5f);
        }
        int fill = selected ? accent : RTConfigTheme.controlNormal();
        int border = selected ? RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 210) : RTConfigTheme.controlBorder();
        nvg.drawRoundedRect(vg, x, y, w, h, fill, r);
        if (!classic && w > r * 2.2f) {
            nvg.drawLine(vg, x + r, y + 0.85f, x + w - r, y + 0.85f, 0.8f,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, selected ? (glass ? 82 : 60) : 22));
        }
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, 1.0f);
        if (text != null && !text.isEmpty()) {
            String drawn = fitStudioText(nvg, vg, text, Math.max(10f, w - 10f), fontSize, Fonts.SEMIBOLD);
            nvg.drawCenteredText(vg, drawn, x + w * 0.5f, y + h * 0.5f + 0.45f,
                    selected ? RTConfigTheme.onAccent(255) : RTConfigTheme.text85(), fontSize, Fonts.SEMIBOLD);
        }
    }

    public static float drawStudioBadge(long vg, float x, float y, String text, int color) {
        if (text == null || text.isEmpty()) return 0f;
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float tw = nvg.getTextWidth(vg, text, 8.8f, Fonts.SEMIBOLD);
        float bw = tw + 12f;
        float bh = 16f;
        nvg.drawRoundedRect(vg, x, y, bw, bh, RTConfigTheme.withAlpha(color, 36), 5f);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, bw - 1f, bh - 1f, RTConfigTheme.withAlpha(color, 155), 5f, 0.9f);
        nvg.drawCenteredText(vg, text, x + bw * 0.5f, y + bh * 0.5f + 0.4f, color, 8.8f, Fonts.SEMIBOLD);
        return bw;
    }

    private static String fitStudioText(NanoVGHelper nvg, long vg, String text, float maxW, float size, Font font) {
        if (text == null || text.isEmpty()) return "";
        if (nvg.getTextWidth(vg, text, size, font) <= maxW) return text;
        String cut = text;
        while (cut.length() > 2 && nvg.getTextWidth(vg, cut + "...", size, font) > maxW) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }

    private static final class HoverState {
        float value;
        long lastMs;
    }

    private static final java.util.Map<String, HoverState> HOVER_MAP = new java.util.HashMap<>();

    public static float smoothHover(String key, boolean hovered) {
        long now = System.currentTimeMillis();
        HoverState st = HOVER_MAP.get(key);
        if (st == null) {
            st = new HoverState();
            st.value = hovered ? 1.0f : 0.0f;
            st.lastMs = now;
            HOVER_MAP.put(key, st);
            return st.value;
        }
        float dt = Math.min(0.08f, Math.max(0.004f, (now - st.lastMs) / 1000.0f));
        st.lastMs = now;
        float target = hovered ? 1.0f : 0.0f;
        float lerp = 1.0f - (float) Math.exp(-dt * 36.0);
        st.value += (target - st.value) * lerp;
        if (Math.abs(target - st.value) < 0.008f) {
            st.value = target;
        }
        return st.value;
    }

    public static void drawStudioHeader(long vg, float x, float y, float w, cc.polyfrost.oneconfig.renderer.asset.SVG icon, String title, String subtitle) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        boolean glass = Preferences.isGlassMenu() && !RTConfigTheme.isMinecraftTheme();
        int accent = RTConfigTheme.accent();
        if (glass) {
            nvg.drawGradientRoundedRect(vg, x + 1f, y + 1f, w - 2f, 52f,
                    RTConfigTheme.withAlpha(accent, 22), 0x00000000, 12f, NanoVGHelper.GradientDirection.RIGHT);
        }
        nvg.drawRoundedRect(vg, x + 16, y + 13, 30, 30, RTConfigTheme.withAlpha(accent, glass ? 46 : 34), 8.5f);
        nvg.drawHollowRoundRect(vg, x + 16, y + 13, 30, 30, RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), glass ? 165 : 120), 8.5f, 1.0f);
        if (icon != null) {
            nvg.drawSvg(vg, icon, x + 23, y + 20, 16, 16, RTConfigTheme.accentLight());
        }
        nvg.drawText(vg, title, x + 56, y + 21.5f, RTConfigTheme.text100(), 14f, Fonts.SEMIBOLD);
        if (subtitle != null && !subtitle.isEmpty()) {
            nvg.drawText(vg, subtitle, x + 56, y + 36.5f, RTConfigTheme.text60(), 10.5f, Fonts.REGULAR);
        }
        nvg.drawLine(vg, x, y + 54, x + w, y + 54, 1f, glass ? RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 64) : RTConfigTheme.divider());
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

    public static int[] getUnifiedPalette(int maxCount) {
        return RTConfigPalette.getQuickSwatches(maxCount);
    }

    /**
     * Reusable inline HSB (+ optional Alpha) color picker popover for all Studio GUIs.
     * Writes newly chosen colors directly into RTConfigPalette custom slots.
     */
    public static final class StudioColorPickerState {
        public boolean open = false;
        private float popX;
        private float popY;
        private float hue = 0f;       // 0..360
        private float sat = 1f;       // 0..1
        private float bri = 1f;       // 0..1
        private int alpha = 255;      // 0..255
        private int dragMode = 0;     // 1 = HSB box, 2 = Hue bar, 3 = Alpha bar

        private static final float POP_W = 192f;
        private static final float POP_H_ALPHA = 178f;
        private static final float POP_H_SOLID = 158f;

        public void openAt(int initialArgb, float anchorX, float anchorY, float panelW, float panelH, boolean allowAlpha) {
            int argb = initialArgb;
            if (((argb >>> 24) & 0xFF) == 0) argb |= 0xFF000000;
            int r = (argb >>> 16) & 0xFF;
            int g = (argb >>> 8) & 0xFF;
            int b = argb & 0xFF;
            float[] hsb = Color.RGBtoHSB(r, g, b, null);
            this.hue = hsb[0] * 360f;
            this.sat = hsb[1];
            this.bri = hsb[2];
            this.alpha = allowAlpha ? ((argb >>> 24) & 0xFF) : 255;
            if (this.alpha < 16) this.alpha = 255;

            float popH = allowAlpha ? POP_H_ALPHA : POP_H_SOLID;
            this.popX = Math.max(8f, Math.min(panelW - POP_W - 8f, anchorX));
            this.popY = Math.max(58f, Math.min(panelH - popH - 8f, anchorY - popH - 6f));
            this.dragMode = 0;
            this.open = true;
        }

        public void close() {
            this.open = false;
            this.dragMode = 0;
        }

        public int getCurrentArgb() {
            int rgb = Color.HSBtoRGB(hue / 360f, Math.max(0f, Math.min(1f, sat)), Math.max(0f, Math.min(1f, bri)));
            return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0x00FFFFFF);
        }

        public void draw(long vg, int mx, int my, boolean allowAlpha) {
            if (!open) return;
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            boolean ru = RTConfigI18n.isRussian();
            float popH = allowAlpha ? POP_H_ALPHA : POP_H_SOLID;

            drawStudioPanel(vg, popX, popY, POP_W, popH, 10f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 252), RTConfigTheme.controlBorder());

            // HSB Saturation/Brightness square
            float bx = popX + 10f;
            float by = popY + 10f;
            float bw = 144f;
            float bh = 104f;
            int hueRgb = Color.HSBtoRGB(hue / 360f, 1f, 1f) | 0xFF000000;
            nvg.drawHSBBox(vg, bx, by, bw, bh, hueRgb);
            nvg.drawHollowRoundRect(vg, bx, by, bw, bh, RTConfigTheme.controlBorder(), 4f, 1f);

            float cx = bx + sat * bw;
            float cy = by + (1f - bri) * bh;
            nvg.drawCircle(vg, cx, cy, 4.5f, 0xFF000000);
            nvg.drawCircle(vg, cx, cy, 3.2f, 0xFFFFFFFF);

            // Vertical Hue bar
            float hx = bx + bw + 8f;
            float hw = 18f;
            int bands = 24;
            float segH = bh / bands;
            for (int i = 0; i < bands; i++) {
                float h0 = i / (float) bands;
                int c0 = Color.HSBtoRGB(h0, 1f, 1f) | 0xFF000000;
                nvg.drawRect(vg, hx, by + i * segH, hw, segH + 0.6f, c0);
            }
            nvg.drawHollowRoundRect(vg, hx, by, hw, bh, RTConfigTheme.controlBorder(), 4f, 1f);
            float hy = by + (hue / 360f) * bh;
            nvg.drawRoundedRect(vg, hx - 1.5f, hy - 2f, hw + 3f, 4f, 0xFFFFFFFF, 1.5f);

            float nextY = by + bh + 8f;
            if (allowAlpha) {
                float ax = popX + 10f;
                float aw = POP_W - 20f;
                float ah = 10f;
                nvg.drawRoundedRect(vg, ax, nextY, aw, ah, 0xFF202026, 4f);
                int solidRgb = getCurrentArgb() | 0xFF000000;
                nvg.drawGradientRoundedRect(vg, ax, nextY, aw, ah, solidRgb & 0x00FFFFFF, solidRgb, 4f, NanoVGHelper.GradientDirection.RIGHT);
                nvg.drawHollowRoundRect(vg, ax, nextY, aw, ah, RTConfigTheme.controlBorder(), 4f, 1f);
                float aKnobX = ax + (alpha / 255f) * aw;
                nvg.drawCircle(vg, aKnobX, nextY + ah * 0.5f, 5f, 0xFFFFFFFF);
                nextY += 18f;
            }

            // Preview Swatch + Hex + Apply / Cancel buttons
            int curArgb = getCurrentArgb();
            nvg.drawRoundedRect(vg, popX + 10f, nextY, 26f, 22f, curArgb, 5f);
            nvg.drawHollowRoundRect(vg, popX + 10f, nextY, 26f, 22f, RTConfigTheme.controlBorder(), 5f, 1f);

            float okX = popX + 42f;
            float okW = 90f;
            boolean okHov = mx >= okX && mx <= okX + okW && my >= nextY && my <= nextY + 22f;
            drawStudioButton(vg, okX, nextY, okW, 22f, 5.5f,
                    ru ? "+ В палитру" : "+ Apply", 9.6f, Fonts.SEMIBOLD, true, okHov,
                    smoothHover("sp_ok", okHov), true, false);

            float canX = popX + 136f;
            float canW = 46f;
            boolean canHov = mx >= canX && mx <= canX + canW && my >= nextY && my <= nextY + 22f;
            drawStudioButton(vg, canX, nextY, canW, 22f, 5.5f,
                    ru ? "Отм." : "Esc", 9.4f, Fonts.SEMIBOLD, true, canHov,
                    smoothHover("sp_cancel", canHov), false, true);
        }

        /**
         * @return null if not confirmed/still interacting, or Integer ARGB if Apply was clicked (saves to RTConfigPalette).
         */
        public Integer mouseClicked(int mx, int my, int button, boolean allowAlpha) {
            if (!open) return null;
            float popH = allowAlpha ? POP_H_ALPHA : POP_H_SOLID;
            if (mx < popX || mx > popX + POP_W || my < popY || my > popY + popH) {
                close();
                return null;
            }
            if (button != 0) return null;

            float bx = popX + 10f;
            float by = popY + 10f;
            float bw = 144f;
            float bh = 104f;
            float hx = bx + bw + 8f;
            float hw = 18f;

            if (mx >= bx && mx <= bx + bw && my >= by && my <= by + bh) {
                dragMode = 1;
                updateFromDrag(mx, my, allowAlpha);
                return null;
            }
            if (mx >= hx - 2f && mx <= hx + hw + 2f && my >= by && my <= by + bh) {
                dragMode = 2;
                updateFromDrag(mx, my, allowAlpha);
                return null;
            }

            float nextY = by + bh + 8f;
            if (allowAlpha) {
                float ax = popX + 10f;
                float aw = POP_W - 20f;
                if (mx >= ax - 3f && mx <= ax + aw + 3f && my >= nextY - 3f && my <= nextY + 13f) {
                    dragMode = 3;
                    updateFromDrag(mx, my, true);
                    return null;
                }
                nextY += 18f;
            }

            float okX = popX + 42f;
            if (mx >= okX && mx <= okX + 90f && my >= nextY && my <= nextY + 22f) {
                int chosen = getCurrentArgb();
                RTConfigPalette.addCustomColor(chosen);
                close();
                return chosen;
            }

            float canX = popX + 136f;
            if (mx >= canX && mx <= canX + 46f && my >= nextY && my <= nextY + 22f) {
                close();
                return null;
            }
            return null;
        }

        public boolean mouseClickMove(int mx, int my, boolean allowAlpha) {
            if (!open || dragMode == 0) return false;
            updateFromDrag(mx, my, allowAlpha);
            return true;
        }

        public void mouseReleased() {
            dragMode = 0;
        }

        private void updateFromDrag(int mx, int my, boolean allowAlpha) {
            float bx = popX + 10f;
            float by = popY + 10f;
            float bw = 144f;
            float bh = 104f;
            if (dragMode == 1) {
                this.sat = Math.max(0f, Math.min(1f, (mx - bx) / bw));
                this.bri = Math.max(0f, Math.min(1f, 1f - (my - by) / bh));
            } else if (dragMode == 2) {
                this.hue = Math.max(0f, Math.min(359.5f, ((my - by) / bh) * 360f));
            } else if (dragMode == 3 && allowAlpha) {
                float ax = popX + 10f;
                float aw = POP_W - 20f;
                this.alpha = Math.max(16, Math.min(255, Math.round(((mx - ax) / aw) * 255f)));
            }
        }
    }
}
