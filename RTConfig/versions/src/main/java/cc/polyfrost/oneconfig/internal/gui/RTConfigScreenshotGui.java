package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.Notifications;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Mouse;

import javax.imageio.ImageIO;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Adaptive in-game Screenshot Viewer & Manager for RTConfig 1.8.9:
 * - Magic-byte validated .png/.jpg gallery grid (3x2, smooth mouse wheel scroll)
 * - Click-to-zoom lightbox with Prev/Next navigation
 * - Async Copy Image to System Clipboard, Delete file, and Open Folder actions
 */
public class RTConfigScreenshotGui extends GuiScreen {
    private static final int PANEL_W = 584;
    private static final int PANEL_H = 408;

    private final GuiScreen parentScreen;
    private final List<File> screenshots = new ArrayList<>();
    private int scrollRow = 0;
    private int selectedIndex = -1; // -1 = grid view, >= 0 = lightbox view
    private String statusText = "";
    private long statusSetMs = 0L;

    public RTConfigScreenshotGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        refreshScreenshots();
    }

    private File getScreenshotsDir() {
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = new File(base, "screenshots");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private void refreshScreenshots() {
        screenshots.clear();
        File dir = getScreenshotsDir();
        File[] files = dir.listFiles();
        if (files != null) {
            List<File> list = new ArrayList<>();
            for (File f : files) {
                if (f != null && f.isFile() && isValidImageFile(f)) {
                    list.add(f);
                }
            }
            Collections.sort(list, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            screenshots.addAll(list);
        }
        int maxRows = Math.max(0, ((screenshots.size() + 2) / 3) - 2);
        if (scrollRow > maxRows) scrollRow = maxRows;
        if (selectedIndex >= screenshots.size()) {
            selectedIndex = screenshots.isEmpty() ? -1 : screenshots.size() - 1;
        }
    }

    private static boolean isValidImageFile(File f) {
        String low = f.getName().toLowerCase(Locale.ENGLISH);
        if (!low.endsWith(".png") && !low.endsWith(".jpg") && !low.endsWith(".jpeg")) {
            return false;
        }
        if (f.length() < 32L) return false;
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] b = new byte[8];
            int n = fis.read(b);
            if (n < 4) return false;
            boolean png = (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
            boolean jpg = (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8;
            return png || jpg;
        } catch (Throwable ignored) {
            return false;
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

    private void setStatus(String s) {
        this.statusText = s == null ? "" : s;
        this.statusSetMs = System.currentTimeMillis();
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && selectedIndex < 0) {
            int totalRows = (screenshots.size() + 2) / 3;
            int maxScroll = Math.max(0, totalRows - 2);
            if (wheel < 0 && scrollRow < maxScroll) {
                scrollRow++;
            } else if (wheel > 0 && scrollRow > 0) {
                scrollRow--;
            }
        }
    }

    @Override
    protected void mouseClicked(int rawX, int rawY, int mouseButton) throws IOException {
        super.mouseClicked(rawX, rawY, mouseButton);
        if (mouseButton != 0) return;

        int mx = localX(rawX);
        int my = localY(rawY);
        boolean ru = RTConfigI18n.isRussian();

        // Top Done / Back button
        if (inBox(mx, my, PANEL_W - 106, 15, 90, 24)) {
            if (selectedIndex >= 0) {
                selectedIndex = -1;
            } else {
                mc.displayGuiScreen(parentScreen);
            }
            return;
        }

        if (selectedIndex >= 0 && selectedIndex < screenshots.size()) {
            File current = screenshots.get(selectedIndex);
            int btnY = PANEL_H - 42;
            // Prev, Next, Copy Image, Delete, Back
            if (inBox(mx, my, 16, btnY, 74, 24)) {
                if (selectedIndex > 0) selectedIndex--;
                return;
            }
            if (inBox(mx, my, 96, btnY, 74, 24)) {
                if (selectedIndex + 1 < screenshots.size()) selectedIndex++;
                return;
            }
            if (inBox(mx, my, 178, btnY, 134, 24)) {
                copyScreenshotAsync(current);
                setStatus(ru ? "Копирование в буфер..." : "Copying to clipboard...");
                return;
            }
            if (inBox(mx, my, 320, btnY, 108, 24)) {
                if (current.delete()) {
                    setStatus(ru ? "Скриншот удалён" : "Screenshot deleted");
                    refreshScreenshots();
                } else {
                    setStatus(ru ? "Не удалось удалить файл" : "Could not delete file");
                }
                return;
            }
            if (inBox(mx, my, PANEL_W - 106, btnY, 90, 24)) {
                selectedIndex = -1;
                return;
            }
            return;
        }

        // Grid cards (3 cols x 2 rows)
        int cardW = 176;
        int cardH = 128;
        int gapX = 12;
        int gapY = 12;
        int startX = 16;
        int startY = 66;
        int startIdx = scrollRow * 3;
        for (int slot = 0; slot < 6; slot++) {
            int idx = startIdx + slot;
            if (idx >= screenshots.size()) break;
            int col = slot % 3;
            int row = slot / 3;
            int cx = startX + col * (cardW + gapX);
            int cy = startY + row * (cardH + gapY);
            if (inBox(mx, my, cx, cy, cardW, cardH)) {
                selectedIndex = idx;
                return;
            }
        }

        // Bottom bar buttons in grid mode
        int btnY = PANEL_H - 42;
        if (inBox(mx, my, 16, btnY, 136, 24)) {
            RTConfigAssetBridgeImpl.INSTANCE.openDirectory(getScreenshotsDir());
            return;
        }
        if (inBox(mx, my, 160, btnY, 104, 24)) {
            refreshScreenshots();
            setStatus(ru ? "Список обновлён" : "Gallery refreshed");
            return;
        }
        if (inBox(mx, my, PANEL_W - 106, btnY, 90, 24)) {
            mc.displayGuiScreen(parentScreen);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) { // ESC
            if (selectedIndex >= 0) {
                selectedIndex = -1;
            } else {
                mc.displayGuiScreen(parentScreen);
            }
            return;
        }
        if (selectedIndex >= 0) {
            if (keyCode == 203 && selectedIndex > 0) { // LEFT
                selectedIndex--;
            } else if (keyCode == 205 && selectedIndex + 1 < screenshots.size()) { // RIGHT
                selectedIndex++;
            }
        }
    }

    public static void copyScreenshotAsync(final File file) {
        if (file == null || !file.isFile()) return;
        Thread t = new Thread(() -> {
            try {
                BufferedImage img = ImageIO.read(file);
                if (img == null) return;
                Transferable trans = new Transferable() {
                    @Override
                    public DataFlavor[] getTransferDataFlavors() {
                        return new DataFlavor[]{DataFlavor.imageFlavor};
                    }

                    @Override
                    public boolean isDataFlavorSupported(DataFlavor flavor) {
                        return DataFlavor.imageFlavor.equals(flavor);
                    }

                    @Override
                    public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
                        if (!DataFlavor.imageFlavor.equals(flavor)) {
                            throw new UnsupportedFlavorException(flavor);
                        }
                        return img;
                    }
                };
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(trans, null);
                Minecraft mc = Minecraft.getMinecraft();
                Runnable toastTask = () -> Notifications.INSTANCE.send(
                        RTConfigI18n.isRussian() ? "Скриншоты" : "Screenshots",
                        RTConfigI18n.isRussian()
                                ? ("Скопировано в буфер: " + file.getName())
                                : ("Copied to clipboard: " + file.getName())
                );
                if (mc != null) mc.addScheduledTask(toastTask);
                else toastTask.run();
            } catch (Throwable ignored) {
            }
        }, "RTConfig-ScreenshotClipboard");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        final boolean ru = RTConfigI18n.isRussian();
        final float scale = uiScale();
        final float txOrigin = RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, scale);
        final float tyOrigin = RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, scale);
        final int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, txOrigin, scale);
        final int my = RTConfigStudioWidgets.toStudioMouse(mouseY, tyOrigin, scale);
        final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH);

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0xA2060508);
            nvg.translate(vg, txOrigin, tyOrigin);
            nvg.scale(vg, scale, scale);

            RTConfigStudioWidgets.drawStudioPanel(vg, 0, 0, PANEL_W, PANEL_H, 16f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 248), RTConfigTheme.controlBorder());

            String title = ru
                    ? ("Галерея скриншотов (" + screenshots.size() + ")")
                    : ("Screenshot Gallery (" + screenshots.size() + ")");
            String sub = selectedIndex >= 0
                    ? (ru ? "Просмотр в полный размер • Стрелки: листать" : "Lightbox Preview • Arrows: Navigate")
                    : (ru ? "Нажмите на снимок для увеличения или копирования" : "Click any screenshot to zoom, copy to clipboard, or delete");
            RTConfigStudioWidgets.drawStudioHeader(vg, 0, 0, PANEL_W, SVGs.APERTURE_FILL, title, sub);

            boolean topBtnHov = inBox(mx, my, PANEL_W - 106, 15, 90, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 106, 15, 90, 24, 7f,
                    selectedIndex >= 0 ? (ru ? "Назад" : "Back") : (ru ? "Готово" : "Done"),
                    11f, Fonts.SEMIBOLD, true, topBtnHov,
                    RTConfigStudioWidgets.smoothHover("ss_top", topBtnHov), true, false);

            int btnY = PANEL_H - 42;
            if (selectedIndex >= 0 && selectedIndex < screenshots.size()) {
                File f = screenshots.get(selectedIndex);
                RTConfigStudioWidgets.drawStudioCard(vg, 16, 66, PANEL_W - 32, PANEL_H - 122, 10f,
                        RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());
                boolean drew = nvg.drawFileImage(vg, "ss_full_" + f.getName(), f.getAbsolutePath(),
                        24, 74, PANEL_W - 48, PANEL_H - 156, 8f, 1.0f, 1280);
                if (!drew) {
                    nvg.drawCenteredText(vg, f.getName(), PANEL_W * 0.5f, 200f, RTConfigTheme.text85(), 12f, Fonts.MEDIUM);
                }
                String meta = f.getName() + "   •   " + sdf.format(new Date(f.lastModified()))
                        + "   •   " + (f.length() / 1024L) + " KB";
                nvg.drawCenteredText(vg, meta, PANEL_W * 0.5f, PANEL_H - 64f, RTConfigTheme.text75(), 10f, Fonts.REGULAR);

                boolean pHov = inBox(mx, my, 16, btnY, 74, 24);
                boolean nHov = inBox(mx, my, 96, btnY, 74, 24);
                boolean cHov = inBox(mx, my, 178, btnY, 134, 24);
                boolean dHov = inBox(mx, my, 320, btnY, 108, 24);
                boolean bHov = inBox(mx, my, PANEL_W - 106, btnY, 90, 24);

                RTConfigStudioWidgets.drawStudioButton(vg, 16, btnY, 74, 24, 7f, ru ? "< Пред." : "< Prev", 10.5f, Fonts.SEMIBOLD,
                        selectedIndex > 0, pHov, RTConfigStudioWidgets.smoothHover("ss_prev", pHov), false, false);
                RTConfigStudioWidgets.drawStudioButton(vg, 96, btnY, 74, 24, 7f, ru ? "След. >" : "Next >", 10.5f, Fonts.SEMIBOLD,
                        selectedIndex + 1 < screenshots.size(), nHov, RTConfigStudioWidgets.smoothHover("ss_next", nHov), false, false);
                RTConfigStudioWidgets.drawStudioButton(vg, 178, btnY, 134, 24, 7f, ru ? "Копировать фото" : "Copy Image", 10.5f, Fonts.SEMIBOLD,
                        true, cHov, RTConfigStudioWidgets.smoothHover("ss_copy", cHov), true, false);
                RTConfigStudioWidgets.drawStudioButton(vg, 320, btnY, 108, 24, 7f, ru ? "Удалить" : "Delete", 10.5f, Fonts.SEMIBOLD,
                        true, dHov, RTConfigStudioWidgets.smoothHover("ss_del", dHov), false, true);
                RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 106, btnY, 90, 24, 7f, ru ? "К сетке" : "Grid", 10.5f, Fonts.SEMIBOLD,
                        true, bHov, RTConfigStudioWidgets.smoothHover("ss_grid", bHov), false, false);
            } else {
                if (screenshots.isEmpty()) {
                    RTConfigStudioWidgets.drawStudioCard(vg, 16, 66, PANEL_W - 32, PANEL_H - 122, 10f,
                            RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());
                    nvg.drawCenteredText(vg, ru ? "Скриншоты пока не найдены" : "No screenshots found yet",
                            PANEL_W * 0.5f, 198f, RTConfigTheme.text85(), 13f, Fonts.SEMIBOLD);
                    nvg.drawCenteredText(vg, ru ? "Нажмите F2 в игре, чтобы сделать снимок" : "Press F2 in-game to capture a screenshot",
                            PANEL_W * 0.5f, 218f, RTConfigTheme.text60(), 10.5f, Fonts.REGULAR);
                } else {
                    int cardW = 176;
                    int cardH = 128;
                    int gapX = 12;
                    int gapY = 12;
                    int startX = 16;
                    int startY = 66;
                    int startIdx = scrollRow * 3;
                    for (int slot = 0; slot < 6; slot++) {
                        int idx = startIdx + slot;
                        if (idx >= screenshots.size()) break;
                        File f = screenshots.get(idx);
                        int col = slot % 3;
                        int row = slot / 3;
                        int cx = startX + col * (cardW + gapX);
                        int cy = startY + row * (cardH + gapY);
                        boolean hov = inBox(mx, my, cx, cy, cardW, cardH);

                        RTConfigStudioWidgets.drawStudioCard(vg, cx, cy, cardW, cardH, 8f,
                                RTConfigTheme.bgCard(), hov ? RTConfigTheme.accent() : RTConfigTheme.controlBorder());
                        nvg.drawFileImageCover(vg, "ss_thumb_" + f.getName(), f.getAbsolutePath(),
                                cx + 5, cy + 5, cardW - 10, cardH - 30, 6f, 1.0f, 384);
                        String nm = f.getName();
                        if (nm.length() > 24) nm = nm.substring(0, 21) + "...";
                        nvg.drawText(vg, nm, cx + 8, cy + cardH - 14f, RTConfigTheme.text90(), 9.2f, Fonts.MEDIUM);
                    }
                }

                boolean fHov = inBox(mx, my, 16, btnY, 136, 24);
                boolean rHov = inBox(mx, my, 160, btnY, 104, 24);
                boolean cHov = inBox(mx, my, PANEL_W - 106, btnY, 90, 24);

                RTConfigStudioWidgets.drawStudioButton(vg, 16, btnY, 136, 24, 7f, ru ? "Открыть папку" : "Open Folder", 10.5f, Fonts.SEMIBOLD,
                        true, fHov, RTConfigStudioWidgets.smoothHover("ss_folder", fHov), false, false);
                RTConfigStudioWidgets.drawStudioButton(vg, 160, btnY, 104, 24, 7f, ru ? "Обновить" : "Refresh", 10.5f, Fonts.SEMIBOLD,
                        true, rHov, RTConfigStudioWidgets.smoothHover("ss_ref", rHov), false, false);
                RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 106, btnY, 90, 24, 7f, ru ? "Закрыть" : "Close", 10.5f, Fonts.SEMIBOLD,
                        true, cHov, RTConfigStudioWidgets.smoothHover("ss_close", cHov), true, false);
            }

            if (statusText != null && !statusText.isEmpty() && System.currentTimeMillis() - statusSetMs < 3500L) {
                nvg.drawCenteredText(vg, statusText, PANEL_W * 0.5f, btnY + 12.5f, RTConfigTheme.accentLight(), 9.8f, Fonts.SEMIBOLD);
            }
        });
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx <= x + w && my <= y + h;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
