package cc.polyfrost.oneconfig.internal;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelException;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.timeout.ReadTimeoutHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetworkManager;
import net.minecraft.util.MessageDeserializer;
import net.minecraft.util.MessageDeserializer2;
import net.minecraft.util.MessageSerializer;
import net.minecraft.util.MessageSerializer2;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * In-game Proxy Manager for Minecraft 1.8.9.
 * Persists user proxies to OneConfig/rtconfig_proxies.json, supports live TCP ping checks,
 * optional live public proxy list fetching, and pure Netty 4.0 pipeline tunneling.
 */
public final class RTConfigProxyManager {
    public enum ProxyType {
        SOCKS5("SOCKS5"),
        SOCKS4("SOCKS4"),
        HTTP("HTTP");

        public final String label;

        ProxyType(String label) {
            this.label = label;
        }

        public ProxyType next() {
            ProxyType[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    public static final class ProxyEntry {
        public String id = UUID.randomUUID().toString().substring(0, 8);
        public String name = "";
        public ProxyType type = ProxyType.SOCKS5;
        public String host = "";
        public int port = 1080;
        public String username = "";
        public String password = "";
        public int lastPingMs = -1; // -1 untested, -2 failed
        public String source = "Manual";

        public String address() {
            return host + ":" + port;
        }

        public String displayName() {
            if (name != null && !name.trim().isEmpty()) {
                return name.trim();
            }
            return address();
        }
    }

    private static final class Store {
        boolean enabled = false;
        String activeProxyId = "";
        List<ProxyEntry> proxies = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final CopyOnWriteArrayList<ProxyEntry> PROXIES = new CopyOnWriteArrayList<>();
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "RTConfig-Proxy-Worker");
        t.setDaemon(true);
        return t;
    });

    private static volatile boolean initialized = false;
    private static volatile boolean enabled = false;
    private static volatile String activeProxyId = "";
    private static volatile boolean fetchingPublic = false;
    private static volatile String statusMessage = "";
    private static volatile String pendingTargetHost = null;
    private static volatile int pendingTargetPort = 25565;
    private static volatile long pendingTargetTimeMs = 0L;

    private RTConfigProxyManager() {
    }

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;
        load();
    }

    private static File getConfigFile() {
        Minecraft mc = Minecraft.getMinecraft();
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = cc.polyfrost.oneconfig.internal.config.RTConfigDirs.getRootDir(base);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return new File(dir, "rtconfig_proxies.json");
    }

    public static synchronized void load() {
        File file = getConfigFile();
        PROXIES.clear();
        if (!file.exists()) {
            return;
        }
        try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            Store store = GSON.fromJson(reader, Store.class);
            if (store != null) {
                enabled = store.enabled;
                activeProxyId = store.activeProxyId == null ? "" : store.activeProxyId;
                if (store.proxies != null) {
                    for (ProxyEntry e : store.proxies) {
                        if (e == null || e.host == null || e.host.trim().isEmpty()) continue;
                        if (e.type == null) e.type = ProxyType.SOCKS5;
                        if (e.port <= 0 || e.port > 65535) continue;
                        if (e.id == null || e.id.trim().isEmpty()) {
                            e.id = UUID.randomUUID().toString().substring(0, 8);
                        }
                        if (e.source == null || e.source.trim().isEmpty()) {
                            e.source = "Manual";
                        }
                        PROXIES.add(e);
                    }
                }
            }
        } catch (Throwable t) {
            statusMessage = "Load failed: " + t.getMessage();
        }
    }

    public static synchronized void save() {
        try {
            Store store = new Store();
            store.enabled = enabled;
            store.activeProxyId = activeProxyId == null ? "" : activeProxyId;
            store.proxies = new ArrayList<>(PROXIES);
            try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(getConfigFile()), StandardCharsets.UTF_8)) {
                GSON.toJson(store, writer);
            }
        } catch (Throwable ignored) {
        }
    }

    public static List<ProxyEntry> getProxies() {
        init();
        return Collections.unmodifiableList(new ArrayList<>(PROXIES));
    }

    public static boolean isEnabled() {
        init();
        return enabled;
    }

    public static void setEnabled(boolean value) {
        init();
        enabled = value;
        if (enabled && getActiveProxy() == null && !PROXIES.isEmpty()) {
            activeProxyId = PROXIES.get(0).id;
        }
        save();
    }

    public static boolean isActive() {
        init();
        return enabled && getActiveProxy() != null;
    }

    public static ProxyEntry getActiveProxy() {
        init();
        if (activeProxyId == null || activeProxyId.isEmpty()) return null;
        for (ProxyEntry e : PROXIES) {
            if (activeProxyId.equals(e.id)) {
                return e;
            }
        }
        return null;
    }

    public static void selectProxy(String id) {
        init();
        activeProxyId = id == null ? "" : id;
        enabled = !activeProxyId.isEmpty() && getActiveProxy() != null;
        save();
    }

    public static String getActiveProxyId() {
        init();
        return activeProxyId == null ? "" : activeProxyId;
    }

    public static String getStatusMessage() {
        return statusMessage == null ? "" : statusMessage;
    }

    public static boolean isFetchingPublic() {
        return fetchingPublic;
    }

    public static String getShortButtonLabel(boolean ru) {
        ProxyEntry active = isActive() ? getActiveProxy() : null;
        if (active == null) {
            return ru ? "Прокси: ВЫКЛ" : "Proxy: OFF";
        }
        String ping = active.lastPingMs > 0 ? (" " + active.lastPingMs + "ms") : (" " + active.type.label);
        return (ru ? "Прокси:" : "Proxy:") + ping;
    }

    public static void setTargetServer(String host, int port) {
        if (host == null || host.trim().isEmpty()) return;
        pendingTargetHost = host.trim();
        pendingTargetPort = port > 0 && port <= 65535 ? port : 25565;
        pendingTargetTimeMs = System.currentTimeMillis();
    }

    public static ProxyEntry addOrParse(String rawInput, String customName, ProxyType fallbackType, String user, String pass) {
        init();
        ProxyEntry parsed = parseProxyString(rawInput, fallbackType);
        if (parsed == null) return null;
        if (customName != null && !customName.trim().isEmpty()) {
            parsed.name = customName.trim();
        }
        if (user != null && !user.trim().isEmpty()) {
            parsed.username = user.trim();
        }
        if (pass != null && !pass.isEmpty()) {
            parsed.password = pass;
        }
        parsed.source = "Manual";
        PROXIES.add(0, parsed);
        activeProxyId = parsed.id;
        enabled = true;
        save();
        pingProxyAsync(parsed);
        return parsed;
    }

    public static void deleteProxy(String id) {
        init();
        if (id == null) return;
        for (ProxyEntry e : PROXIES) {
            if (id.equals(e.id)) {
                PROXIES.remove(e);
                break;
            }
        }
        if (id.equals(activeProxyId)) {
            activeProxyId = "";
            enabled = false;
        }
        save();
    }

    public static void clearPublicProxies() {
        init();
        List<ProxyEntry> toRemove = new ArrayList<>();
        for (ProxyEntry e : PROXIES) {
            if ("Public".equalsIgnoreCase(e.source) && !e.id.equals(activeProxyId)) {
                toRemove.add(e);
            }
        }
        PROXIES.removeAll(toRemove);
        save();
    }

    /**
     * Parses formats:
     * - host:port
     * - host:port:user:pass
     * - user:pass@host:port
     * - socks5://host:port  (or socks4://, http://)
     */
    public static ProxyEntry parseProxyString(String raw, ProxyType defaultType) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;

        ProxyType type = defaultType != null ? defaultType : ProxyType.SOCKS5;
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.startsWith("socks5://")) {
            type = ProxyType.SOCKS5;
            s = s.substring(9);
        } else if (lower.startsWith("socks4://")) {
            type = ProxyType.SOCKS4;
            s = s.substring(9);
        } else if (lower.startsWith("http://") || lower.startsWith("https://")) {
            type = ProxyType.HTTP;
            s = s.substring(s.indexOf("://") + 3);
        }

        int slash = s.indexOf('/');
        if (slash >= 0) {
            s = s.substring(0, slash);
        }

        String user = "";
        String pass = "";
        String hostPort = s;

        int atIdx = s.lastIndexOf('@');
        if (atIdx > 0) {
            String creds = s.substring(0, atIdx);
            hostPort = s.substring(atIdx + 1);
            int cIdx = creds.indexOf(':');
            if (cIdx >= 0) {
                user = creds.substring(0, cIdx);
                pass = creds.substring(cIdx + 1);
            } else {
                user = creds;
            }
        }

        String[] parts = hostPort.split(":");
        if (parts.length < 2) return null;
        String host = parts[0].trim();
        int port;
        try {
            port = Integer.parseInt(parts[1].trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
        if (host.isEmpty() || port < 1 || port > 65535) return null;

        if (parts.length >= 4 && user.isEmpty()) {
            user = parts[2].trim();
            pass = parts[3];
        }

        ProxyEntry entry = new ProxyEntry();
        entry.type = type;
        entry.host = host;
        entry.port = port;
        entry.username = user;
        entry.password = pass;
        entry.lastPingMs = -1;
        return entry;
    }

    public static void pingProxyAsync(final ProxyEntry entry) {
        if (entry == null) return;
        entry.lastPingMs = 0; // checking
        EXECUTOR.submit(() -> {
            long start = System.currentTimeMillis();
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(entry.host, entry.port), 3200);
                int rtt = (int) Math.max(1L, System.currentTimeMillis() - start);
                entry.lastPingMs = rtt;
            } catch (Throwable ignored) {
                entry.lastPingMs = -2;
            }
            save();
        });
    }

    public static void pingAllAsync() {
        init();
        int checked = 0;
        for (ProxyEntry e : PROXIES) {
            pingProxyAsync(e);
            checked++;
            if (checked >= 25) break;
        }
    }

    private static String[] buildPublicSources(ProxyType reqType) {
        String proto = reqType == ProxyType.HTTP ? "http" : (reqType == ProxyType.SOCKS4 ? "socks4" : "socks5");
        if (reqType == ProxyType.SOCKS5) {
            return new String[]{
                    "https://api.proxyscrape.com/v2/?request=displayproxies&protocol=socks5&timeout=3500&country=all",
                    "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/socks5.txt",
                    "https://raw.githubusercontent.com/monosans/proxy-list/main/proxies/socks5.txt",
                    "https://raw.githubusercontent.com/hookzof/socks5_list/master/proxy.txt"
            };
        } else if (reqType == ProxyType.SOCKS4) {
            return new String[]{
                    "https://api.proxyscrape.com/v2/?request=displayproxies&protocol=socks4&timeout=3500&country=all",
                    "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/socks4.txt",
                    "https://raw.githubusercontent.com/monosans/proxy-list/main/proxies/socks4.txt"
            };
        }
        return new String[]{
                "https://api.proxyscrape.com/v2/?request=displayproxies&protocol=" + proto + "&timeout=3500&country=all",
                "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/http.txt",
                "https://raw.githubusercontent.com/monosans/proxy-list/main/proxies/http.txt"
        };
    }

    /**
     * Fetches a live list of free public proxies across multiple open public sources.
     */
    public static void fetchPublicProxiesAsync(final ProxyType type) {
        init();
        if (fetchingPublic) return;
        fetchingPublic = true;
        final ProxyType reqType = type == null ? ProxyType.SOCKS5 : type;
        statusMessage = "Fetching " + reqType.label + "...";

        EXECUTOR.submit(() -> {
            int added = 0;
            String[] sources = buildPublicSources(reqType);
            try {
                Set<String> existing = new HashSet<>();
                for (ProxyEntry e : PROXIES) {
                    existing.add(e.type.name() + ":" + e.host + ":" + e.port);
                }

                List<ProxyEntry> newlyAdded = new ArrayList<>();
                for (String urlStr : sources) {
                    if (added >= 20) break;
                    HttpURLConnection conn = null;
                    try {
                        URL url = new URL(urlStr);
                        conn = (HttpURLConnection) url.openConnection();
                        conn.setConnectTimeout(5500);
                        conn.setReadTimeout(5500);
                        conn.setRequestProperty("User-Agent", "RTConfig/1.8.9");
                        if (conn.getResponseCode() != 200) {
                            continue;
                        }
                        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = br.readLine()) != null && added < 20) {
                                ProxyEntry parsed = parseProxyString(line, reqType);
                                if (parsed == null) continue;
                                String key = parsed.type.name() + ":" + parsed.host + ":" + parsed.port;
                                if (existing.contains(key)) continue;
                                existing.add(key);
                                parsed.source = "Public";
                                parsed.name = reqType.label + " Public";
                                PROXIES.add(parsed);
                                newlyAdded.add(parsed);
                                added++;
                            }
                        }
                        if (added > 0) break;
                    } catch (Throwable ignored) {
                    } finally {
                        if (conn != null) conn.disconnect();
                    }
                }
                if (added > 0) {
                    save();
                    for (int i = 0; i < Math.min(8, newlyAdded.size()); i++) {
                        pingProxyAsync(newlyAdded.get(i));
                    }
                    statusMessage = "+" + added + " " + reqType.label;
                } else {
                    statusMessage = "No public proxies found";
                }
            } catch (Throwable t) {
                statusMessage = "Fetch failed";
            } finally {
                fetchingPublic = false;
            }
        });
    }

    /**
     * Builds a proxied NetworkManager when a proxy is active, or returns null to use vanilla connect.
     */
    public static NetworkManager createProxiedNetworkManager(InetAddress address, int serverPort) {
        init();
        if (!enabled) return null;
        final ProxyEntry proxy = getActiveProxy();
        if (proxy == null) return null;

        String targetHost;
        int targetPort = serverPort;
        long age = System.currentTimeMillis() - pendingTargetTimeMs;
        if (pendingTargetHost != null && age >= 0 && age < 15000L) {
            targetHost = pendingTargetHost;
            if (pendingTargetPort > 0 && pendingTargetPort <= 65535) {
                targetPort = pendingTargetPort;
            }
        } else if (address != null) {
            targetHost = address.getHostAddress();
        } else {
            return null;
        }
        final String finalHost = targetHost;
        final int finalPort = targetPort;

        final NetworkManager networkManager = new NetworkManager(EnumPacketDirection.CLIENTBOUND);
        new Bootstrap()
                .group(NetworkManager.CLIENT_NIO_EVENTLOOP.getValue())
                .handler(new ChannelInitializer<Channel>() {
                    @Override
                    protected void initChannel(Channel ch) {
                        try {
                            ch.config().setOption(ChannelOption.TCP_NODELAY, Boolean.TRUE);
                        } catch (ChannelException ignored) {
                        }
                        ch.pipeline()
                                .addLast("rtconfig_proxy", new RTConfigProxyHandler(proxy, finalHost, finalPort))
                                .addLast("timeout", new ReadTimeoutHandler(30))
                                .addLast("splitter", new MessageDeserializer2())
                                .addLast("decoder", new MessageDeserializer(EnumPacketDirection.CLIENTBOUND))
                                .addLast("prepender", new MessageSerializer2())
                                .addLast("encoder", new MessageSerializer(EnumPacketDirection.SERVERBOUND))
                                .addLast("packet_handler", networkManager);
                    }
                })
                .channel(NioSocketChannel.class)
                .connect(proxy.host, proxy.port)
                .syncUninterruptibly();
        return networkManager;
    }
}
