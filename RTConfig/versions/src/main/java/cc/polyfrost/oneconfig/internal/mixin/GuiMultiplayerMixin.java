package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.RTConfigFavoritesManager;
import cc.polyfrost.oneconfig.internal.gui.IRtFavoriteSortableScreen;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ServerListEntryNormal;
import net.minecraft.client.gui.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(GuiMultiplayer.class)
public abstract class GuiMultiplayerMixin implements IRtFavoriteSortableScreen {
    @Shadow
    private ServerList savedServerList;

    @Shadow
    private ServerSelectionList serverListSelector;

    @Shadow
    public abstract void selectServer(int index);

    @Inject(method = "createButtons", at = @At("TAIL"), require = 0)
    private void rtconfig$layoutMultiplayerButtons(CallbackInfo ci) {
        GuiScreen self = (GuiScreen) (Object) this;
        if (RTConfigMenuSkinRenderer.shouldSkinScreen(self)) {
            RTConfigMenuSkinRenderer.layoutMultiplayerButtons(((GuiScreenAccessor) self).getButtonList(), self.width, self.height);
        }
    }

    @Inject(method = "drawScreen", at = @At("HEAD"), require = 0)
    private void rtconfig$beginSuppressVanillaTitle(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        RTConfigMenuSkinRenderer.suppressVanillaTitleDraw = RTConfigMenuSkinRenderer.shouldSkinScreen((GuiScreen) (Object) this);
    }

    @Inject(method = "drawScreen", at = @At("RETURN"), require = 0)
    private void rtconfig$endSuppressVanillaTitle(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        RTConfigMenuSkinRenderer.suppressVanillaTitleDraw = false;
    }

    @Redirect(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Gui;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"
            ),
            require = 0
    )
    private void rtconfig$suppressVanillaTitleSuper(net.minecraft.client.gui.Gui instance, FontRenderer fontRenderer, String text, int x, int y, int color) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            instance.drawCenteredString(fontRenderer, text, x, y, color);
        }
    }

    @Redirect(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiMultiplayer;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"
            ),
            require = 0
    )
    private void rtconfig$suppressVanillaTitleSelf(GuiMultiplayer instance, FontRenderer fontRenderer, String text, int x, int y, int color) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            instance.drawCenteredString(fontRenderer, text, x, y, color);
        }
    }

    @Override
    public String rtconfig$getEntryFavoriteKey(int index) {
        if (this.serverListSelector == null || index < 0) {
            return null;
        }
        try {
            GuiListExtended.IGuiListEntry entry = this.serverListSelector.getListEntry(index);
            if (entry instanceof ServerListEntryNormal) {
                ServerData sd = ((ServerListEntryNormal) entry).getServerData();
                return sd != null ? sd.serverIP : null;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @Override
    public void rtconfig$resortFavorites(String focusKey) {
        if (this.savedServerList == null || this.serverListSelector == null) return;
        int prevSel = this.serverListSelector.func_148193_k();
        String prevIp = null;
        if (prevSel >= 0 && prevSel < this.savedServerList.countServers()) {
            ServerData prevSd = this.savedServerList.getServerData(prevSel);
            if (prevSd != null) {
                prevIp = prevSd.serverIP;
            }
        }
        List<ServerData> servers = ((ServerListAccessor) this.savedServerList).getServers();
        RTConfigFavoritesManager.sortServers(servers);
        try {
            java.lang.reflect.Method m = this.serverListSelector.getClass().getMethod("func_148195_a", ServerList.class);
            m.setAccessible(true);
            m.invoke(this.serverListSelector, this.savedServerList);
        } catch (Throwable t1) {
            try {
                java.lang.reflect.Method m = this.serverListSelector.getClass().getMethod("updateOnlineServers", ServerList.class);
                m.setAccessible(true);
                m.invoke(this.serverListSelector, this.savedServerList);
            } catch (Throwable ignored) {
            }
        }

        int newSel = -1;
        if (prevIp != null) {
            String target = RTConfigFavoritesManager.normalizeServerKey(prevIp);
            for (int i = 0; i < this.savedServerList.countServers(); i++) {
                ServerData sd = this.savedServerList.getServerData(i);
                if (sd != null && RTConfigFavoritesManager.normalizeServerKey(sd.serverIP).equals(target)) {
                    newSel = i;
                    break;
                }
            }
        }
        this.selectServer(newSel);
    }
}
//#endif
