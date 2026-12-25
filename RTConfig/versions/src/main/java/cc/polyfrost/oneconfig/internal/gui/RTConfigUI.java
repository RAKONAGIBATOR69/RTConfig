package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;

/**
 * Lightweight, pure-Java declarative layout & widget toolkit (Elementa-style constraints
 * on top of verified NanoVGHelper primitives) enforcing strict anti-slop visual rules:
 * flat matte surfaces, 1px hairline dividers, left-aligned hierarchy, single theme accent,
 * and zero decorative glow/gradients across all studios and utility menus.
 */
public final class RTConfigUI {
    public static final float RADIUS_WINDOW = 8f;
    public static final float RADIUS_CONTROL = 5f;
    public static final float HEADER_HEIGHT = 44f;
    public static final float ROW_HEIGHT = 28f;
    public static final float PAD_OUTER = 14f;
    public static final float GAP_SM = 6f;
    public static final float GAP_MD = 10f;

    private RTConfigUI() {
    }

    public static void drawBackdrop(NanoVGHelper nvg, long vg, float sw, float sh) {
        nvg.drawRect(vg, 0f, 0f, sw, sh, 0xB80A0B0E);
    }

    public static void drawWindowFrame(NanoVGHelper nvg, long vg, float x, float y, float w, float h) {
        nvg.drawRoundedRect(vg, x, y, w, h, RTConfigTheme.bgMain(), RADIUS_WINDOW);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, RTConfigTheme.controlBorder(), RADIUS_WINDOW, 1.0f);
    }

    public static void drawPanel(NanoVGHelper nvg, long vg, float x, float y, float w, float h) {
        nvg.drawRoundedRect(vg, x, y, w, h, RTConfigTheme.bgSidebar(), RADIUS_CONTROL + 1f);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, RTConfigTheme.divider(), RADIUS_CONTROL + 1f, 1.0f);
    }

    public static void drawHeader(NanoVGHelper nvg, long vg, float x, float y, float w, String title, String meta) {
        nvg.drawText(vg, title, x + PAD_OUTER, y + HEADER_HEIGHT * 0.5f + 0.5f, RTConfigTheme.text100(), 13f, Fonts.BOLD);
        if (meta != null && !meta.isEmpty()) {
            float tw = nvg.getTextWidth(vg, title, 13f, Fonts.BOLD);
            nvg.drawText(vg, meta, x + PAD_OUTER + tw + 10f, y + HEADER_HEIGHT * 0.5f + 0.5f, RTConfigTheme.text50(), 9.2f, Fonts.MEDIUM);
        }
        nvg.drawLine(vg, x + 1f, y + HEADER_HEIGHT, x + w - 1f, y + HEADER_HEIGHT, 1f, RTConfigTheme.divider());
    }

    public static void drawSectionHeader(NanoVGHelper nvg, long vg, float x, float y, float w, String label) {
        nvg.drawText(vg, label, x, y + 8f, RTConfigTheme.text50(), 8.8f, Fonts.SEMIBOLD);
        nvg.drawLine(vg, x, y + 17f, x + w, y + 17f, 1f, RTConfigTheme.divider());
    }

    public static void drawButton(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                  String label, boolean primary, boolean hovered, boolean enabled) {
        int bg;
        int border;
        int fg;
        if (!enabled) {
            bg = RTConfigTheme.bgInput();
            border = RTConfigTheme.divider();
            fg = RTConfigTheme.text40();
        } else if (primary) {
            bg = hovered ? RTConfigTheme.accentHover() : RTConfigTheme.accent();
            border = bg;
            fg = RTConfigTheme.onAccent(255);
        } else {
            bg = hovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard();
            border = hovered ? RTConfigTheme.controlBorder() : RTConfigTheme.divider();
            fg = hovered ? RTConfigTheme.text100() : RTConfigTheme.text85();
        }
        nvg.drawRoundedRect(vg, x, y, w, h, bg, RADIUS_CONTROL);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, RADIUS_CONTROL, 1.0f);
        if (label != null && !label.isEmpty()) {
            nvg.drawCenteredText(vg, label, x + w * 0.5f, y + h * 0.5f + 0.4f, fg, 8.6f, Fonts.SEMIBOLD);
        }
    }

    public static void drawDivider(NanoVGHelper nvg, long vg, float x, float y, float w) {
        nvg.drawLine(vg, x, y, x + w, y, 1f, RTConfigTheme.divider());
    }

    public static void drawTextInput(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                     String text, String placeholder, boolean focused) {
        nvg.drawRoundedRect(vg, x, y, w, h, RTConfigTheme.bgInput(), RADIUS_CONTROL);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f,
                focused ? RTConfigTheme.accent() : RTConfigTheme.controlBorder(), RADIUS_CONTROL, 1.0f);
        boolean empty = text == null || text.isEmpty();
        String shown = empty ? (placeholder == null ? "" : placeholder) : text;
        int col = empty ? RTConfigTheme.text40() : RTConfigTheme.text95();
        nvg.drawText(vg, shown, x + 8f, y + h * 0.5f + 0.4f, col, 8.8f, Fonts.MEDIUM);
    }

    /**
     * Vertical cursor helper for clean constraint-free stacking of rows & sections.
     */
    public static final class VStack {
        public final float x;
        public final float w;
        public float y;

        public VStack(float x, float startY, float width) {
            this.x = x;
            this.y = startY;
            this.w = width;
        }

        public float take(float height, float gapAfter) {
            float top = y;
            y += height + gapAfter;
            return top;
        }

        public void space(float gap) {
            y += gap;
        }
    }

    public static boolean hit(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    public static boolean hit(int mx, int my, float[] rect) {
        return rect != null && rect.length >= 4
                && mx >= rect[0] && mx <= rect[0] + rect[2]
                && my >= rect[1] && my <= rect[1] + rect[3];
    }

    public static void setRect(float[] rect, float x, float y, float w, float h) {
        rect[0] = x;
        rect[1] = y;
        rect[2] = w;
        rect[3] = h;
    }
}
