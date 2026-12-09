package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * Modern Mojangles (Minecraft 1.13 - 1.21) pixel font renderer with full English (ASCII)
 * and Russian (Cyrillic A-Ya / Yo) support for Minecraft 1.8.9 Forge FontRenderer.
 */
public final class RTConfigMojanglesFont {

    private static final int ATLAS_SIZE = 256;
    private static final int CELL_SIZE = 16;
    private static final int COLS = ATLAS_SIZE / CELL_SIZE; // 16 columns x 16 rows = 256 slots
    private static final int PAD_X = 1;
    private static final int PAD_Y = 2;
    private static final int GLYPH_ROWS = 10; // r0 = y-1 (diacritic), r1..r7 = 7px cap/body, r8 = descender

    private static final class Glyph {
        final int width;
        final float advance;
        final float u0;
        final float v0;
        final float u1;
        final float v1;

        Glyph(int cellIndex, int width, float advance) {
            this.width = width;
            this.advance = advance;
            int col = cellIndex % COLS;
            int row = cellIndex / COLS;
            int px = col * CELL_SIZE + PAD_X;
            int py = row * CELL_SIZE + PAD_Y;
            this.u0 = (float) px / (float) ATLAS_SIZE;
            this.v0 = (float) py / (float) ATLAS_SIZE;
            this.u1 = (float) (px + width) / (float) ATLAS_SIZE;
            this.v1 = (float) (py + GLYPH_ROWS) / (float) ATLAS_SIZE;
        }
    }

    private static final Glyph[] GLYPH_LUT = new Glyph[65536];
    private static final boolean[] HAS_GLYPH_LUT = new boolean[65536];
    private static final int[] ADVANCE_INT_LUT = new int[65536];
    private static final float[] ADVANCE_FLT_LUT = new float[65536];
    private static final String[][] RAW_ROWS = new String[256][GLYPH_ROWS];
    private static int nextSlot = 0;

    private static int atlasTexId = 0;
    private static boolean atlasBuilt = false;
    private static int lastFilterMode = -1;

    static {
        initGlyphs();
    }

    private RTConfigMojanglesFont() {
    }

    public static boolean isActive() {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        return cfg.enabled && RTConfigInterfaceConfig.customGameFontEnabled;
    }

    public static boolean hasGlyph(char ch) {
        return HAS_GLYPH_LUT[ch];
    }

    public static int getCharAdvanceInt(char ch) {
        return ADVANCE_INT_LUT[ch];
    }

    public static float getCharAdvanceFloat(char ch) {
        return ADVANCE_FLT_LUT[ch];
    }

    public static int getStringWidth(String text) {
        if (text == null || text.isEmpty()) return 0;
        int width = 0;
        boolean bold = false;
        int len = text.length();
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
            int adv = ADVANCE_INT_LUT[c];
            if (adv == 0) {
                adv = 6;
            }
            width += adv;
            if (bold && adv > 0) {
                width += 1;
            }
        }
        return width;
    }

    public static float renderChar(char ch, boolean italic, float posX, float posY) {
        if (ch == ' ') {
            return 4.0f;
        }
        Glyph g = GLYPH_LUT[ch];
        if (g == null) {
            return -1.0f;
        }

        ensureAtlas();
        if (atlasTexId == 0) {
            return -1.0f;
        }

        boolean smooth = (RTConfigInterfaceConfig.minecraftFontMode == 1)
                || RTConfigOverlayRenderer.isSmoothFontActive();
        int filter = smooth ? GL11.GL_LINEAR : GL11.GL_NEAREST;

        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(atlasTexId);
        if (lastFilterMode != filter) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
            lastFilterMode = filter;
        }

        float skew = italic ? 1.0f : 0.0f;
        float x0 = posX;
        float x1 = posX + g.width;
        float y0 = posY - 1.0f;
        float y1 = posY + (GLYPH_ROWS - 1.0f);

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

    private static void ensureAtlas() {
        if (atlasBuilt && atlasTexId != 0) {
            return;
        }
        atlasBuilt = true;
        ByteBuffer buf = null;
        int prevAlign = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int prevRow = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int prevSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int prevSkipPx = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        try {
            byte[] rgba = new byte[ATLAS_SIZE * ATLAS_SIZE * 4];
            for (int slot = 0; slot < nextSlot; slot++) {
                String[] rows = RAW_ROWS[slot];
                if (rows == null) continue;
                int col = slot % COLS;
                int row = slot / COLS;
                int baseX = col * CELL_SIZE + PAD_X;
                int baseY = row * CELL_SIZE + PAD_Y;
                for (int r = 0; r < GLYPH_ROWS; r++) {
                    String line = rows[r];
                    if (line == null) continue;
                    int py = baseY + r;
                    for (int x = 0; x < line.length(); x++) {
                        if (line.charAt(x) == '#') {
                            int px = baseX + x;
                            int off = (py * ATLAS_SIZE + px) * 4;
                            rgba[off] = (byte) 0xFF;
                            rgba[off + 1] = (byte) 0xFF;
                            rgba[off + 2] = (byte) 0xFF;
                            rgba[off + 3] = (byte) 0xFF;
                        }
                    }
                }
            }

            buf = MemoryUtil.memAlloc(rgba.length);
            buf.put(rgba);
            buf.flip();

            if (atlasTexId == 0) {
                atlasTexId = GL11.glGenTextures();
            }
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(0);
            GlStateManager.bindTexture(atlasTexId);

            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);

            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            lastFilterMode = GL11.GL_NEAREST;

            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, ATLAS_SIZE, ATLAS_SIZE, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
            GlStateManager.bindTexture(0);
        } catch (Throwable ignored) {
            atlasTexId = 0;
        } finally {
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, prevAlign);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, prevRow);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, prevSkipRows);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, prevSkipPx);
            if (buf != null) {
                try {
                    MemoryUtil.memFree(buf);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    // Registers an 8-row glyph (rows r1..r8), with r0 and r9 blank
    private static void add8(char ch, String... rows1To8) {
        add8(ch, -1, rows1To8);
    }

    private static void add8(char ch, int customAdvance, String... rows1To8) {
        String[] full = new String[GLYPH_ROWS];
        full[0] = "";
        int maxW = 0;
        for (int i = 0; i < 8; i++) {
            String row = (i < rows1To8.length && rows1To8[i] != null) ? rows1To8[i] : "";
            full[i + 1] = row;
            if (row.length() > maxW) maxW = row.length();
        }
        full[9] = "";
        int adv = customAdvance > 0 ? customAdvance : (maxW + 1);
        storeGlyph(ch, maxW, adv, full);
    }

    // Registers a full 10-row glyph (r0 = y-1, r1..r7 = cap, r8 = descender, r9 = y+8)
    private static void add10(char ch, String... rows0To9) {
        String[] full = new String[GLYPH_ROWS];
        int maxW = 0;
        for (int i = 0; i < GLYPH_ROWS; i++) {
            String row = (i < rows0To9.length && rows0To9[i] != null) ? rows0To9[i] : "";
            full[i] = row;
            if (row.length() > maxW) maxW = row.length();
        }
        storeGlyph(ch, maxW, maxW + 1, full);
    }

    private static void storeGlyph(char ch, int width, float advance, String[] rows) {
        if (nextSlot >= 256 || width <= 0) return;
        int slot = nextSlot++;
        RAW_ROWS[slot] = rows;
        Glyph g = new Glyph(slot, width, advance);
        GLYPH_LUT[ch] = g;
        HAS_GLYPH_LUT[ch] = true;
        ADVANCE_INT_LUT[ch] = Math.round(advance);
        ADVANCE_FLT_LUT[ch] = advance;
    }

    private static void initGlyphs() {
        HAS_GLYPH_LUT[' '] = true;
        ADVANCE_INT_LUT[' '] = 4;
        ADVANCE_FLT_LUT[' '] = 4.0f;
        // ASCII Punctuation & Symbols (Mojangles 1.13+)
        add8('!', "#", "#", "#", "#", "#", ".", "#");
        add8('"', "#.#", "#.#", "#.#");
        add8('#', ".#.#.", ".#.#.", "#####", ".#.#.", "#####", ".#.#.", ".#.#.");
        add8('$', "..#..", ".####", "#.#..", ".###.", "..#.#", "####.", "..#..");
        add8('%', "##..#", "##.#.", "..#..", ".#...", "#..##", "#..##");
        add8('&', ".##..", "#..#.", "#.#..", ".##..", "#.#.#", "#..#.", ".##.#");
        add8('\'', "#", "#", "#");
        add8('(', "..#", ".#.", "#..", "#..", "#..", ".#.", "..#");
        add8(')', "#..", ".#.", "..#", "..#", "..#", ".#.", "#..");
        add8('*', "..#..", "#.#.#", ".###.", "#.#.#", "..#..");
        add8('+', "...", "..#..", "..#..", "#####", "..#..", "..#..");
        add8(',', "", "", "", "", "", "", ".#", "#.");
        add8('-', "...", "...", "...", "#####");
        add8('.', "", "", "", "", "", "", "#");
        add8('/', "....#", "...#.", "...#.", "..#..", ".#...", ".#...", "#....");

        // Digits (Modern 1.13+ Mojangles uniform 5px width)
        add8('0', ".###.", "#..##", "#.#.#", "#.#.#", "#.#.#", "##..#", ".###.");
        add8('1', "..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###.");
        add8('2', ".###.", "#...#", "....#", "..##.", ".#...", "#....", "#####");
        add8('3', ".###.", "#...#", "....#", "..##.", "....#", "#...#", ".###.");
        add8('4', "...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#.");
        add8('5', "#####", "#....", "####.", "....#", "....#", "#...#", ".###.");
        add8('6', "..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###.");
        add8('7', "#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#...");
        add8('8', ".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###.");
        add8('9', ".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##..");

        add8(':', "", "", "#", "", "", "", "#");
        add8(';', "", "", ".#", "", "", "", ".#", "#.");
        add8('<', "", "..#", ".#.", "#..", ".#.", "..#");
        add8('=', "...", "...", "#####", "...", "#####");
        add8('>', "", "#..", ".#.", "..#", ".#.", "#..");
        add8('?', ".###.", "#...#", "....#", "..##.", "..#..", ".....", "..#..");
        add8('@', ".###.", "#...#", "#.###", "#.#.#", "#.###", "#....", ".###.");

        // Uppercase Latin A-Z (Mojangles 1.13+)
        add8('A', ".###.", "#...#", "#...#", "#...#", "#####", "#...#", "#...#");
        add8('B', "####.", "#...#", "#...#", "####.", "#...#", "#...#", "####.");
        add8('C', ".###.", "#...#", "#....", "#....", "#....", "#...#", ".###.");
        add8('D', "####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####.");
        add8('E', "#####", "#....", "#....", "####.", "#....", "#....", "#####");
        add8('F', "#####", "#....", "#....", "####.", "#....", "#....", "#....");
        add8('G', ".###.", "#...#", "#....", "#..##", "#...#", "#...#", ".###.");
        add8('H', "#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#");
        add8('I', "###", ".#.", ".#.", ".#.", ".#.", ".#.", "###");
        add8('J', "..###", "....#", "....#", "....#", "#...#", "#...#", ".###.");
        add8('K', "#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#");
        add8('L', "#....", "#....", "#....", "#....", "#....", "#....", "#####");
        add8('M', "#...#", "##.##", "#.#.#", "#...#", "#...#", "#...#", "#...#");
        add8('N', "#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#");
        add8('O', ".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.");
        add8('P', "####.", "#...#", "#...#", "####.", "#....", "#....", "#....");
        add8('Q', ".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#");
        add8('R', "####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#");
        add8('S', ".###.", "#...#", "#....", ".###.", "....#", "#...#", ".###.");
        add8('T', "#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#..");
        add8('U', "#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.");
        add8('V', "#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#..");
        add8('W', "#...#", "#...#", "#...#", "#.#.#", "#.#.#", "##.##", "#...#");
        add8('X', "#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#");
        add8('Y', "#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#..");
        add8('Z', "#####", "....#", "...#.", "..#..", ".#...", "#....", "#####");

        add8('[', "###", "#..", "#..", "#..", "#..", "#..", "###");
        add8('\\', "#....", ".#...", ".#...", "..#..", "...#.", "...#.", "....#");
        add8(']', "###", "..#", "..#", "..#", "..#", "..#", "###");
        add8('^', "..#..", ".#.#.", "#...#");
        add8('_', "", "", "", "", "", "", "", "#####");
        add8('`', "#.", ".#");

        // Lowercase Latin a-z (Mojangles 1.13+: crisp i/l/t/f/k improvements)
        add8('a', "", "", ".###.", "....#", ".####", "#...#", ".####");
        add8('b', "#....", "#....", "####.", "#...#", "#...#", "#...#", "####.");
        add8('c', "", "", ".###.", "#...#", "#....", "#...#", ".###.");
        add8('d', "....#", "....#", ".####", "#...#", "#...#", "#...#", ".####");
        add8('e', "", "", ".###.", "#...#", "#####", "#....", ".###.");
        add8('f', "..##", ".#..", "####", ".#..", ".#..", ".#..", ".#..");
        add8('g', "", "", ".####", "#...#", "#...#", ".####", "....#", ".###.");
        add8('h', "#....", "#....", "####.", "#...#", "#...#", "#...#", "#...#");
        add8('i', "#", ".", "#", "#", "#", "#", "#");
        add8('j', "...#", "....", "...#", "...#", "...#", "...#", "#..#", ".##.");
        add8('k', "#...", "#...", "#.#.", "##..", "##..", "#.#.", "#..#");
        add8('l', "#.", "#.", "#.", "#.", "#.", "#.", ".#");
        add8('m', "", "", "##.#.", "#.#.#", "#.#.#", "#.#.#", "#.#.#");
        add8('n', "", "", "####.", "#...#", "#...#", "#...#", "#...#");
        add8('o', "", "", ".###.", "#...#", "#...#", "#...#", ".###.");
        add8('p', "", "", "####.", "#...#", "#...#", "####.", "#....", "#....");
        add8('q', "", "", ".####", "#...#", "#...#", ".####", "....#", "....#");
        add8('r', "", "", "#.##.", "##..#", "#....", "#....", "#....");
        add8('s', "", "", ".####", "#....", ".###.", "....#", "####.");
        add8('t', ".#.", ".#.", "###", ".#.", ".#.", ".#.", "..#");
        add8('u', "", "", "#...#", "#...#", "#...#", "#..##", ".##.#");
        add8('v', "", "", "#...#", "#...#", "#...#", ".#.#.", "..#..");
        add8('w', "", "", "#...#", "#...#", "#.#.#", "#.#.#", ".#.#.");
        add8('x', "", "", "#...#", ".#.#.", "..#..", ".#.#.", "#...#");
        add8('y', "", "", "#...#", "#...#", "#...#", ".####", "....#", ".###.");
        add8('z', "", "", "#####", "...#.", "..#..", ".#...", "#####");

        add8('{', "..##", ".#..", ".#..", "#...", ".#..", ".#..", "..##");
        add8('|', "#", "#", "#", "#", "#", "#", "#", "#");
        add8('}', "##..", "..#.", "..#.", "...#", "..#.", "..#.", "##..");
        add8('~', "", "", ".#..#", "#.##.");

        // Russian Uppercase Cyrillic А-Я + Ё (Minecraft 1.20+ Mojangles)
        add8('\u0410', ".###.", "#...#", "#...#", "#...#", "#####", "#...#", "#...#"); // А
        add8('\u0411', "#####", "#....", "#....", "####.", "#...#", "#...#", "####."); // Б
        add8('\u0412', "####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."); // В
        add8('\u0413', "#####", "#....", "#....", "#....", "#....", "#....", "#...."); // Г
        add8('\u0414', "..###.", ".#..#.", ".#..#.", ".#..#.", ".#..#.", ".#..#.", "######", "#....#"); // Д
        add8('\u0415', "#####", "#....", "#....", "####.", "#....", "#....", "#####"); // Е
        add10('\u0401', ".#.#.", ".....", "#####", "#....", "####.", "#....", "#....", "#####"); // Ё
        add8('\u0416', "#..#..#", "#..#..#", ".#.#.#.", "..###..", ".#.#.#.", "#..#..#", "#..#..#"); // Ж
        add8('\u0417', ".###.", "#...#", "....#", "..##.", "....#", "#...#", ".###."); // З
        add8('\u0418', "#...#", "#...#", "#..##", "#.#.#", "##..#", "#...#", "#...#"); // И
        add10('\u0419', ".###.", ".....", "#...#", "#..##", "#.#.#", "##..#", "#...#", "#...#"); // Й
        add8('\u041A', "#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"); // К
        add8('\u041B', "..###", ".#..#", ".#..#", ".#..#", ".#..#", "#...#", "#...#"); // Л
        add8('\u041C', "#...#", "##.##", "#.#.#", "#...#", "#...#", "#...#", "#...#"); // М
        add8('\u041D', "#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"); // Н
        add8('\u041E', ".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."); // О
        add8('\u041F', "#####", "#...#", "#...#", "#...#", "#...#", "#...#", "#...#"); // П
        add8('\u0420', "####.", "#...#", "#...#", "####.", "#....", "#....", "#...."); // Р
        add8('\u0421', ".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."); // С
        add8('\u0422', "#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."); // Т
        add8('\u0423', "#...#", "#...#", "#...#", ".####", "....#", "...#.", ".##.."); // У
        add8('\u0424', "...#...", ".#####.", "#..#..#", "#..#..#", "#..#..#", ".#####.", "...#..."); // Ф
        add8('\u0425', "#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"); // Х
        add8('\u0426', "#...#", "#...#", "#...#", "#...#", "#...#", "#...#", "#####", "....#"); // Ц
        add8('\u0427', "#...#", "#...#", "#...#", ".####", "....#", "....#", "....#"); // Ч
        add8('\u0428', "#..#..#", "#..#..#", "#..#..#", "#..#..#", "#..#..#", "#..#..#", "#######"); // Ш
        add8('\u0429', "#..#..#", "#..#..#", "#..#..#", "#..#..#", "#..#..#", "#..#..#", "#######", "......#"); // Щ
        add8('\u042A', "##....", ".#....", ".#....", ".####.", ".#...#", ".#...#", ".####."); // Ъ
        add8('\u042B', "#....#.", "#....#.", "#....#.", "###..#.", "#..#.#.", "#..#.#.", "###..#."); // Ы
        add8('\u042C', "#....", "#....", "#....", "####.", "#...#", "#...#", "####."); // Ь
        add8('\u042D', ".###.", "#...#", "....#", "..###", "....#", "#...#", ".###."); // Э
        add8('\u042E', "#..###.", "#.#...#", "#.#...#", "###...#", "#.#...#", "#.#...#", "#..###."); // Ю
        add8('\u042F', ".####", "#...#", "#...#", ".####", "..#.#", ".#..#", "#...#"); // Я

        // Russian Lowercase Cyrillic а-я + ё (Minecraft 1.20+ Mojangles full-weight)
        add8('\u0430', "", "", ".###.", "....#", ".####", "#...#", ".####"); // а
        add8('\u0431', "..###", ".#...", "#....", "####.", "#...#", "#...#", ".###."); // б
        add8('\u0432', "", "", "####.", "#...#", "####.", "#...#", "####."); // в
        add8('\u0433', "", "", "####.", "#....", "#....", "#....", "#...."); // г
        add8('\u0434', "", "", "..###.", ".#..#.", ".#..#.", ".#..#.", "######", "#....#"); // д
        add8('\u0435', "", "", ".###.", "#...#", "#####", "#....", ".###."); // е
        add8('\u0451', ".#.#.", ".....", ".###.", "#...#", "#####", "#....", ".###."); // ё
        add8('\u0436', "", "", "#..#..#", ".#.#.#.", "..###..", ".#.#.#.", "#..#..#"); // ж
        add8('\u0437', "", "", ".###.", "....#", "..##.", "....#", "####."); // з
        add8('\u0438', "", "", "#...#", "#..##", "#.#.#", "##..#", "#...#"); // и
        add8('\u0439', ".###.", ".....", "#...#", "#..##", "#.#.#", "##..#", "#...#"); // й
        add8('\u043A', "", "", "#..#.", "#.#..", "##...", "#.#..", "#..#."); // к
        add8('\u043B', "", "", "..###", ".#..#", ".#..#", ".#..#", "#...#"); // л
        add8('\u043C', "", "", "#...#", "##.##", "#.#.#", "#...#", "#...#"); // м
        add8('\u043D', "", "", "#...#", "#...#", "#####", "#...#", "#...#"); // н
        add8('\u043E', "", "", ".###.", "#...#", "#...#", "#...#", ".###."); // о
        add8('\u043F', "", "", "#####", "#...#", "#...#", "#...#", "#...#"); // п
        add8('\u0440', "", "", "####.", "#...#", "#...#", "####.", "#....", "#...."); // р
        add8('\u0441', "", "", ".###.", "#...#", "#....", "#...#", ".###."); // с
        add8('\u0442', "", "", "#####", "..#..", "..#..", "..#..", "..#.."); // т
        add8('\u0443', "", "", "#...#", "#...#", "#...#", ".####", "....#", ".###."); // у
        add8('\u0444', "", "...#...", ".#####.", "#..#..#", "#..#..#", ".#####.", "...#...", "...#..."); // ф
        add8('\u0445', "", "", "#...#", ".#.#.", "..#..", ".#.#.", "#...#"); // х
        add8('\u0446', "", "", "#...#", "#...#", "#...#", "#...#", "#####", "....#"); // ц
        add8('\u0447', "", "", "#...#", "#...#", ".####", "....#", "....#"); // ч
        add8('\u0448', "", "", "#..#..#", "#..#..#", "#..#..#", "#..#..#", "#######"); // ш
        add8('\u0449', "", "", "#..#..#", "#..#..#", "#..#..#", "#..#..#", "#######", "......#"); // щ
        add8('\u044A', "", "", "##....", ".#....", ".####.", ".#...#", ".####."); // ъ
        add8('\u044B', "", "", "#....#.", "#....#.", "###..#.", "#..#.#.", "###..#."); // ы
        add8('\u044C', "", "", "#....", "#....", "####.", "#...#", "####."); // ь
        add8('\u044D', "", "", ".###.", "....#", "..###", "....#", "####."); // э
        add8('\u044E', "", "", "#..###.", "#.#...#", "###...#", "#.#...#", "#..###."); // ю
        add8('\u044F', "", "", ".####", "#...#", ".####", "..#.#", "#...#"); // я

        // Common Russian / Game Punctuation
        add8('\u00AB', "", "", ".#.#", "#.#.", ".#.#"); // «
        add8('\u00BB', "", "", "#.#.", ".#.#", "#.#."); // »
        add8('\u2014', "...", "...", "...", "######"); // —
        add8('\u2013', "...", "...", "...", "#####"); // –
        add8('\u2116', "#...#..##.", "##..#.#..#", "#.#.#..##.", "#..##.....", "#...#.####"); // №
        add8('\u00B0', ".#.", "#.#", ".#."); // °
        add8('\u2026', "", "", "", "", "", "", "#.#.#"); // …
        add8('\u2022', "", "", ".#.", "###", ".#."); // •
        add8('\u00A7', ".###.", "#....", ".###.", "#...#", ".###.", "....#", ".###."); // §
    }
}
