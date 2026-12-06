package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.GuiTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiTextField.class)
public class GuiTextFieldMixin {
    @Shadow
    public int xPosition;
    @Shadow
    public int yPosition;
    @Shadow
    public int width;
    @Shadow
    public int height;
    @Shadow
    private boolean isFocused;
    @Shadow
    private boolean enableBackgroundDrawing;

    @Inject(method = "drawTextBox", at = @At("RETURN"), require = 0)
    private void rtconfig$styleTextBoxOutline(CallbackInfo ci) {
        if (this.enableBackgroundDrawing) {
            RTConfigMenuSkinRenderer.renderTextFieldOutline(this.xPosition, this.yPosition, this.width, this.height, this.isFocused);
        }
    }
}
//#endif
