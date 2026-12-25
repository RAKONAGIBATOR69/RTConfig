package cc.polyfrost.oneconfig.internal.gui;

import net.minecraft.client.Minecraft;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Generates crisp procedural PNG sprite textures for RTConfig Mini-Game Arcade
 * (Tetris beveled blocks, Flappy Bird flapping frames & pipes, Pong paddles & energy orb, Snake apples).
 * Assets are written once into OneConfig/rtconfig/minigame_tex/ and rendered via NanoVG drawFileImage.
 */
public final class RTConfigMinigameTextures {
    private static volatile boolean generated = false;
    private static volatile File dirCache = null;

    private static final int[] TETRIS_COLORS = {
            0xFF36D9F5, // 0: I Cyan
            0xFFF6D54A, // 1: O Yellow
            0xFFB85CFF, // 2: T Purple
            0xFF4BE277, // 3: S Green
            0xFFFF5268, // 4: Z Red
            0xFF4A7EFF, // 5: J Blue
            0xFFFF9838  // 6: L Orange
    };

    private RTConfigMinigameTextures() {
    }

    public static void ensureGenerated() {
        if (generated && dirCache != null && dirCache.isDirectory()) {
            return;
        }
        synchronized (RTConfigMinigameTextures.class) {
            if (generated && dirCache != null && dirCache.isDirectory()) return;
            File dir = getTextureDir();
            dirCache = dir;
            try {
                for (int i = 0; i < TETRIS_COLORS.length; i++) {
                    File f = new File(dir, "tetris_" + i + "_v1.png");
                    if (!f.isFile()) {
                        ImageIO.write(createTetrisTile(TETRIS_COLORS[i]), "png", f);
                    }
                }
                ensureFile(dir, "flappy_bird_up_v1.png", () -> createFlappyBird(true));
                ensureFile(dir, "flappy_bird_down_v1.png", () -> createFlappyBird(false));
                ensureFile(dir, "flappy_pipe_v1.png", RTConfigMinigameTextures::createPipeBody);
                ensureFile(dir, "flappy_cap_v1.png", RTConfigMinigameTextures::createPipeCap);
                ensureFile(dir, "pong_paddle_v1.png", RTConfigMinigameTextures::createPongPaddle);
                ensureFile(dir, "pong_ball_v1.png", RTConfigMinigameTextures::createPongBall);
                ensureFile(dir, "snake_apple_v1.png", () -> createApple(false));
                ensureFile(dir, "snake_gold_v1.png", () -> createApple(true));
                generated = true;
            } catch (Throwable ignored) {
            }
        }
    }

    public static String getPath(String fileName) {
        ensureGenerated();
        File f = new File(getTextureDir(), fileName);
        return f.isFile() ? f.getAbsolutePath() : null;
    }

    private static File getTextureDir() {
        Minecraft mc = Minecraft.getMinecraft();
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = new File(new File(cc.polyfrost.oneconfig.internal.config.RTConfigDirs.getRootDir(base), "rtconfig"), "minigame_tex");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private interface ImageSupplier {
        BufferedImage create();
    }

    private static void ensureFile(File dir, String name, ImageSupplier supplier) throws Exception {
        File f = new File(dir, name);
        if (!f.isFile()) {
            ImageIO.write(supplier.create(), "png", f);
        }
    }

    private static BufferedImage createTetrisTile(int baseArgb) {
        int s = 32;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Color base = new Color(baseArgb, true);
        int r = base.getRed();
        int g = base.getGreen();
        int b = base.getBlue();
        int light = new Color(Math.min(255, r + 65), Math.min(255, g + 65), Math.min(255, b + 65), 255).getRGB();
        int dark = new Color(Math.max(0, r - 65), Math.max(0, g - 65), Math.max(0, b - 65), 255).getRGB();
        int inner = new Color(Math.min(255, r + 18), Math.min(255, g + 18), Math.min(255, b + 18), 255).getRGB();

        for (int y = 0; y < s; y++) {
            for (int x = 0; x < s; x++) {
                int c = baseArgb;
                if (x < 3 || y < 3) {
                    c = light;
                } else if (x >= s - 3 || y >= s - 3) {
                    c = dark;
                } else if (x >= 7 && x < s - 7 && y >= 7 && y < s - 7) {
                    c = inner;
                }
                if ((x == 0 || x == s - 1) && (y == 0 || y == s - 1)) {
                    c = dark;
                }
                if (x >= 5 && x <= 8 && y >= 5 && y <= 8) {
                    c = 0xAAFFFFFF;
                }
                img.setRGB(x, y, c);
            }
        }
        return img;
    }

    private static BufferedImage createFlappyBird(boolean wingUp) {
        int grid = 16;
        BufferedImage small = new BufferedImage(grid, grid, BufferedImage.TYPE_INT_ARGB);
        // Compact 16x16 pixel sprite
        String[] rows = wingUp ? new String[]{
                "......OOOOOO....",
                "....OOYYYYYYOO..",
                "...OYYYYYYYYWWO.",
                "..OYYYYYWWWYWKO.",
                ".OYYYYYYWWWYWKO.",
                ".OWWYYYYYYYYWWO.",
                "OWWWWOYYYYYOOOO.",
                "OWWWWOYYYYORRRRO",
                "OYYYYOYYYYORRRRO",
                ".OOOOYYYYYYOOOO.",
                "..OYYYYYYYYYO...",
                "...OOYYYYYOO....",
                ".....OOOOOO.....",
                "................",
                "................",
                "................"
        } : new String[]{
                "......OOOOOO....",
                "....OOYYYYYYOO..",
                "...OYYYYYYYYWWO.",
                "..OYYYYYWWWYWKO.",
                ".OYYYYYYWWWYWKO.",
                ".OYYYYYYYYYYWWO.",
                "..OYYYYYYYYOOOO.",
                "..OOWWYYYYORRRRO",
                ".OWWWWYYYYORRRRO",
                ".OWWWWOYYYYOOOO.",
                "..OOOOYYYYYYO...",
                "...OOYYYYYOO....",
                ".....OOOOOO.....",
                "................",
                "................",
                "................"
        };

        for (int y = 0; y < grid; y++) {
            String row = rows[y];
            for (int x = 0; x < grid; x++) {
                char ch = row.charAt(x);
                int col = 0;
                if (ch == 'O') col = 0xFF231B28;
                else if (ch == 'Y') col = 0xFFFFD33D;
                else if (ch == 'W') col = 0xFFFFF8E8;
                else if (ch == 'K') col = 0xFF14151C;
                else if (ch == 'R') col = 0xFFFF6D3A;
                if (col != 0) small.setRGB(x, y, col);
            }
        }
        return scaleNearest(small, 64, 64);
    }

    private static BufferedImage createPipeBody() {
        int w = 48;
        int h = 64;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float u = x / (float) (w - 1);
                int c;
                if (x < 2 || x >= w - 2) {
                    c = 0xFF173D24;
                } else if (u > 0.16f && u < 0.30f) {
                    c = 0xFF9DF582;
                } else if (u >= 0.30f && u < 0.48f) {
                    c = 0xFF69DA54;
                } else if (u < 0.72f) {
                    c = 0xFF4AB73B;
                } else {
                    c = 0xFF2B8426;
                }
                img.setRGB(x, y, c);
            }
        }
        return img;
    }

    private static BufferedImage createPipeCap() {
        int w = 56;
        int h = 24;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float u = x / (float) (w - 1);
                int c;
                if (x < 2 || x >= w - 2 || y < 2 || y >= h - 2) {
                    c = 0xFF143620;
                } else if (y < 5) {
                    c = 0xFFAEFA94;
                } else if (u > 0.14f && u < 0.28f) {
                    c = 0xFF9DF582;
                } else if (u < 0.65f) {
                    c = 0xFF54C844;
                } else {
                    c = 0xFF2D8B28;
                }
                img.setRGB(x, y, c);
            }
        }
        return img;
    }

    private static BufferedImage createPongPaddle() {
        int w = 24;
        int h = 96;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float edge = Math.min(Math.min(x, w - 1 - x) / 4f, Math.min(y, h - 1 - y) / 4f);
                if (edge < 0.25f) {
                    img.setRGB(x, y, 0xFF1A2236);
                } else if (x >= 5 && x <= 9 && y >= 8 && y < h - 8) {
                    img.setRGB(x, y, 0xFFFFFFFF);
                } else if (x >= 3 && x < w - 3) {
                    img.setRGB(x, y, 0xFFD9E6FF);
                } else {
                    img.setRGB(x, y, 0xFF7B98C8);
                }
            }
        }
        return img;
    }

    private static BufferedImage createPongBall() {
        int s = 32;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        float c = (s - 1) * 0.5f;
        for (int y = 0; y < s; y++) {
            for (int x = 0; x < s; x++) {
                float dx = x - c;
                float dy = y - c;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (d > 14.5f) continue;
                if (d > 12.2f) {
                    img.setRGB(x, y, 0x88FFFFFF);
                } else {
                    float hx = x - (c - 4f);
                    float hy = y - (c - 4f);
                    float hd = (float) Math.sqrt(hx * hx + hy * hy);
                    img.setRGB(x, y, hd < 4.5f ? 0xFFFFFFFF : 0xFFEAF2FF);
                }
            }
        }
        return img;
    }

    private static BufferedImage createApple(boolean gold) {
        int grid = 16;
        BufferedImage small = new BufferedImage(grid, grid, BufferedImage.TYPE_INT_ARGB);
        String[] rows = new String[]{
                ".......SSGG.....",
                "......SGGGG.....",
                ".....SS.........",
                "...OOOO..OOOO...",
                "..ORRRROORRRRO..",
                ".ORRHHORRRRRRRO.",
                ".ORRHHRRRRRRRRO.",
                ".ORRRRRRRRRRRRO.",
                ".ORRRRRRRRRRRDO.",
                ".ORRRRRRRRRRDDO.",
                "..ORRRRRRRRDDO..",
                "..ORRRRRRRDDO...",
                "...ORRRRRDDO....",
                "....OO..OOO.....",
                "................",
                "................"
        };
        int mainC = gold ? 0xFFFFCC2E : 0xFFE83A4E;
        int darkC = gold ? 0xFFD9930F : 0xFF9F1B2C;
        int hiC = gold ? 0xFFFFF5AA : 0xFFFF98A6;
        int leafC = gold ? 0xFF7AE866 : 0xFF4FD15E;
        for (int y = 0; y < grid; y++) {
            for (int x = 0; x < grid; x++) {
                char ch = rows[y].charAt(x);
                int col = 0;
                if (ch == 'O') col = 0xFF281218;
                else if (ch == 'R') col = mainC;
                else if (ch == 'D') col = darkC;
                else if (ch == 'H') col = hiC;
                else if (ch == 'S') col = 0xFF784B28;
                else if (ch == 'G') col = leafC;
                if (col != 0) small.setRGB(x, y, col);
            }
        }
        return scaleNearest(small, 48, 48);
    }

    private static BufferedImage scaleNearest(BufferedImage src, int tw, int th) {
        BufferedImage out = new BufferedImage(tw, th, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(src, 0, 0, tw, th, null);
        g.dispose();
        return out;
    }
}
