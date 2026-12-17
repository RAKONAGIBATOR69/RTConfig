//#if FORGE==1 && MC<=11202
package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.gui.IRtButtonDraggedAccess;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraftforge.fml.client.config.GuiButtonExt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiButtonExt.class)
public abstract class ForgeGuiConfigButtonMixin {

    @Inject(method = "drawButton", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$drawForgeButtonExt(Minecraft mc, int mouseX, int mouseY, CallbackInfo ci) {
        GuiButton self = (GuiButton) (Object) this;
        if (!self.visible || mc == null || !RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            return;
        }
        boolean hovered = mouseX >= self.xPosition && mouseY >= self.yPosition
                && mouseX < self.xPosition + self.width && mouseY < self.yPosition + self.height;
        boolean isSlider = RTConfigMenuSkinRenderer.isSliderButton(self, mc);
        if (isSlider && self instanceof IRtButtonDraggedAccess) {
            RTConfigMenuSkinRenderer.suppressVanillaButtonTextureDraw = true;
            try {
                ((IRtButtonDraggedAccess) self).rtconfig$mouseDragged(mc, mouseX, mouseY);
            } finally {
                RTConfigMenuSkinRenderer.suppressVanillaButtonTextureDraw = false;
            }
        }
        float sliderVal = isSlider ? RTConfigMenuSkinRenderer.resolveSliderFraction(self, mc) : 0f;
        if (RTConfigMenuSkinRenderer.renderAnimatedButton(self, mc, mouseX, mouseY, hovered, isSlider, sliderVal)) {
            ci.cancel();
        }
    }
}
//#endif
