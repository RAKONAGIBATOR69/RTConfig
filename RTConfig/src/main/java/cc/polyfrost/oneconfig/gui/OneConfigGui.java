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

package cc.polyfrost.oneconfig.gui;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.config.elements.OptionCategory;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.config.elements.OptionSubcategory;
import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.RenderEvent;
import cc.polyfrost.oneconfig.events.event.Stage;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.DummyAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseInBack;
import cc.polyfrost.oneconfig.gui.animations.EaseOutExpo;
import cc.polyfrost.oneconfig.gui.elements.BasicElement;
import cc.polyfrost.oneconfig.gui.elements.ColorSelector;
import cc.polyfrost.oneconfig.gui.elements.IFocusable;
import cc.polyfrost.oneconfig.gui.elements.text.TextInputField;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.gui.pages.ModsPage;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.config.OneConfigConfig;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.renderer.NanoVGHelperImpl;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.eventbus.Subscribe;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.MathUtils;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class OneConfigGui extends OneUIScreen {
    private static final InputHandler DUMMY_HANDLER = new InputHandler();
    public static OneConfigGui INSTANCE;

    private final SideBar sideBar = new SideBar();
    private final TextInputField textInputField = new TextInputField(248, 40, "Search...", false, false, SVGs.SEARCH_SM, 12);
    private final ArrayList<Page> previousPages = new ArrayList<>();
    private final ArrayList<Page> nextPages = new ArrayList<>();
    private final BasicElement backArrow = new BasicElement(40, 40, ColorPalette.TERTIARY, true);
    private final BasicElement forwardArrow = new BasicElement(40, 40, ColorPalette.TERTIARY, true);
    public ColorSelector currentColorSelector;
    public boolean allowClose = true;
    protected Page currentPage;
    protected Page prevPage;
    private Animation pageAnimation;

    private static final class BrowserTab {
        final String key;
        final String title;
        Page page;
        final Page returnBasePage;

        BrowserTab(String key, String title, Page page, Page returnBasePage) {
            this.key = key;
            this.title = title;
            this.page = page;
            this.returnBasePage = returnBasePage;
        }
    }

    private final List<BrowserTab> openTabs = new ArrayList<>();
    private float tabStripHeight = 0f;
    private boolean prevMiddleMouseDown = false;

    private long lastClosedTime = -1;

    private Animation containerAnimation = new DummyAnimation(0);
    public boolean isClosed = true;
    private boolean shouldDisplayHud = false;
    public float transparencyFactor = 0f;
    public float animationScaleFactor = 0f;
    /**
     * Used for global transparency animation in {@link NanoVGHelperImpl#setAlpha(long, float)}
     */
    private boolean isDrawing;

    public OneConfigGui() {
        if (INSTANCE != null)
            EventManager.INSTANCE.unregister(INSTANCE);
        INSTANCE = this;

        EventManager.INSTANCE.register(INSTANCE);
    }

    public OneConfigGui(Page page) {
        this();
        this.currentPage = page;
    }

    @Override
    public void initScreen(int width, int height) {
        super.initScreen(width, height);
        if (currentPage == null) {
            currentPage = createDefaultModsPage();
            currentPage.parents.add(currentPage);
        }

        if (isClosed) {
            handleOpeningPage();
        }

        if (Preferences.guiOpenAnimation) {
            shouldDisplayHud = false;
        }
    }

    private ModsPage createDefaultModsPage() {
        return new ModsPage(Preferences.useNewMenuHud ? ModsPage.Section.ALL : ModsPage.Section.CLASSIC);
    }

    private void handleOpeningPage() {
        boolean instant = !Preferences.showPageAnimationOnOpen;
        switch (Preferences.openingBehavior) {
            case 0:
                if (currentPage instanceof ModsPage) {
                    ModsPage mp = (ModsPage) currentPage;
                    boolean matchesStyle = Preferences.useNewMenuHud
                            ? (mp.getSection() != ModsPage.Section.CLASSIC)
                            : (mp.getSection() == ModsPage.Section.CLASSIC);
                    if (matchesStyle) break;
                }
                previousPages.clear();
                openPage(createDefaultModsPage(), false, instant);
                break;
            case 1:
                OptionPage preferencesPage = Preferences.getInstance().mod.defaultPage;
                if (currentPage instanceof ModConfigPage) {
                    ModConfigPage modConfigPage = (ModConfigPage) currentPage;
                    if (modConfigPage.getPage() == preferencesPage) {
                        break;
                    }
                }
                previousPages.clear();
                openPage(
                        new ModConfigPage(
                                Preferences.getInstance().mod.defaultPage,
                                true
                        ),
                        false,
                        instant
                );
                break;
            case 2:
                break;
            case 3:
                if (currentPage instanceof ModsPage) {
                    break;
                }

                long current = System.currentTimeMillis();
                long diff = current - lastClosedTime;
                if (lastClosedTime == -1)
                    break;
                if (diff <= Preferences.timeUntilReset * 1000L) {
                    break;
                }
                previousPages.clear();
                openPage(createDefaultModsPage(), false, instant);
                break;
        }
    }

    @Override
    public void draw(long vg, float partialTicks, InputHandler inputHandler) {
        this.isDrawing = true;

        final NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;
        final ScissorHelper scissorHelper = ScissorHelper.INSTANCE;

        boolean renderedInHud = (inputHandler == null);
        if (Preferences.guiOpenAnimation) {
            int animationTime = (int) (Preferences.animationTime * 1000);
            if (renderedInHud && Preferences.guiClosingAnimation && shouldDisplayHud) {
                if (containerAnimation.getEnd() != 0) {
                    switch (Preferences.animationType) {
                        case 0:
                            containerAnimation = new EaseOutExpo(animationTime, MathUtils.clamp(animationScaleFactor - 0.9f, 0f, 0.1f), 0, false);
                            break;
                        case 1:
                            containerAnimation = new EaseInBack(animationTime, MathUtils.clamp(animationScaleFactor, 0f, 1f), 0, false);
                            break;
                    }
                }
            } else if (!renderedInHud && isClosed) {
                // If we are switching animations, aka if the previous one is already finished
                boolean forceFinished = containerAnimation.isFinished() && containerAnimation.getEnd() != 0;
                switch (Preferences.animationType) {
                    case 0:
                        containerAnimation = new EaseOutExpo(animationTime, MathUtils.clamp(forceFinished ? 0.1f : (animationScaleFactor - 0.9f), 0, 0.1f), 0.1f, false);
                        break;
                    case 1:
                        containerAnimation = new EaseOutExpo(animationTime, MathUtils.clamp(forceFinished ? 1 : animationScaleFactor, 0, 1), 1, false);
                        break;
                }
                isClosed = false;
            }
        }

        float animationValue = Math.max(0, Preferences.guiOpenAnimation ? containerAnimation.get() : 1);
        switch (Preferences.animationType) {
            case 0:
                animationScaleFactor = MathUtils.clamp(.9f + animationValue, .9f, 1f);
                transparencyFactor = MathUtils.clamp(animationValue * 10f, 0, 1);
                break;
            case 1:
                animationScaleFactor = transparencyFactor = animationValue;
                break;
        }

        nanoVGHelper.setAlpha(vg, transparencyFactor);

        if (OneConfigConfig.australia) {
            nanoVGHelper.translate(vg, UResolution.getWindowWidth(), UResolution.getWindowHeight());
            nanoVGHelper.rotate(vg, 180);
        }

        if (inputHandler == null) {
            inputHandler = DUMMY_HANDLER;
        }

        float scale = getScaleFactor() * animationScaleFactor;
        int x = (int) ((UResolution.getWindowWidth() - 1280 * scale) / 2f / scale);
        int y = (int) ((UResolution.getWindowHeight() - 800 * scale) / 2f / scale);
        nanoVGHelper.scale(vg, scale, scale);
        inputHandler.scale(scale, scale);

        final boolean isMc = RTConfigTheme.isMinecraftTheme();
        final boolean isGlass = Preferences.isGlassMenu() && !isMc;
        Scissor mainPanel = scissorHelper.scissor(vg, x, y, 224, 800);
        if (isMc) {
            RTConfigTheme.drawMinecraftDirtBackground(nanoVGHelper, vg, x, y, 244, 800);
            nanoVGHelper.drawRect(vg, x, y, 244, 800, 0x33000000);
        } else {
            int sideBg = isGlass ? RTConfigTheme.withAlpha(RTConfigTheme.bgSidebar(), Math.min(238, (RTConfigTheme.bgSidebar() >>> 24) & 0xFF)) : RTConfigTheme.bgSidebar();
            nanoVGHelper.drawRoundedRect(vg, x, y, 244, 800, sideBg, 20f);
            if (isGlass) {
                nanoVGHelper.drawGradientRoundedRect(vg, x, y, 224, 180,
                        RTConfigTheme.withAlpha(RTConfigTheme.accent(), 28), 0x00000000, 20f, NanoVGHelper.GradientDirection.DOWN);
            }
        }
        scissorHelper.resetScissor(vg, mainPanel);

        Scissor contentPanel = scissorHelper.scissor(vg, x + 224, y, 1056, 800);
        if (isMc) {
            RTConfigTheme.drawMinecraftDirtBackground(nanoVGHelper, vg, x + 224 - 20, y, 1056 + 20, 800);
        } else {
            nanoVGHelper.drawRoundedRect(vg, x + 224 - 20, y, 1056 + 20, 800, RTConfigTheme.bgMain(), 20f);
            if (isGlass) {
                nanoVGHelper.drawGradientRoundedRect(vg, x + 224 - 20, y, 1056 + 20, 110,
                        RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 18), 0x00000000, 20f, NanoVGHelper.GradientDirection.DOWN);
            }
        }
        if (Preferences.customConfigBgEnabled && Preferences.customConfigBgPath != null && !Preferences.customConfigBgPath.trim().isEmpty()) {
            float imgAlpha = MathUtils.clamp(Preferences.customConfigBgOpacity / 100f, 0.08f, 1.0f) * transparencyFactor;
            if (nanoVGHelper.drawFileImageCover(vg, "rtconfig_gui_bg", Preferences.customConfigBgPath, x + 224 - 20, y, 1056 + 20, 800, 20f, imgAlpha, 1280)) {
                int scrimAlpha = Math.round(MathUtils.clamp(0.45f - (imgAlpha * 0.25f), 0.15f, 0.55f) * 255f);
                nanoVGHelper.drawRoundedRect(vg, x + 224 - 20, y, 1056 + 20, 800, RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), scrimAlpha), 20f);
            }
        }
        if (Preferences.configParticlesEnabled && !isMc) {
            RTConfigClientBridge particleBridge = RTConfigClientBridge.get();
            if (particleBridge != null) {
                nanoVGHelper.translate(vg, x + 224f - 20f, y);
                particleBridge.renderUiParticles(vg, 1056f + 20f, 800f, (isGlass ? 0.28f : 0.22f) * transparencyFactor, Preferences.configParticleStyle, isGlass ? 18 : 14, 0.65f);
                nanoVGHelper.translate(vg, -(x + 224f - 20f), -y);
            }
        }
        scissorHelper.resetScissor(vg, contentPanel);

        if (isMc) {
            nanoVGHelper.drawRect(vg, x, y, 1280, 3, 0xFF8A888A);
            nanoVGHelper.drawRect(vg, x, y, 3, 800, 0xFF8A888A);
            nanoVGHelper.drawRect(vg, x, y + 797, 1280, 3, 0xFF1C1A1C);
            nanoVGHelper.drawRect(vg, x + 1277, y, 3, 800, 0xFF1C1A1C);
            nanoVGHelper.drawRect(vg, x + 223, y, 2, 800, 0xFF1C1A1C);
            nanoVGHelper.drawRect(vg, x + 224, y + 71, 1056, 2, 0xFF1C1A1C);
        } else {
            if (RTConfigTheme.isTransparentTheme() || isGlass) {
                nanoVGHelper.drawLine(vg, x + 22f, y + 1.2f, x + 1258f, y + 1.2f, 1.0f,
                        RTConfigTheme.withAlpha(isGlass ? RTConfigTheme.accentLight() : 0xFFFFFFFF, isGlass ? 90 : 66));
            }
            nanoVGHelper.drawLine(vg, x + 224, y + 72, x + 1280, y + 72, 1, RTConfigTheme.divider());
            nanoVGHelper.drawLine(vg, x + 224, y, x + 222, y + 800, 1, RTConfigTheme.divider());
            nanoVGHelper.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, 1279f, 799f,
                    isGlass ? RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 86)
                            : (RTConfigTheme.isTransparentTheme() ? 0x52BAE6FD : RTConfigTheme.controlBorder()),
                    20f, 1.0f);
            if (RTConfigTheme.isFullRgbTheme()) {
                nanoVGHelper.drawRoundedRect(vg, x + 22f, y + 0.5f, 1236f, 2.0f, RTConfigTheme.rainbowColor(0f, 220), 1.0f);
            } else if (isGlass) {
                nanoVGHelper.drawGradientRoundedRect(vg, x + 30f, y + 0.6f, 1220f, 1.8f,
                        RTConfigTheme.withAlpha(RTConfigTheme.accent(), 0),
                        RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 170),
                        0.9f, NanoVGHelper.GradientDirection.RIGHT);
            }
        }

        nanoVGHelper.drawSvg(vg, SVGs.ONECONFIG_HEAD_DARK, x + 28f, y + 21f, 30f, 30f, isMc ? 0xFF47A036 : RTConfigTheme.accent());
        if (isMc) {
            nanoVGHelper.drawText(vg, "RTConfig", x + 69f, y + 38f, 0xFF3F2A00, 22f, Fonts.BOLD);
            nanoVGHelper.drawText(vg, "RTConfig", x + 68f, y + 37f, 0xFFFFAA00, 22f, Fonts.BOLD);
        } else {
            nanoVGHelper.drawText(vg, "RTConfig", x + 68f, y + 37f, RTConfigTheme.text100(), 22f, Fonts.BOLD);
        }

        drawMenuDesignSwitcher(vg, x + 784f, y + 21f, inputHandler);
        textInputField.draw(vg, x + 1020, y + 16, inputHandler);
        sideBar.draw(vg, x, y, inputHandler);
        backArrow.update(x + 240, y + 16, inputHandler);
        forwardArrow.update(x + 280, y + 16, inputHandler);

        if (previousPages.size() == 0) {
            backArrow.disable(true);
            nanoVGHelper.setAlpha(vg, 0.5f);
        } else {
            backArrow.disable(false);
            if (!backArrow.isHovered() || Platform.getMousePlatform().isButtonDown(0))
                nanoVGHelper.setAlpha(vg, 0.8f);
        }
        nanoVGHelper.drawSvg(vg, SVGs.ARROW_LEFT, x + 250, y + 26, 20, 20, backArrow.currentColor);
        nanoVGHelper.setAlpha(vg, 1f);
        if (nextPages.size() == 0) {
            forwardArrow.disable(true);
            nanoVGHelper.setAlpha(vg, 0.5f);
        } else {
            forwardArrow.disable(false);
            if (!forwardArrow.isHovered() || Platform.getMousePlatform().isButtonDown(0))
                nanoVGHelper.setAlpha(vg, 0.8f);
        }
        nanoVGHelper.drawSvg(vg, SVGs.ARROW_RIGHT, x + 290, y + 26, 20, 20, forwardArrow.currentColor);
        nanoVGHelper.setAlpha(vg, 1f);

        handleHistoryMovement(backArrow.isClicked(), forwardArrow.isClicked());

        String hotkeyHint = Preferences.useNewMenuHud
                ? (RTConfigI18n.isRussian()
                    ? "/ Поиск • Ctrl+Tab • 1-4 • Esc"
                    : "/ Search • Ctrl+Tab • 1-4 • Esc")
                : (RTConfigI18n.isRussian()
                    ? "/ Поиск • Esc: Назад"
                    : "/ Search • Esc: Back");
        nanoVGHelper.drawText(vg, hotkeyHint, x + 18f, y + 638f, RTConfigTheme.text40(), 9.2f, Fonts.MEDIUM);

        float dtSec = Math.min(0.05f, Math.max(0.001f, GuiUtils.getDeltaTime() / 1000f));
        float targetTabH = (Preferences.useNewMenuHud && !openTabs.isEmpty()) ? 34f : 0f;
        tabStripHeight += (targetTabH - tabStripHeight) * Math.min(1f, dtSec * 14f);
        if (Math.abs(targetTabH - tabStripHeight) < 0.35f) {
            tabStripHeight = targetTabH;
        }
        int tabOffset = Math.round(tabStripHeight);
        int pageTopY = y + 72 + tabOffset;
        int pageViewportH = 728 - tabOffset;

        Scissor tabInputBlock = tabOffset > 0 ? inputHandler.blockInputArea(x + 224, y + 72, 1056, tabOffset) : null;
        scissorHelper.scissor(vg, x + 224, pageTopY, 1056, pageViewportH);
        Scissor blockedClicks = inputHandler.blockInputArea(x, y, 224, 728);
        if (prevPage != null && pageAnimation != null) {
            float pageProgress = MathUtils.clamp(pageAnimation.get(GuiUtils.getDeltaTime()), 224f, 1280f);
            float t = MathUtils.clamp((pageProgress - 224f) / 1056f, 0f, 1f);
            float splitX = x + pageProgress;
            float leftW = Math.max(0f, splitX - (x + 224f));
            float rightW = Math.max(0f, (x + 1280f) - splitX);
            if (!pageAnimation.isReversed()) {
                if (rightW > 0.5f) {
                    Scissor prevSc = scissorHelper.scissor(vg, splitX, pageTopY, rightW, pageViewportH);
                    nanoVGHelper.setAlpha(vg, transparencyFactor * (1f - t));
                    prevPage.scrollWithDraw(vg, (int) (x + pageProgress), pageTopY, pageViewportH, inputHandler);
                    scissorHelper.resetScissor(vg, prevSc);
                }
                if (leftW > 0.5f) {
                    Scissor curSc = scissorHelper.scissor(vg, x + 224f, pageTopY, leftW, pageViewportH);
                    nanoVGHelper.setAlpha(vg, transparencyFactor * Math.min(1f, t * 1.15f));
                    currentPage.scrollWithDraw(vg, (int) (x - 1056f + pageProgress), pageTopY, pageViewportH, inputHandler);
                    scissorHelper.resetScissor(vg, curSc);
                }
            } else {
                if (leftW > 0.5f) {
                    Scissor prevSc = scissorHelper.scissor(vg, x + 224f, pageTopY, leftW, pageViewportH);
                    nanoVGHelper.setAlpha(vg, transparencyFactor * t);
                    prevPage.scrollWithDraw(vg, (int) (x - 1056f + pageProgress), pageTopY, pageViewportH, inputHandler);
                    scissorHelper.resetScissor(vg, prevSc);
                }
                if (rightW > 0.5f) {
                    Scissor curSc = scissorHelper.scissor(vg, splitX, pageTopY, rightW, pageViewportH);
                    nanoVGHelper.setAlpha(vg, transparencyFactor * Math.min(1f, (1f - t) * 1.15f));
                    currentPage.scrollWithDraw(vg, (int) (x + pageProgress), pageTopY, pageViewportH, inputHandler);
                    scissorHelper.resetScissor(vg, curSc);
                }
            }
            nanoVGHelper.setAlpha(vg, transparencyFactor);
            if (pageAnimation.isFinished()) {
                prevPage = null;
            }
        } else {
            currentPage.scrollWithDraw(vg, x + 224, pageTopY, pageViewportH, inputHandler);
        }
        scissorHelper.clearScissors(vg);
        inputHandler.stopBlock(blockedClicks);
        if (tabInputBlock != null) {
            inputHandler.stopBlock(tabInputBlock);
        }

        if (tabOffset > 1) {
            drawBrowserTabs(vg, x, y, tabOffset, inputHandler);
        } else {
            prevMiddleMouseDown = Platform.getMousePlatform().isButtonDown(2);
        }

        float breadcrumbX = x + 336;
        float breadcrumbMaxX = x + 772;
        Scissor bcScissor = scissorHelper.scissor(vg, x + 324, y + 12, breadcrumbMaxX - (x + 324), 52);
        for (int i = 0; i < currentPage.parents.size(); i++) {
            if (breadcrumbX >= breadcrumbMaxX - 12f) break;
            String title = RTConfigI18n.tr(currentPage.parents.get(i).getTitle());
            float width = nanoVGHelper.getTextWidth(vg, title, 24f, Fonts.SEMIBOLD);
            float hitW = Math.max(0f, Math.min(width, breadcrumbMaxX - breadcrumbX));
            boolean hovered = hitW > 0f && inputHandler.isAreaHovered(breadcrumbX, y + 24, hitW, 36);
            int color = RTConfigTheme.text60();
            if (i == currentPage.parents.size() - 1) color = RTConfigTheme.text100();
            else if (hovered && !Platform.getMousePlatform().isButtonDown(0)) color = RTConfigTheme.text80();
            nanoVGHelper.drawText(vg, title, breadcrumbX, y + 38, color, 24f, Fonts.SEMIBOLD);
            if (i != 0)
                nanoVGHelper.drawSvg(vg, SVGs.CARET_RIGHT, breadcrumbX - 28, y + 25, 24, 24, color);
            if (hovered && inputHandler.isClicked()) {
                playUiClick(1.0f);
                openPage(currentPage.parents.get(i));
            }
            breadcrumbX += width + 32;
        }
        scissorHelper.resetScissor(vg, bcScissor);

        if (currentColorSelector != null) {
            currentColorSelector.draw(vg);
        }
        GuiNotifications.INSTANCE.draw(vg, x + 224 + ((1280 - 224) / 2), y + 720 + 72, inputHandler);
        nanoVGHelper.resetTransform(vg);
        isDrawing = false;
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, @Nullable UKeyboard.Modifiers modifiers) {
        UKeyboard.allowRepeatEvents(true);
        try {
            boolean hasFocusedOption = hasFocusedOption();

            // Layered ESC: 1) active bind/focus handles it; 2) clear search; 3) close color picker; 4) go back from module settings; 5) close GUI
            if (keyCode == UKeyboard.KEY_ESCAPE && allowClose) {
                if (currentColorSelector != null) {
                    closeColorSelector();
                    playUiClick(0.86f);
                    return;
                }
                if (!textInputField.getInput().isEmpty() || textInputField.isToggled()) {
                    textInputField.setInput("");
                    textInputField.setToggled(false);
                    playUiClick(0.86f);
                    return;
                }
                if (currentPage != null && !currentPage.isBase()) {
                    if (!previousPages.isEmpty()) {
                        handleHistoryMovement(true, false);
                    } else if (!currentPage.parents.isEmpty()) {
                        openPage(currentPage.parents.get(0));
                    }
                    playUiClick(0.90f);
                    return;
                }
                playUiClick(0.82f);
            }

            // Ctrl+F or '/' focuses the global search bar when not typing in another input/bind
            boolean isCtrlF = (keyCode == UKeyboard.KEY_F && UKeyboard.isCtrlKeyDown());
            boolean isSlash = (typedChar == '/') && !textInputField.isToggled() && !TextInputField.isAnySelected() && !hasFocusedOption;
            if (allowClose && !hasFocusedOption && (isCtrlF || isSlash)) {
                textInputField.setToggled(true);
                playUiClick(1.12f);
                return;
            }

            if (allowClose) super.onKeyPressed(keyCode, typedChar, modifiers);
            textInputField.keyTyped(typedChar, keyCode);
            if (currentColorSelector != null) currentColorSelector.keyTyped(typedChar, keyCode);
            currentPage.keyTyped(typedChar, keyCode);

            // Don't handle inputs any further if a config element or search bar is focused
            if (textInputField.isToggled() || hasFocusedOption || TextInputField.isAnySelected()) return;

            // Ctrl+Tab cycles sections (All -> HUD -> Visual -> Misc) in New HUD
            if (Preferences.useNewMenuHud && allowClose && keyCode == UKeyboard.KEY_TAB && UKeyboard.isCtrlKeyDown()) {
                ModsPage.Section[] order = {ModsPage.Section.ALL, ModsPage.Section.HUD, ModsPage.Section.VISUAL, ModsPage.Section.MISC};
                int nextIdx = 0;
                if (currentPage instanceof ModsPage && !(currentPage instanceof cc.polyfrost.oneconfig.gui.pages.SubModsPage)) {
                    ModsPage.Section cur = ((ModsPage) currentPage).getSection();
                    for (int i = 0; i < order.length; i++) {
                        if (order[i] == cur) {
                            nextIdx = (i + (UKeyboard.isShiftKeyDown() ? order.length - 1 : 1)) % order.length;
                            break;
                        }
                    }
                }
                openSectionTab(order[nextIdx]);
                return;
            }

            // Quick section jump hotkeys 1 / 2 / 3 / 4 (All / HUD / Visual / Misc) in New HUD
            if (Preferences.useNewMenuHud && allowClose && !UKeyboard.isCtrlKeyDown() && !UKeyboard.isAltKeyDown()) {
                if (keyCode == UKeyboard.KEY_1) {
                    openSectionTab(ModsPage.Section.ALL);
                    return;
                } else if (keyCode == UKeyboard.KEY_2) {
                    openSectionTab(ModsPage.Section.HUD);
                    return;
                } else if (keyCode == UKeyboard.KEY_3) {
                    openSectionTab(ModsPage.Section.VISUAL);
                    return;
                } else if (keyCode == UKeyboard.KEY_4) {
                    openSectionTab(ModsPage.Section.MISC);
                    return;
                }
            }

            handleHistoryMovement(
                    keyCode == UKeyboard.KEY_LEFT,
                    keyCode == UKeyboard.KEY_RIGHT
            );
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private boolean hasFocusedOption() {
        if (!(currentPage instanceof ModConfigPage)) return false;
        ModConfigPage modConfigPage = (ModConfigPage) currentPage;
        if (modConfigPage.getPage().categories.isEmpty()) return false;
        cc.polyfrost.oneconfig.config.elements.OptionCategory cat = modConfigPage.getPage().categories.get(modConfigPage.getSelectedCategory());
        if (cat == null) return false;
        for (OptionSubcategory subCategory : cat.subcategories) {
            for (BasicOption option : subCategory.options) {
                if (option.isEnabled() && option instanceof IFocusable && ((IFocusable) option).hasFocus()) {
                    return true;
                }
            }
        }
        return false;
    }

    private void openSectionTab(ModsPage.Section targetSection) {
        if (currentPage instanceof ModsPage && !(currentPage instanceof cc.polyfrost.oneconfig.gui.pages.SubModsPage)) {
            if (((ModsPage) currentPage).getSection() == targetSection) return;
        }
        playUiClick(1.06f);
        openPage(new ModsPage(targetSection));
    }

    private void drawMenuDesignSwitcher(long vg, float sx, float sy, InputHandler inputHandler) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float totalW = 222f;
        float totalH = 30f;
        boolean glass = Preferences.isGlassMenu() && !RTConfigTheme.isMinecraftTheme();
        int shellBg = glass
                ? RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 195)
                : RTConfigTheme.bgInput();
        int shellBorder = glass
                ? RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 95)
                : RTConfigTheme.controlBorder();
        nvg.drawRoundedRect(vg, sx, sy, totalW, totalH, shellBg, 9f);
        nvg.drawHollowRoundRect(vg, sx + 0.5f, sy + 0.5f, totalW - 1f, totalH - 1f, shellBorder, 9f, 1.0f);

        String[] labels = RTConfigI18n.isRussian()
                ? new String[]{"Старое", "Обычное", "Новое"}
                : new String[]{"Old", "Normal", "New"};
        float segW = 70f;
        float gap = 2f;
        for (int i = 0; i < 3; i++) {
            float bx = sx + 4f + i * (segW + gap);
            float by = sy + 3f;
            float bh = 24f;
            boolean active = Preferences.menuDesignVersion == i;
            boolean hov = inputHandler.isAreaHovered(bx, by, segW, bh);
            int fill = active
                    ? RTConfigTheme.accent()
                    : (hov ? RTConfigTheme.controlHover() : 0x00000000);
            if (((fill >>> 24) & 0xFF) > 0) {
                nvg.drawRoundedRect(vg, bx, by, segW, bh, fill, 6.5f);
            }
            if (active) {
                nvg.drawHollowRoundRect(vg, bx + 0.5f, by + 0.5f, segW - 1f, bh - 1f,
                        RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 210), 6.5f, 0.9f);
                if (glass) {
                    nvg.drawLine(vg, bx + 7f, by + 1.0f, bx + segW - 7f, by + 1.0f, 0.85f, 0x66FFFFFF);
                }
            }
            int textCol = active
                    ? RTConfigTheme.onAccent(255)
                    : (hov ? RTConfigTheme.text95() : RTConfigTheme.text60());
            nvg.drawCenteredText(vg, labels[i], bx + segW * 0.5f, by + bh * 0.5f + 0.5f, textCol, 9.8f, Fonts.SEMIBOLD);

            if (hov && inputHandler.isClicked() && !active) {
                playUiClick(i == 2 ? 1.16f : (i == 1 ? 1.05f : 0.94f));
                Preferences.setMenuDesignVersion(i);
            }
        }
    }

    private static void playUiClick(float pitch) {
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        if (bridge != null) {
            bridge.playUiSound(pitch);
        }
    }

    private void handleHistoryMovement(boolean back, boolean forward) {
        if (back && forward) return;

        try {
            if (back && previousPages.size() > 0) {
                playUiClick(0.92f);
                nextPages.add(0, currentPage);
                openPage(previousPages.get(0), false);
                previousPages.remove(0);
            }
            if (forward && nextPages.size() > 0) {
                playUiClick(1.06f);
                previousPages.add(0, currentPage);
                openPage(nextPages.get(0), new EaseOutExpo((int) (Preferences.pageAnimationDuration * 1000), 224, 1280, true), false);
                nextPages.remove(0);
            }
        } catch (Throwable ignored) {
        }
    }

    private void drawBrowserTabs(long vg, int x, int y, int tabOffset, InputHandler inputHandler) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        ScissorHelper scissorHelper = ScissorHelper.INSTANCE;
        boolean middleDown = Platform.getMousePlatform().isButtonDown(2);
        boolean middleClicked = prevMiddleMouseDown && !middleDown;
        prevMiddleMouseDown = middleDown;

        Scissor stripScissor = scissorHelper.scissor(vg, x + 224, y + 72, 1056, tabOffset);
        nvg.drawRect(vg, x + 224, y + 72, 1056, tabOffset, RTConfigTheme.isTransparentTheme() ? 0x18FFFFFF : RTConfigTheme.withAlpha(RTConfigTheme.bgSidebar(), 165));
        nvg.drawLine(vg, x + 224, y + 72 + tabOffset - 1f, x + 1280, y + 72 + tabOffset - 1f, 1f, RTConfigTheme.divider());

        int count = openTabs.size();
        if (count > 0) {
            float maxRowW = 1016f;
            float gap = 5f;
            float[] widths = new float[count];
            String[] labels = new String[count];
            float totalW = 0f;
            for (int i = 0; i < count; i++) {
                String lbl = RTConfigI18n.tr(openTabs.get(i).title);
                labels[i] = lbl;
                float textW = nvg.getTextWidth(vg, lbl, 10.5f, Fonts.MEDIUM);
                widths[i] = Math.min(164f, Math.max(78f, textW + 34f));
                totalW += widths[i];
            }
            float availForTabs = maxRowW - (count - 1) * gap;
            if (totalW > availForTabs && totalW > 0f) {
                float factor = availForTabs / totalW;
                for (int i = 0; i < count; i++) {
                    widths[i] = Math.max(54f, widths[i] * factor);
                }
            }

            float tx = x + 240f;
            float tabY = y + 72f + tabOffset - 28f;
            float tabH = 22f;
            int closeIdx = -1;
            BrowserTab switchTarget = null;
            boolean canClick = (tabOffset >= 20 && currentColorSelector == null);

            for (int i = 0; i < count; i++) {
                BrowserTab tab = openTabs.get(i);
                float tw = widths[i];
                if (tx + tw > x + 1264f) break;

                boolean isActive = (tab.page == currentPage);
                float closeX = tx + tw - 17f;
                float closeY = tabY + 4f;
                boolean closeHov = canClick && inputHandler.isAreaHovered(closeX - 1f, closeY - 1f, 15f, 16f);
                boolean tabHov = canClick && inputHandler.isAreaHovered(tx, tabY, tw, tabH) && !closeHov;

                int bg = isActive
                        ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), 42)
                        : (tabHov ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard());
                int border = isActive
                        ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), 180)
                        : (tabHov ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());
                int titleCol = isActive
                        ? RTConfigTheme.text100()
                        : (tabHov ? RTConfigTheme.text90() : RTConfigTheme.text65());

                nvg.drawRoundedRect(vg, tx, tabY, tw, tabH, bg, 6f);
                nvg.drawHollowRoundRect(vg, tx, tabY, tw, tabH, border, 6f, 1f);
                if (isActive) {
                    nvg.drawRoundedRect(vg, tx + 4f, tabY + 5f, 2.5f, 12f, RTConfigTheme.accent(), 1.25f);
                }

                float textLeft = tx + (isActive ? 10f : 8f);
                float textMaxW = Math.max(12f, tw - (isActive ? 29f : 27f));
                Scissor lblScissor = scissorHelper.scissor(vg, textLeft, tabY, textMaxW, tabH);
                nvg.drawText(vg, labels[i], textLeft, tabY + 11.5f, titleCol, 10.5f, isActive ? Fonts.SEMIBOLD : Fonts.MEDIUM);
                scissorHelper.resetScissor(vg, lblScissor);

                // Small close button "x"
                if (closeHov) {
                    nvg.drawRoundedRect(vg, closeX, closeY, 13f, 14f, RTConfigTheme.withAlpha(0xFFEF4444, 65), 4f);
                }
                int xCol = closeHov ? 0xFFFCA5A5 : (isActive ? RTConfigTheme.text85() : RTConfigTheme.text50());
                float cx = closeX + 6.5f;
                float cy = closeY + 7f;
                nvg.drawLine(vg, cx - 2.6f, cy - 2.6f, cx + 2.6f, cy + 2.6f, 1.2f, xCol);
                nvg.drawLine(vg, cx + 2.6f, cy - 2.6f, cx - 2.6f, cy + 2.6f, 1.2f, xCol);

                if (canClick) {
                    if (closeHov && inputHandler.isClicked()) {
                        closeIdx = i;
                    } else if (middleClicked && (tabHov || closeHov)) {
                        closeIdx = i;
                    } else if (tabHov && inputHandler.isClicked()) {
                        switchTarget = tab;
                    }
                }
                tx += tw + gap;
            }

            if (closeIdx >= 0) {
                playUiClick(0.88f);
                closeBrowserTab(closeIdx);
            } else if (switchTarget != null && switchTarget.page != currentPage) {
                playUiClick(1.04f);
                openPage(switchTarget.page);
            }
        }

        scissorHelper.resetScissor(vg, stripScissor);
    }

    private void closeBrowserTab(int index) {
        if (index < 0 || index >= openTabs.size()) return;
        BrowserTab removed = openTabs.remove(index);
        if (removed.page != null) {
            if (removed.page != currentPage) {
                removed.page.finishUpAndClose();
            }
            previousPages.remove(removed.page);
            nextPages.remove(removed.page);
        }
        if (removed.page == currentPage) {
            if (!openTabs.isEmpty()) {
                int nextIdx = Math.min(index, openTabs.size() - 1);
                openPage(openTabs.get(nextIdx).page, false);
            } else {
                Page target = removed.returnBasePage != null
                        ? removed.returnBasePage
                        : createDefaultModsPage();
                openPage(target, false);
            }
        }
    }

    public Page getCurrentPage() {
        return currentPage;
    }

    public void onHudStyleToggled() {
        if (currentPage instanceof ModsPage && !(currentPage instanceof cc.polyfrost.oneconfig.gui.pages.SubModsPage)) {
            openPage(createDefaultModsPage(), false, true);
        }
    }

    public void onProfileSwitched() {
        closeColorSelector();
        for (BrowserTab tab : new ArrayList<>(openTabs)) {
            if (tab.page != null && tab.page != currentPage) {
                tab.page.finishUpAndClose();
            }
        }
        openTabs.clear();
        previousPages.clear();
        nextPages.clear();
        tabStripHeight = 0f;
        sideBar.rebuildPagesForProfileSwitch();
    }

    public void openPage(@NotNull Page page) {
        openPage(page, true);
    }

    public void openPage(@NotNull Page page, boolean addToPrevious) {
        openPage(page, new EaseOutExpo((int) (Preferences.pageAnimationDuration * 1000), 224, 1280, false), addToPrevious);
    }

    private void openPage(@NotNull Page page, boolean addToPrevious, boolean instant) {
        if (instant) {
            openPageInstant(page, addToPrevious);
        } else {
            openPage(page, addToPrevious);
        }
    }

    private void openPageInstant(@NotNull Page page, boolean addToPrevious) {
        openPage(page, new DummyAnimation(1280), addToPrevious);
    }

    public void openPage(@NotNull Page page, Animation animation, boolean addToPrevious) {
        if (!Preferences.showPageAnimations) {
            animation = new DummyAnimation(animation.getEnd());
        }

        if (page == currentPage) return;
        currentPage.finishUpAndClose();
        textInputField.setInput("");
        if (page.parents.size() == 0) {
            page.parents.addAll(currentPage.parents);
            if (!page.isBase()) {
                boolean alreadyInParents = false;
                for (int i = 0; i < page.parents.size(); i++) {
                    Page parent = page.parents.get(i);
                    if (parent == page) {
                        alreadyInParents = true;
                        page.parents.subList(i + 1, page.parents.size()).clear();
                        break;
                    }
                }
                if (!alreadyInParents) page.parents.add(page);
            } else {
                page.parents.clear();
                page.parents.add(page);
            }
        }

        if (Preferences.useNewMenuHud && page instanceof ModConfigPage && !page.isBase()) {
            ModConfigPage mcp = (ModConfigPage) page;
            String modId = mcp.getClientModuleId();
            String key = (modId != null && !modId.isEmpty())
                    ? ("mod:" + modId)
                    : ("page:" + (mcp.getPage() != null ? mcp.getPage().name : page.getTitle()));
            Page baseReturn = null;
            for (Page p : page.parents) {
                if (p != null && p.isBase()) {
                    baseReturn = p;
                    break;
                }
            }
            if (baseReturn == null && currentPage != null) {
                for (Page p : currentPage.parents) {
                    if (p != null && p.isBase()) {
                        baseReturn = p;
                        break;
                    }
                }
            }
            if (baseReturn == null) {
                baseReturn = createDefaultModsPage();
            }

            int existingIdx = -1;
            for (int i = 0; i < openTabs.size(); i++) {
                if (openTabs.get(i).key.equals(key)) {
                    existingIdx = i;
                    break;
                }
            }
            if (existingIdx >= 0) {
                BrowserTab existing = openTabs.get(existingIdx);
                existing.page = page;
                page.parents.clear();
                page.parents.add(existing.returnBasePage);
                page.parents.add(page);
            } else {
                openTabs.add(new BrowserTab(key, page.getTitle(), page, baseReturn));
            }
        }

        sideBar.pageOpened(page.parents.get(0).getTitle(), animation instanceof DummyAnimation);
        if (addToPrevious) {
            previousPages.add(0, currentPage);
            nextPages.clear();
        }
        if (animation instanceof DummyAnimation || !Preferences.showPageAnimations) {
            prevPage = null;
        } else {
            prevPage = currentPage;
        }
        currentPage = page;
        this.pageAnimation = animation;
    }

    /**
     * initialize a new ColorSelector and add it to the draw script. This method is used to make sure it is always rendered on top.
     * <p>
     * Correct usage: <code>OneConfigGui.INSTANCE.initColorSelector(new ColorSelector(color, inputUtils.mouseX(), inputUtils.mouseY()));</code>
     */
    public void initColorSelector(ColorSelector colorSelector) {
        if (currentColorSelector != null) closeColorSelector();
        currentColorSelector = colorSelector;
    }

    /**
     * Close the current color selector and return the color it had when it closed.
     */
    @SuppressWarnings("UnusedReturnValue")
    public OneColor closeColorSelector() {
        if (currentColorSelector == null) return null;
        currentColorSelector.onClose();
        OneColor color = currentColorSelector.getColor();
        currentColorSelector = null;
        return color;
    }

    public OneColor getColor() {
        if (currentColorSelector == null) return null;
        return currentColorSelector.getColor();
    }

    public static float getScaleFactor() {
        float winW = Math.max(320f, UResolution.getWindowWidth());
        float winH = Math.max(240f, UResolution.getWindowHeight());
        float fitScale = Math.min((winW * 0.94f) / 1280f, (winH * 0.92f) / 800f);
        float scale = Preferences.enableCustomScale
                ? Math.min(Preferences.customScale, fitScale)
                : Math.min(winW / 1920f, winH / 1080f);
        if (!Preferences.enableCustomScale && (scale < 1f || fitScale < 1f)) {
            scale = Math.min(1f, fitScale);
        }
        scale = Math.max(0.25f, Math.min(2.0f, scale));
        return Math.max(0.25f, (float) (Math.floor(scale / 0.025f) * 0.025f));
    }

    public String getSearchValue() {
        return textInputField.getInput();
    }

    public void clearSearchValue() {
        textInputField.setInput("");
        textInputField.setToggled(false);
    }

    @Override
    public void onScreenClose() {
        currentPage.finishUpAndClose();

        lastClosedTime = System.currentTimeMillis();

        isClosed = true;
        if (Preferences.guiOpenAnimation) {
            if (Preferences.guiClosingAnimation) {
                shouldDisplayHud = true;
            } else {
                animationScaleFactor = transparencyFactor = 0;
            }
        }

        super.onScreenClose();
    }

    @Subscribe
    private void onRenderHUD(RenderEvent event) {
        if (!shouldDisplayHud || event.stage == Stage.START) return;
        if (Platform.getGuiPlatform().getCurrentScreen() == this) return;

        NanoVGHelper.INSTANCE.setupAndDraw(vg -> draw(vg, event.deltaTicks, null));

        if (transparencyFactor <= 0.01) {
            shouldDisplayHud = false;
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public boolean hasBackgroundBlur() {
        return Preferences.enableBlur || RTConfigTheme.isTransparentTheme();
    }

    public boolean isDrawing() {
        return isDrawing;
    }

    public static OneConfigGui create() {
        return INSTANCE == null ? new OneConfigGui() : INSTANCE;
    }

    public static boolean isOpen() {
        return Platform.getGuiPlatform().getCurrentScreen() instanceof OneConfigGui;
    }

    static {
        DUMMY_HANDLER.blockAllInput();
    }
}
