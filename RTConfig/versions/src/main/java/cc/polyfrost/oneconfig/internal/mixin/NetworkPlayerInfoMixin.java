package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.RTConfigSkinManager;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NetworkPlayerInfo.class)
public class NetworkPlayerInfoMixin {

    //#if MC<=10809
    @Inject(method = "getLocationSkin", at = @At("RETURN"), cancellable = true, require = 0)
    private void rtconfig$overrideNetworkLocationSkin(CallbackInfoReturnable<ResourceLocation> cir) {
        NetworkPlayerInfo self = (NetworkPlayerInfo) (Object) this;
        if (RTConfigSkinManager.INSTANCE.shouldOverride(self, null)) {
            ResourceLocation resolved = RTConfigSkinManager.INSTANCE.resolveSkinLocation(self, cir.getReturnValue());
            if (resolved != null) {
                cir.setReturnValue(resolved);
            }
        }
    }

    @Inject(method = "getSkinType", at = @At("RETURN"), cancellable = true, require = 0)
    private void rtconfig$overrideNetworkSkinType(CallbackInfoReturnable<String> cir) {
        NetworkPlayerInfo self = (NetworkPlayerInfo) (Object) this;
        if (RTConfigSkinManager.INSTANCE.shouldOverride(self, null)) {
            cir.setReturnValue(RTConfigSkinManager.INSTANCE.resolveSkinType(self, cir.getReturnValue()));
        }
    }

    @Inject(method = "getLocationCape", at = @At("RETURN"), cancellable = true, require = 0)
    private void rtconfig$overrideNetworkLocationCape(CallbackInfoReturnable<ResourceLocation> cir) {
        NetworkPlayerInfo self = (NetworkPlayerInfo) (Object) this;
        if (RTConfigSkinManager.INSTANCE.shouldOverrideCape(self, null)) {
            ResourceLocation resolved = RTConfigSkinManager.INSTANCE.resolveCapeLocation(self, cir.getReturnValue());
            if (resolved != null) {
                cir.setReturnValue(resolved);
            }
        }
    }
    //#endif
}
