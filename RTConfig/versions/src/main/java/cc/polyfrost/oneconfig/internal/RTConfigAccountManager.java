package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * InGameAccountSwitcher-inspired multi-account manager for RTConfig 1.8.9:
 * - Cracked/Offline accounts (strict IGN validation + deterministic OfflinePlayer UUID)
 * - Microsoft OAuth2 Device Code -> Xbox Live -> XSTS -> Minecraft Services token chain
 * - Encrypted local vault storage (AES-GCM + random IV + host-bound salt)
 * - Instant runtime Minecraft.session swap without client restart
 */
public final class RTConfigAccountManager {
    public static final RTConfigAccountManager INSTANCE = new RTConfigAccountManager();

    public static final String TYPE_OFFLINE = "OFFLINE";
    public static final String TYPE_MICROSOFT = "MICROSOFT";
    public static final String DEFAULT_PUBLIC_CLIENT_ID = "54fd49e4-2103-4044-9603-2b028c814ec3";

    private static final Pattern VALID_IGN = Pattern.compile("^[A-Za-z0-9_]{3,16}$");
    private static final Pattern VALID_CLIENT_ID = Pattern.compile("^[0-9a-fA-F-]{8,64}$");
    private static final Gson GSON = new GsonBuilder().create();
    private static final JsonParser PARSER = new JsonParser();

    private static final String MSA_DEVICE_CODE_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode";
    private static final String MSA_TOKEN_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token";
    private static final String XBL_AUTH_URL = "https://user.auth.xboxlive.com/user/authenticate";
    private static final String XSTS_AUTH_URL = "https://xsts.auth.xboxlive.com/xsts/authorize";
    private static final String MC_LOGIN_URL = "https://api.minecraftservices.com/authentication/login_with_xbox";
    private static final String MC_PROFILE_URL = "https://api.minecraftservices.com/minecraft/profile";

    private static final class StoredAccount {
        String id;
        String username;
        String uuid;
        String accountType;
        String accessToken;
        String refreshToken;
        long expiresAtMs;
        long lastUsedMs;
    }

    private static final class VaultPayload {
        String customClientId = DEFAULT_PUBLIC_CLIENT_ID;
        List<StoredAccount> accounts = new ArrayList<>();
    }

    /**
     * Public UI-safe projection (never contains OAuth/Minecraft tokens).
     */
    public static final class AccountView {
        public final String id;
        public final String username;
        public final String uuid;
        public final String accountType;
        public final boolean active;
        public final long lastUsedMs;

        public AccountView(String id, String username, String uuid, String accountType, boolean active, long lastUsedMs) {
            this.id = id;
            this.username = username;
            this.uuid = uuid;
            this.accountType = accountType;
            this.active = active;
            this.lastUsedMs = lastUsedMs;
        }
    }

    public static final class DeviceLoginStatus {
        public boolean running;
        public boolean completed;
        public boolean failed;
        public String userCode = "";
        public String verificationUri = "https://microsoft.com/link";
        public String message = "";
        public String error = "";
        public int generation = 0;

        public DeviceLoginStatus copy() {
            DeviceLoginStatus c = new DeviceLoginStatus();
            c.running = running;
            c.completed = completed;
            c.failed = failed;
            c.userCode = userCode;
            c.verificationUri = verificationUri;
            c.message = message;
            c.error = error;
            c.generation = generation;
            return c;
        }
    }

    private final Object vaultLock = new Object();
    private VaultPayload vault = new VaultPayload();
    private volatile boolean vaultLoaded = false;
    private volatile boolean vaultLoadRequested = false;
    private volatile List<AccountView> cachedViews = Collections.emptyList();
    private volatile String cachedViewsUser = "";
    private volatile String cachedActiveType = "Offline";
    private volatile String cachedClientId = DEFAULT_PUBLIC_CLIENT_ID;
    private volatile String statusBanner = "";
    private volatile boolean statusBannerError = false;
    private final DeviceLoginStatus loginStatus = new DeviceLoginStatus();
    private final AtomicInteger loginGeneration = new AtomicInteger(0);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final ExecutorService authExecutor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "RTConfig-IAS-Auth");
        t.setDaemon(true);
        return t;
    });
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RTConfig-IAS-IO");
        t.setDaemon(true);
        return t;
    });

    private RTConfigAccountManager() {
    }

    private File getOneConfigDir() {
        Minecraft mc = Minecraft.getMinecraft();
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = cc.polyfrost.oneconfig.internal.config.RTConfigDirs.getRootDir(base);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File getVaultFile() {
        return new File(getOneConfigDir(), "rtconfig_accounts.dat");
    }

    private File getSaltFile() {
        return new File(getOneConfigDir(), "rtconfig_vault.salt");
    }

    private byte[] loadOrCreateSalt() {
        File f = getSaltFile();
        if (f.isFile() && f.length() == 32) {
            try (FileInputStream in = new FileInputStream(f)) {
                byte[] buf = new byte[32];
                int n = in.read(buf);
                if (n == 32) return buf;
            } catch (Throwable ignored) {
            }
        }
        byte[] salt = new byte[32];
        SECURE_RANDOM.nextBytes(salt);
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(salt);
            restrictOwnerPermissions(f);
        } catch (Throwable ignored) {
        }
        return salt;
    }

    private SecretKeySpec deriveVaultKey() throws Exception {
        byte[] salt = loadOrCreateSalt();
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        sha.update("rtconfig-ias-vault-v1:".getBytes(StandardCharsets.UTF_8));
        String user = System.getProperty("user.name", "player");
        String home = System.getProperty("user.home", ".");
        sha.update(user.getBytes(StandardCharsets.UTF_8));
        sha.update((byte) '|');
        sha.update(home.getBytes(StandardCharsets.UTF_8));
        sha.update(salt);
        byte[] digest = sha.digest();
        byte[] aes128 = Arrays.copyOf(digest, 16);
        return new SecretKeySpec(aes128, "AES");
    }

    private static void restrictOwnerPermissions(File f) {
        try {
            f.setReadable(false, false);
            f.setReadable(true, true);
            f.setWritable(false, false);
            f.setWritable(true, true);
        } catch (Throwable ignored) {
        }
    }

    private void requestAsyncVaultLoad() {
        if (vaultLoaded || vaultLoadRequested) return;
        vaultLoadRequested = true;
        ioExecutor.submit(this::ensureLoaded);
    }

    private void ensureLoaded() {
        if (vaultLoaded) return;
        synchronized (vaultLock) {
            if (vaultLoaded) return;
            vaultLoaded = true;
            File f = getVaultFile();
            if (!f.isFile()) {
                seedCurrentSessionIfMissing();
                rebuildSnapshotLocked();
                return;
            }
            try {
                byte[] all = readAllBytes(f);
                if (all.length > 16) {
                    byte[] iv = Arrays.copyOfRange(all, 0, 12);
                    byte[] cipherText = Arrays.copyOfRange(all, 12, all.length);
                    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                    cipher.init(Cipher.DECRYPT_MODE, deriveVaultKey(), new GCMParameterSpec(128, iv));
                    byte[] plain = cipher.doFinal(cipherText);
                    VaultPayload loaded = GSON.fromJson(new String(plain, StandardCharsets.UTF_8), VaultPayload.class);
                    if (loaded != null) {
                        if (loaded.accounts == null) loaded.accounts = new ArrayList<>();
                        if (loaded.customClientId == null || !VALID_CLIENT_ID.matcher(loaded.customClientId.trim()).matches()) {
                            loaded.customClientId = DEFAULT_PUBLIC_CLIENT_ID;
                        }
                        vault = loaded;
                    }
                }
            } catch (Throwable ignored) {
                vault = new VaultPayload();
            }
            seedCurrentSessionIfMissing();
            rebuildSnapshotLocked();
        }
    }

    private void saveVaultAsync() {
        final String snapshotJson;
        synchronized (vaultLock) {
            rebuildSnapshotLocked();
            snapshotJson = GSON.toJson(vault);
        }
        ioExecutor.submit(() -> writeVaultJsonEncrypted(snapshotJson));
    }

    private void writeVaultJsonEncrypted(String json) {
        if (json == null) return;
        try {
            byte[] plain = json.getBytes(StandardCharsets.UTF_8);
            byte[] iv = new byte[12];
            SECURE_RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, deriveVaultKey(), new GCMParameterSpec(128, iv));
            byte[] encrypted = cipher.doFinal(plain);

            File f = getVaultFile();
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(iv);
                out.write(encrypted);
            }
            restrictOwnerPermissions(f);
        } catch (Throwable ignored) {
        }
    }

    private void rebuildSnapshotLocked() {
        String activeName = getActiveUsername();
        List<AccountView> views = new ArrayList<>(vault.accounts.size());
        String typeLbl = "Offline";
        for (StoredAccount acc : vault.accounts) {
            boolean active = activeName != null && activeName.equalsIgnoreCase(acc.username);
            if (active) {
                typeLbl = TYPE_MICROSOFT.equals(acc.accountType) ? "MSA" : "Offline";
            }
            views.add(new AccountView(acc.id, acc.username, acc.uuid, acc.accountType, active, acc.lastUsedMs));
        }
        cachedClientId = (vault.customClientId == null || vault.customClientId.trim().isEmpty())
                ? DEFAULT_PUBLIC_CLIENT_ID
                : vault.customClientId.trim();
        cachedActiveType = typeLbl;
        cachedViewsUser = activeName == null ? "" : activeName;
        cachedViews = Collections.unmodifiableList(views);
    }

    private void seedCurrentSessionIfMissing() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getSession() == null) return;
        Session s = mc.getSession();
        String name = s.getUsername();
        if (name == null || name.trim().isEmpty()) return;
        for (StoredAccount acc : vault.accounts) {
            if (acc.username != null && acc.username.equalsIgnoreCase(name)) {
                return;
            }
        }
        StoredAccount initial = new StoredAccount();
        initial.id = UUID.randomUUID().toString();
        initial.username = name;
        initial.uuid = normalizeUuid(s.getPlayerID(), name);
        String tok = s.getToken();
        boolean hasValidToken = tok != null && tok.length() > 12 && !"0".equals(tok) && !"FML".equals(tok);
        initial.accountType = hasValidToken ? TYPE_MICROSOFT : TYPE_OFFLINE;
        initial.accessToken = hasValidToken ? tok : "0";
        initial.refreshToken = "";
        initial.expiresAtMs = 0L;
        initial.lastUsedMs = System.currentTimeMillis();
        vault.accounts.add(initial);
        String json = GSON.toJson(vault);
        ioExecutor.submit(() -> writeVaultJsonEncrypted(json));
    }

    public List<AccountView> getAccounts() {
        if (!vaultLoaded) {
            requestAsyncVaultLoad();
            return cachedViews;
        }
        String activeName = getActiveUsername();
        String curUser = activeName == null ? "" : activeName;
        if (!curUser.equalsIgnoreCase(cachedViewsUser)) {
            synchronized (vaultLock) {
                rebuildSnapshotLocked();
            }
        }
        return cachedViews;
    }

    public String getActiveUsername() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getSession() == null || mc.getSession().getUsername() == null) {
            return "Player";
        }
        return mc.getSession().getUsername();
    }

    public String getActiveAccountTypeLabel() {
        if (!vaultLoaded) {
            requestAsyncVaultLoad();
        }
        return cachedActiveType;
    }

    public String getClientId() {
        if (!vaultLoaded) {
            requestAsyncVaultLoad();
        }
        return cachedClientId;
    }

    public void setClientId(String clientId) {
        synchronized (vaultLock) {
            ensureLoaded();
            if (clientId == null || clientId.trim().isEmpty()) {
                vault.customClientId = DEFAULT_PUBLIC_CLIENT_ID;
                saveVaultAsync();
                return;
            }
            String trimmed = clientId.trim();
            if (VALID_CLIENT_ID.matcher(trimmed).matches()) {
                vault.customClientId = trimmed;
                saveVaultAsync();
            }
        }
    }

    public String getBannerMessage() {
        return statusBanner;
    }

    public boolean isBannerError() {
        return statusBannerError;
    }

    public void clearBanner() {
        statusBanner = "";
        statusBannerError = false;
    }

    private void setBanner(String msg, boolean error) {
        statusBanner = msg == null ? "" : msg;
        statusBannerError = error;
    }

    public boolean addOfflineAccount(String username, boolean switchNow) {
        boolean ru = RTConfigI18n.isRussian();
        String trimmed = username == null ? "" : username.trim();
        if (!VALID_IGN.matcher(trimmed).matches()) {
            setBanner(ru
                    ? "Ник должен быть 3–16 символов (A-Z, 0-9, _)"
                    : "Username must be 3-16 chars (A-Z, 0-9, _)", true);
            return false;
        }

        final StoredAccount target;
        synchronized (vaultLock) {
            ensureLoaded();
            String offlineUuid = computeOfflineUuid(trimmed);
            StoredAccount existing = null;
            for (StoredAccount a : vault.accounts) {
                if (TYPE_OFFLINE.equals(a.accountType) && trimmed.equalsIgnoreCase(a.username)) {
                    existing = a;
                    break;
                }
            }
            if (existing == null) {
                existing = new StoredAccount();
                existing.id = UUID.randomUUID().toString();
                existing.accountType = TYPE_OFFLINE;
                vault.accounts.add(existing);
            }
            existing.username = trimmed;
            existing.uuid = offlineUuid;
            existing.accessToken = "0";
            existing.refreshToken = "";
            existing.expiresAtMs = 0L;
            existing.lastUsedMs = System.currentTimeMillis();
            target = existing;
            saveVaultAsync();
        }

        if (switchNow) {
            applySessionToMinecraft(target);
        } else {
            setBanner((ru ? "Добавлен Offline-аккаунт: " : "Added offline account: ") + trimmed, false);
        }
        return true;
    }

    public void removeAccount(String accountId) {
        if (accountId == null) return;
        synchronized (vaultLock) {
            ensureLoaded();
            for (int i = 0; i < vault.accounts.size(); i++) {
                if (accountId.equals(vault.accounts.get(i).id)) {
                    String removedName = vault.accounts.get(i).username;
                    vault.accounts.remove(i);
                    saveVaultAsync();
                    boolean ru = RTConfigI18n.isRussian();
                    setBanner((ru ? "Удалён аккаунт: " : "Removed account: ") + removedName, false);
                    return;
                }
            }
        }
    }

    public void switchAccountAsync(String accountId) {
        final StoredAccount target;
        synchronized (vaultLock) {
            ensureLoaded();
            StoredAccount found = null;
            for (StoredAccount a : vault.accounts) {
                if (accountId != null && accountId.equals(a.id)) {
                    found = a;
                    break;
                }
            }
            target = found;
        }
        if (target == null) return;

        if (!TYPE_MICROSOFT.equals(target.accountType)) {
            applySessionToMinecraft(target);
            return;
        }

        long now = System.currentTimeMillis();
        boolean tokenValid = target.accessToken != null && !target.accessToken.isEmpty()
                && !"0".equals(target.accessToken)
                && (target.expiresAtMs == 0L || now + 60000L < target.expiresAtMs);

        if (tokenValid || target.refreshToken == null || target.refreshToken.isEmpty()) {
            applySessionToMinecraft(target);
            return;
        }

        final boolean ru = RTConfigI18n.isRussian();
        setBanner(ru ? ("Обновление токена " + target.username + "...") : ("Refreshing token for " + target.username + "..."), false);
        authExecutor.submit(() -> {
            try {
                refreshMicrosoftAccount(target);
                Minecraft.getMinecraft().addScheduledTask(() -> applySessionToMinecraft(target));
            } catch (Exception ex) {
                setBanner(ru
                        ? "Не удалось обновить Microsoft-сессию. Войдите заново."
                        : "Could not refresh Microsoft session. Please sign in again.", true);
            }
        });
    }

    public DeviceLoginStatus getDeviceLoginStatus() {
        synchronized (loginStatus) {
            return loginStatus.copy();
        }
    }

    public void cancelMicrosoftLogin() {
        loginGeneration.incrementAndGet();
        synchronized (loginStatus) {
            loginStatus.running = false;
            loginStatus.completed = false;
            loginStatus.failed = false;
            loginStatus.message = "";
            loginStatus.error = "";
        }
    }

    public void startMicrosoftDeviceLogin() {
        requestAsyncVaultLoad();
        final int gen = loginGeneration.incrementAndGet();
        final String clientId = getClientId();
        final boolean ru = RTConfigI18n.isRussian();

        synchronized (loginStatus) {
            loginStatus.running = true;
            loginStatus.completed = false;
            loginStatus.failed = false;
            loginStatus.userCode = "";
            loginStatus.verificationUri = "https://microsoft.com/link";
            loginStatus.message = ru ? "Запрос кода Microsoft..." : "Requesting Microsoft device code...";
            loginStatus.error = "";
            loginStatus.generation = gen;
        }

        authExecutor.submit(() -> runDeviceCodeFlow(gen, clientId));
    }

    private void runDeviceCodeFlow(int gen, String clientId) {
        boolean ru = RTConfigI18n.isRussian();
        try {
            String dcBody = "client_id=" + urlEncode(clientId) + "&scope=" + urlEncode("XboxLive.signin offline_access");
            JsonObject dcRes = postFormJson(MSA_DEVICE_CODE_URL, dcBody);

            if (loginGeneration.get() != gen) return;
            if (dcRes == null || !dcRes.has("device_code") || !dcRes.has("user_code")) {
                failLogin(gen, ru ? "Microsoft не вернул код входа." : "Microsoft did not return a device code.");
                return;
            }

            String deviceCode = dcRes.get("device_code").getAsString();
            String userCode = dcRes.get("user_code").getAsString();
            String verifyUri = dcRes.has("verification_uri") ? dcRes.get("verification_uri").getAsString() : "https://microsoft.com/link";
            int intervalSec = dcRes.has("interval") ? Math.max(3, dcRes.get("interval").getAsInt()) : 5;
            int expiresInSec = dcRes.has("expires_in") ? Math.max(60, dcRes.get("expires_in").getAsInt()) : 900;
            long deadlineMs = System.currentTimeMillis() + expiresInSec * 1000L;

            synchronized (loginStatus) {
                if (loginGeneration.get() != gen) return;
                loginStatus.userCode = userCode;
                loginStatus.verificationUri = verifyUri;
                loginStatus.message = ru
                        ? "Введите код на microsoft.com/link и подтвердите вход"
                        : "Enter the code at microsoft.com/link to sign in";
            }

            String msaAccessToken = null;
            String msaRefreshToken = "";
            while (loginGeneration.get() == gen && System.currentTimeMillis() < deadlineMs) {
                Thread.sleep(intervalSec * 1000L);
                if (loginGeneration.get() != gen) return;

                String pollBody = "grant_type=" + urlEncode("urn:ietf:params:oauth:grant-type:device_code")
                        + "&client_id=" + urlEncode(clientId)
                        + "&device_code=" + urlEncode(deviceCode);
                JsonObject tokenRes = postFormJsonAllowError(MSA_TOKEN_URL, pollBody);
                if (tokenRes == null) continue;

                if (tokenRes.has("access_token")) {
                    msaAccessToken = tokenRes.get("access_token").getAsString();
                    if (tokenRes.has("refresh_token")) {
                        msaRefreshToken = tokenRes.get("refresh_token").getAsString();
                    }
                    break;
                }
                if (tokenRes.has("error")) {
                    String err = tokenRes.get("error").getAsString();
                    if ("authorization_pending".equals(err)) {
                        continue;
                    } else if ("slow_down".equals(err)) {
                        intervalSec += 2;
                        continue;
                    } else if ("expired_token".equals(err) || "authorization_declined".equals(err)) {
                        failLogin(gen, ru ? "Вход отменён или код истёк." : "Sign-in was cancelled or code expired.");
                        return;
                    } else {
                        failLogin(gen, ru ? ("Ошибка Microsoft: " + err) : ("Microsoft error: " + err));
                        return;
                    }
                }
            }

            if (loginGeneration.get() != gen) return;
            if (msaAccessToken == null) {
                failLogin(gen, ru ? "Время ожидания кода истекло." : "Device code sign-in timed out.");
                return;
            }

            synchronized (loginStatus) {
                loginStatus.message = ru ? "Авторизация Xbox Live & Minecraft..." : "Authenticating Xbox Live & Minecraft...";
            }

            StoredAccount account = completeMinecraftLoginChain(msaAccessToken, msaRefreshToken);
            if (loginGeneration.get() != gen) return;

            synchronized (vaultLock) {
                ensureLoaded();
                StoredAccount existing = null;
                for (StoredAccount a : vault.accounts) {
                    if (TYPE_MICROSOFT.equals(a.accountType) && a.uuid != null && a.uuid.equalsIgnoreCase(account.uuid)) {
                        existing = a;
                        break;
                    }
                }
                if (existing != null) {
                    existing.username = account.username;
                    existing.accessToken = account.accessToken;
                    existing.refreshToken = account.refreshToken;
                    existing.expiresAtMs = account.expiresAtMs;
                    existing.lastUsedMs = System.currentTimeMillis();
                    account = existing;
                } else {
                    vault.accounts.add(account);
                }
                saveVaultAsync();
            }

            final StoredAccount finalAcc = account;
            Minecraft.getMinecraft().addScheduledTask(() -> applySessionToMinecraft(finalAcc));

            synchronized (loginStatus) {
                if (loginGeneration.get() == gen) {
                    loginStatus.running = false;
                    loginStatus.completed = true;
                    loginStatus.failed = false;
                    loginStatus.message = (ru ? "Выполнен вход: " : "Signed in as ") + account.username;
                }
            }
        } catch (Exception ex) {
            failLogin(gen, (ru ? "Ошибка входа: " : "Sign-in error: ") + safeErrorMessage(ex));
        }
    }

    private void failLogin(int gen, String msg) {
        synchronized (loginStatus) {
            if (loginGeneration.get() != gen) return;
            loginStatus.running = false;
            loginStatus.completed = false;
            loginStatus.failed = true;
            loginStatus.error = msg;
            loginStatus.message = msg;
        }
    }

    private void refreshMicrosoftAccount(StoredAccount target) throws Exception {
        String clientId = getClientId();
        String body = "client_id=" + urlEncode(clientId)
                + "&grant_type=refresh_token"
                + "&refresh_token=" + urlEncode(target.refreshToken)
                + "&scope=" + urlEncode("XboxLive.signin offline_access");
        JsonObject tokenRes = postFormJsonAllowError(MSA_TOKEN_URL, body);
        if (tokenRes == null || !tokenRes.has("access_token")) {
            throw new IllegalStateException("MSA refresh failed");
        }
        String newAccess = tokenRes.get("access_token").getAsString();
        String newRefresh = tokenRes.has("refresh_token") ? tokenRes.get("refresh_token").getAsString() : target.refreshToken;
        StoredAccount refreshed = completeMinecraftLoginChain(newAccess, newRefresh);
        synchronized (vaultLock) {
            target.username = refreshed.username;
            target.uuid = refreshed.uuid;
            target.accessToken = refreshed.accessToken;
            target.refreshToken = refreshed.refreshToken;
            target.expiresAtMs = refreshed.expiresAtMs;
            target.lastUsedMs = System.currentTimeMillis();
            saveVaultAsync();
        }
    }

    private StoredAccount completeMinecraftLoginChain(String msaAccessToken, String msaRefreshToken) throws Exception {
        // 1. Xbox Live authenticate
        JsonObject xblProps = new JsonObject();
        xblProps.addProperty("AuthMethod", "RPS");
        xblProps.addProperty("SiteName", "user.auth.xboxlive.com");
        xblProps.addProperty("RpsTicket", "d=" + msaAccessToken);

        JsonObject xblReq = new JsonObject();
        xblReq.add("Properties", xblProps);
        xblReq.addProperty("RelyingParty", "http://auth.xboxlive.com");
        xblReq.addProperty("TokenType", "JWT");

        JsonObject xblRes = postJson(XBL_AUTH_URL, xblReq, null);
        if (xblRes == null || !xblRes.has("Token") || !xblRes.has("DisplayClaims")) {
            throw new IllegalStateException("Xbox Live auth failed");
        }
        String xblToken = xblRes.get("Token").getAsString();
        String uhs = xblRes.getAsJsonObject("DisplayClaims")
                .getAsJsonArray("xui").get(0).getAsJsonObject()
                .get("uhs").getAsString();

        // 2. XSTS authorize
        JsonArray userTokens = new JsonArray();
        userTokens.add(new com.google.gson.JsonPrimitive(xblToken));
        JsonObject xstsProps = new JsonObject();
        xstsProps.addProperty("SandboxId", "RETAIL");
        xstsProps.add("UserTokens", userTokens);

        JsonObject xstsReq = new JsonObject();
        xstsReq.add("Properties", xstsProps);
        xstsReq.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        xstsReq.addProperty("TokenType", "JWT");

        JsonObject xstsRes = postJson(XSTS_AUTH_URL, xstsReq, null);
        if (xstsRes == null || !xstsRes.has("Token")) {
            throw new IllegalStateException("XSTS authorization failed (no Xbox profile or child lock)");
        }
        String xstsToken = xstsRes.get("Token").getAsString();

        // 3. Minecraft login_with_xbox
        JsonObject mcReq = new JsonObject();
        mcReq.addProperty("identityToken", "XBL3.0 x=" + uhs + ";" + xstsToken);
        JsonObject mcRes = postJson(MC_LOGIN_URL, mcReq, null);
        if (mcRes == null || !mcRes.has("access_token")) {
            throw new IllegalStateException("Minecraft token exchange failed");
        }
        String mcToken = mcRes.get("access_token").getAsString();
        long expiresSec = mcRes.has("expires_in") ? mcRes.get("expires_in").getAsLong() : 86400L;

        // 4. Fetch Minecraft Profile
        JsonObject profile = getJson(MC_PROFILE_URL, mcToken);
        if (profile == null || !profile.has("id") || !profile.has("name")) {
            throw new IllegalStateException("Account does not own Minecraft Java Edition");
        }

        StoredAccount acc = new StoredAccount();
        acc.id = UUID.randomUUID().toString();
        acc.username = profile.get("name").getAsString();
        acc.uuid = profile.get("id").getAsString().replace("-", "");
        acc.accountType = TYPE_MICROSOFT;
        acc.accessToken = mcToken;
        acc.refreshToken = msaRefreshToken == null ? "" : msaRefreshToken;
        acc.expiresAtMs = System.currentTimeMillis() + expiresSec * 1000L;
        acc.lastUsedMs = System.currentTimeMillis();
        return acc;
    }

    private void applySessionToMinecraft(StoredAccount acc) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || acc == null) return;
        boolean isMsa = TYPE_MICROSOFT.equals(acc.accountType);
        String token = (isMsa && acc.accessToken != null && !acc.accessToken.isEmpty()) ? acc.accessToken : "0";
        String userType = isMsa ? "mojang" : "legacy";
        Session nextSession = new Session(acc.username, acc.uuid, token, userType);
        boolean ok = setMinecraftSession(mc, nextSession);
        boolean ru = RTConfigI18n.isRussian();
        if (ok) {
            synchronized (vaultLock) {
                acc.lastUsedMs = System.currentTimeMillis();
                saveVaultAsync();
            }
            setBanner((ru ? "Активный аккаунт: " : "Switched account to ") + acc.username, false);
        } else {
            setBanner(ru ? "Не удалось переключить сессию клиента" : "Failed to update Minecraft session", true);
        }
    }

    private static boolean setMinecraftSession(Minecraft mc, Session nextSession) {
        String[] names = new String[]{"session", "field_71449_j"};
        for (String name : names) {
            try {
                Field f = Minecraft.class.getDeclaredField(name);
                f.setAccessible(true);
                Field modifiers = Field.class.getDeclaredField("modifiers");
                modifiers.setAccessible(true);
                modifiers.setInt(f, f.getModifiers() & ~Modifier.FINAL);
                f.set(mc, nextSession);
                return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    public String getCachedHeadPath(String username) {
        if (username == null || !VALID_IGN.matcher(username.trim()).matches()) return null;
        return RTConfigAssetBridgeImpl.INSTANCE.getCachedRemoteImagePath("https://mc-heads.net/avatar/" + username.trim() + "/32");
    }

    private static String computeOfflineUuid(String username) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8))
                .toString().replace("-", "");
    }

    private static String normalizeUuid(String raw, String fallbackName) {
        if (raw == null || raw.trim().isEmpty()) return computeOfflineUuid(fallbackName);
        return raw.replace("-", "").trim();
    }

    private static String urlEncode(String s) throws Exception {
        return URLEncoder.encode(s == null ? "" : s, "UTF-8");
    }

    private static String safeErrorMessage(Exception ex) {
        if (ex == null || ex.getMessage() == null) return "Unknown error";
        String m = ex.getMessage();
        return m.length() > 96 ? m.substring(0, 93) + "..." : m;
    }

    private static JsonObject postFormJson(String urlStr, String formBody) throws Exception {
        HttpURLConnection conn = openConn(urlStr, "POST", "application/x-www-form-urlencoded", null);
        writeBody(conn, formBody);
        return readJsonResponse(conn, false);
    }

    private static JsonObject postFormJsonAllowError(String urlStr, String formBody) throws Exception {
        HttpURLConnection conn = openConn(urlStr, "POST", "application/x-www-form-urlencoded", null);
        writeBody(conn, formBody);
        return readJsonResponse(conn, true);
    }

    private static JsonObject postJson(String urlStr, JsonObject payload, String bearer) throws Exception {
        HttpURLConnection conn = openConn(urlStr, "POST", "application/json", bearer);
        writeBody(conn, GSON.toJson(payload));
        return readJsonResponse(conn, false);
    }

    private static JsonObject getJson(String urlStr, String bearer) throws Exception {
        HttpURLConnection conn = openConn(urlStr, "GET", "application/json", bearer);
        return readJsonResponse(conn, false);
    }

    private static HttpURLConnection openConn(String urlStr, String method, String contentType, String bearer) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(12000);
        conn.setRequestProperty("Accept", "application/json");
        if (contentType != null) {
            conn.setRequestProperty("Content-Type", contentType);
        }
        if (bearer != null && !bearer.isEmpty()) {
            conn.setRequestProperty("Authorization", "Bearer " + bearer);
        }
        if ("POST".equals(method)) {
            conn.setDoOutput(true);
        }
        return conn;
    }

    private static void writeBody(HttpURLConnection conn, String body) throws Exception {
        try (OutputStream out = conn.getOutputStream()) {
            out.write(body.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static JsonObject readJsonResponse(HttpURLConnection conn, boolean allowHttpErrorJson) throws Exception {
        int code = conn.getResponseCode();
        InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        if (stream == null) {
            if (!allowHttpErrorJson && code >= 400) {
                throw new IllegalStateException("HTTP " + code);
            }
            return null;
        }
        String raw;
        try (InputStream in = stream) {
            raw = new String(readAllBytes(in), StandardCharsets.UTF_8);
        }
        if (code >= 400 && !allowHttpErrorJson) {
            throw new IllegalStateException("HTTP " + code);
        }
        if (raw.trim().isEmpty()) return null;
        return PARSER.parse(raw).getAsJsonObject();
    }

    private static byte[] readAllBytes(File file) throws Exception {
        try (FileInputStream in = new FileInputStream(file)) {
            return readAllBytes(in);
        }
    }

    private static byte[] readAllBytes(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int read;
        while ((read = in.read(buf)) != -1) {
            out.write(buf, 0, read);
        }
        return out.toByteArray();
    }
}
