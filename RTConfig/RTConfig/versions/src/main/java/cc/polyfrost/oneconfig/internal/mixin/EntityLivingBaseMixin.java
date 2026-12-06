package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityLivingBase.class)
public class EntityLivingBaseMixin {
    @Inject(method = "getArmSwingAnimationEnd", at = @At("RETURN"), cancellable = true, require = 0)
    private void rtconfig$adjustSwingSpeed(CallbackInfoReturnable<Integer> cir) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || (Object) this != mc.thePlayer) return;
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.viewmodelEnabled) return;
        float speed = Math.max(0.3f, Math.min(2.5f, RTConfigVisualsConfig.viewmodelSwingSpeed));
        if (Math.abs(speed - 1.0f) <= 0.01f) return;
        int adjusted = Math.max(2, Math.min(24, Math.round(cir.getReturnValue() / speed)));
        cir.setReturnValue(adjusted);
    }
}
