package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiMultiplayer.class)
public class GuiMultiplayerMixin {
    @Inject(method = "createButtons", at = @At("TAIL"), require = 0)
    private void rtconfig$layoutMultiplayerButtons(CallbackInfo ci) {
        GuiScreen self = (GuiScreen) (Object) this;
        if (RTConfigMenuSkinRenderer.shouldSkinScreen(self)) {
            RTConfigMenuSkinRenderer.layoutMultiplayerButtons(((GuiScreenAccessor) self).getButtonList(), self.width, self.height);
        }
    }

    @Redirect(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiMultiplayer;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"
            ),
            require = 0
    )
    private void rtconfig$suppressVanillaTitle(GuiMultiplayer instance, FontRenderer fontRenderer, String text, int x, int y, int color) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            instance.drawCenteredString(fontRenderer, text, x, y, color);
        }
    }
}
//#endif
