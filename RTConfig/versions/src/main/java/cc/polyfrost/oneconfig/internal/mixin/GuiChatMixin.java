package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.gui.IRtChatAccess;
import cc.polyfrost.oneconfig.internal.gui.RTConfigOverlayRenderer;
import cc.polyfrost.oneconfig.internal.gui.RTConfigSmartChat;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.utils.Notifications;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiChat.class)
public class GuiChatMixin extends GuiScreen {
    @Shadow
    protected GuiTextField inputField;

    @Unique
    private boolean rtconfig$chatGuiPushed = false;
    @Unique
    private long rtconfig$lastClickMs = 0L;
    @Unique
    private int rtconfig$lastClickX = -1000;
    @Unique
    private int rtconfig$lastClickY = -1000;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void rtconfig$onInitGui(CallbackInfo ci) {
        RTConfigSmartChat.onChatOpen();
    }

    @Inject(method = "onGuiClosed", at = @At("HEAD"))
    private void rtconfig$onGuiClosed(CallbackInfo ci) {
        RTConfigSmartChat.reset();
    }

    @Inject(method = "updateScreen", at = @At("TAIL"))
    private void rtconfig$onUpdateScreen(CallbackInfo ci) {
        if (this.inputField != null) {
            RTConfigSmartChat.updateSuggestions(this.inputField.getText(), this.inputField.getCursorPosition());
        }
    }

    @Inject(method = "keyTyped", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onKeyTyped(char typedChar, int keyCode, CallbackInfo ci) {
        if (this.inputField != null) {
            if (RTConfigSmartChat.handleKeyTyped(this.inputField, typedChar, keyCode)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "handleMouseInput", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$onHandleMouseInput(CallbackInfo ci) {
        int wheel = org.lwjgl.input.Mouse.getEventDWheel();
        if (wheel != 0 && RTConfigSmartChat.handleMouseInput(0, 0, wheel)) {
            ci.cancel();
        }
    }

    @Inject(method = "onAutocompleteResponse", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$onAutocompleteResponse(String[] responses, CallbackInfo ci) {
        if (RTConfigSmartChat.consumeServerTab(responses)) {
            ci.cancel();
        }
    }

    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void rtconfig$onDrawScreenHead(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        rtconfig$chatGuiPushed = false;
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.animatedChat) return;

        float eased = RTConfigOverlayRenderer.updateAndGetChatProgress(true);
        float animDy = (1f - eased) * Math.min(18f, RTConfigInterfaceConfig.chatSlideOffsetPx);
        if (Math.abs(animDy) > 0.05f) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(0f, animDy, 0f);
            rtconfig$chatGuiPushed = true;
        }
    }

    @Inject(method = "drawScreen", at = @At("RETURN"))
    private void rtconfig$onDrawScreenReturn(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (this.inputField != null && RTConfigSmartChat.isCursorAtEnd(this.inputField)) {
            String ghost = RTConfigSmartChat.getGhostCompletion(this.inputField.getText(), this.inputField.getCursorPosition());
            if (ghost != null && !ghost.isEmpty()) {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.fontRendererObj != null) {
                    int baseX = this.inputField.getEnableBackgroundDrawing() ? (this.inputField.xPosition + 4) : this.inputField.xPosition;
                    int cursorPad = Math.max(5, mc.fontRendererObj.getStringWidth("_") + 1);
                    int x = baseX + mc.fontRendererObj.getStringWidth(this.inputField.getText()) + cursorPad;
                    int y = this.inputField.getEnableBackgroundDrawing()
                            ? (this.inputField.yPosition + (this.inputField.height - 8) / 2)
                            : this.inputField.yPosition;
                    mc.fontRendererObj.drawStringWithShadow(ghost, x, y, 0x6E8D99AE);
                }
            }
        }

        if (rtconfig$chatGuiPushed) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
            rtconfig$chatGuiPushed = false;
        }

        if (this.inputField != null) {
            RTConfigSmartChat.renderPopup(this.inputField, mouseX, mouseY);
        }
    }

    @Redirect(
            method = "drawScreen",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiChat;drawRect(IIIII)V"),
            require = 0
    )
    private void rtconfig$redirectInputBarSelf(int left, int top, int right, int bottom, int color) {
        rtconfig$drawStyledInputBar(left, top, right, bottom, color);
    }

    @Redirect(
            method = "drawScreen",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;drawRect(IIIII)V"),
            require = 0
    )
    private void rtconfig$redirectInputBarSuper(int left, int top, int right, int bottom, int color) {
        rtconfig$drawStyledInputBar(left, top, right, bottom, color);
    }

    @Unique
    private static void rtconfig$drawStyledInputBar(int left, int top, int right, int bottom, int color) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        int style = cfg.enabled ? RTConfigInterfaceConfig.chatBackgroundStyle : 0;
        if (style == 0) {
            Gui.drawRect(left, top, right, bottom, color);
        } else if (style == 1) {
            Gui.drawRect(left, bottom - 1, right, bottom, 0x55FFFFFF);
        } else {
            RTConfigOverlayRenderer.drawStyledBackdrop(left, top, right, bottom, style, RTConfigInterfaceConfig.chatBgOpacity, 1.0f);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onMouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (this.inputField != null && RTConfigSmartChat.onMouseClicked(this.inputField, mouseX, mouseY, mouseButton)) {
            ci.cancel();
            return;
        }

        if (mouseButton != 0) return;
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.chatDoubleClickCopy) return;

        long now = System.currentTimeMillis();
        int dx = mouseX - rtconfig$lastClickX;
        int dy = mouseY - rtconfig$lastClickY;
        boolean isDouble = (now - rtconfig$lastClickMs <= 380L) && (dx * dx + dy * dy <= 36);

        rtconfig$lastClickMs = now;
        rtconfig$lastClickX = mouseX;
        rtconfig$lastClickY = mouseY;

        if (!isDouble) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.ingameGUI == null) return;
        GuiNewChat chatGui = mc.ingameGUI.getChatGUI();
        if (!(chatGui instanceof IRtChatAccess)) return;

        String clean = ((IRtChatAccess) chatGui).rtconfig$getCleanMessageAtGuiPos(mouseX, mouseY);
        if (clean == null || clean.isEmpty()) return;

        GuiScreen.setClipboardString(clean);
        String preview = clean.length() > 54 ? clean.substring(0, 51) + "..." : clean;
        Notifications.INSTANCE.send(
                RTConfigI18n.isRussian() ? "Скопировано в буфер" : "Copied Chat Message",
                preview
        );
        ci.cancel();
    }
}
