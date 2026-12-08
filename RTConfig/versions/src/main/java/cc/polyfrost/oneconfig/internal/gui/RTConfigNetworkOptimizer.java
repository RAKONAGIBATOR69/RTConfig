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
            return;
        }

        if (RTConfigOptimizationConfig.clientPingOptimizationEnabled && !optimizedChannel) {
            try {
                NetHandlerPlayClient net = mc.getNetHandler();
                NetworkManager netManager = null;
                for (Field f : net.getClass().getDeclaredFields()) {
                    if (NetworkManager.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        netManager = (NetworkManager) f.get(net);
                        break;
                    }
                }
                if (netManager != null) {
                    // Access channel via reflection to set TCP_NODELAY
                    for (Field f : netManager.getClass().getDeclaredFields()) {
                        if (io.netty.channel.Channel.class.isAssignableFrom(f.getType())) {
                            f.setAccessible(true);
                            io.netty.channel.Channel ch = (io.netty.channel.Channel) f.get(netManager);
                            if (ch != null && ch.config() != null) {
                                try {
                                    ch.config().setOption(io.netty.channel.ChannelOption.TCP_NODELAY, true);
                                    ch.config().setOption(io.netty.channel.ChannelOption.SO_KEEPALIVE, true);
                                    optimizedChannel = true;
                                } catch (Throwable ignored) {
                                }
                            }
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
