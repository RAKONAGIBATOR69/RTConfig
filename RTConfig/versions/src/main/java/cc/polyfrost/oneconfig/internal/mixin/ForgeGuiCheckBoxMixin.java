//#if FORGE==1 && MC<=11202
package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.client.config.GuiCheckBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiCheckBox.class)
public abstract class ForgeGuiCheckBoxMixin {

    @Shadow(remap = false)
    public abstract boolean isChecked();

    @Inject(method = "drawButton", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$drawForgeCheckBox(Minecraft mc, int mouseX, int mouseY, CallbackInfo ci) {
        GuiCheckBox self = (GuiCheckBox) (Object) this;
        if (!self.visible || mc == null || !RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            return;
        }
        boolean hovered = mouseX >= self.xPosition && mouseY >= self.yPosition
                && mouseX < self.xPosition + self.width && mouseY < self.yPosition + self.height;
        if (RTConfigMenuSkinRenderer.renderForgeCheckBox(self, mc, mouseX, mouseY, hovered, this.isChecked())) {
            ci.cancel();
        }
    }
}
//#endif
