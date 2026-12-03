package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import net.minecraft.client.gui.GuiOverlayDebug;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiOverlayDebug.class)
public class GuiOverlayDebugMixin {
    @Unique
    private boolean rtconfig$debugPushed = false;

    @Inject(method = "renderDebugInfo", at = @At("HEAD"))
    private void rtconfig$onDebugHead(ScaledResolution scaledResolutionIn, CallbackInfo ci) {
        rtconfig$debugPushed = false;
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled) return;
        if (RTConfigInterfaceConfig.f3OffsetX != 0f
                || RTConfigInterfaceConfig.f3OffsetY != 0f
                || Math.abs(RTConfigInterfaceConfig.f3Scale - 1f) > 0.001f) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(RTConfigInterfaceConfig.f3OffsetX, RTConfigInterfaceConfig.f3OffsetY, 0f);
            GlStateManager.scale(RTConfigInterfaceConfig.f3Scale, RTConfigInterfaceConfig.f3Scale, 1f);
            rtconfig$debugPushed = true;
        }
    }

    @Inject(method = "renderDebugInfo", at = @At("RETURN"))
    private void rtconfig$onDebugReturn(ScaledResolution scaledResolutionIn, CallbackInfo ci) {
        if (rtconfig$debugPushed) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
            rtconfig$debugPushed = false;
        }
    }
}
