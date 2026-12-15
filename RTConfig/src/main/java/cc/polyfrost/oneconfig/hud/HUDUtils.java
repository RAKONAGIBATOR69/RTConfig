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

package cc.polyfrost.oneconfig.hud;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.HUD;
import cc.polyfrost.oneconfig.config.core.ConfigUtils;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.gui.elements.config.*;
import cc.polyfrost.oneconfig.internal.config.annotations.Option;
import cc.polyfrost.oneconfig.internal.gui.HudGui;
import cc.polyfrost.oneconfig.internal.hud.HudCore;
import cc.polyfrost.oneconfig.platform.Platform;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HUDUtils {
    private static final String SUB_GENERAL = "General";
    private static final String SUB_MODULE = "Module Settings";
    private static final String SUB_TEXT = "Text & Title";
    private static final String SUB_CARD = "Card Appearance";
    private static final String SUB_VISIBILITY = "Visibility";

    public static void addHudOptions(OptionPage page, Field field, Object instance, Config config) {
        HUD hudAnnotation = field.getAnnotation(HUD.class);
        Hud hud = (Hud) ConfigUtils.getField(field, instance);
        if (hud == null) return;
        hud.position.setHud(hud);
        hud.setConfig(config);
        HudCore.huds.put(new Map.Entry<Field, Object>() {
            @Override
            public Field getKey() {
                return field;
            }

            @Override
            public Object getValue() {
                return instance;
            }

            @Override
            public Object setValue(Object value) {
                return null;
            }
        }, hud);
        String category = hudAnnotation.category();
        ArrayList<BasicOption> options = new ArrayList<>();
        try {
            ArrayList<Field> fieldArrayList = ConfigUtils.getClassFields(hud.getClass());
            HashMap<String, Field> fields = new HashMap<>();
            for (Field f : fieldArrayList) fields.put(f.getName(), f);

            // 1. General (Title, Enable, Position, Alignment, Scale)
            options.add(new ConfigHeader(field, hud, hudAnnotation.name(), category, SUB_GENERAL, 2));
            options.add(new ConfigSwitch(fields.get("enabled"), hud, "Enabled", "Toggle this HUD element on or off.", category, SUB_GENERAL, 1));
            options.add(new ConfigButton(fields.get("resetPosition"), hud, "Position", "Reset this HUD to its default screen position and scale.", category, SUB_GENERAL, 1, "Reset"));
            options.add(new ConfigSwitch(fields.get("locked"), hud, "Lock Position", "Prevent dragging or resizing this HUD in Edit HUD.", category, SUB_GENERAL, 1));
            ConfigDropdown alignmentDropdown = new ConfigDropdown(
                    fields.get("positionAlignment"), hud, "Alignment",
                    "Horizontal alignment anchor when HUD text length changes.",
                    category, SUB_GENERAL, 1, new String[]{"Auto", "Left", "Center", "Right"}
            );
            alignmentDropdown.addListener(() -> hud.setScale(hud.scale, Platform.getGuiPlatform().getCurrentScreen() instanceof HudGui));
            options.add(alignmentDropdown);

            BasicOption ignoreCaching = new ConfigSwitch(fields.get("ignoreCaching"), hud, "Ignore Caching", "Bypass Patcher HUD caching so updates show every frame.", category, SUB_GENERAL, 2);
            ignoreCaching.addHideCondition(() -> !HudCore.isPatcher());
            options.add(ignoreCaching);
            options.add(new ConfigSlider(fields.get("scale"), hud, "Scale", "Overall size multiplier for this HUD element.", category, SUB_GENERAL, 0.3f, 10f, 0, false));

            // 2. Module-specific fields & @Button methods declared on concrete HUD subclasses
            collectSubclassOptions(hud, category, SUB_MODULE, options);

            // 3. Text & Title styling (TextHud / SingleTextHud)
            if (hud instanceof SingleTextHud) {
                SingleTextHud singleHud = (SingleTextHud) hud;
                options.add(new ConfigTextBox(fields.get("title"), hud, "Title", "Label shown before or after the value (leave blank to hide).", category, SUB_TEXT, 1, "", false, false));
                options.add(new ConfigDropdown(fields.get("titleLocation"), hud, "Title Location", "Place the title to the left or right of the value.", category, SUB_TEXT, 1, new String[]{"Left", "Right"}));

                options.add(new ConfigSwitch(fields.get("splitTitleColor"), hud, "Split Color", "Use separate colors for the HUD title and value.", category, SUB_TEXT, 1));
                BasicOption accentTitle = new ConfigSwitch(fields.get("titleFollowsAccent"), hud, "Accent Title", "Automatically tint the title with your active UI theme accent.", category, SUB_TEXT, 1);
                accentTitle.addDependency("Split Color", () -> singleHud.splitTitleColor);
                options.add(accentTitle);

                options.add(new ConfigColorElement(fields.get("color"), hud, "Text Color", "Main color of the HUD value text.", category, SUB_TEXT, 1, true));
                BasicOption customTitleColor = new ConfigColorElement(fields.get("titleColor"), hud, "Title Color", "Custom title color when Accent Title is off.", category, SUB_TEXT, 1, true);
                customTitleColor.addDependency("Split Color", () -> singleHud.splitTitleColor && !singleHud.titleFollowsAccent);
                options.add(customTitleColor);

                options.add(new ConfigSwitch(fields.get("brackets"), hud, "Brackets", "Wrap the HUD text inside square [brackets].", category, SUB_TEXT, 1));
                BasicOption bracketsColor = new ConfigColorElement(fields.get("bracketsColor"), hud, "Brackets Color", "Color of the square brackets around the HUD.", category, SUB_TEXT, 1, true);
                bracketsColor.addDependency("Brackets", () -> singleHud.brackets);
                options.add(bracketsColor);

                options.add(new ConfigDropdown(fields.get("textType"), hud, "Text Shadow", "Shadow or outline edge behind the HUD text.", category, SUB_TEXT, 1, new String[]{"No Shadow", "Shadow", "Full Shadow"}));
                options.add(new ConfigSwitch(fields.get("modernFont"), hud, "Vector Font", "Use crisp anti-aliased vector typography instead of bitmap font.", category, SUB_TEXT, 1));
            } else if (hud instanceof TextHud) {
                options.add(new ConfigColorElement(fields.get("color"), hud, "Text Color", "Primary text color for this HUD.", category, SUB_TEXT, 1, true));
                options.add(new ConfigDropdown(fields.get("textType"), hud, "Text Shadow", "Shadow or outline edge behind the HUD text.", category, SUB_TEXT, 1, new String[]{"No Shadow", "Shadow", "Full Shadow"}));
                options.add(new ConfigSwitch(fields.get("modernFont"), hud, "Vector Font", "Use crisp anti-aliased vector typography instead of bitmap font.", category, SUB_TEXT, 2));
            }

            // 4. Card Appearance (BasicHud)
            if (hud instanceof BasicHud) {
                BasicHud basicHud = (BasicHud) hud;
                options.add(new ConfigSwitch(fields.get("background"), hud, "Background", "Draw a background panel behind this HUD.", category, SUB_CARD, 1));
                BasicOption cardStyleOpt = new ConfigDropdown(
                        fields.get("cardStyle"), hud, "Card Style",
                        "Visual style of the HUD panel (Solid, Glass, Gradient, Glow, Stone, RGB, Transparent).",
                        category, SUB_CARD, 1,
                        new String[]{"Classic Solid", "Frosted Glass", "Dark Gradient", "Neon Glow", "Accent Bar", "Minecraft Cobblestone", "Full RGB", "Transparent"}
                );
                cardStyleOpt.addDependency("Background", () -> basicHud.background);
                options.add(cardStyleOpt);

                BasicOption roundedOpt = new ConfigSwitch(fields.get("rounded"), hud, "Rounded Corners", "Round the corners of the HUD background and outline.", category, SUB_CARD, 1);
                roundedOpt.addDependency("Background or Border", () -> basicHud.background || basicHud.border);
                options.add(roundedOpt);
                options.add(new ConfigSwitch(fields.get("border"), hud, "Outline / Border", "Draw an outline border around the HUD panel.", category, SUB_CARD, 1));

                BasicOption bgColorOpt = new ConfigColorElement(fields.get("bgColor"), hud, "Background Color", "Fill color and opacity of the HUD card.", category, SUB_CARD, 1, true);
                bgColorOpt.addDependency("Background", () -> basicHud.background);
                options.add(bgColorOpt);

                BasicOption borderColorOpt = new ConfigColorElement(fields.get("borderColor"), hud, "Border Color", "Color and opacity of the HUD outline.", category, SUB_CARD, 1, true);
                borderColorOpt.addDependency("Border", () -> basicHud.border);
                options.add(borderColorOpt);

                BasicOption shadowOpt = new ConfigSwitch(fields.get("dropShadow"), hud, "Drop Shadow", "Render a soft ambient shadow beneath the HUD card.", category, SUB_CARD, 2);
                shadowOpt.addDependency("Background", () -> basicHud.background);
                options.add(shadowOpt);

                BasicOption cornerRadiusOpt = new ConfigSlider(fields.get("cornerRadius"), hud, "Corner Radius", "Roundness of card corners in pixels.", category, SUB_CARD, 0, 10, 0, false);
                cornerRadiusOpt.addDependency("Rounded", () -> basicHud.rounded && (basicHud.background || basicHud.border));
                options.add(cornerRadiusOpt);

                BasicOption borderSizeOpt = new ConfigSlider(fields.get("borderSize"), hud, "Border Thickness", "Thickness of the outline around the HUD card.", category, SUB_CARD, 0, 10, 0, false);
                borderSizeOpt.addDependency("Border", () -> basicHud.border);
                options.add(borderSizeOpt);

                Field paddingX = fields.get("paddingX");
                Field paddingY = fields.get("paddingY");
                try {
                    boolean changed = false;
                    if (((float) ConfigUtils.getField(paddingX, hud)) > 10) {
                        paddingX.set(hud, 5f);
                        changed = true;
                    }
                    if (((float) ConfigUtils.getField(paddingY, hud)) > 10) {
                        paddingY.set(hud, 5f);
                        changed = true;
                    }
                    if (changed) config.save();
                } catch (Exception e) {
                    e.printStackTrace();
                }
                BasicOption padXOpt = new ConfigSlider(paddingX, hud, "X-Padding", "Horizontal inner spacing between text and card edges.", category, SUB_CARD, 0, 10, 0, false);
                padXOpt.addDependency("Background or Border", () -> basicHud.background || basicHud.border);
                options.add(padXOpt);

                BasicOption padYOpt = new ConfigSlider(paddingY, hud, "Y-Padding", "Vertical inner spacing between text and card edges.", category, SUB_CARD, 0, 10, 0, false);
                padYOpt.addDependency("Background or Border", () -> basicHud.background || basicHud.border);
                options.add(padYOpt);
            }

            // 5. Visibility (Hud)
            options.add(new ConfigSwitch(fields.get("showInChat"), hud, "Show in Chat", "Keep this HUD visible while chat input is open.", category, SUB_VISIBILITY, 1));
            options.add(new ConfigSwitch(fields.get("showInGuis"), hud, "Show in GUIs", "Keep this HUD visible when inventories or menus are open.", category, SUB_VISIBILITY, 1));
            options.add(new ConfigSwitch(fields.get("showInDebug"), hud, "Show in F3 (Debug)", "Keep this HUD visible while the F3 debug overlay is shown.", category, SUB_VISIBILITY, 2));

            for (BasicOption option : options) {
                if ("Enabled".equals(option.name) || option instanceof ConfigHeader) continue;
                option.addDependency(hudAnnotation.name(), hud::isEnabled);
            }
        } catch (Exception ignored) {
        }
        HudCore.hudOptions.addAll(options);
        ConfigUtils.getSubCategory(page, hudAnnotation.category(), hudAnnotation.subcategory()).options.addAll(options);
    }

    private static void collectSubclassOptions(Hud hud, String category, String subcategory, List<BasicOption> out) {
        List<Class<?>> hierarchy = new ArrayList<>();
        Class<?> cls = hud.getClass();
        while (cls != null && cls != Object.class
                && cls != Hud.class
                && cls != BasicHud.class
                && cls != TextHud.class
                && cls != SingleTextHud.class) {
            hierarchy.add(0, cls);
            cls = cls.getSuperclass();
        }
        for (Class<?> c : hierarchy) {
            for (Field f : c.getDeclaredFields()) {
                Option ann = ConfigUtils.findAnnotation(f, Option.class);
                if (ann == null) continue;
                BasicOption opt = ConfigUtils.getOption(ann, f, hud);
                if (opt != null) {
                    out.add(opt);
                }
            }
            for (Method m : c.getDeclaredMethods()) {
                Button btn = ConfigUtils.findAnnotation(m, Button.class);
                if (btn == null) continue;
                BasicOption opt = ConfigButton.create(m, hud);
                if (opt != null) {
                    out.add(opt);
                }
            }
        }
    }
}
