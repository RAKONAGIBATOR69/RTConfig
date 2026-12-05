package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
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
import org.lwjgl.opengl.GL11;

/**
 * Pure-GL Better Loading Screen renderer for RTConfig 1.8.9:
 * - Replaces early Mojang splash (safe before NanoVG or FontRenderer initialization)
 * - Adds sleek animated progress bar & PvP/client tip banner on GuiConnecting / GuiDownloadTerrain / GuiScreenWorking
 */
public final class RTConfigLoadingRenderer {
    private static final String[] TIPS_EN = {
            "Tip: Press Right Shift to open RTConfig Client Dashboard.",
            "Tip: Hold Middle Mouse Button on any module to customize its icon.",
            "Tip: Use Edit HUD in Interface to drag & resize Chat, Tab, and Scoreboard.",
            "Tip: Create unlimited hotkeys in Custom Macros (+) inside Tweaks.",
            "Tip: Crosshair Studio supports up to 120x120 grids and 16 animated frames."
    };
    private static final String[] TIPS_RU = {
            "Совет: Нажмите Right Shift для открытия панели RTConfig.",
            "Совет: Нажмите СКМ по модулю, чтобы поставить свою иконку.",
            "Совет: В редакторе HUD можно двигать и масштабировать Чат, Таб и Скорборд.",
            "Совет: В разделе Макросы (+) можно создать любые бинды на команды.",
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

    public static void onGuiDrawPost(GuiScreen screen) {
        if (screen == null || !RTConfigMainMenuConfig.isBetterLoadingActive()) return;
        if (!(screen instanceof GuiConnecting || screen instanceof GuiDownloadTerrain || screen instanceof GuiScreenWorking)) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.fontRendererObj == null) return;

        ScaledResolution sr = new ScaledResolution(mc);
        int w = sr.getScaledWidth();
        int h = sr.getScaledHeight();
        float cx = w * 0.5f;

        int accent = RTConfigTheme.accent();
        int bgCard = RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 220);
        int border = RTConfigTheme.withAlpha(accent, 175);

        boolean showTip = RTConfigMainMenuConfig.betterLoadingShowTips;
        boolean showBar = RTConfigMainMenuConfig.betterLoadingAccentBar;
        if (!showTip && !showBar) return;

        float cardW = Math.min(340f, w - 32f);
        float cardH = showTip ? 38f : 18f;
        float cardX = cx - cardW * 0.5f;
        float cardY = h - cardH - 18f;

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

        drawSolid(cardX, cardY, cardX + cardW, cardY + cardH, bgCard);
        drawSolid(cardX, cardY, cardX + cardW, cardY + 1.2f, border);
        drawSolid(cardX, cardY + cardH - 1.2f, cardX + cardW, cardY + cardH, border);

        if (showBar) {
            float trackW = cardW - 24f;
            float trackX = cardX + 12f;
            float trackY = cardY + (showTip ? 26f : 7f);
            drawSolid(trackX, trackY, trackX + trackW, trackY + 3.5f, 0x28FFFFFF);

            double phase = (System.currentTimeMillis() % 1400L) / 1400.0;
            float pulseW = Math.max(36f, trackW * 0.30f);
            float travel = trackW - pulseW;
            float px = trackX + (float) (0.5 - 0.5 * Math.cos(phase * Math.PI * 2.0)) * travel;
            drawSolid(px, trackY, px + pulseW, trackY + 3.5f, RTConfigTheme.withAlpha(accent, 245));
        }

        GlStateManager.enableTexture2D();
        if (showTip) {
            String[] pool = RTConfigI18n.isRussian() ? TIPS_RU : TIPS_EN;
            int idx = (int) ((System.currentTimeMillis() / 5500L) % pool.length);
            String tip = pool[idx];
            FontRenderer fr = mc.fontRendererObj;
            String trimmed = fr.trimStringToWidth(tip, (int) (cardW - 20f));
            int tw = fr.getStringWidth(trimmed);
            fr.drawStringWithShadow(trimmed, cx - tw * 0.5f, cardY + 10f, 0xFFE8ECF4);
        }

        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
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
