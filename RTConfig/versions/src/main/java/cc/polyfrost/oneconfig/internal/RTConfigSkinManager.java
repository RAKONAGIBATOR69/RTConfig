package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.utils.Notifications;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Client-side CustomSkinLoader manager for 1.8.9:
 * - Resolves skins from licensed Minecraft usernames (Mojang API + SessionServer + mirrors)
 * - Loads local custom .png skin files chosen via off-GL-thread file dialog
 * - Automatically converts legacy 64x32 skins to 64x64 and detects Slim (Alex) vs Classic (Steve)
 * - Uploads textures safely on the Minecraft main thread and frees previous DynamicTextures
 */
public final class RTConfigSkinManager {
    public static final RTConfigSkinManager INSTANCE = new RTConfigSkinManager();

    private static final int MAX_SKIN_BYTES = 4 * 1024 * 1024;
    private static final long CACHE_TTL_MS = 6L * 60L * 60L * 1000L;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RTConfig-SkinLoader");
        t.setDaemon(true);
        return t;
    });
    private final AtomicLong requestSeq = new AtomicLong(0L);

    private volatile ResourceLocation activeSkinLocation = null;
    private volatile String detectedSkinType = "default";
    private volatile String activeDescription = "";
    private volatile boolean initialized = false;
    private volatile boolean initialLoadAttempted = false;

    private RTConfigSkinManager() {
    }

    public void init() {
        if (initialized) return;
        initialized = true;
        if (RTConfigVisualsConfig.getInstance().enabled && RTConfigVisualsConfig.customSkinEnabled) {
            reloadFromConfig(false);
        }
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

    public ResourceLocation getActiveSkinLocation() {
        return activeSkinLocation;
    }

    public String getActiveDescription() {
        return activeDescription;
    }

    public void reloadFromConfig(boolean showToast) {
        initialLoadAttempted = true;
        if (RTConfigVisualsConfig.customSkinSource == 1) {
            String path = RTConfigVisualsConfig.customSkinFilePath;
            if (path != null && !path.trim().isEmpty()) {
                loadLocalSkinAsync(path.trim(), showToast);
                return;
            }
        }
        String username = RTConfigVisualsConfig.customSkinUsername;
        if (username != null && !username.trim().isEmpty()) {
            applyUsernameSkinAsync(username.trim(), showToast);
        }
    }

    public void applyUsernameSkinAsync(String rawName, boolean showToast) {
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
                        uploadSkinOnMainThread(token, normalized, cachedModel, username, showToast);
                        return;
                    }
                }

                ResolvedSkin resolved = resolveOnlineSkin(username);
                if (resolved == null || resolved.image == null) {
                    // Fallback to stale cache if offline
                    if (pngCache.isFile()) {
                        BufferedImage staleImg = ImageIO.read(pngCache);
                        if (isValidSkinImage(staleImg)) {
                            String cachedModel = readModelMeta(metaCache);
                            if (cachedModel == null) {
                                cachedModel = detectSlimFromImage(staleImg) ? "slim" : "default";
                            }
                            if (token != requestSeq.get()) return;
                            uploadSkinOnMainThread(token, normalizeSkinImage(staleImg), cachedModel, username, showToast);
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
                if (token != requestSeq.get()) return;
                uploadSkinOnMainThread(token, normalized, model, username, showToast);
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
            loadLocalSkinAsync(selectedPath, true);
        });
    }

    public void loadLocalSkinAsync(String path, boolean showToast) {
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
                if (token != requestSeq.get()) return;
                uploadSkinOnMainThread(token, normalized, model, file.getName(), showToast);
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

    public void clearCustomSkin(boolean showToast) {
        requestSeq.incrementAndGet();
        activeDescription = "";
        detectedSkinType = "default";
        final ResourceLocation prev = activeSkinLocation;
        activeSkinLocation = null;

        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        RTConfigVisualsConfig.customSkinEnabled = false;
        RTConfigVisualsConfig.customSkinFilePath = "";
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
                    RTConfigI18n.isRussian() ? "Скин сброшен на стандартный." : "Restored default player skin."
            );
        }
    }

    public boolean shouldOverride(NetworkPlayerInfo info, AbstractClientPlayer player) {
        if (!isCustomSkinActive()) return false;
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

    public ResourceLocation resolvePlayerSkinLocation(AbstractClientPlayer player, ResourceLocation original) {
        return shouldOverride(null, player) ? activeSkinLocation : original;
    }

    public String resolvePlayerSkinType(AbstractClientPlayer player, String original) {
        return shouldOverride(null, player) ? getEffectiveSkinType() : original;
    }

    private void uploadSkinOnMainThread(long token, BufferedImage img, String model, String label, boolean showToast) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        mc.addScheduledTask(() -> {
            if (token != requestSeq.get()) return;
            try {
                ResourceLocation prev = activeSkinLocation;
                DynamicTexture dynTex = new DynamicTexture(img);
                ResourceLocation loc = mc.getTextureManager().getDynamicTextureLocation("rtconfig_custom_skin_" + token, dynTex);
                activeSkinLocation = loc;
                detectedSkinType = "slim".equalsIgnoreCase(model) ? "slim" : "default";
                activeDescription = label;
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
            } catch (Throwable ignored) {
            }
        });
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

        ResolvedSkin(BufferedImage image, String model) {
            this.image = image;
            this.model = model;
        }
    }

    private ResolvedSkin resolveOnlineSkin(String username) {
        // 1. Official Mojang API + SessionServer (provides exact texture URL + slim/default metadata)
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
                                            return new ResolvedSkin(img, model);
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

        // 2. Ashcon Mojang mirror fallback (includes slim boolean)
        try {
            String encoded = URLEncoder.encode(username, "UTF-8");
            String ashcon = httpGetText("https://api.ashcon.app/mojang/v2/user/" + encoded);
            if (!ashcon.isEmpty()) {
                JsonObject obj = new JsonParser().parse(ashcon).getAsJsonObject();
                JsonObject textures = obj.has("textures") && obj.get("textures").isJsonObject()
                        ? obj.getAsJsonObject("textures") : null;
                boolean slim = textures != null && textures.has("slim") && textures.get("slim").getAsBoolean();
                JsonObject skin = textures != null && textures.has("skin") && textures.get("skin").isJsonObject()
                        ? textures.getAsJsonObject("skin") : null;
                if (skin != null && skin.has("url")) {
                    BufferedImage img = downloadSkinImage(skin.get("url").getAsString());
                    if (isValidSkinImage(img)) {
                        return new ResolvedSkin(img, slim ? "slim" : "default");
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        // 3. Direct PNG mirrors (auto-detects slim/classic from arm pixels)
        try {
            String encoded = URLEncoder.encode(username, "UTF-8");
            String[] mirrors = {
                    "https://minotar.net/skin/" + encoded,
                    "https://mc-heads.net/skin/" + encoded
            };
            for (String mirror : mirrors) {
                BufferedImage img = downloadSkinImage(mirror);
                if (isValidSkinImage(img)) {
                    return new ResolvedSkin(img, null);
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

    /**
     * Converts legacy 64x32 skins (1.7 format) into standard 64x64 1.8 skins cleanly.
     */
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

        // Mirror Right Leg (0, 16) -> Left Leg (16, 48)
        copyFlipped(g, src, 4 * s, 16 * s, 4 * s, 4 * s, 20 * s, 48 * s, s);
        copyFlipped(g, src, 8 * s, 16 * s, 4 * s, 4 * s, 24 * s, 48 * s, s);
        copyFlipped(g, src, 0 * s, 20 * s, 4 * s, 12 * s, 24 * s, 52 * s, s);
        copyFlipped(g, src, 4 * s, 20 * s, 4 * s, 12 * s, 20 * s, 52 * s, s);
        copyFlipped(g, src, 8 * s, 20 * s, 4 * s, 12 * s, 16 * s, 52 * s, s);
        copyFlipped(g, src, 12 * s, 20 * s, 4 * s, 12 * s, 28 * s, 52 * s, s);

        // Mirror Right Arm (40, 16) -> Left Arm (32, 48)
        copyFlipped(g, src, 44 * s, 16 * s, 4 * s, 4 * s, 36 * s, 48 * s, s);
        copyFlipped(g, src, 48 * s, 16 * s, 4 * s, 4 * s, 40 * s, 48 * s, s);
        copyFlipped(g, src, 40 * s, 20 * s, 4 * s, 12 * s, 40 * s, 52 * s, s);
        copyFlipped(g, src, 44 * s, 20 * s, 4 * s, 12 * s, 36 * s, 52 * s, s);
        copyFlipped(g, src, 48 * s, 20 * s, 4 * s, 12 * s, 32 * s, 52 * s, s);
        copyFlipped(g, src, 52 * s, 20 * s, 4 * s, 12 * s, 44 * s, 52 * s, s);

        g.dispose();
        return out;
    }

    private static void copyFlipped(Graphics2D g, BufferedImage src, int sx, int sy, int sw, int sh, int dx, int dy, int scaleIgnored) {
        g.drawImage(src, dx, dy, dx + sw, dy + sh, sx + sw, sy, sx, sy + sh, null);
    }

    private File getCacheDir() {
        Minecraft mc = Minecraft.getMinecraft();
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = new File(new File(base, "OneConfig"), "rtconfig/skins");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File getCachePngFile(String username) {
        return new File(getCacheDir(), username.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9._-]", "_") + ".png");
    }

    private File getCacheMetaFile(String username) {
        return new File(getCacheDir(), username.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9._-]", "_") + ".meta");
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
