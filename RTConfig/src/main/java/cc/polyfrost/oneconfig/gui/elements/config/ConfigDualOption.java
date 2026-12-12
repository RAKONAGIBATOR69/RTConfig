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

package cc.polyfrost.oneconfig.gui.elements.config;

import cc.polyfrost.oneconfig.config.annotations.DualOption;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.DummyAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseOutExpo;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;

import java.lang.reflect.Field;

public class ConfigDualOption extends BasicOption {
    private final String left, right;
    private Animation posAnimation;

    public ConfigDualOption(Field field, Object parent, String name, String description, String category, String subcategory, int size, String left, String right) {
        super(field, parent, name, description, category, subcategory, size);
        this.left = left;
        this.right = right;
    }

    public static ConfigDualOption create(Field field, Object parent) {
        DualOption dualOption = field.getAnnotation(DualOption.class);
        return new ConfigDualOption(field, parent, dualOption.name(), dualOption.description(), dualOption.category(), dualOption.subcategory(), dualOption.size(), dualOption.left(), dualOption.right());
    }

    @Override
    public int getHeight() {
        return 32;
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        final NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;
        boolean toggled = false;
        try {
            toggled = (boolean) get();
            if (posAnimation == null) posAnimation = new EaseOutExpo(0, 228, 356, !toggled);
        } catch (IllegalAccessException ignored) {
        }
        if (!isEnabled()) nanoVGHelper.setAlpha(vg, 0.5f);
        boolean hoveredLeft = inputHandler.isAreaHovered(x + 226, y, 128, 32) && isEnabled();
        boolean hoveredRight = inputHandler.isAreaHovered(x + 354, y, 128, 32) && isEnabled();
        String tLeft = RTConfigI18n.tr(left);
        String tRight = RTConfigI18n.tr(right);
        nanoVGHelper.drawText(vg, RTConfigI18n.tr(name), x, y + 16, nameColor, 14f, Fonts.MEDIUM);
        nanoVGHelper.drawRoundedRect(vg, x + 226, y, 256, 32, RTConfigTheme.controlNormal(), 12f);
        nanoVGHelper.drawRoundedRect(vg, x + posAnimation.get(), y + 2, 124, 28, RTConfigTheme.accent(), 10f);
        if (!hoveredLeft && isEnabled()) nanoVGHelper.setAlpha(vg, 0.85f);
        nanoVGHelper.drawText(vg, tLeft, x + 290 - nanoVGHelper.getTextWidth(vg, tLeft, 12f, Fonts.MEDIUM) / 2, y + 17, toggled ? RTConfigTheme.text90() : RTConfigTheme.onAccent(255), 12f, Fonts.MEDIUM);
        if (isEnabled()) nanoVGHelper.setAlpha(vg, 1f);
        if (!hoveredRight && isEnabled()) nanoVGHelper.setAlpha(vg, 0.85f);
        nanoVGHelper.drawText(vg, tRight, x + 418 - nanoVGHelper.getTextWidth(vg, tRight, 12f, Fonts.MEDIUM) / 2, y + 17, toggled ? RTConfigTheme.onAccent(255) : RTConfigTheme.text90(), 12f, Fonts.MEDIUM);

        nanoVGHelper.setAlpha(vg, 1);
        if ((hoveredLeft && toggled || hoveredRight && !toggled) && inputHandler.isClicked()) {
            toggled = !toggled;
            RTConfigClientBridge bridge = RTConfigClientBridge.get();
            if (bridge != null) bridge.playUiSound(1.08f);
            try {
                set(toggled);
            } catch (IllegalAccessException e) {
                System.err.println("failed to write config value: class=" + this + " fieldWatching=" + field + " valueWrite=" + toggled);
                e.printStackTrace();
            }
        }
        if (toggled == posAnimation.isReversed()) posAnimation = new EaseOutExpo(300, 228, 356, !toggled);
    }
}
