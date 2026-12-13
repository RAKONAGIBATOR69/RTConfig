package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.ServerListEntryNormal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerListEntryNormal.class)
public class ServerListEntryNormalMixin {

    @Inject(method = "drawEntry(IIIIIIIZ)V", at = @At("HEAD"), require = 0)
    private void rtconfig$beginServerEntryRender(int slotIndex, int x, int y, int listWidth, int slotHeight,
                                                 int mouseX, int mouseY, boolean isSelected, CallbackInfo ci) {
        RTConfigMenuSkinRenderer.skinningServerEntryIcon = RTConfigMenuSkinRenderer.shouldSkinCurrentScreen();
    }

    @Redirect(
            method = "drawEntry(IIIIIIIZ)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;drawRect(IIIII)V"),
            require = 0
    )
    private void rtconfig$suppressVanillaWhiteIconHoverBox(int left, int top, int right, int bottom, int color) {
        if (!RTConfigMenuSkinRenderer.skinningServerEntryIcon) {
            net.minecraft.client.gui.Gui.drawRect(left, top, right, bottom, color);
        }
    }

    @Inject(method = "drawEntry(IIIIIIIZ)V", at = @At("RETURN"), require = 0)
    private void rtconfig$endServerEntryRender(int slotIndex, int x, int y, int listWidth, int slotHeight,
                                               int mouseX, int mouseY, boolean isSelected, CallbackInfo ci) {
        if (RTConfigMenuSkinRenderer.skinningServerEntryIcon) {
            RTConfigMenuSkinRenderer.skinningServerEntryIcon = false;
            RTConfigMenuSkinRenderer.renderServerIconAccentFrame(x, y, mouseX, mouseY, isSelected);
        }
    }
}
//#endif
