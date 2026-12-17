package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ServerListEntryNormal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerListEntryNormal.class)
public class ServerListEntryNormalMixin {

    @Unique
    private int rtconfig$entryY = 0;

    @Inject(method = "drawEntry(IIIIIIIZ)V", at = @At("HEAD"), require = 0)
    private void rtconfig$beginServerEntryRender(int slotIndex, int x, int y, int listWidth, int slotHeight,
                                                 int mouseX, int mouseY, boolean isSelected, CallbackInfo ci) {
        this.rtconfig$entryY = y;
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

    @Redirect(
            method = "drawEntry(IIIIIIIZ)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;drawModalRectWithCustomSizedTexture(IIFFIIFF)V"),
            require = 0
    )
    private void rtconfig$suppressVanillaOverlayTextures(int x, int y, float u, float v, int width, int height,
                                                         float textureWidth, float textureHeight) {
        if (RTConfigMenuSkinRenderer.skinningServerEntryIcon
                && Math.abs(textureWidth - 256.0F) < 1.0F && Math.abs(textureHeight - 256.0F) < 1.0F) {
            // Suppresses vanilla server_selection.png corner arrows and icons.png ping bars while preserving 32x32 favicon
            return;
        }
        net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(x, y, u, v, width, height, textureWidth, textureHeight);
    }

    @Redirect(
            method = "drawEntry(IIIIIIIZ)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;drawTexturedModalRect(IIIIII)V"),
            require = 0
    )
    private void rtconfig$suppressVanillaPingIcon(net.minecraft.client.gui.Gui instance, int x, int y,
                                                  int textureX, int textureY, int width, int height) {
        if (RTConfigMenuSkinRenderer.skinningServerEntryIcon && width <= 12 && height <= 12) {
            return;
        }
        instance.drawTexturedModalRect(x, y, textureX, textureY, width, height);
    }

    @Redirect(
            method = "drawEntry(IIIIIIIZ)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawString(Ljava/lang/String;III)I"),
            require = 0
    )
    private int rtconfig$suppressVanillaPlayerCount(FontRenderer instance, String text, int x, int y, int color) {
        if (RTConfigMenuSkinRenderer.skinningServerEntryIcon && color == 8421504 && y == this.rtconfig$entryY + 1) {
            // Suppresses vanilla player count string so custom crisp ping + population HUD renders cleanly without clipping
            return 0;
        }
        return instance.drawString(text, x, y, color);
    }

    @Inject(method = "drawEntry(IIIIIIIZ)V", at = @At("RETURN"), require = 0)
    private void rtconfig$endServerEntryRender(int slotIndex, int x, int y, int listWidth, int slotHeight,
                                               int mouseX, int mouseY, boolean isSelected, CallbackInfo ci) {
        if (RTConfigMenuSkinRenderer.skinningServerEntryIcon) {
            RTConfigMenuSkinRenderer.skinningServerEntryIcon = false;
            ServerListEntryNormal self = (ServerListEntryNormal) (Object) this;
            RTConfigMenuSkinRenderer.renderServerEntryExtras(slotIndex, x, y, listWidth, mouseX, mouseY, isSelected, self.getServerData());
        }
    }
}
//#endif
