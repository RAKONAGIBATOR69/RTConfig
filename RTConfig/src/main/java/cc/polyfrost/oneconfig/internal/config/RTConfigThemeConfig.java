package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.annotations.Exclude;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.internal.config.core.ConfigCore;
import cc.polyfrost.oneconfig.internal.config.profiles.Profiles;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Persists the user's selected UI theme preset, custom palette overrides,
 * and unified button styling per profile in OneConfig/profiles/<profile>/RTConfigTheme.json
 * (with automatic migration from legacy global OneConfig/RTConfigTheme.json).
 */
public class RTConfigThemeConfig extends InternalConfig {
    public static int presetIndex = 1;
    public static int menuOpacityPct = 80; // 25..100 %

    public static OneColor accentColor = new OneColor(RTConfigTheme.PRESETS[1].accent);
    public static OneColor backgroundColor = new OneColor(RTConfigTheme.PRESETS[1].background);
    public static OneColor sidebarColor = new OneColor(RTConfigTheme.PRESETS[1].sidebar);
    public static OneColor surfaceColor = new OneColor(RTConfigTheme.PRESETS[1].surface);
    public static OneColor borderColor = new OneColor(RTConfigTheme.PRESETS[1].border);
    public static OneColor textColor = new OneColor(RTConfigTheme.PRESETS[1].text);

    // Unified Minimalist Button Settings
    public static boolean buttonSingleColor = false;
    public static OneColor buttonColor = new OneColor(244, 246, 250, 225);
    public static int buttonResolution = 1; // 0 = Compact, 1 = Standard, 2 = Wide
    public static int buttonRadiusPx = 10; // 0..14 px corner radius (default 10 = sleek rounded pill)
    public static int buttonGlowStyle = 1; // 0 = Enchant, 1 = Soft, 2 = None

    @Exclude
    private static RTConfigThemeConfig INSTANCE;

    private transient String defaultThemeSnapshot;

    public RTConfigThemeConfig() {
        super("UI Theme", "RTConfigTheme.json");
        initialize();
        INSTANCE = this;
        syncToTheme();
    }

    public static RTConfigThemeConfig getInstance() {
        return INSTANCE == null ? (INSTANCE = new RTConfigThemeConfig()) : INSTANCE;
    }

    public static void reloadForActiveProfile() {
        RTConfigThemeConfig cfg = getInstance();
        cfg.reInitialize();
        syncToTheme();
    }

    @Override
    public void initialize() {
        try {
            defaultThemeSnapshot = gson.toJson(this);
        } catch (Exception ignored) {
        }
        Path profilePath = Profiles.getProfileFile(configFile).toPath();
        Path legacyGlobal = RTConfigDirs.file(configFile).toPath();
        if (Files.isRegularFile(profilePath)) {
            loadFromPath(profilePath);
        } else if (Files.isRegularFile(legacyGlobal)) {
            loadFromPath(legacyGlobal);
            save();
        } else {
            save();
        }
        generateOptionList(this, mod.defaultPage, mod, false);
        mod.config = this;
    }

    @Override
    public void reInitialize() {
        if (defaultThemeSnapshot != null && !defaultThemeSnapshot.isEmpty()) {
            try {
                gson.fromJson(defaultThemeSnapshot, this.getClass());
            } catch (Exception ignored) {
            }
        }
        Path profilePath = Profiles.getProfileFile(configFile).toPath();
        if (Files.isRegularFile(profilePath)) {
            loadFromPath(profilePath);
        } else {
            save();
        }
    }

    @Override
    public void save() {
        synchronized (ConfigCore.SAVE_LOCK) {
            try {
                Path profilePath = Profiles.getProfileFile(configFile).toPath();
                writeAtomicUtf8(profilePath, gson.toJson(this));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @Override
    public void load() {
        loadFromPath(Profiles.getProfileFile(configFile).toPath());
    }

    private void loadFromPath(Path path) {
        synchronized (ConfigCore.SAVE_LOCK) {
            if (path == null || !Files.isRegularFile(path)) return;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(Files.newInputStream(path), StandardCharsets.UTF_8))) {
                gson.fromJson(reader, this.getClass());
            } catch (Exception e) {
                e.printStackTrace();
                File file = path.toFile();
                file.renameTo(new File(file.getParentFile(), file.getName() + ".corrupted"));
            }
        }
    }

    public static void applyPreset(int index) {
        if (index < 0 || index >= RTConfigTheme.PRESETS.length) index = 0;
        RTConfigTheme.ThemePreset p = RTConfigTheme.PRESETS[index];
        presetIndex = index;
        accentColor = new OneColor(p.accent);
        backgroundColor = new OneColor(p.background);
        sidebarColor = new OneColor(p.sidebar);
        surfaceColor = new OneColor(p.surface);
        borderColor = new OneColor(p.border);
        textColor = new OneColor(p.text);
        buttonColor = (index == RTConfigTheme.PRESET_TRANSPARENT)
                ? new OneColor(255, 255, 255, 56)
                : new OneColor((p.accent & 0x00FFFFFF) | (225 << 24));
        syncToTheme();
        getInstance().save();
    }

    public static void syncToTheme() {
        int defIdx = 1;
        if (accentColor == null) accentColor = new OneColor(RTConfigTheme.PRESETS[defIdx].accent);
        if (backgroundColor == null) backgroundColor = new OneColor(RTConfigTheme.PRESETS[defIdx].background);
        if (sidebarColor == null) sidebarColor = new OneColor(RTConfigTheme.PRESETS[defIdx].sidebar);
        if (surfaceColor == null) surfaceColor = new OneColor(RTConfigTheme.PRESETS[defIdx].surface);
        if (borderColor == null) borderColor = new OneColor(RTConfigTheme.PRESETS[defIdx].border);
        if (textColor == null) textColor = new OneColor(RTConfigTheme.PRESETS[defIdx].text);
        if (buttonColor == null) buttonColor = new OneColor((accentColor.getRGB() & 0x00FFFFFF) | (225 << 24));
        buttonResolution = Math.max(0, Math.min(2, buttonResolution));
        buttonRadiusPx = Math.max(0, Math.min(14, buttonRadiusPx));
        buttonGlowStyle = Math.max(0, Math.min(2, buttonGlowStyle));
        menuOpacityPct = Math.max(25, Math.min(100, menuOpacityPct));
        RTConfigTheme.applyColors(accentColor, backgroundColor, sidebarColor, surfaceColor, borderColor, textColor);
        RTConfigTheme.setMenuOpacityPct(menuOpacityPct);
        RTConfigTheme.setButtonStyle(buttonSingleColor, buttonColor.getRGB(), buttonResolution, buttonRadiusPx, presetIndex);
        RTConfigTheme.setButtonGlowStyle(buttonGlowStyle);
    }

    public static void resetToDefault() {
        menuOpacityPct = 80;
        buttonSingleColor = false;
        buttonColor = new OneColor(244, 246, 250, 225);
        buttonResolution = 1;
        buttonRadiusPx = 10;
        buttonGlowStyle = 1;
        applyPreset(1);
    }
}
