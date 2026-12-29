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

import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.ColorAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseOutQuad;
import cc.polyfrost.oneconfig.gui.elements.text.TextInputField;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.utils.color.ColorUtils;
import kotlin.collections.ArraysKt;

import java.awt.*;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class ConfigDropdown extends BasicOption {
    private final String[] originalOptions;
    private final List<String> options;
    private final ColorAnimation backgroundColor = new ColorAnimation(ColorPalette.SECONDARY);
    private final ColorAnimation atomColor = new ColorAnimation(new ColorPalette(RTConfigTheme.accent(), RTConfigTheme.accentHover(), RTConfigTheme.accentHover()) {
        @Override
        public int getNormalColor() {
            return RTConfigTheme.accent();
        }

        @Override
        public int getHoveredColor() {
            return RTConfigTheme.accentHover();
        }

        @Override
        public int getPressedColor() {
            return RTConfigTheme.accentHover();
        }

        @Override
        public float[] getNormalColorf() {
            int c = getNormalColor();
            return new float[]{ColorUtils.getRed(c) / 255f, ColorUtils.getGreen(c) / 255f, ColorUtils.getBlue(c) / 255f, ColorUtils.getAlpha(c) / 255f};
        }

        @Override
        public float[] getHoveredColorf() {
            int c = getHoveredColor();
            return new float[]{ColorUtils.getRed(c) / 255f, ColorUtils.getGreen(c) / 255f, ColorUtils.getBlue(c) / 255f, ColorUtils.getAlpha(c) / 255f};
        }

        @Override
        public float[] getPressedColorf() {
            return getHoveredColorf();
        }
    });
    private final ColorAnimation colorAnimation = new ColorAnimation(new ColorPalette(RTConfigTheme.controlBorder(), RTConfigTheme.controlBorder(), RTConfigTheme.controlBorder()) {
        @Override
        public int getNormalColor() {
            return RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 204);
        }

        @Override
        public int getHoveredColor() {
            return RTConfigTheme.controlBorder();
        }

        @Override
        public int getPressedColor() {
            return RTConfigTheme.controlBorder();
        }

        @Override
        public float[] getNormalColorf() {
            int c = getNormalColor();
            return new float[]{ColorUtils.getRed(c) / 255f, ColorUtils.getGreen(c) / 255f, ColorUtils.getBlue(c) / 255f, ColorUtils.getAlpha(c) / 255f};
        }

        @Override
        public float[] getHoveredColorf() {
            int c = getHoveredColor();
            return new float[]{ColorUtils.getRed(c) / 255f, ColorUtils.getGreen(c) / 255f, ColorUtils.getBlue(c) / 255f, ColorUtils.getAlpha(c) / 255f};
        }

        @Override
        public float[] getPressedColorf() {
            return getHoveredColorf();
        }
    }, 200);
    private final TextInputField textInputField;
    private boolean opened = false;
    private Scissor inputScissor = null;
    private Animation scrollAnimation = null;
    private float scrollTarget = 0;
    private long scrollTime = 0;
    private boolean mouseWasDown = false;
    private boolean dragging = false;
    private float yStart = 0;
    private float dragStartScroll = 0;
    private float scroll = 0;
    private InputHandler inputHandler;

    public ConfigDropdown(Field field, Object parent, String name, String description, String category, String subcategory, int size, String[] options) {
        super(field, parent, name, description, category, subcategory, size);
        this.originalOptions = options;
        this.options = new ArrayList<>(options.length);
        this.options.addAll(Arrays.asList(options));
        this.textInputField = new TextInputField((size == 1) ? 256 : 640, 32, "Search...", false, false, SVGs.SEARCH_SM, 12f);
    }

    public static ConfigDropdown create(Field field, Object parent) {
        Dropdown dropdown = field.getAnnotation(Dropdown.class);
        return new ConfigDropdown(field, parent, dropdown.name(), dropdown.description(), dropdown.category(), dropdown.subcategory(), dropdown.size(), dropdown.options());
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        this.inputHandler = inputHandler;
        final NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;
        if (!isEnabled()) nanoVGHelper.setAlpha(vg, 0.5f);
        nanoVGHelper.drawText(vg, RTConfigI18n.tr(name), x, y + 16, nameColor, 14f, Fonts.MEDIUM);

        boolean hovered;
        if (size == 1) hovered = inputHandler.isAreaHovered(x + 224, y, 256, 32) && isEnabled();
        else hovered = inputHandler.isAreaHovered(x + 352, y, 640, 32) && isEnabled();

        if (hovered && inputHandler.isClicked() || opened && inputHandler.isClicked(!dragging) &&
                (size == 1 && !inputHandler.isAreaHovered(x + 224, y + 40, 256, options.size() * 32, true) ||
                        size == 2 && !inputHandler.isAreaHovered(x + 352, y + 40, 640, options.size() * 32, true))) {
            opened = !opened;
            RTConfigClientBridge bridge = RTConfigClientBridge.get();
            if (bridge != null) bridge.playUiSound(opened ? 1.05f : 0.92f);
            if (!opened) {
                inputHandler.unblockDWheel();
                inputHandler.stopBlockingInput();
                if (inputScissor != null) inputHandler.stopBlock(inputScissor);
            } else {
                inputScissor = inputHandler.blockAllInput();
                textInputField.onClick();
                options.clear();
                String q = textInputField.getInput().toLowerCase(Locale.ROOT);
                for (String option : this.originalOptions) {
                    if (option.toLowerCase(Locale.ROOT).contains(q)
                            || cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(option).toLowerCase(Locale.ROOT).contains(q)) {
                        options.add(option);
                    }
                }
            }
            backgroundColor.setPalette(opened ? ColorPalette.PRIMARY : ColorPalette.SECONDARY);
        }
        if (opened) return;

        int selected = 0;
        try {
            selected = (int) get();
        } catch (IllegalAccessException ignored) {
        }
        if (selected < 0 || selected >= originalOptions.length) selected = 0;

        if (hovered && Platform.getMousePlatform().isButtonDown(0)) nanoVGHelper.setAlpha(vg, 0.8f);
        boolean monoDark = RTConfigTheme.isDarkMonoTheme();
        if (monoDark) {
            int bx = (size == 1) ? (x + 224) : (x + 352);
            int bw = (size == 1) ? 256 : 640;
            int fill = hovered ? 0xE6181B22 : 0xCC12141A;
            int border = hovered ? 0x88FFFFFF : 0x2EFFFFFF;
            nanoVGHelper.drawRoundedRect(vg, bx, y, bw, 32, fill, 10);
            nanoVGHelper.drawHollowRoundRect(vg, bx + 0.5f, y + 0.5f, bw - 1f, 31f, border, 10, 1.0f);
            nanoVGHelper.drawText(vg, RTConfigI18n.tr(originalOptions[selected]), bx + 14, y + 16, 0xFFF4F6FA, 13.5f, Fonts.MEDIUM);
            nanoVGHelper.drawSvg(vg, SVGs.CHEVRON_DOWN, bx + bw - 26, y + 8, 16, 16, hovered ? 0xFFFFFFFF : 0xB8FFFFFF);
        } else if (size == 1) {
            nanoVGHelper.drawRoundedRect(vg, x + 224, y, 256, 32, backgroundColor.getColor(hovered, hovered && Platform.getMousePlatform().isButtonDown(0)), 12);
            nanoVGHelper.drawText(vg, RTConfigI18n.tr(originalOptions[selected]), x + 236, y + 16, RTConfigTheme.text80(), 14f, Fonts.MEDIUM);
            nanoVGHelper.drawRoundedRect(vg, x + 452, y + 4, 24, 24, atomColor.getColor(hovered, false), 8);
            nanoVGHelper.drawSvg(vg, SVGs.DROPDOWN_LIST, x + 452, y + 4, 24, 24, RTConfigTheme.onAccent(255));
        } else {
            nanoVGHelper.drawRoundedRect(vg, x + 352, y, 640, 32, backgroundColor.getColor(hovered, hovered && Platform.getMousePlatform().isButtonDown(0)), 12);
            nanoVGHelper.drawText(vg, RTConfigI18n.tr(originalOptions[selected]), x + 364, y + 16, RTConfigTheme.text80(), 14f, Fonts.MEDIUM);
            nanoVGHelper.drawRoundedRect(vg, x + 964, y + 4, 24, 24, atomColor.getColor(hovered, false), 8);
            nanoVGHelper.drawSvg(vg, SVGs.DROPDOWN_LIST, x + 964, y + 4, 24, 24, RTConfigTheme.onAccent(255));
        }
        nanoVGHelper.setAlpha(vg, 1f);
    }

    @Override
    public void drawLast(long vg, int x, int y, InputHandler inputHandler) {
        super.drawLast(vg, x, y, inputHandler);
        if (!opened) {
            finishUpAndClose(false);
            return;
        }
        if (dragging) {
            inputHandler.blockAllInput();
        }
        final NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;

        boolean hovered;
        if (size == 1) hovered = inputHandler.isAreaHovered(x + 224, y, 256, 32, true);
        else hovered = inputHandler.isAreaHovered(x + 352, y, 640, 32, true);


        textInputField.setErrored(options.isEmpty());
        if (hovered && Platform.getMousePlatform().isButtonDown(0)) nanoVGHelper.setAlpha(vg, 0.8f);

        if (size == 1) {
            textInputField.draw(vg, x + 224, y, inputHandler);
        } else {
            textInputField.draw(vg, x + 352, y, inputHandler);
        }
        if (options.isEmpty()) {
            return;
        }

        float maxHeight;
        if (size == 1) {
            nanoVGHelper.setAlpha(vg, 1f);
            nanoVGHelper.drawRoundedRect(vg, x + 224, y + 40, 256, Math.min(options.size(), 10) * 32 + 8, RTConfigTheme.bgTooltip(), 12);
            nanoVGHelper.drawHollowRoundRect(vg, x + 223, y + 39, 258, Math.min(options.size(), 10) * 32 + 10, RTConfigTheme.controlBorder(), 12, 1);
            ScissorHelper scissorHelper = ScissorHelper.INSTANCE;
            Scissor scissor = null;
            if (options.size() > 10) {
                scissor = scissorHelper.scissor(vg, x + 224, y + 40, 256, 328);
            }
            inputHandler.unblockDWheel();
            scroll = scrollAnimation == null ? scrollTarget : scrollAnimation.get();
            maxHeight = options.size() * 32 + 8;
            float scrollWidth = Math.min(options.size(), 10) * 32 + 8;
            final float scrollBarLength = (scrollWidth / maxHeight) * scrollWidth;
            float dWheel = (float) inputHandler.getDWheel(true);
            if (dWheel != 0) {
                scrollTarget += dWheel * 0.25;

                if (scrollTarget > 0f) scrollTarget = 0f;
                else if (scrollTarget < -maxHeight + scrollWidth) scrollTarget = -maxHeight + scrollWidth;

                scrollAnimation = new EaseOutQuad(150, scroll, scrollTarget, false);
                scrollTime = System.currentTimeMillis();
            } else if (scrollAnimation != null && scrollAnimation.isFinished()) scrollAnimation = null;

            float optionY = y + 44 + scroll;
            for (String option : options) {
                int color = RTConfigTheme.text80();
                boolean optionHovered = inputHandler.isAreaHovered(x + 224, optionY, 252, 32, true);
                if (optionHovered && Platform.getMousePlatform().isButtonDown(0)) {
                    nanoVGHelper.drawRoundedRect(vg, x + 228, optionY + 2f, 248, 28, RTConfigTheme.accentPressed(), 8);
                    color = RTConfigTheme.onAccent(255);
                } else if (optionHovered) {
                    nanoVGHelper.drawRoundedRect(vg, x + 228, optionY + 2f, 248, 28, RTConfigTheme.accent(), 8);
                    color = RTConfigTheme.onAccent(255);
                }
                if (optionHovered && inputHandler.isClicked(!dragging)) {
                    try {
                        set(ArraysKt.indexOf(originalOptions, option));
                    } catch (IllegalAccessException ignored) {
                    }
                    RTConfigClientBridge bridge = RTConfigClientBridge.get();
                    if (bridge != null) bridge.playUiSound(1.12f);
                    opened = false;
                    backgroundColor.setPalette(ColorPalette.SECONDARY);
                    inputHandler.unblockDWheel();
                    if (inputScissor != null && !dragging) inputHandler.stopBlock(inputScissor);
                }

                nanoVGHelper.drawText(vg, RTConfigI18n.tr(option), x + 240, optionY + 18f, color, 14, Fonts.MEDIUM);
                optionY += 32;
            }

            if (scissor != null) scissorHelper.resetScissor(vg, scissor);

            if (dragging && !Platform.getMousePlatform().isButtonDown(0)) {
                dragging = false;
                inputHandler.stopBlockingInput();
            }
            if (!(scrollBarLength >= scrollWidth)) {
                final float scrollable = Math.max(1f, maxHeight - scrollWidth);
                final float thumbLen = Math.max(18f, scrollBarLength - 5f);
                final float trackSpan = Math.max(1f, (scrollWidth - 8f) - thumbLen);
                final float thumbY = y + 44f + (-scroll / scrollable) * trackSpan;
                final boolean isMouseDown = Platform.getMousePlatform().isButtonDown(0);
                final boolean scrollHover = inputHandler.isAreaHovered(x + 474, (int) thumbY, 12, (int) thumbLen, true);
                final boolean scrollTimePeriod = (System.currentTimeMillis() - scrollTime < 1000);
                if (scrollHover && isMouseDown && !mouseWasDown) {
                    yStart = inputHandler.mouseY();
                    dragStartScroll = scroll;
                    dragging = true;
                    scrollAnimation = null;
                }
                if (!isMouseDown) {
                    dragging = false;
                }
                mouseWasDown = isMouseDown;
                if (dragging) {
                    scrollTarget = dragStartScroll - ((inputHandler.mouseY() - yStart) / trackSpan) * scrollable;
                    if (scrollTarget > 0f) scrollTarget = 0f;
                    else if (scrollTarget < -scrollable) scrollTarget = -scrollable;
                    scroll = scrollTarget;
                    scrollAnimation = null;
                }
                final float drawThumbY = y + 44f + (-scroll / scrollable) * trackSpan;
                NanoVGHelper.INSTANCE.drawRoundedRect(vg, x + 476, drawThumbY, 4, thumbLen, colorAnimation.getColor(scrollHover || scrollTimePeriod, dragging), 4f);
            }
            if (inputHandler.isAreaHovered(x + 224, y + 40, 256, Math.min(options.size(), 10) * 32 + 8, true) && opened) {
                inputHandler.blockDWheel();
            }
        } else {

            nanoVGHelper.setAlpha(vg, 1f);
            nanoVGHelper.drawRoundedRect(vg, x + 352, y + 40, 640, Math.min(options.size(), 10) * 32 + 8, RTConfigTheme.bgTooltip(), 12);
            nanoVGHelper.drawHollowRoundRect(vg, x + 351, y + 39, 642, Math.min(options.size(), 10) * 32 + 10, RTConfigTheme.controlBorder(), 12, 1);
            ScissorHelper scissorHelper = ScissorHelper.INSTANCE;
            Scissor scissor = null;
            if (options.size() > 10) {
                scissor = scissorHelper.scissor(vg, x + 352, y + 40, 640, 328);
            }
            inputHandler.unblockDWheel();
            scroll = scrollAnimation == null ? scrollTarget : scrollAnimation.get();
            maxHeight = options.size() * 32 + 8;
            float scrollWidth = Math.min(options.size(), 10) * 32 + 8;
            final float scrollBarLength = (scrollWidth / maxHeight) * scrollWidth;
            float dWheel = (float) inputHandler.getDWheel(true);
            if (dWheel != 0) {
                scrollTarget += dWheel * 0.25;

                if (scrollTarget > 0f) scrollTarget = 0f;
                else if (scrollTarget < -maxHeight + scrollWidth) scrollTarget = -maxHeight + scrollWidth;

                scrollAnimation = new EaseOutQuad(150, scroll, scrollTarget, false);
                scrollTime = System.currentTimeMillis();
            } else if (scrollAnimation != null && scrollAnimation.isFinished()) scrollAnimation = null;

            float optionY = y + 44 + scroll;
            for (String option : options) {
                int color = RTConfigTheme.text80();
                boolean optionHovered = inputHandler.isAreaHovered(x + 352, optionY, 640, 36, true);
                if (optionHovered && Platform.getMousePlatform().isButtonDown(0)) {
                    nanoVGHelper.drawRoundedRect(vg, x + 356, optionY + 2, 632, 28, RTConfigTheme.accentPressed(), 8);
                    color = RTConfigTheme.onAccent(255);
                } else if (optionHovered) {
                    nanoVGHelper.drawRoundedRect(vg, x + 356, optionY + 2, 632, 28, RTConfigTheme.accent(), 8);
                    color = RTConfigTheme.onAccent(255);
                }

                nanoVGHelper.drawText(vg, RTConfigI18n.tr(option), x + 368, optionY + 18, color, 14, Fonts.MEDIUM);

                if (optionHovered && inputHandler.isClicked(!dragging)) {
                    try {
                        set(ArraysKt.indexOf(originalOptions, option));
                    } catch (IllegalAccessException ignored) {
                    }
                    RTConfigClientBridge bridge = RTConfigClientBridge.get();
                    if (bridge != null) bridge.playUiSound(1.12f);
                    opened = false;
                    backgroundColor.setPalette(ColorPalette.SECONDARY);
                    inputHandler.unblockDWheel();
                    if (inputScissor != null && !dragging) inputHandler.stopBlock(inputScissor);
                }
                optionY += 32;
            }


            if (scissor != null) scissorHelper.resetScissor(vg, scissor);

            if (dragging && !Platform.getMousePlatform().isButtonDown(0)) {
                dragging = false;
                inputHandler.stopBlockingInput();
            }
            if (!(scrollBarLength >= scrollWidth)) {
                final float scrollable = Math.max(1f, maxHeight - scrollWidth);
                final float thumbLen = Math.max(18f, scrollBarLength - 5f);
                final float trackSpan = Math.max(1f, (scrollWidth - 8f) - thumbLen);
                final float thumbY = y + 44f + (-scroll / scrollable) * trackSpan;
                final boolean isMouseDown = Platform.getMousePlatform().isButtonDown(0);
                final boolean scrollHover = inputHandler.isAreaHovered(x + 986, (int) thumbY, 12, (int) thumbLen, true);
                final boolean scrollTimePeriod = (System.currentTimeMillis() - scrollTime < 1000);
                if (scrollHover && isMouseDown && !mouseWasDown) {
                    yStart = inputHandler.mouseY();
                    dragStartScroll = scroll;
                    dragging = true;
                    scrollAnimation = null;
                }
                if (!isMouseDown) {
                    dragging = false;
                }
                mouseWasDown = isMouseDown;
                if (dragging) {
                    scrollTarget = dragStartScroll - ((inputHandler.mouseY() - yStart) / trackSpan) * scrollable;
                    if (scrollTarget > 0f) scrollTarget = 0f;
                    else if (scrollTarget < -scrollable) scrollTarget = -scrollable;
                    scroll = scrollTarget;
                    scrollAnimation = null;
                }
                final float drawThumbY = y + 44f + (-scroll / scrollable) * trackSpan;
                NanoVGHelper.INSTANCE.drawRoundedRect(vg, x + 988, drawThumbY, 4, thumbLen, colorAnimation.getColor(scrollHover || scrollTimePeriod, dragging), 4f);
            }
            if (inputHandler.isAreaHovered(x + 352, y + 40, 640, Math.min(options.size(), 10) * 32 + 8, true) && opened) {
                inputHandler.blockDWheel();
            }
        }
        nanoVGHelper.setAlpha(vg, 1f);
    }

    @Override
    public void keyTyped(char key, int keyCode) {
        super.keyTyped(key, keyCode);
        textInputField.keyTyped(key, keyCode);
        if (opened) {
            options.clear();
            String q = textInputField.getInput().toLowerCase(Locale.ROOT);
            for (String option : this.originalOptions) {
                if (option.toLowerCase(Locale.ROOT).contains(q)
                        || cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(option).toLowerCase(Locale.ROOT).contains(q)) {
                    options.add(option);
                }
            }
        }
    }

    @Override
    public int getHeight() {
        return 32;
    }

    @Override
    protected boolean shouldDrawDescription() {
        return super.shouldDrawDescription() && !opened;
    }

    @Override
    public void finishUpAndClose() {
        super.finishUpAndClose();
        finishUpAndClose(true);
    }

    private void finishUpAndClose(boolean unblock) {
        super.finishUpAndClose();
        textInputField.setInput("");
        scroll = 0;
        scrollTarget = 0;
        scrollTime = 0;
        scrollAnimation = null;
        if (unblock && inputHandler != null) {
            inputHandler.unblockDWheel();
            inputHandler.stopBlockingInput();
        }
    }
}
