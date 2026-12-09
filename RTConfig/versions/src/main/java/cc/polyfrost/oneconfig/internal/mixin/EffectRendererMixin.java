package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(EffectRenderer.class)
public class EffectRendererMixin {
    @Shadow
    private List<EntityFX>[][] fxLayers;

    @Inject(method = "addEffect", at = @At("HEAD"), cancellable = true)
    private void onAddEffect(EntityFX effect, CallbackInfo ci) {
        if (!RTConfigOptimizationConfig.isActive() || !RTConfigOptimizationConfig.particleLimitEnabled) {
            return;
        }
        int cap = Math.max(50, RTConfigOptimizationConfig.maxParticles);
        if (RTConfigOptimizationConfig.lowSpecModeEnabled) {
            cap = Math.max(50, Math.min(cap, cap / 2));
        }
        if (this.fxLayers == null) return;
        int total = 0;
        for (int i = 0; i < this.fxLayers.length; i++) {
            if (this.fxLayers[i] == null) continue;
            for (int j = 0; j < this.fxLayers[i].length; j++) {
                if (this.fxLayers[i][j] != null) {
                    total += this.fxLayers[i][j].size();
                    if (total >= cap) {
                        ci.cancel();
                        return;
                    }
                }
            }
        }
    }

    @Inject(method = "addBlockDestroyEffects", at = @At("HEAD"), cancellable = true)
    private void onAddBlockDestroyEffects(BlockPos pos, IBlockState state, CallbackInfo ci) {
        if (RTConfigOptimizationConfig.isActive() && RTConfigOptimizationConfig.disableBlockBreakParticles) {
            ci.cancel();
        }
    }

    @Inject(method = "addBlockHitEffects(Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void onAddBlockHitEffects(BlockPos pos, EnumFacing side, CallbackInfo ci) {
        if (RTConfigOptimizationConfig.isActive() && RTConfigOptimizationConfig.disableBlockBreakParticles) {
            ci.cancel();
        }
    }
}
