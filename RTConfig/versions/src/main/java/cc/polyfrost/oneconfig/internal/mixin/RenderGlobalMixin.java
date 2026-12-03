package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.gui.RTConfigWorldOverlayRenderer;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Delegates block selection rendering to shader-compatible RTConfigWorldOverlayRenderer
 * supporting Solid, 2-Color Gradient, Animated Rainbow, Inverted Contrast, Pulsing Glow,
 * Corner Brackets, and faint blinking 16x16 face drawings.
 */
@Mixin(RenderGlobal.class)
public class RenderGlobalMixin {
    @Shadow
    private WorldClient theWorld;

    @Inject(method = "drawSelectionBox", at = @At("HEAD"), cancellable = true)
    private void rtconfig$drawCustomBlockOverlay(EntityPlayer player, MovingObjectPosition movingObjectPositionIn, int execute, float partialTicks, CallbackInfo ci) {
        if (execute != 0) return;
        if (RTConfigWorldOverlayRenderer.renderBlockOverlay(this.theWorld, player, movingObjectPositionIn, partialTicks)) {
            ci.cancel();
        }
    }
}
