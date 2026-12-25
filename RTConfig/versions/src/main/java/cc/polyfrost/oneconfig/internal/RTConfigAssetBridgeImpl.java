package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.config.elements.OptionCategory;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.config.elements.OptionSubcategory;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.hud.BasicHud;
import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.hud.SingleTextHud;
import cc.polyfrost.oneconfig.hud.TextHud;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.hud.HudCore;
import cc.polyfrost.oneconfig.internal.config.OneConfigConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigBuiltinHudsConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigCursorConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigAnimationEditorGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigBlockPatternGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigCrosshairEditorGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigIconEditorGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigLayoutGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMacroEditorGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMainMenuEditorGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMainMenuRenderer;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuThemeFX;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMinigameGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigProxyGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigScreenshotGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigSkinMenuGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigVersionGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigCursorEditorGui;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.TinyFD;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.utils.Notifications;
import cc.polyfrost.oneconfig.utils.SearchUtils;
import cc.polyfrost.oneconfig.utils.TickDelay;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.ResourcePackRepository;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Desktop;
import java.awt.FileDialog;
import java.awt.Frame;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 1.8.9 Forge implementation of RTConfigClientBridge:
 * - Shader packs manager (OptiFine reflection + filesystem scan + favorites pinned at top)
 * - Resource packs manager (ResourcePackRepository + reorder + apply + favorites)
 * - Modrinth & Minecraft-Inside online downloader + direct .zip URL downloader
 * - Off-GL-thread file picker, custom mod icon resolver, HUD style copy/theme & studio openers
 */
public class RTConfigAssetBridgeImpl implements RTConfigClientBridge {
    public static final RTConfigAssetBridgeImpl INSTANCE = new RTConfigAssetBridgeImpl();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class FavoritesData {
        Set<String> favoriteShaders = new LinkedHashSet<>();
        Set<String> favoriteResourcePacks = new LinkedHashSet<>();
    }

    private FavoritesData favoritesCache;

    private RTConfigAssetBridgeImpl() {
    }

    private static File getSafeMcDataDir() {
        Minecraft mc = Minecraft.getMinecraft();
        return (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
    }

    private File getFavoritesFile() {
        File dir = cc.polyfrost.oneconfig.internal.config.RTConfigDirs.getRootDir(getSafeMcDataDir());
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "rtconfig_favorites.json");
    }

    private synchronized FavoritesData getFavorites() {
        if (favoritesCache != null) return favoritesCache;
        File f = getFavoritesFile();
        if (f.isFile()) {
            try (InputStreamReader reader = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                FavoritesData loaded = GSON.fromJson(reader, FavoritesData.class);
                if (loaded != null) {
                    if (loaded.favoriteShaders == null) loaded.favoriteShaders = new LinkedHashSet<>();
                    if (loaded.favoriteResourcePacks == null) loaded.favoriteResourcePacks = new LinkedHashSet<>();
                    favoritesCache = loaded;
                    return favoritesCache;
                }
            } catch (Throwable ignored) {
            }
        }
        favoritesCache = new FavoritesData();
        return favoritesCache;
    }

    private synchronized void saveFavorites() {
        FavoritesData data = getFavorites();
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(getFavoritesFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(data, writer);
        } catch (Throwable ignored) {
        }
    }

    // ==================== OptiFine Shaders Reflection ====================
    private Class<?> findOptiFineShadersClass() {
        String[] candidates = {"net.optifine.shaders.Shaders", "shadersmod.client.Shaders"};
        for (String name : candidates) {
            try {
                return Class.forName(name);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private File getShaderPacksDir() {
        Class<?> cls = findOptiFineShadersClass();
        if (cls != null) {
            for (String fieldName : new String[]{"shaderPacksDir", "shadersDir"}) {
                try {
                    Field f = cls.getDeclaredField(fieldName);
                    f.setAccessible(true);
                    Object val = f.get(null);
                    if (val instanceof File) {
                        File dir = (File) val;
                        if (!dir.exists()) dir.mkdirs();
                        return dir;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        File fallback = new File(getSafeMcDataDir(), "shaderpacks");
        if (!fallback.exists()) fallback.mkdirs();
        return fallback;
    }

    @Override
    public boolean isOptiFineShadersAvailable() {
        return findOptiFineShadersClass() != null;
    }

    @Override
    public String getActiveShaderName() {
        Class<?> cls = findOptiFineShadersClass();
        if (cls == null) return "";
        try {
            Method m = cls.getMethod("getShaderPackName");
            Object res = m.invoke(null);
            if (res == null) return "";
            String s = String.valueOf(res);
            if ("OFF".equalsIgnoreCase(s) || "(internal)".equalsIgnoreCase(s) || "null".equalsIgnoreCase(s)) {
                return "";
            }
            return s;
        } catch (Throwable ignored) {
        }
        try {
            Field f = cls.getDeclaredField("currentShaderName");
            f.setAccessible(true);
            Object res = f.get(null);
            String s = res == null ? "" : String.valueOf(res);
            if ("OFF".equalsIgnoreCase(s) || "(internal)".equalsIgnoreCase(s) || "null".equalsIgnoreCase(s)) return "";
            return s;
        } catch (Throwable ignored) {
        }
        return "";
    }

    @Override
    public List<ShaderPackEntry> getShaderPacks() {
        FavoritesData fav = getFavorites();
        String active = getActiveShaderName();
        List<ShaderPackEntry> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        Class<?> cls = findOptiFineShadersClass();
        if (cls != null) {
            try {
                Method listMethod = cls.getMethod("listOfShaders");
                Object raw = listMethod.invoke(null);
                if (raw instanceof String[]) {
                    for (String name : (String[]) raw) {
                        if (name == null || "OFF".equalsIgnoreCase(name) || "(internal)".equalsIgnoreCase(name)) continue;
                        seen.add(name);
                    }
                } else if (raw instanceof List) {
                    for (Object obj : (List<?>) raw) {
                        if (obj == null) continue;
                        String name = String.valueOf(obj);
                        if ("OFF".equalsIgnoreCase(name) || "(internal)".equalsIgnoreCase(name)) continue;
                        seen.add(name);
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        File dir = getShaderPacksDir();
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                String n = f.getName();
                if (n.startsWith(".")) continue;
                if (f.isDirectory() || n.toLowerCase(Locale.ENGLISH).endsWith(".zip")) {
                    seen.add(n);
                }
            }
        }

        List<String> sorted = new ArrayList<>(seen);
        Collections.sort(sorted, String.CASE_INSENSITIVE_ORDER);
        for (String name : sorted) {
            File target = new File(dir, name);
            boolean isDir = target.isDirectory();
            long size = isDir ? 0L : (target.isFile() ? target.length() : 0L);
            boolean isActive = !active.isEmpty() && active.equalsIgnoreCase(name);
            boolean isFav = fav.favoriteShaders.contains(name);
            result.add(new ShaderPackEntry(name, name, isActive, isFav, isDir, size));
        }
        return result;
    }

    @Override
    public boolean toggleShaderPack(String id) {
        if (id == null) return false;
        Class<?> cls = findOptiFineShadersClass();
        if (cls == null) {
            showToast("RTConfig Shaders", RTConfigI18n.isRussian()
                    ? "OptiFine Shaders не обнаружен."
                    : "OptiFine Shaders not detected.");
            return false;
        }
        String active = getActiveShaderName();
        String target = id.equalsIgnoreCase(active) ? "OFF" : id;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return false;
        mc.addScheduledTask(() -> {
            try {
                Method setPack = cls.getMethod("setShaderPack", String.class);
                setPack.invoke(null, target);
                try {
                    Method store = cls.getMethod("storeConfig");
                    store.invoke(null);
                } catch (Throwable ignored) {
                }
            } catch (Throwable ignored) {
            }
        });
        return true;
    }

    @Override
    public boolean disableShaders() {
        Class<?> cls = findOptiFineShadersClass();
        if (cls == null) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return false;
        mc.addScheduledTask(() -> {
            try {
                Method setPack = cls.getMethod("setShaderPack", String.class);
                setPack.invoke(null, "OFF");
                try {
                    Method store = cls.getMethod("storeConfig");
                    store.invoke(null);
                } catch (Throwable ignored) {
                }
            } catch (Throwable ignored) {
            }
        });
        return true;
    }

    @Override
    public boolean toggleFavoriteShader(String id) {
        if (id == null || id.isEmpty()) return false;
        FavoritesData fav = getFavorites();
        boolean added;
        if (fav.favoriteShaders.contains(id)) {
            fav.favoriteShaders.remove(id);
            added = false;
        } else {
            fav.favoriteShaders.add(id);
            added = true;
        }
        saveFavorites();
        return added;
    }

    @Override
    public void refreshShaderPacks() {
        Class<?> cls = findOptiFineShadersClass();
        Minecraft mc = Minecraft.getMinecraft();
        if (cls != null && mc != null) {
            mc.addScheduledTask(() -> {
                try {
                    Method m = cls.getMethod("loadShaderPack");
                    m.invoke(null);
                } catch (Throwable ignored) {
                }
            });
        }
    }

    @Override
    public void openShadersFolder() {
        openDirectory(getShaderPacksDir());
    }

    // ==================== Resource Packs ====================
    private File getResourcePacksDir() {
        File dir = new File(getSafeMcDataDir(), "resourcepacks");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    @Override
    public List<ResourcePackEntry> getResourcePacks() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getResourcePackRepository() == null) return Collections.emptyList();
        ResourcePackRepository repo = mc.getResourcePackRepository();
        FavoritesData fav = getFavorites();

        List<ResourcePackRepository.Entry> activeList = repo.getRepositoryEntries();
        List<ResourcePackRepository.Entry> allList = repo.getRepositoryEntriesAll();

        List<ResourcePackEntry> result = new ArrayList<>();
        Set<String> added = new LinkedHashSet<>();

        // Active packs first in exact load order (top-most first in list)
        for (int i = activeList.size() - 1; i >= 0; i--) {
            ResourcePackRepository.Entry e = activeList.get(i);
            if (e == null) continue;
            String id = e.getResourcePackName();
            added.add(id);
            result.add(new ResourcePackEntry(
                    id,
                    stripMcFormatting(id),
                    stripMcFormatting(e.getTexturePackDescription()),
                    true,
                    fav.favoriteResourcePacks.contains(id)
            ));
        }

        for (ResourcePackRepository.Entry e : allList) {
            if (e == null) continue;
            String id = e.getResourcePackName();
            if (added.contains(id)) continue;
            added.add(id);
            result.add(new ResourcePackEntry(
                    id,
                    stripMcFormatting(id),
                    stripMcFormatting(e.getTexturePackDescription()),
                    false,
                    fav.favoriteResourcePacks.contains(id)
            ));
        }

        return result;
    }

    @Override
    public boolean toggleResourcePack(String id) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getResourcePackRepository() == null || id == null) return false;
        ResourcePackRepository repo = mc.getResourcePackRepository();
        List<ResourcePackRepository.Entry> active = new ArrayList<>(repo.getRepositoryEntries());

        ResourcePackRepository.Entry foundActive = null;
        for (ResourcePackRepository.Entry e : active) {
            if (e != null && id.equals(e.getResourcePackName())) {
                foundActive = e;
                break;
            }
        }
        if (foundActive != null) {
            active.remove(foundActive);
        } else {
            for (ResourcePackRepository.Entry e : repo.getRepositoryEntriesAll()) {
                if (e != null && id.equals(e.getResourcePackName())) {
                    active.add(e);
                    break;
                }
            }
        }
        repo.setRepositories(active);
        syncGameSettingsPacks(mc, active);
        return true;
    }

    @Override
    public boolean moveResourcePackUp(String id) {
        return shiftResourcePack(id, +1);
    }

    @Override
    public boolean moveResourcePackDown(String id) {
        return shiftResourcePack(id, -1);
    }

    private boolean shiftResourcePack(String id, int deltaInRepoOrder) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getResourcePackRepository() == null || id == null) return false;
        ResourcePackRepository repo = mc.getResourcePackRepository();
        List<ResourcePackRepository.Entry> active = new ArrayList<>(repo.getRepositoryEntries());
        int idx = -1;
        for (int i = 0; i < active.size(); i++) {
            if (active.get(i) != null && id.equals(active.get(i).getResourcePackName())) {
                idx = i;
                break;
            }
        }
        if (idx < 0) return false;
        int target = idx + deltaInRepoOrder;
        if (target < 0 || target >= active.size()) return false;
        Collections.swap(active, idx, target);
        repo.setRepositories(active);
        syncGameSettingsPacks(mc, active);
        return true;
    }

    private void syncGameSettingsPacks(Minecraft mc, List<ResourcePackRepository.Entry> active) {
        mc.gameSettings.resourcePacks.clear();
        for (ResourcePackRepository.Entry e : active) {
            if (e != null) {
                mc.gameSettings.resourcePacks.add(e.getResourcePackName());
            }
        }
        mc.gameSettings.saveOptions();
    }

    @Override
    public boolean toggleFavoriteResourcePack(String id) {
        if (id == null || id.isEmpty()) return false;
        FavoritesData fav = getFavorites();
        boolean added;
        if (fav.favoriteResourcePacks.contains(id)) {
            fav.favoriteResourcePacks.remove(id);
            added = false;
        } else {
            fav.favoriteResourcePacks.add(id);
            added = true;
        }
        saveFavorites();
        return added;
    }

    @Override
    public void applyResourcePacks() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        mc.addScheduledTask(() -> {
            try {
                if (mc.getResourcePackRepository() != null) {
                    syncGameSettingsPacks(mc, mc.getResourcePackRepository().getRepositoryEntries());
                }
                mc.refreshResources();
                showToast(
                        RTConfigI18n.isRussian() ? "Ресурспаки" : "Resource Packs",
                        RTConfigI18n.isRussian() ? "Наборы текстур применены!" : "Resource packs applied!"
                );
            } catch (Throwable ignored) {
            }
        });
    }

    @Override
    public void refreshResourcePacks() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.getResourcePackRepository() != null) {
            mc.addScheduledTask(() -> {
                try {
                    if (mc.getResourcePackRepository() != null) {
                        mc.getResourcePackRepository().updateRepositoryEntriesAll();
                    }
                } catch (Throwable ignored) {
                }
            });
        }
    }

    @Override
    public void openResourcePacksFolder() {
        openDirectory(getResourcePacksDir());
    }

    public void openDirectory(File dir) {
        if (dir == null) return;
        Thread t = new Thread(() -> {
            try {
                if (!dir.exists()) dir.mkdirs();
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                    Desktop.getDesktop().open(dir);
                    return;
                }
            } catch (Throwable ignored) {
            }
            try {
                String os = System.getProperty("os.name", "").toLowerCase(Locale.ENGLISH);
                if (os.contains("win")) {
                    new ProcessBuilder("explorer.exe", dir.getAbsolutePath()).start();
                } else if (os.contains("mac")) {
                    new ProcessBuilder("open", dir.getAbsolutePath()).start();
                } else {
                    new ProcessBuilder("xdg-open", dir.getAbsolutePath()).start();
                }
            } catch (Throwable ignored) {
            }
        }, "RTConfig-OpenDir");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void openUrl(String urlStr) {
        if (urlStr == null || urlStr.trim().isEmpty()) return;
        Thread t = new Thread(() -> {
            try {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(new URI(urlStr.trim()));
                }
            } catch (Throwable ignored) {
            }
        }, "RTConfig-OpenUrl");
        t.setDaemon(true);
        t.start();
    }

    // ==================== Modrinth & Minecraft-Inside Downloader ====================
    @Override
    public List<RemotePackResult> searchOnlinePacks(String query, String projectType, String source) {
        String q = query == null ? "" : query.trim();
        if ("minecraft-inside".equalsIgnoreCase(source)) {
            return searchMinecraftInside(q, projectType);
        }
        return searchModrinth(q, projectType);
    }

    private final Map<String, Integer> thumbStates = new ConcurrentHashMap<>();
    private final Map<String, String> verifiedThumbPaths = new ConcurrentHashMap<>();
    private final Map<String, String> installedIconCache = new ConcurrentHashMap<>();
    private final ExecutorService thumbExecutor = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "RTConfig-ThumbLoader");
        t.setDaemon(true);
        return t;
    });

    private File getThumbCacheDir() {
        File dir = new File(cc.polyfrost.oneconfig.internal.config.RTConfigDirs.getRootDir(getSafeMcDataDir()), "rtconfig/cache/thumbs");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private static boolean hasValidImageMagic(byte[] data, int len) {
        if (data == null || len < 12) return false;
        boolean png = (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G';
        boolean jpg = (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8;
        boolean gif = data[0] == 'G' && data[1] == 'I' && data[2] == 'F';
        boolean webp = data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P';
        return png || jpg || gif || webp;
    }

    private static boolean isValidImageFile(File f) {
        if (f == null || !f.isFile() || f.length() < 64L) return false;
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] head = new byte[12];
            int n = fis.read(head);
            return hasValidImageMagic(head, n);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public String getCachedRemoteImagePath(String urlStr) {
        if (urlStr == null || urlStr.trim().isEmpty()) return null;
        String cleanUrl = urlStr.trim();
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) return null;
        String cachedPath = verifiedThumbPaths.get(cleanUrl);
        if (cachedPath != null) {
            return cachedPath.isEmpty() ? null : cachedPath;
        }
        String key = Integer.toHexString(cleanUrl.hashCode()) + "_" + Math.abs(cleanUrl.length());
        File outFile = new File(getThumbCacheDir(), "rem_" + key + ".img");
        if (outFile.isFile()) {
            if (isValidImageFile(outFile)) {
                verifiedThumbPaths.put(cleanUrl, outFile.getAbsolutePath());
                return outFile.getAbsolutePath();
            } else {
                outFile.delete();
            }
        }
        Integer st = thumbStates.get(cleanUrl);
        if (st != null) return null;
        thumbStates.put(cleanUrl, 0);
        thumbExecutor.submit(() -> {
            try {
                byte[] data = httpGetBytes(cleanUrl, 4 * 1024 * 1024);
                if (data != null && data.length > 64 && hasValidImageMagic(data, data.length)) {
                    File tmpFile = new File(outFile.getParentFile(), outFile.getName() + ".tmp");
                    try (FileOutputStream fos = new FileOutputStream(tmpFile)) {
                        fos.write(data);
                    }
                    if (outFile.exists()) outFile.delete();
                    if (!tmpFile.renameTo(outFile)) {
                        tmpFile.delete();
                    } else {
                        verifiedThumbPaths.put(cleanUrl, outFile.getAbsolutePath());
                        thumbStates.put(cleanUrl, 1);
                        return;
                    }
                }
            } catch (Throwable ignored) {
            }
            thumbStates.put(cleanUrl, -1);
        });
        return null;
    }

    @Override
    public String getInstalledPackIconPath(String id, boolean isShader) {
        if (id == null || id.isEmpty()) return null;
        String cacheKey = (isShader ? "sh:" : "rp:") + id;
        String cached = installedIconCache.get(cacheKey);
        if (cached != null) {
            return cached.isEmpty() ? null : cached;
        }
        installedIconCache.put(cacheKey, "");
        thumbExecutor.submit(() -> {
            try {
                File baseDir = isShader ? getShaderPacksDir() : getResourcePacksDir();
                File entry = new File(baseDir, id);
                String[] candidates = isShader
                        ? new String[]{"pack.png", "icon.png", "shaders/pack.png"}
                        : new String[]{"pack.png", "assets/minecraft/textures/gui/title/minecraft.png"};
                if (entry.isDirectory()) {
                    for (String rel : candidates) {
                        File img = new File(entry, rel);
                        if (img.isFile()) {
                            installedIconCache.put(cacheKey, img.getAbsolutePath());
                            return;
                        }
                    }
                } else if (entry.isFile() && entry.getName().toLowerCase(Locale.ENGLISH).endsWith(".zip")) {
                    File out = new File(getThumbCacheDir(), "inst_" + sanitizeFileName(cacheKey) + ".png");
                    if (out.isFile() && out.length() > 64) {
                        installedIconCache.put(cacheKey, out.getAbsolutePath());
                        return;
                    }
                    try (ZipFile zf = new ZipFile(entry)) {
                        for (String rel : candidates) {
                            ZipEntry ze = zf.getEntry(rel);
                            if (ze != null && !ze.isDirectory() && ze.getSize() < 4 * 1024 * 1024) {
                                File tmpOut = new File(out.getParentFile(), out.getName() + ".tmp");
                                try (InputStream in = zf.getInputStream(ze);
                                     FileOutputStream fos = new FileOutputStream(tmpOut)) {
                                    byte[] buf = new byte[8192];
                                    int n;
                                    while ((n = in.read(buf)) != -1) fos.write(buf, 0, n);
                                }
                                if (out.exists()) out.delete();
                                if (tmpOut.renameTo(out)) {
                                    installedIconCache.put(cacheKey, out.getAbsolutePath());
                                } else {
                                    tmpOut.delete();
                                }
                                return;
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        });
        return null;
    }

    @Override
    public PackDetails fetchOnlinePackDetails(RemotePackResult result) {
        if (result == null) return new PackDetails("", "", "", "");
        try {
            if ("modrinth".equalsIgnoreCase(result.source)) {
                String json = httpGetText("https://api.modrinth.com/v2/project/" + URLEncoder.encode(result.id, "UTF-8"));
                if (json != null && !json.isEmpty()) {
                    JsonObject obj = new JsonParser().parse(json).getAsJsonObject();
                    String body = cleanMarkdown(getStr(obj, "body"));
                    String iconUrl = getStr(obj, "icon_url");
                    if (iconUrl.isEmpty()) iconUrl = result.iconUrl;
                    String galleryUrl = result.galleryUrl;
                    if (obj.has("gallery") && obj.get("gallery").isJsonArray()) {
                        JsonArray gal = obj.getAsJsonArray("gallery");
                        if (gal.size() > 0 && gal.get(0).isJsonObject()) {
                            String gu = getStr(gal.get(0).getAsJsonObject(), "url");
                            if (!gu.isEmpty()) galleryUrl = gu;
                        }
                    }
                    String versions = result.versions;
                    if (obj.has("game_versions") && obj.get("game_versions").isJsonArray()) {
                        versions = joinJsonArrayTail(obj.getAsJsonArray("game_versions"), 6);
                    }
                    return new PackDetails(body.isEmpty() ? result.summary : body, iconUrl, galleryUrl, versions);
                }
            } else if ("minecraft-inside".equalsIgnoreCase(result.source) && result.pageUrl != null && !result.pageUrl.isEmpty()) {
                String html = httpGetText(result.pageUrl);
                if (html != null && !html.isEmpty()) {
                    String gallery = result.galleryUrl;
                    Matcher imgM = Pattern.compile("<img[^>]+src=[\"'](https?://[^\"']+|/uploads/[^\"']+)[\"']", Pattern.CASE_INSENSITIVE).matcher(html);
                    while (imgM.find()) {
                        String u = imgM.group(1);
                        if (u.startsWith("/")) u = "https://minecraft-inside.ru" + u;
                        if (!u.contains("avatar") && !u.contains("logo") && (u.contains("/uploads/") || u.endsWith(".png") || u.endsWith(".jpg"))) {
                            gallery = u;
                            break;
                        }
                    }
                    StringBuilder descSb = new StringBuilder();
                    Matcher pM = Pattern.compile("<p>(.*?)</p>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(html);
                    while (pM.find() && descSb.length() < 1200) {
                        String line = stripHtmlEntities(pM.group(1)).replaceAll("\\s+", " ").trim();
                        if (line.length() > 25 && !line.contains("Cookie") && !line.contains("Minecraft-Inside")) {
                            if (descSb.length() > 0) descSb.append("\n\n");
                            descSb.append(line);
                        }
                    }
                    String desc = descSb.length() > 0 ? descSb.toString() : result.summary;
                    return new PackDetails(desc, result.iconUrl, gallery, result.versions);
                }
            }
        } catch (Throwable ignored) {
        }
        return new PackDetails(result.summary, result.iconUrl, result.galleryUrl, result.versions);
    }

    private List<RemotePackResult> searchModrinth(String query, String projectType) {
        List<RemotePackResult> out = new ArrayList<>();
        try {
            String facetType = "shader".equalsIgnoreCase(projectType) ? "shader" : "resourcepack";
            String facets = "[[\"project_type:" + facetType + "\"]]";
            StringBuilder urlSb = new StringBuilder("https://api.modrinth.com/v2/search?limit=16&facets=");
            urlSb.append(URLEncoder.encode(facets, "UTF-8"));
            if (!query.isEmpty()) {
                urlSb.append("&query=").append(URLEncoder.encode(query, "UTF-8"));
            } else {
                urlSb.append("&index=downloads");
            }

            String jsonText = httpGetText(urlSb.toString());
            if (jsonText == null || jsonText.isEmpty()) return out;
            JsonObject root = new JsonParser().parse(jsonText).getAsJsonObject();
            JsonArray hits = root.getAsJsonArray("hits");
            if (hits == null) return out;

            for (JsonElement el : hits) {
                JsonObject obj = el.getAsJsonObject();
                String id = getStr(obj, "project_id");
                String slug = getStr(obj, "slug");
                String title = getStr(obj, "title");
                String desc = getStr(obj, "description");
                String author = getStr(obj, "author");
                String iconUrl = getStr(obj, "icon_url");
                String galleryUrl = getStr(obj, "featured_gallery");
                if (galleryUrl.isEmpty() && obj.has("gallery") && obj.get("gallery").isJsonArray()) {
                    JsonArray gal = obj.getAsJsonArray("gallery");
                    if (gal.size() > 0 && gal.get(0).isJsonPrimitive()) {
                        galleryUrl = gal.get(0).getAsString();
                    }
                }
                String versions = "";
                if (obj.has("versions") && obj.get("versions").isJsonArray()) {
                    versions = joinJsonArrayTail(obj.getAsJsonArray("versions"), 4);
                }
                long downloads = obj.has("downloads") && !obj.get("downloads").isJsonNull()
                        ? obj.get("downloads").getAsLong() : 0L;
                String pageUrl = "https://modrinth.com/" + ("shader".equals(facetType) ? "shader/" : "resourcepack/") + slug;
                out.add(new RemotePackResult(
                        id,
                        title.isEmpty() ? slug : title,
                        desc,
                        author,
                        "modrinth",
                        facetType,
                        pageUrl,
                        "",
                        downloads,
                        iconUrl,
                        galleryUrl,
                        versions
                ));
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
        return out;
    }

    private List<RemotePackResult> searchMinecraftInside(String query, String projectType) {
        List<RemotePackResult> out = new ArrayList<>();
        try {
            boolean shaders = "shader".equalsIgnoreCase(projectType);
            String targetUrl;
            if (query.isEmpty()) {
                targetUrl = shaders
                        ? "https://minecraft-inside.ru/shaders/"
                        : "https://minecraft-inside.ru/resource-packs/";
            } else {
                targetUrl = "https://minecraft-inside.ru/?s=" + URLEncoder.encode(query, "UTF-8");
            }
            String html = httpGetText(targetUrl);
            if (html == null || html.isEmpty()) return out;

            String catPattern = shaders ? "shaders" : "(?:resource-packs|textures)";
            Pattern cardPattern = Pattern.compile(
                    "<a[^>]+href=\"(https?://minecraft-inside\\.ru/" + catPattern + "/[^\"#?]+\\.html)\"[^>]*>\\s*([^<]{3,90})\\s*</a>",
                    Pattern.CASE_INSENSITIVE
            );
            Matcher m = cardPattern.matcher(html);
            Set<String> seenUrls = new LinkedHashSet<>();
            int idx = 0;
            while (m.find() && out.size() < 16) {
                String pageUrl = m.group(1);
                String rawTitle = stripHtmlEntities(m.group(2)).trim();
                if (rawTitle.length() < 3 || rawTitle.toLowerCase(Locale.ENGLISH).contains("скачать")) continue;
                if (!seenUrls.add(pageUrl)) continue;
                String thumbUrl = "";
                int windowStart = Math.max(0, m.start() - 500);
                int windowEnd = Math.min(html.length(), m.end() + 700);
                String snippet = html.substring(windowStart, windowEnd);
                Matcher im = Pattern.compile("<img[^>]+(?:src|data-src)=[\"']((?:https?://[^\"']+|/uploads/[^\"']+))[\"']", Pattern.CASE_INSENSITIVE).matcher(snippet);
                if (im.find()) {
                    thumbUrl = im.group(1);
                    if (thumbUrl.startsWith("/")) thumbUrl = "https://minecraft-inside.ru" + thumbUrl;
                }
                out.add(new RemotePackResult(
                        "mci-" + (++idx),
                        rawTitle,
                        "Minecraft-Inside.ru",
                        "Minecraft-Inside",
                        "minecraft-inside",
                        shaders ? "shader" : "resourcepack",
                        pageUrl,
                        "",
                        0L,
                        thumbUrl,
                        thumbUrl,
                        "1.8.9+"
                ));
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
        return out;
    }

    @Override
    public DownloadResult downloadOnlinePack(RemotePackResult result) {
        if (result == null) {
            return new DownloadResult(false, "Invalid result", null);
        }
        try {
            if ("modrinth".equalsIgnoreCase(result.source)) {
                return downloadFromModrinth(result);
            }
            if ("minecraft-inside".equalsIgnoreCase(result.source)) {
                return downloadFromMinecraftInside(result);
            }
            if (result.directDownloadUrl != null && !result.directDownloadUrl.isEmpty()) {
                return downloadDirectPackUrl(result.directDownloadUrl, result.title, result.projectType);
            }
        } catch (Throwable t) {
            return new DownloadResult(false, "Error: " + t.getMessage(), null);
        }
        return new DownloadResult(false, "Unsupported source", null);
    }

    private DownloadResult downloadFromModrinth(RemotePackResult result) throws Exception {
        String versionsJson = httpGetText("https://api.modrinth.com/v2/project/" + URLEncoder.encode(result.id, "UTF-8") + "/version");
        if (versionsJson == null || versionsJson.isEmpty()) {
            return new DownloadResult(false, RTConfigI18n.tr("No downloadable versions found."), null);
        }
        JsonArray versions = new JsonParser().parse(versionsJson).getAsJsonArray();
        if (versions.size() == 0) {
            return new DownloadResult(false, RTConfigI18n.tr("No versions available on Modrinth."), null);
        }

        JsonObject chosenVersion = null;
        for (JsonElement ve : versions) {
            JsonObject v = ve.getAsJsonObject();
            JsonArray gvs = v.getAsJsonArray("game_versions");
            if (gvs != null) {
                for (JsonElement gv : gvs) {
                    if ("1.8.9".equals(gv.getAsString())) {
                        chosenVersion = v;
                        break;
                    }
                }
            }
            if (chosenVersion != null) break;
        }
        if (chosenVersion == null) {
            chosenVersion = versions.get(0).getAsJsonObject();
        }

        JsonArray files = chosenVersion.getAsJsonArray("files");
        if (files == null || files.size() == 0) {
            return new DownloadResult(false, RTConfigI18n.tr("No files in selected version."), null);
        }
        JsonObject fileObj = files.get(0).getAsJsonObject();
        for (JsonElement fe : files) {
            JsonObject f = fe.getAsJsonObject();
            if (f.has("primary") && f.get("primary").getAsBoolean()) {
                fileObj = f;
                break;
            }
        }
        String fileUrl = getStr(fileObj, "url");
        String fileName = getStr(fileObj, "filename");
        return downloadDirectPackUrl(fileUrl, fileName, result.projectType);
    }

    private DownloadResult downloadFromMinecraftInside(RemotePackResult result) throws Exception {
        if (result.pageUrl == null || result.pageUrl.isEmpty()) {
            return new DownloadResult(false, "Missing page URL", null);
        }
        String html = httpGetText(result.pageUrl);
        if (html == null || html.isEmpty()) {
            return new DownloadResult(false, "Failed to load Minecraft-Inside page", null);
        }

        List<String> candidates = new ArrayList<>();
        Matcher m1 = Pattern.compile("(?:href|data-href)=[\"'](https?://(?:dl\\.)?minecraft-inside\\.ru/[^\"']*download/[^\"']+|/download/[^\"']+)[\"']", Pattern.CASE_INSENSITIVE).matcher(html);
        while (m1.find()) {
            String link = m1.group(1);
            if (link.startsWith("/")) link = "https://minecraft-inside.ru" + link;
            candidates.add(link);
        }
        Matcher m2 = Pattern.compile("href=[\"'](https?://[^\"']+\\.zip(?:\\?[^\"']*)?)[\"']", Pattern.CASE_INSENSITIVE).matcher(html);
        while (m2.find()) {
            candidates.add(m2.group(1));
        }

        if (candidates.isEmpty()) {
            return new DownloadResult(false, "No .zip download link found on Minecraft-Inside page", null);
        }

        for (String dlUrl : candidates) {
            DownloadResult dr = downloadDirectPackUrl(dlUrl, result.title, result.projectType);
            if (dr.success) return dr;
        }
        return new DownloadResult(false, "Could not fetch a valid .zip archive from page", null);
    }

    @Override
    public DownloadResult downloadDirectPackUrl(String urlStr, String fileNameHint, String projectType) {
        if (urlStr == null || urlStr.trim().isEmpty()) {
            return new DownloadResult(false, "Empty URL", null);
        }
        File targetDir = "shader".equalsIgnoreCase(projectType) ? getShaderPacksDir() : getResourcePacksDir();
        if (!targetDir.exists()) targetDir.mkdirs();

        HttpURLConnection conn = null;
        try {
            String currentUrl = urlStr.trim();
            for (int redirects = 0; redirects < 6; redirects++) {
                URL url = new URL(currentUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(12000);
                conn.setReadTimeout(30000);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) RTConfig-Minecraft-1.8.9");
                conn.setRequestProperty("Accept", "*/*");
                int code = conn.getResponseCode();
                if (code == HttpURLConnection.HTTP_MOVED_TEMP
                        || code == HttpURLConnection.HTTP_MOVED_PERM
                        || code == HttpURLConnection.HTTP_SEE_OTHER
                        || code == 307
                        || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    if (loc == null || loc.isEmpty()) break;
                    currentUrl = new URL(url, loc).toString();
                    continue;
                }
                break;
            }

            if (conn == null || conn.getResponseCode() >= 400) {
                int code = conn == null ? -1 : conn.getResponseCode();
                return new DownloadResult(false, "HTTP error " + code, null);
            }

            String fileName = extractFileName(conn, currentUrl, fileNameHint);
            fileName = sanitizeFileName(fileName);
            if (!fileName.toLowerCase(Locale.ENGLISH).endsWith(".zip")) {
                fileName += ".zip";
            }
            File outFile = new File(targetDir, fileName);

            try (InputStream in = new BufferedInputStream(conn.getInputStream())) {
                byte[] header = new byte[4];
                int hRead = in.read(header);
                if (hRead < 2 || header[0] != 'P' || header[1] != 'K') {
                    return new DownloadResult(false, "Downloaded response is not a valid .zip archive", null);
                }
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(header, 0, hRead);
                    byte[] buf = new byte[16384];
                    int read;
                    while ((read = in.read(buf)) != -1) {
                        fos.write(buf, 0, read);
                    }
                }
            }

            if ("shader".equalsIgnoreCase(projectType)) refreshShaderPacks();
            else refreshResourcePacks();

            String okMsg = (RTConfigI18n.isRussian() ? "Скачано: " : "Downloaded: ") + fileName;
            showToast(RTConfigI18n.isRussian() ? "Загрузка завершена" : "Download Complete", fileName);
            return new DownloadResult(true, okMsg, fileName);
        } catch (Throwable t) {
            return new DownloadResult(false, "Download failed: " + t.getMessage(), null);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private byte[] httpGetBytes(String urlStr, int maxBytes) throws Exception {
        String current = urlStr;
        for (int r = 0; r < 5; r++) {
            URL url = new URL(current);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) RTConfig-Minecraft-1.8.9");
            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_TEMP || code == HttpURLConnection.HTTP_MOVED_PERM || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) return null;
                current = new URL(url, loc).toString();
                continue;
            }
            if (code >= 400) {
                conn.disconnect();
                return null;
            }
            try (InputStream in = conn.getInputStream();
                 ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int n;
                int total = 0;
                while ((n = in.read(buf)) != -1) {
                    total += n;
                    if (total > maxBytes) return null;
                    baos.write(buf, 0, n);
                }
                return baos.toByteArray();
            } finally {
                conn.disconnect();
            }
        }
        return null;
    }

    private String httpGetText(String urlStr) throws Exception {
        String current = urlStr;
        for (int r = 0; r < 5; r++) {
            URL url = new URL(current);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) RTConfig-Minecraft-1.8.9");
            conn.setRequestProperty("Accept", "application/json,text/html,*/*");
            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_TEMP || code == HttpURLConnection.HTTP_MOVED_PERM || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) return "";
                current = new URL(url, loc).toString();
                continue;
            }
            if (code >= 400) {
                conn.disconnect();
                return "";
            }
            try (InputStream in = conn.getInputStream();
                 ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) {
                    baos.write(buf, 0, n);
                }
                return new String(baos.toByteArray(), StandardCharsets.UTF_8);
            } finally {
                conn.disconnect();
            }
        }
        return "";
    }

    // ==================== File Picker & Custom Mod Icons ====================
    public static String sanitizePickedPath(String raw) {
        if (raw == null) return "";
        String p = raw.trim();
        if ((p.startsWith("\"") && p.endsWith("\"")) || (p.startsWith("'") && p.endsWith("'"))) {
            p = p.substring(1, p.length() - 1).trim();
        }
        if (p.startsWith("file:///")) {
            p = p.substring("file:///".length());
            if (!p.isEmpty() && p.indexOf(':') < 0 && !p.startsWith("/")) {
                p = "/" + p;
            }
        } else if (p.startsWith("file://")) {
            p = p.substring("file://".length());
        }
        return p;
    }

    private static String resolveDefaultPickerDir() {
        try {
            String home = System.getProperty("user.home", "");
            if (!home.isEmpty()) {
                File pics = new File(home, "Pictures");
                if (pics.isDirectory()) return pics.getAbsolutePath() + File.separator;
                File homeDir = new File(home);
                if (homeDir.isDirectory()) return homeDir.getAbsolutePath() + File.separator;
            }
        } catch (Throwable ignored) {
        }
        return getSafeMcDataDir().getAbsolutePath() + File.separator;
    }

    private static String[] normalizeCleanExtensions(String[] extensions) {
        if (extensions == null || extensions.length == 0) return null;
        Set<String> cleaned = new LinkedHashSet<>();
        for (String e : extensions) {
            if (e == null) continue;
            String ext = e.trim().toLowerCase(Locale.ENGLISH);
            while (ext.startsWith(".")) ext = ext.substring(1);
            if (ext.startsWith("*.")) ext = ext.substring(2);
            if (!ext.isEmpty()) cleaned.add(ext);
        }
        return cleaned.isEmpty() ? null : cleaned.toArray(new String[0]);
    }

    private String openPowerShellWindowsDialog(String safeTitle, String[] cleanExts) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ENGLISH);
        if (!os.contains("win")) return null;
        try {
            StringBuilder filter = new StringBuilder();
            if (cleanExts != null && cleanExts.length > 0) {
                filter.append("Supported Files (");
                for (int i = 0; i < cleanExts.length; i++) {
                    if (i > 0) filter.append(", ");
                    filter.append("*.").append(cleanExts[i]);
                }
                filter.append(")|");
                for (int i = 0; i < cleanExts.length; i++) {
                    if (i > 0) filter.append(";");
                    filter.append("*.").append(cleanExts[i]);
                }
                filter.append("|All Files (*.*)|*.*");
            } else {
                filter.append("All Files (*.*)|*.*");
            }
            String psTitle = safeTitle.replace("'", "''");
            String psDir = resolveDefaultPickerDir().replace("'", "''");
            String psFilter = filter.toString().replace("'", "''");
            String script = "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; "
                    + "Add-Type -AssemblyName System.Windows.Forms; "
                    + "$d = New-Object System.Windows.Forms.OpenFileDialog; "
                    + "$d.Title = '" + psTitle + "'; "
                    + "$d.InitialDirectory = '" + psDir + "'; "
                    + "$d.Filter = '" + psFilter + "'; "
                    + "$f = New-Object System.Windows.Forms.Form -Property @{TopMost=$true}; "
                    + "if ($d.ShowDialog($f) -eq [System.Windows.Forms.DialogResult]::OK) { [Console]::WriteLine($d.FileName) }";
            Process proc = new ProcessBuilder(
                    "powershell.exe", "-NoLogo", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-STA", "-Command", script)
                    .redirectErrorStream(true)
                    .start();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream is = proc.getInputStream()) {
                byte[] buf = new byte[1024];
                int n;
                while ((n = is.read(buf)) != -1) {
                    out.write(buf, 0, n);
                }
            }
            if (!proc.waitFor(180L, java.util.concurrent.TimeUnit.SECONDS)) {
                proc.destroyForcibly();
                return null;
            }
            String res = sanitizePickedPath(new String(out.toByteArray(), StandardCharsets.UTF_8));
            if (!res.isEmpty() && new File(res).isFile()) {
                return res;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private String openNativeOrSwingDialog(String title, String[] extensions) {
        final String safeTitle = title != null && !title.trim().isEmpty() ? title : "Select File";
        final String[] cleanExts = normalizeCleanExtensions(extensions);

        // 1. Primary path: LWJGL TinyFileDialogs (works even when Java AWT is headless or Minecraft is fullscreen)
        boolean tinyFdCompleted = false;
        try {
            String[] tinyPatterns = null;
            String filterDesc = null;
            if (cleanExts != null && cleanExts.length > 0) {
                tinyPatterns = new String[cleanExts.length];
                StringBuilder desc = new StringBuilder();
                for (int i = 0; i < cleanExts.length; i++) {
                    tinyPatterns[i] = "*." + cleanExts[i];
                    if (i > 0) desc.append(", ");
                    desc.append("*.").append(cleanExts[i]);
                }
                filterDesc = desc.toString();
            }
            long t0 = System.currentTimeMillis();
            File chosen = TinyFD.INSTANCE.openFileSelector(safeTitle, resolveDefaultPickerDir(), tinyPatterns, filterDesc);
            long elapsed = System.currentTimeMillis() - t0;
            if (chosen != null) {
                String p = sanitizePickedPath(chosen.getAbsolutePath());
                if (!p.isEmpty() && new File(p).isFile()) {
                    return p;
                }
            }
            // If TinyFD returned null cleanly after >= 220ms, user explicitly canceled.
            // If chosen != null failed file verification (e.g. non-ASCII path encoding mismatch), fall through.
            tinyFdCompleted = (chosen == null) && (elapsed >= 220L);
        } catch (Throwable ignored) {
            tinyFdCompleted = false;
        }
        if (tinyFdCompleted) {
            return null;
        }

        // 2. Windows UTF-16 PowerShell OpenFileDialog fallback (handles Cyrillic paths & fullscreen cleanly)
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ENGLISH);
        if (os.contains("win") || java.awt.GraphicsEnvironment.isHeadless()) {
            String psPicked = openPowerShellWindowsDialog(safeTitle, cleanExts);
            if (psPicked != null && !psPicked.isEmpty()) {
                return psPicked;
            }
            if (java.awt.GraphicsEnvironment.isHeadless()) {
                return null;
            }
        }

        // 3. AWT / Swing foreground fallback with alwaysOnTop parent frame
        final AtomicReference<String> resRef = new AtomicReference<>(null);
        Runnable swingOrAwtTask = () -> {
            Frame owner = null;
            try {
                try {
                    javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName());
                } catch (Throwable ignored) {
                }
                owner = new Frame(safeTitle);
                owner.setUndecorated(true);
                owner.setAlwaysOnTop(true);
                owner.setLocationRelativeTo(null);

                JFileChooser chooser = new JFileChooser(resolveDefaultPickerDir());
                chooser.setDialogTitle(safeTitle);
                chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
                if (cleanExts != null && cleanExts.length > 0) {
                    chooser.setFileFilter(new FileNameExtensionFilter(String.join(", ", cleanExts), cleanExts));
                }
                if (chooser.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION && chooser.getSelectedFile() != null) {
                    resRef.set(sanitizePickedPath(chooser.getSelectedFile().getAbsolutePath()));
                    return;
                }
            } catch (Throwable ignored) {
            } finally {
                if (owner != null) {
                    try {
                        owner.dispose();
                    } catch (Throwable ignored) {
                    }
                }
            }
            if (resRef.get() == null) {
                Frame fdOwner = null;
                try {
                    fdOwner = new Frame(safeTitle);
                    fdOwner.setAlwaysOnTop(true);
                    FileDialog fd = new FileDialog(fdOwner, safeTitle, FileDialog.LOAD);
                    fd.setDirectory(resolveDefaultPickerDir());
                    if (cleanExts != null && cleanExts.length > 0) {
                        final Set<String> exts = new LinkedHashSet<>();
                        Collections.addAll(exts, cleanExts);
                        fd.setFilenameFilter((dir, name) -> {
                            String low = name.toLowerCase(Locale.ENGLISH);
                            for (String ext : exts) {
                                if (low.endsWith("." + ext)) return true;
                            }
                            return false;
                        });
                    }
                    fd.setVisible(true);
                    String file = fd.getFile();
                    String dir = fd.getDirectory();
                    fd.dispose();
                    if (file != null && dir != null) {
                        resRef.set(sanitizePickedPath(new File(dir, file).getAbsolutePath()));
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (fdOwner != null) {
                        try {
                            fdOwner.dispose();
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        };
        try {
            if (SwingUtilities.isEventDispatchThread()) {
                swingOrAwtTask.run();
            } else {
                SwingUtilities.invokeAndWait(swingOrAwtTask);
            }
        } catch (Throwable ignored) {
        }
        String finalPath = resRef.get();
        if (finalPath == null) {
            finalPath = openPowerShellWindowsDialog(safeTitle, cleanExts);
        }
        return finalPath;
    }

    @Override
    public void pickFileAsync(String title, String[] extensions, Consumer<String> callback) {
        Thread pickerThread = new Thread(() -> {
            String picked = null;
            try {
                picked = openNativeOrSwingDialog(title, extensions);
            } catch (Throwable ignored) {
            }
            final String result = picked;
            if (callback != null) {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null) {
                    mc.addScheduledTask(() -> callback.accept(result));
                } else {
                    callback.accept(result);
                }
            }
        }, "RTConfig-FilePickerAsync");
        pickerThread.setDaemon(true);
        pickerThread.start();
    }

    @Override
    public String pickFile(String title, String[] extensions) {
        final AtomicReference<String> selected = new AtomicReference<>(null);
        Thread pickerThread = new Thread(() -> selected.set(openNativeOrSwingDialog(title, extensions)), "RTConfig-FilePicker");
        pickerThread.setDaemon(true);
        pickerThread.start();
        try {
            pickerThread.join(120000L);
        } catch (InterruptedException ignored) {
        }
        return selected.get();
    }

    public static File getModIconsDir() {
        File dir = new File(cc.polyfrost.oneconfig.internal.config.RTConfigDirs.getRootDir(getSafeMcDataDir()), "rtconfig/icons");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static File getCustomModIconFile(String modName) {
        return new File(getModIconsDir(), sanitizeFileName(modName) + ".png");
    }

    @Override
    public String getCustomModIconPath(String modName) {
        if (modName == null || modName.isEmpty()) return null;
        File f = getCustomModIconFile(modName);
        if (f.isFile()) return f.getAbsolutePath();
        File gif = new File(getModIconsDir(), sanitizeFileName(modName) + ".gif");
        if (gif.isFile()) return gif.getAbsolutePath();
        return null;
    }

    @Override
    public void clearCustomModIcon(String modName) {
        if (modName == null || modName.isEmpty()) return;
        File f = getCustomModIconFile(modName);
        if (f.exists()) f.delete();
        File gif = new File(getModIconsDir(), sanitizeFileName(modName) + ".gif");
        if (gif.exists()) gif.delete();
    }

    // ==================== Studio Openers ====================
    @Override
    public void openModIconEditor(String modName) {
        new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigIconEditorGui(OneConfigGui.create(), modName)), 1);
    }

    @Override
    public void openCrosshairEditor() {
        new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigCrosshairEditorGui(OneConfigGui.create())), 1);
    }

    @Override
    public void openAnimationEditor(int mode) {
        new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigAnimationEditorGui(OneConfigGui.create(), mode)), 1);
    }

    @Override
    public void openLayoutEditor() {
        new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigLayoutGui(OneConfigGui.create())), 1);
    }

    @Override
    public void openBlockPatternEditor() {
        new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigBlockPatternGui(OneConfigGui.create())), 1);
    }

    @Override
    public void openMacroEditor() {
        new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigMacroEditorGui(OneConfigGui.create())), 1);
    }

    @Override
    public void openCursorEditor() {
        new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigCursorEditorGui(OneConfigGui.create())), 1);
    }

    @Override
    public void openMainMenuEditor() {
        new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigMainMenuEditorGui(OneConfigGui.create())), 1);
    }

    @Override
    public void openScreenshotGallery() {
        new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigScreenshotGui(OneConfigGui.create())), 1);
    }

    @Override
    public void openMinigameArcade() {
        new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigMinigameGui(OneConfigGui.create())), 1);
    }

    @Override
    public void openSkinMenu() {
        new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigSkinMenuGui(OneConfigGui.create())), 1);
    }

    // ==================== HUD Copy & Theme Presets ====================
    @Override
    public void copyHudStyleFromFps() {
        RTConfigBuiltinHudsConfig cfg = RTConfigBuiltinHudsConfig.getInstance();
        BasicHud source = cfg.fpsHud;
        if (source == null) return;
        Hud[] targets = new Hud[]{
                cfg.cpsHud,
                cfg.pingHud,
                cfg.coordsHud,
                cfg.speedHud,
                cfg.sessionHud,
                cfg.potionHud,
                cfg.bwResourcesHud,
                cfg.keystrokesHud,
                cfg.armorHud,
                cfg.toggleSprintHud
        };
        for (Hud h : targets) {
            if (h instanceof BasicHud) {
                copyBasicHudStyle(source, (BasicHud) h);
            }
        }
        cfg.save();
        showToast(
                RTConfigI18n.isRussian() ? "Стиль HUD скопирован" : "HUD Style Copied",
                RTConfigI18n.isRussian() ? "Оформление FPS применено ко всем модулям HUD." : "Copied FPS HUD style across all built-in HUDs."
        );
    }

    private void copyBasicHudStyle(BasicHud src, BasicHud dst) {
        try {
            copyField(BasicHud.class, src, dst, "background");
            copyField(BasicHud.class, src, dst, "rounded");
            copyField(BasicHud.class, src, dst, "border");
            copyField(BasicHud.class, src, dst, "cornerRadius");
            copyField(BasicHud.class, src, dst, "borderSize");
            if (!(dst instanceof RTConfigBuiltinHudsConfig.KeystrokesHud)) {
                copyField(BasicHud.class, src, dst, "paddingX");
                copyField(BasicHud.class, src, dst, "paddingY");
            }
            copyField(BasicHud.class, src, dst, "cardStyle");
            copyField(BasicHud.class, src, dst, "dropShadow");
            dst.setScale(src.getScale(), false);
            copyColorField(BasicHud.class, src, dst, "bgColor");
            copyColorField(BasicHud.class, src, dst, "borderColor");

            if (src instanceof TextHud && dst instanceof TextHud) {
                copyColorField(TextHud.class, src, dst, "color");
                copyField(TextHud.class, src, dst, "textType");
                copyField(TextHud.class, src, dst, "modernFont");
            }
            if (src instanceof SingleTextHud && dst instanceof SingleTextHud) {
                copyField(SingleTextHud.class, src, dst, "splitTitleColor");
                copyField(SingleTextHud.class, src, dst, "titleFollowsAccent");
                copyColorField(SingleTextHud.class, src, dst, "titleColor");
                copyField(SingleTextHud.class, src, dst, "brackets");
                copyColorField(SingleTextHud.class, src, dst, "bracketsColor");
                copyField(SingleTextHud.class, src, dst, "titleLocation");
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void applyHudThemeToAll(int themeIndex) {
        RTConfigBuiltinHudsConfig cfg = RTConfigBuiltinHudsConfig.getInstance();
        int accent = RTConfigTheme.accent();
        int accR = (accent >> 16) & 0xFF;
        int accG = (accent >> 8) & 0xFF;
        int accB = accent & 0xFF;
        OneColor bg;
        OneColor border;
        OneColor text;
        OneColor bracket;
        OneColor titleCol;
        boolean rounded = true;
        float radius = 6f;
        boolean hasBorder = true;
        int cardStyle = 1;
        boolean dropShadow = false;
        boolean titleFollowsAccent = true;
        int textType = 1;

        switch (themeIndex) {
            case 1: // Frosted Minimal
                bg = new OneColor(22, 26, 36, 155);
                border = new OneColor(210, 224, 248, 85);
                text = new OneColor(248, 250, 255, 255);
                bracket = new OneColor(160, 200, 255, 255);
                titleCol = new OneColor(160, 200, 255, 255);
                titleFollowsAccent = false;
                radius = 7f;
                cardStyle = 1;
                break;
            case 2: // Neon Accent
                bg = new OneColor(10, 8, 16, 195);
                border = new OneColor(accR, accG, accB, 235);
                text = new OneColor(255, 255, 255, 255);
                bracket = new OneColor(accR, accG, accB, 255);
                titleCol = new OneColor(accR, accG, accB, 255);
                radius = 5.5f;
                cardStyle = 3;
                break;
            case 3: // Clean No-Box
                bg = new OneColor(0, 0, 0, 0);
                border = new OneColor(0, 0, 0, 0);
                text = new OneColor(255, 255, 255, 255);
                bracket = new OneColor(200, 200, 200, 255);
                titleCol = new OneColor(accR, accG, accB, 255);
                hasBorder = false;
                rounded = false;
                cardStyle = 0;
                dropShadow = false;
                break;
            case 4: // Left Accent Bar
                bg = new OneColor(12, 10, 15, 215);
                border = new OneColor(255, 255, 255, 28);
                text = new OneColor(255, 255, 255, 255);
                bracket = new OneColor(accR, accG, accB, 255);
                titleCol = new OneColor(accR, accG, accB, 255);
                radius = 5f;
                cardStyle = 4;
                break;
            case 5: // Minecraft Cobblestone
                bg = new OneColor(58, 56, 58, 235);
                border = new OneColor(138, 136, 138, 255);
                text = new OneColor(255, 255, 255, 255);
                bracket = new OneColor(255, 170, 0, 255);
                titleCol = new OneColor(255, 170, 0, 255);
                radius = 0f;
                rounded = false;
                hasBorder = true;
                cardStyle = 5;
                dropShadow = false;
                titleFollowsAccent = false;
                break;
            case 6: // Full RGB
                bg = new OneColor(255, 45, 95, 195);
                border = new OneColor(255, 255, 255, 245);
                text = new OneColor(255, 255, 255, 255);
                bracket = new OneColor(255, 255, 255, 255);
                titleCol = new OneColor(255, 255, 255, 255);
                radius = 6f;
                rounded = true;
                hasBorder = true;
                cardStyle = 6;
                dropShadow = false;
                break;
            case 7: // Fully Transparent
                bg = new OneColor(0, 0, 0, 0);
                border = new OneColor(0, 0, 0, 0);
                text = new OneColor(255, 255, 255, 255);
                bracket = new OneColor(220, 220, 220, 255);
                titleCol = new OneColor(accR, accG, accB, 255);
                radius = 0f;
                rounded = false;
                hasBorder = false;
                cardStyle = 7;
                dropShadow = false;
                break;
            case 0: // RTConfig Crimson Dark
            default:
                bg = new OneColor(14, 10, 14, 210);
                border = new OneColor(accR, accG, accB, 155);
                text = new OneColor(255, 255, 255, 255);
                bracket = new OneColor(accR, accG, accB, 255);
                titleCol = new OneColor(accR, accG, accB, 255);
                radius = 6f;
                cardStyle = 1;
                break;
        }

        BasicHud[] all = new BasicHud[]{cfg.fpsHud, cfg.cpsHud, cfg.pingHud, cfg.coordsHud, cfg.speedHud, cfg.sessionHud, cfg.potionHud, cfg.bwResourcesHud, cfg.keystrokesHud, cfg.armorHud, cfg.toggleSprintHud};
        for (BasicHud h : all) {
            if (h == null) continue;
            try {
                setField(BasicHud.class, h, "background", themeIndex != 3 && themeIndex != 7);
                setField(BasicHud.class, h, "rounded", rounded);
                setField(BasicHud.class, h, "cornerRadius", radius);
                setField(BasicHud.class, h, "border", hasBorder);
                setField(BasicHud.class, h, "borderSize", 1.1f);
                setField(BasicHud.class, h, "cardStyle", cardStyle);
                setField(BasicHud.class, h, "dropShadow", dropShadow);
                setField(BasicHud.class, h, "bgColor", new OneColor(bg.getRGB()));
                setField(BasicHud.class, h, "borderColor", new OneColor(border.getRGB()));
                if (h instanceof TextHud) {
                    setField(TextHud.class, h, "color", new OneColor(text.getRGB()));
                    setField(TextHud.class, h, "textType", textType);
                    setField(TextHud.class, h, "modernFont", true);
                }
                if (h instanceof SingleTextHud) {
                    setField(SingleTextHud.class, h, "splitTitleColor", true);
                    setField(SingleTextHud.class, h, "titleFollowsAccent", titleFollowsAccent);
                    setField(SingleTextHud.class, h, "titleColor", new OneColor(titleCol.getRGB()));
                    setField(SingleTextHud.class, h, "bracketsColor", new OneColor(bracket.getRGB()));
                }
            } catch (Throwable ignored) {
            }
        }
        cfg.save();
        showToast(
                RTConfigI18n.isRussian() ? "Тема HUD применена" : "HUD Theme Applied",
                RTConfigI18n.isRussian() ? "Оформление обновлено для всех модулей." : "Style applied across all HUD widgets."
        );
    }

    @Override
    public boolean openHudSettingsPage(Hud target) {
        if (target == null) return false;
        RTConfigBuiltinHudsConfig huds = RTConfigBuiltinHudsConfig.getInstance();
        String moduleId = null;
        if (target == huds.fpsHud) moduleId = "hud_fps";
        else if (target == huds.cpsHud) moduleId = "hud_cps";
        else if (target == huds.pingHud) moduleId = "hud_ping";
        else if (target == huds.coordsHud) moduleId = "hud_coords";
        else if (target == huds.speedHud) moduleId = "hud_speed";
        else if (target == huds.sessionHud) moduleId = "hud_session";
        else if (target == huds.potionHud) moduleId = "hud_potion";
        else if (target == huds.bwResourcesHud) moduleId = "hud_bwresources";
        else if (target == huds.keystrokesHud) moduleId = "hud_keystrokes";
        else if (target == huds.armorHud) moduleId = "hud_armor";
        else if (target == huds.toggleSprintHud) moduleId = "hud_togglesprint";

        ModConfigPage page = null;
        if (moduleId != null) {
            OptionPage optPage = openClientModulePage(moduleId);
            if (optPage != null) {
                page = new ModConfigPage(optPage, false, moduleId);
            }
        } else {
            for (Map.Entry<Map.Entry<Field, Object>, Hud> entry : HudCore.huds.entrySet()) {
                if (entry.getValue() == target && entry.getKey() != null && entry.getKey().getValue() instanceof Config) {
                    Config parentCfg = (Config) entry.getKey().getValue();
                    if (parentCfg.mod != null && parentCfg.mod.defaultPage != null) {
                        page = new ModConfigPage(parentCfg.mod.defaultPage, false);
                    }
                    break;
                }
            }
        }
        if (page == null) return false;
        final ModConfigPage finalPage = page;
        final OneConfigGui gui = OneConfigGui.create();
        new TickDelay(() -> {
            Platform.getGuiPlatform().setCurrentScreen(gui);
            gui.openPage(finalPage);
        }, 1);
        return true;
    }

    private static void copyField(Class<?> cls, Object src, Object dst, String name) throws Exception {
        Field f = cls.getDeclaredField(name);
        f.setAccessible(true);
        f.set(dst, f.get(src));
    }

    private static void copyColorField(Class<?> cls, Object src, Object dst, String name) throws Exception {
        Field f = cls.getDeclaredField(name);
        f.setAccessible(true);
        OneColor c = (OneColor) f.get(src);
        if (c != null) {
            f.set(dst, new OneColor(c.getRGB()));
        }
    }

    private static void setField(Class<?> cls, Object dst, String name, Object val) throws Exception {
        Field f = cls.getDeclaredField(name);
        f.setAccessible(true);
        f.set(dst, val);
    }

    @Override
    public void showToast(String title, String message) {
        Notifications.INSTANCE.send(title, message);
    }

    // ==================== Badlion-Style Grouped Client Modules ====================
    @Override
    public List<ClientModuleEntry> getClientModules(String section) {
        RTConfigBuiltinHudsConfig huds = RTConfigBuiltinHudsConfig.getInstance();
        RTConfigVisualsConfig visuals = RTConfigVisualsConfig.getInstance();
        RTConfigInterfaceConfig iface = RTConfigInterfaceConfig.getInstance();
        RTConfigTweaksConfig tweaks = RTConfigTweaksConfig.getInstance();
        RTConfigOptimizationConfig opt = RTConfigOptimizationConfig.getInstance();
        RTConfigMainMenuConfig menu = RTConfigMainMenuConfig.getInstance();
        RTConfigCursorConfig cursor = RTConfigCursorConfig.getInstance();

        boolean all = section == null || "ALL".equalsIgnoreCase(section);
        List<ClientModuleEntry> out = new ArrayList<>();

        if (all || "HUD".equalsIgnoreCase(section)) {
            out.add(modEntry("hud_fps", "HUD", "FPS Counter", "Real-time frame rate counter with health tint.", SVGs.GAUGE_FILL.filePath, "HUDs", huds.fpsHud.isEnabled(), true, false, ""));
            out.add(modEntry("hud_cps", "HUD", "CPS Counter", "Tracks left & right mouse clicks per second.", SVGs.KEYSTROKE.filePath, "HUDs", huds.cpsHud.isEnabled(), true, false, ""));
            out.add(modEntry("hud_ping", "HUD", "Ping Counter", "Server connection latency in milliseconds.", SVGs.GAUGE_FILL.filePath, "HUDs", huds.pingHud.isEnabled(), true, false, ""));
            out.add(modEntry("hud_coords", "HUD", "Coordinates", "XYZ block coordinates, compass & Nether coords.", SVGs.PICKER.filePath, "HUDs", huds.coordsHud.isEnabled(), true, false, ""));
            out.add(modEntry("hud_speed", "HUD", "Speed Meter", "Live horizontal or 3D movement speed (b/s).", SVGs.ARROWS_CLOCKWISE_BOLD.filePath, "HUDs", huds.speedHud.isEnabled(), true, false, ""));
            out.add(modEntry("hud_session", "HUD", "Session Timer", "Session duration, server & total playtime.", SVGs.HISTORY.filePath, "HUDs", huds.sessionHud.isEnabled(), true, false, ""));
            out.add(modEntry("hud_potion", "HUD", "Potion Status", "Active potion effects with timers & progress bars.", SVGs.APERTURE_FILL.filePath, "HUDs", huds.potionHud.isEnabled(), true, false, ""));
            out.add(modEntry("hud_bwresources", "HUD", "Resources", "Counts Iron, Gold, Diamond & Emerald in inventory.", SVGs.BOX.filePath, "HUDs", huds.bwResourcesHud.isEnabled(), true, false, ""));
            out.add(modEntry("hud_keystrokes", "HUD", "Keystrokes", "Animated WASD, click CPS & spacebar overlay.", SVGs.KEYSTROKE.filePath, "HUDs", huds.keystrokesHud.isEnabled(), true, false, ""));
            out.add(modEntry("hud_armor", "HUD", "Armor Status", "Equipped armor & held item durability tracker.", SVGs.BOX.filePath, "HUDs", huds.armorHud.isEnabled(), true, false, ""));
            out.add(modEntry("hud_togglesprint", "HUD", "Toggle Sprint", "Auto-sprint & optional toggle-sneak status HUD.", SVGs.ARROWS_CLOCKWISE_BOLD.filePath, "HUDs", huds.toggleSprintHud.isEnabled(), true, false, ""));
            out.add(modEntry("hud_chat", "HUD", "Animated Chat", "Chat animation, transparent backdrop, copy & peek.", SVGs.TEXT_INPUT.filePath, "Interface", iface.enabled && RTConfigInterfaceConfig.animatedChat, true, true, "anim_chat"));
            out.add(modEntry("hud_tab", "HUD", "Animated Tab", "Tab transition FX, numeric latency & outlines.", SVGs.USERS_02.filePath, "Interface", iface.enabled && RTConfigInterfaceConfig.animatedTab, true, false, "anim_tab"));
            out.add(modEntry("hud_scoreboard", "HUD", "Scoreboard", "Styled sidebar card, opacity & hide red numbers.", SVGs.LAYOUT_ALT.filePath, "Interface", iface.enabled && RTConfigInterfaceConfig.scoreboardCustomEnabled, true, false, "layout"));
            out.add(modEntry("hud_hotbar", "HUD", "Hotbar & Bars", "Custom hotbar style plus Terrarian, Amethyst & Clear hearts, food & XP bars.", SVGs.LAYOUT_ALT.filePath, "Interface", iface.enabled && (RTConfigInterfaceConfig.hotbarStyle > 0 || RTConfigInterfaceConfig.heartsTheme > 0 || RTConfigInterfaceConfig.foodTheme > 0 || RTConfigInterfaceConfig.xpBarTheme > 0), true, false, "layout"));
            out.add(modEntry("hud_layout", "HUD", "HUD Layout", "Drag and scale Chat, Tab, Scoreboard & Hotbar.", SVGs.LAYOUT_ALT.filePath, "Interface", iface.enabled, true, false, "layout"));
        }

        if (all || "VISUAL".equalsIgnoreCase(section)) {
            out.add(modEntry("vis_crosshair", "VISUAL", "Crosshair", "Grid-art & 16-frame animated crosshair editor.", SVGs.APERTURE_FILL.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.customCrosshairEnabled, true, false, "crosshair"));
            out.add(modEntry("vis_hitcolor", "VISUAL", "Hit Color", "Custom tint & opacity when entities take damage.", SVGs.PAINT_BRUSH_BROAD_FILL.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.customHitColorEnabled, true, false, ""));
            out.add(modEntry("vis_timeweather", "VISUAL", "Atmosphere", "Lock client world time and weather cleanly.", SVGs.APERTURE_FILL.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.timeChangerEnabled, true, false, ""));
            out.add(modEntry("vis_zoom", "VISUAL", "Smooth Zoom", "Optical FOV zoom with scroll magnification.", SVGs.MAGNIFYING_GLASS_BOLD.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.zoomEnabled, true, true, ""));
            out.add(modEntry("vis_motionblur", "VISUAL", "Motion Blur", "Shader-safe world-only FBO motion blur.", SVGs.APERTURE_FILL.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.motionBlurEnabled, true, false, ""));
            out.add(modEntry("vis_fullbright", "VISUAL", "Fullbright", "Max night gamma boost & no damage camera shake.", SVGs.EYE.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.fullbrightEnabled, true, false, ""));
            out.add(modEntry("vis_freelook", "VISUAL", "FreeLook", "Free 360-degree camera in Hold or Toggle mode.", SVGs.EYE.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.freeLookEnabled, true, true, ""));
            out.add(modEntry("vis_blockoverlay", "VISUAL", "Block Overlay", "Shader-safe block outlines & blinking pattern.", SVGs.BOX.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.blockOverlayEnabled, true, false, "blockpattern"));
            out.add(modEntry("vis_entityoverlay", "VISUAL", "Entity Overlay", "Highlights entities inside attack reach range.", SVGs.USERS_02.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.entityOverlayEnabled, true, false, ""));
            out.add(modEntry("vis_killeffects", "VISUAL", "Kill Effects", "Cube Shatter, Lightning & Soul Vortex FX.", SVGs.APERTURE_FILL.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.killEffectsEnabled, true, false, ""));
            out.add(modEntry("vis_inventory", "VISUAL", "Inventory", "Themed containers, hover glow & top header.", SVGs.BOX.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.inventoryStyleEnabled, true, false, ""));
            out.add(modEntry("vis_viewmodel", "VISUAL", "Viewmodel", "First-person hand offset, scale, swing speed & low fire.", SVGs.BOX.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.viewmodelEnabled, true, false, ""));
            out.add(modEntry("vis_chunkanim", "VISUAL", "Chunk Animator", "Smooth slide-in animation for loaded chunks.", SVGs.APERTURE_FILL.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.chunkAnimatorEnabled, true, false, ""));
            out.add(modEntry("vis_mcfont", "VISUAL", "Global Font", "Switch Minecraft & UI font between Vanilla, Serif, Sharp, and Simple.", SVGs.TEXT_INPUT.filePath, "Interface", iface.enabled && RTConfigInterfaceConfig.getActiveFontEngine() != 0, true, false, ""));
            out.add(modEntry("vis_customskin", "VISUAL", "Skins", "Custom skin & Mojang cape manager via nick or PNG.", SVGs.USERS_02.filePath, "Visuals", visuals.enabled && RTConfigVisualsConfig.customSkinEnabled, true, false, "skinmenu"));
        }

        if (all || "MISC".equalsIgnoreCase(section)) {
            out.add(modEntry("misc_fastbuy", "MISC", "Fast Buy", "Hold-to-buy in Bedwars with exact block caps.", SVGs.BOX.filePath, "Tweaks", tweaks.enabled && RTConfigTweaksConfig.fastBuyEnabled, true, true, ""));
            out.add(modEntry("misc_hitdelay", "MISC", "Hit Delay", "Removes 1.8.9 10-tick swing delay after misses.", SVGs.APERTURE_FILL.filePath, "Tweaks", tweaks.enabled && RTConfigTweaksConfig.hitDelayFixEnabled, true, false, ""));
            out.add(modEntry("misc_mousetweaks", "MISC", "MouseTweaks", "Shift-drag, scroll push/pull & Shift+RMB move.", SVGs.PICKER.filePath, "Tweaks", tweaks.enabled && RTConfigTweaksConfig.mouseTweaksEnabled, true, false, ""));
            out.add(modEntry("misc_minigame", "MISC", "Arcade", "Tetris, Ping-Pong (Bot & MP), Flappy Bird & Snake.", SVGs.BOX.filePath, "Tweaks", tweaks.enabled && RTConfigTweaksConfig.minigameEnabled, true, true, "minigame"));
            out.add(modEntry("misc_macros", "MISC", "ChatMacros", "Bind chat commands with cooldowns & quick keys.", SVGs.NOTE_PENCIL_BOLD.filePath, "Tweaks", tweaks.enabled, true, false, "macros"));
            out.add(modEntry("misc_autogg", "MISC", "Auto-GG", "Send custom GG messages on one keypress.", SVGs.TEXT_INPUT.filePath, "Tweaks", tweaks.enabled && RTConfigTweaksConfig.autoGgEnabled, true, true, ""));
            out.add(modEntry("misc_mentions", "MISC", "Mention Alert", "Highlights IGN/keyword mentions with alerts.", SVGs.WARNING.filePath, "Tweaks", tweaks.enabled && RTConfigTweaksConfig.mentionHighlightEnabled, true, false, ""));
            out.add(modEntry("misc_screenshots", "MISC", "Screenshots", "In-game screenshot gallery, zoom & clipboard.", SVGs.APERTURE_FILL.filePath, "Tweaks", tweaks.enabled && RTConfigTweaksConfig.screenshotHelperEnabled, true, true, "screenshots"));
            out.add(modEntry("misc_reconnect", "MISC", "Auto Reconnect", "Auto-reconnect countdown & quick Reconnect button.", SVGs.ARROWS_CLOCKWISE_BOLD.filePath, "Tweaks", tweaks.enabled && RTConfigTweaksConfig.autoReconnectEnabled, true, false, ""));
            out.add(modEntry("misc_backup", "MISC", "Config Backup", "Auto-backup configs and profiles on game exit.", SVGs.BOX.filePath, "Tweaks", tweaks.enabled && RTConfigTweaksConfig.autoBackupOnExit, true, false, ""));
            out.add(modEntry("misc_optimizer", "MISC", "Optimizer", "Entity culling, particle cap, RAM free & ping opt.", SVGs.GAUGE_FILL.filePath, "Optimizer", opt.enabled, true, false, ""));
            out.add(modEntry("misc_mainmenu", "MISC", "Main Menu", "Custom menu layout, wallpapers & themes.", SVGs.LAYOUT_ALT.filePath, "Main Menu", menu.enabled && RTConfigMainMenuConfig.customMenuEnabled, true, false, "mainmenu"));
            out.add(modEntry("misc_loading", "MISC", "Loading", "Themed splash & world-load bar with tips.", SVGs.APERTURE_FILL.filePath, "Main Menu", menu.enabled && RTConfigMainMenuConfig.betterLoadingEnabled, true, false, ""));
            out.add(modEntry("misc_proxy", "MISC", "Proxy Manager", "SOCKS5/SOCKS4/HTTP proxies with ping check.", SVGs.MENU_EARTH.filePath, "Network", RTConfigProxyManager.isActive(), true, false, "proxy"));
            out.add(modEntry("misc_version", "MISC", "Version Manager", "Switch protocol version up to 26.3.", SVGs.ARROWS_CLOCKWISE_BOLD.filePath, "Network", RTConfigVersionManager.isOverrideEnabled(), true, false, "version"));
            out.add(modEntry("vis_cursor", "MISC", "Custom Cursor", "Vector & 16x16 GUI cursor & click animations.", SVGs.PICKER.filePath, "Custom Cursor", cursor.enabled && RTConfigCursorConfig.customCursorEnabled, true, false, "cursor"));
        }

        return out;
    }

    private ClientModuleEntry modEntry(String id, String section, String name, String description, String svgPath,
                                       String modIconGroup, boolean enabled, boolean canToggle, boolean bindIsAction, String studioActionId) {
        return new ClientModuleEntry(
                id,
                section,
                name,
                description,
                svgPath,
                modIconGroup,
                enabled,
                canToggle,
                getClientModuleBindCode(id),
                bindIsAction,
                studioActionId
        );
    }

    public String getClientModuleDisplayName(String id) {
        for (ClientModuleEntry e : getClientModules("ALL")) {
            if (e.id.equals(id)) {
                return RTConfigI18n.tr(e.name);
            }
        }
        return id != null ? id : "Module";
    }

    @Override
    public boolean isClientModuleEnabled(String id) {
        if (id == null) return false;
        RTConfigBuiltinHudsConfig huds = RTConfigBuiltinHudsConfig.getInstance();
        RTConfigVisualsConfig visuals = RTConfigVisualsConfig.getInstance();
        RTConfigInterfaceConfig iface = RTConfigInterfaceConfig.getInstance();
        RTConfigTweaksConfig tweaks = RTConfigTweaksConfig.getInstance();
        RTConfigOptimizationConfig opt = RTConfigOptimizationConfig.getInstance();
        RTConfigMainMenuConfig menu = RTConfigMainMenuConfig.getInstance();
        RTConfigCursorConfig cursor = RTConfigCursorConfig.getInstance();

        switch (id) {
            case "hud_fps": return huds.fpsHud.isEnabled();
            case "hud_cps": return huds.cpsHud.isEnabled();
            case "hud_ping": return huds.pingHud.isEnabled();
            case "hud_coords": return huds.coordsHud.isEnabled();
            case "hud_speed": return huds.speedHud.isEnabled();
            case "hud_session": return huds.sessionHud.isEnabled();
            case "hud_potion": return huds.potionHud.isEnabled();
            case "hud_bwresources": return huds.bwResourcesHud.isEnabled();
            case "hud_keystrokes": return huds.keystrokesHud.isEnabled();
            case "hud_armor": return huds.armorHud.isEnabled();
            case "hud_togglesprint": return huds.toggleSprintHud.isEnabled();
            case "hud_chat": return iface.enabled && RTConfigInterfaceConfig.animatedChat;
            case "hud_tab": return iface.enabled && RTConfigInterfaceConfig.animatedTab;
            case "hud_scoreboard": return iface.enabled && RTConfigInterfaceConfig.scoreboardCustomEnabled;
            case "hud_hotbar": return iface.enabled && (RTConfigInterfaceConfig.hotbarStyle > 0 || RTConfigInterfaceConfig.heartsTheme > 0 || RTConfigInterfaceConfig.foodTheme > 0 || RTConfigInterfaceConfig.xpBarTheme > 0);
            case "hud_layout": return iface.enabled;

            case "vis_crosshair": return visuals.enabled && RTConfigVisualsConfig.customCrosshairEnabled;
            case "vis_hitcolor": return visuals.enabled && RTConfigVisualsConfig.customHitColorEnabled;
            case "vis_timeweather": return visuals.enabled && RTConfigVisualsConfig.timeChangerEnabled;
            case "vis_zoom": return visuals.enabled && RTConfigVisualsConfig.zoomEnabled;
            case "vis_motionblur": return visuals.enabled && RTConfigVisualsConfig.motionBlurEnabled;
            case "vis_fullbright": return visuals.enabled && RTConfigVisualsConfig.fullbrightEnabled;
            case "vis_freelook": return visuals.enabled && RTConfigVisualsConfig.freeLookEnabled;
            case "vis_blockoverlay": return visuals.enabled && RTConfigVisualsConfig.blockOverlayEnabled;
            case "vis_entityoverlay": return visuals.enabled && RTConfigVisualsConfig.entityOverlayEnabled;
            case "vis_killeffects": return visuals.enabled && RTConfigVisualsConfig.killEffectsEnabled;
            case "vis_inventory": return visuals.enabled && RTConfigVisualsConfig.inventoryStyleEnabled;
            case "vis_viewmodel": return visuals.enabled && RTConfigVisualsConfig.viewmodelEnabled;
            case "vis_chunkanim": return visuals.enabled && RTConfigVisualsConfig.chunkAnimatorEnabled;
            case "vis_mcfont": return iface.enabled && RTConfigInterfaceConfig.getActiveFontEngine() != 0;
            case "vis_customskin": return visuals.enabled && RTConfigVisualsConfig.customSkinEnabled;
            case "vis_cursor": return cursor.enabled && RTConfigCursorConfig.customCursorEnabled;

            case "misc_fastbuy": return tweaks.enabled && RTConfigTweaksConfig.fastBuyEnabled;
            case "misc_hitdelay": return tweaks.enabled && RTConfigTweaksConfig.hitDelayFixEnabled;
            case "misc_mousetweaks": return tweaks.enabled && RTConfigTweaksConfig.mouseTweaksEnabled;
            case "misc_minigame": return tweaks.enabled && RTConfigTweaksConfig.minigameEnabled;
            case "misc_macros": return tweaks.enabled;
            case "misc_autogg": return tweaks.enabled && RTConfigTweaksConfig.autoGgEnabled;
            case "misc_mentions": return tweaks.enabled && RTConfigTweaksConfig.mentionHighlightEnabled;
            case "misc_screenshots": return tweaks.enabled && RTConfigTweaksConfig.screenshotHelperEnabled;
            case "misc_reconnect": return tweaks.enabled && RTConfigTweaksConfig.autoReconnectEnabled;
            case "misc_backup": return tweaks.enabled && RTConfigTweaksConfig.autoBackupOnExit;
            case "misc_optimizer": return opt.enabled;
            case "misc_mainmenu": return menu.enabled && RTConfigMainMenuConfig.customMenuEnabled;
            case "misc_loading": return menu.enabled && RTConfigMainMenuConfig.betterLoadingEnabled;
            case "misc_proxy": return RTConfigProxyManager.isActive();
            case "misc_version": return RTConfigVersionManager.isOverrideEnabled();
            default: return false;
        }
    }

    @Override
    public boolean toggleClientModule(String id) {
        if (id == null) return false;
        RTConfigBuiltinHudsConfig huds = RTConfigBuiltinHudsConfig.getInstance();
        RTConfigVisualsConfig visuals = RTConfigVisualsConfig.getInstance();
        RTConfigInterfaceConfig iface = RTConfigInterfaceConfig.getInstance();
        RTConfigTweaksConfig tweaks = RTConfigTweaksConfig.getInstance();
        RTConfigOptimizationConfig opt = RTConfigOptimizationConfig.getInstance();
        RTConfigMainMenuConfig menu = RTConfigMainMenuConfig.getInstance();
        RTConfigCursorConfig cursor = RTConfigCursorConfig.getInstance();

        boolean result = false;
        switch (id) {
            case "hud_fps": huds.fpsHud.setEnabled(!huds.fpsHud.isEnabled()); huds.save(); return huds.fpsHud.isEnabled();
            case "hud_cps": huds.cpsHud.setEnabled(!huds.cpsHud.isEnabled()); huds.save(); return huds.cpsHud.isEnabled();
            case "hud_ping": huds.pingHud.setEnabled(!huds.pingHud.isEnabled()); huds.save(); return huds.pingHud.isEnabled();
            case "hud_coords": huds.coordsHud.setEnabled(!huds.coordsHud.isEnabled()); huds.save(); return huds.coordsHud.isEnabled();
            case "hud_speed": huds.speedHud.setEnabled(!huds.speedHud.isEnabled()); huds.save(); return huds.speedHud.isEnabled();
            case "hud_session": huds.sessionHud.setEnabled(!huds.sessionHud.isEnabled()); huds.save(); return huds.sessionHud.isEnabled();
            case "hud_potion": huds.potionHud.setEnabled(!huds.potionHud.isEnabled()); huds.save(); return huds.potionHud.isEnabled();
            case "hud_bwresources": huds.bwResourcesHud.setEnabled(!huds.bwResourcesHud.isEnabled()); huds.save(); return huds.bwResourcesHud.isEnabled();
            case "hud_keystrokes": huds.keystrokesHud.setEnabled(!huds.keystrokesHud.isEnabled()); huds.save(); return huds.keystrokesHud.isEnabled();
            case "hud_armor": huds.armorHud.setEnabled(!huds.armorHud.isEnabled()); huds.save(); return huds.armorHud.isEnabled();
            case "hud_togglesprint": huds.toggleSprintHud.setEnabled(!huds.toggleSprintHud.isEnabled()); huds.save(); return huds.toggleSprintHud.isEnabled();
            case "hud_chat":
                if (!iface.enabled) iface.enabled = true;
                RTConfigInterfaceConfig.animatedChat = !RTConfigInterfaceConfig.animatedChat;
                iface.save();
                return RTConfigInterfaceConfig.animatedChat;
            case "hud_tab":
                if (!iface.enabled) iface.enabled = true;
                RTConfigInterfaceConfig.animatedTab = !RTConfigInterfaceConfig.animatedTab;
                iface.save();
                return RTConfigInterfaceConfig.animatedTab;
            case "hud_scoreboard":
                if (!iface.enabled) iface.enabled = true;
                RTConfigInterfaceConfig.scoreboardCustomEnabled = !RTConfigInterfaceConfig.scoreboardCustomEnabled;
                iface.save();
                return RTConfigInterfaceConfig.scoreboardCustomEnabled;
            case "hud_hotbar":
                if (!iface.enabled) iface.enabled = true;
                boolean hotbarOn = RTConfigInterfaceConfig.hotbarStyle > 0 || RTConfigInterfaceConfig.heartsTheme > 0
                        || RTConfigInterfaceConfig.foodTheme > 0 || RTConfigInterfaceConfig.xpBarTheme > 0;
                if (hotbarOn) {
                    RTConfigInterfaceConfig.hotbarStyle = 0;
                    RTConfigInterfaceConfig.heartsTheme = 0;
                    RTConfigInterfaceConfig.foodTheme = 0;
                    RTConfigInterfaceConfig.xpBarTheme = 0;
                } else {
                    RTConfigInterfaceConfig.hotbarStyle = 1;
                }
                iface.save();
                return !hotbarOn;
            case "hud_layout":
                iface.enabled = !iface.enabled;
                RTConfigInterfaceConfig.syncThemeFontState();
                iface.save();
                return iface.enabled;

            case "vis_crosshair":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.customCrosshairEnabled = !RTConfigVisualsConfig.customCrosshairEnabled;
                visuals.save();
                return RTConfigVisualsConfig.customCrosshairEnabled;
            case "vis_hitcolor":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.customHitColorEnabled = !RTConfigVisualsConfig.customHitColorEnabled;
                visuals.save();
                return RTConfigVisualsConfig.customHitColorEnabled;
            case "vis_timeweather":
                if (!visuals.enabled) visuals.enabled = true;
                boolean twNext = !(RTConfigVisualsConfig.timeChangerEnabled || RTConfigVisualsConfig.weatherChangerEnabled);
                RTConfigVisualsConfig.timeChangerEnabled = twNext;
                RTConfigVisualsConfig.weatherChangerEnabled = twNext;
                visuals.save();
                return twNext;
            case "vis_zoom":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.zoomEnabled = !RTConfigVisualsConfig.zoomEnabled;
                visuals.save();
                return RTConfigVisualsConfig.zoomEnabled;
            case "vis_motionblur":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.motionBlurEnabled = !RTConfigVisualsConfig.motionBlurEnabled;
                visuals.save();
                return RTConfigVisualsConfig.motionBlurEnabled;
            case "vis_fullbright":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.fullbrightEnabled = !RTConfigVisualsConfig.fullbrightEnabled;
                visuals.save();
                return RTConfigVisualsConfig.fullbrightEnabled;
            case "vis_freelook":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.freeLookEnabled = !RTConfigVisualsConfig.freeLookEnabled;
                visuals.save();
                return RTConfigVisualsConfig.freeLookEnabled;
            case "vis_blockoverlay":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.blockOverlayEnabled = !RTConfigVisualsConfig.blockOverlayEnabled;
                visuals.save();
                return RTConfigVisualsConfig.blockOverlayEnabled;
            case "vis_entityoverlay":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.entityOverlayEnabled = !RTConfigVisualsConfig.entityOverlayEnabled;
                visuals.save();
                return RTConfigVisualsConfig.entityOverlayEnabled;
            case "vis_killeffects":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.killEffectsEnabled = !RTConfigVisualsConfig.killEffectsEnabled;
                visuals.save();
                return RTConfigVisualsConfig.killEffectsEnabled;
            case "vis_inventory":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.inventoryStyleEnabled = !RTConfigVisualsConfig.inventoryStyleEnabled;
                visuals.save();
                return RTConfigVisualsConfig.inventoryStyleEnabled;
            case "vis_viewmodel":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.viewmodelEnabled = !RTConfigVisualsConfig.viewmodelEnabled;
                visuals.save();
                return RTConfigVisualsConfig.viewmodelEnabled;
            case "vis_chunkanim":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.chunkAnimatorEnabled = !RTConfigVisualsConfig.chunkAnimatorEnabled;
                visuals.save();
                return RTConfigVisualsConfig.chunkAnimatorEnabled;
            case "vis_mcfont":
                if (!iface.enabled) iface.enabled = true;
                RTConfigInterfaceConfig.gameFontEngine = (RTConfigInterfaceConfig.gameFontEngine == 0) ? 3 : 0;
                RTConfigInterfaceConfig.customGameFontEnabled = (RTConfigInterfaceConfig.gameFontEngine != 0);
                RTConfigInterfaceConfig.syncThemeFontState();
                iface.save();
                return RTConfigInterfaceConfig.customGameFontEnabled;
            case "vis_customskin":
                if (!visuals.enabled) visuals.enabled = true;
                RTConfigVisualsConfig.customSkinEnabled = !RTConfigVisualsConfig.customSkinEnabled;
                visuals.save();
                if (RTConfigVisualsConfig.customSkinEnabled) {
                    RTConfigSkinManager.INSTANCE.reloadFromConfig(false);
                }
                return RTConfigVisualsConfig.customSkinEnabled;
            case "vis_cursor":
                if (!cursor.enabled) cursor.enabled = true;
                RTConfigCursorConfig.customCursorEnabled = !RTConfigCursorConfig.customCursorEnabled;
                cursor.save();
                return RTConfigCursorConfig.customCursorEnabled;

            case "misc_fastbuy":
                if (!tweaks.enabled) tweaks.enabled = true;
                RTConfigTweaksConfig.fastBuyEnabled = !RTConfigTweaksConfig.fastBuyEnabled;
                tweaks.save();
                return RTConfigTweaksConfig.fastBuyEnabled;
            case "misc_hitdelay":
                if (!tweaks.enabled) tweaks.enabled = true;
                RTConfigTweaksConfig.hitDelayFixEnabled = !RTConfigTweaksConfig.hitDelayFixEnabled;
                tweaks.save();
                return RTConfigTweaksConfig.hitDelayFixEnabled;
            case "misc_mousetweaks":
                if (!tweaks.enabled) tweaks.enabled = true;
                RTConfigTweaksConfig.mouseTweaksEnabled = !RTConfigTweaksConfig.mouseTweaksEnabled;
                tweaks.save();
                return RTConfigTweaksConfig.mouseTweaksEnabled;
            case "misc_minigame":
                if (!tweaks.enabled) tweaks.enabled = true;
                RTConfigTweaksConfig.minigameEnabled = !RTConfigTweaksConfig.minigameEnabled;
                tweaks.save();
                return RTConfigTweaksConfig.minigameEnabled;
            case "misc_macros":
                tweaks.enabled = !tweaks.enabled;
                tweaks.save();
                return tweaks.enabled;
            case "misc_autogg":
                if (!tweaks.enabled) tweaks.enabled = true;
                RTConfigTweaksConfig.autoGgEnabled = !RTConfigTweaksConfig.autoGgEnabled;
                tweaks.save();
                return RTConfigTweaksConfig.autoGgEnabled;
            case "misc_mentions":
                if (!tweaks.enabled) tweaks.enabled = true;
                boolean mNext = !RTConfigTweaksConfig.mentionHighlightEnabled;
                RTConfigTweaksConfig.mentionHighlightEnabled = mNext;
                RTConfigTweaksConfig.mentionAlertEnabled = mNext;
                tweaks.save();
                return mNext;
            case "misc_screenshots":
                if (!tweaks.enabled) tweaks.enabled = true;
                RTConfigTweaksConfig.screenshotHelperEnabled = !RTConfigTweaksConfig.screenshotHelperEnabled;
                tweaks.save();
                return RTConfigTweaksConfig.screenshotHelperEnabled;
            case "misc_reconnect":
                if (!tweaks.enabled) tweaks.enabled = true;
                RTConfigTweaksConfig.autoReconnectEnabled = !RTConfigTweaksConfig.autoReconnectEnabled;
                tweaks.save();
                return RTConfigTweaksConfig.autoReconnectEnabled;
            case "misc_backup":
                if (!tweaks.enabled) tweaks.enabled = true;
                RTConfigTweaksConfig.autoBackupOnExit = !RTConfigTweaksConfig.autoBackupOnExit;
                tweaks.save();
                return RTConfigTweaksConfig.autoBackupOnExit;
            case "misc_optimizer":
                opt.enabled = !opt.enabled;
                opt.save();
                return opt.enabled;
            case "misc_mainmenu":
                if (!menu.enabled) menu.enabled = true;
                RTConfigMainMenuConfig.customMenuEnabled = !RTConfigMainMenuConfig.customMenuEnabled;
                menu.save();
                return RTConfigMainMenuConfig.customMenuEnabled;
            case "misc_loading":
                if (!menu.enabled) menu.enabled = true;
                RTConfigMainMenuConfig.betterLoadingEnabled = !RTConfigMainMenuConfig.betterLoadingEnabled;
                menu.save();
                return RTConfigMainMenuConfig.betterLoadingEnabled;
            case "misc_proxy":
                RTConfigProxyManager.setEnabled(!RTConfigProxyManager.isEnabled());
                return RTConfigProxyManager.isActive();
            case "misc_version":
                if (RTConfigVersionManager.isOverrideEnabled()) {
                    RTConfigVersionManager.resetToNative();
                } else {
                    new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigVersionGui(OneConfigGui.create())), 1);
                }
                return RTConfigVersionManager.isOverrideEnabled();
            default:
                return result;
        }
    }

    private OneKeyBind getPrimaryBindForModule(String id) {
        if ("vis_zoom".equals(id)) return RTConfigVisualsConfig.zoomKeyBind;
        if ("vis_freelook".equals(id)) return RTConfigVisualsConfig.freeLookKeyBind;
        if ("misc_fastbuy".equals(id)) return RTConfigTweaksConfig.fastBuyHoldBind;
        if ("misc_minigame".equals(id)) return RTConfigTweaksConfig.minigameOpenKeyBind;
        if ("misc_autogg".equals(id)) return RTConfigTweaksConfig.autoGgKeyBind;
        if ("misc_screenshots".equals(id)) return RTConfigTweaksConfig.screenshotViewerKeyBind;
        if ("hud_chat".equals(id)) return RTConfigInterfaceConfig.chatPeekKeyBind;
        return null;
    }

    @Override
    public int getClientModuleBindCode(String id) {
        OneKeyBind primary = getPrimaryBindForModule(id);
        if (primary != null) {
            List<Integer> keys = primary.getKeyBinds();
            return (keys != null && !keys.isEmpty() && keys.get(0) != null) ? keys.get(0) : 0;
        }
        return RTConfigTweaks.INSTANCE.getModuleToggleBind(id);
    }

    @Override
    public void setClientModuleBindCode(String id, int keyCode) {
        OneKeyBind primary = getPrimaryBindForModule(id);
        if (primary != null) {
            primary.clearKeys();
            if (keyCode != 0) {
                primary.addKey(keyCode);
            }
            if (id.startsWith("vis_")) RTConfigVisualsConfig.getInstance().save();
            else if (id.startsWith("misc_")) RTConfigTweaksConfig.getInstance().save();
            else if (id.startsWith("hud_")) RTConfigInterfaceConfig.getInstance().save();
            return;
        }
        RTConfigTweaks.INSTANCE.setModuleToggleBind(id, keyCode);
    }

    @Override
    public String formatKeyCode(int keyCode) {
        return RTConfigTweaks.formatKeyCode(keyCode);
    }

    @Override
    public OptionPage openClientModulePage(String id) {
        if (id == null) return null;
        RTConfigBuiltinHudsConfig huds = RTConfigBuiltinHudsConfig.getInstance();
        RTConfigVisualsConfig visuals = RTConfigVisualsConfig.getInstance();
        RTConfigInterfaceConfig iface = RTConfigInterfaceConfig.getInstance();
        RTConfigTweaksConfig tweaks = RTConfigTweaksConfig.getInstance();
        RTConfigOptimizationConfig opt = RTConfigOptimizationConfig.getInstance();
        RTConfigMainMenuConfig menu = RTConfigMainMenuConfig.getInstance();
        RTConfigCursorConfig cursor = RTConfigCursorConfig.getInstance();

        String title = getClientModuleDisplayName(id);
        switch (id) {
            case "hud_fps": return buildSingleHudPage(title, huds, huds.fpsHud, "Performance");
            case "hud_cps": return buildSingleHudPage(title, huds, huds.cpsHud, "Combat");
            case "hud_ping": return buildSingleHudPage(title, huds, huds.pingHud, "Performance");
            case "hud_coords": return buildSingleHudPage(title, huds, huds.coordsHud, "World");
            case "hud_speed": return buildSingleHudPage(title, huds, huds.speedHud, "Movement");
            case "hud_session": return buildSingleHudPage(title, huds, huds.sessionHud, "Session");
            case "hud_potion": return buildSingleHudPage(title, huds, huds.potionHud, "Combat");
            case "hud_bwresources": return buildSingleHudPage(title, huds, huds.bwResourcesHud, "Combat");
            case "hud_keystrokes": return buildSingleHudPage(title, huds, huds.keystrokesHud, "Combat");
            case "hud_armor": return buildSingleHudPage(title, huds, huds.armorHud, "Combat");
            case "hud_togglesprint": return buildSingleHudPage(title, huds, huds.toggleSprintHud, "Movement");
            case "hud_chat": return buildSingleCategoryPage(title, iface, new String[]{"Animated Chat"}, null);
            case "hud_tab": return buildSingleCategoryPage(title, iface, new String[]{"Animated Tab", "Tab Ping"}, null);
            case "hud_scoreboard": return buildSingleCategoryPage(title, iface, new String[]{"Scoreboard"}, null);
            case "hud_hotbar": return buildSingleCategoryPage(title, iface, new String[]{"Hotbar & Bars"}, null);
            case "hud_layout": return buildSingleCategoryPage(title, iface, new String[]{"HUD Layout"}, null);

            case "vis_crosshair": return buildSingleCategoryPage(title, visuals, new String[]{"Crosshair"}, null);
            case "vis_hitcolor": return buildSingleCategoryPage(title, visuals, new String[]{"Hit Color"}, null);
            case "vis_timeweather": return buildSingleCategoryPage(title, visuals, new String[]{"Atmosphere"}, null);
            case "vis_zoom": return buildSingleCategoryPage(title, visuals, new String[]{"Camera"}, new String[]{"Zoom"});
            case "vis_motionblur": return buildSingleCategoryPage(title, visuals, new String[]{"Camera"}, new String[]{"Motion Blur"});
            case "vis_fullbright": return buildSingleCategoryPage(title, visuals, new String[]{"Visibility"}, null);
            case "vis_freelook": return buildSingleCategoryPage(title, visuals, new String[]{"FreeLook"}, null);
            case "vis_blockoverlay": return buildSingleCategoryPage(title, visuals, new String[]{"Block Overlay"}, null);
            case "vis_entityoverlay": return buildSingleCategoryPage(title, visuals, new String[]{"Entity Overlay"}, null);
            case "vis_killeffects": return buildSingleCategoryPage(title, visuals, new String[]{"Kill Effects"}, null);
            case "vis_inventory": return buildSingleCategoryPage(title, visuals, new String[]{"Inventory"}, null);
            case "vis_viewmodel": return buildSingleCategoryPage(title, visuals, new String[]{"Viewmodel"}, null);
            case "vis_chunkanim": return buildSingleCategoryPage(title, visuals, new String[]{"Chunk Animator"}, null);
            case "vis_mcfont": return buildSingleCategoryPage(title, iface, new String[]{"Minecraft Font"}, null);
            case "vis_customskin": return buildSingleCategoryPage(title, visuals, new String[]{"Skins"}, null);
            case "vis_cursor": return buildSingleCategoryPage(title, cursor, null, null);

            case "misc_fastbuy": return buildSingleCategoryPage(title, tweaks, new String[]{"Fast Buy"}, null);
            case "misc_hitdelay": return buildSingleCategoryPage(title, tweaks, new String[]{"Hit Delay"}, null);
            case "misc_mousetweaks": return buildSingleCategoryPage(title, tweaks, new String[]{"MouseTweaks"}, null);
            case "misc_minigame": return buildSingleCategoryPage(title, tweaks, new String[]{"Mini-Game"}, null);
            case "misc_macros": return buildSingleCategoryPage(title, tweaks, new String[]{"ChatMacros"}, new String[]{"ChatMacros"});
            case "misc_autogg": return buildSingleCategoryPage(title, tweaks, new String[]{"Auto-GG"}, null);
            case "misc_mentions": return buildSingleCategoryPage(title, tweaks, new String[]{"Alerts"}, null);
            case "misc_screenshots": return buildSingleCategoryPage(title, tweaks, new String[]{"Screenshots"}, null);
            case "misc_reconnect": return buildSingleCategoryPage(title, tweaks, new String[]{"Reconnect"}, null);
            case "misc_backup": return buildSingleCategoryPage(title, tweaks, new String[]{"Backup"}, null);
            case "misc_optimizer": return buildSingleCategoryPage(title, opt, null, null);
            case "misc_mainmenu": return buildSingleCategoryPage(title, menu, new String[]{"Main Menu", "Menus", "Background"}, null);
            case "misc_loading": return buildSingleCategoryPage(title, menu, new String[]{"Loading"}, null);
            case "misc_proxy":
                new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigProxyGui(OneConfigGui.create())), 1);
                return null;
            case "misc_version":
                new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigVersionGui(OneConfigGui.create())), 1);
                return null;
            default: return null;
        }
    }

    @Override
    public OptionPage getChatTabPage() {
        return RTConfigInterfaceConfig.getInstance().mod.defaultPage;
    }

    private OptionPage buildSingleHudPage(String title, Config parentConfig, Hud targetHud, String categoryKey) {
        OptionPage out = new OptionPage(title, parentConfig.mod);
        OptionCategory single = new OptionCategory();
        OptionCategory srcCat = parentConfig.mod.defaultPage.categories.get(categoryKey);
        if (srcCat != null) {
            Map<String, OptionSubcategory> grouped = new LinkedHashMap<>();
            for (OptionSubcategory sub : srcCat.subcategories) {
                for (BasicOption opt : sub.options) {
                    if (opt.getParent() != targetHud) continue;
                    if (opt instanceof cc.polyfrost.oneconfig.gui.elements.config.ConfigHeader) continue;
                    String groupName = (opt.subcategory != null && !opt.subcategory.trim().isEmpty())
                            ? opt.subcategory
                            : "Module Settings";
                    OptionSubcategory targetSub = grouped.get(groupName);
                    if (targetSub == null) {
                        targetSub = new OptionSubcategory(groupName, "Settings");
                        grouped.put(groupName, targetSub);
                    }
                    targetSub.options.add(opt);
                }
            }
            for (OptionSubcategory group : grouped.values()) {
                if (!group.options.isEmpty()) {
                    single.subcategories.add(group);
                }
            }
        }
        out.categories.put("Settings", single);
        return out;
    }

    private OptionPage buildSingleCategoryPage(String title, Config parentConfig, String[] categoryKeys, String[] subcatFilter) {
        OptionPage out = new OptionPage(title, parentConfig.mod);
        OptionCategory single = new OptionCategory();
        Set<String> catSet = null;
        if (categoryKeys != null) {
            catSet = new LinkedHashSet<>();
            Collections.addAll(catSet, categoryKeys);
        }
        Set<String> subSet = null;
        if (subcatFilter != null) {
            subSet = new LinkedHashSet<>();
            Collections.addAll(subSet, subcatFilter);
        }
        for (Map.Entry<String, OptionCategory> entry : parentConfig.mod.defaultPage.categories.entrySet()) {
            if (catSet != null && !catSet.contains(entry.getKey())) continue;
            for (OptionSubcategory sub : entry.getValue().subcategories) {
                if (subSet != null && !subSet.contains(sub.getName())) continue;
                single.subcategories.add(sub);
            }
        }
        out.categories.put("Settings", single);
        return out;
    }

    @Override
    public void runClientModuleStudio(String studioActionId) {
        if (studioActionId == null || studioActionId.isEmpty()) return;
        switch (studioActionId) {
            case "crosshair": openCrosshairEditor(); break;
            case "anim_chat": openAnimationEditor(0); break;
            case "anim_tab": openAnimationEditor(1); break;
            case "layout": openLayoutEditor(); break;
            case "blockpattern": openBlockPatternEditor(); break;
            case "macros": openMacroEditor(); break;
            case "cursor": openCursorEditor(); break;
            case "mainmenu": openMainMenuEditor(); break;
            case "screenshots": openScreenshotGallery(); break;
            case "minigame": openMinigameArcade(); break;
            case "skinmenu": openSkinMenu(); break;
            case "proxy":
                new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigProxyGui(OneConfigGui.create())), 1);
                break;
            case "version":
                new TickDelay(() -> Minecraft.getMinecraft().displayGuiScreen(new RTConfigVersionGui(OneConfigGui.create())), 1);
                break;
            default: break;
        }
    }

    // ==================== Favorites, Deep Search, Reset & Live Previews ====================
    private static final String MOD_FAV_PREFIX = "rtmod:";
    private final Map<String, List<String>> moduleOptionSearchCache = new ConcurrentHashMap<>();

    @Override
    public boolean isClientModuleFavorite(String id) {
        if (id == null || id.isEmpty()) return false;
        OneConfigConfig.getInstance();
        return OneConfigConfig.favoriteMods != null && OneConfigConfig.favoriteMods.contains(MOD_FAV_PREFIX + id);
    }

    @Override
    public boolean toggleClientModuleFavorite(String id) {
        if (id == null || id.isEmpty()) return false;
        OneConfigConfig cfg = OneConfigConfig.getInstance();
        if (OneConfigConfig.favoriteMods == null) {
            OneConfigConfig.favoriteMods = new ArrayList<>();
        }
        String key = MOD_FAV_PREFIX + id;
        boolean added;
        if (OneConfigConfig.favoriteMods.contains(key)) {
            OneConfigConfig.favoriteMods.remove(key);
            added = false;
        } else {
            OneConfigConfig.favoriteMods.add(key);
            added = true;
        }
        cfg.save();
        return added;
    }

    @Override
    public boolean matchesClientModuleSearch(String id, String query) {
        if (query == null || query.trim().isEmpty()) return true;
        String q = query.trim();
        for (ClientModuleEntry e : getClientModules("ALL")) {
            if (e.id.equals(id)) {
                if (SearchUtils.isSimilar(e.name, q) || SearchUtils.isSimilar(e.description, q)) {
                    return true;
                }
                break;
            }
        }
        return matchesClientModuleInnerOption(id, q);
    }

    @Override
    public boolean matchesClientModuleInnerOption(String id, String query) {
        if (id == null || query == null || query.trim().isEmpty()) return false;
        String q = query.trim();
        List<String> terms = moduleOptionSearchCache.get(id);
        if (terms == null) {
            terms = buildInnerOptionSearchTerms(id);
            moduleOptionSearchCache.put(id, terms);
        }
        for (String term : terms) {
            if (SearchUtils.isSimilar(term, q)) {
                return true;
            }
        }
        return false;
    }

    private List<String> buildInnerOptionSearchTerms(String id) {
        List<String> terms = new ArrayList<>();
        try {
            OptionPage page = openClientModulePage(id);
            if (page != null && page.categories != null) {
                for (Map.Entry<String, OptionCategory> catEntry : page.categories.entrySet()) {
                    addTermWithI18n(terms, catEntry.getKey());
                    OptionCategory cat = catEntry.getValue();
                    if (cat == null) continue;
                    for (OptionSubcategory sub : cat.subcategories) {
                        if (sub == null) continue;
                        addTermWithI18n(terms, sub.getName());
                        for (BasicOption opt : sub.options) {
                            if (opt == null) continue;
                            addTermWithI18n(terms, opt.name);
                            addTermWithI18n(terms, opt.description);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return terms;
    }

    private static void addTermWithI18n(List<String> out, String en) {
        if (en == null) return;
        String trimmed = en.trim();
        if (trimmed.isEmpty()) return;
        out.add(trimmed);
        String ru = RTConfigI18n.enToRuOrSame(trimmed);
        if (ru != null && !ru.equals(trimmed)) {
            out.add(ru);
        }
    }

    @Override
    public void resetClientModuleDefaults(String id) {
        if (id == null || id.isEmpty()) return;
        RTConfigBuiltinHudsConfig huds = RTConfigBuiltinHudsConfig.getInstance();
        RTConfigVisualsConfig visuals = RTConfigVisualsConfig.getInstance();
        RTConfigInterfaceConfig iface = RTConfigInterfaceConfig.getInstance();
        RTConfigTweaksConfig tweaks = RTConfigTweaksConfig.getInstance();
        RTConfigOptimizationConfig opt = RTConfigOptimizationConfig.getInstance();
        RTConfigMainMenuConfig menu = RTConfigMainMenuConfig.getInstance();
        RTConfigCursorConfig cursor = RTConfigCursorConfig.getInstance();

        switch (id) {
            case "hud_fps":
                resetBasicHudDefaults(huds.fpsHud, true, 12f, 12f);
                huds.fpsHud.dynamicColor = false;
                huds.fpsHud.showDot = false;
                huds.save();
                break;
            case "hud_cps":
                resetBasicHudDefaults(huds.cpsHud, true, 12f, 42f);
                huds.cpsHud.showRmb = true;
                huds.cpsHud.highlightClicks = true;
                huds.cpsHud.cpsPeakToastEnabled = false;
                huds.cpsHud.cpsPeakThreshold = 14;
                huds.save();
                break;
            case "hud_ping":
                resetBasicHudDefaults(huds.pingHud, false, 12f, 72f);
                huds.pingHud.colorCodePing = true;
                huds.pingHud.showSignalDot = true;
                huds.save();
                break;
            case "hud_coords":
                resetBasicHudDefaults(huds.coordsHud, true, 12f, 102f);
                huds.coordsHud.compact = false;
                huds.coordsHud.showFacing = true;
                huds.coordsHud.showNether = false;
                huds.save();
                break;
            case "hud_speed":
                resetBasicHudDefaults(huds.speedHud, false, 12f, 132f);
                huds.speedHud.includeVertical = false;
                huds.speedHud.unitMode = 0;
                huds.save();
                break;
            case "hud_session":
                resetBasicHudDefaults(huds.sessionHud, false, 12f, 162f);
                huds.sessionHud.displayMode = 0;
                huds.save();
                break;
            case "hud_potion":
                resetBasicHudDefaults(huds.potionHud, false, 12f, 196f);
                huds.potionHud.showDuration = true;
                huds.potionHud.showDurationBar = true;
                huds.potionHud.showDurationPill = true;
                huds.potionHud.blinkExpiring = true;
                huds.potionHud.compactMode = false;
                huds.potionHud.showAmbient = true;
                huds.save();
                break;
            case "hud_bwresources":
                resetBasicHudDefaults(huds.bwResourcesHud, false, 12f, 260f);
                huds.bwResourcesHud.horizontal = true;
                huds.bwResourcesHud.showIcons = true;
                huds.bwResourcesHud.hideZeros = false;
                huds.bwResourcesHud.showLabels = false;
                huds.save();
                break;
            case "hud_keystrokes":
                resetBasicHudDefaults(huds.keystrokesHud, false, 12f, 294f);
                huds.keystrokesHud.paddingX = 0f;
                huds.keystrokesHud.paddingY = 0f;
                huds.keystrokesHud.cornerRadius = 5f;
                huds.keystrokesHud.showMouseButtons = true;
                huds.keystrokesHud.showCps = true;
                huds.keystrokesHud.showSpacebar = true;
                huds.keystrokesHud.useArrows = false;
                huds.keystrokesHud.chromaMode = false;
                huds.keystrokesHud.keyGap = 2.5f;
                huds.keystrokesHud.textColor = new OneColor(255, 255, 255, 255);
                huds.keystrokesHud.pressedTextColor = new OneColor(16, 14, 20, 255);
                huds.save();
                break;
            case "hud_armor":
                resetBasicHudDefaults(huds.armorHud, false, 12f, 408f);
                huds.armorHud.paddingX = 6f;
                huds.armorHud.paddingY = 5f;
                huds.armorHud.horizontal = false;
                huds.armorHud.showHeldItem = true;
                huds.armorHud.reverseOrder = false;
                huds.armorHud.durabilityMode = 0;
                huds.armorHud.showDurabilityBar = true;
                huds.armorHud.textColor = new OneColor(255, 255, 255, 255);
                huds.save();
                break;
            case "hud_togglesprint":
                resetBasicHudDefaults(huds.toggleSprintHud, false, 12f, 496f);
                huds.toggleSprintHud.sprintToggled = true;
                huds.toggleSprintHud.toggleWithSprintKey = true;
                huds.toggleSprintHud.toggleSneakFeature = false;
                huds.toggleSprintHud.showIdleText = true;
                try {
                    setField(SingleTextHud.class, huds.toggleSprintHud, "brackets", true);
                } catch (Throwable ignored) {
                }
                huds.save();
                break;
            case "hud_chat":
                RTConfigInterfaceConfig.animatedChat = false;
                RTConfigInterfaceConfig.chatOpenDurationMs = 200;
                RTConfigInterfaceConfig.chatEasing = 0;
                RTConfigInterfaceConfig.chatOpenDirection = 0;
                RTConfigInterfaceConfig.chatSlideOffsetPx = 24;
                RTConfigInterfaceConfig.chatFadeAlpha = true;
                RTConfigInterfaceConfig.chatScalePop = false;
                RTConfigInterfaceConfig.chatLineSlideMs = 160;
                RTConfigInterfaceConfig.chatBackgroundStyle = 0;
                RTConfigInterfaceConfig.chatBgOpacity = 65;
                RTConfigInterfaceConfig.chatDoubleClickCopy = true;
                RTConfigInterfaceConfig.compactChatDuplicates = true;
                RTConfigInterfaceConfig.extendedChatHistory = true;
                RTConfigInterfaceConfig.chatTimestamps = false;
                RTConfigInterfaceConfig.chatPeekEnabled = true;
                RTConfigInterfaceConfig.chatPeekLines = 20;
                RTConfigInterfaceConfig.chatPeekKeyBind.clearKeys();
                RTConfigInterfaceConfig.chatPeekKeyBind.addKey(UKeyboard.KEY_Z);
                iface.save();
                break;
            case "hud_tab":
                RTConfigInterfaceConfig.animatedTab = false;
                RTConfigInterfaceConfig.tabOpenDurationMs = 190;
                RTConfigInterfaceConfig.tabEasing = 0;
                RTConfigInterfaceConfig.tabOpenDirection = 0;
                RTConfigInterfaceConfig.tabSlideOffsetPx = 22;
                RTConfigInterfaceConfig.tabFadeAlpha = true;
                RTConfigInterfaceConfig.tabScalePop = true;
                RTConfigInterfaceConfig.tabBackgroundStyle = 0;
                RTConfigInterfaceConfig.tabBgOpacity = 70;
                RTConfigInterfaceConfig.tabCustomBgColorEnabled = false;
                RTConfigInterfaceConfig.tabCustomBgColor = new OneColor(16, 12, 18, 175);
                RTConfigInterfaceConfig.tabTextColorEnabled = false;
                RTConfigInterfaceConfig.tabTextColor = new OneColor(255, 255, 255, 255);
                RTConfigInterfaceConfig.tabFontOutlineMode = 0;
                RTConfigInterfaceConfig.tabFontOutlineColor = new OneColor(12, 10, 14, 220);
                RTConfigInterfaceConfig.tabNumericPing = true;
                RTConfigInterfaceConfig.tabColorPing = true;
                RTConfigInterfaceConfig.tabPingShadow = true;
                RTConfigInterfaceConfig.tabShowSelfPing = true;
                iface.save();
                break;
            case "hud_scoreboard":
                RTConfigInterfaceConfig.scoreboardCustomEnabled = false;
                RTConfigInterfaceConfig.scoreboardBgStyle = 4;
                RTConfigInterfaceConfig.scoreboardBgOpacity = 75;
                RTConfigInterfaceConfig.scoreboardHideRedNumbers = true;
                RTConfigInterfaceConfig.scoreboardTextShadow = true;
                RTConfigInterfaceConfig.scoreboardAccentHeader = true;
                iface.save();
                break;
            case "hud_hotbar":
                RTConfigInterfaceConfig.hotbarStyle = 0;
                RTConfigInterfaceConfig.hotbarBgOpacity = 75;
                RTConfigInterfaceConfig.hotbarCornerRadius = 4.0f;
                RTConfigInterfaceConfig.hotbarSlotGlow = true;
                RTConfigInterfaceConfig.heartsTheme = 0;
                RTConfigInterfaceConfig.foodTheme = 0;
                RTConfigInterfaceConfig.xpBarTheme = 0;
                iface.save();
                break;
            case "hud_layout":
                RTConfigInterfaceConfig.resetAllLayouts();
                RTConfigInterfaceConfig.hudSafeZoneEnabled = true;
                RTConfigInterfaceConfig.hudSafeZoneMargin = 10;
                iface.save();
                break;

            case "vis_crosshair":
                RTConfigVisualsConfig.customCrosshairEnabled = false;
                RTConfigVisualsConfig.crosshairGridSizeMode = 0;
                RTConfigVisualsConfig.crosshairAnimFramesMode = 0;
                RTConfigVisualsConfig.crosshairAnimFps = 8;
                RTConfigVisualsConfig.crosshairVanillaInvert = true;
                RTConfigVisualsConfig.crosshairColor = new OneColor(255, 255, 255, 255);
                RTConfigVisualsConfig.crosshairOutline = false;
                RTConfigVisualsConfig.crosshairPixelScale = 1.0f;
                RTConfigVisualsConfig.crosshairDynamicSpread = false;
                RTConfigVisualsConfig.customCrosshairGrid = RTConfigVisualsConfig.DEFAULT_VANILLA_CROSSHAIR_GRID;
                RTConfigVisualsConfig.customCrosshairFramesSerialized = "";
                visuals.save();
                break;
            case "vis_hitcolor":
                RTConfigVisualsConfig.customHitColorEnabled = false;
                RTConfigVisualsConfig.hitColor = new OneColor(230, 38, 48, 125);
                RTConfigVisualsConfig.hitColorIncludeSelf = true;
                visuals.save();
                break;
            case "vis_timeweather":
                RTConfigVisualsConfig.timeChangerEnabled = false;
                RTConfigVisualsConfig.timePreset = 4;
                RTConfigVisualsConfig.customWorldTime = 18000;
                RTConfigVisualsConfig.weatherChangerEnabled = false;
                RTConfigVisualsConfig.customWeather = 0;
                visuals.save();
                break;
            case "vis_zoom":
                RTConfigVisualsConfig.zoomEnabled = true;
                RTConfigVisualsConfig.zoomKeyBind.clearKeys();
                RTConfigVisualsConfig.zoomKeyBind.addKey(UKeyboard.KEY_C);
                RTConfigVisualsConfig.zoomTargetFov = 22f;
                RTConfigVisualsConfig.zoomSmoothSpeed = 9f;
                RTConfigVisualsConfig.zoomEasingMode = 0;
                RTConfigVisualsConfig.zoomScrollEnabled = true;
                RTConfigVisualsConfig.zoomMinFov = 5f;
                RTConfigVisualsConfig.zoomMaxFov = 65f;
                visuals.save();
                break;
            case "vis_motionblur":
                RTConfigVisualsConfig.motionBlurEnabled = false;
                RTConfigVisualsConfig.motionBlurStrength = 45f;
                visuals.save();
                break;
            case "vis_fullbright":
                RTConfigVisualsConfig.fullbrightEnabled = false;
                RTConfigVisualsConfig.noHurtCamEnabled = false;
                visuals.save();
                break;
            case "vis_freelook":
                RTConfigVisualsConfig.freeLookEnabled = true;
                RTConfigVisualsConfig.freeLookKeyBind.clearKeys();
                RTConfigVisualsConfig.freeLookKeyBind.addKey(UKeyboard.KEY_F7);
                RTConfigVisualsConfig.freeLookMode = 0;
                RTConfigVisualsConfig.freeLookInvertPitch = false;
                visuals.save();
                break;
            case "vis_blockoverlay":
                RTConfigVisualsConfig.blockOverlayEnabled = false;
                RTConfigVisualsConfig.blockOverlayStyle = 0;
                RTConfigVisualsConfig.blockOverlayColor = new OneColor(224, 36, 52, 220);
                RTConfigVisualsConfig.blockOverlayColor2 = new OneColor(255, 174, 52, 220);
                RTConfigVisualsConfig.blockOverlayAnimSpeed = 1.8f;
                RTConfigVisualsConfig.blockOverlayWidth = 2.5f;
                RTConfigVisualsConfig.blockOverlayFill = true;
                RTConfigVisualsConfig.blockOverlayFillColor = new OneColor(224, 36, 52, 48);
                RTConfigVisualsConfig.blockOverlayPatternEnabled = false;
                RTConfigVisualsConfig.blockOverlayPatternColor = new OneColor(255, 255, 255, 255);
                RTConfigVisualsConfig.blockOverlayPatternAlpha = 0.15f;
                RTConfigVisualsConfig.blockOverlayPatternBlinkSpeed = 1.4f;
                RTConfigVisualsConfig.blockOverlayPatternGrid = RTConfigVisualsConfig.DEFAULT_BLOCK_PATTERN_GRID;
                visuals.save();
                break;
            case "vis_entityoverlay":
                RTConfigVisualsConfig.entityOverlayEnabled = false;
                RTConfigVisualsConfig.entityOverlayRange = 3.2f;
                RTConfigVisualsConfig.entityOverlayFilter = 0;
                RTConfigVisualsConfig.entityOverlayShape = 0;
                RTConfigVisualsConfig.entityOverlayStyle = 4;
                RTConfigVisualsConfig.entityOverlayColor = new OneColor(225, 29, 46, 225);
                RTConfigVisualsConfig.entityOverlayColor2 = new OneColor(255, 180, 56, 225);
                RTConfigVisualsConfig.entityOverlayWidth = 2.2f;
                RTConfigVisualsConfig.entityOverlayFill = false;
                RTConfigVisualsConfig.entityOverlayFillColor = new OneColor(225, 29, 46, 38);
                visuals.save();
                break;
            case "vis_killeffects":
                RTConfigVisualsConfig.killEffectsEnabled = false;
                RTConfigVisualsConfig.killEffectType = 0;
                RTConfigVisualsConfig.killEffectColor = new OneColor(225, 29, 46, 240);
                RTConfigVisualsConfig.killEffectDuration = 1.3f;
                visuals.save();
                break;
            case "vis_inventory":
                RTConfigVisualsConfig.inventoryStyleEnabled = true;
                RTConfigVisualsConfig.inventoryStylePreset = 0;
                RTConfigVisualsConfig.inventorySlotStyle = 0;
                RTConfigVisualsConfig.inventoryScope = 1;
                RTConfigVisualsConfig.inventoryOpacity = 90;
                RTConfigVisualsConfig.inventoryCornerRadius = 10;
                RTConfigVisualsConfig.inventoryCustomTintEnabled = false;
                RTConfigVisualsConfig.inventoryTintColor = new OneColor(225, 29, 46, 220);
                RTConfigVisualsConfig.inventoryDarkenBackground = true;
                RTConfigVisualsConfig.inventoryBackgroundDim = 55;
                RTConfigVisualsConfig.inventoryStyleContainerText = true;
                RTConfigVisualsConfig.inventorySlotHoverPreset = 3;
                RTConfigVisualsConfig.inventorySlotHoverFollowTheme = true;
                RTConfigVisualsConfig.inventorySlotHoverColor = new OneColor(255, 255, 255, 195);
                RTConfigVisualsConfig.inventoryBrandHeader = true;
                RTConfigVisualsConfig.inventoryHeaderStyle = 0;
                RTConfigVisualsConfig.inventoryCustomBgOpacity = 65;
                RTConfigVisualsConfig.inventoryCustomBgPath = "";
                AssetHelper.INSTANCE.invalidateDynamicImage("rtconfig_inventory_bg");
                visuals.save();
                break;
            case "vis_viewmodel":
                RTConfigVisualsConfig.viewmodelEnabled = false;
                RTConfigVisualsConfig.viewmodelHandX = 0.0f;
                RTConfigVisualsConfig.viewmodelHandY = 0.0f;
                RTConfigVisualsConfig.viewmodelHandZ = 0.0f;
                RTConfigVisualsConfig.viewmodelScale = 1.0f;
                RTConfigVisualsConfig.viewmodelRotX = 0.0f;
                RTConfigVisualsConfig.viewmodelRotY = 0.0f;
                RTConfigVisualsConfig.viewmodelRotZ = 0.0f;
                RTConfigVisualsConfig.viewmodelSwingSpeed = 1.0f;
                RTConfigVisualsConfig.lowFireEnabled = true;
                RTConfigVisualsConfig.fireHeightOffset = -0.30f;
                visuals.save();
                break;
            case "vis_chunkanim":
                RTConfigVisualsConfig.chunkAnimatorEnabled = false;
                RTConfigVisualsConfig.chunkAnimMode = 0;
                RTConfigVisualsConfig.chunkAnimEasing = 0;
                RTConfigVisualsConfig.chunkAnimDurationMs = 550;
                RTConfigVisualsConfig.chunkAnimOffsetBlocks = 48f;
                visuals.save();
                break;
            case "vis_mcfont":
                RTConfigInterfaceConfig.gameFontEngine = 0;
                RTConfigInterfaceConfig.customGameFontEnabled = false;
                RTConfigInterfaceConfig.applyGlobalFontToUi = true;
                RTConfigInterfaceConfig.chatTabFontMode = 0;
                RTConfigInterfaceConfig.syncThemeFontState();
                iface.save();
                break;
            case "vis_customskin":
                RTConfigVisualsConfig.customSkinSource = 0;
                RTConfigVisualsConfig.customSkinUsername = "";
                RTConfigVisualsConfig.customSkinArmModel = 0;
                RTConfigVisualsConfig.customSkinScope = 0;
                RTConfigSkinManager.INSTANCE.clearCustomSkin(false);
                visuals.save();
                break;
            case "vis_cursor":
                RTConfigCursorConfig.customCursorEnabled = false;
                RTConfigCursorConfig.cursorPreset = 0;
                RTConfigCursorConfig.cursorScale = 1.0f;
                RTConfigCursorConfig.clickAnimation = true;
                RTConfigCursorConfig.cursorShadow = true;
                RTConfigCursorConfig.followThemeAccent = true;
                RTConfigCursorConfig.primaryColor = new OneColor(255, 255, 255, 255);
                RTConfigCursorConfig.outlineColor = new OneColor(225, 29, 46, 255);
                RTConfigCursorManager.INSTANCE.resetDrawnArtToDefault();
                cursor.save();
                break;

            case "misc_fastbuy":
                RTConfigTweaksConfig.fastBuyEnabled = true;
                RTConfigTweaksConfig.fastBuyMode = 0;
                RTConfigTweaksConfig.fastBuyChargeStepMs = 130;
                RTConfigTweaksConfig.fastBuyHoldBind.clearKeys();
                RTConfigTweaksConfig.fastBuyHoldBind.addKey(0, true);
                RTConfigTweaksConfig.fastBuyRequireShift = false;
                RTConfigTweaksConfig.fastBuyShopDetection = 0;
                RTConfigTweaksConfig.fastBuyClickMode = 0;
                RTConfigTweaksConfig.fastBuyDelayMs = 75;
                RTConfigTweaksConfig.fastBuyShowOverlay = true;
                RTConfigTweaksConfig.fastBuyBlockLimitEnabled = true;
                RTConfigTweaksConfig.fastBuyMaxBlocks = 64;
                RTConfigTweaksConfig.fastBuyCountMode = 0;
                RTConfigTweaksConfig.fastBuyPreventOvercap = true;
                RTConfigTweaksConfig.fastBuyNonBlockLimit = 0;
                tweaks.save();
                break;
            case "misc_hitdelay":
                RTConfigTweaksConfig.hitDelayFixEnabled = true;
                RTConfigTweaksConfig.hitDelayResetOnAirMiss = true;
                RTConfigTweaksConfig.hitDelayResetOnBlockMiss = true;
                RTConfigTweaksConfig.hitDelayClearBeforeAttack = true;
                tweaks.save();
                break;
            case "misc_mousetweaks":
                RTConfigTweaksConfig.mouseTweaksEnabled = true;
                RTConfigTweaksConfig.mouseTweaksLmbDrag = true;
                RTConfigTweaksConfig.mouseTweaksWheel = true;
                RTConfigTweaksConfig.mouseTweaksWheelMode = 0;
                RTConfigTweaksConfig.mouseTweaksWheelInvert = false;
                RTConfigTweaksConfig.mouseTweaksShiftRmb = true;
                RTConfigTweaksConfig.mouseTweaksRmbDrag = true;
                RTConfigTweaksConfig.mouseTweaksMatchNbt = true;
                RTConfigTweaksConfig.mouseTweaksAllowPlayerInv = true;
                tweaks.save();
                break;
            case "misc_minigame":
                RTConfigTweaksConfig.minigameEnabled = true;
                RTConfigTweaksConfig.minigameOpenKeyBind.clearKeys();
                RTConfigTweaksConfig.minigameOpenKeyBind.addKey(UKeyboard.KEY_K);
                RTConfigTweaksConfig.minigameDefaultGame = 0;
                RTConfigTweaksConfig.minigameSnakeWrapWalls = true;
                RTConfigTweaksConfig.minigameLobbyDetect = true;
                RTConfigTweaksConfig.minigameLobbyPrompt = true;
                RTConfigTweaksConfig.minigameAutoOpenInLobby = false;
                RTConfigTweaksConfig.minigameAutoCloseOnStart = true;
                tweaks.save();
                break;
            case "misc_macros":
                tweaks.enabled = true;
                tweaks.save();
                break;
            case "misc_autogg":
                RTConfigTweaksConfig.autoGgEnabled = true;
                RTConfigTweaksConfig.autoGgKeyBind.clearKeys();
                RTConfigTweaksConfig.autoGgKeyBind.addKey(UKeyboard.KEY_G);
                RTConfigTweaksConfig.autoGgMessage = "gg";
                RTConfigTweaksConfig.autoGgCooldownMs = 1500;
                RTConfigTweaksConfig.autoGgShowToast = true;
                tweaks.save();
                break;
            case "misc_mentions":
                RTConfigTweaksConfig.mentionHighlightEnabled = true;
                RTConfigTweaksConfig.mentionHighlightColor = new OneColor(255, 196, 56, 255);
                RTConfigTweaksConfig.mentionAlertEnabled = true;
                RTConfigTweaksConfig.mentionKeyword = "";
                tweaks.save();
                break;
            case "misc_screenshots":
                RTConfigTweaksConfig.screenshotHelperEnabled = true;
                RTConfigTweaksConfig.screenshotCopyOnCapture = false;
                RTConfigTweaksConfig.screenshotViewerKeyBind.clearKeys();
                tweaks.save();
                break;
            case "misc_reconnect":
                RTConfigTweaksConfig.autoReconnectEnabled = true;
                RTConfigTweaksConfig.autoReconnectDelaySec = 5f;
                RTConfigTweaksConfig.autoReconnectMaxAttempts = 5;
                RTConfigTweaksConfig.autoReconnectMode = 0;
                RTConfigTweaksConfig.autoReconnectResetOnJoin = true;
                RTConfigTweaksConfig.reconnectButtonEnabled = true;
                tweaks.save();
                break;
            case "misc_backup":
                RTConfigTweaksConfig.autoBackupOnExit = true;
                RTConfigTweaksConfig.autoBackupKeepCount = 8;
                tweaks.save();
                break;
            case "misc_optimizer":
                opt.enabled = true;
                RTConfigOptimizationConfig.optimizationsEnabled = true;
                RTConfigOptimizationConfig.optimizationLevel = RTConfigOptimizationConfig.LEVEL_AVERAGE;
                RTConfigOptimizationConfig.profilerOverlayEnabled = false;
                RTConfigOptimizationConfig.profilerShowGraph = true;
                RTConfigOptimizationConfig.optifineCompatMode = true;
                opt.save();
                break;
            case "misc_mainmenu":
                menu.enabled = true;
                RTConfigMainMenuConfig.customMenuEnabled = true;
                RTConfigMainMenuConfig.hideAccountSwitcher = false;
                RTConfigMainMenuConfig.hideCustomizeButton = false;
                RTConfigMainMenuConfig.universalMenusEnabled = true;
                RTConfigMainMenuConfig.menuAnimationsEnabled = true;
                RTConfigMainMenuConfig.menuBackdropTint = 50;
                RTConfigMainMenuConfig.backgroundPreset = 0;
                RTConfigMainMenuConfig.panoramaEnabled = true;
                RTConfigMainMenuConfig.panoramaStyle = 0;
                RTConfigMainMenuConfig.panoramaSpeed = 1.0f;
                RTConfigMainMenuConfig.backgroundDim = 38;
                RTConfigMainMenuConfig.menuVignetteIntensity = 58;
                RTConfigMainMenuConfig.menuParticlesEnabled = true;
                RTConfigMainMenuConfig.backgroundPath = "";
                RTConfigMainMenuRenderer.INSTANCE.invalidateMedia();
                menu.save();
                break;
            case "misc_loading":
                RTConfigMainMenuConfig.betterLoadingEnabled = true;
                RTConfigMainMenuConfig.betterLoadingShowTips = true;
                RTConfigMainMenuConfig.betterLoadingAccentBar = true;
                menu.save();
                break;
            default:
                return;
        }

        showToast(
                RTConfigI18n.tr("Reset to Default"),
                getClientModuleDisplayName(id)
        );
    }

    private void resetBasicHudDefaults(BasicHud h, boolean defaultEnabled, float defaultX, float defaultY) {
        if (h == null) return;
        h.setEnabled(defaultEnabled);
        h.position.setPosition(defaultX, defaultY);
        h.setScale(1.0f, false);
        int acc = RTConfigTheme.accent();
        OneColor bg = new OneColor(14, 10, 14, 210);
        OneColor border = new OneColor((acc >> 16) & 0xFF, (acc >> 8) & 0xFF, acc & 0xFF, 145);
        OneColor bracket = new OneColor((acc >> 16) & 0xFF, (acc >> 8) & 0xFF, acc & 0xFF, 255);
        try {
            setField(BasicHud.class, h, "background", true);
            setField(BasicHud.class, h, "rounded", true);
            setField(BasicHud.class, h, "cornerRadius", 6f);
            setField(BasicHud.class, h, "border", true);
            setField(BasicHud.class, h, "borderSize", 1.1f);
            setField(BasicHud.class, h, "paddingX", 8f);
            setField(BasicHud.class, h, "paddingY", h instanceof RTConfigBuiltinHudsConfig.PotionStatusHud ? 6f : 5f);
            setField(BasicHud.class, h, "cardStyle", 1);
            setField(BasicHud.class, h, "dropShadow", false);
            setField(BasicHud.class, h, "bgColor", bg);
            setField(BasicHud.class, h, "borderColor", border);
            if (h instanceof TextHud) {
                setField(TextHud.class, h, "color", new OneColor(255, 255, 255, 255));
                setField(TextHud.class, h, "textType", 1);
                setField(TextHud.class, h, "modernFont", true);
            }
            if (h instanceof SingleTextHud) {
                setField(SingleTextHud.class, h, "splitTitleColor", true);
                setField(SingleTextHud.class, h, "titleFollowsAccent", true);
                setField(SingleTextHud.class, h, "titleColor", bracket);
                setField(SingleTextHud.class, h, "brackets", false);
                setField(SingleTextHud.class, h, "bracketsColor", bracket);
                setField(SingleTextHud.class, h, "titleLocation", 0);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public CrosshairPreviewData getCrosshairPreviewData() {
        int size = RTConfigVisualsConfig.getActiveCrosshairSize();
        int frameCount = RTConfigVisualsConfig.getActiveCrosshairFrameCount();
        int activeFrame = 0;
        if (frameCount > 1) {
            int fps = Math.max(1, RTConfigVisualsConfig.crosshairAnimFps);
            long stepMs = Math.max(20L, 1000L / fps);
            activeFrame = (int) ((System.currentTimeMillis() / stepMs) % frameCount);
        }
        String grid = RTConfigVisualsConfig.getCrosshairFrameGrid(activeFrame);
        int[][] matrix = RTConfigVisualsConfig.getCrosshairFramePixels(activeFrame);
        int[] flat = new int[size * size];
        for (int y = 0; y < size && y < matrix.length; y++) {
            int[] row = matrix[y];
            if (row == null) continue;
            for (int x = 0; x < size && x < row.length; x++) {
                flat[y * size + x] = row[x];
            }
        }
        int col = RTConfigVisualsConfig.crosshairColor != null ? RTConfigVisualsConfig.crosshairColor.getRGB() : 0xFFFFFFFF;
        return new CrosshairPreviewData(
                size,
                frameCount,
                activeFrame,
                grid,
                RTConfigVisualsConfig.crosshairVanillaInvert,
                col,
                RTConfigVisualsConfig.crosshairOutline,
                RTConfigVisualsConfig.crosshairPixelScale,
                RTConfigVisualsConfig.crosshairDynamicSpread,
                flat
        );
    }

    @Override
    public MotionBlurPreviewData getMotionBlurPreviewData() {
        boolean on = RTConfigVisualsConfig.getInstance().enabled && RTConfigVisualsConfig.motionBlurEnabled;
        return new MotionBlurPreviewData(on, RTConfigVisualsConfig.motionBlurStrength);
    }

    @Override
    public PotionPreviewData getPotionPreviewData() {
        RTConfigBuiltinHudsConfig huds = RTConfigBuiltinHudsConfig.getInstance();
        RTConfigBuiltinHudsConfig.PotionStatusHud p = huds != null ? huds.potionHud : null;
        if (p == null) return null;
        int col = 0xFFF5F5F7;
        try {
            java.lang.reflect.Field cf = cc.polyfrost.oneconfig.hud.TextHud.class.getDeclaredField("color");
            cf.setAccessible(true);
            Object val = cf.get(p);
            if (val instanceof cc.polyfrost.oneconfig.config.core.OneColor) {
                col = ((cc.polyfrost.oneconfig.config.core.OneColor) val).getRGB();
            }
        } catch (Throwable ignored) {
        }
        return new PotionPreviewData(
                p.isEnabled(),
                p.indicatorStyle,
                p.effectTextFormat,
                p.customBadgeText,
                p.customIndicatorPath,
                p.showDuration,
                p.showDurationBar,
                p.showDurationPill,
                p.blinkExpiring,
                p.compactMode,
                col
        );
    }

    @Override
    public boolean isHudHidden() {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        return cfg.enabled && RTConfigInterfaceConfig.hideHud;
    }

    @Override
    public int getHudSafeZoneMargin() {
        return RTConfigInterfaceConfig.hudSafeZoneEnabled ? Math.max(0, RTConfigInterfaceConfig.hudSafeZoneMargin) : 0;
    }

    @Override
    public boolean isHudSafeZoneEnabled() {
        return RTConfigInterfaceConfig.hudSafeZoneEnabled;
    }

    @Override
    public boolean toggleHudSafeZoneEnabled() {
        RTConfigInterfaceConfig.hudSafeZoneEnabled = !RTConfigInterfaceConfig.hudSafeZoneEnabled;
        RTConfigInterfaceConfig.getInstance().save();
        return RTConfigInterfaceConfig.hudSafeZoneEnabled;
    }

    @Override
    public void renderOutOfWorldBackdrop() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld != null) return;
        org.lwjgl.opengl.GL11.glClearColor(0.03f, 0.03f, 0.05f, 1.0f);
        net.minecraft.client.renderer.GlStateManager.clear(org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT | org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
        if (RTConfigMainMenuConfig.isUniversalMenusActive() && mc.currentScreen != null) {
            net.minecraft.client.gui.ScaledResolution sr = new net.minecraft.client.gui.ScaledResolution(mc);
            int sw = Math.max(1, sr.getScaledWidth());
            int sh = Math.max(1, sr.getScaledHeight());
            int mx = mc.displayWidth > 0 ? (org.lwjgl.input.Mouse.getX() * sw / mc.displayWidth) : (sw / 2);
            int my = mc.displayHeight > 0 ? (sh - org.lwjgl.input.Mouse.getY() * sh / mc.displayHeight - 1) : (sh / 2);
            RTConfigMainMenuRenderer.INSTANCE.renderSubmenuPanoramaLayer(sw, sh, mx, my);
        }
        net.minecraft.client.renderer.GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    @Override
    public void renderUiParticles(long vg, float width, float height, float alphaScale, int styleOverride, int maxParticles, float speedScale) {
        RTConfigMenuThemeFX.renderAmbientParticles(NanoVGHelper.INSTANCE, vg, width, height, alphaScale, styleOverride, maxParticles, speedScale);
    }

    // ==================== Utilities ====================
    private static String getStr(JsonObject obj, String key) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : "";
    }

    private static String joinJsonArrayTail(JsonArray arr, int maxItems) {
        if (arr == null || arr.size() == 0) return "";
        StringBuilder sb = new StringBuilder();
        int start = Math.max(0, arr.size() - maxItems);
        for (int i = arr.size() - 1; i >= start; i--) {
            if (arr.get(i).isJsonPrimitive()) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(arr.get(i).getAsString());
            }
        }
        return sb.toString();
    }

    private static String cleanMarkdown(String md) {
        if (md == null) return "";
        String cleaned = md
                .replaceAll("(?m)^#{1,6}\\s*", "")
                .replaceAll("!\\[[^\\]]*\\]\\([^)]*\\)", "")
                .replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1")
                .replaceAll("`{1,3}", "")
                .replaceAll("\\*{1,3}|_{1,3}", "")
                .replaceAll("<[^>]+>", " ")
                .replaceAll("\\r\\n?", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
        return cleaned.length() > 1600 ? cleaned.substring(0, 1600) + "..." : cleaned;
    }

    private static String stripMcFormatting(String s) {
        if (s == null) return "";
        return s.replaceAll("\u00A7.", "").trim();
    }

    private static String stripHtmlEntities(String s) {
        if (s == null) return "";
        return s.replaceAll("<[^>]+>", "")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#039;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&nbsp;", " ");
    }

    private static String extractFileName(HttpURLConnection conn, String url, String hint) {
        String cd = conn.getHeaderField("Content-Disposition");
        if (cd != null) {
            Matcher m = Pattern.compile("filename\\*?=(?:UTF-8'')?\"?([^\";]+)\"?", Pattern.CASE_INSENSITIVE).matcher(cd);
            if (m.find()) {
                return m.group(1);
            }
        }
        String path = url;
        int q = path.indexOf('?');
        if (q > 0) path = path.substring(0, q);
        int slash = path.lastIndexOf('/');
        if (slash >= 0 && slash + 1 < path.length()) {
            String tail = path.substring(slash + 1);
            if (tail.contains(".")) return tail;
        }
        return (hint != null && !hint.trim().isEmpty()) ? hint.trim() : ("pack_" + System.currentTimeMillis());
    }

    public static String sanitizeFileName(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "item";
        return raw.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
