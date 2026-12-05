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

package cc.polyfrost.oneconfig.gui.pages;

import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.ColorAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseOutQuad;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.utils.color.ColorUtils;

import java.util.ArrayList;
import java.util.Objects;

/**
 * A page is a 1056x728 rectangle of the GUI. It is the main content of the gui, and can be switched back and forwards easily. All the content of OneConfig is in a page.
 */
public abstract class Page {
    protected String title;
    protected Animation scrollAnimation;
    private final ColorAnimation colorAnimation = new ColorAnimation(new ColorPalette(Colors.TRANSPARENT, Colors.GRAY_400_60, Colors.GRAY_400_60) {
        @Override
        public int getHoveredColor() {
            return RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 153);
        }

        @Override
        public int getPressedColor() {
            return RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 204);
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
    }, 200);
    protected float scrollTarget;
    private long scrollTime;
    private boolean mouseWasDown, dragging;
    private float yStart;
    private float dragStartScroll;
    protected float scroll;
    public final ArrayList<Page> parents = new ArrayList<>();
    private String previousSearch = "";

    public Page(String title) {
        this.title = title;
    }

    public abstract void draw(long vg, int x, int y, InputHandler inputHandler);

    /**
     * Use this method to draw elements that are static on the page (ignore the scrolling).
     *
     * @return the total height of the elements, so they are excluded from the scissor rectangle.
     */
    public int drawStatic(long vg, int x, int y, InputHandler inputHandler) {
        return 0;
    }

    public void finishUpAndClose() {
        scroll = 0;
        scrollTarget = 0;
        scrollTime = 0;
        scrollAnimation = null;
        dragging = false;
        mouseWasDown = false;
    }

    public void scrollWithDraw(long vg, int x, int y, InputHandler inputHandler) {
        scrollWithDraw(vg, x, y, 728, inputHandler);
    }

    public void scrollWithDraw(long vg, int x, int y, int viewportHeight, InputHandler inputHandler) {
        ScissorHelper scissorHelper = ScissorHelper.INSTANCE;
        int maxScroll = getMaxScrollHeight();
        int scissorOffset = drawStatic(vg, x, y, inputHandler);
        if (OneConfigGui.INSTANCE != null) {
            if (!Objects.equals(previousSearch, OneConfigGui.INSTANCE.getSearchValue())) {
                previousSearch = OneConfigGui.INSTANCE.getSearchValue();
                finishUpAndClose();
            }
        }
        final float vh = Math.max(200f, viewportHeight);
        final float minScroll = Math.min(0f, -maxScroll + vh);
        if (!dragging) {
            scroll = scrollAnimation == null ? scrollTarget : scrollAnimation.get();
        }
        if (scrollTarget > 0f) scrollTarget = 0f;
        else if (scrollTarget < minScroll) scrollTarget = minScroll;
        if (scroll > 0f) scroll = 0f;
        else if (scroll < minScroll) scroll = minScroll;

        final float scrollBarLength = maxScroll > 0 ? Math.max(24f, (vh / maxScroll) * vh) : vh;
        Scissor scissor = scissorHelper.scissor(vg, x, y + scissorOffset, 1056, Math.max(1, (int) vh - scissorOffset));
        Scissor inputScissor = inputHandler.blockInputArea(x, y, 1056, scissorOffset);
        try {
            float dWheel = (float) inputHandler.getDWheel();
            if (dWheel != 0 && maxScroll > vh) {
                scrollTarget += dWheel;

                if (scrollTarget > 0f) scrollTarget = 0f;
                else if (scrollTarget < minScroll) scrollTarget = minScroll;

                scrollAnimation = new EaseOutQuad(150, scroll, scrollTarget, false);
                scrollTime = System.currentTimeMillis();
            } else if (scrollAnimation != null && scrollAnimation.isFinished()) {
                scrollAnimation = null;
            }
            if (maxScroll <= vh) {
                scroll = 0f;
                scrollTarget = 0f;
                scrollAnimation = null;
                dragging = false;
                draw(vg, x, y, inputHandler);
                return;
            }
            draw(vg, x, (int) (y + scroll), inputHandler);
        } finally {
            scissorHelper.resetScissor(vg, scissor);
            inputHandler.stopBlock(inputScissor);
        }
        if (!(scrollBarLength > vh - 1f)) {
            final float scrollable = Math.max(1f, maxScroll - vh);
            final float trackSpan = Math.max(1f, vh - scrollBarLength);
            final float thumbOffset = (-scroll / scrollable) * trackSpan;
            final boolean isMouseDown = Platform.getMousePlatform().isButtonDown(0);
            final boolean scrollHover = inputHandler.isAreaHovered(x + 1042, (int) (y + thumbOffset), 14, (int) scrollBarLength);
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
                float deltaY = inputHandler.mouseY() - yStart;
                scrollTarget = dragStartScroll - (deltaY / trackSpan) * scrollable;
                if (scrollTarget > 0f) scrollTarget = 0f;
                else if (scrollTarget < minScroll) scrollTarget = minScroll;
                scroll = scrollTarget;
                scrollAnimation = null;
            }
            final float drawThumbY = y + (-scroll / scrollable) * trackSpan;
            NanoVGHelper.INSTANCE.drawRoundedRect(vg, x + 1048, drawThumbY, 4, scrollBarLength, colorAnimation.getColor(scrollHover || scrollTimePeriod, dragging), 4f);
        }
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }

    public void keyTyped(char key, int keyCode) {
    }

    /**
     * Overwrite this method and make it return true if you want this to always be the base in breadcrumbs
     */
    public boolean isBase() {
        return false;
    }

    /**
     * Use this method to set the maximum scroll height of the page.
     */
    public int getMaxScrollHeight() {
        return 728;
    }
}
