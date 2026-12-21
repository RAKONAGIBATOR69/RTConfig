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

package cc.polyfrost.oneconfig.internal.renderer;

import cc.polyfrost.oneconfig.config.data.InfoType;
import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.FramebufferRenderEvent;
import cc.polyfrost.oneconfig.events.event.Stage;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.libs.eventbus.Subscribe;
import cc.polyfrost.oneconfig.libs.universal.UGraphics;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.TextRenderer;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.renderer.asset.Image;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.renderer.font.Font;
import cc.polyfrost.oneconfig.renderer.font.FontHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.utils.IOUtils;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.NetworkUtils;
import cc.polyfrost.oneconfig.utils.color.ColorUtils;
import org.lwjgl.BufferUtils;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVGGL2;
import org.lwjgl.opengl.GL11;

import java.nio.ByteBuffer;
import java.util.function.LongConsumer;

import static org.lwjgl.nanovg.NanoVG.*;

/**
 * Handles NanoVG rendering and wraps it in a more convenient interface.
 */
public final class NanoVGHelperImpl implements NanoVGHelper {
    private long vg = -1;
    private static int[] readingPixels = null;
    private static int[] readColors = new int[]{0};
    private boolean drawing = false;
    private boolean goingToCancel = false;

    //nanovg

    public NanoVGHelperImpl() {
        EventManager.INSTANCE.register(new Object() {
            @Subscribe
            private void onFramebufferRender(FramebufferRenderEvent event) {
                if (event.stage == Stage.END) {
                    if (drawing) {
                        if (goingToCancel) {
                            drawing = false;
                            goingToCancel = false;
                        } else {
                            goingToCancel = true;
                        }
                    }
                }
            }
        });
    }

    /**
     * Sets up rendering, calls the consumer with the NanoVG context, and then cleans up.
     *
     * @param consumer The consumer to call.
     * @see NanoVGHelperImpl#setupAndDraw(int, boolean, LongConsumer)
     */
    @Override
    public void setupAndDraw(LongConsumer consumer) {
        setupAndDraw(NanoVGGL2.NVG_ANTIALIAS, false, consumer);
    }
    /**
     * Sets up rendering, calls the consumer with the NanoVG context, and then cleans up.
     *
     * @param mcScaling Whether to render with Minecraft's scaling.
     * @param consumer The consumer to call.
     * @see NanoVGHelperImpl#setupAndDraw(int, boolean, LongConsumer)
     */
    @Override
    public void setupAndDraw(boolean mcScaling, LongConsumer consumer) {
        setupAndDraw(NanoVGGL2.NVG_ANTIALIAS, mcScaling, consumer);
    }

    /**
     * Sets up rendering, calls the consumer with the NanoVG context, and then cleans up.
     *
     * @param nvgFlags  The NanoVG flags.
     * @param mcScaling Whether to render with Minecraft's scaling.
     * @param consumer  The consumer to call.
     */
    @Override
    public void setupAndDraw(int nvgFlags, boolean mcScaling, LongConsumer consumer) {
        drawing = true;
        if (vg == -1) {
            vg = NanoVGGL2.nvgCreate(nvgFlags);
            if (vg == -1) {
                throw new RuntimeException("Failed to create nvg context");
            }
            FontHelper.INSTANCE.initialize(vg);
        }

        try {
            Platform.getGLPlatform().enableStencil();
        } catch (Exception e) {
            e.printStackTrace();
        }
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        Platform.getGLPlatform().beginShaderSafeGui();
        AssetHelper.INSTANCE.flushPendingFileMedia(vg);
        UGraphics.disableAlpha();

        if (mcScaling) {
            nvgBeginFrame(vg, (float) UResolution.getScaledWidth(), (float) UResolution.getScaledHeight(), (float) UResolution.getScaleFactor());
        } else {
            nvgBeginFrame(vg, UResolution.getWindowWidth(), UResolution.getWindowHeight(), 1);
        }

        try {
            consumer.accept(vg);
        } finally {
            try {
                nvgEndFrame(vg);
            } finally {
                Platform.getGLPlatform().endShaderSafeGui();
                UGraphics.enableAlpha();
                GL11.glPopAttrib();
                Platform.getGLPlatform().syncGlStateAfterAttribPop();
                drawing = false;
            }
        }

        if (readingPixels != null) {
            final int amount = readingPixels[2] * readingPixels[3];
            readColors = new int[amount];
            final ByteBuffer buf = BufferUtils.createByteBuffer(readingPixels[2] * readingPixels[3] * 4);
            GL11.glReadPixels(readingPixels[0], readingPixels[1], readingPixels[2], readingPixels[3], GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
            for (int i = 0; i < amount; i++)
                readColors[i] = ColorUtils.getColor(buf.get(), buf.get(), buf.get(), buf.get());
            readingPixels = null;
        }
    }

    /**
     * Draws a rectangle with the given parameters.
     *
     * @param vg     The NanoVG context.
     * @param x      The x position.
     * @param y      The y position.
     * @param width  The width.
     * @param height The height.
     * @param color  The color.
     */
    @Override
    public void drawRect(long vg, float x, float y, float width, float height, int color) {
        nvgBeginPath(vg);
        nvgRect(vg, x, y, width, height);
        NVGColor nvgColor = color(vg, color);
        nvgFill(vg);
        nvgColor.free();
    }

    /**
     * Draws a rounded rectangle with the given parameters.
     *
     * @param vg     The NanoVG context.
     * @param x      The x position.
     * @param y      The y position.
     * @param width  The width.
     * @param height The height.
     * @param color  The color.
     * @param radius The radius.
     */
    @Override
    public void drawRoundedRect(long vg, float x, float y, float width, float height, int color, float radius) {
        nvgBeginPath(vg);
        nvgRoundedRect(vg, x, y, width, height, radius);
        NVGColor nvgColor = color(vg, color);
        nvgFill(vg);
        nvgColor.free();
    }

    /**
     * Draw a rounded rectangle where every corner has a different radius
     *
     * @param vg       The NanoVG context
     * @param x        The x position.
     * @param y        The y position.
     * @param width    The width.
     * @param height   The height.
     * @param color    The color.
     * @param radiusTL Top left corner radius.
     * @param radiusTR Top right corner radius.
     * @param radiusBR Bottom right corner radius.
     * @param radiusBL Bottom left corner radius
     */
    public void drawRoundedRectVaried(long vg, float x, float y, float width, float height, int color, float radiusTL, float radiusTR, float radiusBR, float radiusBL) {
        nvgBeginPath(vg);
        nvgRoundedRectVarying(vg, x, y, width, height, radiusTL, radiusTR, radiusBR, radiusBL);
        NVGColor nvgColor = color(vg, color);
        nvgFill(vg);
        nvgColor.free();
    }

    /**
     * Draws a hollow rounded rectangle with the given parameters.
     *
     * @param vg        The NanoVG context.
     * @param x         The x position.
     * @param y         The y position.
     * @param width     The width.
     * @param height    The height.
     * @param color     The color.
     * @param radius    The radius.
     * @param thickness The thickness.
     */
    @Override
    public void drawHollowRoundRect(long vg, float x, float y, float width, float height, int color, float radius, float thickness) {
        float t = Math.max(0.5f, thickness);
        float safeW = Math.max(1f, width - t);
        float safeH = Math.max(1f, height - t);
        float half = t * 0.5f;
        float safeR = Math.max(0f, Math.min(radius, Math.min(safeW, safeH) * 0.5f));
        nvgBeginPath(vg);
        nvgRoundedRect(vg, x + half, y + half, safeW, safeH, safeR);
        nvgStrokeWidth(vg, t);
        NVGColor nvgColor = color(vg, color);
        nvgStrokeColor(vg, nvgColor);
        nvgStroke(vg);
        nvgColor.free();
    }

    /**
     * Draws a gradient rectangle with the given parameters.
     *
     * @param vg     The NanoVG context.
     * @param x      The x position.
     * @param y      The y position.
     * @param width  The width.
     * @param height The height.
     * @param color  The first color of the gradient.
     * @param color2 The second color of the gradient.
     */
    @Override
    public void drawGradientRect(long vg, float x, float y, float width, float height, int color, int color2, NanoVGHelper.GradientDirection direction) {
        NVGPaint bg = NVGPaint.create();
        nvgBeginPath(vg);
        nvgRect(vg, x, y, width, height);
        NVGColor nvgColor = color(vg, color);
        NVGColor nvgColor2 = color(vg, color2);
        final float[] pts = GradientDirection.getValues(x, y, width, height, direction);
        nvgFillPaint(vg, nvgLinearGradient(vg, pts[0], pts[1], pts[2], pts[3], nvgColor, nvgColor2, bg));
        nvgFillPaint(vg, bg);
        nvgFill(vg);
        nvgColor.free();
        nvgColor2.free();
    }

    /**
     * Draws a rounded gradient rectangle with the given parameters.
     *
     * @param vg     The NanoVG context.
     * @param x      The x position.
     * @param y      The y position.
     * @param width  The width.
     * @param height The height.
     * @param color  The first color of the gradient.
     * @param color2 The second color of the gradient.
     * @param radius The corner radius.
     */
    @Override
    public void drawGradientRoundedRect(long vg, float x, float y, float width, float height, int color, int color2, float radius, NanoVGHelper.GradientDirection direction) {
        NVGPaint bg = NVGPaint.create();
        nvgBeginPath(vg);
        nvgRoundedRect(vg, x, y, width, height, radius);
        NVGColor nvgColor = color(vg, color);
        NVGColor nvgColor2 = color(vg, color2);
        final float[] pts = GradientDirection.getValues(x, y, width, height, direction);
        nvgFillPaint(vg, nvgLinearGradient(vg, pts[0], pts[1], pts[2], pts[3], nvgColor, nvgColor2, bg));
        nvgFill(vg);
        nvgColor.free();
        nvgColor2.free();
    }

    /**
     * Draw a HSB box
     *
     * @param vg          The NanoVG context.
     * @param x           The x coordinate.
     * @param y           The y coordinate
     * @param width       The width.
     * @param height      The height.
     * @param colorTarget Hue color
     */
    @Override
    public void drawHSBBox(long vg, float x, float y, float width, float height, int colorTarget) {
        drawRoundedRect(vg, x, y, width, height, colorTarget, 8f);

        NVGPaint bg = NVGPaint.create();
        nvgBeginPath(vg);
        nvgRoundedRect(vg, x, y, width, height, 8f);
        NVGColor nvgColor = color(vg, -1);
        NVGColor nvgColor2 = color(vg, Colors.TRANSPARENT);
        nvgFillPaint(vg, nvgLinearGradient(vg, x, y, x + width, y, nvgColor, nvgColor2, bg));
        nvgFill(vg);
        nvgColor.free();
        nvgColor2.free();

        NVGPaint bg2 = NVGPaint.create();
        nvgBeginPath(vg);
        nvgRoundedRect(vg, x, y, width, height, 8f);
        NVGColor nvgColor3 = color(vg, Colors.TRANSPARENT);
        NVGColor nvgColor4 = color(vg, Colors.BLACK);
        nvgFillPaint(vg, nvgLinearGradient(vg, x, y, x, y + height, nvgColor3, nvgColor4, bg2));
        nvgFill(vg);
        nvgColor3.free();
        nvgColor4.free();
    }

    /**
     * Draws a circle with the given parameters.
     *
     * @param vg     The NanoVG context.
     * @param x      The x position.
     * @param y      The y position.
     * @param radius The radius.
     * @param color  The color.
     */
    @Override
    public void drawCircle(long vg, float x, float y, float radius, int color) {
        nvgBeginPath(vg);
        nvgCircle(vg, x, y, radius);
        NVGColor nvgColor = color(vg, color);
        nvgFill(vg);
        nvgColor.free();
    }

    @Override
    public void drawStar(long vg, float cx, float cy, float outerRadius, float innerRadius, int color, boolean filled) {
        float opticalCy = cy + outerRadius * 0.08f;
        nvgBeginPath(vg);
        for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2.0 + i * (Math.PI / 5.0);
            float r = (i % 2 == 0) ? outerRadius : innerRadius;
            float px = cx + (float) (Math.cos(angle) * r);
            float py = opticalCy + (float) (Math.sin(angle) * r);
            if (i == 0) {
                nvgMoveTo(vg, px, py);
            } else {
                nvgLineTo(vg, px, py);
            }
        }
        nvgClosePath(vg);
        NVGColor nvgColor = color(vg, color);
        if (filled) {
            nvgFill(vg);
        } else {
            nvgStrokeColor(vg, nvgColor);
            nvgStrokeWidth(vg, 1.25f);
            nvgStroke(vg);
        }
        nvgColor.free();
    }

    /**
     * Draws a hollow circle with the given parameters.
     *
     * @param vg        The NanoVG context.
     * @param x         The x position.
     * @param y         The y position.
     * @param radiusX   The x radius.
     * @param radiusY   The y radius.
     * @param color     The color.
     */
    @Override
    public void drawEllipse(long vg, float x, float y, float radiusX, float radiusY, int color) {
        nvgBeginPath(vg);
        nvgEllipse(vg, x, y, radiusX, radiusY);
        NVGColor nvgColor = color(vg, color);
        nvgFill(vg);
        nvgColor.free();
    }

    /**
     * Draws a hollow circle with the given parameters.
     *
     * @param vg        The NanoVG context.
     * @param x         The x position.
     * @param y         The y position.
     * @param radiusX   The x radius.
     * @param radiusY   The y radius.
     * @param color     The color.
     * @param thickness The thickness.
     */
    @Override
    public void drawHollowEllipse(long vg, float x, float y, float radiusX, float radiusY, int color, float thickness) {
        nvgBeginPath(vg);
        nvgEllipse(vg, x, y, radiusX, radiusY);
        nvgStrokeWidth(vg, Math.max(0.5f, thickness));
        NVGColor nvgColor = color(vg, color);
        nvgStrokeColor(vg, nvgColor);
        nvgStroke(vg);
        nvgColor.free();
    }

    @Override
    public void drawTriangle(long vg, float x1, float y1, float x2, float y2, float x3, float y3, int color) {
        nvgBeginPath(vg);
        nvgMoveTo(vg, x1, y1);
        nvgLineTo(vg, x2, y2);
        nvgLineTo(vg, x3, y3);
        nvgClosePath(vg);
        NVGColor nvgColor = color(vg, color);
        nvgFill(vg);
        nvgColor.free();
    }

    private static boolean needsNonLatinFallback(char ch) {
        return ch >= 0x0400;
    }

    private static boolean hasNonLatinFallbackChars(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            if (needsNonLatinFallback(s.charAt(i))) return true;
        }
        return false;
    }

    private Font resolveDirectFont(Font requested) {
        if (requested == null) requested = Fonts.REGULAR;
        if (RTConfigTheme.isSuppressGlobalFontOverride()
                || !RTConfigTheme.isApplyFontToUi()) {
            return requested;
        }
        int mode = RTConfigTheme.getGlobalFontMode();
        if (mode <= 0) return requested;
        if (requested == Fonts.HERO_DISPLAY || requested == Fonts.HERO_CYBER) {
            return requested;
        }
        switch (mode) {
            case 1:
                return Fonts.HERO_DISPLAY;
            case 2:
                return Fonts.HERO_CYBER;
            case 3:
            default:
                return requested;
        }
    }

    private static boolean shouldSplitNonLatinRuns(Font directFont, String text) {
        return (directFont == Fonts.HERO_DISPLAY || directFont == Fonts.HERO_CYBER)
                && hasNonLatinFallbackChars(text);
    }

    private static Font resolveInterFallback(Font requested) {
        if (requested != null && requested != Fonts.HERO_DISPLAY && requested != Fonts.HERO_CYBER) {
            return requested;
        }
        return Fonts.BOLD;
    }

    private Font resolveFontForText(Font requested, String text) {
        Font direct = resolveDirectFont(requested);
        if (shouldSplitNonLatinRuns(direct, text)) {
            return resolveInterFallback(requested);
        }
        return direct;
    }

    private float measureTextRunsWidth(long vg, String s, float size, Font primary, Font fallback) {
        if (s == null || s.isEmpty()) return 0f;
        float[] bounds = new float[4];
        float total = 0f;
        int start = 0;
        boolean curFb = needsNonLatinFallback(s.charAt(0));
        nvgFontSize(vg, size);
        for (int i = 1; i <= s.length(); i++) {
            boolean nextFb = (i < s.length()) ? needsNonLatinFallback(s.charAt(i)) : !curFb;
            if (i == s.length() || nextFb != curFb) {
                String seg = s.substring(start, i);
                nvgFontFace(vg, (curFb ? fallback : primary).getName());
                total += nvgTextBounds(vg, 0, 0, seg, bounds);
                start = i;
                curFb = nextFb;
            }
        }
        return total;
    }

    private void drawTextRuns(long vg, String s, float x, float y, float size, Font primary, Font fallback) {
        if (s == null || s.isEmpty()) return;
        float[] bounds = new float[4];
        float curX = x;
        int start = 0;
        boolean curFb = needsNonLatinFallback(s.charAt(0));
        nvgFontSize(vg, size);
        nvgTextAlign(vg, NVG_ALIGN_LEFT | NVG_ALIGN_MIDDLE);
        for (int i = 1; i <= s.length(); i++) {
            boolean nextFb = (i < s.length()) ? needsNonLatinFallback(s.charAt(i)) : !curFb;
            if (i == s.length() || nextFb != curFb) {
                String seg = s.substring(start, i);
                nvgFontFace(vg, (curFb ? fallback : primary).getName());
                nvgText(vg, curX, y, seg);
                curX += nvgTextBounds(vg, 0, 0, seg, bounds);
                start = i;
                curFb = nextFb;
            }
        }
    }

    /**
     * Draws a String with the given parameters.
     *
     * @param vg    The NanoVG context.
     * @param text  The text.
     * @param x     The x position.
     * @param y     The y position.
     * @param color The color.
     * @param size  The size.
     * @param font  The font.
     * @see cc.polyfrost.oneconfig.renderer.font.Font
     */
    @Override
    public void drawText(long vg, String text, float x, float y, int color, float size, Font font) {
        String translated = cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(text);
        String safe = translated == null ? "" : translated;
        nvgBeginPath(vg);
        nvgFontSize(vg, size);
        NVGColor nvgColor = color(vg, color);
        Font direct = resolveDirectFont(font);
        if (shouldSplitNonLatinRuns(direct, safe)) {
            drawTextRuns(vg, safe, x, y, size, direct, resolveInterFallback(font));
        } else {
            nvgFontFace(vg, direct.getName());
            nvgTextAlign(vg, NVG_ALIGN_LEFT | NVG_ALIGN_MIDDLE);
            nvgText(vg, x, y, safe);
        }
        nvgColor.free();
    }

    /**
     * Draws a centered String with the given parameters.
     *
     * @param vg    The NanoVG context.
     * @param text  The text.
     * @param x     The x position.
     * @param y     The y position.
     * @param color The color.
     * @param size  The size.
     * @param font  The font.
     * @see cc.polyfrost.oneconfig.renderer.font.Font
     */
    @Override
    public void drawCenteredText(long vg, String text, float x, float y, int color, float size, Font font) {
        String translated = cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(text);
        String safe = translated == null ? "" : translated;
        nvgBeginPath(vg);
        nvgFontSize(vg, size);
        NVGColor nvgColor = color(vg, color);
        Font direct = resolveDirectFont(font);
        if (shouldSplitNonLatinRuns(direct, safe)) {
            Font fallback = resolveInterFallback(font);
            float totalW = measureTextRunsWidth(vg, safe, size, direct, fallback);
            drawTextRuns(vg, safe, x - totalW * 0.5f, y, size, direct, fallback);
        } else {
            nvgFontFace(vg, direct.getName());
            nvgTextAlign(vg, NVG_ALIGN_CENTER | NVG_ALIGN_MIDDLE);
            nvgText(vg, x, y, safe);
        }
        nvgColor.free();
    }

    @Override
    public void drawWrappedString(long vg, String text, float x, float y, float width, int color, float size, Font font) {
        String translated = cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(text);
        String safe = translated == null ? "" : translated;
        nvgBeginPath(vg);
        nvgFontSize(vg, size);
        nvgFontFace(vg, resolveFontForText(font, safe).getName());
        nvgTextAlign(vg, NVG_ALIGN_LEFT | NVG_ALIGN_MIDDLE); // Align top because center is weird with wrapping
        NVGColor nvgColor = color(vg, color);
        nvgTextBox(vg, x, y, width, safe);
        nvgColor.free();
    }

    /**
     * Draws a String wrapped at the given width, with the given parameters.
     *
     * @param vg         The NanoVG context.
     * @param text       The text.
     * @param x          The x position.
     * @param y          The y position.
     * @param width      The width.
     * @param color      The color.
     * @param size       The size.
     * @param lineHeight The line height.
     * @param font       The font.
     */
    @Override
    public void drawWrappedString(long vg, String text, float x, float y, float width, int color, float size, float lineHeight, Font font) {
        String translated = cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(text);
        String safe = translated == null ? "" : translated;
        nvgBeginPath(vg);
        nvgFontSize(vg, size);
        nvgFontFace(vg, resolveFontForText(font, safe).getName());
        nvgTextLineHeight(vg, lineHeight);
        nvgTextAlign(vg, NVG_ALIGN_LEFT | NVG_ALIGN_MIDDLE); // Align top because center is weird with wrapping
        NVGColor nvgColor = color(vg, color);
        nvgTextBox(vg, x, y, width, safe);
        nvgColor.free();
    }

    @Override
    public float[] getWrappedStringBounds(long vg, String text, float width, float fontSize, Font font) {
        String translated = cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(text);
        String safe = translated == null ? "" : translated;
        float[] bounds = new float[4];
        nvgFontSize(vg, fontSize);
        nvgFontFace(vg, resolveFontForText(font, safe).getName());
        nvgTextBoxBounds(vg, 0, 0, width, safe, bounds);
        return bounds;
    }

    @Override
    public float[] getWrappedStringBounds(long vg, String text, float width, float fontSize, float lineHeight, Font font) {
        String translated = cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(text);
        String safe = translated == null ? "" : translated;
        float[] bounds = new float[4];
        nvgFontSize(vg, fontSize);
        nvgFontFace(vg, resolveFontForText(font, safe).getName());
        nvgTextLineHeight(vg, lineHeight);
        nvgTextBoxBounds(vg, 0, 0, width, safe, bounds);
        return bounds;
    }

    @Override
    public float getWrappedStringHeight(long vg, String text, float width, float fontSize, float lineHeight, Font font) {
        String translated = cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(text);
        String safe = translated == null ? "" : translated;
        float[] bounds = new float[4];
        nvgFontSize(vg, fontSize);
        nvgFontFace(vg, resolveFontForText(font, safe).getName());
        nvgTextLineHeight(vg, lineHeight);
        nvgTextBoxBounds(vg, 0, 0, width, safe, bounds);
        return bounds[3] - bounds[1];
    }

    @Override
    public float getWrappedStringWidth(long vg, String text, float width, float fontSize, Font font) {
        String translated = cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(text);
        String safe = translated == null ? "" : translated;
        float[] bounds = new float[4];
        nvgFontSize(vg, fontSize);
        nvgFontFace(vg, resolveFontForText(font, safe).getName());
        nvgTextBoxBounds(vg, 0, 0, width, safe, bounds);
        return bounds[2] - bounds[0];
    }

    @Override
    public float getWrappedStringWidth(long vg, String text, float width, float fontSize, float lineHeight, Font font) {
        String translated = cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(text);
        String safe = translated == null ? "" : translated;
        float[] bounds = new float[4];
        nvgFontSize(vg, fontSize);
        nvgFontFace(vg, resolveFontForText(font, safe).getName());
        nvgTextLineHeight(vg, lineHeight);
        nvgTextBoxBounds(vg, 0, 0, width, safe, bounds);
        return bounds[2] - bounds[0];
    }

    /**
     * Draw a formatted URL (a string in blue with an underline) that when clicked, opens the given text.
     *
     * <p><b>This does NOT scale to Minecraft's GUI scale!</b></p>
     *
     * @see NanoVGHelperImpl#drawText(long, String, float, float, int, float, Font)
     * @see InputHandler#isAreaClicked(float, float, float, float)
     */
    @Override
    public void drawURL(long vg, String url, float x, float y, float size, Font font, InputHandler inputHandler) {
        drawText(vg, url, x, y, cc.polyfrost.oneconfig.internal.theme.RTConfigTheme.accentHover(), size, font);
        float length = getTextWidth(vg, url, size, font);
        drawRect(vg, x, y + size / 2, length, 1, cc.polyfrost.oneconfig.internal.theme.RTConfigTheme.accentHover());
        if (inputHandler.isAreaClicked((int) (x - 2), (int) (y - 1), (int) (length + 4), (int) (size / 2 + 3))) {
            NetworkUtils.browseLink(url);
        }
    }

    /**
     * Draws an image with the provided file path.
     *
     * @param vg       The NanoVG context.
     * @param filePath The file path.
     * @param x        The x position.
     * @param y        The y position.
     * @param width    The width.
     * @param height   The height.
     * @see NanoVGHelperImpl#drawImage(long, String, float, float, float, float, int)
     */
    @Override
    @Deprecated
    public void drawImage(long vg, String filePath, float x, float y, float width, float height) {
        drawImage(vg, filePath, x, y, width, height, IOUtils.class);
    }

    @Override
    public void drawImage(long vg, String filePath, float x, float y, float width, float height, Class<?> clazz) {
        AssetHelper assetHelper = AssetHelper.INSTANCE;
        if (assetHelper.loadImage(vg, filePath, clazz)) {
            NVGPaint imagePaint = NVGPaint.calloc();
            int image = assetHelper.getImage(filePath);
            nvgBeginPath(vg);
            nvgImagePattern(vg, x, y, width, height, 0, image, 1, imagePaint);
            nvgRect(vg, x, y, width, height);
            nvgFillPaint(vg, imagePaint);
            nvgFill(vg);
            imagePaint.free();
        }
    }

    @Override
    @Deprecated
    public void drawImage(long vg, String filePath, float x, float y, float width, float height, int color) {
        drawImage(vg, filePath, x, y, width, height, color, IOUtils.class);
    }

    @Override
    public void drawImage(long vg, String filePath, float x, float y, float width, float height, int color, Class<?> clazz) {
        AssetHelper assetHelper = AssetHelper.INSTANCE;
        if (assetHelper.loadImage(vg, filePath, clazz)) {
            NVGPaint imagePaint = NVGPaint.calloc();
            int image = assetHelper.getImage(filePath);
            nvgBeginPath(vg);
            nvgImagePattern(vg, x, y, width, height, 0, image, 1, imagePaint);
            drawImageCommon(vg, x, y, width, height, color, imagePaint);
            imagePaint.free();
        }
    }

    /**
     * <b>Important:</b> You must free {@code imagePaint} yourself!
     */
    private void drawImageCommon(long vg, float x, float y, float width, float height, int color, NVGPaint imagePaint) {
        nvgRGBA((byte) (color >> 16 & 0xFF), (byte) (color >> 8 & 0xFF), (byte) (color & 0xFF), (byte) (color >> 24 & 0xFF), imagePaint.innerColor());
        nvgRect(vg, x, y, width, height);
        nvgFillPaint(vg, imagePaint);
        nvgFill(vg);
    }

    /**
     * Draws an image with the provided file path and parameters.
     *
     * @see NanoVGHelperImpl#drawImage(long, String, float, float, float, float)
     */
    public void drawImage(long vg, Image image, float x, float y, float width, float height) {
        AssetHelper assetHelper = AssetHelper.INSTANCE;
        if (assetHelper.loadImage(vg, image)) {
            drawImage(vg, image.filePath, x, y, width, height, image.getClass());
        }
    }

    /**
     * Draws an image with the provided file path and parameters.
     *
     * @see NanoVGHelperImpl#drawImage(long, String, float, float, float, float, int)
     */
    @Override
    public void drawImage(long vg, Image image, float x, float y, float width, float height, int color) {
        AssetHelper assetHelper = AssetHelper.INSTANCE;
        if (assetHelper.loadImage(vg, image)) {
            drawImage(vg, image.filePath, x, y, width, height, color, image.getClass());
        }
    }

    /**
     * Draws a rounded image with the provided file path and parameters.
     *
     * @param vg       The NanoVG context.
     * @param filePath The file path.
     * @param x        The x position.
     * @param y        The y position.
     * @param width    The width.
     * @param height   The height.
     * @param radius   The radius.
     */
    @Override
    @Deprecated
    public void drawRoundImage(long vg, String filePath, float x, float y, float width, float height, float radius) {
        drawRoundImage(vg, filePath, x, y, width, height, radius, IOUtils.class);
    }

    @Override
    public void drawRoundImage(long vg, String filePath, float x, float y, float width, float height, float radius, Class<?> clazz) {
        AssetHelper assetHelper = AssetHelper.INSTANCE;
        if (assetHelper.loadImage(vg, filePath, clazz)) {
            NVGPaint imagePaint = NVGPaint.calloc();
            int image = assetHelper.getImage(filePath);
            nvgBeginPath(vg);
            nvgImagePattern(vg, x, y, width, height, 0, image, 1, imagePaint);
            nvgRoundedRect(vg, x, y, width, height, radius);
            nvgFillPaint(vg, imagePaint);
            nvgFill(vg);
            imagePaint.free();
        }
    }

    /**
     * Draws a rounded image with the provided file path and parameters.
     *
     * @see NanoVGHelperImpl#drawRoundImage(long, String, float, float, float, float, float)
     */
    @Override
    @Deprecated
    public void drawRoundImage(long vg, Image image, float x, float y, float width, float height, float radius) {
        if (AssetHelper.INSTANCE.loadImage(vg, image)) {
            drawRoundImage(vg, image.filePath, x, y, width, height, radius, image.getClass());
        }
    }

    @Override
    public boolean drawFileImage(long vg, String cacheKey, String filePath, float x, float y, float width, float height, float radius, float alpha, int maxDim) {
        if (vg <= 0 || width <= 0f || height <= 0f) return false;
        AssetHelper assetHelper = AssetHelper.INSTANCE;
        if (!assetHelper.loadFileMedia(vg, cacheKey, filePath, maxDim)) {
            return false;
        }
        int imageId = assetHelper.getDynamicImage(vg, cacheKey);
        if (imageId <= 0) return false;
        NVGPaint imagePaint = NVGPaint.calloc();
        try {
            nvgBeginPath(vg);
            nvgImagePattern(vg, x, y, width, height, 0f, imageId, Math.max(0f, Math.min(1f, alpha)), imagePaint);
            if (radius > 0f) {
                nvgRoundedRect(vg, x, y, width, height, radius);
            } else {
                nvgRect(vg, x, y, width, height);
            }
            nvgFillPaint(vg, imagePaint);
            nvgFill(vg);
            return true;
        } finally {
            imagePaint.free();
        }
    }

    @Override
    public boolean drawFileImageCover(long vg, String cacheKey, String filePath, float x, float y, float width, float height, float radius, float alpha, int maxDim) {
        if (vg <= 0 || width <= 0f || height <= 0f) return false;
        AssetHelper assetHelper = AssetHelper.INSTANCE;
        if (!assetHelper.loadFileMedia(vg, cacheKey, filePath, maxDim)) {
            return false;
        }
        int imageId = assetHelper.getDynamicImage(vg, cacheKey);
        int[] dims = assetHelper.getDynamicImageSize(cacheKey);
        if (imageId <= 0 || dims == null || dims[0] <= 0 || dims[1] <= 0) return false;

        float srcW = dims[0];
        float srcH = dims[1];
        float scale = Math.max(width / srcW, height / srcH);
        float drawW = srcW * scale;
        float drawH = srcH * scale;
        float drawX = x + (width - drawW) / 2f;
        float drawY = y + (height - drawH) / 2f;

        NVGPaint imagePaint = NVGPaint.calloc();
        try {
            nvgBeginPath(vg);
            nvgImagePattern(vg, drawX, drawY, drawW, drawH, 0f, imageId, Math.max(0f, Math.min(1f, alpha)), imagePaint);
            if (radius > 0f) {
                nvgRoundedRect(vg, x, y, width, height, radius);
            } else {
                nvgRect(vg, x, y, width, height);
            }
            nvgFillPaint(vg, imagePaint);
            nvgFill(vg);
            return true;
        } finally {
            imagePaint.free();
        }
    }

    /**
     * Get the width of the provided String.
     *
     * @param vg       The NanoVG context.
     * @param text     The text.
     * @param fontSize The font size.
     * @param font     The font.
     * @return The width of the text.
     */
    @Override
    public float getTextWidth(long vg, String text, float fontSize, Font font) {
        String translated = cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n.tr(text);
        String safe = translated == null ? "" : translated;
        Font direct = resolveDirectFont(font);
        if (shouldSplitNonLatinRuns(direct, safe)) {
            return measureTextRunsWidth(vg, safe, fontSize, direct, resolveInterFallback(font));
        }
        float[] bounds = new float[4];
        nvgFontSize(vg, fontSize);
        nvgFontFace(vg, direct.getName());
        return nvgTextBounds(vg, 0, 0, safe, bounds);
    }

    /**
     * Draws a line with the provided parameters.
     *
     * @param vg    The NanoVG context.
     * @param x     The x position.
     * @param y     The y position.
     * @param endX  The end x position.
     * @param endY  The end y position.
     * @param width The width.
     * @param color The color.
     */
    @Override
    public void drawLine(long vg, float x, float y, float endX, float endY, float width, int color) {
        nvgBeginPath(vg);
        nvgMoveTo(vg, x, y);
        nvgLineTo(vg, endX, endY);
        NVGColor nvgColor = color(vg, color);
        nvgStrokeColor(vg, nvgColor);
        nvgStrokeWidth(vg, width);
        nvgStroke(vg);
        nvgColor.free();
    }

    /**
     * Draw a drop shadow.
     * <a href="https://github.com/SpinyOwl/legui/blob/develop/LICENSE">Adapted from legui under MIT license</a>
     *
     * @param vg           The NanoVG context.
     * @param x            The x coordinate.
     * @param y            The y coordinate.
     * @param w            The width.
     * @param h            The height.
     * @param blur         The blur (feather).
     * @param spread       The spread.
     * @param cornerRadius The radius of the corner
     */
    @Override
    public void drawDropShadow(long vg, float x, float y, float w, float h, float blur, float spread, float cornerRadius) {
        try (NVGPaint shadowPaint = NVGPaint.calloc();  // allocating memory to pass color to nanovg wrapper
             NVGColor firstColor = NVGColor.calloc();  // allocating memory to pass color to nanovg wrapper
             NVGColor secondColor = NVGColor.calloc()  // allocating memory to pass color to nanovg wrapper
        ) {
            fillNVGColorWithRGBA(0, 0, 0, 0.5f, firstColor); // filling allocated memory
            fillNVGColorWithRGBA(0, 0, 0, 0, secondColor); // filling allocated memory

            // creating gradient and put it to shadowPaint
            nvgBoxGradient(vg, x - spread, y - spread, w + 2 * spread, h + 2 * spread, cornerRadius + spread, blur, firstColor, secondColor, shadowPaint);
            nvgBeginPath(vg);
            nvgRoundedRect(vg, x - spread - blur, y - spread - blur, w + 2 * spread + 2 * blur, h + 2 * spread + 2 * blur, cornerRadius + spread);
            nvgRoundedRect(vg, x, y, w, h, cornerRadius);
            nvgPathWinding(vg, NVG_HOLE);
            nvgFillPaint(vg, shadowPaint);
            nvgFill(vg);
        }
    }

    /**
     * Fills the provided {@link NVGColor} with the provided RGBA values.
     *
     * @param r     The red value.
     * @param g     The green value.
     * @param b     The blue value.
     * @param a     The alpha value.
     * @param color The {@link NVGColor} to fill.
     */
    @Override
    public void fillNVGColorWithRGBA(float r, float g, float b, float a, NVGColor color) {
        color.r(r);
        color.g(g);
        color.b(b);
        color.a(a);
    }

    /**
     * Create a {@link NVGColor} from the provided RGBA values.
     *
     * @param vg    The NanoVG context.
     * @param color The color.
     * @return The {@link NVGColor} created.
     */
    @Override
    public NVGColor color(long vg, int color) {
        NVGColor nvgColor = NVGColor.calloc();
        nvgRGBA((byte) (color >> 16 & 0xFF), (byte) (color >> 8 & 0xFF), (byte) (color & 0xFF), (byte) (color >> 24 & 0xFF), nvgColor);
        nvgFillColor(vg, nvgColor);
        return nvgColor;
    }

    /**
     * Scales all rendering by the provided scale.
     *
     * @param vg The NanoVG context.
     * @param x  The x scale.
     * @param y  The y scale.
     */
    @Override
    public void scale(long vg, float x, float y) {
        nvgScale(vg, x, y);
    }

    /**
     * Translate to a location
     *
     * @param vg The NanoVG context
     * @param x  The x scale
     * @param y  The y scale
     */
    @Override
    public void translate(long vg, float x, float y) {
        nvgTranslate(vg, x, y);
    }

    @Override
    public void rotate(long vg, double angle) {
        nvgRotate(vg, (float) Math.toRadians(angle));
    }

    /**
     * Reset all transforms
     *
     * @param vg The NanoVG context
     */
    @Override
    public void resetTransform(long vg) {
        nvgResetTransform(vg);
    }

    @Override
    public void save(long vg) {
        nvgSave(vg);
    }

    @Override
    public void restore(long vg) {
        nvgRestore(vg);
    }

    @Override
    public void intersectScissor(long vg, float x, float y, float width, float height) {
        nvgIntersectScissor(vg, x, y, width, height);
    }

    @Override
    public void resetScissor(long vg) {
        nvgResetScissor(vg);
    }

    @Override
    public void drawPolygon(long vg, float[] xs, float[] ys, int fillColor, int strokeColor, float strokeWidth) {
        if (vg <= 0L || xs == null || ys == null || xs.length < 3 || xs.length != ys.length) return;
        nvgBeginPath(vg);
        nvgMoveTo(vg, xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) {
            nvgLineTo(vg, xs[i], ys[i]);
        }
        nvgClosePath(vg);
        if ((fillColor >>> 24) != 0) {
            try (NVGColor fc = color(vg, fillColor)) {
                nvgFillColor(vg, fc);
                nvgFill(vg);
            }
        }
        if ((strokeColor >>> 24) != 0 && strokeWidth > 0f) {
            try (NVGColor sc = color(vg, strokeColor)) {
                nvgStrokeColor(vg, sc);
                nvgStrokeWidth(vg, strokeWidth);
                nvgStroke(vg);
            }
        }
    }

    private long enchantGlintVg = 0L;
    private int enchantGlintImg = 0;

    private int ensureEnchantGlintTexture(long vg) {
        if (vg <= 0L) return 0;
        if (enchantGlintImg > 0 && enchantGlintVg == vg) return enchantGlintImg;
        final int sz = 128;
        ByteBuffer buf = org.lwjgl.system.MemoryUtil.memAlloc(sz * sz * 4);
        try {
            final double tau = Math.PI * 2.0;
            for (int y = 0; y < sz; y++) {
                double fy = (double) y / sz;
                for (int x = 0; x < sz; x++) {
                    double fx = (double) x / sz;
                    double warp = Math.sin(fy * tau * 2.0) * 0.09 + Math.cos(fx * tau + fy * tau) * 0.06;
                    double r1 = Math.pow(0.5 + 0.5 * Math.sin((fx + fy + warp) * tau * 2.0), 2.5);
                    double r2 = Math.pow(0.5 + 0.5 * Math.sin((fx * 2.0 - fy + warp * 1.4) * tau + 1.25), 3.4);
                    double crest = Math.pow(Math.min(1.0, r1 * r2 * 2.1), 1.6);
                    float lum = (float) Math.max(0.0, Math.min(1.0, r1 * 0.58 + r2 * 0.46 + crest * 0.62));
                    byte a = (byte) (Math.round(lum * 255f) & 0xFF);
                    buf.put((byte) 0xFF).put((byte) 0xFF).put((byte) 0xFF).put(a);
                }
            }
            buf.flip();
            enchantGlintImg = nvgCreateImageRGBA(vg, sz, sz, NVG_IMAGE_REPEATX | NVG_IMAGE_REPEATY, buf);
            enchantGlintVg = vg;
            return enchantGlintImg;
        } finally {
            org.lwjgl.system.MemoryUtil.memFree(buf);
        }
    }

    @Override
    public void drawEnchantGlintOverlay(long vg, float x, float y, float w, float h, float radius,
                                        int glintA, int glintB, int glintC, int glintCore,
                                        int colorCount, float phase, float pulse,
                                        float hoverAnim, float appearAlpha) {
        if (vg <= 0L || w <= 2f || h <= 2f || appearAlpha <= 0.01f) return;
        float ix = x + 0.5f;
        float iy = y + 0.5f;
        float iw = Math.max(2f, w - 1f);
        float ih = Math.max(2f, h - 1f);
        float r = Math.max(0f, Math.min(Math.max(0f, radius - 0.4f), Math.min(iw, ih) * 0.5f));
        float ha = Math.max(0f, Math.min(1f, hoverAnim));

        // Base iridescent wash (like enchanted item foil depth)
        int washA = (((Math.round((24f + pulse * 14f + ha * 32f) * appearAlpha) & 0xFF)) << 24) | (glintA & 0x00FFFFFF);
        int botCol = colorCount >= 3 ? glintC : glintB;
        int washB = (((Math.round((18f + (1f - pulse) * 14f + ha * 26f) * appearAlpha) & 0xFF)) << 24) | (botCol & 0x00FFFFFF);
        drawGradientRoundedRect(vg, ix, iy, iw, ih, washA, washB, r, GradientDirection.DIAGONAL_DOWN);

        int imgId = ensureEnchantGlintTexture(vg);
        if (imgId <= 0) return;

        float tile = 92f;
        float oxA = ix + (phase * tile * 1.45f) % tile;
        float oyA = iy + (phase * tile * 0.72f) % tile;
        float oxB = ix - (phase * tile * 1.25f) % tile;
        float oyB = iy + (phase * tile * 1.05f) % tile;
        float alphaA = Math.max(0f, Math.min(0.88f, appearAlpha * (0.34f + ha * 0.34f)));
        float alphaB = Math.max(0f, Math.min(0.85f, appearAlpha * (0.28f + ha * 0.32f)));
        int streakBCol = (colorCount >= 3) ? glintC : glintB;

        try (NVGPaint paint = NVGPaint.calloc()) {
            // Opposing diagonal silky foil layer 1
            nvgBeginPath(vg);
            nvgRoundedRect(vg, ix, iy, iw, ih, r);
            nvgImagePattern(vg, oxA, oyA, tile, tile, -0.46f, imgId, alphaA, paint);
            nvgRGBA((byte) ((glintA >>> 16) & 0xFF), (byte) ((glintA >>> 8) & 0xFF), (byte) (glintA & 0xFF),
                    (byte) (Math.round(alphaA * 255f) & 0xFF), paint.innerColor());
            nvgFillPaint(vg, paint);
            nvgFill(vg);

            // Opposing diagonal silky foil layer 2
            nvgBeginPath(vg);
            nvgRoundedRect(vg, ix, iy, iw, ih, r);
            nvgImagePattern(vg, oxB, oyB, tile * 0.88f, tile * 0.88f, 0.86f, imgId, alphaB, paint);
            nvgRGBA((byte) ((streakBCol >>> 16) & 0xFF), (byte) ((streakBCol >>> 8) & 0xFF), (byte) (streakBCol & 0xFF),
                    (byte) (Math.round(alphaB * 255f) & 0xFF), paint.innerColor());
            nvgFillPaint(vg, paint);
            nvgFill(vg);

            // Specular highlight crest pass (always gently present, intensifies on hover)
            float alphaCore = Math.max(0f, Math.min(0.78f, appearAlpha * (0.14f + ha * 0.36f)));
            nvgBeginPath(vg);
            nvgRoundedRect(vg, ix, iy, iw, ih, r);
            nvgImagePattern(vg, oxA + 26f, oyB - 10f, tile * 1.18f, tile * 1.18f, -0.35f, imgId, alphaCore, paint);
            nvgRGBA((byte) ((glintCore >>> 16) & 0xFF), (byte) ((glintCore >>> 8) & 0xFF), (byte) (glintCore & 0xFF),
                    (byte) (Math.round(alphaCore * 255f) & 0xFF), paint.innerColor());
            nvgFillPaint(vg, paint);
            nvgFill(vg);

            // Traveling bright diagonal sheen band
            float bandW = Math.max(24f, Math.min(72f, iw * 0.36f));
            float sx0 = ix - bandW + (iw + bandW * 2f) * phase;
            int sheenAlpha = Math.round(appearAlpha * (28f + ha * 48f)) & 0xFF;
            if (sheenAlpha > 2) {
                nvgBeginPath(vg);
                nvgRoundedRect(vg, ix, iy, iw, ih, r);
                nvgLinearGradient(vg, sx0 - bandW * 0.5f, iy, sx0 + bandW * 0.5f, iy + ih * 0.45f,
                        nvgRGBA((byte) 0, (byte) 0, (byte) 0, (byte) 0, paint.innerColor()),
                        nvgRGBA((byte) ((glintCore >>> 16) & 0xFF), (byte) ((glintCore >>> 8) & 0xFF), (byte) (glintCore & 0xFF), (byte) sheenAlpha, paint.outerColor()),
                        paint);
                nvgFillPaint(vg, paint);
                nvgFill(vg);
            }
        }
    }

    /**
     * Sets the global alpha value to render with.
     *
     * @param vg    The NanoVG context.
     * @param alpha The alpha value.
     */
    @Override
    public void setAlpha(long vg, float alpha) {
        if (OneConfigGui.INSTANCE != null && OneConfigGui.INSTANCE.isDrawing()) {
            if (alpha > OneConfigGui.INSTANCE.transparencyFactor) {
                alpha = OneConfigGui.INSTANCE.transparencyFactor;
            }
        }
        nvgGlobalAlpha(vg, alpha);
    }

    /**
     * Draws an SVG with the provided file path and parameters.
     *
     * @param vg       The NanoVG context.
     * @param filePath The file path.
     * @param x        The x position.
     * @param y        The y position.
     * @param width    The width.
     * @param height   The height.
     * @param scale    The scale
     */
    @Override
    @Deprecated
    public void drawSvg(long vg, String filePath, float x, float y, float width, float height, float scale) {
        drawSvg(vg, filePath, x, y, width, height, scale, IOUtils.class);
    }

    @Override
    public void drawSvg(long vg, String filePath, float x, float y, float width, float height, float scale, Class<?> clazz) {
        if (vg <= 0 || filePath == null || width <= 0f || height <= 0f) return;
        float[] raster = computeSvgRasterSize(width, height, scale);
        float w = raster[0];
        float h = raster[1];
        AssetHelper assetHelper = AssetHelper.INSTANCE;
        if (assetHelper.loadSVG(vg, filePath, w, h, clazz)) {
            int image = assetHelper.getSVG(filePath, w, h);
            if (image <= 0) return;
            NVGPaint imagePaint = NVGPaint.calloc();
            nvgBeginPath(vg);
            nvgImagePattern(vg, x, y, width, height, 0, image, 1, imagePaint);
            nvgRect(vg, x, y, width, height);
            nvgFillPaint(vg, imagePaint);
            nvgFill(vg);
            imagePaint.free();
        }
    }

    /**
     * Draws a SVG with the provided file path and parameters.
     *
     * @param vg       The NanoVG context.
     * @param filePath The file path.
     * @param x        The x position.
     * @param y        The y position.
     * @param width    The width.
     * @param height   The height.
     */
    @Deprecated
    @Override
    public void drawSvg(long vg, String filePath, float x, float y, float width, float height) {
        drawSvg(vg, filePath, x, y, width, height, IOUtils.class);
    }

    /**
     * Draws a SVG with the provided file path and parameters.
     *
     * @param vg       The NanoVG context.
     * @param filePath The file path.
     * @param x        The x position.
     * @param y        The y position.
     * @param width    The width.
     * @param height   The height.
     */
    private float getOptimalAssetScale() {
        float guiScale = (float) UResolution.getScaleFactor();
        if (guiScale < 1f) guiScale = 1f;
        if (OneConfigGui.isOpen()) {
            return Math.max(4.0f, guiScale * Math.max(1f, OneConfigGui.getScaleFactor()));
        }
        return Math.max(4.0f, guiScale * 1.5f);
    }

    private float[] computeSvgRasterSize(float width, float height, float requestedScale) {
        float opt = getOptimalAssetScale();
        float effScale = requestedScale <= 1.0f ? opt : Math.max(requestedScale, opt);
        float maxDim = Math.max(width, height);
        if (maxDim > 0f && maxDim * effScale < 96f) {
            effScale = Math.min(16.0f, 96f / maxDim);
        }
        float w = Math.max(1f, Math.round(width * effScale));
        float h = Math.max(1f, Math.round(height * effScale));
        return new float[]{w, h};
    }

    @Override
    public void drawSvg(long vg, String filePath, float x, float y, float width, float height, Class<?> clazz) {
        drawSvg(vg, filePath, x, y, width, height, getOptimalAssetScale(), clazz);
    }

    /**
     * Draws a SVG with the provided file path and parameters.
     *
     * @param vg       The NanoVG context.
     * @param filePath The file path.
     * @param x        The x position.
     * @param y        The y position.
     * @param width    The width.
     * @param height   The height.
     * @param color    The color.
     * @param scale    The scale
     */
    @Override
    public void drawSvg(long vg, String filePath, float x, float y, float width, float height, int color, float scale) {
        drawSvg(vg, filePath, x, y, width, height, color, scale, IOUtils.class);
    }

    @Override
    public void drawSvg(long vg, String filePath, float x, float y, float width, float height, int color, float scale, Class<?> clazz) {
        if (vg <= 0 || filePath == null || width <= 0f || height <= 0f) return;
        float[] raster = computeSvgRasterSize(width, height, scale);
        float w = raster[0];
        float h = raster[1];
        AssetHelper assetHelper = AssetHelper.INSTANCE;
        if (assetHelper.loadSVG(vg, filePath, w, h, clazz)) {
            int image = assetHelper.getSVG(filePath, w, h);
            if (image <= 0) return;
            NVGPaint imagePaint = NVGPaint.calloc();
            nvgBeginPath(vg);
            nvgImagePattern(vg, x, y, width, height, 0, image, 1, imagePaint);
            drawImageCommon(vg, x, y, width, height, color, imagePaint);
            imagePaint.free();
        }
    }

    /**
     * Draws an SVG with the provided file path and parameters.
     *
     * @param vg       The NanoVG context.
     * @param filePath The file path.
     * @param x        The x position.
     * @param y        The y position.
     * @param width    The width.
     * @param height   The height.
     * @param color    The color.
     */
    @Override
    public void drawSvg(long vg, String filePath, float x, float y, float width, float height, int color) {
        drawSvg(vg, filePath, x, y, width, height, color, IOUtils.class);
    }

    /**
     * Draws an SVG with the provided file path and parameters.
     *
     * @param vg       The NanoVG context.
     * @param filePath The file path.
     * @param x        The x position.
     * @param y        The y position.
     * @param width    The width.
     * @param height   The height.
     * @param color    The color.
     */
    @Override
    public void drawSvg(long vg, String filePath, float x, float y, float width, float height, int color, Class<?> clazz) {
        drawSvg(vg, filePath, x, y, width, height, color, getOptimalAssetScale(), clazz);
    }

    /**
     * Draws an SVG with the provided file path and parameters.
     *
     * @see NanoVGHelperImpl#drawSvg(long, String, float, float, float, float)
     */
    @Override
    public void drawSvg(long vg, SVG svg, float x, float y, float width, float height, float scale) {
        drawSvg(vg, svg.filePath, x, y, width, height, scale, svg.getClass());
    }

    /**
     * Draws an SVG with the provided file path and parameters.
     *
     * @see NanoVGHelperImpl#drawSvg(long, String, float, float, float, float)
     */
    @Override
    public void drawSvg(long vg, SVG svg, float x, float y, float width, float height) {
        drawSvg(vg, svg.filePath, x, y, width, height, getOptimalAssetScale(), svg.getClass());
    }

    /**
     * Draws an SVG with the provided file path and parameters.
     *
     * @see NanoVGHelperImpl#drawSvg(long, String, float, float, float, float, int)
     */
    @Override
    public void drawSvg(long vg, SVG svg, float x, float y, float width, float height, int color, float scale) {
        drawSvg(vg, svg.filePath, x, y, width, height, color, scale, svg.getClass());
    }

    /**
     * Draws an SVG with the provided file path and parameters.
     *
     * @see NanoVGHelperImpl#drawSvg(long, String, float, float, float, float)
     */
    @Override
    public void drawSvg(long vg, SVG svg, float x, float y, float width, float height, int color) {
        drawSvg(vg, svg, x, y, width, height, color, getOptimalAssetScale());
    }

    /**
     * Draw a circle with an info icon inside it
     *
     * @param vg   The NanoVG context.
     * @param type The icon type.
     * @param x    The x position.
     * @param y    The y position.
     * @param size The diameter.
     */
    public void drawInfo(long vg, InfoType type, float x, float y, float size) {
        SVG icon = null;
        int colorOuter = 0;
        int colorInner = 0;
        switch (type) {
            case INFO:
                icon = SVGs.INFO_CIRCLE;
                colorOuter = cc.polyfrost.oneconfig.internal.theme.RTConfigTheme.controlBorder();
                colorInner = cc.polyfrost.oneconfig.internal.theme.RTConfigTheme.controlNormal();
                break;
            case SUCCESS:
                icon = SVGs.CHECK_CIRCLE;
                colorOuter = Colors.SUCCESS_700;
                colorInner = Colors.SUCCESS_600;
                break;
            case WARNING:
                icon = SVGs.WARNING;
                colorOuter = Colors.WARNING_600;
                colorInner = Colors.WARNING_500;
                break;
            case ERROR:
                icon = SVGs.ERROR;
                colorOuter = Colors.ERROR_700;
                colorInner = Colors.ERROR_600;
                break;
        }
        float centerX = x + size / 2f;
        float centerY = y + size / 2f;
        drawCircle(vg, centerX, centerY, size / 2, colorOuter);
        drawCircle(vg, centerX, centerY, size / 2 - size / 12, colorInner);
        float iconSize = size / 1.75f;
        drawSvg(vg, icon, centerX - iconSize / 2f, centerY - iconSize / 2f, iconSize, iconSize);
    }

    @Override
    public int[] readPixels(int x, int y, int width, int height) {
        readingPixels = new int[]{x, y, width, height};
        final int[] colors = readColors;
        readColors = new int[]{0};
        return colors;
    }

    @Override
    public boolean isDrawing() {
        return drawing;
    }

    // gl

    /**
     * @deprecated Use {@link cc.polyfrost.oneconfig.renderer.TextRenderer} instead.
     */
    @Deprecated
    public int drawBorderedText(String text, float x, float y, int color, int opacity) {
        return TextRenderer.drawBorderedText(text, x, y, color, opacity);
    }

    /**
     * @deprecated Use {@link cc.polyfrost.oneconfig.renderer.TextRenderer} instead.
     */
    @Deprecated
    public void drawScaledString(String text, float x, float y, int color, TextType type, float scale) {
        TextRenderer.drawScaledString(text, x, y, color, TextRenderer.TextType.toType(type.ordinal()), scale);
    }
}
