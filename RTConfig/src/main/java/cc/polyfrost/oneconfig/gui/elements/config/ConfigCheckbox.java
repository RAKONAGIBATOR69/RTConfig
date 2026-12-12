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

import cc.polyfrost.oneconfig.config.annotations.Checkbox;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.ColorAnimation;
import cc.polyfrost.oneconfig.gui.animations.DummyAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutQuad;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;

import java.awt.*;
import java.lang.reflect.Field;

public class ConfigCheckbox extends BasicOption {
    private final ColorAnimation color = new ColorAnimation(ColorPalette.SECONDARY);
    private Animation animation;

    public ConfigCheckbox(Field field, Object parent, String name, String description, String category, String subcategory, int size) {
        super(field, parent, name, description, category, subcategory, size);
    }

    public static ConfigCheckbox create(Field field, Object parent) {
        Checkbox checkbox = field.getAnnotation(Checkbox.class);
        return new ConfigCheckbox(field, parent, checkbox.name(), checkbox.description(), checkbox.category(), checkbox.subcategory(), checkbox.size());
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        final NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;
        if (!isEnabled()) nanoVGHelper.setAlpha(vg, 0.5f);
        boolean toggled = false;
        try {
            toggled = (boolean) get();
            if (animation == null) animation = new EaseInOutQuad(0, 0, 1, !toggled);
        } catch (IllegalAccessException ignored) {
        }
        boolean hover = inputHandler.isAreaHovered(x, y + 4, 24, 24);

        boolean clicked = inputHandler.isClicked() && hover;
        if (clicked && isEnabled()) {
            toggled = !toggled;
            RTConfigClientBridge bridge = RTConfigClientBridge.get();
            if (bridge != null) bridge.playUiSound(toggled ? 1.14f : 0.90f);
            try {
                set(toggled);
            } catch (IllegalAccessException e) {
                System.err.println("failed to write config value: class=" + this + " fieldWatching=" + field + " valueWrite=" + toggled);
                e.printStackTrace();
            }
        }
        if (toggled == animation.isReversed()) animation = new EaseInOutQuad(100, 0, 1, !toggled);
        float percentOn = animation.get();

        nanoVGHelper.drawText(vg, RTConfigI18n.tr(name), x + 32, y + 17, nameColor, 14f, Fonts.MEDIUM);

        nanoVGHelper.drawRoundedRect(vg, x, y + 4, 24, 24, color.getColor(hover, hover && Platform.getMousePlatform().isButtonDown(0)), 6f);
        nanoVGHelper.drawHollowRoundRect(vg, x, y + 4, 23.5f, 23.5f, RTConfigTheme.controlBorder(), 6f, 1f);        // the 0.5f is to make it look better ok

        int onAlpha = (int) (percentOn * 255);
        nanoVGHelper.drawRoundedRect(vg, x, y + 4, 24, 24, RTConfigTheme.withAlpha(RTConfigTheme.accent(), onAlpha), 6f);
        nanoVGHelper.drawSvg(vg, SVGs.CHECKBOX_TICK, x, y + 4, 24, 24, RTConfigTheme.onAccent(onAlpha));

        if (toggled && hover)
            nanoVGHelper.drawHollowRoundRect(vg, x - 1, y + 3, 24, 24, RTConfigTheme.accentHover(), 6f, 2f);
        nanoVGHelper.setAlpha(vg, 1f);
    }

    @Override
    protected float getNameX(int x) {
        return x + 32;
    }

    @Override
    public int getHeight() {
        return 32;
    }
}
