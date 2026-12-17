package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.RTConfigHudThemeRenderer;
import cc.polyfrost.oneconfig.internal.gui.RTConfigInventoryRenderer;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiMixin {

    @Inject(method = "drawCenteredString", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$suppressVanillaScreenTitle(FontRenderer fontRendererIn, String text, int x, int y, int color, CallbackInfo ci) {
        if (RTConfigMenuSkinRenderer.suppressVanillaTitleDraw && y <= 34) {
            ci.cancel();
            return;
        }
        if (y <= 34 && RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && (RTConfigMenuSkinRenderer.isServerOrWorldScreen(mc.currentScreen)
                    || RTConfigMenuSkinRenderer.isControlsScreen(mc.currentScreen))) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "drawTexturedModalRect(IIIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$replaceContainerTexture(int x, int y, int textureX, int textureY, int width, int height, CallbackInfo ci) {
        if (RTConfigMenuSkinRenderer.suppressVanillaButtonTextureDraw) {
            ci.cancel();
            return;
        }
        Gui self = (Gui) (Object) this;
        if (self instanceof GuiIngame && RTConfigHudThemeRenderer.isCustomHotbarActive()) {
            if (textureX == 0 && textureY == 0 && width == 182 && height == 22) {
                RTConfigHudThemeRenderer.renderHotbarBackground(x, y, width, height);
                ci.cancel();
                return;
            }
            if (textureX == 0 && textureY == 22 && width == 24 && (height == 22 || height == 24)) {
                RTConfigHudThemeRenderer.renderHotbarSelectedSlot(x, y, width, height);
                ci.cancel();
                return;
            }
        }
        if (RTConfigInventoryRenderer.handleDrawTexturedModalRect(self, x, y, textureX, textureY, width, height)) {
            ci.cancel();
        }
    }

    @Inject(method = "drawGradientRect(IIIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$replaceSlotHoverHighlight(int left, int top, int right, int bottom, int startColor, int endColor, CallbackInfo ci) {
        Object selfObj = this;
        if (selfObj instanceof GuiContainer
                && startColor == -2130706433
                && endColor == -2130706433
                && (right - left) == 16
                && (bottom - top) == 16) {
            if (RTConfigInventoryRenderer.handleSlotHoverHighlight((GuiContainer) selfObj, left, top)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "drawRect(IIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private static void rtconfig$suppressServerIconHoverRect(int left, int top, int right, int bottom, int color, CallbackInfo ci) {
        if (!RTConfigMenuSkinRenderer.skinningServerEntryIcon) return;
        if (color == -1601138544 || (Math.abs(right - left) == 32 && Math.abs(bottom - top) == 32)) {
            ci.cancel();
        }
    }

    @Inject(method = "drawModalRectWithCustomSizedTexture(IIFFIIFF)V", at = @At("HEAD"), cancellable = true, require = 0)
    private static void rtconfig$skinServerIconAndHoverArrows(int x, int y, float u, float v, int width, int height,
                                                              float textureWidth, float textureHeight, CallbackInfo ci) {
        if (!RTConfigMenuSkinRenderer.skinningServerEntryIcon) return;
        if (width == 32 && height == 32 && textureWidth >= 128.0F && textureHeight >= 128.0F) {
            ci.cancel();
            return;
        }
        if (width == 32 && height == 32 && textureWidth <= 32.5F && textureHeight <= 32.5F) {
            ci.cancel();
            RTConfigMenuSkinRenderer.skinningServerEntryIcon = false;
            try {
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                GlStateManager.enableBlend();
                GlStateManager.enableAlpha();
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
                Gui.drawModalRectWithCustomSizedTexture(x + 3, y + 3, 0.0F, 0.0F, 26, 26, 26.0F, 26.0F);
            } finally {
                RTConfigMenuSkinRenderer.skinningServerEntryIcon = true;
            }
        }
    }

    @Inject(method = "drawScaledCustomSizeModalRect(IIFFIIIIFF)V", at = @At("HEAD"), cancellable = true, require = 0)
    private static void rtconfig$suppressScaledHoverArrows(int x, int y, float u, float v, int uWidth, int vHeight,
                                                           int width, int height, float textureWidth, float textureHeight, CallbackInfo ci) {
        if (!RTConfigMenuSkinRenderer.skinningServerEntryIcon) return;
        if (width == 32 && height == 32 && textureWidth >= 128.0F && textureHeight >= 128.0F) {
            ci.cancel();
        }
    }
}
//#endif
