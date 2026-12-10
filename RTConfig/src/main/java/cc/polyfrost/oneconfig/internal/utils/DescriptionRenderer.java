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

        // Compute screen-safe coordinates inside the current 1280x800 GUI space (or screen bounds)
        float scale = cc.polyfrost.oneconfig.gui.OneConfigGui.getScaleFactor();
        float winW = Math.max(cardW + 24f, cc.polyfrost.oneconfig.libs.universal.UResolution.getWindowWidth() / Math.max(0.25f, scale));
        float winH = Math.max(cardH + 24f, cc.polyfrost.oneconfig.libs.universal.UResolution.getWindowHeight() / Math.max(0.25f, scale));
        float drawX = x;
        switch (position) {
            case RIGHT:
                drawX = x - cardW;
                break;
            case MIDDLE:
                drawX = x - (cardW * 0.5f);
                break;
            case LEFT:
            default:
                break;
        }
        drawX = Math.max(10f, Math.min(winW - cardW - 10f, drawX));

        float cardY = y - cardH - 12f;
        if (cardY < 10f) {
            // Flip cleanly below anchor if near top edge, and clamp to viewport
            cardY = Math.min(winH - cardH - 10f, y + 38f);
        }

        int topBg = RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgTooltip(), RTConfigTheme.accent(), 0.09f), 244);
        int botBg = RTConfigTheme.withAlpha(RTConfigTheme.bgTooltip(), 240);
        int border = RTConfigTheme.blend(RTConfigTheme.controlBorder(), RTConfigTheme.accent(), 0.34f);

        nanoVGHelper.drawGradientRoundedRect(vg, drawX, cardY, cardW, cardH, topBg, botBg, 10f, NanoVGHelper.GradientDirection.DOWN);
        nanoVGHelper.drawGradientRoundedRect(vg, drawX + 1f, cardY + 1f, cardW - 2f, 12f, 0x1AFFFFFF, 0x00FFFFFF, 9f, NanoVGHelper.GradientDirection.DOWN);
        nanoVGHelper.drawLine(vg, drawX + 10f, cardY + 0.9f, drawX + cardW - 10f, cardY + 0.9f, 0.9f, 0x36FFFFFF);
        nanoVGHelper.drawHollowRoundRect(vg, drawX + 0.5f, cardY + 0.5f, cardW - 1f, cardH - 1f, border, 10f, 1f);

        if (warningDescription != null) {
            float warnY = cardY + padV;
            nanoVGHelper.drawRoundedRect(vg, drawX + 12f, warnY - 1f, 24f, 24f, RTConfigTheme.withAlpha(0xFFEF4444, 34), 6f);
            nanoVGHelper.drawSvg(vg, SVGs.WARNING, drawX + 16f, warnY + 3f, 16f, 16f, ColorUtils.getColor(239, 68, 68));
            nanoVGHelper.drawWrappedString(vg, warningDescription, drawX + padLeft, warnY + 10f, wrapW, ColorUtils.getColor(248, 113, 113), fontSize, lineHeight, Fonts.MEDIUM);

            float sepY = warnY + warnH + 9f;
            nanoVGHelper.drawLine(vg, drawX + 14f, sepY, drawX + cardW - 14f, sepY, 1f, RTConfigTheme.divider());

            float descY = sepY + 9f;
            nanoVGHelper.drawRoundedRect(vg, drawX + 12f, descY - 1f, 24f, 24f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 30), 6f);
            nanoVGHelper.drawSvg(vg, (icon == null ? SVGs.INFO_ARROW : icon), drawX + 16f, descY + 3f, 16f, 16f, RTConfigTheme.accentLight());
            nanoVGHelper.drawWrappedString(vg, description, drawX + padLeft, descY + 10f, wrapW, RTConfigTheme.text85(), fontSize, lineHeight, Fonts.MEDIUM);
        } else {
            float descY = cardY + padV;
            float iconY = cardY + Math.max(padV - 1f, (cardH - 24f) * 0.5f);
            nanoVGHelper.drawRoundedRect(vg, drawX + 12f, iconY, 24f, 24f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 30), 6f);
            nanoVGHelper.drawSvg(vg, (icon == null ? SVGs.INFO_ARROW : icon), drawX + 16f, iconY + 4f, 16f, 16f, RTConfigTheme.accentLight());
            nanoVGHelper.drawWrappedString(vg, description, drawX + padLeft, descY + 10f, wrapW, RTConfigTheme.text85(), fontSize, lineHeight, Fonts.MEDIUM);
        }

        nanoVGHelper.setAlpha(vg, 1f);
        return (int) Math.ceil(cardH);
    }

    public enum DescriptionPosition {
        LEFT, MIDDLE, RIGHT
    }
}
