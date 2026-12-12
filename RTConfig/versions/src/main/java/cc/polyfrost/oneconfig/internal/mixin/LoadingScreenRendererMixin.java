package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigLoadingRenderer;
import net.minecraft.client.LoadingScreenRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.shader.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingScreenRenderer.class)
public class LoadingScreenRendererMixin {
    @Shadow
    private String message;
    @Shadow
    private Minecraft mc;
    @Shadow
    private String currentlyDisplayedText;
    @Shadow
    private long systemTime;
    @Shadow
    private Framebuffer framebuffer;

    @Unique
    private long rtconfig$lastRenderTime = 0L;

    @Inject(method = "setLoadingProgress", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$replaceLoadingProgress(int progress, CallbackInfo ci) {
        if (this.mc == null || !this.mc.running) {
            return;
        }
        if (!RTConfigMainMenuConfig.isBetterLoadingActive() && !RTConfigMainMenuConfig.isUniversalMenusActive()) {
            return;
        }
        long now = Minecraft.getSystemTime();
        if (now - this.rtconfig$lastRenderTime < 33L) {
            ci.cancel();
            return;
        }
        this.rtconfig$lastRenderTime = now;
        this.systemTime = now;
        if (RTConfigLoadingRenderer.renderLoadingScreenProgress(
                this.mc, this.currentlyDisplayedText, this.message, progress, this.framebuffer)) {
            ci.cancel();
        }
    }
}
//#endif
