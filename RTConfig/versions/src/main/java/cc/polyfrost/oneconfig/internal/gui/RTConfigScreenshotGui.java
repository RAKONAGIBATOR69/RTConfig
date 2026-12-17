package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.Notifications;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import javax.imageio.ImageIO;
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
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * In-game Screenshot Viewer & Manager for 1.8.9 (ScreenshotViewer-style):
 * - Uses AssetHelper async decoding + NanoVG texture pipeline inside LwjglManagerImpl (no LaunchClassLoader LWJGL3 errors)
 * - 3x2 gallery grid with mouse-wheel scrolling + lightbox view with zoom, drag-pan & keyboard nav
 * - Clipboard copy, file deletion with instant cache eviction, and Open Folder action
 */
public class RTConfigScreenshotGui extends GuiScreen {
    private static final int PANEL_W = 584;
    private static final int PANEL_H = 408;

    private final GuiScreen parentScreen;
    private final List<File> screenshots = new ArrayList<>();

    private int scrollRow = 0;
    private int selectedIndex = -1; // -1 = grid view, >= 0 = lightbox view
    private float zoom = 1.0f;
    private float panX = 0f;
    private float panY = 0f;
    private boolean draggingPan = false;
    private int lastDragRawX = 0;
    private int lastDragRawY = 0;
    private String statusText = "";
    private long statusSetMs = 0L;

    public RTConfigScreenshotGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        refreshScreenshots();
    }

    @Override
    public void onGuiClosed() {
        invalidateAllCaches();
        super.onGuiClosed();
    }

    private static String thumbKey(File f) {
        return "ss_thumb:" + f.getAbsolutePath();
    }

    private static String fullKey(File f) {
        return "ss_full:" + f.getAbsolutePath();
    }

    private void invalidateAllCaches() {
        for (File f : screenshots) {
            if (f != null) {
                evictFileCaches(f);
            }
        }
    }

    private void evictFileCaches(File f) {
        if (f == null) return;
        AssetHelper.INSTANCE.invalidateDynamicImage(thumbKey(f));
        AssetHelper.INSTANCE.invalidateDynamicImage(fullKey(f));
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
            resetZoom();
        }
    }

    private void resetZoom() {
        zoom = 1.0f;
        panX = 0f;
        panY = 0f;
        draggingPan = false;
    }

    private static boolean isValidImageFile(File f) {
        String low = f.getName().toLowerCase(Locale.ENGLISH);
        if (!low.endsWith(".png") && !low.endsWith(".jpg") && !low.endsWith(".jpeg") && !low.endsWith(".bmp")) {
            return false;
        }
        if (f.length() < 32L) return false;
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] b = new byte[8];
            int n = fis.read(b);
            if (n < 4) return false;
            boolean png = (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
            boolean jpg = (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8;
            boolean bmp = b[0] == 'B' && b[1] == 'M';
            return png || jpg || bmp;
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
        if (wheel != 0) {
            if (selectedIndex < 0) {
                int totalRows = (screenshots.size() + 2) / 3;
                int maxScroll = Math.max(0, totalRows - 2);
                if (wheel < 0 && scrollRow < maxScroll) {
                    scrollRow++;
                } else if (wheel > 0 && scrollRow > 0) {
                    scrollRow--;
                }
            } else {
                float factor = wheel > 0 ? 1.15f : (1f / 1.15f);
                float nextZoom = Math.max(1.0f, Math.min(5.0f, zoom * factor));
                if (nextZoom <= 1.02f) {
                    resetZoom();
                } else {
                    float ratio = nextZoom / Math.max(1.0f, zoom);
                    zoom = nextZoom;
                    panX *= ratio;
                    panY *= ratio;
                    clampPan();
                }
            }
        }
    }

    private void clampPan() {
        float boxW = PANEL_W - 52f;
        float boxH = PANEL_H - 138f;
        float maxX = Math.max(0f, (boxW * (zoom - 1f)) * 0.5f);
        float maxY = Math.max(0f, (boxH * (zoom - 1f)) * 0.5f);
        panX = Math.max(-maxX, Math.min(maxX, panX));
        panY = Math.max(-maxY, Math.min(maxY, panY));
    }

    @Override
    protected void mouseClicked(int rawX, int rawY, int mouseButton) throws IOException {
        super.mouseClicked(rawX, rawY, mouseButton);
        int mx = localX(rawX);
        int my = localY(rawY);
        boolean ru = RTConfigI18n.isRussian();

        if (mouseButton == 1 && selectedIndex >= 0) {
            if (zoom > 1.01f) {
                resetZoom();
            } else {
                selectedIndex = -1;
                resetZoom();
            }
            return;
        }
        if (mouseButton != 0) return;

        if (inBox(mx, my, PANEL_W - 98, 16, 82, 22)) {
            if (selectedIndex >= 0) {
                selectedIndex = -1;
                resetZoom();
            } else {
                mc.displayGuiScreen(parentScreen);
            }
            return;
        }

        if (selectedIndex >= 0 && selectedIndex < screenshots.size()) {
            File current = screenshots.get(selectedIndex);
            int btnY = PANEL_H - 38;
            if (inBox(mx, my, 18, btnY, 64, 22)) {
                if (selectedIndex > 0) {
                    selectedIndex--;
                    resetZoom();
                }
                return;
            }
            if (inBox(mx, my, 88, btnY, 64, 22)) {
                if (selectedIndex + 1 < screenshots.size()) {
                    selectedIndex++;
                    resetZoom();
                }
                return;
            }
            if (inBox(mx, my, 162, btnY, 126, 22)) {
                copyScreenshotAsync(current);
                setStatus(ru ? "Копирование..." : "Copying...");
                return;
            }
            if (inBox(mx, my, 294, btnY, 96, 22)) {
                deleteCurrentScreenshot(ru);
                return;
            }
            if (inBox(mx, my, PANEL_W - 102, btnY, 84, 22)) {
                selectedIndex = -1;
                resetZoom();
                return;
            }
            if (zoom > 1.01f && inBox(mx, my, 18f, 60f, PANEL_W - 36f, PANEL_H - 122f)) {
                draggingPan = true;
                lastDragRawX = rawX;
                lastDragRawY = rawY;
                return;
            }
            return;
        }

        int cardW = 174;
        int cardH = 128;
        int gapX = 13;
        int gapY = 13;
        int startX = 18;
        int startY = 62;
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
                resetZoom();
                return;
            }
        }

        int btnY = PANEL_H - 38;
        if (inBox(mx, my, 18, btnY, 124, 22)) {
            RTConfigAssetBridgeImpl.INSTANCE.openDirectory(getScreenshotsDir());
            return;
        }
        if (inBox(mx, my, 148, btnY, 92, 22)) {
            invalidateAllCaches();
            refreshScreenshots();
            setStatus(ru ? "Обновлено" : "Refreshed");
            return;
        }
        if (inBox(mx, my, PANEL_W - 102, btnY, 84, 22)) {
            mc.displayGuiScreen(parentScreen);
        }
    }

    @Override
    protected void mouseClickMove(int rawX, int rawY, int clickedMouseButton, long timeSinceLastClick) {
        super.mouseClickMove(rawX, rawY, clickedMouseButton, timeSinceLastClick);
        if (draggingPan && clickedMouseButton == 0 && selectedIndex >= 0 && zoom > 1.01f) {
            float scale = uiScale();
            panX += (rawX - lastDragRawX) / Math.max(0.25f, scale);
            panY += (rawY - lastDragRawY) / Math.max(0.25f, scale);
            lastDragRawX = rawX;
            lastDragRawY = rawY;
            clampPan();
        }
    }

    @Override
    protected void mouseReleased(int rawX, int rawY, int state) {
        super.mouseReleased(rawX, rawY, state);
        draggingPan = false;
    }

    private void deleteCurrentScreenshot(boolean ru) {
        if (selectedIndex < 0 || selectedIndex >= screenshots.size()) return;
        File current = screenshots.get(selectedIndex);
        if (current.delete()) {
            evictFileCaches(current);
            setStatus(ru ? "Удалено" : "Deleted");
            refreshScreenshots();
            resetZoom();
        } else {
            setStatus(ru ? "Ошибка удаления" : "Delete failed");
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        boolean ru = RTConfigI18n.isRussian();
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (selectedIndex >= 0) {
                selectedIndex = -1;
                resetZoom();
            } else {
                mc.displayGuiScreen(parentScreen);
            }
            return;
        }
        if (selectedIndex >= 0 && !screenshots.isEmpty()) {
            if (keyCode == Keyboard.KEY_LEFT && selectedIndex > 0) {
                selectedIndex--;
                resetZoom();
            } else if (keyCode == Keyboard.KEY_RIGHT && selectedIndex + 1 < screenshots.size()) {
                selectedIndex++;
                resetZoom();
            } else if (keyCode == Keyboard.KEY_R || keyCode == Keyboard.KEY_SPACE) {
                resetZoom();
            } else if (keyCode == Keyboard.KEY_DELETE || keyCode == Keyboard.KEY_BACK) {
                deleteCurrentScreenshot(ru);
            } else if (keyCode == Keyboard.KEY_C && GuiScreen.isCtrlKeyDown()) {
                copyScreenshotAsync(screenshots.get(selectedIndex));
                setStatus(ru ? "Копирование..." : "Copying...");
            }
        } else if (!screenshots.isEmpty()) {
            int totalRows = (screenshots.size() + 2) / 3;
            int maxScroll = Math.max(0, totalRows - 2);
            if (keyCode == Keyboard.KEY_DOWN && scrollRow < maxScroll) {
                scrollRow++;
            } else if (keyCode == Keyboard.KEY_UP && scrollRow > 0) {
                scrollRow--;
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
                                ? ("Скопировано: " + file.getName())
                                : ("Copied: " + file.getName())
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

        // Pre-queue background decoding BEFORE NanoVG setupAndDraw flushes & begins frame
        if (selectedIndex >= 0 && selectedIndex < screenshots.size()) {
            File sel = screenshots.get(selectedIndex);
            AssetHelper.INSTANCE.prequeueFileMedia(fullKey(sel), sel.getAbsolutePath(), 1600);
            if (selectedIndex + 1 < screenshots.size()) {
                File next = screenshots.get(selectedIndex + 1);
                AssetHelper.INSTANCE.prequeueFileMedia(fullKey(next), next.getAbsolutePath(), 1600);
            }
        } else if (!screenshots.isEmpty()) {
            int startIdx = scrollRow * 3;
            for (int slot = 0; slot < 6; slot++) {
                int idx = startIdx + slot;
                if (idx >= screenshots.size()) break;
                File f = screenshots.get(idx);
                AssetHelper.INSTANCE.prequeueFileMedia(thumbKey(f), f.getAbsolutePath(), 420);
            }
        }

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0x96060508);
            nvg.translate(vg, txOrigin, tyOrigin);
            nvg.scale(vg, scale, scale);

            RTConfigStudioWidgets.drawStudioPanel(vg, 0, 0, PANEL_W, PANEL_H, 14f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 246), RTConfigTheme.controlBorder());

            nvg.drawRoundedRect(vg, 16f, 13f, 26f, 26f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 34), 7.5f);
            nvg.drawHollowRoundRect(vg, 16f, 13f, 26f, 26f, RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 120), 7.5f, 1.0f);
            nvg.drawSvg(vg, SVGs.APERTURE_FILL, 21f, 18f, 16f, 16f, RTConfigTheme.accentLight());
            String title = ru
                    ? ("Скриншоты (" + screenshots.size() + ")")
                    : ("Screenshots (" + screenshots.size() + ")");
            nvg.drawText(vg, title, 50f, 26f, RTConfigTheme.text100(), 13.5f, Fonts.SEMIBOLD);

            boolean topBtnHov = inBox(mx, my, PANEL_W - 98, 16, 82, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 98, 16, 82, 22, 6f,
                    selectedIndex >= 0 ? (ru ? "Назад" : "Back") : (ru ? "Закрыть" : "Close"),
                    10.5f, Fonts.SEMIBOLD, true, topBtnHov,
                    RTConfigStudioWidgets.smoothHover("ss_top", topBtnHov), true, false);
            nvg.drawLine(vg, 18f, 48f, PANEL_W - 18f, 48f, 1f, RTConfigTheme.withAlpha(RTConfigTheme.divider(), 130));

            int btnY = PANEL_H - 38;
            if (selectedIndex >= 0 && selectedIndex < screenshots.size()) {
                File f = screenshots.get(selectedIndex);
                float boxX = 18f;
                float boxY = 60f;
                float boxW = PANEL_W - 36f;
                float boxH = PANEL_H - 122f;
                RTConfigStudioWidgets.drawStudioCard(vg, boxX, boxY, boxW, boxH, 9f,
                        RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 180), RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 130));

                String fKey = fullKey(f);
                boolean loaded = false;
                int[] dims = AssetHelper.INSTANCE.getDynamicImageSize(fKey);
                if (dims != null && dims[0] > 0 && dims[1] > 0) {
                    float padX = boxX + 8f;
                    float padY = boxY + 8f;
                    float padW = boxW - 16f;
                    float padH = boxH - 16f;
                    float fit = Math.min(padW / dims[0], padH / dims[1]);
                    float fw = dims[0] * fit * zoom;
                    float fh = dims[1] * fit * zoom;
                    float dx = padX + (padW - fw) * 0.5f + panX;
                    float dy = padY + (padH - fh) * 0.5f + panY;

                    nvg.save(vg);
                    nvg.intersectScissor(vg, padX, padY, padW, padH);
                    loaded = nvg.drawFileImage(vg, fKey, f.getAbsolutePath(), dx, dy, fw, fh,
                            zoom > 1.01f ? 0f : 6f, 1.0f, 1600);
                    nvg.restore(vg);
                } else {
                    float padX = boxX + 8f;
                    float padY = boxY + 8f;
                    float padW = boxW - 16f;
                    float padH = boxH - 16f;
                    loaded = nvg.drawFileImage(vg, fKey, f.getAbsolutePath(), padX, padY, padW, padH, 6f, 1.0f, 1600);
                    dims = AssetHelper.INSTANCE.getDynamicImageSize(fKey);
                }

                if (!loaded) {
                    String msg = !f.isFile()
                            ? (ru ? "Ошибка загрузки изображения" : "Failed to load image")
                            : (ru ? "Загрузка..." : "Loading...");
                    nvg.drawCenteredText(vg, msg, PANEL_W * 0.5f, boxY + boxH * 0.5f, RTConfigTheme.text60(), 11.5f, Fonts.MEDIUM);
                } else {
                    nvg.drawHollowRoundRect(vg, boxX, boxY, boxW, boxH, RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 135), 9f, 1.0f);
                    if (zoom > 1.02f) {
                        String zoomTxt = String.format(Locale.ENGLISH, "%.1fx", zoom);
                        nvg.drawRoundedRect(vg, boxX + boxW - 44f, boxY + 8f, 36f, 16f, 0xCC090B12, 5f);
                        nvg.drawHollowRoundRect(vg, boxX + boxW - 44f, boxY + 8f, 36f, 16f, RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 150), 5f, 0.8f);
                        nvg.drawCenteredText(vg, zoomTxt, boxX + boxW - 26f, boxY + 16.5f, 0xFFFFFFFF, 8.5f, Fonts.SEMIBOLD);
                    }
                }

                String resStr = (dims != null && dims[0] > 0 && dims[1] > 0)
                        ? ("   •   " + dims[0] + "x" + dims[1]) : "";
                String meta = f.getName() + resStr + "   •   " + sdf.format(new Date(f.lastModified()))
                        + "   •   " + (f.length() / 1024L) + " KB";
                nvg.drawCenteredText(vg, meta, PANEL_W * 0.5f, PANEL_H - 50f, RTConfigTheme.text60(), 9.2f, Fonts.REGULAR);

                boolean pHov = inBox(mx, my, 18, btnY, 64, 22);
                boolean nHov = inBox(mx, my, 88, btnY, 64, 22);
                boolean cHov = inBox(mx, my, 162, btnY, 126, 22);
                boolean dHov = inBox(mx, my, 294, btnY, 96, 22);
                boolean bHov = inBox(mx, my, PANEL_W - 102, btnY, 84, 22);

                RTConfigStudioWidgets.drawStudioButton(vg, 18, btnY, 64, 22, 6f, ru ? "< Пред." : "< Prev", 10f, Fonts.SEMIBOLD,
                        selectedIndex > 0, pHov, RTConfigStudioWidgets.smoothHover("ss_prev", pHov), false, false);
                RTConfigStudioWidgets.drawStudioButton(vg, 88, btnY, 64, 22, 6f, ru ? "След. >" : "Next >", 10f, Fonts.SEMIBOLD,
                        selectedIndex + 1 < screenshots.size(), nHov, RTConfigStudioWidgets.smoothHover("ss_next", nHov), false, false);
                RTConfigStudioWidgets.drawStudioButton(vg, 162, btnY, 126, 22, 6f, ru ? "Копировать фото" : "Copy Image", 10f, Fonts.SEMIBOLD,
                        true, cHov, RTConfigStudioWidgets.smoothHover("ss_copy", cHov), true, false);
                RTConfigStudioWidgets.drawStudioButton(vg, 294, btnY, 96, 22, 6f, ru ? "Удалить" : "Delete", 10f, Fonts.SEMIBOLD,
                        true, dHov, RTConfigStudioWidgets.smoothHover("ss_del", dHov), false, true);
                RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 102, btnY, 84, 22, 6f, ru ? "К сетке" : "Grid", 10f, Fonts.SEMIBOLD,
                        true, bHov, RTConfigStudioWidgets.smoothHover("ss_grid", bHov), false, false);
            } else {
                if (screenshots.isEmpty()) {
                    nvg.drawRoundedRect(vg, 18, 62, PANEL_W - 36, PANEL_H - 116, RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 150), 9f);
                    nvg.drawCenteredText(vg, ru ? "Скриншоты не найдены" : "No screenshots yet",
                            PANEL_W * 0.5f, 198f, RTConfigTheme.text85(), 12.5f, Fonts.SEMIBOLD);
                    nvg.drawCenteredText(vg, ru ? "Нажмите F2 в игре, чтобы сделать снимок" : "Press F2 in-game to capture a screenshot",
                            PANEL_W * 0.5f, 216f, RTConfigTheme.text50(), 10f, Fonts.REGULAR);
                } else {
                    int cardW = 174;
                    int cardH = 128;
                    int gapX = 13;
                    int gapY = 13;
                    int startX = 18;
                    int startY = 62;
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

                        nvg.drawRoundedRect(vg, cx, cy, cardW, cardH, RTConfigTheme.bgCard(), 8f);
                        boolean drew = nvg.drawFileImageCover(vg, thumbKey(f), f.getAbsolutePath(), cx, cy, cardW, cardH, 8f, 1.0f, 420);
                        if (!drew) {
                            String msg = !f.isFile()
                                    ? (ru ? "Ошибка файла" : "Read Error")
                                    : (ru ? "Загрузка..." : "Loading...");
                            nvg.drawCenteredText(vg, msg, cx + cardW * 0.5f, cy + cardH * 0.5f - 4f, RTConfigTheme.text50(), 9.5f, Fonts.MEDIUM);
                        }
                        nvg.drawRoundedRectVaried(vg, cx, cy + cardH - 22f, cardW, 22f, hov ? 0xD008090C : 0xA808090C, 0f, 0f, 8f, 8f);
                        nvg.drawHollowRoundRect(vg, cx, cy, cardW, cardH, hov ? RTConfigTheme.accent() : RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 125), 8f, hov ? 1.4f : 0.85f);
                        String nm = f.getName();
                        if (nm.length() > 24) nm = nm.substring(0, 21) + "...";
                        nvg.drawText(vg, nm, cx + 8f, cy + cardH - 11f, hov ? 0xFFFFFFFF : 0xFFE2E6EE, 9f, Fonts.MEDIUM);
                    }
                    int totalRows = (screenshots.size() + 2) / 3;
                    if (totalRows > 2) {
                        String pageTxt = (scrollRow + 1) + " / " + Math.max(1, totalRows - 1);
                        nvg.drawCenteredText(vg, pageTxt, PANEL_W * 0.5f, PANEL_H - 50f, RTConfigTheme.text50(), 8.8f, Fonts.MEDIUM);
                    }
                }

                boolean fHov = inBox(mx, my, 18, btnY, 124, 22);
                boolean rHov = inBox(mx, my, 148, btnY, 92, 22);
                boolean cHov = inBox(mx, my, PANEL_W - 102, btnY, 84, 22);

                RTConfigStudioWidgets.drawStudioButton(vg, 18, btnY, 124, 22, 6f, ru ? "Открыть папку" : "Open Folder", 10f, Fonts.SEMIBOLD,
                        true, fHov, RTConfigStudioWidgets.smoothHover("ss_folder", fHov), false, false);
                RTConfigStudioWidgets.drawStudioButton(vg, 148, btnY, 92, 22, 6f, ru ? "Обновить" : "Refresh", 10f, Fonts.SEMIBOLD,
                        true, rHov, RTConfigStudioWidgets.smoothHover("ss_ref", rHov), false, false);
                RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 102, btnY, 84, 22, 6f, ru ? "Закрыть" : "Close", 10f, Fonts.SEMIBOLD,
                        true, cHov, RTConfigStudioWidgets.smoothHover("ss_close", cHov), true, false);
            }

            if (statusText != null && !statusText.isEmpty() && System.currentTimeMillis() - statusSetMs < 3500L) {
                nvg.drawCenteredText(vg, statusText, PANEL_W * 0.5f, btnY + 11.5f, RTConfigTheme.accentLight(), 9.5f, Fonts.SEMIBOLD);
            }
            nvg.resetTransform(vg);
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
