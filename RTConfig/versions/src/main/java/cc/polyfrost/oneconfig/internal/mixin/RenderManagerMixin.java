package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderManager.class)
public class RenderManagerMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onShouldRender(Entity entityIn, ICamera camera, double camX, double camY, double camZ, CallbackInfoReturnable<Boolean> cir) {
        if (entityIn == null || !RTConfigOptimizationConfig.isActive()) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && (entityIn == mc.thePlayer || entityIn == mc.getRenderViewEntity())) {
            return;
        }

        if (RTConfigOptimizationConfig.hideXpOrbs && entityIn instanceof EntityXPOrb) {
            cir.setReturnValue(false);
            return;
        }

        if (RTConfigOptimizationConfig.hideArmorStands && entityIn instanceof EntityArmorStand) {
            cir.setReturnValue(false);
            return;
        }

        double dx = entityIn.posX - camX;
        double dy = entityIn.posY - camY;
        double dz = entityIn.posZ - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        if (RTConfigOptimizationConfig.itemDistanceCulling && entityIn instanceof EntityItem) {
            double itemDist = RTConfigOptimizationConfig.lowSpecModeEnabled ? 16.0 : 24.0;
            if (RTConfigOptimizationConfig.entityDistanceCulling) {
                itemDist = Math.min(itemDist, Math.max(16.0, RTConfigOptimizationConfig.maxEntityRenderDistance));
            }
            if (distSq > (itemDist * itemDist)) {
                cir.setReturnValue(false);
                return;
            }
        }

        if (RTConfigOptimizationConfig.entityDistanceCulling) {
            if (entityIn instanceof EntityPlayer && !RTConfigOptimizationConfig.cullPlayers) {
                return;
            }
            double maxDist = Math.max(16.0, RTConfigOptimizationConfig.maxEntityRenderDistance);
            if (RTConfigOptimizationConfig.lowSpecModeEnabled) {
                maxDist = Math.min(maxDist, 32.0);
            }
            if (distSq > (maxDist * maxDist)) {
                cir.setReturnValue(false);
                return;
            }
        }

        int frameIndex = cc.polyfrost.oneconfig.internal.gui.RTConfigNetworkOptimizer.nextFrameEntityIndex();
        if ((RTConfigOptimizationConfig.microFreezeOptimizerEnabled || RTConfigOptimizationConfig.smartFpsBoost)
                && RTConfigOptimizationConfig.entitySpikeGuard
                && !(entityIn instanceof EntityPlayer)) {
            boolean stabilizing = cc.polyfrost.oneconfig.internal.gui.RTConfigNetworkOptimizer.isStabilizing()
                    || cc.polyfrost.oneconfig.internal.gui.RTConfigPerformanceEngine.isSmartSpikeGuardActive();
            if ((stabilizing || frameIndex > 24)
                    && (entityIn instanceof EntityArmorStand || entityIn instanceof EntityXPOrb || entityIn instanceof EntityItem)) {
                double clutterSq = stabilizing ? (12.0 * 12.0) : (18.0 * 18.0);
                if (distSq > clutterSq) {
                    cir.setReturnValue(false);
                    return;
                }
            }
            if (frameIndex > 44 && distSq > (20.0 * 20.0)) {
                cir.setReturnValue(false);
            }
        }
    }
}
