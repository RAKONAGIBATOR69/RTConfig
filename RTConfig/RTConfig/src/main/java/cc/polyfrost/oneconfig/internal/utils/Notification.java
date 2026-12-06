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

package cc.polyfrost.oneconfig.internal.utils;

import cc.polyfrost.oneconfig.gui.animations.*;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.Icon;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.MathUtils;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.utils.color.ColorUtils;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.Callable;

public final class Notification {
    private final String title;
    private final String message;
    private final Icon icon;
    private final Animation animation;
    private final Callable<Float> progressBar;
    private final Runnable action;
    private final InputHandler inputHandler = new InputHandler();
    private final ColorAnimation bgColor = new ColorAnimation(new ColorPalette(RTConfigTheme.bgMain(), RTConfigTheme.bgTooltip(), RTConfigTheme.bgCard()) {
        @Override
        public int getNormalColor() {
            return RTConfigTheme.bgMain();
        }

        @Override
        public int getHoveredColor() {
            return RTConfigTheme.bgTooltip();
        }

        @Override
        public int getPressedColor() {
            return RTConfigTheme.bgCard();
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
            int c = getPressedColor();
            return new float[]{ColorUtils.getRed(c) / 255f, ColorUtils.getGreen(c) / 255f, ColorUtils.getBlue(c) / 255f, ColorUtils.getAlpha(c) / 255f};
        }
    });
    private final ColorAnimation titleColor = new ColorAnimation(new ColorPalette(RTConfigTheme.text80(), RTConfigTheme.text100(), RTConfigTheme.text100()) {
        @Override
        public int getNormalColor() {
            return RTConfigTheme.text80();
        }

        @Override
        public int getHoveredColor() {
            return RTConfigTheme.text100();
        }

        @Override
        public int getPressedColor() {
            return RTConfigTheme.text100();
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
    private final ColorAnimation messageColor = new ColorAnimation(new ColorPalette(RTConfigTheme.text60(), RTConfigTheme.text90(), RTConfigTheme.text90()) {
        @Override
        public int getNormalColor() {
            return RTConfigTheme.text60();
        }

        @Override
        public int getHoveredColor() {
            return RTConfigTheme.text90();
        }

        @Override
        public int getPressedColor() {
            return RTConfigTheme.text90();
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
    private boolean hovered = false;

    public Notification(String title, String message, @Nullable Icon icon, float duration, @Nullable Callable<Float> progressBar, @Nullable Runnable action) {
        this.title = title;
        this.message = message;
        this.icon = icon;
        this.animation = new ChainedAnimation(
                new EaseInOutQuad(250, 0, 330, false),
                progressBar == null ? new DummyAnimation(330, duration) : new DummyAnimation(330, () -> progressBar.call() >= 1f),
                new EaseInOutQuad(250, 330, 0, false)
        );
        this.progressBar = progressBar;
        this.action = action;
    }

    public float draw(final long vg, float y, float scale, float deltaTime) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;

        renderer.scale(vg, scale, scale);
        inputHandler.scale(scale, scale);
        float cardW = 264f;
        float x = (UResolution.getWindowWidth() / scale - animation.get(hovered ? 0 : deltaTime) * (cardW + 16f) / 330f);
        float textX = icon == null ? x + 18f : x + 46f;
        float textMaxLength = icon == null ? cardW - 30f : cardW - 58f;
        float messageHeight = renderer.getWrappedStringHeight(vg, message, textMaxLength, 11f, 1.12f, Fonts.REGULAR);
        float height = getHeight(messageHeight);
        y -= height;
        hovered = inputHandler.isAreaHovered(x, y, cardW, height);
        if (hovered && inputHandler.isClicked() && action != null) action.run();
        int bgColor = RTConfigTheme.withAlpha(this.bgColor.getColor(hovered, hovered && inputHandler.isMouseDown()), 224);
        int titleColor = this.titleColor.getColor(hovered, hovered && inputHandler.isMouseDown());
        int messageColor = this.messageColor.getColor(hovered, hovered && inputHandler.isMouseDown());
        int borderColor = hovered ? RTConfigTheme.blend(RTConfigTheme.controlBorder(), RTConfigTheme.accent(), 0.45f) : RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 155);

        renderer.drawRoundedRect(vg, x, y, cardW, height, bgColor, 10f);
        renderer.drawHollowRoundRect(vg, x, y, cardW, height, borderColor, 10f, 0.9f);
        renderer.drawRoundedRect(vg, x + 7f, y + 10f, 2.2f, Math.max(12f, height - 20f), RTConfigTheme.accent(), 1.1f);

        if (icon != null) {
            float iconY = y + (height - (progressBar == null ? 0f : 4f)) / 2f - 10f;
            icon.draw(vg, x + 17f, iconY, 20f, 20f, RTConfigTheme.accent(), scale);
        }
        renderer.drawText(vg, title, textX, y + 19f, titleColor, 13f, Fonts.SEMIBOLD);
        renderer.drawWrappedString(vg, message, textX, y + 33f, textMaxLength, messageColor, 11f, 1.12f, Fonts.REGULAR);
        if (progressBar != null) {
            try {
                float progress = MathUtils.clamp(progressBar.call());
                float barX = x + 14f;
                float barY = y + height - 6f;
                float barW = cardW - 28f;
                renderer.drawRoundedRect(vg, barX, barY, barW, 2f, RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 120), 1f);
                if (barW * progress > 1.5f) {
                    renderer.drawRoundedRect(vg, barX, barY, barW * progress, 2f, RTConfigTheme.accent(), 1f);
                }
            } catch (Exception ignored) {
            }
        }
        renderer.resetTransform(vg);
        return height;
    }

    private float getHeight(float messageHeight) {
        float height = Math.max(48f, 41f + messageHeight);
        if (progressBar != null) height += 5f;
        return height;
    }

    public boolean isFinished() {
        return animation.isFinished();
    }
}
