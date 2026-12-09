package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Color;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.KeyBind;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.annotations.Text;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.utils.Notifications;

/**
 * Built-in RTConfig gameplay tweaks for 1.8.9 Forge:
 * - Keybind Auto-GG (Forge-native input listener) & ChatMacros
 * - In-chat 10s keyword/IGN highlight + fade, toast alerts & CPS peak alerts
 * - Screenshot Viewer & capture clipboard helper
 * - Bedwars Fast Buy (with exact block limit), Hit Delay Fix, and MouseTweaks
 */
public class RTConfigTweaksConfig extends Config {
    private static RTConfigTweaksConfig INSTANCE;

    public static OneKeyBind createDefaultFastBuyBind() {
        OneKeyBind bind = new OneKeyBind(UKeyboard.KEY_LSHIFT);
        bind.addKey(0, true);
        return bind;
    }

    // ==================== ChatMacros ====================
    @Button(
            name = "ChatMacros",
            description = "Bind chat messages or commands with keybinds, cooldowns, and stock GL / GG macros.",
            text = "Open ChatMacros",
            category = "ChatMacros",
            subcategory = "ChatMacros",
            size = 2
    )
    public void openMacroEditor() {
        RTConfigAssetBridgeImpl.INSTANCE.openMacroEditor();
    }

    @Switch(
            name = "Enable Keybind Auto-GG",
            description = "Send your configured GG message immediately when pressing the keybind.",
            category = "Macro",
            subcategory = "Quick Auto-GG"
    )
    public static boolean autoGgEnabled = true;

    @KeyBind(
            name = "Auto-GG Keybind",
            description = "Press this key in-game to send your GG message.",
            category = "Macro",
            subcategory = "Quick Auto-GG",
            size = 2
    )
    public static OneKeyBind autoGgKeyBind = new OneKeyBind(UKeyboard.KEY_G);

    @Text(
            name = "GG Message",
            placeholder = "gg",
            description = "Message sent in chat when the Auto-GG keybind is pressed.",
            category = "Macro",
            subcategory = "Quick Auto-GG"
    )
    public static String autoGgMessage = "gg";

    @Slider(
            name = "Auto-GG Cooldown (ms)",
            min = 0f,
            max = 5000f,
            step = 100,
            description = "Minimum cooldown between Auto-GG sends to prevent accidental spam.",
            category = "Macro",
            subcategory = "Quick Auto-GG"
    )
    public static int autoGgCooldownMs = 1500;

    @Switch(
            name = "Auto-GG Toast",
            description = "Show a subtle notification when GG is sent via keybind.",
            category = "Macro",
            subcategory = "Quick Auto-GG"
    )
    public static boolean autoGgShowToast = true;

    // ==================== Chat Mention & CPS Alerts ====================
    @Switch(
            name = "Highlight Mentions in Chat (10s)",
            description = "Highlight your IGN or keyword directly inside chat messages for 10 seconds, then smoothly fade out.",
            category = "Chat & Alerts"
    )
    public static boolean mentionHighlightEnabled = true;

    @Color(
            name = "Mention Highlight Color",
            description = "Color used to highlight mentioned words and the message accent in chat.",
            category = "Chat & Alerts",
            allowAlpha = false
    )
    public static OneColor mentionHighlightColor = new OneColor(255, 196, 56, 255);

    @Switch(
            name = "Chat Mention Alert",
            description = "Show a toast notification when your IGN or custom keyword is mentioned in chat.",
            category = "Chat & Alerts"
    )
    public static boolean mentionAlertEnabled = true;

    @Text(
            name = "Custom Keyword",
            placeholder = "Optional keyword...",
            description = "Optional extra keyword to trigger a chat mention alert.",
            category = "Chat & Alerts"
    )
    public static String mentionKeyword = "";

    @Button(
            name = "Test Toast Notification",
            description = "Send a test notification toast to verify on-screen alerts.",
            text = "Test Toast",
            category = "Chat & Alerts",
            size = 2
    )
    public void sendTestNotification() {
        Notifications.INSTANCE.send(
                "RTConfig",
                RTConfigI18n.isRussian()
                        ? "Уведомления работают корректно!"
                        : "Notifications are active and working!"
        );
    }

    @Switch(
            name = "CPS Peak Toast",
            description = "Display a toast notification when your left-click CPS reaches the threshold.",
            category = "CPS Alert"
    )
    public static boolean cpsPeakToastEnabled = false;

    @Slider(
            name = "CPS Peak Threshold",
            min = 8f,
            max = 30f,
            step = 1,
            description = "Minimum LMB CPS required to trigger a peak toast alert.",
            category = "CPS Alert"
    )
    public static int cpsPeakThreshold = 14;

    // ==================== Screenshot Viewer & Snapper ====================
    @Switch(
            name = "Screenshot Toast & Clipboard",
            description = "Show modern toast notifications when capturing screenshots (F2).",
            category = "Screenshots",
            subcategory = "Screenshots"
    )
    public static boolean screenshotHelperEnabled = true;

    @Switch(
            name = "Auto-Copy Screenshot to Clipboard",
            description = "Automatically copy every new F2 screenshot image to your OS clipboard.",
            category = "Screenshots",
            subcategory = "Screenshots"
    )
    public static boolean screenshotCopyOnCapture = false;

    @KeyBind(
            name = "Screenshot Gallery Keybind",
            description = "Open the in-game RTConfig Screenshot Viewer & Manager.",
            category = "Screenshots",
            subcategory = "Screenshots",
            size = 2
    )
    public static OneKeyBind screenshotViewerKeyBind = new OneKeyBind(UKeyboard.KEY_NONE);

    @Button(
            name = "Open Screenshot Viewer",
            description = "Browse, zoom, copy to clipboard, or delete screenshots inside Minecraft.",
            text = "Open Gallery",
            category = "Screenshots",
            subcategory = "Screenshots",
            size = 2
    )
    public void openScreenshotGalleryBtn() {
        RTConfigAssetBridgeImpl.INSTANCE.openScreenshotGallery();
    }

    // ==================== Fast Buy (Bedwars Shop) ====================
    @Switch(
            name = "Enable Fast Buy",
            description = "Hold a customizable keybind (default Shift + LMB) over a Bedwars shop slot to purchase repeatedly without clicking.",
            category = "Fast Buy",
            subcategory = "Fast Buy"
    )
    public static boolean fastBuyEnabled = true;

    @KeyBind(
            name = "Fast Buy Hold Bind",
            description = "Hold this key or mouse combo over a shop item to continuously purchase it.",
            category = "Fast Buy",
            subcategory = "Fast Buy",
            size = 2
    )
    public static OneKeyBind fastBuyHoldBind = createDefaultFastBuyBind();

    @Switch(
            name = "Require Shift Key",
            description = "Also require holding Shift when using a custom single-button bind without Shift.",
            category = "Fast Buy",
            subcategory = "Fast Buy"
    )
    public static boolean fastBuyRequireShift = false;

    @Dropdown(
            name = "Shop Detection",
            description = "Choose whether Fast Buy triggers only in detected Bedwars shops or in any chest container.",
            category = "Fast Buy",
            subcategory = "Fast Buy",
            options = {"Smart Shop Detection", "Any Chest GUI"}
    )
    public static int fastBuyShopDetection = 0;

    @Dropdown(
            name = "Shop Click Packet",
            description = "Click mode sent when Fast Buy purchases an item from the shop.",
            category = "Fast Buy",
            subcategory = "Fast Buy",
            options = {"Left Click (Normal)", "Shift + Left Click"}
    )
    public static int fastBuyClickMode = 0;

    @Slider(
            name = "Purchase Delay (ms)",
            min = 25f,
            max = 350f,
            step = 5,
            description = "Delay in milliseconds between consecutive automatic purchases while holding the bind.",
            category = "Fast Buy",
            subcategory = "Fast Buy"
    )
    public static int fastBuyDelayMs = 75;

    @Switch(
            name = "Show Shop Cap Overlay",
            description = "Show a compact counter above chest shops displaying your current blocks vs target limit.",
            category = "Fast Buy",
            subcategory = "Fast Buy"
    )
    public static boolean fastBuyShowOverlay = true;

    @Switch(
            name = "Enable Exact Block Limit",
            description = "Stop purchasing blocks once your inventory (including in-flight packets) reaches the exact target limit.",
            category = "Fast Buy",
            subcategory = "Block Limit (Exact Count)"
    )
    public static boolean fastBuyBlockLimitEnabled = true;

    @Slider(
            name = "Target Max Blocks",
            min = 1f,
            max = 256f,
            step = 1,
            description = "Exact target number of blocks to buy (e.g., 64 for 1 stack, 32, or 48).",
            category = "Fast Buy",
            subcategory = "Block Limit (Exact Count)"
    )
    public static int fastBuyMaxBlocks = 64;

    @Dropdown(
            name = "Block Count Mode",
            description = "Count only blocks of the same Bedwars family (wool, clay, glass, planks) or all building blocks.",
            category = "Fast Buy",
            subcategory = "Block Limit (Exact Count)",
            options = {"Same Block Type", "All Building Blocks"}
    )
    public static int fastBuyCountMode = 0;

    @Switch(
            name = "Prevent Overbuying",
            description = "Stop before purchasing if adding the next bundle would exceed your Target Max Blocks limit.",
            category = "Fast Buy",
            subcategory = "Block Limit (Exact Count)"
    )
    public static boolean fastBuyPreventOvercap = true;

    @Slider(
            name = "Non-Block Item Cap (0 = Off)",
            min = 0f,
            max = 64f,
            step = 1,
            description = "Optional maximum count for non-block items (0 = unlimited).",
            category = "Fast Buy",
            subcategory = "Block Limit (Exact Count)"
    )
    public static int fastBuyNonBlockLimit = 0;

    // ==================== Hit Delay Fix (1.8.9) ====================
    @Switch(
            name = "Enable Hit Delay Fix",
            description = "Fixes the 1.8.9 leftClickCounter bug so missing an attack never causes a 10-tick delay on the next hit.",
            category = "Hit Delay Fix",
            subcategory = "Hit Delay Fix"
    )
    public static boolean hitDelayFixEnabled = true;

    @Switch(
            name = "Reset on Air Miss",
            description = "Reset leftClickCounter to 0 immediately after swinging at air (MISS).",
            category = "Hit Delay Fix",
            subcategory = "Hit Delay Fix"
    )
    public static boolean hitDelayResetOnAirMiss = true;

    @Switch(
            name = "Reset on Block Miss",
            description = "Reset leftClickCounter to 0 when hitting a block so switching to an enemy registers immediately.",
            category = "Hit Delay Fix",
            subcategory = "Hit Delay Fix"
    )
    public static boolean hitDelayResetOnBlockMiss = true;

    @Switch(
            name = "Clear Delay Before Attack",
            description = "Clear any remaining leftClickCounter before processing clickMouse so rapid clicks never get dropped.",
            category = "Hit Delay Fix",
            subcategory = "Hit Delay Fix"
    )
    public static boolean hitDelayClearBeforeAttack = true;

    // ==================== MouseTweaks (Inventory Only) ====================
    @Switch(
            name = "Enable MouseTweaks",
            description = "Client-side inventory container QoL tweaks without altering combat or PvP mouse handling.",
            category = "MouseTweaks",
            subcategory = "MouseTweaks"
    )
    public static boolean mouseTweaksEnabled = true;

    @Switch(
            name = "Shift + LMB Drag",
            description = "Hold Shift and Left Click while dragging across slots to quick-move each hovered stack.",
            category = "MouseTweaks",
            subcategory = "MouseTweaks"
    )
    public static boolean mouseTweaksLmbDrag = true;

    @Switch(
            name = "Scroll Wheel Quick Move",
            description = "Hover over an inventory or chest slot and scroll the mouse wheel to quickly move items.",
            category = "MouseTweaks",
            subcategory = "MouseTweaks"
    )
    public static boolean mouseTweaksWheel = true;

    @Dropdown(
            name = "Wheel Transfer Mode",
            description = "Choose how scrolling moves items when hovering a slot.",
            category = "MouseTweaks",
            subcategory = "MouseTweaks",
            options = {"Quick-Move Stack (Any Scroll)", "Directional Push / Pull (Stack)", "1 Item per Scroll"}
    )
    public static int mouseTweaksWheelMode = 0;

    @Switch(
            name = "Invert Scroll Direction",
            description = "Reverse the mouse wheel push/pull direction.",
            category = "MouseTweaks",
            subcategory = "MouseTweaks"
    )
    public static boolean mouseTweaksWheelInvert = false;

    @Switch(
            name = "Shift + RMB Mass Transfer",
            description = "Hold Shift and Right Click an item to transfer all matching stacks from that inventory section.",
            category = "MouseTweaks",
            subcategory = "MouseTweaks"
    )
    public static boolean mouseTweaksShiftRmb = true;

    @Switch(
            name = "Shift + RMB Drag",
            description = "Hold Shift and Right Click while dragging across slots to quick-move each hovered item.",
            category = "MouseTweaks",
            subcategory = "MouseTweaks"
    )
    public static boolean mouseTweaksRmbDrag = true;

    @Switch(
            name = "Match Item NBT / Enchants",
            description = "Require matching NBT tags and enchantments when mass-transferring stacks with Shift + RMB.",
            category = "MouseTweaks",
            subcategory = "MouseTweaks"
    )
    public static boolean mouseTweaksMatchNbt = true;

    @Switch(
            name = "Work Inside Player Inventory",
            description = "Allow MouseTweaks between your hotbar and main inventory when no chest is open.",
            category = "MouseTweaks",
            subcategory = "MouseTweaks"
    )
    public static boolean mouseTweaksAllowPlayerInv = true;

    // ==================== Mini-Game (Bedwars Waiting / Arcade) ====================
    @Switch(
            name = "Enable Mini-Game",
            description = "Play built-in arcade mini-games (Tetris, Ping-Pong, Flappy Bird, Snake) while waiting for Bedwars to start or anytime.",
            category = "Mini-Game",
            subcategory = "Mini-Game"
    )
    public static boolean minigameEnabled = true;

    @KeyBind(
            name = "Open Mini-Game Keybind",
            description = "Press this keybind in-game to open or close the RTConfig Mini-Game Arcade.",
            category = "Mini-Game",
            subcategory = "Mini-Game",
            size = 2
    )
    public static OneKeyBind minigameOpenKeyBind = new OneKeyBind(UKeyboard.KEY_K);

    @Dropdown(
            name = "Default Arcade Game",
            description = "Choose which mini-game focuses first inside the horizontal console carousel.",
            category = "Mini-Game",
            subcategory = "Mini-Game",
            options = {"Tetris", "Ping-Pong", "Flappy Bird", "Snake"}
    )
    public static int minigameDefaultGame = 0;

    @Switch(
            name = "Arcade Sound Effects",
            description = "Play tactile Minecraft audio cues on line clears, bounces, jumps, and scores.",
            category = "Mini-Game",
            subcategory = "Mini-Game"
    )
    public static boolean minigameSoundsEnabled = true;

    @Switch(
            name = "Tetris Landing Outline",
            description = "Project a ghost outline at the bottom showing where the current Tetromino will lock.",
            category = "Mini-Game",
            subcategory = "Mini-Game"
    )
    public static boolean minigameTetrisGhost = true;

    @Dropdown(
            name = "Ping-Pong AI Difficulty",
            description = "Adjust bot reaction speed and prediction accuracy in solo Ping-Pong.",
            category = "Mini-Game",
            subcategory = "Mini-Game",
            options = {"Casual", "Balanced", "Pro"}
    )
    public static int minigamePongDifficulty = 1;

    @Switch(
            name = "Snake Portal Borders",
            description = "Allow the snake to wrap cleanly across opposite arena walls instead of crashing.",
            category = "Mini-Game",
            subcategory = "Mini-Game"
    )
    public static boolean minigameSnakeWrapWalls = true;

    @Dropdown(
            name = "Arcade Palette",
            description = "Pick an arcade color theme or customize the board colors below.",
            category = "Mini-Game",
            subcategory = "Appearance & Theme",
            options = {"Active Theme", "Cyber Neon", "Retro Handheld", "Crimson Nocturne", "Amber Dusk", "Custom"}
    )
    public static int minigameThemePreset = 0;

    @Color(
            name = "Custom Arena Background",
            description = "Board background color when Arcade Color Theme is set to Custom.",
            category = "Mini-Game",
            subcategory = "Appearance & Theme",
            allowAlpha = false
    )
    public static OneColor minigameCustomBgColor = new OneColor(16, 17, 25, 255);

    @Color(
            name = "Custom Primary Element Color",
            description = "Primary paddle, snake, and active accent color when Theme is Custom.",
            category = "Mini-Game",
            subcategory = "Appearance & Theme",
            allowAlpha = false
    )
    public static OneColor minigameCustomAccentColor = new OneColor(124, 92, 255, 255);

    @Color(
            name = "Custom Secondary Highlight",
            description = "Secondary ball, badge, and highlight color when Theme is Custom.",
            category = "Mini-Game",
            subcategory = "Appearance & Theme",
            allowAlpha = false
    )
    public static OneColor minigameCustomSecondaryColor = new OneColor(56, 214, 245, 255);

    @Switch(
            name = "Detect Bedwars Waiting Lobby",
            description = "Automatically detect when a Bedwars pre-game waiting lobby or countdown is active.",
            category = "Mini-Game",
            subcategory = "Bedwars Lobby Integration"
    )
    public static boolean minigameLobbyDetect = true;

    @Switch(
            name = "Show Lobby Quick Prompt",
            description = "Show a compact HUD pill with your mini-game keybind while waiting for Bedwars to start.",
            category = "Mini-Game",
            subcategory = "Bedwars Lobby Integration"
    )
    public static boolean minigameLobbyPrompt = true;

    @Switch(
            name = "Auto-Open in Waiting Lobby",
            description = "Automatically launch the mini-game window when entering a Bedwars waiting lobby.",
            category = "Mini-Game",
            subcategory = "Bedwars Lobby Integration"
    )
    public static boolean minigameAutoOpenInLobby = false;

    @Switch(
            name = "Auto-Close When Game Starts",
            description = "Automatically close the mini-game screen the moment Bedwars begins so you never stand AFK.",
            category = "Mini-Game",
            subcategory = "Bedwars Lobby Integration"
    )
    public static boolean minigameAutoCloseOnStart = true;

    @Button(
            name = "Launch Mini-Game Now",
            description = "Open the RTConfig Mini-Game Arcade immediately.",
            text = "Play Mini-Game",
            category = "Mini-Game",
            subcategory = "Mini-Game",
            size = 2
    )
    public void launchMinigameBtn() {
        RTConfigAssetBridgeImpl.INSTANCE.openMinigameArcade();
    }

    public RTConfigTweaksConfig() {
        super(new Mod("RTConfig Tweaks", ModType.UTIL_QOL, SVGs.KEYSTROKE.filePath), "rtconfig_tweaks.json");
        initialize();
        addDependency("autoGgKeyBind", "autoGgEnabled");
        addDependency("autoGgMessage", "autoGgEnabled");
        addDependency("autoGgCooldownMs", "autoGgEnabled");
        addDependency("autoGgShowToast", "autoGgEnabled");
        addDependency("mentionHighlightColor", "mentionHighlightEnabled");

        addDependency("screenshotCopyOnCapture", "screenshotHelperEnabled");

        addDependency("fastBuyHoldBind", "fastBuyEnabled");
        addDependency("fastBuyRequireShift", "fastBuyEnabled");
        addDependency("fastBuyShopDetection", "fastBuyEnabled");
        addDependency("fastBuyClickMode", "fastBuyEnabled");
        addDependency("fastBuyDelayMs", "fastBuyEnabled");
        addDependency("fastBuyShowOverlay", "fastBuyEnabled");
        addDependency("fastBuyBlockLimitEnabled", "fastBuyEnabled");
        addDependency("fastBuyMaxBlocks", "fastBuyBlockLimitEnabled");
        addDependency("fastBuyCountMode", "fastBuyBlockLimitEnabled");
        addDependency("fastBuyPreventOvercap", "fastBuyBlockLimitEnabled");
        addDependency("fastBuyNonBlockLimit", "fastBuyEnabled");

        addDependency("hitDelayResetOnAirMiss", "hitDelayFixEnabled");
        addDependency("hitDelayResetOnBlockMiss", "hitDelayFixEnabled");
        addDependency("hitDelayClearBeforeAttack", "hitDelayFixEnabled");

        addDependency("mouseTweaksLmbDrag", "mouseTweaksEnabled");
        addDependency("mouseTweaksWheel", "mouseTweaksEnabled");
        addDependency("mouseTweaksWheelMode", "mouseTweaksWheel");
        addDependency("mouseTweaksWheelInvert", "mouseTweaksWheel");
        addDependency("mouseTweaksShiftRmb", "mouseTweaksEnabled");
        addDependency("mouseTweaksRmbDrag", "mouseTweaksEnabled");
        addDependency("mouseTweaksMatchNbt", "mouseTweaksEnabled");
        addDependency("mouseTweaksAllowPlayerInv", "mouseTweaksEnabled");

        addDependency("minigameOpenKeyBind", "minigameEnabled");
        addDependency("minigameDefaultGame", "minigameEnabled");
        addDependency("minigameSoundsEnabled", "minigameEnabled");
        addDependency("minigameTetrisGhost", "minigameEnabled");
        addDependency("minigamePongDifficulty", "minigameEnabled");
        addDependency("minigameSnakeWrapWalls", "minigameEnabled");
        addDependency("minigameThemePreset", "minigameEnabled");
        addDependency("minigameCustomBgColor", () -> minigameEnabled && minigameThemePreset == 5);
        addDependency("minigameCustomAccentColor", () -> minigameEnabled && minigameThemePreset == 5);
        addDependency("minigameCustomSecondaryColor", () -> minigameEnabled && minigameThemePreset == 5);
        addDependency("minigameLobbyDetect", "minigameEnabled");
        addDependency("minigameLobbyPrompt", () -> minigameEnabled && minigameLobbyDetect);
        addDependency("minigameAutoOpenInLobby", () -> minigameEnabled && minigameLobbyDetect);
        addDependency("minigameAutoCloseOnStart", () -> minigameEnabled && minigameLobbyDetect);

        INSTANCE = this;
    }

    public static RTConfigTweaksConfig getInstance() {
        return INSTANCE == null ? (INSTANCE = new RTConfigTweaksConfig()) : INSTANCE;
    }

    public static boolean isFastBuyActive() {
        return getInstance().enabled && fastBuyEnabled;
    }

    public static boolean isHitDelayFixActive() {
        return getInstance().enabled && hitDelayFixEnabled;
    }

    public static boolean isMouseTweaksActive() {
        return getInstance().enabled && mouseTweaksEnabled;
    }

    public static boolean isMinigameActive() {
        return getInstance().enabled && minigameEnabled;
    }
}
