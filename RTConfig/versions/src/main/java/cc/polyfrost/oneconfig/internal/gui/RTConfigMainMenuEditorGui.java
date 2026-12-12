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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Menu Studio (3-Layer NanoVG + GLSL Bloom Editor):
 * - Near-minimum dimmed backdrop so grid axes, magnetic snap lines, and glowing buttons read clearly
 * - True grid snapping on BOTH dragging (X, Y -> 12px grid) AND resizing (Width -> 12px, Height -> 6px)
 * - Full Undo / Redo snapshot history (Ctrl+Z / Ctrl+Y)
 * - Top-left Drag capsule, Top-right Undo/Redo capsule, compact neat right-side hint panel, and bottom dock
 */
public class RTConfigMainMenuEditorGui extends GuiScreen {
    private static final int GRID = RTConfigMainMenuRenderer.GRID_SIZE; // 12px
    private static final int H_STEP = 6;
    private static final int MAX_HISTORY = 40;

    private static final int BTN_WALL = 0;
    private static final int BTN_CLEAR = 1;
    private static final int BTN_LAYOUT_CYCLE = 2;
    private static final int BTN_UNIFORM = 3;
    private static final int BTN_VISIBILITY = 4;
    private static final int BTN_RESET = 5;
    private static final int BTN_DONE = 6;

    private static final class SlotSnapshot {
        final int id;
        final float xPct;
        final float yPct;
        final int width;
        final int height;
        final boolean visible;
        final boolean centered;

        SlotSnapshot(RTConfigMainMenuRenderer.MenuButtonSlot s) {
            this.id = s.id;
            this.xPct = s.xPct;
            this.yPct = s.yPct;
            this.width = s.width;
            this.height = s.height;
            this.visible = s.visible;
            this.centered = s.centered;
        }

        void applyTo(RTConfigMainMenuRenderer.MenuButtonSlot s) {
            s.xPct = this.xPct;
            s.yPct = this.yPct;
            s.width = this.width;
            s.height = this.height;
            s.visible = this.visible;
            s.centered = this.centered;
        }
    }

    private final GuiScreen parentScreen;
    private RTConfigMainMenuRenderer.MenuButtonSlot selectedSlot = null;
    private RTConfigMainMenuRenderer.MenuButtonSlot draggingSlot = null;
    // 0 = move, 1 = resize width (right edge), 2 = resize height (bottom edge), 3 = resize corner (W+H)
    private int resizeMode = 0;
    private boolean draggingDimSlider = false;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;
    private int alignCycleIndex = 0;

    private final List<List<SlotSnapshot>> undoStack = new ArrayList<>();
    private final List<List<SlotSnapshot>> redoStack = new ArrayList<>();
    private long lastWheelSnapMs = 0L;
    private long lastSnapFeedbackMs = 0L;
    private int lastSnapSignature = 0;

    private final float[][] btnRects = new float[7][4];
    private final float[] undoPillRect = new float[4];
    private final float[] redoPillRect = new float[4];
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

    private static int snapToStep(int value, int step) {
        return Math.round(value / (float) step) * step;
    }

    private List<SlotSnapshot> takeCurrentSnapshot() {
        List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        List<SlotSnapshot> snap = new ArrayList<>(list.size());
        for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
            snap.add(new SlotSnapshot(s));
        }
        return snap;
    }

    private void pushUndoSnapshot() {
        List<SlotSnapshot> snap = takeCurrentSnapshot();
        if (!undoStack.isEmpty() && snapshotsEqual(undoStack.get(undoStack.size() - 1), snap)) {
            return;
        }
        undoStack.add(snap);
        if (undoStack.size() > MAX_HISTORY) {
            undoStack.remove(0);
        }
        redoStack.clear();
    }

    private static boolean snapshotsEqual(List<SlotSnapshot> a, List<SlotSnapshot> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            SlotSnapshot sa = a.get(i);
            SlotSnapshot sb = b.get(i);
            if (sa.id != sb.id || sa.width != sb.width || sa.height != sb.height
                    || sa.visible != sb.visible || sa.centered != sb.centered
                    || Math.abs(sa.xPct - sb.xPct) > 0.0005f || Math.abs(sa.yPct - sb.yPct) > 0.0005f) {
                return false;
            }
        }
        return true;
    }

    private void applySnapshot(List<SlotSnapshot> snap) {
        List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        for (SlotSnapshot ss : snap) {
            for (RTConfigMainMenuRenderer.MenuButtonSlot slot : list) {
                if (slot.id == ss.id) {
                    ss.applyTo(slot);
                    break;
                }
            }
        }
        RTConfigMainMenuRenderer.INSTANCE.saveLayout();
        triggerSnapPulse();
    }

    private boolean performUndo() {
        if (undoStack.isEmpty()) return false;
        redoStack.add(takeCurrentSnapshot());
        List<SlotSnapshot> prev = undoStack.remove(undoStack.size() - 1);
        applySnapshot(prev);
        return true;
    }

    private boolean performRedo() {
        if (redoStack.isEmpty()) return false;
        undoStack.add(takeCurrentSnapshot());
        List<SlotSnapshot> next = redoStack.remove(redoStack.size() - 1);
        applySnapshot(next);
        return true;
    }

    private void triggerSnapPulse() {
        lastSnapFeedbackMs = System.currentTimeMillis();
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
            long now = System.currentTimeMillis();
            if (now - lastWheelSnapMs > 550L) {
                pushUndoSnapshot();
            }
            lastWheelSnapMs = now;

            boolean shift = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
            if (shift) {
                int deltaH = wheel > 0 ? H_STEP : -H_STEP;
                selectedSlot.height = Math.max(18, Math.min(66, snapToStep(selectedSlot.height + deltaH, H_STEP)));
            } else {
                int deltaW = wheel > 0 ? GRID : -GRID;
                selectedSlot.width = Math.max(72, Math.min(420, snapToStep(selectedSlot.width + deltaW, GRID)));
            }
            triggerSnapPulse();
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
        if (isCtrlKeyDown()) {
            boolean shift = isShiftKeyDown();
            if (keyCode == Keyboard.KEY_Z || typedChar == '\u001a') {
                if (shift) {
                    performRedo();
                } else {
                    performUndo();
                }
                return;
            }
            if (keyCode == Keyboard.KEY_Y || typedChar == '\u0019') {
                performRedo();
                return;
            }
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // Render background raw (without light overlay), then darken near-minimum in Studio canvas
        RTConfigMainMenuRenderer.INSTANCE.renderBackgroundLayer(this.width, this.height, mouseX, mouseY, false, false);

        final boolean ru = RTConfigI18n.isRussian();
        final RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
        final int accent = prof.primary;
        final int accentLight = prof.glowCore;
        final float uiScale = RTConfigMainMenuRenderer.computeLayoutScale(this.width, this.height);
        final long now = System.currentTimeMillis();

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
        final List<float[]> bloomTargets = new ArrayList<>();

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;

            // 0. Near-minimum darkened background scrim + deep vignette + ambient particles (Screenshot 1)
            RTConfigMenuThemeFX.drawBackdropOverlay(nvg, vg, this.width, this.height, 88, 95, false, prof);
            RTConfigMenuThemeFX.renderThemeParticles(nvg, vg, this.width, this.height, 0.72f);

            // 1. Subtle Persistent Full-Screen Grid + Center Crosshair Axes (Screenshot 1)
            int majorStep = GRID * 2; // 24px
            int gridCol = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF334155 : 0xFFFFFFFF, prof.lightSurface ? 22 : 14);
            for (int gx = majorStep; gx < this.width; gx += majorStep) {
                nvg.drawLine(vg, gx, 0f, gx, this.height, 0.7f, gridCol);
            }
            for (int gy = majorStep; gy < this.height; gy += majorStep) {
                nvg.drawLine(vg, 0f, gy, this.width, gy, 0.7f, gridCol);
            }

            boolean centerXAligned = false;
            boolean centerYAligned = false;
            if (draggingSlot != null) {
                int[] dRect = renderedSlotRects.get(draggingSlot.id);
                if (dRect == null) dRect = RTConfigMainMenuRenderer.computeScaledSlotRect(draggingSlot, this.width, this.height);
                centerXAligned = Math.abs((dRect[0] + dRect[2] * 0.5f) - this.width * 0.5f) <= 8f;
                centerYAligned = Math.abs((dRect[1] + dRect[3] * 0.5f) - this.height * 0.5f) <= 8f;
            }
            nvg.drawLine(vg, this.width * 0.5f, 8f, this.width * 0.5f, dockY - 8f,
                    centerXAligned ? 1.25f : 0.85f,
                    RTConfigTheme.withAlpha(centerXAligned ? accentLight : prof.secondary, centerXAligned ? 190 : 38));
            nvg.drawLine(vg, 8f, this.height * 0.5f, this.width - 8f, this.height * 0.5f,
                    centerYAligned ? 1.25f : 0.85f,
                    RTConfigTheme.withAlpha(centerYAligned ? accentLight : prof.secondary, centerYAligned ? 190 : 38));

            // Fine magnetic alignment zone lines while actively dragging/resizing
            if (draggingSlot != null) {
                int[] dRect = renderedSlotRects.get(draggingSlot.id);
                if (dRect == null) dRect = RTConfigMainMenuRenderer.computeScaledSlotRect(draggingSlot, this.width, this.height);
                int sx = dRect[0];
                int sy = dRect[1];
                int sw = dRect[2];
                int sh = dRect[3];

                for (int gx = Math.max(GRID, sx - GRID * 4); gx <= Math.min(this.width - GRID, sx + sw + GRID * 4); gx += GRID) {
                    nvg.drawLine(vg, gx, Math.max(8, sy - 38), gx, Math.min(dockY - 8, sy + sh + 38),
                            0.75f, RTConfigTheme.withAlpha(accentLight, 26));
                }
                for (RTConfigMainMenuRenderer.MenuButtonSlot other : list) {
                    if (other == draggingSlot) continue;
                    int[] oRect = renderedSlotRects.get(other.id);
                    if (oRect == null) continue;
                    if (Math.abs(oRect[0] - sx) <= 2) {
                        nvg.drawLine(vg, oRect[0], 12f, oRect[0], dockY - 12f, 1.0f, RTConfigTheme.withAlpha(accentLight, 150));
                    }
                    if (Math.abs((oRect[0] + oRect[2]) - (sx + sw)) <= 2) {
                        nvg.drawLine(vg, oRect[0] + oRect[2], 12f, oRect[0] + oRect[2], dockY - 12f, 0.9f, RTConfigTheme.withAlpha(accent, 125));
                    }
                    if (Math.abs(oRect[1] - sy) <= 2) {
                        nvg.drawLine(vg, 12f, oRect[1], this.width - 12f, oRect[1], 1.0f, RTConfigTheme.withAlpha(accentLight, 150));
                    }
                }

                String dimTag = draggingSlot.width + "×" + draggingSlot.height + "  •  " + sx + ", " + sy;
                float tagW = nvg.getTextWidth(vg, dimTag, 9.0f, Fonts.SEMIBOLD) + 14f;
                float tagY = Math.max(38f, sy - 21f);
                nvg.drawRoundedRect(vg, sx, tagY, tagW, 17f, 0xE00A0912, 5.5f);
                nvg.drawHollowRoundRect(vg, sx, tagY, tagW, 17f, RTConfigTheme.withAlpha(accentLight, 195), 5.5f, 0.95f);
                nvg.drawText(vg, dimTag, sx + 7f, tagY + 9f, 0xFFF8FAFC, 9.0f, Fonts.SEMIBOLD);
            }

            // 2. Top-Left "Drag elements" Capsule & Top-Right "Ctrl+Z — undo | Ctrl+Y — redo" Capsule (Screenshot 1)
            float topY = 10f;
            float pillH = Math.max(19f, Math.round(21f * uiScale));
            float pillR = pillH * 0.5f;
            float topFont = Math.max(8.2f, Math.min(9.8f, 9.0f * uiScale));

            String dragTxt = ru ? "Перетаскивайте элементы" : "Drag elements";
            float dragPillW = Math.min(this.width * 0.42f, nvg.getTextWidth(vg, dragTxt, topFont, Fonts.MEDIUM) + 34f);
            float dragPillX = 12f;
            nvg.drawGradientRoundedRect(vg, dragPillX, topY, dragPillW, pillH,
                    RTConfigMenuThemeFX.scaleAlpha(prof.glassTop, 1.0f), RTConfigMenuThemeFX.scaleAlpha(prof.glassBot, 1.0f),
                    pillR, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawHollowRoundRect(vg, dragPillX + 0.5f, topY + 0.5f, dragPillW - 1f, pillH - 1f,
                    RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.35f), 140), pillR, 0.95f);
            // Tiny crisp vector mouse outline icon inside top-left pill
            float mxIconX = dragPillX + 10f;
            float mxIconY = topY + (pillH - 10f) * 0.5f;
            nvg.drawHollowRoundRect(vg, mxIconX, mxIconY, 7f, 10f, RTConfigTheme.withAlpha(accentLight, 235), 3.5f, 1.0f);
            nvg.drawLine(vg, mxIconX + 3.5f, mxIconY + 2f, mxIconX + 3.5f, mxIconY + 4.5f, 1.0f, RTConfigTheme.withAlpha(accentLight, 240));
            nvg.drawText(vg, dragTxt, dragPillX + 22f, topY + pillH * 0.52f,
                    prof.lightSurface ? 0xFF0F172A : 0xFFE2E8F0, topFont, Fonts.MEDIUM);

            // Top-Right Undo / Redo Glass Pill
            String undoPart = ru ? "Ctrl + Z — отмена" : "Ctrl + Z — undo";
            String redoPart = ru ? "Ctrl + Y — повтор" : "Ctrl + Y — redo";
            float undoW = nvg.getTextWidth(vg, undoPart, topFont, Fonts.MEDIUM);
            float redoW = nvg.getTextWidth(vg, redoPart, topFont, Fonts.MEDIUM);
            float sepGap = 14f;
            float histPillW = undoW + redoW + sepGap + 24f;
            float histPillX = Math.max(dragPillX + dragPillW + 8f, this.width - histPillW - 12f);
            if (histPillX + histPillW <= this.width - 6f) {
                setRect(undoPillRect, histPillX, topY, undoW + 16f, pillH);
                setRect(redoPillRect, histPillX + undoW + 16f, topY, redoW + sepGap + 8f, pillH);
                boolean undoHov = !undoStack.isEmpty() && inBox(mouseX, mouseY, undoPillRect);
                boolean redoHov = !redoStack.isEmpty() && inBox(mouseX, mouseY, redoPillRect);

                nvg.drawGradientRoundedRect(vg, histPillX, topY, histPillW, pillH,
                        prof.glassTop, prof.glassBot, pillR, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, histPillX + 0.5f, topY + 0.5f, histPillW - 1f, pillH - 1f,
                        RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.35f),
                                (undoHov || redoHov) ? 210 : 140),
                        pillR, 0.95f);

                int uCol = undoStack.isEmpty() ? RTConfigTheme.withAlpha(0xFF94A3B8, 120)
                        : (undoHov ? 0xFFFFFFFF : (prof.lightSurface ? 0xFF0F172A : 0xFFE2E8F0));
                int rCol = redoStack.isEmpty() ? RTConfigTheme.withAlpha(0xFF94A3B8, 120)
                        : (redoHov ? 0xFFFFFFFF : (prof.lightSurface ? 0xFF0F172A : 0xFFE2E8F0));

                float ux = histPillX + 12f;
                nvg.drawText(vg, undoPart, ux, topY + pillH * 0.52f, uCol, topFont, Fonts.MEDIUM);
                float divX = ux + undoW + sepGap * 0.5f;
                nvg.drawLine(vg, divX, topY + 4.5f, divX, topY + pillH - 4.5f, 0.9f, RTConfigTheme.withAlpha(0xFFFFFFFF, 45));
                nvg.drawText(vg, redoPart, ux + undoW + sepGap, topY + pillH * 0.52f, rCol, topFont, Fonts.MEDIUM);
            } else {
                setRect(undoPillRect, 0f, 0f, 0f, 0f);
                setRect(redoPillRect, 0f, 0f, 0f, 0f);
            }

            // 3. Draggable & Snappable Luminous Menu Buttons
            float snapAge = (now - lastSnapFeedbackMs) / 260.0f;
            float snapFlash = (snapAge >= 0f && snapAge < 1f) ? (1f - snapAge) : 0f;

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
                    float glowPow = activeDrag ? 1.0f : (isSel ? Math.max(0.55f, hAnim) : hAnim);
                    if (glowPow > 0.05f && !RTConfigTheme.isButtonSingleColor()) {
                        bloomTargets.add(new float[]{x, y, bw, bh, RTConfigTheme.buttonCornerRadiusPx(bh), glowPow});
                    }
                } else {
                    nvg.drawRoundedRect(vg, x, y, bw, bh, 0x5212131A, 6.5f);
                    nvg.drawHollowRoundRect(vg, x, y, bw, bh, RTConfigTheme.withAlpha(0xFFFFFFFF, 44), 6.5f, 1.0f);
                    String lbl = slot.getDisplayLabel() + (ru ? " (скрыто)" : " (hidden)");
                    nvg.drawCenteredText(vg, lbl, x + bw * 0.5f, y + bh * 0.5f + 0.5f, RTConfigTheme.text50(), Math.max(8.5f, btnFont * 0.88f), Fonts.MEDIUM);
                }

                if (isSel || hov || activeDrag) {
                    float ringRadius = RTConfigTheme.buttonCornerRadiusPx(bh) + 1.5f;
                    int ringCol = activeDrag ? 0xFFFFFFFF : (isSel ? accentLight : RTConfigTheme.withAlpha(accentLight, 165));
                    nvg.drawHollowRoundRect(vg, x - 1.5f, y - 1.5f, bw + 3f, bh + 3f, ringCol, ringRadius, isSel ? 1.35f : 0.95f);

                    if (isSel && snapFlash > 0.02f) {
                        float exp = (1f - snapFlash) * 5.0f;
                        nvg.drawHollowRoundRect(vg, x - 1.5f - exp, y - 1.5f - exp, bw + 3f + exp * 2f, bh + 3f + exp * 2f,
                                RTConfigTheme.withAlpha(accentLight, Math.round(snapFlash * 170f)), ringRadius + exp, 1.15f);
                    }

                    // Right-edge width handle
                    boolean rightActive = (activeDrag && resizeMode == 1) || (!activeDrag && hitHandle == 1);
                    float rwH = Math.max(8f, Math.min(14f, bh * 0.5f));
                    nvg.drawRoundedRect(vg, x + bw - 2.2f, y + (bh - rwH) * 0.5f, 3.0f, rwH,
                            rightActive ? 0xFFFFFFFF : RTConfigTheme.withAlpha(accentLight, 225), 1.5f);

                    // Bottom-edge height handle
                    boolean botActive = (activeDrag && resizeMode == 2) || (!activeDrag && hitHandle == 2);
                    float bhW = Math.max(12f, Math.min(24f, bw * 0.24f));
                    nvg.drawRoundedRect(vg, x + (bw - bhW) * 0.5f, y + bh - 2.2f, bhW, 3.0f,
                            botActive ? 0xFFFFFFFF : RTConfigTheme.withAlpha(accentLight, 225), 1.5f);

                    // Bottom-right corner W+H handle
                    boolean cornerActive = (activeDrag && resizeMode == 3) || (!activeDrag && hitHandle == 3);
                    float hSize = Math.max(5.5f, Math.min(7.5f, bh * 0.24f));
                    nvg.drawRoundedRect(vg, x + bw - hSize - 1.5f, y + bh - hSize - 1.5f, hSize, hSize,
                            cornerActive ? 0xFFFFFFFF : accentLight, 2f);
                }
            }

            // 4. Compact Neat Right-Side Hint Card (подсказка справа сбоку)
            if (this.width >= 430 && this.height >= 240) {
                float cardW = Math.min(156f, Math.max(128f, this.width * 0.21f));
                float cardH = 104f;
                float cardX = this.width - cardW - 12f;
                float cardY = Math.max(topY + pillH + 10f, Math.min(dockY - cardH - 12f, (this.height - cardH) * 0.44f));

                nvg.drawRoundedRect(vg, cardX - 2f, cardY - 2f, cardW + 4f, cardH + 4f,
                        RTConfigTheme.withAlpha(accent, 22), 11f);
                nvg.drawGradientRoundedRect(vg, cardX, cardY, cardW, cardH,
                        prof.glassTop, prof.glassBot, 9.5f, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, cardX + 0.5f, cardY + 0.5f, cardW - 1f, cardH - 1f,
                        RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.3f), 125), 9.5f, 0.95f);

                String hdr = ru ? "Управление" : "Controls";
                nvg.drawText(vg, hdr, cardX + 10f, cardY + 13f, accentLight, 8.6f, Fonts.SEMIBOLD);
                nvg.drawLine(vg, cardX + 9f, cardY + 21f, cardX + cardW - 9f, cardY + 21f, 0.75f,
                        RTConfigTheme.withAlpha(0xFFFFFFFF, 30));

                String[] keys = ru
                        ? new String[]{"ЛКМ", "Края", "Колесо", "ПКМ", "Ctrl+Z/Y"}
                        : new String[]{"Drag", "Edges", "Wheel", "RMB", "Ctrl+Z/Y"};
                String[] desc = ru
                        ? new String[]{"Двигать", "Ш×В (сетка)", "Ш (+Shift В)", "Скрыть", "Отм. / Повт."}
                        : new String[]{"Move", "W×H (grid)", "W (+Shift H)", "Hide / Show", "Undo / Redo"};

                float rowY = cardY + 32f;
                for (int i = 0; i < keys.length; i++) {
                    nvg.drawText(vg, keys[i], cardX + 10f, rowY, prof.lightSurface ? 0xFF0F172A : 0xFFF1F5F9, 7.8f, Fonts.SEMIBOLD);
                    float dw = nvg.getTextWidth(vg, desc[i], 7.6f, Fonts.REGULAR);
                    nvg.drawText(vg, desc[i], cardX + cardW - 10f - dw, rowY, prof.lightSurface ? 0xFF475569 : 0xFF94A3B8, 7.6f, Fonts.REGULAR);
                    rowY += 14.5f;
                }
            }

            // 5. Floating Glass Bottom Dock Pill
            nvg.translate(vg, dockX, dockY);
            nvg.scale(vg, dockScale, dockScale);

            nvg.drawRoundedRect(vg, -2f, -2f, dockW + 4f, dockH + 4f, RTConfigTheme.withAlpha(accent, 26), 21f);
            nvg.drawGradientRoundedRect(vg, 0f, 0f, dockW, dockH,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 238),
                    RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 244),
                    19f, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawLine(vg, 19f, 0.9f, dockW - 19f, 0.9f, 0.9f, RTConfigTheme.withAlpha(0xFFFFFFFF, 56));
            nvg.drawHollowRoundRect(vg, 0.5f, 0.5f, dockW - 1f, dockH - 1f,
                    RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.30f), 115), 19f, 1.0f);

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

        // 6. Layer 2 GLSL Additive Bloom on hovered/selected/dragged buttons
        if (!bloomTargets.isEmpty() && RTConfigShaderPipeline.isAvailable()) {
            for (int i = 0; i < bloomTargets.size(); i++) {
                float[] bt = bloomTargets.get(i);
                RTConfigShaderPipeline.renderAdditiveBloom(
                        bt[0], bt[1], bt[2], bt[3], bt[4],
                        prof.primary, prof.glowCore,
                        bt[5] * 0.72f, 12f * uiScale
                );
            }
        }

        GlStateManager.color(1f, 1f, 1f, 1f);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void setRect(int idx, float x, float y, float w, float h) {
        btnRects[idx][0] = x;
        btnRects[idx][1] = y;
        btnRects[idx][2] = w;
        btnRects[idx][3] = h;
    }

    private static void setRect(float[] rect, float x, float y, float w, float h) {
        rect[0] = x;
        rect[1] = y;
        rect[2] = w;
        rect[3] = h;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);

        if (mouseButton == 0) {
            if (inBox(mouseX, mouseY, undoPillRect[0], undoPillRect[1], undoPillRect[2], undoPillRect[3])) {
                performUndo();
                return;
            }
            if (inBox(mouseX, mouseY, redoPillRect[0], redoPillRect[1], redoPillRect[2], redoPillRect[3])) {
                performRedo();
                return;
            }
        }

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
                    pushUndoSnapshot();
                    alignCycleIndex = (alignCycleIndex + 1) % 3;
                    applyAlignmentPreset(alignCycleIndex);
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_UNIFORM)) {
                    pushUndoSnapshot();
                    List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
                    RTConfigMainMenuRenderer.MenuButtonSlot ref = selectedSlot != null ? selectedSlot : (list.isEmpty() ? null : list.get(0));
                    int targetW = snapToStep(ref != null ? ref.width : 236, GRID);
                    int targetH = snapToStep(ref != null ? ref.height : 30, H_STEP);
                    for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
                        s.width = Math.max(72, Math.min(420, targetW));
                        s.height = Math.max(18, Math.min(66, targetH));
                    }
                    triggerSnapPulse();
                    RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_VISIBILITY)) {
                    if (selectedSlot != null) {
                        pushUndoSnapshot();
                        selectedSlot.visible = !selectedSlot.visible;
                        RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    }
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_RESET)) {
                    pushUndoSnapshot();
                    RTConfigMainMenuRenderer.INSTANCE.resetDefaultSlots();
                    triggerSnapPulse();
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
                    pushUndoSnapshot();
                    slot.visible = !slot.visible;
                    RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    return;
                }
                if (mouseButton == 0) {
                    pushUndoSnapshot();
                    draggingSlot = slot;
                    resizeMode = handleHit;
                    dragOffsetX = mouseX - x;
                    dragOffsetY = mouseY - y;
                    lastSnapSignature = 0;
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
            int scaledBtnW = Math.max(72, Math.min(Math.round(112 * uiScale), Math.round((avail - gap * (count - 1)) / count)));
            int rawBtnW = snapToStep(Math.max(72, Math.min(180, Math.round(scaledBtnW / Math.max(0.5f, uiScale * RTConfigTheme.buttonWidthScale())))), GRID);
            float totalRowW = count * scaledBtnW + (count - 1) * gap;
            float startX = Math.max(GRID, (w - totalRowW) * 0.5f);
            float rowY = Math.max(h * 0.55f, dockY - Math.round(46f * uiScale));
            for (int i = 0; i < count; i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = list.get(i);
                s.width = rawBtnW;
                s.height = 30;
                s.centered = false;
                s.xPct = Math.min(w - scaledBtnW - GRID, startX + i * (scaledBtnW + gap)) / w;
                s.yPct = rowY / h;
            }
        }
        triggerSnapPulse();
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
                int snappedW = Math.max(72, Math.min(420, snapToStep(rawW, GRID)));
                if (snappedW != draggingSlot.width) {
                    draggingSlot.width = snappedW;
                    triggerSnapPulse();
                }
            }
            if (resizeMode == 2 || resizeMode == 3) {
                int rawH = Math.round((mouseY - curY) / hFactor);
                int snappedH = Math.max(18, Math.min(66, snapToStep(rawH, H_STEP)));
                if (snappedH != draggingSlot.height) {
                    draggingSlot.height = snappedH;
                    triggerSnapPulse();
                }
            }
        } else {
            int rawLeft = mouseX - dragOffsetX;
            int rawTop = mouseY - dragOffsetY;
            int centerDiff = (rawLeft + curW / 2) - (this.width / 2);
            boolean snapCenter = Math.abs(centerDiff) <= 10;
            int snappedLeft = snapCenter
                    ? ((this.width - curW) / 2)
                    : snapToStep(rawLeft, GRID);
            snappedLeft = Math.max(GRID, Math.min(Math.max(GRID, this.width - curW - GRID), snappedLeft));
            int minTop = 36;
            int maxTop = Math.max(minTop, Math.round(dockY - curH - 10));
            int snappedTop = Math.max(minTop, Math.min(maxTop, snapToStep(rawTop, GRID)));
            draggingSlot.centered = snapCenter;
            draggingSlot.xPct = snapCenter ? 0.50f : (snappedLeft / (float) Math.max(1, this.width));
            draggingSlot.yPct = snappedTop / (float) Math.max(1, this.height);

            int sig = (snappedLeft * 31) ^ snappedTop;
            if (sig != lastSnapSignature) {
                lastSnapSignature = sig;
                triggerSnapPulse();
            }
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
        return w > 0f && h > 0f && mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static boolean inBox(int mx, int my, float[] r) {
        return r != null && r.length >= 4 && inBox(mx, my, r[0], r[1], r[2], r[3]);
    }
}
