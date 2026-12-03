package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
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
}
