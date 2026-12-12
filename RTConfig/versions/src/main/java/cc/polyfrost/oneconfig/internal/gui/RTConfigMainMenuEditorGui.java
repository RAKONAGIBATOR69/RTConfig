package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Menu Studio (100% NanoVG):
 * - Shares identical GUI-scale-responsive button sizing and positions with the live Main Menu
 * - Clean unobstructed live canvas; contextual magnetic alignment guides appear ONLY while dragging/resizing
 * - Floating bottom toolbar for Wallpaper, Dim slider, Alignment presets, Uniform size, Visibility, Reset & Done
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
    // 0 = move, 1 = resize width (right edge), 2 = resize height (bottom edge), 3 = resize corner (W+H)
    private int resizeMode = 0;
    private boolean draggingDimSlider = false;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;
    private int alignCycleIndex = 0;

    private final float[][] btnRects = new float[7][4];
    private final Map<Integer, int[]> renderedSlotRects = new HashMap<>();
    private float dockX = 0f;
    private float dockY = 0f;
    private float dockW = 564f;
    private float dockH = 38f;
    private float dockScale = 1.0f;
    private float dimTrackX = 0f;
    private float dimTrackY = 0f;
    private float dimTrackW = 64f;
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

    private void refreshComputedSlotRects(List<RTConfigMainMenuRenderer.MenuButtonSlot> list) {
        float uiScale = RTConfigMainMenuRenderer.computeLayoutScale(this.width, this.height);
        int topSafe = Math.max(36, Math.round(38f * uiScale));
        int botSafe = Math.max(topSafe + 48, Math.round(dockY - 8f));
        RTConfigMainMenuRenderer.computeResponsiveSlotRects(list, this.width, this.height, topSafe, botSafe, renderedSlotRects);
        for (RTConfigMainMenuRenderer.MenuButtonSlot slot : list) {
            if (!renderedSlotRects.containsKey(slot.id)) {
                renderedSlotRects.put(slot.id, RTConfigMainMenuRenderer.computeScaledSlotRect(slot, this.width, this.height));
            }
        }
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
            boolean shift = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
            if (shift) {
                int deltaH = wheel > 0 ? 2 : -2;
                selectedSlot.height = Math.max(18, Math.min(64, selectedSlot.height + deltaH));
            } else {
                int deltaW = wheel > 0 ? 8 : -8;
                selectedSlot.width = Math.max(72, Math.min(420, selectedSlot.width + deltaW));
            }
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
        RTConfigMainMenuRenderer.INSTANCE.renderBackgroundLayer(this.width, this.height, mouseX, mouseY, false, true);
        final boolean ru = RTConfigI18n.isRussian();
        final int accent = RTConfigTheme.accent();
        final int accentLight = RTConfigTheme.accentLight();
        final float uiScale = RTConfigMainMenuRenderer.computeLayoutScale(this.width, this.height);

        dockW = 564f;
        dockH = 38f;
        dockScale = Math.max(0.54f, Math.min(1.0f, (this.width - 24f) / dockW));
        dockX = (this.width - dockW * dockScale) * 0.5f;
        dockY = this.height - 14f - dockH * dockScale;

        final int dMouseX = RTConfigStudioWidgets.toStudioMouse(mouseX, dockX, dockScale);
        final int dMouseY = RTConfigStudioWidgets.toStudioMouse(mouseY, dockY, dockScale);

        if (draggingDimSlider && dimTrackW > 1f) {
            float df = Math.max(0f, Math.min(1f, (dMouseX - dimTrackX) / dimTrackW));
            RTConfigMainMenuConfig.backgroundDim = Math.round(df * 95f);
        }

        final List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        refreshComputedSlotRects(list);
        final boolean hasCustomBg = RTConfigMainMenuConfig.backgroundPath != null
                && !RTConfigMainMenuConfig.backgroundPath.trim().isEmpty();

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;

            // 1. Contextual Magnetic Alignment Guides — ONLY visible while actively dragging or resizing!
            if (draggingSlot != null) {
                int[] dRect = renderedSlotRects.get(draggingSlot.id);
                if (dRect == null) dRect = RTConfigMainMenuRenderer.computeScaledSlotRect(draggingSlot, this.width, this.height);
                int sx = dRect[0];
                int sy = dRect[1];
                int sw = dRect[2];
                int sh = dRect[3];
                int scx = sx + sw / 2;
                int scy = sy + sh / 2;

                for (int gx = Math.max(GRID, sx - GRID * 4); gx <= Math.min(this.width - GRID, sx + sw + GRID * 4); gx += GRID) {
                    nvg.drawLine(vg, gx, Math.max(8, sy - 42), gx, Math.min(dockY - 8, sy + sh + 42),
                            0.75f, RTConfigTheme.withAlpha(0xFFFFFFFF, 16));
                }

                if (Math.abs(scx - this.width * 0.5f) <= 10f) {
                    nvg.drawLine(vg, this.width * 0.5f, 12f, this.width * 0.5f, dockY - 12f,
                            1.15f, RTConfigTheme.withAlpha(accentLight, 175));
                }
                if (Math.abs(scy - this.height * 0.5f) <= 10f) {
                    nvg.drawLine(vg, 12f, this.height * 0.5f, this.width - 12f, this.height * 0.5f,
                            1.15f, RTConfigTheme.withAlpha(accentLight, 175));
                }

                for (RTConfigMainMenuRenderer.MenuButtonSlot other : list) {
                    if (other == draggingSlot) continue;
                    int[] oRect = renderedSlotRects.get(other.id);
                    if (oRect == null) continue;
                    if (Math.abs(oRect[0] - sx) <= 2) {
                        nvg.drawLine(vg, oRect[0], 12f, oRect[0], dockY - 12f, 1.0f, RTConfigTheme.withAlpha(accent, 140));
                    }
                    if (Math.abs((oRect[0] + oRect[2]) - (sx + sw)) <= 2) {
                        nvg.drawLine(vg, oRect[0] + oRect[2], 12f, oRect[0] + oRect[2], dockY - 12f, 0.9f, RTConfigTheme.withAlpha(accent, 110));
                    }
                    if (Math.abs(oRect[1] - sy) <= 2) {
                        nvg.drawLine(vg, 12f, oRect[1], this.width - 12f, oRect[1], 1.0f, RTConfigTheme.withAlpha(accent, 140));
                    }
                }

                String dimTag = draggingSlot.width + "×" + draggingSlot.height + "  •  " + sx + ", " + sy;
                float tagW = nvg.getTextWidth(vg, dimTag, 9.2f, Fonts.SEMIBOLD) + 14f;
                float tagY = Math.max(10f, sy - 22f);
                nvg.drawRoundedRect(vg, sx, tagY, tagW, 17f, 0xCC0D0E14, 5f);
                nvg.drawHollowRoundRect(vg, sx, tagY, tagW, 17f, RTConfigTheme.withAlpha(accent, 165), 5f, 0.85f);
                nvg.drawText(vg, dimTag, sx + 7f, tagY + 9f, 0xFFF4F6FA, 9.2f, Fonts.SEMIBOLD);
            }

            // 2. Minimal Top Hint Badge
            float hintFont = Math.max(8.4f, Math.min(10.0f, 9.4f * uiScale));
            String topHint = ru
                    ? "Menu Studio  •  Края/Угол или Колёсико/Shift+Колёсико: Ш×В  •  ЛКМ: двигать  •  ПКМ: скрыть"
                    : "Menu Studio  •  Edges/Corner or Wheel/Shift+Wheel: W×H  •  Drag: Move  •  RMB: Hide";
            float hintW = Math.min(this.width - 24f, nvg.getTextWidth(vg, topHint, hintFont, Fonts.MEDIUM) + 24f);
            float hintH = Math.max(18f, 20f * uiScale);
            float hintX = (this.width - hintW) * 0.5f;
            nvg.drawRoundedRect(vg, hintX, 10f, hintW, hintH, RTConfigTheme.withAlpha(0xFF0A0B10, 190), hintH * 0.5f);
            nvg.drawLine(vg, hintX + hintH * 0.5f, 10.9f, hintX + hintW - hintH * 0.5f, 10.9f, 0.8f, RTConfigTheme.withAlpha(0xFFFFFFFF, 40));
            nvg.drawHollowRoundRect(vg, hintX, 10f, hintW, hintH, RTConfigTheme.withAlpha(0xFFFFFFFF, 28), hintH * 0.5f, 0.85f);
            nvg.drawCenteredText(vg, topHint, this.width * 0.5f, 10f + hintH * 0.52f, RTConfigTheme.text75(), hintFont, Fonts.MEDIUM);

            // 3. Proportional Scale-Synced Draggable Menu Buttons
            for (int i = 0; i < list.size(); i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot slot = list.get(i);
                int[] rect = renderedSlotRects.get(slot.id);
                if (rect == null) rect = RTConfigMainMenuRenderer.computeScaledSlotRect(slot, this.width, this.height);
                int x = rect[0];
                int y = rect[1];
                int bw = rect[2];
                int bh = rect[3];

                int hitHandle = getResizeHitMode(mouseX, mouseY, x, y, bw, bh);
                boolean hov = (mouseX >= x && mouseX <= x + bw && mouseY >= y && mouseY <= y + bh) || hitHandle != 0;
                boolean isSel = (slot == selectedSlot);
                boolean activeDrag = (slot == draggingSlot);
                float btnFont = Math.max(8.8f, Math.min(15.5f, bh * 0.44f)) * RTConfigTheme.buttonFontScale();

                if (slot.visible) {
                    float hAnim = RTConfigStudioWidgets.smoothHover("mm_edit_slot_" + slot.id, hov || activeDrag);
                    RTConfigMainMenuRenderer.drawMenuButtonVisual(nvg, vg, x, y, bw, bh,
                            slot, hov || activeDrag, false, activeDrag ? 1f : hAnim, 1.0f);
                } else {
                    nvg.drawRoundedRect(vg, x, y, bw, bh, 0x5212131A, 6.5f);
                    nvg.drawHollowRoundRect(vg, x, y, bw, bh, RTConfigTheme.withAlpha(0xFFFFFFFF, 38), 6.5f, 1.0f);
                    String lbl = slot.getDisplayLabel() + (ru ? " (скрыто)" : " (hidden)");
                    nvg.drawCenteredText(vg, lbl, x + bw * 0.5f, y + bh * 0.5f + 0.5f, RTConfigTheme.text50(), Math.max(8.5f, btnFont * 0.88f), Fonts.MEDIUM);
                }

                if (isSel || hov || activeDrag) {
                    int ringCol = activeDrag ? 0xFFFFFFFF : (isSel ? accentLight : RTConfigTheme.withAlpha(accentLight, 150));
                    nvg.drawHollowRoundRect(vg, x - 1.5f, y - 1.5f, bw + 3f, bh + 3f, ringCol, 7.5f, isSel ? 1.25f : 0.9f);

                    // Right-edge width handle
                    boolean rightActive = (activeDrag && resizeMode == 1) || (!activeDrag && hitHandle == 1);
                    float rwH = Math.max(8f, Math.min(14f, bh * 0.5f));
                    nvg.drawRoundedRect(vg, x + bw - 2.2f, y + (bh - rwH) * 0.5f, 3.0f, rwH,
                            rightActive ? 0xFFFFFFFF : RTConfigTheme.withAlpha(accentLight, 210), 1.5f);

                    // Bottom-edge height handle
                    boolean botActive = (activeDrag && resizeMode == 2) || (!activeDrag && hitHandle == 2);
                    float bhW = Math.max(12f, Math.min(24f, bw * 0.24f));
                    nvg.drawRoundedRect(vg, x + (bw - bhW) * 0.5f, y + bh - 2.2f, bhW, 3.0f,
                            botActive ? 0xFFFFFFFF : RTConfigTheme.withAlpha(accentLight, 210), 1.5f);

                    // Bottom-right corner W+H handle
                    boolean cornerActive = (activeDrag && resizeMode == 3) || (!activeDrag && hitHandle == 3);
                    float hSize = Math.max(5.5f, Math.min(7.5f, bh * 0.24f));
                    nvg.drawRoundedRect(vg, x + bw - hSize - 1.5f, y + bh - hSize - 1.5f, hSize, hSize,
                            cornerActive ? 0xFFFFFFFF : accentLight, 2f);
                }
            }

            // 4. Floating Glass Bottom Dock Pill
            nvg.translate(vg, dockX, dockY);
            nvg.scale(vg, dockScale, dockScale);

            nvg.drawGradientRoundedRect(vg, 0f, 0f, dockW, dockH,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 242),
                    RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 246),
                    19f, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawLine(vg, 19f, 0.9f, dockW - 19f, 0.9f, 0.9f, RTConfigTheme.withAlpha(0xFFFFFFFF, 50));
            nvg.drawHollowRoundRect(vg, 0.5f, 0.5f, dockW - 1f, dockH - 1f,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, 36), 19f, 1.0f);

            float cx = 8f;
            float by = 7f;
            float bh = 24f;

            float wWall = 90f;
            setRect(BTN_WALL, cx, by, wWall, bh);
            cx += wWall + 4f;

            float wClear = 26f;
            setRect(BTN_CLEAR, cx, by, wClear, bh);
            cx += wClear + 8f;

            nvg.drawLine(vg, cx, 9f, cx, dockH - 9f, 1f, RTConfigTheme.withAlpha(0xFFFFFFFF, 26));
            cx += 9f;

            String dimLabel = (ru ? "Затемн. " : "Dim ") + RTConfigMainMenuConfig.backgroundDim + "%";
            float dimLblW = nvg.getTextWidth(vg, dimLabel, 9.6f, Fonts.MEDIUM);
            nvg.drawText(vg, dimLabel, cx, by + 12.5f, RTConfigTheme.text75(), 9.6f, Fonts.MEDIUM);
            dimTrackX = cx + dimLblW + 7f;
            dimTrackY = by + 12f;
            dimTrackW = 60f;
            boolean hDim = inBox(dMouseX, dMouseY, dimTrackX - 4f, by, dimTrackW + 8f, bh);
            RTConfigStudioWidgets.drawStudioSlider(vg, dimTrackX, by, dimTrackW, dimTrackY,
                    RTConfigMainMenuConfig.backgroundDim / 95f, hDim, draggingDimSlider);
            cx = dimTrackX + dimTrackW + 10f;

            nvg.drawLine(vg, cx, 9f, cx, dockH - 9f, 1f, RTConfigTheme.withAlpha(0xFFFFFFFF, 26));
            cx += 8f;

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

            float invDock = 1.0f / Math.max(0.05f, dockScale);
            nvg.scale(vg, invDock, invDock);
            nvg.translate(vg, -dockX, -dockY);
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
                    RTConfigMainMenuConfig.backgroundDim = Math.round(df * 95f);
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
                    int targetW = ref != null ? ref.width : 192;
                    int targetH = ref != null ? ref.height : 29;
                    for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
                        s.width = Math.max(72, targetW);
                        s.height = Math.max(18, targetH);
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
        refreshComputedSlotRects(list);
        for (int i = list.size() - 1; i >= 0; i--) {
            RTConfigMainMenuRenderer.MenuButtonSlot slot = list.get(i);
            int[] rect = renderedSlotRects.get(slot.id);
            if (rect == null) rect = RTConfigMainMenuRenderer.computeScaledSlotRect(slot, this.width, this.height);
            int x = rect[0];
            int y = rect[1];
            int bw = rect[2];
            int bh = rect[3];
            int handleHit = mouseButton == 0 ? getResizeHitMode(mouseX, mouseY, x, y, bw, bh) : 0;
            boolean inside = mouseX >= x && mouseX <= x + bw && mouseY >= y && mouseY <= y + bh;
            if (inside || handleHit != 0) {
                selectedSlot = slot;
                if (mouseButton == 1 && inside) {
                    slot.visible = !slot.visible;
                    RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    return;
                }
                if (mouseButton == 0) {
                    draggingSlot = slot;
                    resizeMode = handleHit;
                    dragOffsetX = mouseX - x;
                    dragOffsetY = mouseY - y;
                    return;
                }
            }
        }
    }

    private static int getResizeHitMode(int mx, int my, int x, int y, int bw, int bh) {
        if (mx < x - 2 || mx > x + bw + 4 || my < y - 2 || my > y + bh + 4) return 0;
        boolean onRight = mx >= x + bw - 9 && mx <= x + bw + 4;
        boolean onBottom = my >= y + bh - 8 && my <= y + bh + 4;
        if (onRight && onBottom) return 3;
        if (onRight) return 1;
        if (onBottom) return 2;
        return 0;
    }

    private void applyAlignmentPreset(int mode) {
        List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        if (list.isEmpty()) return;
        float w = Math.max(1, this.width);
        float h = Math.max(1, this.height);
        float uiScale = RTConfigMainMenuRenderer.computeLayoutScale(this.width, this.height);

        if (mode == 0) {
            float xPct = 0.055f;
            for (int i = 0; i < list.size(); i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = list.get(i);
                s.width = 216;
                s.height = 30;
                s.xPct = xPct;
                s.centered = false;
                s.yPct = 0.34f + i * 0.078f;
            }
        } else if (mode == 1) {
            for (int i = 0; i < list.size(); i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = list.get(i);
                s.width = 236;
                s.height = 30;
                s.xPct = 0.50f;
                s.centered = true;
                s.yPct = 0.34f + i * 0.078f;
            }
        } else {
            int count = list.size();
            float gap = Math.max(6f, 10f * uiScale);
            float avail = w - 28f;
            int scaledBtnW = Math.max(76, Math.min(Math.round(112 * uiScale), Math.round((avail - gap * (count - 1)) / count)));
            int rawBtnW = Math.max(76, Math.min(180, Math.round(scaledBtnW / Math.max(0.5f, uiScale * RTConfigTheme.buttonWidthScale()))));
            float totalRowW = count * scaledBtnW + (count - 1) * gap;
            float startX = Math.max(GRID, (w - totalRowW) * 0.5f);
            float rowY = Math.max(h * 0.55f, dockY - Math.round(46f * uiScale));
            for (int i = 0; i < count; i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = list.get(i);
                s.width = rawBtnW;
                s.height = 28;
                s.centered = false;
                s.xPct = Math.min(w - scaledBtnW - GRID, startX + i * (scaledBtnW + gap)) / w;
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
        float uiScale = RTConfigMainMenuRenderer.computeLayoutScale(this.width, this.height);
        float wFactor = Math.max(0.4f, uiScale * RTConfigTheme.buttonWidthScale());
        float hFactor = Math.max(0.4f, uiScale * RTConfigTheme.buttonHeightScale());
        int[] curRect = renderedSlotRects.get(draggingSlot.id);
        int curX = curRect != null ? curRect[0] : Math.round(this.width * draggingSlot.xPct);
        int curY = curRect != null ? curRect[1] : Math.round(this.height * draggingSlot.yPct);
        int curW = curRect != null ? curRect[2] : Math.round(draggingSlot.width * wFactor);
        int curH = curRect != null ? curRect[3] : Math.round(draggingSlot.height * hFactor);

        if (resizeMode != 0) {
            if (resizeMode == 1 || resizeMode == 3) {
                int rawW = draggingSlot.centered
                        ? Math.round((mouseX - (this.width * 0.5f)) * 2.0f / wFactor)
                        : Math.round((mouseX - curX) / wFactor);
                draggingSlot.width = Math.max(72, Math.min(420, rawW));
            }
            if (resizeMode == 2 || resizeMode == 3) {
                int rawH = Math.round((mouseY - curY) / hFactor);
                draggingSlot.height = Math.max(18, Math.min(64, rawH));
            }
        } else {
            int rawLeft = mouseX - dragOffsetX;
            int rawTop = mouseY - dragOffsetY;
            int centerDiff = (rawLeft + curW / 2) - (this.width / 2);
            boolean snapCenter = Math.abs(centerDiff) <= 10;
            int snappedLeft = snapCenter
                    ? ((this.width - curW) / 2)
                    : snapToGrid(rawLeft);
            snappedLeft = Math.max(GRID, Math.min(this.width - curW - GRID, snappedLeft));
            int minTop = 36;
            int maxTop = Math.max(minTop, Math.round(dockY - curH - 10));
            int snappedTop = Math.max(minTop, Math.min(maxTop, snapToGrid(rawTop)));
            draggingSlot.centered = snapCenter;
            draggingSlot.xPct = snapCenter ? 0.50f : (snappedLeft / (float) Math.max(1, this.width));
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
            resizeMode = 0;
            RTConfigMainMenuRenderer.INSTANCE.saveLayout();
        }
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
