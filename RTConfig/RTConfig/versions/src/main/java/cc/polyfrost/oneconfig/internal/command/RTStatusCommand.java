package cc.polyfrost.oneconfig.internal.command;

import cc.polyfrost.oneconfig.internal.RTConfigTweaks;
import cc.polyfrost.oneconfig.libs.universal.ChatColor;
import cc.polyfrost.oneconfig.libs.universal.UChat;
import cc.polyfrost.oneconfig.utils.commands.annotations.Command;
import cc.polyfrost.oneconfig.utils.commands.annotations.Main;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;

/**
 * Displays RTConfig client telemetry (FPS, CPS, Ping, Server, Session Time).
 */
@Command(value = "rtstatus", aliases = {"rtping"}, description = "Shows current RTConfig session status")
public class RTStatusCommand {

    @Main(description = "Displays FPS, CPS, Ping, Server and Session duration")
    private void main() {
        Minecraft mc = Minecraft.getMinecraft();
        int fps = Minecraft.getDebugFPS();
        int lmb = RTConfigTweaks.INSTANCE.getLeftCps();
        int rmb = RTConfigTweaks.INSTANCE.getRightCps();

        int ping = -1;
        if (mc != null && mc.thePlayer != null) {
            NetHandlerPlayClient netHandler = mc.getNetHandler();
            if (netHandler != null) {
                NetworkPlayerInfo info = netHandler.getPlayerInfo(mc.thePlayer.getUniqueID());
                if (info != null) {
                    ping = info.getResponseTime();
                }
            }
        }

        String server = "Singleplayer";
        if (mc != null) {
            ServerData serverData = mc.getCurrentServerData();
            if (serverData != null && serverData.serverIP != null && !serverData.serverIP.isEmpty()) {
                server = serverData.serverIP;
            }
        }

        String session = RTConfigTweaks.formatDuration(System.currentTimeMillis() - RTConfigTweaks.INSTANCE.getSessionStartMs());
        String pingText = ping >= 0 ? (ping + "ms") : "N/A";

        UChat.chat(ChatColor.DARK_RED + "[RTConfig] " + ChatColor.WHITE
                + "FPS: " + ChatColor.RED + fps
                + ChatColor.GRAY + " | "
                + ChatColor.WHITE + "CPS: " + ChatColor.RED + lmb + "/" + rmb
                + ChatColor.GRAY + " | "
                + ChatColor.WHITE + "Ping: " + ChatColor.RED + pingText
                + ChatColor.GRAY + " | "
                + ChatColor.WHITE + "Server: " + ChatColor.RED + server
                + ChatColor.GRAY + " | "
                + ChatColor.WHITE + "Session: " + ChatColor.RED + session);
    }
}
