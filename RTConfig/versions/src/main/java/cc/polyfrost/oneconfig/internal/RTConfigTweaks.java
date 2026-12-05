package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigScreenshotGui;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.renderer.asset.Icon;
import cc.polyfrost.oneconfig.utils.Notifications;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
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
 * - Direct Forge-bus Keybind Auto-GG (zero missed inputs)
 * - Direct Forge-bus BedWars Auto-Hotbar sorter with configurable click delay & extra item offload
 * - CPS tracking, movement speed calculation, session timer, chat mention toast alerts
 */
public class RTConfigTweaks {
    public static final RTConfigTweaks INSTANCE = new RTConfigTweaks();

    private static final Icon TOAST_ICON = new Icon(SVGs.ONECONFIG_HEAD_DARK);

    private final ArrayDeque<Long> leftClicks = new ArrayDeque<>();
    private final ArrayDeque<Long> rightClicks = new ArrayDeque<>();
    private final ArrayDeque<SwapAction> pendingSwaps = new ArrayDeque<>();

    private long sessionStartMs = System.currentTimeMillis();
    private long lastAutoGgMs = 0L;
    private long lastCpsToastMs = 0L;
    private long lastMentionToastMs = 0L;
    private long lastHotbarClickMs = 0L;
    private boolean sortingFeedbackPending = false;
    private int sortingMovedCount = 0;

    private boolean autoGgWasDown = false;
    private boolean autoHotbarWasDown = false;
    private boolean screenshotViewerWasDown = false;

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

    private static final int CAT_SWORD = 0;
    private static final int CAT_BLOCKS = 1;
    private static final int CAT_PICKAXE = 2;
    private static final int CAT_AXE = 3;
    private static final int CAT_SHEARS = 4;
    private static final int CAT_FIREBALL = 5;
    private static final int CAT_ROD = 6;
    private static final int CAT_GAPPLE = 7;
    private static final int CAT_PEARL = 8;
    private static final int CAT_TNT = 9;
    private static final int CAT_WATER = 10;
    private static final int CAT_BOW = 11;
    private static final int CAT_BRIDGE_EGG = 12;
    private static final int CAT_POTION = 13;
    private static final int CAT_COMPASS = 14;
    private static final int CAT_COUNT = 15;

    private static class SwapAction {
        final int containerSlot;
        final int hotbarSlot;

        SwapAction(int containerSlot, int hotbarSlot) {
            this.containerSlot = containerSlot;
            this.hotbarSlot = hotbarSlot;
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
        File dir = new File(base, "OneConfig");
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
                if (loaded != null) {
                    macros.addAll(loaded);
                }
            } catch (Throwable ignored) {
            }
        }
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
            autoHotbarWasDown = false;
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

        boolean hotbarDown = isBindPressed(RTConfigTweaksConfig.autoHotbarKeyBind);
        if (hotbarDown && !autoHotbarWasDown) {
            triggerAutoHotbarSort();
        }
        autoHotbarWasDown = hotbarDown;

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

    /**
     * Triggered by the Auto-Hotbar keybind. Plans safe hotbar swaps for BedWars items
     * and queues excess hotbar items into main inventory if enabled.
     */
    public void triggerAutoHotbarSort() {
        RTConfigTweaksConfig cfg = RTConfigTweaksConfig.getInstance();
        if (!cfg.enabled) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.playerController == null || mc.currentScreen != null) return;

        if (!RTConfigTweaksConfig.autoHotbarEnabled) {
            return;
        }

        pendingSwaps.clear();
        sortingFeedbackPending = false;
        sortingMovedCount = 0;

        EntityPlayer player = mc.thePlayer;
        if (player.inventoryContainer == null || player.inventoryContainer.inventorySlots == null) return;
        List<?> slots = player.inventoryContainer.inventorySlots;
        if (slots.size() < 45) return;

        ItemStack[] sim = new ItemStack[45];
        for (int i = 9; i < 45; i++) {
            net.minecraft.inventory.Slot slot = player.inventoryContainer.getSlot(i);
            sim[i] = slot != null ? slot.getStack() : null;
        }

        int[] slotConfig = new int[]{
                RTConfigTweaksConfig.bwSwordSlot,
                RTConfigTweaksConfig.bwBlocksSlot,
                RTConfigTweaksConfig.bwPickaxeSlot,
                RTConfigTweaksConfig.bwAxeSlot,
                RTConfigTweaksConfig.bwShearsSlot,
                RTConfigTweaksConfig.bwFireballSlot,
                RTConfigTweaksConfig.bwRodSlot,
                RTConfigTweaksConfig.bwGappleSlot,
                RTConfigTweaksConfig.bwPearlSlot,
                RTConfigTweaksConfig.bwTntSlot,
                RTConfigTweaksConfig.bwWaterSlot,
                RTConfigTweaksConfig.bwBowSlot,
                RTConfigTweaksConfig.bwBridgeEggSlot,
                RTConfigTweaksConfig.bwPotionSlot,
                RTConfigTweaksConfig.bwCompassSlot
        };

        boolean[] lockedHotbar = new boolean[9];

        // Phase 1: Move highest-scoring item of each configured BedWars category into its assigned hotbar slot.
        for (int cat = 0; cat < CAT_COUNT; cat++) {
            int assigned = slotConfig[cat];
            if (assigned < 1 || assigned > 9) continue;
            int targetHotbarIdx = assigned - 1;
            if (lockedHotbar[targetHotbarIdx]) continue;

            int bestSlot = -1;
            int bestScore = -1;
            int targetContainerSlot = 36 + targetHotbarIdx;

            for (int i = 9; i < 45; i++) {
                ItemStack stack = sim[i];
                if (stack == null) continue;
                int score = scoreItemForCategory(stack, cat);
                if (score <= 0) continue;
                int adjustedScore = score + (i == targetContainerSlot ? 1 : 0);
                if (adjustedScore > bestScore) {
                    bestScore = adjustedScore;
                    bestSlot = i;
                }
            }

            if (bestSlot != -1) {
                lockedHotbar[targetHotbarIdx] = true;
                if (bestSlot != targetContainerSlot) {
                    pendingSwaps.addLast(new SwapAction(bestSlot, targetHotbarIdx));
                    ItemStack tmp = sim[bestSlot];
                    sim[bestSlot] = sim[targetContainerSlot];
                    sim[targetContainerSlot] = tmp;
                }
            }
        }

        // Phase 2: Move unconfigured / excess items out of hotbar into empty main inventory slots (9..35).
        if (RTConfigTweaksConfig.moveExtraToInventory) {
            for (int h = 0; h < 9; h++) {
                if (lockedHotbar[h]) continue;
                int containerHotbarSlot = 36 + h;
                if (sim[containerHotbarSlot] == null) continue;

                int emptyMainSlot = -1;
                for (int inv = 9; inv <= 35; inv++) {
                    if (sim[inv] == null) {
                        emptyMainSlot = inv;
                        break;
                    }
                }
                if (emptyMainSlot == -1) break;

                pendingSwaps.addLast(new SwapAction(emptyMainSlot, h));
                ItemStack tmp = sim[emptyMainSlot];
                sim[emptyMainSlot] = sim[containerHotbarSlot];
                sim[containerHotbarSlot] = tmp;
            }
        }

        if (pendingSwaps.isEmpty()) {
            if (RTConfigTweaksConfig.hotbarSortToast) {
                Notifications.INSTANCE.send(
                        RTConfigI18n.isRussian() ? "Авто-Хотбар" : "Auto-Hotbar",
                        RTConfigI18n.isRussian() ? "Хотбар уже отсортирован." : "Hotbar is already sorted.",
                        TOAST_ICON
                );
            }
            return;
        }

        sortingMovedCount = pendingSwaps.size();
        sortingFeedbackPending = true;
        lastHotbarClickMs = 0L;
        processHotbarQueue(mc);
    }

    private void processHotbarQueue(Minecraft mc) {
        if (pendingSwaps.isEmpty()) return;
        if (mc == null || mc.thePlayer == null || mc.playerController == null || mc.currentScreen != null) {
            pendingSwaps.clear();
            sortingFeedbackPending = false;
            return;
        }

        int delay = Math.max(0, RTConfigTweaksConfig.autoHotbarDelayMs);
        long now = System.currentTimeMillis();

        if (delay == 0) {
            while (!pendingSwaps.isEmpty()) {
                SwapAction action = pendingSwaps.pollFirst();
                executeHotbarSwap(mc, action);
            }
        } else if (now - lastHotbarClickMs >= delay) {
            SwapAction action = pendingSwaps.pollFirst();
            if (action != null) {
                executeHotbarSwap(mc, action);
                lastHotbarClickMs = now;
            }
        }

        if (pendingSwaps.isEmpty() && sortingFeedbackPending) {
            sortingFeedbackPending = false;
            if (RTConfigTweaksConfig.hotbarSortToast) {
                Notifications.INSTANCE.send(
                        RTConfigI18n.isRussian() ? "Авто-Хотбар" : "Auto-Hotbar",
                        RTConfigI18n.isRussian()
                                ? ("Отсортировано (" + sortingMovedCount + " перем.)")
                                : ("Sorted hotbar (" + sortingMovedCount + " swaps)"),
                        TOAST_ICON
                );
            }
        }
    }

    private static void executeHotbarSwap(Minecraft mc, SwapAction action) {
        if (mc.thePlayer == null || mc.thePlayer.inventoryContainer == null || mc.thePlayer.inventoryContainer.inventorySlots == null) return;
        if (action.containerSlot < 0 || action.containerSlot >= mc.thePlayer.inventoryContainer.inventorySlots.size()) return;
        if (action.hotbarSlot < 0 || action.hotbarSlot >= 9) return;
        mc.playerController.windowClick(
                mc.thePlayer.inventoryContainer.windowId,
                action.containerSlot,
                action.hotbarSlot,
                2,
                mc.thePlayer
        );
    }

    private static int scoreItemForCategory(ItemStack stack, int category) {
        if (stack == null || stack.getItem() == null) return 0;
        Item item = stack.getItem();

        switch (category) {
            case CAT_SWORD:
                if (item instanceof ItemSword) {
                    int tier = scoreToolMaterial(((ItemSword) item).getToolMaterialName());
                    int enchant = stack.isItemEnchanted() ? 50 : 0;
                    return 1000 + tier * 100 + enchant;
                }
                return 0;

            case CAT_PICKAXE:
                if (item instanceof ItemPickaxe) {
                    int tier = scoreToolMaterial(((ItemPickaxe) item).getToolMaterialName());
                    int enchant = stack.isItemEnchanted() ? 50 : 0;
                    return 1000 + tier * 100 + enchant;
                }
                return 0;

            case CAT_AXE:
                if (item instanceof ItemAxe) {
                    int tier = scoreToolMaterial(((ItemAxe) item).getToolMaterialName());
                    int enchant = stack.isItemEnchanted() ? 50 : 0;
                    return 1000 + tier * 100 + enchant;
                }
                return 0;

            case CAT_BLOCKS:
                if (item instanceof ItemBlock) {
                    Block block = ((ItemBlock) item).getBlock();
                    if (block == Blocks.wool) return 5000 + stack.stackSize * 10;
                    if (block == Blocks.end_stone) return 4000 + stack.stackSize * 10;
                    if (block == Blocks.planks) return 3500 + stack.stackSize * 10;
                    if (block == Blocks.hardened_clay || block == Blocks.stained_hardened_clay) return 3000 + stack.stackSize * 10;
                    if (block == Blocks.obsidian) return 2500 + stack.stackSize * 10;
                    if (block == Blocks.glass || block == Blocks.stained_glass) return 2000 + stack.stackSize * 10;
                    if (block == Blocks.ladder) return 1500 + stack.stackSize * 10;
                }
                return 0;

            case CAT_SHEARS:
                return item == Items.shears ? 1000 : 0;

            case CAT_FIREBALL:
                return item == Items.fire_charge ? 1000 + stack.stackSize * 10 : 0;

            case CAT_ROD:
                return item == Items.fishing_rod ? 1000 : 0;

            case CAT_GAPPLE:
                return item == Items.golden_apple ? (stack.getMetadata() > 0 ? 2000 : 1000) + stack.stackSize * 10 : 0;

            case CAT_PEARL:
                return item == Items.ender_pearl ? 1000 + stack.stackSize * 10 : 0;

            case CAT_TNT:
                if (item instanceof ItemBlock && ((ItemBlock) item).getBlock() == Blocks.tnt) {
                    return 1000 + stack.stackSize * 10;
                }
                return 0;

            case CAT_WATER:
                return item == Items.water_bucket ? 1000 : 0;

            case CAT_BOW:
                if (item == Items.bow) {
                    return 1000 + (stack.isItemEnchanted() ? 500 : 0);
                }
                return 0;

            case CAT_BRIDGE_EGG:
                if (item == Items.egg) return 2000 + stack.stackSize * 10;
                if (item == Items.snowball) return 1000 + stack.stackSize * 10;
                return 0;

            case CAT_POTION:
                if (item == Items.potionitem) return 2000;
                if (item == Items.milk_bucket) return 1500;
                return 0;

            case CAT_COMPASS:
                return item == Items.compass ? 1000 : 0;

            default:
                return 0;
        }
    }

    private static int scoreToolMaterial(String materialName) {
        if (materialName == null) return 1;
        String upper = materialName.toUpperCase(Locale.ENGLISH);
        if (upper.contains("EMERALD") || upper.contains("DIAMOND")) return 5;
        if (upper.contains("IRON")) return 4;
        if (upper.contains("GOLD")) return 3;
        if (upper.contains("STONE")) return 2;
        return 1;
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
            RTConfigTweaksConfig cfg = RTConfigTweaksConfig.getInstance();
            if (cfg.enabled && RTConfigTweaksConfig.cpsPeakToastEnabled
                    && cps >= RTConfigTweaksConfig.cpsPeakThreshold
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

        if (!pendingSwaps.isEmpty()) {
            processHotbarQueue(mc);
        }

        if (mc == null || mc.thePlayer == null || mc.theWorld == null) {
            hasLastPos = false;
            horizontalSpeedBps = 0.0;
            fullSpeedBps = 0.0;
            return;
        }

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

    /**
     * Shared matcher used by both toast alerts and 10s in-chat highlighting.
     * Returns the matched IGN or keyword (preserving original configured text), or null if no match.
     */
    public static String findMentionTerm(String unformattedText) {
        if (unformattedText == null || unformattedText.trim().isEmpty()) return null;
        Minecraft mc = Minecraft.getMinecraft();
        String playerName = (mc != null && mc.thePlayer != null) ? mc.thePlayer.getName() : null;
        String keyword = RTConfigTweaksConfig.mentionKeyword == null ? "" : RTConfigTweaksConfig.mentionKeyword.trim();

        String lowerMsg = unformattedText.toLowerCase(Locale.ENGLISH);
        boolean likelySelf = false;
        if (playerName != null && !playerName.isEmpty()) {
            String lowerName = playerName.toLowerCase(Locale.ENGLISH);
            String trimmedLower = lowerMsg.trim();
            int colonIdx = trimmedLower.indexOf(':');
            if (trimmedLower.startsWith("<" + lowerName + ">") || trimmedLower.startsWith(lowerName + ":")) {
                likelySelf = true;
            } else if (colonIdx > 0 && colonIdx < 72) {
                String senderPart = trimmedLower.substring(0, colonIdx).trim();
                if (senderPart.equals(lowerName)
                        || senderPart.endsWith(" " + lowerName)
                        || senderPart.endsWith("]" + lowerName)
                        || senderPart.endsWith(">" + lowerName)) {
                    likelySelf = true;
                }
            }
        }

        if (!keyword.isEmpty() && lowerMsg.contains(keyword.toLowerCase(Locale.ENGLISH))) {
            return keyword;
        }
        if (!likelySelf && playerName != null && !playerName.isEmpty()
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
}
