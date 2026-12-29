package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.internal.RTConfigAccountManager;
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import cc.polyfrost.oneconfig.internal.gui.pages.ThemesPage;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.mixin.GuiScreenAccessor;
import cc.polyfrost.oneconfig.internal.renderer.RTConfigGifDecoder;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.renderer.font.Font;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.TickDelay;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.GuiModList;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.util.glu.Project;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Custom Minecraft Main Menu 2.0 Renderer & Continuous 360° Panorama Engine:
 * - True 3D perspective 360° cubemap (Vanilla / ResourcePack) and 360° equirectangular Nether sphere
 * - Animated GIF & PNG/JPG/BMP/TGA wallpaper support rendered directly via managed OpenGL RGBA textures
 * - Entrance animations, glass navigation buttons with SVG icons, and animated hero header
 * - Configurable Account Switcher (IAS) pill, Theme pill, quick RU/EN toggle, Customize Menu & Settings dock
 */
public class RTConfigMainMenuRenderer {
    public static final RTConfigMainMenuRenderer INSTANCE = new RTConfigMainMenuRenderer();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final int GRID_SIZE = 8;

    public static int getEffectiveGridSize() {
        return RTConfigMainMenuConfig.getEffectiveGridSize();
    }

    public static final int ACTION_SINGLEPLAYER = 1;
    public static final int ACTION_MULTIPLAYER = 2;
    public static final int ACTION_MODS = 6;
    public static final int ACTION_OPTIONS = 0;
    public static final int ACTION_QUIT = 4;
    public static final int ACTION_RTCONFIG = 901;

    public static final int ACTION_LOGO = 902;
    public static final int ACTION_BRAND = 903;
    public static final int ACTION_ACCOUNT = 904;
    public static final int ACTION_THEME = 905;
    public static final int ACTION_WELCOME = 906;
    public static final int ACTION_LANG = 907;
    public static final int ACTION_STUDIO = 908;
    public static final int ACTION_SETTINGS = 909;

    public static boolean isMainNavSlot(int id) {
        return id == ACTION_SINGLEPLAYER || id == ACTION_MULTIPLAYER
                || id == ACTION_MODS || id == ACTION_RTCONFIG
                || id == ACTION_OPTIONS || id == ACTION_QUIT;
    }

    public static boolean isLogoSlot(int id) {
        return id == ACTION_LOGO;
    }

    public static boolean isUtilitySlot(int id) {
        return id >= ACTION_BRAND && id <= ACTION_SETTINGS;
    }

    private static final ResourceLocation[] VANILLA_PANORAMA_FACES = new ResourceLocation[]{
            new ResourceLocation("textures/gui/title/background/panorama_0.png"),
            new ResourceLocation("textures/gui/title/background/panorama_1.png"),
            new ResourceLocation("textures/gui/title/background/panorama_2.png"),
            new ResourceLocation("textures/gui/title/background/panorama_3.png"),
            new ResourceLocation("textures/gui/title/background/panorama_4.png"),
            new ResourceLocation("textures/gui/title/background/panorama_5.png")
    };
    private static final ResourceLocation NETHER_PANORAMA_TEX =
            new ResourceLocation("oneconfig", "textures/nether_panorama_360.png");

    private static final ResourceLocation BG_NETHER_VINES =
            new ResourceLocation("oneconfig", "textures/backgrounds/nether_vines.jpg");
    private static final ResourceLocation BG_CRIMSON_ABYSS =
            new ResourceLocation("oneconfig", "textures/backgrounds/crimson_abyss.jpg");
    private static final ResourceLocation BG_AMETHYST_HOLLOW =
            new ResourceLocation("oneconfig", "textures/backgrounds/amethyst_hollow.jpg");
    private static final ResourceLocation BG_WARPED_FOREST =
            new ResourceLocation("oneconfig", "textures/backgrounds/warped_forest.jpg");
    private static final ResourceLocation BG_PARADISE_ISLAND =
            new ResourceLocation("oneconfig", "textures/backgrounds/paradise_island.jpg");

    public static final class MenuButtonSlot {
        public int id;
        public String labelEn;
        public String labelRu;
        public float xPct;
        public float yPct;
        public int width;
        public int height;
        public boolean visible = true;
        public boolean accent = false;
        public boolean centered = false;

        public MenuButtonSlot() {
        }

        public MenuButtonSlot(int id, String labelEn, String labelRu, float xPct, float yPct, int width, int height, boolean accent) {
            this(id, labelEn, labelRu, xPct, yPct, width, height, accent, false);
        }

        public MenuButtonSlot(int id, String labelEn, String labelRu, float xPct, float yPct, int width, int height, boolean accent, boolean centered) {
            this.id = id;
            this.labelEn = labelEn;
            this.labelRu = labelRu;
            this.xPct = xPct;
            this.yPct = yPct;
            this.width = width;
            this.height = height;
            this.visible = true;
            this.accent = accent;
            this.centered = centered;
        }

        public int computeX(int screenW) {
            int grid = getEffectiveGridSize();
            if (centered) {
                return Math.max(grid, Math.round((screenW - width) * 0.5f));
            }
            int raw = Math.round(screenW * xPct);
            int snapped = Math.round(raw / (float) grid) * grid;
            return Math.max(grid, Math.min(Math.max(grid, screenW - width - grid), snapped));
        }

        public int computeY(int screenH) {
            int grid = getEffectiveGridSize();
            int raw = Math.round(screenH * yPct);
            int snapped = Math.round(raw / (float) grid) * grid;
            return Math.max(grid, Math.min(Math.max(grid, screenH - height - grid), snapped));
        }

        public String getDisplayLabel() {
            return RTConfigI18n.isRussian() ? labelRu : labelEn;
        }
    }

    private final List<MenuButtonSlot> slots = new ArrayList<>();
    private final Map<Integer, Float> hoverAnims = new HashMap<>();
    private final Map<Integer, Float> pressAnims = new HashMap<>();
    private long lastAnimMs = 0L;
    private boolean slotsLoaded = false;

    // Continuous 360° camera state shared smoothly across Main Menu and submenus
    private float panoramaYawDeg = 0f;
    private float panoramaBobTime = 0f;
    private float parallaxYaw = 0f;
    private float parallaxPitch = 0f;
    private long lastPanoramaNano = 0L;

    // Opening animation state for Main Menu
    private GuiMainMenu lastTrackedMainMenu = null;
    private long mainMenuOpenMs = 0L;

    // Cached clickable pill/button rectangles
    private final float[] editBtnRect = new float[4];
    private final float[] settingsBtnRect = new float[4];
    private final float[] langBtnRect = new float[4];
    private final float[] brandPillRect = new float[4];
    private final float[] accountPillRect = new float[4];
    private final float[] themePillRect = new float[4];
    private final Map<Integer, int[]> lastRenderedSlotRects = new HashMap<>();

    private String loadedBgPath = null;
    private RTConfigGifDecoder.DecodedMedia decodedMedia = null;
    private volatile int[] wallpaperPalette = null;
    private int customBgTexId = 0;
    private int customBgTexW = 0;
    private int customBgTexH = 0;
    private final List<Integer> pendingDeleteTexIds = new ArrayList<>();
    private int currentGifFrame = 0;
    private long lastGifFrameMs = 0L;
    private boolean bgLoading = false;
    private long lastBgRetryMs = 0L;

    private RTConfigMainMenuRenderer() {
    }

    private File getLayoutFile() {
        Minecraft mc = Minecraft.getMinecraft();
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = cc.polyfrost.oneconfig.internal.config.RTConfigDirs.getRootDir(base);
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "rtconfig_mainmenu_v2.json");
    }

    public synchronized List<MenuButtonSlot> getSlots() {
        if (!slotsLoaded) loadLayout();
        return slots;
    }

    public synchronized void loadLayout() {
        slotsLoaded = true;
        slots.clear();
        File f = getLayoutFile();
        if (f.isFile()) {
            try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                List<MenuButtonSlot> loaded = GSON.fromJson(r, new TypeToken<List<MenuButtonSlot>>() {}.getType());
                if (loaded != null && !loaded.isEmpty()) {
                    // Migrate untouched legacy defaults (168x24, 192x29 left stack, or 0.38 xPct) to centered 236x30 glass stack
                    boolean allLegacyDefaults = true;
                    for (MenuButtonSlot s : loaded) {
                        if (!isMainNavSlot(s.id)) continue;
                        boolean old168 = (s.width == 168 && s.height == 24);
                        boolean old192 = (s.width == 192 && s.height == 29 && Math.abs(s.xPct - 0.055f) < 0.01f);
                        boolean old38 = (s.width == 236 && s.height == 30 && Math.abs(s.xPct - 0.38f) < 0.005f && !s.centered);
                        if (!old168 && !old192 && !old38) {
                            allLegacyDefaults = false;
                            break;
                        }
                    }
                    if (allLegacyDefaults) {
                        int navIdx = 0;
                        for (int i = 0; i < loaded.size(); i++) {
                            MenuButtonSlot s = loaded.get(i);
                            if (!isMainNavSlot(s.id)) continue;
                            s.width = 236;
                            s.height = 30;
                            s.xPct = 0.50f;
                            s.centered = true;
                            s.yPct = 0.34f + navIdx * 0.078f;
                            navIdx++;
                        }
                    }
                    slots.addAll(loaded);
                    ensureExtendedSlotsPresent();
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        resetDefaultSlots();
    }

    private void ensureExtendedSlotsPresent() {
        List<MenuButtonSlot> extras = buildDefaultExtendedSlots();
        for (MenuButtonSlot def : extras) {
            boolean exists = false;
            for (MenuButtonSlot s : slots) {
                if (s.id == def.id) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                slots.add(def);
            }
        }
    }

    private static List<MenuButtonSlot> buildDefaultExtendedSlots() {
        List<MenuButtonSlot> extras = new ArrayList<>();
        extras.add(new MenuButtonSlot(ACTION_LOGO, "Logo", "Логотип", 0.50f, 0.145f, 240, 58, false, true));
        extras.add(new MenuButtonSlot(ACTION_BRAND, "Brand", "Версия", 0.015f, 0.024f, 128, 23, false, false));
        extras.add(new MenuButtonSlot(ACTION_ACCOUNT, "Account", "Аккаунт", 0.675f, 0.024f, 144, 23, false, false));
        extras.add(new MenuButtonSlot(ACTION_THEME, "Theme", "Тема", 0.855f, 0.024f, 122, 23, false, false));
        extras.add(new MenuButtonSlot(ACTION_WELCOME, "Welcome", "Приветствие", 0.015f, 0.922f, 184, 24, false, false));
        extras.add(new MenuButtonSlot(ACTION_LANG, "Language", "Язык", 0.725f, 0.922f, 94, 24, false, false));
        extras.add(new MenuButtonSlot(ACTION_STUDIO, "Layout", "Макет", 0.840f, 0.922f, 84, 24, false, false));
        extras.add(new MenuButtonSlot(ACTION_SETTINGS, "Config", "Настройки", 0.955f, 0.922f, 26, 24, false, false));
        return extras;
    }

    public synchronized void resetDefaultSlots() {
        slots.clear();
        // Centered modern frosted glass stack (236x30) across all Minecraft GUI scales
        int w = 236;
        int h = 30;
        slots.add(new MenuButtonSlot(ACTION_SINGLEPLAYER, "Singleplayer", "Одиночная игра", 0.50f, 0.34f, w, h, false, true));
        slots.add(new MenuButtonSlot(ACTION_MULTIPLAYER, "Multiplayer", "Сетевая игра", 0.50f, 0.418f, w, h, false, true));
        slots.add(new MenuButtonSlot(ACTION_MODS, "Mods", "Моды", 0.50f, 0.496f, w, h, false, true));
        slots.add(new MenuButtonSlot(ACTION_RTCONFIG, "RTConfig", "RTConfig", 0.50f, 0.574f, w, h, true, true));
        slots.add(new MenuButtonSlot(ACTION_OPTIONS, "Options", "Настройки", 0.50f, 0.652f, w, h, false, true));
        slots.add(new MenuButtonSlot(ACTION_QUIT, "Quit Game", "Выйти из игры", 0.50f, 0.730f, w, h, false, true));
        slots.addAll(buildDefaultExtendedSlots());
        saveLayout();
    }

    public synchronized void saveLayout() {
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(getLayoutFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(slots, w);
        } catch (Throwable ignored) {
        }
    }

    public synchronized void invalidateMedia() {
        loadedBgPath = null;
        decodedMedia = null;
        wallpaperPalette = null;
        bgLoading = false;
        lastBgRetryMs = 0L;
        currentGifFrame = 0;
        lastGifFrameMs = 0L;
        if (customBgTexId != 0) {
            pendingDeleteTexIds.add(customBgTexId);
            customBgTexId = 0;
            customBgTexW = 0;
            customBgTexH = 0;
        }
    }

    public int[] getActiveWallpaperPalette() {
        int[] pal = wallpaperPalette;
        if (pal == null || pal.length == 0 || !RTConfigMainMenuConfig.menuAdaptiveGlow) return null;
        int effPreset = resolveEffectivePresetIndex(RTConfigMainMenuConfig.backgroundPreset);
        boolean proceduralBackdrop = (effPreset == 6 || effPreset == 7 || effPreset == 8 || (effPreset >= 10 && effPreset <= 13));
        if (proceduralBackdrop || getPresetTexture(RTConfigMainMenuConfig.backgroundPreset) != null) return null;
        if (sanitizeBackgroundPath(RTConfigMainMenuConfig.backgroundPath).isEmpty() || decodedMedia == null) return null;
        return pal;
    }

    private static int[] extractAccentPalette(int[] argbPixels, int w, int h) {
        if (argbPixels == null || argbPixels.length == 0 || w <= 0 || h <= 0) return null;
        final int buckets = 18;
        double[] weightSum = new double[buckets];
        double[] rSum = new double[buckets];
        double[] gSum = new double[buckets];
        double[] bSum = new double[buckets];

        double neutralR = 0, neutralG = 0, neutralB = 0, neutralW = 0;
        int stride = Math.max(1, (int) Math.sqrt(argbPixels.length / 4096.0));
        for (int i = 0; i < argbPixels.length; i += stride) {
            int argb = argbPixels[i];
            int a = (argb >>> 24) & 0xFF;
            if (a < 128) continue;
            int r = (argb >>> 16) & 0xFF;
            int g = (argb >>> 8) & 0xFF;
            int b = argb & 0xFF;
            int max = Math.max(r, Math.max(g, b));
            int min = Math.min(r, Math.min(g, b));
            if (max < 28) continue;

            float val = max / 255f;
            float sat = max > 0 ? (max - min) / (float) max : 0f;
            neutralW += 0.25 + val * 0.75;
            neutralR += r * (0.25 + val * 0.75);
            neutralG += g * (0.25 + val * 0.75);
            neutralB += b * (0.25 + val * 0.75);

            if (sat < 0.14f) continue;

            float rf = r / 255f, gf = g / 255f, bf = b / 255f;
            float delta = (max - min) / 255f;
            float hue;
            if (max == r) {
                hue = 60f * (((gf - bf) / delta) % 6f);
            } else if (max == g) {
                hue = 60f * (((bf - rf) / delta) + 2f);
            } else {
                hue = 60f * (((rf - gf) / delta) + 4f);
            }
            if (hue < 0f) hue += 360f;
            int idx = Math.max(0, Math.min(buckets - 1, (int) (hue / (360f / buckets))));
            double wgt = (sat * sat * 2.5 + 0.14) * (0.35 + 0.65 * val);
            weightSum[idx] += wgt;
            rSum[idx] += r * wgt;
            gSum[idx] += g * wgt;
            bSum[idx] += b * wgt;
        }

        int[] candidateIdx = new int[buckets];
        int[] candidateColor = new int[buckets];
        int candCount = 0;
        for (int b = 0; b < buckets; b++) {
            if (weightSum[b] <= 0.0) continue;
            int avgR = Math.max(0, Math.min(255, (int) Math.round(rSum[b] / weightSum[b])));
            int avgG = Math.max(0, Math.min(255, (int) Math.round(gSum[b] / weightSum[b])));
            int avgB = Math.max(0, Math.min(255, (int) Math.round(bSum[b] / weightSum[b])));
            candidateIdx[candCount] = b;
            candidateColor[candCount] = boostLuminousAccent(avgR, avgG, avgB);
            candCount++;
        }

        // Sort candidates descending by weight
        for (int i = 0; i < candCount - 1; i++) {
            for (int j = i + 1; j < candCount; j++) {
                if (weightSum[candidateIdx[j]] > weightSum[candidateIdx[i]]) {
                    int ti = candidateIdx[i]; candidateIdx[i] = candidateIdx[j]; candidateIdx[j] = ti;
                    int tc = candidateColor[i]; candidateColor[i] = candidateColor[j]; candidateColor[j] = tc;
                }
            }
        }

        if (candCount == 0) {
            if (neutralW <= 0) return null;
            int nr = Math.max(145, Math.min(235, (int) Math.round(neutralR / neutralW)));
            int ng = Math.max(145, Math.min(235, (int) Math.round(neutralG / neutralW)));
            int nb = Math.max(145, Math.min(235, (int) Math.round(neutralB / neutralW)));
            return new int[]{0xFF000000 | (nr << 16) | (ng << 8) | nb};
        }

        double topW = weightSum[candidateIdx[0]];
        List<Integer> picked = new ArrayList<>(3);
        picked.add(candidateColor[0]);
        for (int i = 1; i < candCount && picked.size() < 3; i++) {
            double wgt = weightSum[candidateIdx[i]];
            double minRatio = picked.size() == 1 ? 0.25 : 0.20;
            if (wgt < topW * minRatio) break;
            int col = candidateColor[i];
            boolean distinct = true;
            for (int existing : picked) {
                if (colorDistSq(existing, col) < 4200) {
                    distinct = false;
                    break;
                }
            }
            if (distinct) {
                picked.add(col);
            }
        }
        int[] out = new int[picked.size()];
        for (int i = 0; i < picked.size(); i++) out[i] = picked.get(i);
        return out;
    }

    private static int boostLuminousAccent(int r, int g, int b) {
        int max = Math.max(r, Math.max(g, b));
        if (max <= 0) return 0xFF94A3B8;
        float[] hsb = java.awt.Color.RGBtoHSB(r, g, b, null);
        float sat = hsb[1] > 0.14f ? Math.max(hsb[1], 0.45f) : hsb[1];
        float bri = Math.max(hsb[2], 0.68f);
        return 0xFF000000 | (java.awt.Color.HSBtoRGB(hsb[0], sat, bri) & 0x00FFFFFF);
    }

    private static int colorDistSq(int c1, int c2) {
        int dr = ((c1 >>> 16) & 0xFF) - ((c2 >>> 16) & 0xFF);
        int dg = ((c1 >>> 8) & 0xFF) - ((c2 >>> 8) & 0xFF);
        int db = (c1 & 0xFF) - (c2 & 0xFF);
        return dr * dr + dg * dg + db * db;
    }

    public void renderBackgroundLayer(int width, int height) {
        renderBackgroundLayer(width, height, width / 2, height / 2, false);
    }

    public void renderSubmenuPanoramaLayer(int width, int height, int mouseX, int mouseY) {
        renderBackgroundLayer(width, height, mouseX, mouseY, true);
    }

    /**
     * Resolves static JPG theme backdrops and maps Active Theme (5) accurately across all 13 presets:
     *  0 Crimson -> 2 (BG_CRIMSON_ABYSS), 1 Obsidian -> 6 (procedural), 2 Cobalt -> 4 (BG_WARPED_FOREST),
     *  3 Amethyst -> 3 (BG_AMETHYST_HOLLOW), 4 Emerald -> 1 (BG_NETHER_VINES),
     *  5 Light -> 7 (procedural), 6 RGB -> 8 (procedural), 7 Glass -> 9 (crystal/panorama),
     *  8 Light Redstone -> 10, 9 Light Lapis -> 11, 10 Light Amethyst -> 12,
     *  11 Light Emerald -> 13, 12 Paradise Island -> 14 (BG_PARADISE_ISLAND).
     */
    public static int resolveEffectivePresetIndex(int configuredPreset) {
        if (configuredPreset != 5) {
            return configuredPreset;
        }
        int theme = RTConfigTheme.getActivePresetIndex();
        switch (theme) {
            case 0: return 2;  // Crimson
            case 1: return 6;  // Obsidian
            case 2: return 4;  // Cobalt
            case 3: return 3;  // Amethyst
            case 4: return 1;  // Emerald
            case 5: return 7;  // Light
            case 6: return 8;  // RGB
            case 7: return 9;  // Glass
            case 8: return 10; // Light Redstone
            case 9: return 11; // Light Lapis
            case 10: return 12; // Light Amethyst
            case 11: return 13; // Light Emerald
            case 12: return 14; // Paradise Island
            default: return 3;
        }
    }

    public ResourceLocation getPresetTexture(int preset) {
        int eff = resolveEffectivePresetIndex(preset);
        switch (eff) {
            case 1:
                return BG_NETHER_VINES;
            case 2:
                return BG_CRIMSON_ABYSS;
            case 3:
                return BG_AMETHYST_HOLLOW;
            case 4:
                return BG_WARPED_FOREST;
            case 14:
                return BG_PARADISE_ISLAND;
            default:
                return null;
        }
    }

    private static String sanitizeBackgroundPath(String raw) {
        return RTConfigAssetBridgeImpl.sanitizePickedPath(raw);
    }

    private boolean drawResourceWallpaper(ResourceLocation loc, int width, int height) {
        if (loc == null || width <= 0 || height <= 0) return false;
        RTConfigShaderCompat.beginShaderSafeGui();
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.getTextureManager() == null) return false;

            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(0);
            mc.getTextureManager().bindTexture(loc);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

            int texW = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int texH = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);

            float u0 = 0.0f;
            float v0 = 0.0f;
            float u1 = 1.0f;
            float v1 = 1.0f;
            if (texW > 0 && texH > 0) {
                float imgAspect = (float) texW / (float) texH;
                float winAspect = (float) width / (float) height;
                if (imgAspect > winAspect) {
                    float crop = (1.0f - (winAspect / imgAspect)) * 0.5f;
                    u0 = crop;
                    u1 = 1.0f - crop;
                } else if (winAspect > imgAspect) {
                    float crop = (1.0f - (imgAspect / winAspect)) * 0.5f;
                    v0 = crop;
                    v1 = 1.0f - crop;
                }
            }

            GlStateManager.disableLighting();
            GlStateManager.disableDepth();
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

            Tessellator tess = Tessellator.getInstance();
            WorldRenderer wr = tess.getWorldRenderer();
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            wr.pos(0, height, 0).tex(u0, v1).endVertex();
            wr.pos(width, height, 0).tex(u1, v1).endVertex();
            wr.pos(width, 0, 0).tex(u1, v0).endVertex();
            wr.pos(0, 0, 0).tex(u0, v0).endVertex();
            tess.draw();
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            return true;
        } catch (Throwable ignored) {
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            return false;
        } finally {
            RTConfigShaderCompat.endShaderSafeGui();
        }
    }

    public void renderBackgroundLayer(int width, int height, int mouseX, int mouseY, boolean submenu) {
        renderBackgroundLayer(width, height, mouseX, mouseY, submenu, true);
    }

    public void renderBackgroundLayer(int width, int height, int mouseX, int mouseY, boolean submenu, boolean drawOverlayEffects) {
        String path = sanitizeBackgroundPath(RTConfigMainMenuConfig.backgroundPath);
        boolean drewCustom = false;
        boolean drewPanorama = false;

        boolean lowSpec = RTConfigOptimizationConfig.isLowSpecMode();
        int effPreset = resolveEffectivePresetIndex(RTConfigMainMenuConfig.backgroundPreset);
        boolean proceduralBackdrop = (effPreset == 6 || effPreset == 7 || effPreset == 8 || (effPreset >= 10 && effPreset <= 13));

        // Custom wallpaper / JPG preset renders first
        ResourceLocation presetTex = getPresetTexture(RTConfigMainMenuConfig.backgroundPreset);
        if (presetTex != null) {
            drewCustom = drawResourceWallpaper(presetTex, width, height);
        } else if (!proceduralBackdrop && !path.isEmpty()) {
            drewCustom = drawCustomWallpaper(path, width, height, !lowSpec);
        }

        if (!drewCustom && !proceduralBackdrop && !lowSpec && RTConfigMainMenuConfig.panoramaEnabled) {
            drewPanorama = draw360Panorama(width, height, mouseX, mouseY);
        }

        if (!drewCustom && !drewPanorama) {
            final double bgTimeSec = (System.currentTimeMillis() % 120000L) / 1000.0;
            final int mode = proceduralBackdrop ? effPreset : (effPreset == 9 ? 9 : (effPreset == 14 ? 14 : 0));
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                RTConfigMenuThemeFX.drawPresetAtmosphereBackdrop(NanoVGHelper.INSTANCE, vg, width, height, mode, bgTimeSec);
            });
            GlStateManager.color(1f, 1f, 1f, 1f);
        } else if (effPreset == 9) {
            final double bgTimeSec = (System.currentTimeMillis() % 120000L) / 1000.0;
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                RTConfigMenuThemeFX.drawPresetAtmosphereBackdrop(NanoVGHelper.INSTANCE, vg, width, height, 9, bgTimeSec);
            });
            GlStateManager.color(1f, 1f, 1f, 1f);
        }

        if (drawOverlayEffects) {
            float blurPct = submenu ? RTConfigMainMenuConfig.menuBackdropBlur : RTConfigMainMenuConfig.backgroundBlur;
            if (blurPct > 0.5f) {
                RTConfigShaderPipeline.renderFullscreenBlur(blurPct);
            }
            final int dimPct = submenu ? RTConfigMainMenuConfig.menuBackdropTint : RTConfigMainMenuConfig.backgroundDim;
            final int vigPct = RTConfigMainMenuConfig.menuVignetteIntensity;
            final RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                RTConfigMenuThemeFX.drawBackdropOverlay(nvg, vg, width, height, dimPct, vigPct, submenu, prof);
                RTConfigMenuThemeFX.renderThemeParticles(nvg, vg, width, height, 1.0f);
            });
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    private boolean draw360Panorama(int width, int height, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getTextureManager() == null) return false;

        long nowNano = System.nanoTime();
        float dt = lastPanoramaNano == 0L ? 0.016f : Math.min(0.05f, Math.max(0.0005f, (nowNano - lastPanoramaNano) / 1_000_000_000.0f));
        lastPanoramaNano = nowNano;

        float speed = Math.max(0.15f, Math.min(3.5f, RTConfigMainMenuConfig.panoramaSpeed));
        panoramaYawDeg = (panoramaYawDeg + dt * 9.5f * speed) % 360.0f;
        panoramaBobTime += dt * 0.36f * speed;

        float targetParallaxYaw = ((mouseX / Math.max(1f, (float) width)) - 0.5f) * 14.0f;
        float targetParallaxPitch = ((mouseY / Math.max(1f, (float) height)) - 0.5f) * 7.5f;
        float lerp = Math.min(1f, dt * 6.5f);
        parallaxYaw += (targetParallaxYaw - parallaxYaw) * lerp;
        parallaxPitch += (targetParallaxPitch - parallaxPitch) * lerp;

        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        float aspect = Math.max(0.2f, (float) width / Math.max(1f, (float) height));
        Project.gluPerspective(82.0F, aspect, 0.05F, 10.0F);

        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();

        try {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.bindTexture(0);
            GlStateManager.disableAlpha();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableCull();
            GlStateManager.disableLighting();
            GlStateManager.disableFog();
            GlStateManager.enableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

            float pitch = MathHelper.sin(panoramaBobTime) * 4.5F + 2.0F + parallaxPitch;
            float yaw = panoramaYawDeg + parallaxYaw;
            GlStateManager.rotate(pitch, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(yaw, 0.0F, 1.0F, 0.0F);

            if (RTConfigMainMenuConfig.panoramaStyle == 1) {
                drawNetherSpherePanorama(mc);
            } else {
                drawVanillaCubemapPanorama(mc);
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.enableCull();
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
        }
    }

    private void drawVanillaCubemapPanorama(Minecraft mc) {
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        for (int face = 0; face < 6; face++) {
            mc.getTextureManager().bindTexture(VANILLA_PANORAMA_FACES[face]);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);

            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            switch (face) {
                case 0: // Front (-Z)
                    wr.pos(-1.0D, 1.0D, -1.0D).tex(0.0D, 0.0D).endVertex();
                    wr.pos(-1.0D, -1.0D, -1.0D).tex(0.0D, 1.0D).endVertex();
                    wr.pos(1.0D, -1.0D, -1.0D).tex(1.0D, 1.0D).endVertex();
                    wr.pos(1.0D, 1.0D, -1.0D).tex(1.0D, 0.0D).endVertex();
                    break;
                case 1: // Right (+X)
                    wr.pos(1.0D, 1.0D, -1.0D).tex(0.0D, 0.0D).endVertex();
                    wr.pos(1.0D, -1.0D, -1.0D).tex(0.0D, 1.0D).endVertex();
                    wr.pos(1.0D, -1.0D, 1.0D).tex(1.0D, 1.0D).endVertex();
                    wr.pos(1.0D, 1.0D, 1.0D).tex(1.0D, 0.0D).endVertex();
                    break;
                case 2: // Back (+Z)
                    wr.pos(1.0D, 1.0D, 1.0D).tex(0.0D, 0.0D).endVertex();
                    wr.pos(1.0D, -1.0D, 1.0D).tex(0.0D, 1.0D).endVertex();
                    wr.pos(-1.0D, -1.0D, 1.0D).tex(1.0D, 1.0D).endVertex();
                    wr.pos(-1.0D, 1.0D, 1.0D).tex(1.0D, 0.0D).endVertex();
                    break;
                case 3: // Left (-X)
                    wr.pos(-1.0D, 1.0D, 1.0D).tex(0.0D, 0.0D).endVertex();
                    wr.pos(-1.0D, -1.0D, 1.0D).tex(0.0D, 1.0D).endVertex();
                    wr.pos(-1.0D, -1.0D, -1.0D).tex(1.0D, 1.0D).endVertex();
                    wr.pos(-1.0D, 1.0D, -1.0D).tex(1.0D, 0.0D).endVertex();
                    break;
                case 4: // Top (+Y)
                    wr.pos(-1.0D, 1.0D, 1.0D).tex(0.0D, 0.0D).endVertex();
                    wr.pos(-1.0D, 1.0D, -1.0D).tex(0.0D, 1.0D).endVertex();
                    wr.pos(1.0D, 1.0D, -1.0D).tex(1.0D, 1.0D).endVertex();
                    wr.pos(1.0D, 1.0D, 1.0D).tex(1.0D, 0.0D).endVertex();
                    break;
                case 5: // Bottom (-Y)
                    wr.pos(-1.0D, -1.0D, -1.0D).tex(0.0D, 0.0D).endVertex();
                    wr.pos(-1.0D, -1.0D, 1.0D).tex(0.0D, 1.0D).endVertex();
                    wr.pos(1.0D, -1.0D, 1.0D).tex(1.0D, 1.0D).endVertex();
                    wr.pos(1.0D, -1.0D, -1.0D).tex(1.0D, 0.0D).endVertex();
                    break;
            }
            tess.draw();
        }
    }

    private void drawNetherSpherePanorama(Minecraft mc) {
        mc.getTextureManager().bindTexture(NETHER_PANORAMA_TEX);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);

        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        final int slices = 36;
        final int stacks = 18;

        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        for (int j = 0; j < stacks; j++) {
            float v0 = (float) j / stacks;
            float v1 = (float) (j + 1) / stacks;
            double phi0 = v0 * Math.PI;
            double phi1 = v1 * Math.PI;
            double y0 = Math.cos(phi0);
            double r0 = Math.sin(phi0);
            double y1 = Math.cos(phi1);
            double r1 = Math.sin(phi1);

            for (int i = 0; i < slices; i++) {
                float u0 = (float) i / slices;
                float u1 = (float) (i + 1) / slices;
                double th0 = u0 * Math.PI * 2.0D;
                double th1 = u1 * Math.PI * 2.0D;

                double x00 = Math.sin(th0) * r0;
                double z00 = -Math.cos(th0) * r0;
                double x10 = Math.sin(th1) * r0;
                double z10 = -Math.cos(th1) * r0;

                double x01 = Math.sin(th0) * r1;
                double z01 = -Math.cos(th0) * r1;
                double x11 = Math.sin(th1) * r1;
                double z11 = -Math.cos(th1) * r1;

                wr.pos(x00, y0, z00).tex(u0, v0).endVertex();
                wr.pos(x01, y1, z01).tex(u0, v1).endVertex();
                wr.pos(x11, y1, z11).tex(u1, v1).endVertex();
                wr.pos(x10, y0, z10).tex(u1, v0).endVertex();
            }
        }
        tess.draw();
    }

    private void flushPendingTexturesOnRenderThread() {
        List<Integer> toDelete = null;
        synchronized (this) {
            if (!pendingDeleteTexIds.isEmpty()) {
                toDelete = new ArrayList<>(pendingDeleteTexIds);
                pendingDeleteTexIds.clear();
            }
        }
        if (toDelete != null) {
            for (Integer id : toDelete) {
                if (id != null && id != 0) {
                    try {
                        GL11.glDeleteTextures(id);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
    }

    private void uploadFrameToCustomBgTexture(RTConfigGifDecoder.DecodedFrame frame) {
        if (frame == null || frame.width <= 0 || frame.height <= 0 || frame.argbPixels == null) return;
        ByteBuffer rgbaBuf = null;
        int prevAlign = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int prevRow = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int prevSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int prevSkipPx = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        int prevPbo = RTConfigShaderCompat.unbindPixelUnpackBufferSafe();
        try {
            rgbaBuf = frame.toRgbaDirectBuffer();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(0);

            boolean recreate = (customBgTexId == 0 || !GL11.glIsTexture(customBgTexId)
                    || customBgTexW != frame.width || customBgTexH != frame.height);
            if (recreate) {
                if (customBgTexId != 0) {
                    try {
                        GL11.glDeleteTextures(customBgTexId);
                    } catch (Throwable ignored) {
                    }
                }
                customBgTexId = GL11.glGenTextures();
                customBgTexW = frame.width;
                customBgTexH = frame.height;
            }

            GlStateManager.bindTexture(customBgTexId);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, customBgTexId);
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

            if (recreate) {
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, frame.width, frame.height, 0,
                        GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgbaBuf);
            } else {
                GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, frame.width, frame.height,
                        GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgbaBuf);
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            GlStateManager.bindTexture(0);
        } catch (Throwable ignored) {
            customBgTexId = 0;
        } finally {
            RTConfigShaderCompat.restorePixelUnpackBufferSafe(prevPbo);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, prevAlign);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, prevRow);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, prevSkipRows);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, prevSkipPx);
        }
    }

    private boolean drawCustomWallpaper(String path, int width, int height, boolean allowAnimation) {
        flushPendingTexturesOnRenderThread();

        if (!path.equals(loadedBgPath)) {
            invalidateMedia();
            flushPendingTexturesOnRenderThread();
            loadedBgPath = path;
        }
        long nowMs = System.currentTimeMillis();
        if (decodedMedia == null && !bgLoading && (lastBgRetryMs == 0L || nowMs - lastBgRetryMs > 2500L)) {
            bgLoading = true;
            lastBgRetryMs = nowMs;
            final String targetPath = path;
            Thread loadThread = new Thread(() -> {
                try {
                    File f = new File(targetPath);
                    if (f.isFile()) {
                        int maxDim = f.getName().toLowerCase(Locale.ENGLISH).endsWith(".gif") ? 960 : 1920;
                        RTConfigGifDecoder.DecodedMedia res = RTConfigGifDecoder.decodeFile(f, maxDim);
                        if (res != null && !res.frames.isEmpty()) {
                            RTConfigGifDecoder.DecodedFrame first = res.frames.get(0);
                            int[] extractedPal = extractAccentPalette(first.argbPixels, first.width, first.height);
                            synchronized (RTConfigMainMenuRenderer.this) {
                                if (targetPath.equals(loadedBgPath)) {
                                    decodedMedia = res;
                                    wallpaperPalette = extractedPal;
                                    lastGifFrameMs = System.currentTimeMillis();
                                }
                            }
                        }
                    }
                } catch (Throwable ignored) {
                } finally {
                    synchronized (RTConfigMainMenuRenderer.this) {
                        if (targetPath.equals(loadedBgPath)) {
                            bgLoading = false;
                        }
                    }
                }
            }, "RTConfig-Wallpaper-Loader");
            loadThread.setDaemon(true);
            loadThread.start();
        }
        if (decodedMedia != null && !decodedMedia.frames.isEmpty()
                && (customBgTexId == 0 || !GL11.glIsTexture(customBgTexId))) {
            int frameIdx = Math.max(0, Math.min(currentGifFrame, decodedMedia.frames.size() - 1));
            uploadFrameToCustomBgTexture(decodedMedia.frames.get(frameIdx));
            lastGifFrameMs = nowMs;
        }
        if (decodedMedia == null || customBgTexId == 0) {
            return false;
        }

        if (allowAnimation && decodedMedia.animated && decodedMedia.frames.size() > 1) {
            RTConfigGifDecoder.DecodedFrame cur = decodedMedia.frames.get(currentGifFrame);
            if (nowMs - lastGifFrameMs >= cur.delayMs) {
                lastGifFrameMs = nowMs;
                currentGifFrame = (currentGifFrame + 1) % decodedMedia.frames.size();
                uploadFrameToCustomBgTexture(decodedMedia.frames.get(currentGifFrame));
            }
        }

        RTConfigShaderCompat.beginShaderSafeGui();
        try {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.disableLighting();
            GlStateManager.disableDepth();
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.bindTexture(0);
            GlStateManager.bindTexture(customBgTexId);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, customBgTexId);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

            float imgAspect = (float) decodedMedia.width / Math.max(1.0f, decodedMedia.height);
            float winAspect = (float) width / Math.max(1.0f, height);
            float u0 = 0f, v0 = 0f, u1 = 1f, v1 = 1f;
            if (imgAspect > winAspect) {
                float crop = (1.0f - (winAspect / imgAspect)) * 0.5f;
                u0 = crop;
                u1 = 1.0f - crop;
            } else {
                float crop = (1.0f - (imgAspect / winAspect)) * 0.5f;
                v0 = crop;
                v1 = 1.0f - crop;
            }

            Tessellator tess = Tessellator.getInstance();
            WorldRenderer wr = tess.getWorldRenderer();
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            wr.pos(0, height, 0).tex(u0, v1).endVertex();
            wr.pos(width, height, 0).tex(u1, v1).endVertex();
            wr.pos(width, 0, 0).tex(u1, v0).endVertex();
            wr.pos(0, 0, 0).tex(u0, v0).endVertex();
            tess.draw();

            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            GlStateManager.bindTexture(0);
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            return true;
        } finally {
            RTConfigShaderCompat.endShaderSafeGui();
        }
    }

    public void renderCustomMainMenu(GuiMainMenu gui, int mouseX, int mouseY) {
        final int width = gui.width;
        final int height = gui.height;

        if ((Object) gui instanceof GuiScreenAccessor) {
            List<net.minecraft.client.gui.GuiButton> btns = ((GuiScreenAccessor) (Object) gui).getButtonList();
            if (btns != null && !btns.isEmpty()) {
                btns.clear();
            }
        }

        if (lastTrackedMainMenu != gui) {
            lastTrackedMainMenu = gui;
            mainMenuOpenMs = System.currentTimeMillis();
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.currentScreen != gui) {
            renderSubmenuPanoramaLayer(width, height, mouseX, mouseY);
            GlStateManager.color(1f, 1f, 1f, 1f);
            return;
        }

        renderBackgroundLayer(width, height, mouseX, mouseY, false, true);

        final long now = System.currentTimeMillis();
        float dt = lastAnimMs == 0L ? 0.016f : Math.min(0.08f, Math.max(0.001f, (now - lastAnimMs) / 1000.0f));
        lastAnimMs = now;

        final boolean animateOpen = RTConfigMainMenuConfig.menuAnimationsEnabled;
        final List<MenuButtonSlot> list = getSlots();
        final float uiScale = computeLayoutScale(width, height);
        final boolean leftMouseDown = org.lwjgl.input.Mouse.isButtonDown(0);
        final List<float[]> bloomTargets = new ArrayList<>();
        final List<EnchantGlintTarget> enchantTargets = new ArrayList<>();
        final RTConfigMenuThemeFX.ThemeVisualProfile activeProf = RTConfigMenuThemeFX.getActiveProfile();
        final double timeSec = (now % 120000L) / 1000.0;

        if (RTConfigTheme.isDarkMonoTheme()) {
            renderMonochromeReferenceMainMenu(gui, width, height, mouseX, mouseY, now, dt, uiScale, animateOpen, leftMouseDown, timeSec);
            GlStateManager.color(1f, 1f, 1f, 1f);
            return;
        }

        computeResponsiveSlotRects(list, width, height, 6, height - 6, lastRenderedSlotRects);

        MenuButtonSlot logoSlot = null;
        for (MenuButtonSlot s : list) {
            if (s.id == ACTION_LOGO) {
                logoSlot = s;
                break;
            }
        }
        if (logoSlot != null && logoSlot.visible && RTConfigMainMenuConfig.logoStyle == 1) {
            int[] lRect = lastRenderedSlotRects.get(ACTION_LOGO);
            if (lRect == null) lRect = computeScaledSlotRect(logoSlot, width, height);
            final float headProgress = animateOpen ? easeOutExpo(Math.min(1f, (now - mainMenuOpenMs) / 420f)) : 1f;
            final float headSlideY = (1f - headProgress) * (-10f * uiScale);
            final float heroCx = lRect[0] + lRect[2] * 0.5f;
            final float heroCy = lRect[1] + lRect[3] * 0.44f + headSlideY;
            final float heroTitleSize = Math.max(11f, Math.min(68f, lRect[3] * 0.52f));
            if (RTConfigMainMenuConfig.heroBackdropStyle != 3) {
                NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                    RTConfigMenuThemeFX.drawHeroBackdropEffect(NanoVGHelper.INSTANCE, vg, heroCx, heroCy, heroTitleSize, headProgress, timeSec, true);
                });
                GlStateManager.color(1f, 1f, 1f, 1f);
            }
            draw3DLogoBlock(width, height, heroCx, heroCy,
                    Math.min(lRect[2], lRect[3]) * 0.62f, timeSec, headProgress);
        }

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            RTConfigMenuThemeFX.ThemeVisualProfile prof = activeProf;

            float topProg = animateOpen ? easeOutExpo(Math.min(1f, (now - mainMenuOpenMs) / 340f)) : 1f;
            float dockProg = animateOpen ? easeOutExpo(Math.max(0f, Math.min(1f, ((now - mainMenuOpenMs) - 90L) / 360f))) : 1f;
            float headProgress = animateOpen ? easeOutExpo(Math.min(1f, (now - mainMenuOpenMs) / 420f)) : 1f;
            float headSlideY = (1f - headProgress) * (-10f * uiScale);
            float dockSlideY = (1f - dockProg) * (10f * uiScale);
            float topSlideY = (1f - topProg) * (-8f * uiScale);

            setRect(brandPillRect, 0f, 0f, 0f, 0f);
            setRect(accountPillRect, 0f, 0f, 0f, 0f);
            setRect(themePillRect, 0f, 0f, 0f, 0f);
            setRect(langBtnRect, 0f, 0f, 0f, 0f);
            setRect(editBtnRect, 0f, 0f, 0f, 0f);
            setRect(settingsBtnRect, 0f, 0f, 0f, 0f);

            // 1. Hero Logo Slot (movable, customizable text + Crystal / 3D Block / Minimal)
            for (int i = 0; i < list.size(); i++) {
                MenuButtonSlot slot = list.get(i);
                if (!slot.visible) continue;
                int[] rect = lastRenderedSlotRects.get(slot.id);
                if (rect == null) rect = computeScaledSlotRect(slot, width, height);

                if (isLogoSlot(slot.id)) {
                    drawHeroSlotVisual(nvg, vg, rect[0], rect[1] + headSlideY, rect[2], rect[3],
                            uiScale, headProgress, timeSec, animateOpen, prof, false);
                } else if (isUtilitySlot(slot.id)) {
                    if (slot.id == ACTION_ACCOUNT && RTConfigMainMenuConfig.hideAccountSwitcher) continue;
                    if (slot.id == ACTION_STUDIO && RTConfigMainMenuConfig.hideCustomizeButton) continue;
                    boolean isTop = (rect[1] < height * 0.5f);
                    float prog = isTop ? topProg : dockProg;
                    float slide = isTop ? topSlideY : dockSlideY;
                    boolean hov = mouseX >= rect[0] && mouseX <= rect[0] + rect[2]
                            && mouseY >= rect[1] && mouseY <= rect[1] + rect[3];
                    float anim = RTConfigStudioWidgets.smoothHover("mm_util_" + slot.id, hov);
                    float[] drawnRect = drawUtilitySlotVisual(nvg, vg, slot.id, rect[0], rect[1] + slide,
                            rect[2], rect[3], uiScale, hov, anim, prog, timeSec, prof);
                    if (slot.id == ACTION_BRAND) setRect(brandPillRect, drawnRect[0], rect[1], drawnRect[2], drawnRect[3]);
                    else if (slot.id == ACTION_ACCOUNT) setRect(accountPillRect, drawnRect[0], rect[1], drawnRect[2], drawnRect[3]);
                    else if (slot.id == ACTION_THEME) setRect(themePillRect, drawnRect[0], rect[1], drawnRect[2], drawnRect[3]);
                    else if (slot.id == ACTION_LANG) setRect(langBtnRect, drawnRect[0], rect[1], drawnRect[2], drawnRect[3]);
                    else if (slot.id == ACTION_STUDIO) setRect(editBtnRect, drawnRect[0], rect[1], drawnRect[2], drawnRect[3]);
                    else if (slot.id == ACTION_SETTINGS) setRect(settingsBtnRect, drawnRect[0], rect[1], drawnRect[2], drawnRect[3]);
                } else {
                    float slotProg = animateOpen
                            ? easeOutExpo(Math.max(0f, Math.min(1f, ((now - mainMenuOpenMs) - (i * 42L)) / 380f)))
                            : 1f;
                    int baseX = rect[0];
                    int y = rect[1];
                    int slotW = rect[2];
                    int slotH = rect[3];
                    boolean hov = mouseX >= baseX && mouseX < baseX + slotW && mouseY >= y && mouseY < y + slotH;
                    boolean prs = hov && leftMouseDown;

                    float prevAnim = hoverAnims.containsKey(slot.id) ? hoverAnims.get(slot.id) : 0f;
                    float nextAnim = prevAnim + ((hov ? 1f : 0f) - prevAnim) * Math.min(1f, dt * 16f);
                    hoverAnims.put(slot.id, nextAnim);

                    float prevPrs = pressAnims.containsKey(slot.id) ? pressAnims.get(slot.id) : 0f;
                    float nextPrs = prevPrs + ((prs ? 1f : 0f) - prevPrs) * Math.min(1f, dt * 24f);
                    pressAnims.put(slot.id, nextPrs);

                    float lift = nextAnim * (1.0f * uiScale) - nextPrs * (0.9f * uiScale);
                    float enterDrop = (1f - slotProg) * (10f * uiScale);
                    float x = baseX - lift * 0.5f;
                    float drawY = y + enterDrop + nextPrs * 0.8f - lift * 0.5f;
                    float drawW = slotW + lift;
                    float drawH = slotH + lift;

                    EnchantGlintTarget enchantTarget = drawGlassMenuButtonPass1(
                            nvg, vg, x, drawY, drawW, drawH, slot, hov, prs, nextAnim, slotProg, prof);
                    if (enchantTarget != null) {
                        enchantTargets.add(enchantTarget);
                    }
                }
            }
        });

        // Foreground labels for any split-pass targets (flat, no enchant glint sweep)
        if (!enchantTargets.isEmpty()) {
            renderEnchantGlintAndForeground(enchantTargets);
        }

        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    private void renderMonochromeReferenceMainMenu(GuiMainMenu gui, int width, int height,
                                                   int mouseX, int mouseY, long now, float dt,
                                                   float uiScale, boolean animateOpen, boolean leftMouseDown, double timeSec) {
        final float openProg = animateOpen ? easeOutExpo(Math.min(1f, (now - mainMenuOpenMs) / 380f)) : 1f;
        final float s = Math.max(0.62f, Math.min(1.45f, uiScale));
        final float logoSize = Math.max(46f, Math.min(108f, 84f * s));
        final float logoCx = width * 0.5f;
        final float logoCy = height * 0.36f - (1f - openProg) * (8f * s);
        final float titleSize = Math.max(12f, Math.min(22f, 17f * s));

        if (RTConfigMainMenuConfig.logoStyle == 1) {
            draw3DLogoBlock(width, height, logoCx, logoCy, logoSize * 0.72f, timeSec, openProg);
        }

        final int[] dockIds = {
                ACTION_SINGLEPLAYER,
                ACTION_MULTIPLAYER,
                ACTION_RTCONFIG,
                ACTION_OPTIONS,
                ACTION_QUIT
        };
        final boolean ru = RTConfigI18n.isRussian();
        final String[] dockLabels = ru
                ? new String[]{"Одиночная игра", "Мультиплеер", "Моды и конфиг", "Настройки", "Выход"}
                : new String[]{"Singleplayer", "Multiplayer", "Mods & Config", "Settings", "Quit"};
        final SVG[] dockIcons = {
                SVGs.MENU_PLAY,
                SVGs.USERS_02,
                SVGs.MENU_MODS,
                SVGs.MENU_SETTINGS,
                SVGs.X_CLOSE
        };

        lastRenderedSlotRects.clear();
        setRect(brandPillRect, 0f, 0f, 0f, 0f);
        setRect(accountPillRect, 0f, 0f, 0f, 0f);
        setRect(themePillRect, 0f, 0f, 0f, 0f);
        setRect(langBtnRect, 0f, 0f, 0f, 0f);
        setRect(editBtnRect, 0f, 0f, 0f, 0f);
        setRect(settingsBtnRect, 0f, 0f, 0f, 0f);

        final float btnSz = Math.max(24f, Math.min(36f, 30f * s));
        final float gap = Math.max(5f, Math.min(9f, 7f * s));
        final float totalDockW = dockIds.length * btnSz + (dockIds.length - 1) * gap;
        final float dockStartX = (width - totalDockW) * 0.5f;
        final float dockY = height - Math.max(14f, 18f * s) - btnSz + (1f - openProg) * (8f * s);
        final float btnR = Math.max(6f, btnSz * 0.25f);

        for (int i = 0; i < dockIds.length; i++) {
            int bx = Math.round(dockStartX + i * (btnSz + gap));
            int by = Math.round(dockY);
            int bw = Math.round(btnSz);
            lastRenderedSlotRects.put(dockIds[i], new int[]{bx, by, bw, bw});
        }

        // Clicking centered logo/title opens RTConfig dashboard
        setRect(brandPillRect, logoCx - logoSize * 0.65f, logoCy - logoSize * 0.55f,
                logoSize * 1.3f, logoSize * 1.25f + titleSize);

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;

            // 1. Centered white geometric RTC logo + crisp RTConfig wordmark
            if (RTConfigMainMenuConfig.logoStyle != 1) {
                RTConfigMenuThemeFX.drawRtcLogo(nvg, vg, logoCx, logoCy, logoSize, openProg);
            }
            nvg.drawCenteredText(vg, "RTConfig", logoCx, logoCy + logoSize * 0.60f,
                    scaleAlpha(0xFFF8FAFC, openProg), titleSize, Fonts.BOLD);

            // 2. Bottom-center 5 compact square icon buttons + floating tooltip above hovered button
            int hoveredIdx = -1;
            float hoveredAnim = 0f;
            float hoveredCx = 0f;
            for (int i = 0; i < dockIds.length; i++) {
                int id = dockIds[i];
                int[] rect = lastRenderedSlotRects.get(id);
                float bx = rect[0];
                float by = rect[1];
                float bw = rect[2];
                float bh = rect[3];
                boolean hov = mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + bh;
                boolean prs = hov && leftMouseDown;

                float prevAnim = hoverAnims.containsKey(id) ? hoverAnims.get(id) : 0f;
                float nextAnim = prevAnim + ((hov ? 1f : 0f) - prevAnim) * Math.min(1f, dt * 18f);
                hoverAnims.put(id, nextAnim);

                float lift = prs ? 0.5f : (-nextAnim * 0.8f);
                float drawY = by + lift;

                if (nextAnim > 0.04f) {
                    RTConfigMenuThemeFX.drawWhiteGlowBorder(nvg, vg, bx, drawY, bw, bh, btnR, nextAnim * 0.82f * openProg, 0xFFFFFFFF);
                }
                int fill = scaleAlpha(RTConfigTheme.blend(0xB80E1016, 0xDC181B24, nextAnim), openProg);
                int border = scaleAlpha(RTConfigTheme.blend(0x30FFFFFF, 0xEEFFFFFF, nextAnim), openProg);
                nvg.drawRoundedRect(vg, bx, drawY, bw, bh, fill, btnR);
                nvg.drawHollowRoundRect(vg, bx + 0.5f, drawY + 0.5f, bw - 1f, bh - 1f, border, btnR, 0.95f + nextAnim * 0.35f);

                float iconSz = Math.max(11f, bw * 0.44f);
                int iconCol = scaleAlpha(RTConfigTheme.blend(0xFFC8CDD6, 0xFFFFFFFF, nextAnim), openProg);
                nvg.drawSvg(vg, dockIcons[i], bx + (bw - iconSz) * 0.5f, drawY + (bh - iconSz) * 0.5f, iconSz, iconSz, iconCol);

                if (hov || nextAnim > hoveredAnim) {
                    if (hov) {
                        hoveredIdx = i;
                        hoveredAnim = Math.max(0.85f, nextAnim);
                        hoveredCx = bx + bw * 0.5f;
                    } else if (hoveredIdx < 0 && nextAnim > 0.08f) {
                        hoveredIdx = i;
                        hoveredAnim = nextAnim;
                        hoveredCx = bx + bw * 0.5f;
                    }
                }
            }
            if (hoveredIdx >= 0 && hoveredAnim > 0.06f) {
                RTConfigMenuThemeFX.drawFloatingTooltipPill(nvg, vg, hoveredCx, dockY - 3f,
                        dockLabels[hoveredIdx], hoveredAnim * openProg);
            }

            // 3. Bottom-left Language dropdown pill
            float pillH = Math.max(20f, Math.min(25f, 22f * s));
            float pillY = dockY + (btnSz - pillH) * 0.5f;
            float pillR = Math.min(8f, pillH * 0.36f);
            float pillFont = Math.max(7.6f, Math.min(9.8f, pillH * 0.39f));
            String langText = ru ? "Русский" : "English";
            float langW = Math.max(66f, nvg.getTextWidth(vg, langText, pillFont, Fonts.MEDIUM) + 38f);
            float langX = Math.max(12f, 18f * s);
            setRect(langBtnRect, langX, pillY, langW, pillH);
            boolean langHov = mouseX >= langX && mouseX <= langX + langW && mouseY >= pillY && mouseY <= pillY + pillH;
            float langAnim = RTConfigStudioWidgets.smoothHover("mm_mono_lang", langHov);
            if (langAnim > 0.04f) {
                RTConfigMenuThemeFX.drawWhiteGlowBorder(nvg, vg, langX, pillY, langW, pillH, pillR, langAnim * 0.7f * openProg, 0xFFFFFFFF);
            }
            nvg.drawRoundedRect(vg, langX, pillY, langW, pillH,
                    scaleAlpha(RTConfigTheme.blend(0xB20E1016, 0xDC181B24, langAnim), openProg), pillR);
            nvg.drawHollowRoundRect(vg, langX + 0.5f, pillY + 0.5f, langW - 1f, pillH - 1f,
                    scaleAlpha(RTConfigTheme.blend(0x2EFFFFFF, 0xDCFFFFFF, langAnim), openProg), pillR, 0.9f + langAnim * 0.3f);
            float gSz = Math.max(9f, pillH * 0.45f);
            nvg.drawSvg(vg, SVGs.MENU_EARTH, langX + 7.5f, pillY + (pillH - gSz) * 0.5f, gSz, gSz,
                    scaleAlpha(RTConfigTheme.blend(0xFFD0D5DD, 0xFFFFFFFF, langAnim), openProg));
            nvg.drawText(vg, langText, langX + 11f + gSz, pillY + pillH * 0.5f + 0.45f,
                    scaleAlpha(0xFFF4F6FA, openProg), pillFont, Fonts.MEDIUM);
            nvg.drawSvg(vg, SVGs.CHEVRON_DOWN, langX + langW - 14f, pillY + (pillH - 8f) * 0.5f, 8f, 8f,
                    scaleAlpha(0xFFB8BEC8, openProg));

            // 4. Bottom-right Account dropdown pill (with floating tooltip on hover)
            if (!RTConfigMainMenuConfig.hideAccountSwitcher) {
                String activeUser = RTConfigAccountManager.INSTANCE.getActiveUsername();
                if (activeUser == null || activeUser.trim().isEmpty()) activeUser = "Player";
                String shownUser = fitTextWidth(nvg, vg, activeUser, 108f * s, pillFont, Fonts.MEDIUM);
                float accW = Math.max(82f, nvg.getTextWidth(vg, shownUser, pillFont, Fonts.MEDIUM) + 46f);
                float accX = width - Math.max(12f, 18f * s) - accW;
                setRect(accountPillRect, accX, pillY, accW, pillH);
                boolean accHov = mouseX >= accX && mouseX <= accX + accW && mouseY >= pillY && mouseY <= pillY + pillH;
                float accAnim = RTConfigStudioWidgets.smoothHover("mm_mono_acc", accHov);
                if (accAnim > 0.04f) {
                    RTConfigMenuThemeFX.drawWhiteGlowBorder(nvg, vg, accX, pillY, accW, pillH, pillR, accAnim * 0.75f * openProg, 0xFFFFFFFF);
                }
                nvg.drawRoundedRect(vg, accX, pillY, accW, pillH,
                        scaleAlpha(RTConfigTheme.blend(0xB20E1016, 0xDC181B24, accAnim), openProg), pillR);
                nvg.drawHollowRoundRect(vg, accX + 0.5f, pillY + 0.5f, accW - 1f, pillH - 1f,
                        scaleAlpha(RTConfigTheme.blend(0x2EFFFFFF, 0xDCFFFFFF, accAnim), openProg), pillR, 0.9f + accAnim * 0.3f);
                float uSz = Math.max(9f, pillH * 0.45f);
                nvg.drawSvg(vg, SVGs.USER_SWITCH_FILL, accX + 7.5f, pillY + (pillH - uSz) * 0.5f, uSz, uSz,
                        scaleAlpha(0xFFEAECEF, openProg));
                nvg.drawText(vg, shownUser, accX + 11f + uSz, pillY + pillH * 0.5f + 0.45f,
                        scaleAlpha(0xFFF4F6FA, openProg), pillFont, Fonts.MEDIUM);
                nvg.drawCircle(vg, accX + accW - 19f, pillY + pillH * 0.5f, 2.2f, scaleAlpha(0xFF4ADE80, openProg));
                nvg.drawSvg(vg, SVGs.CHEVRON_DOWN, accX + accW - 13f, pillY + (pillH - 8f) * 0.5f, 8f, 8f,
                        scaleAlpha(0xFFB8BEC8, openProg));
                if (accAnim > 0.06f) {
                    RTConfigMenuThemeFX.drawFloatingTooltipPill(nvg, vg, accX + accW * 0.5f, pillY - 3f,
                            ru ? "Сменить аккаунт" : "Switch Account", accAnim * openProg);
                }
            }
        });
    }

    private static Font resolveHeroFont() {
        switch (RTConfigMainMenuConfig.logoFont) {
            case 1:
                return Fonts.HERO_CYBER;
            case 2:
                return Fonts.BOLD;
            default:
                return Fonts.HERO_DISPLAY;
        }
    }

    public static boolean isHeroCharBlack(String brand, int idx) {
        String custom = RTConfigMainMenuConfig.logoBlackChars != null ? RTConfigMainMenuConfig.logoBlackChars.trim() : "";
        if (!custom.isEmpty() && brand != null && !brand.isEmpty()) {
            String[] tokens = custom.split("[,;\\s]+");
            String brandLower = brand.toLowerCase(Locale.ENGLISH);
            for (String raw : tokens) {
                String tok = raw.trim();
                if (tok.isEmpty()) continue;
                int dash = tok.indexOf('-');
                if (dash > 0 && dash < tok.length() - 1) {
                    try {
                        int a = Integer.parseInt(tok.substring(0, dash).trim()) - 1;
                        int b = Integer.parseInt(tok.substring(dash + 1).trim()) - 1;
                        int lo = Math.min(a, b);
                        int hi = Math.max(a, b);
                        if (idx >= lo && idx <= hi) return true;
                        continue;
                    } catch (NumberFormatException ignored) {
                    }
                }
                boolean allDigits = true;
                for (int k = 0; k < tok.length(); k++) {
                    if (!Character.isDigit(tok.charAt(k))) {
                        allDigits = false;
                        break;
                    }
                }
                if (allDigits) {
                    try {
                        if (idx == Integer.parseInt(tok) - 1) return true;
                        continue;
                    } catch (NumberFormatException ignored) {
                    }
                }
                String tokLower = tok.toLowerCase(Locale.ENGLISH);
                int from = 0;
                while (true) {
                    int found = brandLower.indexOf(tokLower, from);
                    if (found < 0) break;
                    if (idx >= found && idx < found + tokLower.length()) return true;
                    from = found + 1;
                }
            }
            return false;
        }
        int accentCount = Math.max(0, RTConfigMainMenuConfig.logoAccentChars);
        return idx >= accentCount;
    }

    public static void drawHeroSlotVisual(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                          float uiScale, float headProgress, double timeSec,
                                          boolean animateOpen, RTConfigMenuThemeFX.ThemeVisualProfile prof,
                                          boolean is3DAlreadyDrawn) {
        int accent = prof.primary;
        int accentLight = prof.glowCore;
        int headAlpha = Math.max(20, Math.round(headProgress * 255f));
        float breath = animateOpen ? (0.5f + 0.5f * (float) Math.sin(timeSec * 2.3)) : 0.4f;
        float titleSize = Math.max(11f, Math.min(68f, h * 0.52f));
        float heroCenterX = x + w * 0.5f;
        float heroCy = y + h * 0.44f;

        String rawTitle = RTConfigMainMenuConfig.logoTitle != null ? RTConfigMainMenuConfig.logoTitle.trim() : "RTConfig";
        String brand = rawTitle;
        String subTxt = RTConfigMainMenuConfig.logoSubtitle != null ? RTConfigMainMenuConfig.logoSubtitle.trim() : "";

        Font heroFont = resolveHeroFont();
        RTConfigTheme.setSuppressGlobalFontOverride(true);
        try {
            float brandW = brand.isEmpty() ? Math.max(64f, w * 0.5f) : nvg.getTextWidth(vg, brand, titleSize, heroFont);
            boolean useRtcEmblem = (RTConfigMainMenuConfig.logoStyle == 0);
            boolean isDefaultBrand = brand.isEmpty()
                    || brand.equalsIgnoreCase("RTConfig")
                    || brand.equalsIgnoreCase("RTC");
            float emblemSize = Math.max(48f, Math.min(168f, Math.min(w * 0.72f, h * 1.18f)));
            float emblemCy = subTxt.isEmpty() ? (y + h * 0.50f) : (y + h * 0.42f);

            if (useRtcEmblem) {
                RTConfigMenuThemeFX.drawCrystalHeroOrnament(nvg, vg, heroCenterX, emblemCy, emblemSize, emblemSize * 0.42f, headProgress, timeSec);
            }

            if (!brand.isEmpty() && !(useRtcEmblem && isDefaultBrand)) {
                float brandStartX = heroCenterX - brandW * 0.5f;
                int themeLead = RTConfigTheme.isParadiseTheme() ? 0xFFFACC15 : accent;
                float drawTy = useRtcEmblem ? (emblemCy + emblemSize * 0.48f) : titleYOffset(heroCy, 0f);
                for (int i = 0; i < brand.length(); i++) {
                    String chStr = brand.substring(i, i + 1);
                    float prefixW = (i == 0) ? 0f : nvg.getTextWidth(vg, brand.substring(0, i), titleSize, heroFont);
                    boolean charBlack = isHeroCharBlack(brand, i);
                    int letterCol = RTConfigTheme.withAlpha(charBlack ? 0xFF0A0B0E : themeLead, headAlpha);
                    float tx = brandStartX + prefixW;
                    nvg.drawText(vg, chStr, tx, drawTy + 1.2f,
                            RTConfigTheme.withAlpha(0xFF000000, Math.round(headProgress * 120f)), titleSize, heroFont);
                    nvg.drawText(vg, chStr, tx, drawTy, letterCol, titleSize, heroFont);
                }
            }

            if (!subTxt.isEmpty()) {
                float subY;
                if (useRtcEmblem && isDefaultBrand) {
                    subY = emblemCy + emblemSize * 0.52f;
                } else if (brand.isEmpty()) {
                    subY = heroCy;
                } else {
                    subY = heroCy + titleSize * 0.66f;
                }
                int subBase = prof.lightSurface ? 0xFF475569 : RTConfigTheme.text80();
                nvg.drawCenteredText(vg, subTxt, heroCenterX, subY,
                        RTConfigTheme.withAlpha(subBase, Math.round(headProgress * 225f)),
                        Math.max(6.8f, Math.min(14.5f, 9.2f * uiScale)), Fonts.MEDIUM);
            }
        } finally {
            RTConfigTheme.setSuppressGlobalFontOverride(false);
        }
    }

    public static float[] drawUtilitySlotVisual(NanoVGHelper nvg, long vg, int id, float x, float y, float w, float h,
                                                float uiScale, boolean hov, float hoverAnim, float prog,
                                                double timeSec, RTConfigMenuThemeFX.ThemeVisualProfile prof) {
        int accent = prof.primary;
        int accentLight = prof.glowCore;
        boolean ru = RTConfigI18n.isRussian();
        float r = Math.min(RTConfigTheme.buttonCornerRadiusPx(h), h * 0.5f);
        if (r < 4f) r = h * 0.5f;
        float font = Math.max(6.8f, Math.min(16.0f, h * 0.42f));
        String activeUser = RTConfigAccountManager.INSTANCE.getActiveUsername();
        String activeType = RTConfigAccountManager.INSTANCE.getActiveAccountTypeLabel();

        if (id == ACTION_SETTINGS) {
            float sz = Math.min(w, h);
            drawGlassPill(nvg, vg, x, y, sz, sz, r, hoverAnim, prog, prof);
            float gearSvg = Math.max(9f, sz * 0.48f);
            nvg.drawSvg(vg, SVGs.GEAR_SIX_FILL, x + (sz - gearSvg) * 0.5f, y + (sz - gearSvg) * 0.5f, gearSvg, gearSvg,
                    scaleAlpha(hov ? accentLight : RTConfigTheme.text85(), prog));
            return new float[]{x, y, sz, sz};
        }

        drawGlassPill(nvg, vg, x, y, w, h, r, hoverAnim, prog, prof);
        if (id == ACTION_BRAND) {
            String badgeTxt = fitTextWidth(nvg, vg, "RTConfig α246", Math.max(24f, w - 34f), font, Fonts.SEMIBOLD);
            float cubeSz = Math.max(9f, Math.min(13f, h * 0.48f));
            nvg.drawSvg(vg, SVGs.MENU_CUBE, x + 8.5f, y + (h - cubeSz) * 0.5f, cubeSz, cubeSz, scaleAlpha(accentLight, prog));
            nvg.drawText(vg, badgeTxt, x + 12f + cubeSz, y + h * 0.52f,
                    scaleAlpha(prof.lightSurface ? 0xFF0F172A : RTConfigTheme.text95(), prog), font, Fonts.SEMIBOLD);
            float pulseDot = 0.65f + 0.35f * (float) Math.sin(timeSec * 3.0);
            nvg.drawCircle(vg, x + w - 9f, y + h * 0.5f, 2.2f,
                    scaleAlpha(RTConfigTheme.blend(accent, accentLight, pulseDot), prog));
        } else if (id == ACTION_ACCOUNT) {
            String accRaw = activeUser + " [" + activeType + "]";
            String accTxt = fitTextWidth(nvg, vg, accRaw, Math.max(24f, w - 36f), font, Fonts.SEMIBOLD);
            float avOff = 11f;
            nvg.drawCircle(vg, x + avOff, y + h * 0.5f, 6.0f, scaleAlpha(RTConfigTheme.withAlpha(accent, 58), prog));
            String init = (activeUser != null && !activeUser.isEmpty()) ? activeUser.substring(0, 1).toUpperCase() : "P";
            nvg.drawCenteredText(vg, init, x + avOff, y + h * 0.52f, scaleAlpha(accentLight, prog), Math.max(7.6f, font * 0.9f), Fonts.BOLD);
            nvg.drawText(vg, accTxt, x + avOff + 9f, y + h * 0.52f,
                    scaleAlpha(hov ? RTConfigTheme.text100() : RTConfigTheme.text90(), prog), font, Fonts.SEMIBOLD);
            float swSz = Math.max(7.5f, Math.min(10f, h * 0.4f));
            nvg.drawSvg(vg, SVGs.USER_SWITCH_FILL, x + w - 13f, y + (h - swSz) * 0.5f, swSz, swSz,
                    scaleAlpha(hov ? accentLight : RTConfigTheme.text60(), prog));
        } else if (id == ACTION_THEME) {
            String themeName = RTConfigI18n.tr(RTConfigTheme.getActivePresetName());
            String txt = fitTextWidth(nvg, vg, (ru ? "Тема: " : "Theme: ") + themeName, Math.max(24f, w - 22f), font, Fonts.SEMIBOLD);
            nvg.drawCircle(vg, x + 10f, y + h * 0.5f, 3.0f, scaleAlpha(accent, prog));
            nvg.drawText(vg, txt, x + 17f, y + h * 0.52f,
                    scaleAlpha(hov ? RTConfigTheme.text100() : RTConfigTheme.text90(), prog), font, Fonts.SEMIBOLD);
        } else if (id == ACTION_WELCOME) {
            String welcomeRaw = ru ? ("Привет, " + activeUser + "!") : ("Welcome, " + activeUser + "!");
            String txt = fitTextWidth(nvg, vg, welcomeRaw, Math.max(24f, w - 24f), font, Fonts.MEDIUM);
            nvg.drawCircle(vg, x + 10.5f, y + h * 0.5f, 3.0f, scaleAlpha(accentLight, prog));
            nvg.drawText(vg, txt, x + 18f, y + h * 0.52f,
                    scaleAlpha(prof.lightSurface ? 0xFF0F172A : RTConfigTheme.text85(), prog), font, Fonts.MEDIUM);
        } else if (id == ACTION_LANG) {
            String langLabel = ru ? "Русский" : "English";
            float globeSz = Math.max(9f, Math.min(12f, h * 0.45f));
            nvg.drawSvg(vg, SVGs.MENU_EARTH, x + 9f, y + (h - globeSz) * 0.5f, globeSz, globeSz,
                    scaleAlpha(hov ? accentLight : RTConfigTheme.text80(), prog));
            nvg.drawText(vg, fitTextWidth(nvg, vg, langLabel, Math.max(20f, w - 28f), font, Fonts.SEMIBOLD),
                    x + 22f, y + h * 0.52f, scaleAlpha(hov ? RTConfigTheme.text100() : RTConfigTheme.text90(), prog), font, Fonts.SEMIBOLD);
        } else if (id == ACTION_STUDIO) {
            String editLabel = ru ? "Макет" : "Layout";
            float penSz = Math.max(8.5f, Math.min(11f, h * 0.42f));
            nvg.drawSvg(vg, SVGs.NOTE_PENCIL_BOLD, x + 8.5f, y + (h - penSz) * 0.5f, penSz, penSz,
                    scaleAlpha(hov ? accentLight : RTConfigTheme.text80(), prog));
            nvg.drawText(vg, fitTextWidth(nvg, vg, editLabel, Math.max(20f, w - 25f), font, Fonts.SEMIBOLD),
                    x + 20f, y + h * 0.52f, scaleAlpha(hov ? RTConfigTheme.text100() : RTConfigTheme.text90(), prog), font, Fonts.SEMIBOLD);
        }
        return new float[]{x, y, w, h};
    }

    public static void draw3DLogoBlock(int screenW, int screenH, float centerX, float centerY, float sizePx,
                                       double timeSec, float alpha) {
        if (sizePx < 10f || alpha <= 0.02f) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getTextureManager() == null) return;

        int blockIdx = RTConfigMainMenuConfig.logoBlock;
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0.0D, screenW, screenH, 0.0D, -200.0D, 200.0D);

        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();

        try {
            GlStateManager.enableTexture2D();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            GlStateManager.enableCull();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

            float bobY = (float) Math.sin(timeSec * 1.9) * 2.2f;
            GlStateManager.translate(centerX, centerY + bobY, 0.0F);
            float hs = sizePx * 0.52f;
            GlStateManager.scale(hs, -hs, hs);
            GlStateManager.rotate(24.0F + (float) Math.sin(timeSec * 1.1) * 7.5F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate((float) (timeSec * 36.0 % 360.0), 0.0F, 1.0F, 0.0F);

            ResourceLocation sideTex;
            ResourceLocation topTex;
            ResourceLocation botTex;
            float rMul = 1.0f;
            float gMul = 1.0f;
            float bMul = 1.0f;

            switch (blockIdx) {
                case 0: // Grass
                    sideTex = new ResourceLocation("textures/blocks/grass_side.png");
                    topTex = new ResourceLocation("textures/blocks/grass_top.png");
                    botTex = new ResourceLocation("textures/blocks/dirt.png");
                    break;
                case 2: // Redstone
                    sideTex = topTex = botTex = new ResourceLocation("textures/blocks/redstone_block.png");
                    break;
                case 3: // Emerald
                    sideTex = topTex = botTex = new ResourceLocation("textures/blocks/emerald_block.png");
                    break;
                case 4: // Diamond
                    sideTex = topTex = botTex = new ResourceLocation("textures/blocks/diamond_block.png");
                    break;
                case 5: // Obsidian
                    sideTex = topTex = botTex = new ResourceLocation("textures/blocks/obsidian.png");
                    break;
                default: // 1 = Amethyst crystal block look
                    sideTex = topTex = botTex = new ResourceLocation("textures/blocks/quartz_block_chiseled.png");
                    rMul = 0.80f;
                    gMul = 0.48f;
                    bMul = 1.00f;
                    break;
            }

            Tessellator tess = Tessellator.getInstance();
            WorldRenderer wr = tess.getWorldRenderer();
            float a = Math.max(0.05f, Math.min(0.95f, alpha * 0.88f));

            // Top (+Y)
            mc.getTextureManager().bindTexture(topTex);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            float topR = blockIdx == 0 ? 0.55f : rMul;
            float topG = blockIdx == 0 ? 0.92f : gMul;
            float topB = blockIdx == 0 ? 0.42f : bMul;
            GlStateManager.color(topR, topG, topB, a);
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            wr.pos(-1, 1, -1).tex(0, 0).endVertex();
            wr.pos(-1, 1, 1).tex(0, 1).endVertex();
            wr.pos(1, 1, 1).tex(1, 1).endVertex();
            wr.pos(1, 1, -1).tex(1, 0).endVertex();
            tess.draw();

            // Bottom (-Y)
            mc.getTextureManager().bindTexture(botTex);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GlStateManager.color(rMul * 0.50f, gMul * 0.50f, bMul * 0.50f, a);
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            wr.pos(-1, -1, 1).tex(0, 0).endVertex();
            wr.pos(-1, -1, -1).tex(0, 1).endVertex();
            wr.pos(1, -1, -1).tex(1, 1).endVertex();
            wr.pos(1, -1, 1).tex(1, 0).endVertex();
            tess.draw();

            // Sides
            mc.getTextureManager().bindTexture(sideTex);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);

            // Front (+Z) & Back (-Z)
            GlStateManager.color(rMul * 0.86f, gMul * 0.86f, bMul * 0.86f, a);
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            wr.pos(-1, 1, 1).tex(0, 0).endVertex();
            wr.pos(-1, -1, 1).tex(0, 1).endVertex();
            wr.pos(1, -1, 1).tex(1, 1).endVertex();
            wr.pos(1, 1, 1).tex(1, 0).endVertex();
            wr.pos(1, 1, -1).tex(0, 0).endVertex();
            wr.pos(1, -1, -1).tex(0, 1).endVertex();
            wr.pos(-1, -1, -1).tex(1, 1).endVertex();
            wr.pos(-1, 1, -1).tex(1, 0).endVertex();
            tess.draw();

            // Left (-X) & Right (+X)
            GlStateManager.color(rMul * 0.68f, gMul * 0.68f, bMul * 0.68f, a);
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            wr.pos(-1, 1, -1).tex(0, 0).endVertex();
            wr.pos(-1, -1, -1).tex(0, 1).endVertex();
            wr.pos(-1, -1, 1).tex(1, 1).endVertex();
            wr.pos(-1, 1, 1).tex(1, 0).endVertex();
            wr.pos(1, 1, 1).tex(0, 0).endVertex();
            wr.pos(1, -1, 1).tex(0, 1).endVertex();
            wr.pos(1, -1, -1).tex(1, 1).endVertex();
            wr.pos(1, 1, -1).tex(1, 0).endVertex();
            tess.draw();
        } catch (Throwable ignored) {
        } finally {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.depthMask(false);
            GlStateManager.disableDepth();
            GlStateManager.disableCull();
            GlStateManager.bindTexture(prevTex);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
        }
    }

    private static float titleYOffset(float heroCy, float waveY) {
        return heroCy - 2f + waveY;
    }

    private static void drawGlassPill(NanoVGHelper nvg, long vg, float x, float y, float w, float h, float r,
                                      float hoverAnim, float appearAlpha, RTConfigMenuThemeFX.ThemeVisualProfile prof) {
        if (hoverAnim > 0.04f) {
            nvg.drawRoundedRect(vg, x - 2.5f, y - 2.5f, w + 5f, h + 5f,
                    RTConfigTheme.withAlpha(prof.primary, Math.round(hoverAnim * appearAlpha * 38f)), r + 2.5f);
        }
        int fillTop = scaleAlpha(RTConfigTheme.blend(prof.glassTop, prof.hoverTop, hoverAnim * 0.85f), appearAlpha);
        int fillBot = scaleAlpha(RTConfigTheme.blend(prof.glassBot, prof.hoverBot, hoverAnim * 0.85f), appearAlpha);
        int restBorder = RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFFFFFFFF, prof.secondary, 0.35f), prof.lightSurface ? 120 : 85);
        int hovBorder = RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.35f);
        int border = scaleAlpha(RTConfigTheme.blend(restBorder, hovBorder, hoverAnim), appearAlpha);
        nvg.drawGradientRoundedRect(vg, x, y, w, h, fillTop, fillBot, r, NanoVGHelper.GradientDirection.DOWN);
        if (w > r * 2.1f) {
            nvg.drawLine(vg, x + r, y + 0.9f, x + w - r, y + 0.9f, 0.85f,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(appearAlpha * (24f + hoverAnim * 44f))));
        }
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, 1.0f + hoverAnim * 0.25f);
    }

    public static final class EnchantGlintTarget {
        public final float x;
        public final float y;
        public final float w;
        public final float h;
        public final float radius;
        public final MenuButtonSlot slot;
        public final float hoverAnim;
        public final float appearAlpha;
        public final int glintA;
        public final int glintB;
        public final int glintC;
        public final int glintCore;
        public final int colorCount;
        public final float phase;
        public final float pulse;
        public final int textCol;
        public final int iconCol;

        public EnchantGlintTarget(float x, float y, float w, float h, float radius, MenuButtonSlot slot,
                                  float hoverAnim, float appearAlpha, int glintA, int glintB, int glintC, int glintCore,
                                  int colorCount, float phase, float pulse, int textCol, int iconCol) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.radius = radius;
            this.slot = slot;
            this.hoverAnim = hoverAnim;
            this.appearAlpha = appearAlpha;
            this.glintA = glintA;
            this.glintB = glintB;
            this.glintC = glintC;
            this.glintCore = glintCore;
            this.colorCount = colorCount;
            this.phase = phase;
            this.pulse = pulse;
            this.textCol = textCol;
            this.iconCol = iconCol;
        }
    }

    public static EnchantGlintTarget drawGlassMenuButtonPass1(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                                             MenuButtonSlot slot, boolean hovered, boolean pressed, float hoverAnim,
                                                             float appearAlpha, RTConfigMenuThemeFX.ThemeVisualProfile prof) {
        return drawGlassMenuButtonInternal(nvg, vg, x, y, w, h, slot, hovered, pressed, hoverAnim, appearAlpha, prof, true);
    }

    public static void drawMenuButtonVisual(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                            MenuButtonSlot slot, boolean hovered, boolean pressed, float hoverAnim,
                                            float appearAlpha) {
        drawGlassMenuButtonInternal(nvg, vg, x, y, w, h, slot, hovered, pressed, hoverAnim, appearAlpha,
                RTConfigMenuThemeFX.getActiveProfile(), false);
    }

    public static void renderEnchantGlintAndForeground(List<EnchantGlintTarget> targets) {
        if (targets == null || targets.isEmpty()) return;
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            for (int i = 0; i < targets.size(); i++) {
                EnchantGlintTarget t = targets.get(i);
                int borderCol = scaleAlpha(RTConfigTheme.blend(0xFF282C38, t.glintA, t.hoverAnim * 0.45f), t.appearAlpha);
                nvg.drawHollowRoundRect(vg, t.x + 0.5f, t.y + 0.5f, t.w - 1f, t.h - 1f, borderCol, t.radius, 1.0f);
                drawButtonIconAndLabel(nvg, vg, t.x, t.y, t.w, t.h, t.slot, t.hoverAnim, t.textCol, t.iconCol);
            }
        });
    }

    private static EnchantGlintTarget drawGlassMenuButtonInternal(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                                                  MenuButtonSlot slot, boolean hovered, boolean pressed, float hoverAnim,
                                                                  float appearAlpha, RTConfigMenuThemeFX.ThemeVisualProfile prof,
                                                                  boolean splitEnchantPass) {
        float r = RTConfigTheme.buttonCornerRadiusPx(h);
        boolean singleBtn = RTConfigTheme.isButtonSingleColor();
        boolean useAccent = slot.accent && !singleBtn;
        boolean isRtBtn = (slot.id == ACTION_RTCONFIG);
        boolean rtWhiteStyle = !singleBtn && isRtBtn && RTConfigMainMenuConfig.menuRtButtonStyle == 1;
        boolean enchantBlackNav = !singleBtn && !isRtBtn && RTConfigMainMenuConfig.menuNavButtonStyle == 0;
        boolean paradise = RTConfigTheme.isParadiseTheme();

        int textCol;
        int iconCol;
        if (singleBtn) {
            int restRaw = RTConfigTheme.buttonFill(useAccent, false, false, false, false, 0);
            int hovRaw = RTConfigTheme.buttonFill(useAccent, true, pressed, false, false, 0);
            int fill = scaleAlpha(RTConfigTheme.blend(restRaw, hovRaw, hoverAnim), appearAlpha);
            int borderRest = RTConfigTheme.buttonBorder(useAccent, false, false, false);
            int borderHov = RTConfigTheme.buttonBorder(useAccent, true, false, false);
            int border = scaleAlpha(RTConfigTheme.blend(borderRest, borderHov, hoverAnim), appearAlpha);
            nvg.drawRoundedRect(vg, x, y, w, h, fill, r);
            nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, hovered ? 1.25f : 0.95f);
            textCol = scaleAlpha(RTConfigTheme.buttonTextColor(useAccent, hovered, false, false), appearAlpha);
            iconCol = textCol;
        } else if (rtWhiteStyle) {
            int fill = scaleAlpha(RTConfigTheme.blend(0xFFF1F5F9, 0xFFFFFFFF, hoverAnim), appearAlpha);
            int border = scaleAlpha(RTConfigTheme.blend(0xFFCBD5E1, prof.primary, hoverAnim * 0.45f), appearAlpha);
            nvg.drawRoundedRect(vg, x, y, w, h, fill, r);
            nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, 1.0f);
            textCol = scaleAlpha(hovered ? 0xFF020617 : 0xFF0F172A, appearAlpha);
            iconCol = scaleAlpha(RTConfigTheme.blend(prof.primary, 0xFF0F172A, 0.15f), appearAlpha);
        } else if (enchantBlackNav) {
            int fill = scaleAlpha(RTConfigTheme.blend(0xE014161D, 0xF01C1F28, hoverAnim), appearAlpha);
            int border = scaleAlpha(RTConfigTheme.blend(0xFF282C38, prof.primary, hoverAnim * 0.42f), appearAlpha);
            nvg.drawRoundedRect(vg, x, y, w, h, fill, r);
            nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, 1.0f);
            textCol = scaleAlpha(hovered ? 0xFFFFFFFF : 0xFFE2E8F0, appearAlpha);
            iconCol = scaleAlpha(RTConfigTheme.blend(prof.primary, 0xFFFFFFFF, hovered ? 0.30f : 0.15f), appearAlpha);
        } else {
            int[] wpPal = INSTANCE.getActiveWallpaperPalette();
            RTConfigMenuThemeFX.drawGlowingGlassButton(nvg, vg, x, y, w, h, r, hoverAnim, appearAlpha, true, useAccent, false, wpPal);
            int baseText = prof.lightSurface && !useAccent ? 0xFF0F172A : (hovered || useAccent ? 0xFFFFFFFF : RTConfigTheme.text95());
            textCol = scaleAlpha(baseText, appearAlpha);
            iconCol = (useAccent || hovered)
                    ? textCol
                    : scaleAlpha(RTConfigTheme.blend(textCol, prof.primary, 0.25f), appearAlpha);
        }

        drawButtonIconAndLabel(nvg, vg, x, y, w, h, slot, hoverAnim, textCol, iconCol);
        return null;
    }

    private static void drawButtonIconAndLabel(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                               MenuButtonSlot slot, float hoverAnim, int textCol, int iconCol) {
        SVG icon = resolveButtonIcon(slot.id);
        float fontSize = Math.max(7.0f, Math.min(22.0f, h * 0.43f)) * RTConfigTheme.buttonFontScale();
        String label = slot.getDisplayLabel();

        if (icon != null && w >= 68) {
            float iconSize = Math.max(9.5f, Math.min(15.5f, h * 0.45f)) + hoverAnim * 0.7f;
            float iconX = x + Math.max(12f, Math.min(26f, w * 0.10f));
            nvg.drawSvg(vg, icon, iconX, y + (h - iconSize) * 0.5f, iconSize, iconSize, iconCol);

            float minTextLeft = iconX + iconSize + 7f;
            float fittedW = nvg.getTextWidth(vg, label, fontSize, Fonts.SEMIBOLD);
            float centeredLeft = x + (w - fittedW) * 0.5f;
            if (centeredLeft >= minTextLeft && centeredLeft + fittedW <= x + w - 10f) {
                nvg.drawCenteredText(vg, label, x + w * 0.5f, y + h * 0.5f + 0.45f, textCol, fontSize, Fonts.SEMIBOLD);
            } else {
                float textMaxW = Math.max(24f, (x + w - 10f) - minTextLeft);
                nvg.drawText(vg, fitTextWidth(nvg, vg, label, textMaxW, fontSize, Fonts.SEMIBOLD),
                        minTextLeft, y + h * 0.5f + 0.45f, textCol, fontSize, Fonts.SEMIBOLD);
            }
        } else {
            String fitted = fitTextWidth(nvg, vg, label, Math.max(24f, w - 12f), fontSize, Fonts.SEMIBOLD);
            nvg.drawCenteredText(vg, fitted, x + w * 0.5f, y + h * 0.5f + 0.45f, textCol, fontSize, Fonts.SEMIBOLD);
        }
    }

    private static String fitTextWidth(NanoVGHelper nvg, long vg, String text, float maxW, float size, cc.polyfrost.oneconfig.renderer.font.Font font) {
        if (text == null || text.isEmpty()) return "";
        if (nvg.getTextWidth(vg, text, size, font) <= maxW) return text;
        String cut = text;
        while (cut.length() > 2 && nvg.getTextWidth(vg, cut + "...", size, font) > maxW) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }

    private static int scaleAlpha(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int scaled = Math.max(0, Math.min(255, Math.round(a * factor)));
        return (argb & 0x00FFFFFF) | (scaled << 24);
    }

    private static boolean isAlignedVerticalStack(List<MenuButtonSlot> list, Map<Integer, int[]> rects) {
        int prevX = Integer.MIN_VALUE;
        int prevY = Integer.MIN_VALUE;
        int count = 0;
        for (MenuButtonSlot s : list) {
            if (!s.visible) continue;
            int[] r = rects.get(s.id);
            if (r == null) continue;
            if (prevX != Integer.MIN_VALUE) {
                if (Math.abs(r[0] - prevX) > 14 || r[1] <= prevY) {
                    return false;
                }
            }
            prevX = r[0];
            prevY = r[1];
            count++;
        }
        return count >= 2;
    }

    /**
     * Shared responsive layout computation used by both the live Main Menu and Menu Studio
     * so previews, hitboxes, and proportions remain 1:1 across all Minecraft GUI Scales and F11 resizes.
     */
    public static void computeResponsiveSlotRects(List<MenuButtonSlot> list, int screenW, int screenH,
                                                  int minTopY, int maxBottomY, Map<Integer, int[]> outRects) {
        outRects.clear();
        float layoutScale = computeLayoutScale(screenW, screenH);
        int safeTop = Math.max(4, minTopY);
        int safeBot = Math.max(safeTop + 24, maxBottomY);

        List<MenuButtonSlot> navOrdered = new ArrayList<>();
        for (MenuButtonSlot slot : list) {
            if (!slot.visible) continue;
            int[] r = computeScaledSlotRect(slot, screenW, screenH);
            if (isMainNavSlot(slot.id)) {
                r[2] = Math.min(r[2], Math.max(54, screenW - 12));
                r[0] = Math.max(4, Math.min(Math.max(4, screenW - r[2] - 4), r[0]));
                r[1] = Math.max(safeTop, Math.min(Math.max(safeTop, safeBot - r[3]), r[1]));
                navOrdered.add(slot);
            }
            outRects.put(slot.id, r);
        }

        // Prevent vertical button collisions / overlap when GUI scale changes or slots sit tightly stacked
        if (navOrdered.size() >= 2) {
            navOrdered.sort((a, b) -> {
                int[] ra = outRects.get(a.id);
                int[] rb = outRects.get(b.id);
                int cmpY = Integer.compare(ra[1], rb[1]);
                return cmpY != 0 ? cmpY : Integer.compare(a.id, b.id);
            });

            int minGap = Math.max(3, Math.round(5f * layoutScale));
            int highestNavY = outRects.get(navOrdered.get(0).id)[1];
            for (int i = 1; i < navOrdered.size(); i++) {
                int[] cur = outRects.get(navOrdered.get(i).id);
                int reqY = cur[1];
                for (int j = 0; j < i; j++) {
                    int[] prev = outRects.get(navOrdered.get(j).id);
                    int xOverlap = Math.min(prev[0] + prev[2], cur[0] + cur[2]) - Math.max(prev[0], cur[0]);
                    if (xOverlap > 6) {
                        int minAllowedY = prev[1] + prev[3] + minGap;
                        if (reqY < minAllowedY) {
                            reqY = minAllowedY;
                        }
                    }
                }
                cur[1] = reqY;
            }

            // If bottom buttons overflow safeBot, pull stack upward or compress heights & spacing cleanly
            int maxOverflow = 0;
            for (MenuButtonSlot s : navOrdered) {
                int[] r = outRects.get(s.id);
                int over = (r[1] + r[3]) - safeBot;
                if (over > maxOverflow) maxOverflow = over;
            }
            if (maxOverflow > 0) {
                int topSpace = Math.max(0, highestNavY - safeTop);
                int shiftUp = Math.min(maxOverflow, topSpace);
                if (shiftUp > 0) {
                    for (MenuButtonSlot s : navOrdered) {
                        outRects.get(s.id)[1] -= shiftUp;
                    }
                }
                int remainingOver = maxOverflow - shiftUp;
                if (remainingOver > 0 && isAlignedVerticalStack(navOrdered, outRects)) {
                    int n = navOrdered.size();
                    int availH = Math.max(n * 16, safeBot - safeTop);
                    int gap = Math.max(2, Math.min(minGap, (availH - n * 15) / Math.max(1, n - 1)));
                    int itemH = Math.max(14, Math.min(outRects.get(navOrdered.get(0).id)[3], (availH - gap * (n - 1)) / n));
                    int curY = safeTop;
                    for (MenuButtonSlot s : navOrdered) {
                        int[] r = outRects.get(s.id);
                        r[1] = curY;
                        r[3] = itemH;
                        curY += itemH + gap;
                    }
                } else {
                    for (MenuButtonSlot s : navOrdered) {
                        int[] r = outRects.get(s.id);
                        if (r[1] + r[3] > safeBot) {
                            r[1] = Math.max(safeTop, safeBot - r[3]);
                        }
                    }
                }
            }

            // Keep Logo slot clear above the main vertical nav stack if horizontally overlapping
            int[] logoRect = outRects.get(ACTION_LOGO);
            if (logoRect != null) {
                int firstNavTop = Integer.MAX_VALUE;
                for (MenuButtonSlot s : navOrdered) {
                    int[] nr = outRects.get(s.id);
                    int xOverlap = Math.min(logoRect[0] + logoRect[2], nr[0] + nr[2]) - Math.max(logoRect[0], nr[0]);
                    if (xOverlap > 10 && nr[1] < firstNavTop) {
                        firstNavTop = nr[1];
                    }
                }
                if (firstNavTop < Integer.MAX_VALUE) {
                    int padAbove = Math.max(4, Math.round(6f * layoutScale));
                    if (logoRect[1] + logoRect[3] > firstNavTop - padAbove && logoRect[1] < firstNavTop) {
                        logoRect[1] = Math.max(4, firstNavTop - padAbove - logoRect[3]);
                    }
                }
            }
        }
    }

    public static float computeLayoutScale(int screenW, int screenH) {
        if (screenW <= 0 || screenH <= 0) return 1.0f;
        float relW = screenW / 760.0f;
        float relH = screenH / 428.0f;
        return Math.max(0.54f, Math.min(1.65f, Math.min(relW, relH)));
    }

    public static int[] computeScaledSlotRect(MenuButtonSlot slot, int screenW, int screenH) {
        float layoutScale = computeLayoutScale(screenW, screenH);
        boolean util = isUtilitySlot(slot.id);
        boolean logo = isLogoSlot(slot.id);
        float wScale = (util || logo) ? layoutScale : (layoutScale * RTConfigTheme.buttonWidthScale());
        float hScale = (util || logo) ? layoutScale : (layoutScale * RTConfigTheme.buttonHeightScale());
        int minW = util ? 18 : 54;
        int minH = logo ? 24 : 15;
        int w = Math.max(minW, Math.round(slot.width * wScale));
        int h = Math.max(minH, Math.round(slot.height * hScale));
        w = Math.min(w, Math.max(minW, screenW - 8));
        boolean isCentered = slot.centered || (Math.abs(slot.xPct - 0.38f) < 0.002f && slot.width == 236);
        int x = isCentered ? Math.round((screenW - w) * 0.5f) : Math.round(screenW * slot.xPct);
        int maxRight = screenW - 4;
        if (x + w > maxRight) {
            x = Math.max(4, maxRight - w);
        }
        x = Math.max(4, x);
        int y = Math.round(screenH * slot.yPct);
        int maxBottom = screenH - 4;
        if (y + h > maxBottom) {
            y = Math.max(4, maxBottom - h);
        }
        y = Math.max(4, y);
        return new int[]{x, y, w, h};
    }

    private static SVG resolveButtonIcon(int actionId) {
        switch (actionId) {
            case ACTION_SINGLEPLAYER:
                return SVGs.MENU_PLAY;
            case ACTION_MULTIPLAYER:
                return SVGs.MENU_EARTH;
            case ACTION_MODS:
                return SVGs.MENU_MODS;
            case ACTION_RTCONFIG:
                return SVGs.ONECONFIG_HEAD_DARK;
            case ACTION_OPTIONS:
                return SVGs.MENU_SETTINGS;
            case ACTION_QUIT:
                return SVGs.X_CLOSE;
            default:
                return null;
        }
    }

    public boolean handleMainMenuClick(GuiMainMenu gui, int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) return true;
        Minecraft mc = Minecraft.getMinecraft();
        int width = gui.width;
        int height = gui.height;

        List<MenuButtonSlot> list = getSlots();
        for (int i = 0; i < list.size(); i++) {
            MenuButtonSlot slot = list.get(i);
            if (!slot.visible || !isMainNavSlot(slot.id)) continue;
            int[] rect = lastRenderedSlotRects.get(slot.id);
            if (rect == null) rect = computeScaledSlotRect(slot, width, height);
            if (mouseX >= rect[0] && mouseX < rect[0] + rect[2] && mouseY >= rect[1] && mouseY < rect[1] + rect[3]) {
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.06f);
                dispatchMenuAction(gui, slot.id);
                return true;
            }
        }

        if (inBox(mouseX, mouseY, brandPillRect)) {
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
            GuiUtils.displayScreen(OneConfigGui.create());
            return true;
        }

        if (inBox(mouseX, mouseY, accountPillRect)) {
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
            mc.displayGuiScreen(new RTConfigAccountSwitcherGui(gui));
            return true;
        }

        if (inBox(mouseX, mouseY, themePillRect)) {
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
            OneConfigGui cfgGui = OneConfigGui.create();
            GuiUtils.displayScreen(cfgGui, 1);
            new TickDelay(() -> {
                if (OneConfigGui.INSTANCE != null) {
                    OneConfigGui.INSTANCE.openPage(new ThemesPage());
                }
            }, 2);
            return true;
        }

        if (inBox(mouseX, mouseY, langBtnRect)) {
            Preferences.language = (Preferences.language == 0) ? 1 : 0;
            Preferences.getInstance().save();
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.12f);
            return true;
        }

        if (inBox(mouseX, mouseY, editBtnRect)) {
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
            mc.displayGuiScreen(new RTConfigMainMenuEditorGui(gui));
            return true;
        }

        if (inBox(mouseX, mouseY, settingsBtnRect)) {
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
            OneConfigGui cfgGui = OneConfigGui.create();
            GuiUtils.displayScreen(cfgGui, 1);
            new TickDelay(() -> {
                OptionPage page = RTConfigAssetBridgeImpl.INSTANCE.openClientModulePage("misc_mainmenu");
                if (page != null && OneConfigGui.INSTANCE != null) {
                    OneConfigGui.INSTANCE.openPage(new ModConfigPage(page, false, "misc_mainmenu"));
                }
            }, 2);
            return true;
        }

        return true;
    }

    private void dispatchMenuAction(GuiMainMenu parent, int id) {
        Minecraft mc = Minecraft.getMinecraft();
        switch (id) {
            case ACTION_SINGLEPLAYER:
                mc.displayGuiScreen(new GuiSelectWorld(parent));
                break;
            case ACTION_MULTIPLAYER:
                mc.displayGuiScreen(new GuiMultiplayer(parent));
                break;
            case ACTION_MODS:
                mc.displayGuiScreen(new GuiModList(parent));
                break;
            case ACTION_OPTIONS:
                mc.displayGuiScreen(new GuiOptions(parent, mc.gameSettings));
                break;
            case ACTION_QUIT:
                mc.shutdown();
                break;
            case ACTION_RTCONFIG:
                GuiUtils.displayScreen(OneConfigGui.create());
                break;
        }
    }

    private static float easeOutExpo(float x) {
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        return 1f - (float) Math.pow(2.0, -10.0 * x);
    }

    private static void setRect(float[] out, float x, float y, float w, float h) {
        out[0] = x;
        out[1] = y;
        out[2] = w;
        out[3] = h;
    }

    private static boolean inBox(int mx, int my, float[] rect) {
        return rect[2] > 0f && rect[3] > 0f
                && mx >= rect[0] && mx <= rect[0] + rect[2]
                && my >= rect[1] && my <= rect[1] + rect[3];
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return w > 0f && h > 0f
                && mx >= x && mx <= x + w
                && my >= y && my <= y + h;
    }

    private static void drawVerticalGradient(int left, int top, int right, int bottom, int topArgb, int botArgb) {
        float a1 = ((topArgb >>> 24) & 0xFF) / 255f;
        float r1 = ((topArgb >>> 16) & 0xFF) / 255f;
        float g1 = ((topArgb >>> 8) & 0xFF) / 255f;
        float b1 = (topArgb & 0xFF) / 255f;
        float a2 = ((botArgb >>> 24) & 0xFF) / 255f;
        float r2 = ((botArgb >>> 16) & 0xFF) / 255f;
        float g2 = ((botArgb >>> 8) & 0xFF) / 255f;
        float b2 = (botArgb & 0xFF) / 255f;

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(right, top, 0).color(r1, g1, b1, a1).endVertex();
        wr.pos(left, top, 0).color(r1, g1, b1, a1).endVertex();
        wr.pos(left, bottom, 0).color(r2, g2, b2, a2).endVertex();
        wr.pos(right, bottom, 0).color(r2, g2, b2, a2).endVertex();
        tess.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
    }

    private static void drawHorizontalGradient(int left, int top, int right, int bottom, int leftArgb, int rightArgb) {
        float a1 = ((leftArgb >>> 24) & 0xFF) / 255f;
        float r1 = ((leftArgb >>> 16) & 0xFF) / 255f;
        float g1 = ((leftArgb >>> 8) & 0xFF) / 255f;
        float b1 = (leftArgb & 0xFF) / 255f;
        float a2 = ((rightArgb >>> 24) & 0xFF) / 255f;
        float r2 = ((rightArgb >>> 16) & 0xFF) / 255f;
        float g2 = ((rightArgb >>> 8) & 0xFF) / 255f;
        float b2 = (rightArgb & 0xFF) / 255f;

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(right, top, 0).color(r2, g2, b2, a2).endVertex();
        wr.pos(left, top, 0).color(r1, g1, b1, a1).endVertex();
        wr.pos(left, bottom, 0).color(r1, g1, b1, a1).endVertex();
        wr.pos(right, bottom, 0).color(r2, g2, b2, a2).endVertex();
        tess.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
    }
}
