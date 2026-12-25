package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.internal.mixin.C00HandshakeAccessor;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.handshake.client.C00Handshake;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * In-game Version Manager for Minecraft 1.8.9 up to 26.3.
 * - If ViaForge / ViaLoadingBase is installed, switches real protocol translation via reflection.
 * - Otherwise applies outgoing C00Handshake protocol override so servers with loose version checks
 *   or multi-version lobbies accept the connection without a client restart.
 */
public final class RTConfigVersionManager {
    public static final int NATIVE_PROTOCOL = 47; // Minecraft 1.8.9

    public static final class VersionEntry {
        public final String name;
        public final int protocol;
        public final String group; // "legacy", "mid", "1.21", "26.x"
        public final boolean nativeVersion;

        public VersionEntry(String name, int protocol, String group, boolean nativeVersion) {
            this.name = name;
            this.protocol = protocol;
            this.group = group;
            this.nativeVersion = nativeVersion;
        }
    }

    private static final class Store {
        boolean overrideEnabled = false;
        int targetProtocol = NATIVE_PROTOCOL;
        String targetName = "1.8.9";
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<VersionEntry> VERSIONS = new ArrayList<>();

    static {
        // 1.7 – 1.12
        VERSIONS.add(new VersionEntry("1.7.10", 5, "legacy", false));
        VERSIONS.add(new VersionEntry("1.8.9", 47, "legacy", true));
        VERSIONS.add(new VersionEntry("1.9.4", 110, "legacy", false));
        VERSIONS.add(new VersionEntry("1.10.2", 210, "legacy", false));
        VERSIONS.add(new VersionEntry("1.11.2", 316, "legacy", false));
        VERSIONS.add(new VersionEntry("1.12.2", 340, "legacy", false));

        // 1.13 – 1.20
        VERSIONS.add(new VersionEntry("1.13.2", 404, "mid", false));
        VERSIONS.add(new VersionEntry("1.14.4", 498, "mid", false));
        VERSIONS.add(new VersionEntry("1.15.2", 578, "mid", false));
        VERSIONS.add(new VersionEntry("1.16.5", 754, "mid", false));
        VERSIONS.add(new VersionEntry("1.17.1", 756, "mid", false));
        VERSIONS.add(new VersionEntry("1.18.2", 758, "mid", false));
        VERSIONS.add(new VersionEntry("1.19.4", 762, "mid", false));
        VERSIONS.add(new VersionEntry("1.20.1", 763, "mid", false));
        VERSIONS.add(new VersionEntry("1.20.4", 765, "mid", false));
        VERSIONS.add(new VersionEntry("1.20.6", 766, "mid", false));

        // 1.21
        VERSIONS.add(new VersionEntry("1.21.1", 767, "1.21", false));
        VERSIONS.add(new VersionEntry("1.21.3", 768, "1.21", false));
        VERSIONS.add(new VersionEntry("1.21.4", 769, "1.21", false));
        VERSIONS.add(new VersionEntry("1.21.5", 770, "1.21", false));
        VERSIONS.add(new VersionEntry("1.21.6", 771, "1.21", false));
        VERSIONS.add(new VersionEntry("1.21.8", 772, "1.21", false));
        VERSIONS.add(new VersionEntry("1.21.10", 773, "1.21", false));
        VERSIONS.add(new VersionEntry("1.21.11", 774, "1.21", false));

        // 26.x
        VERSIONS.add(new VersionEntry("26.1", 775, "26.x", false));
        VERSIONS.add(new VersionEntry("26.2", 776, "26.x", false));
        VERSIONS.add(new VersionEntry("26.3", 777, "26.x", false));
    }

    private static volatile boolean initialized = false;
    private static volatile boolean overrideEnabled = false;
    private static volatile int targetProtocol = NATIVE_PROTOCOL;
    private static volatile String targetName = "1.8.9";
    private static volatile boolean viaForgeDetected = false;
    private static volatile String viaStatus = "";

    private RTConfigVersionManager() {
    }

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;
        detectViaForge();
        load();
        if (viaForgeDetected && overrideEnabled) {
            applyViaForgeProtocol(targetProtocol);
        }
    }

    private static File getConfigFile() {
        Minecraft mc = Minecraft.getMinecraft();
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = cc.polyfrost.oneconfig.internal.config.RTConfigDirs.getRootDir(base);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return new File(dir, "rtconfig_version.json");
    }

    public static synchronized void load() {
        File file = getConfigFile();
        if (!file.exists()) {
            return;
        }
        try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            Store store = GSON.fromJson(reader, Store.class);
            if (store != null) {
                overrideEnabled = store.overrideEnabled && store.targetProtocol != NATIVE_PROTOCOL;
                targetProtocol = store.targetProtocol > 0 ? store.targetProtocol : NATIVE_PROTOCOL;
                targetName = (store.targetName == null || store.targetName.trim().isEmpty())
                        ? findNameByProtocol(targetProtocol)
                        : store.targetName.trim();
            }
        } catch (Throwable ignored) {
        }
    }

    public static synchronized void save() {
        try {
            Store store = new Store();
            store.overrideEnabled = overrideEnabled;
            store.targetProtocol = targetProtocol;
            store.targetName = targetName;
            try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(getConfigFile()), StandardCharsets.UTF_8)) {
                GSON.toJson(store, writer);
            }
        } catch (Throwable ignored) {
        }
    }

    public static List<VersionEntry> getVersions() {
        return Collections.unmodifiableList(VERSIONS);
    }

    public static List<VersionEntry> getVersionsByGroup(String group) {
        if (group == null || group.isEmpty() || "all".equalsIgnoreCase(group)) {
            return getVersions();
        }
        List<VersionEntry> out = new ArrayList<>();
        for (VersionEntry v : VERSIONS) {
            if (v.group.equalsIgnoreCase(group)) {
                out.add(v);
            }
        }
        return out;
    }

    public static boolean isOverrideEnabled() {
        init();
        return overrideEnabled && targetProtocol != NATIVE_PROTOCOL;
    }

    public static int getTargetProtocol() {
        init();
        return overrideEnabled ? targetProtocol : NATIVE_PROTOCOL;
    }

    public static String getTargetName() {
        init();
        return overrideEnabled ? targetName : "1.8.9";
    }

    public static boolean isViaForgeDetected() {
        init();
        return viaForgeDetected;
    }

    public static String getViaStatus() {
        init();
        return viaStatus == null ? "" : viaStatus;
    }

    public static String getShortButtonLabel(boolean ru) {
        init();
        String ver = getTargetName();
        return (ru ? "Версия: " : "Ver: ") + ver;
    }

    public static void selectVersion(VersionEntry entry) {
        init();
        if (entry == null || entry.nativeVersion || entry.protocol == NATIVE_PROTOCOL) {
            resetToNative();
            return;
        }
        targetProtocol = entry.protocol;
        targetName = entry.name;
        overrideEnabled = true;
        save();
        if (viaForgeDetected) {
            applyViaForgeProtocol(entry.protocol);
        }
    }

    public static void resetToNative() {
        init();
        targetProtocol = NATIVE_PROTOCOL;
        targetName = "1.8.9";
        overrideEnabled = false;
        save();
        if (viaForgeDetected) {
            applyViaForgeProtocol(NATIVE_PROTOCOL);
        }
    }

    private static String findNameByProtocol(int protocol) {
        for (VersionEntry v : VERSIONS) {
            if (v.protocol == protocol) return v.name;
        }
        return "p" + protocol;
    }

    private static void detectViaForge() {
        try {
            Class.forName("de.florianmichael.vialoadingbase.ViaLoadingBase", false, RTConfigVersionManager.class.getClassLoader());
            viaForgeDetected = true;
            viaStatus = "ViaForge";
        } catch (Throwable ignored) {
            viaForgeDetected = false;
            viaStatus = "";
        }
    }

    private static boolean applyViaForgeProtocol(int protocolId) {
        try {
            Class<?> vlbClass = Class.forName("de.florianmichael.vialoadingbase.ViaLoadingBase");
            Method getInstance = vlbClass.getMethod("getInstance");
            Object vlb = getInstance.invoke(null);
            if (vlb == null) return false;

            Class<?> pvClass = Class.forName("com.viaversion.viaversion.api.protocol.version.ProtocolVersion");
            Method getProtocol = pvClass.getMethod("getProtocol", int.class);
            Object pv = getProtocol.invoke(null, protocolId);
            if (pv == null) return false;

            Method reload = vlbClass.getMethod("reload", pvClass);
            reload.invoke(vlb, pv);
            viaStatus = "ViaForge " + findNameByProtocol(protocolId);
            return true;
        } catch (Throwable t) {
            viaStatus = "Handshake";
            return false;
        }
    }

    /**
     * Called outside Mixin classes (from NetworkManagerMixin) to avoid cross-mixin casts.
     * Rewrites the outgoing C00Handshake protocol version when ViaForge is not handling translation.
     */
    public static void applyHandshakeOverride(Object packet) {
        if (!initialized) init();
        if (!overrideEnabled || targetProtocol == NATIVE_PROTOCOL) return;
        if (viaForgeDetected) return;
        if (!(packet instanceof C00Handshake)) return;

        C00Handshake handshake = (C00Handshake) packet;
        if (handshake.getRequestedState() == EnumConnectionState.LOGIN
                || handshake.getRequestedState() == EnumConnectionState.STATUS) {
            ((C00HandshakeAccessor) handshake).rtconfig$setProtocolVersion(targetProtocol);
        }
    }
}
