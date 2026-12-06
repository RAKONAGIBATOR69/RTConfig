package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.resources.model.IBakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderItem.class)
public class RenderItemMixin {

    @Inject(method = "renderEffect", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onRenderEnchantGlint(IBakedModel model, CallbackInfo ci) {
        if (RTConfigOptimizationConfig.isActive() && RTConfigOptimizationConfig.disableEnchantGlint) {
            ci.cancel();
        }
    }
}
