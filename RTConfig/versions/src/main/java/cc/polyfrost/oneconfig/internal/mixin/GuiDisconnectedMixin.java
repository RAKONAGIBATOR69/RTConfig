package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.RTConfigReconnectManager;
import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(GuiDisconnected.class)
public class GuiDisconnectedMixin extends GuiScreen {
    @Shadow
    private GuiScreen parentScreen;
    @Shadow
    private List<String> multilineMessage;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void rtconfig$onDisconnectedInit(GuiScreen screen, String reasonLocalizationKey, net.minecraft.util.IChatComponent chatComp, CallbackInfo ci) {
        ServerData current = Minecraft.getMinecraft().getCurrentServerData();
        RTConfigReconnectManager.beginDisconnectSession(current);
    }

    @Inject(method = "initGui", at = @At("TAIL"))
    private void rtconfig$onInitGuiTail(CallbackInfo ci) {
        RTConfigTweaksConfig cfg = RTConfigTweaksConfig.getInstance();
        if (!cfg.enabled) return;

        int centerX = this.width / 2;
        int startY = this.height / 2 + 50;
        if (this.multilineMessage != null) {
            startY = Math.min(this.height - 40, this.height / 2 + this.multilineMessage.size() * 5 + 24);
        }

        if (RTConfigTweaksConfig.reconnectButtonEnabled) {
            this.buttonList.add(new GuiButton(9101, centerX - 100, startY, 200, 20, RTConfigI18n.isRussian() ? "Переподключиться" : "Reconnect"));
            startY += 24;
        }

        if (RTConfigReconnectManager.getLastServer() != null && RTConfigTweaksConfig.autoReconnectEnabled) {
            boolean paused = RTConfigReconnectManager.isPaused();
            String autoTxt = RTConfigI18n.isRussian() ? (paused ? "Авто-реконнект: Пауза" : "Авто-реконнект: ВКЛ") : (paused ? "Auto-Reconnect: Paused" : "Auto-Reconnect: ON");
            this.buttonList.add(new GuiButton(9102, centerX - 100, startY, 200, 20, autoTxt));
            startY += 24;
        }

        for (GuiButton b : this.buttonList) {
            if (b.id == 0) {
                b.yPosition = startY;
                break;
            }
        }
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onActionPerformed(GuiButton button, CallbackInfo ci) {
        if (button.id == 9101) {
            RTConfigReconnectManager.reconnectNow(this.parentScreen);
            ci.cancel();
        } else if (button.id == 9102) {
            RTConfigReconnectManager.togglePaused();
            button.displayString = RTConfigI18n.isRussian() ? (RTConfigReconnectManager.isPaused() ? "Авто-реконнект: Пауза" : "Авто-реконнект: ВКЛ") : (RTConfigReconnectManager.isPaused() ? "Auto-Reconnect: Paused" : "Auto-Reconnect: ON");
            ci.cancel();
        } else if (button.id == 0) {
            RTConfigReconnectManager.cancelSession();
        }
    }

    @Inject(method = "updateScreen", at = @At("TAIL"))
    private void rtconfig$onUpdateScreen(CallbackInfo ci) {
        RTConfigReconnectManager.checkAutoReconnect(this.parentScreen);
    }

    @Inject(method = "onGuiClosed", at = @At("HEAD"))
    private void rtconfig$onGuiClosed(CallbackInfo ci) {
        if (!(Minecraft.getMinecraft().currentScreen instanceof net.minecraft.client.multiplayer.GuiConnecting)) {
            RTConfigReconnectManager.cancelSession();
        }
    }

    @Inject(method = "drawScreen", at = @At("TAIL"))
    private void rtconfig$onDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        RTConfigTweaksConfig cfg = RTConfigTweaksConfig.getInstance();
        if (!cfg.enabled || !RTConfigTweaksConfig.autoReconnectEnabled || RTConfigReconnectManager.isPaused()) {
            return;
        }
        float prog = RTConfigReconnectManager.getCountdownProgress();
        if (prog <= 0f) return;

        int centerX = this.width / 2;
        int cardY = 36;
        int cardW = 240;
        int cardH = 26;
        int cardX = centerX - cardW / 2;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper.INSTANCE.drawRoundedRect(vg, cardX, cardY, cardW, cardH, RTConfigTheme.withAlpha(cc.polyfrost.oneconfig.internal.theme.RTConfigThemeAccessor.surface(), 220), 6f);
            NanoVGHelper.INSTANCE.drawHollowRoundRect(vg, cardX, cardY, cardW, cardH, RTConfigTheme.withAlpha(cc.polyfrost.oneconfig.internal.theme.RTConfigThemeAccessor.border(), 180), 6f, 1.2f);

            // Progress fill
            float fillW = cardW * prog;
            NanoVGHelper.INSTANCE.drawRoundedRect(vg, cardX, cardY + cardH - 3, fillW, 3f, RTConfigTheme.accent(), 1.5f);

            String status = RTConfigI18n.isRussian() ? "Автоматическое переподключение..." : "Auto-reconnecting...";
            NanoVGHelper.INSTANCE.drawCenteredText(vg, status, centerX, cardY + cardH * 0.5f - 1, RTConfigTheme.text100(), 9f, Fonts.SEMIBOLD);
        });
    }
}
