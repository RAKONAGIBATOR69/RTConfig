package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Color;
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
 */
public class RTConfigTweaksConfig extends Config {
    private static RTConfigTweaksConfig INSTANCE;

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

    public RTConfigTweaksConfig() {
        super(new Mod("RTConfig Tweaks", ModType.UTIL_QOL, SVGs.KEYSTROKE.filePath), "rtconfig_tweaks.json");
        initialize();
        addDependency("autoGgKeyBind", "autoGgEnabled");
        addDependency("autoGgMessage", "autoGgEnabled");
        addDependency("autoGgCooldownMs", "autoGgEnabled");
        addDependency("autoGgShowToast", "autoGgEnabled");
        addDependency("mentionHighlightColor", "mentionHighlightEnabled");

        addDependency("screenshotCopyOnCapture", "screenshotHelperEnabled");

        INSTANCE = this;
    }

    public static RTConfigTweaksConfig getInstance() {
        return INSTANCE == null ? (INSTANCE = new RTConfigTweaksConfig()) : INSTANCE;
    }
}
