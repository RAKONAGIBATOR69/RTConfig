package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.ReceivePacketEvent;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigNetworkOptimizer;
import cc.polyfrost.oneconfig.internal.gui.RTConfigOverlayRenderer;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.libs.eventbus.Subscribe;
import cc.polyfrost.oneconfig.renderer.asset.Icon;
import cc.polyfrost.oneconfig.utils.Notifications;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.network.play.server.S03PacketTimeUpdate;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GLContext;

/**
 * Runtime controller for:
 * - Pure Smooth FOV Zoom (never alters smoothCamera) with smooth mouse-wheel magnification + hotbar lock
 * - World-only FBO accumulation Motion Blur
 * - 360-degree FreeLook camera (F7 default, Hold or Toggle)
 * - Fullbright gamma boost
 * - Auto Memory Trim
 */
public class RTConfigVisualManager {
    public static final RTConfigVisualManager INSTANCE = new RTConfigVisualManager();
    private static final Icon TOAST_ICON = new Icon(SVGs.ONECONFIG_HEAD_DARK);

    private boolean initialized = false;

    // Pure smooth FOV zoom state
    private float linearZoomProgress = 0.0f;
    private float currentZoomProgress = 0.0f;
    private float dynamicTargetFov = 22.0f;
    private float smoothedTargetFov = 22.0f;
    private boolean zoomActivelyHeld = false;
    private long lastZoomFrameNs = 0L;

    // World-only accumulation FBO motion blur
    private Framebuffer motionAccumFbo = null;
    private int motionFboWidth = -1;
    private int motionFboHeight = -1;
    private boolean motionHasPrev = false;
    private long lastMotionBlurNs = 0L;

    // FreeLook 360 camera state
    private boolean freeLookActive = false;
    private boolean freeLookToggleState = false;
    private boolean freeLookKeyWasDown = false;
    private int savedThirdPersonView = 0;
    private float freeLookYaw = 0.0f;
    private float freeLookPitch = 0.0f;

    // Fullbright & entity shadows restore tracking
    private boolean fullbrightApplied = false;
    private float savedGamma = 1.0f;
    private boolean shadowsDisabledApplied = false;
    private boolean savedEntityShadows = true;

    // Auto memory trim timer
    private long lastMemoryTrimMs = 0L;

    private RTConfigVisualManager() {
    }

    public void init() {
        if (initialized) return;
        initialized = true;
        MinecraftForge.EVENT_BUS.register(this);
        EventManager.INSTANCE.register(this);
    }

    public void onDisplayResized() {
        motionHasPrev = false;
        motionFboWidth = -1;
        motionFboHeight = -1;
        lastMotionBlurNs = 0L;
        cc.polyfrost.oneconfig.internal.gui.RTConfigShaderPipeline.onDisplayResized();
    }

    /**
     * Intercepts server S03PacketTimeUpdate so Time Changer never flickers between server ticks
     * while still keeping totalWorldTime advancing normally for shaders/animations.
     */
    @Subscribe
    public void onReceivePacket(ReceivePacketEvent event) {
        if (event == null || !(event.packet instanceof S03PacketTimeUpdate)) return;
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.timeChangerEnabled) return;

        S03PacketTimeUpdate pkt = (S03PacketTimeUpdate) event.packet;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.theWorld != null) {
            mc.theWorld.setTotalWorldTime(pkt.getTotalWorldTime());
            mc.theWorld.setWorldTime(RTConfigVisualsConfig.getEffectiveWorldTime());
        }
        event.isCancelled = true;
    }

    /**
     * Called from InventoryPlayerMixin.changeCurrentItem(int) before hotbar switching.
     * Returns true whenever zoom is actively held to lock the hotbar slot and smoothly adjust zoom FOV.
     */
    public boolean handleZoomScrollWheel(int direction) {
        if (!zoomActivelyHeld) {
            return false;
        }
        RTConfigVisualsConfig vCfg = RTConfigVisualsConfig.getInstance();
        if (!vCfg.enabled || !RTConfigVisualsConfig.zoomEnabled) {
            return false;
        }
        if (RTConfigVisualsConfig.zoomScrollEnabled && direction != 0) {
            Minecraft mc = Minecraft.getMinecraft();
            float baseFov = (mc != null && mc.gameSettings != null) ? mc.gameSettings.fovSetting : 70.0f;
            float minFov = Math.max(4.0f, Math.min(35.0f, RTConfigVisualsConfig.zoomMinFov));
            float maxFov = Math.max(minFov + 2.0f, Math.min(baseFov - 2.0f, RTConfigVisualsConfig.zoomMaxFov));
            float factor = direction > 0 ? 0.85f : 1.1765f;
            dynamicTargetFov = Math.max(minFov, Math.min(maxFov, dynamicTargetFov * factor));
        }
        return true;
    }

    /**
     * Stateless per-frame read using optical log-space interpolation so zooming IN, OUT, and scrolling feel silky smooth.
     */
    public float applyZoomFov(float vanillaFov) {
        if (currentZoomProgress <= 0.0001f || vanillaFov <= 1.0f) {
            return vanillaFov;
        }
        float minFov = Math.max(4.0f, RTConfigVisualsConfig.zoomMinFov);
        float targetFov = Math.min(vanillaFov, Math.max(minFov, smoothedTargetFov));
        if (Math.abs(targetFov - vanillaFov) < 0.05f) {
            return vanillaFov;
        }
        double logStart = Math.log(vanillaFov);
        double logTarget = Math.log(targetFov);
        return (float) Math.exp(logStart + (logTarget - logStart) * currentZoomProgress);
    }

    /**
     * Called right before GuiIngame.renderGameOverlay so only the 3D world receives smooth accumulation motion blur,
     * leaving HUD widgets, text, crosshair, and GUIs completely crisp.
     */
    public void renderMotionBlurIfEnabled(Minecraft mc) {
        RTConfigVisualsConfig vCfg = RTConfigVisualsConfig.getInstance();
        boolean active = vCfg.enabled
                && RTConfigVisualsConfig.motionBlurEnabled
                && mc != null
                && mc.theWorld != null
                && mc.currentScreen == null
                && OpenGlHelper.isFramebufferEnabled()
                && !cc.polyfrost.oneconfig.internal.gui.RTConfigUpscalerEngine.wasLastFrameSynthesized()
                && !cc.polyfrost.oneconfig.internal.gui.RTConfigShaderCompat.isShaderActive();

        if (!active) {
            motionHasPrev = false;
            lastMotionBlurNs = 0L;
            return;
        }

        Framebuffer mainFbo = mc.getFramebuffer();
        if (mainFbo == null || mc.displayWidth <= 0 || mc.displayHeight <= 0) {
            motionHasPrev = false;
            lastMotionBlurNs = 0L;
            return;
        }

        int w = mc.displayWidth;
        int h = mc.displayHeight;
        if (motionAccumFbo == null || motionFboWidth != w || motionFboHeight != h) {
            if (motionAccumFbo != null) {
                motionAccumFbo.deleteFramebuffer();
            }
            motionAccumFbo = new Framebuffer(w, h, false);
            motionAccumFbo.setFramebufferFilter(GL11.GL_LINEAR);
            motionFboWidth = w;
            motionFboHeight = h;
            motionHasPrev = false;
        }

        long nowNs = System.nanoTime();
        float dt = lastMotionBlurNs == 0L ? (1.0f / 60.0f) : Math.max(0.0005f, Math.min(0.06f, (nowNs - lastMotionBlurNs) / 1_000_000_000.0f));
        lastMotionBlurNs = nowNs;

        if (!motionHasPrev) {
            copyFramebufferFull(mainFbo, motionAccumFbo, w, h, 1.0f, false);
            mainFbo.bindFramebuffer(true);
            motionHasPrev = true;
            return;
        }

        float strengthRatio = Math.max(0.05f, Math.min(0.85f, RTConfigVisualsConfig.motionBlurStrength / 100.0f));
        float baseKeep = Math.min(0.89f, 0.14f + strengthRatio * 0.88f);
        float blendAlpha = (float) Math.pow(baseKeep, Math.max(0.20f, Math.min(2.0f, dt * 60.0f)));

        // 1. Blend accumulated previous frame onto current world framebuffer (constant alpha ignores destination sky alpha=0)
        copyFramebufferFull(motionAccumFbo, mainFbo, w, h, blendAlpha, true);
        // 2. Store blended frame into accumulation buffer for next frame
        copyFramebufferFull(mainFbo, motionAccumFbo, w, h, 1.0f, false);
        // 3. Rebind main framebuffer for HUD & GUI pass
        mainFbo.bindFramebuffer(true);
    }

    private static void copyFramebufferFull(Framebuffer src, Framebuffer dst, int width, int height, float alpha, boolean blend) {
        dst.bindFramebuffer(false);
        GlStateManager.viewport(0, 0, width, height);

        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0.0D, width, height, 0.0D, 1000.0D, 3000.0D);

        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.translate(0.0F, 0.0F, -2000.0F);

        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableLighting();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.colorMask(true, true, true, true);

        boolean usedTexEnvOverride = false;
        int prevTexEnvMode = GL11.GL_MODULATE;
        if (blend) {
            GlStateManager.enableBlend();
            if (GLContext.getCapabilities().OpenGL14) {
                GL14.glBlendColor(0.0F, 0.0F, 0.0F, alpha);
                GlStateManager.tryBlendFuncSeparate(0x8003, 0x8004, GL11.GL_ONE, GL11.GL_ZERO);
            } else {
                prevTexEnvMode = GL11.glGetTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE);
                GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL13.GL_COMBINE);
                GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB, GL11.GL_REPLACE);
                GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB, GL11.GL_TEXTURE);
                GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_ALPHA, GL11.GL_REPLACE);
                GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_ALPHA, GL13.GL_PRIMARY_COLOR);
                usedTexEnvOverride = true;
                GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            }
        } else {
            GlStateManager.disableBlend();
        }

        GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);
        src.bindFramebufferTexture();

        float uMax = src.framebufferTextureWidth > 0 ? (float) src.framebufferWidth / (float) src.framebufferTextureWidth : 1.0F;
        float vMax = src.framebufferTextureHeight > 0 ? (float) src.framebufferHeight / (float) src.framebufferTextureHeight : 1.0F;

        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        wr.pos(0.0D, height, 0.0D).tex(0.0D, 0.0D).endVertex();
        wr.pos(width, height, 0.0D).tex(uMax, 0.0D).endVertex();
        wr.pos(width, 0.0D, 0.0D).tex(uMax, vMax).endVertex();
        wr.pos(0.0D, 0.0D, 0.0D).tex(0.0D, vMax).endVertex();
        tess.draw();

        src.unbindFramebufferTexture();

        if (usedTexEnvOverride) {
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, prevTexEnvMode);
        }
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();

        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
    }

    public boolean isFreeLookActive() {
        return freeLookActive;
    }

    public float getFreeLookYaw() {
        return freeLookYaw;
    }

    public float getFreeLookPitch() {
        return freeLookPitch;
    }

    /**
     * Called from EntityMixin.setAngles while the local player moves the mouse.
     * Returns true when FreeLook consumes the mouse rotation instead of turning the player.
     */
    public boolean handleFreeLookAngles(float yawDelta, float pitchDelta) {
        if (!freeLookActive) return false;
        freeLookYaw += yawDelta * 0.15F;
        float pitchSign = RTConfigVisualsConfig.freeLookInvertPitch ? 1.0F : -1.0F;
        freeLookPitch += pitchDelta * 0.15F * pitchSign;
        if (freeLookPitch > 90.0F) freeLookPitch = 90.0F;
        if (freeLookPitch < -90.0F) freeLookPitch = -90.0F;
        return true;
    }

    private void updateFreeLookState(Minecraft mc, RTConfigVisualsConfig vCfg) {
        if (mc == null || mc.thePlayer == null || mc.theWorld == null || !vCfg.enabled || !RTConfigVisualsConfig.freeLookEnabled) {
            freeLookToggleState = false;
            freeLookKeyWasDown = false;
            if (freeLookActive) {
                deactivateFreeLook(mc);
            }
            return;
        }

        if (mc.currentScreen != null) {
            freeLookKeyWasDown = false;
            if (RTConfigVisualsConfig.freeLookMode == 0 && freeLookActive) {
                deactivateFreeLook(mc);
            }
            return;
        }

        boolean keyDown = RTConfigTweaks.isBindPressed(RTConfigVisualsConfig.freeLookKeyBind);
        boolean wantActive;
        if (RTConfigVisualsConfig.freeLookMode == 1) { // Toggle
            if (keyDown && !freeLookKeyWasDown) {
                freeLookToggleState = !freeLookToggleState;
            }
            freeLookKeyWasDown = keyDown;
            wantActive = freeLookToggleState;
        } else { // Hold
            freeLookToggleState = false;
            freeLookKeyWasDown = keyDown;
            wantActive = keyDown;
        }

        if (wantActive && !freeLookActive) {
            savedThirdPersonView = mc.gameSettings != null ? mc.gameSettings.thirdPersonView : 0;
            freeLookYaw = mc.thePlayer.rotationYaw;
            freeLookPitch = mc.thePlayer.rotationPitch;
            if (mc.gameSettings != null && mc.gameSettings.thirdPersonView == 0) {
                mc.gameSettings.thirdPersonView = 1;
            }
            freeLookActive = true;
        } else if (!wantActive && freeLookActive) {
            deactivateFreeLook(mc);
        }
    }

    private void deactivateFreeLook(Minecraft mc) {
        if (mc != null && mc.gameSettings != null) {
            mc.gameSettings.thirdPersonView = savedThirdPersonView;
        }
        freeLookActive = false;
    }

    private void updateZoomPerFrame(Minecraft mc, RTConfigVisualsConfig vCfg) {
        boolean zooming = vCfg.enabled
                && RTConfigVisualsConfig.zoomEnabled
                && mc.currentScreen == null
                && mc.thePlayer != null
                && RTConfigTweaks.isBindPressed(RTConfigVisualsConfig.zoomKeyBind);

        if (zooming && !zoomActivelyHeld) {
            dynamicTargetFov = RTConfigVisualsConfig.zoomTargetFov;
            if (currentZoomProgress <= 0.01f) {
                smoothedTargetFov = dynamicTargetFov;
            }
        }
        zoomActivelyHeld = zooming;

        long nowNs = System.nanoTime();
        float dt = lastZoomFrameNs == 0L
                ? 0.016f
                : Math.min(0.08f, Math.max(0.0001f, (nowNs - lastZoomFrameNs) / 1_000_000_000.0f));
        lastZoomFrameNs = nowNs;

        float speed = Math.max(1.0f, RTConfigVisualsConfig.zoomSmoothSpeed);
        float fovAlpha = 1.0f - (float) Math.exp(-(6.0f + speed * 1.15f) * dt);
        smoothedTargetFov += (dynamicTargetFov - smoothedTargetFov) * fovAlpha;
        if (Math.abs(dynamicTargetFov - smoothedTargetFov) < 0.02f) {
            smoothedTargetFov = dynamicTargetFov;
        }

        float target = zooming ? 1.0f : 0.0f;
        int curve = RTConfigVisualsConfig.zoomEasingMode;

        if (curve == 0) { // Smooth Expo (frame-rate independent exponential damping)
            float rate = 2.0f + speed * 1.15f;
            float alpha = 1.0f - (float) Math.exp(-rate * dt);
            currentZoomProgress += (target - currentZoomProgress) * alpha;
            if (Math.abs(target - currentZoomProgress) < 0.0008f) {
                currentZoomProgress = target;
            }
            linearZoomProgress = currentZoomProgress;
        } else {
            float durationSec = Math.max(0.05f, 0.72f - speed * 0.025f);
            float step = dt / durationSec;
            if (zooming) {
                linearZoomProgress = Math.min(1.0f, linearZoomProgress + step);
            } else {
                linearZoomProgress = Math.max(0.0f, linearZoomProgress - step);
            }
            if (curve == 1) { // Cubic Ease In-Out
                float t = linearZoomProgress;
                currentZoomProgress = t < 0.5f
                        ? 4.0f * t * t * t
                        : 1.0f - (float) Math.pow(-2.0f * t + 2.0f, 3) / 2.0f;
            } else { // Linear
                currentZoomProgress = linearZoomProgress;
            }
        }
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        updateFreeLookState(Minecraft.getMinecraft(), RTConfigVisualsConfig.getInstance());
        cc.polyfrost.oneconfig.internal.gui.RTConfigUpscalerEngine.onKeyInput();
    }

    @SubscribeEvent
    public void onMouseInput(InputEvent.MouseInputEvent event) {
        updateFreeLookState(Minecraft.getMinecraft(), RTConfigVisualsConfig.getInstance());
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.gameSettings == null) return;

        RTConfigVisualsConfig vCfg = RTConfigVisualsConfig.getInstance();
        cc.polyfrost.oneconfig.internal.gui.RTConfigNetworkOptimizer.onRenderFrameStart(mc);
        updateZoomPerFrame(mc, vCfg);
        updateFreeLookState(mc, vCfg);

        boolean wantFullbright = vCfg.enabled && RTConfigVisualsConfig.fullbrightEnabled;
        if (wantFullbright) {
            if (!fullbrightApplied) {
                savedGamma = mc.gameSettings.gammaSetting;
                fullbrightApplied = true;
            }
            mc.gameSettings.gammaSetting = 10.0f;
        } else if (fullbrightApplied) {
            mc.gameSettings.gammaSetting = savedGamma;
            fullbrightApplied = false;
        }

        boolean optActive = RTConfigOptimizationConfig.isActive();
        boolean spikeShadowsOff = optActive
                && RTConfigOptimizationConfig.isMicroFreezeOpt()
                && RTConfigOptimizationConfig.isEntitySpikeGuard()
                && (cc.polyfrost.oneconfig.internal.gui.RTConfigNetworkOptimizer.isStabilizing()
                || cc.polyfrost.oneconfig.internal.gui.RTConfigNetworkOptimizer.wasLastFrameEntityHeavy());
        boolean wantNoShadows = optActive
                && (RTConfigOptimizationConfig.isDisableEntityShadows()
                || RTConfigOptimizationConfig.isLowSpecMode()
                || spikeShadowsOff);
        if (wantNoShadows) {
            if (!shadowsDisabledApplied) {
                savedEntityShadows = mc.gameSettings.entityShadows;
                shadowsDisabledApplied = true;
            }
            mc.gameSettings.entityShadows = false;
        } else if (shadowsDisabledApplied) {
            mc.gameSettings.entityShadows = savedEntityShadows;
            shadowsDisabledApplied = false;
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        RTConfigNetworkOptimizer.tickClient();
        if (!RTConfigOptimizationConfig.isAutoMemoryTrim()) return;

        long now = System.currentTimeMillis();
        if (now - lastMemoryTrimMs < 45000L) return;

        Runtime rt = Runtime.getRuntime();
        long maxMem = rt.maxMemory();
        long usedMem = rt.totalMemory() - rt.freeMemory();
        if (maxMem > 0L && (double) usedMem / (double) maxMem > 0.80) {
            lastMemoryTrimMs = now;
            trimMemoryNow(false);
        }
    }

    public void trimMemoryNow(boolean notify) {
        Runtime rt = Runtime.getRuntime();
        long beforeMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        RTConfigOverlayRenderer.clearCaches();
        System.gc();
        long afterMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        if (notify) {
            Notifications.INSTANCE.send(
                    RTConfigI18n.isRussian() ? "Память очищена" : "Memory Trimmed",
                    (RTConfigI18n.isRussian() ? "Куча: " : "Heap: ") + beforeMb + " MB -> " + afterMb + " MB",
                    TOAST_ICON
            );
        }
    }
}
