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

        public MenuButtonSlot() {
        }

        public MenuButtonSlot(int id, String labelEn, String labelRu, float xPct, float yPct, int width, int height, boolean accent) {
            this.id = id;
            this.labelEn = labelEn;
            this.labelRu = labelRu;
            this.xPct = xPct;
            this.yPct = yPct;
            this.width = width;
            this.height = height;
            this.visible = true;
            this.accent = accent;
        }

        public int computeX(int screenW) {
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
                    // Migrate untouched legacy skinny 168x24 defaults to proportional 192x29 geometry
                    boolean allLegacyDefaults = true;
                    for (MenuButtonSlot s : loaded) {
                        if (s.width != 168 || s.height != 24) {
                            allLegacyDefaults = false;
                            break;
                        }
                    }
                    if (allLegacyDefaults) {
                        for (MenuButtonSlot s : loaded) {
                            s.width = 192;
                            s.height = 29;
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
        // Proportional modern button stack (192x29) anchored cleanly on left
        float leftPct = 0.055f;
        int w = 192;
        int h = 29;
        slots.add(new MenuButtonSlot(ACTION_SINGLEPLAYER, "Singleplayer", "Одиночная игра", leftPct, 0.34f, w, h, false));
        slots.add(new MenuButtonSlot(ACTION_MULTIPLAYER, "Multiplayer", "Сетевая игра", leftPct, 0.415f, w, h, false));
        slots.add(new MenuButtonSlot(ACTION_MODS, "Mods", "Моды", leftPct, 0.49f, w, h, false));
        slots.add(new MenuButtonSlot(ACTION_RTCONFIG, "RTConfig", "RTConfig", leftPct, 0.565f, w, h, true));
        slots.add(new MenuButtonSlot(ACTION_OPTIONS, "Options", "Настройки", leftPct, 0.64f, w, h, false));
        slots.add(new MenuButtonSlot(ACTION_QUIT, "Quit Game", "Выйти из игры", leftPct, 0.715f, w, h, false));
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

    public ResourceLocation getPresetTexture(int preset) {
        switch (preset) {
            case 1:
                return BG_NETHER_VINES;
            case 2:
                return BG_CRIMSON_ABYSS;
            case 3:
                return BG_AMETHYST_HOLLOW;
            case 4:
                return BG_WARPED_FOREST;
            case 5: {
                int theme = RTConfigTheme.getActivePresetIndex();
                if (theme == 0) return BG_CRIMSON_ABYSS;
                if (theme == 2 || theme == 4) return BG_WARPED_FOREST;
                if (theme == 1) return BG_AMETHYST_HOLLOW;
                return BG_NETHER_VINES;
            }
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
        String path = sanitizeBackgroundPath(RTConfigMainMenuConfig.backgroundPath);
        boolean drewCustom = false;
        boolean drewPanorama = false;

        boolean lowSpec = RTConfigOptimizationConfig.getInstance().enabled && RTConfigOptimizationConfig.lowSpecModeEnabled;

        // Custom wallpaper / preset always renders even in Low-Spec Mode (GIF animation pauses to frame 0 in lowSpec)
        ResourceLocation presetTex = getPresetTexture(RTConfigMainMenuConfig.backgroundPreset);
        if (presetTex != null) {
            drewCustom = drawResourceWallpaper(presetTex, width, height);
        } else if (!path.isEmpty()) {
            drewCustom = drawCustomWallpaper(path, width, height, !lowSpec);
        }

        if (!drewCustom && !lowSpec && RTConfigMainMenuConfig.panoramaEnabled) {
            drewPanorama = draw360Panorama(width, height, mouseX, mouseY);
        }

        if (!drewCustom && !drewPanorama) {
            int topCol = RTConfigTheme.blend(RTConfigTheme.bgMain(), RTConfigTheme.accentDark(), 0.28f);
            int botCol = RTConfigTheme.bgMain();
            drawVerticalGradient(0, 0, width, height, topCol, botCol);
            drawVerticalGradient(0, Math.round(height * 0.22f), width, Math.round(height * 0.72f),
                    RTConfigTheme.withAlpha(RTConfigTheme.accent(), 22), 0x00000000);
        }

        if (submenu) {
            int tintPct = Math.max(10, Math.min(90, RTConfigMainMenuConfig.menuBackdropTint));
            int topOverlay = RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgMain(), 0xFF060408, 0.65f),
                    Math.round(tintPct * 2.55f));
            int botOverlay = RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF050407, RTConfigTheme.accentDark(), 0.12f),
                    Math.min(242, Math.round((tintPct + 12f) * 2.55f)));
            drawVerticalGradient(0, 0, width, height, topOverlay, botOverlay);
        } else {
            int dimPct = Math.max(0, Math.min(85, RTConfigMainMenuConfig.backgroundDim));
            if ((drewCustom || drewPanorama) && dimPct > 0) {
                Gui.drawRect(0, 0, width, height, (Math.round(dimPct * 2.55f) << 24));
            }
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

        renderBackgroundLayer(width, height, mouseX, mouseY, false);

        final long now = System.currentTimeMillis();
        float dt = lastAnimMs == 0L ? 0.016f : Math.min(0.08f, Math.max(0.001f, (now - lastAnimMs) / 1000.0f));
        lastAnimMs = now;

        final boolean animateOpen = RTConfigMainMenuConfig.menuAnimationsEnabled;
        final List<MenuButtonSlot> list = getSlots();
        final boolean ru = RTConfigI18n.isRussian();
        final String editLabel = ru ? "Настроить меню" : "Customize Menu";

        final float uiScale = computeLayoutScale(width, height);
        final boolean compact = (height < 330 || width < 480);
        int anchorX = Math.round(width * 0.055f / GRID_SIZE) * GRID_SIZE;
        if (!list.isEmpty()) {
            anchorX = list.get(0).computeX(width);
        }
        final int brandAnchorX = anchorX;
        final String themeName = RTConfigI18n.tr(RTConfigTheme.getActivePresetName());
        final String activeUser = RTConfigAccountManager.INSTANCE.getActiveUsername();
        final String activeType = RTConfigAccountManager.INSTANCE.getActiveAccountTypeLabel();

        final float dockH = Math.max(19f, Math.round(23f * uiScale));
        final float dockY = height - dockH - Math.max(7f, Math.round(11f * uiScale));
        final float topPillY = Math.max(7f, Math.round(11f * uiScale));
        final float topPillH = Math.max(18f, Math.round(22f * uiScale));
        final boolean leftMouseDown = org.lwjgl.input.Mouse.isButtonDown(0);

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            int accent = RTConfigTheme.accent();
            int accentLight = RTConfigTheme.accentLight();

            float topProg = animateOpen ? easeOutExpo(Math.min(1f, (now - mainMenuOpenMs) / 340f)) : 1f;
            float dockProg = animateOpen ? easeOutExpo(Math.max(0f, Math.min(1f, ((now - mainMenuOpenMs) - 90L) / 360f))) : 1f;
            float dockSlideY = (1f - dockProg) * (10f * uiScale);
            float topSlideY = (1f - topProg) * (-8f * uiScale);

            // 1. Top-Right Clickable Account Switcher (IAS) Pill + Theme Pill (GUI-scale reactive)
            float pillFont = Math.max(8.4f, 9.6f * uiScale);
            float sidePad = Math.max(8f, Math.round(13f * uiScale));
            String themeTextRaw = (compact ? "" : (ru ? "Тема: " : "Theme: ")) + themeName;
            float maxThemeW = Math.max(74f, width * 0.36f);
            float pillPadTheme = Math.round(21f * uiScale);
            String themeText = fitTextWidth(nvg, vg, themeTextRaw, Math.max(36f, maxThemeW - pillPadTheme), pillFont, Fonts.SEMIBOLD);
            float themeW = Math.min(maxThemeW, nvg.getTextWidth(vg, themeText, pillFont, Fonts.SEMIBOLD) + pillPadTheme);
            float themeX = width - themeW - sidePad;
            float curTopY = topPillY + topSlideY;
            setRect(themePillRect, themeX, topPillY, themeW, topPillH);
            boolean themeHov = inBox(mouseX, mouseY, themePillRect);
            float themeHoverAnim = RTConfigStudioWidgets.smoothHover("mm_theme_pill", themeHov);
            float pillR = Math.max(6.5f, 7.5f * uiScale);
            drawGlassPill(nvg, vg, themeX, curTopY, themeW, topPillH, pillR, themeHoverAnim, topProg, accent);
            nvg.drawCircle(vg, themeX + 9.5f * uiScale, curTopY + topPillH * 0.5f, 2.8f * uiScale, scaleAlpha(accent, topProg));
            nvg.drawText(vg, themeText, themeX + 16f * uiScale, curTopY + topPillH * 0.5f + 0.4f,
                    scaleAlpha(themeHov ? RTConfigTheme.text100() : RTConfigTheme.text85(), topProg), pillFont, Fonts.SEMIBOLD);

            float leftOfTopPills = themeX;
            if (!RTConfigMainMenuConfig.hideAccountSwitcher) {
                String accRaw = activeUser + " [" + activeType + "]";
                float maxAccW = Math.max(72f, themeX - sidePad - 8f);
                float pillPadAcc = Math.round(37f * uiScale);
                String accText = fitTextWidth(nvg, vg, accRaw, Math.max(36f, maxAccW - pillPadAcc), pillFont, Fonts.SEMIBOLD);
                float accW = Math.min(maxAccW, Math.max(Math.round(82f * uiScale), nvg.getTextWidth(vg, accText, pillFont, Fonts.SEMIBOLD) + pillPadAcc));
                float accX = Math.max(sidePad, themeX - accW - Math.max(5f, 6f * uiScale));
                leftOfTopPills = accX;
                setRect(accountPillRect, accX, topPillY, accW, topPillH);
                boolean accHov = inBox(mouseX, mouseY, accountPillRect);
                float accHoverAnim = RTConfigStudioWidgets.smoothHover("mm_acc_pill", accHov);
                drawGlassPill(nvg, vg, accX, curTopY, accW, topPillH, pillR, accHoverAnim, topProg, accent);
                float avOff = 10f * uiScale;
                nvg.drawCircle(vg, accX + avOff, curTopY + topPillH * 0.5f, 6.0f * uiScale,
                        scaleAlpha(RTConfigTheme.withAlpha(accent, 48), topProg));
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

            // 2. Compute Hero & Responsive Menu Button Layout BEFORE drawing so Glass Rail / Card encloses aligned stack cleanly
            float headProgress = animateOpen ? easeOutExpo(Math.min(1f, (now - mainMenuOpenMs) / 420f)) : 1f;
            float headSlide = (1f - headProgress) * (-12f * uiScale);
            int headAlpha = Math.max(20, Math.round(headProgress * 255f));
            double timeSec = (now % 60000L) / 1000.0;
            float breath = animateOpen ? (0.5f + 0.5f * (float) Math.sin(timeSec * 2.3)) : 0.4f;

            float titleSize = Math.max(15.5f, 21.5f * uiScale);
            float emblemSize = Math.max(19.5f, 27.5f * uiScale);
            float heroWApprox = emblemSize + 9f * uiScale + nvg.getTextWidth(vg, "RTConfig", titleSize, Fonts.BOLD) + 20f * uiScale;
            float baseHeaderY = Math.max(12f, height * 0.085f);
            float heroRightNeeded = brandAnchorX + heroWApprox;
            float headerY = (heroRightNeeded > leftOfTopPills - 6f)
                    ? Math.max(baseHeaderY, topPillY + topPillH + Math.max(5f, 7f * uiScale))
                    : baseHeaderY;
            float headerBottom = headerY + emblemSize + Math.max(6f, 8f * uiScale);

            computeResponsiveSlotRects(list, width, height, Math.round(headerBottom), Math.round(dockY - Math.max(6f, 8f * uiScale)), lastRenderedSlotRects);

            // Detect aligned vertical column stack to center Hero cleanly above it & show subtle Liquid Glass panel
            boolean alignedColumn = isAlignedVerticalStack(list, lastRenderedSlotRects);
            int stackMinX = Integer.MAX_VALUE;
            int stackMaxR = Integer.MIN_VALUE;
            int stackMaxB = Integer.MIN_VALUE;
            for (MenuButtonSlot slot : list) {
                if (!slot.visible) continue;
                int[] r = lastRenderedSlotRects.get(slot.id);
                if (r == null) continue;
                stackMinX = Math.min(stackMinX, r[0]);
                stackMaxR = Math.max(stackMaxR, r[0] + r[2]);
                stackMaxB = Math.max(stackMaxB, r[1] + r[3]);
            }

            float heroAnchorBase = (alignedColumn && stackMinX != Integer.MAX_VALUE) ? stackMinX : brandAnchorX;
            float maxHeroX = Math.max(sidePad, width - heroWApprox - sidePad);
            float emblemX = Math.min(maxHeroX, Math.max(sidePad, heroAnchorBase)) + headSlide;
            float emblemY = headerY;
            float emblemR = Math.max(5.5f, 7.5f * uiScale);

            // Sleek frosted Liquid Glass dock panel behind cohesive aligned vertical menu + hero
            if (alignedColumn && stackMinX != Integer.MAX_VALUE && stackMaxB > headerY) {
                float padX = Math.max(10f, Math.round(14f * uiScale));
                float padTop = Math.max(9f, Math.round(12f * uiScale));
                float padBot = Math.max(10f, Math.round(13f * uiScale));
                float cardX = Math.max(4f, Math.min(stackMinX, emblemX - headSlide) - padX);
                float cardR = Math.min(width - 4f, Math.max(stackMaxR + padX, (emblemX - headSlide) + heroWApprox + padX));
                float cardY = Math.max(4f, emblemY - padTop);
                float cardB = Math.min(dockY - 4f, stackMaxB + padBot);
                float cardW = Math.max(60f, cardR - cardX);
                float cardH = Math.max(60f, cardB - cardY);
                float cardRadius = Math.max(10f, 14f * uiScale);

                int glassTop = RTConfigTheme.isTransparentTheme()
                        ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(headProgress * 22f))
                        : RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgMain(), RTConfigTheme.bgCard(), 0.55f), Math.round(headProgress * 150f));
                int glassBot = RTConfigTheme.isTransparentTheme()
                        ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(headProgress * 10f))
                        : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), Math.round(headProgress * 185f));
                nvg.drawGradientRoundedRect(vg, cardX, cardY, cardW, cardH, glassTop, glassBot, cardRadius, NanoVGHelper.GradientDirection.DOWN);
                // Fresnel specular top highlight rim
                nvg.drawLine(vg, cardX + cardRadius, cardY + 0.9f, cardX + cardW - cardRadius, cardY + 0.9f, 1.0f,
                        RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(headProgress * (RTConfigTheme.isTransparentTheme() ? 65f : 34f))));
                nvg.drawHollowRoundRect(vg, cardX + 0.5f, cardY + 0.5f, cardW - 1f, cardH - 1f,
                        RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.controlBorder(), accent, 0.22f), Math.round(headProgress * 135f)),
                        cardRadius, 1.0f);
            }

            // Soft breathing aura behind emblem
            float haloPad = (2.0f + breath * 1.4f) * uiScale;
            nvg.drawRoundedRect(vg, emblemX - haloPad, emblemY - haloPad,
                    emblemSize + haloPad * 2f, emblemSize + haloPad * 2f,
                    RTConfigTheme.withAlpha(accent, Math.round(headProgress * (20f + breath * 24f))),
                    emblemR + haloPad * 0.6f);

            nvg.drawGradientRoundedRect(vg, emblemX, emblemY, emblemSize, emblemSize,
                    RTConfigTheme.isTransparentTheme() ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(headProgress * 36f))
                            : RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgCard(), accent, 0.25f), Math.round(headProgress * 240f)),
                    RTConfigTheme.isTransparentTheme() ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(headProgress * 22f))
                            : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), Math.round(headProgress * 245f)),
                    emblemR, NanoVGHelper.GradientDirection.DOWN);
            int emblemBorder = RTConfigTheme.blend(accent, accentLight, breath * 0.6f);
            nvg.drawHollowRoundRect(vg, emblemX + 0.5f, emblemY + 0.5f, emblemSize - 1f, emblemSize - 1f,
                    RTConfigTheme.withAlpha(emblemBorder, Math.round(headProgress * (170f + breath * 60f))), emblemR, 1.1f);
            float svgSz = emblemSize * 0.57f;
            float svgOff = (emblemSize - svgSz) * 0.5f;
            nvg.drawSvg(vg, SVGs.ONECONFIG_HEAD_DARK, emblemX + svgOff, emblemY + svgOff, svgSz, svgSz,
                    RTConfigTheme.withAlpha(RTConfigTheme.blend(accent, accentLight, breath * 0.45f), headAlpha));

            // Stylized animated per-letter "RTConfig" title with sheen sweep & subtle glow
            float textOffset = emblemSize + 9f * uiScale;
            float titleX = emblemX + textOffset;
            float titleY = emblemY + 9.5f * uiScale;
            String brand = "RTConfig";
            float sweepPos = animateOpen ? (float) ((timeSec * 2.4) % (brand.length() + 5.0)) - 2.5f : -10f;
            boolean fullRgb = RTConfigTheme.isFullRgbTheme();
            int baseTitleCol = RTConfigTheme.text100();
            int sheenCol = fullRgb ? accentLight : RTConfigTheme.blend(accent, 0xFFFFFFFF, 0.35f);

            for (int i = 0; i < brand.length(); i++) {
                String chStr = brand.substring(i, i + 1);
                float prefixW = (i == 0) ? 0f : nvg.getTextWidth(vg, brand.substring(0, i), titleSize, Fonts.BOLD);
                float dist = Math.abs(i - sweepPos);
                float sheen = Math.max(0f, 1f - dist / 2.2f);
                sheen = sheen * sheen * (3f - 2f * sheen);

                float waveY = animateOpen ? (float) Math.sin(timeSec * 3.0 - i * 0.55) * (0.65f * uiScale) - sheen * (0.85f * uiScale) : 0f;
                int letterCol;
                if (fullRgb) {
                    letterCol = RTConfigTheme.rainbowColor((float) (timeSec * 90.0 - i * 24.0), headAlpha);
                } else {
                    int blended = (i < 2)
                            ? RTConfigTheme.blend(accentLight, 0xFFFFFFFF, 0.25f + sheen * 0.55f)
                            : RTConfigTheme.blend(baseTitleCol, sheenCol, sheen * 0.85f);
                    letterCol = RTConfigTheme.withAlpha(blended, headAlpha);
                }

                if (sheen > 0.08f || i < 2) {
                    int glowAlpha = Math.round(headProgress * (i < 2 ? 40f + sheen * 50f : sheen * 60f));
                    nvg.drawText(vg, chStr, titleX + prefixW, titleY + waveY + 0.6f,
                            RTConfigTheme.withAlpha(accent, glowAlpha), titleSize, Fonts.BOLD);
                }
                nvg.drawText(vg, chStr, titleX + prefixW, titleY + waveY, letterCol, titleSize, Fonts.BOLD);
            }

            // Animated accent underline bar + crisp Forge subtitle
            float barY = emblemY + 20.5f * uiScale;
            float barW = 30f * uiScale;
            float barH = Math.max(1.8f, 2.1f * uiScale);
            nvg.drawRoundedRect(vg, titleX, barY, barW, barH, RTConfigTheme.withAlpha(accent, Math.round(headProgress * 95f)), barH * 0.5f);
            float beamT = animateOpen ? (float) ((timeSec * 0.85) % 1.0) : 0.3f;
            float beamW = barW * 0.42f;
            float beamX = titleX + (barW - beamW) * (0.5f - 0.5f * (float) Math.cos(beamT * Math.PI * 2.0));
            nvg.drawRoundedRect(vg, beamX, barY, beamW, barH, RTConfigTheme.withAlpha(accentLight, headAlpha), barH * 0.5f);

            nvg.drawText(vg, "Minecraft 1.8.9  •  Forge", titleX + barW + 6f * uiScale, emblemY + 21.8f * uiScale,
                    RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.text85(), accentLight, 0.35f + breath * 0.2f), Math.round(headProgress * 225f)),
                    Math.max(8.2f, 9.6f * uiScale), Fonts.SEMIBOLD);

            // 3. Staggered Glass Menu Buttons (proportional, tactile hover + press glide)
            for (int i = 0; i < list.size(); i++) {
                MenuButtonSlot slot = list.get(i);
                if (!slot.visible) continue;

                float slotProg = animateOpen
                        ? easeOutExpo(Math.max(0f, Math.min(1f, ((now - mainMenuOpenMs) - (i * 38L)) / 360f)))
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

                float x = baseX + (1f - slotProg) * (-16f * uiScale) + nextAnim * (3.0f * uiScale) - nextPrs * (1.0f * uiScale);
                float drawY = y + nextPrs * 0.8f;
                drawGlassMenuButton(nvg, vg, x, drawY, slotW, slotH, slot, hov, prs, nextAnim, slotProg, accent, accentLight);
            }

            // 4. Bottom-Right Utility Dock (Settings Gear + Optional Customize Menu + Quick RU/EN)
            float curDockY = dockY + dockSlideY;
            float gearSize = dockH;
            float gearX = width - gearSize - sidePad;
            float dockR = Math.max(6.5f, 7.5f * uiScale);
            setRect(settingsBtnRect, gearX, dockY, gearSize, dockH);
            boolean gearHov = inBox(mouseX, mouseY, settingsBtnRect);
            float gearAnim = RTConfigStudioWidgets.smoothHover("mm_gear_btn", gearHov);
            drawGlassPill(nvg, vg, gearX, curDockY, gearSize, dockH, dockR, gearAnim, dockProg, accent);
            float gearSvg = Math.max(9.5f, 11.2f * uiScale);
            nvg.drawSvg(vg, SVGs.GEAR_SIX_FILL, gearX + (dockH - gearSvg) * 0.5f, curDockY + (dockH - gearSvg) * 0.5f, gearSvg, gearSvg,
                    scaleAlpha(gearHov ? accentLight : RTConfigTheme.text85(), dockProg));

            float anchorLeftOfGear = gearX;
            float dockFont = Math.max(8.8f, 10.2f * uiScale);
            if (!RTConfigMainMenuConfig.hideCustomizeButton) {
                int ew = Math.max(Math.round(98f * uiScale), Math.round(nvg.getTextWidth(vg, editLabel, dockFont, Fonts.SEMIBOLD) + 30f * uiScale));
                float ex = gearX - ew - Math.max(4f, 5f * uiScale);
                anchorLeftOfGear = ex;
                setRect(editBtnRect, ex, dockY, ew, dockH);
                boolean eHov = inBox(mouseX, mouseY, editBtnRect);
                float ePrev = hoverAnims.containsKey(990) ? hoverAnims.get(990) : 0f;
                float eNext = ePrev + ((eHov ? 1f : 0f) - ePrev) * Math.min(1f, dt * 16f);
                hoverAnims.put(990, eNext);
                drawGlassPill(nvg, vg, ex, curDockY, ew, dockH, dockR, eNext, dockProg, accent);
                float penSz = Math.max(9f, 10.2f * uiScale);
                nvg.drawSvg(vg, SVGs.NOTE_PENCIL_BOLD, ex + 8f * uiScale, curDockY + (dockH - penSz) * 0.5f, penSz, penSz,
                        scaleAlpha(eHov ? accentLight : RTConfigTheme.text75(), dockProg));
                nvg.drawText(vg, editLabel, ex + 20.5f * uiScale, curDockY + dockH * 0.5f + 0.4f,
                        scaleAlpha(eHov ? RTConfigTheme.text100() : RTConfigTheme.text90(), dockProg), dockFont, Fonts.SEMIBOLD);
            } else {
                setRect(editBtnRect, 0f, 0f, 0f, 0f);
            }

            String langLabel = ru ? "RU" : "EN";
            float lw = Math.max(26f, Math.round(32f * uiScale));
            float lx = anchorLeftOfGear - lw - Math.max(4f, 5f * uiScale);
            setRect(langBtnRect, lx, dockY, lw, dockH);
            boolean lHov = inBox(mouseX, mouseY, langBtnRect);
            float lAnim = RTConfigStudioWidgets.smoothHover("mm_lang_btn", lHov);
            drawGlassPill(nvg, vg, lx, curDockY, lw, dockH, dockR, lAnim, dockProg, accent);
            nvg.drawCenteredText(vg, langLabel, lx + lw * 0.5f, curDockY + dockH * 0.5f + 0.4f,
                    scaleAlpha(lHov ? accentLight : RTConfigTheme.text85(), dockProg), dockFont, Fonts.BOLD);

            // 5. Bottom-Left Client Badge (v241 — adapts cleanly so it never touches Utility Dock)
            float footerFont = Math.max(8.4f, 9.6f * uiScale);
            String fullFooter = "RTConfig v241  •  " + (ru ? "Кастомное меню" : "Custom Menus");
            String footer = (sidePad + nvg.getTextWidth(vg, fullFooter, footerFont, Fonts.MEDIUM) > lx - 8f)
                    ? "RTConfig v241"
                    : fullFooter;
            if (sidePad + nvg.getTextWidth(vg, footer, footerFont, Fonts.MEDIUM) <= lx - 6f) {
                nvg.drawText(vg, footer, sidePad, curDockY + dockH * 0.5f + 0.4f,
                        scaleAlpha(RTConfigTheme.text60(), dockProg), footerFont, Fonts.MEDIUM);
            }
        });

        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    private static void drawGlassPill(NanoVGHelper nvg, long vg, float x, float y, float w, float h, float r,
                                      float hoverAnim, float appearAlpha, int accent) {
        int baseBg = RTConfigTheme.isTransparentTheme()
                ? 0x24FFFFFF
                : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 210);
        int hovBg = RTConfigTheme.isTransparentTheme()
                ? 0x3CFFFFFF
                : RTConfigTheme.withAlpha(RTConfigTheme.blend(baseBg, accent, 0.24f), 232);
        int fill = scaleAlpha(RTConfigTheme.blend(baseBg, hovBg, hoverAnim), appearAlpha);
        int border = scaleAlpha(RTConfigTheme.blend(RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 195), accent, 0.25f + hoverAnim * 0.65f), appearAlpha);
        nvg.drawRoundedRect(vg, x, y, w, h, fill, r);
        nvg.drawLine(vg, x + r, y + 0.9f, x + w - r, y + 0.9f, 0.85f,
                RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(appearAlpha * (22f + hoverAnim * 26f))));
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, 1.0f);
    }

    private static void drawGlassMenuButton(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                            MenuButtonSlot slot, boolean hovered, boolean pressed, float hoverAnim,
                                            float appearAlpha, int accent, int accentLight) {
        float r = RTConfigTheme.buttonCornerRadiusPx(h);
        boolean singleBtn = RTConfigTheme.isButtonSingleColor();
        boolean useAccent = slot.accent && !singleBtn;

        int restRaw = RTConfigTheme.buttonFill(useAccent, false, false, false, false, 0);
        int hovRaw = RTConfigTheme.buttonFill(useAccent, true, pressed, false, false, 0);
        int fill = scaleAlpha(RTConfigTheme.blend(restRaw, hovRaw, hoverAnim), appearAlpha);

        int borderRest = RTConfigTheme.buttonBorder(useAccent, false, false, false);
        int borderHov = RTConfigTheme.buttonBorder(useAccent, true, false, false);
        int border = scaleAlpha(RTConfigTheme.blend(borderRest, borderHov, hoverAnim), appearAlpha);

        nvg.drawRoundedRect(vg, x, y, w, h, fill, r);
        if (!singleBtn) {
            nvg.drawGradientRoundedRect(vg, x + 1f, y + 1f, Math.max(2f, w - 2f), Math.min(12f, h * 0.45f),
                    RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(appearAlpha * (useAccent ? 34f : (14f + hoverAnim * 16f)))),
                    0x00FFFFFF, Math.max(1f, r - 1f), NanoVGHelper.GradientDirection.DOWN);
            // Fresnel top highlight edge
            nvg.drawLine(vg, x + r, y + 0.9f, x + w - r, y + 0.9f, 0.9f,
                    RTConfigTheme.withAlpha(useAccent ? 0xFFFFFFFF : accentLight,
                            Math.round(appearAlpha * (useAccent ? 70f : (18f + hoverAnim * 65f)))));
        }
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, (useAccent || hovered) ? 1.15f : 0.95f);

        if (!singleBtn) {
            float barH = h * (0.40f + hoverAnim * 0.34f);
            float barY = y + (h - barH) * 0.5f;
            float barW = 2.4f + hoverAnim * 1.1f;
            int barCol = useAccent
                    ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(appearAlpha * 230f))
                    : RTConfigTheme.withAlpha(RTConfigTheme.blend(accent, accentLight, hoverAnim * 0.5f),
                    Math.round(appearAlpha * (115f + hoverAnim * 140f)));
            nvg.drawRoundedRect(vg, x + 4.5f, barY, barW, barH, barCol, barW * 0.5f);
        }

        SVG icon = resolveButtonIcon(slot.id);
        int textCol = scaleAlpha(RTConfigTheme.buttonTextColor(useAccent, hovered, false, false), appearAlpha);
        float fontSize = Math.max(8.8f, Math.min(16.0f, h * 0.44f)) * RTConfigTheme.buttonFontScale();
        String label = slot.getDisplayLabel();
        if (icon != null && w >= 92) {
            float iconSize = Math.max(9f, Math.min(16f, h * 0.47f)) + hoverAnim * 0.6f;
            float iconX = x + Math.max(10f, h * 0.36f);
            float textStart = iconX + iconSize + Math.max(6f, h * 0.24f);
            float textMaxW = Math.max(24f, (x + w - Math.max(8f, h * 0.28f)) - textStart);
            int iconCol = (useAccent || hovered)
                    ? textCol
                    : scaleAlpha(RTConfigTheme.blend(textCol, accentLight, 0.18f), appearAlpha);
            nvg.drawSvg(vg, icon, iconX, y + (h - iconSize) * 0.5f, iconSize, iconSize, iconCol);
            nvg.drawText(vg, fitTextWidth(nvg, vg, label, textMaxW, fontSize, Fonts.SEMIBOLD),
                    textStart, y + h * 0.5f + 0.4f, textCol, fontSize, Fonts.SEMIBOLD);
        } else {
            String fitted = fitTextWidth(nvg, vg, label, Math.max(24f, w - 12f), fontSize, Fonts.SEMIBOLD);
            nvg.drawCenteredText(vg, fitted, x + w * 0.5f, y + h * 0.5f + 0.4f, textCol, fontSize, Fonts.SEMIBOLD);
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
     * Shared responsive layout computation used by both the live Main Menu and Glass Dock Studio Editor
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
                int startX = Math.max(GRID_SIZE, Math.min(screenW - (cellW * 2 + colGap) - GRID_SIZE, rects.get(0)[0]));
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
        int x = Math.round(screenW * slot.xPct);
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
                return SVGs.LAYOUT_ALT;
            case ACTION_MULTIPLAYER:
                return SVGs.USERS_02;
            case ACTION_MODS:
                return SVGs.FADERS_HORIZONTAL_BOLD;
            case ACTION_RTCONFIG:
                return SVGs.ONECONFIG_HEAD_DARK;
            case ACTION_OPTIONS:
                return SVGs.SETTINGS_02;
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
