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

import cc.polyfrost.oneconfig.config.annotations.Color;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.annotations.Text;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.TextRenderer;
import cc.polyfrost.oneconfig.renderer.font.Fonts;

import java.util.List;

public abstract class SingleTextHud extends TextHud {
    private transient String cachedRawValue = "";

    public SingleTextHud(String title, boolean enabled, float x, float y, float scale, boolean background, boolean rounded, float cornerRadius, float paddingX, float paddingY, OneColor bgColor, boolean border, float borderSize, OneColor borderColor) {
        super(enabled, x, y, scale, background, rounded, cornerRadius, paddingX, paddingY, bgColor, border, borderSize, borderColor);
        this.title = title;
    }

    public SingleTextHud(String title, boolean enabled, int x, int y) {
        this(title, enabled, x, y, 1f, true, false, 2, 5, 5, new OneColor(0, 0, 0, 120), false, 2, new OneColor(0, 0, 0));
    }

    public SingleTextHud(String title, boolean enabled) {
        this(title, enabled, 0, 0);
    }

    /**
     * This function is called every tick
     *
     * @return The new text
     */
    protected abstract String getText(boolean example);

    /**
     * This function is called every frame
     *
     * @return The new text, null to use the cached value
     */
    protected String getTextFrequent(boolean example) {
        return null;
    }

    /**
     * Optional override for dynamic value colors (e.g. Ping latency or FPS health).
     */
    protected int getValueColor(boolean example) {
        return color != null ? color.getRGB() : 0xFFFFFFFF;
    }

    /**
     * Optional override returning ARGB color for a glowing status dot before text, or 0 for none.
     */
    protected int getIndicatorDotColor(boolean example) {
        return 0;
    }

    protected int getEffectiveTitleColor() {
        if (cardStyle == 5) {
            return 0xFFFFAA00; // Classic Minecraft Gold
        }
        if (cardStyle == 6 && titleFollowsAccent) {
            return RTConfigTheme.rainbowColor(45f, 255);
        }
        if (titleFollowsAccent) {
            return RTConfigTheme.accentLight();
        }
        return titleColor != null ? titleColor.getRGB() : RTConfigTheme.accentLight();
    }

    @Override
    protected void getLines(List<String> lines, boolean example) {
        String raw = getText(example);
        cachedRawValue = raw == null ? "" : raw;
        lines.add(getCompleteText(cachedRawValue));
    }

    @Override
    protected void getLinesFrequent(List<String> lines, boolean example) {
        String text = getTextFrequent(example);
        if (text == null) return;
        cachedRawValue = text;
        lines.clear();
        lines.add(getCompleteText(text));
    }

    @Override
    public void draw(UMatrixStack matrices, float x, float y, float scale, boolean example) {
        if (lines == null || lines.isEmpty()) return;
        final String fullLine = lines.get(0) == null ? "" : lines.get(0);
        final int dotCol = getIndicatorDotColor(example);
        final boolean hasDot = dotCol != 0;
        final float dotSpace = hasDot ? 8.5f * scale : 0f;

        if (modernFont) {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            float fontSize = 9.5f * scale;
            int valRgb = getValueColor(example);
            int brRgb = bracketsColor != null ? bracketsColor.getRGB() : 0xFFFFFFFF;
            int titleRgb = getEffectiveTitleColor();

            String trimmedTitle = title == null ? "" : title.trim();
            boolean useSplit = splitTitleColor && !trimmedTitle.isEmpty();
            String prefixStr = "";
            String valueStr = fullLine;
            String suffixStr = "";
            if (useSplit) {
                String expectedLeft = trimmedTitle + ": ";
                String expectedRight = " " + trimmedTitle;
                if (titleLocation == 0 && fullLine.startsWith(expectedLeft)) {
                    prefixStr = expectedLeft;
                    valueStr = fullLine.substring(expectedLeft.length());
                } else if (titleLocation == 1 && fullLine.endsWith(expectedRight)) {
                    valueStr = fullLine.substring(0, fullLine.length() - expectedRight.length());
                    suffixStr = expectedRight;
                } else {
                    useSplit = false;
                }
            }

            final boolean fUseSplit = useSplit;
            final String fPrefix = prefixStr;
            final String fValue = valueStr;
            final String fSuffix = suffixStr;

            nvg.setupAndDraw(true, vg -> {
                if (modernWidthCache.size() > 64) {
                    modernWidthCache.clear();
                }
                float curX = x;
                float textY = y + 4.0f * scale;

                if (hasDot) {
                    float dotX = curX + 2.4f * scale;
                    nvg.drawCircle(vg, dotX, textY, 3.6f * scale, RTConfigTheme.withAlpha(dotCol, 68));
                    nvg.drawCircle(vg, dotX, textY, 2.2f * scale, dotCol);
                    curX += dotSpace;
                }

                if (brackets) {
                    float bw = nvg.getTextWidth(vg, "[", 9.5f, Fonts.SEMIBOLD);
                    modernWidthCache.put("[", bw);
                    drawModernText(nvg, vg, "[", curX, textY, brRgb, fontSize, scale, Fonts.SEMIBOLD);
                    curX += bw * scale;
                }

                if (fUseSplit) {
                    if (!fPrefix.isEmpty()) {
                        float pw = nvg.getTextWidth(vg, fPrefix, 9.5f, Fonts.BOLD);
                        modernWidthCache.put("B:" + fPrefix, pw);
                        drawModernText(nvg, vg, fPrefix, curX, textY, titleRgb, fontSize, scale, Fonts.BOLD);
                        curX += pw * scale;
                    }
                    if (!fValue.isEmpty()) {
                        float vw = nvg.getTextWidth(vg, fValue, 9.5f, Fonts.SEMIBOLD);
                        modernWidthCache.put(fValue, vw);
                        drawModernText(nvg, vg, fValue, curX, textY, valRgb, fontSize, scale, Fonts.SEMIBOLD);
                        curX += vw * scale;
                    }
                    if (!fSuffix.isEmpty()) {
                        float sw = nvg.getTextWidth(vg, fSuffix, 9.5f, Fonts.BOLD);
                        modernWidthCache.put("B:" + fSuffix, sw);
                        drawModernText(nvg, vg, fSuffix, curX, textY, titleRgb, fontSize, scale, Fonts.BOLD);
                        curX += sw * scale;
                    }
                } else {
                    float mw = nvg.getTextWidth(vg, fullLine, 9.5f, Fonts.SEMIBOLD);
                    modernWidthCache.put(fullLine, mw);
                    drawModernText(nvg, vg, fullLine, curX, textY, valRgb, fontSize, scale, Fonts.SEMIBOLD);
                    curX += mw * scale;
                }

                if (brackets) {
                    float bw2 = nvg.getTextWidth(vg, "]", 9.5f, Fonts.SEMIBOLD);
                    modernWidthCache.put("]", bw2);
                    drawModernText(nvg, vg, "]", curX, textY, brRgb, fontSize, scale, Fonts.SEMIBOLD);
                }
            });
            return;
        }

        float textX = x + dotSpace;
        if (brackets) {
            drawLine("[", textX, y, bracketsColor, scale);
            textX += getLineWidth("[", scale);
        }
        TextRenderer.drawScaledString(fullLine, textX, y, getValueColor(example), TextRenderer.TextType.toType(textType), scale);
        if (brackets) {
            textX += getLineWidth(fullLine, scale);
            drawLine("]", textX, y, bracketsColor, scale);
        }
    }

    protected void drawLine(String line, float x, float y, OneColor color, float scale) {
        TextRenderer.drawScaledString(line, x, y, color.getRGB(), TextRenderer.TextType.toType(textType), scale);
    }

    protected final String getCompleteText(String text) {
        boolean showTitle = title != null && !title.trim().isEmpty();
        StringBuilder builder = new StringBuilder();

        if (showTitle && titleLocation == 0) {
            builder.append(title.trim()).append(": ");
        }

        builder.append(text);

        if (showTitle && titleLocation == 1) {
            builder.append(" ").append(title.trim());
        }

        return builder.toString();
    }

    @Override
    protected float getWidth(float scale, boolean example) {
        if (lines == null || lines.isEmpty()) return 0f;
        String fullLine = lines.get(0) == null ? "" : lines.get(0);
        float dotSpace = getIndicatorDotColor(example) != 0 ? 8.5f * scale : 0f;
        if (!modernFont) {
            float w = brackets ? (getLineWidth("[", scale) + getLineWidth(fullLine, scale) + getLineWidth("]", scale)) : getLineWidth(fullLine, scale);
            return dotSpace + w;
        }
        String trimmedTitle = title == null ? "" : title.trim();
        boolean useSplit = splitTitleColor && !trimmedTitle.isEmpty();
        float contentW = 0f;
        if (useSplit) {
            String expectedLeft = trimmedTitle + ": ";
            String expectedRight = " " + trimmedTitle;
            if (titleLocation == 0 && fullLine.startsWith(expectedLeft)) {
                String v = fullLine.substring(expectedLeft.length());
                contentW = measureModernWidthWithFont(expectedLeft, Fonts.BOLD) * scale + measureModernBaseWidth(v) * scale;
            } else if (titleLocation == 1 && fullLine.endsWith(expectedRight)) {
                String v = fullLine.substring(0, fullLine.length() - expectedRight.length());
                contentW = measureModernBaseWidth(v) * scale + measureModernWidthWithFont(expectedRight, Fonts.BOLD) * scale;
            } else {
                contentW = getLineWidth(fullLine, scale);
            }
        } else {
            contentW = getLineWidth(fullLine, scale);
        }
        float brW = brackets ? (getLineWidth("[", scale) + getLineWidth("]", scale)) : 0f;
        return dotSpace + brW + contentW;
    }

    private float measureModernWidthWithFont(String text, cc.polyfrost.oneconfig.renderer.font.Font font) {
        if (text == null || text.isEmpty()) return 0f;
        String key = "B:" + text;
        Float cached = modernWidthCache.get(key);
        if (cached != null) return cached;
        final float[] measured = new float[1];
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> measured[0] = NanoVGHelper.INSTANCE.getTextWidth(vg, text, 9.5f, font));
        if (modernWidthCache.size() > 64) modernWidthCache.clear();
        modernWidthCache.put(key, measured[0]);
        return measured[0];
    }

    @Switch(
        name = "Split Color",
        description = "Use separate colors for the HUD title and value.",
        subcategory = "Text & Title"
    )
    public boolean splitTitleColor = true;

    @Switch(
        name = "Accent Title",
        description = "Automatically tint the title with your active UI theme accent.",
        subcategory = "Text & Title"
    )
    public boolean titleFollowsAccent = true;

    @Color(
        name = "Title Color",
        description = "Custom title color when Accent Title is off.",
        subcategory = "Text & Title"
    )
    public OneColor titleColor = new OneColor(225, 29, 46, 255);

    @Switch(
        name = "Brackets",
        description = "Wrap the HUD text inside square [brackets].",
        subcategory = "Text & Title"
    )
    protected boolean brackets = false;

    @Color(
        name = "Brackets Color",
        description = "Color of the square brackets around the HUD.",
        subcategory = "Text & Title"
    )
    protected OneColor bracketsColor = new OneColor(0xFFFFFFFF);

    @Text(
        name = "Title",
        description = "Label shown before or after the value (leave blank to hide).",
        subcategory = "Text & Title"
    )
    protected String title;

    @Dropdown(
        name = "Title Location",
        description = "Place the title to the left or right of the value.",
        subcategory = "Text & Title",
        options = {"Left", "Right"}
    )
    protected int titleLocation = 0;
}
