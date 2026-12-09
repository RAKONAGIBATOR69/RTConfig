package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.utils.Notifications;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Type;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Client-side CustomSkinLoader & Cape Manager for 1.8.9:
 * - Resolves skins and capes from Mojang SessionServer / Ashcon / OptiFine / direct mirrors
 * - Loads local custom .png skins and capes via off-GL-thread file dialogs
 * - Converts legacy 64x32 skins to 64x64, detects Slim (Alex) vs Classic (Steve), and saves crisp head thumbnails
 * - Manages saved Prism-style skin+cape profiles in OneConfig/rtconfig/skin_profiles.json
 */
public final class RTConfigSkinManager {
    public static final RTConfigSkinManager INSTANCE = new RTConfigSkinManager();

    private static final int MAX_SKIN_BYTES = 4 * 1024 * 1024;
    private static final long CACHE_TTL_MS = 6L * 60L * 60L * 1000L;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final class SkinProfile {
        public String id = "";
        public String name = "";
        public int sourceType = 0; // 0 = username, 1 = local PNG
        public String username = "";
        public String skinPath = "";
        public int armModel = 0; // 0 = auto, 1 = classic, 2 = slim
        public int capeMode = 1; // 0 = none, 1 = Mojang, 2 = OptiFine, 3 = custom PNG
        public String capePath = "";
        public String headThumbPath = "";
        public long updatedAt = 0L;
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RTConfig-SkinLoader");
        t.setDaemon(true);
        return t;
    });
    private final AtomicLong requestSeq = new AtomicLong(0L);
    private final AtomicLong capeSeq = new AtomicLong(0L);
    private final CopyOnWriteArrayList<SkinProfile> profiles = new CopyOnWriteArrayList<>();
    private final java.util.Map<String, BufferedImage> profileSkinImages = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Set<String> pendingSkinLoads = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());

    private volatile ResourceLocation activeSkinLocation = null;
    private volatile BufferedImage activeSkinImage = null;
    private volatile ResourceLocation activeCapeLocation = null;
    private volatile BufferedImage activeCapeImage = null;
    private volatile String detectedSkinType = "default";
    private volatile String activeDescription = "";
    private volatile String activeProfileId = "";
    private volatile long lastSwitchMs = 0L;
    private volatile boolean initialized = false;
    private volatile boolean initialLoadAttempted = false;
    private volatile boolean profilesLoaded = false;

    private RTConfigSkinManager() {
    }

    public void init() {
        if (initialized) return;
        initialized = true;
        ensureProfilesLoaded();
        if (RTConfigVisualsConfig.getInstance().enabled && RTConfigVisualsConfig.customSkinEnabled) {
            reloadFromConfig(false);
        }
    }

    public List<SkinProfile> getProfiles() {
        ensureProfilesLoaded();
        return new ArrayList<>(profiles);
    }

    public String getActiveProfileId() {
        return activeProfileId == null ? "" : activeProfileId;
    }

    public BufferedImage getActiveSkinImage() {
        return activeSkinImage;
    }

    public BufferedImage getActiveCapeImage() {
        return activeCapeImage;
    }

    public long getLastSwitchMs() {
        return lastSwitchMs;
    }

    public boolean isCustomSkinActive() {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.customSkinEnabled) {
            return false;
        }
        if (!initialLoadAttempted && activeSkinLocation == null) {
            initialLoadAttempted = true;
            reloadFromConfig(false);
        }
        return activeSkinLocation != null;
    }

    public boolean isCustomCapeActive() {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.customSkinCapeEnabled || RTConfigVisualsConfig.customSkinCapeMode == 0) {
            return false;
        }
        return activeCapeLocation != null;
    }

    public ResourceLocation getActiveSkinLocation() {
        return activeSkinLocation;
    }

    public ResourceLocation getActiveCapeLocation() {
        return activeCapeLocation;
    }

    public String getActiveDescription() {
        return activeDescription;
    }

    public void reloadFromConfig(boolean showToast) {
        ensureProfilesLoaded();
        initialLoadAttempted = true;
        if (RTConfigVisualsConfig.customSkinEnabled) {
            if (RTConfigVisualsConfig.customSkinSource == 1) {
                String path = RTConfigVisualsConfig.customSkinFilePath;
                if (path != null && !path.trim().isEmpty()) {
                    loadLocalSkinAsync(path.trim(), showToast);
                }
            } else {
                String username = RTConfigVisualsConfig.customSkinUsername;
                if (username != null && !username.trim().isEmpty()) {
                    applyUsernameSkinAsync(username.trim(), showToast);
                }
            }
        }
        reloadCapeFromConfig(false);
    }

    public BufferedImage getProfileSkinImage(SkinProfile prof) {
        if (prof == null || prof.id == null) return null;
        if (prof.id.equals(activeProfileId) && activeSkinImage != null) {
            profileSkinImages.put(prof.id, activeSkinImage);
            return activeSkinImage;
        }
        BufferedImage cached = profileSkinImages.get(prof.id);
        if (cached != null) return cached;
        if (pendingSkinLoads.add(prof.id)) {
            executor.submit(() -> {
                try {
                    BufferedImage loaded = null;
                    if (prof.sourceType == 1 && prof.skinPath != null && !prof.skinPath.isEmpty()) {
                        File f = new File(prof.skinPath);
                        if (f.isFile()) loaded = ImageIO.read(f);
                    } else if (prof.username != null && !prof.username.isEmpty()) {
                        File f = getCachePngFile(prof.username);
                        if (f.isFile()) loaded = ImageIO.read(f);
                    }
                    if (isValidSkinImage(loaded)) {
                        profileSkinImages.put(prof.id, normalizeSkinImage(loaded));
                    }
                } catch (Throwable ignored) {
                } finally {
                    pendingSkinLoads.remove(prof.id);
                }
            });
        }
        return null;
    }

    public BufferedImage getCapeImageForMode(int mode) {
        if (mode >= 4 && mode <= 7) {
            return getOrCreateBuiltInCape(mode);
        }
        if (mode == RTConfigVisualsConfig.customSkinCapeMode && activeCapeImage != null) {
            return activeCapeImage;
        }
        return activeCapeImage;
    }

    public void reloadCapeFromConfig(boolean showToast) {
        if (!RTConfigVisualsConfig.customSkinCapeEnabled || RTConfigVisualsConfig.customSkinCapeMode == 0) {
            clearCapeTextureOnly();
            return;
        }
        int mode = RTConfigVisualsConfig.customSkinCapeMode;
        if (mode >= 4 && mode <= 7) {
            long token = capeSeq.incrementAndGet();
            BufferedImage built = getOrCreateBuiltInCape(mode);
            if (built != null) {
                uploadCapeOnMainThread(token, built, showToast);
            }
            return;
        }
        if (mode == 3) {
            String path = RTConfigVisualsConfig.customSkinCapePath;
            if (path != null && !path.trim().isEmpty()) {
                loadLocalCapeAsync(path.trim(), showToast);
            }
        } else {
            String user = RTConfigVisualsConfig.customSkinUsername;
            if ((user == null || user.trim().isEmpty()) && Minecraft.getMinecraft() != null && Minecraft.getMinecraft().getSession() != null) {
                user = Minecraft.getMinecraft().getSession().getUsername();
            }
            if (user != null && !user.trim().isEmpty()) {
                applyCapeForUsernameAsync(user.trim(), mode, showToast);
            }
        }
    }

    public void applyUsernameSkinAsync(String rawName, boolean showToast) {
        applyUsernameSkinAsync(rawName, showToast, null);
    }

    public void applyUsernameSkinAsync(String rawName, boolean showToast, Runnable onComplete) {
        ensureProfilesLoaded();
        final String username = rawName == null ? "" : rawName.trim();
        if (username.isEmpty() || username.length() > 32) {
            if (showToast) {
                notifyOnMainThread(
                        "CustomSkinLoader",
                        RTConfigI18n.isRussian() ? "Введите корректный никнейм игрока." : "Enter a valid Minecraft username."
                );
            }
            return;
        }

        final long token = requestSeq.incrementAndGet();
        executor.submit(() -> {
            try {
                File pngCache = getCachePngFile(username);
                File metaCache = getCacheMetaFile(username);
                boolean hasFreshCache = pngCache.isFile()
                        && (System.currentTimeMillis() - pngCache.lastModified() < CACHE_TTL_MS);

                if (hasFreshCache) {
                    BufferedImage cachedImg = ImageIO.read(pngCache);
                    if (isValidSkinImage(cachedImg)) {
                        String cachedModel = readModelMeta(metaCache);
                        if (cachedModel == null) {
                            cachedModel = detectSlimFromImage(cachedImg) ? "slim" : "default";
                        }
                        if (token != requestSeq.get()) return;
                        BufferedImage normalized = normalizeSkinImage(cachedImg);
                        File thumbFile = saveHeadThumbnail("user_" + sanitizeKey(username), normalized);
                        upsertUsernameProfile(username, cachedModel, thumbFile, true);
                        uploadSkinOnMainThread(token, normalized, cachedModel, username, showToast, onComplete);
                        if (RTConfigVisualsConfig.customSkinCapeEnabled && (RTConfigVisualsConfig.customSkinCapeMode == 1 || RTConfigVisualsConfig.customSkinCapeMode == 2)) {
                            applyCapeForUsernameAsync(username, RTConfigVisualsConfig.customSkinCapeMode, false);
                        }
                        return;
                    }
                }

                ResolvedSkin resolved = resolveOnlineSkin(username);
                if (resolved == null || resolved.image == null) {
                    if (pngCache.isFile()) {
                        BufferedImage staleImg = ImageIO.read(pngCache);
                        if (isValidSkinImage(staleImg)) {
                            String cachedModel = readModelMeta(metaCache);
                            if (cachedModel == null) {
                                cachedModel = detectSlimFromImage(staleImg) ? "slim" : "default";
                            }
                            if (token != requestSeq.get()) return;
                            BufferedImage normalized = normalizeSkinImage(staleImg);
                            File thumbFile = saveHeadThumbnail("user_" + sanitizeKey(username), normalized);
                            upsertUsernameProfile(username, cachedModel, thumbFile, true);
                            uploadSkinOnMainThread(token, normalized, cachedModel, username, showToast, onComplete);
                            return;
                        }
                    }
                    if (showToast && token == requestSeq.get()) {
                        notifyOnMainThread(
                                "CustomSkinLoader",
                                RTConfigI18n.isRussian()
                                        ? ("Не удалось найти лицензионный скин для " + username)
                                        : ("Could not find a licensed skin for " + username)
                        );
                    }
                    return;
                }

                BufferedImage normalized = normalizeSkinImage(resolved.image);
                String model = resolved.model;
                if (model == null) {
                    model = detectSlimFromImage(normalized) ? "slim" : "default";
                }

                saveSkinCache(username, normalized, model);
                File thumbFile = saveHeadThumbnail("user_" + sanitizeKey(username), normalized);
                upsertUsernameProfile(username, model, thumbFile, true);
                if (token != requestSeq.get()) return;
                uploadSkinOnMainThread(token, normalized, model, username, showToast, onComplete);

                if (resolved.capeUrl != null && !resolved.capeUrl.isEmpty()) {
                    BufferedImage mojangCape = downloadSkinImage(resolved.capeUrl);
                    if (isValidCapeImage(mojangCape)) {
                        saveCapeCache("mojang_" + username, mojangCape);
                        if (RTConfigVisualsConfig.customSkinCapeEnabled && RTConfigVisualsConfig.customSkinCapeMode == 1) {
                            uploadCapeOnMainThread(capeSeq.incrementAndGet(), mojangCape, false);
                        }
                    }
                } else if (RTConfigVisualsConfig.customSkinCapeEnabled && RTConfigVisualsConfig.customSkinCapeMode == 2) {
                    applyCapeForUsernameAsync(username, 2, false);
                }
            } catch (Throwable t) {
                if (showToast && token == requestSeq.get()) {
                    notifyOnMainThread(
                            "CustomSkinLoader",
                            (RTConfigI18n.isRussian() ? "Ошибка загрузки скина: " : "Failed to load skin: ") + t.getMessage()
                    );
                }
            }
        });
    }

    public void pickLocalSkinFile() {
        pickLocalSkinFile(null);
    }

    public void pickLocalSkinFile(Runnable onUpdated) {
        String title = RTConfigI18n.isRussian()
                ? "Выберите PNG-файл скина (64x64 или 64x32)"
                : "Choose Skin PNG File (64x64 or 64x32)";
        RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(title, new String[]{"png"}, selectedPath -> {
            if (selectedPath == null || selectedPath.trim().isEmpty()) {
                return;
            }
            RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
            cfg.enabled = true;
            RTConfigVisualsConfig.customSkinEnabled = true;
            RTConfigVisualsConfig.customSkinSource = 1;
            RTConfigVisualsConfig.customSkinFilePath = selectedPath;
            cfg.save();
            loadLocalSkinAsync(selectedPath, true, onUpdated);
        });
    }

    public void loadLocalSkinAsync(String path, boolean showToast) {
        loadLocalSkinAsync(path, showToast, null);
    }

    public void loadLocalSkinAsync(String path, boolean showToast, Runnable onUpdated) {
        ensureProfilesLoaded();
        if (path == null || path.trim().isEmpty()) return;
        final File file = new File(path.trim());
        final long token = requestSeq.incrementAndGet();
        executor.submit(() -> {
            try {
                if (!file.isFile()) {
                    if (showToast && token == requestSeq.get()) {
                        notifyOnMainThread(
                                "CustomSkinLoader",
                                RTConfigI18n.isRussian() ? "Файл скина не найден." : "Skin file not found."
                        );
                    }
                    return;
                }
                BufferedImage img = ImageIO.read(file);
                if (!isValidSkinImage(img)) {
                    if (showToast && token == requestSeq.get()) {
                        notifyOnMainThread(
                                "CustomSkinLoader",
                                RTConfigI18n.isRussian()
                                        ? "Неподдерживаемый размер PNG. Используйте 64x64, 64x32 или HD (2:1 / 1:1)."
                                        : "Invalid skin PNG dimensions. Use 64x64, 64x32, or HD (1:1 / 2:1)."
                        );
                    }
                    return;
                }
                BufferedImage normalized = normalizeSkinImage(img);
                String model = detectSlimFromImage(normalized) ? "slim" : "default";
                String cleanName = stripExtension(file.getName());
                File storedFile = new File(getCacheDir(), "local_" + sanitizeKey(cleanName) + "_" + Math.abs(file.getAbsolutePath().hashCode()) + ".png");
                ImageIO.write(normalized, "png", storedFile);
                File thumbFile = saveHeadThumbnail("local_" + sanitizeKey(cleanName) + "_" + Math.abs(file.getAbsolutePath().hashCode()), normalized);
                upsertLocalProfile(cleanName, storedFile.getAbsolutePath(), model, thumbFile, true);
                if (token != requestSeq.get()) return;
                uploadSkinOnMainThread(token, normalized, model, file.getName(), showToast, onUpdated);
            } catch (Throwable t) {
                if (showToast && token == requestSeq.get()) {
                    notifyOnMainThread(
                            "CustomSkinLoader",
                            (RTConfigI18n.isRussian() ? "Ошибка чтения PNG: " : "Failed to read PNG: ") + t.getMessage()
                    );
                }
            }
        });
    }

    public void pickLocalCapeFile() {
        pickLocalCapeFile(null);
    }

    public void pickLocalCapeFile(Runnable onUpdated) {
        String title = RTConfigI18n.isRussian()
                ? "Выберите PNG-файл плаща (64x32 или HD)"
                : "Choose Cape PNG File (64x32 or HD)";
        RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(title, new String[]{"png"}, selectedPath -> {
            if (selectedPath == null || selectedPath.trim().isEmpty()) {
                return;
            }
            RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
            cfg.enabled = true;
            RTConfigVisualsConfig.customSkinCapeEnabled = true;
            RTConfigVisualsConfig.customSkinCapeMode = 3;
            RTConfigVisualsConfig.customSkinCapePath = selectedPath;
            cfg.save();

            SkinProfile active = findProfileById(activeProfileId);
            if (active != null) {
                active.capeMode = 3;
                active.capePath = selectedPath;
                active.updatedAt = System.currentTimeMillis();
                saveProfiles();
            }
            loadLocalCapeAsync(selectedPath, true, onUpdated);
        });
    }

    public void loadLocalCapeAsync(String path, boolean showToast) {
        loadLocalCapeAsync(path, showToast, null);
    }

    public void loadLocalCapeAsync(String path, boolean showToast, Runnable onUpdated) {
        if (path == null || path.trim().isEmpty()) return;
        final File file = new File(path.trim());
        final long token = capeSeq.incrementAndGet();
        executor.submit(() -> {
            try {
                if (!file.isFile()) {
                    if (showToast && token == capeSeq.get()) {
                        notifyOnMainThread("CustomSkinLoader",
                                RTConfigI18n.isRussian() ? "Файл плаща не найден." : "Cape file not found.");
                    }
                    return;
                }
                BufferedImage img = ImageIO.read(file);
                if (!isValidCapeImage(img)) {
                    if (showToast && token == capeSeq.get()) {
                        notifyOnMainThread("CustomSkinLoader",
                                RTConfigI18n.isRussian()
                                        ? "Неверный размер плаща. Нужен 64x32 (2:1), 22x17 или HD."
                                        : "Invalid cape dimensions. Use 64x32 (2:1), 22x17, or HD.");
                    }
                    return;
                }
                BufferedImage normalized = normalizeCapeImage(img);
                File stored = new File(getCapeDir(), "custom_" + Math.abs(file.getAbsolutePath().hashCode()) + ".png");
                ImageIO.write(normalized, "png", stored);
                SkinProfile active = findProfileById(activeProfileId);
                if (active != null) {
                    active.capeMode = 3;
                    active.capePath = stored.getAbsolutePath();
                    active.updatedAt = System.currentTimeMillis();
                    saveProfiles();
                }
                if (token != capeSeq.get()) return;
                uploadCapeOnMainThread(token, normalized, showToast);
                if (onUpdated != null) {
                    Minecraft mc = Minecraft.getMinecraft();
                    if (mc != null) mc.addScheduledTask(onUpdated);
                }
            } catch (Throwable t) {
                if (showToast && token == capeSeq.get()) {
                    notifyOnMainThread("CustomSkinLoader",
                            (RTConfigI18n.isRussian() ? "Ошибка чтения плаща: " : "Failed to read cape: ") + t.getMessage());
                }
            }
        });
    }

    public void applyCapeForUsernameAsync(String rawName, int mode, boolean showToast) {
        final String username = rawName == null ? "" : rawName.trim();
        if (username.isEmpty() || (mode != 1 && mode != 2)) {
            if (mode == 0) {
                clearCapeTextureOnly();
            }
            return;
        }
        final long token = capeSeq.incrementAndGet();
        executor.submit(() -> {
            try {
                String cacheKey = (mode == 2 ? "optifine_" : "mojang_") + username;
                File cached = getCapeCacheFile(cacheKey);
                if (cached.isFile() && (System.currentTimeMillis() - cached.lastModified() < CACHE_TTL_MS)) {
                    BufferedImage img = ImageIO.read(cached);
                    if (isValidCapeImage(img)) {
                        if (token != capeSeq.get()) return;
                        uploadCapeOnMainThread(token, normalizeCapeImage(img), showToast);
                        return;
                    }
                }

                BufferedImage downloaded = null;
                if (mode == 2) {
                    String encoded = URLEncoder.encode(username, "UTF-8").replace("+", "%20");
                    downloaded = downloadSkinImage("http://s.optifine.net/capes/" + encoded + ".png");
                    if (!isValidCapeImage(downloaded)) {
                        downloaded = downloadSkinImage("https://optifine.net/capes/" + encoded + ".png");
                    }
                } else {
                    ResolvedSkin resolved = resolveOnlineSkin(username);
                    if (resolved != null && resolved.capeUrl != null && !resolved.capeUrl.isEmpty()) {
                        downloaded = downloadSkinImage(resolved.capeUrl);
                    }
                }

                if (isValidCapeImage(downloaded)) {
                    BufferedImage normalized = normalizeCapeImage(downloaded);
                    saveCapeCache(cacheKey, normalized);
                    if (token != capeSeq.get()) return;
                    uploadCapeOnMainThread(token, normalized, showToast);
                } else if (showToast && token == capeSeq.get()) {
                    clearCapeTextureOnly();
                    notifyOnMainThread("CustomSkinLoader",
                            RTConfigI18n.isRussian()
                                    ? ("Плащ не найден для " + username)
                                    : ("No cape found for " + username));
                }
            } catch (Throwable ignored) {
            }
        });
    }

    public void applyProfile(SkinProfile profile, boolean showToast) {
        if (profile == null) return;
        ensureProfilesLoaded();
        activeProfileId = profile.id;
        lastSwitchMs = System.currentTimeMillis();

        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        cfg.enabled = true;
        RTConfigVisualsConfig.customSkinEnabled = true;
        RTConfigVisualsConfig.customSkinSource = profile.sourceType;
        RTConfigVisualsConfig.customSkinArmModel = profile.armModel;
        RTConfigVisualsConfig.customSkinCapeMode = profile.capeMode;
        RTConfigVisualsConfig.customSkinCapeEnabled = profile.capeMode > 0;
        if (profile.capePath != null) {
            RTConfigVisualsConfig.customSkinCapePath = profile.capePath;
        }
        if (profile.sourceType == 1) {
            RTConfigVisualsConfig.customSkinFilePath = profile.skinPath;
            if (profile.username != null && !profile.username.isEmpty()) {
                RTConfigVisualsConfig.customSkinUsername = profile.username;
            }
        } else {
            RTConfigVisualsConfig.customSkinUsername = profile.username;
        }
        cfg.save();

        if (profile.sourceType == 1 && profile.skinPath != null && !profile.skinPath.trim().isEmpty()) {
            loadLocalSkinAsync(profile.skinPath, showToast);
        } else if (profile.username != null && !profile.username.trim().isEmpty()) {
            applyUsernameSkinAsync(profile.username, showToast);
        }

        if (profile.capeMode == 0) {
            clearCapeTextureOnly();
        } else if (profile.capeMode >= 4 && profile.capeMode <= 7) {
            long token = capeSeq.incrementAndGet();
            BufferedImage built = getOrCreateBuiltInCape(profile.capeMode);
            if (built != null) uploadCapeOnMainThread(token, built, false);
        } else if (profile.capeMode == 3 && profile.capePath != null && !profile.capePath.trim().isEmpty()) {
            loadLocalCapeAsync(profile.capePath, false);
        } else {
            String user = profile.username != null && !profile.username.trim().isEmpty()
                    ? profile.username.trim()
                    : (Minecraft.getMinecraft() != null && Minecraft.getMinecraft().getSession() != null
                    ? Minecraft.getMinecraft().getSession().getUsername() : "");
            if (!user.isEmpty()) {
                applyCapeForUsernameAsync(user, profile.capeMode, false);
            }
        }
    }

    public void updateActiveProfileArmAndCape(int armModel, int capeMode) {
        SkinProfile active = findProfileById(activeProfileId);
        if (active != null) {
            updateProfileSettings(active, armModel, capeMode);
        } else {
            lastSwitchMs = System.currentTimeMillis();
            RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
            RTConfigVisualsConfig.customSkinArmModel = Math.max(0, Math.min(2, armModel));
            RTConfigVisualsConfig.customSkinCapeMode = Math.max(0, Math.min(7, capeMode));
            RTConfigVisualsConfig.customSkinCapeEnabled = capeMode > 0;
            cfg.save();
            reloadCapeFromConfig(false);
        }
    }

    public void updateProfileSettings(SkinProfile profile, int armModel, int capeMode) {
        if (profile == null) return;
        profile.armModel = Math.max(0, Math.min(2, armModel));
        profile.capeMode = Math.max(0, Math.min(7, capeMode));
        profile.updatedAt = System.currentTimeMillis();
        saveProfiles();
        if (profile.id != null && profile.id.equals(activeProfileId)) {
            lastSwitchMs = System.currentTimeMillis();
            RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
            RTConfigVisualsConfig.customSkinArmModel = profile.armModel;
            RTConfigVisualsConfig.customSkinCapeMode = profile.capeMode;
            RTConfigVisualsConfig.customSkinCapeEnabled = profile.capeMode > 0;
            cfg.save();
            reloadCapeFromConfig(false);
        }
    }

    public void deleteProfile(String profileId) {
        if (profileId == null || profileId.isEmpty()) return;
        ensureProfilesLoaded();
        for (int i = 0; i < profiles.size(); i++) {
            if (profileId.equals(profiles.get(i).id)) {
                profiles.remove(i);
                break;
            }
        }
        if (profileId.equals(activeProfileId)) {
            activeProfileId = profiles.isEmpty() ? "" : profiles.get(0).id;
        }
        saveProfiles();
    }

    public void clearCustomSkin(boolean showToast) {
        requestSeq.incrementAndGet();
        capeSeq.incrementAndGet();
        activeDescription = "";
        detectedSkinType = "default";
        activeProfileId = "";
        lastSwitchMs = System.currentTimeMillis();
        final ResourceLocation prev = activeSkinLocation;
        activeSkinLocation = null;
        activeSkinImage = null;
        clearCapeTextureOnly();

        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        RTConfigVisualsConfig.customSkinEnabled = false;
        RTConfigVisualsConfig.customSkinFilePath = "";
        RTConfigVisualsConfig.customSkinCapeEnabled = false;
        cfg.save();

        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && prev != null) {
            mc.addScheduledTask(() -> {
                try {
                    mc.getTextureManager().deleteTexture(prev);
                } catch (Throwable ignored) {
                }
            });
        }
        if (showToast) {
            Notifications.INSTANCE.send(
                    "CustomSkinLoader",
                    RTConfigI18n.isRussian() ? "Скин и плащ сброшены." : "Restored default player skin & cape."
            );
        }
    }

    private void clearCapeTextureOnly() {
        capeSeq.incrementAndGet();
        final ResourceLocation prevCape = activeCapeLocation;
        activeCapeLocation = null;
        activeCapeImage = null;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && prevCape != null) {
            mc.addScheduledTask(() -> {
                try {
                    mc.getTextureManager().deleteTexture(prevCape);
                } catch (Throwable ignored) {
                }
            });
        }
    }

    public boolean shouldOverride(NetworkPlayerInfo info, AbstractClientPlayer player) {
        if (!isCustomSkinActive()) return false;
        return matchesTargetScope(info, player);
    }

    public boolean shouldOverrideCape(NetworkPlayerInfo info, AbstractClientPlayer player) {
        if (!isCustomCapeActive()) return false;
        return matchesTargetScope(info, player);
    }

    private boolean matchesTargetScope(NetworkPlayerInfo info, AbstractClientPlayer player) {
        if (RTConfigVisualsConfig.customSkinScope == 1) {
            return true;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return false;
        if (player == mc.thePlayer) return true;

        UUID selfId = mc.thePlayer.getUniqueID();
        String selfName = mc.thePlayer.getName();
        GameProfile target = null;
        if (info != null) {
            target = info.getGameProfile();
        } else if (player != null) {
            target = player.getGameProfile();
        }
        if (target == null) return false;
        if (selfId != null && selfId.equals(target.getId())) return true;
        return selfName != null && target.getName() != null && selfName.equalsIgnoreCase(target.getName());
    }

    public String getEffectiveSkinType() {
        switch (RTConfigVisualsConfig.customSkinArmModel) {
            case 1:
                return "default";
            case 2:
                return "slim";
            case 0:
            default:
                return "slim".equalsIgnoreCase(detectedSkinType) ? "slim" : "default";
        }
    }

    public ResourceLocation resolveSkinLocation(NetworkPlayerInfo info, ResourceLocation original) {
        return shouldOverride(info, null) ? activeSkinLocation : original;
    }

    public String resolveSkinType(NetworkPlayerInfo info, String original) {
        return shouldOverride(info, null) ? getEffectiveSkinType() : original;
    }

    public ResourceLocation resolveCapeLocation(NetworkPlayerInfo info, ResourceLocation original) {
        return shouldOverrideCape(info, null) ? activeCapeLocation : original;
    }

    public ResourceLocation resolvePlayerSkinLocation(AbstractClientPlayer player, ResourceLocation original) {
        return shouldOverride(null, player) ? activeSkinLocation : original;
    }

    public String resolvePlayerSkinType(AbstractClientPlayer player, String original) {
        return shouldOverride(null, player) ? getEffectiveSkinType() : original;
    }

    public ResourceLocation resolvePlayerCapeLocation(AbstractClientPlayer player, ResourceLocation original) {
        return shouldOverrideCape(null, player) ? activeCapeLocation : original;
    }

    private void uploadSkinOnMainThread(long token, BufferedImage img, String model, String label, boolean showToast, Runnable onComplete) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        mc.addScheduledTask(() -> {
            if (token != requestSeq.get()) return;
            try {
                ResourceLocation prev = activeSkinLocation;
                DynamicTexture dynTex = new DynamicTexture(img);
                ResourceLocation loc = mc.getTextureManager().getDynamicTextureLocation("rtconfig_custom_skin_" + token, dynTex);
                activeSkinLocation = loc;
                activeSkinImage = img;
                detectedSkinType = "slim".equalsIgnoreCase(model) ? "slim" : "default";
                activeDescription = label;
                lastSwitchMs = System.currentTimeMillis();
                if (prev != null && !prev.equals(loc)) {
                    try {
                        mc.getTextureManager().deleteTexture(prev);
                    } catch (Throwable ignored) {
                    }
                }
                if (showToast) {
                    String modelText = "slim".equalsIgnoreCase(getEffectiveSkinType()) ? "Slim" : "Classic";
                    Notifications.INSTANCE.send(
                            "CustomSkinLoader",
                            RTConfigI18n.isRussian()
                                    ? ("Скин применён: " + label + " (" + modelText + ")")
                                    : ("Skin applied: " + label + " (" + modelText + ")")
                    );
                }
                if (onComplete != null) {
                    onComplete.run();
                }
            } catch (Throwable ignored) {
            }
        });
    }

    private void uploadCapeOnMainThread(long token, BufferedImage img, boolean showToast) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        mc.addScheduledTask(() -> {
            if (token != capeSeq.get()) return;
            try {
                ResourceLocation prev = activeCapeLocation;
                DynamicTexture dynTex = new DynamicTexture(img);
                ResourceLocation loc = mc.getTextureManager().getDynamicTextureLocation("rtconfig_custom_cape_" + token, dynTex);
                activeCapeLocation = loc;
                activeCapeImage = img;
                lastSwitchMs = System.currentTimeMillis();
                if (prev != null && !prev.equals(loc)) {
                    try {
                        mc.getTextureManager().deleteTexture(prev);
                    } catch (Throwable ignored) {
                    }
                }
                if (showToast) {
                    Notifications.INSTANCE.send(
                            "CustomSkinLoader",
                            RTConfigI18n.isRussian() ? "Плащ применён." : "Cape applied."
                    );
                }
            } catch (Throwable ignored) {
            }
        });
    }

    private synchronized void ensureProfilesLoaded() {
        if (profilesLoaded) return;
        profilesLoaded = true;
        File file = getProfilesFile();
        if (file.isFile()) {
            try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
                Type listType = new TypeToken<ArrayList<SkinProfile>>() {}.getType();
                List<SkinProfile> loaded = GSON.fromJson(reader, listType);
                if (loaded != null) {
                    profiles.clear();
                    for (SkinProfile p : loaded) {
                        if (p != null && p.id != null && !p.id.isEmpty()) {
                            profiles.add(p);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        // Ensure active config skin is present in profiles list if user already configured one
        if (RTConfigVisualsConfig.customSkinSource == 1 && RTConfigVisualsConfig.customSkinFilePath != null
                && !RTConfigVisualsConfig.customSkinFilePath.trim().isEmpty()) {
            File f = new File(RTConfigVisualsConfig.customSkinFilePath.trim());
            if (f.isFile()) {
                upsertLocalProfile(stripExtension(f.getName()), f.getAbsolutePath(), null, null, false);
            }
        } else if (RTConfigVisualsConfig.customSkinUsername != null && !RTConfigVisualsConfig.customSkinUsername.trim().isEmpty()) {
            upsertUsernameProfile(RTConfigVisualsConfig.customSkinUsername.trim(), null, null, false);
        }
        if (activeProfileId.isEmpty() && !profiles.isEmpty()) {
            activeProfileId = profiles.get(0).id;
        }
    }

    private synchronized void saveProfiles() {
        try {
            File file = getProfilesFile();
            if (!file.getParentFile().exists()) file.getParentFile().mkdirs();
            try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
                GSON.toJson(new ArrayList<>(profiles), writer);
            }
        } catch (Throwable ignored) {
        }
    }

    private SkinProfile findProfileById(String id) {
        if (id == null || id.isEmpty()) return null;
        for (SkinProfile p : profiles) {
            if (id.equals(p.id)) return p;
        }
        return null;
    }

    private void upsertUsernameProfile(String username, String detectedModel, File thumbFile, boolean makeActive) {
        String id = "user:" + username.toLowerCase(Locale.ENGLISH);
        SkinProfile existing = findProfileById(id);
        if (existing == null) {
            existing = new SkinProfile();
            existing.id = id;
            existing.name = username;
            existing.sourceType = 0;
            existing.username = username;
            existing.armModel = "slim".equalsIgnoreCase(detectedModel) ? 2 : 0;
            existing.capeMode = RTConfigVisualsConfig.customSkinCapeMode;
            profiles.add(0, existing);
        } else {
            existing.name = username;
            existing.username = username;
            if (existing.armModel == 0 && "slim".equalsIgnoreCase(detectedModel)) {
                existing.armModel = 2;
            }
        }
        if (thumbFile != null && thumbFile.isFile()) {
            existing.headThumbPath = thumbFile.getAbsolutePath();
        }
        existing.updatedAt = System.currentTimeMillis();
        if (makeActive) {
            activeProfileId = existing.id;
        }
        saveProfiles();
    }

    private void upsertLocalProfile(String name, String path, String detectedModel, File thumbFile, boolean makeActive) {
        String id = "local:" + Math.abs(path.toLowerCase(Locale.ENGLISH).hashCode());
        SkinProfile existing = findProfileById(id);
        if (existing == null) {
            existing = new SkinProfile();
            existing.id = id;
            existing.name = (name == null || name.isEmpty()) ? "Custom Skin" : name;
            existing.sourceType = 1;
            existing.skinPath = path;
            existing.armModel = "slim".equalsIgnoreCase(detectedModel) ? 2 : 0;
            existing.capeMode = RTConfigVisualsConfig.customSkinCapeMode;
            profiles.add(0, existing);
        } else {
            if (name != null && !name.isEmpty()) existing.name = name;
            existing.skinPath = path;
        }
        if (thumbFile != null && thumbFile.isFile()) {
            existing.headThumbPath = thumbFile.getAbsolutePath();
        }
        existing.updatedAt = System.currentTimeMillis();
        if (makeActive) {
            activeProfileId = existing.id;
        }
        saveProfiles();
    }

    private static void notifyOnMainThread(String title, String message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null) {
            mc.addScheduledTask(() -> Notifications.INSTANCE.send(title, message));
        } else {
            Notifications.INSTANCE.send(title, message);
        }
    }

    private static final class ResolvedSkin {
        final BufferedImage image;
        final String model;
        final String capeUrl;

        ResolvedSkin(BufferedImage image, String model, String capeUrl) {
            this.image = image;
            this.model = model;
            this.capeUrl = capeUrl;
        }
    }

    private ResolvedSkin resolveOnlineSkin(String username) {
        try {
            String encoded = URLEncoder.encode(username, "UTF-8");
            String profileJson = httpGetText("https://api.mojang.com/users/profiles/minecraft/" + encoded);
            if (!profileJson.isEmpty()) {
                JsonObject obj = new JsonParser().parse(profileJson).getAsJsonObject();
                if (obj.has("id")) {
                    String uuid = obj.get("id").getAsString();
                    String sessionJson = httpGetText("https://sessionserver.mojang.com/session/minecraft/profile/" + uuid);
                    if (!sessionJson.isEmpty()) {
                        JsonObject sObj = new JsonParser().parse(sessionJson).getAsJsonObject();
                        JsonArray props = sObj.has("properties") ? sObj.getAsJsonArray("properties") : null;
                        if (props != null) {
                            for (JsonElement el : props) {
                                if (!el.isJsonObject()) continue;
                                JsonObject p = el.getAsJsonObject();
                                if (p.has("name") && "textures".equals(p.get("name").getAsString()) && p.has("value")) {
                                    byte[] decoded = Base64.getDecoder().decode(p.get("value").getAsString());
                                    String texStr = new String(decoded, StandardCharsets.UTF_8);
                                    JsonObject texJson = new JsonParser().parse(texStr).getAsJsonObject();
                                    JsonObject textures = texJson.has("textures") ? texJson.getAsJsonObject("textures") : null;
                                    String capeUrl = null;
                                    if (textures != null && textures.has("CAPE") && textures.get("CAPE").isJsonObject()) {
                                        JsonObject capeObj = textures.getAsJsonObject("CAPE");
                                        if (capeObj.has("url")) {
                                            capeUrl = capeObj.get("url").getAsString();
                                        }
                                    }
                                    JsonObject skin = (textures != null && textures.has("SKIN")) ? textures.getAsJsonObject("SKIN") : null;
                                    if (skin != null && skin.has("url")) {
                                        String skinUrl = skin.get("url").getAsString();
                                        String model = "default";
                                        if (skin.has("metadata") && skin.get("metadata").isJsonObject()) {
                                            JsonObject meta = skin.getAsJsonObject("metadata");
                                            if (meta.has("model")) {
                                                model = meta.get("model").getAsString();
                                            }
                                        }
                                        BufferedImage img = downloadSkinImage(skinUrl);
                                        if (isValidSkinImage(img)) {
                                            return new ResolvedSkin(img, model, capeUrl);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            String encoded = URLEncoder.encode(username, "UTF-8");
            String ashcon = httpGetText("https://api.ashcon.app/mojang/v2/user/" + encoded);
            if (!ashcon.isEmpty()) {
                JsonObject obj = new JsonParser().parse(ashcon).getAsJsonObject();
                JsonObject textures = obj.has("textures") && obj.get("textures").isJsonObject()
                        ? obj.getAsJsonObject("textures") : null;
                boolean slim = textures != null && textures.has("slim") && textures.get("slim").getAsBoolean();
                String capeUrl = null;
                if (textures != null && textures.has("cape") && textures.get("cape").isJsonObject()) {
                    JsonObject capeObj = textures.getAsJsonObject("cape");
                    if (capeObj.has("url")) capeUrl = capeObj.get("url").getAsString();
                }
                JsonObject skin = textures != null && textures.has("skin") && textures.get("skin").isJsonObject()
                        ? textures.getAsJsonObject("skin") : null;
                if (skin != null && skin.has("url")) {
                    BufferedImage img = downloadSkinImage(skin.get("url").getAsString());
                    if (isValidSkinImage(img)) {
                        return new ResolvedSkin(img, slim ? "slim" : "default", capeUrl);
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            String encoded = URLEncoder.encode(username, "UTF-8");
            String[] mirrors = {
                    "https://minotar.net/skin/" + encoded,
                    "https://mc-heads.net/skin/" + encoded
            };
            for (String mirror : mirrors) {
                BufferedImage img = downloadSkinImage(mirror);
                if (isValidSkinImage(img)) {
                    return new ResolvedSkin(img, null, null);
                }
            }
        } catch (Throwable ignored) {
        }

        return null;
    }

    private BufferedImage downloadSkinImage(String urlStr) {
        try {
            byte[] bytes = httpGetBytes(urlStr, MAX_SKIN_BYTES);
            if (bytes == null || bytes.length < 32) return null;
            return ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isValidSkinImage(BufferedImage img) {
        if (img == null) return false;
        int w = img.getWidth();
        int h = img.getHeight();
        if (w < 64 || h < 32 || w > 1024 || h > 1024) return false;
        return (w == h) || (w == h * 2);
    }

    private static boolean isValidCapeImage(BufferedImage img) {
        if (img == null) return false;
        int w = img.getWidth();
        int h = img.getHeight();
        return w >= 22 && h >= 17 && w <= 2048 && h <= 1024;
    }

    /**
     * Normalizes OptiFine 46x22 / 22x17 / 64x32 capes onto a crisp 64x32 (scaled) ARGB texture canvas.
     */
    private static BufferedImage normalizeCapeImage(BufferedImage src) {
        int w = src.getWidth();
        int h = src.getHeight();
        int tw = 64;
        int th = 32;
        if (w >= 64 && w == h * 2) {
            tw = w;
            th = h;
        } else if (w == 46 && h == 22) {
            tw = 64;
            th = 32;
        }
        BufferedImage out = new BufferedImage(tw, th, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        if (w == 22 && h == 17) {
            g.drawImage(src, 0, 0, w, h, null);
        } else {
            g.drawImage(src, 0, 0, tw, th, 0, 0, w, h, null);
        }
        g.dispose();
        return out;
    }

    private static boolean detectSlimFromImage(BufferedImage img) {
        if (img == null || img.getWidth() < 64 || img.getHeight() < 64) return false;
        int scale = Math.max(1, img.getWidth() / 64);
        int xStart = 54 * scale;
        int xEnd = Math.min(img.getWidth(), 56 * scale);
        int yStart = 20 * scale;
        int yEnd = Math.min(img.getHeight(), 32 * scale);
        for (int y = yStart; y < yEnd; y++) {
            for (int x = xStart; x < xEnd; x++) {
                int alpha = (img.getRGB(x, y) >>> 24) & 0xFF;
                if (alpha > 12) {
                    return false;
                }
            }
        }
        return true;
    }

    private static BufferedImage normalizeSkinImage(BufferedImage src) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (w == h) {
            BufferedImage copy = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = copy.createGraphics();
            g.drawImage(src, 0, 0, null);
            g.dispose();
            return copy;
        }
        int s = Math.max(1, w / 64);
        BufferedImage out = new BufferedImage(w, w, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, w, h, 0, 0, w, h, null);

        copyFlipped(g, src, 4 * s, 16 * s, 4 * s, 4 * s, 20 * s, 48 * s);
        copyFlipped(g, src, 8 * s, 16 * s, 4 * s, 4 * s, 24 * s, 48 * s);
        copyFlipped(g, src, 0 * s, 20 * s, 4 * s, 12 * s, 24 * s, 52 * s);
        copyFlipped(g, src, 4 * s, 20 * s, 4 * s, 12 * s, 20 * s, 52 * s);
        copyFlipped(g, src, 8 * s, 20 * s, 4 * s, 12 * s, 16 * s, 52 * s);
        copyFlipped(g, src, 12 * s, 20 * s, 4 * s, 12 * s, 28 * s, 52 * s);

        copyFlipped(g, src, 44 * s, 16 * s, 4 * s, 4 * s, 36 * s, 48 * s);
        copyFlipped(g, src, 48 * s, 16 * s, 4 * s, 4 * s, 40 * s, 48 * s);
        copyFlipped(g, src, 40 * s, 20 * s, 4 * s, 12 * s, 40 * s, 52 * s);
        copyFlipped(g, src, 44 * s, 20 * s, 4 * s, 12 * s, 36 * s, 52 * s);
        copyFlipped(g, src, 48 * s, 20 * s, 4 * s, 12 * s, 32 * s, 52 * s);
        copyFlipped(g, src, 52 * s, 20 * s, 4 * s, 12 * s, 44 * s, 52 * s);

        g.dispose();
        return out;
    }

    private static void copyFlipped(Graphics2D g, BufferedImage src, int sx, int sy, int sw, int sh, int dx, int dy) {
        g.drawImage(src, dx, dy, dx + sw, dy + sh, sx + sw, sy, sx, sy + sh, null);
    }

    private File saveHeadThumbnail(String key, BufferedImage normalizedSkin) {
        if (normalizedSkin == null) return null;
        try {
            int s = Math.max(1, normalizedSkin.getWidth() / 64);
            BufferedImage thumb = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = thumb.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            // Base face (8,8 -> 16,16)
            g.drawImage(normalizedSkin, 3, 3, 45, 45, 8 * s, 8 * s, 16 * s, 16 * s, null);
            // Hat overlay (40,8 -> 48,16)
            g.drawImage(normalizedSkin, 1, 1, 47, 47, 40 * s, 8 * s, 48 * s, 16 * s, null);
            g.dispose();
            File out = new File(getHeadsDir(), key + ".png");
            ImageIO.write(thumb, "png", out);
            return out;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private File getBaseDir() {
        Minecraft mc = Minecraft.getMinecraft();
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = new File(new File(base, "OneConfig"), "rtconfig");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File getProfilesFile() {
        return new File(getBaseDir(), "skin_profiles.json");
    }

    private File getCacheDir() {
        File dir = new File(getBaseDir(), "skins");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File getHeadsDir() {
        File dir = new File(getCacheDir(), "heads");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File getCapeDir() {
        File dir = new File(getCacheDir(), "capes");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private final BufferedImage[] builtInCapes = new BufferedImage[8];

    public synchronized BufferedImage getOrCreateBuiltInCape(int mode) {
        if (mode < 4 || mode > 7) return null;
        if (builtInCapes[mode] != null) return builtInCapes[mode];
        BufferedImage img = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        if (mode == 4) {
            // Copper Cape (Oxidized terracotta top -> patina teal bottom arch, matching Minecraft Copper Cape)
            int[] front = new int[10 * 16];
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 10; x++) {
                    // Diagonal patina split + copper arch motif
                    float diag = (x * 0.72f + (15 - y) * 1.05f);
                    boolean isRim = (x == 0 || x == 9 || y == 0 || y == 15);
                    boolean topArch = (x >= 2 && x <= 7 && y >= 1 && y <= 5) && !((x == 2 || x == 7) && y == 1);
                    boolean botArch = (x >= 2 && x <= 7 && y >= 10 && y <= 15) && !((x == 2 || x == 7) && y == 10);
                    int n = ((x * 7 + y * 13) % 5) - 2;
                    int col;
                    if (diag > 12.2f) {
                        // Copper terracotta side
                        col = topArch ? adjustColor(0xFF9C513D, n * 6) : (isRim ? adjustColor(0xFFB3684E, n * 5) : adjustColor(0xFFC4795E, n * 8));
                    } else if (diag > 10.2f) {
                        // Transitional weathered turquoise-tan edge
                        col = adjustColor(0xFF839B84, n * 10);
                    } else {
                        // Oxidized Copper Teal side
                        col = botArch ? adjustColor(0xFF3E6F64, n * 6) : (isRim ? adjustColor(0xFF4F9283, n * 6) : adjustColor(0xFF5CA895, n * 8));
                    }
                    front[y * 10 + x] = col;
                }
            }
            paintCapeFacesAndElytra(img, front, 0xFF8A4938, 0xFF3A675D);
        } else if (mode == 5) {
            // Migrator Cape (Deep crimson banner with bold golden crown/chevron border)
            int[] front = new int[10 * 16];
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 10; x++) {
                    boolean goldBorder = (x == 0 || x == 9 || y == 0 || y == 15);
                    boolean goldStripe = (x == 4 || x == 5) && (y >= 3 && y <= 12)
                            || (y == 5 || y == 6) && (x >= 2 && x <= 7);
                    int n = ((x * 11 + y * 5) % 4) - 2;
                    int col = goldBorder ? adjustColor(0xFFE5AD2A, n * 6)
                            : (goldStripe ? adjustColor(0xFFF3C447, n * 6) : adjustColor(0xFF8C1D24, n * 7));
                    front[y * 10 + x] = col;
                }
            }
            paintCapeFacesAndElytra(img, front, 0xFF6B141A, 0xFFD0971E);
        } else if (mode == 6) {
            // Vanilla Cape (Pixel grass meadow -> rich soil -> deepslate base)
            int[] front = new int[10 * 16];
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 10; x++) {
                    int n = ((x * 9 + y * 17) % 5) - 2;
                    int overhang = 3 + ((x * 3 + 1) % 2);
                    int col;
                    if (y < overhang) {
                        col = adjustColor(0xFF5EAA3E, n * 8);
                    } else if (y < 10) {
                        col = adjustColor(0xFF7B5438, n * 9);
                    } else {
                        col = adjustColor(0xFF5A5E66, n * 8);
                    }
                    front[y * 10 + x] = col;
                }
            }
            paintCapeFacesAndElytra(img, front, 0xFF4D8A33, 0xFF4B4E54);
        } else {
            // Cherry Blossom Cape (Soft sky gradient + dark cherry branch & pink blossoms)
            int[] front = new int[10 * 16];
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 10; x++) {
                    int n = ((x * 7 + y * 11) % 4) - 2;
                    boolean branch = (x == 2 && y >= 6 && y <= 14) || (y == 8 && x >= 2 && x <= 6);
                    boolean petal = ((x >= 3 && x <= 8 && y >= 2 && y <= 6) && ((x + y) % 3 != 0))
                            || (x == 1 && y >= 4 && y <= 6) || (x == 7 && y == 11);
                    int col;
                    if (petal) {
                        col = adjustColor(0xFFF69CC0, n * 8);
                    } else if (branch) {
                        col = adjustColor(0xFF472C2B, n * 5);
                    } else {
                        col = y < 8 ? adjustColor(0xFFFED8E7, n * 4) : adjustColor(0xFFF3B7D0, n * 5);
                    }
                    front[y * 10 + x] = col;
                }
            }
            paintCapeFacesAndElytra(img, front, 0xFFEA9CBF, 0xFF472C2B);
        }
        builtInCapes[mode] = img;
        return img;
    }

    private static void paintCapeFacesAndElytra(BufferedImage img, int[] front10x16, int edgeTop, int edgeBottom) {
        // Fill base 64x32 transparent then paint standard Mojang Cape UVs
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 10; x++) {
                int c = front10x16[y * 10 + x];
                img.setRGB(1 + x, 1 + y, c);         // Front face (1..10, 1..16)
                img.setRGB(12 + (9 - x), 1 + y, adjustColor(c, -14)); // Back face (12..21, 1..16)
            }
            // Side edges (0 and 11)
            img.setRGB(0, 1 + y, front10x16[y * 10]);
            img.setRGB(11, 1 + y, front10x16[y * 10 + 9]);
        }
        for (int x = 1; x <= 10; x++) {
            img.setRGB(x, 0, edgeTop);
            img.setRGB(x + 10, 0, edgeBottom);
        }
        // Elytra wing UV region at x=22..45, y=0..21 (clean folded/sculpted wing mapping derived from front cape pixels)
        for (int ey = 0; ey < 22; ey++) {
            for (int ex = 0; ex < 12; ex++) {
                boolean wingShape = true;
                if (ex < 2 && ey < 3) wingShape = false;
                if (ex > 9 && ey > 18) wingShape = false;
                if (ey == 0 && (ex < 3 || ex > 8)) wingShape = false;
                if (!wingShape) continue;
                int sx = Math.min(9, (ex * 10) / 12);
                int sy = Math.min(15, (ey * 16) / 22);
                int baseCol = front10x16[sy * 10 + sx];
                int shaded = (ex == 0 || ex == 11 || ey == 21) ? adjustColor(baseCol, -24) : baseCol;
                img.setRGB(24 + ex, ey, shaded);
            }
        }
    }

    private static int adjustColor(int argb, int delta) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.max(0, Math.min(255, ((argb >>> 16) & 0xFF) + delta));
        int g = Math.max(0, Math.min(255, ((argb >>> 8) & 0xFF) + delta));
        int b = Math.max(0, Math.min(255, (argb & 0xFF) + delta));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static String sanitizeKey(String raw) {
        if (raw == null) return "skin";
        return raw.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9._-]", "_");
    }

    private static String stripExtension(String name) {
        if (name == null) return "Skin";
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private File getCachePngFile(String username) {
        return new File(getCacheDir(), sanitizeKey(username) + ".png");
    }

    private File getCacheMetaFile(String username) {
        return new File(getCacheDir(), sanitizeKey(username) + ".meta");
    }

    private File getCapeCacheFile(String key) {
        return new File(getCapeDir(), sanitizeKey(key) + ".png");
    }

    private void saveSkinCache(String username, BufferedImage img, String model) {
        try {
            File png = getCachePngFile(username);
            ImageIO.write(img, "png", png);
            File meta = getCacheMetaFile(username);
            try (FileOutputStream fos = new FileOutputStream(meta)) {
                fos.write(("slim".equalsIgnoreCase(model) ? "slim" : "default").getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
        }
    }

    private void saveCapeCache(String key, BufferedImage img) {
        try {
            ImageIO.write(img, "png", getCapeCacheFile(key));
        } catch (Throwable ignored) {
        }
    }

    private String readModelMeta(File metaFile) {
        if (metaFile == null || !metaFile.isFile()) return null;
        try (FileInputStream fis = new FileInputStream(metaFile);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[64];
            int n = fis.read(buf);
            if (n > 0) {
                baos.write(buf, 0, n);
                String s = new String(baos.toByteArray(), StandardCharsets.UTF_8).trim().toLowerCase(Locale.ENGLISH);
                if ("slim".equals(s) || "default".equals(s)) {
                    return s;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private String httpGetText(String urlStr) throws Exception {
        byte[] bytes = httpGetBytes(urlStr, 512 * 1024);
        return bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
    }

    private byte[] httpGetBytes(String urlStr, int maxBytes) throws Exception {
        String current = urlStr;
        for (int r = 0; r < 5; r++) {
            URL url = new URL(current);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) RTConfig-SkinLoader");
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
}
