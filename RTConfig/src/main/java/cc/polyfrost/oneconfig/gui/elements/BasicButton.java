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

package cc.polyfrost.oneconfig.gui.elements;

import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.utils.color.ColorUtils;
import org.jetbrains.annotations.NotNull;

public class BasicButton extends BasicElement {

    protected String text;
    protected SVG icon1, icon2;
    private final int alignment;
    private final float fontSize, cornerRadius;
    private final float xSpacing, xPadding;
    private final int iconSize;
    public float x, y;
    public static final int ALIGNMENT_LEFT = 0;
    public static final int ALIGNMENT_CENTER = 2;
    public static final int ALIGNMENT_JUSTIFIED = 3;

    public static final int SIZE_32 = 32;
    public static final int SIZE_36 = 36;
    public static final int SIZE_40 = 40;
    public static final int SIZE_48 = 48;
    private boolean toggleable = false;
    private boolean activeTextHighlight = false;
    private Page page;
    private Runnable runnable;

    public BasicButton(int width, int size, int iconSize, int xSpacing, int xPadding, String text, SVG icon1, SVG icon2, int align, @NotNull ColorPalette colorPalette) {
        super(width, 32, colorPalette, true);
        if (text != null) this.text = text;
        if (icon1 != null) this.icon1 = icon1;
        if (icon2 != null) this.icon2 = icon2;
        this.colorPalette = colorPalette;
        this.alignment = align;
        this.cornerRadius = size == SIZE_48 ? 14f : 10f; // radius was originally 16f and 12f respectively, decreased both by two.
        // SIZE_48 doesn't seem to be used anywhere, so I'm not sure if this is correct.
        this.xSpacing = xSpacing;
        this.xPadding = xPadding;
        this.height = size;
        this.iconSize = iconSize;
        this.fontSize = size == SIZE_48 ? 20 : (float) (size / 2 - 4);
    }

    public BasicButton(int width, int size, String text, SVG icon1, SVG icon2, int align, @NotNull ColorPalette colorPalette) {
        this(width, size, size / 2, size == SIZE_48 ? 12 : 8, (size == SIZE_36 || size == SIZE_40) ? 16 : size == SIZE_48 ? 20 : 12, text, icon1, icon2, align, colorPalette);
    }

    public BasicButton(int width, int size, SVG icon, int align, @NotNull ColorPalette colorPalette) {
        this(width, size, null, icon, null, align, colorPalette);
    }

    public BasicButton(int width, int size, String text, int align, @NotNull ColorPalette colorPalette) {
        this(width, size, text, null, null, align, colorPalette);
    }

    @Override
    public void draw(long vg, float x, float y, InputHandler inputHandler) {
        NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;

        this.x = x;
        this.y = y;
        float contentWidth = 0f;
        int color;
        final boolean isMc = RTConfigTheme.isMinecraftTheme();
        final boolean isTertiary = (colorPalette == ColorPalette.TERTIARY || colorPalette == ColorPalette.TERTIARY_DESTRUCTIVE);
        final String displayText = this.text == null ? null : RTConfigI18n.tr(this.text);
        final boolean isIconOnly = (icon1 != null && icon2 == null && displayText == null && Math.abs(this.width - this.height) <= 4);

        final float drawH = (isMc || isTertiary) ? this.height : Math.max(18f, this.height * RTConfigTheme.buttonHeightScale());
        final float drawW = (isMc || isTertiary)
                ? this.width
                : (isIconOnly ? drawH : (alignment == ALIGNMENT_CENTER ? Math.max(24f, Math.min(this.width * 1.16f, this.width * RTConfigTheme.buttonWidthScale())) : this.width));
        final float drawX = (alignment == ALIGNMENT_CENTER || isIconOnly) ? (x + (this.width - drawW) * 0.5f) : x;
        final float drawY = y + (this.height - drawH) * 0.5f;
        final float drawRadius = (isMc || isTertiary) ? this.cornerRadius : RTConfigTheme.buttonCornerRadiusPx(drawH);
        final float drawFontSize = isMc ? fontSize : (fontSize * RTConfigTheme.buttonFontScale());

        final int origW = this.width;
        final int origH = this.height;
        this.width = Math.max(1, Math.round(drawW));
        this.height = Math.max(1, Math.round(drawH));
        try {
            this.update(drawX, drawY, inputHandler);
        } finally {
            this.width = origW;
            this.height = origH;
        }
        if (disabled) nanoVGHelper.setAlpha(vg, 0.5f);

        if (isMc && !isTertiary) {
            boolean isMossy = (colorPalette == ColorPalette.PRIMARY || toggled);
            boolean isHov = isHovered();
            RTConfigTheme.drawMinecraftCobbleButton(nanoVGHelper, vg, drawX, drawY, drawW, drawH, isMossy, isHov, disabled);
            if (isMossy) {
                color = isHov ? 0xFFFFFFFF : 0xFFE2FFE0;
            } else if (isHov) {
                color = 0xFFFFFFA0;
            } else if (disabled) {
                color = 0xFFA0A0A0;
            } else {
                color = 0xFFE0E0E0;
            }
        } else if (isTertiary) {
            if (activeTextHighlight) {
                color = RTConfigTheme.buttonTextColor(true, hovered, disabled, colorPalette == ColorPalette.TERTIARY_DESTRUCTIVE);
            } else {
                color = currentColor;
            }
        } else {
            boolean destructive = (colorPalette == ColorPalette.PRIMARY_DESTRUCTIVE || colorPalette == ColorPalette.SECONDARY_DESTRUCTIVE);
            boolean active = (colorPalette == ColorPalette.PRIMARY) || (toggleable && toggled);
            boolean useUnified = RTConfigTheme.isButtonSingleColor() || RTConfigTheme.isFullRgbTheme() || RTConfigTheme.isTransparentTheme();
            int fill = useUnified ? RTConfigTheme.buttonFill(active, hovered, pressed, disabled, destructive, currentColor) : currentColor;
            int glowStyle = RTConfigTheme.getButtonGlowStyle();
            if (!disabled && glowStyle != 2 && (active || hovered) && drawW >= 18f && drawH >= 14f) {
                int bloomBase = destructive ? 0xFFEF4444 : RTConfigTheme.accent();
                float gAlpha = active ? (hovered ? 0.9f : 0.55f) : 0.65f;
                nanoVGHelper.drawHollowRoundRect(vg, drawX - 1.6f, drawY - 1.6f, drawW + 3.2f, drawH + 3.2f,
                        RTConfigTheme.withAlpha(bloomBase, Math.round(gAlpha * 42f)), drawRadius + 1.6f, 1.8f);
                nanoVGHelper.drawHollowRoundRect(vg, drawX - 0.6f, drawY - 0.6f, drawW + 1.2f, drawH + 1.2f,
                        RTConfigTheme.withAlpha(destructive ? 0xFFFCA5A5 : RTConfigTheme.accentLight(), Math.round(gAlpha * 68f)), drawRadius + 0.6f, 1.1f);
            }
            nanoVGHelper.drawRoundedRect(vg, drawX, drawY, drawW, drawH, fill, drawRadius);
            if (!disabled && glowStyle == 0 && (active || hovered) && drawW >= 20f && drawH >= 14f) {
                long nowMs = System.currentTimeMillis();
                float phase = (float) (((nowMs + (Math.abs(this.hashCode()) % 17) * 260L) % 3100L) / 3100.0);
                float pulse = 0.5f + 0.5f * (float) Math.sin((nowMs / 1000.0) * 2.1 + (this.hashCode() & 7));
                int glintA = destructive ? 0xFFEF4444 : RTConfigTheme.accent();
                int glintB = destructive ? 0xFFF97316 : RTConfigTheme.accentLight();
                int glintC = RTConfigTheme.blend(glintA, 0xFFA855F7, 0.35f);
                int glintCore = RTConfigTheme.blend(glintB, 0xFFFFFFFF, 0.45f);
                float gHover = hovered ? 1.0f : 0.42f;
                float gAlpha = active ? 0.85f : 0.62f;
                nanoVGHelper.drawEnchantGlintOverlay(vg, drawX, drawY, drawW, drawH, drawRadius,
                        glintA, glintB, glintC, glintCore, 3, phase, pulse, gHover, gAlpha);
            }
            if (!disabled && !RTConfigTheme.isButtonSingleColor() && drawH >= 16f && drawW > drawRadius * 2.2f) {
                nanoVGHelper.drawGradientRoundedRect(vg, drawX + 1f, drawY + 1f, Math.max(2f, drawW - 2f), Math.min(10f, drawH * 0.42f),
                        RTConfigTheme.withAlpha(0xFFFFFFFF, active ? 30 : (hovered ? 26 : 12)),
                        0x00FFFFFF, Math.max(1f, drawRadius - 1f), NanoVGHelper.GradientDirection.DOWN);
                nanoVGHelper.drawLine(vg, drawX + drawRadius, drawY + 0.85f, drawX + drawW - drawRadius, drawY + 0.85f, 0.85f,
                        RTConfigTheme.withAlpha(active ? 0xFFFFFFFF : RTConfigTheme.accentLight(), active ? 62 : (hovered ? 58 : 16)));
            }
            int border = RTConfigTheme.buttonBorder(active, hovered, disabled, destructive);
            nanoVGHelper.drawHollowRoundRect(vg, drawX + 0.5f, drawY + 0.5f, drawW - 1f, drawH - 1f, border, drawRadius, 1.0f);
            if (useUnified) {
                color = RTConfigTheme.buttonTextColor(active, hovered, disabled, destructive);
            } else {
                int alpha = (int) (colorAnimation.getAlpha() * 255);
                if (active) {
                    color = RTConfigTheme.onAccent(alpha);
                } else if (destructive) {
                    color = ColorUtils.setAlpha(Colors.WHITE, alpha);
                } else {
                    color = RTConfigTheme.withAlpha(RTConfigTheme.text100(), alpha);
                }
            }
        }
        final float middle = drawX + drawW / 2f;
        final float middleYIcon = drawY + drawH / 2f - iconSize / 2f;
        final float middleYText = drawY + drawH / 2f + drawFontSize / 8f;
        if (displayText != null) {
            contentWidth += nanoVGHelper.getTextWidth(vg, displayText, drawFontSize, isMc ? Fonts.BOLD : Fonts.MEDIUM);
        }
        if (alignment == ALIGNMENT_CENTER) {
            if (icon1 != null && icon2 == null && displayText == null) {
                drawIcon(vg, icon1, middle - iconSize / 2f, middleYIcon, iconSize, iconSize, color);
            } else {
                if (icon1 != null)
                    contentWidth += iconSize + xSpacing;
                if (icon2 != null)
                    contentWidth += iconSize + xSpacing;
                if (displayText != null)
                    drawButtonText(nanoVGHelper, vg, displayText, middle - contentWidth / 2 + (icon1 == null ? 0 : iconSize + xSpacing), middleYText, color, drawFontSize, isMc);
                if (icon1 != null)
                    drawIcon(vg, icon1, middle - contentWidth / 2, middleYIcon, iconSize, iconSize, color);
                if (icon2 != null)
                    drawIcon(vg, icon2, middle + contentWidth / 2 - iconSize, middleYIcon, iconSize, iconSize, color);
            }
        } else if (alignment == ALIGNMENT_JUSTIFIED) {
            if (displayText != null)
                drawButtonText(nanoVGHelper, vg, displayText, middle - contentWidth / 2, middleYText, color, drawFontSize, isMc);
            if (icon1 != null)
                drawIcon(vg, icon1, drawX + xPadding, middleYIcon, iconSize, iconSize, color);
            if (icon2 != null)
                drawIcon(vg, icon2, drawX + drawW - xPadding - iconSize, middleYIcon, iconSize, iconSize, color);
        } else if (alignment == ALIGNMENT_LEFT) {
            contentWidth = xPadding;
            if (icon1 != null) {
                drawIcon(vg, icon1, drawX + contentWidth, middleYIcon, iconSize, iconSize, color);
                contentWidth += iconSize + xSpacing;
            }
            if (displayText != null) {
                drawButtonText(nanoVGHelper, vg, displayText, drawX + contentWidth, middleYText, color, drawFontSize, isMc);
            }
            if (icon2 != null)
                drawIcon(vg, icon2, drawX + drawW - xPadding - iconSize, middleYIcon, iconSize, iconSize, color);
        }
        if (disabled) {
            float restoreAlpha = (OneConfigGui.INSTANCE != null && OneConfigGui.INSTANCE.isDrawing()) ? OneConfigGui.INSTANCE.transparencyFactor : 1f;
            nanoVGHelper.setAlpha(vg, restoreAlpha);
        }
    }

    private void drawButtonText(NanoVGHelper nvg, long vg, String text, float tx, float ty, int col, float fSize, boolean isMc) {
        if (isMc) {
            nvg.drawText(vg, text, tx + 1f, ty + 1f, 0xFF181818, fSize, Fonts.BOLD);
            nvg.drawText(vg, text, tx, ty, col, fSize, Fonts.BOLD);
        } else {
            nvg.drawText(vg, text, tx, ty, col, fSize, Fonts.MEDIUM);
        }
    }

    /**
     * Override this method to perform transformations on the icon before it is drawn. <br>
     * Make sure to reset your transformations afterwards.
     */
    protected void drawIcon(long vg, SVG icon, float x, float y, float width, float height, int color) {
        NanoVGHelper.INSTANCE.drawSvg(vg, icon, x, y, width, height, color);
    }

    @Override
    public void onClick() {
        if (disabled) return;
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        if (bridge != null) bridge.playUiSound(1.0f);
        if (this.page != null && OneConfigGui.INSTANCE != null) {
            OneConfigGui.INSTANCE.openPage(page);
        } else if (this.runnable != null) {
            runnable.run();
        }
        if (toggleable && toggled) setColorPalette(ColorPalette.PRIMARY);
        else if (toggleable) setColorPalette(ColorPalette.SECONDARY);
    }

    @Override
    public void setToggled(boolean toggled) {
        this.toggled = toggled;
        if (toggled && toggleable) setColorPalette(ColorPalette.PRIMARY);
        else if (toggleable) setColorPalette(ColorPalette.SECONDARY);
    }

    public void setToggleable(boolean state) {
        this.toggleable = state;
    }

    public void setActiveTextHighlight(boolean activeTextHighlight) {
        this.activeTextHighlight = activeTextHighlight;
    }

    public void setClickAction(Page page) {
        this.page = page;
    }

    public void setClickAction(Runnable runnable) {
        this.runnable = runnable;
    }

    public Page getPage() {
        return page;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public void setLeftIcon(SVG icon) {
        icon1 = icon;
    }

    public void setRightIcon(SVG icon) {
        icon2 = icon;
    }

    public boolean hasClickAction() {
        return page != null || runnable != null;
    }
}
