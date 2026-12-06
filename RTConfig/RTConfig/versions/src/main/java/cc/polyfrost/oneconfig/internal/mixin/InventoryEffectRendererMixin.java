package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.RTConfigInventoryRenderer;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.InventoryEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryEffectRenderer.class)
public class InventoryEffectRendererMixin {
    @Shadow
    private boolean hasActivePotionEffects;

    @Inject(method = "updateActivePotionEffects", at = @At("RETURN"), require = 0)
    private void rtconfig$adjustPotionOffset(CallbackInfo ci) {
        RTConfigInventoryRenderer.adjustPotionGuiLeft((GuiContainer) (Object) this, hasActivePotionEffects);
    }

    @Inject(method = "drawActivePotionEffects", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$drawCompactPotionEffects(CallbackInfo ci) {
        if (RTConfigInventoryRenderer.renderActivePotionCards((GuiContainer) (Object) this)) {
            ci.cancel();
        }
    }
}
//#endif
