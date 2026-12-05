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
 * - Keybind Auto-GG (Forge-native input listener)
 * - BedWars Auto-Hotbar sorter (dynamic config + 1-click BedWars presets + Forge-native input listener)
 * - In-chat 10s keyword/IGN highlight + fade, toast alerts & CPS peak alerts
 */
public class RTConfigTweaksConfig extends Config {
    private static RTConfigTweaksConfig INSTANCE;

    // ==================== Macro & Quick Auto-GG ====================
    @Button(
            name = "Custom Macros (+)",
            description = "Create unlimited chat/command macros bound to any key (+ Add, bind, cooldown, toggle).",
            text = "Open Macros (+)",
            category = "Macro",
            subcategory = "Custom Macros",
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

    // ==================== BedWars Auto-Hotbar ====================
    @Switch(
            name = "Enable Auto-Hotbar",
            description = "Reveal BedWars hotbar sorting configuration and allow sorting on keybind.",
            category = "Auto-Hotbar",
            subcategory = "General",
            size = 2
    )
    public static boolean autoHotbarEnabled = false;

    @Button(
            name = "Classic BedWars Preset",
            description = "Apply balanced BedWars layout (Sword 1, Blocks 2, Pick 3, Axe 4, Shears 5, Fireball 6, Rod 7, Gapple 8, Pearl 9).",
            text = "Apply Classic",
            category = "Auto-Hotbar",
            subcategory = "Sorting Settings",
            size = 1
    )
    public void applyClassicBwPreset() {
        bwSwordSlot = 1;
        bwBlocksSlot = 2;
        bwPickaxeSlot = 3;
        bwAxeSlot = 4;
        bwShearsSlot = 5;
        bwFireballSlot = 6;
        bwRodSlot = 7;
        bwGappleSlot = 8;
        bwPearlSlot = 9;
        bwTntSlot = 0;
        bwWaterSlot = 0;
        bwBowSlot = 0;
        bwBridgeEggSlot = 0;
        bwPotionSlot = 0;
        bwCompassSlot = 0;
        save();
        Notifications.INSTANCE.send(
                RTConfigI18n.isRussian() ? "Пресет BedWars" : "BedWars Preset",
                RTConfigI18n.isRussian() ? "Классическая раскладка применена." : "Classic BedWars slot layout applied."
        );
    }

    @Button(
            name = "Rush / Bridge Preset",
            description = "Apply fast rush layout (Sword 1, Blocks 2, Gapple 3, Pick 4, Axe 5, Shears 6, TNT 7, Fireball 8, Pearl 9).",
            text = "Apply Rush",
            category = "Auto-Hotbar",
            subcategory = "Sorting Settings",
            size = 1
    )
    public void applyRushBwPreset() {
        bwSwordSlot = 1;
        bwBlocksSlot = 2;
        bwGappleSlot = 3;
        bwPickaxeSlot = 4;
        bwAxeSlot = 5;
        bwShearsSlot = 6;
        bwTntSlot = 7;
        bwFireballSlot = 8;
        bwPearlSlot = 9;
        bwRodSlot = 0;
        bwWaterSlot = 0;
        bwBowSlot = 0;
        bwBridgeEggSlot = 0;
        bwPotionSlot = 0;
        bwCompassSlot = 0;
        save();
        Notifications.INSTANCE.send(
                RTConfigI18n.isRussian() ? "Пресет BedWars" : "BedWars Preset",
                RTConfigI18n.isRussian() ? "Раскладка для быстрого раша применена." : "Rush BedWars slot layout applied."
        );
    }

    @KeyBind(
            name = "Sort Hotbar Keybind",
            description = "Press this key to automatically sort BedWars items into your hotbar.",
            category = "Auto-Hotbar",
            subcategory = "Sorting Settings",
            size = 2
    )
    public static OneKeyBind autoHotbarKeyBind = new OneKeyBind(UKeyboard.KEY_H);

    @Slider(
            name = "Swap Delay (ms)",
            description = "Delay between each inventory click when sorting (higher = safer on strict anticheats).",
            category = "Auto-Hotbar",
            subcategory = "Sorting Settings",
            min = 0f,
            max = 250f,
            step = 5
    )
    public static int autoHotbarDelayMs = 40;

    @Switch(
            name = "Move Extra Items to Inventory",
            description = "Move unconfigured items and extra duplicates out of assigned hotbar slots into inventory.",
            category = "Auto-Hotbar",
            subcategory = "Sorting Settings"
    )
    public static boolean moveExtraToInventory = true;

    @Switch(
            name = "Sort Feedback Toast",
            description = "Show a toast notification when hotbar sorting completes.",
            category = "Auto-Hotbar",
            subcategory = "Sorting Settings"
    )
    public static boolean hotbarSortToast = true;

    @Dropdown(
            name = "Sword (All Tiers)",
            description = "Preferred slot for Wood/Stone/Iron/Diamond/Gold swords (highest tier kept).",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwSwordSlot = 1;

    @Dropdown(
            name = "Wool & Blocks",
            description = "Preferred slot for Wool, Endstone, Wood, Clay, Obsidian, Glass.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwBlocksSlot = 2;

    @Dropdown(
            name = "Pickaxe (All Tiers)",
            description = "Preferred slot for any pickaxe tier.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwPickaxeSlot = 3;

    @Dropdown(
            name = "Axe (All Tiers)",
            description = "Preferred slot for any axe tier.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwAxeSlot = 4;

    @Dropdown(
            name = "Shears",
            description = "Preferred slot for Shears.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwShearsSlot = 5;

    @Dropdown(
            name = "Fireball",
            description = "Preferred slot for Fireballs (Fire Charge).",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwFireballSlot = 6;

    @Dropdown(
            name = "Fishing Rod",
            description = "Preferred slot for Fishing Rod.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwRodSlot = 7;

    @Dropdown(
            name = "Golden Apple",
            description = "Preferred slot for Golden Apples.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwGappleSlot = 8;

    @Dropdown(
            name = "Ender Pearl",
            description = "Preferred slot for Ender Pearls.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwPearlSlot = 9;

    @Dropdown(
            name = "TNT",
            description = "Preferred slot for TNT.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwTntSlot = 0;

    @Dropdown(
            name = "Water Bucket",
            description = "Preferred slot for Water Bucket.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwWaterSlot = 0;

    @Dropdown(
            name = "Bow",
            description = "Preferred slot for Bow.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwBowSlot = 0;

    @Dropdown(
            name = "Bridge Egg",
            description = "Preferred slot for Bridge Eggs / Snowballs.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwBridgeEggSlot = 0;

    @Dropdown(
            name = "Potions & Milk",
            description = "Preferred slot for Potions and Magic Milk.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwPotionSlot = 0;

    @Dropdown(
            name = "Compass",
            description = "Preferred slot for Tracking Compass.",
            category = "Auto-Hotbar",
            subcategory = "BedWars Slots",
            options = {"Off", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"}
    )
    public static int bwCompassSlot = 0;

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

    public RTConfigTweaksConfig() {
        super(new Mod("RTConfig Tweaks", ModType.UTIL_QOL, SVGs.KEYSTROKE.filePath), "rtconfig_tweaks.json");
        initialize();
        addDependency("autoGgKeyBind", "autoGgEnabled");
        addDependency("autoGgMessage", "autoGgEnabled");
        addDependency("autoGgCooldownMs", "autoGgEnabled");
        addDependency("autoGgShowToast", "autoGgEnabled");
        addDependency("mentionHighlightColor", "mentionHighlightEnabled");

        String[] hotbarFields = new String[]{
                "applyClassicBwPreset", "applyRushBwPreset",
                "autoHotbarKeyBind", "autoHotbarDelayMs", "moveExtraToInventory", "hotbarSortToast",
                "bwSwordSlot", "bwBlocksSlot", "bwPickaxeSlot", "bwAxeSlot", "bwShearsSlot",
                "bwFireballSlot", "bwRodSlot", "bwGappleSlot", "bwPearlSlot", "bwTntSlot",
                "bwWaterSlot", "bwBowSlot", "bwBridgeEggSlot", "bwPotionSlot", "bwCompassSlot"
        };
        for (String f : hotbarFields) {
            hideIf(f, () -> !autoHotbarEnabled);
        }

        addDependency("screenshotCopyOnCapture", "screenshotHelperEnabled");

        INSTANCE = this;
    }

    public static RTConfigTweaksConfig getInstance() {
        return INSTANCE == null ? (INSTANCE = new RTConfigTweaksConfig()) : INSTANCE;
    }
}
