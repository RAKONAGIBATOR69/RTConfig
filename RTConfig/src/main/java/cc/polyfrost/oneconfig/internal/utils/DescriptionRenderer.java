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

import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.EaseOutQuad;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class DescriptionRenderer {
    private static final NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;

    public static int drawDescription(
            long vg,
            int x,
            int y,
            @NotNull String description,
            @Nullable String warningDescription,
            @NotNull Supplier<Animation> animationSupplier,
            @NotNull Consumer<Animation> animationSetter,
            @Nullable SVG icon,
            boolean shouldDrawDescription,
            @NotNull DescriptionPosition position,
            @NotNull InputHandler inputHandler
    ) {
        Animation animation = animationSupplier.get();

        Animation targetAnim = null;
        if (animation.getEnd() != 1f && shouldDrawDescription) {
            targetAnim = new EaseOutQuad(150, animation.get(0), 1f, false);
        } else if (animation.getEnd() != 0f && !shouldDrawDescription) {
            targetAnim = new EaseOutQuad(150, animation.get(0), 0f, false);
        }
        if (targetAnim != null) {
            animation = targetAnim;
            animationSetter.accept(targetAnim);
        }

        if (!shouldDrawDescription && animation.isFinished()) return -1;

        float fontSize = 13.5f;
        float lineHeight = 1.18f;
        float wrapW = 340f;
        float textHeight;
        float textWidth;
        float[] descriptionBounds = nanoVGHelper.getWrappedStringBounds(vg, description, wrapW, fontSize, lineHeight, Fonts.MEDIUM);
        float[] warningBounds = new float[0];
        float descH = Math.max(fontSize, descriptionBounds[3] - descriptionBounds[1]);
        float descW = descriptionBounds[2] - descriptionBounds[0];
        float warnH = 0f;
        if (warningDescription == null) {
            textHeight = descH;
            textWidth = descW;
        } else {
            warningBounds = nanoVGHelper.getWrappedStringBounds(vg, warningDescription, wrapW, fontSize, lineHeight, Fonts.MEDIUM);
            warnH = Math.max(fontSize, warningBounds[3] - warningBounds[1]);
            textHeight = descH + warnH + 18f;
            textWidth = Math.max(descW, warningBounds[2] - warningBounds[0]);
        }

        float padLeft = 48f;
        float padRight = 18f;
        float padV = 12f;
        float cardW = Math.max(120f, textWidth + padLeft + padRight);
        float cardH = textHeight + padV * 2f;

        nanoVGHelper.setAlpha(vg, animation.get());

        switch (position) {
            case RIGHT:
                nanoVGHelper.translate(vg, -cardW, 0);
                break;
            case MIDDLE:
                nanoVGHelper.translate(vg, -(cardW * 0.5f), 0);
                break;
        }

        float cardY = y - cardH - 12f;
        int topBg = RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgTooltip(), RTConfigTheme.accent(), 0.08f), 242);
        int botBg = RTConfigTheme.withAlpha(RTConfigTheme.bgTooltip(), 238);
        int border = RTConfigTheme.blend(RTConfigTheme.controlBorder(), RTConfigTheme.accent(), 0.30f);

        nanoVGHelper.drawGradientRoundedRect(vg, x, cardY, cardW, cardH, topBg, botBg, 10f, NanoVGHelper.GradientDirection.DOWN);
        nanoVGHelper.drawGradientRoundedRect(vg, x + 1f, cardY + 1f, cardW - 2f, 12f, 0x16FFFFFF, 0x00FFFFFF, 9f, NanoVGHelper.GradientDirection.DOWN);
        nanoVGHelper.drawHollowRoundRect(vg, x + 0.5f, cardY + 0.5f, cardW - 1f, cardH - 1f, border, 10f, 1f);

        if (warningDescription != null) {
            float warnY = cardY + padV;
            nanoVGHelper.drawRoundedRect(vg, x + 12f, warnY - 1f, 24f, 24f, RTConfigTheme.withAlpha(0xFFEF4444, 34), 6f);
            nanoVGHelper.drawSvg(vg, SVGs.WARNING, x + 16f, warnY + 3f, 16f, 16f, ColorUtils.getColor(239, 68, 68));
            nanoVGHelper.drawWrappedString(vg, warningDescription, x + padLeft, warnY + 10f, wrapW, ColorUtils.getColor(248, 113, 113), fontSize, lineHeight, Fonts.MEDIUM);

            float sepY = warnY + warnH + 9f;
            nanoVGHelper.drawLine(vg, x + 14f, sepY, x + cardW - 14f, sepY, 1f, RTConfigTheme.divider());

            float descY = sepY + 9f;
            nanoVGHelper.drawRoundedRect(vg, x + 12f, descY - 1f, 24f, 24f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 28), 6f);
            nanoVGHelper.drawSvg(vg, (icon == null ? SVGs.INFO_ARROW : icon), x + 16f, descY + 3f, 16f, 16f, RTConfigTheme.accentLight());
            nanoVGHelper.drawWrappedString(vg, description, x + padLeft, descY + 10f, wrapW, RTConfigTheme.text85(), fontSize, lineHeight, Fonts.MEDIUM);
        } else {
            float descY = cardY + padV;
            float iconY = cardY + Math.max(padV - 1f, (cardH - 24f) * 0.5f);
            nanoVGHelper.drawRoundedRect(vg, x + 12f, iconY, 24f, 24f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 28), 6f);
            nanoVGHelper.drawSvg(vg, (icon == null ? SVGs.INFO_ARROW : icon), x + 16f, iconY + 4f, 16f, 16f, RTConfigTheme.accentLight());
            nanoVGHelper.drawWrappedString(vg, description, x + padLeft, descY + 10f, wrapW, RTConfigTheme.text85(), fontSize, lineHeight, Fonts.MEDIUM);
        }

        switch (position) {
            case RIGHT:
                nanoVGHelper.translate(vg, cardW, 0);
                break;
            case MIDDLE:
                nanoVGHelper.translate(vg, cardW * 0.5f, 0);
                break;
        }
        nanoVGHelper.setAlpha(vg, 1f);
        return (int) Math.ceil(cardH);
    }

    public enum DescriptionPosition {
        LEFT, MIDDLE, RIGHT
    }
}
