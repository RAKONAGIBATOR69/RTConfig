package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * Global HD Vector Font renderer for Minecraft FontRenderer (1.8.9 Forge).
 * Renders the selected Main Menu font globally (1 = Serif, 2 = Sharp, 3 = Clean)
 * into a 4x oversampled GL_LINEAR 1024x1024 GPU atlas with Russian Cyrillic fallback and pre-baked glyphs.
 */
public final class RTConfigVectorFont {

    private static final int ATLAS_SIZE = 1024;
    private static final int CELL_SIZE = 36;
    private static final int COLS = ATLAS_SIZE / CELL_SIZE; // 28 x 28 = 784 slots
    private static final int MAX_SLOTS = COLS * COLS;
    private static final float OVERSAMPLE = 4.0f;
    private static final int PAD_X = 3;
    private static final int BASELINE_Y = 26;

    private static final class VectorGlyph {
        final float quadW;
        final float advance;
        final float u0;
        final float v0;
        final float u1;
        final float v1;
        final float leftOffset;

        VectorGlyph(int slot, int cellDrawW, float advance, float leftOffset) {
            this.quadW = cellDrawW / OVERSAMPLE;
            this.advance = advance;
            this.leftOffset = leftOffset;
            int col = slot % COLS;
            int row = slot / COLS;
            int px = col * CELL_SIZE;
            int py = row * CELL_SIZE;
            this.u0 = (float) px / (float) ATLAS_SIZE;
            this.v0 = (float) py / (float) ATLAS_SIZE;
            this.u1 = (float) (px + cellDrawW) / (float) ATLAS_SIZE;
            this.v1 = (float) (py + CELL_SIZE) / (float) ATLAS_SIZE;
        }
    }

    private static final VectorGlyph[] GLYPHS = new VectorGlyph[65536];
    private static final boolean[] FAILED = new boolean[65536];
    private static int nextSlot = 0;

    private static int atlasTexId = 0;
    private static volatile boolean atlasReady = false;
    private static volatile int loadedEngineId = -1;
    private static Font primaryFont;
    private static Font fallbackFont;
    private static Font sansFallbackFont;
    private static FontMetrics primaryMetrics;
    private static FontMetrics fallbackMetrics;
    private static FontMetrics sansMetrics;

    private static final BufferedImage SCRATCH_IMG = new BufferedImage(CELL_SIZE, CELL_SIZE, BufferedImage.TYPE_INT_ARGB);
    private static final int[] SCRATCH_PIXELS = ((DataBufferInt) SCRATCH_IMG.getRaster().getDataBuffer()).getData();
    private static final Graphics2D SCRATCH_G2 = createScratchGraphics();
    private static final ByteBuffer CELL_UPLOAD_BUF = BufferUtils.createByteBuffer(CELL_SIZE * CELL_SIZE * 4);
    private static final float CELL_HEIGHT_UNITS = CELL_SIZE / OVERSAMPLE;
    private static final float PAD_X_UNITS = PAD_X / OVERSAMPLE;

    static {
        initFallbacks();
        reloadEngine(RTConfigInterfaceConfig.getActiveFontEngine());
    }

    private RTConfigVectorFont() {
    }

    private static Graphics2D createScratchGraphics() {
        Graphics2D g2 = SCRATCH_IMG.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        return g2;
    }

    public static boolean isActive() {
        return RTConfigInterfaceConfig.getActiveFontEngine() > 0;
    }

    private static void initFallbacks() {
        Font medium = loadFontResource("/assets/oneconfig/font/Medium.otf", 26.5f);
        if (medium == null) {
            medium = loadFontResource("/assets/oneconfig/font/Regular.otf", 26.5f);
        }
        sansFallbackFont = new Font("SansSerif", Font.PLAIN, 26);
        fallbackFont = medium != null ? medium : sansFallbackFont;
        fallbackMetrics = SCRATCH_G2.getFontMetrics(fallbackFont);
        sansMetrics = SCRATCH_G2.getFontMetrics(sansFallbackFont);
    }

    private static Font loadFontResource(String path, float ptSize) {
        try (InputStream is = RTConfigVectorFont.class.getResourceAsStream(path)) {
            if (is != null) {
                return Font.createFont(Font.TRUETYPE_FONT, is).deriveFont(Font.PLAIN, ptSize);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static synchronized void reloadEngine(int engineId) {
        loadedEngineId = engineId;
        if (fallbackFont == null || sansFallbackFont == null) {
            initFallbacks();
        }
        Font loaded;
        switch (engineId) {
            case 1: // Serif (Main Menu HeroDisplay)
                loaded = loadFontResource("/assets/oneconfig/font/HeroDisplay.ttf", 25.0f);
                break;
            case 2: // Sharp (Main Menu HeroCyber)
                loaded = loadFontResource("/assets/oneconfig/font/HeroCyber.ttf", 24.0f);
                break;
            case 3: // Clean (Main Menu Inter Medium)
            default:
                loaded = loadFontResource("/assets/oneconfig/font/Medium.otf", 27.0f);
                if (loaded == null) {
                    loaded = loadFontResource("/assets/oneconfig/font/Regular.otf", 27.0f);
                }
                break;
        }
        primaryFont = loaded != null ? loaded : fallbackFont;
        primaryMetrics = SCRATCH_G2.getFontMetrics(primaryFont);
        java.util.Arrays.fill(GLYPHS, null);
        java.util.Arrays.fill(FAILED, false);
        nextSlot = 0;
        atlasReady = false;
    }

    private static VectorGlyph lookupGlyphFast(char ch) {
        int desiredEngine = RTConfigInterfaceConfig.getActiveFontEngine();
        if (desiredEngine <= 0) return null;
        if (desiredEngine == loadedEngineId && atlasReady) {
            VectorGlyph fast = GLYPHS[ch];
            if (fast != null) return fast;
            if (FAILED[ch]) return null;
        }
        return getOrBakeGlyph(ch, desiredEngine);
    }

    public static int getCharAdvanceInt(char ch) {
        if (ch == ' ' || ch == '\u00A0') return 4;
        if (ch < 32 || ch == '\u00a7') return 0;
        VectorGlyph g = lookupGlyphFast(ch);
        return g != null ? Math.max(1, Math.round(g.advance)) : 5;
    }

    public static float getCharAdvanceFloat(char ch) {
        if (ch == ' ' || ch == '\u00A0') return 3.6f;
        if (ch < 32 || ch == '\u00a7') return 0.0f;
        VectorGlyph g = lookupGlyphFast(ch);
        return g != null ? g.advance : 0.0f;
    }

    public static int getStringWidth(String text) {
        if (text == null || text.isEmpty()) return 0;
        int desiredEngine = RTConfigInterfaceConfig.getActiveFontEngine();
        if (desiredEngine <= 0) return 0;
        float width = 0f;
        boolean bold = false;
        int len = text.length();
        boolean cacheHot = (desiredEngine == loadedEngineId && atlasReady);
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (c == '\u00a7' && i + 1 < len) {
                char code = Character.toLowerCase(text.charAt(++i));
                if ((code >= '0' && code <= '9') || (code >= 'a' && code <= 'f') || code == 'r') {
                    bold = false;
                } else if (code == 'l') {
                    bold = true;
                }
                continue;
            }
            float adv;
            if (c == ' ' || c == '\u00A0') {
                adv = 3.6f;
            } else if (c < 32) {
                adv = 0.0f;
            } else {
                VectorGlyph g = cacheHot ? GLYPHS[c] : null;
                if (g == null && !(cacheHot && FAILED[c])) {
                    g = getOrBakeGlyph(c, desiredEngine);
                    cacheHot = (desiredEngine == loadedEngineId && atlasReady);
                }
                adv = g != null ? g.advance : 0.0f;
            }
            width += adv;
            if (bold && adv > 0f) {
                width += 1.0f;
            }
        }
        return Math.round(width);
    }

    public static float renderChar(char ch, boolean italic, float posX, float posY) {
        if (ch == ' ' || ch == '\u00A0') {
            return 3.6f;
        }
        if (ch < 32) {
            return 0.0f;
        }
        VectorGlyph g = lookupGlyphFast(ch);
        if (g == null || atlasTexId == 0) {
            return -1.0f;
        }

        GlStateManager.bindTexture(atlasTexId);

        float skew = italic ? 1.15f : 0.0f;
        float x0 = posX - g.leftOffset;
        float x1 = x0 + g.quadW;
        float y0 = posY - 1.0f;
        float y1 = y0 + CELL_HEIGHT_UNITS;

        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(g.u0, g.v1);
        GL11.glVertex3f(x0 - skew, y1, 0.0f);
        GL11.glTexCoord2f(g.u1, g.v1);
        GL11.glVertex3f(x1 - skew, y1, 0.0f);
        GL11.glTexCoord2f(g.u1, g.v0);
        GL11.glVertex3f(x1 + skew, y0, 0.0f);
        GL11.glTexCoord2f(g.u0, g.v0);
        GL11.glVertex3f(x0 + skew, y0, 0.0f);
        GL11.glEnd();

        return g.advance;
    }

    private static synchronized VectorGlyph getOrBakeGlyph(char ch, int desiredEngine) {
        if (desiredEngine <= 0) return null;
        if (desiredEngine != loadedEngineId) {
            reloadEngine(desiredEngine);
        }

        VectorGlyph cached = GLYPHS[ch];
        if (cached != null) return cached;
        if (FAILED[ch]) return null;

        ensureAtlas();
        if (atlasTexId == 0) return null;

        cached = GLYPHS[ch];
        if (cached != null) return cached;

        return bakeAndUploadGlyph(ch);
    }

    private static VectorGlyph bakeAndUploadGlyph(char ch) {
        if (nextSlot >= MAX_SLOTS) {
            return null;
        }
        try {
            Font fontToUse;
            FontMetrics fm;
            if (primaryFont != null && primaryFont.canDisplay(ch)) {
                fontToUse = primaryFont;
                fm = primaryMetrics;
            } else if (fallbackFont != null && fallbackFont.canDisplay(ch)) {
                fontToUse = fallbackFont;
                fm = fallbackMetrics;
            } else {
                fontToUse = sansFallbackFont;
                fm = sansMetrics;
            }

            java.util.Arrays.fill(SCRATCH_PIXELS, 0);
            SCRATCH_G2.setFont(fontToUse);
            if (fm == null) {
                fm = SCRATCH_G2.getFontMetrics();
            }
            String s = String.valueOf(ch);
            float rawAdvPx = (float) fm.getStringBounds(s, SCRATCH_G2).getWidth();
            if (rawAdvPx <= 0.5f) {
                rawAdvPx = fm.charWidth(ch);
            }
            if (rawAdvPx <= 0.5f) {
                rawAdvPx = 12.0f;
            }
            int drawW = Math.max(8, Math.min(CELL_SIZE, (int) Math.ceil(rawAdvPx) + PAD_X * 2));
            SCRATCH_G2.setColor(Color.WHITE);
            SCRATCH_G2.drawString(s, PAD_X, BASELINE_Y);

            int slot = nextSlot++;
            int col = slot % COLS;
            int row = slot / COLS;
            uploadCell(col * CELL_SIZE, row * CELL_SIZE, drawW);

            float adv = Math.max(1.5f, rawAdvPx / OVERSAMPLE);
            VectorGlyph vg = new VectorGlyph(slot, drawW, adv, PAD_X_UNITS);
            GLYPHS[ch] = vg;
            return vg;
        } catch (Throwable ignored) {
            FAILED[ch] = true;
            return null;
        }
    }

    private static void uploadCell(int dstX, int dstY, int w) {
        int prevAlign = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int prevRow = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int prevSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int prevSkipPx = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        try {
            CELL_UPLOAD_BUF.clear();
            for (int y = 0; y < CELL_SIZE; y++) {
                int rowOff = y * CELL_SIZE;
                for (int x = 0; x < w; x++) {
                    int a = (SCRATCH_PIXELS[rowOff + x] >>> 24) & 0xFF;
                    CELL_UPLOAD_BUF.put((byte) 0xFF);
                    CELL_UPLOAD_BUF.put((byte) 0xFF);
                    CELL_UPLOAD_BUF.put((byte) 0xFF);
                    CELL_UPLOAD_BUF.put((byte) a);
                }
            }
            CELL_UPLOAD_BUF.flip();

            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(atlasTexId);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);

            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, dstX, dstY, w, CELL_SIZE,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, CELL_UPLOAD_BUF);
        } catch (Throwable ignored) {
        } finally {
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, prevAlign);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, prevRow);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, prevSkipRows);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, prevSkipPx);
        }
    }

    private static void prebakeCommonGlyphs() {
        for (char c = 33; c <= 126; c++) {
            bakeAndUploadGlyph(c);
        }
        bakeAndUploadGlyph('\u0401'); // Ё
        bakeAndUploadGlyph('\u0451'); // ё
        for (char c = '\u0410'; c <= '\u044F'; c++) { // А..Я, а..я
            bakeAndUploadGlyph(c);
        }
    }

    private static void ensureAtlas() {
        if (atlasReady && atlasTexId != 0) return;
        atlasReady = true;
        int prevAlign = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int prevRow = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int prevSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int prevSkipPx = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        try {
            ByteBuffer empty = BufferUtils.createByteBuffer(ATLAS_SIZE * ATLAS_SIZE * 4);
            if (atlasTexId == 0) {
                atlasTexId = GL11.glGenTextures();
            }
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(atlasTexId);

            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);

            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);

            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, ATLAS_SIZE, ATLAS_SIZE, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, empty);

            prebakeCommonGlyphs();
            GlStateManager.bindTexture(0);
        } catch (Throwable ignored) {
            atlasTexId = 0;
        } finally {
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, prevAlign);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, prevRow);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, prevSkipRows);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, prevSkipPx);
        }
    }
}
