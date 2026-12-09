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
    private boolean rtconfig$smoothString = false;

    @Unique
    private boolean rtconfig$defaultTexLinear = false;

    @Unique
    private final boolean[] rtconfig$unicodePageLinear = new boolean[256];

    @Override
    public float rtconfig$getPosX() {
        return this.posX;
    }

    @Inject(method = "drawString(Ljava/lang/String;FFIZ)I", at = @At("HEAD"), require = 0)
    private void rtconfig$onDrawStringHead(String text, float x, float y, int color, boolean dropShadow, CallbackInfoReturnable<Integer> cir) {
        this.rtconfig$smoothString = RTConfigOverlayRenderer.isSmoothFontActive();
    }

    @Inject(method = "drawString(Ljava/lang/String;FFIZ)I", at = @At("RETURN"), require = 0)
    private void rtconfig$onDrawStringReturn(String text, float x, float y, int color, boolean dropShadow, CallbackInfoReturnable<Integer> cir) {
        this.rtconfig$smoothString = false;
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

    @Inject(method = "getStringWidth(Ljava/lang/String;)I", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$getMojanglesStringWidth(String text, CallbackInfoReturnable<Integer> cir) {
        if (RTConfigMojanglesFont.isActive() && text != null) {
            cir.setReturnValue(RTConfigMojanglesFont.getStringWidth(text));
        }
    }

    @Inject(
            method = "renderDefaultChar(IZ)F",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glBegin(I)V", remap = false),
            require = 0
    )
    private void rtconfig$beforeDefaultGlyphDraw(int ch, boolean italic, CallbackInfoReturnable<Float> cir) {
        boolean wantLinear = this.rtconfig$smoothString;
        if (wantLinear != this.rtconfig$defaultTexLinear) {
            int filter = wantLinear ? GL11.GL_LINEAR : GL11.GL_NEAREST;
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
            this.rtconfig$defaultTexLinear = wantLinear;
        }
    }

    @Inject(
            method = "renderUnicodeChar(CZ)F",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glBegin(I)V", remap = false),
            require = 0
    )
    private void rtconfig$beforeUnicodeGlyphDraw(char ch, boolean italic, CallbackInfoReturnable<Float> cir) {
        int page = (ch >> 8) & 0xFF;
        boolean wantLinear = this.rtconfig$smoothString;
        if (wantLinear != this.rtconfig$unicodePageLinear[page]) {
            int filter = wantLinear ? GL11.GL_LINEAR : GL11.GL_NEAREST;
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
            this.rtconfig$unicodePageLinear[page] = wantLinear;
        }
    }
}
