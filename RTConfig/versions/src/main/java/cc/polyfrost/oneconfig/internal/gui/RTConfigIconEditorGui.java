package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.Notifications;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Locale;

/**
 * Pure OneConfig NanoVG Mod Card Icon Studio:
 * - Upload a custom PNG/JPG/GIF image for any mod card via pickFileAsync
 * - Or draw a crisp 16x16 RGBA pixel icon with color palette and live 32x32 badge preview
 */
public class RTConfigIconEditorGui extends GuiScreen {
    private static final int GRID = 16;
    private static final int CELL_PX = 13;
    private static final int PANEL_W = 488;
    private static final int PANEL_H = 318;

    private final GuiScreen parentScreen;
    private final String modName;
    private final int[][] pixels = new int[GRID][GRID];
    private int selectedColorArgb = 0xFFE11D2E;
    private int activePaintButton = -1;
    private String statusText = "";
    private final RTConfigStudioWidgets.StudioColorPickerState colorPicker = new RTConfigStudioWidgets.StudioColorPickerState();

    public RTConfigIconEditorGui(GuiScreen parentScreen, String modName) {
        this.parentScreen = parentScreen;
        this.modName = modName == null ? "Mod" : modName;
        loadExistingPngIfPresent();
    }

    private void loadExistingPngIfPresent() {
        File pngFile = RTConfigAssetBridgeImpl.getCustomModIconFile(modName);
        if (pngFile.isFile()) {
            try {
                BufferedImage img = ImageIO.read(pngFile);
                if (img != null && img.getWidth() == GRID && img.getHeight() == GRID) {
                    for (int y = 0; y < GRID; y++) {
                        for (int x = 0; x < GRID; x++) {
                            pixels[y][x] = img.getRGB(x, y);
                        }
                    }
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        int accent = RTConfigTheme.accent();
        for (int y = 3; y <= 12; y++) {
            for (int x = 3; x <= 12; x++) {
                if (x == 3 || x == 12 || y == 3 || y == 12) pixels[y][x] = accent;
            }
        }
        pixels[7][7] = 0xFFFFFFFF;
        pixels[7][8] = 0xFFFFFFFF;
        pixels[8][7] = 0xFFFFFFFF;
        pixels[8][8] = 0xFFFFFFFF;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
    }

    private void invalidateCachedPaths() {
        AssetHelper.INSTANCE.invalidateDynamicImage("mod_icon_" + modName);
    }

    private void applyUploadedImage(File src) {
        boolean ru = RTConfigI18n.isRussian();
        if (!src.isFile()) return;
        try {
            invalidateCachedPaths();
            RTConfigAssetBridgeImpl.INSTANCE.clearCustomModIcon(modName);
            File pngOut = RTConfigAssetBridgeImpl.getCustomModIconFile(modName);
            String lower = src.getName().toLowerCase(Locale.ENGLISH);
            if (lower.endsWith(".gif")) {
                File gifOut = new File(pngOut.getParentFile(), pngOut.getName().replace(".png", ".gif"));
                try (FileInputStream in = new FileInputStream(src);
                     FileOutputStream out = new FileOutputStream(gifOut)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                }
                invalidateCachedPaths();
            } else {
                BufferedImage img = ImageIO.read(src);
                if (img == null) {
                    statusText = ru ? "Не удалось прочитать изображение." : "Failed to read image.";
                    return;
                }
                ImageIO.write(img, "PNG", pngOut);
                invalidateCachedPaths();
            }
            statusText = ru ? "Иконка обновлена!" : "Custom icon saved!";
            Notifications.INSTANCE.send("RTConfig", modName + ": " + statusText);
        } catch (Throwable t) {
            statusText = "Error: " + t.getMessage();
        }
    }

    private void saveDrawnPng() {
        boolean ru = RTConfigI18n.isRussian();
        try {
            invalidateCachedPaths();
            RTConfigAssetBridgeImpl.INSTANCE.clearCustomModIcon(modName);
            File pngOut = RTConfigAssetBridgeImpl.getCustomModIconFile(modName);
            BufferedImage img = new BufferedImage(GRID, GRID, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < GRID; y++) {
                for (int x = 0; x < GRID; x++) {
                    img.setRGB(x, y, pixels[y][x]);
                }
            }
            ImageIO.write(img, "PNG", pngOut);
            invalidateCachedPaths();
            statusText = ru ? "16x16 иконка сохранена!" : "16x16 icon saved!";
            Notifications.INSTANCE.send("RTConfig", modName + ": " + statusText);
        } catch (Throwable t) {
            statusText = "Error: " + t.getMessage();
        }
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
            this.mc.displayGuiScreen(parentScreen);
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

            RTConfigStudioWidgets.drawStudioHeader(vg, left, top, PANEL_W, SVGs.PAINT_BRUSH_BROAD_FILL,
                    (ru ? "Иконка: " : "Mod Icon: ") + modName,
                    ru ? "Нарисуйте 16x16 или загрузите свой PNG / JPG / GIF" : "Draw a 16x16 emblem or upload PNG / JPG / GIF");

            boolean doneHov = inBox(mx, my, left + PANEL_W - 102, top + 15, 86, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, left + PANEL_W - 102, top + 15, 86, 24, 7f,
                    ru ? "Готово" : "Done", 11f, Fonts.SEMIBOLD, true, doneHov,
                    RTConfigStudioWidgets.smoothHover("ic_done", doneHov), true, false);

            int gridX = left + 20;
            int gridY = top + 66;
            int gridPx = GRID * CELL_PX;
            RTConfigStudioWidgets.drawStudioCard(vg, gridX - 6, gridY - 6, gridPx + 12, gridPx + 12, 10f,
                    RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());

            for (int y = 0; y < GRID; y++) {
                for (int x = 0; x < GRID; x++) {
                    float cx = gridX + x * CELL_PX;
                    float cy = gridY + y * CELL_PX;
                    int bg = ((x + y) % 2 == 0) ? 0xFF171316 : 0xFF1E191C;
                    nvg.drawRect(vg, cx, cy, CELL_PX - 1f, CELL_PX - 1f, bg);
                    int col = pixels[y][x];
                    if (((col >>> 24) & 0xFF) > 0) {
                        nvg.drawRoundedRect(vg, cx + 0.5f, cy + 0.5f, CELL_PX - 2f, CELL_PX - 2f, col, 2f);
                    }
                }
            }

            if (inBox(mx, my, gridX, gridY, gridPx - 1, gridPx - 1)) {
                int hx = (mx - gridX) / CELL_PX;
                int hy = (my - gridY) / CELL_PX;
                nvg.drawHollowRoundRect(vg, gridX + hx * CELL_PX, gridY + hy * CELL_PX,
                        CELL_PX - 1f, CELL_PX - 1f, RTConfigTheme.accent(), 2f, 1.3f);
            }

            nvg.drawText(vg, ru ? "ЛКМ: цвет  •  ПКМ: ластик" : "LMB: Paint  •  RMB: Erase",
                    gridX - 2, gridY + gridPx + 16, RTConfigTheme.text60(), 10f, Fonts.REGULAR);

            // Right Column
            int rx = left + 252;
            int rw = 216;

            // Color Palette + '+' Custom Picker + Mini 32x32 Preview
            RTConfigStudioWidgets.drawStudioCard(vg, rx, top + 62, rw, 84, 10f, RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());
            nvg.drawText(vg, ru ? "Палитра (пресеты + свои)" : "Palette (Presets + Custom)", rx + 10, top + 74, RTConfigTheme.text85(), 10.5f, Fonts.SEMIBOLD);

            int[] palette = RTConfigStudioWidgets.getUnifiedPalette(11);
            for (int i = 0; i < palette.length; i++) {
                float sx = rx + 10 + (i % 6) * 26f;
                float sy = top + 86 + (i / 6) * 24f;
                boolean sel = selectedColorArgb == palette[i];
                nvg.drawRoundedRect(vg, sx, sy, 22f, 19f, palette[i], 4.5f);
                nvg.drawHollowRoundRect(vg, sx, sy, 22f, 19f,
                        sel ? 0xFFFFFFFF : RTConfigTheme.controlBorder(), 4.5f, sel ? 1.8f : 1.0f);
            }
            float addX = rx + 10 + 5 * 26f;
            float addY = top + 86 + 24f;
            boolean addHov = inBox(mx, my, addX, addY, 22f, 19f);
            RTConfigStudioWidgets.drawStudioButton(vg, addX, addY, 22f, 19f, 4.5f, "+", 10.5f, Fonts.SEMIBOLD,
                    true, addHov, RTConfigStudioWidgets.smoothHover("ic_addc", addHov), colorPicker.open, false);

            // Live 32x32 preview on right side of palette card
            float pvX = rx + rw - 44f;
            float pvY = top + 90f;
            nvg.drawRoundedRect(vg, pvX - 3f, pvY - 3f, 38f, 38f, RTConfigTheme.bgMain(), 7f);
            nvg.drawHollowRoundRect(vg, pvX - 3f, pvY - 3f, 38f, 38f, RTConfigTheme.controlBorder(), 7f, 1f);
            for (int y = 0; y < GRID; y++) {
                for (int x = 0; x < GRID; x++) {
                    int col = pixels[y][x];
                    if (((col >>> 24) & 0xFF) > 0) {
                        nvg.drawRect(vg, pvX + x * 2f, pvY + y * 2f, 2f, 2f, col);
                    }
                }
            }

            // Action Buttons
            boolean hUp = inBox(mx, my, rx, top + 158, rw, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, rx, top + 158, rw, 24, 7f,
                    ru ? "Выбрать PNG / JPG / GIF" : "Choose PNG / JPG / GIF", 10.5f, Fonts.SEMIBOLD,
                    true, hUp, RTConfigStudioWidgets.smoothHover("ic_up", hUp), false, false);

            boolean hSv = inBox(mx, my, rx, top + 188, rw, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, rx, top + 188, rw, 24, 7f,
                    ru ? "Сохранить 16x16 иконку" : "Save Drawn 16x16 Icon", 10.5f, Fonts.SEMIBOLD,
                    true, hSv, RTConfigStudioWidgets.smoothHover("ic_sv", hSv), true, false);

            int hw = (rw - 6) / 2;
            boolean hClr = inBox(mx, my, rx, top + 218, hw, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, rx, top + 218, hw, 22, 6.5f,
                    ru ? "Очистить" : "Clear", 10f, Fonts.MEDIUM,
                    true, hClr, RTConfigStudioWidgets.smoothHover("ic_cl", hClr), false, true);

            boolean hRst = inBox(mx, my, rx + hw + 6, top + 218, hw, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + hw + 6, top + 218, hw, 22, 6.5f,
                    ru ? "Сброс иконки" : "Reset Default", 10f, Fonts.MEDIUM,
                    true, hRst, RTConfigStudioWidgets.smoothHover("ic_rs", hRst), false, true);

            if (!statusText.isEmpty()) {
                nvg.drawText(vg, statusText, rx, top + 258, RTConfigTheme.accentLight(), 10f, Fonts.MEDIUM);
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
            }
            return;
        }

        if (mouseButton == 0) {
            if (inBox(mx, my, left + PANEL_W - 102, top + 15, 86, 24)) {
                this.mc.displayGuiScreen(parentScreen);
                return;
            }

            int rx = left + 252;
            int rw = 216;
            int[] palette = RTConfigStudioWidgets.getUnifiedPalette(11);
            for (int i = 0; i < palette.length; i++) {
                float sx = rx + 10 + (i % 6) * 26f;
                float sy = top + 86 + (i / 6) * 24f;
                if (inBox(mx, my, sx, sy, 22f, 19f)) {
                    selectedColorArgb = palette[i];
                    return;
                }
            }
            float addX = rx + 10 + 5 * 26f;
            float addY = top + 86 + 24f;
            if (inBox(mx, my, addX, addY, 22f, 19f)) {
                colorPicker.openAt(selectedColorArgb, addX - 150f, addY, PANEL_W, PANEL_H, true);
                return;
            }

            if (inBox(mx, my, rx, top + 158, rw, 24)) {
                RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(
                        ru ? "Выберите иконку (PNG, JPG, GIF)" : "Select Icon (PNG, JPG, GIF)",
                        new String[]{"png", "jpg", "jpeg", "gif"},
                        path -> { if (path != null) applyUploadedImage(new File(path)); }
                );
                return;
            }
            if (inBox(mx, my, rx, top + 188, rw, 24)) {
                saveDrawnPng();
                return;
            }
            int hw = (rw - 6) / 2;
            if (inBox(mx, my, rx, top + 218, hw, 22)) {
                for (int y = 0; y < GRID; y++) for (int x = 0; x < GRID; x++) pixels[y][x] = 0;
                statusText = ru ? "Холст очищен." : "Canvas cleared.";
                return;
            }
            if (inBox(mx, my, rx + hw + 6, top + 218, hw, 22)) {
                invalidateCachedPaths();
                RTConfigAssetBridgeImpl.INSTANCE.clearCustomModIcon(modName);
                statusText = ru ? "Сброшено к стандартной иконке." : "Reset to default icon.";
                return;
            }
        }

        if (mouseButton == 0 || mouseButton == 1) {
            activePaintButton = mouseButton;
            paintAt(mx, my, mouseButton == 0);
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
        if (activePaintButton == 0 || activePaintButton == 1) {
            paintAt(mx, my, activePaintButton == 0);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        colorPicker.mouseReleased();
        activePaintButton = -1;
    }

    private void paintAt(int mx, int my, boolean paint) {
        int left = 0;
        int top = 0;
        int gridX = left + 20;
        int gridY = top + 66;
        int gridPx = GRID * CELL_PX;
        if (mx < gridX || mx >= gridX + gridPx || my < gridY || my >= gridY + gridPx) return;
        int gx = (mx - gridX) / CELL_PX;
        int gy = (my - gridY) / CELL_PX;
        pixels[gy][gx] = paint ? selectedColorArgb : 0;
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
