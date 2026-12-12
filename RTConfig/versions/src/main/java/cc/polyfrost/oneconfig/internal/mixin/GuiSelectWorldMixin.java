package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiSelectWorld.class)
public class GuiSelectWorldMixin {
    @Inject(method = "addSelectWorldButtons", at = @At("TAIL"), require = 0)
    private void rtconfig$layoutSelectWorldButtons(CallbackInfo ci) {
        GuiScreen self = (GuiScreen) (Object) this;
        if (RTConfigMenuSkinRenderer.shouldSkinScreen(self)) {
            RTConfigMenuSkinRenderer.layoutSelectWorldButtons(((GuiScreenAccessor) self).getButtonList(), self.width, self.height);
        }
    }

    @Redirect(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiSelectWorld;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"
            ),
            require = 0
    )
    private void rtconfig$suppressVanillaTitle(GuiSelectWorld instance, FontRenderer fontRenderer, String text, int x, int y, int color) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            instance.drawCenteredString(fontRenderer, text, x, y, color);
        }
    }
}
//#endif
