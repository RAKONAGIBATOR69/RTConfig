package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.internal.mixin.ServerListAccessor;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.world.storage.SaveFormatComparator;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Persistent favorite servers (Multiplayer) and favorite worlds (Singleplayer) store.
 * Pins favorited entries to the top of vanilla lists while keeping indices synchronized.
 */
public final class RTConfigFavoritesManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class FavoritesStore {
        Set<String> servers = new LinkedHashSet<>();
        Set<String> worlds = new LinkedHashSet<>();
    }

    private static boolean loaded = false;
    private static FavoritesStore store = new FavoritesStore();

    private RTConfigFavoritesManager() {
    }

    private static File getFavoritesFile() {
        Minecraft mc = Minecraft.getMinecraft();
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = cc.polyfrost.oneconfig.internal.config.RTConfigDirs.getRootDir(base);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return new File(dir, "rtconfig_favorites.json");
    }

    private static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        File f = getFavoritesFile();
        if (!f.isFile()) return;
        try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            FavoritesStore parsed = GSON.fromJson(r, FavoritesStore.class);
            if (parsed != null) {
                if (parsed.servers == null) parsed.servers = new LinkedHashSet<>();
                if (parsed.worlds == null) parsed.worlds = new LinkedHashSet<>();
                store = parsed;
            }
        } catch (Throwable ignored) {
        }
    }

    private static synchronized void save() {
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(getFavoritesFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(store, w);
        } catch (Throwable ignored) {
        }
    }

    public static String normalizeServerKey(String ip) {
        if (ip == null) return "";
        return ip.trim().toLowerCase(Locale.ENGLISH);
    }

    public static String normalizeWorldKey(String fileName) {
        if (fileName == null) return "";
        return fileName.trim();
    }

    public static synchronized boolean isFavoriteServer(String ip) {
        ensureLoaded();
        String key = normalizeServerKey(ip);
        return !key.isEmpty() && store.servers.contains(key);
    }

    public static synchronized boolean toggleFavoriteServer(String ip) {
        ensureLoaded();
        String key = normalizeServerKey(ip);
        if (key.isEmpty()) return false;
        boolean nowFav;
        if (store.servers.contains(key)) {
            store.servers.remove(key);
            nowFav = false;
        } else {
            store.servers.add(key);
            nowFav = true;
        }
        save();
        return nowFav;
    }

    public static synchronized boolean isFavoriteWorld(String fileName) {
        ensureLoaded();
        String key = normalizeWorldKey(fileName);
        return !key.isEmpty() && store.worlds.contains(key);
    }

    public static synchronized boolean toggleFavoriteWorld(String fileName) {
        ensureLoaded();
        String key = normalizeWorldKey(fileName);
        if (key.isEmpty()) return false;
        boolean nowFav;
        if (store.worlds.contains(key)) {
            store.worlds.remove(key);
            nowFav = false;
        } else {
            store.worlds.add(key);
            nowFav = true;
        }
        save();
        return nowFav;
    }

    public static void sortServers(List<ServerData> servers) {
        if (servers == null || servers.size() < 2) return;
        ensureLoaded();
        if (store.servers.isEmpty()) return;

        List<ServerData> favs = new ArrayList<>();
        List<ServerData> rest = new ArrayList<>();
        for (ServerData sd : servers) {
            if (sd != null && isFavoriteServer(sd.serverIP)) {
                favs.add(sd);
            } else {
                rest.add(sd);
            }
        }
        if (favs.isEmpty() || rest.isEmpty()) return;
        servers.clear();
        servers.addAll(favs);
        servers.addAll(rest);
    }

    public static void sortAndSaveServerList(ServerList serverList) {
        if (serverList == null) return;
        try {
            List<ServerData> servers = ((ServerListAccessor) serverList).getServers();
            sortServers(servers);
            serverList.saveServerList();
        } catch (Throwable ignored) {
        }
    }

    public static void sortWorlds(List<SaveFormatComparator> worlds) {
        if (worlds == null || worlds.size() < 2) return;
        ensureLoaded();
        if (store.worlds.isEmpty()) return;

        List<SaveFormatComparator> favs = new ArrayList<>();
        List<SaveFormatComparator> rest = new ArrayList<>();
        for (SaveFormatComparator w : worlds) {
            if (w != null && isFavoriteWorld(w.getFileName())) {
                favs.add(w);
            } else {
                rest.add(w);
            }
        }
        if (favs.isEmpty() || rest.isEmpty()) return;
        worlds.clear();
        worlds.addAll(favs);
        worlds.addAll(rest);
    }
}
