package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.RTConfigVisualManager;
import net.minecraft.entity.player.InventoryPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts hotbar mouse-wheel scrolling while RTConfig Smooth Zoom is actively held,
 * transferring the wheel delta cleanly to camera magnification without switching held slots.
 */
@Mixin(InventoryPlayer.class)
public class InventoryPlayerMixin {
    @Inject(method = "changeCurrentItem", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onHotbarScroll(int direction, CallbackInfo ci) {
        if (RTConfigVisualManager.INSTANCE.handleZoomScrollWheel(direction)) {
            ci.cancel();
        }
    }
}
