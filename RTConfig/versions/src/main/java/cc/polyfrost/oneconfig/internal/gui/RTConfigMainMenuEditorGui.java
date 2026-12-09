package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Mouse;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Pulse-inspired minimalistic Main Menu Layout Studio (100% NanoVG):
 * - Clean unobstructed live canvas with no bulky top bars or noisy permanent grids
 * - Contextual magnetic alignment guides & snap lines appear ONLY while actively dragging/resizing
 * - Floating glass bottom dock pill for Wallpaper, Dim slider, Alignment presets, Visibility, Reset & Done
 */
public class RTConfigMainMenuEditorGui extends GuiScreen {
    private static final int GRID = RTConfigMainMenuRenderer.GRID_SIZE;
    private static final int BTN_WALL = 0;
    private static final int BTN_CLEAR = 1;
    private static final int BTN_LAYOUT_CYCLE = 2;
    private static final int BTN_UNIFORM = 3;
    private static final int BTN_VISIBILITY = 4;
    private static final int BTN_RESET = 5;
    private static final int BTN_DONE = 6;

    private final GuiScreen parentScreen;
    private RTConfigMainMenuRenderer.MenuButtonSlot selectedSlot = null;
    private RTConfigMainMenuRenderer.MenuButtonSlot draggingSlot = null;
    private boolean resizingCorner = false;
    private boolean draggingDimSlider = false;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;
    private int alignCycleIndex = 0;

    private final float[][] btnRects = new float[7][4];
    private float dockX = 0f;
    private float dockY = 0f;
    private float dockW = 540f;
    private float dockH = 38f;
    private float dockScale = 1.0f;
    private float dimTrackX = 0f;
    private float dimTrackY = 0f;
    private float dimTrackW = 68f;
    private boolean layoutReady = false;

    public RTConfigMainMenuEditorGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        if (selectedSlot == null && !list.isEmpty()) {
            selectedSlot = list.get(0);
        }
    }

    private static int snapToGrid(int value) {
        return Math.round(value / (float) GRID) * GRID;
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        RTConfigMainMenuRenderer.INSTANCE.saveLayout();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && selectedSlot != null && draggingSlot == null) {
            int delta = wheel > 0 ? GRID : -GRID;
            selectedSlot.width = Math.max(72, Math.min(360, snapToGrid(selectedSlot.width + delta)));
            RTConfigMainMenuRenderer.INSTANCE.saveLayout();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            RTConfigMainMenuRenderer.INSTANCE.saveLayout();
            this.mc.displayGuiScreen(parentScreen);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        RTConfigMainMenuRenderer.INSTANCE.renderBackgroundLayer(this.width, this.height);
        final boolean ru = RTConfigI18n.isRussian();
        final int accent = RTConfigTheme.accent();
        final int accentLight = RTConfigTheme.accentLight();

        dockW = 564f;
        dockH = 38f;
        dockScale = Math.min(1.0f, Math.max(0.54f, (this.width - 24f) / dockW));
        dockX = (this.width - dockW * dockScale) * 0.5f;
        dockY = this.height - 14f - dockH * dockScale;

        final int dMouseX = RTConfigStudioWidgets.toStudioMouse(mouseX, dockX, dockScale);
        final int dMouseY = RTConfigStudioWidgets.toStudioMouse(mouseY, dockY, dockScale);

        if (draggingDimSlider && dimTrackW > 1f) {
            float df = Math.max(0f, Math.min(1f, (dMouseX - dimTrackX) / dimTrackW));
            RTConfigMainMenuConfig.backgroundDim = Math.round(df * 85f);
        }

        final List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        final boolean hasCustomBg = RTConfigMainMenuConfig.backgroundPath != null
                && !RTConfigMainMenuConfig.backgroundPath.trim().isEmpty();

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;

            // 1. Contextual Magnetic Alignment Guides — ONLY visible while actively dragging or resizing!
            if (draggingSlot != null) {
                int sx = draggingSlot.computeX(this.width);
                int sy = draggingSlot.computeY(this.height);
                int scx = sx + draggingSlot.width / 2;
                int scy = sy + draggingSlot.height / 2;

                // Whisper-subtle grid crosshair around dragged element
                for (int gx = Math.max(GRID, sx - GRID * 4); gx <= Math.min(this.width - GRID, sx + draggingSlot.width + GRID * 4); gx += GRID) {
                    nvg.drawLine(vg, gx, Math.max(8, sy - 42), gx, Math.min(dockY - 8, sy + draggingSlot.height + 42),
                            0.75f, RTConfigTheme.withAlpha(0xFFFFFFFF, 16));
                }

                // Center canvas axis snaps
                if (Math.abs(scx - this.width * 0.5f) <= 10f) {
                    nvg.drawLine(vg, this.width * 0.5f, 12f, this.width * 0.5f, dockY - 12f,
                            1.15f, RTConfigTheme.withAlpha(accentLight, 175));
                }
                if (Math.abs(scy - this.height * 0.5f) <= 10f) {
                    nvg.drawLine(vg, 12f, this.height * 0.5f, this.width - 12f, this.height * 0.5f,
                            1.15f, RTConfigTheme.withAlpha(accentLight, 175));
                }

                // Sibling edge snap lines
                for (RTConfigMainMenuRenderer.MenuButtonSlot other : list) {
                    if (other == draggingSlot) continue;
                    int ox = other.computeX(this.width);
                    int oy = other.computeY(this.height);
                    if (Math.abs(ox - sx) <= 2) {
                        nvg.drawLine(vg, ox, 12f, ox, dockY - 12f, 1.0f, RTConfigTheme.withAlpha(accent, 140));
                    }
                    if (Math.abs((ox + other.width) - (sx + draggingSlot.width)) <= 2) {
                        nvg.drawLine(vg, ox + other.width, 12f, ox + other.width, dockY - 12f, 0.9f, RTConfigTheme.withAlpha(accent, 110));
                    }
                    if (Math.abs(oy - sy) <= 2) {
                        nvg.drawLine(vg, 12f, oy, this.width - 12f, oy, 1.0f, RTConfigTheme.withAlpha(accent, 140));
                    }
                }

                // Dimension pill tooltip near active button
                String dimTag = draggingSlot.width + "×" + draggingSlot.height + "  •  " + sx + ", " + sy;
                float tagW = nvg.getTextWidth(vg, dimTag, 9.2f, Fonts.SEMIBOLD) + 14f;
                float tagY = Math.max(10f, sy - 22f);
                nvg.drawRoundedRect(vg, sx, tagY, tagW, 17f, 0xCC0D0E14, 5f);
                nvg.drawHollowRoundRect(vg, sx, tagY, tagW, 17f, RTConfigTheme.withAlpha(accent, 165), 5f, 0.85f);
                nvg.drawText(vg, dimTag, sx + 7f, tagY + 9f, 0xFFF4F6FA, 9.2f, Fonts.SEMIBOLD);
            }

            // 2. Minimal Top Hint Badge
            String topHint = ru
                    ? "Glass Dock Studio  •  ЛКМ: двигать  •  Уголок / Колёсико: размер  •  ПКМ: скрыть"
                    : "Glass Dock Studio  •  Drag: Move  •  Corner / Wheel: Size  •  RMB: Visibility";
            float hintW = Math.min(this.width - 28f, nvg.getTextWidth(vg, topHint, 9.6f, Fonts.MEDIUM) + 24f);
            float hintX = (this.width - hintW) * 0.5f;
            nvg.drawRoundedRect(vg, hintX, 10f, hintW, 20f, RTConfigTheme.withAlpha(0xFF0A0B10, 185), 10f);
            nvg.drawHollowRoundRect(vg, hintX, 10f, hintW, 20f, RTConfigTheme.withAlpha(0xFFFFFFFF, 26), 10f, 0.85f);
            nvg.drawCenteredText(vg, topHint, this.width * 0.5f, 20.5f, RTConfigTheme.text75(), 9.6f, Fonts.MEDIUM);

            // 3. Draggable Menu Buttons on Clean Canvas
            for (int i = 0; i < list.size(); i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot slot = list.get(i);
                int x = slot.computeX(this.width);
                int y = slot.computeY(this.height);
                boolean hov = mouseX >= x && mouseX <= x + slot.width && mouseY >= y && mouseY <= y + slot.height;
                boolean isSel = (slot == selectedSlot);
                boolean activeDrag = (slot == draggingSlot);

                if (slot.visible) {
                    RTConfigStudioWidgets.drawStudioButton(vg, x, y, slot.width, slot.height, 6.5f,
                            slot.getDisplayLabel(), 11.5f, Fonts.SEMIBOLD, true, hov || activeDrag,
                            (hov || activeDrag) ? 1f : 0f, slot.accent, false);
                } else {
                    nvg.drawRoundedRect(vg, x, y, slot.width, slot.height, 0x5212131A, 6.5f);
                    nvg.drawHollowRoundRect(vg, x, y, slot.width, slot.height, RTConfigTheme.withAlpha(0xFFFFFFFF, 38), 6.5f, 1.0f);
                    String lbl = slot.getDisplayLabel() + (ru ? " (скрыто)" : " (hidden)");
                    nvg.drawCenteredText(vg, lbl, x + slot.width * 0.5f, y + slot.height * 0.5f + 0.5f, RTConfigTheme.text50(), 10.2f, Fonts.MEDIUM);
                }

                // Minimal Pulse selection / hover frame + sleek corner resize handle
                if (isSel || hov || activeDrag) {
                    int ringCol = activeDrag ? 0xFFFFFFFF : (isSel ? accentLight : RTConfigTheme.withAlpha(accentLight, 150));
                    nvg.drawHollowRoundRect(vg, x - 1.5f, y - 1.5f, slot.width + 3f, slot.height + 3f, ringCol, 7.5f, isSel ? 1.25f : 0.9f);
                }
                if (isSel || hov) {
                    float hx = x + slot.width - 7.5f;
                    float hy = y + slot.height - 7.5f;
                    nvg.drawRoundedRect(vg, hx, hy, 5.5f, 5.5f, activeDrag && resizingCorner ? 0xFFFFFFFF : accentLight, 2f);
                }
            }

            // 4. Floating Pulse Bottom Glass Dock Pill
            nvg.translate(vg, dockX, dockY);
            nvg.scale(vg, dockScale, dockScale);

            nvg.drawGradientRoundedRect(vg, 0f, 0f, dockW, dockH,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 242),
                    RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 246),
                    19f, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawHollowRoundRect(vg, 0.5f, 0.5f, dockW - 1f, dockH - 1f,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, 36), 19f, 1.0f);

            float cx = 8f;
            float by = 7f;
            float bh = 24f;

            // Wallpaper + Clear chip
            float wWall = 90f;
            setRect(BTN_WALL, cx, by, wWall, bh);
            cx += wWall + 4f;

            float wClear = 26f;
            setRect(BTN_CLEAR, cx, by, wClear, bh);
            cx += wClear + 8f;

            // Hairline separator
            nvg.drawLine(vg, cx, 9f, cx, dockH - 9f, 1f, RTConfigTheme.withAlpha(0xFFFFFFFF, 26));
            cx += 9f;

            // Compact inline Dim slider
            String dimLabel = (ru ? "Тень " : "Dim ") + RTConfigMainMenuConfig.backgroundDim + "%";
            float dimLblW = nvg.getTextWidth(vg, dimLabel, 9.6f, Fonts.MEDIUM);
            nvg.drawText(vg, dimLabel, cx, by + 12.5f, RTConfigTheme.text75(), 9.6f, Fonts.MEDIUM);
            dimTrackX = cx + dimLblW + 7f;
            dimTrackY = by + 12f;
            dimTrackW = 64f;
            boolean hDim = inBox(dMouseX, dMouseY, dimTrackX - 4f, by, dimTrackW + 8f, bh);
            RTConfigStudioWidgets.drawStudioSlider(vg, dimTrackX, by, dimTrackW, dimTrackY,
                    RTConfigMainMenuConfig.backgroundDim / 85f, hDim, draggingDimSlider);
            cx = dimTrackX + dimTrackW + 10f;

            // Hairline separator
            nvg.drawLine(vg, cx, 9f, cx, dockH - 9f, 1f, RTConfigTheme.withAlpha(0xFFFFFFFF, 26));
            cx += 8f;

            // Layout cycle (Left / Center / Bottom Dock), Uniform size, Visibility toggle, Reset, Done
            float wAlign = 74f;
            setRect(BTN_LAYOUT_CYCLE, cx, by, wAlign, bh);
            cx += wAlign + 4f;

            float wUni = 58f;
            setRect(BTN_UNIFORM, cx, by, wUni, bh);
            cx += wUni + 4f;

            float wVis = 56f;
            setRect(BTN_VISIBILITY, cx, by, wVis, bh);
            cx += wVis + 4f;

            float wRst = 52f;
            setRect(BTN_RESET, cx, by, wRst, bh);

            float wDone = 62f;
            setRect(BTN_DONE, dockW - 8f - wDone, by, wDone, bh);
            layoutReady = true;

            String alignName = alignCycleIndex == 0 ? (ru ? "Макет: L" : "Align: L")
                    : (alignCycleIndex == 1 ? (ru ? "Макет: C" : "Align: C") : (ru ? "Макет: Док" : "Align: Dock"));
            String visName = (selectedSlot != null && !selectedSlot.visible)
                    ? (ru ? "Показ." : "Show")
                    : (ru ? "Скрыть" : "Hide");

            String[] labels = {
                    ru ? "Фон / GIF" : "Wallpaper",
                    "✕",
                    alignName,
                    ru ? "1 размер" : "Uniform",
                    visName,
                    ru ? "Сброс" : "Reset",
                    ru ? "Готово" : "Done"
            };

            for (int i = 0; i < labels.length; i++) {
                float[] r = btnRects[i];
                boolean hov = inBox(dMouseX, dMouseY, r[0], r[1], r[2], r[3]);
                boolean enabled = (i != BTN_CLEAR || hasCustomBg);
                boolean highlight = (i == BTN_DONE);
                boolean destructive = (i == BTN_CLEAR && hasCustomBg);
                RTConfigStudioWidgets.drawStudioButton(vg, r[0], r[1], r[2], r[3], 12f,
                        labels[i], 9.6f, Fonts.SEMIBOLD, enabled, hov,
                        RTConfigStudioWidgets.smoothHover("mm_dock_" + i, hov && enabled), highlight, destructive);
            }

            nvg.resetTransform(vg);
        });

        GlStateManager.color(1f, 1f, 1f, 1f);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void setRect(int idx, float x, float y, float w, float h) {
        btnRects[idx][0] = x;
        btnRects[idx][1] = y;
        btnRects[idx][2] = w;
        btnRects[idx][3] = h;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);

        if (mouseButton == 0 && layoutReady) {
            final boolean ru = RTConfigI18n.isRussian();
            final int dMouseX = RTConfigStudioWidgets.toStudioMouse(mouseX, dockX, dockScale);
            final int dMouseY = RTConfigStudioWidgets.toStudioMouse(mouseY, dockY, dockScale);
            boolean insideDock = dMouseX >= 0 && dMouseX <= dockW && dMouseY >= 0 && dMouseY <= dockH;

            if (insideDock) {
                if (hitBtn(dMouseX, dMouseY, BTN_WALL)) {
                    RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(
                            ru ? "Выберите фон (PNG/JPG/GIF)" : "Select Wallpaper (PNG/JPG/GIF)",
                            new String[]{"png", "jpg", "jpeg", "gif"},
                            path -> {
                                String clean = path == null ? "" : path.trim().replace("\"", "");
                                if (!clean.isEmpty() && new File(clean).isFile()) {
                                    RTConfigMainMenuConfig.backgroundPath = clean;
                                    RTConfigMainMenuConfig.backgroundPreset = 0;
                                    RTConfigMainMenuConfig.customMenuEnabled = true;
                                    RTConfigMainMenuConfig.getInstance().save();
                                    RTConfigMainMenuRenderer.INSTANCE.invalidateMedia();
                                }
                            }
                    );
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_CLEAR)) {
                    RTConfigMainMenuConfig.backgroundPath = "";
                    RTConfigMainMenuConfig.backgroundPreset = 0;
                    RTConfigMainMenuConfig.getInstance().save();
                    RTConfigMainMenuRenderer.INSTANCE.invalidateMedia();
                    return;
                }
                if (inBox(dMouseX, dMouseY, dimTrackX - 4f, dimTrackY - 11f, dimTrackW + 8f, 22f)) {
                    draggingDimSlider = true;
                    float df = Math.max(0f, Math.min(1f, (dMouseX - dimTrackX) / Math.max(1f, dimTrackW)));
                    RTConfigMainMenuConfig.backgroundDim = Math.round(df * 85f);
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_LAYOUT_CYCLE)) {
                    alignCycleIndex = (alignCycleIndex + 1) % 3;
                    applyAlignmentPreset(alignCycleIndex);
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_UNIFORM)) {
                    List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
                    RTConfigMainMenuRenderer.MenuButtonSlot ref = selectedSlot != null ? selectedSlot : (list.isEmpty() ? null : list.get(0));
                    int targetW = ref != null ? snapToGrid(ref.width) : 168;
                    int targetH = ref != null ? snapToGrid(ref.height) : 24;
                    for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
                        s.width = Math.max(72, targetW);
                        s.height = Math.max(24, targetH);
                    }
                    RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_VISIBILITY)) {
                    if (selectedSlot != null) {
                        selectedSlot.visible = !selectedSlot.visible;
                        RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    }
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_RESET)) {
                    RTConfigMainMenuRenderer.INSTANCE.resetDefaultSlots();
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_DONE)) {
                    RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    this.mc.displayGuiScreen(parentScreen);
                    return;
                }
                return;
            }
        }

        List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        for (int i = list.size() - 1; i >= 0; i--) {
            RTConfigMainMenuRenderer.MenuButtonSlot slot = list.get(i);
            int x = slot.computeX(this.width);
            int y = slot.computeY(this.height);
            if (mouseX >= x && mouseX <= x + slot.width && mouseY >= y && mouseY <= y + slot.height) {
                selectedSlot = slot;
                if (mouseButton == 1) {
                    slot.visible = !slot.visible;
                    RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    return;
                }
                if (mouseButton == 0) {
                    draggingSlot = slot;
                    resizingCorner = (mouseX >= x + slot.width - 12 && mouseY >= y + slot.height - 12);
                    dragOffsetX = mouseX - x;
                    dragOffsetY = mouseY - y;
                    return;
                }
            }
        }
    }

    private void applyAlignmentPreset(int mode) {
        List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        if (list.isEmpty()) return;
        float w = Math.max(1, this.width);
        float h = Math.max(1, this.height);

        if (mode == 0) {
            float xPct = Math.max(GRID * 2, snapToGrid(Math.round(w * 0.055f))) / w;
            for (int i = 0; i < list.size(); i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = list.get(i);
                s.width = 168;
                s.height = 24;
                s.xPct = xPct;
                s.yPct = 0.34f + i * 0.08f;
            }
        } else if (mode == 1) {
            for (int i = 0; i < list.size(); i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = list.get(i);
                s.width = 168;
                s.height = 24;
                s.xPct = snapToGrid(Math.round((w - s.width) * 0.5f)) / w;
                s.yPct = 0.30f + i * 0.08f;
            }
        } else {
            int count = list.size();
            int gap = 12;
            int btnW = snapToGrid(Math.max(72, Math.min(108, Math.round((w - GRID * 6 - gap * (count - 1)) / count))));
            int totalRowW = count * btnW + (count - 1) * gap;
            int startX = snapToGrid(Math.max(GRID, Math.round((w - totalRowW) * 0.5f)));
            int rowY = snapToGrid(Math.round(h * 0.72f));
            for (int i = 0; i < count; i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = list.get(i);
                s.width = btnW;
                s.height = 24;
                s.xPct = Math.min(w - btnW - GRID, startX + i * (btnW + gap)) / w;
                s.yPct = rowY / h;
            }
        }
        RTConfigMainMenuRenderer.INSTANCE.saveLayout();
    }

    private boolean hitBtn(int mx, int my, int idx) {
        float[] r = btnRects[idx];
        return inBox(mx, my, r[0], r[1], r[2], r[3]);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        if (draggingSlot == null) return;
        if (resizingCorner) {
            int rawW = mouseX - draggingSlot.computeX(this.width);
            int rawH = mouseY - draggingSlot.computeY(this.height);
            draggingSlot.width = Math.max(72, Math.min(360, snapToGrid(rawW)));
            draggingSlot.height = Math.max(24, Math.min(48, snapToGrid(rawH)));
        } else {
            int rawLeft = mouseX - dragOffsetX;
            int rawTop = mouseY - dragOffsetY;
            // Subtle magnetic center snap
            int centerDiff = (rawLeft + draggingSlot.width / 2) - (this.width / 2);
            int snappedLeft = Math.abs(centerDiff) <= 10
                    ? ((this.width - draggingSlot.width) / 2)
                    : snapToGrid(rawLeft);
            snappedLeft = Math.max(GRID, Math.min(this.width - draggingSlot.width - GRID, snappedLeft));
            int minTop = 36;
            int maxTop = Math.max(minTop, Math.round(dockY - draggingSlot.height - 10));
            int snappedTop = Math.max(minTop, Math.min(maxTop, snapToGrid(rawTop)));
            draggingSlot.xPct = snappedLeft / (float) Math.max(1, this.width);
            draggingSlot.yPct = snappedTop / (float) Math.max(1, this.height);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        if (draggingDimSlider) {
            draggingDimSlider = false;
            RTConfigMainMenuConfig.getInstance().save();
        }
        if (draggingSlot != null) {
            draggingSlot = null;
            resizingCorner = false;
            RTConfigMainMenuRenderer.INSTANCE.saveLayout();
        }
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
