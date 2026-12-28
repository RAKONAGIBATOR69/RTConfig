package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.RTConfigFavoritesManager;
import cc.polyfrost.oneconfig.internal.RTConfigProxyManager;
import cc.polyfrost.oneconfig.internal.RTConfigVersionManager;
import cc.polyfrost.oneconfig.internal.gui.IRtFavoriteSortableScreen;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import cc.polyfrost.oneconfig.internal.gui.RTConfigProxyGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigVersionGui;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ServerListEntryNormal;
import net.minecraft.client.gui.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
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

    @Unique
    private static final int RTCONFIG_BTN_PROXY = 9201;
    @Unique
    private static final int RTCONFIG_BTN_VERSION = 9202;

    @Inject(method = "createButtons", at = @At("TAIL"), require = 0)
    private void rtconfig$layoutMultiplayerButtons(CallbackInfo ci) {
        GuiScreen self = (GuiScreen) (Object) this;
        List<GuiButton> buttons = ((GuiScreenAccessor) self).getButtonList();
        if (RTConfigMenuSkinRenderer.shouldSkinScreen(self)) {
            RTConfigMenuSkinRenderer.layoutMultiplayerButtons(buttons, self.width, self.height);
        }
        buttons.removeIf(b -> b != null && (b.id == RTCONFIG_BTN_PROXY || b.id == RTCONFIG_BTN_VERSION));
        boolean ru = RTConfigI18n.isRussian();
        int btnH = 18;
        int btnY = 6;
        int verW = 76;
        int proxyW = 72;
        int rightPad = 8;
        if (RTConfigMenuSkinRenderer.shouldSkinScreen(self) && cc.polyfrost.oneconfig.internal.theme.RTConfigTheme.isDarkMonoTheme()) {
            float[] rect = RTConfigMenuSkinRenderer.computeGlassFrameRect(self, self.width, self.height);
            int addW = Math.min(118, Math.max(82, Math.round(rect[2] * 0.28f)));
            int addX = Math.round(rect[0] + rect[2] - addW);
            float headerRight = rect[0] + 126f;
            float avail = addX - 8f - headerRight;
            if (avail >= 110f) {
                btnY = 17;
                rightPad = Math.max(8, self.width - addX + 6);
                verW = Math.min(66, Math.max(52, Math.round((avail - 5f) * 0.51f)));
                proxyW = Math.min(64, Math.max(50, Math.round((avail - 5f) * 0.49f)));
            } else {
                btnH = 13;
                btnY = 2;
                rightPad = Math.max(6, self.width - Math.round(rect[0] + rect[2]));
                verW = 60;
                proxyW = 58;
            }
        }
        buttons.add(new GuiButton(RTCONFIG_BTN_VERSION, self.width - rightPad - verW, btnY, verW, btnH,
                RTConfigVersionManager.getShortButtonLabel(ru)));
        buttons.add(new GuiButton(RTCONFIG_BTN_PROXY, self.width - rightPad - verW - 5 - proxyW, btnY, proxyW, btnH,
                RTConfigProxyManager.getShortButtonLabel(ru)));
        this.rtconfig$resortFavorites(null);
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$handleUtilityButtons(GuiButton button, CallbackInfo ci) {
        if (button == null) return;
        GuiScreen self = (GuiScreen) (Object) this;
        if (button.id == RTCONFIG_BTN_PROXY) {
            Minecraft.getMinecraft().displayGuiScreen(new RTConfigProxyGui(self));
            ci.cancel();
        } else if (button.id == RTCONFIG_BTN_VERSION) {
            Minecraft.getMinecraft().displayGuiScreen(new RTConfigVersionGui(self));
            ci.cancel();
        }
    }

    @Inject(method = "drawScreen", at = @At("HEAD"), require = 0)
    private void rtconfig$beginSuppressVanillaTitle(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        GuiScreen self = (GuiScreen) (Object) this;
        RTConfigMenuSkinRenderer.suppressVanillaTitleDraw = RTConfigMenuSkinRenderer.shouldSkinScreen(self);
        boolean ru = RTConfigI18n.isRussian();
        List<GuiButton> buttons = ((GuiScreenAccessor) self).getButtonList();
        for (GuiButton b : buttons) {
            if (b == null) continue;
            if (b.id == RTCONFIG_BTN_PROXY) {
                b.displayString = RTConfigProxyManager.getShortButtonLabel(ru);
            } else if (b.id == RTCONFIG_BTN_VERSION) {
                b.displayString = RTConfigVersionManager.getShortButtonLabel(ru);
            }
        }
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

    @Inject(method = "keyTyped", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$handleKeyboardServerReorder(char typedChar, int keyCode, CallbackInfo ci) {
        if (this.serverListSelector == null || this.savedServerList == null) return;
        int sel = this.serverListSelector.func_148193_k();
        if (sel < 0 || sel >= this.savedServerList.countServers()) return;

        boolean modHeld = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT)
                || Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);
        if ((modHeld && keyCode == Keyboard.KEY_UP) || keyCode == Keyboard.KEY_W) {
            this.rtconfig$moveEntry(sel, -1);
            ci.cancel();
        } else if ((modHeld && keyCode == Keyboard.KEY_DOWN) || keyCode == Keyboard.KEY_S) {
            this.rtconfig$moveEntry(sel, 1);
            ci.cancel();
        }
    }

    @Unique
    private void rtconfig$syncSelectorList() {
        if (this.serverListSelector == null || this.savedServerList == null) return;
        try {
            this.serverListSelector.func_148195_a(this.savedServerList);
        } catch (Throwable t) {
            try {
                java.lang.reflect.Method m = this.serverListSelector.getClass().getMethod("updateOnlineServers", ServerList.class);
                m.setAccessible(true);
                m.invoke(this.serverListSelector, this.savedServerList);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public int rtconfig$getEntryCount() {
        return this.savedServerList != null ? this.savedServerList.countServers() : 0;
    }

    @Override
    public void rtconfig$moveEntry(int index, int delta) {
        if (this.savedServerList == null || this.serverListSelector == null || delta == 0) return;
        int count = this.savedServerList.countServers();
        int target = index + delta;
        if (index < 0 || index >= count || target < 0 || target >= count) return;
        this.savedServerList.swapServers(index, target);
        this.savedServerList.saveServerList();
        rtconfig$syncSelectorList();
        this.selectServer(target);
        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(delta < 0 ? 1.10f : 0.96f);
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
        String focusIp = null;
        if (focusKey != null && !focusKey.trim().isEmpty()) {
            focusIp = focusKey;
        } else if (prevSel >= 0 && prevSel < this.savedServerList.countServers()) {
            ServerData prevSd = this.savedServerList.getServerData(prevSel);
            if (prevSd != null) {
                focusIp = prevSd.serverIP;
            }
        }
        RTConfigFavoritesManager.sortAndSaveServerList(this.savedServerList);
        rtconfig$syncSelectorList();

        int newSel = -1;
        if (focusIp != null) {
            String target = RTConfigFavoritesManager.normalizeServerKey(focusIp);
            for (int i = 0; i < this.savedServerList.countServers(); i++) {
                ServerData sd = this.savedServerList.getServerData(i);
                if (sd != null && RTConfigFavoritesManager.normalizeServerKey(sd.serverIP).equals(target)) {
                    newSel = i;
                    break;
                }
            }
        }
        this.selectServer(newSel);
        if (focusKey != null && RTConfigFavoritesManager.isFavoriteServer(focusKey)) {
            this.serverListSelector.scrollBy(-100000);
        }
    }
}
//#endif
