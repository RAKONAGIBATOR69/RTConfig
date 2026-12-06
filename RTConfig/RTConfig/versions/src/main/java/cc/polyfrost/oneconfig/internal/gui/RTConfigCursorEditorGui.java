package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.RTConfigCursorManager;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigCursorConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.Notifications;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * Pure OneConfig NanoVG Custom Cursor Drawing Studio:
 * - 16x16 RGBA pixel art canvas with color palette, eraser, hotspot (Hx, Hy) tool & mirror helper
 * - Quick vector/pixel presets + live interactive hover preview
 * - Scale slider + async PNG upload
 */
public class RTConfigCursorEditorGui extends GuiScreen {
    private static final int GRID = RTConfigCursorManager.GRID_SIZE;
    private static final int CELL_PX = 14;
    private static final int PANEL_W = 544;
    private static final int PANEL_H = 368;

    private static final int TOOL_DRAW = 0;
    private static final int TOOL_ERASE = 1;
    private static final int TOOL_HOTSPOT = 2;

    private final GuiScreen parentScreen;
    private int activeTool = TOOL_DRAW;
    private int selectedColorArgb = 0xFFFFFFFF;
    private int activeMouseButton = -1;
    private boolean draggingScale = false;
    private String statusText = "";
    private final RTConfigStudioWidgets.StudioColorPickerState colorPicker = new RTConfigStudioWidgets.StudioColorPickerState();

    private static final int MAX_UNDO = 40;
    private final Deque<UndoState> undoStack = new ArrayDeque<>();

    private static final class UndoState {
        final int hotspotX;
        final int hotspotY;
        final int[] pixels;

        UndoState(int hotspotX, int hotspotY, int[] pixels) {
            this.hotspotX = hotspotX;
            this.hotspotY = hotspotY;
            this.pixels = pixels;
        }
    }

    public RTConfigCursorEditorGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        RTConfigCursorManager.INSTANCE.getArtData();
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        RTConfigCursorManager.INSTANCE.saveArtData();
        RTConfigCursorConfig.getInstance().save();
    }

    private void pushUndoState() {
        RTConfigCursorManager.CursorArtData art = RTConfigCursorManager.INSTANCE.getArtData();
        int[] copy = new int[art.pixels.length];
        System.arraycopy(art.pixels, 0, copy, 0, copy.length);
        undoStack.push(new UndoState(art.hotspotX, art.hotspotY, copy));
        while (undoStack.size() > MAX_UNDO) {
            undoStack.removeLast();
        }
    }

    private void undoLast() {
        boolean ru = RTConfigI18n.isRussian();
        if (undoStack.isEmpty()) {
            statusText = ru ? "Нечего отменять" : "Nothing to undo";
            return;
        }
        UndoState st = undoStack.pop();
        RTConfigCursorManager.CursorArtData art = RTConfigCursorManager.INSTANCE.getArtData();
        art.hotspotX = st.hotspotX;
        art.hotspotY = st.hotspotY;
        System.arraycopy(st.pixels, 0, art.pixels, 0, Math.min(art.pixels.length, st.pixels.length));
        RTConfigCursorManager.INSTANCE.saveArtData();
        statusText = ru ? "Действие отменено" : "Undone";
    }

    private void copyShareCode() {
        boolean ru = RTConfigI18n.isRussian();
        RTConfigCursorManager.CursorArtData art = RTConfigCursorManager.INSTANCE.getArtData();
        StringBuilder sb = new StringBuilder();
        sb.append("RTCU:").append(art.hotspotX).append(':').append(art.hotspotY).append(':');
        for (int i = 0; i < art.pixels.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(Integer.toHexString(art.pixels[i]));
        }
        GuiScreen.setClipboardString(sb.toString());
        statusText = ru ? "Код курсора скопирован!" : "Cursor code copied!";
    }

    private void pasteShareCode() {
        boolean ru = RTConfigI18n.isRussian();
        String raw = GuiScreen.getClipboardString();
        if (raw == null || !raw.trim().startsWith("RTCU:")) {
            statusText = ru ? "Нужен код RTCU:..." : "Invalid code (expected RTCU:...)";
            return;
        }
        String[] parts = raw.trim().split(":", 4);
        if (parts.length < 4) {
            statusText = ru ? "Повреждённый код" : "Corrupted code";
            return;
        }
        try {
            int hx = Math.max(0, Math.min(GRID - 1, Integer.parseInt(parts[1])));
            int hy = Math.max(0, Math.min(GRID - 1, Integer.parseInt(parts[2])));
            String[] hexes = parts[3].split(",", -1);
            if (hexes.length != GRID * GRID) {
                statusText = ru ? "Неверный размер 16x16" : "Expected 256 pixels";
                return;
            }
            int[] parsed = new int[GRID * GRID];
            for (int i = 0; i < parsed.length; i++) {
                parsed[i] = (int) Long.parseLong(hexes[i].trim(), 16);
            }
            pushUndoState();
            RTConfigCursorManager.CursorArtData art = RTConfigCursorManager.INSTANCE.getArtData();
            art.hotspotX = hx;
            art.hotspotY = hy;
            System.arraycopy(parsed, 0, art.pixels, 0, parsed.length);
            RTConfigCursorManager.INSTANCE.saveArtData();
            RTConfigCursorConfig cfg = RTConfigCursorConfig.getInstance();
            cfg.enabled = true;
            RTConfigCursorConfig.customCursorEnabled = true;
            RTConfigCursorConfig.cursorPreset = RTConfigCursorConfig.PRESET_CUSTOM_DRAWN;
            cfg.save();
            statusText = ru ? "Код курсора импортирован!" : "Cursor code pasted!";
        } catch (Throwable t) {
            statusText = ru ? "Ошибка чтения кода" : "Failed to parse code";
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            if (colorPicker.open) {
                colorPicker.close();
                return;
            }
            RTConfigCursorManager.INSTANCE.saveArtData();
            RTConfigCursorConfig.getInstance().save();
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
        final float scale = uiScale();
        final float txOrigin = RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, scale);
        final float tyOrigin = RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, scale);
        final int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, txOrigin, scale);
        final int my = RTConfigStudioWidgets.toStudioMouse(mouseY, tyOrigin, scale);
        final int left = 0;
        final int top = 0;
        final RTConfigCursorManager.CursorArtData art = RTConfigCursorManager.INSTANCE.getArtData();

        if (draggingScale) {
            int sx = left + 278;
            int sw = 248;
            float frac = Math.max(0f, Math.min(1f, (mx - sx) / (float) sw));
            RTConfigCursorConfig.cursorScale = Math.round((0.5f + frac * 2.0f) * 20f) / 20f;
        }

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0x9C060508);
            nvg.translate(vg, txOrigin, tyOrigin);
            nvg.scale(vg, scale, scale);

            RTConfigStudioWidgets.drawStudioPanel(vg, left, top, PANEL_W, PANEL_H, 16f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 248), RTConfigTheme.controlBorder());

            // Header with OneConfig SVG badge + Enable Switch + Done
            RTConfigStudioWidgets.drawStudioHeader(vg, left, top, PANEL_W, SVGs.PICKER,
                    ru ? "Студия курсора (16x16)" : "Custom Cursor Studio (16x16)",
                    ru ? "Нарисуйте свой курсор, укажите точку клика или выберите стиль" : "Draw pixel cursor, pick click hotspot, or choose a vector style");

            // Top-right Enable Switch & Done
            boolean swHov = inBox(mx, my, left + PANEL_W - 156, top + 18, 36, 18);
            nvg.drawText(vg, RTConfigCursorConfig.isActive() ? "ON" : "OFF", left + PANEL_W - 184, top + 27,
                    RTConfigCursorConfig.isActive() ? RTConfigTheme.accentLight() : RTConfigTheme.text60(), 10.5f, Fonts.SEMIBOLD);
            RTConfigStudioWidgets.drawStudioSwitch(vg, left + PANEL_W - 156, top + 18,
                    RTConfigCursorConfig.isActive(), swHov);

            boolean doneHov = inBox(mx, my, left + PANEL_W - 108, top + 15, 92, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, left + PANEL_W - 108, top + 15, 92, 24, 7f,
                    ru ? "Готово" : "Done", 11.5f, Fonts.SEMIBOLD, true, doneHov,
                    RTConfigStudioWidgets.smoothHover("cur_done", doneHov), true, false);

            // Left Canvas Card (16x16 grid)
            int gridX = left + 22;
            int gridY = top + 66;
            int gridPx = GRID * CELL_PX;
            RTConfigStudioWidgets.drawStudioCard(vg, gridX - 6, gridY - 6, gridPx + 12, gridPx + 12, 10f,
                    RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());

            for (int y = 0; y < GRID; y++) {
                for (int x = 0; x < GRID; x++) {
                    float cx = gridX + x * CELL_PX;
                    float cy = gridY + y * CELL_PX;
                    int checker = ((x + y) % 2 == 0) ? 0xFF151217 : 0xFF1C171E;
                    nvg.drawRect(vg, cx, cy, CELL_PX - 1f, CELL_PX - 1f, checker);
                    int p = art.pixels[y * GRID + x];
                    if (((p >>> 24) & 0xFF) > 0) {
                        nvg.drawRoundedRect(vg, cx + 0.5f, cy + 0.5f, CELL_PX - 2f, CELL_PX - 2f, p, 2f);
                    }
                    if (x == art.hotspotX && y == art.hotspotY) {
                        nvg.drawHollowRoundRect(vg, cx, cy, CELL_PX - 1f, CELL_PX - 1f, 0xFFFFD166, 2f, 1.5f);
                        nvg.drawCircle(vg, cx + (CELL_PX - 1f) * 0.5f, cy + (CELL_PX - 1f) * 0.5f, 2.2f, 0xFFFFD166);
                    }
                }
            }

            if (inBox(mx, my, gridX, gridY, gridPx, gridPx)) {
                int hx = (mx - gridX) / CELL_PX;
                int hy = (my - gridY) / CELL_PX;
                nvg.drawHollowRoundRect(vg, gridX + hx * CELL_PX, gridY + hy * CELL_PX,
                        CELL_PX - 1f, CELL_PX - 1f, RTConfigTheme.accent(), 2f, 1.4f);
            }

            // Tool row below canvas
            int ty = gridY + gridPx + 14;
            String[] tools = ru
                    ? new String[]{"Кисть", "Ластик", "Точка клика"}
                    : new String[]{"Draw", "Erase", "Hotspot"};
            int tw = 73;
            for (int i = 0; i < 3; i++) {
                int tx = left + 16 + i * (tw + 4);
                boolean hov = inBox(mx, my, tx, ty, tw, 22);
                RTConfigStudioWidgets.drawStudioButton(vg, tx, ty, tw, 22, 6f, tools[i], 10f, Fonts.SEMIBOLD,
                        true, hov, RTConfigStudioWidgets.smoothHover("cur_tool_" + i, hov), activeTool == i, false);
            }

            // Undo / Copy / Paste row under tools
            int uy = ty + 27;
            String[] ucp = {
                    (ru ? "Отмена" : "Undo") + (undoStack.isEmpty() ? "" : (" (" + undoStack.size() + ")")),
                    ru ? "Коп. код" : "Copy Code",
                    ru ? "Вставить" : "Paste Code"
            };
            for (int i = 0; i < 3; i++) {
                int tx = left + 16 + i * (tw + 4);
                boolean hov = inBox(mx, my, tx, uy, tw, 20);
                boolean enabledBtn = i != 0 || !undoStack.isEmpty();
                RTConfigStudioWidgets.drawStudioButton(vg, tx, uy, tw, 20, 5.5f, ucp[i], 9.2f, Fonts.SEMIBOLD,
                        enabledBtn, hov, RTConfigStudioWidgets.smoothHover("cur_ucp_" + i, hov), false, false);
            }

            nvg.drawText(vg, ru ? ("Точка: (" + art.hotspotX + ", " + art.hotspotY + ")  •  Ctrl+Z отмена")
                            : ("Hotspot: (" + art.hotspotX + ", " + art.hotspotY + ")  •  Ctrl+Z Undo"),
                    left + 16, top + PANEL_H - 14, RTConfigTheme.text60(), 9.6f, Fonts.REGULAR);

            // Right Column
            int rx = left + 278;
            int rw = 248;

            // Live Preview Card
            RTConfigStudioWidgets.drawStudioCard(vg, rx, top + 60, rw, 84, 10f,
                    RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());
            nvg.drawText(vg, ru ? "Живое превью (наведите сюда)" : "Live Preview (Hover here)",
                    rx + 10, top + 72, RTConfigTheme.text85(), 11f, Fonts.SEMIBOLD);

            float prevX = inBox(mx, my, rx + 8, top + 82, rw - 16, 54) ? mx : (rx + rw * 0.5f);
            float prevY = inBox(mx, my, rx + 8, top + 82, rw - 16, 54) ? my : (top + 104f);
            nvg.drawRoundedRect(vg, rx + 10, top + 84, rw * 0.45f, 50, 0xFF1E2634, 7f);
            nvg.drawRoundedRect(vg, rx + 12 + rw * 0.45f, top + 84, rw * 0.46f, 50, 0xFF151218, 7f);
            RTConfigCursorManager.INSTANCE.renderCursorAt(vg, prevX, prevY,
                    Math.max(0.6f, Math.min(1.6f, RTConfigCursorConfig.cursorScale)),
                    RTConfigCursorConfig.cursorPreset, 0f, 0f, 0f);

            // Style Preset Pills (Vector / Pixel / Ring / Cross / Neon / Drawn / PNG)
            nvg.drawText(vg, ru ? "Стиль курсора:" : "Cursor Style:", rx, top + 157, RTConfigTheme.text80(), 10.5f, Fonts.MEDIUM);
            String[] styleNames = ru
                    ? new String[]{"Стрелка", "Пиксель", "Кольцо", "Крестик", "Неон", "Свой 16x16", "PNG"}
                    : new String[]{"Vector", "Pixel", "Ring", "Cross", "Neon", "Drawn", "PNG"};
            int pillGap = 4;
            int pillW = (rw - pillGap * 3) / 4;
            for (int i = 0; i < styleNames.length; i++) {
                int col = i % 4;
                int row = i / 4;
                int px = rx + col * (pillW + pillGap);
                int py = top + 166 + row * 23;
                boolean hov = inBox(mx, my, px, py, pillW, 19);
                RTConfigStudioWidgets.drawStudioButton(vg, px, py, pillW, 19, 6f, styleNames[i], 9.8f, Fonts.SEMIBOLD,
                        true, hov, RTConfigStudioWidgets.smoothHover("cur_st_" + i, hov),
                        RTConfigCursorConfig.cursorPreset == i, false);
            }

            // Unified Palette Swatches (11 unified colors + '+' Custom Color)
            nvg.drawText(vg, ru ? "Палитра (пресеты + свои):" : "Palette (Presets + Custom):", rx, top + 220, RTConfigTheme.text80(), 10.5f, Fonts.MEDIUM);
            int[] palette = RTConfigStudioWidgets.getUnifiedPalette(11);
            for (int i = 0; i < palette.length; i++) {
                int col = i % 6;
                int row = i / 6;
                float sx = rx + col * 42f;
                float sy = top + 228 + row * 22f;
                boolean sel = selectedColorArgb == palette[i];
                nvg.drawRoundedRect(vg, sx, sy, 36f, 18f, palette[i], 5f);
                nvg.drawHollowRoundRect(vg, sx, sy, 36f, 18f,
                        sel ? 0xFFFFFFFF : RTConfigTheme.controlBorder(),
                        5f, sel ? 1.8f : 1.0f);
            }
            float addX = rx + 5 * 42f;
            float addY = top + 250f;
            boolean addHov = inBox(mx, my, addX, addY, 36f, 18f);
            RTConfigStudioWidgets.drawStudioButton(vg, addX, addY, 36f, 18f, 5f, "+", 11f, Fonts.SEMIBOLD,
                    true, addHov, RTConfigStudioWidgets.smoothHover("cur_addc", addHov), colorPicker.open, false);

            // Scale Slider
            int slY = top + 280;
            nvg.drawText(vg, (ru ? "Размер: " : "Scale: ") + String.format(Locale.US, "%.2fx", RTConfigCursorConfig.cursorScale),
                    rx, slY, RTConfigTheme.text85(), 10.5f, Fonts.MEDIUM);
            boolean slHov = inBox(mx, my, rx - 4, slY + 6, rw + 8, 16);
            RTConfigStudioWidgets.drawStudioSlider(vg, rx, slY, rw, slY + 14f,
                    (RTConfigCursorConfig.cursorScale - 0.5f) / 2.0f, slHov, draggingScale);

            // Bottom Action Row: Use Drawn, Upload PNG, Reset Art
            int ay = top + 306;
            boolean useHov = inBox(mx, my, rx, ay, 82, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, rx, ay, 82, 22, 6f,
                    ru ? "Применить" : "Use Drawn", 10f, Fonts.SEMIBOLD, true, useHov,
                    RTConfigStudioWidgets.smoothHover("cur_use", useHov),
                    RTConfigCursorConfig.cursorPreset == RTConfigCursorConfig.PRESET_CUSTOM_DRAWN, false);

            boolean upHov = inBox(mx, my, rx + 86, ay, 82, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + 86, ay, 82, 22, 6f,
                    ru ? "Свой PNG" : "Upload PNG", 10f, Fonts.SEMIBOLD, true, upHov,
                    RTConfigStudioWidgets.smoothHover("cur_png", upHov), false, false);

            boolean clrHov = inBox(mx, my, rx + 172, ay, 76, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + 172, ay, 76, 22, 6f,
                    ru ? "Очистить" : "Clear", 10f, Fonts.SEMIBOLD, true, clrHov,
                    RTConfigStudioWidgets.smoothHover("cur_clr", clrHov), false, true);

            if (!statusText.isEmpty()) {
                nvg.drawText(vg, statusText, rx, top + PANEL_H - 12, RTConfigTheme.accentLight(), 9.5f, Fonts.MEDIUM);
            }
            colorPicker.draw(vg, mx, my, true);
            nvg.resetTransform(vg);
        });

        GlStateManager.color(1f, 1f, 1f, 1f);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        boolean ru = RTConfigI18n.isRussian();
        int mx = localX(mouseX);
        int my = localY(mouseY);
        int left = 0;
        int top = 0;

        if (colorPicker.open) {
            Integer chosen = colorPicker.mouseClicked(mx, my, mouseButton, true);
            if (chosen != null) {
                selectedColorArgb = chosen;
                activeTool = TOOL_DRAW;
            }
            return;
        }

        if (mouseButton == 0) {
            if (inBox(mx, my, left + PANEL_W - 156, top + 18, 36, 18)) {
                RTConfigCursorConfig cfg = RTConfigCursorConfig.getInstance();
                cfg.enabled = true;
                RTConfigCursorConfig.customCursorEnabled = !RTConfigCursorConfig.customCursorEnabled;
                cfg.save();
                return;
            }
            if (inBox(mx, my, left + PANEL_W - 108, top + 15, 92, 24)) {
                RTConfigCursorManager.INSTANCE.saveArtData();
                RTConfigCursorConfig.getInstance().save();
                this.mc.displayGuiScreen(parentScreen);
                return;
            }

            // Tool selector
            int gridY = top + 66;
            int ty = gridY + GRID * CELL_PX + 14;
            int tw = 73;
            for (int i = 0; i < 3; i++) {
                int tx = left + 16 + i * (tw + 4);
                if (inBox(mx, my, tx, ty, tw, 22)) {
                    activeTool = i;
                    return;
                }
            }

            // Undo / Copy / Paste row
            int uy = ty + 27;
            if (inBox(mx, my, left + 16, uy, tw, 20)) {
                undoLast();
                return;
            }
            if (inBox(mx, my, left + 16 + (tw + 4), uy, tw, 20)) {
                copyShareCode();
                return;
            }
            if (inBox(mx, my, left + 16 + (tw + 4) * 2, uy, tw, 20)) {
                pasteShareCode();
                return;
            }

            int rx = left + 278;
            int rw = 248;
            // Style presets
            int pillGap = 4;
            int pillW = (rw - pillGap * 3) / 4;
            for (int i = 0; i < 7; i++) {
                int col = i % 4;
                int row = i / 4;
                int px = rx + col * (pillW + pillGap);
                int py = top + 166 + row * 23;
                if (inBox(mx, my, px, py, pillW, 19)) {
                    RTConfigCursorConfig cfg = RTConfigCursorConfig.getInstance();
                    cfg.enabled = true;
                    RTConfigCursorConfig.customCursorEnabled = true;
                    RTConfigCursorConfig.cursorPreset = i;
                    cfg.save();
                    return;
                }
            }

            // Palette
            int[] palette = RTConfigStudioWidgets.getUnifiedPalette(11);
            for (int i = 0; i < palette.length; i++) {
                int col = i % 6;
                int row = i / 6;
                float sx = rx + col * 42f;
                float sy = top + 228 + row * 22f;
                if (inBox(mx, my, sx, sy, 36f, 18f)) {
                    selectedColorArgb = palette[i];
                    activeTool = TOOL_DRAW;
                    return;
                }
            }
            float addX = rx + 5 * 42f;
            float addY = top + 250f;
            if (inBox(mx, my, addX, addY, 36f, 18f)) {
                colorPicker.openAt(selectedColorArgb, addX - 150f, addY, PANEL_W, PANEL_H, true);
                return;
            }

            // Scale slider
            int slY = top + 280;
            if (inBox(mx, my, rx - 4, slY + 4, rw + 8, 20)) {
                draggingScale = true;
                float frac = Math.max(0f, Math.min(1f, (mx - rx) / (float) rw));
                RTConfigCursorConfig.cursorScale = Math.round((0.5f + frac * 2.0f) * 20f) / 20f;
                return;
            }

            // Action buttons
            int ay = top + 306;
            if (inBox(mx, my, rx, ay, 82, 22)) {
                RTConfigCursorManager.INSTANCE.saveArtData();
                RTConfigCursorConfig cfg = RTConfigCursorConfig.getInstance();
                cfg.enabled = true;
                RTConfigCursorConfig.customCursorEnabled = true;
                RTConfigCursorConfig.cursorPreset = RTConfigCursorConfig.PRESET_CUSTOM_DRAWN;
                cfg.save();
                statusText = ru ? "Свой курсор 16x16 активирован!" : "Drawn cursor active!";
                return;
            }
            if (inBox(mx, my, rx + 86, ay, 82, 22)) {
                RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(
                        ru ? "Выберите курсор (PNG)" : "Select Cursor Image (PNG)",
                        new String[]{"png"},
                        path -> {
                            if (path != null && RTConfigCursorManager.INSTANCE.importCustomPng(new File(path))) {
                                RTConfigCursorConfig cfg = RTConfigCursorConfig.getInstance();
                                cfg.enabled = true;
                                RTConfigCursorConfig.customCursorEnabled = true;
                                RTConfigCursorConfig.cursorPreset = RTConfigCursorConfig.PRESET_CUSTOM_PNG;
                                cfg.save();
                                statusText = ru ? "PNG-курсор загружен!" : "PNG cursor loaded!";
                                Notifications.INSTANCE.send("RTConfig Cursor", statusText);
                            }
                        }
                );
                return;
            }
            if (inBox(mx, my, rx + 172, ay, 76, 22)) {
                pushUndoState();
                RTConfigCursorManager.CursorArtData d = RTConfigCursorManager.INSTANCE.getArtData();
                for (int i = 0; i < d.pixels.length; i++) d.pixels[i] = 0;
                RTConfigCursorManager.INSTANCE.saveArtData();
                statusText = ru ? "Холст очищен." : "Canvas cleared.";
                return;
            }
        }

        if (mouseButton == 0 || mouseButton == 1) {
            int gridX = left + 22;
            int gridY = top + 66;
            int gridPx = GRID * CELL_PX;
            if (inBox(mx, my, gridX, gridY, gridPx - 1, gridPx - 1)) {
                pushUndoState();
                activeMouseButton = mouseButton;
                applyCanvasInput(mx, my, mouseButton);
            }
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
        if (activeMouseButton == 0 || activeMouseButton == 1) {
            applyCanvasInput(mx, my, activeMouseButton);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        colorPicker.mouseReleased();
        if (draggingScale) {
            draggingScale = false;
            RTConfigCursorConfig.getInstance().save();
        }
        if (activeMouseButton != -1) {
            activeMouseButton = -1;
            RTConfigCursorManager.INSTANCE.saveArtData();
        }
    }

    private void applyCanvasInput(int mx, int my, int mouseButton) {
        int left = 0;
        int top = 0;
        int gridX = left + 22;
        int gridY = top + 66;
        int gridPx = GRID * CELL_PX;
        if (!inBox(mx, my, gridX, gridY, gridPx, gridPx)) return;

        int gx = (mx - gridX) / CELL_PX;
        int gy = (my - gridY) / CELL_PX;
        if (gx < 0 || gx >= GRID || gy < 0 || gy >= GRID) return;

        RTConfigCursorManager.CursorArtData d = RTConfigCursorManager.INSTANCE.getArtData();
        if (mouseButton == 1 || activeTool == TOOL_ERASE) {
            d.pixels[gy * GRID + gx] = 0;
        } else if (activeTool == TOOL_HOTSPOT) {
            d.hotspotX = gx;
            d.hotspotY = gy;
            return;
        } else {
            d.pixels[gy * GRID + gx] = selectedColorArgb;
        }
        RTConfigCursorConfig cfg = RTConfigCursorConfig.getInstance();
        cfg.enabled = true;
        RTConfigCursorConfig.customCursorEnabled = true;
        RTConfigCursorConfig.cursorPreset = RTConfigCursorConfig.PRESET_CUSTOM_DRAWN;
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
