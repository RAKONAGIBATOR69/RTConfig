package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.renderer.RTConfigGifDecoder;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.Notifications;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.system.MemoryUtil;

import javax.imageio.ImageIO;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * High-reliability in-game Screenshot Viewer & Manager for 1.8.9 (ScreenshotViewer-style):
 * - Asynchronous worker decoding into RGBA buffers + bounded LRU OpenGL texture cache
 * - Direct OpenGL SDF rounded quad rendering (bypasses NanoVG dynamic image driver issues)
 * - 3x2 gallery grid with mouse-wheel scrolling + lightbox view with zoom, drag-pan & keyboard nav
 * - Clipboard copy, file deletion with instant cache eviction, and Open Folder action
 */
public class RTConfigScreenshotGui extends GuiScreen {
    private static final int PANEL_W = 584;
    private static final int PANEL_H = 408;
    private static final int MAX_GL_TEXTURES = 24;

    private static final class DecodedEntry {
        final RTConfigGifDecoder.DecodedFrame frame;
        final int origWidth;
        final int origHeight;
        final long lastModified;
        final boolean failed;

        DecodedEntry(RTConfigGifDecoder.DecodedFrame frame, int origWidth, int origHeight, long lastModified, boolean failed) {
            this.frame = frame;
            this.origWidth = origWidth;
            this.origHeight = origHeight;
            this.lastModified = lastModified;
            this.failed = failed;
        }
    }

    private static final class GlTexEntry {
        int texId;
        final int width;
        final int height;
        final int origWidth;
        final int origHeight;
        final long lastModified;

        GlTexEntry(int texId, int width, int height, int origWidth, int origHeight, long lastModified) {
            this.texId = texId;
            this.width = width;
            this.height = height;
            this.origWidth = origWidth;
            this.origHeight = origHeight;
            this.lastModified = lastModified;
        }
    }

    private final GuiScreen parentScreen;
    private final List<File> screenshots = new ArrayList<>();
    private final Map<String, DecodedEntry> pendingDecoded = new ConcurrentHashMap<>();
    private final Set<String> loadingKeys = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final LinkedHashMap<String, GlTexEntry> glTextures = new LinkedHashMap<String, GlTexEntry>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, GlTexEntry> eldest) {
            if (size() > MAX_GL_TEXTURES) {
                if (eldest.getValue() != null && eldest.getValue().texId != 0) {
                    deleteTextureSafe(eldest.getValue().texId);
                }
                return true;
            }
            return false;
        }
    };

    private ExecutorService decodeExecutor;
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
        ensureExecutor();
        refreshScreenshots();
    }

    @Override
    public void onGuiClosed() {
        clearAllTextures();
        shutdownExecutor();
        super.onGuiClosed();
    }

    private void ensureExecutor() {
        if (decodeExecutor == null || decodeExecutor.isShutdown()) {
            decodeExecutor = Executors.newFixedThreadPool(2, r -> {
                Thread t = new Thread(r, "RTConfig-ScreenshotLoader");
                t.setDaemon(true);
                return t;
            });
        }
    }

    private void shutdownExecutor() {
        if (decodeExecutor != null) {
            try {
                decodeExecutor.shutdownNow();
            } catch (Throwable ignored) {
            }
            decodeExecutor = null;
        }
    }

    private void clearAllTextures() {
        for (GlTexEntry e : glTextures.values()) {
            if (e != null && e.texId != 0) {
                deleteTextureSafe(e.texId);
            }
        }
        glTextures.clear();
        pendingDecoded.clear();
        loadingKeys.clear();
    }

    private void evictFileCaches(File f) {
        if (f == null) return;
        String basePath = f.getAbsolutePath();
        String[] prefixes = {"thumb:", "full:"};
        for (String p : prefixes) {
            String key = p + basePath;
            pendingDecoded.remove(key);
            loadingKeys.remove(key);
            GlTexEntry removed = glTextures.remove(key);
            if (removed != null && removed.texId != 0) {
                deleteTextureSafe(removed.texId);
            }
        }
    }

    private static void deleteTextureSafe(int texId) {
        if (texId == 0) return;
        try {
            GL11.glDeleteTextures(texId);
        } catch (Throwable ignored) {
        }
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

    private void requestOrGetTexture(File file, boolean fullRes, int maxDim) {
        if (file == null || !file.isFile()) return;
        String key = (fullRes ? "full:" : "thumb:") + file.getAbsolutePath();
        long mod = file.lastModified();

        GlTexEntry existing = glTextures.get(key);
        if (existing != null) {
            if (existing.lastModified == mod && existing.texId != 0 && GL11.glIsTexture(existing.texId)) {
                return;
            }
            glTextures.remove(key);
            if (existing.texId != 0) deleteTextureSafe(existing.texId);
        }

        DecodedEntry pending = pendingDecoded.get(key);
        if (pending != null) {
            if (pending.lastModified == mod) {
                return;
            }
            pendingDecoded.remove(key);
        }

        if (loadingKeys.contains(key)) return;
        ensureExecutor();
        loadingKeys.add(key);
        final File target = file;
        decodeExecutor.submit(() -> {
            try {
                RTConfigGifDecoder.DecodedMedia media = RTConfigGifDecoder.decodeFile(target, maxDim);
                if (media != null && !media.frames.isEmpty()) {
                    RTConfigGifDecoder.DecodedFrame frame = media.frames.get(0);
                    pendingDecoded.put(key, new DecodedEntry(frame, media.width, media.height, mod, false));
                } else {
                    pendingDecoded.put(key, new DecodedEntry(null, 0, 0, mod, true));
                }
            } catch (Throwable ignored) {
                pendingDecoded.put(key, new DecodedEntry(null, 0, 0, mod, true));
            } finally {
                loadingKeys.remove(key);
            }
        });
    }

    private void flushPendingUploads(int maxPerFrame) {
        if (pendingDecoded.isEmpty()) return;
        int uploaded = 0;
        Iterator<Map.Entry<String, DecodedEntry>> it = pendingDecoded.entrySet().iterator();
        while (it.hasNext() && uploaded < maxPerFrame) {
            Map.Entry<String, DecodedEntry> entry = it.next();
            DecodedEntry dec = entry.getValue();
            if (dec == null || dec.failed || dec.frame == null) {
                continue;
            }
            it.remove();
            int texId = uploadFrameToGl(dec.frame);
            if (texId != 0) {
                GlTexEntry old = glTextures.put(entry.getKey(),
                        new GlTexEntry(texId, dec.frame.width, dec.frame.height, dec.origWidth, dec.origHeight, dec.lastModified));
                if (old != null && old.texId != 0 && old.texId != texId) {
                    deleteTextureSafe(old.texId);
                }
                uploaded++;
            }
        }
    }

    private static int uploadFrameToGl(RTConfigGifDecoder.DecodedFrame frame) {
        if (frame == null || frame.width <= 0 || frame.height <= 0 || frame.argbPixels == null) return 0;
        ByteBuffer rgbaBuf = null;
        int prevAlign = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int prevRow = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int prevSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int prevSkipPx = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int prevPbo = RTConfigShaderCompat.unbindPixelUnpackBufferSafe();
        try {
            rgbaBuf = frame.toRgbaDirectBuffer();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.enableTexture2D();
            int texId = GL11.glGenTextures();
            GlStateManager.bindTexture(texId);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);

            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, frame.width, frame.height, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgbaBuf);
            return texId;
        } catch (Throwable ignored) {
            return 0;
        } finally {
            RTConfigShaderCompat.restorePixelUnpackBufferSafe(prevPbo);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, prevAlign);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, prevRow);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, prevSkipRows);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, prevSkipPx);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
            GlStateManager.bindTexture(prevTex);
            if (rgbaBuf != null) {
                try {
                    MemoryUtil.memFree(rgbaBuf);
                } catch (Throwable ignored) {
                }
            }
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
            clearAllTextures();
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

        // Request async decode for currently visible grid cards or selected lightbox image,
        // and upload decoded frames directly into OpenGL textures cleanly outside NanoVG begin/end!
        if (selectedIndex >= 0 && selectedIndex < screenshots.size()) {
            File sel = screenshots.get(selectedIndex);
            requestOrGetTexture(sel, true, 1600);
            if (selectedIndex + 1 < screenshots.size()) {
                requestOrGetTexture(screenshots.get(selectedIndex + 1), true, 1600);
            }
        } else if (!screenshots.isEmpty()) {
            int startIdx = scrollRow * 3;
            for (int slot = 0; slot < 6; slot++) {
                int idx = startIdx + slot;
                if (idx >= screenshots.size()) break;
                requestOrGetTexture(screenshots.get(idx), false, 420);
            }
        }
        flushPendingUploads(2);

        // PASS 1: Panel chrome & empty image placeholders in NanoVG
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

            if (selectedIndex >= 0 && selectedIndex < screenshots.size()) {
                float boxX = 18f;
                float boxY = 60f;
                float boxW = PANEL_W - 36f;
                float boxH = PANEL_H - 122f;
                RTConfigStudioWidgets.drawStudioCard(vg, boxX, boxY, boxW, boxH, 9f,
                        RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 180), RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 130));
            } else if (screenshots.isEmpty()) {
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
                    int col = slot % 3;
                    int row = slot / 3;
                    int cx = startX + col * (cardW + gapX);
                    int cy = startY + row * (cardH + gapY);
                    nvg.drawRoundedRect(vg, cx, cy, cardW, cardH, RTConfigTheme.bgCard(), 8f);
                }
            }
            nvg.resetTransform(vg);
        });

        // PASS 2: OpenGL SDF-rounded texture rendering (grid thumbnails or zoomed/fit lightbox image)
        if (selectedIndex >= 0 && selectedIndex < screenshots.size()) {
            File sel = screenshots.get(selectedIndex);
            GlTexEntry tex = glTextures.get("full:" + sel.getAbsolutePath());
            if (tex != null && tex.texId != 0) {
                float boxX = 18f + 8f;
                float boxY = 60f + 8f;
                float boxW = PANEL_W - 36f - 16f;
                float boxH = PANEL_H - 122f - 16f;
                float fit = Math.min(boxW / Math.max(1f, tex.width), boxH / Math.max(1f, tex.height));
                float fw = tex.width * fit * zoom;
                float fh = tex.height * fit * zoom;
                float dx = boxX + (boxW - fw) * 0.5f + panX;
                float dy = boxY + (boxH - fh) * 0.5f + panY;

                float scrClipX = txOrigin + boxX * scale;
                float scrClipY = tyOrigin + boxY * scale;
                float scrClipW = boxW * scale;
                float scrClipH = boxH * scale;
                enableGuiScissor(scrClipX, scrClipY, scrClipW, scrClipH);
                try {
                    RTConfigShaderPipeline.renderTexturedRoundedRect(
                            tex.texId,
                            txOrigin + dx * scale,
                            tyOrigin + dy * scale,
                            fw * scale,
                            fh * scale,
                            zoom > 1.01f ? 0f : 6f * scale,
                            0f, 0f, 1f, 1f, 1.0f
                    );
                } finally {
                    disableGuiScissor();
                }
            }
        } else if (!screenshots.isEmpty()) {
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
                GlTexEntry tex = glTextures.get("thumb:" + f.getAbsolutePath());
                if (tex != null && tex.texId != 0) {
                    int col = slot % 3;
                    int row = slot / 3;
                    float cx = startX + col * (cardW + gapX);
                    float cy = startY + row * (cardH + gapY);

                    float imgAspect = (float) tex.width / Math.max(1f, tex.height);
                    float boxAspect = (float) cardW / (float) cardH;
                    float u0 = 0f, v0 = 0f, u1 = 1f, v1 = 1f;
                    if (imgAspect > boxAspect) {
                        float crop = (1f - (boxAspect / imgAspect)) * 0.5f;
                        u0 = crop;
                        u1 = 1f - crop;
                    } else {
                        float crop = (1f - (imgAspect / boxAspect)) * 0.5f;
                        v0 = crop;
                        v1 = 1f - crop;
                    }
                    RTConfigShaderPipeline.renderTexturedRoundedRect(
                            tex.texId,
                            txOrigin + cx * scale,
                            tyOrigin + cy * scale,
                            cardW * scale,
                            cardH * scale,
                            8f * scale,
                            u0, v0, u1, v1, 1.0f
                    );
                }
            }
        }

        // PASS 3: Foreground overlays, loading/error labels, filename scrims, zoom badge & bottom toolbar
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.translate(vg, txOrigin, tyOrigin);
            nvg.scale(vg, scale, scale);

            int btnY = PANEL_H - 38;
            if (selectedIndex >= 0 && selectedIndex < screenshots.size()) {
                File f = screenshots.get(selectedIndex);
                float boxX = 18f;
                float boxY = 60f;
                float boxW = PANEL_W - 36f;
                float boxH = PANEL_H - 122f;
                String fullKey = "full:" + f.getAbsolutePath();
                GlTexEntry tex = glTextures.get(fullKey);
                DecodedEntry dec = pendingDecoded.get(fullKey);

                if (tex == null) {
                    String msg = (dec != null && dec.failed)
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

                String resStr = (tex != null && tex.origWidth > 0 && tex.origHeight > 0)
                        ? ("   •   " + tex.origWidth + "x" + tex.origHeight) : "";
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
                if (!screenshots.isEmpty()) {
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

                        String tKey = "thumb:" + f.getAbsolutePath();
                        GlTexEntry tex = glTextures.get(tKey);
                        DecodedEntry dec = pendingDecoded.get(tKey);
                        if (tex == null) {
                            String msg = (dec != null && dec.failed)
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

    private void enableGuiScissor(float guiX, float guiY, float guiW, float guiH) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        ScaledResolution sr = new ScaledResolution(mc);
        int sf = Math.max(1, sr.getScaleFactor());
        int px = Math.round(guiX * sf);
        int py = mc.displayHeight - Math.round((guiY + guiH) * sf);
        int pw = Math.max(1, Math.round(guiW * sf));
        int ph = Math.max(1, Math.round(guiH * sf));
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(px, py, pw, ph);
    }

    private static void disableGuiScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx <= x + w && my <= y + h;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
