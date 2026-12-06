package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenWorking;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

/**
 * Better Loading Screen renderer for RTConfig 1.8.9:
 * - Pure-GL early Mojang splash (safe before NanoVG or FontRenderer initialization)
 * - NanoVG bottom glass card with status label, animated accent bar & rotating tips on GuiConnecting / GuiDownloadTerrain / GuiScreenWorking
 */
public final class RTConfigLoadingRenderer {
    public static final RTConfigLoadingRenderer INSTANCE = new RTConfigLoadingRenderer();

    private static final String[] TIPS_EN = {
            "Tip: Press Right Shift to open RTConfig Client Dashboard.",
            "Tip: Hold Middle Mouse Button on any module to customize its icon.",
            "Tip: Use Edit HUD in Interface to drag & resize Chat, Tab, and Scoreboard.",
            "Tip: Use ChatMacros in Tweaks for GL / GG & custom chat keybinds.",
            "Tip: Crosshair Studio supports up to 120x120 grids and 16 animated frames."
    };
    private static final String[] TIPS_RU = {
            "Совет: Нажмите Right Shift для открытия панели RTConfig.",
            "Совет: Нажмите СКМ по модулю, чтобы поставить свою иконку.",
            "Совет: В редакторе HUD можно двигать и масштабировать Чат, Таб и Скорборд.",
            "Совет: В разделе ChatMacros доступны стоковые GL/GG и свои бинды сообщений.",
            "Совет: Студия прицела поддерживает сетки до 120x120 и до 16 кадров анимации."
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

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onDrawScreenPost(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (event != null) {
            onGuiDrawPost(event.gui);
        }
    }

    public static void onGuiDrawPost(GuiScreen screen) {
        if (screen == null || !RTConfigMainMenuConfig.isBetterLoadingActive()) return;
        if (!(screen instanceof GuiConnecting || screen instanceof GuiDownloadTerrain || screen instanceof GuiScreenWorking)) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;

        final boolean showTip = RTConfigMainMenuConfig.betterLoadingShowTips;
        final boolean showBar = RTConfigMainMenuConfig.betterLoadingAccentBar;

        ScaledResolution sr = new ScaledResolution(mc);
        final float w = Math.max(1f, sr.getScaledWidth());
        final float h = Math.max(1f, sr.getScaledHeight());
        final float cx = w * 0.5f;

        final int accent = RTConfigTheme.accent();
        final int accentLight = RTConfigTheme.accentLight();
        final int bgTop = RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgCard(), 0xFF0A090E, 0.35f), 226);
        final int bgBot = RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgMain(), 0xFF050408, 0.45f), 236);
        final int border = RTConfigTheme.withAlpha(accent, 145);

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

        final float cardW = Math.min(360f, Math.max(180f, w - 32f));
        final float cardH = showTip ? (showBar ? 50f : 40f) : (showBar ? 30f : 24f);
        final float cardX = cx - cardW * 0.5f;
        final float cardY = h - cardH - 18f;
        final float radius = 8f;

        try {
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                nvg.drawDropShadow(vg, cardX, cardY + 1f, cardW, cardH, 12f, 1.5f, radius);
                nvg.drawGradientRoundedRect(vg, cardX, cardY, cardW, cardH, bgTop, bgBot, radius, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, cardX, cardY, cardW, cardH, border, radius, 1.0f);

                // Status header with pulsing accent dot
                float dotPulse = (float) (0.55 + 0.45 * Math.sin(System.currentTimeMillis() / 220.0));
                float statusY = cardY + 12.5f;
                nvg.drawCircle(vg, cardX + 14f, statusY, 3.5f, RTConfigTheme.withAlpha(accent, Math.round(70f * dotPulse)));
                nvg.drawCircle(vg, cardX + 14f, statusY, 2.0f, RTConfigTheme.withAlpha(accentLight, Math.round(210f + 45f * dotPulse)));

                String fitStatus = fitText(nvg, vg, statusText, cardW - 36f, 8.8f, Fonts.SEMIBOLD);
                nvg.drawText(vg, fitStatus, cardX + 22f, statusY + 0.5f, 0xFFF2F5FA, 8.8f, Fonts.SEMIBOLD);

                if (showTip) {
                    String tip = fitText(nvg, vg, rawTip, cardW - 26f, 8.2f, Fonts.REGULAR);
                    nvg.drawText(vg, tip, cardX + 13f, cardY + 27.5f, 0xFFB8C0D0, 8.2f, Fonts.REGULAR);
                }

                if (showBar) {
                    float trackW = cardW - 26f;
                    float trackX = cardX + 13f;
                    float trackY = cardY + cardH - 10.5f;
                    float trackH = 3.5f;
                    nvg.drawRoundedRect(vg, trackX, trackY, trackW, trackH, 0x26FFFFFF, trackH * 0.5f);

                    double phase = (System.currentTimeMillis() % 1400L) / 1400.0;
                    float pulseW = Math.max(42f, trackW * 0.30f);
                    float travel = Math.max(0f, trackW - pulseW);
                    float px = trackX + (float) (0.5 - 0.5 * Math.cos(phase * Math.PI * 2.0)) * travel;
                    nvg.drawGradientRoundedRect(vg, px, trackY, pulseW, trackH,
                            RTConfigTheme.withAlpha(accent, 245), RTConfigTheme.withAlpha(accentLight, 255),
                            trackH * 0.5f, NanoVGHelper.GradientDirection.RIGHT);
                }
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
