/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost and Kendell R.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 * Co-author: Kendell R (KTibow) <https://github.com/KTibow>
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

import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.ColorAnimation;
import cc.polyfrost.oneconfig.gui.animations.DummyAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseOutExpo;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.gui.pages.ModsPage;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.gui.pages.SubModsPage;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.config.OneConfigConfig;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.config.SubMainConfig;
import cc.polyfrost.oneconfig.internal.config.compatibility.forge.ForgeCompat;
import cc.polyfrost.oneconfig.internal.config.core.ConfigCore;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import org.jetbrains.annotations.NotNull;

public class ModCard extends BasicElement {
    private final Mod modData;
    private final BasicButton favoriteButton = new BasicButton(32, 32, SVGs.HEART_OUTLINE, BasicButton.ALIGNMENT_CENTER, ColorPalette.TERTIARY);
    private final ColorAnimation colorFrame = new ColorAnimation(ColorPalette.SECONDARY);
    private final ColorAnimation colorToggle;
    private Animation toggleAnim;
    private boolean active, disabled, favorite;
    private boolean isHoveredMain = false;
    private boolean isHoveredMore = false;
    private boolean isHoveredFav = false;
    private final ModsPage page;

    public ModCard(@NotNull Mod mod, boolean active, boolean disabled, boolean favorite, ModsPage page) {
        super(Preferences.useNewMenuHud ? 320 : 244, Preferences.useNewMenuHud ? 148 : 119, false);
        this.modData = mod;
        this.active = active;
        this.toggled = active;
        this.colorToggle = new ColorAnimation(active ? ColorPalette.PRIMARY : ColorPalette.SECONDARY);
        this.toggleAnim = new DummyAnimation(active ? 1f : 0f);
        this.disabled = disabled;
        this.favorite = favorite;
        favoriteButton.setToggled(favorite);
        this.page = page;
    }

    @Override
    public void draw(long vg, float x, float y, InputHandler inputHandler) {
        if (Preferences.useNewMenuHud) {
            setWidth(320);
            setHeight(148);
            super.update(x, y, inputHandler);
            drawNewStyle(vg, x, y, inputHandler);
            return;
        }

        setWidth(244);
        setHeight(119);
        super.update(x, y, inputHandler);
        drawClassicStyle(vg, x, y, inputHandler);
    }

    private void drawNewStyle(long vg, float x, float y, InputHandler inputHandler) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        ScissorHelper scissor = ScissorHelper.INSTANCE;
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        boolean canToggle = modData.config != null && modData.config.canToggle;
        if (canToggle) {
            boolean live = modData.config.enabled;
            if (live != this.active) {
                setActiveState(live);
            }
        }
        this.favorite = OneConfigConfig.favoriteMods.contains(modData.name);

        boolean favHovered = inputHandler.isAreaHovered(x + width - 66, y + 14, 24, 22);
        boolean moreHovered = inputHandler.isAreaHovered(x + width - 38, y + 14, 24, 22);
        boolean toggleHovered = canToggle && !disabled && inputHandler.isAreaHovered(x + 12, y + height - 36, 98, 26);
        boolean pillHovered = !disabled && inputHandler.isAreaHovered(x + width - 114, y + height - 36, 102, 26);
        boolean cardBodyHovered = !disabled && (pillHovered || (inputHandler.isAreaHovered(x, y, width, height)
                && !favHovered && !moreHovered && !toggleHovered));

        isHoveredFav = favHovered;
        isHoveredMore = moreHovered;
        isHoveredMain = cardBodyHovered;

        Scissor cardScissor = scissor.scissor(vg, x, y, width, height);
        if (disabled) nvg.setAlpha(vg, 0.5f);

        final boolean isGlass = Preferences.isGlassMenu() && !RTConfigTheme.isMinecraftTheme();
        // Card container matching ClientModuleCard with Liquid Glass rim & V3 Glass accent wash
        int cardBg = isGlass && active
                ? RTConfigTheme.blend(cardBodyHovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard(), RTConfigTheme.accent(), cardBodyHovered ? 0.14f : 0.08f)
                : (cardBodyHovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard());
        int borderCol = active
                ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), cardBodyHovered ? 235 : (isGlass ? 190 : 165))
                : (cardBodyHovered ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());
        nvg.drawRoundedRect(vg, x, y, width, height, cardBg, 14f);
        if (isGlass) {
            nvg.drawGradientRoundedRect(vg, x + 1f, y + 1f, width - 2f, 44f,
                    RTConfigTheme.withAlpha(active ? RTConfigTheme.accentLight() : 0xFFFFFFFF, active ? (cardBodyHovered ? 38 : 24) : (cardBodyHovered ? 22 : 12)),
                    0x00FFFFFF, 13f, NanoVGHelper.GradientDirection.DOWN);
            if (active) {
                nvg.drawRoundedRect(vg, x + 1.5f, y + 18f, 3.0f, height - 68f,
                        RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 210), 1.5f);
            }
        }
        nvg.drawLine(vg, x + 14f, y + 1.0f, x + width - 14f, y + 1.0f, 1.0f,
                RTConfigTheme.withAlpha(active ? RTConfigTheme.accentLight() : RTConfigTheme.text100(), cardBodyHovered ? 64 : (isGlass ? 38 : 26)));
        nvg.drawHollowRoundRect(vg, x, y, width, height, borderCol, 14f, active ? 1.45f : 1f);

        // Top-left icon tile (42x42)
        int iconBoxBg = active
                ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), 42)
                : RTConfigTheme.bgInput();
        nvg.drawRoundedRect(vg, x + 14, y + 14, 42, 42, iconBoxBg, 10f);
        nvg.drawHollowRoundRect(vg, x + 14, y + 14, 42, 42,
                active ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), 145) : RTConfigTheme.controlBorder(), 10f, 1f);
        drawNewStyleIcon(nvg, vg, x, y, bridge);

        // Top-right aligned Favorite Star + Icon Editor "..."
        int favBg = favorite
                ? RTConfigTheme.withAlpha(0xFFF59E0B, favHovered ? 64 : 38)
                : (favHovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgInput());
        int favBorder = favorite ? RTConfigTheme.withAlpha(0xFFFBBF24, 210) : RTConfigTheme.controlBorder();
        int favCol = favorite ? 0xFFFBBF24 : (favHovered ? RTConfigTheme.text100() : RTConfigTheme.text60());
        nvg.drawRoundedRect(vg, x + width - 66, y + 14, 24, 22, favBg, 6f);
        nvg.drawHollowRoundRect(vg, x + width - 66, y + 14, 24, 22, favBorder, 6f, 1f);
        nvg.drawStar(vg, x + width - 54f, y + 25f, 5.8f, 2.55f, favCol, true);

        int moreBg = moreHovered ? RTConfigTheme.accent() : RTConfigTheme.bgInput();
        int moreCol = moreHovered ? RTConfigTheme.onAccent(255) : RTConfigTheme.text80();
        nvg.drawRoundedRect(vg, x + width - 38, y + 14, 24, 22, moreBg, 6f);
        nvg.drawHollowRoundRect(vg, x + width - 38, y + 14, 24, 22,
                moreHovered ? RTConfigTheme.accentLight() : RTConfigTheme.controlBorder(), 6f, 1f);
        nvg.drawCircle(vg, x + width - 30.5f, y + 25f, 1.45f, moreCol);
        nvg.drawCircle(vg, x + width - 26f, y + 25f, 1.45f, moreCol);
        nvg.drawCircle(vg, x + width - 21.5f, y + 25f, 1.45f, moreCol);

        // Header Band (strictly left of top-right [Star] and [...] buttons)
        String cleanName = RTConfigI18n.tr(modData.name.replaceAll("§.", ""));
        String subtitle;
        String descLine;
        if (modData instanceof ForgeCompat.ForgeCompatMod) {
            subtitle = RTConfigI18n.tr("Forge Mod");
            descLine = RTConfigI18n.tr("External Forge mod integration and settings.");
        } else if (modData.modType == ModType.THIRD_PARTY) {
            subtitle = RTConfigI18n.tr("3rd-Party Mod");
            descLine = RTConfigI18n.tr("Third-party mod configuration managed via OneConfig.");
        } else {
            subtitle = RTConfigI18n.tr("OneConfig Mod");
            descLine = RTConfigI18n.tr("Click card to configure module options and settings.");
        }
        float titleMaxW = width - 142f;
        float titleFontSize = 14.0f;
        while (titleFontSize > 11.4f && nvg.getTextWidth(vg, cleanName, titleFontSize, Fonts.SEMIBOLD) > titleMaxW) {
            titleFontSize -= 0.5f;
        }
        String fittedName = fitTitleWidth(nvg, vg, cleanName, titleMaxW, titleFontSize);
        Scissor headScissor = scissor.scissor(vg, x + 64f, y + 12f, titleMaxW + 4f, 44f);
        nvg.drawText(vg, fittedName, x + 66f, y + 24.5f, RTConfigTheme.text100(), titleFontSize, Fonts.SEMIBOLD);
        float subX = x + 66f;
        if (isGlass && active) {
            nvg.drawCircle(vg, subX + 3f, y + 43.5f, 2.5f, RTConfigTheme.accentLight());
            subX += 9f;
        }
        nvg.drawText(vg, fitTitleWidth(nvg, vg, subtitle, isGlass && active ? (titleMaxW - 9f) : titleMaxW, 10.2f), subX, y + 43.5f,
                active ? RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 220) : RTConfigTheme.text55(), 10.2f, Fonts.MEDIUM);
        scissor.resetScissor(vg, headScissor);

        // Full-width description band cleanly below icon & top-right buttons
        Scissor descScissor = scissor.scissor(vg, x + 13f, y + 60f, width - 26f, height - 106f);
        nvg.drawText(vg, fitTitleWidth(nvg, vg, descLine, width - 28f, 11.0f), x + 14f, y + 73f, RTConfigTheme.text65(), 11.0f, Fonts.REGULAR);
        scissor.resetScissor(vg, descScissor);

        // Divider above footer controls
        nvg.drawLine(vg, x + 12, y + height - 44, x + width - 12, y + height - 44, 1f, RTConfigTheme.divider());

        // Bottom-left On/Off toggle switch
        float prog = toggleAnim.get();
        float trackX = x + 14;
        float trackY = y + height - 32;
        int trackCol = active
                ? RTConfigTheme.accent()
                : (toggleHovered ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal());
        if (isGlass && active) {
            nvg.drawRoundedRect(vg, trackX - 2f, trackY - 2f, 44f, 24f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), toggleHovered ? 72 : 44), 12f);
        }
        nvg.drawRoundedRect(vg, trackX, trackY, 40, 20, trackCol, 10f);
        if (!active) {
            nvg.drawHollowRoundRect(vg, trackX, trackY, 40, 20, RTConfigTheme.controlBorder(), 10f, 1f);
        }
        float knobX = trackX + 3 + prog * 20f;
        nvg.drawRoundedRect(vg, knobX, trackY + 3, 14, 14, active ? RTConfigTheme.onAccent(255) : RTConfigTheme.text90(), 7f);

        String stateLabel = !canToggle
                ? RTConfigI18n.tr("ACTIVE")
                : RTConfigI18n.tr(active ? "ON" : "OFF");
        nvg.drawText(vg, stateLabel, trackX + 48, trackY + 11,
                active ? RTConfigTheme.text100() : RTConfigTheme.text60(), 12f, Fonts.SEMIBOLD);

        // Bottom-right config/forge pill
        float pillX = x + width - 114;
        float pillY = y + height - 34;
        int pillBg = pillHovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgInput();
        int pillBorder = pillHovered ? RTConfigTheme.accent() : RTConfigTheme.controlBorder();
        int pillTextCol = pillHovered ? RTConfigTheme.text100() : RTConfigTheme.text75();
        String pillLabel = (modData instanceof ForgeCompat.ForgeCompatMod)
                ? RTConfigI18n.tr("FORGE")
                : RTConfigI18n.tr("CONFIG");
        nvg.drawRoundedRect(vg, pillX, pillY, 100, 24, pillBg, 8f);
        nvg.drawHollowRoundRect(vg, pillX, pillY, 100, 24, pillBorder, 8f, 1f);
        nvg.drawCenteredText(vg, pillLabel, pillX + 50, pillY + 13, pillTextCol, 11f, Fonts.SEMIBOLD);

        if (inputHandler.isClicked()) {
            if (favHovered) {
                favorite = !favorite;
                if (favorite) OneConfigConfig.favoriteMods.add(modData.name);
                else OneConfigConfig.favoriteMods.remove(modData.name);
                favoriteButton.setToggled(favorite);
                if (bridge != null) bridge.playUiSound(favorite ? 1.22f : 0.90f);
                ConfigCore.sortMods();
                if (page != null) page.reloadMods();
            } else if (moreHovered) {
                if (bridge != null) {
                    bridge.playUiSound(1.04f);
                    bridge.openModIconEditor(modData.name);
                }
            } else if (toggleHovered && canToggle) {
                setActiveState(!active);
                modData.config.enabled = active;
                modData.config.save();
                colorToggle.setPalette(active ? ColorPalette.PRIMARY : ColorPalette.SECONDARY);
                if (bridge != null) bridge.playUiSound(active ? 1.15f : 0.88f);
            }
        }

        this.toggled = this.active;
        nvg.setAlpha(vg, 1f);
        scissor.resetScissor(vg, cardScissor);
    }

    private void drawNewStyleIcon(NanoVGHelper nvg, long vg, float x, float y, RTConfigClientBridge bridge) {
        String customIcon = bridge != null ? bridge.getCustomModIconPath(modData.name) : null;
        if (customIcon != null && !customIcon.isEmpty()) {
            if (nvg.drawFileImage(vg, "mod_icon_" + modData.name, customIcon, x + 20, y + 20, 30, 30, 6f, 1f, 256)) {
                return;
            }
        }
        if (modData.modIcon != null) {
            if (modData.modIcon.toLowerCase().endsWith(".svg")) {
                int svgCol = active ? RTConfigTheme.accent() : RTConfigTheme.text80();
                nvg.drawSvg(vg, modData.modIcon, x + 23, y + 23, 24, 24, svgCol);
            } else {
                nvg.drawRoundImage(vg, modData.modIcon, x + 20, y + 20, 30, 30, 6f);
            }
        } else {
            int svgCol = active ? RTConfigTheme.accent() : RTConfigTheme.text80();
            nvg.drawSvg(vg, SVGs.GEAR_SIX_FILL, x + 23, y + 23, 24, 24, svgCol);
        }
    }

    private void drawClassicStyle(long vg, float x, float y, InputHandler inputHandler) {
        ScissorHelper scissorHelper = ScissorHelper.INSTANCE;
        NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;

        isHoveredFav = false;
        String cleanName = RTConfigI18n.tr(modData.name.replaceAll("§.", ""));
        Scissor scissor = scissorHelper.scissor(vg, x, y, width, height);

        isHoveredMore = inputHandler.isAreaHovered(x + width - 32, y + 6, 26, 20);
        isHoveredMain = inputHandler.isAreaHovered(x, y, width, 87) && !isHoveredMore;
        boolean isHoveredSecondary = inputHandler.isAreaHovered(x, y + 87, width - 32, 32) && !disabled;
        if (disabled) nanoVGHelper.setAlpha(vg, 0.5f);
        nanoVGHelper.drawRoundedRectVaried(vg, x, y, width, 87, colorFrame.getColor(isHoveredMain, isHoveredMain && Platform.getMousePlatform().isButtonDown(0)), 12f, 12f, 0f, 0f);
        nanoVGHelper.drawRoundedRectVaried(vg, x, y + 87, width, 32, colorToggle.getColor(isHoveredSecondary, isHoveredSecondary && Platform.getMousePlatform().isButtonDown(0)), 0f, 0f, 12f, 12f);
        nanoVGHelper.drawLine(vg, x, y + 86, x + width, y + 86, 2, RTConfigTheme.controlBorder());

        drawIcon(nanoVGHelper, vg, x, y, cleanName);

        // "..." button in top-right of card preview area to upload/draw custom mod icon
        int moreBg = isHoveredMore ? RTConfigTheme.accent() : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 185);
        int moreCol = isHoveredMore ? RTConfigTheme.onAccent(255) : RTConfigTheme.text85();
        nanoVGHelper.drawRoundedRect(vg, x + width - 32, y + 6, 26, 20, moreBg, 6f);
        nanoVGHelper.drawHollowRoundRect(vg, x + width - 32, y + 6, 26, 20, RTConfigTheme.controlBorder(), 6f, 1f);
        nanoVGHelper.drawCenteredText(vg, "...", x + width - 19, y + 16, moreCol, 12f, Fonts.BOLD);
        if (isHoveredMore && inputHandler.isClicked()) {
            RTConfigClientBridge bridge = RTConfigClientBridge.get();
            if (bridge != null) {
                bridge.openModIconEditor(modData.name);
            }
        }

        favoriteButton.draw(vg, x + 212, y + 87, inputHandler);
        favorite = favoriteButton.isToggled();
        if (favoriteButton.isClicked()) {
            if (favorite) OneConfigConfig.favoriteMods.add(modData.name);
            else OneConfigConfig.favoriteMods.remove(modData.name);
            ConfigCore.sortMods();
            page.reloadMods();
        }
        Scissor scissor2 = scissorHelper.scissor(vg, x, y + 87, width - 32, 32);
        int nameAlpha = (int) (colorToggle.getAlpha() * 255);
        int toggleTextColor = active ? RTConfigTheme.onAccent(nameAlpha) : RTConfigTheme.withAlpha(RTConfigTheme.text100(), nameAlpha);
        nanoVGHelper.drawText(vg, cleanName, x + 12, y + 103, toggleTextColor, 14f, Fonts.MEDIUM);
        scissorHelper.resetScissor(vg, scissor2);
        if (favorite) favoriteButton.setLeftIcon(SVGs.HEART_FILL);
        else favoriteButton.setLeftIcon(SVGs.HEART_OUTLINE);

        if (clicked && (isHoveredMain || isHoveredMore)) {
            if (!active) toggled = false;
        }
        if (clicked && favoriteButton.hovered) toggled = false;
        if (clicked && !isHoveredSecondary && active) toggled = true;
        if (!active & disabled) toggled = false;

        if (active != toggled) {
            if (modData.config != null && modData.config.canToggle) {
                setActiveState(toggled);
                colorToggle.setPalette(active ? ColorPalette.PRIMARY : ColorPalette.SECONDARY);
                modData.config.enabled = active;
                modData.config.save();
            } else {
                toggled = active = true;
            }
        }
        nanoVGHelper.setAlpha(vg, 1f);
        scissorHelper.resetScissor(vg, scissor);
    }

    private void setActiveState(boolean next) {
        if (this.active == next) return;
        this.active = next;
        this.toggled = next;
        this.toggleAnim = new EaseOutExpo(180, next ? 0f : 1f, next ? 1f : 0f, false);
    }

    protected void drawIcon(NanoVGHelper nanoVGHelper, long vg, float x, float y, String cleanName) {
        int width = modData.iconWidth == -1 ? 56 : modData.iconWidth;
        int height = modData.iconHeight == -1 ? width : modData.iconHeight;

        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        String customIcon = bridge != null ? bridge.getCustomModIconPath(modData.name) : null;
        if (customIcon != null && !customIcon.isEmpty()) {
            if (nanoVGHelper.drawFileImage(vg, "mod_icon_" + modData.name, customIcon, x + 122 - (width / 2f), y + 43 - (height / 2f), width, height, 10f, 1f, 256)) {
                return;
            }
        }

        if (modData.modIcon != null) {
            if (modData.modIcon.toLowerCase().endsWith(".svg")) {
                int svgColor = active ? RTConfigTheme.accent() : RTConfigTheme.text75();
                nanoVGHelper.drawSvg(vg, modData.modIcon, x + 122 - (width / 2f), y + 43 - (height / 2f), width, height, svgColor);
            } else {
                nanoVGHelper.drawRoundImage(vg, modData.modIcon, x + 122 - (width / 2f), y + 43 - (height / 2f), width, height, 12f);
            }
        } else {
            nanoVGHelper.drawText(vg, cleanName, x + Math.max(0, (244 - nanoVGHelper.getTextWidth(vg, cleanName, 16, Fonts.BOLD))) / 2f, y + 44, RTConfigTheme.withAlpha(RTConfigTheme.text100(), (int) (colorFrame.getAlpha() * 255)), 16, Fonts.BOLD);
        }
    }

    public void onClick() {
        if (isHoveredMain && !isHoveredMore && !isHoveredFav && !disabled) {
            RTConfigClientBridge bridge = RTConfigClientBridge.get();
            if (bridge != null) bridge.playUiSound(1.02f);

            if (modData instanceof ForgeCompat.ForgeCompatMod) {
                Runnable runnable = ForgeCompat.compatMods.get(modData);
                if (runnable != null) {
                    runnable.run();
                    return;
                }
            }

            if (modData.config instanceof SubMainConfig) {
                Page page = new ModConfigPage(ConfigCore.getParentMod(modData).defaultPage);
                page.setTitle("Settings");
                open(page);
            } else if (ConfigCore.subMods.get(modData) != null) {
                open(new SubModsPage(modData));
            } else {
                open(new ModConfigPage(modData.defaultPage));
            }
        }
    }

    private static void open(Page page) {
        OneConfigGui.INSTANCE.openPage(page);
    }

    public Mod getModData() {
        return modData;
    }

    public boolean isDisabled() {
        return disabled;
    }

    public void setDisabled(boolean disabled) {
        this.disabled = disabled;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isFavorite() {
        return favorite;
    }

    private static String fitTitleWidth(NanoVGHelper nvg, long vg, String text, float maxW, float size) {
        if (text == null || text.isEmpty()) return "";
        if (nvg.getTextWidth(vg, text, size, Fonts.SEMIBOLD) <= maxW) return text;
        String cut = text;
        while (cut.length() > 3 && nvg.getTextWidth(vg, cut + "...", size, Fonts.SEMIBOLD) > maxW) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }
}
