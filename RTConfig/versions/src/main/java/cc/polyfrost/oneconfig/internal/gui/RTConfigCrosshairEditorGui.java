package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * Pure OneConfig NanoVG Multi-Color Animated Pixel Crosshair Studio:
 * - Resolutions: 15x15, 30x30, 60x60, 120x120
 * - Up to 16 animation frames with compact < N > selector pill + mouse wheel scrubbing
 * - Per-pixel multi-color palette + dynamic/invert swatch + eraser + eyedropper (MMB)
 * - Adaptive NanoVG viewport scaling for any window resolution
 */
public class RTConfigCrosshairEditorGui extends GuiScreen {
    private static final int SYM_NONE = 0;
    private static final int SYM_X = 1;
    private static final int SYM_Y = 2;
    private static final int SYM_4WAY = 3;

    private static final int PANEL_W = 564;
    private static final int PANEL_H = 408;
    private static final int BOX_AREA = 228;

    /**
     * Slot 0 is CROSSHAIR_PIXEL_DEFAULT (uses global Crosshair Color or Vanilla Invert),
     * Slots 1..9 are explicit per-pixel ARGB colors, Slot 10 is Eraser tool.
     */
    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFFE11D2E, 0xFFFF6B6B, 0xFFFF9F1C, 0xFFFFD166,
            0xFF2EC4B6, 0xFF3A86FF, 0xFF8338EC, 0xFF141118
    };

    private final GuiScreen parentScreen;
    private int gridSize;
    private int frameCount;
    private int[][][] frames;
    private int selectedFrame = 0;
    private int symmetryMode = SYM_4WAY;
    private boolean previewPlaying = true;
    private int previewBackdropMode = 0; // 0 = Split Dark/Stone, 1 = Sky, 2 = Grass, 3 = Checker
    private boolean useDynamicBrush = true;
    private boolean eraserTool = false;
    private int brushColor = 0xFFFFFFFF;
    private int activePaintButton = -1;
    private int activeSlider = 0; // 1 = scale, 2 = fps
    private String statusText = "";
    private long statusExpiresMs = 0L;
    private final RTConfigStudioWidgets.StudioColorPickerState colorPicker = new RTConfigStudioWidgets.StudioColorPickerState();

    private static final int MAX_UNDO = 40;
    private final Deque<UndoState> undoStack = new ArrayDeque<>();

    private static final class UndoState {
        final int gridSize;
        final int gridSizeMode;
        final int frameCount;
        final int animFramesMode;
        final int selectedFrame;
        final int[][][] frames;

        UndoState(int gridSize, int gridSizeMode, int frameCount, int animFramesMode, int selectedFrame, int[][][] frames) {
            this.gridSize = gridSize;
            this.gridSizeMode = gridSizeMode;
            this.frameCount = frameCount;
            this.animFramesMode = animFramesMode;
            this.selectedFrame = selectedFrame;
            this.frames = frames;
        }
    }

    public RTConfigCrosshairEditorGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        loadFromConfig();
    }

    private void loadFromConfig() {
        this.gridSize = RTConfigVisualsConfig.getActiveCrosshairSize();
        this.frameCount = RTConfigVisualsConfig.getActiveCrosshairFrameCount();
        this.frames = new int[16][gridSize][gridSize];
        for (int f = 0; f < 16; f++) {
            int[][] src = RTConfigVisualsConfig.getCrosshairFramePixels(f < frameCount ? f : 0);
            for (int y = 0; y < gridSize; y++) {
                System.arraycopy(src[y], 0, frames[f][y], 0, gridSize);
            }
        }
        if (selectedFrame >= frameCount) selectedFrame = 0;
    }

    private void saveToConfig() {
        RTConfigVisualsConfig.saveCrosshairPixelFrames(frames, gridSize, frameCount);
        RTConfigVisualsConfig.customCrosshairEnabled = true;
        RTConfigVisualsConfig.getInstance().save();
    }

    private void resizeGridCanvas(int newMode) {
        RTConfigVisualsConfig.crosshairGridSizeMode = newMode;
        int newSize = RTConfigVisualsConfig.getActiveCrosshairSize();
        int[][][] resized = new int[16][newSize][newSize];
        int oldSize = this.gridSize;
        for (int f = 0; f < 16; f++) {
            resized[f] = RTConfigVisualsConfig.adaptPixelGrid(frames[f], oldSize, newSize);
        }
        this.gridSize = newSize;
        this.frames = resized;
        saveToConfig();
    }

    private void changeFrameCountMode(int newMode) {
        int prevCount = this.frameCount;
        RTConfigVisualsConfig.crosshairAnimFramesMode = newMode;
        this.frameCount = RTConfigVisualsConfig.getActiveCrosshairFrameCount();
        if (frameCount > prevCount) {
            int[][] seed = frames[Math.max(0, Math.min(selectedFrame, prevCount - 1))];
            for (int f = prevCount; f < frameCount; f++) {
                if (isFrameEmpty(f)) copyMatrix(seed, frames[f]);
            }
        }
        if (selectedFrame >= frameCount) selectedFrame = 0;
        saveToConfig();
    }

    private boolean isFrameEmpty(int f) {
        for (int y = 0; y < gridSize; y++) {
            for (int x = 0; x < gridSize; x++) {
                if (frames[f][y][x] != 0) return false;
            }
        }
        return true;
    }

    private void copyMatrix(int[][] src, int[][] dst) {
        for (int y = 0; y < gridSize; y++) {
            System.arraycopy(src[y], 0, dst[y], 0, gridSize);
        }
    }

    private float uiScale() {
        return RTConfigStudioWidgets.computeStudioScale(this.width, this.height, PANEL_W, PANEL_H, 20f);
    }

    private int localX(int rawX) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawX, RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, s), s);
    }

    private int localY(int rawY) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawY, RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, s), s);
    }

    private float getCellPxF() {
        return BOX_AREA / (float) gridSize;
    }

    private void pushUndoState() {
        int[][][] snap = new int[16][gridSize][gridSize];
        for (int f = 0; f < 16; f++) {
            for (int y = 0; y < gridSize; y++) {
                System.arraycopy(frames[f][y], 0, snap[f][y], 0, gridSize);
            }
        }
        undoStack.push(new UndoState(
                gridSize,
                RTConfigVisualsConfig.crosshairGridSizeMode,
                frameCount,
                RTConfigVisualsConfig.crosshairAnimFramesMode,
                selectedFrame,
                snap
        ));
        while (undoStack.size() > MAX_UNDO) {
            undoStack.removeLast();
        }
    }

    private void undoLast() {
        boolean ru = RTConfigI18n.isRussian();
        if (undoStack.isEmpty()) {
            setStatus(ru ? "Нечего отменять" : "Nothing to undo");
            return;
        }
        UndoState st = undoStack.pop();
        RTConfigVisualsConfig.crosshairGridSizeMode = st.gridSizeMode;
        RTConfigVisualsConfig.crosshairAnimFramesMode = st.animFramesMode;
        this.gridSize = st.gridSize;
        this.frameCount = st.frameCount;
        this.frames = st.frames;
        this.selectedFrame = Math.max(0, Math.min(st.frameCount - 1, st.selectedFrame));
        saveToConfig();
        setStatus(ru ? "Действие отменено" : "Undone");
    }

    private void copyShareCode() {
        boolean ru = RTConfigI18n.isRussian();
        StringBuilder sb = new StringBuilder();
        sb.append("RTXH2:").append(gridSize).append(':').append(frameCount).append(':');
        for (int f = 0; f < frameCount; f++) {
            if (f > 0) sb.append('|');
            RTConfigVisualsConfig.encodeRleFrame(sb, frames[f], gridSize);
        }
        GuiScreen.setClipboardString(sb.toString());
        setStatus(ru ? "Код прицела скопирован!" : "Crosshair code copied!");
    }

    private void pasteShareCode() {
        boolean ru = RTConfigI18n.isRussian();
        String raw = GuiScreen.getClipboardString();
        if (raw == null || raw.trim().isEmpty()) {
            setStatus(ru ? "Буфер обмена пуст" : "Clipboard is empty");
            return;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("RTXH2:")) {
            String[] parts = trimmed.split(":", 4);
            if (parts.length < 4) {
                setStatus(ru ? "Повреждённый код прицела" : "Corrupted crosshair code");
                return;
            }
            try {
                int parsedSize = Integer.parseInt(parts[1]);
                int parsedFrames = Integer.parseInt(parts[2]);
                if (parsedSize < 15 || parsedSize > 120) {
                    setStatus(ru ? "Неподдерживаемый размер сетки" : "Unsupported grid size");
                    return;
                }
                if (parsedFrames != 1 && parsedFrames != 8 && parsedFrames != 16) {
                    setStatus(ru ? "Неверное число кадров" : "Unsupported frame count");
                    return;
                }
                String[] frameStrs = parts[3].split("\\|", -1);
                int normSize = (parsedSize >= 90) ? 120 : (parsedSize >= 45 ? 60 : (parsedSize >= 24 ? 30 : 15));
                int[][][] parsed = new int[16][normSize][normSize];
                for (int f = 0; f < parsedFrames && f < frameStrs.length; f++) {
                    int[][] decoded = RTConfigVisualsConfig.decodeRleFrame(frameStrs[f], parsedSize);
                    if (decoded == null) {
                        setStatus(ru ? "Повреждённый кадр #" + (f + 1) : "Corrupted frame #" + (f + 1));
                        return;
                    }
                    parsed[f] = parsedSize == normSize ? decoded : RTConfigVisualsConfig.adaptPixelGrid(decoded, parsedSize, normSize);
                }
                pushUndoState();
                RTConfigVisualsConfig.crosshairGridSizeMode = RTConfigVisualsConfig.crosshairModeForSize(normSize);
                RTConfigVisualsConfig.crosshairAnimFramesMode = parsedFrames == 16 ? 2 : (parsedFrames == 8 ? 1 : 0);
                this.gridSize = normSize;
                this.frameCount = parsedFrames;
                this.frames = parsed;
                this.selectedFrame = 0;
                saveToConfig();
                setStatus(ru ? "Мультицветной прицел импортирован!" : "Crosshair imported!");
            } catch (Throwable t) {
                setStatus(ru ? "Ошибка разбора кода" : "Failed to parse code");
            }
            return;
        }

        if (!trimmed.startsWith("RTXH:")) {
            setStatus(ru ? "Нужен код RTXH: или RTXH2:" : "Invalid code (expected RTXH: or RTXH2:)");
            return;
        }
        String[] headerAndData = trimmed.split(":", 4);
        if (headerAndData.length < 4) {
            setStatus(ru ? "Повреждённый код прицела" : "Corrupted crosshair code");
            return;
        }
        try {
            int parsedSize = Integer.parseInt(headerAndData[1]);
            int parsedFrames = Integer.parseInt(headerAndData[2]);
            if (parsedSize < 15 || parsedSize > 120) {
                setStatus(ru ? "Неподдерживаемый размер сетки" : "Unsupported grid size");
                return;
            }
            if (parsedFrames != 1 && parsedFrames != 8 && parsedFrames != 16) {
                setStatus(ru ? "Неверное число кадров" : "Unsupported frame count");
                return;
            }
            String[] frameStrs = headerAndData[3].split("\\|", -1);
            int expectedLen = parsedSize * parsedSize;
            int normSize = (parsedSize >= 90) ? 120 : (parsedSize >= 45 ? 60 : (parsedSize >= 24 ? 30 : 15));
            int[][][] parsed = new int[16][normSize][normSize];
            for (int f = 0; f < parsedFrames && f < frameStrs.length; f++) {
                String fs = frameStrs[f];
                if (fs.length() != expectedLen) {
                    setStatus(ru ? "Повреждённый кадр #" + (f + 1) : "Corrupted frame #" + (f + 1));
                    return;
                }
                int[][] tmp = new int[parsedSize][parsedSize];
                for (int i = 0; i < expectedLen; i++) {
                    tmp[i / parsedSize][i % parsedSize] = fs.charAt(i) == '1' ? RTConfigVisualsConfig.CROSSHAIR_PIXEL_DEFAULT : 0;
                }
                parsed[f] = parsedSize == normSize ? tmp : RTConfigVisualsConfig.adaptPixelGrid(tmp, parsedSize, normSize);
            }
            pushUndoState();
            RTConfigVisualsConfig.crosshairGridSizeMode = RTConfigVisualsConfig.crosshairModeForSize(normSize);
            RTConfigVisualsConfig.crosshairAnimFramesMode = parsedFrames == 16 ? 2 : (parsedFrames == 8 ? 1 : 0);
            this.gridSize = normSize;
            this.frameCount = parsedFrames;
            this.frames = parsed;
            this.selectedFrame = 0;
            saveToConfig();
            setStatus(ru ? "Код прицела импортирован!" : "Crosshair code imported!");
        } catch (Throwable t) {
            setStatus(ru ? "Ошибка разбора кода" : "Failed to parse code");
        }
    }

    private void setStatus(String msg) {
        this.statusText = msg == null ? "" : msg;
        this.statusExpiresMs = System.currentTimeMillis() + 2800L;
    }

    private void closePainter() {
        saveToConfig();
        this.mc.displayGuiScreen(parentScreen);
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        saveToConfig();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            if (colorPicker.open) {
                colorPicker.close();
                return;
            }
            closePainter();
            return;
        }
        boolean ctrl = Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);
        if (ctrl && keyCode == Keyboard.KEY_Z) {
            undoLast();
            return;
        }
        if (keyCode == Keyboard.KEY_B) {
            eraserTool = false;
            return;
        }
        if (keyCode == Keyboard.KEY_E) {
            eraserTool = !eraserTool;
            return;
        }
        if (keyCode == Keyboard.KEY_SPACE && frameCount > 1) {
            previewPlaying = !previewPlaying;
            return;
        }
        if (frameCount > 1) {
            if (keyCode == Keyboard.KEY_LEFT) {
                selectedFrame = (selectedFrame - 1 + frameCount) % frameCount;
                return;
            }
            if (keyCode == Keyboard.KEY_RIGHT) {
                selectedFrame = (selectedFrame + 1) % frameCount;
                return;
            }
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int dWheel = Mouse.getEventDWheel();
        if (dWheel != 0 && frameCount > 1) {
            int rawX = Mouse.getEventX() * this.width / Math.max(1, this.mc.displayWidth);
            int rawY = this.height - Mouse.getEventY() * this.height / Math.max(1, this.mc.displayHeight) - 1;
            int mx = localX(rawX);
            int my = localY(rawY);
            if (inBox(mx, my, 14, PANEL_H - 38, 232, 26)) {
                int step = dWheel > 0 ? -1 : 1;
                selectedFrame = (selectedFrame + step + frameCount) % frameCount;
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        final boolean ru = RTConfigI18n.isRussian();
        final int accent = RTConfigTheme.accent();
        final float scale = uiScale();
        final float txOrigin = RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, scale);
        final float tyOrigin = RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, scale);
        final int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, txOrigin, scale);
        final int my = RTConfigStudioWidgets.toStudioMouse(mouseY, tyOrigin, scale);
        final int left = 0;
        final int top = 0;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0xA2060508);
            nvg.translate(vg, txOrigin, tyOrigin);
            nvg.scale(vg, scale, scale);

            RTConfigStudioWidgets.drawStudioPanel(vg, left, top, PANEL_W, PANEL_H, 16f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 248), RTConfigTheme.controlBorder());

            String title = ru ? "Редактор прицела" : "Crosshair Editor";
            RTConfigStudioWidgets.drawStudioHeader(vg, left, top, PANEL_W, SVGs.APERTURE_FILL, title,
                    ru ? "ЛКМ: цвет  •  ПКМ: стереть  •  Палитра: свой цвет на пиксель"
                       : "LMB: Paint  •  RMB: Erase  •  Per-pixel multi-color palette");

            boolean swHov = inBox(mx, my, left + PANEL_W - 156, top + 18, 36, 18);
            nvg.drawText(vg, RTConfigVisualsConfig.customCrosshairEnabled ? "ON" : "OFF", left + PANEL_W - 184, top + 27,
                    RTConfigVisualsConfig.customCrosshairEnabled ? RTConfigTheme.accentLight() : RTConfigTheme.text60(), 10.5f, Fonts.SEMIBOLD);
            RTConfigStudioWidgets.drawStudioSwitch(vg, left + PANEL_W - 156, top + 18, RTConfigVisualsConfig.customCrosshairEnabled, swHov);

            boolean doneHov = inBox(mx, my, left + PANEL_W - 106, top + 15, 90, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, left + PANEL_W - 106, top + 15, 90, 24, 7f,
                    ru ? "Готово" : "Done", 11f, Fonts.SEMIBOLD, true, doneHov,
                    RTConfigStudioWidgets.smoothHover("xh_done", doneHov), true, false);

            // Left Canvas
            float cellPx = getCellPxF();
            int boxX = left + 16;
            int boxY = top + 62;

            RTConfigStudioWidgets.drawStudioCard(vg, boxX - 4, boxY - 4, BOX_AREA + 8, BOX_AREA + 8, 10f,
                    0xFF141115, RTConfigTheme.controlBorder());

            int[][] cur = frames[selectedFrame];
            int midA = (gridSize - 1) / 2;
            int midB = gridSize / 2;

            if (gridSize <= 30) {
                float gap = gridSize <= 15 ? 1.0f : 0.65f;
                for (int y = 0; y < gridSize; y++) {
                    for (int x = 0; x < gridSize; x++) {
                        float cx = boxX + x * cellPx;
                        float cy = boxY + y * cellPx;
                        boolean onAxis = (x == midA || x == midB || y == midA || y == midB);
                        boolean isCenter = (x == midA || x == midB) && (y == midA || y == midB);
                        int cellBg = ((x + y) % 2 == 0) ? 0xFF171316 : 0xFF1E191C;
                        if (onAxis) cellBg = 0xFF281B21;
                        if (isCenter) cellBg = 0xFF421C29;

                        nvg.drawRect(vg, cx, cy, Math.max(1f, cellPx - gap), Math.max(1f, cellPx - gap), cellBg);
                        int pxVal = cur[y][x];
                        if (pxVal != 0) {
                            int drawC = resolvePixelDisplayColor(pxVal);
                            nvg.drawRoundedRect(vg, cx + 0.35f, cy + 0.35f, Math.max(1f, cellPx - gap - 0.7f), Math.max(1f, cellPx - gap - 0.7f), drawC, gridSize <= 15 ? 1.2f : 0.6f);
                        }
                    }
                }
            } else {
                // High-density canvas (60x60 / 120x120): fast background + axis guides + only drawn pixels
                int tileSize = 16;
                float tilePx = BOX_AREA / (float) tileSize;
                for (int ty = 0; ty < tileSize; ty++) {
                    for (int tx = 0; tx < tileSize; tx++) {
                        int col = ((tx + ty) % 2 == 0) ? 0xFF161316 : 0xFF1B171B;
                        nvg.drawRect(vg, boxX + tx * tilePx, boxY + ty * tilePx, tilePx, tilePx, col);
                    }
                }
                float axisX = boxX + (gridSize * 0.5f) * cellPx;
                float axisY = boxY + (gridSize * 0.5f) * cellPx;
                nvg.drawRect(vg, boxX, axisY - 0.6f, BOX_AREA, 1.2f, 0x70E11D2E);
                nvg.drawRect(vg, axisX - 0.6f, boxY, 1.2f, BOX_AREA, 0x70E11D2E);
                for (int y = 0; y < gridSize; y++) {
                    for (int x = 0; x < gridSize; x++) {
                        int pxVal = cur[y][x];
                        if (pxVal == 0) continue;
                        nvg.drawRect(vg, boxX + x * cellPx, boxY + y * cellPx, Math.max(1.0f, cellPx), Math.max(1.0f, cellPx), resolvePixelDisplayColor(pxVal));
                    }
                }
            }

            if (inBox(mx, my, boxX, boxY, BOX_AREA - 1, BOX_AREA - 1)) {
                int hx = Math.max(0, Math.min(gridSize - 1, (int) ((mx - boxX) / cellPx)));
                int hy = Math.max(0, Math.min(gridSize - 1, (int) ((my - boxY) / cellPx)));
                float hSize = Math.max(2f, cellPx);
                nvg.drawHollowRoundRect(vg, boxX + hx * cellPx, boxY + hy * cellPx, hSize, hSize, accent, 0.8f, 1.1f);
            }

            // Multi-Color Unified Palette Row (Dynamic DEF + 9 swatches + Custom (+) + Eraser)
            int palY = boxY + BOX_AREA + 10;
            int[] palette = RTConfigStudioWidgets.getUnifiedPalette(9);
            // Slot 0: Dynamic/Global Color
            boolean selDyn = !eraserTool && useDynamicBrush;
            int dynCol = RTConfigVisualsConfig.crosshairColor != null ? RTConfigVisualsConfig.crosshairColor.getRGB() : 0xFFFFFFFF;
            nvg.drawRoundedRect(vg, left + 12, palY, 22f, 18f, RTConfigTheme.withAlpha(dynCol, 220), 4.5f);
            nvg.drawCenteredText(vg, "D", left + 12 + 11f, palY + 9.5f, 0xFF101014, 9f, Fonts.SEMIBOLD);
            nvg.drawHollowRoundRect(vg, left + 12, palY, 22f, 18f, selDyn ? 0xFFFFFFFF : RTConfigTheme.controlBorder(), 4.5f, selDyn ? 1.8f : 1.0f);

            int swW = 18;
            int swGap = 2;
            for (int i = 0; i < palette.length; i++) {
                float sx = left + 37 + i * (swW + swGap);
                boolean sel = !eraserTool && !useDynamicBrush && brushColor == palette[i];
                nvg.drawRoundedRect(vg, sx, palY, swW, 18f, palette[i], 4.5f);
                nvg.drawHollowRoundRect(vg, sx, palY, swW, 18f, sel ? 0xFFFFFFFF : RTConfigTheme.controlBorder(), 4.5f, sel ? 1.8f : 1.0f);
            }

            // Custom Color (+) picker button
            float addX = left + 37 + 9 * (swW + swGap) + 1;
            boolean addHov = inBox(mx, my, addX, palY, 18f, 18f);
            RTConfigStudioWidgets.drawStudioButton(vg, addX, palY, 18f, 18f, 4.5f, "+", 10.5f, Fonts.SEMIBOLD,
                    true, addHov, RTConfigStudioWidgets.smoothHover("xh_addc", addHov), colorPicker.open, false);

            // Eraser chip at end of palette
            float erX = addX + 20f;
            boolean erHov = inBox(mx, my, erX, palY, 18f, 18f);
            RTConfigStudioWidgets.drawStudioButton(vg, erX, palY, 18f, 18f, 4.5f, "E", 9f, Fonts.SEMIBOLD,
                    true, erHov, RTConfigStudioWidgets.smoothHover("xh_er", erHov), eraserTool, !eraserTool);

            // Undo / Copy / Paste Row under Palette
            int ucpY = palY + 24;
            int ucpW = 76;
            String[] ucpLabels = {
                    (ru ? "Отмена" : "Undo") + (undoStack.isEmpty() ? "" : (" (" + undoStack.size() + ")")),
                    ru ? "Коп. код" : "Copy Code",
                    ru ? "Вставить" : "Paste Code"
            };
            for (int i = 0; i < 3; i++) {
                int ux = left + 12 + i * (ucpW + 4);
                boolean hov = inBox(mx, my, ux, ucpY, ucpW, 20);
                boolean enabledBtn = i != 0 || !undoStack.isEmpty();
                RTConfigStudioWidgets.drawStudioButton(vg, ux, ucpY, ucpW, 20, 5.5f, ucpLabels[i], 9.3f, Fonts.SEMIBOLD,
                        enabledBtn, hov, RTConfigStudioWidgets.smoothHover("xh_ucp_" + i, hov), false, false);
            }
            if (!statusText.isEmpty() && System.currentTimeMillis() < statusExpiresMs) {
                nvg.drawText(vg, statusText, left + 12, ucpY + 28, RTConfigTheme.accentLight(), 9.2f, Fonts.MEDIUM);
            } else {
                nvg.drawText(vg, ru ? "B: кисть  •  E: ластик  •  Space: стоп/пуск  •  Ctrl+Z: отм." : "B: Brush  •  E: Eraser  •  Space: Play  •  Ctrl+Z: Undo",
                        left + 12, ucpY + 28, RTConfigTheme.text50(), 8.6f, Fonts.REGULAR);
            }

            // Right Column
            int rx = left + 264;
            int rw = 284;

            // 1:1 Live Preview Card (click to cycle backdrop: Dark / Sky / Grass / Checker)
            int prevY = top + 62;
            int prevH = 74;
            if (previewBackdropMode == 1) {
                nvg.drawGradientRoundedRect(vg, rx, prevY, rw, prevH, 0xFF3B82F6, 0xFF93C5FD, 9f, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, rx + 0.5f, prevY + 0.5f, rw - 1f, prevH - 1f, RTConfigTheme.controlBorder(), 9f, 1.0f);
            } else if (previewBackdropMode == 2) {
                nvg.drawGradientRoundedRect(vg, rx, prevY, rw, prevH, 0xFF2D6A3B, 0xFF1F4B2A, 9f, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, rx + 0.5f, prevY + 0.5f, rw - 1f, prevH - 1f, RTConfigTheme.controlBorder(), 9f, 1.0f);
            } else if (previewBackdropMode == 3) {
                RTConfigStudioWidgets.drawStudioCard(vg, rx, prevY, rw, prevH, 9f, 0xFF1E1E24, RTConfigTheme.controlBorder());
                int cell = 12;
                for (int gy = prevY + 2; gy < prevY + prevH - 2; gy += cell) {
                    for (int gx = rx + 2; gx < rx + rw - 2; gx += cell) {
                        if ((((gx - rx) / cell) + ((gy - prevY) / cell)) % 2 == 0) {
                            nvg.drawRect(vg, gx, gy, Math.min(cell, rx + rw - 2 - gx), Math.min(cell, prevY + prevH - 2 - gy), 0xFF2E2E38);
                        }
                    }
                }
            } else {
                RTConfigStudioWidgets.drawStudioCard(vg, rx, prevY, rw, prevH, 9f, 0xFF1D283A, RTConfigTheme.controlBorder());
                nvg.drawRoundedRect(vg, rx + rw * 0.5f, prevY + 1f, rw * 0.5f - 1f, prevH - 2f, 0xFF292429, 8f);
            }

            int previewFrameIdx = selectedFrame;
            if (frameCount > 1 && previewPlaying) {
                int fps = Math.max(1, RTConfigVisualsConfig.crosshairAnimFps);
                long stepMs = Math.max(20L, 1000L / fps);
                previewFrameIdx = (int) ((System.currentTimeMillis() / stepMs) % frameCount);
            }
            String bdName = previewBackdropMode == 1 ? (ru ? "Небо" : "Sky")
                    : (previewBackdropMode == 2 ? (ru ? "Трава" : "Grass")
                    : (previewBackdropMode == 3 ? (ru ? "Сетка" : "Grid") : (ru ? "Тьма" : "Dark")));
            int prevLblCol = previewBackdropMode == 1 ? 0xFF0F172A : 0xFFEAEAEA;
            nvg.drawText(vg, (ru ? "Превью 1:1" : "1:1 Preview") + (frameCount > 1 ? (" #" + (previewFrameIdx + 1)) : ""),
                    rx + 9, prevY + 12, prevLblCol, 10f, Fonts.SEMIBOLD);
            float bdW = nvg.getTextWidth(vg, bdName, 8.6f, Fonts.SEMIBOLD) + 12f;
            nvg.drawRoundedRect(vg, rx + rw - bdW - 6f, prevY + 5f, bdW, 14f, 0x88000000, 4.5f);
            nvg.drawCenteredText(vg, bdName, rx + rw - bdW * 0.5f - 6f, prevY + 12.2f, 0xFFF8FAFC, 8.6f, Fonts.SEMIBOLD);

            int[][] prevGrid = frames[previewFrameIdx];
            float userScale = Math.max(0.25f, Math.min(2.0f, RTConfigVisualsConfig.crosshairPixelScale));
            float totalPreviewSpan = 15.0f * userScale;
            float pScale = totalPreviewSpan / (float) gridSize;
            float pCenterX = rx + rw * 0.5f - totalPreviewSpan * 0.5f;
            float pCenterY = prevY + prevH * 0.5f - totalPreviewSpan * 0.5f + 4f;
            for (int y = 0; y < gridSize; y++) {
                for (int x = 0; x < gridSize; x++) {
                    int pxVal = prevGrid[y][x];
                    if (pxVal == 0) continue;
                    float px = pCenterX + x * pScale;
                    float py = pCenterY + y * pScale;
                    int col;
                    if (pxVal == RTConfigVisualsConfig.CROSSHAIR_PIXEL_DEFAULT) {
                        col = (x < gridSize / 2) ? 0xFF141414 : 0xFFF2F2F2;
                        if (!RTConfigVisualsConfig.crosshairVanillaInvert && RTConfigVisualsConfig.crosshairColor != null) {
                            col = RTConfigVisualsConfig.crosshairColor.getRGB();
                        }
                    } else {
                        col = pxVal;
                    }
                    nvg.drawRect(vg, px, py, pScale, pScale, col);
                }
            }

            // Right Controls Grid (2 columns x 5 rows)
            int bw = (rw - 6) / 2;
            int by = prevY + prevH + 8;
            String[] btnLabels = {
                    (ru ? "Сетка: " : "Grid: ") + gridSize + "x" + gridSize,
                    frameCount == 1 ? (ru ? "Кадры: 1" : "Frames: 1") : ((ru ? "Кадры: " : "Frames: ") + frameCount),
                    ru ? "Ваниль +" : "Vanilla +",
                    ru ? "Малый +" : "Small +",
                    ru ? "Точка" : "Dot",
                    ru ? "Разрыв +" : "Open +",
                    ru ? "Круг" : "Circle",
                    ru ? "Т-форма" : "T-Shape",
                    ru ? "Очистить кадр" : "Clear Frame",
                    getSymmetryLabel(ru)
            };
            for (int i = 0; i < 10; i++) {
                int col = i % 2;
                int row = i / 2;
                int bx = rx + col * (bw + 6);
                int yy = by + row * 22;
                boolean hov = inBox(mx, my, bx, yy, bw, 19);
                RTConfigStudioWidgets.drawStudioButton(vg, bx, yy, bw, 19, 5.5f, btnLabels[i], 9.8f, Fonts.SEMIBOLD,
                        true, hov, RTConfigStudioWidgets.smoothHover("xh_b_" + i, hov),
                        i == 9 && symmetryMode != SYM_NONE, i == 8);
            }

            // Toggle Pills Row (Invert | Outline | Spread)
            int ty = by + 5 * 22 + 2;
            int w3 = (rw - 8) / 3;
            boolean hInv = inBox(mx, my, rx, ty, w3, 19);
            RTConfigStudioWidgets.drawStudioButton(vg, rx, ty, w3, 19, 5.5f,
                    (ru ? "Инверт: " : "Invert: ") + (RTConfigVisualsConfig.crosshairVanillaInvert ? "ON" : "OFF"),
                    9.3f, Fonts.SEMIBOLD, true, hInv, RTConfigStudioWidgets.smoothHover("xh_inv", hInv),
                    RTConfigVisualsConfig.crosshairVanillaInvert, false);

            boolean hOut = inBox(mx, my, rx + w3 + 4, ty, w3, 19);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + w3 + 4, ty, w3, 19, 5.5f,
                    (ru ? "Контур: " : "Outline: ") + (RTConfigVisualsConfig.crosshairOutline ? "ON" : "OFF"),
                    9.3f, Fonts.SEMIBOLD, true, hOut, RTConfigStudioWidgets.smoothHover("xh_out", hOut),
                    RTConfigVisualsConfig.crosshairOutline, false);

            boolean hSpr = inBox(mx, my, rx + (w3 + 4) * 2, ty, w3, 19);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + (w3 + 4) * 2, ty, w3, 19, 5.5f,
                    (ru ? "Разброс: " : "Spread: ") + (RTConfigVisualsConfig.crosshairDynamicSpread ? "ON" : "OFF"),
                    9.3f, Fonts.SEMIBOLD, true, hSpr, RTConfigStudioWidgets.smoothHover("xh_spr", hSpr),
                    RTConfigVisualsConfig.crosshairDynamicSpread, false);

            // Scale & FPS Sliders
            int sly = ty + 28;
            int slW = frameCount > 1 ? (rw - 10) / 2 : rw;
            nvg.drawText(vg, (ru ? "Размер: " : "Scale: ") + String.format(Locale.US, "%.2fx", RTConfigVisualsConfig.crosshairPixelScale),
                    rx, sly, RTConfigTheme.text85(), 9.8f, Fonts.MEDIUM);
            boolean hSc = inBox(mx, my, rx - 4, sly + 5, slW + 8, 16);
            RTConfigStudioWidgets.drawStudioSlider(vg, rx, sly, slW, sly + 13f,
                    (RTConfigVisualsConfig.crosshairPixelScale - 0.25f) / 1.75f, hSc, activeSlider == 1);

            if (frameCount > 1) {
                int fx = rx + slW + 10;
                nvg.drawText(vg, "FPS: " + RTConfigVisualsConfig.crosshairAnimFps, fx, sly, RTConfigTheme.text85(), 9.8f, Fonts.MEDIUM);
                boolean hFps = inBox(mx, my, fx - 4, sly + 5, slW + 8, 16);
                RTConfigStudioWidgets.drawStudioSlider(vg, fx, sly, slW, sly + 13f,
                        (RTConfigVisualsConfig.crosshairAnimFps - 1f) / 23f, hFps, activeSlider == 2);
            }

            // Compact < Frame N / M > Pill + Animation Controls
            int tlY = top + PANEL_H - 36;
            if (frameCount > 1) {
                int pillX = left + 12;
                int pillW = 236;
                RTConfigStudioWidgets.drawStudioCard(vg, pillX, tlY, pillW, 22, 11f,
                        RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());

                boolean hPrev = inBox(mx, my, pillX + 2, tlY + 2, 30, 18);
                RTConfigStudioWidgets.drawStudioButton(vg, pillX + 2, tlY + 2, 30, 18, 9f, "<", 10.5f, Fonts.SEMIBOLD,
                        true, hPrev, RTConfigStudioWidgets.smoothHover("xh_fprev", hPrev), false, false);

                String frameLabel = (ru ? "Кадр " : "Frame ") + (selectedFrame + 1) + " / " + frameCount;
                nvg.drawCenteredText(vg, frameLabel, pillX + pillW * 0.5f, tlY + 11.5f, RTConfigTheme.text100(), 10.2f, Fonts.SEMIBOLD);

                boolean hNext = inBox(mx, my, pillX + pillW - 32, tlY + 2, 30, 18);
                RTConfigStudioWidgets.drawStudioButton(vg, pillX + pillW - 32, tlY + 2, 30, 18, 9f, ">", 10.5f, Fonts.SEMIBOLD,
                        true, hNext, RTConfigStudioWidgets.smoothHover("xh_fnext", hNext), false, false);

                boolean hCp = inBox(mx, my, rx, tlY + 1, 138, 20);
                RTConfigStudioWidgets.drawStudioButton(vg, rx, tlY + 1, 138, 20, 5.5f,
                        ru ? "Коп. пред. кадр" : "Copy Prev Frame", 9.8f, Fonts.SEMIBOLD, true, hCp,
                        RTConfigStudioWidgets.smoothHover("xh_cp", hCp), false, false);

                boolean hPl = inBox(mx, my, rx + 144, tlY + 1, 140, 20);
                RTConfigStudioWidgets.drawStudioButton(vg, rx + 144, tlY + 1, 140, 20, 5.5f,
                        previewPlaying ? (ru ? "Пауза превью" : "Pause Preview") : (ru ? "Играть превью" : "Play Preview"),
                        9.8f, Fonts.SEMIBOLD, true, hPl, RTConfigStudioWidgets.smoothHover("xh_pl", hPl), previewPlaying, false);
            } else {
                nvg.drawText(vg,
                        ru ? "Включите 'Кадры: 8' или '16' справа для покадровой анимации" : "Cycle 'Frames' button above to animate up to 16 frames",
                        left + 12, tlY + 12, RTConfigTheme.text50(), 9.4f, Fonts.REGULAR);
            }
            colorPicker.draw(vg, mx, my, true);
            nvg.resetTransform(vg);
        });

        GlStateManager.color(1f, 1f, 1f, 1f);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private int resolvePixelDisplayColor(int pxVal) {
        if (pxVal == RTConfigVisualsConfig.CROSSHAIR_PIXEL_DEFAULT) {
            if (!RTConfigVisualsConfig.crosshairVanillaInvert && RTConfigVisualsConfig.crosshairColor != null) {
                return RTConfigVisualsConfig.crosshairColor.getRGB();
            }
            return 0xFFFFFFFF;
        }
        return pxVal;
    }

    private String getSymmetryLabel(boolean ru) {
        switch (symmetryMode) {
            case SYM_X: return ru ? "Симм: X" : "Sym: X";
            case SYM_Y: return ru ? "Симм: Y" : "Sym: Y";
            case SYM_4WAY: return ru ? "Симм: 4x" : "Sym: 4-Way";
            default: return ru ? "Симм: Нет" : "Sym: Off";
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);

        final int mx = localX(mouseX);
        final int my = localY(mouseY);
        final int left = 0;
        final int top = 0;

        if (colorPicker.open) {
            Integer chosen = colorPicker.mouseClicked(mx, my, mouseButton, true);
            if (chosen != null) {
                brushColor = chosen;
                useDynamicBrush = false;
                eraserTool = false;
            }
            return;
        }

        if (mouseButton == 0) {
            if (inBox(mx, my, left + PANEL_W - 156, top + 18, 36, 18)) {
                RTConfigVisualsConfig.getInstance().enabled = true;
                RTConfigVisualsConfig.customCrosshairEnabled = !RTConfigVisualsConfig.customCrosshairEnabled;
                RTConfigVisualsConfig.getInstance().save();
                return;
            }
            if (inBox(mx, my, left + PANEL_W - 106, top + 15, 90, 24)) {
                closePainter();
                return;
            }

            // Unified Palette swatches
            int palY = top + 62 + BOX_AREA + 10;
            int[] palette = RTConfigStudioWidgets.getUnifiedPalette(9);
            int swW = 18;
            int swGap = 2;
            if (inBox(mx, my, left + 12, palY, 22f, 18f)) {
                useDynamicBrush = true;
                eraserTool = false;
                return;
            }
            for (int i = 0; i < palette.length; i++) {
                float sx = left + 37 + i * (swW + swGap);
                if (inBox(mx, my, sx, palY, swW, 18f)) {
                    useDynamicBrush = false;
                    eraserTool = false;
                    brushColor = palette[i];
                    return;
                }
            }
            float addX = left + 37 + 9 * (swW + swGap) + 1;
            if (inBox(mx, my, addX, palY, 18f, 18f)) {
                colorPicker.openAt(brushColor, addX, palY, PANEL_W, PANEL_H, true);
                return;
            }
            float erX = addX + 20f;
            if (inBox(mx, my, erX, palY, 18f, 18f)) {
                eraserTool = !eraserTool;
                return;
            }

            // Undo / Copy / Paste row under palette
            int ucpY = palY + 24;
            int ucpW = 76;
            if (inBox(mx, my, left + 12, ucpY, ucpW, 20)) {
                undoLast();
                return;
            }
            if (inBox(mx, my, left + 12 + (ucpW + 4), ucpY, ucpW, 20)) {
                copyShareCode();
                return;
            }
            if (inBox(mx, my, left + 12 + (ucpW + 4) * 2, ucpY, ucpW, 20)) {
                pasteShareCode();
                return;
            }

            int rx = left + 264;
            int rw = 284;
            if (inBox(mx, my, rx, top + 62, rw, 74)) {
                previewBackdropMode = (previewBackdropMode + 1) % 4;
                return;
            }
            int bw = (rw - 6) / 2;
            int by = top + 62 + 74 + 8;

            for (int i = 0; i < 10; i++) {
                int bx = rx + (i % 2) * (bw + 6);
                int yy = by + (i / 2) * 22;
                if (inBox(mx, my, bx, yy, bw, 19)) {
                    switch (i) {
                        case 0: pushUndoState(); resizeGridCanvas((RTConfigVisualsConfig.crosshairGridSizeMode + 1) % 4); return;
                        case 1: pushUndoState(); changeFrameCountMode((RTConfigVisualsConfig.crosshairAnimFramesMode + 1) % 3); return;
                        case 2: pushUndoState(); applyPresetVanilla(); break;
                        case 3: pushUndoState(); applyPresetSmallPlus(); break;
                        case 4: pushUndoState(); applyPresetDot(); break;
                        case 5: pushUndoState(); applyPresetOpenPlus(); break;
                        case 6: pushUndoState(); applyPresetCircle(); break;
                        case 7: pushUndoState(); applyPresetTShape(); break;
                        case 8: pushUndoState(); clearPixels(); break;
                        case 9: symmetryMode = (symmetryMode + 1) % 4; return;
                    }
                    saveToConfig();
                    return;
                }
            }

            int ty = by + 5 * 22 + 2;
            int w3 = (rw - 8) / 3;
            if (inBox(mx, my, rx, ty, w3, 19)) {
                RTConfigVisualsConfig.crosshairVanillaInvert = !RTConfigVisualsConfig.crosshairVanillaInvert;
                RTConfigVisualsConfig.getInstance().save();
                return;
            }
            if (inBox(mx, my, rx + w3 + 4, ty, w3, 19)) {
                RTConfigVisualsConfig.crosshairOutline = !RTConfigVisualsConfig.crosshairOutline;
                RTConfigVisualsConfig.getInstance().save();
                return;
            }
            if (inBox(mx, my, rx + (w3 + 4) * 2, ty, w3, 19)) {
                RTConfigVisualsConfig.crosshairDynamicSpread = !RTConfigVisualsConfig.crosshairDynamicSpread;
                RTConfigVisualsConfig.getInstance().save();
                return;
            }

            int sly = ty + 28;
            int slW = frameCount > 1 ? (rw - 10) / 2 : rw;
            if (inBox(mx, my, rx - 4, sly + 4, slW + 8, 18)) {
                activeSlider = 1;
                applySlider(mx);
                return;
            }
            if (frameCount > 1 && inBox(mx, my, rx + slW + 6, sly + 4, slW + 8, 18)) {
                activeSlider = 2;
                applySlider(mx);
                return;
            }

            if (frameCount > 1) {
                int tlY = top + PANEL_H - 36;
                int pillX = left + 12;
                int pillW = 236;
                if (inBox(mx, my, pillX + 2, tlY + 2, 30, 18)) {
                    selectedFrame = (selectedFrame - 1 + frameCount) % frameCount;
                    return;
                }
                if (inBox(mx, my, pillX + pillW - 32, tlY + 2, 30, 18)) {
                    selectedFrame = (selectedFrame + 1) % frameCount;
                    return;
                }
                if (inBox(mx, my, rx, tlY + 1, 138, 20)) {
                    pushUndoState();
                    int prev = (selectedFrame - 1 + frameCount) % frameCount;
                    copyMatrix(frames[prev], frames[selectedFrame]);
                    saveToConfig();
                    return;
                }
                if (inBox(mx, my, rx + 144, tlY + 1, 140, 20)) {
                    previewPlaying = !previewPlaying;
                    return;
                }
            }
        }

        if (mouseButton == 0 || mouseButton == 1 || mouseButton == 2) {
            int boxX = left + 16;
            int boxY = top + 62;
            if (inBox(mx, my, boxX, boxY, BOX_AREA - 1, BOX_AREA - 1)) {
                if (mouseButton == 2) {
                    float cellPx = getCellPxF();
                    int px = Math.max(0, Math.min(gridSize - 1, (int) ((mx - boxX) / cellPx)));
                    int py = Math.max(0, Math.min(gridSize - 1, (int) ((my - boxY) / cellPx)));
                    int picked = frames[selectedFrame][py][px];
                    if (picked == RTConfigVisualsConfig.CROSSHAIR_PIXEL_DEFAULT) {
                        useDynamicBrush = true;
                        eraserTool = false;
                    } else if (picked != 0) {
                        useDynamicBrush = false;
                        eraserTool = false;
                        brushColor = picked;
                    }
                    return;
                }
                pushUndoState();
                activePaintButton = mouseButton;
                paintAt(mx, my, mouseButton == 0 && !eraserTool);
            }
        }
    }

    private void applySlider(int mx) {
        int rx = 264;
        int rw = 284;
        int slW = frameCount > 1 ? (rw - 10) / 2 : rw;
        if (activeSlider == 1) {
            float f = Math.max(0f, Math.min(1f, (mx - rx) / (float) slW));
            RTConfigVisualsConfig.crosshairPixelScale = Math.round((0.25f + f * 1.75f) * 20f) / 20f;
        } else if (activeSlider == 2) {
            int fx = rx + slW + 10;
            float f = Math.max(0f, Math.min(1f, (mx - fx) / (float) slW));
            RTConfigVisualsConfig.crosshairAnimFps = Math.max(1, Math.min(24, Math.round(1f + f * 23f)));
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        int mx = localX(mouseX);
        int my = localY(mouseY);
        if (colorPicker.mouseClickMove(mx, my, true)) {
            return;
        }
        if (activeSlider != 0 && clickedMouseButton == 0) {
            applySlider(mx);
            return;
        }
        if (activePaintButton == 0 || activePaintButton == 1) {
            paintAt(mx, my, activePaintButton == 0 && !eraserTool);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        colorPicker.mouseReleased();
        if (activeSlider != 0) {
            activeSlider = 0;
            RTConfigVisualsConfig.getInstance().save();
        }
        if (activePaintButton != -1) {
            activePaintButton = -1;
            saveToConfig();
        }
    }

    private void paintAt(int mx, int my, boolean draw) {
        int boxX = 16;
        int boxY = 62;
        if (mx < boxX || mx >= boxX + BOX_AREA || my < boxY || my >= boxY + BOX_AREA) return;
        float cellPx = getCellPxF();
        int x = Math.max(0, Math.min(gridSize - 1, (int) ((mx - boxX) / cellPx)));
        int y = Math.max(0, Math.min(gridSize - 1, (int) ((my - boxY) / cellPx)));
        int paintVal = draw ? activeBrushValue() : 0;
        setPixelWithSymmetry(x, y, paintVal);
    }

    private int activeBrushValue() {
        return useDynamicBrush ? RTConfigVisualsConfig.CROSSHAIR_PIXEL_DEFAULT : brushColor;
    }

    private void setPixelWithSymmetry(int x, int y, int value) {
        int[][] pixels = frames[selectedFrame];
        pixels[y][x] = value;
        int mx = gridSize - 1 - x;
        int my = gridSize - 1 - y;
        if (symmetryMode == SYM_X || symmetryMode == SYM_4WAY) pixels[y][mx] = value;
        if (symmetryMode == SYM_Y || symmetryMode == SYM_4WAY) pixels[my][x] = value;
        if (symmetryMode == SYM_4WAY) pixels[my][mx] = value;
    }

    private void clearPixels() {
        int[][] pixels = frames[selectedFrame];
        for (int y = 0; y < gridSize; y++) for (int x = 0; x < gridSize; x++) pixels[y][x] = 0;
    }

    private void applyPresetVanilla() {
        clearPixels();
        int[][] p = frames[selectedFrame];
        int c = (gridSize - 1) / 2;
        int arm = Math.max(3, gridSize / 4);
        int col = activeBrushValue();
        for (int i = c - arm; i <= c + arm; i++) if (i >= 0 && i < gridSize) { p[c][i] = col; p[i][c] = col; }
    }

    private void applyPresetSmallPlus() {
        clearPixels();
        int[][] p = frames[selectedFrame];
        int c = (gridSize - 1) / 2;
        int arm = Math.max(2, gridSize / 6);
        int col = activeBrushValue();
        for (int i = c - arm; i <= c + arm; i++) if (i >= 0 && i < gridSize) { p[c][i] = col; p[i][c] = col; }
    }

    private void applyPresetDot() {
        clearPixels();
        int c = (gridSize - 1) / 2;
        frames[selectedFrame][c][c] = activeBrushValue();
    }

    private void applyPresetOpenPlus() {
        clearPixels();
        int[][] p = frames[selectedFrame];
        int c = (gridSize - 1) / 2;
        int arm = Math.max(4, gridSize / 3);
        int gap = Math.max(2, gridSize / 9);
        int col = activeBrushValue();
        for (int d = gap; d <= arm; d++) {
            if (c - d >= 0) { p[c][c - d] = col; p[c - d][c] = col; }
            if (c + d < gridSize) { p[c][c + d] = col; p[c + d][c] = col; }
        }
    }

    private void applyPresetCircle() {
        clearPixels();
        int[][] p = frames[selectedFrame];
        double c = (gridSize - 1) / 2.0;
        double rad = Math.max(3.0, gridSize * 0.24);
        double halfThickness = gridSize >= 60 ? 1.15 : 0.72;
        boolean dynInv = useDynamicBrush && RTConfigVisualsConfig.crosshairVanillaInvert;
        int col = activeBrushValue();
        int baseArgb = useDynamicBrush
                ? (RTConfigVisualsConfig.crosshairColor != null ? RTConfigVisualsConfig.crosshairColor.getRGB() : 0xFFFFFFFF)
                : brushColor;
        int baseAlpha = (baseArgb >>> 24) & 0xFF;
        if (baseAlpha <= 0) baseAlpha = 255;

        for (int y = 0; y < gridSize; y++) {
            for (int x = 0; x < gridSize; x++) {
                double dist = Math.sqrt((x - c) * (x - c) + (y - c) * (y - c));
                double cov = Math.max(0.0, Math.min(1.0, 1.0 - (Math.abs(dist - rad) / halfThickness)));
                if (cov <= 0.08) continue;
                if (dynInv) {
                    if (cov >= 0.45) {
                        p[y][x] = RTConfigVisualsConfig.CROSSHAIR_PIXEL_DEFAULT;
                    }
                } else {
                    int aaAlpha = Math.max(18, Math.min(255, (int) Math.round(cov * baseAlpha)));
                    p[y][x] = (aaAlpha << 24) | (baseArgb & 0x00FFFFFF);
                }
            }
        }
    }

    private void applyPresetTShape() {
        clearPixels();
        int[][] p = frames[selectedFrame];
        int c = (gridSize - 1) / 2;
        int arm = Math.max(3, gridSize / 4);
        int col = activeBrushValue();
        for (int x = c - arm; x <= c + arm; x++) if (x >= 0 && x < gridSize) p[c][x] = col;
        for (int y = c; y <= c + arm; y++) if (y < gridSize) p[y][c] = col;
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
