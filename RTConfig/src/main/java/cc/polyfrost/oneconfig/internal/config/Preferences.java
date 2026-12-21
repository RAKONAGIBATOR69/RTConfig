/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 *   OneConfig is licensed under the terms of version 3 of the GNU Lesser
 * General Public License as published by the Free Software Foundation, AND
 * under the Additional Terms Applicable to OneConfig, as published by Polyfrost,
 * either version 1.0 of the Additional Terms, or (at your option) any later
 * version.
 *
 *   This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 * License.  If not, see <https://www.gnu.org/licenses/>. You should
 * have also received a copy of the Additional Terms Applicable
 * to OneConfig, as published by Polyfrost. If not, see
 * <https://polyfrost.cc/legal/oneconfig/additional-terms>
 */

package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.Exclude;
import cc.polyfrost.oneconfig.config.annotations.KeyBind;
import cc.polyfrost.oneconfig.config.annotations.Number;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.gui.BlurHandler;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.utils.TickDelay;

public class Preferences extends InternalConfig {

    @Dropdown(
            name = "Language",
            category = "Behavior",
            subcategory = "GUI Settings",
            description = "Choose the interface language for RTConfig menus (English or Russian)",
            options = {"English", "Русский"},
            size = 2
    )
    public static int language = 0;

    @KeyBind(
            name = "RTConfig Keybind",
            subcategory = "GUI Settings",
            description = "Choose what key opens the RTConfig UI",
            size = 2
    )
    public static OneKeyBind oneConfigKeyBind = new OneKeyBind(UKeyboard.KEY_RSHIFT);

    @Dropdown(
            name = "Menu Design",
            category = "Behavior",
            subcategory = "GUI Settings",
            description = "Choose menu version (Old, Normal, New)",
            options = {"Old", "Normal", "New"},
            size = 2
    )
    public static int menuDesignVersion = 2;

    @Switch(
            name = "New Menu",
            category = "Behavior",
            subcategory = "GUI Settings",
            description = "Switch between the new menu (HUD / Visual / Misc) and the old Mods list"
    )
    public static boolean useNewMenuHud = true;

    @Switch(
            name = "Enable Blur",
            subcategory = "GUI Settings"
    )
    public static boolean enableBlur = true;

    @Switch(
            name = "Custom Scale",
            subcategory = "GUI Settings",
            size = 2
    )
    public static boolean enableCustomScale = false;

    @Slider(
            name = "GUI Scale",
            subcategory = "GUI Settings",
            min = 0.5f,
            max = 2f
    )
    public static float customScale = 1f;

    @Switch(
            name = "UI Sounds",
            category = "Behavior",
            subcategory = "GUI Settings",
            description = "Play click and toggle sounds in RTConfig menus.",
            size = 2
    )
    public static boolean uiSoundFeedback = true;

    @Slider(
            name = "Sound Volume",
            category = "Behavior",
            subcategory = "GUI Settings",
            description = "Volume for RTConfig UI sounds.",
            min = 10f,
            max = 100f
    )
    public static int uiSoundVolume = 45;

    @Switch(
            name = "Menu Background",
            subcategory = "Custom Background",
            description = "Render a custom static image or animated GIF as the RTConfig menu background",
            size = 2
    )
    public static boolean customConfigBgEnabled = false;

    public static String customConfigBgPath = "";

    @Slider(
            name = "Image Opacity",
            subcategory = "Custom Background",
            description = "Visibility of the custom image or animated GIF inside the config window",
            min = 10f,
            max = 100f
    )
    public static int customConfigBgOpacity = 45;

    @Button(
            name = "Select Image",
            subcategory = "Custom Background",
            description = "Choose an image or animated GIF file for your RTConfig background",
            text = "Browse..."
    )
    public void pickCustomBackground() {
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        if (bridge == null) return;
        bridge.pickFileAsync("Select RTConfig Background (PNG, JPG, GIF)", new String[]{"png", "jpg", "jpeg", "gif", "bmp", "tga"}, chosen -> {
            if (chosen == null) return;
            String p = chosen.trim();
            if ((p.startsWith("\"") && p.endsWith("\"")) || (p.startsWith("'") && p.endsWith("'"))) {
                p = p.substring(1, p.length() - 1).trim();
            }
            if (p.startsWith("file:///")) {
                p = p.substring("file:///".length());
            }
            if (!p.isEmpty() && new java.io.File(p).isFile()) {
                customConfigBgPath = new java.io.File(p).getAbsolutePath();
                customConfigBgEnabled = true;
                AssetHelper.INSTANCE.invalidateDynamicImage("rtconfig_gui_bg");
                save();
                bridge.showToast("RTConfig Background", customConfigBgPath);
            }
        });
    }

    @Button(
            name = "Clear Background",
            subcategory = "Custom Background",
            description = "Reset RTConfig background back to the solid theme color",
            text = "Clear"
    )
    public void clearCustomBackground() {
        customConfigBgPath = "";
        customConfigBgEnabled = false;
        AssetHelper.INSTANCE.invalidateDynamicImage("rtconfig_gui_bg");
        save();
    }

    @Switch(
            name = "Particles",
            subcategory = "Custom Background",
            description = "Show floating particles inside RTConfig menus."
    )
    public static boolean configParticlesEnabled = true;

    @Dropdown(
            name = "Particle Style",
            subcategory = "Custom Background",
            description = "Choose floating particle style inside RTConfig menus.",
            options = {"Theme", "Sparkles", "Embers", "Frost", "Fireflies", "RGB"}
    )
    public static int configParticleStyle = 0;

    @Dropdown(
            name = "Opening Behavior",
            category = "Behavior",
            subcategory = "GUI Settings",
            description = "Choose which page will show when you open RTConfig",
            options = {
                    "Mods",
                    "Preferences",
                    "Previous page",
                    "Smart reset"
            },
            size = 2
    )
    public static int openingBehavior = 3;

    @Switch(
            name = "Open Transition",
            category = "Behavior",
            subcategory = "GUI Settings",
            description = "Whether or not to show the page switch animation when opening RTConfig",
            size = 2
    )
    public static boolean showPageAnimationOnOpen = false;

    @Slider(
            name = "Reset Delay",
            category = "Behavior",
            subcategory = "GUI Settings",
            description = "How much time (in seconds) before opening back to the \"Mods\" page",
            min = 5,
            max = 60
    )
    public static int timeUntilReset = 15;

    @Number(
            name = "Search Distance",
            min = 0,
            max = 10,
            category = "Behavior",
            subcategory = "Search",
            description = "The maximum Levenshtein distance to search for similar config names",
            size = 2
    )
    public static int searchDistance = 2;

    @Switch(
            name = "Opening Animation",
            description = "Plays an animation when opening the GUI",
            category = "Animations",
            subcategory = "Global"
    )
    public static boolean guiOpenAnimation = true;

    @Switch(
            name = "Closing Animation",
            description = "Plays an animation when closing the GUI",
            category = "Animations",
            subcategory = "Global"
    )
    public static boolean guiClosingAnimation = true;

    @Slider(
            name = "Opening Time",
            description = "The duration of the opening and closing animations, in seconds",
            category = "Animations",
            subcategory = "Global",
            min = 0.05f,
            max = 2f
    )
    public static float animationTime = 0.6f;

    @Dropdown(
            name = "Opening Type",
            description = "The type of opening/closing animation to use",
            category = "Animations",
            subcategory = "Global",
            options = {"Light", "Full"}
    )
    public static int animationType = 0;

    @Switch(
            name = "Page Animations",
            description = "Enables or disables the page switch animation",
            category = "Animations",
            subcategory = "Pages"
    )
    public static boolean showPageAnimations = true;

    @Slider(
            name = "Page Duration",
            description = "The duration of the page switch animation, in seconds",
            category = "Animations",
            subcategory = "Pages",
            min = 0.1f,
            max = .6f
    )
    public static float pageAnimationDuration = .3f;

    @Switch(
            name = "Switch Bounce",
            description = "Enables or disables the bounce animation on toggle switches",
            category = "Animations",
            subcategory = "Toggles"
    )
    public static boolean toggleSwitchBounce = true;

    @Slider(
            name = "Slider Response",
            description = "The time it takes for the slider tracker to move, in milliseconds",
            category = "Animations",
            subcategory = "Sliders",
            min = 0f,
            max = 100f
    )
    public static float trackerResponseDuration = 15;

    @Switch(
            name = "Auto Update",
            description = "Automatically check for updates when the game starts"
    )
    public static boolean autoUpdate = false;

    @Dropdown(
            name = "Release Channel",
            options = {"Releases", "Pre-Releases"}
    )
    public static int updateChannel = 0;

    @Switch(
            name = "Debug Mode",
            size = 2
    )
    public static boolean DEBUG = false;

    @Button(
            name = "Welcome Popup",
            description = "Shows the first launch message again",
            text = "Show",
            size = 2
    )
    public void showFirstLaunchMessage() {
        firstLaunch = true;
        oneconfigOpened = false;
        save();
    }

    public static boolean firstLaunch = true;
    public static transient boolean oneconfigOpened = false;

    @Exclude
    private static Preferences INSTANCE;

    public Preferences() {
        super("Preferences", "Preferences.json");
        OneConfigConfig.getInstance();
        autoUpdate = OneConfigConfig.autoUpdate;
        updateChannel = OneConfigConfig.updateChannel;
        initialize();
        syncUpdateSettings();
        addListener("enableBlur", () -> BlurHandler.INSTANCE.reloadBlur(Platform.getGuiPlatform().getCurrentScreen()));
        addListener("language", this::save);
        addListener("menuDesignVersion", () -> {
            menuDesignVersion = Math.max(0, Math.min(2, menuDesignVersion));
            boolean nextNew = menuDesignVersion != 0;
            if (useNewMenuHud != nextNew) {
                useNewMenuHud = nextNew;
            }
            save();
        });
        addListener("useNewMenuHud", () -> {
            if (!useNewMenuHud && menuDesignVersion != 0) {
                menuDesignVersion = 0;
            } else if (useNewMenuHud && menuDesignVersion == 0) {
                menuDesignVersion = 2;
            }
            save();
        });
        registerKeyBind(oneConfigKeyBind, () -> new TickDelay(() -> Platform.getGuiPlatform().setCurrentScreen(OneConfigGui.create()), 1));
        addListener("autoUpdate", Preferences::syncUpdateSettings);
        addListener("updateChannel", Preferences::syncUpdateSettings);
        addListener("animationType", () -> {
            if (Preferences.guiOpenAnimation) {
                // Force reset the animation
                OneConfigGui.INSTANCE.isClosed = true;
            }
        });
        addDependency("guiClosingAnimation", "guiOpenAnimation");
        addDependency("timeUntilReset", "Smart Opening Behavior", () -> openingBehavior == 3);
        addDependency("pageAnimationDuration", "showPageAnimations");
        addDependency("customConfigBgOpacity", "customConfigBgEnabled");
        addDependency("configParticleStyle", "configParticlesEnabled");
        addDependency("uiSoundVolume", "uiSoundFeedback");
        if (menuDesignVersion < 0 || menuDesignVersion > 2) {
            menuDesignVersion = useNewMenuHud ? 2 : 0;
        }
        useNewMenuHud = menuDesignVersion != 0;
        INSTANCE = this;
    }

    public static void setMenuDesignVersion(int version) {
        int clamped = Math.max(0, Math.min(2, version));
        boolean changed = (menuDesignVersion != clamped) || (useNewMenuHud != (clamped != 0));
        menuDesignVersion = clamped;
        useNewMenuHud = clamped != 0;
        getInstance().save();
        if (changed && OneConfigGui.INSTANCE != null) {
            OneConfigGui.INSTANCE.onHudStyleToggled();
        }
    }

    public static boolean isGlassMenu() {
        return menuDesignVersion == 2;
    }

    public static boolean isClassicMenu() {
        return menuDesignVersion == 0;
    }

    private static void syncUpdateSettings() {
        if (OneConfigConfig.autoUpdate == autoUpdate && OneConfigConfig.updateChannel == updateChannel) return;
        OneConfigConfig.autoUpdate = autoUpdate;
        OneConfigConfig.updateChannel = updateChannel;
        OneConfigConfig.getInstance().save();
    }

    public static Preferences getInstance() {
        return INSTANCE == null ? (INSTANCE = new Preferences()) : INSTANCE;
    }
}
