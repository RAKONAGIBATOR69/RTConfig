package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.internal.RTConfigReconnectManager;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiIngameMenu.class)
public abstract class GuiIngameMenuMixin extends GuiScreen {

    @Inject(method = "initGui", at = @At("TAIL"), require = 0)
    private void rtconfig$layoutPauseMenuButtons(CallbackInfo ci) {
        if (this.mc == null) return;
        ServerData activeServer = this.mc.getCurrentServerData();
        if (activeServer != null) {
            RTConfigReconnectManager.setLastServer(activeServer);
        }
        boolean isMultiplayer = !this.mc.isIntegratedServerRunning()
                && (activeServer != null || RTConfigReconnectManager.getLastServer() != null);

        int colX = this.width / 2 - 100;
        int halfW = 97;
        int rightX = colX + 103;
        int baseY = Math.round(Math.max(12f, (this.height / 4.0f) - 18f)) + 30;
        int step = 24;

        GuiButton lanBtn = null;
        for (GuiButton b : this.buttonList) {
            if (b == null) continue;
            switch (b.id) {
                case 4: // Back to Game
                    b.xPosition = colX;
                    b.yPosition = baseY;
                    b.width = 200;
                    b.height = 20;
                    break;
                case 5: // Achievements
                    b.xPosition = colX;
                    b.yPosition = baseY + step;
                    b.width = halfW;
                    b.height = 20;
                    break;
                case 6: // Statistics
                    b.xPosition = rightX;
                    b.yPosition = baseY + step;
                    b.width = halfW;
                    b.height = 20;
                    break;
                case 7: // Share to LAN
                    lanBtn = b;
                    b.xPosition = colX;
                    b.yPosition = baseY + step * 2;
                    b.width = halfW;
                    b.height = 20;
                    break;
                case 0: // Options
                    b.xPosition = colX;
                    b.yPosition = baseY + step * 3;
                    b.width = halfW;
                    b.height = 20;
                    break;
                case 12: // Mod Options
                    b.xPosition = rightX;
                    b.yPosition = baseY + step * 3;
                    b.width = halfW;
                    b.height = 20;
                    break;
                case 1: // Save & Quit / Disconnect
                    b.xPosition = colX;
                    b.yPosition = baseY + step * 4;
                    b.width = 200;
                    b.height = 20;
                    break;
                default:
                    break;
            }
        }

        if (isMultiplayer) {
            if (lanBtn != null) {
                lanBtn.visible = false;
                lanBtn.enabled = false;
            }
            this.buttonList.add(new GuiButton(9103, colX, baseY + step * 2, halfW, 20,
                    RTConfigI18n.isRussian() ? "Переподкл." : "Reconnect"));
        }
        this.buttonList.add(new GuiButton(9104, rightX, baseY + step * 2, halfW, 20, "RTConfig"));
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$handlePauseActions(GuiButton button, CallbackInfo ci) {
        if (button == null) return;
        if (button.id == 9103) {
            ServerData target = this.mc.getCurrentServerData();
            if (target == null) {
                target = RTConfigReconnectManager.getLastServer();
            } else {
                RTConfigReconnectManager.setLastServer(target);
            }
            if (target != null) {
                RTConfigReconnectManager.cancelSession();
                if (this.mc.theWorld != null) {
                    this.mc.theWorld.sendQuittingDisconnectingPacket();
                }
                this.mc.loadWorld(null);
                this.mc.displayGuiScreen(new GuiConnecting(new GuiMultiplayer(new GuiMainMenu()), this.mc, target));
            }
            ci.cancel();
        } else if (button.id == 9104) {
            GuiUtils.displayScreen(OneConfigGui.create());
            ci.cancel();
        }
    }

    @Redirect(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiIngameMenu;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"
            ),
            require = 0
    )
    private void rtconfig$suppressVanillaPauseTitle(GuiIngameMenu instance, FontRenderer fontRenderer,
                                                    String text, int x, int y, int color) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            instance.drawCenteredString(fontRenderer, text, x, y, color);
        }
    }
}
//#endif
