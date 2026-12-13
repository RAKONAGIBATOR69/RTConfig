package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.PreShutdownEvent;
import cc.polyfrost.oneconfig.events.event.ShutdownEvent;
import cc.polyfrost.oneconfig.internal.config.OneConfigConfig;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.internal.RTConfigCursorManager;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMainMenuRenderer;
import cc.polyfrost.oneconfig.internal.RTConfigMinigameManager;
import cc.polyfrost.oneconfig.config.core.ConfigCore;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.libs.eventbus.Subscribe;
import cc.polyfrost.oneconfig.utils.Notifications;
import net.minecraft.client.Minecraft;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * RTConfig Backup Manager: automatically backs up OneConfig configs, profiles, and json stores
 * before game exit and maintains rotating timestamped snapshots.
 */
public final class RTConfigBackupManager {
    public static final RTConfigBackupManager INSTANCE = new RTConfigBackupManager();

    private final AtomicBoolean backupExecuted = new AtomicBoolean(false);

    private RTConfigBackupManager() {
    }

    public static void init() {
        try {
            EventManager.INSTANCE.register(INSTANCE);
        } catch (Throwable ignored) {
        }
    }

    public static File getOneConfigRootDir() {
        Minecraft mc = Minecraft.getMinecraft();
        File root = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        return new File(root, "OneConfig");
    }

    public static File getBackupsDir() {
        return new File(getOneConfigRootDir(), "backups");
    }

    @Subscribe
    public void onPreShutdown(PreShutdownEvent event) {
        triggerExitBackup();
    }

    @Subscribe
    public void onShutdown(ShutdownEvent event) {
        triggerExitBackup();
    }

    public static synchronized void triggerExitBackup() {
        if (!RTConfigTweaksConfig.autoBackupOnExit) return;
        if (INSTANCE.backupExecuted.compareAndSet(false, true)) {
            flushAllConfigs();
            createBackupSnapshot("exit-" + new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date()));
        }
    }

    public static synchronized void createBackupManual() {
        flushAllConfigs();
        String name = "manual-" + new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());
        createBackupSnapshot(name);
        Notifications.INSTANCE.send(
                RTConfigI18n.isRussian() ? "Резервная копия создана" : "Backup Created",
                RTConfigI18n.isRussian() ? "Конфиги успешно сохранены в папку backups." : "OneConfig snapshot backed up successfully."
        );
    }

    public static synchronized void flushAllConfigs() {
        try {
            cc.polyfrost.oneconfig.config.core.ConfigCore.saveAll();
        } catch (Throwable ignored) {
        }
        try {
            if (OneConfigConfig.getInstance() != null) OneConfigConfig.getInstance().save();
        } catch (Throwable ignored) {
        }
        try {
            if (Preferences.getInstance() != null) Preferences.getInstance().save();
        } catch (Throwable ignored) {
        }
        try {
            RTConfigTweaks.INSTANCE.savePlaytime();
            RTConfigTweaks.INSTANCE.saveMacros();
            RTConfigTweaks.INSTANCE.saveModuleBinds();
        } catch (Throwable ignored) {
        }
        try {
            RTConfigMainMenuRenderer.INSTANCE.saveLayout();
        } catch (Throwable ignored) {
        }
        try {
            RTConfigCursorManager.INSTANCE.saveArtData();
        } catch (Throwable ignored) {
        }
        try {
            RTConfigMinigameManager.INSTANCE.saveStats();
        } catch (Throwable ignored) {
        }
    }

    public static void createBackupSnapshot(String tag) {
        try {
            File root = getOneConfigRootDir();
            if (!root.isDirectory()) return;
            File backupsDir = getBackupsDir();
            if (!backupsDir.exists()) backupsDir.mkdirs();

            File targetDir = new File(backupsDir, "backup-" + tag);
            if (!targetDir.exists()) targetDir.mkdirs();

            copyDirectory(root, targetDir, backupsDir);
            pruneOldBackups();
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    private static void copyDirectory(File src, File dest, File excludeDir) {
        File[] files = src.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.equals(excludeDir)) continue;
            File out = new File(dest, f.getName());
            if (f.isDirectory()) {
                if (!out.exists()) out.mkdirs();
                copyDirectory(f, out, excludeDir);
            } else if (f.isFile() && (f.getName().endsWith(".json") || f.getName().endsWith(".cfg") || f.getName().endsWith(".txt"))) {
                try (InputStream in = new FileInputStream(f); OutputStream outStream = new FileOutputStream(out)) {
                    byte[] buf = new byte[4096];
                    int len;
                    while ((len = in.read(buf)) > 0) {
                        outStream.write(buf, 0, len);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static void pruneOldBackups() {
        try {
            File backupsDir = getBackupsDir();
            File[] list = backupsDir.listFiles(File::isDirectory);
            if (list == null || list.length <= RTConfigTweaksConfig.autoBackupKeepCount) return;

            // Sort by last modified ascending
            java.util.Arrays.sort(list, java.util.Comparator.comparingLong(File::lastModified));
            int excess = list.length - RTConfigTweaksConfig.autoBackupKeepCount;
            for (int i = 0; i < excess; i++) {
                deleteDir(list[i]);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void deleteDir(File dir) {
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isDirectory()) deleteDir(f);
                else f.delete();
            }
        }
        dir.delete();
    }
}
