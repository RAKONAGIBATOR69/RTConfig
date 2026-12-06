package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.RTConfigVisualManager;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts mouse yaw/pitch input on the local player when 360-degree FreeLook is active.
 */
@Mixin(Entity.class)
public class EntityMixin {

    @Inject(method = "setAngles", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onSetAngles(float yaw, float pitch, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && (Object) this == mc.thePlayer) {
            if (RTConfigVisualManager.INSTANCE.handleFreeLookAngles(yaw, pitch)) {
                ci.cancel();
            }
        }
    }
}
