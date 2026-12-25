package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigBuiltinHudsConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigScreenshotGui;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.renderer.asset.Icon;
import cc.polyfrost.oneconfig.utils.Notifications;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Runtime handler for RTConfig 1.8.9 Forge gameplay tweaks & HUD metrics:
 * - Direct Forge-bus Keybind Auto-GG & ChatMacros (zero missed inputs)
 * - CPS tracking, movement speed calculation, session timer, chat mention toast alerts
 */
public class RTConfigTweaks {
    public static final RTConfigTweaks INSTANCE = new RTConfigTweaks();

    private static final Icon TOAST_ICON = new Icon(SVGs.ONECONFIG_HEAD_DARK);

    private final ArrayDeque<Long> leftClicks = new ArrayDeque<>();
    private final ArrayDeque<Long> rightClicks = new ArrayDeque<>();

    private static final class SentMsg {
        final String textLower;
        final long timeMs;

        SentMsg(String textLower, long timeMs) {
            this.textLower = textLower;
            this.timeMs = timeMs;
        }
    }

    private static final ArrayDeque<SentMsg> recentSentMessages = new ArrayDeque<>();

    private long sessionStartMs = System.currentTimeMillis();
    private long lastAutoGgMs = 0L;
    private long lastCpsToastMs = 0L;
    private long lastMentionToastMs = 0L;

    private boolean autoGgWasDown = false;
    private boolean screenshotViewerWasDown = false;
    private boolean sprintKeyWasDown = false;
    private boolean sneakKeyWasDown = false;
    private boolean sneakToggledActive = false;
    private boolean forcedSprintKeyDown = false;
    private boolean forcedSneakKeyDown = false;

    private boolean hasLastPos = false;
    private double lastPosX = 0.0;
    private double lastPosY = 0.0;
    private double lastPosZ = 0.0;
    private double horizontalSpeedBps = 0.0;
    private double fullSpeedBps = 0.0;

    private boolean initialized = false;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final List<MacroEntry> macros = new ArrayList<>();
    private boolean macrosLoaded = false;

    // Persistent total & per-server playtime (OneConfig/rtconfig_playtime.json)
    public static final class PlaytimeData {
        public long totalPlaytimeMs = 0L;
        public java.util.Map<String, Long> serverPlaytimeMs = new java.util.HashMap<>();
    }

    private PlaytimeData playtimeData = new PlaytimeData();
    private boolean playtimeLoaded = false;
    private long lastPlaytimeTickMs = 0L;
    private long lastPlaytimeSaveMs = 0L;

    // Per-module toggle keybinds (OneConfig/rtconfig_module_binds.json)
    private final java.util.Map<String, Integer> moduleToggleBinds = new java.util.HashMap<>();
    private final java.util.Map<String, Boolean> moduleBindWasDown = new java.util.HashMap<>();
    private boolean moduleBindsLoaded = false;

    public static final class MacroEntry {
        public String name = "Macro";
        public String message = "/hub";
        public int keyCode = 0;
        public int cooldownMs = 1000;
        public boolean enabled = true;
        public boolean showToast = true;

        public transient boolean wasDown = false;
        public transient long lastSentMs = 0L;

        public MacroEntry() {
        }

        public MacroEntry(String name, String message, int keyCode) {
            this.name = name;
            this.message = message;
            this.keyCode = keyCode;
        }
    }

    private RTConfigTweaks() {
    }

    public void init() {
        if (initialized) return;
        initialized = true;
        sessionStartMs = System.currentTimeMillis();
        lastPlaytimeTickMs = sessionStartMs;
        lastPlaytimeSaveMs = sessionStartMs;
        loadMacros();
        loadPlaytime();
        loadModuleBinds();
        Runtime.getRuntime().addShutdownHook(new Thread(this::savePlaytime, "RTConfig-Playtime-Save"));
        MinecraftForge.EVENT_BUS.register(this);
    }

    private File getOneConfigDir() {
        Minecraft mc = Minecraft.getMinecraft();
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = cc.polyfrost.oneconfig.internal.config.RTConfigDirs.getRootDir(base);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File getMacrosFile() {
        return new File(getOneConfigDir(), "rtconfig_macros.json");
    }

    private File getPlaytimeFile() {
        return new File(getOneConfigDir(), "rtconfig_playtime.json");
    }

    private File getModuleBindsFile() {
        return new File(getOneConfigDir(), "rtconfig_module_binds.json");
    }

    public synchronized void loadPlaytime() {
        playtimeLoaded = true;
        File f = getPlaytimeFile();
        if (f.isFile()) {
            try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                PlaytimeData loaded = GSON.fromJson(r, PlaytimeData.class);
                if (loaded != null) {
                    if (loaded.serverPlaytimeMs == null) {
                        loaded.serverPlaytimeMs = new java.util.HashMap<>();
                    }
                    playtimeData = loaded;
                }
            } catch (Throwable ignored) {
            }
        }
    }

    public synchronized void savePlaytime() {
        if (!playtimeLoaded) return;
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(getPlaytimeFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(playtimeData, w);
        } catch (Throwable ignored) {
        }
    }

    public synchronized void loadModuleBinds() {
        moduleBindsLoaded = true;
        moduleToggleBinds.clear();
        File f = getModuleBindsFile();
        if (f.isFile()) {
            try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                java.util.Map<String, Integer> loaded = GSON.fromJson(r, new TypeToken<java.util.Map<String, Integer>>() {}.getType());
                if (loaded != null) {
                    moduleToggleBinds.putAll(loaded);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    public synchronized void saveModuleBinds() {
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(getModuleBindsFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(moduleToggleBinds, w);
        } catch (Throwable ignored) {
        }
    }

    public synchronized int getModuleToggleBind(String moduleId) {
        if (!moduleBindsLoaded) loadModuleBinds();
        Integer code = moduleToggleBinds.get(moduleId);
        return code != null ? code : 0;
    }

    public synchronized void setModuleToggleBind(String moduleId, int keyCode) {
        if (!moduleBindsLoaded) loadModuleBinds();
        if (moduleId == null || moduleId.isEmpty()) return;
        if (keyCode == 0) {
            moduleToggleBinds.remove(moduleId);
        } else {
            moduleToggleBinds.put(moduleId, keyCode);
        }
        moduleBindWasDown.put(moduleId, false);
        saveModuleBinds();
    }

    public synchronized void loadMacros() {
        macrosLoaded = true;
        macros.clear();
        File f = getMacrosFile();
        if (f.isFile()) {
            try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                List<MacroEntry> loaded = GSON.fromJson(r, new TypeToken<List<MacroEntry>>() {}.getType());
                if (loaded != null && !loaded.isEmpty()) {
                    macros.addAll(loaded);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        macros.add(new MacroEntry("GL", "gl", 0));
        macros.add(new MacroEntry("GG", "gg", 0));
        saveMacros();
    }

    public synchronized void saveMacros() {
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(getMacrosFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(macros, w);
        } catch (Throwable ignored) {
        }
    }

    public synchronized List<MacroEntry> getMacros() {
        if (!macrosLoaded) loadMacros();
        return macros;
    }

    public synchronized MacroEntry addMacro(String name, String message, int keyCode) {
        if (!macrosLoaded) loadMacros();
        MacroEntry entry = new MacroEntry(name, message, keyCode);
        macros.add(entry);
        saveMacros();
        return entry;
    }

    public synchronized void removeMacro(int index) {
        if (!macrosLoaded) loadMacros();
        if (index >= 0 && index < macros.size()) {
            macros.remove(index);
            saveMacros();
        }
    }

    public long getSessionStartMs() {
        return sessionStartMs;
    }

    public synchronized long getTotalPlaytimeMs() {
        if (!playtimeLoaded) loadPlaytime();
        return Math.max(0L, playtimeData.totalPlaytimeMs);
    }

    public synchronized long getCurrentServerPlaytimeMs(Minecraft mc) {
        if (!playtimeLoaded) loadPlaytime();
        String key = resolveServerKey(mc);
        Long val = playtimeData.serverPlaytimeMs.get(key);
        return val != null ? Math.max(0L, val) : 0L;
    }

    private static String resolveServerKey(Minecraft mc) {
        if (mc == null) return "__singleplayer__";
        if (mc.isSingleplayer()) return "__singleplayer__";
        net.minecraft.client.multiplayer.ServerData data = mc.getCurrentServerData();
        if (data == null || data.serverIP == null || data.serverIP.trim().isEmpty()) {
            return "__singleplayer__";
        }
        String ip = data.serverIP.trim().toLowerCase(Locale.ENGLISH);
        if (ip.endsWith(":25565")) {
            ip = ip.substring(0, ip.length() - 6);
        }
        return ip;
    }

    public static String formatHoursCompact(long elapsedMs) {
        long ms = Math.max(0L, elapsedMs);
        double hours = ms / 3600000.0;
        if (hours >= 100.0) {
            return Math.round(hours) + "h";
        }
        if (hours >= 1.0) {
            return String.format(Locale.US, "%.1fh", hours);
        }
        long mins = ms / 60000L;
        return mins + "m";
    }

    public int getLeftCps() {
        pruneClicks(leftClicks, System.currentTimeMillis());
        return leftClicks.size();
    }

    public int getRightCps() {
        pruneClicks(rightClicks, System.currentTimeMillis());
        return rightClicks.size();
    }

    public double getSpeedBps(boolean includeVertical) {
        return includeVertical ? fullSpeedBps : horizontalSpeedBps;
    }

    public static String formatDuration(long elapsedMs) {
        long totalSeconds = Math.max(0L, elapsedMs / 1000L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0L) {
            return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    public static boolean isBindPressed(OneKeyBind bind) {
        if (bind == null) return false;
        List<Integer> keys = bind.getKeyBinds();
        if (keys == null || keys.isEmpty()) return false;
        for (Integer codeObj : keys) {
            if (codeObj == null || codeObj == 0) return false;
            int code = codeObj;
            if (code < 0) {
                int mouseBtn = code + 100;
                if (!Mouse.isCreated() || mouseBtn < 0 || mouseBtn >= Mouse.getButtonCount() || !Mouse.isButtonDown(mouseBtn)) {
                    return false;
                }
            } else {
                if (!Keyboard.isCreated() || code >= Keyboard.KEYBOARD_SIZE || !Keyboard.isKeyDown(code)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void pruneClicks(ArrayDeque<Long> queue, long now) {
        synchronized (queue) {
            while (!queue.isEmpty() && now - queue.peekFirst() > 1000L) {
                queue.pollFirst();
            }
        }
    }

    private void pollActionBinds(Minecraft mc) {
        if (mc == null || mc.thePlayer == null || mc.currentScreen != null) {
            autoGgWasDown = false;
            screenshotViewerWasDown = false;
            for (MacroEntry m : getMacros()) {
                m.wasDown = false;
            }
            for (String id : moduleToggleBinds.keySet()) {
                moduleBindWasDown.put(id, false);
            }
            return;
        }

        if (!moduleBindsLoaded) loadModuleBinds();
        for (java.util.Map.Entry<String, Integer> entry : moduleToggleBinds.entrySet()) {
            int code = entry.getValue() != null ? entry.getValue() : 0;
            if (code == 0) continue;
            String modId = entry.getKey();
            boolean down = isSingleCodePressed(code);
            boolean was = Boolean.TRUE.equals(moduleBindWasDown.get(modId));
            if (down && !was) {
                boolean next = RTConfigAssetBridgeImpl.INSTANCE.toggleClientModule(modId);
                String label = RTConfigAssetBridgeImpl.INSTANCE.getClientModuleDisplayName(modId);
                Notifications.INSTANCE.send(
                        label,
                        RTConfigI18n.isRussian()
                                ? (next ? "Включено" : "Выключено")
                                : (next ? "Enabled" : "Disabled"),
                        TOAST_ICON
                );
            }
            moduleBindWasDown.put(modId, down);
        }

        boolean ggDown = isBindPressed(RTConfigTweaksConfig.autoGgKeyBind);
        if (ggDown && !autoGgWasDown) {
            triggerKeybindAutoGg();
        }
        autoGgWasDown = ggDown;

        boolean ssDown = isBindPressed(RTConfigTweaksConfig.screenshotViewerKeyBind);
        if (ssDown && !screenshotViewerWasDown) {
            mc.displayGuiScreen(new RTConfigScreenshotGui(null));
        }
        screenshotViewerWasDown = ssDown;

        RTConfigTweaksConfig tCfg = RTConfigTweaksConfig.getInstance();
        if (tCfg.enabled) {
            long now = System.currentTimeMillis();
            List<MacroEntry> list = getMacros();
            for (int i = 0; i < list.size(); i++) {
                MacroEntry m = list.get(i);
                if (m == null || !m.enabled || m.keyCode == 0) continue;
                boolean down = isSingleCodePressed(m.keyCode);
                if (down && !m.wasDown && now - m.lastSentMs >= Math.max(0L, m.cooldownMs)) {
                    m.lastSentMs = now;
                    String cmd = m.message == null ? "" : m.message.trim();
                    if (!cmd.isEmpty()) {
                        mc.thePlayer.sendChatMessage(cmd);
                        if (m.showToast) {
                            Notifications.INSTANCE.send(
                                    m.name == null || m.name.isEmpty() ? "Macro" : m.name,
                                    cmd,
                                    TOAST_ICON
                            );
                        }
                    }
                }
                m.wasDown = down;
            }
        }
    }

    public static boolean isSingleCodePressed(int code) {
        if (code == 0) return false;
        if (code < 0) {
            int mouseBtn = code + 100;
            return Mouse.isCreated() && mouseBtn >= 0 && mouseBtn < Mouse.getButtonCount() && Mouse.isButtonDown(mouseBtn);
        }
        return Keyboard.isCreated() && code < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(code);
    }

    public static String formatKeyCode(int code) {
        if (code == 0) return "NONE";
        if (code < 0) return "MOUSE " + (code + 100);
        String name = Keyboard.getKeyName(code);
        return name != null ? name : ("KEY " + code);
    }

    /**
     * Triggered directly by the configured Auto-GG keybind.
     */
    public void triggerKeybindAutoGg() {
        RTConfigTweaksConfig cfg = RTConfigTweaksConfig.getInstance();
        if (!cfg.enabled || !RTConfigTweaksConfig.autoGgEnabled) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.currentScreen != null) return;

        long now = System.currentTimeMillis();
        if (now - lastAutoGgMs < Math.max(0L, RTConfigTweaksConfig.autoGgCooldownMs)) return;
        lastAutoGgMs = now;

        String msg = (RTConfigTweaksConfig.autoGgMessage == null || RTConfigTweaksConfig.autoGgMessage.trim().isEmpty())
                ? "gg"
                : RTConfigTweaksConfig.autoGgMessage.trim();
        mc.thePlayer.sendChatMessage(msg);

        if (RTConfigTweaksConfig.autoGgShowToast) {
            Notifications.INSTANCE.send(
                    "Auto-GG",
                    (RTConfigI18n.isRussian() ? "Отправлено: " : "Sent: ") + msg,
                    TOAST_ICON
            );
        }
    }

    public void onScreenshotSaved(File gameDirectory) {
        RTConfigTweaksConfig cfg = RTConfigTweaksConfig.getInstance();
        if (!cfg.enabled || !RTConfigTweaksConfig.screenshotHelperEnabled) return;
        File baseDir = gameDirectory;
        if (baseDir == null) {
            Minecraft mc = Minecraft.getMinecraft();
            baseDir = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        }
        final File ssDir = new File(baseDir, "screenshots");
        final boolean autoCopy = RTConfigTweaksConfig.screenshotCopyOnCapture;
        Thread t = new Thread(() -> {
            try {
                File[] files = ssDir.listFiles();
                if (files == null || files.length == 0) return;
                File newest = null;
                long now = System.currentTimeMillis();
                for (File f : files) {
                    if (f == null || !f.isFile()) continue;
                    String low = f.getName().toLowerCase(Locale.ENGLISH);
                    if (!low.endsWith(".png") && !low.endsWith(".jpg")) continue;
                    if (now - f.lastModified() > 5000L) continue;
                    if (newest == null || f.lastModified() > newest.lastModified()) {
                        newest = f;
                    }
                }
                if (newest == null) return;
                final File finalNewest = newest;
                Minecraft mc = Minecraft.getMinecraft();
                Runnable notify = () -> Notifications.INSTANCE.send(
                        RTConfigI18n.isRussian() ? "Скриншот сохранён" : "Screenshot Saved",
                        finalNewest.getName(),
                        TOAST_ICON
                );
                if (mc != null) mc.addScheduledTask(notify);
                else notify.run();
                if (autoCopy) {
                    RTConfigScreenshotGui.copyScreenshotAsync(finalNewest);
                }
            } catch (Throwable ignored) {
            }
        }, "RTConfig-ScreenshotHook");
        t.setDaemon(true);
        t.start();
    }

    @SubscribeEvent
    public void onForgeKeyInput(InputEvent.KeyInputEvent event) {
        pollActionBinds(Minecraft.getMinecraft());
    }

    @SubscribeEvent
    public void onForgeMouseInput(InputEvent.MouseInputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        pollActionBinds(mc);

        if (!Mouse.getEventButtonState()) return;
        if (mc == null || mc.currentScreen != null || mc.thePlayer == null) return;

        int button = Mouse.getEventButton();
        long now = System.currentTimeMillis();
        if (button == 0) {
            int cps;
            synchronized (leftClicks) {
                leftClicks.addLast(now);
                pruneClicks(leftClicks, now);
                cps = leftClicks.size();
            }
            RTConfigBuiltinHudsConfig huds = RTConfigBuiltinHudsConfig.getInstance();
            if (huds.cpsHud.isEnabled() && huds.cpsHud.cpsPeakToastEnabled
                    && cps >= huds.cpsHud.cpsPeakThreshold
                    && now - lastCpsToastMs > 4000L) {
                lastCpsToastMs = now;
                Notifications.INSTANCE.send(
                        RTConfigI18n.isRussian() ? "Рекорд CPS" : "CPS Peak Reached",
                        (RTConfigI18n.isRussian() ? "Текущий ЛКМ: " : "Current LMB speed: ") + cps + " CPS",
                        TOAST_ICON
                );
            }
        } else if (button == 1) {
            synchronized (rightClicks) {
                rightClicks.addLast(now);
                pruneClicks(rightClicks, now);
            }
        }
    }

    @SubscribeEvent
    public void onForgeClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        pollActionBinds(mc);

        long now = System.currentTimeMillis();
        long dt = lastPlaytimeTickMs == 0L ? 0L : Math.max(0L, Math.min(2500L, now - lastPlaytimeTickMs));
        lastPlaytimeTickMs = now;

        if (mc == null || mc.thePlayer == null || mc.theWorld == null) {
            releaseForcedMovementKeys(mc);
            hasLastPos = false;
            horizontalSpeedBps = 0.0;
            fullSpeedBps = 0.0;
            return;
        }

        updateToggleMovement(mc);

        if (dt > 0L) {
            synchronized (this) {
                if (!playtimeLoaded) loadPlaytime();
                playtimeData.totalPlaytimeMs += dt;
                String srv = resolveServerKey(mc);
                Long prev = playtimeData.serverPlaytimeMs.get(srv);
                playtimeData.serverPlaytimeMs.put(srv, (prev != null ? prev : 0L) + dt);
                if (now - lastPlaytimeSaveMs >= 30000L) {
                    lastPlaytimeSaveMs = now;
                    savePlaytime();
                }
            }
        }

        double x = mc.thePlayer.posX;
        double y = mc.thePlayer.posY;
        double z = mc.thePlayer.posZ;
        if (!hasLastPos) {
            lastPosX = x;
            lastPosY = y;
            lastPosZ = z;
            hasLastPos = true;
            horizontalSpeedBps = 0.0;
            fullSpeedBps = 0.0;
            return;
        }

        double dx = x - lastPosX;
        double dy = y - lastPosY;
        double dz = z - lastPosZ;
        lastPosX = x;
        lastPosY = y;
        lastPosZ = z;

        horizontalSpeedBps = Math.sqrt(dx * dx + dz * dz) * 20.0;
        fullSpeedBps = Math.sqrt(dx * dx + dy * dy + dz * dz) * 20.0;
    }

    @SubscribeEvent
    public void onClientChatReceived(ClientChatReceivedEvent event) {
        if (event == null || event.type == 2 || event.message == null) return;
        RTConfigTweaksConfig cfg = RTConfigTweaksConfig.getInstance();
        if (!cfg.enabled || !RTConfigTweaksConfig.mentionAlertEnabled) return;

        String raw = EnumChatFormatting.getTextWithoutFormattingCodes(event.message.getUnformattedText());
        if (raw == null || raw.trim().isEmpty()) return;

        long now = System.currentTimeMillis();
        if (now - lastMentionToastMs <= 1800L) return;

        String matched = findMentionTerm(raw);
        if (matched != null) {
            lastMentionToastMs = now;
            String preview = raw.trim();
            if (preview.length() > 64) {
                preview = preview.substring(0, 61) + "...";
            }
            Notifications.INSTANCE.send(
                    RTConfigI18n.isRussian() ? "Упоминание в чате" : "Chat Mention",
                    preview,
                    TOAST_ICON
            );
        }
    }

    public static void recordSentChatMessage(String message) {
        if (message == null) return;
        String stripped = EnumChatFormatting.getTextWithoutFormattingCodes(message);
        if (stripped == null) return;
        String trimmed = stripped.trim();
        if (trimmed.isEmpty()) return;
        // Strip leading slash command prefix if messaging in party/guild/msg (keep payload text)
        if (trimmed.startsWith("/")) {
            int sp = trimmed.indexOf(' ');
            if (sp > 0 && sp + 1 < trimmed.length()) {
                trimmed = trimmed.substring(sp + 1).trim();
            } else {
                return;
            }
        }
        String norm = normalizeForSelfMatch(trimmed);
        if (norm.isEmpty()) return;
        long now = System.currentTimeMillis();
        synchronized (recentSentMessages) {
            while (!recentSentMessages.isEmpty() && now - recentSentMessages.peekFirst().timeMs > 10000L) {
                recentSentMessages.removeFirst();
            }
            while (recentSentMessages.size() >= 16) {
                recentSentMessages.removeFirst();
            }
            recentSentMessages.addLast(new SentMsg(norm, now));
        }
    }

    private static String normalizeForSelfMatch(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ENGLISH).replaceAll("\\s+", " ").trim();
    }

    private static boolean isRecentlySentBySelf(String cleanLower) {
        if (cleanLower == null || cleanLower.isEmpty()) return false;
        long now = System.currentTimeMillis();
        String normFull = normalizeForSelfMatch(cleanLower);
        String afterColon = normFull;
        int colonIdx = normFull.indexOf(':');
        if (colonIdx >= 0 && colonIdx + 1 < normFull.length()) {
            afterColon = normFull.substring(colonIdx + 1).trim();
        }
        int angleIdx = normFull.indexOf('>');
        String afterAngle = (angleIdx >= 0 && angleIdx + 1 < normFull.length())
                ? normFull.substring(angleIdx + 1).trim()
                : "";
        int guillemetIdx = normFull.indexOf('\u00BB');
        String afterGuillemet = (guillemetIdx >= 0 && guillemetIdx + 1 < normFull.length())
                ? normFull.substring(guillemetIdx + 1).trim()
                : "";

        synchronized (recentSentMessages) {
            while (!recentSentMessages.isEmpty() && now - recentSentMessages.peekFirst().timeMs > 10000L) {
                recentSentMessages.removeFirst();
            }
            for (SentMsg sm : recentSentMessages) {
                if (now - sm.timeMs > 10000L) continue;
                String target = sm.textLower;
                if (target.isEmpty()) continue;
                if (normFull.equals(target)
                        || afterColon.equals(target)
                        || afterAngle.equals(target)
                        || afterGuillemet.equals(target)
                        || (normFull.endsWith(": " + target))
                        || (normFull.endsWith("> " + target))
                        || (normFull.endsWith("\u00BB " + target))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isSelfSender(String unformattedLower, String playerName) {
        String s = unformattedLower.trim();
        // Strip optional leading timestamp "[HH:mm]" or "[HH:mm:ss]"
        if (s.startsWith("[")) {
            int close = s.indexOf(']');
            if (close > 0 && close <= 10) {
                String inside = s.substring(1, close);
                if (inside.contains(":") && inside.length() <= 8) {
                    s = s.substring(close + 1).trim();
                }
            }
        }
        if (isRecentlySentBySelf(s)) {
            return true;
        }
        if (playerName == null || playerName.isEmpty()) {
            return false;
        }
        String lowerName = playerName.toLowerCase(Locale.ENGLISH);
        if (s.startsWith("<" + lowerName + ">") || s.startsWith(lowerName + ":")) {
            return true;
        }

        // Check sender section before ':', '»', '>', or '->'
        int sepIdx = -1;
        int colon = s.indexOf(':');
        if (colon > 0 && colon < 84) sepIdx = colon;
        int guil = s.indexOf('\u00BB');
        if (guil > 0 && guil < 84 && (sepIdx < 0 || guil < sepIdx)) sepIdx = guil;
        int arrow = s.indexOf("->");
        if (arrow > 0 && arrow < 84 && (sepIdx < 0 || arrow < sepIdx)) sepIdx = arrow;
        int gt = s.indexOf('>');
        if (gt > 0 && gt < 84 && (sepIdx < 0 || gt < sepIdx)) sepIdx = gt;

        if (sepIdx > 0) {
            String senderPart = s.substring(0, sepIdx).trim();
            // Avoid matching "To PlayerName:" private outbound/inbound confusion by checking direct "from " vs "to "
            if (senderPart.startsWith("from ")) {
                return false;
            }
            if (senderPart.startsWith("to ")) {
                return true;
            }
            // Strip bracket tags only if checking full match, or check exact token inside senderPart
            String senderNoTags = senderPart.replaceAll("\\[[^\\]]*\\]", " ").trim();
            if (senderNoTags.equals(lowerName) || containsToken(senderPart, lowerName)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Shared matcher used by both toast alerts and 10s in-chat highlighting.
     * Returns the matched IGN or keyword (preserving original configured text), or null if no match or self message.
     */
    public static String findMentionTerm(String unformattedText) {
        if (unformattedText == null || unformattedText.trim().isEmpty()) return null;
        Minecraft mc = Minecraft.getMinecraft();
        String playerName = (mc != null && mc.thePlayer != null) ? mc.thePlayer.getName() : null;
        String keyword = RTConfigTweaksConfig.mentionKeyword == null ? "" : RTConfigTweaksConfig.mentionKeyword.trim();

        String lowerMsg = unformattedText.toLowerCase(Locale.ENGLISH);
        if (isSelfSender(lowerMsg, playerName)) {
            return null;
        }

        if (!keyword.isEmpty() && lowerMsg.contains(keyword.toLowerCase(Locale.ENGLISH))) {
            return keyword;
        }
        if (playerName != null && !playerName.isEmpty()
                && containsToken(lowerMsg, playerName.toLowerCase(Locale.ENGLISH))) {
            return playerName;
        }
        return null;
    }

    private static boolean containsToken(String haystackLower, String needleLower) {
        int idx = haystackLower.indexOf(needleLower);
        while (idx >= 0) {
            boolean startOk = (idx == 0) || !Character.isLetterOrDigit(haystackLower.charAt(idx - 1));
            int end = idx + needleLower.length();
            boolean endOk = (end >= haystackLower.length()) || !Character.isLetterOrDigit(haystackLower.charAt(end));
            if (startOk && endOk) {
                return true;
            }
            idx = haystackLower.indexOf(needleLower, idx + 1);
        }
        return false;
    }

    private void releaseForcedMovementKeys(Minecraft mc) {
        sprintKeyWasDown = false;
        sneakKeyWasDown = false;
        sneakToggledActive = false;
        if (mc != null && mc.gameSettings != null) {
            if (forcedSprintKeyDown && mc.gameSettings.keyBindSprint != null) {
                int code = mc.gameSettings.keyBindSprint.getKeyCode();
                KeyBinding.setKeyBindState(code, mc.currentScreen == null && isSingleCodePressed(code));
            }
            if (forcedSneakKeyDown && mc.gameSettings.keyBindSneak != null) {
                int code = mc.gameSettings.keyBindSneak.getKeyCode();
                KeyBinding.setKeyBindState(code, mc.currentScreen == null && isSingleCodePressed(code));
            }
        }
        forcedSprintKeyDown = false;
        forcedSneakKeyDown = false;
    }

    private void updateToggleMovement(Minecraft mc) {
        if (mc == null || mc.thePlayer == null || mc.gameSettings == null) return;
        RTConfigBuiltinHudsConfig huds = RTConfigBuiltinHudsConfig.getInstance();
        RTConfigBuiltinHudsConfig.ToggleSprintHud hud = huds != null ? huds.toggleSprintHud : null;
        if (hud == null || !hud.isEnabled()) {
            releaseForcedMovementKeys(mc);
            return;
        }

        if (mc.currentScreen != null) {
            releaseForcedMovementKeys(mc);
            return;
        }

        int sprintCode = mc.gameSettings.keyBindSprint != null ? mc.gameSettings.keyBindSprint.getKeyCode() : 0;
        boolean sprintHardwareDown = sprintCode != 0 && isSingleCodePressed(sprintCode);
        if (hud.toggleWithSprintKey && sprintHardwareDown && !sprintKeyWasDown) {
            hud.sprintToggled = !hud.sprintToggled;
            huds.save();
        }
        sprintKeyWasDown = sprintHardwareDown;

        int sneakCode = mc.gameSettings.keyBindSneak != null ? mc.gameSettings.keyBindSneak.getKeyCode() : 0;
        boolean sneakHardwareDown = sneakCode != 0 && isSingleCodePressed(sneakCode);
        if (hud.toggleSneakFeature) {
            if (sneakHardwareDown && !sneakKeyWasDown) {
                sneakToggledActive = !sneakToggledActive;
            }
            sneakKeyWasDown = sneakHardwareDown;
        } else {
            sneakKeyWasDown = false;
            sneakToggledActive = false;
        }

        boolean wantSneak = hud.toggleSneakFeature && sneakToggledActive;
        if (wantSneak && sneakCode != 0) {
            KeyBinding.setKeyBindState(sneakCode, true);
            forcedSneakKeyDown = true;
        } else if (forcedSneakKeyDown) {
            if (sneakCode != 0) {
                KeyBinding.setKeyBindState(sneakCode, sneakHardwareDown);
            }
            forcedSneakKeyDown = false;
        }

        boolean wantSprint = hud.sprintToggled && !wantSneak && !mc.thePlayer.isSneaking();
        if (wantSprint && sprintCode != 0) {
            KeyBinding.setKeyBindState(sprintCode, true);
            forcedSprintKeyDown = true;
            if (mc.thePlayer.moveForward > 0.0f
                    && !mc.thePlayer.isCollidedHorizontally
                    && !mc.thePlayer.isUsingItem()
                    && (mc.thePlayer.getFoodStats().getFoodLevel() > 6 || mc.thePlayer.capabilities.allowFlying)) {
                mc.thePlayer.setSprinting(true);
            }
        } else if (forcedSprintKeyDown) {
            if (sprintCode != 0) {
                KeyBinding.setKeyBindState(sprintCode, sprintHardwareDown);
            }
            forcedSprintKeyDown = false;
        }
    }

    public boolean isSprintToggledOn() {
        RTConfigBuiltinHudsConfig huds = RTConfigBuiltinHudsConfig.getInstance();
        return huds != null && huds.toggleSprintHud != null && huds.toggleSprintHud.isEnabled() && huds.toggleSprintHud.sprintToggled;
    }

    public boolean isSneakToggledActive() {
        return sneakToggledActive;
    }

    public boolean isToggleSprintHudIdleNow() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return true;
        if (mc.thePlayer.capabilities.isFlying || mc.thePlayer.isSneaking() || sneakToggledActive || mc.thePlayer.isSprinting()) {
            return false;
        }
        return !isSprintToggledOn();
    }

    public String getToggleSprintStatusText(boolean example) {
        boolean ru = RTConfigI18n.isRussian();
        if (example) {
            return ru ? "Бег (Перекл.)" : "Sprinting (Toggled)";
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) {
            return isSprintToggledOn()
                    ? (ru ? "Бег (Перекл.)" : "Sprinting (Toggled)")
                    : (ru ? "Обычный режим" : "Standing");
        }
        if (mc.thePlayer.capabilities.isFlying) {
            if (isSprintToggledOn() || (mc.gameSettings.keyBindSprint != null && mc.gameSettings.keyBindSprint.isKeyDown())) {
                return ru ? "Полёт (Ускор.)" : "Flying (Boost)";
            }
            return ru ? "Полёт" : "Flying";
        }
        if (sneakToggledActive) {
            return ru ? "Присед (Перекл.)" : "Sneaking (Toggled)";
        }
        if (mc.thePlayer.isSneaking()) {
            return ru ? "Присед (Зажат)" : "Sneaking (Key)";
        }
        if (isSprintToggledOn()) {
            return ru ? "Бег (Перекл.)" : "Sprinting (Toggled)";
        }
        if (mc.thePlayer.isSprinting() || (mc.gameSettings.keyBindSprint != null && mc.gameSettings.keyBindSprint.isKeyDown())) {
            return ru ? "Бег (Зажат)" : "Sprinting (Key)";
        }
        return ru ? "Ходьба" : "Walking";
    }
}
