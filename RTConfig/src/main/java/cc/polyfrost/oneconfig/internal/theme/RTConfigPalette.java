package cc.polyfrost.oneconfig.internal.theme;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared preset & persistent user-custom color palette synchronized across
 * ConfigColorElement rows, ColorSelector, and all RTConfig Pixel/Color Studios.
 */
public final class RTConfigPalette {
    public static final int MAX_CUSTOM_COLORS = 8;

    private static final int[] PRESET_COLORS = {
            0xFFFFFFFF, // Crisp White
            0xFF141118, // Obsidian Black
            0xFFE11D2E, // RT Crimson
            0xFFFF6B6B, // Coral
            0xFFFF9F1C, // Amber
            0xFFFFD166, // Gold
            0xFF2EC4B6, // Emerald Teal
            0xFF3A86FF, // Cobalt Blue
            0xFF8338EC, // Amethyst Violet
            0xFFFF006E  // Magenta Pink
    };

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<Integer> CUSTOM_COLORS = new ArrayList<>();
    private static boolean loaded = false;

    private RTConfigPalette() {
    }

    public static int[] getPresetColors() {
        return PRESET_COLORS.clone();
    }

    private static File paletteFile() {
        File dir = new File("OneConfig");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return new File(dir, "rtconfig_palette.json");
    }

    private static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        CUSTOM_COLORS.clear();
        File file = paletteFile();
        if (!file.isFile()) return;
        try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            JsonElement parsed = new JsonParser().parse(reader);
            if (parsed != null && parsed.isJsonArray()) {
                for (JsonElement el : parsed.getAsJsonArray()) {
                    if (el == null || !el.isJsonPrimitive()) continue;
                    String s = el.getAsString().trim();
                    if (s.startsWith("#")) s = s.substring(1);
                    if (s.isEmpty()) continue;
                    int val = (int) Long.parseLong(s, 16);
                    if ((val & 0xFF000000) == 0) val |= 0xFF000000;
                    if (!containsColor(CUSTOM_COLORS, val) && !isPresetColor(val)) {
                        CUSTOM_COLORS.add(val);
                    }
                    if (CUSTOM_COLORS.size() >= MAX_CUSTOM_COLORS) break;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static synchronized void saveToDisk() {
        JsonArray arr = new JsonArray();
        for (int col : CUSTOM_COLORS) {
            arr.add(new com.google.gson.JsonPrimitive(String.format("#%08X", col)));
        }
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(paletteFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(arr, writer);
        } catch (Throwable ignored) {
        }
    }

    public static synchronized int[] getCustomColors() {
        ensureLoaded();
        int[] out = new int[CUSTOM_COLORS.size()];
        for (int i = 0; i < CUSTOM_COLORS.size(); i++) {
            out[i] = CUSTOM_COLORS.get(i);
        }
        return out;
    }

    public static synchronized void addCustomColor(int argb) {
        ensureLoaded();
        int normalized = ((argb >>> 24) & 0xFF) == 0 ? (argb | 0xFF000000) : argb;
        if (isPresetColor(normalized)) return;
        for (int i = CUSTOM_COLORS.size() - 1; i >= 0; i--) {
            if (CUSTOM_COLORS.get(i) == normalized) {
                CUSTOM_COLORS.remove(i);
            }
        }
        CUSTOM_COLORS.add(0, normalized);
        while (CUSTOM_COLORS.size() > MAX_CUSTOM_COLORS) {
            CUSTOM_COLORS.remove(CUSTOM_COLORS.size() - 1);
        }
        saveToDisk();
    }

    /**
     * Returns up to {@code maxCount} swatches blending recent custom colors first
     * followed by curated presets, with zero duplicate RGBs.
     */
    public static synchronized int[] getQuickSwatches(int maxCount) {
        ensureLoaded();
        int target = Math.max(1, maxCount);
        List<Integer> out = new ArrayList<>(target);
        int customLimit = Math.min(CUSTOM_COLORS.size(), Math.max(2, target / 2));
        for (int i = 0; i < customLimit && out.size() < target; i++) {
            out.add(CUSTOM_COLORS.get(i));
        }
        for (int preset : PRESET_COLORS) {
            if (out.size() >= target) break;
            if (!containsColor(out, preset)) {
                out.add(preset);
            }
        }
        for (int c : CUSTOM_COLORS) {
            if (out.size() >= target) break;
            if (!containsColor(out, c)) {
                out.add(c);
            }
        }
        int[] res = new int[out.size()];
        for (int i = 0; i < out.size(); i++) res[i] = out.get(i);
        return res;
    }

    private static boolean isPresetColor(int argb) {
        for (int p : PRESET_COLORS) {
            if ((p & 0x00FFFFFF) == (argb & 0x00FFFFFF) && ((p >>> 24) & 0xFF) == ((argb >>> 24) & 0xFF)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsColor(List<Integer> list, int argb) {
        for (int c : list) {
            if (c == argb) return true;
        }
        return false;
    }
}
