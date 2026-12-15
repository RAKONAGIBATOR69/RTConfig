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
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.Stage;
import cc.polyfrost.oneconfig.events.event.TickEvent;
import cc.polyfrost.oneconfig.internal.hud.HudCore;
import cc.polyfrost.oneconfig.libs.eventbus.Subscribe;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.TextRenderer;
import cc.polyfrost.oneconfig.renderer.font.Fonts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class TextHud extends BasicHud {
    protected transient List<String> lines = new ArrayList<>();
    protected transient final Map<String, Float> modernWidthCache = new HashMap<>();
    private transient boolean lastRenderedExample = false;

    @Color(
            name = "Text Color",
            description = "Main color of the HUD value text.",
            subcategory = "Text & Title"
    )
    protected OneColor color = new OneColor(255, 255, 255);

    @Dropdown(
            name = "Text Shadow",
            description = "Shadow or outline edge behind the HUD text.",
            subcategory = "Text & Title",
            options = {"No Shadow", "Shadow", "Full Shadow"}
    )
    protected int textType = 1;

    @Switch(
            name = "Vector Font",
            description = "Use crisp anti-aliased vector typography instead of bitmap font.",
            subcategory = "Text & Title"
    )
    protected boolean modernFont = true;

    public TextHud(boolean enabled, float x, float y, float scale, boolean background, boolean rounded, float cornerRadius, float paddingX, float paddingY, OneColor bgColor, boolean border, float borderSize, OneColor borderColor) {
        super(enabled, x, y, scale, background, rounded, cornerRadius, paddingX, paddingY, bgColor, border, borderSize, borderColor);
        EventManager.INSTANCE.register(new TickHandler());
    }

    public TextHud(boolean enabled, int x, int y) {
        super(enabled, x, y);
        EventManager.INSTANCE.register(new TickHandler());
    }

    public TextHud(boolean enabled) {
        this(enabled, 0, 0);
    }

    /**
     * This function is called every tick
     *
     * @param lines Empty ArrayList to add your hud text too
     */
    protected abstract void getLines(List<String> lines, boolean example);

    /**
     * This function is called every frame
     *
     * @param lines The current lines of the hud
     */
    protected void getLinesFrequent(List<String> lines, boolean example) {
    }

    @Override
    public void draw(UMatrixStack matrices, float x, float y, float scale, boolean example) {
        if (lines == null || lines.isEmpty()) return;

        if (modernFont) {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            float fontSize = 9.5f * scale;
            nvg.setupAndDraw(true, vg -> {
                float textY = y + 4.0f * scale;
                int rgb = color != null ? color.getRGB() : 0xFFFFFFFF;
                if (modernWidthCache.size() > 64) {
                    modernWidthCache.clear();
                }
                for (String line : lines) {
                    String s = line == null ? "" : line;
                    modernWidthCache.put(s, nvg.getTextWidth(vg, s, 9.5f, Fonts.SEMIBOLD));
                    drawModernText(nvg, vg, s, x, textY, rgb, fontSize, scale, Fonts.SEMIBOLD);
                    textY += 12f * scale;
                }
            });
            return;
        }

        float textY = y;
        for (String line : lines) {
            drawLine(line, x, textY, scale);
            textY += 12 * scale;
        }
    }

    protected void drawModernText(NanoVGHelper nvg, long vg, String text, float x, float y, int rgb, float fontSize, float scale, cc.polyfrost.oneconfig.renderer.font.Font font) {
        if (text == null || text.isEmpty()) return;
        int alpha = (rgb >>> 24) & 0xFF;
        if (textType == 1) {
            int shadowCol = (Math.round(alpha * 0.48f) << 24);
            nvg.drawText(vg, text, x + 0.75f * scale, y + 0.75f * scale, shadowCol, fontSize, font);
        } else if (textType == 2) {
            int outCol = (Math.round(alpha * 0.62f) << 24);
            float off = 0.75f * scale;
            nvg.drawText(vg, text, x - off, y, outCol, fontSize, font);
            nvg.drawText(vg, text, x + off, y, outCol, fontSize, font);
            nvg.drawText(vg, text, x, y - off, outCol, fontSize, font);
            nvg.drawText(vg, text, x, y + off, outCol, fontSize, font);
        }
        nvg.drawText(vg, text, x, y, rgb, fontSize, font);
    }

    /**
     * Function that can be overwritten to implement different behavior easily
     *
     * @param line  The line
     * @param x     The X coordinate
     * @param y     The Y coordinate
     * @param scale The scale
     */
    protected void drawLine(String line, float x, float y, float scale) {
        TextRenderer.drawScaledString(line, x, y, color.getRGB(), TextRenderer.TextType.toType(textType), scale);
    }

    protected float measureModernBaseWidth(String line) {
        if (line == null || line.isEmpty()) return 0f;
        Float cached = modernWidthCache.get(line);
        if (cached != null) return cached;
        final float[] measured = new float[1];
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> measured[0] = NanoVGHelper.INSTANCE.getTextWidth(vg, line, 9.5f, Fonts.SEMIBOLD));
        if (modernWidthCache.size() > 64) modernWidthCache.clear();
        modernWidthCache.put(line, measured[0]);
        return measured[0];
    }

    /**
     * Function that can be overwritten to implement different behavior easily
     *
     * @param line The line
     * @return The width of the line (scaled accordingly)
     */
    protected float getLineWidth(String line, float scale) {
        if (modernFont) {
            return measureModernBaseWidth(line) * scale;
        }
        return Platform.getGLPlatform().getStringWidth(line) * scale;
    }

    @Override
    protected void preRender(boolean example) {
        if (lines == null) {
            lines = new ArrayList<>();
        }
        if (lines.isEmpty() || lastRenderedExample != example) {
            lines.clear();
            getLines(lines, example);
            lastRenderedExample = example;
        }
        getLinesFrequent(lines, example);
    }

    @Override
    protected float getWidth(float scale, boolean example) {
        if (lines == null || lines.isEmpty()) return 0f;
        float width = 0f;
        for (String line : lines) {
            width = Math.max(width, getLineWidth(line, scale));
        }
        return width;
    }

    @Override
    protected float getHeight(float scale, boolean example) {
        if (lines == null || lines.isEmpty()) return 0f;
        return Math.max(0f, (lines.size() * 12f - 4f) * scale);
    }

    @Override
    public boolean shouldDrawBackground() {
        return super.shouldDrawBackground() && lines != null && !lines.isEmpty();
    }

    private class TickHandler {
        @Subscribe
        private void onTick(TickEvent event) {
            if (event.stage != Stage.END || !isEnabled()) return;
            if (lines == null) lines = new ArrayList<>();
            lines.clear();
            lastRenderedExample = HudCore.editing;
            getLines(lines, lastRenderedExample);
        }
    }
}
