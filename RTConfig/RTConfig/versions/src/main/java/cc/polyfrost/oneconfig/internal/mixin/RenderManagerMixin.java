package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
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

        if (RTConfigOptimizationConfig.entityDistanceCulling) {
            if (entityIn instanceof EntityPlayer && !RTConfigOptimizationConfig.cullPlayers) {
                return;
            }
            double maxDist = Math.max(16.0, RTConfigOptimizationConfig.maxEntityRenderDistance);
            double dx = entityIn.posX - camX;
            double dy = entityIn.posY - camY;
            double dz = entityIn.posZ - camZ;
            if ((dx * dx + dy * dy + dz * dz) > (maxDist * maxDist)) {
                cir.setReturnValue(false);
            }
        }
    }
}
