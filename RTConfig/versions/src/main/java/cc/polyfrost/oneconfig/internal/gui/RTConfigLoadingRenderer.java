package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.mixin.GuiScreenAccessor;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenWorking;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * Better Loading Screen renderer for RTConfig 1.8.9:
 * - Pure-GL early Mojang splash (safe before NanoVG or FontRenderer initialization)
 * - Rotating crystal spinner + luminous frosted tip banner card with side flares on GuiConnecting / GuiDownloadTerrain / GuiScreenWorking
 * - Also dispatches post-draw symmetrical title ornaments (`────✦────`) for skinned Options/Controls subscreens
 */
public final class RTConfigLoadingRenderer {
    public static final RTConfigLoadingRenderer INSTANCE = new RTConfigLoadingRenderer();

    private static final String[] TIPS_EN = {
            "Tip: Press Right Shift to open RTConfig Client Dashboard.",
            "Tip: Hold Middle Mouse Button on any module to customize its icon.",
            "Tip: Use Edit HUD in Interface to drag & resize Chat, Tab, and Scoreboard.",
            "Tip: Use ChatMacros in Tweaks for GL / GG & custom chat keybinds.",
            "Tip: Crosshair Editor supports up to 120x120 grids and 16 animated frames."
    };
    private static final String[] TIPS_RU = {
            "Совет: Нажмите Right Shift для открытия панели RTConfig.",
            "Совет: Нажмите СКМ по модулю, чтобы поставить свою иконку.",
            "Совет: В редакторе HUD можно двигать и масштабировать Чат, Таб и Скорборд.",
            "Совет: В разделе ChatMacros доступны стоковые GL/GG и свои бинды сообщений.",
            "Совет: Редактор прицела поддерживает сетки до 120x120 и до 16 кадров анимации."
    };

    private RTConfigLoadingRenderer() {
    }

    public static boolean renderSplash(Minecraft mc) {
        if (mc == null || !RTConfigMainMenuConfig.isBetterLoadingActive()) {
            return false;
        }
        try {
            ScaledResolution sr = new ScaledResolution(mc);
            int sf = Math.max(1, sr.getScaleFactor());
            int w = Math.max(1, sr.getScaledWidth());
            int h = Math.max(1, sr.getScaledHeight());

            Framebuffer fb = new Framebuffer(w * sf, h * sf, true);
            fb.bindFramebuffer(false);

            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.loadIdentity();
            GlStateManager.ortho(0.0D, w, h, 0.0D, 1000.0D, 3000.0D);
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.loadIdentity();
            GlStateManager.translate(0.0F, 0.0F, -2000.0F);
            GlStateManager.disableLighting();
            GlStateManager.disableFog();
            GlStateManager.disableDepth();
            GlStateManager.enableBlend();
            GlStateManager.disableTexture2D();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.shadeModel(GL11.GL_SMOOTH);

            int bgTop = RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 255);
            int bgBot = RTConfigTheme.blend(bgTop, 0xFF000000, 0.35f);
            int accent = RTConfigTheme.accent();

            drawGradient(0f, 0f, w, h, bgTop, bgBot);

            // Subtle radial-style center glow bar + stylized geometric RT emblem (no font required at early boot)
            float cx = w * 0.5f;
            float cy = h * 0.44f;
            float boxW = Math.min(260f, w * 0.6f);
            float boxH = 88f;
            float bx = cx - boxW * 0.5f;
            float by = cy - boxH * 0.5f;

            drawSolid(bx, by, bx + boxW, by + boxH, RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 235));
            drawSolid(bx, by, bx + boxW, by + 2.5f, RTConfigTheme.withAlpha(accent, 255));
            drawSolid(bx, by + boxH - 1f, bx + boxW, by + boxH, RTConfigTheme.withAlpha(accent, 110));

            // Geometric stylized diamond crest
            float eSize = 18f;
            float ex = cx;
            float ey = cy - 8f;
            drawSolid(ex - eSize, ey - eSize, ex + eSize, ey + eSize, RTConfigTheme.withAlpha(accent, 42));
            drawSolid(ex - eSize * 0.65f, ey - eSize * 0.65f, ex + eSize * 0.65f, ey + eSize * 0.65f, RTConfigTheme.withAlpha(accent, 210));
            drawSolid(ex - 4f, ey - 4f, ex + 4f, ey + 4f, 0xFFFFFFFF);

            // Clean startup progress track
            float barW = boxW - 44f;
            float barX = cx - barW * 0.5f;
            float barY = by + boxH - 18f;
            drawSolid(barX, barY, barX + barW, barY + 4f, 0x30FFFFFF);
            drawGradient(barX, barY, barX + barW * 0.55f, barY + 4f, RTConfigTheme.withAlpha(accent, 255), RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 255));

            if (mc.fontRendererObj != null) {
                GlStateManager.enableTexture2D();
                String title = "RTConfig Client 1.8.9";
                int tw = mc.fontRendererObj.getStringWidth(title);
                mc.fontRendererObj.drawStringWithShadow(title, cx - tw * 0.5f, barY - 15f, 0xFFF4F6FA);
            }

            GlStateManager.shadeModel(GL11.GL_FLAT);
            GlStateManager.enableTexture2D();
            GlStateManager.color(1f, 1f, 1f, 1f);

            fb.unbindFramebuffer();
            fb.framebufferRender(w * sf, h * sf);
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
            mc.updateDisplay();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean renderLoadingScreenProgress(Minecraft mc, String titleText, String stageText, int progress, Framebuffer fb) {
        if (mc == null || mc.displayWidth <= 0 || mc.displayHeight <= 0) {
            return false;
        }
        try {
            ScaledResolution sr = new ScaledResolution(mc);
            int sf = Math.max(1, sr.getScaleFactor());
            int w = Math.max(1, sr.getScaledWidth());
            int h = Math.max(1, sr.getScaledHeight());

            boolean useFbo = fb != null && OpenGlHelper.isFramebufferEnabled();
            if (useFbo) {
                int targetW = Math.max(1, w * sf);
                int targetH = Math.max(1, h * sf);
                if (fb.framebufferWidth != targetW || fb.framebufferHeight != targetH) {
                    fb.createBindFramebuffer(targetW, targetH);
                }
                fb.framebufferClear();
                fb.bindFramebuffer(false);
            } else {
                GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
                GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            }

            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.loadIdentity();
            GlStateManager.ortho(0.0D, w, h, 0.0D, 100.0D, 300.0D);
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.loadIdentity();
            GlStateManager.translate(0.0F, 0.0F, -200.0F);
            GlStateManager.disableLighting();
            GlStateManager.disableFog();
            GlStateManager.disableDepth();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

            RTConfigMainMenuRenderer.INSTANCE.renderSubmenuPanoramaLayer(w, h, w / 2, h / 2);

            final boolean ru = RTConfigI18n.isRussian();
            final String title = (titleText != null && !titleText.trim().isEmpty())
                    ? titleText.trim()
                    : (ru ? "Загрузка мира..." : "Loading world...");
            final String stage = (stageText != null && !stageText.trim().isEmpty())
                    ? stageText.trim()
                    : (progress >= 0 ? (progress + "%") : (ru ? "Подготовка..." : "Preparing..."));
            final String[] pool = ru ? TIPS_RU : TIPS_EN;
            final int idx = (int) ((System.currentTimeMillis() / 5500L) % pool.length);
            final String rawTip = pool[idx];
            final float cx = w * 0.5f;
            final float cardW = Math.min(368f, Math.max(196f, w - 56f));
            final float bottomY = h - 14f;
            final double timeSec = (System.currentTimeMillis() % 120000L) / 1000.0;
            final boolean showTip = RTConfigMainMenuConfig.betterLoadingShowTips;
            final boolean showBar = RTConfigMainMenuConfig.betterLoadingAccentBar;
            final int clampedProg = Math.max(-1, Math.min(100, progress));

            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
                int titleCol = prof.lightSurface ? 0xFF0F172A : 0xFFF8FAFC;
                int subCol = prof.lightSurface ? 0xFF475569 : 0xFFCBD5E1;

                String fitTitle = fitText(nvg, vg, title, Math.max(120f, w - 48f), 13.5f, Fonts.SEMIBOLD);
                String fitStage = fitText(nvg, vg, stage, Math.max(120f, w - 48f), 9.6f, Fonts.REGULAR);
                nvg.drawCenteredText(vg, fitTitle, cx, h * 0.5f - 48f, titleCol, 13.5f, Fonts.SEMIBOLD);
                nvg.drawCenteredText(vg, fitStage, cx, h * 0.5f - 28f, subCol, 9.6f, Fonts.REGULAR);

                RTConfigMenuThemeFX.drawCrystalSpinner(nvg, vg, cx, h * 0.5f + 10f, 10.5f, timeSec);

                if (clampedProg >= 0) {
                    float pw = Math.min(164f, Math.max(96f, w * 0.28f));
                    float px = cx - pw * 0.5f;
                    float py = h * 0.5f + 33f;
                    nvg.drawRoundedRect(vg, px, py, pw, 3.6f, 0x30FFFFFF, 1.8f);
                    float fillW = Math.max(4f, pw * (clampedProg / 100f));
                    nvg.drawGradientRoundedRect(vg, px, py, fillW, 3.6f,
                            RTConfigTheme.withAlpha(prof.primary, 240),
                            RTConfigTheme.withAlpha(prof.glowCore, 255),
                            1.8f, NanoVGHelper.GradientDirection.RIGHT);
                }

                RTConfigMenuThemeFX.drawTipBannerCard(nvg, vg, cx, bottomY, cardW,
                        title, rawTip, showTip, showBar, timeSec);
            });

            GlStateManager.enableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
            GlStateManager.color(1f, 1f, 1f, 1f);

            if (useFbo) {
                fb.unbindFramebuffer();
                fb.framebufferRender(w * sf, h * sf);
                GlStateManager.enableAlpha();
                GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
            }

            mc.updateDisplay();
            try {
                Thread.yield();
            } catch (Exception ignored) {
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onDrawScreenPost(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (event != null) {
            onGuiDrawPost(event.gui);
        }
    }

    public static void onGuiDrawPost(GuiScreen screen) {
        if (screen == null) return;
        if (!(screen instanceof GuiConnecting || screen instanceof GuiDownloadTerrain || screen instanceof GuiScreenWorking)) {
            RTConfigMenuSkinRenderer.renderScreenPostDecor(screen);
            return;
        }
        if (!RTConfigMainMenuConfig.isBetterLoadingActive()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;

        final boolean showTip = RTConfigMainMenuConfig.betterLoadingShowTips;
        final boolean showBar = RTConfigMainMenuConfig.betterLoadingAccentBar;

        ScaledResolution sr = new ScaledResolution(mc);
        final float w = Math.max(1f, sr.getScaledWidth());
        final float h = Math.max(1f, sr.getScaledHeight());
        final float cx = w * 0.5f;

        final boolean ru = RTConfigI18n.isRussian();
        final String statusText;
        if (screen instanceof GuiConnecting) {
            String ip = RTConfigMainMenuConfig.lastServerIp != null ? RTConfigMainMenuConfig.lastServerIp.trim() : "";
            statusText = ru
                    ? (ip.isEmpty() ? "Подключение к серверу..." : ("Подключение к " + ip + "..."))
                    : (ip.isEmpty() ? "Connecting to server..." : ("Connecting to " + ip + "..."));
        } else if (screen instanceof GuiDownloadTerrain) {
            statusText = ru ? "Загрузка мира..." : "Downloading terrain...";
        } else {
            statusText = ru ? "Подготовка мира..." : "Loading world...";
        }

        final String[] pool = ru ? TIPS_RU : TIPS_EN;
        final int idx = (int) ((System.currentTimeMillis() / 5500L) % pool.length);
        final String rawTip = pool[idx];
        final float cardW = Math.min(368f, Math.max(196f, w - 56f));
        final float bottomY = h - 14f;
        final double timeSec = (System.currentTimeMillis() % 120000L) / 1000.0;

        // Compute crystal spinner position cleanly between vanilla status text and Cancel button
        float cancelBtnTop = (h * 0.25f) + 132f;
        if (screen instanceof GuiConnecting && (Object) screen instanceof GuiScreenAccessor) {
            List<GuiButton> btns = ((GuiScreenAccessor) (Object) screen).getButtonList();
            if (btns != null && !btns.isEmpty()) {
                cancelBtnTop = btns.get(0).yPosition;
            }
        }
        float vanillaTextBot = (h * 0.5f) - 38f;
        final float spinY;
        final float spinRadius;
        if (screen instanceof GuiConnecting) {
            float gap = Math.max(18f, cancelBtnTop - vanillaTextBot);
            spinY = vanillaTextBot + gap * 0.48f;
            spinRadius = Math.max(6.5f, Math.min(10.5f, gap * 0.30f));
        } else {
            spinY = (h * 0.5f) + 14f;
            spinRadius = 10.5f;
        }

        try {
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                RTConfigMenuThemeFX.drawCrystalSpinner(nvg, vg, cx, spinY, spinRadius, timeSec);
                RTConfigMenuThemeFX.drawTipBannerCard(nvg, vg, cx, bottomY, cardW,
                        statusText, rawTip, showTip, showBar, timeSec);
            });
        } catch (Throwable ignored) {
        } finally {
            GlStateManager.enableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.enableAlpha();
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    private static String fitText(NanoVGHelper nvg, long vg, String text, float maxW, float size, cc.polyfrost.oneconfig.renderer.font.Font font) {
        if (text == null || text.isEmpty()) return "";
        if (nvg.getTextWidth(vg, text, size, font) <= maxW) return text;
        int len = text.length();
        while (len > 1 && nvg.getTextWidth(vg, text.substring(0, len) + "...", size, font) > maxW) {
            len--;
        }
        return text.substring(0, Math.max(1, len)) + "...";
    }

    private static void drawSolid(float left, float top, float right, float bottom, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        GlStateManager.color(r, g, b, a);
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        wr.pos(left, bottom, 0.0).endVertex();
        wr.pos(right, bottom, 0.0).endVertex();
        wr.pos(right, top, 0.0).endVertex();
        wr.pos(left, top, 0.0).endVertex();
        tess.draw();
    }

    private static void drawGradient(float left, float top, float right, float bottom, int topArgb, int botArgb) {
        float a1 = ((topArgb >>> 24) & 0xFF) / 255f;
        float r1 = ((topArgb >>> 16) & 0xFF) / 255f;
        float g1 = ((topArgb >>> 8) & 0xFF) / 255f;
        float b1 = (topArgb & 0xFF) / 255f;
        float a2 = ((botArgb >>> 24) & 0xFF) / 255f;
        float r2 = ((botArgb >>> 16) & 0xFF) / 255f;
        float g2 = ((botArgb >>> 8) & 0xFF) / 255f;
        float b2 = (botArgb & 0xFF) / 255f;
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(right, top, 0.0).color(r1, g1, b1, a1).endVertex();
        wr.pos(left, top, 0.0).color(r1, g1, b1, a1).endVertex();
        wr.pos(left, bottom, 0.0).color(r2, g2, b2, a2).endVertex();
        wr.pos(right, bottom, 0.0).color(r2, g2, b2, a2).endVertex();
        tess.draw();
    }
}
