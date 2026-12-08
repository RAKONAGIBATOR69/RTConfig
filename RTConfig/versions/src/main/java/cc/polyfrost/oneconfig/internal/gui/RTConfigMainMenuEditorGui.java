package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Interactive 12px Grid-Snapped Minecraft Main Menu Layout Studio (100% pure NanoVG):
 * - Snaps all button positions and resize handles cleanly to a 12px grid
 * - Quick alignment presets: Left Stack, Center Stack, Bottom Row
 * - Responsive toolbar that fits any resolution cleanly without overflowing
 */
public class RTConfigMainMenuEditorGui extends GuiScreen {
    private static final int GRID = RTConfigMainMenuRenderer.GRID_SIZE;
    private static final int BTN_WALL = 0;
    private static final int BTN_CLEAR = 1;
    private static final int BTN_ALIGN_LEFT = 2;
    private static final int BTN_ALIGN_CENTER = 3;
    private static final int BTN_ALIGN_BOTTOM = 4;
    private static final int BTN_UNIFORM = 5;
    private static final int BTN_RESET = 6;
    private static final int BTN_DONE = 7;

    private final GuiScreen parentScreen;
    private RTConfigMainMenuRenderer.MenuButtonSlot draggingSlot = null;
    private boolean resizingCorner = false;
    private boolean draggingDimSlider = false;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;

    private final float[][] btnRects = new float[8][4];
    private float dimTrackX = 0f;
    private float dimTrackY = 0f;
    private float dimTrackW = 72f;
    private float toolbarBottomY = 44f;
    private boolean layoutReady = false;

    public RTConfigMainMenuEditorGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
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
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            RTConfigMainMenuRenderer.INSTANCE.saveLayout();
            this.mc.displayGuiScreen(parentScreen);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private float toolbarScale = 1.0f;

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        RTConfigMainMenuRenderer.INSTANCE.renderBackgroundLayer(this.width, this.height);
        final boolean ru = RTConfigI18n.isRussian();
        final int accent = RTConfigTheme.accent();

        final float tbDesignW = Math.max(this.width - 16f, 680f);
        final boolean twoRow = this.width < 740;
        final float barW = twoRow ? Math.max(460f, Math.min(680f, this.width - 16f)) : (this.width - 16f);
        toolbarScale = twoRow ? Math.min(1.0f, Math.max(0.55f, (this.width - 16f) / barW)) : 1.0f;
        final float tbTx = (this.width - barW * toolbarScale) * 0.5f;
        final int tbMouseX = RTConfigStudioWidgets.toStudioMouse(mouseX, tbTx, toolbarScale);
        final int tbMouseY = RTConfigStudioWidgets.toStudioMouse(mouseY, 0f, toolbarScale);

        if (draggingDimSlider && dimTrackW > 1f) {
            float df = Math.max(0f, Math.min(1f, (tbMouseX - dimTrackX) / dimTrackW));
            RTConfigMainMenuConfig.backgroundDim = Math.round(df * 85f);
        }

        final List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;

            float panelH = twoRow ? 58f : 34f;
            toolbarBottomY = (8f + panelH + 4f) * toolbarScale;

            // 12px Alignment Grid overlay
            for (int gx = GRID; gx < this.width; gx += GRID) {
                boolean major = (gx % (GRID * 4) == 0);
                nvg.drawLine(vg, gx, toolbarBottomY, gx, this.height - 32, 1.0f,
                        major ? RTConfigTheme.withAlpha(0xFFFFFFFF, 28) : RTConfigTheme.withAlpha(0xFFFFFFFF, 10));
            }
            for (int gy = (int) (Math.ceil(toolbarBottomY / GRID) * GRID); gy < this.height - 32; gy += GRID) {
                boolean major = (gy % (GRID * 4) == 0);
                nvg.drawLine(vg, 0, gy, this.width, gy, 1.0f,
                        major ? RTConfigTheme.withAlpha(0xFFFFFFFF, 28) : RTConfigTheme.withAlpha(0xFFFFFFFF, 10));
            }

            // Active snap guide lines while dragging/resizing
            if (draggingSlot != null) {
                int sx = draggingSlot.computeX(this.width);
                int sy = draggingSlot.computeY(this.height);
                nvg.drawLine(vg, sx, toolbarBottomY, sx, this.height - 32, 1.2f, RTConfigTheme.withAlpha(accent, 150));
                nvg.drawLine(vg, sx + draggingSlot.width, toolbarBottomY, sx + draggingSlot.width, this.height - 32, 1.2f, RTConfigTheme.withAlpha(accent, 95));
                nvg.drawLine(vg, 0, sy, this.width, sy, 1.2f, RTConfigTheme.withAlpha(accent, 150));
                nvg.drawLine(vg, 0, sy + draggingSlot.height, this.width, sy + draggingSlot.height, 1.2f, RTConfigTheme.withAlpha(accent, 95));
            }

            // Preview / Draggable Menu Buttons
            for (int i = 0; i < list.size(); i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot slot = list.get(i);
                int x = slot.computeX(this.width);
                int y = slot.computeY(this.height);
                boolean hov = mouseX >= x && mouseX <= x + slot.width && mouseY >= y && mouseY <= y + slot.height;
                boolean activeDrag = (slot == draggingSlot);

                if (slot.visible) {
                    RTConfigStudioWidgets.drawStudioButton(vg, x, y, slot.width, slot.height, 6.5f,
                            slot.getDisplayLabel(), 11.5f, Fonts.SEMIBOLD, true, hov || activeDrag,
                            (hov || activeDrag) ? 1f : 0f, slot.accent, false);
                } else {
                    RTConfigStudioWidgets.drawStudioCard(vg, x, y, slot.width, slot.height, 6.5f,
                            0x60141013, RTConfigTheme.withAlpha(accent, 150));
                    String lbl = slot.getDisplayLabel() + (ru ? " (скрыто)" : " (hidden)");
                    nvg.drawCenteredText(vg, lbl, x + slot.width * 0.5f, y + slot.height * 0.5f + 0.5f, RTConfigTheme.text60(), 10.5f, Fonts.MEDIUM);
                }

                // Grid corner resize handle
                float hx = x + slot.width - 8f;
                float hy = y + slot.height - 8f;
                nvg.drawRoundedRect(vg, hx, hy, 6.5f, 6.5f, activeDrag && resizingCorner ? 0xFFFFFFFF : accent, 2f);
            }

            // Responsive Top Toolbar (scales down proportionally on tiny viewports)
            nvg.translate(vg, tbTx, 0f);
            nvg.scale(vg, toolbarScale, toolbarScale);

            RTConfigStudioWidgets.drawStudioPanel(vg, 0f, 8f, barW, panelH, 10f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 244), RTConfigTheme.controlBorder());

            float x1 = 6f;
            float y1 = 13f;
            float bh = 22f;

            float wWall = twoRow ? 88f : 96f;
            float wClear = 60f;
            setRect(BTN_WALL, x1, y1, wWall, bh);
            x1 += wWall + 4f;
            setRect(BTN_CLEAR, x1, y1, wClear, bh);
            x1 += wClear + 8f;

            String dimLabel = (ru ? "Тень " : "Dim ") + RTConfigMainMenuConfig.backgroundDim + "%";
            float dimLabelW = nvg.getTextWidth(vg, dimLabel, 10f, Fonts.MEDIUM);
            nvg.drawText(vg, dimLabel, x1, y1 + 11.5f, RTConfigTheme.text85(), 10f, Fonts.MEDIUM);
            dimTrackX = x1 + dimLabelW + 8f;
            dimTrackY = y1 + 11f;
            dimTrackW = twoRow ? Math.max(60f, Math.min(96f, barW - dimTrackX - 88f)) : 76f;
            boolean hDim = inBox(tbMouseX, tbMouseY, dimTrackX - 4f, y1, dimTrackW + 8f, bh);
            RTConfigStudioWidgets.drawStudioSlider(vg, dimTrackX, y1, dimTrackW, dimTrackY,
                    RTConfigMainMenuConfig.backgroundDim / 85f, hDim, draggingDimSlider);

            float row2Y = twoRow ? 39f : y1;
            float x2 = twoRow ? 6f : (dimTrackX + dimTrackW + 10f);

            float wL = 48f;
            float wC = twoRow ? 56f : 62f;
            float wB = 54f;
            float wU = twoRow ? 74f : 82f;
            float wR = 54f;
            setRect(BTN_ALIGN_LEFT, x2, row2Y, wL, bh);
            x2 += wL + 4f;
            setRect(BTN_ALIGN_CENTER, x2, row2Y, wC, bh);
            x2 += wC + 4f;
            setRect(BTN_ALIGN_BOTTOM, x2, row2Y, wB, bh);
            x2 += wB + 6f;
            setRect(BTN_UNIFORM, x2, row2Y, wU, bh);
            x2 += wU + 4f;
            setRect(BTN_RESET, x2, row2Y, wR, bh);

            float wDone = 68f;
            setRect(BTN_DONE, barW - 6f - wDone, y1, wDone, bh);
            layoutReady = true;

            String[] labels = {
                    ru ? "Фон (GIF)" : "Wallpaper",
                    ru ? "Сброс BG" : "Clear BG",
                    ru ? "Слева" : "Left",
                    ru ? "Центр" : "Center",
                    ru ? "Снизу" : "Bottom",
                    ru ? "1 размер" : "Uniform",
                    ru ? "Сброс" : "Reset",
                    ru ? "Готово" : "Done"
            };
            for (int i = 0; i < labels.length; i++) {
                float[] r = btnRects[i];
                boolean hov = inBox(tbMouseX, tbMouseY, r[0], r[1], r[2], r[3]);
                boolean highlight = (i == BTN_DONE);
                boolean destructive = (i == BTN_CLEAR);
                RTConfigStudioWidgets.drawStudioButton(vg, r[0], r[1], r[2], r[3], 6f,
                        labels[i], 10f, Fonts.SEMIBOLD, true, hov,
                        RTConfigStudioWidgets.smoothHover("mm_" + i, hov), highlight, destructive);
            }
            nvg.resetTransform(vg);

            // Footer Hint Pill
            String hint = ru
                    ? "Сетка 12px  •  ЛКМ: двигать  •  Уголок: размер  •  ПКМ: скрыть/показать"
                    : "12px Grid Snap  •  LMB: Move  •  Corner: Resize  •  RMB: Toggle Visible";
            float hintFont = Math.min(10f, Math.max(7.5f, this.width / 54f));
            float hw = Math.min(this.width - 16f, nvg.getTextWidth(vg, hint, hintFont, Fonts.MEDIUM) + 22f);
            float hx = (this.width - hw) * 0.5f;
            RTConfigStudioWidgets.drawStudioCard(vg, hx, this.height - 26f, hw, 19f, 7.5f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 230), RTConfigTheme.controlBorder());
            nvg.drawCenteredText(vg, hint, this.width * 0.5f, this.height - 16f, RTConfigTheme.text85(), hintFont, Fonts.MEDIUM);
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

        if (mouseButton == 0 && layoutReady && mouseY <= toolbarBottomY) {
            final boolean ru = RTConfigI18n.isRussian();
            final boolean twoRow = this.width < 740;
            final float barW = twoRow ? Math.max(460f, Math.min(680f, this.width - 16f)) : (this.width - 16f);
            final float tbTx = (this.width - barW * toolbarScale) * 0.5f;
            final int tbMouseX = RTConfigStudioWidgets.toStudioMouse(mouseX, tbTx, toolbarScale);
            final int tbMouseY = RTConfigStudioWidgets.toStudioMouse(mouseY, 0f, toolbarScale);

            if (hitBtn(tbMouseX, tbMouseY, BTN_WALL)) {
                RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(
                        ru ? "Выберите фон (PNG/JPG/GIF)" : "Select Wallpaper (PNG/JPG/GIF)",
                        new String[]{"png", "jpg", "jpeg", "gif"},
                        path -> {
                            if (path != null && new File(path).isFile()) {
                                RTConfigMainMenuConfig.backgroundPath = path;
                                RTConfigMainMenuConfig.backgroundPreset = 0;
                                RTConfigMainMenuConfig.customMenuEnabled = true;
                                RTConfigMainMenuConfig.getInstance().save();
                                RTConfigMainMenuRenderer.INSTANCE.invalidateMedia();
                            }
                        }
                );
                return;
            }
            if (hitBtn(tbMouseX, tbMouseY, BTN_CLEAR)) {
                RTConfigMainMenuConfig.backgroundPath = "";
                RTConfigMainMenuConfig.backgroundPreset = 0;
                RTConfigMainMenuConfig.getInstance().save();
                RTConfigMainMenuRenderer.INSTANCE.invalidateMedia();
                return;
            }
            if (inBox(tbMouseX, tbMouseY, dimTrackX - 4f, dimTrackY - 11f, dimTrackW + 8f, 22f)) {
                draggingDimSlider = true;
                float df = Math.max(0f, Math.min(1f, (tbMouseX - dimTrackX) / Math.max(1f, dimTrackW)));
                RTConfigMainMenuConfig.backgroundDim = Math.round(df * 85f);
                return;
            }
            if (hitBtn(tbMouseX, tbMouseY, BTN_ALIGN_LEFT)) {
                applyAlignmentPreset(0);
                return;
            }
            if (hitBtn(tbMouseX, tbMouseY, BTN_ALIGN_CENTER)) {
                applyAlignmentPreset(1);
                return;
            }
            if (hitBtn(tbMouseX, tbMouseY, BTN_ALIGN_BOTTOM)) {
                applyAlignmentPreset(2);
                return;
            }
            if (hitBtn(tbMouseX, tbMouseY, BTN_UNIFORM)) {
                List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
                int targetW = !list.isEmpty() ? snapToGrid(list.get(0).width) : 168;
                int targetH = !list.isEmpty() ? snapToGrid(list.get(0).height) : 24;
                for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
                    s.width = Math.max(72, targetW);
                    s.height = Math.max(24, targetH);
                }
                RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                return;
            }
            if (hitBtn(tbMouseX, tbMouseY, BTN_RESET)) {
                RTConfigMainMenuRenderer.INSTANCE.resetDefaultSlots();
                return;
            }
            if (hitBtn(tbMouseX, tbMouseY, BTN_DONE)) {
                RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                this.mc.displayGuiScreen(parentScreen);
                return;
            }
            return;
        }

        List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        for (int i = list.size() - 1; i >= 0; i--) {
            RTConfigMainMenuRenderer.MenuButtonSlot slot = list.get(i);
            int x = slot.computeX(this.width);
            int y = slot.computeY(this.height);
            if (mouseX >= x && mouseX <= x + slot.width && mouseY >= y && mouseY <= y + slot.height) {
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
            // Left stack
            float xPct = Math.max(GRID * 2, snapToGrid(Math.round(w * 0.055f))) / w;
            for (int i = 0; i < list.size(); i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = list.get(i);
                s.width = 168;
                s.height = 24;
                s.xPct = xPct;
                s.yPct = 0.34f + i * 0.08f;
            }
        } else if (mode == 1) {
            // Center stack
            for (int i = 0; i < list.size(); i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = list.get(i);
                s.width = 168;
                s.height = 24;
                s.xPct = snapToGrid(Math.round((w - s.width) * 0.5f)) / w;
                s.yPct = 0.32f + i * 0.08f;
            }
        } else {
            // Bottom dock bar
            int count = list.size();
            int gap = 12;
            int btnW = snapToGrid(Math.max(72, Math.min(108, Math.round((w - GRID * 6 - gap * (count - 1)) / count))));
            int totalRowW = count * btnW + (count - 1) * gap;
            int startX = snapToGrid(Math.max(GRID, Math.round((w - totalRowW) * 0.5f)));
            int rowY = snapToGrid(Math.round(h * 0.78f));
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
            int snappedLeft = Math.max(GRID, Math.min(this.width - draggingSlot.width - GRID, snapToGrid(rawLeft)));
            int snappedTop = Math.max((int) toolbarBottomY, Math.min(this.height - draggingSlot.height - 36, snapToGrid(rawTop)));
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
