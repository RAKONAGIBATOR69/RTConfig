package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.RTConfigTweaks;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ScreenShotHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.File;

@Mixin(ScreenShotHelper.class)
public class ScreenShotHelperMixin {
    @Inject(
            method = "saveScreenshot(Ljava/io/File;Ljava/lang/String;IILnet/minecraft/client/shader/Framebuffer;)Lnet/minecraft/util/IChatComponent;",
            at = @At("RETURN"),
            require = 0
    )
    private static void rtconfig$onSaveScreenshot(File gameDirectory, String screenshotName, int width, int height,
                                                  Framebuffer framebuffer, CallbackInfoReturnable<IChatComponent> cir) {
        RTConfigTweaks.INSTANCE.onScreenshotSaved(gameDirectory);
    }
}
