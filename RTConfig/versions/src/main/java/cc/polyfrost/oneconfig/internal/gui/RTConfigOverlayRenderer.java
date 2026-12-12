package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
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
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.nio.ByteBuffer;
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
        if (RTConfigInterfaceConfig.chatTabFontMode == 1 && !RTConfigMojanglesFont.isActive() && mc != null && mc.fontRendererObj != null) {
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
            RTConfigPerformanceEngine.renderProfilerOverlay(event.resolution);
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
        if (mc == null || res == null || activeToasts.isEmpty()) return;
        final long now = System.currentTimeMillis();
        final int screenW = Math.max(160, res.getScaledWidth());
        final int screenH = Math.max(120, res.getScaledHeight());
        final List<ToastEntry> visibleToasts = new ArrayList<>();
        for (int i = activeToasts.size() - 1; i >= 0; i--) {
            ToastEntry toast = activeToasts.get(i);
            long elapsed = now - toast.createdMs;
            if (elapsed >= toast.durationMs) {
                activeToasts.remove(toast);
            } else {
                visibleToasts.add(toast);
            }
        }
        if (visibleToasts.isEmpty()) return;

        final int accent = RTConfigTheme.accent();
        final int accentLight = RTConfigTheme.accentLight();
        final int bgMain = RTConfigTheme.bgMain();
        final int bgCard = RTConfigTheme.bgCard();
        final int borderBase = RTConfigTheme.controlBorder();
        final float textScale = Math.max(0.74f, Math.min(0.96f, Math.min(screenW / 640f, screenH / 360f)));
        final float titleSize = 8.4f * textScale;
        final float msgSize = 7.4f * textScale;
        final double timeSec = (now % 60000L) / 1000.0;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            float curBottomY = screenH - Math.max(7f, 10f * textScale);
            float maxCardW = Math.min(182f, Math.max(114f, screenW * 0.23f));
            float minCardW = Math.min(maxCardW, Math.max(96f, screenW * 0.15f));
            float maxBodyW = Math.max(64f, maxCardW - 22f * textScale);

            for (int i = 0; i < visibleToasts.size(); i++) {
                ToastEntry toast = visibleToasts.get(i);
                long elapsed = now - toast.createdMs;
                float inT = Math.min(1f, elapsed / 210f);
                float outT = elapsed > toast.durationMs - 220L
                        ? Math.max(0f, (toast.durationMs - elapsed) / 220f)
                        : 1f;
                float slide = applyEasing(inT, 0) * applyEasing(outT, 1);

                String titleTr = RTConfigI18n.tr(toast.title);
                String msgTr = RTConfigI18n.tr(toast.message);
                String[] lines = wrapToastLines(nvg, vg, msgTr, maxBodyW, msgSize);
                int lineCount = lines.length;

                float longestW = nvg.getTextWidth(vg, titleTr, titleSize, Fonts.SEMIBOLD);
                for (int l = 0; l < lineCount; l++) {
                    longestW = Math.max(longestW, nvg.getTextWidth(vg, lines[l], msgSize, Fonts.REGULAR));
                }
                float cardW = Math.max(minCardW, Math.min(maxCardW, longestW + 22f * textScale));
                float lineStep = msgSize * 1.24f;
                float cardH = Math.max(26f, 17.5f * textScale + lineCount * lineStep + 4.5f * textScale);
                float radius = Math.max(6.0f, 8.0f * textScale);

                float x = screenW - Math.max(7f, 9f * textScale) - cardW * slide + (1f - slide) * (12f * textScale);
                float top = curBottomY - cardH;
                if (top < 8f) break;

                // Soft outer theme glow halo
                nvg.drawRoundedRect(vg, x - 2f, top - 2f, cardW + 4f, cardH + 4f,
                        RTConfigTheme.withAlpha(accent, Math.round(30 * slide)), radius + 2f);

                int topCol = RTConfigTheme.isTransparentTheme()
                        ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(44 * slide))
                        : RTConfigTheme.withAlpha(RTConfigTheme.blend(bgCard, accent, 0.14f), Math.round(218 * slide));
                int botCol = RTConfigTheme.isTransparentTheme()
                        ? RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(24 * slide))
                        : RTConfigTheme.withAlpha(RTConfigTheme.blend(bgMain, accent, 0.05f), Math.round(230 * slide));
                nvg.drawGradientRoundedRect(vg, x, top, cardW, cardH, topCol, botCol, radius, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawLine(vg, x + radius, top + 0.85f, x + cardW - radius, top + 0.85f, 0.8f,
                        RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(48 * slide)));
                nvg.drawHollowRoundRect(vg, x + 0.5f, top + 0.5f, cardW - 1f, cardH - 1f,
                        RTConfigTheme.withAlpha(RTConfigTheme.blend(borderBase, accentLight, 0.52f), Math.round(210 * slide)), radius, 0.95f);

                // Left accent capsule + pulsing glow dot
                nvg.drawRoundedRect(vg, x + 4.5f * textScale, top + 5f * textScale, 2.0f, Math.max(6f, cardH - 11f * textScale),
                        RTConfigTheme.withAlpha(accentLight, Math.round(245 * slide)), 1.0f);
                float pulse = 0.65f + 0.35f * (float) Math.sin(timeSec * 4.5 + i);
                float dotX = x + cardW - 7.5f * textScale;
                float dotY = top + 7.5f * textScale;
                nvg.drawCircle(vg, dotX, dotY, 3.2f, RTConfigTheme.withAlpha(accent, Math.round(75 * pulse * slide)));
                nvg.drawCircle(vg, dotX, dotY, 1.6f, RTConfigTheme.withAlpha(accentLight, Math.round(245 * slide)));

                // Smooth decaying progress bar
                float frac = 1f - Math.max(0f, Math.min(1f, (float) elapsed / (float) toast.durationMs));
                float barX = x + 9f * textScale;
                float barW = Math.max(10f, cardW - 16f * textScale);
                float barY = top + cardH - 3.2f * textScale;
                nvg.drawRoundedRect(vg, barX, barY, barW, 1.4f, RTConfigTheme.withAlpha(borderBase, Math.round(80 * slide)), 0.7f);
                if (barW * frac >= 2f) {
                    nvg.drawGradientRoundedRect(vg, barX, barY, barW * frac, 1.4f,
                            RTConfigTheme.withAlpha(accent, Math.round(225 * slide)),
                            RTConfigTheme.withAlpha(accentLight, Math.round(250 * slide)),
                            0.7f, NanoVGHelper.GradientDirection.RIGHT);
                }

                float textX = x + 10.5f * textScale;
                int titleCol = RTConfigTheme.withAlpha(RTConfigTheme.text100(), Math.round(255 * slide));
                int bodyCol = RTConfigTheme.withAlpha(RTConfigTheme.text75(), Math.round(240 * slide));
                nvg.drawText(vg, titleTr, textX, top + 8.2f * textScale, titleCol, titleSize, Fonts.SEMIBOLD);
                for (int l = 0; l < lineCount; l++) {
                    nvg.drawText(vg, lines[l], textX, top + 16.5f * textScale + l * lineStep, bodyCol, msgSize, Fonts.REGULAR);
                }

                curBottomY -= (cardH + Math.max(4f, 5f * textScale));
            }
        });
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    private static String[] wrapToastLines(NanoVGHelper nvg, long vg, String text, float maxW, float fontSize) {
        if (text == null || text.trim().isEmpty()) return new String[]{""};
        String[] words = text.trim().split("\\s+");
        StringBuilder l1 = new StringBuilder();
        StringBuilder l2 = new StringBuilder();
        boolean onSecond = false;
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (!onSecond) {
                String cand = l1.length() == 0 ? w : (l1 + " " + w);
                if (l1.length() == 0 || nvg.getTextWidth(vg, cand, fontSize, Fonts.REGULAR) <= maxW) {
                    if (l1.length() > 0) l1.append(' ');
                    l1.append(w);
                } else {
                    onSecond = true;
                    l2.append(w);
                }
            } else {
                String cand = l2 + " " + w;
                if (nvg.getTextWidth(vg, cand, fontSize, Fonts.REGULAR) <= maxW) {
                    l2.append(' ').append(w);
                } else {
                    String s = l2.toString();
                    while (s.length() > 3 && nvg.getTextWidth(vg, s + "...", fontSize, Fonts.REGULAR) > maxW) {
                        s = s.substring(0, s.length() - 1);
                    }
                    l2.setLength(0);
                    l2.append(s).append("...");
                    break;
                }
            }
        }
        return l2.length() > 0 ? new String[]{l1.toString(), l2.toString()} : new String[]{l1.toString()};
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

    private static int crosshairColorTexId = 0;
    private static int crosshairInvertTexId = 0;
    private static long crosshairLastKey = Long.MIN_VALUE;
    private static int crosshairCachedPotSize = 64;
    private static int crosshairCachedGridSpanPx = 60;
    private static int crosshairCachedPadPx = 2;
    private static boolean crosshairHasColorLayer = false;
    private static boolean crosshairHasInvertLayer = false;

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

        float userScale = Math.max(0.25f, Math.min(2.0f, RTConfigVisualsConfig.crosshairPixelScale));
        // Physical crosshair size remains invariant regardless of 15x15, 30x30, 60x60, or 120x120 grid density
        float totalSpan = 15.0f * userScale;

        float spreadUnits = 0f;
        if (RTConfigVisualsConfig.crosshairDynamicSpread && mc.thePlayer != null) {
            if (mc.thePlayer.isSprinting()) spreadUnits += 1.0f;
            if (!mc.thePlayer.onGround) spreadUnits += 1.5f;
        }
        float spreadShiftPx = spreadUnits * userScale;

        boolean invert = RTConfigVisualsConfig.crosshairVanillaInvert;
        boolean outline = !invert && RTConfigVisualsConfig.crosshairOutline;

        OneColor oneCol = RTConfigVisualsConfig.crosshairColor;
        int defaultArgb = oneCol != null ? oneCol.getRGB() : 0xFFFFFFFF;

        long cacheKey = computeCrosshairCacheKey(pixels, gridSize, frameIdx, invert, outline, defaultArgb);
        if (cacheKey != crosshairLastKey || (crosshairColorTexId == 0 && crosshairInvertTexId == 0)) {
            rebuildCrosshairTextures(pixels, gridSize, invert, outline, defaultArgb);
            crosshairLastKey = cacheKey;
        }

        if (!crosshairHasColorLayer && !crosshairHasInvertLayer) return;

        float halfSpan = totalSpan * 0.5f;
        float cx = res.getScaledWidth() * 0.5f;
        float cy = res.getScaledHeight() * 0.5f;
        float pot = (float) crosshairCachedPotSize;
        float u0 = crosshairCachedPadPx / pot;
        float u1 = (crosshairCachedPadPx + crosshairCachedGridSpanPx) / pot;
        float uMid = (u0 + u1) * 0.5f;

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.color(1f, 1f, 1f, 1f);
        int prevTexEnv = GL11.glGetTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);

        if (crosshairHasColorLayer && crosshairColorTexId != 0) {
            // Premultiplied alpha avoids dark edge fringes under GL_LINEAR filtering & mipmaps
            GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.bindTexture(crosshairColorTexId);
            drawCrosshairTexturedQuads(cx, cy, halfSpan, spreadShiftPx, u0, uMid, u1);
        }

        if (crosshairHasInvertLayer && crosshairInvertTexId != 0) {
            GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ONE_MINUS_SRC_COLOR, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.bindTexture(crosshairInvertTexId);
            drawCrosshairTexturedQuads(cx, cy, halfSpan, spreadShiftPx, u0, uMid, u1);
        }

        GlStateManager.bindTexture(0);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, prevTexEnv);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.enableAlpha();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    private static void drawCrosshairTexturedQuads(float cx, float cy, float halfSpan, float spreadShiftPx, float u0, float uMid, float u1) {
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        if (spreadShiftPx <= 0.01f) {
            float l = cx - halfSpan;
            float r = cx + halfSpan;
            float t = cy - halfSpan;
            float b = cy + halfSpan;
            wr.pos(l, b, 0.0).tex(u0, u1).endVertex();
            wr.pos(r, b, 0.0).tex(u1, u1).endVertex();
            wr.pos(r, t, 0.0).tex(u1, u0).endVertex();
            wr.pos(l, t, 0.0).tex(u0, u0).endVertex();
        } else {
            // Split symmetrically into 4 quadrants so dynamic spread expands crisply with zero center seam
            drawTexQuad(wr, cx - halfSpan - spreadShiftPx, cy - halfSpan - spreadShiftPx, cx - spreadShiftPx, cy - spreadShiftPx, u0, u0, uMid, uMid);
            drawTexQuad(wr, cx + spreadShiftPx, cy - halfSpan - spreadShiftPx, cx + halfSpan + spreadShiftPx, cy - spreadShiftPx, uMid, u0, u1, uMid);
            drawTexQuad(wr, cx - halfSpan - spreadShiftPx, cy + spreadShiftPx, cx - spreadShiftPx, cy + halfSpan + spreadShiftPx, u0, uMid, uMid, u1);
            drawTexQuad(wr, cx + spreadShiftPx, cy + spreadShiftPx, cx + halfSpan + spreadShiftPx, cy + halfSpan + spreadShiftPx, uMid, uMid, u1, u1);
        }
        tess.draw();
    }

    private static void drawTexQuad(WorldRenderer wr, float l, float t, float r, float b, float u0, float v0, float u1, float v1) {
        wr.pos(l, b, 0.0).tex(u0, v1).endVertex();
        wr.pos(r, b, 0.0).tex(u1, v1).endVertex();
        wr.pos(r, t, 0.0).tex(u1, v0).endVertex();
        wr.pos(l, t, 0.0).tex(u0, v0).endVertex();
    }

    private static long computeCrosshairCacheKey(int[][] pixels, int gridSize, int frameIdx, boolean invert, boolean outline, int defaultArgb) {
        long h = 1469598103934665603L;
        h = (h ^ gridSize) * 1099511628211L;
        h = (h ^ frameIdx) * 1099511628211L;
        h = (h ^ (invert ? 1L : 0L)) * 1099511628211L;
        h = (h ^ (outline ? 1L : 0L)) * 1099511628211L;
        h = (h ^ defaultArgb) * 1099511628211L;
        for (int y = 0; y < gridSize; y++) {
            int[] row = pixels[y];
            if (row == null) continue;
            for (int x = 0; x < gridSize; x++) {
                h = (h ^ row[x]) * 1099511628211L;
            }
        }
        return h;
    }

    private static void rebuildCrosshairTextures(int[][] pixels, int gridSize, boolean invert, boolean outline, int defaultArgb) {
        int supersample = gridSize <= 15 ? 4 : (gridSize <= 60 ? 2 : 1);
        int span = gridSize * supersample;
        int minSize = span + 8;
        int pot = 64;
        while (pot < minSize) pot <<= 1;
        int pad = (pot - span) / 2;

        crosshairCachedPotSize = pot;
        crosshairCachedGridSpanPx = span;
        crosshairCachedPadPx = pad;

        int[] colorBuf = new int[pot * pot];
        int[] invertBuf = new int[pot * pot];
        boolean anyColor = false;
        boolean anyInvert = false;

        int outAlphaByte = Math.min(220, Math.max(96, (defaultArgb >>> 24) & 0xFF));
        int outlinePremul = premulArgb((outAlphaByte << 24) | 0x0A080A);

        if (outline) {
            int haloR = Math.max(1, Math.round(supersample * 0.65f));
            for (int gy = 0; gy < gridSize; gy++) {
                int[] row = pixels[gy];
                if (row == null) continue;
                for (int gx = 0; gx < gridSize; gx++) {
                    int val = row[gx];
                    if (val == 0) continue;
                    int x0 = pad + gx * supersample;
                    int y0 = pad + gy * supersample;
                    for (int dy = -haloR; dy < supersample + haloR; dy++) {
                        int py = y0 + dy;
                        if (py < 0 || py >= pot) continue;
                        for (int dx = -haloR; dx < supersample + haloR; dx++) {
                            int px = x0 + dx;
                            if (px < 0 || px >= pot) continue;
                            colorBuf[py * pot + px] = outlinePremul;
                            anyColor = true;
                        }
                    }
                }
            }
        }

        for (int gy = 0; gy < gridSize; gy++) {
            int[] row = pixels[gy];
            if (row == null) continue;
            for (int gx = 0; gx < gridSize; gx++) {
                int val = row[gx];
                if (val == 0) continue;
                boolean isDyn = (val == RTConfigVisualsConfig.CROSSHAIR_PIXEL_DEFAULT);
                int srcArgb;
                if (isDyn) {
                    if (invert) {
                        int invPremul = 0xFFFFFFFF;
                        fillBlock(invertBuf, pot, pad + gx * supersample, pad + gy * supersample, supersample, invPremul);
                        anyInvert = true;
                        continue;
                    }
                    srcArgb = defaultArgb;
                } else {
                    srcArgb = val;
                }
                int premul = premulArgb(srcArgb);
                if (((premul >>> 24) & 0xFF) == 0) continue;
                fillBlock(colorBuf, pot, pad + gx * supersample, pad + gy * supersample, supersample, premul);
                anyColor = true;
            }
        }

        crosshairHasColorLayer = anyColor;
        crosshairHasInvertLayer = anyInvert;

        if (anyColor) {
            if (crosshairColorTexId == 0) crosshairColorTexId = GL11.glGenTextures();
            uploadPremulMipmappedTexture(crosshairColorTexId, colorBuf, pot);
        }
        if (anyInvert) {
            if (crosshairInvertTexId == 0) crosshairInvertTexId = GL11.glGenTextures();
            uploadPremulMipmappedTexture(crosshairInvertTexId, invertBuf, pot);
        }
    }

    private static void fillBlock(int[] buf, int stride, int x0, int y0, int size, int premul) {
        for (int dy = 0; dy < size; dy++) {
            int rowOff = (y0 + dy) * stride + x0;
            for (int dx = 0; dx < size; dx++) {
                buf[rowOff + dx] = premul;
            }
        }
    }

    private static int premulArgb(int argb) {
        int a = (argb >>> 24) & 0xFF;
        if (a <= 0) return 0;
        if (a >= 255) return argb;
        int r = (((argb >>> 16) & 0xFF) * a + 127) / 255;
        int g = (((argb >>> 8) & 0xFF) * a + 127) / 255;
        int b = ((argb & 0xFF) * a + 127) / 255;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static void uploadPremulMipmappedTexture(int texId, int[] basePremul, int potSize) {
        int prevAlign = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int prevRowLen = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int prevSkipPix = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        int prevSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);

        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);

        GlStateManager.bindTexture(texId);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

        int[] cur = basePremul;
        int size = potSize;
        int level = 0;
        while (true) {
            ByteBuffer bb = BufferUtils.createByteBuffer(size * size * 4);
            for (int i = 0; i < cur.length; i++) {
                int p = cur[i];
                bb.put((byte) ((p >>> 16) & 0xFF));
                bb.put((byte) ((p >>> 8) & 0xFF));
                bb.put((byte) (p & 0xFF));
                bb.put((byte) ((p >>> 24) & 0xFF));
            }
            bb.flip();
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA8, size, size, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, bb);
            if (size <= 1) break;
            int nextSize = size >> 1;
            int[] next = new int[nextSize * nextSize];
            for (int y = 0; y < nextSize; y++) {
                int sy = y << 1;
                for (int x = 0; x < nextSize; x++) {
                    int sx = x << 1;
                    int p00 = cur[sy * size + sx];
                    int p10 = cur[sy * size + sx + 1];
                    int p01 = cur[(sy + 1) * size + sx];
                    int p11 = cur[(sy + 1) * size + sx + 1];
                    int a = (((p00 >>> 24) & 0xFF) + ((p10 >>> 24) & 0xFF) + ((p01 >>> 24) & 0xFF) + ((p11 >>> 24) & 0xFF) + 2) >> 2;
                    int r = (((p00 >>> 16) & 0xFF) + ((p10 >>> 16) & 0xFF) + ((p01 >>> 16) & 0xFF) + ((p11 >>> 16) & 0xFF) + 2) >> 2;
                    int g = (((p00 >>> 8) & 0xFF) + ((p10 >>> 8) & 0xFF) + ((p01 >>> 8) & 0xFF) + ((p11 >>> 8) & 0xFF) + 2) >> 2;
                    int b = ((p00 & 0xFF) + (p10 & 0xFF) + (p01 & 0xFF) + (p11 & 0xFF) + 2) >> 2;
                    next[y * nextSize + x] = (a << 24) | (r << 16) | (g << 8) | b;
                }
            }
            cur = next;
            size = nextSize;
            level++;
        }
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, level);

        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, prevAlign);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, prevRowLen);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, prevSkipPix);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, prevSkipRows);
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
