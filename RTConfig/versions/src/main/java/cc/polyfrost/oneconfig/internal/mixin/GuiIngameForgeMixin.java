/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 *   OneConfig is licensed under the terms of version 3 of the GNU Lesser
 * General Public License as published by the Free Software Foundation, AND
 * under the Additional Terms Applicable to OneConfig, as published by Polyfrost,
 * either version 1.0 of the Additional Terms, or (at your option) any later
 * version.
 *
 *   This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 * License.  If not, see <https://www.gnu.org/licenses/>. You should
 * have also received a copy of the Additional Terms Applicable
 * to OneConfig, as published by Polyfrost. If not, see
 * <https://polyfrost.cc/legal/oneconfig/additional-terms>
 */
package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.HudRenderEvent;
import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigHudThemeRenderer;
import cc.polyfrost.oneconfig.internal.gui.RTConfigOverlayRenderer;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraftforge.client.GuiIngameForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiIngameForge.class, remap = false)
public class GuiIngameForgeMixin {
    @Unique
    private boolean rtconfig$chatPushed = false;
    @Unique
    private boolean rtconfig$tabPushed = false;
    @Unique
    private int rtconfig$savedHealthLeftHeight = 39;
    @Unique
    private int rtconfig$savedFoodRightHeight = 39;

    @Inject(method = "renderGameOverlay", at = @At("HEAD"), remap = true, require = 0)
    private void rtconfig$onRenderOverlayHead(float partialTicks, CallbackInfo ci) {
        RTConfigOverlayRenderer.markTabRendered(false);
    }

    @Inject(method = "renderGameOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/client/GuiIngameForge;post(Lnet/minecraftforge/client/event/RenderGameOverlayEvent$ElementType;)V", shift = At.Shift.AFTER, remap = false), remap = true, require = 0)
    private void onRenderGameOverlay(float partialTicks, CallbackInfo ci) {
        EventManager.INSTANCE.post(new HudRenderEvent(new UMatrixStack(), partialTicks));
    }

    @Inject(method = "renderGameOverlay", at = @At("TAIL"), remap = true, require = 0)
    private void rtconfig$onRenderOverlayTail(float partialTicks, CallbackInfo ci) {
        if (RTConfigOverlayRenderer.wasTabRenderedThisFrame()) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.gameSettings == null || mc.gameSettings.hideGUI || mc.theWorld == null || mc.thePlayer == null) {
            RTConfigOverlayRenderer.resetTabProgress();
            return;
        }

        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (cfg.enabled && RTConfigInterfaceConfig.hideTab) {
            RTConfigOverlayRenderer.resetTabProgress();
            return;
        }
        float eased = RTConfigOverlayRenderer.updateAndGetTabProgress(false);
        if (cfg.enabled && RTConfigInterfaceConfig.animatedTab
                && RTConfigOverlayRenderer.getRawTabProgress() > 0.01f) {
            ScaledResolution res = new ScaledResolution(mc);
            Scoreboard scoreboard = mc.theWorld.getScoreboard();
            ScoreObjective objective = scoreboard != null ? scoreboard.getObjectiveInDisplaySlot(0) : null;

            GlStateManager.pushMatrix();
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            RTConfigOverlayRenderer.applyTabTransform(res.getScaledWidth(), eased);
            try {
                if (mc.ingameGUI instanceof GuiIngameAccessor) {
                    ((GuiIngameAccessor) mc.ingameGUI).getOverlayPlayerList().renderPlayerlist(res.getScaledWidth(), scoreboard, objective);
                }
            } catch (Throwable ignored) {
            }
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
        }
    }

    @Inject(method = "renderChat", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void rtconfig$onRenderChatHead(int width, int height, CallbackInfo ci) {
        rtconfig$chatPushed = false;
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (cfg.enabled && RTConfigInterfaceConfig.hideChat) {
            ci.cancel();
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        boolean chatOpen = mc != null && mc.currentScreen instanceof GuiChat;
        float eased = RTConfigOverlayRenderer.updateAndGetChatProgress(chatOpen);
        boolean shouldTransform = cfg.enabled && (RTConfigInterfaceConfig.animatedChat
                || RTConfigInterfaceConfig.chatOffsetX != 0f
                || RTConfigInterfaceConfig.chatOffsetY != 0f
                || Math.abs(RTConfigInterfaceConfig.chatScale - 1f) > 0.001f);
        if (shouldTransform) {
            GlStateManager.pushMatrix();
            RTConfigOverlayRenderer.applyChatTransform(width, height, eased);
            rtconfig$chatPushed = true;
        }
    }

    @Inject(method = "renderChat", at = @At("RETURN"), remap = false)
    private void rtconfig$onRenderChatReturn(int width, int height, CallbackInfo ci) {
        if (rtconfig$chatPushed) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
            rtconfig$chatPushed = false;
        }
    }

    @Inject(method = "renderPlayerList", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void rtconfig$onRenderPlayerListHead(int width, int height, CallbackInfo ci) {
        rtconfig$tabPushed = false;
        RTConfigInterfaceConfig cfgHide = RTConfigInterfaceConfig.getInstance();
        if (cfgHide.enabled && RTConfigInterfaceConfig.hideTab) {
            RTConfigOverlayRenderer.markTabRendered(true);
            ci.cancel();
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.thePlayer == null) return;
        Scoreboard scoreboard = mc.theWorld.getScoreboard();
        ScoreObjective objective = scoreboard != null ? scoreboard.getObjectiveInDisplaySlot(0) : null;
        NetHandlerPlayClient handler = mc.thePlayer.sendQueue;
        boolean tabVisible = mc.gameSettings.keyBindPlayerList.isKeyDown()
                && (!mc.isIntegratedServerRunning() || (handler != null && handler.getPlayerInfoMap().size() > 1) || objective != null);
        if (!tabVisible) return;

        RTConfigOverlayRenderer.markTabRendered(true);
        float eased = RTConfigOverlayRenderer.updateAndGetTabProgress(true);
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        boolean shouldTransform = cfg.enabled && (RTConfigInterfaceConfig.animatedTab
                || RTConfigInterfaceConfig.tabShowSelfPing
                || RTConfigInterfaceConfig.tabOffsetX != 0f
                || RTConfigInterfaceConfig.tabOffsetY != 0f
                || Math.abs(RTConfigInterfaceConfig.tabScale - 1f) > 0.001f);
        if (shouldTransform) {
            GlStateManager.pushMatrix();
            RTConfigOverlayRenderer.applyTabTransform(width, eased);
            rtconfig$tabPushed = true;
        }
    }

    @Inject(method = "renderPlayerList", at = @At("RETURN"), remap = false, require = 0)
    private void rtconfig$onRenderPlayerListReturn(int width, int height, CallbackInfo ci) {
        if (rtconfig$tabPushed) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
            rtconfig$tabPushed = false;
        }
    }

    @Redirect(
            method = "renderTooltip",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraftforge/client/GuiIngameForge;drawTexturedModalRect(IIIIII)V"
            ),
            remap = true,
            require = 0
    )
    private void rtconfig$replaceHotbarQuads(GuiIngameForge instance, int x, int y, int textureX, int textureY, int width, int height) {
        if (RTConfigHudThemeRenderer.isCustomHotbarActive()) {
            if (textureX == 0 && textureY == 0 && width == 182) {
                RTConfigHudThemeRenderer.renderHotbarBackground(x, y, width, height);
                return;
            }
            if (textureX == 0 && textureY == 22 && width == 24) {
                RTConfigHudThemeRenderer.renderHotbarSelectedSlot(x, y, width, height);
                return;
            }
        }
        instance.drawTexturedModalRect(x, y, textureX, textureY, width, height);
    }

    @Inject(
            method = "renderHealth",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/profiler/Profiler;startSection(Ljava/lang/String;)V",
                    remap = true
            ),
            remap = false,
            require = 0
    )
    private void rtconfig$captureHealthLeftHeight(int width, int height, CallbackInfo ci) {
        this.rtconfig$savedHealthLeftHeight = GuiIngameForge.left_height;
    }

    @Redirect(
            method = "renderHealth",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraftforge/client/GuiIngameForge;drawTexturedModalRect(IIIIII)V",
                    remap = true
            ),
            remap = false,
            require = 0
    )
    private void rtconfig$suppressVanillaHearts(GuiIngameForge instance, int x, int y, int textureX, int textureY, int width, int height) {
        if (!RTConfigHudThemeRenderer.isCustomHeartsActive()) {
            instance.drawTexturedModalRect(x, y, textureX, textureY, width, height);
        }
    }

    @Inject(
            method = "renderHealth",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/profiler/Profiler;endSection()V",
                    remap = true
            ),
            remap = false,
            require = 0
    )
    private void rtconfig$drawCustomHearts(int width, int height, CallbackInfo ci) {
        if (RTConfigHudThemeRenderer.isCustomHeartsActive()) {
            RTConfigHudThemeRenderer.renderCustomHearts(width, height, this.rtconfig$savedHealthLeftHeight);
        }
    }

    @Redirect(
            method = "renderExperience",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraftforge/client/GuiIngameForge;drawTexturedModalRect(IIIIII)V",
                    remap = true
            ),
            remap = false,
            require = 0
    )
    private void rtconfig$suppressVanillaXpBar(GuiIngameForge instance, int x, int y, int textureX, int textureY, int width, int height) {
        if (!RTConfigHudThemeRenderer.isCustomXpBarActive()) {
            instance.drawTexturedModalRect(x, y, textureX, textureY, width, height);
        }
    }

    @Inject(
            method = "renderExperience",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/profiler/Profiler;endSection()V",
                    ordinal = 0,
                    remap = true
            ),
            remap = false,
            require = 0
    )
    private void rtconfig$drawCustomXpBar(int width, int height, CallbackInfo ci) {
        if (RTConfigHudThemeRenderer.isCustomXpBarActive()) {
            RTConfigHudThemeRenderer.renderCustomXpBar(width, height);
        }
    }

    @Inject(
            method = "renderFood",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/profiler/Profiler;startSection(Ljava/lang/String;)V",
                    remap = true
            ),
            remap = false,
            require = 0
    )
    private void rtconfig$captureFoodRightHeight(int width, int height, CallbackInfo ci) {
        this.rtconfig$savedFoodRightHeight = GuiIngameForge.right_height;
    }

    @Redirect(
            method = "renderFood",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraftforge/client/GuiIngameForge;drawTexturedModalRect(IIIIII)V",
                    remap = true
            ),
            remap = false,
            require = 0
    )
    private void rtconfig$suppressVanillaFood(GuiIngameForge instance, int x, int y, int textureX, int textureY, int width, int height) {
        if (!RTConfigHudThemeRenderer.isCustomFoodActive()) {
            instance.drawTexturedModalRect(x, y, textureX, textureY, width, height);
        }
    }

    @Inject(
            method = "renderFood",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/profiler/Profiler;endSection()V",
                    remap = true
            ),
            remap = false,
            require = 0
    )
    private void rtconfig$drawCustomFood(int width, int height, CallbackInfo ci) {
        if (RTConfigHudThemeRenderer.isCustomFoodActive()) {
            RTConfigHudThemeRenderer.renderCustomFood(width, height, this.rtconfig$savedFoodRightHeight);
        }
    }
}