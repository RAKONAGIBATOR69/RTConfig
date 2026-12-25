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

package cc.polyfrost.oneconfig.internal.config.profiles;

import cc.polyfrost.oneconfig.internal.config.OneConfigConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigDirs;
import cc.polyfrost.oneconfig.internal.config.core.ConfigCore;
import org.apache.commons.io.FileUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class Profiles {
    private static final Logger LOGGER = LogManager.getLogger("RTConfig Profiles");
    public static final File nonProfileSpecificDir = RTConfigDirs.getConfigDir();
    public static final File profileDir = RTConfigDirs.getProfilesDir();
    private static ArrayList<String> profiles;

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                saveCurrentProfile();
            } catch (Throwable ignored) {
            }
        }, "RTConfig-ProfileShutdownSave"));
    }

    public static synchronized String getCurrentProfile() {
        OneConfigConfig.getInstance();
        if (!profileDir.exists() && !profileDir.mkdirs()) {
            LOGGER.fatal("Could not create profiles folder");
            return "Default Profile";
        }
        if (profiles == null) {
            String[] profilesArray = profileDir.list((file, s) -> new File(file, s).isDirectory());
            profiles = profilesArray != null ? new ArrayList<>(Arrays.asList(profilesArray)) : new ArrayList<>();
            Collections.sort(profiles, String.CASE_INSENSITIVE_ORDER);
        }
        String current = OneConfigConfig.currentProfile;
        if (current == null || current.trim().isEmpty()) {
            current = "Default Profile";
            OneConfigConfig.currentProfile = current;
            OneConfigConfig.getInstance().save();
        }
        if (!getProfileDir(current).exists()) {
            createProfile(current, false);
        }
        return OneConfigConfig.currentProfile;
    }

    public static synchronized void createProfile(String name) {
        createProfile(name, false);
    }

    public static synchronized void createProfile(String name, boolean cloneCurrent) {
        String safe = sanitizeName(name);
        if (safe.isEmpty()) return;
        if (!profileDir.exists() && !profileDir.mkdirs()) {
            LOGGER.fatal("Could not create profiles folder");
            return;
        }
        if (profiles == null) {
            String[] profilesArray = profileDir.list((file, s) -> new File(file, s).isDirectory());
            profiles = profilesArray != null ? new ArrayList<>(Arrays.asList(profilesArray)) : new ArrayList<>();
        }
        File folder = new File(profileDir, safe);
        if (!folder.exists() && !folder.mkdirs()) {
            LOGGER.fatal("Could not create profile folder {}", safe);
            return;
        }
        if (cloneCurrent && OneConfigConfig.currentProfile != null && !OneConfigConfig.currentProfile.equals(safe)) {
            File src = getProfileDir(OneConfigConfig.currentProfile);
            if (src.isDirectory()) {
                try {
                    ConfigCore.saveAll();
                    FileUtils.copyDirectory(src, folder);
                } catch (IOException e) {
                    LOGGER.error("Failed to clone current profile into {}", safe, e);
                }
            }
        }
        if (!profiles.contains(safe)) {
            profiles.add(safe);
            Collections.sort(profiles, String.CASE_INSENSITIVE_ORDER);
        }
    }

    public static synchronized void saveCurrentProfile() {
        getCurrentProfile();
        ConfigCore.saveAll();
        OneConfigConfig.getInstance().save();
    }

    public static File getProfileDir() {
        return getProfileDir(getCurrentProfile());
    }

    public static File getProfileDir(String profile) {
        String safe = (profile == null || profile.trim().isEmpty()) ? "Default Profile" : profile.trim();
        return new File(profileDir, safe);
    }

    public static File getProfileFile(String file) {
        return new File(getProfileDir(), file);
    }

    public static File getNonProfileSpecificFile(String file) {
        return new File(nonProfileSpecificDir, file);
    }

    public static synchronized List<String> getProfiles() {
        if (profiles == null) getCurrentProfile();
        return profiles != null ? new ArrayList<>(profiles) : new ArrayList<>();
    }

    public static synchronized boolean doesProfileExist(String profile) {
        String safe = sanitizeName(profile);
        if (safe.isEmpty()) return false;
        if (profiles == null) getCurrentProfile();
        if (profiles == null) return false;
        for (String p : profiles) {
            if (p.equalsIgnoreCase(safe)) return true;
        }
        return false;
    }

    public static synchronized void loadProfile(String profile) {
        String safe = sanitizeName(profile);
        if (safe.isEmpty()) return;
        String prev = getCurrentProfile();
        if (safe.equals(prev)) {
            saveCurrentProfile();
            return;
        }
        saveCurrentProfile();
        if (!doesProfileExist(safe)) {
            createProfile(safe, false);
        }
        OneConfigConfig.currentProfile = safe;
        OneConfigConfig.getInstance().save();
        ConfigCore.reInitAll();
    }

    public static synchronized void renameProfile(String name, String newName) {
        String safeNew = sanitizeName(newName);
        if (name == null || safeNew.isEmpty() || name.equals(safeNew) || doesProfileExist(safeNew)) return;
        try {
            boolean wasActive = name.equals(getCurrentProfile());
            if (wasActive) {
                saveCurrentProfile();
            }
            File newFile = new File(profileDir, safeNew);
            FileUtils.moveDirectory(getProfileDir(name), newFile);
            if (wasActive) {
                OneConfigConfig.currentProfile = safeNew;
                OneConfigConfig.getInstance().save();
            }
            profiles.remove(name);
            profiles.add(safeNew);
            Collections.sort(profiles, String.CASE_INSENSITIVE_ORDER);
        } catch (IOException e) {
            LOGGER.error("Failed to rename profile {} -> {}", name, safeNew, e);
        }
    }

    public static synchronized void deleteProfile(String name) {
        if (name == null || profiles == null) getCurrentProfile();
        if (name == null || profiles == null || profiles.size() <= 1) {
            LOGGER.error("Cannot delete only profile!");
            return;
        }
        if (name.equals(getCurrentProfile())) {
            String nextProfile = profiles.stream()
                    .filter(entry -> !entry.equals(name))
                    .findFirst()
                    .orElse(null);
            if (nextProfile != null) {
                loadProfile(nextProfile);
            }
        }
        try {
            FileUtils.deleteDirectory(getProfileDir(name));
            profiles.remove(name);
            OneConfigConfig.getInstance().save();
        } catch (IOException e) {
            LOGGER.error("Failed to delete profile {}", name, e);
        }
    }

    public static synchronized String duplicateProfile(String sourceName) {
        String safeSrc = sanitizeName(sourceName);
        if (safeSrc.isEmpty()) return null;
        if (profiles == null) getCurrentProfile();
        File srcDir = getProfileDir(safeSrc);
        if (!srcDir.isDirectory()) return null;

        String candidate = safeSrc + " Copy";
        int idx = 2;
        while (doesProfileExist(candidate)) {
            candidate = safeSrc + " Copy " + idx;
            idx++;
        }
        File dstDir = new File(profileDir, candidate);
        try {
            if (safeSrc.equals(getCurrentProfile())) {
                ConfigCore.saveAll();
            }
            FileUtils.copyDirectory(srcDir, dstDir);
            if (!profiles.contains(candidate)) {
                profiles.add(candidate);
                Collections.sort(profiles, String.CASE_INSENSITIVE_ORDER);
            }
            return candidate;
        } catch (IOException e) {
            LOGGER.error("Failed to duplicate profile {} -> {}", safeSrc, candidate, e);
            return null;
        }
    }

    private static String sanitizeName(String name) {
        if (name == null) return "";
        return name.replaceAll("[\\\\/:*?\"<>|]", "").trim();
    }
}
