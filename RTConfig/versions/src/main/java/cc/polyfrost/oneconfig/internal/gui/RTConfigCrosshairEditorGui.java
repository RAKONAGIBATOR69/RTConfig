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

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * Pure OneConfig NanoVG Animated Pixel Crosshair Studio:
 * - Supports 15x15, 24x24, and 32x32 grids + 1, 8, and 16 animation frames
 * - Live 1:1 preview, symmetry modes, color palette, outline & dynamic spread toggles, scale & FPS sliders
 */
public class RTConfigCrosshairEditorGui extends GuiScreen {
    private static final int SYM_NONE = 0;
    private static final int SYM_X = 1;
    private static final int SYM_Y = 2;
    private static final int SYM_4WAY = 3;

    private static final int PANEL_W = 548;
    private static final int BOX_AREA = 224;

    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFFE11D2E, 0xFF2EC4B6, 0xFF3A86FF, 0xFFFFD166, 0xFF8338EC
    };

    private final GuiScreen parentScreen;
    private int gridSize;
    private int frameCount;
    private boolean[][][] frames;
    private int selectedFrame = 0;
    private int symmetryMode = SYM_4WAY;
    private boolean previewPlaying = true;
    private int activePaintButton = -1;
    private int activeSlider = 0; // 1 = scale, 2 = fps
    private String statusText = "";
    private long statusExpiresMs = 0L;

    private static final int MAX_UNDO = 40;
    private final Deque<UndoState> undoStack = new ArrayDeque<>();

    private static final class UndoState {
        final int gridSize;
        final int gridSizeMode;
        final int frameCount;
        final int animFramesMode;
        final int selectedFrame;
        final boolean[][][] frames;

        UndoState(int gridSize, int gridSizeMode, int frameCount, int animFramesMode, int selectedFrame, boolean[][][] frames) {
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
        this.frames = new boolean[16][gridSize][gridSize];
        for (int f = 0; f < 16; f++) {
            String src = RTConfigVisualsConfig.getCrosshairFrameGrid(f < frameCount ? f : 0);
            for (int y = 0; y < gridSize; y++) {
                for (int x = 0; x < gridSize; x++) {
                    int idx = y * gridSize + x;
                    frames[f][y][x] = idx < src.length() && src.charAt(idx) == '1';
                }
            }
        }
        if (selectedFrame >= frameCount) selectedFrame = 0;
    }

    private void saveToConfig() {
        String[] out = new String[frameCount];
        for (int f = 0; f < frameCount; f++) {
            StringBuilder sb = new StringBuilder(gridSize * gridSize);
            for (int y = 0; y < gridSize; y++) {
                for (int x = 0; x < gridSize; x++) {
                    sb.append(frames[f][y][x] ? '1' : '0');
                }
            }
            out[f] = sb.toString();
        }
        RTConfigVisualsConfig.saveCrosshairFrames(out);
        RTConfigVisualsConfig.customCrosshairEnabled = true;
        RTConfigVisualsConfig.getInstance().save();
    }

    private void resizeGridCanvas(int newMode) {
        RTConfigVisualsConfig.crosshairGridSizeMode = newMode;
        int newSize = RTConfigVisualsConfig.getActiveCrosshairSize();
        boolean[][][] resized = new boolean[16][newSize][newSize];
        int oldSize = this.gridSize;
        int offset = (newSize - oldSize) / 2;
        for (int f = 0; f < 16; f++) {
            for (int y = 0; y < oldSize; y++) {
                for (int x = 0; x < oldSize; x++) {
                    if (!frames[f][y][x]) continue;
                    int nx = x + offset;
                    int ny = y + offset;
                    if (nx >= 0 && nx < newSize && ny >= 0 && ny < newSize) {
                        resized[f][ny][nx] = true;
                    }
                }
            }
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
            boolean[][] seed = frames[Math.max(0, Math.min(selectedFrame, prevCount - 1))];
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
                if (frames[f][y][x]) return false;
            }
        }
        return true;
    }

    private void copyMatrix(boolean[][] src, boolean[][] dst) {
        for (int y = 0; y < gridSize; y++) {
            System.arraycopy(src[y], 0, dst[y], 0, gridSize);
        }
    }

    private int getCellPx() {
        if (gridSize == 32) return 7;
        if (gridSize == 24) return 9;
        return 14;
    }

    private int getPanelH() {
        return frameCount > 1 ? 404 : 374;
    }

    private void pushUndoState() {
        boolean[][][] snap = new boolean[16][gridSize][gridSize];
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
        sb.append("RTXH:").append(gridSize).append(':').append(frameCount).append(':');
        for (int f = 0; f < frameCount; f++) {
            if (f > 0) sb.append('|');
            for (int y = 0; y < gridSize; y++) {
                for (int x = 0; x < gridSize; x++) {
                    sb.append(frames[f][y][x] ? '1' : '0');
                }
            }
        }
        GuiScreen.setClipboardString(sb.toString());
        setStatus(ru ? "Код прицела скопирован!" : "Crosshair code copied!");
    }

    private void pasteShareCode() {
        boolean ru = RTConfigI18n.isRussian();
        String raw = GuiScreen.getClipboardString();
        if (raw == null) {
            setStatus(ru ? "Буфер обмена пуст" : "Clipboard is empty");
            return;
        }
        String trimmed = raw.trim();
        if (!trimmed.startsWith("RTXH:")) {
            setStatus(ru ? "Неверный формат кода (нужен RTXH:...)" : "Invalid code (expected RTXH:...)");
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
            if (parsedSize != 15 && parsedSize != 24 && parsedSize != 32) {
                setStatus(ru ? "Неподдерживаемый размер сетки" : "Unsupported grid size");
                return;
            }
            if (parsedFrames != 1 && parsedFrames != 8 && parsedFrames != 16) {
                setStatus(ru ? "Неверное число кадров" : "Unsupported frame count");
                return;
            }
            String[] frameStrs = headerAndData[3].split("\\|", -1);
            int expectedLen = parsedSize * parsedSize;
            boolean[][][] parsed = new boolean[16][parsedSize][parsedSize];
            for (int f = 0; f < parsedFrames && f < frameStrs.length; f++) {
                String fs = frameStrs[f];
                if (fs.length() != expectedLen) {
                    setStatus(ru ? "Повреждённый кадр #" + (f + 1) : "Corrupted frame #" + (f + 1));
                    return;
                }
                for (int i = 0; i < expectedLen; i++) {
                    parsed[f][i / parsedSize][i % parsedSize] = fs.charAt(i) == '1';
                }
            }
            pushUndoState();
            RTConfigVisualsConfig.crosshairGridSizeMode = parsedSize == 32 ? 2 : (parsedSize == 24 ? 1 : 0);
            RTConfigVisualsConfig.crosshairAnimFramesMode = parsedFrames == 16 ? 2 : (parsedFrames == 8 ? 1 : 0);
            this.gridSize = parsedSize;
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
            closePainter();
            return;
        }
        boolean ctrl = Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);
        if (ctrl && keyCode == Keyboard.KEY_Z) {
            undoLast();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        final boolean ru = RTConfigI18n.isRussian();
        final int accent = RTConfigTheme.accent();
        final int panelH = getPanelH();
        final int left = (this.width - PANEL_W) / 2;
        final int top = (this.height - panelH) / 2;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0xA2060508);

            RTConfigStudioWidgets.drawStudioPanel(vg, left, top, PANEL_W, panelH, 16f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 248), RTConfigTheme.controlBorder());

            String title = ru
                    ? ("Студия прицела (" + gridSize + "x" + gridSize + (frameCount > 1 ? (", " + frameCount + " кадр.") : "") + ")")
                    : ("Crosshair Studio (" + gridSize + "x" + gridSize + (frameCount > 1 ? (", " + frameCount + " Frames") : "") + ")");
            RTConfigStudioWidgets.drawStudioHeader(vg, left, top, PANEL_W, SVGs.APERTURE_FILL, title,
                    ru ? "ЛКМ: рисовать  •  ПКМ: стереть  •  Анимация до 16 кадров" : "LMB: Draw  •  RMB: Erase  •  Up to 16 animated frames");

            boolean swHov = inBox(mouseX, mouseY, left + PANEL_W - 156, top + 18, 36, 18);
            nvg.drawText(vg, RTConfigVisualsConfig.customCrosshairEnabled ? "ON" : "OFF", left + PANEL_W - 184, top + 27,
                    RTConfigVisualsConfig.customCrosshairEnabled ? RTConfigTheme.accentLight() : RTConfigTheme.text60(), 10.5f, Fonts.SEMIBOLD);
            RTConfigStudioWidgets.drawStudioSwitch(vg, left + PANEL_W - 156, top + 18, RTConfigVisualsConfig.customCrosshairEnabled, swHov);

            boolean doneHov = inBox(mouseX, mouseY, left + PANEL_W - 106, top + 15, 90, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, left + PANEL_W - 106, top + 15, 90, 24, 7f,
                    ru ? "Готово" : "Done", 11f, Fonts.SEMIBOLD, true, doneHov,
                    RTConfigStudioWidgets.smoothHover("xh_done", doneHov), true, false);

            // Left Canvas
            int cellPx = getCellPx();
            int gridPxSize = gridSize * cellPx;
            int boxX = left + 16;
            int boxY = top + 64;
            int gridX = boxX + (BOX_AREA - gridPxSize) / 2;
            int gridY = boxY + (BOX_AREA - gridPxSize) / 2;

            RTConfigStudioWidgets.drawStudioCard(vg, boxX - 4, boxY - 4, BOX_AREA + 8, BOX_AREA + 8, 10f,
                    RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());

            boolean[][] cur = frames[selectedFrame];
            int midA = (gridSize - 1) / 2;
            int midB = gridSize / 2;
            for (int y = 0; y < gridSize; y++) {
                for (int x = 0; x < gridSize; x++) {
                    float cx = gridX + x * cellPx;
                    float cy = gridY + y * cellPx;
                    boolean onAxis = (x == midA || x == midB || y == midA || y == midB);
                    boolean isCenter = (x == midA || x == midB) && (y == midA || y == midB);
                    int cellBg = ((x + y) % 2 == 0) ? 0xFF171316 : 0xFF1E191C;
                    if (onAxis) cellBg = 0xFF281B21;
                    if (isCenter) cellBg = 0xFF421C29;

                    nvg.drawRect(vg, cx, cy, cellPx - 1f, cellPx - 1f, cellBg);
                    if (cur[y][x]) {
                        nvg.drawRoundedRect(vg, cx + 0.5f, cy + 0.5f, Math.max(1f, cellPx - 1.5f), Math.max(1f, cellPx - 1.5f), 0xFFFFFFFF, 1.2f);
                    }
                }
            }

            if (inBox(mouseX, mouseY, gridX, gridY, gridPxSize - 1, gridPxSize - 1)) {
                int hx = (mouseX - gridX) / cellPx;
                int hy = (mouseY - gridY) / cellPx;
                nvg.drawHollowRoundRect(vg, gridX + hx * cellPx, gridY + hy * cellPx, cellPx - 1f, cellPx - 1f, accent, 1.5f, 1.2f);
            }

            // Palette & Quick Toggles under canvas
            int colY = boxY + BOX_AREA + 12;
            for (int i = 0; i < PALETTE.length; i++) {
                float sx = left + 14 + i * 38f;
                int activeC = RTConfigVisualsConfig.crosshairColor != null ? RTConfigVisualsConfig.crosshairColor.getRGB() : 0xFFFFFFFF;
                boolean sel = !RTConfigVisualsConfig.crosshairVanillaInvert && ((activeC & 0x00FFFFFF) == (PALETTE[i] & 0x00FFFFFF));
                nvg.drawRoundedRect(vg, sx, colY, 33f, 17f, PALETTE[i], 5f);
                nvg.drawHollowRoundRect(vg, sx, colY, 33f, 17f, sel ? 0xFFFFFFFF : RTConfigTheme.controlBorder(), 5f, sel ? 1.8f : 1.0f);
            }

            // Undo / Copy / Paste Row under Palette
            int ucpY = colY + 25;
            int ucpW = 72;
            String[] ucpLabels = {
                    (ru ? "Отмена" : "Undo") + (undoStack.isEmpty() ? "" : (" (" + undoStack.size() + ")")),
                    ru ? "Коп. код" : "Copy Code",
                    ru ? "Вставить" : "Paste Code"
            };
            for (int i = 0; i < 3; i++) {
                int ux = left + 14 + i * (ucpW + 4);
                boolean hov = inBox(mouseX, mouseY, ux, ucpY, ucpW, 20);
                boolean enabledBtn = i != 0 || !undoStack.isEmpty();
                RTConfigStudioWidgets.drawStudioButton(vg, ux, ucpY, ucpW, 20, 5.5f, ucpLabels[i], 9.4f, Fonts.SEMIBOLD,
                        enabledBtn, hov, RTConfigStudioWidgets.smoothHover("xh_ucp_" + i, hov), false, false);
            }
            if (!statusText.isEmpty() && System.currentTimeMillis() < statusExpiresMs) {
                nvg.drawText(vg, statusText, left + 14, ucpY + 28, RTConfigTheme.accentLight(), 9.4f, Fonts.MEDIUM);
            } else {
                nvg.drawText(vg, ru ? "Ctrl+Z — отмена мазка" : "Ctrl+Z to Undo stroke",
                        left + 14, ucpY + 28, RTConfigTheme.text50(), 9.2f, Fonts.REGULAR);
            }

            // Right Column
            int rx = left + 260;
            int rw = 272;

            // 1:1 Live Preview Card
            int prevY = top + 64;
            int prevH = 74;
            RTConfigStudioWidgets.drawStudioCard(vg, rx, prevY, rw, prevH, 9f, 0xFF1D283A, RTConfigTheme.controlBorder());
            nvg.drawRoundedRect(vg, rx + rw * 0.5f, prevY + 1f, rw * 0.5f - 1f, prevH - 2f, 0xFF292429, 8f);

            int previewFrameIdx = selectedFrame;
            if (frameCount > 1 && previewPlaying) {
                int fps = Math.max(1, RTConfigVisualsConfig.crosshairAnimFps);
                long stepMs = Math.max(20L, 1000L / fps);
                previewFrameIdx = (int) ((System.currentTimeMillis() / stepMs) % frameCount);
            }
            nvg.drawText(vg, (ru ? "Превью 1:1" : "1:1 Preview") + (frameCount > 1 ? (" #" + (previewFrameIdx + 1)) : ""),
                    rx + 9, prevY + 12, 0xFFEAEAEA, 10f, Fonts.SEMIBOLD);

            boolean[][] prevGrid = frames[previewFrameIdx];
            float pScale = Math.max(0.5f, Math.min(1.6f, RTConfigVisualsConfig.crosshairPixelScale));
            float pCenterX = rx + rw * 0.5f - (gridSize * pScale) * 0.5f;
            float pCenterY = prevY + prevH * 0.5f - (gridSize * pScale) * 0.5f + 4f;
            for (int y = 0; y < gridSize; y++) {
                for (int x = 0; x < gridSize; x++) {
                    if (!prevGrid[y][x]) continue;
                    float px = pCenterX + x * pScale;
                    float py = pCenterY + y * pScale;
                    int col = (x < gridSize / 2) ? 0xFF141414 : 0xFFF2F2F2;
                    if (!RTConfigVisualsConfig.crosshairVanillaInvert && RTConfigVisualsConfig.crosshairColor != null) {
                        col = RTConfigVisualsConfig.crosshairColor.getRGB();
                    }
                    nvg.drawRect(vg, px, py, Math.max(1f, pScale), Math.max(1f, pScale), col);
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
                boolean hov = inBox(mouseX, mouseY, bx, yy, bw, 19);
                RTConfigStudioWidgets.drawStudioButton(vg, bx, yy, bw, 19, 5.5f, btnLabels[i], 9.8f, Fonts.SEMIBOLD,
                        true, hov, RTConfigStudioWidgets.smoothHover("xh_b_" + i, hov),
                        i == 9 && symmetryMode != SYM_NONE, i == 8);
            }

            // Toggle Pills Row (Invert | Outline | Spread)
            int ty = by + 5 * 22 + 2;
            int w3 = (rw - 8) / 3;
            boolean hInv = inBox(mouseX, mouseY, rx, ty, w3, 19);
            RTConfigStudioWidgets.drawStudioButton(vg, rx, ty, w3, 19, 5.5f,
                    (ru ? "Инверт: " : "Invert: ") + (RTConfigVisualsConfig.crosshairVanillaInvert ? "ON" : "OFF"),
                    9.3f, Fonts.SEMIBOLD, true, hInv, RTConfigStudioWidgets.smoothHover("xh_inv", hInv),
                    RTConfigVisualsConfig.crosshairVanillaInvert, false);

            boolean hOut = inBox(mouseX, mouseY, rx + w3 + 4, ty, w3, 19);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + w3 + 4, ty, w3, 19, 5.5f,
                    (ru ? "Контур: " : "Outline: ") + (RTConfigVisualsConfig.crosshairOutline ? "ON" : "OFF"),
                    9.3f, Fonts.SEMIBOLD, true, hOut, RTConfigStudioWidgets.smoothHover("xh_out", hOut),
                    RTConfigVisualsConfig.crosshairOutline, false);

            boolean hSpr = inBox(mouseX, mouseY, rx + (w3 + 4) * 2, ty, w3, 19);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + (w3 + 4) * 2, ty, w3, 19, 5.5f,
                    (ru ? "Разброс: " : "Spread: ") + (RTConfigVisualsConfig.crosshairDynamicSpread ? "ON" : "OFF"),
                    9.3f, Fonts.SEMIBOLD, true, hSpr, RTConfigStudioWidgets.smoothHover("xh_spr", hSpr),
                    RTConfigVisualsConfig.crosshairDynamicSpread, false);

            // Scale & FPS Sliders
            int sly = ty + 28;
            int slW = frameCount > 1 ? (rw - 10) / 2 : rw;
            nvg.drawText(vg, (ru ? "Размер: " : "Scale: ") + String.format(Locale.US, "%.2fx", RTConfigVisualsConfig.crosshairPixelScale),
                    rx, sly, RTConfigTheme.text85(), 9.8f, Fonts.MEDIUM);
            boolean hSc = inBox(mouseX, mouseY, rx - 4, sly + 5, slW + 8, 16);
            RTConfigStudioWidgets.drawStudioSlider(vg, rx, sly, slW, sly + 13f,
                    (RTConfigVisualsConfig.crosshairPixelScale - 0.25f) / 1.75f, hSc, activeSlider == 1);

            if (frameCount > 1) {
                int fx = rx + slW + 10;
                nvg.drawText(vg, "FPS: " + RTConfigVisualsConfig.crosshairAnimFps, fx, sly, RTConfigTheme.text85(), 9.8f, Fonts.MEDIUM);
                boolean hFps = inBox(mouseX, mouseY, fx - 4, sly + 5, slW + 8, 16);
                RTConfigStudioWidgets.drawStudioSlider(vg, fx, sly, slW, sly + 13f,
                        (RTConfigVisualsConfig.crosshairAnimFps - 1f) / 23f, hFps, activeSlider == 2);
            }

            // Bottom Frame Timeline Strip (when frameCount > 1)
            if (frameCount > 1) {
                int tlX = left + 14;
                int tlY = top + panelH - 34;
                int slotW = frameCount <= 8 ? 26 : 19;
                int gap = 2;
                for (int f = 0; f < frameCount; f++) {
                    int bx = tlX + f * (slotW + gap);
                    boolean hov = inBox(mouseX, mouseY, bx, tlY, slotW, 20);
                    RTConfigStudioWidgets.drawStudioButton(vg, bx, tlY, slotW, 20, 4.5f, String.valueOf(f + 1),
                            9.2f, Fonts.SEMIBOLD, true, hov, RTConfigStudioWidgets.smoothHover("xh_f_" + f, hov), f == selectedFrame, false);
                }

                int copyX = rx;
                boolean hCp = inBox(mouseX, mouseY, copyX, tlY, 132, 20);
                RTConfigStudioWidgets.drawStudioButton(vg, copyX, tlY, 132, 20, 5.5f,
                        ru ? "Коп. пред. кадр" : "Copy Prev Frame", 9.8f, Fonts.SEMIBOLD, true, hCp,
                        RTConfigStudioWidgets.smoothHover("xh_cp", hCp), false, false);

                boolean hPl = inBox(mouseX, mouseY, copyX + 138, tlY, 134, 20);
                RTConfigStudioWidgets.drawStudioButton(vg, copyX + 138, tlY, 134, 20, 5.5f,
                        previewPlaying ? (ru ? "Пауза превью" : "Pause Preview") : (ru ? "Играть превью" : "Play Preview"),
                        9.8f, Fonts.SEMIBOLD, true, hPl, RTConfigStudioWidgets.smoothHover("xh_pl", hPl), previewPlaying, false);
            }
        });

        GlStateManager.color(1f, 1f, 1f, 1f);
        super.drawScreen(mouseX, mouseY, partialTicks);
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

        int panelH = getPanelH();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - panelH) / 2;

        if (mouseButton == 0) {
            if (inBox(mouseX, mouseY, left + PANEL_W - 156, top + 18, 36, 18)) {
                RTConfigVisualsConfig.getInstance().enabled = true;
                RTConfigVisualsConfig.customCrosshairEnabled = !RTConfigVisualsConfig.customCrosshairEnabled;
                RTConfigVisualsConfig.getInstance().save();
                return;
            }
            if (inBox(mouseX, mouseY, left + PANEL_W - 106, top + 15, 90, 24)) {
                closePainter();
                return;
            }

            // Palette swatches
            int colY = top + 64 + BOX_AREA + 12;
            for (int i = 0; i < PALETTE.length; i++) {
                float sx = left + 14 + i * 38f;
                if (inBox(mouseX, mouseY, sx, colY, 33f, 17f)) {
                    RTConfigVisualsConfig.crosshairVanillaInvert = false;
                    RTConfigVisualsConfig.crosshairColor = new OneColor(PALETTE[i]);
                    RTConfigVisualsConfig.getInstance().save();
                    return;
                }
            }

            // Undo / Copy / Paste row under palette
            int ucpY = colY + 25;
            int ucpW = 72;
            if (inBox(mouseX, mouseY, left + 14, ucpY, ucpW, 20)) {
                undoLast();
                return;
            }
            if (inBox(mouseX, mouseY, left + 14 + (ucpW + 4), ucpY, ucpW, 20)) {
                copyShareCode();
                return;
            }
            if (inBox(mouseX, mouseY, left + 14 + (ucpW + 4) * 2, ucpY, ucpW, 20)) {
                pasteShareCode();
                return;
            }

            int rx = left + 260;
            int rw = 272;
            int bw = (rw - 6) / 2;
            int by = top + 64 + 74 + 8;

            for (int i = 0; i < 10; i++) {
                int bx = rx + (i % 2) * (bw + 6);
                int yy = by + (i / 2) * 22;
                if (inBox(mouseX, mouseY, bx, yy, bw, 19)) {
                    switch (i) {
                        case 0: pushUndoState(); resizeGridCanvas((RTConfigVisualsConfig.crosshairGridSizeMode + 1) % 3); return;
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
            if (inBox(mouseX, mouseY, rx, ty, w3, 19)) {
                RTConfigVisualsConfig.crosshairVanillaInvert = !RTConfigVisualsConfig.crosshairVanillaInvert;
                RTConfigVisualsConfig.getInstance().save();
                return;
            }
            if (inBox(mouseX, mouseY, rx + w3 + 4, ty, w3, 19)) {
                RTConfigVisualsConfig.crosshairOutline = !RTConfigVisualsConfig.crosshairOutline;
                RTConfigVisualsConfig.getInstance().save();
                return;
            }
            if (inBox(mouseX, mouseY, rx + (w3 + 4) * 2, ty, w3, 19)) {
                RTConfigVisualsConfig.crosshairDynamicSpread = !RTConfigVisualsConfig.crosshairDynamicSpread;
                RTConfigVisualsConfig.getInstance().save();
                return;
            }

            int sly = ty + 28;
            int slW = frameCount > 1 ? (rw - 10) / 2 : rw;
            if (inBox(mouseX, mouseY, rx - 4, sly + 4, slW + 8, 18)) {
                activeSlider = 1;
                applySlider(mouseX);
                return;
            }
            if (frameCount > 1 && inBox(mouseX, mouseY, rx + slW + 6, sly + 4, slW + 8, 18)) {
                activeSlider = 2;
                applySlider(mouseX);
                return;
            }

            if (frameCount > 1) {
                int tlX = left + 14;
                int tlY = top + panelH - 34;
                int slotW = frameCount <= 8 ? 26 : 19;
                int gap = 2;
                for (int f = 0; f < frameCount; f++) {
                    int bx = tlX + f * (slotW + gap);
                    if (inBox(mouseX, mouseY, bx, tlY, slotW, 20)) {
                        selectedFrame = f;
                        return;
                    }
                }
                if (inBox(mouseX, mouseY, rx, tlY, 132, 20)) {
                    pushUndoState();
                    int prev = (selectedFrame - 1 + frameCount) % frameCount;
                    copyMatrix(frames[prev], frames[selectedFrame]);
                    saveToConfig();
                    return;
                }
                if (inBox(mouseX, mouseY, rx + 138, tlY, 134, 20)) {
                    previewPlaying = !previewPlaying;
                    return;
                }
            }
        }

        if (mouseButton == 0 || mouseButton == 1) {
            int cellPx = getCellPx();
            int gridPxSize = gridSize * cellPx;
            int gridX = left + 16 + (BOX_AREA - gridPxSize) / 2;
            int gridY = top + 64 + (BOX_AREA - gridPxSize) / 2;
            if (inBox(mouseX, mouseY, gridX, gridY, gridPxSize - 1, gridPxSize - 1)) {
                pushUndoState();
                activePaintButton = mouseButton;
                paintAt(mouseX, mouseY, mouseButton == 0);
            }
        }
    }

    private void applySlider(int mouseX) {
        int left = (this.width - PANEL_W) / 2;
        int rx = left + 260;
        int rw = 272;
        int slW = frameCount > 1 ? (rw - 10) / 2 : rw;
        if (activeSlider == 1) {
            float f = Math.max(0f, Math.min(1f, (mouseX - rx) / (float) slW));
            RTConfigVisualsConfig.crosshairPixelScale = Math.round((0.25f + f * 1.75f) * 20f) / 20f;
        } else if (activeSlider == 2) {
            int fx = rx + slW + 10;
            float f = Math.max(0f, Math.min(1f, (mouseX - fx) / (float) slW));
            RTConfigVisualsConfig.crosshairAnimFps = Math.max(1, Math.min(24, Math.round(1f + f * 23f)));
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        if (activeSlider != 0 && clickedMouseButton == 0) {
            applySlider(mouseX);
            return;
        }
        if (activePaintButton == 0 || activePaintButton == 1) {
            paintAt(mouseX, mouseY, activePaintButton == 0);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        if (activeSlider != 0) {
            activeSlider = 0;
            RTConfigVisualsConfig.getInstance().save();
        }
        if (activePaintButton != -1) {
            activePaintButton = -1;
            saveToConfig();
        }
    }

    private void paintAt(int mouseX, int mouseY, boolean value) {
        int panelH = getPanelH();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - panelH) / 2;
        int cellPx = getCellPx();
        int gridPxSize = gridSize * cellPx;
        int gridX = left + 16 + (BOX_AREA - gridPxSize) / 2;
        int gridY = top + 64 + (BOX_AREA - gridPxSize) / 2;
        if (mouseX < gridX || mouseX >= gridX + gridPxSize || mouseY < gridY || mouseY >= gridY + gridPxSize) return;
        setPixelWithSymmetry((mouseX - gridX) / cellPx, (mouseY - gridY) / cellPx, value);
    }

    private void setPixelWithSymmetry(int x, int y, boolean value) {
        boolean[][] pixels = frames[selectedFrame];
        pixels[y][x] = value;
        int mx = gridSize - 1 - x;
        int my = gridSize - 1 - y;
        if (symmetryMode == SYM_X || symmetryMode == SYM_4WAY) pixels[y][mx] = value;
        if (symmetryMode == SYM_Y || symmetryMode == SYM_4WAY) pixels[my][x] = value;
        if (symmetryMode == SYM_4WAY) pixels[my][mx] = value;
    }

    private void clearPixels() {
        boolean[][] pixels = frames[selectedFrame];
        for (int y = 0; y < gridSize; y++) for (int x = 0; x < gridSize; x++) pixels[y][x] = false;
    }

    private void applyPresetVanilla() {
        clearPixels();
        boolean[][] p = frames[selectedFrame];
        int c = (gridSize - 1) / 2;
        int arm = Math.max(3, gridSize / 4);
        for (int i = c - arm; i <= c + arm; i++) if (i >= 0 && i < gridSize) { p[c][i] = true; p[i][c] = true; }
    }

    private void applyPresetSmallPlus() {
        clearPixels();
        boolean[][] p = frames[selectedFrame];
        int c = (gridSize - 1) / 2;
        int arm = Math.max(2, gridSize / 6);
        for (int i = c - arm; i <= c + arm; i++) if (i >= 0 && i < gridSize) { p[c][i] = true; p[i][c] = true; }
    }

    private void applyPresetDot() {
        clearPixels();
        int c = (gridSize - 1) / 2;
        frames[selectedFrame][c][c] = true;
    }

    private void applyPresetOpenPlus() {
        clearPixels();
        boolean[][] p = frames[selectedFrame];
        int c = (gridSize - 1) / 2;
        int arm = Math.max(4, gridSize / 3);
        int gap = Math.max(2, gridSize / 9);
        for (int d = gap; d <= arm; d++) {
            if (c - d >= 0) { p[c][c - d] = true; p[c - d][c] = true; }
            if (c + d < gridSize) { p[c][c + d] = true; p[c + d][c] = true; }
        }
    }

    private void applyPresetCircle() {
        clearPixels();
        boolean[][] p = frames[selectedFrame];
        double c = (gridSize - 1) / 2.0;
        double rad = Math.max(3.0, gridSize * 0.22);
        for (int y = 0; y < gridSize; y++) {
            for (int x = 0; x < gridSize; x++) {
                double dist = Math.sqrt((x - c) * (x - c) + (y - c) * (y - c));
                if (Math.abs(dist - rad) <= 0.6) p[y][x] = true;
            }
        }
    }

    private void applyPresetTShape() {
        clearPixels();
        boolean[][] p = frames[selectedFrame];
        int c = (gridSize - 1) / 2;
        int arm = Math.max(3, gridSize / 4);
        for (int x = c - arm; x <= c + arm; x++) if (x >= 0 && x < gridSize) p[c][x] = true;
        for (int y = c; y <= c + arm; y++) if (y < gridSize) p[y][c] = true;
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
