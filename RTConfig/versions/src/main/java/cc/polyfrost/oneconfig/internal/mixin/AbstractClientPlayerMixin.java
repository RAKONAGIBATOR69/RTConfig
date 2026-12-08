package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.RTConfigSkinManager;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {

    //#if MC<=10809
    @Inject(method = "getLocationSkin", at = @At("RETURN"), cancellable = true, require = 0)
    private void rtconfig$overrideLocationSkin(CallbackInfoReturnable<ResourceLocation> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        if (RTConfigSkinManager.INSTANCE.shouldOverride(null, self)) {
            ResourceLocation resolved = RTConfigSkinManager.INSTANCE.resolvePlayerSkinLocation(self, cir.getReturnValue());
            if (resolved != null) {
                cir.setReturnValue(resolved);
            }
        }
    }

    @Inject(method = "getSkinType", at = @At("RETURN"), cancellable = true, require = 0)
    private void rtconfig$overrideSkinType(CallbackInfoReturnable<String> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        if (RTConfigSkinManager.INSTANCE.shouldOverride(null, self)) {
            cir.setReturnValue(RTConfigSkinManager.INSTANCE.resolvePlayerSkinType(self, cir.getReturnValue()));
        }
    }

    @Inject(method = "getLocationCape", at = @At("RETURN"), cancellable = true, require = 0)
    private void rtconfig$overrideLocationCape(CallbackInfoReturnable<ResourceLocation> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        if (RTConfigSkinManager.INSTANCE.shouldOverrideCape(null, self)) {
            ResourceLocation resolved = RTConfigSkinManager.INSTANCE.resolvePlayerCapeLocation(self, cir.getReturnValue());
            if (resolved != null) {
                cir.setReturnValue(resolved);
            }
        }
    }
    //#endif
}
