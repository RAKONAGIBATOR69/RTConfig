package cc.polyfrost.oneconfig.internal.renderer;

import org.lwjgl.BufferUtils;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Pure-JDK + LWJGL2-safe image and animated GIF frame decoder producing RGBA ByteBuffers
 * suitable for NanoVG nvgCreateImageRGBA / nvgUpdateImage and OpenGL textures.
 */
public final class RTConfigGifDecoder {

    public static final class DecodedFrame {
        public final int width;
        public final int height;
        public final int delayMs;
        public final int[] argbPixels;

        public DecodedFrame(int width, int height, int delayMs, int[] argbPixels) {
            this.width = width;
            this.height = height;
            this.delayMs = Math.max(20, delayMs);
            this.argbPixels = argbPixels;
        }

        public ByteBuffer toRgbaDirectBuffer() {
            ByteBuffer buf = BufferUtils.createByteBuffer(width * height * 4);
            for (int i = 0; i < argbPixels.length; i++) {
                int argb = argbPixels[i];
                buf.put((byte) ((argb >>> 16) & 0xFF));
                buf.put((byte) ((argb >>> 8) & 0xFF));
                buf.put((byte) (argb & 0xFF));
                buf.put((byte) ((argb >>> 24) & 0xFF));
            }
            buf.flip();
            return buf;
        }
    }

    public static final class DecodedMedia {
        public final int width;
        public final int height;
        public final boolean animated;
        public final List<DecodedFrame> frames;

        public DecodedMedia(int width, int height, List<DecodedFrame> frames) {
            this.width = width;
            this.height = height;
            this.animated = frames.size() > 1;
            this.frames = frames;
        }
    }

    private RTConfigGifDecoder() {
    }

    public static DecodedMedia decodeFile(File file, int maxDim) {
        if (file == null || !file.isFile()) return null;
        String lower = file.getName().toLowerCase(Locale.ENGLISH);
        if (lower.endsWith(".gif")) {
            DecodedMedia gif = decodeGif(file, maxDim);
            if (gif != null && !gif.frames.isEmpty()) {
                return gif;
            }
        }
        try {
            BufferedImage img = ImageIO.read(file);
            if (img != null) {
                return mediaFromBufferedImage(img, maxDim);
            }
        } catch (Throwable ignored) {
        }
        if (lower.endsWith(".tga")) {
            return decodeTgaFallback(file, maxDim);
        }
        return null;
    }

    private static DecodedMedia mediaFromBufferedImage(BufferedImage img, int maxDim) {
        if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) return null;
        BufferedImage scaled = scaleIfNeeded(img, maxDim);
        int w = scaled.getWidth();
        int h = scaled.getHeight();
        int[] argb = scaled.getRGB(0, 0, w, h, null, 0, w);
        List<DecodedFrame> frames = new ArrayList<>(1);
        frames.add(new DecodedFrame(w, h, 1000, argb));
        return new DecodedMedia(w, h, frames);
    }

    private static DecodedMedia decodeTgaFallback(File file, int maxDim) {
        try {
            byte[] data = Files.readAllBytes(file.toPath());
            if (data == null || data.length < 18) return null;
            int idLen = data[0] & 0xFF;
            int colorMapType = data[1] & 0xFF;
            int imageType = data[2] & 0xFF;
            if (colorMapType != 0 || (imageType != 2 && imageType != 10)) return null;
            int w = (data[12] & 0xFF) | ((data[13] & 0xFF) << 8);
            int h = (data[14] & 0xFF) | ((data[15] & 0xFF) << 8);
            int bpp = data[16] & 0xFF;
            int desc = data[17] & 0xFF;
            if (w <= 0 || h <= 0 || w > 8192 || h > 8192 || (bpp != 24 && bpp != 32)) return null;

            int bytesPerPx = bpp / 8;
            int pos = 18 + idLen;
            int total = w * h;
            int[] argb = new int[total];
            boolean topDown = (desc & 0x20) != 0;

            int idx = 0;
            if (imageType == 2) {
                if (pos + total * bytesPerPx > data.length) return null;
                for (int y = 0; y < h; y++) {
                    int row = topDown ? y : (h - 1 - y);
                    for (int x = 0; x < w; x++) {
                        int b = data[pos++] & 0xFF;
                        int g = data[pos++] & 0xFF;
                        int r = data[pos++] & 0xFF;
                        int a = (bytesPerPx == 4) ? (data[pos++] & 0xFF) : 0xFF;
                        argb[row * w + x] = (a << 24) | (r << 16) | (g << 8) | b;
                    }
                }
            } else {
                while (idx < total && pos < data.length) {
                    int header = data[pos++] & 0xFF;
                    int count = (header & 0x7F) + 1;
                    if ((header & 0x80) != 0) {
                        if (pos + bytesPerPx > data.length) break;
                        int b = data[pos++] & 0xFF;
                        int g = data[pos++] & 0xFF;
                        int r = data[pos++] & 0xFF;
                        int a = (bytesPerPx == 4) ? (data[pos++] & 0xFF) : 0xFF;
                        int px = (a << 24) | (r << 16) | (g << 8) | b;
                        for (int k = 0; k < count && idx < total; k++, idx++) {
                            int y = idx / w;
                            int x = idx % w;
                            int row = topDown ? y : (h - 1 - y);
                            argb[row * w + x] = px;
                        }
                    } else {
                        for (int k = 0; k < count && idx < total && pos + bytesPerPx <= data.length; k++, idx++) {
                            int b = data[pos++] & 0xFF;
                            int g = data[pos++] & 0xFF;
                            int r = data[pos++] & 0xFF;
                            int a = (bytesPerPx == 4) ? (data[pos++] & 0xFF) : 0xFF;
                            int y = idx / w;
                            int x = idx % w;
                            int row = topDown ? y : (h - 1 - y);
                            argb[row * w + x] = (a << 24) | (r << 16) | (g << 8) | b;
                        }
                    }
                }
            }

            if (maxDim > 0 && (w > maxDim || h > maxDim)) {
                BufferedImage tmp = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                tmp.setRGB(0, 0, w, h, argb, 0, w);
                return mediaFromBufferedImage(tmp, maxDim);
            }
            List<DecodedFrame> frames = new ArrayList<>(1);
            frames.add(new DecodedFrame(w, h, 1000, argb));
            return new DecodedMedia(w, h, frames);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static DecodedMedia decodeGif(File file, int maxDim) {
        ImageInputStream stream = null;
        ImageReader reader = null;
        try {
            stream = ImageIO.createImageInputStream(file);
            if (stream == null) return null;
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
            if (!readers.hasNext()) return null;
            reader = readers.next();
            reader.setInput(stream, false);

            int numFrames = reader.getNumImages(true);
            if (numFrames <= 0) return null;
            // Cap ultra-long GIFs cleanly to protect GPU/heap memory
            int maxFrames = Math.min(numFrames, 120);

            int logicalW = 0;
            int logicalH = 0;
            try {
                IIOMetadata streamMeta = reader.getStreamMetadata();
                if (streamMeta != null) {
                    IIOMetadataNode root = (IIOMetadataNode) streamMeta.getAsTree("javax_imageio_gif_stream_1.0");
                    IIOMetadataNode lsd = findNode(root, "LogicalScreenDescriptor");
                    if (lsd != null) {
                        logicalW = parseIntAttr(lsd, "logicalScreenWidth", 0);
                        logicalH = parseIntAttr(lsd, "logicalScreenHeight", 0);
                    }
                }
            } catch (Throwable ignored) {
            }

            BufferedImage first = reader.read(0);
            if (logicalW <= 0) logicalW = first.getWidth();
            if (logicalH <= 0) logicalH = first.getHeight();

            BufferedImage master = new BufferedImage(logicalW, logicalH, BufferedImage.TYPE_INT_ARGB);
            Graphics2D mg = master.createGraphics();
            mg.setBackground(new Color(0, 0, 0, 0));

            List<DecodedFrame> frames = new ArrayList<>(maxFrames);
            BufferedImage previousSnapshot = null;

            for (int i = 0; i < maxFrames; i++) {
                BufferedImage raw = (i == 0) ? first : reader.read(i);
                if (raw == null) continue;

                int x = 0;
                int y = 0;
                int delayMs = 80;
                String disposal = "none";

                try {
                    IIOMetadata meta = reader.getImageMetadata(i);
                    if (meta != null) {
                        IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree("javax_imageio_gif_image_1.0");
                        IIOMetadataNode imgDesc = findNode(root, "ImageDescriptor");
                        if (imgDesc != null) {
                            x = parseIntAttr(imgDesc, "imageLeftPosition", 0);
                            y = parseIntAttr(imgDesc, "imageTopPosition", 0);
                        }
                        IIOMetadataNode gce = findNode(root, "GraphicControlExtension");
                        if (gce != null) {
                            int delayCs = parseIntAttr(gce, "delayTime", 8);
                            delayMs = delayCs <= 1 ? 80 : delayCs * 10;
                            String d = gce.getAttribute("disposalMethod");
                            if (d != null && !d.isEmpty()) disposal = d;
                        }
                    }
                } catch (Throwable ignored) {
                }

                if ("restoreToPrevious".equalsIgnoreCase(disposal)) {
                    previousSnapshot = copyImage(master);
                }

                mg.setComposite(AlphaComposite.SrcOver);
                mg.drawImage(raw, x, y, null);

                BufferedImage out = scaleIfNeeded(master, maxDim);
                int ow = out.getWidth();
                int oh = out.getHeight();
                int[] argb = out.getRGB(0, 0, ow, oh, null, 0, ow);
                frames.add(new DecodedFrame(ow, oh, delayMs, argb));

                if ("restoreToBackgroundColor".equalsIgnoreCase(disposal)) {
                    mg.setComposite(AlphaComposite.Clear);
                    mg.fillRect(x, y, raw.getWidth(), raw.getHeight());
                } else if ("restoreToPrevious".equalsIgnoreCase(disposal) && previousSnapshot != null) {
                    mg.setComposite(AlphaComposite.Src);
                    mg.drawImage(previousSnapshot, 0, 0, null);
                }
            }
            mg.dispose();
            if (frames.isEmpty()) return null;
            return new DecodedMedia(frames.get(0).width, frames.get(0).height, frames);
        } catch (Throwable t) {
            return null;
        } finally {
            if (reader != null) {
                try {
                    reader.dispose();
                } catch (Throwable ignored) {
                }
            }
            if (stream != null) {
                try {
                    stream.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static BufferedImage scaleIfNeeded(BufferedImage src, int maxDim) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (maxDim > 0 && (w > maxDim || h > maxDim)) {
            float ratio = Math.min((float) maxDim / w, (float) maxDim / h);
            int nw = Math.max(1, Math.round(w * ratio));
            int nh = Math.max(1, Math.round(h * ratio));
            BufferedImage dst = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = dst.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(src, 0, 0, nw, nh, null);
            g.dispose();
            return dst;
        }
        if (src.getType() == BufferedImage.TYPE_INT_ARGB) {
            return src;
        }
        BufferedImage argb = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = argb.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return argb;
    }

    private static BufferedImage copyImage(BufferedImage src) {
        BufferedImage copy = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = copy.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return copy;
    }

    private static IIOMetadataNode findNode(IIOMetadataNode root, String name) {
        if (root == null) return null;
        for (int i = 0; i < root.getLength(); i++) {
            if (root.item(i).getNodeName().equalsIgnoreCase(name)) {
                return (IIOMetadataNode) root.item(i);
            }
        }
        return null;
    }

    private static int parseIntAttr(IIOMetadataNode node, String attr, int fallback) {
        try {
            String val = node.getAttribute(attr);
            if (val != null && !val.isEmpty()) return Integer.parseInt(val);
        } catch (Throwable ignored) {
        }
        return fallback;
    }
}
