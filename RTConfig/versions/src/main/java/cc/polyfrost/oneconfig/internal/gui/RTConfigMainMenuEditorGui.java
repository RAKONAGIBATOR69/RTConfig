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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Menu Layout Editor:
 * - Free smooth dragging & resizing (1px precision, optional 8px square grid snap)
 * - Ctrl+LMB multi-selection (drag, hide/show, resize together)
 * - Movable Logo (custom Title, Subtitle, Crystal / rotating 3D Block / Minimal) & utility pills
 * - Non-overlapping responsive bottom dock & toggleable right-side hints card
 */
public class RTConfigMainMenuEditorGui extends GuiScreen {
    private static final int H_STEP = 2;
    private static final int MAX_HISTORY = 40;

    private static final int BTN_WALL = 0;
    private static final int BTN_CLEAR = 1;
    private static final int BTN_LAYOUT_CYCLE = 2;
    private static final int BTN_UNIFORM = 3;
    private static final int BTN_LOGO_EDIT = 4;
    private static final int BTN_GRID = 5;
    private static final int BTN_HINTS = 6;
    private static final int BTN_VISIBILITY = 7;
    private static final int BTN_RESET = 8;
    private static final int BTN_HIDE_DOCK = 9;
    private static final int BTN_DONE = 10;
    private static final int DOCK_BTN_COUNT = 11;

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
    private final Set<Integer> selectedIds = new HashSet<>();
    private RTConfigMainMenuRenderer.MenuButtonSlot draggingSlot = null;
    // 0 = move, 1 = resize width (right edge), 2 = resize height (bottom edge), 3 = resize corner (W+H)
    private int resizeMode = 0;
    private boolean draggingDimSlider = false;
    private int dragStartMouseX = 0;
    private int dragStartMouseY = 0;
    private final Map<Integer, int[]> dragStartRects = new HashMap<>();
    private int alignCycleIndex = 0;
    private long lastLogoClickMs = 0L;

    // Inline Logo Customization Modal
    private boolean logoModalOpen = false;
    private int logoFocusedField = 0; // 0 = none, 1 = title, 2 = subtitle, 3 = blackChars
    private float modalX = 0f;
    private float modalY = 0f;
    private float modalW = 308f;
    private float modalH = 264f;
    private float modalScale = 1.0f;
    private final float[] titleFieldRect = new float[4];
    private final float[] subFieldRect = new float[4];
    private final float[] accentMinusRect = new float[4];
    private final float[] accentPlusRect = new float[4];
    private final float[] blackFieldRect = new float[4];
    private final float[][] styleBtnRects = new float[3][4];
    private final float[][] fontBtnRects = new float[3][4];
    private final float[][] backdropBtnRects = new float[4][4];
    private final float[][] blockBtnRects = new float[6][4];
    private final float[] modalCloseRect = new float[4];

    private final List<List<SlotSnapshot>> undoStack = new ArrayList<>();
    private final List<List<SlotSnapshot>> redoStack = new ArrayList<>();
    private long lastWheelSnapMs = 0L;
    private long lastSnapFeedbackMs = 0L;
    private int lastSnapSignature = 0;

    private final float[][] btnRects = new float[DOCK_BTN_COUNT][4];
    private final float[] undoPillRect = new float[4];
    private final float[] redoPillRect = new float[4];
    private final float[] toolbarHideRect = new float[4];
    private final float[] toolbarRestoreRect = new float[4];
    private final float[] dockRestoreRect = new float[4];
    private final float[] hintsCloseRect = new float[4];
    private final Map<Integer, int[]> renderedSlotRects = new HashMap<>();
    private float dockX = 0f;
    private float dockY = 0f;
    private float dockW = 540f;
    private float dockH = 30f;
    private float dockScale = 1.0f;
    private float dimTrackX = 0f;
    private float dimTrackY = 0f;
    private float dimTrackW = 38f;
    private boolean layoutReady = false;

    private static int getGridStep() {
        return RTConfigMainMenuRenderer.getEffectiveGridSize();
    }

    public RTConfigMainMenuEditorGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        Keyboard.enableRepeatEvents(true);
        List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        if (selectedSlot == null && !list.isEmpty()) {
            selectedSlot = list.get(0);
            selectedIds.clear();
            selectedIds.add(selectedSlot.id);
        }
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        Keyboard.enableRepeatEvents(false);
        RTConfigMainMenuRenderer.INSTANCE.saveLayout();
        RTConfigMainMenuConfig.getInstance().save();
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
        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.04f);
        return true;
    }

    private boolean performRedo() {
        if (redoStack.isEmpty()) return false;
        undoStack.add(takeCurrentSnapshot());
        List<SlotSnapshot> next = redoStack.remove(redoStack.size() - 1);
        applySnapshot(next);
        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
        return true;
    }

    private void triggerSnapPulse() {
        lastSnapFeedbackMs = System.currentTimeMillis();
    }

    private void refreshComputedSlotRects(List<RTConfigMainMenuRenderer.MenuButtonSlot> list) {
        RTConfigMainMenuRenderer.computeResponsiveSlotRects(list, this.width, this.height, 4, this.height - 4, renderedSlotRects);
        for (RTConfigMainMenuRenderer.MenuButtonSlot slot : list) {
            if (!renderedSlotRects.containsKey(slot.id)) {
                renderedSlotRects.put(slot.id, RTConfigMainMenuRenderer.computeScaledSlotRect(slot, this.width, this.height));
            }
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (!logoModalOpen && wheel != 0 && selectedSlot != null && draggingSlot == null) {
            long now = System.currentTimeMillis();
            if (now - lastWheelSnapMs > 550L) {
                pushUndoSnapshot();
            }
            lastWheelSnapMs = now;

            boolean shift = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
            int grid = getGridStep();
            int stepW = RTConfigMainMenuConfig.editorGridSnap ? grid : 4;
            int stepH = RTConfigMainMenuConfig.editorGridSnap ? H_STEP : 2;
            int dir = wheel > 0 ? 1 : -1;

            List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
            for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
                if (!selectedIds.contains(s.id) && s != selectedSlot) continue;
                boolean util = RTConfigMainMenuRenderer.isUtilitySlot(s.id);
                int minW = util ? 22 : 64;
                int minH = RTConfigMainMenuRenderer.isLogoSlot(s.id) ? 32 : 18;
                int maxW = util ? 320 : 460;
                int maxH = RTConfigMainMenuRenderer.isLogoSlot(s.id) ? 160 : 72;
                if (shift) {
                    s.height = Math.max(minH, Math.min(maxH, s.height + dir * stepH));
                } else {
                    s.width = Math.max(minW, Math.min(maxW, s.width + dir * stepW));
                }
            }
            triggerSnapPulse();
            RTConfigMainMenuRenderer.INSTANCE.saveLayout();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (logoModalOpen) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                logoModalOpen = false;
                logoFocusedField = 0;
                RTConfigMainMenuConfig.getInstance().save();
                return;
            }
            if (keyCode == Keyboard.KEY_TAB) {
                logoFocusedField = (logoFocusedField == 1) ? 2 : (logoFocusedField == 2 ? 3 : 1);
                return;
            }
            if (logoFocusedField >= 1 && logoFocusedField <= 3) {
                String cur = (logoFocusedField == 1)
                        ? (RTConfigMainMenuConfig.logoTitle != null ? RTConfigMainMenuConfig.logoTitle : "")
                        : (logoFocusedField == 2
                            ? (RTConfigMainMenuConfig.logoSubtitle != null ? RTConfigMainMenuConfig.logoSubtitle : "")
                            : (RTConfigMainMenuConfig.logoBlackChars != null ? RTConfigMainMenuConfig.logoBlackChars : ""));
                if (keyCode == Keyboard.KEY_BACK) {
                    if (!cur.isEmpty()) cur = cur.substring(0, cur.length() - 1);
                } else if (keyCode == Keyboard.KEY_RETURN) {
                    logoFocusedField = 0;
                } else if (isCtrlKeyDown() && keyCode == Keyboard.KEY_V) {
                    String clip = GuiScreen.getClipboardString();
                    if (clip != null && !clip.isEmpty()) {
                        cur = (cur + clip).replace("\r", "").replace("\n", "");
                    }
                } else if (isCtrlKeyDown() && keyCode == Keyboard.KEY_A) {
                    cur = "";
                } else if (typedChar >= 32 && typedChar != 127) {
                    if (cur.length() < 48) {
                        cur = cur + typedChar;
                    }
                }
                if (logoFocusedField == 1) {
                    RTConfigMainMenuConfig.logoTitle = cur;
                } else if (logoFocusedField == 2) {
                    RTConfigMainMenuConfig.logoSubtitle = cur;
                } else {
                    RTConfigMainMenuConfig.logoBlackChars = cur;
                }
                return;
            }
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            RTConfigMainMenuRenderer.INSTANCE.saveLayout();
            this.mc.displayGuiScreen(parentScreen);
            return;
        }
        if (keyCode == Keyboard.KEY_H && !isCtrlKeyDown()) {
            boolean anyHidden = RTConfigMainMenuConfig.editorHideDock || RTConfigMainMenuConfig.editorHideTopBar || RTConfigMainMenuConfig.editorHideHints;
            boolean nextHide = !anyHidden;
            RTConfigMainMenuConfig.editorHideDock = nextHide;
            RTConfigMainMenuConfig.editorHideTopBar = nextHide;
            RTConfigMainMenuConfig.editorHideHints = nextHide;
            RTConfigMainMenuConfig.getInstance().save();
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(nextHide ? 1.02f : 1.08f);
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
        RTConfigMainMenuRenderer.INSTANCE.renderBackgroundLayer(this.width, this.height, mouseX, mouseY, false, false);

        final boolean ru = RTConfigI18n.isRussian();
        final RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
        final int accent = prof.primary;
        final int accentLight = prof.glowCore;
        final float uiScale = RTConfigMainMenuRenderer.computeLayoutScale(this.width, this.height);
        final long now = System.currentTimeMillis();
        final double timeSec = (now % 120000L) / 1000.0;

        final List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        refreshComputedSlotRects(list);
        final boolean hasCustomBg = RTConfigMainMenuConfig.backgroundPath != null
                && !RTConfigMainMenuConfig.backgroundPath.trim().isEmpty();
        final List<float[]> bloomTargets = new ArrayList<>();
        final List<RTConfigMainMenuRenderer.EnchantGlintTarget> enchantTargets = new ArrayList<>();
        final RTConfigMainMenuRenderer.MenuButtonSlot logoSlot = findSlotById(list, RTConfigMainMenuRenderer.ACTION_LOGO);

        // Pass 1: Backdrop Dim, Particles, Crisp Configurable Grid, and 3D Block Hero Backdrop
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            RTConfigMenuThemeFX.drawBackdropOverlay(nvg, vg, this.width, this.height, 84, 92, false, prof);
            RTConfigMenuThemeFX.renderThemeParticles(nvg, vg, this.width, this.height, 0.70f);

            int gridStep = getGridStep(); // Default 8x8 square grid (halved from 16px)
            int minorCol = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF334155 : 0xFFFFFFFF, prof.lightSurface ? 13 : 8);
            int majorCol = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF334155 : 0xFFFFFFFF, prof.lightSurface ? 24 : 17);
            for (int gx = gridStep; gx < this.width; gx += gridStep) {
                boolean maj = (gx % (gridStep * 4) == 0);
                nvg.drawLine(vg, gx, 0f, gx, this.height, 0.65f, maj ? majorCol : minorCol);
            }
            for (int gy = gridStep; gy < this.height; gy += gridStep) {
                boolean maj = (gy % (gridStep * 4) == 0);
                nvg.drawLine(vg, 0f, gy, this.width, gy, 0.65f, maj ? majorCol : minorCol);
            }

            if (logoSlot != null && logoSlot.visible && RTConfigMainMenuConfig.logoStyle == 1
                    && RTConfigMainMenuConfig.heroBackdropStyle != 3) {
                int[] lRect = renderedSlotRects.get(logoSlot.id);
                if (lRect == null) lRect = RTConfigMainMenuRenderer.computeScaledSlotRect(logoSlot, this.width, this.height);
                float heroTitleSize = Math.max(11f, Math.min(68f, lRect[3] * 0.52f));
                RTConfigMenuThemeFX.drawHeroBackdropEffect(nvg, vg,
                        lRect[0] + lRect[2] * 0.5f, lRect[1] + lRect[3] * 0.44f,
                        heroTitleSize, 1.0f, timeSec, true);
            }
        });

        // Pass 1.5: 3D Block Logo behind NanoVG text if Logo Style == 3D Block
        if (logoSlot != null && logoSlot.visible && RTConfigMainMenuConfig.logoStyle == 1) {
            int[] lRect = renderedSlotRects.get(logoSlot.id);
            if (lRect == null) lRect = RTConfigMainMenuRenderer.computeScaledSlotRect(logoSlot, this.width, this.height);
            RTConfigMainMenuRenderer.draw3DLogoBlock(this.width, this.height,
                    lRect[0] + lRect[2] * 0.5f, lRect[1] + lRect[3] * 0.44f,
                    Math.min(lRect[2], lRect[3]) * 0.62f, timeSec, 1.0f);
        }

        // Pass 2: Elements, Selection Guides, Hints Card & Bottom Dock
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;

            float topY = 9f;
            float barScale = Math.max(0.80f, Math.min(1.12f, uiScale));
            float pillH = Math.round(18f * barScale);
            float pillR = pillH * 0.5f;
            float topFont = Math.max(7.8f, Math.min(9.4f, 8.6f * barScale));

            // Center crosshairs
            boolean centerXAligned = false;
            boolean centerYAligned = false;
            if (draggingSlot != null) {
                int[] dRect = renderedSlotRects.get(draggingSlot.id);
                if (dRect == null) dRect = RTConfigMainMenuRenderer.computeScaledSlotRect(draggingSlot, this.width, this.height);
                centerXAligned = Math.abs((dRect[0] + dRect[2] * 0.5f) - this.width * 0.5f) <= 4f;
                centerYAligned = Math.abs((dRect[1] + dRect[3] * 0.5f) - this.height * 0.5f) <= 4f;
            }
            nvg.drawLine(vg, this.width * 0.5f, 8f, this.width * 0.5f, this.height - 44f,
                    centerXAligned ? 1.25f : 0.85f,
                    RTConfigTheme.withAlpha(centerXAligned ? accentLight : prof.secondary, centerXAligned ? 190 : 34));
            nvg.drawLine(vg, 8f, this.height * 0.5f, this.width - 8f, this.height * 0.5f,
                    centerYAligned ? 1.25f : 0.85f,
                    RTConfigTheme.withAlpha(centerYAligned ? accentLight : prof.secondary, centerYAligned ? 190 : 34));

            // Draw All Slots (Logo, Utility Pills, Main Nav Buttons)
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

                int hitHandle = (!logoModalOpen) ? getResizeHitMode(mouseX, mouseY, x, y, bw, bh) : 0;
                boolean hov = !logoModalOpen && ((mouseX >= x && mouseX <= x + bw && mouseY >= y && mouseY <= y + bh) || hitHandle != 0);
                boolean isSel = selectedIds.contains(slot.id) || slot == selectedSlot;
                boolean activeDrag = (draggingSlot != null && (slot == draggingSlot || (resizeMode == 0 && selectedIds.contains(slot.id))));
                float hAnim = RTConfigStudioWidgets.smoothHover("mm_edit_slot_" + slot.id, hov || activeDrag);

                boolean hiddenFlag = !slot.visible
                        || (slot.id == RTConfigMainMenuRenderer.ACTION_ACCOUNT && RTConfigMainMenuConfig.hideAccountSwitcher)
                        || (slot.id == RTConfigMainMenuRenderer.ACTION_STUDIO && RTConfigMainMenuConfig.hideCustomizeButton);

                if (!hiddenFlag) {
                    if (RTConfigMainMenuRenderer.isLogoSlot(slot.id)) {
                        RTConfigMainMenuRenderer.drawHeroSlotVisual(nvg, vg, x, y, bw, bh, uiScale, 1.0f, timeSec, true, prof, false);
                    } else if (RTConfigMainMenuRenderer.isUtilitySlot(slot.id)) {
                        RTConfigMainMenuRenderer.drawUtilitySlotVisual(nvg, vg, slot.id, x, y, bw, bh, uiScale, hov || activeDrag, hAnim, 1.0f, timeSec, prof);
                    } else {
                        RTConfigMainMenuRenderer.EnchantGlintTarget enc = RTConfigMainMenuRenderer.drawGlassMenuButtonPass1(
                                nvg, vg, x, y, bw, bh, slot, hov || activeDrag, false, activeDrag ? 1f : hAnim, 1.0f, prof);
                        if (enc != null) {
                            enchantTargets.add(enc);
                        }
                        float glowPow = activeDrag ? 1.0f : (isSel ? Math.max(0.45f, hAnim) : hAnim);
                        if (glowPow > 0.05f && !RTConfigTheme.isButtonSingleColor()) {
                            bloomTargets.add(new float[]{x, y, bw, bh, RTConfigTheme.buttonCornerRadiusPx(bh), glowPow});
                        }
                    }
                } else {
                    nvg.drawRoundedRect(vg, x, y, bw, bh, 0x5212131A, 5f);
                    nvg.drawHollowRoundRect(vg, x, y, bw, bh, RTConfigTheme.withAlpha(0xFFFFFFFF, 44), 5f, 1.0f);
                    String lbl = slot.getDisplayLabel() + (ru ? " (скрыто)" : " (hidden)");
                    nvg.drawCenteredText(vg, lbl, x + bw * 0.5f, y + bh * 0.5f + 0.5f, RTConfigTheme.text50(), Math.max(8.0f, Math.min(11.5f, bh * 0.4f)), Fonts.MEDIUM);
                }

                if (isSel || hov || activeDrag) {
                    float ringRadius = RTConfigMainMenuRenderer.isLogoSlot(slot.id)
                            ? 6f
                            : (RTConfigTheme.buttonCornerRadiusPx(bh) + 1.5f);
                    int ringCol = activeDrag ? 0xFFFFFFFF : (isSel ? accentLight : RTConfigTheme.withAlpha(accentLight, 155));
                    nvg.drawHollowRoundRect(vg, x - 1.5f, y - 1.5f, bw + 3f, bh + 3f, ringCol, ringRadius, isSel ? 1.35f : 0.9f);

                    if (isSel && snapFlash > 0.02f) {
                        float exp = (1f - snapFlash) * 4.5f;
                        nvg.drawHollowRoundRect(vg, x - 1.5f - exp, y - 1.5f - exp, bw + 3f + exp * 2f, bh + 3f + exp * 2f,
                                RTConfigTheme.withAlpha(accentLight, Math.round(snapFlash * 155f)), ringRadius + exp, 1.05f);
                    }

                    // Resize handles on primary selected or hovered single element
                    if (slot == selectedSlot || hov) {
                        boolean rightActive = (activeDrag && resizeMode == 1) || (!activeDrag && hitHandle == 1);
                        float rwH = Math.max(7f, Math.min(14f, bh * 0.48f));
                        nvg.drawRoundedRect(vg, x + bw - 2.2f, y + (bh - rwH) * 0.5f, 3.0f, rwH,
                                rightActive ? 0xFFFFFFFF : RTConfigTheme.withAlpha(accentLight, 225), 1.5f);

                        boolean botActive = (activeDrag && resizeMode == 2) || (!activeDrag && hitHandle == 2);
                        float bhW = Math.max(10f, Math.min(24f, bw * 0.24f));
                        nvg.drawRoundedRect(vg, x + (bw - bhW) * 0.5f, y + bh - 2.2f, bhW, 3.0f,
                                botActive ? 0xFFFFFFFF : RTConfigTheme.withAlpha(accentLight, 225), 1.5f);

                        boolean cornerActive = (activeDrag && resizeMode == 3) || (!activeDrag && hitHandle == 3);
                        float hSize = Math.max(5.0f, Math.min(7.5f, bh * 0.24f));
                        nvg.drawRoundedRect(vg, x + bw - hSize - 1.5f, y + bh - hSize - 1.5f, hSize, hSize,
                                cornerActive ? 0xFFFFFFFF : accentLight, 2f);
                    }
                }
            }

            // Active drag coordinate badge
            if (draggingSlot != null) {
                int[] dRect = renderedSlotRects.get(draggingSlot.id);
                if (dRect == null) dRect = RTConfigMainMenuRenderer.computeScaledSlotRect(draggingSlot, this.width, this.height);
                String dimTag = dRect[2] + "×" + dRect[3] + "  •  " + dRect[0] + ", " + dRect[1];
                float tagW = nvg.getTextWidth(vg, dimTag, 9.0f, Fonts.SEMIBOLD) + 14f;
                float tagY = Math.max(36f, dRect[1] - 20f);
                nvg.drawRoundedRect(vg, dRect[0], tagY, tagW, 17f, 0xE00A0912, 5.0f);
                nvg.drawHollowRoundRect(vg, dRect[0], tagY, tagW, 17f, RTConfigTheme.withAlpha(accentLight, 195), 5.0f, 0.95f);
                nvg.drawText(vg, dimTag, dRect[0] + 7f, tagY + 9f, 0xFFF8FAFC, 9.0f, Fonts.SEMIBOLD);
            }

            // Top-Left & Top-Right Studio Toolbar (hideable cleanly to an unobtrusive restore chip)
            if (RTConfigMainMenuConfig.editorHideTopBar) {
                setRect(undoPillRect, 0f, 0f, 0f, 0f);
                setRect(redoPillRect, 0f, 0f, 0f, 0f);
                setRect(toolbarHideRect, 0f, 0f, 0f, 0f);
                float chipW = pillH + 34f;
                setRect(toolbarRestoreRect, 10f, topY, chipW, pillH);
                boolean restHov = !logoModalOpen && inBox(mouseX, mouseY, toolbarRestoreRect);
                nvg.drawGradientRoundedRect(vg, toolbarRestoreRect[0], toolbarRestoreRect[1], toolbarRestoreRect[2], toolbarRestoreRect[3],
                        RTConfigTheme.withAlpha(prof.glassTop, restHov ? 225 : 145),
                        RTConfigTheme.withAlpha(prof.glassBot, restHov ? 225 : 145),
                        pillR, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, toolbarRestoreRect[0] + 0.5f, toolbarRestoreRect[1] + 0.5f,
                        toolbarRestoreRect[2] - 1f, toolbarRestoreRect[3] - 1f,
                        RTConfigTheme.withAlpha(restHov ? accentLight : prof.secondary, restHov ? 190 : 90), pillR, 0.85f);
                nvg.drawCenteredText(vg, ru ? "Панель +" : "UI +",
                        toolbarRestoreRect[0] + toolbarRestoreRect[2] * 0.5f, topY + pillH * 0.52f,
                        restHov ? 0xFFFFFFFF : RTConfigTheme.text75(), topFont * 0.92f, Fonts.MEDIUM);
            } else {
                setRect(toolbarRestoreRect, 0f, 0f, 0f, 0f);
                String dragTxt = ru
                        ? (selectedIds.size() > 1 ? ("Выбрано: " + selectedIds.size()) : "Макет")
                        : (selectedIds.size() > 1 ? ("Selected: " + selectedIds.size()) : "Layout");
                float hideBtnSz = pillH - 4f;
                float dragPillW = Math.min(this.width * 0.34f, nvg.getTextWidth(vg, dragTxt, topFont, Fonts.MEDIUM) + 36f + hideBtnSz);
                float dragPillX = 10f;
                nvg.drawGradientRoundedRect(vg, dragPillX, topY, dragPillW, pillH,
                        prof.glassTop, prof.glassBot, pillR, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, dragPillX + 0.5f, topY + 0.5f, dragPillW - 1f, pillH - 1f,
                        RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.35f), 125), pillR, 0.9f);
                nvg.drawCircle(vg, dragPillX + 10f, topY + pillH * 0.5f, 2.6f, RTConfigTheme.withAlpha(accentLight, 235));
                nvg.drawText(vg, dragTxt, dragPillX + 18f, topY + pillH * 0.52f,
                        prof.lightSurface ? 0xFF0F172A : 0xFFE2E8F0, topFont, Fonts.MEDIUM);

                setRect(toolbarHideRect, dragPillX + dragPillW - hideBtnSz - 3f, topY + 2f, hideBtnSz, hideBtnSz);
                boolean thHov = !logoModalOpen && inBox(mouseX, mouseY, toolbarHideRect);
                nvg.drawRoundedRect(vg, toolbarHideRect[0], toolbarHideRect[1], toolbarHideRect[2], toolbarHideRect[3],
                        RTConfigTheme.withAlpha(0xFFFFFFFF, thHov ? 52 : 16), hideBtnSz * 0.5f);
                nvg.drawCenteredText(vg, "−", toolbarHideRect[0] + hideBtnSz * 0.5f, toolbarHideRect[1] + hideBtnSz * 0.52f,
                        thHov ? 0xFFFFFFFF : RTConfigTheme.text75(), topFont, Fonts.BOLD);

                String undoPart = "Ctrl+Z";
                String redoPart = "Ctrl+Y";
                float undoW = nvg.getTextWidth(vg, undoPart, topFont, Fonts.MEDIUM);
                float redoW = nvg.getTextWidth(vg, redoPart, topFont, Fonts.MEDIUM);
                float sepGap = 12f;
                float histPillW = undoW + redoW + sepGap + 22f;
                float histPillX = Math.max(dragPillX + dragPillW + 8f, this.width - histPillW - 10f);
                if (histPillX + histPillW <= this.width - 6f) {
                    setRect(undoPillRect, histPillX, topY, undoW + 14f, pillH);
                    setRect(redoPillRect, histPillX + undoW + 14f, topY, redoW + sepGap + 8f, pillH);
                    boolean undoHov = !undoStack.isEmpty() && inBox(mouseX, mouseY, undoPillRect);
                    boolean redoHov = !redoStack.isEmpty() && inBox(mouseX, mouseY, redoPillRect);

                    nvg.drawGradientRoundedRect(vg, histPillX, topY, histPillW, pillH,
                            prof.glassTop, prof.glassBot, pillR, NanoVGHelper.GradientDirection.DOWN);
                    nvg.drawHollowRoundRect(vg, histPillX + 0.5f, topY + 0.5f, histPillW - 1f, pillH - 1f,
                            RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.35f),
                                    (undoHov || redoHov) ? 210 : 125),
                            pillR, 0.9f);

                    int uCol = undoStack.isEmpty() ? RTConfigTheme.withAlpha(0xFF94A3B8, 120)
                            : (undoHov ? 0xFFFFFFFF : (prof.lightSurface ? 0xFF0F172A : 0xFFE2E8F0));
                    int rCol = redoStack.isEmpty() ? RTConfigTheme.withAlpha(0xFF94A3B8, 120)
                            : (redoHov ? 0xFFFFFFFF : (prof.lightSurface ? 0xFF0F172A : 0xFFE2E8F0));

                    float ux = histPillX + 11f;
                    nvg.drawText(vg, undoPart, ux, topY + pillH * 0.52f, uCol, topFont, Fonts.MEDIUM);
                    float divX = ux + undoW + sepGap * 0.5f;
                    nvg.drawLine(vg, divX, topY + 4f, divX, topY + pillH - 4f, 0.85f, RTConfigTheme.withAlpha(0xFFFFFFFF, 40));
                    nvg.drawText(vg, redoPart, ux + undoW + sepGap, topY + pillH * 0.52f, rCol, topFont, Fonts.MEDIUM);
                } else {
                    setRect(undoPillRect, 0f, 0f, 0f, 0f);
                    setRect(redoPillRect, 0f, 0f, 0f, 0f);
                }
            }

            // Right-Side Hideable Hint Card
            if (!RTConfigMainMenuConfig.editorHideHints && this.width >= 430 && this.height >= 240) {
                float cardW = Math.min(156f, Math.max(128f, this.width * 0.21f));
                float cardH = 114f;
                float cardX = this.width - cardW - 10f;
                float cardY = Math.max(topY + pillH + 8f, Math.min(this.height - cardH - 48f, (this.height - cardH) * 0.42f));

                nvg.drawGradientRoundedRect(vg, cardX, cardY, cardW, cardH,
                        prof.glassTop, prof.glassBot, 8f, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, cardX + 0.5f, cardY + 0.5f, cardW - 1f, cardH - 1f,
                        RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.3f), 115), 8f, 0.9f);

                String hdr = ru ? "Управление" : "Controls";
                nvg.drawText(vg, hdr, cardX + 9f, cardY + 12f, accentLight, 8.2f, Fonts.SEMIBOLD);

                float closeSz = 13f;
                float closeX = cardX + cardW - closeSz - 5f;
                float closeY = cardY + 5f;
                setRect(hintsCloseRect, closeX, closeY, closeSz, closeSz);
                boolean closeHov = inBox(mouseX, mouseY, hintsCloseRect);
                nvg.drawRoundedRect(vg, closeX, closeY, closeSz, closeSz,
                        RTConfigTheme.withAlpha(closeHov ? 0xFFEF4444 : 0xFFFFFFFF, closeHov ? 110 : 20), 4f);
                nvg.drawCenteredText(vg, "×", closeX + closeSz * 0.5f, closeY + closeSz * 0.5f,
                        closeHov ? 0xFFFFFFFF : RTConfigTheme.text80(), 8.8f, Fonts.BOLD);

                nvg.drawLine(vg, cardX + 9f, cardY + 20f, cardX + cardW - 9f, cardY + 20f, 0.7f,
                        RTConfigTheme.withAlpha(0xFFFFFFFF, 26));

                String[] keys = ru
                        ? new String[]{"ЛКМ", "Ctrl+ЛКМ", "Края", "Колесо", "ПКМ / H", "2×ЛКМ"}
                        : new String[]{"Drag", "Ctrl+LMB", "Edges", "Wheel", "RMB / H", "2×Click"};
                String[] desc = ru
                        ? new String[]{"Двигать", "Выбрать+", "Ш × В", "Размер", "Скрыть", "Лого"}
                        : new String[]{"Move", "Multi", "Resize", "Size", "Hide", "Logo"};

                float rowY = cardY + 30f;
                for (int i = 0; i < keys.length; i++) {
                    nvg.drawText(vg, keys[i], cardX + 9f, rowY, prof.lightSurface ? 0xFF0F172A : 0xFFF1F5F9, 7.4f, Fonts.SEMIBOLD);
                    float dw = nvg.getTextWidth(vg, desc[i], 7.3f, Fonts.REGULAR);
                    nvg.drawText(vg, desc[i], cardX + cardW - 9f - dw, rowY, prof.lightSurface ? 0xFF475569 : 0xFF94A3B8, 7.3f, Fonts.REGULAR);
                    rowY += 13.5f;
                }
            } else {
                setRect(hintsCloseRect, 0f, 0f, 0f, 0f);
            }

            // Minimalist Collapsible Floating Bottom Dock
            if (RTConfigMainMenuConfig.editorHideDock) {
                layoutReady = false;
                String showDockLbl = ru ? "☰ Панель" : "☰ Layout Dock";
                float dFont = 8.4f;
                float rW = Math.max(76f, nvg.getTextWidth(vg, showDockLbl, dFont, Fonts.SEMIBOLD) + 20f);
                float rH = 22f;
                setRect(dockRestoreRect, (this.width - rW) * 0.5f, this.height - rH - 8f, rW, rH);
                boolean rHov = !logoModalOpen && inBox(mouseX, mouseY, dockRestoreRect);
                nvg.drawGradientRoundedRect(vg, dockRestoreRect[0], dockRestoreRect[1], rW, rH,
                        RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), rHov ? 235 : 175),
                        RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), rHov ? 240 : 185),
                        11f, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, dockRestoreRect[0] + 0.5f, dockRestoreRect[1] + 0.5f, rW - 1f, rH - 1f,
                        RTConfigTheme.withAlpha(rHov ? accentLight : prof.secondary, rHov ? 200 : 100), 11f, 0.9f);
                nvg.drawCenteredText(vg, showDockLbl, dockRestoreRect[0] + rW * 0.5f, dockRestoreRect[1] + rH * 0.52f,
                        rHov ? 0xFFFFFFFF : RTConfigTheme.text85(), dFont, Fonts.SEMIBOLD);
            } else {
                setRect(dockRestoreRect, 0f, 0f, 0f, 0f);
                String alignName = alignCycleIndex == 0 ? (ru ? "Вид: L" : "Align: L")
                        : (alignCycleIndex == 1 ? (ru ? "Вид: C" : "Align: C") : (ru ? "Вид: Ряд" : "Align: R"));
                String visName = (selectedSlot != null && !selectedSlot.visible)
                        ? (ru ? "Показ." : "Show")
                        : (ru ? "Скрыть" : "Hide");
                String gridLbl = (ru ? "Сетка " : "Grid ") + getGridStep();
                String dimLabel = RTConfigMainMenuConfig.backgroundDim + "%";

                String[] labels = {
                        ru ? "Фон" : "Bg",
                        "✕",
                        alignName,
                        ru ? "Размер" : "Size",
                        ru ? "Лого" : "Logo",
                        gridLbl,
                        "?",
                        visName,
                        ru ? "Сброс" : "Reset",
                        "▾",
                        ru ? "Готово" : "Done"
                };

                float dockFont = 8.4f;
                float wWall = Math.max(30f, nvg.getTextWidth(vg, labels[BTN_WALL], dockFont, Fonts.SEMIBOLD) + 12f);
                float wClear = 19f;
                float dimLblW = nvg.getTextWidth(vg, dimLabel, 8.2f, Fonts.MEDIUM);
                dimTrackW = 36f;
                float wAlign = Math.max(44f, nvg.getTextWidth(vg, labels[BTN_LAYOUT_CYCLE], dockFont, Fonts.SEMIBOLD) + 12f);
                float wUni = Math.max(38f, nvg.getTextWidth(vg, labels[BTN_UNIFORM], dockFont, Fonts.SEMIBOLD) + 12f);
                float wLogo = Math.max(36f, nvg.getTextWidth(vg, labels[BTN_LOGO_EDIT], dockFont, Fonts.SEMIBOLD) + 12f);
                float wGrid = Math.max(44f, nvg.getTextWidth(vg, labels[BTN_GRID], dockFont, Fonts.SEMIBOLD) + 12f);
                float wHints = 19f;
                float wVis = Math.max(38f, nvg.getTextWidth(vg, labels[BTN_VISIBILITY], dockFont, Fonts.SEMIBOLD) + 12f);
                float wRst = Math.max(38f, nvg.getTextWidth(vg, labels[BTN_RESET], dockFont, Fonts.SEMIBOLD) + 12f);
                float wHideDock = 19f;
                float wDone = Math.max(44f, nvg.getTextWidth(vg, labels[BTN_DONE], dockFont, Fonts.SEMIBOLD) + 14f);

                float[] btnWidths = {wWall, wClear, wAlign, wUni, wLogo, wGrid, wHints, wVis, wRst, wHideDock, wDone};
                float totalDockW = 6f + wWall + 3f + wClear + 6f + 7f + dimLblW + 5f + dimTrackW + 7f + 6f
                        + wAlign + 3f + wUni + 3f + wLogo + 3f + wGrid + 3f + wHints + 3f + wVis + 3f + wRst + 3f + wHideDock + 5f + wDone + 6f;

                dockW = totalDockW;
                dockH = 30f;
                dockScale = Math.max(0.45f, Math.min(1.0f, (this.width - 14f) / dockW));
                dockX = (this.width - dockW * dockScale) * 0.5f;
                dockY = this.height - 9f - dockH * dockScale;

                final int dMouseX = RTConfigStudioWidgets.toStudioMouse(mouseX, dockX, dockScale);
                final int dMouseY = RTConfigStudioWidgets.toStudioMouse(mouseY, dockY, dockScale);

                if (draggingDimSlider && dimTrackW > 1f) {
                    float df = Math.max(0f, Math.min(1f, (dMouseX - dimTrackX) / dimTrackW));
                    RTConfigMainMenuConfig.backgroundDim = Math.round(df * 95f);
                }

                nvg.translate(vg, dockX, dockY);
                nvg.scale(vg, dockScale, dockScale);

                nvg.drawRoundedRect(vg, -1.5f, -1.5f, dockW + 3f, dockH + 3f, RTConfigTheme.withAlpha(accent, 18), 16f);
                nvg.drawGradientRoundedRect(vg, 0f, 0f, dockW, dockH,
                        RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 224),
                        RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 234),
                        15f, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawLine(vg, 14f, 0.8f, dockW - 14f, 0.8f, 0.75f, RTConfigTheme.withAlpha(0xFFFFFFFF, 44));
                nvg.drawHollowRoundRect(vg, 0.5f, 0.5f, dockW - 1f, dockH - 1f,
                        RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.30f), 95), 15f, 0.85f);

                float cx = 6f;
                float by = 5f;
                float bh = 20f;

                setRect(BTN_WALL, cx, by, btnWidths[BTN_WALL], bh);
                cx += btnWidths[BTN_WALL] + 3f;
                setRect(BTN_CLEAR, cx, by, btnWidths[BTN_CLEAR], bh);
                cx += btnWidths[BTN_CLEAR] + 6f;

                nvg.drawLine(vg, cx, 7f, cx, dockH - 7f, 0.85f, RTConfigTheme.withAlpha(0xFFFFFFFF, 22));
                cx += 7f;

                nvg.drawText(vg, dimLabel, cx, by + 10.5f, RTConfigTheme.text70(), 8.2f, Fonts.MEDIUM);
                dimTrackX = cx + dimLblW + 5f;
                dimTrackY = by + 10f;
                boolean hDim = !logoModalOpen && inBox(dMouseX, dMouseY, dimTrackX - 4f, by, dimTrackW + 8f, bh);
                RTConfigStudioWidgets.drawStudioSlider(vg, dimTrackX, by, dimTrackW, dimTrackY,
                        RTConfigMainMenuConfig.backgroundDim / 95f, hDim, draggingDimSlider);
                cx = dimTrackX + dimTrackW + 7f;

                nvg.drawLine(vg, cx, 7f, cx, dockH - 7f, 0.85f, RTConfigTheme.withAlpha(0xFFFFFFFF, 22));
                cx += 6f;

                for (int b = BTN_LAYOUT_CYCLE; b <= BTN_HIDE_DOCK; b++) {
                    setRect(b, cx, by, btnWidths[b], bh);
                    cx += btnWidths[b] + (b == BTN_HIDE_DOCK ? 5f : 3f);
                }
                setRect(BTN_DONE, cx, by, btnWidths[BTN_DONE], bh);
                layoutReady = true;

                for (int i = 0; i < DOCK_BTN_COUNT; i++) {
                    float[] r = btnRects[i];
                    boolean hov = !logoModalOpen && inBox(dMouseX, dMouseY, r[0], r[1], r[2], r[3]);
                    boolean enabled = (i != BTN_CLEAR || hasCustomBg);
                    boolean highlight = (i == BTN_DONE)
                            || (i == BTN_LOGO_EDIT && logoModalOpen)
                            || (i == BTN_GRID && RTConfigMainMenuConfig.editorGridSnap)
                            || (i == BTN_HINTS && !RTConfigMainMenuConfig.editorHideHints);
                    boolean destructive = (i == BTN_CLEAR && hasCustomBg);
                    RTConfigStudioWidgets.drawStudioButton(vg, r[0], r[1], r[2], r[3], 5.5f,
                            labels[i], dockFont, Fonts.SEMIBOLD, enabled, hov,
                            RTConfigStudioWidgets.smoothHover("mm_dock_" + i, hov && enabled), highlight, destructive);
                }

                float invDock = 1.0f / Math.max(0.05f, dockScale);
                nvg.scale(vg, invDock, invDock);
                nvg.translate(vg, -dockX, -dockY);
            }
        });

        // Rounded-corner GLSL Enchant Shimmer + Button Labels on preview
        if (!enchantTargets.isEmpty()) {
            RTConfigMainMenuRenderer.renderEnchantGlintAndForeground(enchantTargets);
        }

        // Subtle outer-edge bloom on hovered/selected nav buttons (adapts to wallpaper multi-glow!)
        if (!bloomTargets.isEmpty() && !logoModalOpen && RTConfigShaderPipeline.isAvailable()) {
            int[] wpPal = RTConfigMainMenuRenderer.INSTANCE.getActiveWallpaperPalette();
            int bCount = (wpPal != null && wpPal.length >= 2) ? Math.min(3, wpPal.length) : 1;
            int bColA = (wpPal != null && wpPal.length >= 1) ? wpPal[0] : prof.primary;
            int bColB = (wpPal != null && wpPal.length >= 2) ? wpPal[1] : prof.glowCore;
            int bColC = (wpPal != null && wpPal.length >= 3) ? wpPal[2] : bColB;
            for (int i = 0; i < bloomTargets.size(); i++) {
                float[] bt = bloomTargets.get(i);
                RTConfigShaderPipeline.renderAdditiveBloom(
                        bt[0], bt[1], bt[2], bt[3], bt[4],
                        bColA, bColB, bColC, bCount,
                        bt[5] * 0.56f, 5.5f * uiScale
                );
            }
        }

        // Inline Logo Customization Modal drawn cleanly on top of preview shimmer/bloom
        if (logoModalOpen) {
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                drawLogoModal(NanoVGHelper.INSTANCE, vg, mouseX, mouseY, ru, prof);
            });
        }

        GlStateManager.color(1f, 1f, 1f, 1f);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawLogoModal(NanoVGHelper nvg, long vg, int mouseX, int mouseY, boolean ru,
                               RTConfigMenuThemeFX.ThemeVisualProfile prof) {
        nvg.drawRect(vg, 0f, 0f, this.width, this.height, 0x80040308);
        modalW = 324f;
        int st = RTConfigMainMenuConfig.logoStyle;
        modalH = (st == 2) ? 256f : (st == 1 ? 356f : 296f);
        modalScale = RTConfigStudioWidgets.computeStudioScale(this.width, this.height, modalW, modalH, 24f);
        modalX = RTConfigStudioWidgets.computeStudioOriginX(this.width, modalW, modalScale);
        modalY = RTConfigStudioWidgets.computeStudioOriginY(this.height, modalH, modalScale);
        int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, modalX, modalScale);
        int my = RTConfigStudioWidgets.toStudioMouse(mouseY, modalY, modalScale);

        nvg.translate(vg, modalX, modalY);
        nvg.scale(vg, modalScale, modalScale);

        RTConfigStudioWidgets.drawStudioPanel(vg, 0f, 0f, modalW, modalH, 10f,
                RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 248), RTConfigTheme.controlBorder());
        nvg.drawText(vg, ru ? "Логотип" : "Logo", 14f, 18f, RTConfigTheme.text100(), 13f, Fonts.SEMIBOLD);

        float doneW = 58f;
        setRect(modalCloseRect, modalW - doneW - 12f, 9f, doneW, 20f);
        boolean dHov = inBox(mx, my, modalCloseRect);
        RTConfigStudioWidgets.drawStudioButton(vg, modalCloseRect[0], modalCloseRect[1], modalCloseRect[2], modalCloseRect[3],
                5f, ru ? "Готово" : "Done", 9.6f, Fonts.SEMIBOLD, true, dHov,
                RTConfigStudioWidgets.smoothHover("logo_m_done", dHov), true, false);

        nvg.drawLine(vg, 12f, 34f, modalW - 12f, 34f, 1f, RTConfigTheme.divider());

        boolean caret = (System.currentTimeMillis() / 500L) % 2L == 0L;
        nvg.drawText(vg, ru ? "Заголовок" : "Title", 14f, 47f, RTConfigTheme.text75(), 9.2f, Fonts.MEDIUM);
        setRect(titleFieldRect, 14f, 54f, modalW - 28f, 22f);
        RTConfigStudioWidgets.drawStudioTextField(vg, titleFieldRect[0], titleFieldRect[1], titleFieldRect[2], titleFieldRect[3],
                RTConfigMainMenuConfig.logoTitle, "RTConfig", logoFocusedField == 1, caret);

        nvg.drawText(vg, ru ? "Подзаголовок" : "Subtitle", 14f, 88f, RTConfigTheme.text75(), 9.2f, Fonts.MEDIUM);
        setRect(subFieldRect, 14f, 95f, modalW - 28f, 22f);
        RTConfigStudioWidgets.drawStudioTextField(vg, subFieldRect[0], subFieldRect[1], subFieldRect[2], subFieldRect[3],
                RTConfigMainMenuConfig.logoSubtitle, ru ? "Пусто = скрыто" : "Blank = hidden", logoFocusedField == 2, caret);

        // Theme Letters count + Custom Black Characters override
        float accentColW = 104f;
        float blackColX = 14f + accentColW + 8f;
        float blackColW = modalW - 28f - accentColW - 8f;
        nvg.drawText(vg, ru ? "Буквы темы" : "Theme Letters", 14f, 129f, RTConfigTheme.text75(), 9.0f, Fonts.MEDIUM);
        nvg.drawText(vg, ru ? "Чёрные символы" : "Black Letters", blackColX, 129f, RTConfigTheme.text75(), 9.0f, Fonts.MEDIUM);

        setRect(accentMinusRect, 14f, 136f, 24f, 22f);
        setRect(accentPlusRect, 14f + accentColW - 24f, 136f, 24f, 22f);
        boolean minHov = inBox(mx, my, accentMinusRect);
        boolean plsHov = inBox(mx, my, accentPlusRect);
        RTConfigStudioWidgets.drawStudioButton(vg, accentMinusRect[0], accentMinusRect[1], accentMinusRect[2], accentMinusRect[3],
                4.5f, "-", 11f, Fonts.BOLD, RTConfigMainMenuConfig.logoAccentChars > 0, minHov,
                RTConfigStudioWidgets.smoothHover("logo_ac_m", minHov), false, false);
        nvg.drawRoundedRect(vg, 40f, 136f, accentColW - 52f, 22f, RTConfigTheme.bgInput(), 4.5f);
        nvg.drawHollowRoundRect(vg, 40f, 136f, accentColW - 52f, 22f, RTConfigTheme.controlBorder(), 4.5f, 0.9f);
        nvg.drawCenteredText(vg, String.valueOf(Math.max(0, RTConfigMainMenuConfig.logoAccentChars)),
                14f + accentColW * 0.5f, 147.5f, RTConfigTheme.text95(), 10.2f, Fonts.SEMIBOLD);
        RTConfigStudioWidgets.drawStudioButton(vg, accentPlusRect[0], accentPlusRect[1], accentPlusRect[2], accentPlusRect[3],
                4.5f, "+", 11f, Fonts.BOLD, RTConfigMainMenuConfig.logoAccentChars < 16, plsHov,
                RTConfigStudioWidgets.smoothHover("logo_ac_p", plsHov), false, false);

        setRect(blackFieldRect, blackColX, 136f, blackColW, 22f);
        RTConfigStudioWidgets.drawStudioTextField(vg, blackFieldRect[0], blackFieldRect[1], blackFieldRect[2], blackFieldRect[3],
                RTConfigMainMenuConfig.logoBlackChars, ru ? "напр. Config / 3-8" : "e.g. Config / 3-8", logoFocusedField == 3, caret);

        nvg.drawText(vg, ru ? "Шрифт" : "Font", 14f, 171f, RTConfigTheme.text75(), 9.2f, Fonts.MEDIUM);
        String[] fontNames = ru
                ? new String[]{"Сериф", "Чёткий", "Простой"}
                : new String[]{"Serif", "Sharp", "Simple"};
        float fw = (modalW - 28f - 8f) / 3f;
        for (int i = 0; i < 3; i++) {
            float fx = 14f + i * (fw + 4f);
            setRect(fontBtnRects[i], fx, 178f, fw, 20f);
            boolean hov = inBox(mx, my, fontBtnRects[i]);
            boolean active = (RTConfigMainMenuConfig.logoFont == i);
            RTConfigStudioWidgets.drawStudioButton(vg, fx, 178f, fw, 20f, 4.5f, fontNames[i], 8.2f, Fonts.SEMIBOLD,
                    true, hov, RTConfigStudioWidgets.smoothHover("logo_fnt_" + i, hov), active, false);
        }

        nvg.drawText(vg, ru ? "Объект" : "Object", 14f, 211f, RTConfigTheme.text75(), 9.2f, Fonts.MEDIUM);
        String[] styles = ru ? new String[]{"Кристалл", "3D Блок", "Нет"} : new String[]{"Crystal", "3D Block", "None"};
        float sw = (modalW - 28f - 8f) / 3f;
        for (int i = 0; i < 3; i++) {
            float sx = 14f + i * (sw + 4f);
            setRect(styleBtnRects[i], sx, 218f, sw, 22f);
            boolean hov = inBox(mx, my, styleBtnRects[i]);
            boolean active = (RTConfigMainMenuConfig.logoStyle == i);
            RTConfigStudioWidgets.drawStudioButton(vg, sx, 218f, sw, 22f, 5f, styles[i], 9.2f, Fonts.SEMIBOLD,
                    true, hov, RTConfigStudioWidgets.smoothHover("logo_st_" + i, hov), active, false);
        }

        if (st != 2) {
            nvg.drawText(vg, ru ? "Фон объекта" : "Backdrop FX", 14f, 253f, RTConfigTheme.text75(), 9.2f, Fonts.MEDIUM);
            String[] fxs = ru
                    ? new String[]{"Кольцо", "Белый круг", "Аура", "Нет"}
                    : new String[]{"Orbit Ring", "White Circle", "Glow Aura", "None"};
            float fxW = (modalW - 28f - 12f) / 4f;
            for (int i = 0; i < 4; i++) {
                float fxX = 14f + i * (fxW + 4f);
                setRect(backdropBtnRects[i], fxX, 260f, fxW, 20f);
                boolean hov = inBox(mx, my, backdropBtnRects[i]);
                boolean active = (RTConfigMainMenuConfig.heroBackdropStyle == i);
                RTConfigStudioWidgets.drawStudioButton(vg, fxX, 260f, fxW, 20f, 4.5f, fxs[i], 8.0f, Fonts.SEMIBOLD,
                        true, hov, RTConfigStudioWidgets.smoothHover("logo_fx_" + i, hov), active, false);
            }
        }

        if (st == 1) {
            nvg.drawText(vg, ru ? "Блок" : "Block", 14f, 293f, RTConfigTheme.text75(), 9.2f, Fonts.MEDIUM);
            String[] blocks = ru
                    ? new String[]{"Дёрн", "Аметист", "Редстоун", "Изумруд", "Алмаз", "Обсидиан"}
                    : new String[]{"Grass", "Amethyst", "Redstone", "Emerald", "Diamond", "Obsidian"};
            float bw = (modalW - 28f - 8f) / 3f;
            for (int i = 0; i < 6; i++) {
                int row = i / 3;
                int col = i % 3;
                float bx = 14f + col * (bw + 4f);
                float by = 300f + row * 22f;
                setRect(blockBtnRects[i], bx, by, bw, 19f);
                boolean hov = inBox(mx, my, blockBtnRects[i]);
                boolean active = (RTConfigMainMenuConfig.logoBlock == i);
                RTConfigStudioWidgets.drawStudioButton(vg, bx, by, bw, 19f, 4.5f, blocks[i], 8.6f, Fonts.SEMIBOLD,
                        true, hov, RTConfigStudioWidgets.smoothHover("logo_bk_" + i, hov), active, false);
            }
        }

        float inv = 1f / Math.max(0.05f, modalScale);
        nvg.scale(vg, inv, inv);
        nvg.translate(vg, -modalX, -modalY);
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

    private static RTConfigMainMenuRenderer.MenuButtonSlot findSlotById(List<RTConfigMainMenuRenderer.MenuButtonSlot> list, int id) {
        for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
            if (s.id == id) return s;
        }
        return null;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);

        if (logoModalOpen) {
            if (mouseButton != 0) return;
            int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, modalX, modalScale);
            int my = RTConfigStudioWidgets.toStudioMouse(mouseY, modalY, modalScale);
            if (mx < 0 || mx > modalW || my < 0 || my > modalH || inBox(mx, my, modalCloseRect)) {
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.06f);
                logoModalOpen = false;
                logoFocusedField = 0;
                RTConfigMainMenuConfig.getInstance().save();
                return;
            }
            if (inBox(mx, my, titleFieldRect)) {
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
                logoFocusedField = 1;
                return;
            }
            if (inBox(mx, my, subFieldRect)) {
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
                logoFocusedField = 2;
                return;
            }
            if (inBox(mx, my, blackFieldRect)) {
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
                logoFocusedField = 3;
                return;
            }
            if (inBox(mx, my, accentMinusRect)) {
                if (RTConfigMainMenuConfig.logoAccentChars > 0) {
                    RTConfigMainMenuConfig.logoAccentChars--;
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.04f);
                    RTConfigMainMenuConfig.getInstance().save();
                }
                logoFocusedField = 0;
                return;
            }
            if (inBox(mx, my, accentPlusRect)) {
                if (RTConfigMainMenuConfig.logoAccentChars < 16) {
                    RTConfigMainMenuConfig.logoAccentChars++;
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.1f);
                    RTConfigMainMenuConfig.getInstance().save();
                }
                logoFocusedField = 0;
                return;
            }
            logoFocusedField = 0;
            for (int i = 0; i < 3; i++) {
                if (inBox(mx, my, fontBtnRects[i])) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.1f);
                    RTConfigMainMenuConfig.logoFont = i;
                    RTConfigMainMenuConfig.getInstance().save();
                    return;
                }
            }
            for (int i = 0; i < 3; i++) {
                if (inBox(mx, my, styleBtnRects[i])) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.1f);
                    RTConfigMainMenuConfig.logoStyle = i;
                    RTConfigMainMenuConfig.getInstance().save();
                    return;
                }
            }
            if (RTConfigMainMenuConfig.logoStyle != 2) {
                for (int i = 0; i < 4; i++) {
                    if (inBox(mx, my, backdropBtnRects[i])) {
                        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.1f);
                        RTConfigMainMenuConfig.heroBackdropStyle = i;
                        RTConfigMainMenuConfig.getInstance().save();
                        return;
                    }
                }
            }
            if (RTConfigMainMenuConfig.logoStyle == 1) {
                for (int i = 0; i < 6; i++) {
                    if (inBox(mx, my, blockBtnRects[i])) {
                        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.1f);
                        RTConfigMainMenuConfig.logoBlock = i;
                        RTConfigMainMenuConfig.getInstance().save();
                        return;
                    }
                }
            }
            return;
        }

        if (mouseButton == 0) {
            if (inBox(mouseX, mouseY, toolbarRestoreRect)) {
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
                RTConfigMainMenuConfig.editorHideTopBar = false;
                RTConfigMainMenuConfig.getInstance().save();
                return;
            }
            if (inBox(mouseX, mouseY, toolbarHideRect)) {
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.02f);
                RTConfigMainMenuConfig.editorHideTopBar = true;
                RTConfigMainMenuConfig.getInstance().save();
                return;
            }
            if (inBox(mouseX, mouseY, dockRestoreRect)) {
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
                RTConfigMainMenuConfig.editorHideDock = false;
                RTConfigMainMenuConfig.getInstance().save();
                return;
            }
            if (inBox(mouseX, mouseY, undoPillRect)) {
                performUndo();
                return;
            }
            if (inBox(mouseX, mouseY, redoPillRect)) {
                performRedo();
                return;
            }
            if (inBox(mouseX, mouseY, hintsCloseRect)) {
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.04f);
                RTConfigMainMenuConfig.editorHideHints = true;
                RTConfigMainMenuConfig.getInstance().save();
                return;
            }
        }

        if (!RTConfigMainMenuConfig.editorHideDock && layoutReady && (mouseButton == 0 || mouseButton == 1)) {
            final boolean ru = RTConfigI18n.isRussian();
            final int dMouseX = RTConfigStudioWidgets.toStudioMouse(mouseX, dockX, dockScale);
            final int dMouseY = RTConfigStudioWidgets.toStudioMouse(mouseY, dockY, dockScale);
            boolean insideDock = dMouseX >= 0 && dMouseX <= dockW && dMouseY >= 0 && dMouseY <= dockH;

            if (insideDock) {
                if (mouseButton == 1) {
                    if (hitBtn(dMouseX, dMouseY, BTN_GRID)) {
                        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
                        RTConfigMainMenuConfig.editorGridSize = (RTConfigMainMenuConfig.editorGridSize + 1) % 3;
                        RTConfigMainMenuConfig.getInstance().save();
                        triggerSnapPulse();
                    }
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_WALL)) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
                    RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(
                            ru ? "Выберите фон (PNG/JPG/GIF)" : "Select Wallpaper (PNG/JPG/GIF)",
                            new String[]{"png", "jpg", "jpeg", "gif", "bmp", "tga"},
                            path -> {
                                String clean = RTConfigAssetBridgeImpl.sanitizePickedPath(path);
                                if (clean.isEmpty()) return;
                                File f = new File(clean);
                                if (f.isFile()) {
                                    RTConfigMainMenuConfig.backgroundPath = f.getAbsolutePath();
                                    RTConfigMainMenuConfig.backgroundPreset = 0;
                                    RTConfigMainMenuConfig.customMenuEnabled = true;
                                    RTConfigMainMenuConfig.getInstance().enabled = true;
                                    RTConfigMainMenuConfig.getInstance().save();
                                    RTConfigMainMenuRenderer.INSTANCE.invalidateMedia();
                                }
                            }
                    );
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_CLEAR)) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.02f);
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
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
                    pushUndoSnapshot();
                    alignCycleIndex = (alignCycleIndex + 1) % 3;
                    applyAlignmentPreset(alignCycleIndex);
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_UNIFORM)) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
                    pushUndoSnapshot();
                    List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
                    boolean multiSel = selectedIds.size() > 1;
                    RTConfigMainMenuRenderer.MenuButtonSlot ref = selectedSlot != null ? selectedSlot : findSlotById(list, RTConfigMainMenuRenderer.ACTION_SINGLEPLAYER);
                    int targetW = ref != null ? ref.width : 236;
                    int targetH = ref != null ? ref.height : 30;
                    for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
                        boolean apply = multiSel ? selectedIds.contains(s.id) : RTConfigMainMenuRenderer.isMainNavSlot(s.id);
                        if (apply) {
                            s.width = Math.max(64, Math.min(440, targetW));
                            s.height = Math.max(18, Math.min(72, targetH));
                        }
                    }
                    triggerSnapPulse();
                    RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_LOGO_EDIT)) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.1f);
                    logoModalOpen = true;
                    logoFocusedField = 0;
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_GRID)) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.06f);
                    RTConfigMainMenuConfig.editorGridSnap = !RTConfigMainMenuConfig.editorGridSnap;
                    RTConfigMainMenuConfig.getInstance().save();
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_HINTS)) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.06f);
                    RTConfigMainMenuConfig.editorHideHints = !RTConfigMainMenuConfig.editorHideHints;
                    RTConfigMainMenuConfig.getInstance().save();
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_VISIBILITY)) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.06f);
                    List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
                    boolean anyVisibleTarget = false;
                    for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
                        if (selectedIds.contains(s.id) || s == selectedSlot) {
                            anyVisibleTarget = anyVisibleTarget || s.visible;
                        }
                    }
                    pushUndoSnapshot();
                    boolean nextVis = !anyVisibleTarget;
                    for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
                        if (selectedIds.contains(s.id) || s == selectedSlot) {
                            s.visible = nextVis;
                            syncLegacyHideFlags(s);
                        }
                    }
                    RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_RESET)) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.0f);
                    pushUndoSnapshot();
                    RTConfigMainMenuRenderer.INSTANCE.resetDefaultSlots();
                    triggerSnapPulse();
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_HIDE_DOCK)) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.02f);
                    RTConfigMainMenuConfig.editorHideDock = true;
                    RTConfigMainMenuConfig.getInstance().save();
                    return;
                }
                if (hitBtn(dMouseX, dMouseY, BTN_DONE)) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.12f);
                    RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    this.mc.displayGuiScreen(parentScreen);
                    return;
                }
                return;
            }
        }

        List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        refreshComputedSlotRects(list);
        boolean ctrl = isCtrlKeyDown();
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
                if (mouseButton == 0 && ctrl) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
                    if (selectedIds.contains(slot.id) && selectedIds.size() > 1) {
                        selectedIds.remove(slot.id);
                    } else {
                        selectedIds.add(slot.id);
                        selectedSlot = slot;
                    }
                    return;
                }

                if (mouseButton == 0 && RTConfigMainMenuRenderer.isLogoSlot(slot.id) && handleHit == 0) {
                    long clickNow = System.currentTimeMillis();
                    if (clickNow - lastLogoClickMs < 320L) {
                        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.1f);
                        logoModalOpen = true;
                        logoFocusedField = 0;
                        lastLogoClickMs = 0L;
                        return;
                    }
                    lastLogoClickMs = clickNow;
                }

                if (!selectedIds.contains(slot.id) || selectedIds.size() <= 1) {
                    selectedIds.clear();
                    selectedIds.add(slot.id);
                }
                selectedSlot = slot;

                if (mouseButton == 1 && inside) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.04f);
                    pushUndoSnapshot();
                    slot.visible = !slot.visible;
                    syncLegacyHideFlags(slot);
                    RTConfigMainMenuRenderer.INSTANCE.saveLayout();
                    return;
                }
                if (mouseButton == 0) {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.05f);
                    pushUndoSnapshot();
                    draggingSlot = slot;
                    resizeMode = handleHit;
                    dragStartMouseX = mouseX;
                    dragStartMouseY = mouseY;
                    dragStartRects.clear();
                    for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
                        if (s == slot || selectedIds.contains(s.id)) {
                            int[] r = renderedSlotRects.get(s.id);
                            if (r == null) r = RTConfigMainMenuRenderer.computeScaledSlotRect(s, this.width, this.height);
                            dragStartRects.put(s.id, new int[]{r[0], r[1], r[2], r[3]});
                        }
                    }
                    lastSnapSignature = 0;
                    return;
                }
            }
        }

        if (mouseButton == 0 && !ctrl) {
            selectedIds.clear();
            selectedSlot = null;
        }
    }

    private static void syncLegacyHideFlags(RTConfigMainMenuRenderer.MenuButtonSlot slot) {
        if (slot.id == RTConfigMainMenuRenderer.ACTION_ACCOUNT) {
            RTConfigMainMenuConfig.hideAccountSwitcher = !slot.visible;
            RTConfigMainMenuConfig.getInstance().save();
        } else if (slot.id == RTConfigMainMenuRenderer.ACTION_STUDIO) {
            RTConfigMainMenuConfig.hideCustomizeButton = !slot.visible;
            RTConfigMainMenuConfig.getInstance().save();
        }
    }

    private static int getResizeHitMode(int mx, int my, int x, int y, int bw, int bh) {
        if (mx < x - 2 || mx > x + bw + 4 || my < y - 2 || my > y + bh + 4) return 0;
        boolean onRight = mx >= x + bw - 8 && mx <= x + bw + 4;
        boolean onBottom = my >= y + bh - 7 && my <= y + bh + 4;
        if (onRight && onBottom) return 3;
        if (onRight) return 1;
        if (onBottom) return 2;
        return 0;
    }

    private void applyAlignmentPreset(int mode) {
        List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
        List<RTConfigMainMenuRenderer.MenuButtonSlot> targets = new ArrayList<>();
        for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
            if (RTConfigMainMenuRenderer.isMainNavSlot(s.id)) {
                targets.add(s);
            }
        }
        if (targets.isEmpty()) return;

        float w = Math.max(1, this.width);
        float h = Math.max(1, this.height);
        float uiScale = RTConfigMainMenuRenderer.computeLayoutScale(this.width, this.height);

        if (mode == 0) {
            float xPct = 0.055f;
            for (int i = 0; i < targets.size(); i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = targets.get(i);
                s.width = 216;
                s.height = 30;
                s.xPct = xPct;
                s.centered = false;
                s.yPct = 0.34f + i * 0.078f;
            }
        } else if (mode == 1) {
            for (int i = 0; i < targets.size(); i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = targets.get(i);
                s.width = 236;
                s.height = 30;
                s.xPct = 0.50f;
                s.centered = true;
                s.yPct = 0.34f + i * 0.078f;
            }
        } else {
            int count = targets.size();
            float gap = Math.max(4f, 9f * uiScale);
            float avail = Math.max(200f, w - 20f);
            int scaledBtnW = Math.max(48, Math.min(Math.round(112 * uiScale), Math.round((avail - gap * (count - 1)) / count)));
            int rawBtnW = Math.max(56, Math.min(180, Math.round(scaledBtnW / Math.max(0.45f, uiScale * RTConfigTheme.buttonWidthScale()))));
            float totalRowW = count * scaledBtnW + (count - 1) * gap;
            float startX = Math.max(8, (w - totalRowW) * 0.5f);
            float anchorBotY = (RTConfigMainMenuConfig.editorHideDock || dockY <= 20f) ? (h - 14f) : dockY;
            float rowY = Math.max(h * 0.55f, anchorBotY - Math.round(42f * uiScale));
            for (int i = 0; i < count; i++) {
                RTConfigMainMenuRenderer.MenuButtonSlot s = targets.get(i);
                s.width = rawBtnW;
                s.height = 30;
                s.centered = false;
                s.xPct = Math.min(w - scaledBtnW - 6, startX + i * (scaledBtnW + gap)) / w;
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
        if (draggingSlot == null || logoModalOpen) return;

        float uiScale = RTConfigMainMenuRenderer.computeLayoutScale(this.width, this.height);
        boolean util = RTConfigMainMenuRenderer.isUtilitySlot(draggingSlot.id);
        boolean logo = RTConfigMainMenuRenderer.isLogoSlot(draggingSlot.id);
        float wFactor = (util || logo) ? uiScale : Math.max(0.4f, uiScale * RTConfigTheme.buttonWidthScale());
        float hFactor = (util || logo) ? uiScale : Math.max(0.4f, uiScale * RTConfigTheme.buttonHeightScale());

        int[] startMain = dragStartRects.get(draggingSlot.id);
        int curX = startMain != null ? startMain[0] : Math.round(this.width * draggingSlot.xPct);
        int curY = startMain != null ? startMain[1] : Math.round(this.height * draggingSlot.yPct);

        if (resizeMode != 0) {
            int grid = getGridStep();
            int minW = util ? 22 : 64;
            int minH = logo ? 32 : 18;
            int maxW = util ? 320 : 460;
            int maxH = logo ? 160 : 72;
            if (resizeMode == 1 || resizeMode == 3) {
                int rawW = draggingSlot.centered
                        ? Math.round((mouseX - (this.width * 0.5f)) * 2.0f / wFactor)
                        : Math.round((mouseX - curX) / wFactor);
                int finalW = RTConfigMainMenuConfig.editorGridSnap ? snapToStep(rawW, grid) : rawW;
                finalW = Math.max(minW, Math.min(maxW, finalW));
                if (finalW != draggingSlot.width) {
                    draggingSlot.width = finalW;
                    triggerSnapPulse();
                }
            }
            if (resizeMode == 2 || resizeMode == 3) {
                int rawH = Math.round((mouseY - curY) / hFactor);
                int finalH = RTConfigMainMenuConfig.editorGridSnap ? snapToStep(rawH, H_STEP) : rawH;
                finalH = Math.max(minH, Math.min(maxH, finalH));
                if (finalH != draggingSlot.height) {
                    draggingSlot.height = finalH;
                    triggerSnapPulse();
                }
            }
        } else {
            int grid = getGridStep();
            int dx = mouseX - dragStartMouseX;
            int dy = mouseY - dragStartMouseY;
            if (RTConfigMainMenuConfig.editorGridSnap && startMain != null) {
                int snappedX = snapToStep(startMain[0] + dx, grid);
                int snappedY = snapToStep(startMain[1] + dy, grid);
                dx = snappedX - startMain[0];
                dy = snappedY - startMain[1];
            }

            List<RTConfigMainMenuRenderer.MenuButtonSlot> list = RTConfigMainMenuRenderer.INSTANCE.getSlots();
            for (RTConfigMainMenuRenderer.MenuButtonSlot s : list) {
                if (s != draggingSlot && !selectedIds.contains(s.id)) continue;
                int[] st = dragStartRects.get(s.id);
                if (st == null) continue;
                int nx = Math.max(4, Math.min(Math.max(4, this.width - st[2] - 4), st[0] + dx));
                int ny = Math.max(4, Math.min(Math.max(4, this.height - st[3] - 4), st[1] + dy));

                boolean singleCenter = (selectedIds.size() <= 1)
                        && (RTConfigMainMenuConfig.editorGridSnap || Keyboard.isKeyDown(Keyboard.KEY_LSHIFT))
                        && Math.abs((nx + st[2] * 0.5f) - this.width * 0.5f) <= 6f;
                s.centered = singleCenter;
                s.xPct = singleCenter ? 0.50f : (nx / (float) Math.max(1, this.width));
                s.yPct = ny / (float) Math.max(1, this.height);
            }

            int sig = (dx * 31) ^ dy;
            if (sig != lastSnapSignature && RTConfigMainMenuConfig.editorGridSnap) {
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
            dragStartRects.clear();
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
