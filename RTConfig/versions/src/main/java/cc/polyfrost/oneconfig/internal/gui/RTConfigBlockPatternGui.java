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
 * Pure OneConfig NanoVG 16x16 Block Overlay Surface Pattern Studio:
 * - Pixel painter + 4x symmetry + preset emblems
 * - Pattern color swatches + Max Opacity & Blink Speed sliders + live blinking stone block face preview
 */
public class RTConfigBlockPatternGui extends GuiScreen {
    private static final int GRID = RTConfigVisualsConfig.BLOCK_PATTERN_GRID_SIZE;
    private static final int CELL_PX = 14;
    private static final int PANEL_W = 508;
    private static final int PANEL_H = 366;

    private final GuiScreen parentScreen;
    private final boolean[][] pixels = new boolean[GRID][GRID];
    private boolean symmetry = true;
    private int activePaintButton = -1;
    private int activeSlider = 0; // 1 = opacity, 2 = speed
    private String statusText = "";
    private long statusExpiresMs = 0L;
    private final RTConfigStudioWidgets.StudioColorPickerState colorPicker = new RTConfigStudioWidgets.StudioColorPickerState();

    private static final int MAX_UNDO = 40;
    private final Deque<boolean[][]> undoStack = new ArrayDeque<>();

    public RTConfigBlockPatternGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        loadFromConfig();
    }

    private void loadFromConfig() {
        String grid = RTConfigVisualsConfig.getSanitizedBlockPatternGrid();
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                pixels[y][x] = grid.charAt(y * GRID + x) == '1';
            }
        }
    }

    private void saveToConfig() {
        StringBuilder sb = new StringBuilder(GRID * GRID);
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                sb.append(pixels[y][x] ? '1' : '0');
            }
        }
        RTConfigVisualsConfig.blockOverlayPatternGrid = sb.toString();
        RTConfigVisualsConfig.blockOverlayPatternEnabled = true;
        RTConfigVisualsConfig.blockOverlayEnabled = true;
        RTConfigVisualsConfig.getInstance().save();
    }

    private void pushUndoState() {
        boolean[][] snap = new boolean[GRID][GRID];
        for (int y = 0; y < GRID; y++) {
            System.arraycopy(pixels[y], 0, snap[y], 0, GRID);
        }
        undoStack.push(snap);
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
        boolean[][] snap = undoStack.pop();
        for (int y = 0; y < GRID; y++) {
            System.arraycopy(snap[y], 0, pixels[y], 0, GRID);
        }
        saveToConfig();
        setStatus(ru ? "Действие отменено" : "Undone");
    }

    private void copyShareCode() {
        boolean ru = RTConfigI18n.isRussian();
        StringBuilder sb = new StringBuilder(5 + GRID * GRID);
        sb.append("RTBP:");
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                sb.append(pixels[y][x] ? '1' : '0');
            }
        }
        GuiScreen.setClipboardString(sb.toString());
        setStatus(ru ? "Код узора скопирован!" : "Pattern code copied!");
    }

    private void pasteShareCode() {
        boolean ru = RTConfigI18n.isRussian();
        String raw = GuiScreen.getClipboardString();
        if (raw == null || !raw.trim().startsWith("RTBP:")) {
            setStatus(ru ? "Нужен код RTBP:..." : "Invalid code (expected RTBP:...)");
            return;
        }
        String bits = raw.trim().substring(5).trim();
        if (bits.length() != GRID * GRID) {
            setStatus(ru ? "Неверный размер кода 16x16" : "Expected 256 pattern bits");
            return;
        }
        pushUndoState();
        for (int i = 0; i < bits.length(); i++) {
            pixels[i / GRID][i % GRID] = bits.charAt(i) == '1';
        }
        saveToConfig();
        setStatus(ru ? "Узор импортирован!" : "Pattern pasted!");
    }

    private void setStatus(String msg) {
        this.statusText = msg == null ? "" : msg;
        this.statusExpiresMs = System.currentTimeMillis() + 2800L;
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
            saveToConfig();
            this.mc.displayGuiScreen(parentScreen);
            return;
        }
        boolean ctrl = Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);
        if (ctrl && keyCode == Keyboard.KEY_Z) {
            undoLast();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private float uiScale() {
        return RTConfigStudioWidgets.computeStudioScale(this.width, this.height, PANEL_W, PANEL_H, 24f);
    }

    private int localX(int rawX) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawX, RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, s), s);
    }

    private int localY(int rawY) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawY, RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, s), s);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        final boolean ru = RTConfigI18n.isRussian();
        final int accent = RTConfigTheme.accent();
        final float scale = uiScale();
        final float tx = RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, scale);
        final float ty = RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, scale);
        final int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, tx, scale);
        final int my = RTConfigStudioWidgets.toStudioMouse(mouseY, ty, scale);
        final int left = 0;
        final int top = 0;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0xA2060508);
            nvg.translate(vg, tx, ty);
            nvg.scale(vg, scale, scale);

            RTConfigStudioWidgets.drawStudioPanel(vg, left, top, PANEL_W, PANEL_H, 16f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 248), RTConfigTheme.controlBorder());

            RTConfigStudioWidgets.drawStudioHeader(vg, left, top, PANEL_W, SVGs.BOX,
                    ru ? "Узор грани блока (16x16)" : "Block Face Pattern (16x16)",
                    ru ? "Слабо мерцающий рисунок поверх выбранного блока" : "Subtle blinking emblem projected onto targeted block face");

            boolean doneHov = inBox(mx, my, left + PANEL_W - 104, top + 15, 88, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, left + PANEL_W - 104, top + 15, 88, 24, 7f,
                    ru ? "Готово" : "Done", 11f, Fonts.SEMIBOLD, true, doneHov,
                    RTConfigStudioWidgets.smoothHover("bp_done", doneHov), true, false);

            int gridX = left + 20;
            int gridY = top + 66;
            int gridPx = GRID * CELL_PX;
            RTConfigStudioWidgets.drawStudioCard(vg, gridX - 6, gridY - 6, gridPx + 12, gridPx + 12, 10f,
                    RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());

            int drawCol = RTConfigVisualsConfig.blockOverlayPatternColor != null
                    ? RTConfigVisualsConfig.blockOverlayPatternColor.getRGB() : accent;
            for (int y = 0; y < GRID; y++) {
                for (int x = 0; x < GRID; x++) {
                    float cx = gridX + x * CELL_PX;
                    float cy = gridY + y * CELL_PX;
                    int bg = ((x + y) % 2 == 0) ? 0xFF171316 : 0xFF1E191C;
                    nvg.drawRect(vg, cx, cy, CELL_PX - 1f, CELL_PX - 1f, bg);
                    if (pixels[y][x]) {
                        nvg.drawRoundedRect(vg, cx + 0.5f, cy + 0.5f, CELL_PX - 2f, CELL_PX - 2f, drawCol, 2f);
                    }
                }
            }

            if (inBox(mx, my, gridX, gridY, gridPx - 1, gridPx - 1)) {
                int hx = (mx - gridX) / CELL_PX;
                int hy = (my - gridY) / CELL_PX;
                nvg.drawHollowRoundRect(vg, gridX + hx * CELL_PX, gridY + hy * CELL_PX,
                        CELL_PX - 1f, CELL_PX - 1f, 0xFFFFFFFF, 2f, 1.2f);
            }

            // Unified color swatches + '+' Custom Color picker below grid
            int swY = gridY + gridPx + 14;
            int[] palette = RTConfigStudioWidgets.getUnifiedPalette(6);
            for (int i = 0; i < palette.length; i++) {
                float sx = left + 16 + i * 33f;
                boolean sel = ((drawCol & 0x00FFFFFF) == (palette[i] & 0x00FFFFFF));
                nvg.drawRoundedRect(vg, sx, swY, 30f, 18f, palette[i] | 0xFF000000, 5f);
                nvg.drawHollowRoundRect(vg, sx, swY, 30f, 18f, sel ? 0xFFFFFFFF : RTConfigTheme.controlBorder(), 5f, sel ? 1.8f : 1.0f);
            }
            float addX = left + 16 + 6 * 33f;
            boolean addHov = inBox(mx, my, addX, swY, 26f, 18f);
            RTConfigStudioWidgets.drawStudioButton(vg, addX, swY, 26f, 18f, 5f, "+", 10.5f, Fonts.SEMIBOLD,
                    true, addHov, RTConfigStudioWidgets.smoothHover("bp_addc", addHov), colorPicker.open, false);

            // Undo / Copy / Paste Row
            int ucpY = swY + 25;
            int ucpW = 72;
            String[] ucp = {
                    (ru ? "Отмена" : "Undo") + (undoStack.isEmpty() ? "" : (" (" + undoStack.size() + ")")),
                    ru ? "Коп. код" : "Copy Code",
                    ru ? "Вставить" : "Paste Code"
            };
            for (int i = 0; i < 3; i++) {
                int ux = left + 16 + i * (ucpW + 4);
                boolean hov = inBox(mx, my, ux, ucpY, ucpW, 20);
                boolean enabledBtn = i != 0 || !undoStack.isEmpty();
                RTConfigStudioWidgets.drawStudioButton(vg, ux, ucpY, ucpW, 20, 5.5f, ucp[i], 9.3f, Fonts.SEMIBOLD,
                        enabledBtn, hov, RTConfigStudioWidgets.smoothHover("bp_ucp_" + i, hov), false, false);
            }
            if (!statusText.isEmpty() && System.currentTimeMillis() < statusExpiresMs) {
                nvg.drawText(vg, statusText, left + 16, top + PANEL_H - 12, RTConfigTheme.accentLight(), 9.4f, Fonts.MEDIUM);
            } else {
                nvg.drawText(vg, ru ? "Ctrl+Z — отмена  •  ПКМ: стереть" : "Ctrl+Z Undo  •  RMB: Erase",
                        left + 16, top + PANEL_H - 12, RTConfigTheme.text50(), 9.2f, Fonts.REGULAR);
            }

            // Right Column
            int rx = left + 264;
            int rw = 226;

            // Live Blinking Stone Block Face Card
            int prevY = top + 64;
            int prevH = 104;
            RTConfigStudioWidgets.drawStudioCard(vg, rx, prevY, rw, prevH, 10f, 0xFF17151A, RTConfigTheme.controlBorder());
            nvg.drawText(vg, ru ? "Превью на блоке" : "Live Block Preview", rx + 10, prevY + 13, RTConfigTheme.text85(), 10.5f, Fonts.SEMIBOLD);

            int faceSize = 64;
            int fx = rx + (rw - faceSize) / 2;
            int fy = prevY + 28;
            for (int sy = 0; sy < 16; sy++) {
                for (int sx = 0; sx < 16; sx++) {
                    int tone = ((sx * 7 + sy * 13) % 3 == 0) ? 0xFF6B6B6B : (((sx + sy) % 2 == 0) ? 0xFF7D7D7D : 0xFF747474);
                    nvg.drawRect(vg, fx + sx * 4, fy + sy * 4, 4, 4, tone);
                }
            }
            double wave = 0.5 + 0.5 * Math.sin((System.currentTimeMillis() / 1000.0) * RTConfigVisualsConfig.blockOverlayPatternBlinkSpeed * Math.PI * 2.0);
            float maxA = Math.max(0.04f, Math.min(0.50f, RTConfigVisualsConfig.blockOverlayPatternAlpha));
            int alphaByte = Math.max(12, Math.min(255, Math.round((0.18f + 0.82f * (float) wave) * maxA * 255f)));
            int pCol = RTConfigTheme.withAlpha(drawCol, alphaByte);
            for (int y = 0; y < GRID; y++) {
                for (int x = 0; x < GRID; x++) {
                    if (pixels[y][x]) {
                        nvg.drawRect(vg, fx + x * 4, fy + y * 4, 4, 4, pCol);
                    }
                }
            }

            // Presets & Symmetry
            int bw = (rw - 6) / 2;
            int py = prevY + prevH + 10;
            String[] labels = {
                    ru ? "Ромб/Углы" : "Emblem",
                    ru ? "Крест X" : "X Cross",
                    ru ? "Рамка" : "Frame",
                    ru ? "Сердце" : "Heart",
                    ru ? "Очистить" : "Clear",
                    (ru ? "Симм: " : "Sym: ") + (symmetry ? "4x" : (ru ? "Нет" : "Off"))
            };
            for (int i = 0; i < 6; i++) {
                int bx = rx + (i % 2) * (bw + 6);
                int by = py + (i / 2) * 24;
                boolean hov = inBox(mx, my, bx, by, bw, 20);
                RTConfigStudioWidgets.drawStudioButton(vg, bx, by, bw, 20, 6f, labels[i], 10f, Fonts.SEMIBOLD,
                        true, hov, RTConfigStudioWidgets.smoothHover("bp_p_" + i, hov),
                        i == 5 && symmetry, i == 4);
            }

            // Opacity & Blink Speed Sliders
            int sy1 = py + 80;
            nvg.drawText(vg, (ru ? "Яркость: " : "Opacity: ") + Math.round(RTConfigVisualsConfig.blockOverlayPatternAlpha * 100f) + "%",
                    rx, sy1, RTConfigTheme.text85(), 10f, Fonts.MEDIUM);
            boolean hOp = inBox(mx, my, rx - 4, sy1 + 6, rw + 8, 16);
            RTConfigStudioWidgets.drawStudioSlider(vg, rx, sy1, rw, sy1 + 14f,
                    (RTConfigVisualsConfig.blockOverlayPatternAlpha - 0.04f) / 0.46f, hOp, activeSlider == 1);

            int sy2 = sy1 + 32;
            nvg.drawText(vg, (ru ? "Скорость: " : "Blink Speed: ") + String.format(Locale.US, "%.1fx", RTConfigVisualsConfig.blockOverlayPatternBlinkSpeed),
                    rx, sy2, RTConfigTheme.text85(), 10f, Fonts.MEDIUM);
            boolean hSp = inBox(mx, my, rx - 4, sy2 + 6, rw + 8, 16);
            RTConfigStudioWidgets.drawStudioSlider(vg, rx, sy2, rw, sy2 + 14f,
                    (RTConfigVisualsConfig.blockOverlayPatternBlinkSpeed - 0.2f) / 3.8f, hSp, activeSlider == 2);
            colorPicker.draw(vg, mx, my, false);
            nvg.resetTransform(vg);
        });

        GlStateManager.color(1f, 1f, 1f, 1f);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);

        int mx = localX(mouseX);
        int my = localY(mouseY);
        int left = 0;
        int top = 0;

        if (colorPicker.open) {
            Integer chosen = colorPicker.mouseClicked(mx, my, mouseButton, false);
            if (chosen != null) {
                RTConfigVisualsConfig.blockOverlayPatternColor = new OneColor(chosen | 0xFF000000);
                RTConfigVisualsConfig.getInstance().save();
            }
            return;
        }

        if (mouseButton == 0) {
            if (inBox(mx, my, left + PANEL_W - 104, top + 15, 88, 24)) {
                saveToConfig();
                this.mc.displayGuiScreen(parentScreen);
                return;
            }

            int swY = top + 66 + GRID * CELL_PX + 14;
            int[] palette = RTConfigStudioWidgets.getUnifiedPalette(6);
            for (int i = 0; i < palette.length; i++) {
                float sx = left + 16 + i * 33f;
                if (inBox(mx, my, sx, swY, 30f, 18f)) {
                    RTConfigVisualsConfig.blockOverlayPatternColor = new OneColor(palette[i] | 0xFF000000);
                    RTConfigVisualsConfig.getInstance().save();
                    return;
                }
            }
            float addX = left + 16 + 6 * 33f;
            if (inBox(mx, my, addX, swY, 26f, 18f)) {
                int curCol = RTConfigVisualsConfig.blockOverlayPatternColor != null ? RTConfigVisualsConfig.blockOverlayPatternColor.getRGB() : 0xFFFFFFFF;
                colorPicker.openAt(curCol, addX, swY, PANEL_W, PANEL_H, false);
                return;
            }

            int ucpY = swY + 25;
            int ucpW = 72;
            if (inBox(mx, my, left + 16, ucpY, ucpW, 20)) {
                undoLast();
                return;
            }
            if (inBox(mx, my, left + 16 + (ucpW + 4), ucpY, ucpW, 20)) {
                copyShareCode();
                return;
            }
            if (inBox(mx, my, left + 16 + (ucpW + 4) * 2, ucpY, ucpW, 20)) {
                pasteShareCode();
                return;
            }

            int rx = left + 264;
            int rw = 226;
            int bw = (rw - 6) / 2;
            int py = top + 64 + 104 + 10;
            for (int i = 0; i < 6; i++) {
                int bx = rx + (i % 2) * (bw + 6);
                int by = py + (i / 2) * 24;
                if (inBox(mx, my, bx, by, bw, 20)) {
                    switch (i) {
                        case 0: pushUndoState(); loadPresetString(RTConfigVisualsConfig.buildDefaultBlockPatternGrid()); break;
                        case 1: pushUndoState(); applyXCross(); break;
                        case 2: pushUndoState(); applyFrame(); break;
                        case 3: pushUndoState(); applyHeart(); break;
                        case 4: pushUndoState(); clearAll(); break;
                        case 5: symmetry = !symmetry; return;
                    }
                    saveToConfig();
                    return;
                }
            }

            int sy1 = py + 80;
            if (inBox(mx, my, rx - 4, sy1 + 5, rw + 8, 18)) {
                activeSlider = 1;
                applySlider(mx);
                return;
            }
            int sy2 = sy1 + 32;
            if (inBox(mx, my, rx - 4, sy2 + 5, rw + 8, 18)) {
                activeSlider = 2;
                applySlider(mx);
                return;
            }
        }

        if (mouseButton == 0 || mouseButton == 1) {
            int gridX = left + 20;
            int gridY = top + 66;
            int gridPx = GRID * CELL_PX;
            if (inBox(mx, my, gridX, gridY, gridPx - 1, gridPx - 1)) {
                pushUndoState();
                activePaintButton = mouseButton;
                paintAt(mx, my, mouseButton == 0);
            }
        }
    }

    private void applySlider(int localMouseX) {
        int left = 0;
        int rx = left + 264;
        int rw = 226;
        float f = Math.max(0f, Math.min(1f, (localMouseX - rx) / (float) rw));
        if (activeSlider == 1) {
            RTConfigVisualsConfig.blockOverlayPatternAlpha = Math.round((0.04f + f * 0.46f) * 100f) / 100f;
        } else if (activeSlider == 2) {
            RTConfigVisualsConfig.blockOverlayPatternBlinkSpeed = Math.round((0.2f + f * 3.8f) * 10f) / 10f;
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        int mx = localX(mouseX);
        int my = localY(mouseY);
        if (colorPicker.mouseClickMove(mx, my, false)) {
            return;
        }
        if (activeSlider != 0 && clickedMouseButton == 0) {
            applySlider(mx);
            return;
        }
        if (activePaintButton == 0 || activePaintButton == 1) {
            paintAt(mx, my, activePaintButton == 0);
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

    private void paintAt(int lmx, int lmy, boolean value) {
        int left = 0;
        int top = 0;
        int gridX = left + 20;
        int gridY = top + 66;
        int gridPx = GRID * CELL_PX;
        if (lmx < gridX || lmx >= gridX + gridPx || lmy < gridY || lmy >= gridY + gridPx) return;
        int gx = (lmx - gridX) / CELL_PX;
        int gy = (lmy - gridY) / CELL_PX;
        pixels[gy][gx] = value;
        if (symmetry) {
            int mx = GRID - 1 - gx;
            int my = GRID - 1 - gy;
            pixels[gy][mx] = value;
            pixels[my][gx] = value;
            pixels[my][mx] = value;
        }
    }

    private void clearAll() {
        for (int y = 0; y < GRID; y++) for (int x = 0; x < GRID; x++) pixels[y][x] = false;
    }

    private void loadPresetString(String s) {
        for (int y = 0; y < GRID; y++) for (int x = 0; x < GRID; x++) pixels[y][x] = s.charAt(y * GRID + x) == '1';
    }

    private void applyXCross() {
        clearAll();
        for (int i = 2; i <= 13; i++) { pixels[i][i] = true; pixels[i][15 - i] = true; }
    }

    private void applyFrame() {
        clearAll();
        for (int i = 1; i <= 14; i++) { pixels[1][i] = true; pixels[14][i] = true; pixels[i][1] = true; pixels[i][14] = true; }
        pixels[7][7] = true; pixels[7][8] = true; pixels[8][7] = true; pixels[8][8] = true;
    }

    private void applyHeart() {
        String[] rows = {
                "0000000000000000", "0000000000000000", "0011100000111000", "0111110001111100",
                "0111111011111100", "0111111111111100", "0111111111111100", "0011111111111000",
                "0001111111110000", "0000111111100000", "0000011111000000", "0000001110000000",
                "0000000100000000", "0000000000000000", "0000000000000000", "0000000000000000"
        };
        for (int y = 0; y < GRID; y++) for (int x = 0; x < GRID; x++) pixels[y][x] = rows[y].charAt(x) == '1';
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
