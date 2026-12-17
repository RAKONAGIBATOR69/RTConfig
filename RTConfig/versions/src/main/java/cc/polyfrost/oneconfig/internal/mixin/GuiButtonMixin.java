package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.IRtButtonDraggedAccess;
import cc.polyfrost.oneconfig.internal.gui.IRtSliderAccess;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import cc.polyfrost.oneconfig.internal.gui.RTConfigStudioWidgets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiButtonLanguage;
import net.minecraft.client.gui.GuiLockIconButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiButton.class)
public abstract class GuiButtonMixin implements IRtButtonDraggedAccess {
    @Shadow
    public int width;
    @Shadow
    public int height;
    @Shadow
    public int xPosition;
    @Shadow
    public int yPosition;
    @Shadow
    public boolean visible;
    @Shadow
    protected boolean hovered;

    @Shadow
    protected abstract void mouseDragged(Minecraft mc, int mouseX, int mouseY);

    @Override
    public void rtconfig$mouseDragged(Minecraft mc, int mouseX, int mouseY) {
        this.mouseDragged(mc, mouseX, mouseY);
    }

    @Inject(method = "drawButton", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$drawAnimatedButton(Minecraft mc, int mouseX, int mouseY, CallbackInfo ci) {
        if (!this.visible || mc == null) return;
        GuiButton self = (GuiButton) (Object) this;
        if (self instanceof RTConfigStudioWidgets.RTConfigStudioButton
                || self instanceof GuiLockIconButton
                || self instanceof GuiButtonLanguage) {
            return;
        }
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            return;
        }

        this.hovered = mouseX >= this.xPosition && mouseY >= this.yPosition
                && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;

        boolean isSlider = (self instanceof IRtSliderAccess) || RTConfigMenuSkinRenderer.isSliderButton(self, mc);
        if (isSlider) {
            RTConfigMenuSkinRenderer.suppressVanillaButtonTextureDraw = true;
            try {
                this.mouseDragged(mc, mouseX, mouseY);
            } finally {
                RTConfigMenuSkinRenderer.suppressVanillaButtonTextureDraw = false;
            }
        }
        float sliderVal = isSlider ? RTConfigMenuSkinRenderer.resolveSliderFraction(self, mc) : 0f;

        if (RTConfigMenuSkinRenderer.renderAnimatedButton(self, mc, mouseX, mouseY, this.hovered, isSlider, sliderVal)) {
            ci.cancel();
        }
    }
}
//#endif
