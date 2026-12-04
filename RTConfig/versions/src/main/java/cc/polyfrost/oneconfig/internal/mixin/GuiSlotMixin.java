package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.renderer.Tessellator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiSlot.class)
public class GuiSlotMixin {
    @Shadow
    protected int left;
    @Shadow
    protected int right;
    @Shadow
    protected int top;
    @Shadow
    protected int bottom;
    @Shadow
    public int width;

    @Inject(method = {"drawContainerBackground", "func_148123_a"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$replaceSlotContainerBackground(Tessellator tessellator, CallbackInfo ci) {
        if (RTConfigMenuSkinRenderer.renderSlotContainerBackground(this.left, this.top, this.right, this.bottom)) {
            ci.cancel();
        }
    }

    @Inject(method = {"overlayBackground", "func_148136_c"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$replaceSlotOverlayBackground(int startY, int endY, int startAlpha, int endAlpha, CallbackInfo ci) {
        if (RTConfigMenuSkinRenderer.renderSlotOverlayBar(this.width, startY, endY)) {
            ci.cancel();
        }
    }
}
//#endif
