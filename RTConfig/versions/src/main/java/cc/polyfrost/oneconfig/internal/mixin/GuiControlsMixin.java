package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.IRtControlsSlot;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

@Mixin(GuiControls.class)
public abstract class GuiControlsMixin {

    @Inject(method = "initGui", at = @At("TAIL"), require = 0)
    private void rtconfig$layoutControlsScreen(CallbackInfo ci) {
        GuiScreen self = (GuiScreen) (Object) this;
        if (!RTConfigMenuSkinRenderer.shouldSkinScreen(self)) return;

        RTConfigMenuSkinRenderer.layoutControlsButtons(((GuiScreenAccessor) self).getButtonList(), self.width, self.height);

        float[] rect = RTConfigMenuSkinRenderer.computeGlassFrameRect(self, self.width, self.height);
        int top = Math.round(rect[4]);
        int bottom = Math.round(rect[5]);
        try {
            for (Field f : GuiControls.class.getDeclaredFields()) {
                if (GuiSlot.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    Object slot = f.get(this);
                    if (slot instanceof IRtControlsSlot) {
                        ((IRtControlsSlot) slot).rtconfig$setSlotBounds(top, bottom);
                    }
                    break;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    @Inject(method = "drawScreen", at = @At("HEAD"), require = 0)
    private void rtconfig$beginSuppressVanillaControlsTitle(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        RTConfigMenuSkinRenderer.suppressVanillaTitleDraw = RTConfigMenuSkinRenderer.shouldSkinScreen((GuiScreen) (Object) this);
    }

    @Inject(method = "drawScreen", at = @At("RETURN"), require = 0)
    private void rtconfig$endSuppressVanillaControlsTitle(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        RTConfigMenuSkinRenderer.suppressVanillaTitleDraw = false;
    }

    @Redirect(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiControls;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"
            ),
            require = 0
    )
    private void rtconfig$suppressVanillaControlsTitleSelf(GuiControls instance, FontRenderer fontRenderer, String text, int x, int y, int color) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            instance.drawCenteredString(fontRenderer, text, x, y, color);
        }
    }

    @Redirect(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Gui;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"
            ),
            require = 0
    )
    private void rtconfig$suppressVanillaControlsTitleGui(net.minecraft.client.gui.Gui instance, FontRenderer fontRenderer, String text, int x, int y, int color) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            instance.drawCenteredString(fontRenderer, text, x, y, color);
        }
    }
}
//#endif
