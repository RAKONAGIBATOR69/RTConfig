package cc.polyfrost.oneconfig.internal.renderer;

import cc.polyfrost.oneconfig.renderer.TinyFD;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.File;
import java.util.Locale;

public class TinyFDImpl implements TinyFD {

    private static String sanitizeTinyFdString(String s) {
        if (s == null) return null;
        return s.replace("\"", "").replace("`", "").replace("$", "");
    }

    private static String[] normalizePatterns(String[] filterPatterns) {
        if (filterPatterns == null || filterPatterns.length == 0) return null;
        String[] out = new String[filterPatterns.length];
        int count = 0;
        for (String raw : filterPatterns) {
            if (raw == null) continue;
            String ext = raw.trim().toLowerCase(Locale.ENGLISH);
            if (ext.isEmpty()) continue;
            while (ext.startsWith(".")) {
                ext = ext.substring(1);
            }
            if (!ext.startsWith("*")) {
                ext = "*." + ext;
            }
            out[count++] = ext;
        }
        if (count == 0) return null;
        if (count == out.length) return out;
        String[] trimmed = new String[count];
        System.arraycopy(out, 0, trimmed, 0, count);
        return trimmed;
    }

    private static PointerBuffer allocPatterns(MemoryStack stack, String[] normalizedPatterns) {
        if (normalizedPatterns == null || normalizedPatterns.length == 0) return null;
        PointerBuffer p = stack.mallocPointer(normalizedPatterns.length);
        for (int i = 0; i < normalizedPatterns.length; i++) {
            p.put(i, stack.UTF8(normalizedPatterns[i]));
        }
        p.rewind();
        return p;
    }

    @Override
    public File openSaveSelector(String title, @Nullable String defaultFilePath, String[] filterPatterns, String filterDescription) {
        String safeTitle = sanitizeTinyFdString(title == null ? "Save" : title);
        String safeDefault = sanitizeTinyFdString(defaultFilePath);
        String safeDesc = sanitizeTinyFdString(filterDescription);
        String[] patterns = normalizePatterns(filterPatterns);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer p = allocPatterns(stack, patterns);
            String out = TinyFileDialogs.tinyfd_saveFileDialog(safeTitle, safeDefault, p, safeDesc);
            return out == null ? null : new File(out);
        }
    }

    @Override
    public File openFileSelector(String title, @Nullable String defaultFilePath, String[] filterPatterns, String filterDescription) {
        String safeTitle = sanitizeTinyFdString(title == null ? "Open file" : title);
        String safeDefault = sanitizeTinyFdString(defaultFilePath);
        String safeDesc = sanitizeTinyFdString(filterDescription);
        String[] patterns = normalizePatterns(filterPatterns);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer p = allocPatterns(stack, patterns);
            String out = TinyFileDialogs.tinyfd_openFileDialog(safeTitle, safeDefault, p, safeDesc, false);
            return out == null ? null : new File(out);
        }
    }

    @Override
    public File[] openMultiFileSelector(String title, @Nullable String defaultFilePath, String[] filterPatterns, String filterDescription) {
        String safeTitle = sanitizeTinyFdString(title == null ? "Open files" : title);
        String safeDefault = sanitizeTinyFdString(defaultFilePath);
        String safeDesc = sanitizeTinyFdString(filterDescription);
        String[] patterns = normalizePatterns(filterPatterns);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer p = allocPatterns(stack, patterns);
            String out = TinyFileDialogs.tinyfd_openFileDialog(safeTitle, safeDefault, p, safeDesc, true);
            if (out == null) {
                return null;
            }
            String[] split = out.split("\\|");
            File[] files = new File[split.length];
            for (int i = 0; i < split.length; i++) {
                files[i] = new File(split[i]);
            }
            return files;
        }
    }

    @Override
    public File openFolderSelector(String title, @Nullable String defaultFolderPath) {
        String safeTitle = sanitizeTinyFdString(title == null ? "Select folder" : title);
        String safeDefault = sanitizeTinyFdString(defaultFolderPath);
        String out = TinyFileDialogs.tinyfd_selectFolderDialog(safeTitle, safeDefault);
        return out == null ? null : new File(out);
    }

    @Override
    public boolean showMessageBox(String title, String message, @NotNull String dialog, String icon, boolean defaultState) {
        return TinyFileDialogs.tinyfd_messageBox(sanitizeTinyFdString(title), sanitizeTinyFdString(message), dialog, icon, defaultState);
    }

    @Override
    public int showNotification(String title, String message, String icon) {
        return TinyFileDialogs.tinyfd_notifyPopup(sanitizeTinyFdString(title), sanitizeTinyFdString(message), icon);
    }
}