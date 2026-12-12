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
import org.lwjgl.system.MemoryUtil;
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
    public static final int GRID_SIZE = 12;

    public static final int ACTION_SINGLEPLAYER = 1;
    public static final int ACTION_MULTIPLAYER = 2;
    public static final int ACTION_MODS = 6;
    public static final int ACTION_OPTIONS = 0;
    public static final int ACTION_QUIT = 4;
    public static final int ACTION_RTCONFIG = 901;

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
            if (centered) {
                return Math.max(GRID_SIZE, Math.round((screenW - width) * 0.5f));
            }
            int raw = Math.round(screenW * xPct);
            int snapped = Math.round(raw / (float) GRID_SIZE) * GRID_SIZE;
            return Math.max(GRID_SIZE, Math.min(Math.max(GRID_SIZE, screenW - width - GRID_SIZE), snapped));
        }

        public int computeY(int screenH) {
            int raw = Math.round(screenH * yPct);
            int snapped = Math.round(raw / (float) GRID_SIZE) * GRID_SIZE;
            return Math.max(GRID_SIZE, Math.min(Math.max(GRID_SIZE, screenH - height - GRID_SIZE), snapped));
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
        File dir = new File(base, "OneConfig");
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
                        boolean old168 = (s.width == 168 && s.height == 24);
                        boolean old192 = (s.width == 192 && s.height == 29 && Math.abs(s.xPct - 0.055f) < 0.01f);
                        boolean old38 = (s.width == 236 && s.height == 30 && Math.abs(s.xPct - 0.38f) < 0.005f && !s.centered);
                        if (!old168 && !old192 && !old38) {
                            allLegacyDefaults = false;
                            break;
                        }
                    }
                    if (allLegacyDefaults) {
                        for (int i = 0; i < loaded.size(); i++) {
                            MenuButtonSlot s = loaded.get(i);
                            s.width = 236;
                            s.height = 30;
                            s.xPct = 0.50f;
                            s.centered = true;
                            s.yPct = 0.34f + i * 0.078f;
                        }
                    }
                    slots.addAll(loaded);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        resetDefaultSlots();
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

    public void renderBackgroundLayer(int width, int height) {
        renderBackgroundLayer(width, height, width / 2, height / 2, false);
    }

    public void renderSubmenuPanoramaLayer(int width, int height, int mouseX, int mouseY) {
        renderBackgroundLayer(width, height, mouseX, mouseY, true);
    }

    /**
     * Resolves static JPG theme backdrops and maps Active Theme (5) accurately across all 8 presets:
     *  0 Crimson -> 2 (BG_CRIMSON_ABYSS), 1 Obsidian -> 6 (procedural), 2 Cobalt -> 4 (BG_WARPED_FOREST),
     *  3 Amethyst -> 3 (BG_AMETHYST_HOLLOW), 4 Emerald -> 1 (BG_NETHER_VINES),
     *  5 Light -> 7 (procedural), 6 RGB -> 8 (procedural), 7 Glass -> 9 (crystal/panorama).
     */
    public static int resolveEffectivePresetIndex(int configuredPreset) {
        if (configuredPreset != 5) {
            return configuredPreset;
        }
        int theme = RTConfigTheme.getActivePresetIndex();
        switch (theme) {
            case 0: return 2; // Crimson
            case 1: return 6; // Obsidian
            case 2: return 4; // Cobalt
            case 3: return 3; // Amethyst
            case 4: return 1; // Emerald
            case 5: return 7; // Light
            case 6: return 8; // RGB
            case 7: return 9; // Glass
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
            default:
                return null;
        }
    }

    private static String sanitizeBackgroundPath(String raw) {
        if (raw == null) return "";
        String p = raw.trim();
        if ((p.startsWith("\"") && p.endsWith("\"")) || (p.startsWith("'") && p.endsWith("'"))) {
            p = p.substring(1, p.length() - 1).trim();
        }
        if (p.startsWith("file:///")) {
            p = p.substring("file:///".length());
        } else if (p.startsWith("file://")) {
            p = p.substring("file://".length());
        }
        return p;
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

        boolean lowSpec = RTConfigOptimizationConfig.getInstance().enabled && RTConfigOptimizationConfig.lowSpecModeEnabled;
        int effPreset = resolveEffectivePresetIndex(RTConfigMainMenuConfig.backgroundPreset);
        boolean proceduralBackdrop = (effPreset == 6 || effPreset == 7 || effPreset == 8);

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
            final int mode = proceduralBackdrop ? effPreset : (effPreset == 9 ? 9 : 0);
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
            if (rgbaBuf != null) {
                try {
                    MemoryUtil.memFree(rgbaBuf);
                } catch (Throwable ignored) {
                }
            }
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
                            synchronized (RTConfigMainMenuRenderer.this) {
                                if (targetPath.equals(loadedBgPath)) {
                                    decodedMedia = res;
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
        if (decodedMedia != null && !decodedMedia.frames.isEmpty() && customBgTexId == 0) {
            uploadFrameToCustomBgTexture(decodedMedia.frames.get(0));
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

        renderBackgroundLayer(width, height, mouseX, mouseY, false, false);

        final long now = System.currentTimeMillis();
        float dt = lastAnimMs == 0L ? 0.016f : Math.min(0.08f, Math.max(0.001f, (now - lastAnimMs) / 1000.0f));
        lastAnimMs = now;

        final boolean animateOpen = RTConfigMainMenuConfig.menuAnimationsEnabled;
        final List<MenuButtonSlot> list = getSlots();
        final boolean ru = RTConfigI18n.isRussian();
        final String editLabel = ru ? "Студия" : "Studio";

        final float uiScale = computeLayoutScale(width, height);
        final boolean compact = (height < 330 || width < 480);
        final String themeName = RTConfigI18n.tr(RTConfigTheme.getActivePresetName());
        final String activeUser = RTConfigAccountManager.INSTANCE.getActiveUsername();
        final String activeType = RTConfigAccountManager.INSTANCE.getActiveAccountTypeLabel();

        final float dockH = Math.max(20f, Math.round(24f * uiScale));
        final float dockY = height - dockH - Math.max(8f, Math.round(12f * uiScale));
        final float topPillY = Math.max(8f, Math.round(12f * uiScale));
        final float topPillH = Math.max(20f, Math.round(23f * uiScale));
        final boolean leftMouseDown = org.lwjgl.input.Mouse.isButtonDown(0);
        final List<float[]> bloomTargets = new ArrayList<>();
        final RTConfigMenuThemeFX.ThemeVisualProfile activeProf = RTConfigMenuThemeFX.getActiveProfile();

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            RTConfigMenuThemeFX.ThemeVisualProfile prof = activeProf;
            int accent = prof.primary;
            int accentLight = prof.glowCore;

            // Background Dimming + Vignette + Theme Particles inside same NanoVG frame
            RTConfigMenuThemeFX.drawBackdropOverlay(nvg, vg, width, height,
                    RTConfigMainMenuConfig.backgroundDim, RTConfigMainMenuConfig.menuVignetteIntensity, false, prof);
            RTConfigMenuThemeFX.renderThemeParticles(nvg, vg, width, height, 1.0f);

            float topProg = animateOpen ? easeOutExpo(Math.min(1f, (now - mainMenuOpenMs) / 340f)) : 1f;
            float dockProg = animateOpen ? easeOutExpo(Math.max(0f, Math.min(1f, ((now - mainMenuOpenMs) - 90L) / 360f))) : 1f;
            float dockSlideY = (1f - dockProg) * (10f * uiScale);
            float topSlideY = (1f - topProg) * (-8f * uiScale);
            float pillFont = Math.max(8.4f, 9.6f * uiScale);
            float sidePad = Math.max(10f, Math.round(15f * uiScale));
            float pillR = topPillH * 0.5f;
            float curTopY = topPillY + topSlideY;

            // 1A. Top-Left Client Version Capsule ("[Cube] RTConfig v2.43 •")
            String badgeTxt = "RTConfig v2.43";
            float badgeW = Math.min(width * 0.34f, nvg.getTextWidth(vg, badgeTxt, pillFont, Fonts.SEMIBOLD) + 38f * uiScale);
            setRect(brandPillRect, sidePad, topPillY, badgeW, topPillH);
            float badgeHov = RTConfigStudioWidgets.smoothHover("mm_brand_pill", inBox(mouseX, mouseY, brandPillRect));
            drawGlassPill(nvg, vg, sidePad, curTopY, badgeW, topPillH, pillR, badgeHov, topProg, prof);
            float cubeSz = Math.max(9.5f, 11f * uiScale);
            nvg.drawSvg(vg, SVGs.MENU_CUBE, sidePad + 9f * uiScale, curTopY + (topPillH - cubeSz) * 0.5f, cubeSz, cubeSz,
                    scaleAlpha(accentLight, topProg));
            nvg.drawText(vg, badgeTxt, sidePad + 23f * uiScale, curTopY + topPillH * 0.5f + 0.4f,
                    scaleAlpha(prof.lightSurface ? 0xFF0F172A : RTConfigTheme.text95(), topProg), pillFont, Fonts.SEMIBOLD);
            double timeSec = (now % 120000L) / 1000.0;
            float pulseDot = 0.65f + 0.35f * (float) Math.sin(timeSec * 3.0);
            nvg.drawCircle(vg, sidePad + badgeW - 10f * uiScale, curTopY + topPillH * 0.5f, 2.3f * uiScale,
                    scaleAlpha(RTConfigTheme.blend(accent, accentLight, pulseDot), topProg));

            // 1B. Top-Right Clickable Account Switcher (IAS) Pill + Theme Pill
            String themeTextRaw = (compact ? "" : (ru ? "Тема: " : "Theme: ")) + themeName;
            float maxThemeW = Math.max(76f, width * 0.30f);
            float pillPadTheme = Math.round(24f * uiScale);
            String themeText = fitTextWidth(nvg, vg, themeTextRaw, Math.max(36f, maxThemeW - pillPadTheme), pillFont, Fonts.SEMIBOLD);
            float themeW = Math.min(maxThemeW, nvg.getTextWidth(vg, themeText, pillFont, Fonts.SEMIBOLD) + pillPadTheme);
            float themeX = width - themeW - sidePad;
            setRect(themePillRect, themeX, topPillY, themeW, topPillH);
            boolean themeHov = inBox(mouseX, mouseY, themePillRect);
            float themeHoverAnim = RTConfigStudioWidgets.smoothHover("mm_theme_pill", themeHov);
            drawGlassPill(nvg, vg, themeX, curTopY, themeW, topPillH, pillR, themeHoverAnim, topProg, prof);
            nvg.drawCircle(vg, themeX + 10.5f * uiScale, curTopY + topPillH * 0.5f, 3.0f * uiScale, scaleAlpha(accent, topProg));
            nvg.drawText(vg, themeText, themeX + 17.5f * uiScale, curTopY + topPillH * 0.5f + 0.4f,
                    scaleAlpha(themeHov ? RTConfigTheme.text100() : RTConfigTheme.text90(), topProg), pillFont, Fonts.SEMIBOLD);

            if (!RTConfigMainMenuConfig.hideAccountSwitcher) {
                String accRaw = activeUser + " [" + activeType + "]";
                float maxAccW = Math.max(72f, themeX - (sidePad + badgeW) - 14f);
                if (maxAccW >= 68f) {
                    float pillPadAcc = Math.round(38f * uiScale);
                    String accText = fitTextWidth(nvg, vg, accRaw, Math.max(32f, maxAccW - pillPadAcc), pillFont, Fonts.SEMIBOLD);
                    float accW = Math.min(maxAccW, Math.max(Math.round(80f * uiScale), nvg.getTextWidth(vg, accText, pillFont, Fonts.SEMIBOLD) + pillPadAcc));
                    float accX = Math.max(sidePad + badgeW + 6f, themeX - accW - Math.max(6f, 7f * uiScale));
                    setRect(accountPillRect, accX, topPillY, accW, topPillH);
                    boolean accHov = inBox(mouseX, mouseY, accountPillRect);
                    float accHoverAnim = RTConfigStudioWidgets.smoothHover("mm_acc_pill", accHov);
                    drawGlassPill(nvg, vg, accX, curTopY, accW, topPillH, pillR, accHoverAnim, topProg, prof);
                    float avOff = 11f * uiScale;
                    nvg.drawCircle(vg, accX + avOff, curTopY + topPillH * 0.5f, 6.2f * uiScale,
                            scaleAlpha(RTConfigTheme.withAlpha(accent, 58), topProg));
                    String init = (activeUser != null && !activeUser.isEmpty()) ? activeUser.substring(0, 1).toUpperCase() : "P";
                    nvg.drawCenteredText(vg, init, accX + avOff, curTopY + topPillH * 0.5f + 0.4f,
                            scaleAlpha(accentLight, topProg), Math.max(7.8f, 8.6f * uiScale), Fonts.BOLD);
                    nvg.drawText(vg, accText, accX + avOff + 9f * uiScale, curTopY + topPillH * 0.5f + 0.4f,
                            scaleAlpha(accHov ? RTConfigTheme.text100() : RTConfigTheme.text90(), topProg), pillFont, Fonts.SEMIBOLD);
                    float swSz = Math.max(7.5f, 9f * uiScale);
                    nvg.drawSvg(vg, SVGs.USER_SWITCH_FILL, accX + accW - 14f * uiScale, curTopY + (topPillH - swSz) * 0.5f, swSz, swSz,
                            scaleAlpha(accHov ? accentLight : RTConfigTheme.text60(), topProg));
                } else {
                    setRect(accountPillRect, 0f, 0f, 0f, 0f);
                }
            } else {
                setRect(accountPillRect, 0f, 0f, 0f, 0f);
            }

            // 2. Hero Geometry & Responsive Menu Button Layout
            float headProgress = animateOpen ? easeOutExpo(Math.min(1f, (now - mainMenuOpenMs) / 420f)) : 1f;
            float headSlideY = (1f - headProgress) * (-10f * uiScale);
            int headAlpha = Math.max(20, Math.round(headProgress * 255f));
            float breath = animateOpen ? (0.5f + 0.5f * (float) Math.sin(timeSec * 2.3)) : 0.4f;

            float titleSize = Math.max(20f, 30f * uiScale);
            float heroReserveH = Math.max(56f, 76f * uiScale);
            float minButtonsTop = topPillY + topPillH + heroReserveH;
            float maxButtonsBot = dockY - Math.max(8f, 10f * uiScale);
            computeResponsiveSlotRects(list, width, height, Math.round(minButtonsTop), Math.round(maxButtonsBot), lastRenderedSlotRects);

            boolean alignedColumn = isAlignedVerticalStack(list, lastRenderedSlotRects);
            int stackMinX = Integer.MAX_VALUE;
            int stackMaxR = Integer.MIN_VALUE;
            int stackMinY = Integer.MAX_VALUE;
            int stackMaxB = Integer.MIN_VALUE;
            for (MenuButtonSlot slot : list) {
                if (!slot.visible) continue;
                int[] r = lastRenderedSlotRects.get(slot.id);
                if (r == null) continue;
                stackMinX = Math.min(stackMinX, r[0]);
                stackMaxR = Math.max(stackMaxR, r[0] + r[2]);
                stackMinY = Math.min(stackMinY, r[1]);
                stackMaxB = Math.max(stackMaxB, r[1] + r[3]);
            }

            // Center Hero emblem & title above the active stack (or center screen when docked at bottom)
            String brand = "RTConfig";
            float brandW = nvg.getTextWidth(vg, brand, titleSize, Fonts.BOLD);
            float stackCenterX = (stackMinX != Integer.MAX_VALUE) ? ((stackMinX + stackMaxR) * 0.5f) : (width * 0.5f);
            boolean centeredMode = !alignedColumn || Math.abs(stackCenterX - width * 0.5f) <= 72f;
            float heroCenterX = centeredMode ? (width * 0.5f) : stackCenterX;
            heroCenterX = Math.max(sidePad + brandW * 0.52f + 16f, Math.min(width - sidePad - brandW * 0.52f - 16f, heroCenterX));
            float heroBaseY = (stackMinY != Integer.MAX_VALUE && alignedColumn)
                    ? Math.max(topPillY + topPillH + 34f * uiScale, stackMinY - 36f * uiScale)
                    : (height * 0.34f);
            float heroCy = heroBaseY + headSlideY;

            // Signature Crystal Spire + Orbital Ring + 4-Point Stars behind Title (Reference 2)
            RTConfigMenuThemeFX.drawCrystalHeroOrnament(nvg, vg, heroCenterX, heroCy, brandW, titleSize, headProgress, timeSec);

            // Stylized animated per-letter "RTConfig" Hero Typography with deep contrast shadow & sheen sweep
            float brandStartX = heroCenterX - brandW * 0.5f;
            float sweepPos = animateOpen ? (float) ((timeSec * 2.2) % (brand.length() + 5.0)) - 2.5f : -10f;
            boolean fullRgb = RTConfigTheme.isFullRgbTheme();
            int baseTitleCol = prof.lightSurface ? 0xFF0F172A : 0xFFF8FAFC;
            int sheenCol = fullRgb ? accentLight : RTConfigTheme.blend(accentLight, 0xFFFFFFFF, 0.45f);

            for (int i = 0; i < brand.length(); i++) {
                String chStr = brand.substring(i, i + 1);
                float prefixW = (i == 0) ? 0f : nvg.getTextWidth(vg, brand.substring(0, i), titleSize, Fonts.BOLD);
                float dist = Math.abs(i - sweepPos);
                float sheen = Math.max(0f, 1f - dist / 2.3f);
                sheen = sheen * sheen * (3f - 2f * sheen);

                float waveY = animateOpen ? (float) Math.sin(timeSec * 2.6 - i * 0.5) * (0.75f * uiScale) - sheen * (1.0f * uiScale) : 0f;
                int letterCol;
                if (fullRgb) {
                    letterCol = RTConfigTheme.rainbowColor((float) (timeSec * 85.0 - i * 24.0), headAlpha);
                } else {
                    int blended = (i < 2)
                            ? RTConfigTheme.blend(accentLight, 0xFFFFFFFF, 0.35f + sheen * 0.55f)
                            : RTConfigTheme.blend(baseTitleCol, sheenCol, sheen * 0.85f);
                    letterCol = RTConfigTheme.withAlpha(blended, headAlpha);
                }

                // Deep 3D-style shadow behind letter
                nvg.drawText(vg, chStr, brandStartX + prefixW, titleYOffset(heroCy, waveY + 1.8f),
                        RTConfigTheme.withAlpha(0xFF040308, Math.round(headProgress * 185f)), titleSize, Fonts.BOLD);
                if (sheen > 0.06f || i < 2) {
                    int glowA = Math.round(headProgress * (i < 2 ? 48f + sheen * 60f : sheen * 68f));
                    nvg.drawText(vg, chStr, brandStartX + prefixW, titleYOffset(heroCy, waveY),
                            RTConfigTheme.withAlpha(accent, glowA), titleSize + 0.6f, Fonts.BOLD);
                }
                nvg.drawText(vg, chStr, brandStartX + prefixW, titleYOffset(heroCy, waveY), letterCol, titleSize, Fonts.BOLD);
            }

            // Subtle edition subtitle below crystal title
            String subTxt = "Minecraft 1.8.9  •  Forge";
            nvg.drawCenteredText(vg, subTxt, heroCenterX, heroCy + titleSize * 0.64f,
                    RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.text80(), accentLight, 0.38f + breath * 0.18f),
                            Math.round(headProgress * 225f)),
                    Math.max(8.2f, 9.4f * uiScale), Fonts.SEMIBOLD);

            // 3. Staggered Glowing Frosted Glass Menu Buttons
            for (int i = 0; i < list.size(); i++) {
                MenuButtonSlot slot = list.get(i);
                if (!slot.visible) continue;

                float slotProg = animateOpen
                        ? easeOutExpo(Math.max(0f, Math.min(1f, ((now - mainMenuOpenMs) - (i * 42L)) / 380f)))
                        : 1f;
                int[] rect = lastRenderedSlotRects.get(slot.id);
                if (rect == null) rect = computeScaledSlotRect(slot, width, height);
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
                float slideOffset = centeredMode ? 0f : (1f - slotProg) * (-14f * uiScale);
                float enterDrop = centeredMode ? (1f - slotProg) * (10f * uiScale) : 0f;
                float x = baseX + slideOffset - lift * 0.5f;
                float drawY = y + enterDrop + nextPrs * 0.8f - lift * 0.5f;
                float drawW = slotW + lift;
                float drawH = slotH + lift;

                drawGlassMenuButton(nvg, vg, x, drawY, drawW, drawH, slot, hov, prs, nextAnim, slotProg, prof);
                float bloomStr = (slot.accent ? Math.max(0.55f, nextAnim) : nextAnim) * slotProg;
                if (bloomStr > 0.05f && !RTConfigTheme.isButtonSingleColor()) {
                    bloomTargets.add(new float[]{x, drawY, drawW, drawH, RTConfigTheme.buttonCornerRadiusPx(drawH), bloomStr});
                }
            }

            // 4. Bottom-Right Utility Dock (Settings Gear + Studio + Language Capsule matching Reference 2)
            float curDockY = dockY + dockSlideY;
            float dockR = dockH * 0.5f;
            float gearSize = dockH;
            float gearX = width - gearSize - sidePad;
            setRect(settingsBtnRect, gearX, dockY, gearSize, dockH);
            boolean gearHov = inBox(mouseX, mouseY, settingsBtnRect);
            float gearAnim = RTConfigStudioWidgets.smoothHover("mm_gear_btn", gearHov);
            drawGlassPill(nvg, vg, gearX, curDockY, gearSize, dockH, dockR, gearAnim, dockProg, prof);
            float gearSvg = Math.max(9.5f, 11.2f * uiScale);
            nvg.drawSvg(vg, SVGs.GEAR_SIX_FILL, gearX + (dockH - gearSvg) * 0.5f, curDockY + (dockH - gearSvg) * 0.5f, gearSvg, gearSvg,
                    scaleAlpha(gearHov ? accentLight : RTConfigTheme.text85(), dockProg));

            float anchorLeftOfGear = gearX;
            float dockFont = Math.max(8.8f, 9.8f * uiScale);
            if (!RTConfigMainMenuConfig.hideCustomizeButton) {
                int ew = Math.max(Math.round(74f * uiScale), Math.round(nvg.getTextWidth(vg, editLabel, dockFont, Fonts.SEMIBOLD) + 28f * uiScale));
                float ex = gearX - ew - Math.max(5f, 6f * uiScale);
                anchorLeftOfGear = ex;
                setRect(editBtnRect, ex, dockY, ew, dockH);
                boolean eHov = inBox(mouseX, mouseY, editBtnRect);
                float ePrev = hoverAnims.containsKey(990) ? hoverAnims.get(990) : 0f;
                float eNext = ePrev + ((eHov ? 1f : 0f) - ePrev) * Math.min(1f, dt * 16f);
                hoverAnims.put(990, eNext);
                drawGlassPill(nvg, vg, ex, curDockY, ew, dockH, dockR, eNext, dockProg, prof);
                float penSz = Math.max(9f, 10.2f * uiScale);
                nvg.drawSvg(vg, SVGs.NOTE_PENCIL_BOLD, ex + 8.5f * uiScale, curDockY + (dockH - penSz) * 0.5f, penSz, penSz,
                        scaleAlpha(eHov ? accentLight : RTConfigTheme.text80(), dockProg));
                nvg.drawText(vg, editLabel, ex + 21f * uiScale, curDockY + dockH * 0.5f + 0.4f,
                        scaleAlpha(eHov ? RTConfigTheme.text100() : RTConfigTheme.text90(), dockProg), dockFont, Fonts.SEMIBOLD);
            } else {
                setRect(editBtnRect, 0f, 0f, 0f, 0f);
            }

            String langLabel = ru ? "Русский" : "English";
            float globeSz = Math.max(9.5f, 11f * uiScale);
            float lw = Math.max(Math.round(74f * uiScale), Math.round(nvg.getTextWidth(vg, langLabel, dockFont, Fonts.SEMIBOLD) + 30f * uiScale));
            float lx = anchorLeftOfGear - lw - Math.max(5f, 6f * uiScale);
            setRect(langBtnRect, lx, dockY, lw, dockH);
            boolean lHov = inBox(mouseX, mouseY, langBtnRect);
            float lAnim = RTConfigStudioWidgets.smoothHover("mm_lang_btn", lHov);
            drawGlassPill(nvg, vg, lx, curDockY, lw, dockH, dockR, lAnim, dockProg, prof);
            nvg.drawSvg(vg, SVGs.MENU_EARTH, lx + 9f * uiScale, curDockY + (dockH - globeSz) * 0.5f, globeSz, globeSz,
                    scaleAlpha(lHov ? accentLight : RTConfigTheme.text80(), dockProg));
            nvg.drawText(vg, langLabel, lx + 23f * uiScale, curDockY + dockH * 0.5f + 0.4f,
                    scaleAlpha(lHov ? RTConfigTheme.text100() : RTConfigTheme.text90(), dockProg), dockFont, Fonts.SEMIBOLD);

            // 5. Bottom-Left Welcome Glass Capsule (Reference 2: "[dot] Добро пожаловать!")
            String welcomeRaw = ru ? ("Добро пожаловать, " + activeUser + "!") : ("Welcome back, " + activeUser + "!");
            float maxWelcomeW = Math.max(60f, (lx - sidePad - 10f));
            if (maxWelcomeW >= 78f) {
                String welcomeTxt = fitTextWidth(nvg, vg, welcomeRaw, maxWelcomeW - 28f * uiScale, dockFont, Fonts.MEDIUM);
                float ww = Math.min(maxWelcomeW, nvg.getTextWidth(vg, welcomeTxt, dockFont, Fonts.MEDIUM) + 28f * uiScale);
                float wHov = RTConfigStudioWidgets.smoothHover("mm_welcome_pill", inBox(mouseX, mouseY, sidePad, dockY, ww, dockH));
                drawGlassPill(nvg, vg, sidePad, curDockY, ww, dockH, dockR, wHov, dockProg, prof);
                nvg.drawCircle(vg, sidePad + 11f * uiScale, curDockY + dockH * 0.5f, 3.0f * uiScale,
                        scaleAlpha(accentLight, dockProg));
                nvg.drawText(vg, welcomeTxt, sidePad + 19f * uiScale, curDockY + dockH * 0.5f + 0.4f,
                        scaleAlpha(prof.lightSurface ? 0xFF0F172A : RTConfigTheme.text85(), dockProg), dockFont, Fonts.MEDIUM);
            }
        });

        // 6. Layer 2 GLSL Additive Radial Bloom on hovered / active glass buttons (Screenshot 1)
        if (!bloomTargets.isEmpty() && RTConfigShaderPipeline.isAvailable()) {
            for (int i = 0; i < bloomTargets.size(); i++) {
                float[] bt = bloomTargets.get(i);
                RTConfigShaderPipeline.renderAdditiveBloom(
                        bt[0], bt[1], bt[2], bt[3], bt[4],
                        activeProf.primary, activeProf.glowCore,
                        bt[5] * 0.72f, 12f * uiScale
                );
            }
        }

        GlStateManager.color(1f, 1f, 1f, 1f);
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

    public static void drawMenuButtonVisual(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                            MenuButtonSlot slot, boolean hovered, boolean pressed, float hoverAnim,
                                            float appearAlpha) {
        drawGlassMenuButton(nvg, vg, x, y, w, h, slot, hovered, pressed, hoverAnim, appearAlpha,
                RTConfigMenuThemeFX.getActiveProfile());
    }

    private static void drawGlassMenuButton(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                            MenuButtonSlot slot, boolean hovered, boolean pressed, float hoverAnim,
                                            float appearAlpha, RTConfigMenuThemeFX.ThemeVisualProfile prof) {
        float r = RTConfigTheme.buttonCornerRadiusPx(h);
        boolean singleBtn = RTConfigTheme.isButtonSingleColor();
        boolean useAccent = slot.accent && !singleBtn;

        if (singleBtn) {
            int restRaw = RTConfigTheme.buttonFill(useAccent, false, false, false, false, 0);
            int hovRaw = RTConfigTheme.buttonFill(useAccent, true, pressed, false, false, 0);
            int fill = scaleAlpha(RTConfigTheme.blend(restRaw, hovRaw, hoverAnim), appearAlpha);
            int borderRest = RTConfigTheme.buttonBorder(useAccent, false, false, false);
            int borderHov = RTConfigTheme.buttonBorder(useAccent, true, false, false);
            int border = scaleAlpha(RTConfigTheme.blend(borderRest, borderHov, hoverAnim), appearAlpha);
            nvg.drawRoundedRect(vg, x, y, w, h, fill, r);
            nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, hovered ? 1.25f : 0.95f);
        } else {
            RTConfigMenuThemeFX.drawGlowingGlassButton(nvg, vg, x, y, w, h, r, hoverAnim, appearAlpha, true, useAccent, false);
        }

        SVG icon = resolveButtonIcon(slot.id);
        int baseText = prof.lightSurface && !useAccent ? 0xFF0F172A : (hovered || useAccent ? 0xFFFFFFFF : RTConfigTheme.text95());
        int textCol = singleBtn
                ? scaleAlpha(RTConfigTheme.buttonTextColor(useAccent, hovered, false, false), appearAlpha)
                : scaleAlpha(baseText, appearAlpha);
        float fontSize = Math.max(8.8f, Math.min(16.0f, h * 0.43f)) * RTConfigTheme.buttonFontScale();
        String label = slot.getDisplayLabel();

        if (icon != null && w >= 92) {
            float iconSize = Math.max(9.5f, Math.min(15.5f, h * 0.45f)) + hoverAnim * 0.7f;
            float iconX = x + Math.max(12f, Math.min(26f, w * 0.10f));
            int iconCol = (useAccent || hovered)
                    ? textCol
                    : scaleAlpha(RTConfigTheme.blend(textCol, prof.glowCore, 0.32f), appearAlpha);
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
     * so previews, hitboxes, and proportions remain 1:1 across all Minecraft GUI Scales (Small/Normal/Large/Auto).
     */
    public static void computeResponsiveSlotRects(List<MenuButtonSlot> list, int screenW, int screenH,
                                                  int minTopY, int maxBottomY, Map<Integer, int[]> outRects) {
        outRects.clear();
        List<MenuButtonSlot> visible = new ArrayList<>();
        List<int[]> rects = new ArrayList<>();
        for (MenuButtonSlot slot : list) {
            if (!slot.visible) continue;
            visible.add(slot);
            rects.add(computeScaledSlotRect(slot, screenW, screenH));
        }
        int n = visible.size();
        if (n == 0) return;

        float uiScale = computeLayoutScale(screenW, screenH);
        int safeTop = Math.max(GRID_SIZE, minTopY);
        int safeBottom = Math.max(safeTop + 40, maxBottomY);
        int availH = Math.max(40, safeBottom - safeTop);

        // Check if visible slots represent a cohesive vertical column stack (left, center, or custom stack)
        boolean verticalColumn = (n >= 2);
        float firstXPct = visible.get(0).xPct;
        float prevYPct = -1f;
        for (int i = 0; i < n; i++) {
            MenuButtonSlot s = visible.get(i);
            if (Math.abs(s.xPct - firstXPct) > 0.03f || s.yPct <= prevYPct) {
                verticalColumn = false;
                break;
            }
            prevYPct = s.yPct;
        }

        if (verticalColumn) {
            int baseH = rects.get(0)[3];
            int gap = Math.max(4, Math.round(baseH * 0.27f));
            int totalH = 0;
            for (int i = 0; i < n; i++) {
                totalH += rects.get(i)[3];
                if (i < n - 1) totalH += gap;
            }

            // Ultra-compact landscape viewports (<~255px logical height): switch to balanced 2-column grid instead of squishing ribbons
            if (availH < n * 20 + (n - 1) * 3 && screenW >= 320 && n >= 4) {
                int cols = 2;
                int rows = (n + 1) / 2;
                int colGap = Math.max(6, Math.round(8 * uiScale));
                int rowGap = Math.max(4, Math.round(6 * uiScale));
                int cellW = Math.min(rects.get(0)[2], Math.max(92, (screenW - 28 - colGap) / cols));
                int cellH = Math.max(20, Math.min(baseH, (availH - (rows - 1) * rowGap) / rows));
                int gridH = rows * cellH + (rows - 1) * rowGap;
                int startX = visible.get(0).centered
                        ? Math.max(GRID_SIZE, (screenW - (cellW * 2 + colGap)) / 2)
                        : Math.max(GRID_SIZE, Math.min(screenW - (cellW * 2 + colGap) - GRID_SIZE, rects.get(0)[0]));
                int startY = safeTop + Math.max(0, (availH - gridH) / 2);
                for (int i = 0; i < n; i++) {
                    int row = i / 2;
                    int col = i % 2;
                    int[] r = rects.get(i);
                    r[0] = startX + col * (cellW + colGap);
                    r[1] = startY + row * (cellH + rowGap);
                    r[2] = cellW;
                    r[3] = cellH;
                }
            } else {
                if (totalH > availH) {
                    gap = Math.max(3, Math.round(gap * 0.55f));
                    int remainingForBtns = Math.max(n * 18, availH - (n - 1) * gap);
                    int fitH = Math.max(18, Math.min(baseH, remainingForBtns / n));
                    totalH = n * fitH + (n - 1) * gap;
                    for (int i = 0; i < n; i++) {
                        rects.get(i)[3] = fitH;
                    }
                }
                int desiredTop = Math.round(screenH * visible.get(0).yPct);
                int clampedTop = Math.max(safeTop, Math.min(Math.max(safeTop, safeBottom - totalH), desiredTop));
                // Keep comfortably centered when viewport is short
                if (availH - totalH < gap * 3) {
                    clampedTop = safeTop + Math.max(0, (availH - totalH) / 2);
                }
                int curY = clampedTop;
                for (int i = 0; i < n; i++) {
                    int[] r = rects.get(i);
                    r[2] = Math.min(r[2], Math.max(96, screenW - 24));
                    r[0] = Math.max(GRID_SIZE, Math.min(Math.max(GRID_SIZE, screenW - r[2] - GRID_SIZE), r[0]));
                    r[1] = curY;
                    curY += r[3] + gap;
                }
            }
        } else {
            // Custom horizontal/free-placed layout: preserve user positions, prevent screen clipping & fix accidental overlaps
            for (int i = 0; i < n; i++) {
                int[] r = rects.get(i);
                r[2] = Math.min(r[2], Math.max(76, screenW - 24));
                r[0] = Math.max(GRID_SIZE, Math.min(Math.max(GRID_SIZE, screenW - r[2] - GRID_SIZE), r[0]));
                r[1] = Math.max(safeTop, Math.min(Math.max(safeTop, safeBottom - r[3]), r[1]));
            }
            for (int i = 0; i < n; i++) {
                int[] r1 = rects.get(i);
                for (int j = i + 1; j < n; j++) {
                    int[] r2 = rects.get(j);
                    boolean xOverlap = r1[0] < r2[0] + r2[2] + 2 && r1[0] + r1[2] + 2 > r2[0];
                    boolean yOverlap = r1[1] < r2[1] + r2[3] + 2 && r1[1] + r1[3] + 2 > r2[1];
                    if (xOverlap && yOverlap) {
                        int nudgedY = r1[1] + r1[3] + Math.max(4, Math.round(4 * uiScale));
                        if (nudgedY + r2[3] <= safeBottom) {
                            r2[1] = nudgedY;
                        }
                    }
                }
            }
        }

        for (int i = 0; i < n; i++) {
            outRects.put(visible.get(i).id, rects.get(i));
        }
    }

    public static float computeLayoutScale(int screenW, int screenH) {
        if (screenW <= 0 || screenH <= 0) return 1.0f;
        float fitW = screenW < 420 ? (screenW / 420.0f) : 1.0f;
        float fitH = screenH < 320 ? (screenH / 320.0f) : 1.0f;
        return Math.max(0.72f, Math.min(1.0f, Math.min(fitW, fitH)));
    }

    public static int[] computeScaledSlotRect(MenuButtonSlot slot, int screenW, int screenH) {
        float layoutScale = computeLayoutScale(screenW, screenH);
        int w = Math.max(64, Math.round(slot.width * layoutScale * RTConfigTheme.buttonWidthScale()));
        int h = Math.max(18, Math.round(slot.height * layoutScale * RTConfigTheme.buttonHeightScale()));
        w = Math.min(w, Math.max(84, screenW - GRID_SIZE * 2));
        boolean isCentered = slot.centered || (Math.abs(slot.xPct - 0.38f) < 0.002f && slot.width == 236);
        int x = isCentered ? Math.round((screenW - w) * 0.5f) : Math.round(screenW * slot.xPct);
        int maxRight = screenW - GRID_SIZE;
        if (x + w > maxRight) {
            x = Math.max(GRID_SIZE, maxRight - w);
        }
        x = Math.max(GRID_SIZE, x);
        int y = Math.round(screenH * slot.yPct);
        int maxBottom = screenH - GRID_SIZE;
        if (y + h > maxBottom) {
            y = Math.max(GRID_SIZE, maxBottom - h);
        }
        y = Math.max(GRID_SIZE, y);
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
            if (!slot.visible) continue;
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
