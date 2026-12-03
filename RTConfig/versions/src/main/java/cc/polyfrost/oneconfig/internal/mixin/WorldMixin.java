package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public class WorldMixin {
    @Shadow
    @Final
    public boolean isRemote;

    @Inject(method = "getWorldTime", at = @At("HEAD"), cancellable = true)
    private void rtconfig$overrideWorldTime(CallbackInfoReturnable<Long> cir) {
        if (!this.isRemote) return;
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (cfg.enabled && RTConfigVisualsConfig.timeChangerEnabled) {
            cir.setReturnValue(RTConfigVisualsConfig.getEffectiveWorldTime());
        }
    }

    @Inject(method = "getRainStrength", at = @At("HEAD"), cancellable = true)
    private void rtconfig$overrideRainStrength(float delta, CallbackInfoReturnable<Float> cir) {
        if (!this.isRemote) return;
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (cfg.enabled && RTConfigVisualsConfig.weatherChangerEnabled) {
            cir.setReturnValue(RTConfigVisualsConfig.customWeather == 0 ? 0.0F : 1.0F);
        }
    }

    @Inject(method = "getThunderStrength", at = @At("HEAD"), cancellable = true)
    private void rtconfig$overrideThunderStrength(float delta, CallbackInfoReturnable<Float> cir) {
        if (!this.isRemote) return;
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (cfg.enabled && RTConfigVisualsConfig.weatherChangerEnabled) {
            cir.setReturnValue(RTConfigVisualsConfig.customWeather == 2 ? 1.0F : 0.0F);
        }
    }
}
