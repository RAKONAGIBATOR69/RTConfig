package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigOverlayRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiPlayerTabOverlay.class)
public class GuiPlayerTabOverlayMixin {
    @Shadow
    @Final
    private Minecraft mc;

    @Inject(method = "renderPlayerlist", at = @At("HEAD"))
    private void rtconfig$onRenderPlayerlistHead(int width, Scoreboard scoreboardIn, ScoreObjective scoreObjectiveIn, CallbackInfo ci) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        float scale = cfg.enabled ? RTConfigInterfaceConfig.tabScale : 1.0f;
        RTConfigOverlayRenderer.beginScaledFontContext(scale);
        RTConfigOverlayRenderer.drawTabSelfPingBadge(width);
    }

    @Inject(method = "renderPlayerlist", at = @At("RETURN"))
    private void rtconfig$onRenderPlayerlistReturn(int width, Scoreboard scoreboardIn, ScoreObjective scoreObjectiveIn, CallbackInfo ci) {
        RTConfigOverlayRenderer.endScaledFontContext();
    }

    @Redirect(
            method = "renderPlayerlist",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;drawRect(IIIII)V"),
            require = 0
    )
    private void rtconfig$redirectTabRectBase(int left, int top, int right, int bottom, int color) {
        rtconfig$redirectTabRect(left, top, right, bottom, color);
    }

    @Redirect(
            method = "renderPlayerlist",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiPlayerTabOverlay;drawRect(IIIII)V"),
            require = 0
    )
    private void rtconfig$redirectTabRectSub(int left, int top, int right, int bottom, int color) {
        rtconfig$redirectTabRect(left, top, right, bottom, color);
    }

    @Unique
    private void rtconfig$redirectTabRect(int left, int top, int right, int bottom, int color) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled) {
            Gui.drawRect(left, top, right, bottom, color);
            return;
        }

        if (RTConfigInterfaceConfig.tabCustomBgColorEnabled && RTConfigInterfaceConfig.tabCustomBgColor != null) {
            int custom = RTConfigInterfaceConfig.tabCustomBgColor.getRGB();
            if (color == Integer.MIN_VALUE) {
                Gui.drawRect(left, top, right, bottom, custom);
            } else {
                int ca = Math.max(8, Math.min(60, ((custom >>> 24) & 0xFF) / 3));
                Gui.drawRect(left, top, right, bottom, (ca << 24) | 0x00FFFFFF);
            }
            return;
        }

        int style = RTConfigInterfaceConfig.tabBackgroundStyle;
        if (style == 0) {
            Gui.drawRect(left, top, right, bottom, color);
            return;
        }

        if (style == 1) {
            // None (Clear): suppress gray outer container, header/footer container, and row boxes
            return;
        }

        // Outer backdrop containers in MC 1.8.9 GuiPlayerTabOverlay use Integer.MIN_VALUE (0x80000000)
        if (color == Integer.MIN_VALUE) {
            RTConfigOverlayRenderer.drawStyledBackdrop(
                    left,
                    top,
                    right,
                    bottom,
                    style,
                    RTConfigInterfaceConfig.tabBgOpacity,
                    1.0f
            );
        } else {
            // Individual player row box (0x20FFFFFF): keep very subtle over styled backdrop
            int op = Math.max(6, Math.min(24, RTConfigInterfaceConfig.tabBgOpacity / 5));
            Gui.drawRect(left, top, right, bottom, (op << 24) | 0x00FFFFFF);
        }
    }

    @Redirect(
            method = "renderPlayerlist",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"),
            require = 0
    )
    private int rtconfig$redirectTabStringWithShadow(FontRenderer fr, String text, float x, float y, int color) {
        return rtconfig$drawStyledTabString(fr, text, x, y, color);
    }

    @Redirect(
            method = "drawScoreboardValues",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"),
            require = 0
    )
    private int rtconfig$redirectTabScoreString(FontRenderer fr, String text, float x, float y, int color) {
        return rtconfig$drawStyledTabString(fr, text, x, y, color);
    }

    @Unique
    private int rtconfig$drawStyledTabString(FontRenderer fr, String text, float x, float y, int color) {
        if (fr == null || text == null) return 0;
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled) {
            return fr.drawStringWithShadow(text, x, y, color);
        }

        String outText = text;
        int outColor = color;
        if (RTConfigInterfaceConfig.tabTextColorEnabled && RTConfigInterfaceConfig.tabTextColor != null) {
            String stripped = EnumChatFormatting.getTextWithoutFormattingCodes(text);
            if (stripped != null && !stripped.isEmpty()) {
                outText = stripped;
            }
            outColor = RTConfigInterfaceConfig.tabTextColor.getRGB();
        }

        int mode = RTConfigInterfaceConfig.tabFontOutlineMode;
        if (mode == 1) {
            return fr.drawString(outText, x, y, outColor, false);
        }
        if (mode == 2 || mode == 3) {
            OneColor ol = RTConfigInterfaceConfig.tabFontOutlineColor;
            int olCol = ol != null ? ol.getRGB() : 0xDC0C0A0E;
            if (mode == 3) {
                int glowAlpha = Math.max(40, Math.min(130, ((olCol >>> 24) & 0xFF) / 2));
                int glowCol = (glowAlpha << 24) | (olCol & 0x00FFFFFF);
                fr.drawString(EnumChatFormatting.getTextWithoutFormattingCodes(outText), x - 1.2f, y, glowCol, false);
                fr.drawString(EnumChatFormatting.getTextWithoutFormattingCodes(outText), x + 1.2f, y, glowCol, false);
                fr.drawString(EnumChatFormatting.getTextWithoutFormattingCodes(outText), x, y - 1.2f, glowCol, false);
                fr.drawString(EnumChatFormatting.getTextWithoutFormattingCodes(outText), x, y + 1.2f, glowCol, false);
            }
            String cleanOutline = EnumChatFormatting.getTextWithoutFormattingCodes(outText);
            fr.drawString(cleanOutline, x - 0.8f, y, olCol, false);
            fr.drawString(cleanOutline, x + 0.8f, y, olCol, false);
            fr.drawString(cleanOutline, x, y - 0.8f, olCol, false);
            fr.drawString(cleanOutline, x, y + 0.8f, olCol, false);
            return fr.drawString(outText, x, y, outColor, false);
        }
        return fr.drawStringWithShadow(outText, x, y, outColor);
    }

    @Inject(method = "drawPing", at = @At("HEAD"), cancellable = true)
    private void rtconfig$drawNumericPing(int columnWidth, int baseX, int rowY, NetworkPlayerInfo playerInfo, CallbackInfo ci) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.tabNumericPing || playerInfo == null || mc == null || mc.fontRendererObj == null) {
            return;
        }

        int ping = Math.max(0, playerInfo.getResponseTime());
        String pingText = ping + "ms";
        FontRenderer fr = mc.fontRendererObj;
        float scale = 0.78f;
        float textW = fr.getStringWidth(pingText) * scale;
        float drawX = (baseX + columnWidth) - textW - 1.5f;
        float drawY = rowY + 1.0f;
        int color = RTConfigOverlayRenderer.getPingColor(ping);

        GlStateManager.pushMatrix();
        GlStateManager.translate(drawX, drawY, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        fr.drawString(pingText, 0.0F, 0.0F, color, RTConfigInterfaceConfig.tabPingShadow);
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        ci.cancel();
    }
}
