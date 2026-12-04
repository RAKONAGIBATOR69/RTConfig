package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.gui.IRtFontAccess;
import cc.polyfrost.oneconfig.internal.gui.RTConfigInventoryRenderer;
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
 * Fixes unreadable / corrupted glyphs when Chat or Tab is scaled below 1.0x in 1.8.9:
 * - Enables GL_LINEAR filtering on the bound glyph atlas outside glBegin/glEnd
 * - Softens thick 1px drop-shadows that blur Cyrillic & small text under downscaling
 * - Restores GL_NEAREST cleanly only when linear filtering was actually applied
 */
@Mixin(FontRenderer.class)
public class FontRendererMixin implements IRtFontAccess {
    @Shadow
    protected float posX;

    @Unique
    private boolean rtconfig$texFiltered = false;

    @Override
    public float rtconfig$getPosX() {
        return this.posX;
    }

    @ModifyVariable(
            method = {"drawString(Ljava/lang/String;IIIZ)I", "drawString(Ljava/lang/String;FFIZ)I", "func_175065_a"},
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0,
            require = 0
    )
    private int rtconfig$adaptContainerTextColor(int color) {
        return RTConfigInventoryRenderer.transformContainerForegroundTextColor(color);
    }

    @ModifyVariable(
            method = {"drawString(Ljava/lang/String;IIIZ)I", "drawString(Ljava/lang/String;FFIZ)I", "func_175065_a"},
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

    @Inject(
            method = {"renderDefaultChar", "func_78272_b"},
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

    @Inject(method = {"renderDefaultChar", "func_78272_b"}, at = @At("RETURN"), require = 0)
    private void rtconfig$afterDefaultGlyphDraw(int ch, boolean italic, CallbackInfoReturnable<Float> cir) {
        if (rtconfig$texFiltered) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            rtconfig$texFiltered = false;
        }
    }

    @Inject(
            method = {"renderUnicodeChar", "func_78277_a"},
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

    @Inject(method = {"renderUnicodeChar", "func_78277_a"}, at = @At("RETURN"), require = 0)
    private void rtconfig$afterUnicodeGlyphDraw(char ch, boolean italic, CallbackInfoReturnable<Float> cir) {
        if (rtconfig$texFiltered) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            rtconfig$texFiltered = false;
        }
    }
}
