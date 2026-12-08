package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.gui.IRtFontAccess;
import cc.polyfrost.oneconfig.internal.gui.RTConfigInventoryRenderer;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMojanglesFont;
import cc.polyfrost.oneconfig.internal.gui.RTConfigOverlayRenderer;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * - Switches Minecraft FontRenderer to modern Mojangles (RU + EN) when enabled
 * - Enables GL_LINEAR filtering on downscaled Chat/Tab text
 * - Adapts dark gray container labels when custom inventory is active
 */
@Mixin(FontRenderer.class)
public class FontRendererMixin implements IRtFontAccess {
    @Shadow
    protected float posX;

    @Shadow
    protected float posY;

    @Unique
    private boolean rtconfig$texFiltered = false;

    @Override
    public float rtconfig$getPosX() {
        return this.posX;
    }

    @ModifyVariable(
            method = "drawString(Ljava/lang/String;FFIZ)I",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0,
            require = 0
    )
    private int rtconfig$adaptContainerTextColor(int color) {
        return RTConfigInventoryRenderer.transformContainerForegroundTextColor(color);
    }

    @ModifyVariable(
            method = "drawString(Ljava/lang/String;FFIZ)I",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0,
            require = 0
    )
    private boolean rtconfig$softenDownscaledShadow(boolean dropShadow) {
        if (dropShadow && RTConfigOverlayRenderer.shouldSoftenDownscaledShadow()) {
            return false;
        }
        return dropShadow;
    }

    @Inject(method = "renderChar(CZ)F", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$renderMojanglesChar(char ch, boolean italic, CallbackInfoReturnable<Float> cir) {
        if (RTConfigMojanglesFont.isActive() && RTConfigMojanglesFont.hasGlyph(ch)) {
            float adv = RTConfigMojanglesFont.renderChar(ch, italic, this.posX, this.posY);
            if (adv >= 0.0f) {
                cir.setReturnValue(adv);
            }
        }
    }

    @Inject(method = "getCharWidth(C)I", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$getMojanglesCharWidth(char ch, CallbackInfoReturnable<Integer> cir) {
        if (RTConfigMojanglesFont.isActive() && RTConfigMojanglesFont.hasGlyph(ch)) {
            cir.setReturnValue(RTConfigMojanglesFont.getCharAdvanceInt(ch));
        }
    }

    @Inject(method = "getCharWidthFloat(C)F", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void rtconfig$getMojanglesCharWidthFloat(char ch, CallbackInfoReturnable<Float> cir) {
        if (RTConfigMojanglesFont.isActive() && RTConfigMojanglesFont.hasGlyph(ch)) {
            cir.setReturnValue(RTConfigMojanglesFont.getCharAdvanceFloat(ch));
        }
    }

    @Inject(
            method = "renderDefaultChar(IZ)F",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glBegin(I)V", remap = false),
            require = 0
    )
    private void rtconfig$beforeDefaultGlyphDraw(int ch, boolean italic, CallbackInfoReturnable<Float> cir) {
        if (RTConfigOverlayRenderer.isSmoothFontActive()) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            rtconfig$texFiltered = true;
        }
    }

    @Inject(method = "renderDefaultChar(IZ)F", at = @At("RETURN"), require = 0)
    private void rtconfig$afterDefaultGlyphDraw(int ch, boolean italic, CallbackInfoReturnable<Float> cir) {
        if (rtconfig$texFiltered) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            rtconfig$texFiltered = false;
        }
    }

    @Inject(
            method = "renderUnicodeChar(CZ)F",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glBegin(I)V", remap = false),
            require = 0
    )
    private void rtconfig$beforeUnicodeGlyphDraw(char ch, boolean italic, CallbackInfoReturnable<Float> cir) {
        if (RTConfigOverlayRenderer.isSmoothFontActive()) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            rtconfig$texFiltered = true;
        }
    }

    @Inject(method = "renderUnicodeChar(CZ)F", at = @At("RETURN"), require = 0)
    private void rtconfig$afterUnicodeGlyphDraw(char ch, boolean italic, CallbackInfoReturnable<Float> cir) {
        if (rtconfig$texFiltered) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            rtconfig$texFiltered = false;
        }
    }
}
