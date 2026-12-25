package cc.polyfrost.oneconfig.internal.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Single source of truth for RTConfig storage directories.
 * Uses <mcDataDir>/RTConfig on new installations and performs a safe,
 * one-time non-destructive copy migration from legacy OneConfig/ if present.
 */
public final class RTConfigDirs {
    public static final String ROOT_NAME = "RTConfig";
    public static final String LEGACY_ROOT_NAME = "OneConfig";
    private static final String MIGRATION_MARKER = ".migrated_from_oneconfig";

    private static volatile File baseGameDir = null;
    private static volatile boolean migrationChecked = false;

    private RTConfigDirs() {
    }

    public static void setBaseGameDir(File mcDataDir) {
        if (mcDataDir != null) {
            baseGameDir = mcDataDir;
        }
    }

    public static File getBaseGameDir() {
        return baseGameDir;
    }

    public static File getRootDir() {
        File dir = baseGameDir != null ? new File(baseGameDir, ROOT_NAME) : new File(ROOT_NAME);
        ensureMigrated(dir);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static File getRootDir(File mcDataDir) {
        if (mcDataDir != null) {
            baseGameDir = mcDataDir;
        }
        return getRootDir();
    }

    public static File getConfigDir() {
        return ensureSubDir("config");
    }

    public static File getProfilesDir() {
        return ensureSubDir("profiles");
    }

    public static File getBackupsDir() {
        return ensureSubDir("backups");
    }

    public static File getTempDir() {
        return ensureSubDir("temp");
    }

    public static File getDataDir() {
        return ensureSubDir("data");
    }

    public static File getDataSubDir(String child) {
        File dir = new File(getDataDir(), child);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static File file(String relativeName) {
        return new File(getRootDir(), relativeName);
    }

    private static File ensureSubDir(String name) {
        File dir = new File(getRootDir(), name);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static synchronized void ensureMigrated() {
        File root = baseGameDir != null ? new File(baseGameDir, ROOT_NAME) : new File(ROOT_NAME);
        ensureMigrated(root);
    }

    private static synchronized void ensureMigrated(File newRoot) {
        if (migrationChecked) return;
        migrationChecked = true;

        try {
            File marker = new File(newRoot, MIGRATION_MARKER);
            if (marker.exists()) return;

            File legacyRoot = baseGameDir != null ? new File(baseGameDir, LEGACY_ROOT_NAME) : new File(LEGACY_ROOT_NAME);
            if (!legacyRoot.exists() || !legacyRoot.isDirectory()) {
                return;
            }

            if (!newRoot.exists()) {
                //noinspection ResultOfMethodCallIgnored
                newRoot.mkdirs();
            }

            copyDirectoryMissing(legacyRoot, newRoot);

            // Also flatten legacy OneConfig/rtconfig/* into RTConfig/rtconfig/* (kept as-is for compatibility)
            try (FileOutputStream out = new FileOutputStream(marker)) {
                String info = "migrated=" + System.currentTimeMillis() + "\nsource=" + legacyRoot.getAbsolutePath() + "\n";
                out.write(info.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
            // Never block client startup on migration failure
        }
    }

    private static void copyDirectoryMissing(File src, File dst) throws IOException {
        if (!src.isDirectory()) return;
        if (!dst.exists() && !dst.mkdirs()) return;

        File[] children = src.listFiles();
        if (children == null) return;

        for (File child : children) {
            if (child == null) continue;
            String name = child.getName();
            // Skip transient native extraction cache
            if ("temp".equalsIgnoreCase(name)) continue;

            File target = new File(dst, name);
            if (child.isDirectory()) {
                copyDirectoryMissing(child, target);
            } else if (child.isFile() && !target.exists()) {
                copyFile(child, target);
            }
        }
    }

    private static void copyFile(File src, File dst) throws IOException {
        File parent = dst.getParentFile();
        if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        }
        byte[] buf = new byte[16384];
        try (InputStream in = new FileInputStream(src); OutputStream out = new FileOutputStream(dst)) {
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        }
    }
}
