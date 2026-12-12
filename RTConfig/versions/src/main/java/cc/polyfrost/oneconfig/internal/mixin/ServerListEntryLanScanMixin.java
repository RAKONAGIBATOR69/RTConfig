package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.ServerListEntryLanScan;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerListEntryLanScan.class)
public class ServerListEntryLanScanMixin {
    @Inject(method = "drawEntry", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$hideVanillaLanScanRow(int slotIndex, int x, int y, int listWidth, int slotHeight,
                                              int mouseX, int mouseY, boolean isSelected, CallbackInfo ci) {
        if (RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            ci.cancel();
        }
    }
}
//#endif
