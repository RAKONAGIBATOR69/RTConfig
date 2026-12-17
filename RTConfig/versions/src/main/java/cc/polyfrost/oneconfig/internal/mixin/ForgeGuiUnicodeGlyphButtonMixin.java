//#if FORGE==1 && MC<=11202
package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.client.config.GuiUnicodeGlyphButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiUnicodeGlyphButton.class)
public abstract class ForgeGuiUnicodeGlyphButtonMixin {

    @Shadow(remap = false)
    public String glyph;

    @Inject(method = "drawButton", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$drawForgeGlyphButton(Minecraft mc, int mouseX, int mouseY, CallbackInfo ci) {
        GuiUnicodeGlyphButton self = (GuiUnicodeGlyphButton) (Object) this;
        if (!self.visible || mc == null || !RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            return;
        }
        boolean hovered = mouseX >= self.xPosition && mouseY >= self.yPosition
                && mouseX < self.xPosition + self.width && mouseY < self.yPosition + self.height;
        String base = self.displayString == null ? "" : self.displayString.trim();
        String sym = this.glyph == null ? "" : this.glyph.trim();
        String label = sym.isEmpty() ? base : (base.isEmpty() ? sym : (sym + " " + base));
        if (RTConfigMenuSkinRenderer.renderAnimatedButton(self, mc, mouseX, mouseY, hovered, false, 0f, label)) {
            ci.cancel();
        }
    }
}
//#endif
