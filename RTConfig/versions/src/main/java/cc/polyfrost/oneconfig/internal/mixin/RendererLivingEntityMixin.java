package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.FloatBuffer;

@Mixin(RendererLivingEntity.class)
public class RendererLivingEntityMixin {
    @Shadow
    protected FloatBuffer brightnessBuffer;

    @Inject(
            method = "setBrightness",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/lwjgl/opengl/GL11;glTexEnv(IILjava/nio/FloatBuffer;)V",
                    ordinal = 0,
                    remap = false
            ),
            remap = true,
            require = 0
    )
    private void rtconfig$applyCustomHitColor(EntityLivingBase entity, float partialTicks, boolean combineTextures, CallbackInfoReturnable<Boolean> cir) {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.customHitColorEnabled || entity == null) return;
        if (entity.hurtTime <= 0 && entity.deathTime <= 0) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (!RTConfigVisualsConfig.hitColorIncludeSelf && mc != null && entity == mc.thePlayer) return;

        OneColor color = RTConfigVisualsConfig.hitColor;
        if (color == null || this.brightnessBuffer == null) return;

        int argb = color.getRGB();
        float r = ((argb >> 16) & 0xFF) / 255.0F;
        float g = ((argb >> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        float a = ((argb >>> 24) & 0xFF) / 255.0F;

        this.brightnessBuffer.put(0, r);
        this.brightnessBuffer.put(1, g);
        this.brightnessBuffer.put(2, b);
        this.brightnessBuffer.put(3, a);
    }
}
