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

import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.Exclude;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;

/**
 * Basic HUD element with customizable background, border, visual style, shadow, padding, and corner radius.
 */
public abstract class BasicHud extends Hud {
    public boolean background = true;
    public boolean rounded = true;
    public float cornerRadius = 6f;
    public boolean border = true;
    public float borderSize = 1.1f;
    public float paddingX = 8f;
    public float paddingY = 5f;
    public OneColor bgColor = new OneColor(14, 10, 14, 210);
    public OneColor borderColor = new OneColor(225, 29, 46, 145);

    @Dropdown(
            name = "Card Style",
            description = "Visual style of the HUD panel.",
            subcategory = "Card Appearance",
            options = {"Classic Solid", "Frosted Glass", "Dark Gradient", "Neon Glow", "Accent Bar", "Minecraft Cobblestone", "Full RGB", "Transparent"}
    )
    public int cardStyle = 1;

    @Switch(
            name = "Drop Shadow",
            description = "Render a soft shadow beneath the HUD card.",
            subcategory = "Card Appearance",
            size = 2
    )
    public boolean dropShadow = false;

    @Exclude
    protected float defaultPaddingX = 8f;
    @Exclude
    protected float defaultPaddingY = 5f;

    public BasicHud(boolean enabled, float x, float y, float scale, boolean background, boolean rounded, float cornerRadius, float paddingX, float paddingY, OneColor bgColor, boolean border, float borderSize, OneColor borderColor) {
        super(enabled, x, y, scale);
        this.background = background;
        this.rounded = rounded;
        this.cornerRadius = cornerRadius;
        this.paddingX = paddingX;
        this.paddingY = paddingY;
        this.defaultPaddingX = paddingX;
        this.defaultPaddingY = paddingY;
        this.bgColor = bgColor;
        this.border = border;
        this.borderSize = borderSize;
        this.borderColor = borderColor;
    }

    public BasicHud(boolean enabled, float x, float y, float scale) {
        this(enabled, x, y, scale, true, true, 6f, 8f, 5f, new OneColor(14, 10, 14, 210), true, 1.1f, new OneColor(225, 29, 46, 145));
    }

    public BasicHud(boolean enabled, float x, float y) {
        this(enabled, x, y, 1f);
    }

    public BasicHud(boolean enabled) {
        this(enabled, 0f, 0f, 1f);
    }

    public BasicHud() {
        this(false, 0f, 0f, 1f);
    }

    protected boolean shouldDrawBackground() {
        return cardStyle != 7;
    }

    protected void drawBackground(float x, float y, float width, float height, float scale) {
        if (cardStyle == 7 || width <= 0.5f || height <= 0.5f) {
            return;
        }
        final int accent = cardStyle == 6 ? RTConfigTheme.rainbowColor(0f, 255) : RTConfigTheme.accent();
        final int accentDark = RTConfigTheme.blend(accent, 0xFF000000, 0.45f);
        final int baseBg = bgColor != null ? bgColor.getRGB() : 0xD20E0A0E;
        final int baseBorder = borderColor != null ? borderColor.getRGB() : RTConfigTheme.withAlpha(accent, 145);
        final float rad = rounded ? Math.min(cornerRadius * scale, Math.min(width, height) * 0.49f) : 0f;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            if (dropShadow && width > 2f && height > 2f) {
                nvg.drawDropShadow(vg, x, y + 1.0f * scale, width, height, 10f * scale, 1.2f * scale, rad);
            }

            if (cardStyle == 3) {
                int glowCol = RTConfigTheme.withAlpha(accent, 52);
                nvg.drawHollowRoundRect(vg, x - 1.0f * scale, y - 1.0f * scale, width + 2.0f * scale, height + 2.0f * scale, glowCol, rad + 1.0f * scale, 2.6f * scale);
            }

            if (cardStyle == 1) {
                int topCol = RTConfigTheme.blend(baseBg, 0xFFFFFFFF, 0.065f);
                int botCol = RTConfigTheme.blend(baseBg, 0xFF000000, 0.08f);
                drawStyledFill(nvg, vg, x, y, width, height, rad, topCol, botCol, true);
                if (width > 10f * scale && height > 4f * scale) {
                    float inset = Math.max(3f * scale, rad * 0.6f);
                    nvg.drawLine(vg, x + inset, y + 0.9f * scale, x + width - inset, y + 0.9f * scale, 0.9f * scale, 0x2AFFFFFF);
                }
            } else if (cardStyle == 2) {
                int topCol = RTConfigTheme.blend(baseBg, 0xFF060508, 0.20f);
                int botCol = RTConfigTheme.blend(baseBg, accentDark, 0.24f);
                drawStyledFill(nvg, vg, x, y, width, height, rad, topCol, botCol, true);
                if (width > 10f * scale && height > 4f * scale) {
                    float inset = Math.max(3f * scale, rad * 0.6f);
                    nvg.drawLine(vg, x + inset, y + 0.9f * scale, x + width - inset, y + 0.9f * scale, 0.8f * scale, 0x1EFFFFFF);
                }
            } else if (cardStyle == 3) {
                int topCol = RTConfigTheme.blend(baseBg, 0xFF050408, 0.25f);
                int botCol = RTConfigTheme.blend(baseBg, accentDark, 0.30f);
                drawStyledFill(nvg, vg, x, y, width, height, rad, topCol, botCol, true);
            } else if (cardStyle == 4) {
                int topCol = RTConfigTheme.blend(baseBg, 0xFF08060A, 0.14f);
                int botCol = RTConfigTheme.blend(baseBg, 0xFF040306, 0.28f);
                drawStyledFill(nvg, vg, x, y, width, height, rad, topCol, botCol, true);
                float barH = Math.max(4f * scale, height - 6f * scale);
                float barW = Math.max(1.8f, 2.2f * scale);
                nvg.drawRoundedRect(vg, x + 2.4f * scale, y + (height - barH) * 0.5f, barW, barH, accent, barW * 0.5f);
            } else if (cardStyle == 5) {
                RTConfigTheme.drawMinecraftStoneCard(nvg, vg, x, y, width, height, scale, baseBg, baseBorder);
            } else if (cardStyle == 6) {
                int bgAlpha = Math.max(140, Math.min(230, (baseBg >>> 24) & 0xFF));
                int rgb1 = RTConfigTheme.blend(RTConfigTheme.rainbowColor(0f, bgAlpha), 0xDD0B090E, 0.28f);
                int rgb2 = RTConfigTheme.blend(RTConfigTheme.rainbowColor(115f, bgAlpha), 0xDD0B090E, 0.28f);
                if (rounded && rad > 0.2f) {
                    nvg.drawGradientRoundedRect(vg, x, y, width, height, rgb1, rgb2, rad, NanoVGHelper.GradientDirection.RIGHT);
                } else {
                    nvg.drawGradientRect(vg, x, y, width, height, rgb1, rgb2, NanoVGHelper.GradientDirection.RIGHT);
                }
            } else {
                drawStyledFill(nvg, vg, x, y, width, height, rad, baseBg, baseBg, false);
            }

            if (cardStyle != 5 && (cardStyle == 6 || (border && borderSize > 0))) {
                float stroke = Math.max(0.75f, (cardStyle == 6 ? Math.max(1.1f, borderSize) : borderSize) * scale);
                float half = stroke * 0.5f;
                int bCol = cardStyle == 6
                        ? RTConfigTheme.rainbowColor(180f, 245)
                        : (cardStyle == 3 ? RTConfigTheme.withAlpha(accent, 225) : baseBorder);
                nvg.drawHollowRoundRect(
                        vg,
                        x + half,
                        y + half,
                        Math.max(1f, width - stroke),
                        Math.max(1f, height - stroke),
                        bCol,
                        Math.max(0f, rad - half),
                        stroke
                );
            }
        });
    }

    private void drawStyledFill(NanoVGHelper nvg, long vg, float x, float y, float w, float h, float rad, int col1, int col2, boolean gradient) {
        if (gradient) {
            if (rounded && rad > 0.2f) {
                nvg.drawGradientRoundedRect(vg, x, y, w, h, col1, col2, rad, NanoVGHelper.GradientDirection.DOWN);
            } else {
                nvg.drawGradientRect(vg, x, y, w, h, col1, col2, NanoVGHelper.GradientDirection.DOWN);
            }
        } else {
            if (rounded && rad > 0.2f) {
                nvg.drawRoundedRect(vg, x, y, w, h, col1, rad);
            } else {
                nvg.drawRect(vg, x, y, w, h, col1);
            }
        }
    }

    @Override
    public void drawAll(UMatrixStack matrices, boolean example) {
        if (position == null || (!example && !shouldShow())) return;
        preRender(example);
        float w = Math.max(0f, getWidth(scale, example));
        float h = Math.max(0f, getHeight(scale, example));
        position.setSize(w + paddingX * scale * 2f, h + paddingY * scale * 2f);
        if (shouldDrawBackground() && background) {
            drawBackground(position.getX(), position.getY(), position.getWidth(), position.getHeight(), scale);
        }
        draw(matrices, position.getX() + paddingX * scale, position.getY() + paddingY * scale, scale, example);
    }

    @Override
    public void resetPosition() {
        paddingX = defaultPaddingX;
        paddingY = defaultPaddingY;
        super.resetPosition();
    }

    @Override
    public void setScale(float scale, boolean example) {
        this.scale = scale;
        position.updateSizePosition(Math.max(0f, getWidth(scale, example)) + paddingX * scale * 2f, Math.max(0f, getHeight(scale, example)) + paddingY * scale * 2f);
    }
}
