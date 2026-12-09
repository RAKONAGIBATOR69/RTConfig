package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.PreShutdownEvent;
import cc.polyfrost.oneconfig.events.event.RenderEvent;
import cc.polyfrost.oneconfig.events.event.Stage;
import cc.polyfrost.oneconfig.internal.config.RTConfigCursorConfig;
import cc.polyfrost.oneconfig.internal.renderer.RTConfigGifDecoder;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.eventbus.Subscribe;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Cursor;
import org.lwjgl.input.Mouse;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Runtime Custom Cursor Manager for RTConfig 1.8.9:
 * - Safely hides the LWJGL native OS cursor ONLY after custom cursor rendering succeeds cleanly
 * - Draws on Forge DrawScreenEvent.Post (inside active GUI FBO) with deduplicated RenderEvent.END fallback
 * - Renders crisp NanoVG vector presets, 16x16 drawn RGBA cursor art, uploaded PNGs, or pure-GL fallback
 * - Smooth spring click feedback + subtle ripple
 */
public class RTConfigCursorManager {
    public static final RTConfigCursorManager INSTANCE = new RTConfigCursorManager();
    public static final int GRID_SIZE = 16;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String DYN_DRAWN_KEY = "rtconfig_cursor_drawn";
    private static final String DYN_PNG_KEY = "rtconfig_cursor_png";

    public static final class CursorArtData {
        public int hotspotX = 1;
        public int hotspotY = 1;
        public int[] pixels = new int[GRID_SIZE * GRID_SIZE];
    }

    private Cursor emptyNativeCursor;
    private boolean emptyCursorInitAttempted = false;
    private boolean nativeCursorHidden = false;
    private boolean renderedThisFrame = false;

    private CursorArtData artData;
    private float clickPulse = 0f;
    private float rippleAlpha = 0f;
    private float rippleRadius = 0f;
    private boolean prevDown = false;
    private long lastFrameMs = 0L;

    private RTConfigCursorManager() {
    }

    public void init() {
        EventManager.INSTANCE.register(this);
        MinecraftForge.EVENT_BUS.register(this);
        getArtData();
    }

    private File getCursorDir() {
        Minecraft mc = Minecraft.getMinecraft();
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = new File(new File(base, "OneConfig"), "rtconfig");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File getArtJsonFile() {
        return new File(getCursorDir(), "cursor_art.json");
    }

    private File getDrawnPngFile() {
        return new File(getCursorDir(), "cursor_drawn.png");
    }

    public File getCustomPngFile() {
        return new File(getCursorDir(), "cursor_custom.png");
    }

    public synchronized CursorArtData getArtData() {
        if (artData != null) return artData;
        File f = getArtJsonFile();
        if (f.isFile()) {
            try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                CursorArtData loaded = GSON.fromJson(r, CursorArtData.class);
                if (loaded != null && loaded.pixels != null && loaded.pixels.length == GRID_SIZE * GRID_SIZE) {
                    loaded.hotspotX = clamp(loaded.hotspotX, 0, GRID_SIZE - 1);
                    loaded.hotspotY = clamp(loaded.hotspotY, 0, GRID_SIZE - 1);
                    artData = loaded;
                    writeDrawnPngSnapshot(artData);
                    return artData;
                }
            } catch (Throwable ignored) {
            }
        }
        artData = buildDefaultArrowArt();
        saveArtData();
        return artData;
    }

    public synchronized void saveArtData() {
        CursorArtData d = getArtData();
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(getArtJsonFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(d, w);
        } catch (Throwable ignored) {
        }
        writeDrawnPngSnapshot(d);
    }

    public synchronized void resetDrawnArtToDefault() {
        artData = buildDefaultArrowArt();
        saveArtData();
    }

    private void writeDrawnPngSnapshot(CursorArtData d) {
        try {
            BufferedImage img = new BufferedImage(GRID_SIZE, GRID_SIZE, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < GRID_SIZE; y++) {
                for (int x = 0; x < GRID_SIZE; x++) {
                    img.setRGB(x, y, d.pixels[y * GRID_SIZE + x]);
                }
            }
            ImageIO.write(img, "PNG", getDrawnPngFile());
            AssetHelper.INSTANCE.invalidateDynamicImage(DYN_DRAWN_KEY);
        } catch (Throwable ignored) {
        }
    }

    public boolean importCustomPng(File src) {
        if (src == null || !src.isFile()) return false;
        try {
            BufferedImage img = ImageIO.read(src);
            if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) {
                RTConfigGifDecoder.DecodedMedia media = RTConfigGifDecoder.decodeFile(src, 256);
                if (media == null || media.frames == null || media.frames.isEmpty()) return false;
                RTConfigGifDecoder.DecodedFrame f = media.frames.get(0);
                img = new BufferedImage(f.width, f.height, BufferedImage.TYPE_INT_ARGB);
                img.setRGB(0, 0, f.width, f.height, f.argbPixels, 0, f.width);
            }
            ImageIO.write(img, "PNG", getCustomPngFile());
            AssetHelper.INSTANCE.invalidateDynamicImage(DYN_PNG_KEY);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static CursorArtData buildDefaultArrowArt() {
        CursorArtData d = new CursorArtData();
        d.hotspotX = 1;
        d.hotspotY = 1;
        String[] rows = {
                "................",
                ".O..............",
                ".OO.............",
                ".OXO............",
                ".OXXO...........",
                ".OXXXO..........",
                ".OXXXXO.........",
                ".OXXXXXO........",
                ".OXXXXXXO.......",
                ".OXXXXXXXO......",
                ".OXXXXXOOO......",
                ".OXXOXXO........",
                ".OXO.OXXO.......",
                ".OO..OXXO.......",
                "......OO........",
                "................"
        };
        int outline = 0xFF141116;
        int fill = 0xFFFFFFFF;
        for (int y = 0; y < GRID_SIZE; y++) {
            String row = rows[y];
            for (int x = 0; x < GRID_SIZE; x++) {
                char c = row.charAt(x);
                d.pixels[y * GRID_SIZE + x] = (c == 'O') ? outline : (c == 'X' ? fill : 0);
            }
        }
        return d;
    }

    private void ensureEmptyNativeCursor() {
        if (emptyCursorInitAttempted) return;
        emptyCursorInitAttempted = true;
        try {
            if (!Mouse.isCreated()) return;
            IntBuffer buf = BufferUtils.createIntBuffer(1);
            buf.put(0, 0);
            emptyNativeCursor = new Cursor(1, 1, 0, 0, 1, buf, null);
        } catch (Throwable t) {
            emptyNativeCursor = null;
        }
    }

    private void updateNativeCursorState(boolean shouldHide) {
        if (shouldHide == nativeCursorHidden) return;
        try {
            if (!Mouse.isCreated()) {
                nativeCursorHidden = false;
                return;
            }
            if (shouldHide && emptyNativeCursor != null) {
                Mouse.setNativeCursor(emptyNativeCursor);
                nativeCursorHidden = true;
            } else {
                Mouse.setNativeCursor(null);
                nativeCursorHidden = false;
            }
        } catch (Throwable t) {
            nativeCursorHidden = false;
        }
    }

    @Subscribe
    private void onPreShutdown(PreShutdownEvent event) {
        updateNativeCursorState(false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onDrawScreenPost(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (renderedThisFrame) return;
        renderedThisFrame = renderCustomCursorFrame();
    }

    @Subscribe
    private void onRenderEvent(RenderEvent event) {
        if (event == null) return;
        if (event.stage == Stage.START) {
            renderedThisFrame = false;
            return;
        }
        if (event.stage != Stage.END) return;
        if (!renderedThisFrame) {
            renderedThisFrame = renderCustomCursorFrame();
        }
    }

    private boolean renderCustomCursorFrame() {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            boolean guiOpen = mc != null && mc.currentScreen != null;
            boolean mouseReady = Mouse.isCreated();
            boolean grabbed = mouseReady && Mouse.isGrabbed();
            boolean active = RTConfigCursorConfig.isActive();
            boolean visible = Display.isCreated() && Display.isVisible();

            if (!active || !guiOpen || grabbed || !mouseReady || !visible) {
                updateNativeCursorState(false);
                return false;
            }

            float dispW = Math.max(1f, Display.getWidth());
            float dispH = Math.max(1f, Display.getHeight());
            float winW = Math.max(1f, (float) UResolution.getWindowWidth());
            float winH = Math.max(1f, (float) UResolution.getWindowHeight());

            float mousePxX = (Mouse.getX() / dispW) * winW;
            float mousePxY = winH - (Mouse.getY() / dispH) * winH;

            boolean insideWindow = Mouse.isInsideWindow()
                    || (mousePxX >= -2f && mousePxX <= winW + 2f && mousePxY >= -2f && mousePxY <= winH + 2f);
            if (!insideWindow) {
                updateNativeCursorState(false);
                return false;
            }

            long now = System.currentTimeMillis();
            float dt = lastFrameMs == 0L ? 0.016f : Math.min(0.08f, Math.max(0.001f, (now - lastFrameMs) / 1000.0f));
            lastFrameMs = now;

            boolean down = Mouse.isButtonDown(0) || Mouse.isButtonDown(1);
            if (down && !prevDown && RTConfigCursorConfig.clickAnimation) {
                rippleAlpha = 0.85f;
                rippleRadius = 2.0f;
            }
            prevDown = down;

            float targetPulse = (down && RTConfigCursorConfig.clickAnimation) ? 1.0f : 0.0f;
            clickPulse += (targetPulse - clickPulse) * Math.min(1f, dt * 24f);
            if (rippleAlpha > 0.01f) {
                rippleAlpha = Math.max(0f, rippleAlpha - dt * 3.4f);
                rippleRadius += dt * 38f;
            } else {
                rippleAlpha = 0f;
            }

            ScaledResolution sr = new ScaledResolution(mc);
            float scaledW = Math.max(1f, sr.getScaledWidth());
            float scaledH = Math.max(1f, sr.getScaledHeight());
            final float guiMx = Math.max(0f, Math.min(scaledW, (Mouse.getX() / dispW) * scaledW));
            final float guiMy = Math.max(0f, Math.min(scaledH, scaledH - (Mouse.getY() / dispH) * scaledH));
            final float guiScale = Math.max(0.5f, RTConfigCursorConfig.cursorScale) * 0.85f;

            boolean renderedOk = false;
            GL11.glPushAttrib(GL11.GL_SCISSOR_BIT | GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT);
            try {
                GlStateManager.colorMask(true, true, true, true);
                GlStateManager.disableDepth();
                GlStateManager.disableLighting();
                GlStateManager.disableCull();
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
                GL11.glDisable(GL11.GL_SCISSOR_TEST);

                NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                    NanoVG.nvgResetScissor(vg);
                    NanoVG.nvgResetTransform(vg);
                    renderCursorAt(vg, guiMx, guiMy, guiScale, RTConfigCursorConfig.cursorPreset, clickPulse, rippleAlpha, rippleRadius);
                });
                renderedOk = true;
            } catch (Throwable nvgErr) {
                // Fallback to direct GL vector cursor so the user never loses their pointer
                renderedOk = drawGlFallbackCursor(guiMx, guiMy, guiScale);
            } finally {
                GL11.glPopAttrib();
                cc.polyfrost.oneconfig.internal.gui.RTConfigShaderCompat.syncGlStateAfterAttribPop();
            }

            GlStateManager.enableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.color(1f, 1f, 1f, 1f);

            ensureEmptyNativeCursor();
            updateNativeCursorState(renderedOk && emptyNativeCursor != null);
            return renderedOk;
        } catch (Throwable ignored) {
            updateNativeCursorState(false);
            return false;
        }
    }

    private boolean drawGlFallbackCursor(float mx, float my, float s) {
        try {
            int accent = RTConfigCursorConfig.followThemeAccent
                    ? RTConfigTheme.accent()
                    : (RTConfigCursorConfig.outlineColor != null ? RTConfigCursorConfig.outlineColor.getRGB() : RTConfigTheme.accent());
            int fill = RTConfigCursorConfig.primaryColor != null ? RTConfigCursorConfig.primaryColor.getRGB() : 0xFFFFFFFF;

            GlStateManager.pushMatrix();
            GlStateManager.translate(mx, my, 450f);
            GlStateManager.scale(s, s, 1f);
            GlStateManager.disableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

            Tessellator tess = Tessellator.getInstance();
            WorldRenderer wr = tess.getWorldRenderer();

            float aR = ((accent >> 16) & 0xFF) / 255f;
            float aG = ((accent >> 8) & 0xFF) / 255f;
            float aB = (accent & 0xFF) / 255f;
            GlStateManager.color(aR, aG, aB, 1f);
            wr.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION);
            wr.pos(-0.8, -0.8, 0).endVertex();
            wr.pos(-0.8, 17.5, 0).endVertex();
            wr.pos(13.2, 12.2, 0).endVertex();
            tess.draw();

            float fR = ((fill >> 16) & 0xFF) / 255f;
            float fG = ((fill >> 8) & 0xFF) / 255f;
            float fB = (fill & 0xFF) / 255f;
            GlStateManager.color(fR, fG, fB, 1f);
            wr.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION);
            wr.pos(0.4, 0.8, 0).endVertex();
            wr.pos(0.4, 15.2, 0).endVertex();
            wr.pos(11.0, 11.2, 0).endVertex();
            tess.draw();

            GlStateManager.enableTexture2D();
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.popMatrix();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Renders any preset/drawn/PNG cursor at exact coordinates (shared between live overlay and Cursor Studio preview).
     */
    public void renderCursorAt(long vg, float mx, float my, float scale, int preset,
                               float pressPulse, float clickRippleAlpha, float clickRippleRadius) {
        int accent = RTConfigCursorConfig.followThemeAccent
                ? RTConfigTheme.accent()
                : (RTConfigCursorConfig.outlineColor != null ? RTConfigCursorConfig.outlineColor.getRGB() : RTConfigTheme.accent());
        int fill = RTConfigCursorConfig.primaryColor != null ? RTConfigCursorConfig.primaryColor.getRGB() : 0xFFFFFFFF;
        boolean shadow = RTConfigCursorConfig.cursorShadow;

        if (clickRippleAlpha > 0.02f) {
            NanoVGHelper.INSTANCE.drawHollowEllipse(vg, mx, my, clickRippleRadius * scale, clickRippleRadius * scale,
                    RTConfigTheme.withAlpha(accent, Math.round(clickRippleAlpha * 180f)), 1.6f);
        }

        float animScale = scale * (1.0f - 0.13f * pressPulse);

        switch (preset) {
            case RTConfigCursorConfig.PRESET_CLASSIC_PIXEL:
                drawClassicPixelCursor(vg, mx, my, animScale, fill, accent, shadow);
                break;
            case RTConfigCursorConfig.PRESET_MINIMAL_RING:
                drawMinimalRingCursor(vg, mx, my, animScale, fill, accent, shadow, pressPulse);
                break;
            case RTConfigCursorConfig.PRESET_PRECISION_CROSS:
                drawPrecisionCrossCursor(vg, mx, my, animScale, fill, accent, shadow);
                break;
            case RTConfigCursorConfig.PRESET_NEON_BLADE:
                drawNeonBladeCursor(vg, mx, my, animScale, fill, accent, shadow);
                break;
            case RTConfigCursorConfig.PRESET_CUSTOM_DRAWN:
                drawCustomArtCursor(vg, mx, my, animScale, shadow);
                break;
            case RTConfigCursorConfig.PRESET_CUSTOM_PNG:
                if (!drawCustomPngCursor(vg, mx, my, animScale, shadow)) {
                    drawVectorArrowCursor(vg, mx, my, animScale, fill, accent, shadow);
                }
                break;
            case RTConfigCursorConfig.PRESET_VECTOR_ARROW:
            default:
                drawVectorArrowCursor(vg, mx, my, animScale, fill, accent, shadow);
                break;
        }
    }

    private void drawVectorArrowCursor(long vg, float mx, float my, float s, int fill, int accent, boolean shadow) {
        NanoVG.nvgSave(vg);
        NanoVG.nvgTranslate(vg, mx, my);
        NanoVG.nvgScale(vg, s, s);

        if (shadow) {
            NanoVG.nvgBeginPath(vg);
            NanoVG.nvgMoveTo(vg, 1.4f, 2.2f);
            NanoVG.nvgLineTo(vg, 1.4f, 19.6f);
            NanoVG.nvgLineTo(vg, 6.2f, 15.2f);
            NanoVG.nvgLineTo(vg, 9.6f, 22.0f);
            NanoVG.nvgLineTo(vg, 12.1f, 20.8f);
            NanoVG.nvgLineTo(vg, 8.8f, 14.0f);
            NanoVG.nvgLineTo(vg, 14.8f, 13.8f);
            NanoVG.nvgClosePath(vg);
            setNvgColor(vg, 0x66000000, true);
            NanoVG.nvgFill(vg);
        }

        NanoVG.nvgBeginPath(vg);
        NanoVG.nvgMoveTo(vg, 0f, 0f);
        NanoVG.nvgLineTo(vg, 0f, 18.2f);
        NanoVG.nvgLineTo(vg, 4.9f, 13.8f);
        NanoVG.nvgLineTo(vg, 8.3f, 20.6f);
        NanoVG.nvgLineTo(vg, 10.8f, 19.4f);
        NanoVG.nvgLineTo(vg, 7.5f, 12.6f);
        NanoVG.nvgLineTo(vg, 13.6f, 12.4f);
        NanoVG.nvgClosePath(vg);

        setNvgColor(vg, fill, true);
        NanoVG.nvgFill(vg);

        NanoVG.nvgStrokeWidth(vg, 1.5f);
        setNvgColor(vg, accent, false);
        NanoVG.nvgStroke(vg);

        NanoVG.nvgRestore(vg);
    }

    private void drawNeonBladeCursor(long vg, float mx, float my, float s, int fill, int accent, boolean shadow) {
        NanoVG.nvgSave(vg);
        NanoVG.nvgTranslate(vg, mx, my);
        NanoVG.nvgScale(vg, s, s);

        if (shadow) {
            NanoVG.nvgBeginPath(vg);
            NanoVG.nvgMoveTo(vg, 0f, 0f);
            NanoVG.nvgLineTo(vg, 6.8f, 17.5f);
            NanoVG.nvgLineTo(vg, 9.5f, 11.2f);
            NanoVG.nvgLineTo(vg, 16.5f, 8.6f);
            NanoVG.nvgClosePath(vg);
            NanoVG.nvgStrokeWidth(vg, 4.0f);
            setNvgColor(vg, RTConfigTheme.withAlpha(accent, 90), false);
            NanoVG.nvgStroke(vg);
        }

        NanoVG.nvgBeginPath(vg);
        NanoVG.nvgMoveTo(vg, 0f, 0f);
        NanoVG.nvgLineTo(vg, 6.2f, 16.8f);
        NanoVG.nvgLineTo(vg, 9.0f, 10.6f);
        NanoVG.nvgLineTo(vg, 15.8f, 8.0f);
        NanoVG.nvgClosePath(vg);

        setNvgColor(vg, RTConfigTheme.withAlpha(0xFF0E0B10, 235), true);
        NanoVG.nvgFill(vg);
        NanoVG.nvgStrokeWidth(vg, 1.7f);
        setNvgColor(vg, accent, false);
        NanoVG.nvgStroke(vg);

        // Glowing tip diamond
        NanoVGHelper.INSTANCE.drawCircle(vg, 2.8f, 3.0f, 1.6f, fill);
        NanoVG.nvgRestore(vg);
    }

    private void drawMinimalRingCursor(long vg, float mx, float my, float s, int fill, int accent, boolean shadow, float pulse) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float outerR = (7.2f + pulse * 1.4f) * s;
        if (shadow) {
            nvg.drawCircle(vg, mx, my + 1f * s, outerR + 1.5f * s, 0x45000000);
        }
        nvg.drawCircle(vg, mx, my, outerR, RTConfigTheme.withAlpha(accent, 45));
        nvg.drawHollowEllipse(vg, mx, my, outerR, outerR, accent, 1.8f * Math.max(0.75f, s * 0.85f));
        nvg.drawCircle(vg, mx, my, 2.3f * s, fill);
    }

    private void drawPrecisionCrossCursor(long vg, float mx, float my, float s, int fill, int accent, boolean shadow) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float gap = 3.2f * s;
        float arm = 5.5f * s;
        float thick = Math.max(1.4f, 1.8f * s);
        if (shadow) {
            nvg.drawCircle(vg, mx, my, 10f * s, 0x26000000);
        }
        nvg.drawLine(vg, mx - gap - arm, my, mx - gap, my, thick, fill);
        nvg.drawLine(vg, mx + gap, my, mx + gap + arm, my, thick, fill);
        nvg.drawLine(vg, mx, my - gap - arm, mx, my - gap, thick, fill);
        nvg.drawLine(vg, mx, my + gap, mx, my + gap + arm, thick, fill);
        nvg.drawCircle(vg, mx, my, 1.8f * s, accent);
    }

    private void drawClassicPixelCursor(long vg, float mx, float my, float s, int fill, int accent, boolean shadow) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        CursorArtData d = buildDefaultArrowArt();
        float cell = 1.25f * s;
        float ox = mx - d.hotspotX * cell;
        float oy = my - d.hotspotY * cell;
        for (int y = 0; y < GRID_SIZE; y++) {
            for (int x = 0; x < GRID_SIZE; x++) {
                int argb = d.pixels[y * GRID_SIZE + x];
                if (((argb >>> 24) & 0xFF) == 0) continue;
                int col = (argb == 0xFFFFFFFF) ? fill : accent;
                if (shadow) {
                    nvg.drawRect(vg, ox + x * cell + cell * 0.5f, oy + y * cell + cell * 0.5f, cell + 0.1f, cell + 0.1f, 0x45000000);
                }
                nvg.drawRect(vg, ox + x * cell, oy + y * cell, cell + 0.15f, cell + 0.15f, col);
            }
        }
    }

    private void drawCustomArtCursor(long vg, float mx, float my, float s, boolean shadow) {
        CursorArtData d = getArtData();
        float size = 22f * s;
        float cell = size / (float) GRID_SIZE;
        float ox = mx - (d.hotspotX + 0.5f) * cell;
        float oy = my - (d.hotspotY + 0.5f) * cell;
        File png = getDrawnPngFile();
        if (png.isFile()) {
            if (shadow) {
                NanoVGHelper.INSTANCE.drawCircle(vg, mx + size * 0.25f, my + size * 0.3f, size * 0.4f, 0x26000000);
            }
            if (NanoVGHelper.INSTANCE.drawFileImage(vg, DYN_DRAWN_KEY, png.getAbsolutePath(), ox, oy, size, size, 0f, 1.0f, 64)) {
                return;
            }
        }
        // Direct pixel fallback
        for (int y = 0; y < GRID_SIZE; y++) {
            for (int x = 0; x < GRID_SIZE; x++) {
                int c = d.pixels[y * GRID_SIZE + x];
                if (((c >>> 24) & 0xFF) == 0) continue;
                NanoVGHelper.INSTANCE.drawRect(vg, ox + x * cell, oy + y * cell, cell + 0.1f, cell + 0.1f, c);
            }
        }
    }

    private boolean drawCustomPngCursor(long vg, float mx, float my, float s, boolean shadow) {
        File png = getCustomPngFile();
        if (!png.isFile()) return false;
        CursorArtData d = getArtData();
        float size = 24f * s;
        float ox = mx - (d.hotspotX / (float) GRID_SIZE) * size;
        float oy = my - (d.hotspotY / (float) GRID_SIZE) * size;
        if (shadow) {
            NanoVGHelper.INSTANCE.drawCircle(vg, mx + size * 0.2f, my + size * 0.25f, size * 0.35f, 0x24000000);
        }
        return NanoVGHelper.INSTANCE.drawFileImage(vg, DYN_PNG_KEY, png.getAbsolutePath(), ox, oy, size, size, 0f, 1.0f, 128);
    }

    private static void setNvgColor(long vg, int argb, boolean fill) {
        NVGColor col = NanoVGHelper.INSTANCE.color(vg, argb);
        try {
            if (fill) {
                NanoVG.nvgFillColor(vg, col);
            } else {
                NanoVG.nvgStrokeColor(vg, col);
            }
        } finally {
            col.free();
        }
    }

    private static int clamp(int v, int min, int max) {
        return v < min ? min : (v > max ? max : v);
    }
}
