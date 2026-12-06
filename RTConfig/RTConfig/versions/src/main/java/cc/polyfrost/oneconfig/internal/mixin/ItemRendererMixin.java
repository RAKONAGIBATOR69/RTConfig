package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public class ItemRendererMixin {
    @Unique
    private boolean rtconfig$lowFirePushed = false;

    @Inject(method = "renderFireInFirstPerson", at = @At("HEAD"))
    private void rtconfig$onRenderFireHead(float partialTicks, CallbackInfo ci) {
        rtconfig$lowFirePushed = false;
        if (!RTConfigOptimizationConfig.isActive() || !RTConfigOptimizationConfig.lowFireEnabled) {
            return;
        }
        float offset = Math.max(-0.6f, Math.min(0.2f, RTConfigOptimizationConfig.fireHeightOffset));
        if (Math.abs(offset) <= 0.001f) return;

        GlStateManager.pushMatrix();
        rtconfig$lowFirePushed = true;
        GlStateManager.translate(0.0F, offset, 0.0F);
    }

    @Inject(method = "renderFireInFirstPerson", at = @At("RETURN"))
    private void rtconfig$onRenderFireReturn(float partialTicks, CallbackInfo ci) {
        if (rtconfig$lowFirePushed) {
            rtconfig$lowFirePushed = false;
            GlStateManager.popMatrix();
        }
    }

    @Inject(method = "transformFirstPersonItem", at = @At("HEAD"), require = 0)
    private void rtconfig$viewmodelTranslate(float equipProgress, float swingProgress, CallbackInfo ci) {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.viewmodelEnabled) return;
        float x = RTConfigVisualsConfig.viewmodelHandX;
        float y = RTConfigVisualsConfig.viewmodelHandY;
        float z = RTConfigVisualsConfig.viewmodelHandZ;
        if (Math.abs(x) > 0.001f || Math.abs(y) > 0.001f || Math.abs(z) > 0.001f) {
            GlStateManager.translate(x, y, z);
        }
    }

    @Inject(method = "transformFirstPersonItem", at = @At("RETURN"), require = 0)
    private void rtconfig$viewmodelScaleRotate(float equipProgress, float swingProgress, CallbackInfo ci) {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.viewmodelEnabled) return;
        if (Math.abs(RTConfigVisualsConfig.viewmodelRotY) > 0.05f) {
            GlStateManager.rotate(RTConfigVisualsConfig.viewmodelRotY, 0.0F, 1.0F, 0.0F);
        }
        if (Math.abs(RTConfigVisualsConfig.viewmodelRotX) > 0.05f) {
            GlStateManager.rotate(RTConfigVisualsConfig.viewmodelRotX, 1.0F, 0.0F, 0.0F);
        }
        if (Math.abs(RTConfigVisualsConfig.viewmodelRotZ) > 0.05f) {
            GlStateManager.rotate(RTConfigVisualsConfig.viewmodelRotZ, 0.0F, 0.0F, 1.0F);
        }
        float scale = Math.max(0.25f, Math.min(2.0f, RTConfigVisualsConfig.viewmodelScale));
        if (Math.abs(scale - 1.0f) > 0.005f) {
            GlStateManager.scale(scale, scale, scale);
        }
    }

    @Inject(
            method = "renderPlayerArm",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;scale(FFF)V", shift = At.Shift.AFTER),
            require = 0
    )
    private void rtconfig$viewmodelArm(AbstractClientPlayer clientPlayer, float equipProgress, float swingProgress, CallbackInfo ci) {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.viewmodelEnabled) return;
        float x = RTConfigVisualsConfig.viewmodelHandX;
        float y = RTConfigVisualsConfig.viewmodelHandY;
        float z = RTConfigVisualsConfig.viewmodelHandZ;
        if (Math.abs(x) > 0.001f || Math.abs(y) > 0.001f || Math.abs(z) > 0.001f) {
            GlStateManager.translate(x, y, z);
        }
        float scale = Math.max(0.25f, Math.min(2.0f, RTConfigVisualsConfig.viewmodelScale));
        if (Math.abs(scale - 1.0f) > 0.005f) {
            GlStateManager.scale(scale, scale, scale);
        }
    }
}
