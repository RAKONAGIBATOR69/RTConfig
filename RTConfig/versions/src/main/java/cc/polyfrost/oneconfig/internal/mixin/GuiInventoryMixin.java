package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=10809
import cc.polyfrost.oneconfig.internal.gui.RTConfigInventoryRenderer;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiInventory.class)
public class GuiInventoryMixin {

    @Inject(method = "drawGuiContainerBackgroundLayer", at = @At("HEAD"), require = 0)
    private void rtconfig$trackInventoryPlayerHover(float partialTicks, int mouseX, int mouseY, CallbackInfo ci) {
        RTConfigInventoryRenderer.updatePlayerPreviewHover((GuiContainer) (Object) this, mouseX, mouseY);
    }

    @Inject(method = "drawEntityOnScreen", at = @At("HEAD"), cancellable = true, require = 0)
    private static void rtconfig$renderDepthSafeInventoryPlayer(int posX, int posY, int scale, float mouseX, float mouseY, EntityLivingBase ent, CallbackInfo ci) {
        if (RTConfigInventoryRenderer.renderInventoryPlayerModel(posX, posY, scale, mouseX, mouseY, ent)) {
            ci.cancel();
        }
    }
}
//#endif
