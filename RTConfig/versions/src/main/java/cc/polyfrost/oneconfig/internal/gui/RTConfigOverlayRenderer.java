package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.utils.Notifications;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Central Forge overlay controller for RTConfig 1.8.9:
 * - Chat & Tab animation state machine + Edit-HUD offset/scale transforms
 * - Modern Chat & Tab styled backdrops (None/Clear, Liquid Glass, Frosted Glass, RTConfig Dark, Neon Accent)
 * - Smooth GL Font context state for readable downscaled Chat & Tab text
 * - Reliable Forge GL + FontRenderer Toast Notification stack (works over gameplay AND GUI screens)
 * - 15x15 vanilla-style drawable pixel crosshair renderer
 */
public class RTConfigOverlayRenderer implements Notifications.ToastListener {
    public static final RTConfigOverlayRenderer INSTANCE = new RTConfigOverlayRenderer();

    private static final int STYLE_VANILLA = 0;
    private static final int STYLE_NONE = 1;
    private static final int STYLE_LIQUID_GLASS = 2;
    private static final int STYLE_FROSTED_GLASS = 3;
    private static final int STYLE_RT_DARK = 4;
    private static final int STYLE_NEON_ACCENT = 5;
    private static final int STYLE_FULL_RGB = 6;

    private static float chatProgress = 0f;
    private static long lastChatAnimFrameMs = 0L;
    private static long lastChatLineMs = 0L;

    private static float tabProgress = 0f;
    private static long lastTabAnimFrameMs = 0L;
    private static boolean tabOpenThisFrame = false;

    // Smooth font state stack for Chat/Tab downscaled text readability
    private static int smoothFontDepth = 0;
    private static boolean smoothFontContextActive = false;
    private static float smoothFontCurrentScale = 1.0f;
    private static boolean smoothFontPrevUnicode = false;
    private static boolean smoothFontUnicodeSwapped = false;

    private boolean bossBarPushed = false;
    private boolean hotbarPushed = false;

    private static final class ToastEntry {
        final String title;
        final String message;
        final long createdMs;
        final long durationMs;
        final Runnable action;

        ToastEntry(String title, String message, long durationMs, Runnable action) {
            this.title = title == null ? "" : title;
            this.message = message == null ? "" : message;
            this.createdMs = System.currentTimeMillis();
            this.durationMs = Math.max(1500L, durationMs <= 0L ? 4000L : durationMs);
            this.action = action;
        }
    }

    public static final class ChatHighlightMeta {
        public final String term;
        public final long createdMs;

        public ChatHighlightMeta(String term, long createdMs) {
            this.term = term;
            this.createdMs = createdMs;
        }
    }

    private static final Map<ChatLine, ChatHighlightMeta> CHAT_HIGHLIGHTS =
            Collections.synchronizedMap(new WeakHashMap<ChatLine, ChatHighlightMeta>());

    private static final Map<ChatLine, String> CHAT_FULL_MESSAGES =
            Collections.synchronizedMap(new WeakHashMap<ChatLine, String>());

    private final CopyOnWriteArrayList<ToastEntry> activeToasts = new CopyOnWriteArrayList<>();

    private RTConfigOverlayRenderer() {
    }

    public static void clearCaches() {
        lastChatLineMs = 0L;
    }

    public static void clearChatLineMetadata() {
        CHAT_HIGHLIGHTS.clear();
        CHAT_FULL_MESSAGES.clear();
    }

    public static void trackFullChatMessage(ChatLine line, String cleanText) {
        if (line != null && cleanText != null) {
            CHAT_FULL_MESSAGES.put(line, cleanText);
        }
    }

    public static String getFullChatMessage(ChatLine line) {
        return line == null ? null : CHAT_FULL_MESSAGES.get(line);
    }

    public static void trackChatHighlight(ChatLine line, String term, long createdMs) {
        if (line != null && term != null) {
            CHAT_HIGHLIGHTS.put(line, new ChatHighlightMeta(term, createdMs));
        }
    }

    public static boolean hasChatHighlights() {
        return !CHAT_HIGHLIGHTS.isEmpty();
    }

    public static ChatHighlightMeta getChatHighlight(ChatLine line) {
        return line == null ? null : CHAT_HIGHLIGHTS.get(line);
    }

    public static void removeChatHighlight(ChatLine line) {
        if (line != null) {
            CHAT_HIGHLIGHTS.remove(line);
        }
    }

    @Override
    public void onToast(String title, String message, float durationMs, Runnable action) {
        long dur = durationMs <= 0f ? 4200L : (long) durationMs;
        while (activeToasts.size() >= 5) {
            activeToasts.remove(0);
        }
        activeToasts.add(new ToastEntry(title, message, dur, action));
    }

    public static void onNewChatLine() {
        lastChatLineMs = System.currentTimeMillis();
    }

    public static boolean isSmoothFontActive() {
        return smoothFontContextActive;
    }

    public static boolean shouldSoftenDownscaledShadow() {
        return smoothFontContextActive
                && RTConfigInterfaceConfig.chatTabFontMode != 2
                && smoothFontCurrentScale < 0.85f;
    }

    public static void beginScaledFontContext(float elementScale) {
        smoothFontDepth++;
        if (smoothFontDepth > 1) {
            smoothFontCurrentScale = Math.min(smoothFontCurrentScale, elementScale);
            return;
        }
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || RTConfigInterfaceConfig.chatTabFontMode == 2) {
            smoothFontContextActive = false;
            smoothFontUnicodeSwapped = false;
            smoothFontCurrentScale = 1.0f;
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        smoothFontCurrentScale = elementScale;
        boolean needLinear = (RTConfigInterfaceConfig.chatTabFontMode == 1) || (elementScale < 0.99f);
        smoothFontContextActive = needLinear;
        smoothFontUnicodeSwapped = false;
        if (RTConfigInterfaceConfig.chatTabFontMode == 1 && mc != null && mc.fontRendererObj != null) {
            smoothFontPrevUnicode = mc.fontRendererObj.getUnicodeFlag();
            if (!smoothFontPrevUnicode) {
                mc.fontRendererObj.setUnicodeFlag(true);
                smoothFontUnicodeSwapped = true;
            }
        }
    }

    public static void endScaledFontContext() {
        if (smoothFontDepth > 0) {
            smoothFontDepth--;
        }
        if (smoothFontDepth > 0) {
            return;
        }
        if (smoothFontUnicodeSwapped) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.fontRendererObj != null) {
                mc.fontRendererObj.setUnicodeFlag(smoothFontPrevUnicode);
            }
            smoothFontUnicodeSwapped = false;
        }
        smoothFontContextActive = false;
        smoothFontCurrentScale = 1.0f;
    }

    public static float getIncomingLineSlideProgress() {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.animatedChat || RTConfigInterfaceConfig.chatLineSlideMs <= 0) {
            return 1f;
        }
        long elapsed = System.currentTimeMillis() - lastChatLineMs;
        if (elapsed <= 0L) return 0f;
        if (elapsed >= RTConfigInterfaceConfig.chatLineSlideMs) return 1f;
        float t = (float) elapsed / (float) RTConfigInterfaceConfig.chatLineSlideMs;
        return applyEasing(t, RTConfigInterfaceConfig.chatEasing);
    }

    public static float updateAndGetChatProgress(boolean chatOpen) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.animatedChat) {
            chatProgress = chatOpen ? 1f : 0f;
            lastChatAnimFrameMs = System.currentTimeMillis();
            return chatProgress;
        }
        long now = System.currentTimeMillis();
        float dt = lastChatAnimFrameMs == 0L ? 16f : Math.min(80f, Math.max(1f, now - lastChatAnimFrameMs));
        lastChatAnimFrameMs = now;
        float dur = Math.max(40f, RTConfigInterfaceConfig.chatOpenDurationMs);
        float step = dt / dur;
        if (chatOpen) {
            chatProgress = Math.min(1f, chatProgress + step);
        } else {
            chatProgress = Math.max(0f, chatProgress - step);
        }
        return applyEasing(chatProgress, RTConfigInterfaceConfig.chatEasing);
    }

    public static void markTabRendered(boolean open) {
        tabOpenThisFrame = open;
    }

    public static boolean wasTabRenderedThisFrame() {
        return tabOpenThisFrame;
    }

    public static float updateAndGetTabProgress(boolean open) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.animatedTab) {
            tabProgress = open ? 1f : 0f;
            lastTabAnimFrameMs = System.currentTimeMillis();
            return tabProgress;
        }
        long now = System.currentTimeMillis();
        float dt = lastTabAnimFrameMs == 0L ? 16f : Math.min(80f, Math.max(1f, now - lastTabAnimFrameMs));
        lastTabAnimFrameMs = now;
        float dur = Math.max(40f, RTConfigInterfaceConfig.tabOpenDurationMs);
        float step = dt / dur;
        if (open) {
            tabProgress = Math.min(1f, tabProgress + step);
        } else {
            tabProgress = Math.max(0f, tabProgress - step);
        }
        return applyEasing(tabProgress, RTConfigInterfaceConfig.tabEasing);
    }

    public static float getRawTabProgress() {
        return tabProgress;
    }

    public static void resetTabProgress() {
        tabProgress = 0f;
        lastTabAnimFrameMs = System.currentTimeMillis();
    }

    public static float applyEasing(float t, int mode) {
        float x = Math.max(0f, Math.min(1f, t));
        switch (mode) {
            case 0:
                return x >= 1f ? 1f : 1f - (float) Math.pow(2.0, -10.0 * x);
            case 1:
                return 1f - (1f - x) * (1f - x);
            case 2:
                return 1f - (float) Math.pow(1f - x, 3);
            case 3:
                float c1 = 1.4f;
                float c3 = c1 + 1f;
                return 1f + c3 * (float) Math.pow(x - 1f, 3) + c1 * (float) Math.pow(x - 1f, 2);
            case 4:
            default:
                return x;
        }
    }

    /**
     * Renders modern backdrop styles (None/Clear, Liquid Glass, Frosted Glass, RTConfig Dark, Neon Accent)
     * in Minecraft GUI coordinates using GlStateManager + Tessellator.
     */
    public static void drawStyledBackdrop(float left, float top, float right, float bottom, int style, int opacityPct, float alphaMult) {
        if (style <= STYLE_NONE || alphaMult <= 0.01f) return;
        float op = Math.max(0.10f, Math.min(1.0f, opacityPct / 100.0f)) * Math.max(0f, Math.min(1f, alphaMult));
        if (right <= left || bottom <= top) return;

        int accent = RTConfigTheme.accent();
        int ar = (accent >> 16) & 0xFF;
        int ag = (accent >> 8) & 0xFF;
        int ab = accent & 0xFF;

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);

        if (style == STYLE_LIQUID_GLASS) {
            // Cool refractive gradient + specular glass top gleam + crisp luminous border
            int topGrad = rgba(28, 42, 64, (int) (135 * op));
            int botGrad = rgba(12, 16, 28, (int) (168 * op));
            drawGradientQuad(left, top, right, bottom, topGrad, botGrad);

            // Diagonal / top specular sheen inside glass
            float sheenH = Math.min(14f, (bottom - top) * 0.42f);
            drawGradientQuad(left + 1f, top + 1f, right - 1f, top + sheenH,
                    rgba(255, 255, 255, (int) (54 * op)),
                    rgba(255, 255, 255, 0));

            // Top specular highlight line + outer crisp border
            drawSolidRect(left, top, right, top + 1f, rgba(220, 240, 255, (int) (130 * op)));
            drawSolidRect(left, bottom - 1f, right, bottom, rgba(ar, ag, ab, (int) (105 * op)));
            drawSolidRect(left, top + 1f, left + 1f, bottom - 1f, rgba(200, 225, 255, (int) (65 * op)));
            drawSolidRect(right - 1f, top + 1f, right, bottom - 1f, rgba(200, 225, 255, (int) (65 * op)));
        } else if (style == STYLE_FROSTED_GLASS) {
            int topGrad = rgba(38, 42, 54, (int) (185 * op));
            int botGrad = rgba(22, 24, 34, (int) (198 * op));
            drawGradientQuad(left, top, right, bottom, topGrad, botGrad);
            drawSolidRect(left + 1f, top + 1f, right - 1f, top + 2f, rgba(255, 255, 255, (int) (34 * op)));
            drawOutlineRect(left, top, right, bottom, 1.0f, rgba(210, 224, 245, (int) (72 * op)));
        } else if (style == STYLE_RT_DARK) {
            int bg = RTConfigTheme.bgMain();
            int br = (bg >> 16) & 0xFF;
            int bgg = (bg >> 8) & 0xFF;
            int bb = bg & 0xFF;
            drawGradientQuad(left, top, right, bottom,
                    rgba(br, bgg, bb, (int) (215 * op)),
                    rgba(Math.max(4, br - 6), Math.max(4, bgg - 6), Math.max(4, bb - 6), (int) (228 * op)));
            drawSolidRect(left, top, left + 2.0f, bottom, rgba(ar, ag, ab, (int) (230 * alphaMult)));
            drawOutlineRect(left, top, right, bottom, 1.0f, rgba(ar, ag, ab, (int) (75 * op)));
        } else if (style == STYLE_NEON_ACCENT) {
            int topGrad = rgba(12, 10, 18, (int) (188 * op));
            int botGrad = rgba(22, 12, 24, (int) (205 * op));
            drawGradientQuad(left, top, right, bottom, topGrad, botGrad);
            drawGradientQuad(left, top, right, top + 2f, rgba(ar, ag, ab, (int) (235 * alphaMult)), rgba(ar, ag, ab, (int) (180 * alphaMult)));
            drawSolidRect(left, bottom - 1.2f, right, bottom, rgba(ar, ag, ab, (int) (185 * alphaMult)));
            drawSolidRect(left, top, left + 1.2f, bottom, rgba(ar, ag, ab, (int) (160 * alphaMult)));
            drawSolidRect(right - 1.2f, top, right, bottom, rgba(ar, ag, ab, (int) (160 * alphaMult)));
        } else if (style == STYLE_FULL_RGB) {
            int c1 = RTConfigTheme.blend(RTConfigTheme.rainbowColor(0f, (int) (210 * op)), rgba(10, 8, 14, (int) (210 * op)), 0.30f);
            int c2 = RTConfigTheme.blend(RTConfigTheme.rainbowColor(140f, (int) (220 * op)), rgba(10, 8, 14, (int) (220 * op)), 0.30f);
            drawGradientQuad(left, top, right, bottom, c1, c2);
            drawOutlineRect(left, top, right, bottom, 1.1f, RTConfigTheme.rainbowColor(70f, (int) (240 * alphaMult)));
        }

        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    public static void applyChatTransform(int scaledWidth, int scaledHeight, float openEased) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled) return;

        float ox = RTConfigInterfaceConfig.chatOffsetX;
        float oy = RTConfigInterfaceConfig.chatOffsetY;
        float scale = RTConfigInterfaceConfig.chatScale;
        boolean anim = RTConfigInterfaceConfig.animatedChat;

        if (!anim && ox == 0f && oy == 0f && Math.abs(scale - 1f) < 0.001f) {
            return;
        }

        float animDx = 0f;
        float animDy = 0f;
        float animScale = 1f;

        if (anim) {
            float inv = 1f - openEased;
            float dist = RTConfigInterfaceConfig.chatSlideOffsetPx;
            switch (RTConfigInterfaceConfig.chatOpenDirection) {
                case 0:
                    animDy = dist * inv;
                    break;
                case 1:
                    animDx = -dist * inv;
                    break;
                case 2:
                    animDy = -dist * inv;
                    break;
                case 3:
                default:
                    break;
            }
            if (RTConfigInterfaceConfig.chatScalePop) {
                animScale = 0.88f + 0.12f * openEased;
            }
            if (RTConfigInterfaceConfig.chatFadeAlpha && Minecraft.getMinecraft().currentScreen instanceof GuiChat) {
                float alpha = Math.max(0.15f, Math.min(1f, openEased));
                GlStateManager.color(1f, 1f, 1f, alpha);
            }
        }

        float totalScale = scale * animScale;
        float anchorX = 2f;
        float anchorY = scaledHeight - 48f;

        GlStateManager.translate(ox + animDx + anchorX, oy + animDy + anchorY, 0f);
        GlStateManager.scale(totalScale, totalScale, 1f);
        GlStateManager.translate(-anchorX, -anchorY, 0f);
    }

    public static void applyTabTransform(int scaledWidth, float eased) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        boolean useLayout = cfg.enabled;
        float ox = useLayout ? RTConfigInterfaceConfig.tabOffsetX : 0f;
        float oy = useLayout ? RTConfigInterfaceConfig.tabOffsetY : 0f;
        float scale = useLayout ? RTConfigInterfaceConfig.tabScale : 1f;

        float animDx = 0f;
        float animDy = 0f;
        float animScale = 1f;

        if (useLayout && RTConfigInterfaceConfig.animatedTab) {
            float inv = 1f - eased;
            float dist = RTConfigInterfaceConfig.tabSlideOffsetPx;
            switch (RTConfigInterfaceConfig.tabOpenDirection) {
                case 0:
                    animDy = -dist * inv;
                    break;
                case 1:
                    animDy = dist * inv;
                    break;
                case 2:
                    animScale = 0.80f + 0.20f * eased;
                    break;
                case 3:
                    animDx = -dist * inv;
                    break;
            }
            if (RTConfigInterfaceConfig.tabScalePop && RTConfigInterfaceConfig.tabOpenDirection != 2) {
                animScale = 0.90f + 0.10f * eased;
            }
            if (RTConfigInterfaceConfig.tabFadeAlpha) {
                float alpha = Math.max(0.05f, Math.min(1f, eased));
                GlStateManager.color(1f, 1f, 1f, alpha);
            }
        }

        float totalScale = scale * animScale;
        float anchorX = scaledWidth / 2f;
        float anchorY = 10f;

        GlStateManager.translate(ox + animDx + anchorX, oy + animDy + anchorY, 0f);
        GlStateManager.scale(totalScale, totalScale, 1f);
        GlStateManager.translate(-anchorX, -anchorY, 0f);
    }

    public static void drawTabSelfPingBadge(int width) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.tabShowSelfPing) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return;
        NetHandlerPlayClient handler = mc.getNetHandler();
        if (handler == null) return;
        NetworkPlayerInfo selfInfo = handler.getPlayerInfo(mc.thePlayer.getUniqueID());
        if (selfInfo == null) return;

        int ping = Math.max(0, selfInfo.getResponseTime());
        String label = (RTConfigI18n.isRussian() ? "Ваш пинг: " : "Your Ping: ") + ping + "ms";
        FontRenderer fr = mc.fontRendererObj;
        int w = fr.getStringWidth(label) + 12;
        int x = width / 2 - w / 2;
        int y = 0;
        if (RTConfigInterfaceConfig.tabBackgroundStyle == STYLE_VANILLA) {
            Gui.drawRect(x, y, x + w, y + 9, 0xA0100D10);
        } else if (RTConfigInterfaceConfig.tabBackgroundStyle != STYLE_NONE) {
            drawStyledBackdrop(x, y, x + w, y + 9, RTConfigInterfaceConfig.tabBackgroundStyle, RTConfigInterfaceConfig.tabBgOpacity, 1.0f);
        }
        int pingColor = getPingColor(ping);
        fr.drawStringWithShadow(label, x + 6, y + 1, pingColor);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    public static int getPingColor(int ping) {
        if (!RTConfigInterfaceConfig.tabColorPing) return 0xFFFFFF;
        if (ping < 80) return 0x55FF55;
        if (ping < 150) return 0xFFFF55;
        if (ping < 250) return 0xFFAA00;
        return 0xFF5555;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onOverlayPre(RenderGameOverlayEvent.Pre event) {
        if (event.type == RenderGameOverlayEvent.ElementType.CROSSHAIRS) {
            RTConfigVisualsConfig vCfg = RTConfigVisualsConfig.getInstance();
            if (vCfg.enabled && RTConfigVisualsConfig.customCrosshairEnabled) {
                event.setCanceled(true);
                renderCustomCrosshair(event.resolution);
            }
            return;
        }

        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled) return;

        if (event.type == RenderGameOverlayEvent.ElementType.BOSSHEALTH) {
            bossBarPushed = false;
            if (RTConfigInterfaceConfig.bossBarOffsetX != 0f
                    || RTConfigInterfaceConfig.bossBarOffsetY != 0f
                    || Math.abs(RTConfigInterfaceConfig.bossBarScale - 1f) > 0.001f) {
                GlStateManager.pushMatrix();
                float anchorX = event.resolution.getScaledWidth() / 2f;
                float anchorY = 12f;
                GlStateManager.translate(RTConfigInterfaceConfig.bossBarOffsetX + anchorX, RTConfigInterfaceConfig.bossBarOffsetY + anchorY, 0f);
                GlStateManager.scale(RTConfigInterfaceConfig.bossBarScale, RTConfigInterfaceConfig.bossBarScale, 1f);
                GlStateManager.translate(-anchorX, -anchorY, 0f);
                bossBarPushed = true;
            }
        } else if (event.type == RenderGameOverlayEvent.ElementType.HOTBAR) {
            hotbarPushed = false;
            if (RTConfigInterfaceConfig.hotbarOffsetX != 0f
                    || RTConfigInterfaceConfig.hotbarOffsetY != 0f
                    || Math.abs(RTConfigInterfaceConfig.hotbarScale - 1f) > 0.001f) {
                GlStateManager.pushMatrix();
                float anchorX = event.resolution.getScaledWidth() / 2f;
                float anchorY = event.resolution.getScaledHeight();
                GlStateManager.translate(RTConfigInterfaceConfig.hotbarOffsetX + anchorX, RTConfigInterfaceConfig.hotbarOffsetY + anchorY, 0f);
                GlStateManager.scale(RTConfigInterfaceConfig.hotbarScale, RTConfigInterfaceConfig.hotbarScale, 1f);
                GlStateManager.translate(-anchorX, -anchorY, 0f);
                hotbarPushed = true;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public void onOverlayPost(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.BOSSHEALTH && bossBarPushed) {
            GlStateManager.popMatrix();
            bossBarPushed = false;
        } else if (event.type == RenderGameOverlayEvent.ElementType.HOTBAR && hotbarPushed) {
            GlStateManager.popMatrix();
            hotbarPushed = false;
        } else if (event.type == RenderGameOverlayEvent.ElementType.ALL) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.currentScreen == null && !activeToasts.isEmpty()) {
                renderToasts(mc, event.resolution);
            }
        }
    }

    @SubscribeEvent
    public void onGuiDrawPost(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (activeToasts.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        renderToasts(mc, new ScaledResolution(mc));
    }

    private void renderToasts(Minecraft mc, ScaledResolution res) {
        if (mc == null || mc.fontRendererObj == null || res == null) return;
        long now = System.currentTimeMillis();
        FontRenderer fr = mc.fontRendererObj;

        int screenW = res.getScaledWidth();
        int screenH = res.getScaledHeight();
        float cardW = 198f;
        float curBottomY = screenH - 10f;

        int accent = RTConfigTheme.accent();
        int bgMain = RTConfigTheme.bgMain();
        int bgCard = RTConfigTheme.bgCard();
        int border = RTConfigTheme.blend(RTConfigTheme.controlBorder(), accent, 0.35f);

        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, 0f, 400f);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

        for (int i = activeToasts.size() - 1; i >= 0; i--) {
            ToastEntry toast = activeToasts.get(i);
            long elapsed = now - toast.createdMs;
            if (elapsed >= toast.durationMs) {
                activeToasts.remove(toast);
                continue;
            }

            float inT = Math.min(1f, elapsed / 240f);
            float outT = elapsed > toast.durationMs - 260L
                    ? Math.max(0f, (toast.durationMs - elapsed) / 260f)
                    : 1f;
            float slide = applyEasing(inT, 0) * applyEasing(outT, 1);

            String titleTr = RTConfigI18n.tr(toast.title);
            String msgTr = RTConfigI18n.tr(toast.message);
            List<String> wrapped = fr.listFormattedStringToWidth(msgTr, (int) (cardW - 28));
            int lineCount = Math.max(1, Math.min(3, wrapped.size()));
            float cardH = 26f + lineCount * 10f;

            float x = screenW - 10f - cardW * slide + (1f - slide) * 20f;
            float top = curBottomY - cardH;

            // Main rounded capsule background + top subtle gradient sheen
            int baseAlpha = (int) (232 * slide);
            int topOverlayAlpha = (int) (125 * slide);
            RTConfigStudioWidgets.drawRoundedRect(x, top, cardW, cardH, 8f, RTConfigTheme.withAlpha(bgMain, baseAlpha));
            RTConfigStudioWidgets.drawRoundedRect(x, top, cardW, cardH * 0.45f, 8f, RTConfigTheme.withAlpha(bgCard, topOverlayAlpha));
            RTConfigStudioWidgets.drawHollowRoundedRect(x, top, cardW, cardH, 8f, 1.0f, RTConfigTheme.withAlpha(border, (int) (205 * slide)));

            // Rounded vertical accent pill on the left
            RTConfigStudioWidgets.drawRoundedRect(x + 5f, top + 6f, 3f, cardH - 14f, 1.5f, RTConfigTheme.withAlpha(accent, (int) (245 * slide)));

            // Rounded progress bar inset cleanly from corners
            float frac = 1f - Math.max(0f, Math.min(1f, (float) elapsed / (float) toast.durationMs));
            float barTotalW = cardW - 16f;
            float barX = x + 8f;
            float barY = top + cardH - 4.5f;
            RTConfigStudioWidgets.drawRoundedRect(barX, barY, barTotalW, 2.2f, 1.1f, rgba(255, 255, 255, (int) (24 * slide)));
            if (barTotalW * frac >= 2.0f) {
                RTConfigStudioWidgets.drawRoundedRect(barX, barY, barTotalW * frac, 2.2f, 1.1f, RTConfigTheme.withAlpha(accent, (int) (240 * slide)));
            }

            int alphaInt = Math.max(20, (int) (255 * slide)) << 24;
            int titleCol = (0xFFFFFF) | alphaInt;
            int bodyCol = (0xC9C2CC) | alphaInt;

            fr.drawStringWithShadow(titleTr, x + 13f, top + 6.5f, titleCol);
            for (int l = 0; l < lineCount; l++) {
                String line = l < wrapped.size() ? wrapped.get(l) : "";
                fr.drawStringWithShadow(line, x + 13f, top + 17.5f + l * 10f, bodyCol);
            }

            curBottomY -= (cardH + 7f);
        }

        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    public static void renderCustomScoreboard(ScoreObjective objective, ScaledResolution scaledRes) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.fontRendererObj == null || objective == null || scaledRes == null) return;
        Scoreboard scoreboard = objective.getScoreboard();
        if (scoreboard == null) return;
        FontRenderer fr = mc.fontRendererObj;

        Collection<Score> rawScores = scoreboard.getSortedScores(objective);
        List<Score> filtered = new ArrayList<>();
        for (Score s : rawScores) {
            if (s == null || s.getPlayerName() == null) continue;
            if (!s.getPlayerName().startsWith("#")) {
                filtered.add(s);
            }
        }
        if (filtered.size() > 15) {
            filtered = new ArrayList<>(filtered.subList(filtered.size() - 15, filtered.size()));
        }

        boolean hideRed = RTConfigInterfaceConfig.scoreboardHideRedNumbers;
        String header = objective.getDisplayName();
        int maxWidth = fr.getStringWidth(header);

        List<String> formattedNames = new ArrayList<>(filtered.size());
        List<String> formattedScores = new ArrayList<>(filtered.size());
        for (int i = 0; i < filtered.size(); i++) {
            Score sc = filtered.get(i);
            ScorePlayerTeam team = scoreboard.getPlayersTeam(sc.getPlayerName());
            String lineName = ScorePlayerTeam.formatPlayerName(team, sc.getPlayerName());
            String scoreStr = hideRed ? "" : ("" + EnumChatFormatting.RED + sc.getScorePoints());
            formattedNames.add(lineName);
            formattedScores.add(scoreStr);
            int rowW = fr.getStringWidth(lineName) + (hideRed ? 0 : fr.getStringWidth(": " + scoreStr));
            if (rowW > maxWidth) {
                maxWidth = rowW;
            }
        }

        int listHeight = filtered.size() * fr.FONT_HEIGHT;
        int bottomY = scaledRes.getScaledHeight() / 2 + listHeight / 3;
        int rightMargin = 3;
        int leftX = scaledRes.getScaledWidth() - maxWidth - rightMargin;
        int rightX = scaledRes.getScaledWidth() - rightMargin + 2;
        int headerY = bottomY - listHeight - fr.FONT_HEIGHT;

        GlStateManager.pushMatrix();
        if (RTConfigInterfaceConfig.scoreboardOffsetX != 0f
                || RTConfigInterfaceConfig.scoreboardOffsetY != 0f
                || Math.abs(RTConfigInterfaceConfig.scoreboardScale - 1f) > 0.001f) {
            float anchorX = scaledRes.getScaledWidth();
            float anchorY = scaledRes.getScaledHeight() / 2f;
            GlStateManager.translate(RTConfigInterfaceConfig.scoreboardOffsetX + anchorX, RTConfigInterfaceConfig.scoreboardOffsetY + anchorY, 0f);
            GlStateManager.scale(RTConfigInterfaceConfig.scoreboardScale, RTConfigInterfaceConfig.scoreboardScale, 1f);
            GlStateManager.translate(-anchorX, -anchorY, 0f);
        }

        int style = RTConfigInterfaceConfig.scoreboardBgStyle;
        if (style == STYLE_VANILLA) {
            Gui.drawRect(leftX - 2, headerY - 1, rightX, headerY + fr.FONT_HEIGHT, 0x60000000);
            Gui.drawRect(leftX - 2, headerY + fr.FONT_HEIGHT, rightX, bottomY, 0x50000000);
        } else if (style != STYLE_NONE) {
            drawStyledBackdrop(leftX - 4f, headerY - 3f, rightX + 2f, bottomY + 3f, style, RTConfigInterfaceConfig.scoreboardBgOpacity, 1.0f);
            if (RTConfigInterfaceConfig.scoreboardAccentHeader) {
                GlStateManager.pushMatrix();
                GlStateManager.enableBlend();
                GlStateManager.disableTexture2D();
                int acc = RTConfigTheme.accent();
                drawSolidRect(leftX - 4f, headerY - 3f, rightX + 2f, headerY - 1.5f, RTConfigTheme.withAlpha(acc, 235));
                GlStateManager.enableTexture2D();
                GlStateManager.popMatrix();
            }
        }

        boolean shadow = RTConfigInterfaceConfig.scoreboardTextShadow;
        int titleW = fr.getStringWidth(header);
        float headerCenterX = (leftX - 2) + ((rightX - (leftX - 2)) - titleW) / 2.0f;
        fr.drawString(header, headerCenterX, (float) headerY, 0xFFFFFF, shadow);

        for (int i = 0; i < filtered.size(); i++) {
            int rowY = bottomY - (i + 1) * fr.FONT_HEIGHT;
            fr.drawString(formattedNames.get(i), (float) leftX, (float) rowY, 0xFFFFFF, shadow);
            if (!hideRed) {
                String scoreStr = formattedScores.get(i);
                fr.drawString(scoreStr, (float) (rightX - fr.getStringWidth(scoreStr)), (float) rowY, 0xFFFFFF, shadow);
            }
        }

        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    private static void renderCustomCrosshair(ScaledResolution res) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.gameSettings.thirdPersonView != 0) return;

        int gridSize = RTConfigVisualsConfig.getActiveCrosshairSize();
        int frameCount = RTConfigVisualsConfig.getActiveCrosshairFrameCount();
        int frameIdx = 0;
        if (frameCount > 1) {
            int fps = Math.max(1, RTConfigVisualsConfig.crosshairAnimFps);
            long stepMs = Math.max(20L, 1000L / fps);
            frameIdx = (int) ((System.currentTimeMillis() / stepMs) % frameCount);
        }
        int[][] pixels = RTConfigVisualsConfig.getCrosshairFramePixels(frameIdx);
        if (pixels == null || pixels.length < gridSize) return;

        float pxSize = Math.max(0.25f, Math.min(2.0f, RTConfigVisualsConfig.crosshairPixelScale));

        float spread = 0f;
        if (RTConfigVisualsConfig.crosshairDynamicSpread && mc.thePlayer != null) {
            if (mc.thePlayer.isSprinting()) spread += 1.0f;
            if (!mc.thePlayer.onGround) spread += 1.5f;
        }

        float centerCoord = (gridSize - 1) / 2.0f;
        float originX = (res.getScaledWidth() / 2.0f) - (gridSize / 2.0f) * pxSize;
        float originY = (res.getScaledHeight() / 2.0f) - (gridSize / 2.0f) * pxSize;

        boolean invert = RTConfigVisualsConfig.crosshairVanillaInvert;
        boolean outline = !invert && RTConfigVisualsConfig.crosshairOutline;

        OneColor oneCol = RTConfigVisualsConfig.crosshairColor;
        int defaultArgb = oneCol != null ? oneCol.getRGB() : 0xFFFFFFFF;
        int outlineArgb = RTConfigTheme.withAlpha(0xFF0A080A, Math.min(230, ((defaultArgb >>> 24) & 0xFF)));
        float pad = Math.max(0.35f, Math.min(0.8f, pxSize * 0.45f));

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer wr = tessellator.getWorldRenderer();

        if (outline) {
            float oa = ((outlineArgb >>> 24) & 0xFF) / 255f;
            float or = ((outlineArgb >>> 16) & 0xFF) / 255f;
            float og = ((outlineArgb >>> 8) & 0xFF) / 255f;
            float ob = (outlineArgb & 0xFF) / 255f;
            boolean anyOutline = false;
            for (int y = 0; y < gridSize; y++) {
                int[] row = pixels[y];
                if (row == null) continue;
                for (int x = 0; x < gridSize; x++) {
                    if (row[x] == 0) continue;
                    if (!anyOutline) {
                        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
                        anyOutline = true;
                    }
                    float sx = originX + x * pxSize + spreadShift(x, centerCoord, spread * pxSize);
                    float sy = originY + y * pxSize + spreadShift(y, centerCoord, spread * pxSize);
                    wr.pos(sx - pad, sy + pxSize + pad, 0.0).color(or, og, ob, oa).endVertex();
                    wr.pos(sx + pxSize + pad, sy + pxSize + pad, 0.0).color(or, og, ob, oa).endVertex();
                    wr.pos(sx + pxSize + pad, sy - pad, 0.0).color(or, og, ob, oa).endVertex();
                    wr.pos(sx - pad, sy - pad, 0.0).color(or, og, ob, oa).endVertex();
                }
            }
            if (anyOutline) {
                tessellator.draw();
            }
        }

        // Pass 1: explicit custom colored pixels (always normal alpha blend)
        boolean anyColored = false;
        for (int y = 0; y < gridSize; y++) {
            int[] row = pixels[y];
            if (row == null) continue;
            for (int x = 0; x < gridSize; x++) {
                int val = row[x];
                if (val == 0 || val == RTConfigVisualsConfig.CROSSHAIR_PIXEL_DEFAULT) continue;
                if (!anyColored) {
                    wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
                    anyColored = true;
                }
                float a = ((val >>> 24) & 0xFF) / 255f;
                if (a <= 0.01f) a = 1f;
                float r = ((val >>> 16) & 0xFF) / 255f;
                float g = ((val >>> 8) & 0xFF) / 255f;
                float b = (val & 0xFF) / 255f;
                float left = originX + x * pxSize + spreadShift(x, centerCoord, spread * pxSize);
                float top = originY + y * pxSize + spreadShift(y, centerCoord, spread * pxSize);
                float right = left + pxSize;
                float bottom = top + pxSize;
                wr.pos(left, bottom, 0.0).color(r, g, b, a).endVertex();
                wr.pos(right, bottom, 0.0).color(r, g, b, a).endVertex();
                wr.pos(right, top, 0.0).color(r, g, b, a).endVertex();
                wr.pos(left, top, 0.0).color(r, g, b, a).endVertex();
            }
        }
        if (anyColored) {
            tessellator.draw();
        }

        // Pass 2: dynamic pixels (vanilla invert or global crosshair color)
        if (invert) {
            GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ONE_MINUS_SRC_COLOR, GL11.GL_ONE, GL11.GL_ZERO);
        }
        int drawArgb = invert ? 0xFFFFFFFF : defaultArgb;
        float da = ((drawArgb >>> 24) & 0xFF) / 255f;
        float dr = ((drawArgb >>> 16) & 0xFF) / 255f;
        float dg = ((drawArgb >>> 8) & 0xFF) / 255f;
        float db = (drawArgb & 0xFF) / 255f;

        boolean anyDyn = false;
        for (int y = 0; y < gridSize; y++) {
            int[] row = pixels[y];
            if (row == null) continue;
            for (int x = 0; x < gridSize; x++) {
                if (row[x] != RTConfigVisualsConfig.CROSSHAIR_PIXEL_DEFAULT) continue;
                if (!anyDyn) {
                    wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
                    anyDyn = true;
                }
                float left = originX + x * pxSize + spreadShift(x, centerCoord, spread * pxSize);
                float top = originY + y * pxSize + spreadShift(y, centerCoord, spread * pxSize);
                float right = left + pxSize;
                float bottom = top + pxSize;
                wr.pos(left, bottom, 0.0).color(dr, dg, db, da).endVertex();
                wr.pos(right, bottom, 0.0).color(dr, dg, db, da).endVertex();
                wr.pos(right, top, 0.0).color(dr, dg, db, da).endVertex();
                wr.pos(left, top, 0.0).color(dr, dg, db, da).endVertex();
            }
        }
        if (anyDyn) {
            tessellator.draw();
        }

        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    private static float spreadShift(int coord, float centerCoord, float spreadPx) {
        if (spreadPx == 0f || Math.abs(coord - centerCoord) < 0.6f) return 0f;
        return coord < centerCoord ? -spreadPx : spreadPx;
    }

    public static int rgba(int r, int g, int b, int a) {
        int cr = Math.max(0, Math.min(255, r));
        int cg = Math.max(0, Math.min(255, g));
        int cb = Math.max(0, Math.min(255, b));
        int ca = Math.max(0, Math.min(255, a));
        return (ca << 24) | (cr << 16) | (cg << 8) | cb;
    }

    public static void drawSolidRect(float left, float top, float right, float bottom, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;

        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer wr = tessellator.getWorldRenderer();
        GlStateManager.color(r, g, b, a);
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        wr.pos(left, bottom, 0.0).endVertex();
        wr.pos(right, bottom, 0.0).endVertex();
        wr.pos(right, top, 0.0).endVertex();
        wr.pos(left, top, 0.0).endVertex();
        tessellator.draw();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    private static void drawGradientQuad(float left, float top, float right, float bottom, int topArgb, int bottomArgb) {
        float a1 = ((topArgb >>> 24) & 0xFF) / 255f;
        float r1 = ((topArgb >>> 16) & 0xFF) / 255f;
        float g1 = ((topArgb >>> 8) & 0xFF) / 255f;
        float b1 = (topArgb & 0xFF) / 255f;

        float a2 = ((bottomArgb >>> 24) & 0xFF) / 255f;
        float r2 = ((bottomArgb >>> 16) & 0xFF) / 255f;
        float g2 = ((bottomArgb >>> 8) & 0xFF) / 255f;
        float b2 = (bottomArgb & 0xFF) / 255f;

        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer wr = tessellator.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(right, top, 0.0).color(r1, g1, b1, a1).endVertex();
        wr.pos(left, top, 0.0).color(r1, g1, b1, a1).endVertex();
        wr.pos(left, bottom, 0.0).color(r2, g2, b2, a2).endVertex();
        wr.pos(right, bottom, 0.0).color(r2, g2, b2, a2).endVertex();
        tessellator.draw();
    }

    private static void drawOutlineRect(float left, float top, float right, float bottom, float thickness, int argb) {
        drawSolidRect(left, top, right, top + thickness, argb);
        drawSolidRect(left, bottom - thickness, right, bottom, argb);
        drawSolidRect(left, top + thickness, left + thickness, bottom - thickness, argb);
        drawSolidRect(right - thickness, top + thickness, right, bottom - thickness, argb);
    }
}
