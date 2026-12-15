package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.ServerSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerSelectionList.class)
public abstract class ServerSelectionListMixin {

    @Inject(method = "getListWidth", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$overrideServerListWidth(CallbackInfoReturnable<Integer> cir) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || !RTConfigMenuSkinRenderer.isServerOrWorldScreen(mc.currentScreen)) return;
        GuiSlot self = (GuiSlot) (Object) this;
        cir.setReturnValue(RTConfigMenuSkinRenderer.computeSlotListWidth(self.width, self.height));
    }

    @Inject(method = "getScrollBarX", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$overrideServerScrollBarX(CallbackInfoReturnable<Integer> cir) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || !RTConfigMenuSkinRenderer.isServerOrWorldScreen(mc.currentScreen)) return;
        GuiSlot self = (GuiSlot) (Object) this;
        cir.setReturnValue(RTConfigMenuSkinRenderer.computeSlotScrollBarX(self.width, self.height));
    }
}
//#endif
