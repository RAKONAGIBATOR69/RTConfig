package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Color;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.KeyBind;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.gui.RTConfigAnimationEditorGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigLayoutGui;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.utils.Notifications;
import cc.polyfrost.oneconfig.utils.TickDelay;
import net.minecraft.client.Minecraft;

/**
 * Configuration for Animated Chat, Animated Tab, Liquid Glass / Frosted / Clear Chat & Tab Backdrops,
 * Double-Click Chat Copy, Downscaled Font Readability Fix, Numeric Tab Ping,
 * Interactive Animation Editor, and Movable/Resizable Vanilla UI Elements.
 */
public class RTConfigInterfaceConfig extends Config {
    private static RTConfigInterfaceConfig INSTANCE;

    // ==================== Animated Chat ====================
    @Button(
            name = "Edit Layout",
            description = "Open interactive Edit-HUD editor: LMB drag to move, mouse wheel to resize, RMB to reset.",
            text = "Layout Editor",
            category = "Animated Chat",
            subcategory = "Editors",
            size = 2
    )
    public void openChatLayoutShortcut() {
        openLayoutEditor();
    }

    @Button(
            name = "Animation Editor",
            description = "Open visual bar & easing-curve editor for Chat and Tab animations with live preview.",
            text = "Open Editor",
            category = "Animated Chat",
            subcategory = "Editors",
            size = 2
    )
    public void openChatAnimationStudio() {
        openAnimationStudio(0);
    }

    @Switch(
            name = "Hide Chat",
            description = "Completely hide the in-game chat box and incoming messages on screen.",
            category = "Animated Chat",
            subcategory = "Animated Chat"
    )
    public static boolean hideChat = false;

    @Switch(
            name = "Animated Chat",
            description = "Animate chat opening and incoming messages.",
            category = "Animated Chat",
            subcategory = "Animated Chat"
    )
    public static boolean animatedChat = false;

    @Slider(
            name = "Open Duration",
            description = "Duration of the chat open/close animation in milliseconds.",
            category = "Animated Chat",
            subcategory = "Animated Chat",
            min = 60f,
            max = 800f,
            step = 10
    )
    public static int chatOpenDurationMs = 200;

    @Dropdown(
            name = "Chat Easing",
            description = "Easing curve used for chat animation.",
            category = "Animated Chat",
            subcategory = "Animated Chat",
            options = {"Expo Out", "Quad Out", "Cubic Out", "Back Out", "Linear"}
    )
    public static int chatEasing = 0;

    @Dropdown(
            name = "Open Direction",
            description = "Direction the chat glides from when opening.",
            category = "Animated Chat",
            subcategory = "Animated Chat",
            options = {"From Bottom", "From Left", "From Top", "Center"}
    )
    public static int chatOpenDirection = 0;

    @Slider(
            name = "Slide Distance",
            description = "Pixel offset applied during chat open animation.",
            category = "Animated Chat",
            subcategory = "Animated Chat",
            min = 0f,
            max = 120f,
            step = 2
    )
    public static int chatSlideOffsetPx = 24;

    @Switch(
            name = "Fade Alpha",
            description = "Fade chat opacity while opening.",
            category = "Animated Chat",
            subcategory = "Animated Chat"
    )
    public static boolean chatFadeAlpha = true;

    @Switch(
            name = "Scale Pop",
            description = "Scale chat up slightly when opening.",
            category = "Animated Chat",
            subcategory = "Animated Chat"
    )
    public static boolean chatScalePop = false;

    @Slider(
            name = "Message Slide",
            description = "Duration in milliseconds for new chat messages sliding in (0 = off).",
            category = "Animated Chat",
            subcategory = "Animated Chat",
            min = 0f,
            max = 600f,
            step = 10
    )
    public static int chatLineSlideMs = 160;

    // ==================== Chat Style, Backgrounds, Copy & Font Fix ====================
    @Dropdown(
            name = "Backdrop Style",
            description = "Replace the flat gray chat box with Liquid Glass, Frosted Glass, Obsidian, Neon Accent, or Chroma RGB.",
            category = "Animated Chat",
            subcategory = "Chat Style",
            size = 2,
            options = {"Vanilla", "Clear", "Liquid Glass", "Frosted Glass", "Obsidian", "Neon", "RGB"}
    )
    public static int chatBackgroundStyle = 0;

    @Slider(
            name = "Backdrop Opacity",
            description = "Control transparency of custom Chat backdrop styles.",
            category = "Animated Chat",
            subcategory = "Chat Style",
            min = 10f,
            max = 100f,
            step = 5
    )
    public static int chatBgOpacity = 65;

    @Switch(
            name = "Double-Click Copy",
            description = "Double-click any message in open chat to copy its plain text directly to clipboard.",
            category = "Animated Chat",
            subcategory = "Chat Style"
    )
    public static boolean chatDoubleClickCopy = true;

    // ==================== Smart Chat (Terminal Autocomplete) ====================
    @Switch(
            name = "Smart Chat",
            description = "Enable terminal-style live command and player nickname autocomplete popup in chat.",
            category = "Animated Chat",
            subcategory = "Smart Chat",
            size = 2
    )
    public static boolean smartChatEnabled = true;

    @Switch(
            name = "Inline Ghost",
            description = "Show faint inline ghost text completion ahead of the cursor in chat.",
            category = "Animated Chat",
            subcategory = "Smart Chat"
    )
    public static boolean smartChatGhostText = true;

    @Switch(
            name = "Server Suggestions",
            description = "Query server-side tab complete for commands automatically while typing.",
            category = "Animated Chat",
            subcategory = "Smart Chat"
    )
    public static boolean smartChatServerSync = true;

    @Slider(
            name = "Max Hints",
            min = 4f,
            max = 12f,
            step = 1,
            description = "Maximum number of autocomplete suggestions displayed in the chat popup.",
            category = "Animated Chat",
            subcategory = "Smart Chat"
    )
    public static int smartChatMaxSuggestions = 7;
    @Switch(
            name = "Compact Spam",
            description = "Collapse repeated consecutive messages (spam/server notices) into a single line with [xN].",
            category = "Animated Chat",
            subcategory = "Chat QoL"
    )
    public static boolean compactChatDuplicates = true;

    @Switch(
            name = "Extended History",
            description = "Increase chat scrollback history from 100 to 1000 lines like modern 1.21 chat mods.",
            category = "Animated Chat",
            subcategory = "Chat QoL"
    )
    public static boolean extendedChatHistory = true;

    @Switch(
            name = "Timestamps",
            description = "Prefix incoming chat messages with subtle gray [HH:mm] timestamps.",
            category = "Animated Chat",
            subcategory = "Chat QoL"
    )
    public static boolean chatTimestamps = false;

    @Switch(
            name = "Chat Peek",
            description = "Hold a keybind to peek at full chat history without opening the text input bar.",
            category = "Animated Chat",
            subcategory = "Chat QoL"
    )
    public static boolean chatPeekEnabled = true;

    @KeyBind(
            name = "Peek Keybind",
            description = "Hold this key in-game to read chat history without locking movement or opening chat input.",
            category = "Animated Chat",
            subcategory = "Chat QoL",
            size = 2
    )
    public static OneKeyBind chatPeekKeyBind = new OneKeyBind(UKeyboard.KEY_Z);

    @Slider(
            name = "Peek Lines",
            description = "Number of chat lines displayed while holding the Chat Peek key.",
            category = "Animated Chat",
            subcategory = "Chat QoL",
            min = 8f,
            max = 30f,
            step = 1
    )
    public static int chatPeekLines = 20;

    // ==================== Animated Tab ====================
    @Button(
            name = "Tab Layout",
            description = "Open interactive Edit-HUD editor to drag or scale the Tab list cleanly.",
            text = "Layout Editor",
            category = "Animated Tab",
            subcategory = "Editors",
            size = 2
    )
    public void openTabLayoutShortcut() {
        openLayoutEditor();
    }

    @Button(
            name = "Tab Editor",
            description = "Tune Tab animation speed and smoothness on an interactive bar with live preview.",
            text = "Open Editor",
            category = "Animated Tab",
            subcategory = "Editors",
            size = 2
    )
    public void openTabAnimationStudio() {
        openAnimationStudio(1);
    }

    @Switch(
            name = "Hide Tab",
            description = "Completely suppress rendering of the player list (Tab) overlay.",
            category = "Animated Tab",
            subcategory = "Animated Tab"
    )
    public static boolean hideTab = false;

    @Switch(
            name = "Animated Tab",
            description = "Disabled by default. Enable to smoothly animate opening and closing the player list (Tab).",
            category = "Animated Tab",
            subcategory = "Animated Tab"
    )
    public static boolean animatedTab = false;

    @Slider(
            name = "Tab Duration",
            description = "Duration of Tab open and close animations in milliseconds.",
            category = "Animated Tab",
            subcategory = "Animated Tab",
            min = 60f,
            max = 800f,
            step = 10
    )
    public static int tabOpenDurationMs = 190;

    @Dropdown(
            name = "Tab Easing",
            description = "Smoothness curve used for Tab list animation.",
            category = "Animated Tab",
            subcategory = "Animated Tab",
            options = {"Expo Out", "Quad Out", "Cubic Out", "Back Out", "Linear"}
    )
    public static int tabEasing = 0;

    @Dropdown(
            name = "Tab Direction",
            description = "Direction the player list slides from when opening.",
            category = "Animated Tab",
            subcategory = "Animated Tab",
            options = {"From Top", "From Bottom", "Center", "From Left"}
    )
    public static int tabOpenDirection = 0;

    @Slider(
            name = "Tab Distance",
            description = "Pixel offset applied when animating the Tab list.",
            category = "Animated Tab",
            subcategory = "Animated Tab",
            min = 0f,
            max = 120f,
            step = 2
    )
    public static int tabSlideOffsetPx = 22;

    @Switch(
            name = "Fade Tab",
            description = "Smoothly fade Tab list opacity during open/close animations.",
            category = "Animated Tab",
            subcategory = "Animated Tab"
    )
    public static boolean tabFadeAlpha = true;

    @Switch(
            name = "Tab Pop",
            description = "Add subtle scale zoom when opening and closing Tab.",
            category = "Animated Tab",
            subcategory = "Animated Tab"
    )
    public static boolean tabScalePop = true;

    @Dropdown(
            name = "Tab Backdrop",
            description = "Replace the vanilla Tab box with Liquid Glass, Frosted Glass, Obsidian, Neon Accent, or Chroma RGB.",
            category = "Animated Tab",
            subcategory = "Tab Style",
            size = 2,
            options = {"Vanilla", "Clear", "Liquid Glass", "Frosted Glass", "Obsidian", "Neon", "RGB"}
    )
    public static int tabBackgroundStyle = 0;

    @Slider(
            name = "Tab Opacity",
            description = "Control transparency of custom Tab backdrop styles.",
            category = "Animated Tab",
            subcategory = "Tab Style",
            min = 10f,
            max = 100f,
            step = 5
    )
    public static int tabBgOpacity = 70;

    @Switch(
            name = "Custom Bg",
            description = "Add or tint the Tab list backdrop with any custom RGBA color.",
            category = "Animated Tab",
            subcategory = "Tab Style"
    )
    public static boolean tabCustomBgColorEnabled = false;

    @Color(
            name = "Bg Color",
            description = "Custom RGBA background color applied to the Tab player list.",
            category = "Animated Tab",
            subcategory = "Tab Style",
            allowAlpha = true
    )
    public static OneColor tabCustomBgColor = new OneColor(16, 12, 18, 175);

    @Switch(
            name = "Custom Text",
            description = "Override default Tab player name & header text color.",
            category = "Animated Tab",
            subcategory = "Tab Style"
    )
    public static boolean tabTextColorEnabled = false;

    @Color(
            name = "Text Color",
            description = "Text color applied to Tab player names when Custom Text is enabled.",
            category = "Animated Tab",
            subcategory = "Tab Style",
            allowAlpha = true
    )
    public static OneColor tabTextColor = new OneColor(255, 255, 255, 255);

    @Dropdown(
            name = "Font Outline",
            description = "Choose text edge style for Tab names: None, Shadow, 4-Way Outline, or Neon Glow.",
            category = "Animated Tab",
            subcategory = "Tab Style",
            options = {"Vanilla Shadow", "No Shadow", "4-Way Outline", "Neon Glow"}
    )
    public static int tabFontOutlineMode = 0;

    @Color(
            name = "Outline Color",
            description = "Color of the 4-way outline or glow around Tab text.",
            category = "Animated Tab",
            subcategory = "Tab Style",
            allowAlpha = true
    )
    public static OneColor tabFontOutlineColor = new OneColor(12, 10, 14, 220);

    // ==================== Tab Numeric Ping ====================
    @Switch(
            name = "Numeric Ping",
            description = "Display exact ping in ms next to players instead of signal bars.",
            category = "Tab Ping",
            subcategory = "Tab Ping"
    )
    public static boolean tabNumericPing = true;

    @Switch(
            name = "Color-Code Ping",
            description = "Color player ping text by latency (green/yellow/orange/red).",
            category = "Tab Ping",
            subcategory = "Tab Ping"
    )
    public static boolean tabColorPing = true;

    @Switch(
            name = "Ping Shadow",
            description = "Render drop shadow on numeric Tab ping values.",
            category = "Tab Ping",
            subcategory = "Tab Ping"
    )
    public static boolean tabPingShadow = true;

    @Switch(
            name = "Self Ping",
            description = "Draw a compact latency badge with your own ping above the Tab list.",
            category = "Tab Ping",
            subcategory = "Tab Ping"
    )
    public static boolean tabShowSelfPing = true;

    // ==================== Custom Scoreboard ====================
    @Switch(
            name = "Custom Scoreboard",
            description = "Restyle the sidebar scoreboard with a custom background and cleaner formatting.",
            category = "Scoreboard",
            subcategory = "Scoreboard Style"
    )
    public static boolean scoreboardCustomEnabled = false;

    @Dropdown(
            name = "Scoreboard Bg",
            description = "Apply Clean Transparent, Liquid Glass, Frosted Glass, Obsidian, Neon, or Chroma RGB to the sidebar.",
            category = "Scoreboard",
            subcategory = "Scoreboard Style",
            options = {"Vanilla", "Clear", "Liquid Glass", "Frosted Glass", "Obsidian", "Neon", "RGB"}
    )
    public static int scoreboardBgStyle = 4;

    @Slider(
            name = "Scoreboard Opacity",
            description = "Adjust backdrop intensity for custom scoreboard styles.",
            category = "Scoreboard",
            subcategory = "Scoreboard Style",
            min = 10f,
            max = 100f,
            step = 5
    )
    public static int scoreboardBgOpacity = 75;

    @Switch(
            name = "Hide Numbers",
            description = "Remove the red score column along the right edge of the scoreboard.",
            category = "Scoreboard",
            subcategory = "Scoreboard Style"
    )
    public static boolean scoreboardHideRedNumbers = true;

    @Switch(
            name = "Text Shadow",
            description = "Render crisp drop shadow behind sidebar lines.",
            category = "Scoreboard",
            subcategory = "Scoreboard Style"
    )
    public static boolean scoreboardTextShadow = true;

    @Switch(
            name = "Accent Bar",
            description = "Highlight the top edge of the scoreboard with your theme accent bar.",
            category = "Scoreboard",
            subcategory = "Scoreboard Style",
            size = 2
    )
    public static boolean scoreboardAccentHeader = true;

    // ==================== Hotbar & HUD Bars ====================
    @Dropdown(
            name = "Hotbar Style",
            description = "Customize hotbar backdrop preset.",
            category = "Hotbar & Bars",
            subcategory = "Hotbar",
            size = 2,
            options = {"Vanilla", "Theme", "Liquid Glass", "Frosted Glass", "Obsidian", "Neon", "Clear", "RGB"}
    )
    public static int hotbarStyle = 0;

    @Slider(
            name = "Hotbar Opacity",
            description = "Background opacity for custom hotbar styles.",
            category = "Hotbar & Bars",
            subcategory = "Hotbar",
            min = 10f,
            max = 100f,
            step = 5
    )
    public static int hotbarBgOpacity = 75;

    @Slider(
            name = "Hotbar Radius",
            description = "Corner rounding radius for the custom hotbar.",
            category = "Hotbar & Bars",
            subcategory = "Hotbar",
            min = 0f,
            max = 10f
    )
    public static float hotbarCornerRadius = 4.0f;

    @Switch(
            name = "Slot Glow",
            description = "Add smooth glow and sliding highlight on the selected hotbar slot.",
            category = "Hotbar & Bars",
            subcategory = "Hotbar",
            size = 2
    )
    public static boolean hotbarSlotGlow = true;

    @Dropdown(
            name = "Hearts Theme",
            description = "Visual style for health and absorption hearts.",
            category = "Hotbar & Bars",
            subcategory = "HUD Bars",
            options = {"Vanilla", "Terrarian", "Amethyst", "Glass"}
    )
    public static int heartsTheme = 0;

    @Dropdown(
            name = "Food Theme",
            description = "Visual style for the hunger / food bar.",
            category = "Hotbar & Bars",
            subcategory = "HUD Bars",
            options = {"Vanilla", "Terrarian", "Amethyst", "Glass"}
    )
    public static int foodTheme = 0;

    @Dropdown(
            name = "XP Theme",
            description = "Visual style for the experience bar.",
            category = "Hotbar & Bars",
            subcategory = "HUD Bars",
            size = 2,
            options = {"Vanilla", "Terrarian", "Amethyst", "Glass"}
    )
    public static int xpBarTheme = 0;

    // ==================== Global Minecraft Font (Vanilla / Serif / Sharp / Clean) ====================
    public static boolean customGameFontEnabled = false;

    @Dropdown(
            name = "Global Font Mode",
            description = "Apply Vanilla or a modern font (Serif, Sharp, Clean) across Minecraft and RTConfig menus.",
            category = "Minecraft Font",
            subcategory = "Global Typography",
            options = {"Vanilla", "Serif", "Sharp", "Clean"}
    )
    public static int gameFontEngine = 0;

    @Switch(
            name = "Apply to Menus & HUD",
            description = "Also apply your selected font style across OneConfig menus and HUD modules.",
            category = "Minecraft Font",
            subcategory = "Global Typography"
    )
    public static boolean applyGlobalFontToUi = true;

    @Dropdown(
            name = "Font Clarity",
            description = "Eliminate blurry or jagged Cyrillic and Latin glyphs when downscaling Chat or Tab below 1.0x.",
            category = "Minecraft Font",
            subcategory = "Global Typography",
            options = {"Auto Smooth", "Smooth GL", "Vanilla"}
    )
    public static int chatTabFontMode = 0;

    // ==================== Vanilla HUD Layout ====================
    @Switch(
            name = "Hide HUD",
            description = "Temporarily hide all HUD modules in-game without affecting the HUD editor.",
            category = "HUD Layout",
            subcategory = "Layout Editor",
            size = 2
    )
    public static boolean hideHud = false;

    @Button(
            name = "Layout Editor",
            description = "Open interactive Edit-HUD editor to drag (LMB) and resize (Mouse Wheel) Chat, Tab, F3, Scoreboard, BossBar, and Hotbar.",
            text = "Open Editor",
            category = "HUD Layout",
            subcategory = "Layout Editor",
            size = 2
    )
    public void openLayoutEditor() {
        new TickDelay(() -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null) {
                mc.displayGuiScreen(new RTConfigLayoutGui(OneConfigGui.create()));
            }
        }, 1);
    }

    @Button(
            name = "Reset Positions",
            description = "Restore default vanilla positions and 1.0x scales for all vanilla elements.",
            text = "Reset All",
            category = "HUD Layout",
            subcategory = "Layout Editor",
            size = 2
    )
    public void resetLayoutButton() {
        resetAllLayouts();
        save();
        Notifications.INSTANCE.send(
                RTConfigI18n.isRussian() ? "Позиции сброшены" : "Layout Reset",
                RTConfigI18n.isRussian() ? "Координаты и масштаб элементов восстановлены." : "All vanilla UI positions and scales reset to defaults."
        );
    }

    @Switch(
            name = "Safe Zone",
            description = "Keep dragged HUD elements inside screen-edge margins in Edit HUD.",
            category = "HUD Layout",
            subcategory = "Safe Zone"
    )
    public static boolean hudSafeZoneEnabled = true;

    @Slider(
            name = "Safe Margin",
            description = "Margin in pixels kept away from screen borders when dragging HUDs.",
            category = "HUD Layout",
            subcategory = "Safe Zone",
            min = 4f,
            max = 32f,
            step = 2
    )
    public static int hudSafeZoneMargin = 10;

    // Chat Layout
    @Slider(name = "Chat X", category = "HUD Layout", subcategory = "Chat Layout", min = -400f, max = 600f, step = 1)
    public static float chatOffsetX = 0f;
    @Slider(name = "Chat Y", category = "HUD Layout", subcategory = "Chat Layout", min = -400f, max = 300f, step = 1)
    public static float chatOffsetY = 0f;
    @Slider(name = "Chat Scale", category = "HUD Layout", subcategory = "Chat Layout", min = 0.4f, max = 2.0f)
    public static float chatScale = 1.0f;

    // Tab Layout
    @Slider(name = "Tab X", category = "HUD Layout", subcategory = "Tab Layout", min = -500f, max = 500f, step = 1)
    public static float tabOffsetX = 0f;
    @Slider(name = "Tab Y", category = "HUD Layout", subcategory = "Tab Layout", min = -200f, max = 400f, step = 1)
    public static float tabOffsetY = 0f;
    @Slider(name = "Tab Scale", category = "HUD Layout", subcategory = "Tab Layout", min = 0.4f, max = 2.0f)
    public static float tabScale = 1.0f;

    // F3 Layout
    @Slider(name = "F3 X", category = "HUD Layout", subcategory = "F3 Layout", min = -300f, max = 500f, step = 1)
    public static float f3OffsetX = 0f;
    @Slider(name = "F3 Y", category = "HUD Layout", subcategory = "F3 Layout", min = -200f, max = 400f, step = 1)
    public static float f3OffsetY = 0f;
    @Slider(name = "F3 Scale", category = "HUD Layout", subcategory = "F3 Layout", min = 0.4f, max = 1.8f)
    public static float f3Scale = 1.0f;

    // Scoreboard Layout
    @Slider(name = "Scoreboard X", category = "HUD Layout", subcategory = "Scoreboard Layout", min = -600f, max = 300f, step = 1)
    public static float scoreboardOffsetX = 0f;
    @Slider(name = "Scoreboard Y", category = "HUD Layout", subcategory = "Scoreboard Layout", min = -300f, max = 300f, step = 1)
    public static float scoreboardOffsetY = 0f;
    @Slider(name = "Scoreboard Scale", category = "HUD Layout", subcategory = "Scoreboard Layout", min = 0.4f, max = 2.0f)
    public static float scoreboardScale = 1.0f;

    // BossBar Layout
    @Slider(name = "BossBar X", category = "HUD Layout", subcategory = "BossBar Layout", min = -500f, max = 500f, step = 1)
    public static float bossBarOffsetX = 0f;
    @Slider(name = "BossBar Y", category = "HUD Layout", subcategory = "BossBar Layout", min = -100f, max = 400f, step = 1)
    public static float bossBarOffsetY = 0f;
    @Slider(name = "BossBar Scale", category = "HUD Layout", subcategory = "BossBar Layout", min = 0.4f, max = 2.0f)
    public static float bossBarScale = 1.0f;

    // Hotbar Layout
    @Slider(name = "Hotbar X", category = "HUD Layout", subcategory = "Hotbar Layout", min = -500f, max = 500f, step = 1)
    public static float hotbarOffsetX = 0f;
    @Slider(name = "Hotbar Y", category = "HUD Layout", subcategory = "Hotbar Layout", min = -400f, max = 150f, step = 1)
    public static float hotbarOffsetY = 0f;
    @Slider(name = "Hotbar Scale", category = "HUD Layout", subcategory = "Hotbar Layout", min = 0.4f, max = 2.0f)
    public static float hotbarScale = 1.0f;

    public RTConfigInterfaceConfig() {
        super(new Mod("Interface", ModType.HUD, SVGs.LAYOUT_ALT.filePath), "rtconfig_interface.json");
        initialize();
        addDependency("chatOpenDurationMs", "animatedChat");
        addDependency("chatEasing", "animatedChat");
        addDependency("chatOpenDirection", "animatedChat");
        addDependency("chatSlideOffsetPx", "animatedChat");
        addDependency("chatFadeAlpha", "animatedChat");
        addDependency("chatScalePop", "animatedChat");
        addDependency("chatLineSlideMs", "animatedChat");
        addDependency("chatBgOpacity", () -> chatBackgroundStyle >= 2);
        addDependency("chatPeekKeyBind", "chatPeekEnabled");
        addDependency("chatPeekLines", "chatPeekEnabled");
        addDependency("smartChatGhostText", "smartChatEnabled");
        addDependency("smartChatServerSync", "smartChatEnabled");
        addDependency("smartChatMaxSuggestions", "smartChatEnabled");

        addDependency("tabOpenDurationMs", "animatedTab");
        addDependency("tabEasing", "animatedTab");
        addDependency("tabOpenDirection", "animatedTab");
        addDependency("tabSlideOffsetPx", "animatedTab");
        addDependency("tabFadeAlpha", "animatedTab");
        addDependency("tabScalePop", "animatedTab");
        addDependency("tabBgOpacity", () -> tabBackgroundStyle >= 2 && !tabCustomBgColorEnabled);
        addDependency("tabCustomBgColor", "tabCustomBgColorEnabled");
        addDependency("tabTextColor", "tabTextColorEnabled");
        addDependency("tabFontOutlineColor", () -> tabFontOutlineMode >= 2);

        addDependency("tabColorPing", "tabNumericPing");
        addDependency("tabPingShadow", "tabNumericPing");

        addDependency("scoreboardBgStyle", "scoreboardCustomEnabled");
        addDependency("scoreboardBgOpacity", () -> scoreboardCustomEnabled && scoreboardBgStyle >= 2);
        addDependency("scoreboardHideRedNumbers", "scoreboardCustomEnabled");
        addDependency("scoreboardTextShadow", "scoreboardCustomEnabled");
        addDependency("hotbarBgOpacity", () -> hotbarStyle > 0 && hotbarStyle != 6);
        addDependency("hotbarCornerRadius", () -> hotbarStyle > 0);
        addDependency("hotbarSlotGlow", () -> hotbarStyle > 0);
        addDependency("hudSafeZoneMargin", "hudSafeZoneEnabled");

        if (gameFontEngine == 4) {
            gameFontEngine = 3;
        } else if (gameFontEngine < 0 || gameFontEngine > 3) {
            gameFontEngine = 3;
        }
        if (gameFontEngine == 0 && customGameFontEnabled) {
            gameFontEngine = 3;
        }
        customGameFontEnabled = (gameFontEngine != 0);
        addDependency("applyGlobalFontToUi", () -> gameFontEngine > 0);

        INSTANCE = this;
        addListener("enabled", RTConfigInterfaceConfig::syncThemeFontState);
        addListener("gameFontEngine", () -> {
            customGameFontEnabled = (gameFontEngine != 0);
            syncThemeFontState();
        });
        addListener("applyGlobalFontToUi", RTConfigInterfaceConfig::syncThemeFontState);
        syncThemeFontState();
    }

    public static void syncThemeFontState() {
        RTConfigTheme.setGlobalFont(getActiveFontEngine(), applyGlobalFontToUi);
    }

    public static int getActiveFontEngine() {
        RTConfigInterfaceConfig cfg = getInstance();
        if (!cfg.enabled) return 0;
        if (gameFontEngine == 0 && customGameFontEnabled) {
            return 3;
        }
        return Math.max(0, Math.min(3, gameFontEngine));
    }

    private void openAnimationStudio(int initialTab) {
        new TickDelay(() -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null) {
                mc.displayGuiScreen(new RTConfigAnimationEditorGui(OneConfigGui.create(), initialTab));
            }
        }, 1);
    }

    public static int getEffectiveChatHistoryLimit() {
        RTConfigInterfaceConfig cfg = getInstance();
        return (cfg.enabled && extendedChatHistory) ? 1000 : 100;
    }

    public static void resetAllLayouts() {
        chatOffsetX = 0f;
        chatOffsetY = 0f;
        chatScale = 1.0f;

        tabOffsetX = 0f;
        tabOffsetY = 0f;
        tabScale = 1.0f;

        f3OffsetX = 0f;
        f3OffsetY = 0f;
        f3Scale = 1.0f;

        scoreboardOffsetX = 0f;
        scoreboardOffsetY = 0f;
        scoreboardScale = 1.0f;

        bossBarOffsetX = 0f;
        bossBarOffsetY = 0f;
        bossBarScale = 1.0f;

        hotbarOffsetX = 0f;
        hotbarOffsetY = 0f;
        hotbarScale = 1.0f;
    }

    public static RTConfigInterfaceConfig getInstance() {
        return INSTANCE == null ? (INSTANCE = new RTConfigInterfaceConfig()) : INSTANCE;
    }
}
