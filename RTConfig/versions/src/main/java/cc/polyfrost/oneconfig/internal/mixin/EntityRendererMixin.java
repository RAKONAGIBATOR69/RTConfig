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
//#if FORGE==1 && MC<=11202
package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.internal.RTConfigVisualManager;
import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigUpscalerEngine;
import cc.polyfrost.oneconfig.libs.universal.UGraphics;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static cc.polyfrost.oneconfig.internal.hud.HudCore.editing;
import static cc.polyfrost.oneconfig.internal.hud.HudCore.huds;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
    @Shadow
    private Minecraft mc;

    @Unique
    private boolean rtconfig$swappedFreeLook = false;
    @Unique
    private float rtconfig$savedYaw;
    @Unique
    private float rtconfig$savedPrevYaw;
    @Unique
    private float rtconfig$savedPitch;
    @Unique
    private float rtconfig$savedPrevPitch;

    @Inject(method = "renderWorld", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onRenderWorldHead(float partialTicks, long finishTimeNano, CallbackInfo ci) {
        if (RTConfigUpscalerEngine.onRenderWorldHead(this.mc, partialTicks)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderWorld", at = @At("RETURN"))
    private void rtconfig$onRenderWorldReturn(float partialTicks, long finishTimeNano, CallbackInfo ci) {
        RTConfigUpscalerEngine.onRenderWorldReturn(this.mc);
    }

    @Inject(method = "updateCameraAndRender", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiIngame;renderGameOverlay(F)V", shift = At.Shift.BEFORE))
    private void rtconfig$applyMotionBlur(float partialTicks, long nanoTime, CallbackInfo ci) {
        RTConfigUpscalerEngine.onRenderWorldReturn(this.mc);
        RTConfigVisualManager.INSTANCE.renderMotionBlurIfEnabled(this.mc);
        RTConfigUpscalerEngine.onRenderHudHead(this.mc);
    }

    @Inject(method = "updateCameraAndRender", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiIngame;renderGameOverlay(F)V", shift = At.Shift.AFTER))
    private void drawHud(float partialTicks, long nanoTime, CallbackInfo ci) {
        try {
            if (editing) return;
            UMatrixStack matrices = new UMatrixStack();
            for (Hud hud : huds.values()) {
                if (!hud.isEnabled() || !hud.isCachingIgnored()) continue;
                hud.deltaTicks = partialTicks;
                UGraphics.enableAlpha();
                UGraphics.enableBlend();
                hud.drawAll(matrices, false);
            }
        } finally {
            RTConfigUpscalerEngine.onRenderHudTail(this.mc);
        }
    }

    @Inject(method = "orientCamera", at = @At("HEAD"))
    private void rtconfig$onOrientCameraHead(float partialTicks, CallbackInfo ci) {
        rtconfig$swappedFreeLook = false;
        if (this.mc == null || !RTConfigVisualManager.INSTANCE.isFreeLookActive()) return;
        Entity entity = this.mc.getRenderViewEntity();
        if (entity == null || entity != this.mc.thePlayer) return;

        rtconfig$savedYaw = entity.rotationYaw;
        rtconfig$savedPrevYaw = entity.prevRotationYaw;
        rtconfig$savedPitch = entity.rotationPitch;
        rtconfig$savedPrevPitch = entity.prevRotationPitch;

        float flYaw = RTConfigVisualManager.INSTANCE.getFreeLookYaw();
        float flPitch = RTConfigVisualManager.INSTANCE.getFreeLookPitch();
        entity.rotationYaw = flYaw;
        entity.prevRotationYaw = flYaw;
        entity.rotationPitch = flPitch;
        entity.prevRotationPitch = flPitch;
        rtconfig$swappedFreeLook = true;
    }

    @Inject(method = "orientCamera", at = @At("RETURN"))
    private void rtconfig$onOrientCameraReturn(float partialTicks, CallbackInfo ci) {
        if (!rtconfig$swappedFreeLook || this.mc == null) return;
        Entity entity = this.mc.getRenderViewEntity();
        if (entity != null) {
            entity.rotationYaw = rtconfig$savedYaw;
            entity.prevRotationYaw = rtconfig$savedPrevYaw;
            entity.rotationPitch = rtconfig$savedPitch;
            entity.prevRotationPitch = rtconfig$savedPrevPitch;
        }
        rtconfig$swappedFreeLook = false;
    }

    @Inject(method = "getFOVModifier", at = @At("RETURN"), cancellable = true)
    private void rtconfig$onGetFovModifier(float partialTicks, boolean useFOVSetting, CallbackInfoReturnable<Float> cir) {
        if (!useFOVSetting) return;
        cir.setReturnValue(RTConfigVisualManager.INSTANCE.applyZoomFov(cir.getReturnValue()));
    }

    @Inject(method = "hurtCameraEffect", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onHurtCameraEffect(float partialTicks, CallbackInfo ci) {
        if (RTConfigVisualsConfig.getInstance().enabled && RTConfigVisualsConfig.noHurtCamEnabled) {
            ci.cancel();
        }
    }

    @Inject(method = "renderRainSnow", at = @At("HEAD"), cancellable = true)
    private void onRenderRainSnow(float partialTicks, CallbackInfo ci) {
        boolean hideOpt = RTConfigOptimizationConfig.isHideWeather();
        boolean hideClear = RTConfigVisualsConfig.getInstance().enabled
                && RTConfigVisualsConfig.weatherChangerEnabled
                && RTConfigVisualsConfig.customWeather == 0;
        if (hideOpt || hideClear) {
            ci.cancel();
        }
    }
}
//#endif