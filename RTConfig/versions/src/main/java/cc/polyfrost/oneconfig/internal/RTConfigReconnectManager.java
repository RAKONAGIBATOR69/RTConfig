package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.TickEvent;
import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.eventbus.Subscribe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;

/**
 * RTConfig Auto-Reconnect & Disconnect Screen Manager.
 */
public final class RTConfigReconnectManager {
    public static final RTConfigReconnectManager INSTANCE = new RTConfigReconnectManager();

    private static ServerData lastServer = null;
    private static long disconnectTimestamp = 0L;
    private static int attemptCount = 0;
    private static boolean autoReconnectPaused = false;
    private static long joinedWorldTimestamp = 0L;

    private RTConfigReconnectManager() {
    }

    public static void init() {
        try {
            EventManager.INSTANCE.register(INSTANCE);
        } catch (Throwable ignored) {
        }
    }

    public static void setLastServer(ServerData server) {
        if (server != null) {
            lastServer = server;
            RTConfigMainMenuConfig.lastServerIp = server.serverIP;
            RTConfigMainMenuConfig.lastServerName = server.serverName;
        }
    }

    public static ServerData getLastServer() {
        if (lastServer == null && RTConfigMainMenuConfig.lastServerIp != null && !RTConfigMainMenuConfig.lastServerIp.isEmpty()) {
            lastServer = new ServerData(RTConfigMainMenuConfig.lastServerName != null ? RTConfigMainMenuConfig.lastServerName : "Server", RTConfigMainMenuConfig.lastServerIp, false);
        }
        return lastServer;
    }

    public static void beginDisconnectSession(ServerData server) {
        setLastServer(server);
        disconnectTimestamp = System.currentTimeMillis();
        autoReconnectPaused = false;
    }

    public static void cancelSession() {
        disconnectTimestamp = 0L;
        attemptCount = 0;
        autoReconnectPaused = false;
    }

    public static void togglePaused() {
        autoReconnectPaused = !autoReconnectPaused;
    }

    public static boolean isPaused() {
        return autoReconnectPaused;
    }

    public static void reconnectNow(GuiScreen parent) {
        ServerData target = getLastServer();
        if (target == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        attemptCount++;
        disconnectTimestamp = 0L;
        mc.displayGuiScreen(new GuiConnecting(parent, mc, target));
    }

    @Subscribe
    public void onClientTick(TickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        if (mc.theWorld != null && mc.thePlayer != null) {
            if (joinedWorldTimestamp == 0L) {
                joinedWorldTimestamp = System.currentTimeMillis();
            } else if (System.currentTimeMillis() - joinedWorldTimestamp > 2500L) {
                if (RTConfigTweaksConfig.autoReconnectResetOnJoin && attemptCount > 0) {
                    attemptCount = 0;
                }
            }
        } else {
            joinedWorldTimestamp = 0L;
        }
    }

    public static void checkAutoReconnect(GuiScreen parent) {
        RTConfigTweaksConfig cfg = RTConfigTweaksConfig.getInstance();
        if (!cfg.enabled || !RTConfigTweaksConfig.autoReconnectEnabled || autoReconnectPaused || disconnectTimestamp == 0L) {
            return;
        }
        ServerData target = getLastServer();
        if (target == null) return;

        int maxAttempts = RTConfigTweaksConfig.autoReconnectMaxAttempts;
        if (maxAttempts > 0 && attemptCount >= maxAttempts) return;

        float delaySec = RTConfigTweaksConfig.autoReconnectDelaySec;
        if (RTConfigTweaksConfig.autoReconnectMode == 1) {
            delaySec += Math.min(15f, attemptCount * 2f);
        }

        long elapsed = System.currentTimeMillis() - disconnectTimestamp;
        if (elapsed >= (long) (delaySec * 1000f)) {
            reconnectNow(parent);
        }
    }

    public static float getCountdownProgress() {
        if (disconnectTimestamp == 0L || autoReconnectPaused) return 0f;
        float delaySec = RTConfigTweaksConfig.autoReconnectDelaySec;
        if (RTConfigTweaksConfig.autoReconnectMode == 1) {
            delaySec += Math.min(15f, attemptCount * 2f);
        }
        long elapsed = System.currentTimeMillis() - disconnectTimestamp;
        float progress = 1f - ((float) elapsed / (delaySec * 1000f));
        return Math.max(0f, Math.min(1f, progress));
    }
}
