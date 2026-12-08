package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.RTConfigInventoryRenderer;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiMixin {

    @Inject(method = "drawTexturedModalRect(IIIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$replaceContainerTexture(int x, int y, int textureX, int textureY, int width, int height, CallbackInfo ci) {
        if (RTConfigMenuSkinRenderer.suppressVanillaButtonTextureDraw) {
            ci.cancel();
            return;
        }
        Gui self = (Gui) (Object) this;
        if (RTConfigInventoryRenderer.handleDrawTexturedModalRect(self, x, y, textureX, textureY, width, height)) {
            ci.cancel();
        }
    }

    @Inject(method = "drawGradientRect(IIIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$replaceSlotHoverHighlight(int left, int top, int right, int bottom, int startColor, int endColor, CallbackInfo ci) {
        Object selfObj = this;
        if (selfObj instanceof GuiContainer
                && startColor == -2130706433
                && endColor == -2130706433
                && (right - left) == 16
                && (bottom - top) == 16) {
            if (RTConfigInventoryRenderer.handleSlotHoverHighlight((GuiContainer) selfObj, left, top)) {
                ci.cancel();
            }
        }
    }
}
//#endif
