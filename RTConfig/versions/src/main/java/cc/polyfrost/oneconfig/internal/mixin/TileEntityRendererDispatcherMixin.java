package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TileEntityRendererDispatcher.class)
public class TileEntityRendererDispatcherMixin {
    @Shadow
    public static double staticPlayerX;
    @Shadow
    public static double staticPlayerY;
    @Shadow
    public static double staticPlayerZ;

    @Inject(
            method = "renderTileEntity(Lnet/minecraft/tileentity/TileEntity;FI)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void rtconfig$cullDistantTileEntities(TileEntity tileentityIn, float partialTicks, int destroyStage, CallbackInfo ci) {
        if (tileentityIn == null || !RTConfigOptimizationConfig.isTileCulling()) return;

        double maxDist = Math.max(16.0, RTConfigOptimizationConfig.getMaxTileDistance());
        double distSq = tileentityIn.getDistanceSq(staticPlayerX, staticPlayerY, staticPlayerZ);
        if (distSq > (maxDist * maxDist)) {
            ci.cancel();
        }
    }
}
