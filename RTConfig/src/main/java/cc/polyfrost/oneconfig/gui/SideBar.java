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

import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;


import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.DummyAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseOutExpo;
import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.pages.ModsPage;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.config.profiles.Profiles;
import cc.polyfrost.oneconfig.internal.gui.HudGui;
import cc.polyfrost.oneconfig.internal.gui.pages.ProfilesPage;
import cc.polyfrost.oneconfig.internal.gui.pages.ResourcePacksPage;
import cc.polyfrost.oneconfig.internal.gui.pages.ShadersPage;
import cc.polyfrost.oneconfig.internal.gui.pages.ThemesPage;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;

import java.util.ArrayList;
import java.util.List;

import static cc.polyfrost.oneconfig.gui.elements.BasicButton.ALIGNMENT_LEFT;
import static cc.polyfrost.oneconfig.gui.elements.BasicButton.SIZE_36;

public class SideBar {
    private final List<BasicButton> newButtons = new ArrayList<>();
    private final List<BasicButton> oldButtons = new ArrayList<>();
    private final BasicButton chatTabButton = new BasicButton(192, SIZE_36, "Interface", SVGs.FADERS_HORIZONTAL_BOLD, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY);
    private final BasicButton hudButton = new BasicButton(192, SIZE_36, "Edit HUD", SVGs.LAYOUT_ALT, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY);
    private final BasicButton closeButton = new BasicButton(192, SIZE_36, "Close", SVGs.X_CLOSE, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY_DESTRUCTIVE);
    private final ShadersPage shadersPage;
    private final ResourcePacksPage resourcePacksPage;
    private ProfilesPage profilesPage;
    private int selected = 0;
    private Animation moveAnimation = null;
    private Animation sizeAnimation = null;
    private int y;
    private int sidebarY;
    private boolean lastNewMenuHud;

    public SideBar() {
        int width = 192;
        shadersPage = new ShadersPage();
        resourcePacksPage = new ResourcePacksPage();

        // New HUD sidebar buttons (All / HUD / Visual / Misc + shared)
        newButtons.add(new BasicButton(width, SIZE_36, "All", SVGs.MENU_MODS, null, ALIGNMENT_LEFT, ColorPalette.PRIMARY));
        newButtons.add(new BasicButton(width, SIZE_36, "HUD", SVGs.LAYOUT_ALT, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));
        newButtons.add(new BasicButton(width, SIZE_36, "Visual", SVGs.EYE, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));
        newButtons.add(new BasicButton(width, SIZE_36, "Misc", SVGs.FADERS_HORIZONTAL_BOLD, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));
        newButtons.add(new BasicButton(width, SIZE_36, "Shaders", SVGs.APERTURE_FILL, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));
        newButtons.add(new BasicButton(width, SIZE_36, "Resource Packs", SVGs.BOX, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));
        newButtons.add(new BasicButton(width, SIZE_36, "Profiles", SVGs.USERS_02, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));
        newButtons.add(new BasicButton(width, SIZE_36, "Themes", SVGs.BRUSH, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));
        newButtons.add(new BasicButton(width, SIZE_36, "Preferences", SVGs.SETTINGS_02, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));

        // Old Classic HUD sidebar buttons (Mods + shared)
        oldButtons.add(new BasicButton(width, SIZE_36, "Mods", SVGs.FADERS_HORIZONTAL_BOLD, null, ALIGNMENT_LEFT, ColorPalette.PRIMARY));
        oldButtons.add(new BasicButton(width, SIZE_36, "Shaders", SVGs.APERTURE_FILL, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));
        oldButtons.add(new BasicButton(width, SIZE_36, "Resource Packs", SVGs.BOX, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));
        oldButtons.add(new BasicButton(width, SIZE_36, "Profiles", SVGs.USERS_02, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));
        oldButtons.add(new BasicButton(width, SIZE_36, "Themes", SVGs.BRUSH, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));
        oldButtons.add(new BasicButton(width, SIZE_36, "Preferences", SVGs.SETTINGS_02, null, ALIGNMENT_LEFT, ColorPalette.TERTIARY));

        wirePageActions();

        chatTabButton.setClickAction(() -> {
            RTConfigClientBridge bridge = RTConfigClientBridge.get();
            OptionPage page = bridge != null ? bridge.getChatTabPage() : null;
            if (page != null) {
                OneConfigGui.INSTANCE.openPage(new ModConfigPage(page, false, null));
            }
        });
        hudButton.setClickAction(() -> GuiUtils.displayScreen(new HudGui()));
        closeButton.setClickAction(GuiUtils::closeScreen);
        for (BasicButton button : newButtons) {
            if (!button.hasClickAction()) button.disable(true);
        }
        for (BasicButton button : oldButtons) {
            if (!button.hasClickAction()) button.disable(true);
        }
        lastNewMenuHud = Preferences.useNewMenuHud;
        syncSelectionToTitle(Preferences.useNewMenuHud ? "All" : "Mods");
    }

    private void wirePageActions() {
        profilesPage = new ProfilesPage();
        ThemesPage themesPage = new ThemesPage();
        ModConfigPage preferencesPage = new ModConfigPage(Preferences.getInstance().mod.defaultPage, true);

        newButtons.get(0).setClickAction(new ModsPage(ModsPage.Section.ALL));
        newButtons.get(1).setClickAction(new ModsPage(ModsPage.Section.HUD));
        newButtons.get(2).setClickAction(new ModsPage(ModsPage.Section.VISUAL));
        newButtons.get(3).setClickAction(new ModsPage(ModsPage.Section.MISC));
        newButtons.get(4).setClickAction(shadersPage);
        newButtons.get(5).setClickAction(resourcePacksPage);
        newButtons.get(6).setClickAction(profilesPage);
        newButtons.get(7).setClickAction(themesPage);
        newButtons.get(8).setClickAction(preferencesPage);

        oldButtons.get(0).setClickAction(new ModsPage(ModsPage.Section.CLASSIC));
        oldButtons.get(1).setClickAction(shadersPage);
        oldButtons.get(2).setClickAction(resourcePacksPage);
        oldButtons.get(3).setClickAction(profilesPage);
        oldButtons.get(4).setClickAction(themesPage);
        oldButtons.get(5).setClickAction(preferencesPage);
    }

    public void rebuildPagesForProfileSwitch() {
        wirePageActions();
        String curTitle = Preferences.useNewMenuHud ? "All" : "Mods";
        if (OneConfigGui.INSTANCE != null && OneConfigGui.INSTANCE.getCurrentPage() != null) {
            curTitle = OneConfigGui.INSTANCE.getCurrentPage().parents.isEmpty()
                    ? OneConfigGui.INSTANCE.getCurrentPage().getTitle()
                    : OneConfigGui.INSTANCE.getCurrentPage().parents.get(0).getTitle();
        }
        syncSelectionToTitle(curTitle);
    }

    public void openProfilesPage() {
        if (profilesPage == null) {
            profilesPage = new ProfilesPage();
        }
        if (OneConfigGui.INSTANCE != null) {
            OneConfigGui.INSTANCE.openPage(profilesPage);
        }
        pageOpened("Profiles");
    }

    private List<BasicButton> getActiveButtons() {
        return Preferences.useNewMenuHud ? newButtons : oldButtons;
    }

    private void syncSelectionToTitle(String title) {
        List<BasicButton> buttons = getActiveButtons();
        for (BasicButton b : newButtons) b.setColorPalette(ColorPalette.TERTIARY);
        for (BasicButton b : oldButtons) b.setColorPalette(ColorPalette.TERTIARY);

        String targetTitle = title;
        if (!Preferences.useNewMenuHud && ("All".equalsIgnoreCase(targetTitle) || "HUD".equalsIgnoreCase(targetTitle) || "Visual".equalsIgnoreCase(targetTitle) || "Misc".equalsIgnoreCase(targetTitle))) {
            targetTitle = "Mods";
        } else if (Preferences.useNewMenuHud && "Mods".equalsIgnoreCase(targetTitle)) {
            targetTitle = "All";
        }

        int idx = 0;
        for (int i = 0; i < buttons.size(); i++) {
            if (buttons.get(i).getText().equalsIgnoreCase(targetTitle)) {
                idx = i;
                break;
            }
        }
        selected = idx;
        for (BasicButton b : newButtons) b.setActiveTextHighlight(false);
        for (BasicButton b : oldButtons) b.setActiveTextHighlight(false);
        buttons.get(selected).setColorPalette(ColorPalette.PRIMARY);
        moveAnimation = null;
        sizeAnimation = null;
    }

    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        final NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;
        this.y = y;

        if (lastNewMenuHud != Preferences.useNewMenuHud) {
            lastNewMenuHud = Preferences.useNewMenuHud;
            String curTitle = Preferences.useNewMenuHud ? "All" : "Mods";
            if (OneConfigGui.INSTANCE != null && OneConfigGui.INSTANCE.getCurrentPage() != null) {
                curTitle = OneConfigGui.INSTANCE.getCurrentPage().parents.isEmpty()
                        ? OneConfigGui.INSTANCE.getCurrentPage().getTitle()
                        : OneConfigGui.INSTANCE.getCurrentPage().parents.get(0).getTitle();
            }
            syncSelectionToTitle(curTitle);
            if (OneConfigGui.INSTANCE != null) {
                OneConfigGui.INSTANCE.onHudStyleToggled();
            }
        }

        List<BasicButton> buttons = getActiveButtons();
        final boolean monoDark = RTConfigTheme.isDarkMonoTheme();
        if (moveAnimation != null) {
            boolean isMc = RTConfigTheme.isMinecraftTheme();
            float pillH = isMc ? 36f : Math.max(18f, 36f * RTConfigTheme.buttonHeightScale());
            float curRelY = moveAnimation.get();
            float drawY = y + curRelY + (36f - pillH) * 0.5f;
            if (isMc) {
                RTConfigTheme.drawMinecraftCobbleButton(nanoVGHelper, vg, x + 16, drawY, 192f, pillH, true, false, false);
            } else if (monoDark) {
                float rad = Math.min(11f, pillH * 0.32f);
                nanoVGHelper.drawHollowRoundRect(vg, x + 13.5f, drawY - 2.5f, 197f, pillH + 5f, 0x18FFFFFF, rad + 2.5f, 2.0f);
                nanoVGHelper.drawHollowRoundRect(vg, x + 14.8f, drawY - 1.2f, 194.4f, pillH + 2.4f, 0x30FFFFFF, rad + 1.2f, 1.5f);
                nanoVGHelper.drawRoundedRect(vg, x + 16, drawY, 192f, pillH, 0x26FFFFFF, rad);
                nanoVGHelper.drawHollowRoundRect(vg, x + 16.5f, drawY + 0.5f, 191f, pillH - 1f, 0xF0FFFFFF, rad, 1.35f);
            } else {
                float rad = RTConfigTheme.buttonCornerRadiusPx(pillH);
                int fill = RTConfigTheme.buttonFill(true, false, false, false, false, RTConfigTheme.accent());
                int border = RTConfigTheme.buttonBorder(true, false, false, false);
                nanoVGHelper.drawRoundedRect(vg, x + 16, drawY, 192f, pillH, fill, rad);
                nanoVGHelper.drawHollowRoundRect(vg, x + 16.5f, drawY + 0.5f, 191f, pillH - 1f, border, rad, 1.0f);
            }
            if (moveAnimation.isFinished() && (sizeAnimation == null || sizeAnimation.isFinished())) {
                moveAnimation = null;
                sizeAnimation = null;
                if (selected >= 0 && selected < buttons.size()) {
                    BasicButton sel = buttons.get(selected);
                    sel.setActiveTextHighlight(false);
                    sel.setColorPalette(ColorPalette.PRIMARY);
                }
            }
        }

        // Clickable Active Profile Chip below sidebar header divider (y+84..112)
        float chipX = x + 16f;
        float chipY = y + 84f;
        float chipW = 192f;
        float chipH = 28f;
        boolean glass = Preferences.isGlassMenu() && !RTConfigTheme.isMinecraftTheme();
        boolean chipHov = inputHandler.isAreaHovered(chipX, chipY, chipW, chipH);
        int chipBg = monoDark
                ? (chipHov ? 0x1EFFFFFF : 0x0CFFFFFF)
                : (glass
                    ? RTConfigTheme.blend(RTConfigTheme.bgCard(), RTConfigTheme.accent(), chipHov ? 0.20f : 0.10f)
                    : (chipHov ? RTConfigTheme.controlHover() : RTConfigTheme.bgInput()));
        int chipBorder = monoDark
                ? (chipHov ? 0xCCFFFFFF : 0x22FFFFFF)
                : (chipHov
                    ? RTConfigTheme.accent()
                    : (glass ? RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 90) : RTConfigTheme.controlBorder()));
        nanoVGHelper.drawRoundedRect(vg, chipX, chipY, chipW, chipH, chipBg, 8f);
        if (glass && !monoDark) {
            nanoVGHelper.drawLine(vg, chipX + 8f, chipY + 0.9f, chipX + chipW - 8f, chipY + 0.9f, 0.85f,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, chipHov ? 70 : 38));
        }
        nanoVGHelper.drawHollowRoundRect(vg, chipX + 0.5f, chipY + 0.5f, chipW - 1f, chipH - 1f, chipBorder, 8f, 1.0f);
        if (monoDark) {
            nanoVGHelper.drawCircle(vg, chipX + 12f, chipY + 14f, 2.8f, 0xEEFFFFFF);
        } else {
            nanoVGHelper.drawCircle(vg, chipX + 12f, chipY + 14f, 4.8f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 55));
            nanoVGHelper.drawCircle(vg, chipX + 12f, chipY + 14f, 2.8f, RTConfigTheme.accentLight());
        }
        String rawProf = Profiles.getCurrentProfile();
        String profName = (rawProf == null || rawProf.trim().isEmpty()) ? "Default" : rawProf.trim();
        float maxProfW = chipW - 44f;
        while (profName.length() > 3 && nanoVGHelper.getTextWidth(vg, profName, 11f, Fonts.SEMIBOLD) > maxProfW) {
            profName = profName.substring(0, profName.length() - 1);
        }
        if (rawProf != null && rawProf.trim().length() > profName.length()) {
            profName = profName + "...";
        }
        nanoVGHelper.drawText(vg, profName, chipX + 22f, chipY + 14.5f, RTConfigTheme.text95(), 11f, Fonts.SEMIBOLD);
        nanoVGHelper.drawText(vg, RTConfigI18n.isRussian() ? "Проф." : "Edit", chipX + chipW - 34f, chipY + 14.5f,
                chipHov ? (monoDark ? 0xFFFFFFFF : RTConfigTheme.accentLight()) : RTConfigTheme.text50(), 9.2f, Fonts.MEDIUM);
        if (chipHov && inputHandler.isClicked()) {
            RTConfigClientBridge bridge = RTConfigClientBridge.get();
            if (bridge != null) bridge.playUiSound(1.06f);
            openProfilesPage();
        }

        int splitIdx = Preferences.useNewMenuHud ? 5 : 2;
        int modStartY = y + 148;
        if (!monoDark) {
            nanoVGHelper.drawText(vg, RTConfigI18n.tr("MOD CONFIG"), x + 16, y + 132, RTConfigTheme.text50(), 12, Fonts.SEMIBOLD);
        }
        for (int i = 0; i <= splitIdx; i++) {
            buttons.get(i).draw(vg, x + 16, modStartY + i * 36, inputHandler);
        }

        int groupDividerY = modStartY + (splitIdx + 1) * 36 + 14;
        if (RTConfigTheme.isMinecraftTheme()) {
            nanoVGHelper.drawRect(vg, x + 14, groupDividerY, 196, 2, 0xFF1C1A1C);
        } else {
            nanoVGHelper.drawLine(vg, x + 16, groupDividerY, x + 208, groupDividerY, 1, monoDark ? 0x1EFFFFFF : RTConfigTheme.divider());
        }

        int personalStartY = groupDividerY + 36;
        if (!monoDark) {
            nanoVGHelper.drawText(vg, RTConfigI18n.tr("PERSONALIZATION"), x + 16, groupDividerY + 20, RTConfigTheme.text50(), 12, Fonts.SEMIBOLD);
        }
        for (int i = splitIdx + 1; i < buttons.size(); i++) {
            buttons.get(i).draw(vg, x + 16, personalStartY + (i - (splitIdx + 1)) * 36, inputHandler);
        }
        sidebarY = 0;

        // Subtle accent indicator bar beside the active sidebar button in non-monochrome glass mode
        if (glass && !monoDark && selected >= 0 && selected < buttons.size()) {
            float railY = moveAnimation != null ? (y + moveAnimation.get(0)) : (y + getButtonRelY(selected));
            nanoVGHelper.drawRoundedRect(vg, x + 9f, railY + 8f, 2.5f, 20f, RTConfigTheme.accentLight(), 1.25f);
        }

        // Bottom dock buttons separated by the hairline at y+646 in OneConfigGui
        chatTabButton.draw(vg, x + 16, y + 660, inputHandler);
        hudButton.draw(vg, x + 16, y + 704, inputHandler);
        closeButton.draw(vg, x + 16, y + 748, inputHandler);
    }

    public void pageOpened(String page) {
        pageOpened(page, false);
    }

    public void pageOpened(String page, boolean instant) {
        String target = page;
        if (!Preferences.useNewMenuHud && ("All".equalsIgnoreCase(target) || "HUD".equalsIgnoreCase(target) || "Visual".equalsIgnoreCase(target) || "Misc".equalsIgnoreCase(target))) {
            target = "Mods";
        } else if (Preferences.useNewMenuHud && "Mods".equalsIgnoreCase(target)) {
            target = "All";
        }
        List<BasicButton> buttons = getActiveButtons();
        for (BasicButton button : buttons) {
            if (!button.getText().equalsIgnoreCase(target)) continue;
            moveSideBar(button, instant);
            return;
        }
    }

    private int getButtonRelY(int idx) {
        int splitIdx = Preferences.useNewMenuHud ? 5 : 2;
        if (idx <= splitIdx) {
            return 148 + idx * 36;
        }
        int personalStart = 148 + (splitIdx + 1) * 36 + 50;
        return personalStart + (idx - (splitIdx + 1)) * 36;
    }

    private void moveSideBar(BasicButton button) {
        moveSideBar(button, false);
    }

    private void moveSideBar(BasicButton button, boolean instant) {
        List<BasicButton> buttons = getActiveButtons();
        if (selected < 0 || selected >= buttons.size()) selected = 0;
        int nextIdx = buttons.indexOf(button);
        if (nextIdx < 0) return;
        if (nextIdx == selected) {
            if (moveAnimation == null) {
                button.setActiveTextHighlight(false);
                button.setColorPalette(ColorPalette.PRIMARY);
            }
            return;
        }
        BasicButton prevBtn = buttons.get(selected);
        float fromRelY = moveAnimation != null ? moveAnimation.get(0) : getButtonRelY(selected);
        float toRelY = getButtonRelY(nextIdx);
        prevBtn.setActiveTextHighlight(false);
        prevBtn.setColorPalette(ColorPalette.TERTIARY);
        selected = nextIdx;
        if (instant || !Preferences.showPageAnimations) {
            moveAnimation = null;
            sizeAnimation = null;
            button.setActiveTextHighlight(false);
            button.setColorPalette(ColorPalette.PRIMARY);
        } else {
            button.setColorPalette(ColorPalette.TERTIARY);
            button.setActiveTextHighlight(true);
            moveAnimation = new EaseOutExpo(220, fromRelY, toRelY, false);
            sizeAnimation = new DummyAnimation(36);
        }
    }

    private int calcAndIncrementLn(int n) {
        sidebarY = n + 36;
        return sidebarY;
    }
}
