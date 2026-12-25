package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.RTConfigProxyManager;
import cc.polyfrost.oneconfig.internal.RTConfigReconnectManager;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerAddress;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiConnecting.class)
public class GuiConnectingMixin {
    @Inject(method = "<init>(Lnet/minecraft/client/gui/GuiScreen;Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/multiplayer/ServerData;)V", at = @At("RETURN"))
    private void rtconfig$onConnectingServerData(GuiScreen parent, net.minecraft.client.Minecraft mc, ServerData serverData, CallbackInfo ci) {
        RTConfigReconnectManager.setLastServer(serverData);
        if (serverData != null && serverData.serverIP != null) {
            ServerAddress addr = ServerAddress.fromString(serverData.serverIP);
            if (addr != null) {
                RTConfigProxyManager.setTargetServer(addr.getIP(), addr.getPort());
            }
        }
    }

    @Inject(method = "<init>(Lnet/minecraft/client/gui/GuiScreen;Lnet/minecraft/client/Minecraft;Ljava/lang/String;I)V", at = @At("RETURN"))
    private void rtconfig$onConnectingAddress(GuiScreen parent, net.minecraft.client.Minecraft mc, String host, int port, CallbackInfo ci) {
        RTConfigReconnectManager.setLastServer(new ServerData(host, host + ":" + port, false));
        RTConfigProxyManager.setTargetServer(host, port);
    }
}
