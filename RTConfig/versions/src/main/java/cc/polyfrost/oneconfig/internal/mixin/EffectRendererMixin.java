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

    private long rtconfig$burstWindowStartMs = 0L;
    private int rtconfig$burstCount = 0;
    private int rtconfig$spellThrottleCounter = 0;

    @Inject(method = "clearEffects", at = @At("HEAD"), require = 0)
    private void rtconfig$onClearEffects(net.minecraft.world.World worldIn, CallbackInfo ci) {
        cc.polyfrost.oneconfig.internal.gui.RTConfigNetworkOptimizer.onWorldTransition();
    }

    @Inject(method = "addEffect", at = @At("HEAD"), cancellable = true)
    private void onAddEffect(EntityFX effect, CallbackInfo ci) {
        if (effect == null || !RTConfigOptimizationConfig.isActive()) {
            return;
        }

        boolean microOpt = RTConfigOptimizationConfig.microFreezeOptimizerEnabled || RTConfigOptimizationConfig.smartFpsBoost;
        boolean stabilizing = microOpt && (cc.polyfrost.oneconfig.internal.gui.RTConfigNetworkOptimizer.isStabilizing()
                || cc.polyfrost.oneconfig.internal.gui.RTConfigPerformanceEngine.isSmartSpikeGuardActive());

        if (microOpt) {
            if (RTConfigOptimizationConfig.reduceSpellParticles) {
                String cls = effect.getClass().getSimpleName();
                if (cls.contains("Spell") || cls.contains("Aura") || cls.contains("Portal")
                        || cls.contains("Smoke") || cls.contains("Explode")
                        || cls.contains("Cloud") || cls.contains("Firework")) {
                    if (stabilizing || ((rtconfig$spellThrottleCounter++ & 3) != 0)) {
                        ci.cancel();
                        return;
                    }
                }
            }

            if (RTConfigOptimizationConfig.particleBurstLimiter) {
                net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
                if (mc != null && mc.thePlayer != null) {
                    double dx = effect.posX - mc.thePlayer.posX;
                    double dy = effect.posY - mc.thePlayer.posY;
                    double dz = effect.posZ - mc.thePlayer.posZ;
                    double maxDistSq = stabilizing ? (16.0 * 16.0) : (26.0 * 26.0);
                    if ((dx * dx + dy * dy + dz * dz) > maxDistSq) {
                        ci.cancel();
                        return;
                    }
                }

                long now = System.currentTimeMillis();
                if (now - rtconfig$burstWindowStartMs > 50L) {
                    rtconfig$burstWindowStartMs = now;
                    rtconfig$burstCount = 0;
                }
                int burstCap = (stabilizing || RTConfigOptimizationConfig.lowSpecModeEnabled) ? 12 : 24;
                if (++rtconfig$burstCount > burstCap) {
                    ci.cancel();
                    return;
                }
            }
        }

        if (!RTConfigOptimizationConfig.particleLimitEnabled) {
            return;
        }
        int cap = Math.max(50, RTConfigOptimizationConfig.maxParticles);
        if (RTConfigOptimizationConfig.lowSpecModeEnabled || stabilizing) {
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
