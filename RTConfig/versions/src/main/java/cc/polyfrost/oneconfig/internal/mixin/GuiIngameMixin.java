package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigOverlayRenderer;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.scoreboard.ScoreObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiIngame.class)
public class GuiIngameMixin {
    @Unique
    private boolean rtconfig$scoreboardPushed = false;

    @Inject(method = "renderScoreboard", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onScoreboardHead(ScoreObjective objective, ScaledResolution scaledRes, CallbackInfo ci) {
        rtconfig$scoreboardPushed = false;
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || scaledRes == null) return;
        if (RTConfigInterfaceConfig.scoreboardCustomEnabled) {
            RTConfigOverlayRenderer.renderCustomScoreboard(objective, scaledRes);
            ci.cancel();
            return;
        }
        if (RTConfigInterfaceConfig.scoreboardOffsetX != 0f
                || RTConfigInterfaceConfig.scoreboardOffsetY != 0f
                || Math.abs(RTConfigInterfaceConfig.scoreboardScale - 1f) > 0.001f) {
            GlStateManager.pushMatrix();
            float anchorX = scaledRes.getScaledWidth();
            float anchorY = scaledRes.getScaledHeight() / 2f;
            GlStateManager.translate(RTConfigInterfaceConfig.scoreboardOffsetX + anchorX, RTConfigInterfaceConfig.scoreboardOffsetY + anchorY, 0f);
            GlStateManager.scale(RTConfigInterfaceConfig.scoreboardScale, RTConfigInterfaceConfig.scoreboardScale, 1f);
            GlStateManager.translate(-anchorX, -anchorY, 0f);
            rtconfig$scoreboardPushed = true;
        }
    }

    @Inject(method = "renderScoreboard", at = @At("RETURN"))
    private void rtconfig$onScoreboardReturn(ScoreObjective objective, ScaledResolution scaledRes, CallbackInfo ci) {
        if (rtconfig$scoreboardPushed) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
            rtconfig$scoreboardPushed = false;
        }
    }

    @Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onRenderVignette(float lightLevel, ScaledResolution scaledRes, CallbackInfo ci) {
        if (RTConfigOptimizationConfig.isActive() && RTConfigOptimizationConfig.disableVignette) {
            ci.cancel();
        }
    }

    @Inject(method = "renderPortal", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onRenderPortal(float timeInPortal, ScaledResolution scaledRes, CallbackInfo ci) {
        if (RTConfigOptimizationConfig.isActive() && RTConfigOptimizationConfig.disablePortalOverlay) {
            ci.cancel();
        }
    }
}
