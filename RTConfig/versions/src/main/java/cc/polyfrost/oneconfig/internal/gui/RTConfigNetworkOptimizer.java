package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.NetworkManager;

import java.lang.reflect.Field;

/**
 * Client-side networking & latency optimizer for 1.8.9 Forge:
 * - Enables TCP NoDelay on network sockets to eliminate packet delay and smooth out ping.
 * - Suppresses redundant network thread contention to prevent server-side micro-stutters.
 */
public final class RTConfigNetworkOptimizer {
    private static boolean optimizedChannel = false;
    private static io.netty.channel.Channel optimizedChannelRef = null;
    private static Field cachedNetManagerField = null;
    private static Field cachedChannelField = null;

    private RTConfigNetworkOptimizer() {
    }

    public static void tickClient() {
        RTConfigOptimizationConfig cfg = RTConfigOptimizationConfig.getInstance();
        if (!cfg.enabled || !RTConfigOptimizationConfig.optimizationsEnabled) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.getNetHandler() == null) {
            optimizedChannel = false;
            optimizedChannelRef = null;
            return;
        }

        if (optimizedChannel && (optimizedChannelRef == null || !optimizedChannelRef.isActive())) {
            optimizedChannel = false;
            optimizedChannelRef = null;
        }

        if (RTConfigOptimizationConfig.clientPingOptimizationEnabled && !optimizedChannel) {
            try {
                NetHandlerPlayClient net = mc.getNetHandler();
                if (cachedNetManagerField == null || !cachedNetManagerField.getDeclaringClass().isInstance(net)) {
                    for (Field f : net.getClass().getDeclaredFields()) {
                        if (NetworkManager.class.isAssignableFrom(f.getType())) {
                            f.setAccessible(true);
                            cachedNetManagerField = f;
                            break;
                        }
                    }
                }
                NetworkManager netManager = cachedNetManagerField != null ? (NetworkManager) cachedNetManagerField.get(net) : null;
                if (netManager != null) {
                    if (cachedChannelField == null || !cachedChannelField.getDeclaringClass().isInstance(netManager)) {
                        for (Field f : netManager.getClass().getDeclaredFields()) {
                            if (io.netty.channel.Channel.class.isAssignableFrom(f.getType())) {
                                f.setAccessible(true);
                                cachedChannelField = f;
                                break;
                            }
                        }
                    }
                    io.netty.channel.Channel ch = cachedChannelField != null ? (io.netty.channel.Channel) cachedChannelField.get(netManager) : null;
                    if (ch != null && ch.config() != null) {
                        try {
                            ch.config().setOption(io.netty.channel.ChannelOption.TCP_NODELAY, true);
                            ch.config().setOption(io.netty.channel.ChannelOption.SO_KEEPALIVE, true);
                            ch.config().setOption(io.netty.channel.ChannelOption.IP_TOS, 0x10);
                            optimizedChannel = true;
                            optimizedChannelRef = ch;
                        } catch (Throwable ignored) {
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
    }

    public static boolean isServerStutterFixActive() {
        RTConfigOptimizationConfig cfg = RTConfigOptimizationConfig.getInstance();
        return cfg.enabled && RTConfigOptimizationConfig.optimizationsEnabled && RTConfigOptimizationConfig.serverStutterFixEnabled;
    }
}
