package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.RTConfigInventoryTweaks;
import cc.polyfrost.oneconfig.internal.gui.IRtGuiContainerAccess;
import cc.polyfrost.oneconfig.internal.gui.RTConfigInventoryRenderer;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Container;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiContainer.class)
public class GuiContainerMixin implements IRtGuiContainerAccess {
    @Shadow
    protected int guiLeft;
    @Shadow
    protected int guiTop;
    @Shadow
    protected int xSize;
    @Shadow
    protected int ySize;
    @Shadow
    public Container inventorySlots;

    @Override
    public int rtconfig$getGuiLeft() {
        return guiLeft;
    }

    @Override
    public void rtconfig$setGuiLeft(int guiLeft) {
        this.guiLeft = guiLeft;
    }

    @Override
    public int rtconfig$getGuiTop() {
        return guiTop;
    }

    @Override
    public int rtconfig$getXSize() {
        return xSize;
    }

    @Override
    public int rtconfig$getYSize() {
        return ySize;
    }

    @Override
    public Container rtconfig$getInventorySlots() {
        return inventorySlots;
    }

    @Inject(method = "drawScreen", at = @At("HEAD"), require = 0)
    private void rtconfig$onDrawScreenHead(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        RTConfigInventoryRenderer.beginContainerFrame((GuiContainer) (Object) this);
    }

    @Inject(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawGuiContainerForegroundLayer(II)V",
                    shift = At.Shift.BEFORE
            ),
            require = 0
    )
    private void rtconfig$beforeForeground(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        RTConfigInventoryRenderer.setForegroundPass(true);
    }

    @Inject(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawGuiContainerForegroundLayer(II)V",
                    shift = At.Shift.AFTER
            ),
            require = 0
    )
    private void rtconfig$afterForeground(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        RTConfigInventoryRenderer.setForegroundPass(false);
    }

    @Inject(method = "drawScreen", at = @At("RETURN"), require = 0)
    private void rtconfig$onDrawScreenReturn(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        GuiContainer self = (GuiContainer) (Object) this;
        RTConfigInventoryRenderer.setForegroundPass(false);
        RTConfigInventoryRenderer.renderTopBrandOverlay(self, mouseX, mouseY);
        RTConfigInventoryTweaks.onContainerDraw(self, mouseX, mouseY);
        RTConfigInventoryRenderer.endContainerFrame(self);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$onMouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        GuiContainer self = (GuiContainer) (Object) this;
        if (RTConfigInventoryRenderer.handleMouseClick(self, mouseX, mouseY, mouseButton)) {
            ci.cancel();
            return;
        }
        if (RTConfigInventoryTweaks.onMouseClicked(self, mouseX, mouseY, mouseButton)) {
            ci.cancel();
        }
    }

    @Inject(method = "mouseClickMove", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$onMouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick, CallbackInfo ci) {
        GuiContainer self = (GuiContainer) (Object) this;
        if (RTConfigInventoryTweaks.onMouseClickMove(self, mouseX, mouseY, clickedMouseButton, timeSinceLastClick)) {
            ci.cancel();
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), require = 0)
    private void rtconfig$onMouseReleased(int mouseX, int mouseY, int state, CallbackInfo ci) {
        RTConfigInventoryTweaks.onMouseReleased((GuiContainer) (Object) this, mouseX, mouseY, state);
    }

    @Inject(method = "onGuiClosed", at = @At("HEAD"), require = 0)
    private void rtconfig$onGuiClosed(CallbackInfo ci) {
        RTConfigInventoryTweaks.resetAllState();
    }
}
//#endif
