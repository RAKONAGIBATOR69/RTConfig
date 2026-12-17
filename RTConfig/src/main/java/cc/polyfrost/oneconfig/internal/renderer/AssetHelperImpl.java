/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 *   OneConfig is licensed under the terms of version 3 of the GNU Lesser
 * General Public License as published by the Free Software Foundation, AND
 * under the Additional Terms Applicable to OneConfig, as published by Polyfrost,
 * either version 1.0 of the Additional Terms, or (at your option) any later
 * version.
 *
 *   This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 * License.  If not, see <https://www.gnu.org/licenses/>. You should
 * have also received a copy of the Additional Terms Applicable
 * to OneConfig, as published by Polyfrost. If not, see
 * <https://polyfrost.cc/legal/oneconfig/additional-terms>
 */

package cc.polyfrost.oneconfig.internal.renderer;

import cc.polyfrost.oneconfig.internal.assets.Images;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.renderer.asset.Image;
import cc.polyfrost.oneconfig.renderer.asset.NVGAsset;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.utils.IOUtils;
import org.lwjgl.nanovg.NSVGImage;
import org.lwjgl.nanovg.NanoSVG;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryUtil;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Loads images and SVGs from resources into NanoVG.
 *
 * @see NanoVGHelperImpl
 * @see Images
 * @see SVGs
 */
public final class AssetHelperImpl implements AssetHelper {
    public static final int DEFAULT_FLAGS = NanoVG.NVG_IMAGE_GENERATE_MIPMAPS;
    private final Map<String, NVGAsset> imageHashMap = new HashMap<>();
    private final Map<String, NVGAsset> svgHashMap = new HashMap<>();
    private final Map<String, Long> failedDynamicMedia = new java.util.concurrent.ConcurrentHashMap<>();
    private final ExecutorService asyncMediaExecutor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "RTConfig-MediaDecoder");
        t.setDaemon(true);
        return t;
    });

    /**
     * Loads an assets from resources.
     *
     * @param vg       The NanoVG context.
     * @param fileName The name of the file to load.
     * @param flags    The image flags
     * @return Whether the asset was loaded successfully.
     */
    @Override
    public boolean loadImage(long vg, String fileName, int flags, Class<?> clazz) {
        if (vg <= 0 || fileName == null) return false;
        if (!imageHashMap.containsKey(fileName)) {
            int[] width = {0};
            int[] height = {0};
            int[] channels = {0};

            ByteBuffer image = IOUtils.resourceToByteBufferNullable(fileName, clazz);
            if (image == null) {
                return false;
            }

            ByteBuffer buffer = STBImage.stbi_load_from_memory(image, width, height, channels, 4);
            if (buffer == null) {
                return false;
            }
            try {
                if (width[0] <= 0 || height[0] <= 0) return false;
                boolean allowRepeat = fileName.contains("AlphaGrid");
                int effectiveFlags = allowRepeat
                        ? flags
                        : (flags & ~(NanoVG.NVG_IMAGE_REPEATX | NanoVG.NVG_IMAGE_REPEATY));
                int nvgId = NanoVG.nvgCreateImageRGBA(vg, width[0], height[0], effectiveFlags, buffer);
                if (nvgId <= 0) return false;
                imageHashMap.put(fileName, new NVGAsset(nvgId, width[0], height[0]));
                return true;
            } finally {
                STBImage.stbi_image_free(buffer);
            }
        }
        return true;
    }

    /**
     * Loads an assets from resources.
     *
     * @param vg    The NanoVG context.
     * @param image The Image
     * @return Whether the asset was loaded successfully.
     */
    @Override
    public boolean loadImage(long vg, Image image) {
        return loadImage(vg, image.filePath, image.flags, image.getClass());
    }

    @Override
    public boolean loadImage(long vg, Image image, Class<?> clazz) {
        return loadImage(vg, image.filePath, image.flags, clazz);
    }

    /**
     * Loads an assets from resources.
     *
     * @param vg       The NanoVG context.
     * @param fileName The name of the file to load.
     * @return Whether the asset was loaded successfully.
     */
    @Override
    public boolean loadImage(long vg, String fileName, Class<?> clazz) {
        return loadImage(vg, fileName, DEFAULT_FLAGS, clazz);
    }

    /**
     * Loads an SVG from resources.
     *
     * @param vg       The NanoVG context.
     * @param fileName The name of the file to load.
     * @param width    The width of the SVG.
     * @param height   The height of the SVG.
     * @param flags    The image flags
     * @return Whether the SVG was loaded successfully.
     */
    @Override
    public boolean loadSVG(long vg, String fileName, float width, float height, int flags, Class<?> clazz) {
        if (vg <= 0 || fileName == null) return false;
        String name = fileName + "-" + width + "-" + height;
        if (!svgHashMap.containsKey(name)) {
            try {
                InputStream inputStream = clazz != null ? clazz.getResourceAsStream(fileName) : null;
                if (inputStream == null) {
                    inputStream = this.getClass().getResourceAsStream(fileName);
                }
                if (inputStream == null) return false;
                StringBuilder resultStringBuilder = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(inputStream))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        resultStringBuilder.append(line);
                    }
                }
                CharSequence s = resultStringBuilder.toString();
                NSVGImage svg = NanoSVG.nsvgParse(s, "px", 96f);
                if (svg == null) return false;
                long rasterizer = NanoSVG.nsvgCreateRasterizer();

                float rawW = svg.width();
                float rawH = svg.height();
                if (rawW <= 0f) rawW = Math.max(1f, width);
                if (rawH <= 0f) rawH = Math.max(1f, height);
                float scale = Math.max(width / rawW, height / rawH);
                if (scale <= 0f || Float.isNaN(scale) || Float.isInfinite(scale)) scale = 1f;
                int w = Math.max(1, Math.round(rawW * scale));
                int h = Math.max(1, Math.round(rawH * scale));
                int svgFlags = (flags & ~(NanoVG.NVG_IMAGE_REPEATX | NanoVG.NVG_IMAGE_REPEATY)) | NanoVG.NVG_IMAGE_GENERATE_MIPMAPS;

                ByteBuffer image = MemoryUtil.memAlloc(w * h * 4);
                try {
                    NanoSVG.nsvgRasterize(rasterizer, svg, 0, 0, scale, image, w, h, w * 4);
                    int nvgId = NanoVG.nvgCreateImageRGBA(vg, w, h, svgFlags, image);
                    if (nvgId <= 0) return false;
                    svgHashMap.put(name, new NVGAsset(nvgId, w, h));
                } finally {
                    NanoSVG.nsvgDeleteRasterizer(rasterizer);
                    NanoSVG.nsvgDelete(svg);
                    MemoryUtil.memFree(image);
                }
                return true;
            } catch (Exception e) {
                System.err.println("Failed to parse SVG file");
                e.printStackTrace();
                return false;
            }
        }
        return true;
    }

    /**
     * Loads an assets from resources.
     *
     * @param vg     The NanoVG context.
     * @param svg    The SVG
     * @param width  The width of the SVG.
     * @param height The height of the SVG.
     * @return Whether the asset was loaded successfully.
     */
    @Override
    public boolean loadSVG(long vg, SVG svg, float width, float height) {
        return loadSVG(vg, svg.filePath, width, height, svg.flags, svg.getClass());
    }

    @Override
    public boolean loadSVG(long vg, SVG svg, float width, float height, Class<?> clazz) {
        return loadSVG(vg, svg.filePath, width, height, svg.flags, clazz);
    }

    /**
     * Loads an SVG from resources.
     *
     * @param vg       The NanoVG context.
     * @param fileName The name of the file to load.
     * @param width    The width of the SVG.
     * @param height   The height of the SVG.
     * @return Whether the SVG was loaded successfully.
     */
    @Override
    public boolean loadSVG(long vg, String fileName, float width, float height, Class<?> clazz) {
        return loadSVG(vg, fileName, width, height, DEFAULT_FLAGS, clazz);
    }

    /**
     * Get a loaded assets from the cache.
     * <p><b>Requires the assets to have been loaded first.</b></p>
     *
     * @param fileName The name of the file to load.
     * @return The assets
     * @see AssetHelperImpl#loadImage(long, String, Class)
     */
    @Override
    public int getImage(String fileName) {
        return imageHashMap.get(fileName).getImage();
    }

    /**
     * Get a loaded assets from the cache.
     * <p><b>Requires the assets to have been loaded first.</b></p>
     *
     * @param fileName The name of the file to load.
     * @return The image and its data
     * @see AssetHelperImpl#loadImage(long, String, Class)
     */
    @Override
    public NVGAsset getNVGImage(String fileName) {
        return imageHashMap.get(fileName);
    }

    /**
     * Remove an assets from the cache, allowing the assets to be garbage collected.
     * Should be used when the GUI rendering the assets is closed.
     *
     * @param vg       The NanoVG context.
     * @param fileName The name of the file to remove.
     * @see AssetHelperImpl#loadImage(long, String, Class)
     */
    @Override
    public void removeImage(long vg, String fileName) {
        NVGAsset asset = imageHashMap.remove(fileName);
        if (asset != null) {
            NanoVG.nvgDeleteImage(vg, asset.getImage());
        }
    }

    /**
     * Clears all images from the cache, allowing the images cleared to be garbage collected.
     * Should be used when the GUI rendering loaded images are closed.
     *
     * @param vg The NanoVG context.
     */
    @Override
    public void clearImages(long vg) {
        Map<String, NVGAsset> temp = new HashMap<>(imageHashMap);
        imageHashMap.clear();
        for (NVGAsset asset : temp.values()) {
            if (asset != null) {
                NanoVG.nvgDeleteImage(vg, asset.getImage());
            }
        }
    }

    /**
     * Get a loaded SVG from the cache.
     * <p><b>Requires the SVG to have been loaded first.</b></p>
     *
     * @param fileName The name of the file to load.
     * @return The SVG
     * @see AssetHelperImpl#loadSVG(long, String, float, float, Class)
     */
    @Override
    public int getSVG(String fileName, float width, float height) {
        String name = fileName + "-" + width + "-" + height;
        NVGAsset asset = svgHashMap.get(name);
        return asset != null ? asset.getImage() : -1;
    }

    /**
     * Get a loaded assets from the cache.
     * <p><b>Requires the assets to have been loaded first.</b></p>
     *
     * @param fileName The name of the file to load.
     * @return The SVG and its data
     * @see AssetHelperImpl#loadImage(long, String, Class)
     */
    @Override
    public NVGAsset getNVGSVG(String fileName) {
        NVGAsset direct = svgHashMap.get(fileName);
        if (direct != null) return direct;
        String prefix = fileName + "-";
        for (Map.Entry<String, NVGAsset> entry : svgHashMap.entrySet()) {
            if (entry.getKey().startsWith(prefix)) {
                return entry.getValue();
            }
        }
        return null;
    }

    /**
     * Remove an SVG from the cache, allowing the SVG to be garbage collected.
     * Should be used when the GUI rendering the SVG is closed.
     *
     * @param vg       The NanoVG context.
     * @param fileName The name of the file to remove.
     * @see AssetHelperImpl#loadSVG(long, String, float, float, Class)
     */
    @Override
    public void removeSVG(long vg, String fileName, float width, float height) {
        String name = fileName + "-" + width + "-" + height;
        NVGAsset asset = svgHashMap.remove(name);
        if (asset != null) {
            NanoVG.nvgDeleteImage(vg, asset.getImage());
        }
    }

    /**
     * Clears all SVGs from the cache, allowing the SVGs cleared to be garbage collected.
     * Should be used when the GUI rendering loaded SVGs are closed.
     *
     * @param vg The NanoVG context.
     */
    @Override
    public void clearSVGs(long vg) {
        Map<String, NVGAsset> temp = new HashMap<>(svgHashMap);
        svgHashMap.clear();
        for (NVGAsset asset : temp.values()) {
            if (asset != null) {
                NanoVG.nvgDeleteImage(vg, asset.getImage());
            }
        }
    }

    private static final class DynamicMediaEntry {
        final String filePath;
        final long lastModified;
        final int nvgId;
        final int width;
        final int height;
        final java.util.List<ByteBuffer> frameBuffers;
        final java.util.List<Integer> frameDelaysMs;
        int currentFrame = 0;
        long lastFrameSwitchMs = System.currentTimeMillis();
        long lastUsedMs = System.currentTimeMillis();

        DynamicMediaEntry(String filePath, long lastModified, int nvgId, int width, int height,
                          java.util.List<ByteBuffer> frameBuffers, java.util.List<Integer> frameDelaysMs) {
            this.filePath = filePath;
            this.lastModified = lastModified;
            this.nvgId = nvgId;
            this.width = width;
            this.height = height;
            this.frameBuffers = frameBuffers;
            this.frameDelaysMs = frameDelaysMs;
        }

        void freeBuffers() {
            for (ByteBuffer buf : frameBuffers) {
                if (buf != null) {
                    try {
                        MemoryUtil.memFree(buf);
                    } catch (Throwable ignored) {
                    }
                }
            }
            frameBuffers.clear();
        }
    }

    private static final class PendingDecodedMedia {
        final String filePath;
        final long lastModified;
        final int maxDim;
        final RTConfigGifDecoder.DecodedMedia media;

        PendingDecodedMedia(String filePath, long lastModified, int maxDim, RTConfigGifDecoder.DecodedMedia media) {
            this.filePath = filePath;
            this.lastModified = lastModified;
            this.maxDim = maxDim;
            this.media = media;
        }
    }

    private final Map<String, DynamicMediaEntry> dynamicMediaMap = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, PendingDecodedMedia> decodedMediaQueue = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Set<String> inFlightDecodes = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private final java.util.Set<String> invalidatedDynamicKeys = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    private static boolean checkedGl21 = false;
    private static boolean hasGl21 = false;

    private static boolean isOpenGl21OrNewer() {
        if (checkedGl21) return hasGl21;
        try {
            String ver = GL11.glGetString(GL11.GL_VERSION);
            if (ver != null) {
                checkedGl21 = true;
                String trimmed = ver.trim();
                int dot = trimmed.indexOf('.');
                if (dot > 0 && dot + 1 < trimmed.length()) {
                    int major = Integer.parseInt(trimmed.substring(0, dot));
                    int endMinor = dot + 1;
                    while (endMinor < trimmed.length() && Character.isDigit(trimmed.charAt(endMinor))) {
                        endMinor++;
                    }
                    int minor = endMinor > dot + 1 ? Integer.parseInt(trimmed.substring(dot + 1, endMinor)) : 0;
                    hasGl21 = (major > 2) || (major == 2 && minor >= 1);
                }
            }
        } catch (Throwable ignored) {
            hasGl21 = false;
        }
        return hasGl21;
    }

    private static int unbindUnpackPboSafe() {
        try {
            if (isOpenGl21OrNewer()) {
                int prev = GL11.glGetInteger(0x88EF); // GL_PIXEL_UNPACK_BUFFER_BINDING
                if (prev != 0) {
                    org.lwjgl.opengl.GL15.glBindBuffer(0x88EC, 0); // GL_PIXEL_UNPACK_BUFFER
                }
                return prev;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private static void restoreUnpackPboSafe(int prevPbo) {
        if (prevPbo == 0) return;
        try {
            if (isOpenGl21OrNewer()) {
                org.lwjgl.opengl.GL15.glBindBuffer(0x88EC, prevPbo);
            }
        } catch (Throwable ignored) {
        }
    }

    private static int createNvgImageSafe(long vg, int width, int height, ByteBuffer rgba) {
        int prevActiveTex = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int prevTex2D = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int prevRowLen = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int prevSkipPix = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        int prevSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int prevAlign = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int prevPbo = unbindUnpackPboSafe();
        try {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            rgba.rewind();
            // Do NOT use NVG_IMAGE_GENERATE_MIPMAPS on NPOT local screenshots/media (breaks on GL2 drivers)
            return NanoVG.nvgCreateImageRGBA(vg, width, height, 0, rgba);
        } finally {
            restoreUnpackPboSafe(prevPbo);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, prevRowLen);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, prevSkipPix);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, prevSkipRows);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, prevAlign);
            GL13.glActiveTexture(prevActiveTex);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex2D);
        }
    }

    private static void updateNvgImageSafe(long vg, int imageId, ByteBuffer rgba) {
        int prevActiveTex = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int prevTex2D = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int prevRowLen = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int prevSkipPix = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        int prevSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int prevAlign = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int prevPbo = unbindUnpackPboSafe();
        try {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            rgba.rewind();
            NanoVG.nvgUpdateImage(vg, imageId, rgba);
        } finally {
            restoreUnpackPboSafe(prevPbo);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, prevRowLen);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, prevSkipPix);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, prevSkipRows);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, prevAlign);
            GL13.glActiveTexture(prevActiveTex);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex2D);
        }
    }

    private void scheduleDecodeIfNeeded(String cacheKey, java.io.File file, long mtime, int maxDim) {
        String jobKey = cacheKey + "|" + file.getAbsolutePath() + "|" + mtime + "|" + maxDim;
        if (inFlightDecodes.add(jobKey)) {
            final String path = file.getAbsolutePath();
            asyncMediaExecutor.submit(() -> {
                try {
                    RTConfigGifDecoder.DecodedMedia decoded = RTConfigGifDecoder.decodeFile(file, maxDim);
                    decodedMediaQueue.put(cacheKey, new PendingDecodedMedia(path, mtime, maxDim, decoded));
                } catch (Throwable t) {
                    decodedMediaQueue.put(cacheKey, new PendingDecodedMedia(path, mtime, maxDim, null));
                } finally {
                    inFlightDecodes.remove(jobKey);
                }
            });
        }
    }

    @Override
    public synchronized void prequeueFileMedia(String cacheKey, String filePath, int maxDim) {
        if (cacheKey == null || filePath == null || filePath.trim().isEmpty()) return;
        java.io.File file = new java.io.File(filePath);
        if (!file.isFile() || file.length() <= 0L) return;
        long mtime = file.lastModified();
        String abs = file.getAbsolutePath();
        String failKey = cacheKey + "|" + abs + "|" + mtime;

        if (!invalidatedDynamicKeys.contains(cacheKey)) {
            Long failedAt = failedDynamicMedia.get(failKey);
            if (failedAt != null && System.currentTimeMillis() - failedAt.longValue() < 2500L) {
                return;
            }
            DynamicMediaEntry existing = dynamicMediaMap.get(cacheKey);
            if (existing != null && abs.equals(existing.filePath) && existing.lastModified == mtime && existing.nvgId > 0) {
                existing.lastUsedMs = System.currentTimeMillis();
                return;
            }
            PendingDecodedMedia ready = decodedMediaQueue.get(cacheKey);
            if (ready != null && abs.equals(ready.filePath) && ready.lastModified == mtime && ready.maxDim == maxDim) {
                return;
            }
        }
        scheduleDecodeIfNeeded(cacheKey, file, mtime, maxDim);
    }

    @Override
    public synchronized void flushPendingFileMedia(long vg) {
        if (vg <= 0) return;
        if (!decodedMediaQueue.isEmpty()) {
            java.util.Iterator<Map.Entry<String, PendingDecodedMedia>> it = decodedMediaQueue.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<String, PendingDecodedMedia> entry = it.next();
                String cacheKey = entry.getKey();
                PendingDecodedMedia ready = entry.getValue();
                it.remove();
                if (ready == null) continue;
                invalidatedDynamicKeys.remove(cacheKey);
                String failKey = cacheKey + "|" + ready.filePath + "|" + ready.lastModified;
                removeDynamicImage(vg, cacheKey);
                RTConfigGifDecoder.DecodedMedia media = ready.media;
                if (media == null || media.frames.isEmpty() || media.width <= 0 || media.height <= 0) {
                    failedDynamicMedia.put(failKey, System.currentTimeMillis());
                    continue;
                }
                uploadDecodedMedia(vg, cacheKey, ready.filePath, ready.lastModified, failKey, media);
            }
        }
        // Evict stale dynamic textures if cache grows above 48 entries to conserve VRAM
        if (dynamicMediaMap.size() > 48) {
            String oldestKey = null;
            long oldestTs = Long.MAX_VALUE;
            for (Map.Entry<String, DynamicMediaEntry> e : dynamicMediaMap.entrySet()) {
                if (e.getValue() != null && e.getValue().lastUsedMs < oldestTs) {
                    oldestTs = e.getValue().lastUsedMs;
                    oldestKey = e.getKey();
                }
            }
            if (oldestKey != null) {
                removeDynamicImage(vg, oldestKey);
            }
        }
    }

    @Override
    public synchronized boolean loadFileMedia(long vg, String cacheKey, String filePath, int maxDim) {
        if (vg <= 0 || cacheKey == null || filePath == null || filePath.trim().isEmpty()) return false;
        java.io.File file = new java.io.File(filePath);
        if (!file.isFile() || file.length() <= 0L) return false;
        String abs = file.getAbsolutePath();
        long mtime = file.lastModified();
        String failKey = cacheKey + "|" + abs + "|" + mtime;

        boolean forceReload = invalidatedDynamicKeys.remove(cacheKey);
        if (forceReload) {
            failedDynamicMedia.remove(failKey);
            decodedMediaQueue.remove(cacheKey);
        } else {
            Long failedAt = failedDynamicMedia.get(failKey);
            if (failedAt != null) {
                if (System.currentTimeMillis() - failedAt.longValue() < 2500L) {
                    return false;
                }
                failedDynamicMedia.remove(failKey);
            }
        }

        DynamicMediaEntry existing = dynamicMediaMap.get(cacheKey);
        if (existing != null) {
            if (!forceReload && (abs.equals(existing.filePath) || filePath.equals(existing.filePath)) && existing.lastModified == mtime) {
                existing.lastUsedMs = System.currentTimeMillis();
                return existing.nvgId > 0;
            }
            removeDynamicImage(vg, cacheKey);
        }

        PendingDecodedMedia ready = decodedMediaQueue.get(cacheKey);
        if (ready != null && (abs.equals(ready.filePath) || filePath.equals(ready.filePath)) && ready.lastModified == mtime && ready.maxDim == maxDim) {
            decodedMediaQueue.remove(cacheKey);
            RTConfigGifDecoder.DecodedMedia media = ready.media;
            if (media == null || media.frames.isEmpty() || media.width <= 0 || media.height <= 0) {
                failedDynamicMedia.put(failKey, System.currentTimeMillis());
                return false;
            }
            return uploadDecodedMedia(vg, cacheKey, abs, mtime, failKey, media);
        }

        scheduleDecodeIfNeeded(cacheKey, file, mtime, maxDim);
        return false;
    }

    private boolean uploadDecodedMedia(long vg, String cacheKey, String filePath, long mtime, String failKey, RTConfigGifDecoder.DecodedMedia media) {
        java.util.List<ByteBuffer> buffers = new java.util.ArrayList<>(media.frames.size());
        java.util.List<Integer> delays = new java.util.ArrayList<>(media.frames.size());
        try {
            for (RTConfigGifDecoder.DecodedFrame frame : media.frames) {
                ByteBuffer buf = MemoryUtil.memAlloc(frame.width * frame.height * 4);
                for (int px : frame.argbPixels) {
                    buf.put((byte) ((px >>> 16) & 0xFF));
                    buf.put((byte) ((px >>> 8) & 0xFF));
                    buf.put((byte) (px & 0xFF));
                    buf.put((byte) ((px >>> 24) & 0xFF));
                }
                buf.flip();
                buffers.add(buf);
                delays.add(frame.delayMs);
            }
            ByteBuffer firstBuf = buffers.get(0);
            int nvgId = createNvgImageSafe(vg, media.width, media.height, firstBuf);
            if (nvgId <= 0) {
                for (ByteBuffer b : buffers) MemoryUtil.memFree(b);
                failedDynamicMedia.put(failKey, System.currentTimeMillis());
                return false;
            }
            if (buffers.size() == 1) {
                MemoryUtil.memFree(firstBuf);
                buffers.clear();
            }
            failedDynamicMedia.remove(failKey);
            dynamicMediaMap.put(cacheKey, new DynamicMediaEntry(filePath, mtime, nvgId, media.width, media.height, buffers, delays));
            return true;
        } catch (Throwable t) {
            for (ByteBuffer b : buffers) {
                try {
                    MemoryUtil.memFree(b);
                } catch (Throwable ignored) {
                }
            }
            failedDynamicMedia.put(failKey, System.currentTimeMillis());
            return false;
        }
    }

    @Override
    public synchronized int getDynamicImage(long vg, String cacheKey) {
        if (vg <= 0 || cacheKey == null) return -1;
        DynamicMediaEntry entry = dynamicMediaMap.get(cacheKey);
        if (entry == null) return -1;
        entry.lastUsedMs = System.currentTimeMillis();
        if (entry.frameBuffers.size() > 1) {
            long now = System.currentTimeMillis();
            int delay = entry.frameDelaysMs.get(entry.currentFrame);
            if (now - entry.lastFrameSwitchMs >= delay) {
                entry.currentFrame = (entry.currentFrame + 1) % entry.frameBuffers.size();
                entry.lastFrameSwitchMs = now;
                ByteBuffer next = entry.frameBuffers.get(entry.currentFrame);
                if (next != null) {
                    updateNvgImageSafe(vg, entry.nvgId, next);
                }
            }
        }
        return entry.nvgId;
    }

    @Override
    public synchronized int[] getDynamicImageSize(String cacheKey) {
        if (cacheKey == null) return null;
        DynamicMediaEntry entry = dynamicMediaMap.get(cacheKey);
        if (entry == null) return null;
        return new int[]{entry.width, entry.height};
    }

    @Override
    public synchronized void removeDynamicImage(long vg, String cacheKey) {
        if (cacheKey == null) return;
        invalidatedDynamicKeys.remove(cacheKey);
        DynamicMediaEntry existing = dynamicMediaMap.remove(cacheKey);
        if (existing != null) {
            if (vg > 0 && existing.nvgId > 0) {
                try {
                    NanoVG.nvgDeleteImage(vg, existing.nvgId);
                } catch (Throwable ignored) {
                }
            }
            existing.freeBuffers();
        }
    }

    @Override
    public void invalidateDynamicImage(String cacheKey) {
        if (cacheKey != null && !cacheKey.isEmpty()) {
            invalidatedDynamicKeys.add(cacheKey);
        }
    }
}
