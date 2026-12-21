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

import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.config.elements.OptionCategory;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.config.elements.OptionSubcategory;
import cc.polyfrost.oneconfig.config.elements.SubConfig;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.config.core.ConfigCore;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.SearchUtils;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static cc.polyfrost.oneconfig.gui.elements.BasicButton.SIZE_32;

public class ModConfigPage extends Page {
    private final OptionPage page;
    private final List<BasicButton> categories = new ArrayList<>();
    private String selectedCategory;
    private int totalSize = 724;
    private final boolean base;
    private final String clientModuleId;
    private long pendingResetUntilMs = 0L;

    public ModConfigPage(OptionPage page, boolean base) {
        this(page, base, null);
    }

    public ModConfigPage(OptionPage page, boolean base, String clientModuleId) {
        super(page.name);
        this.page = page;
        this.base = base;
        this.clientModuleId = clientModuleId;
        if (page.categories.size() == 0) return;
        for (String category : page.categories.keySet()) {
            selectedCategory = category;
            break;
        }
        if (page.categories.size() < 2) return;
        for (String category : page.categories.keySet()) {
            BasicButton button = new BasicButton(0, SIZE_32, category, BasicButton.ALIGNMENT_CENTER, ColorPalette.SECONDARY);
            button.setClickAction(() -> switchCategory(category));
            button.setToggleable(true);
            if (category.equals(selectedCategory)) button.setToggled(true);
            categories.add(button);
        }
    }

    public ModConfigPage(OptionPage page) {
        this(page, false, null);
    }

    private int categoryY = 0;
    private int lastLanguage = -1;

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        if (page.categories.size() == 0) return;
        ScissorHelper scissorHelper = ScissorHelper.INSTANCE;
        int optionY = y + (page.categories.size() == 1 ? (clientModuleId != null ? 54 : 16) : 64) + categoryY;

        if ("vis_crosshair".equals(clientModuleId) || "vis_motionblur".equals(clientModuleId) || "hud_potion".equals(clientModuleId)) {
            optionY += drawModuleLivePreview(vg, x + 30, optionY, 996);
        }

        List<OptionSubcategory> subcategories = getSubcategories();
        for (OptionSubcategory subCategory : subcategories) {
            optionY += subCategory.draw(vg, x + 30, optionY, inputHandler);
        }
        String q = OneConfigGui.INSTANCE == null ? "" : OneConfigGui.INSTANCE.getSearchValue().trim();
        if (!q.isEmpty()) {
            optionY += drawCrossModuleSearchResults(vg, x + 30, optionY, 996, q, inputHandler);
        }
        scissorHelper.save();
        scissorHelper.clearScissors(vg);
        for (OptionSubcategory subCategory : subcategories) {
            subCategory.drawLast(vg, x + 30, inputHandler);
        }
        scissorHelper.restore(vg);
        totalSize = optionY - y;
    }

    private static final Set<String> SEARCH_WRAPPER_NAMES = new HashSet<>(Arrays.asList(
            "HUDs", "Visuals", "Tweaks", "Interface", "Optimizer", "Main Menu", "Custom Cursor",
            "RTConfig HUDs", "RTConfig Visuals", "RTConfig Tweaks", "RTConfig Interface",
            "RTConfig Optimizer", "RTConfig Main Menu", "RTConfig Cursor"
    ));

    private static final Set<String> SEARCH_SYSTEM_NAMES = new HashSet<>(Arrays.asList(
            "RTConfig Theme", "OneConfig", "Preferences"
    ));

    private static final class SearchModuleHit {
        final String title;
        final String subLabel;
        final Runnable onClick;

        SearchModuleHit(String title, String subLabel, Runnable onClick) {
            this.title = title;
            this.subLabel = subLabel;
            this.onClick = onClick;
        }
    }

    private int drawCrossModuleSearchResults(long vg, float x, float y, float w, String query, InputHandler inputHandler) {
        String qLower = query.toLowerCase(Locale.ROOT);
        List<SearchModuleHit> hits = new ArrayList<>();
        RTConfigClientBridge bridge = RTConfigClientBridge.get();

        if (bridge != null) {
            for (RTConfigClientBridge.ClientModuleEntry e : bridge.getClientModules("ALL")) {
                if (e.id.equals(clientModuleId)) continue;
                boolean match = SearchUtils.isSimilar(e.name, query)
                        || SearchUtils.isSimilar(RTConfigI18n.tr(e.name), query)
                        || SearchUtils.isSimilar(e.description, query)
                        || SearchUtils.isSimilar(RTConfigI18n.tr(e.description), query)
                        || bridge.matchesClientModuleSearch(e.id, qLower);
                if (!match) continue;
                String sec = "HUD".equalsIgnoreCase(e.section) ? "HUD"
                        : ("VISUAL".equalsIgnoreCase(e.section) ? "Visual" : "Misc");
                hits.add(new SearchModuleHit(RTConfigI18n.tr(e.name), RTConfigI18n.tr(sec), () -> {
                    OptionPage target = bridge.openClientModulePage(e.id);
                    if (target != null && OneConfigGui.INSTANCE != null) {
                        bridge.playUiSound(1.04f);
                        OneConfigGui.INSTANCE.openPage(new ModConfigPage(target, false, e.id));
                    }
                }));
                if (hits.size() >= 12) break;
            }
        }

        if (hits.size() < 12) {
            for (Mod m : ConfigCore.mods) {
                if (m == null || m.defaultPage == null || m.defaultPage == page || (m.config instanceof SubConfig)) continue;
                if (SEARCH_SYSTEM_NAMES.contains(m.name) && m.modType != ModType.THIRD_PARTY) continue;
                if (Preferences.useNewMenuHud && SEARCH_WRAPPER_NAMES.contains(m.name) && m.modType != ModType.THIRD_PARTY) continue;
                if (!SearchUtils.isSimilar(m.name, query) && !SearchUtils.isSimilar(RTConfigI18n.tr(m.name), query)) continue;
                String sub = m.modType == ModType.THIRD_PARTY ? RTConfigI18n.tr("3rd Party") : RTConfigI18n.tr("Module");
                hits.add(new SearchModuleHit(RTConfigI18n.tr(m.name), sub, () -> {
                    if (OneConfigGui.INSTANCE != null) {
                        if (bridge != null) bridge.playUiSound(1.04f);
                        OneConfigGui.INSTANCE.openPage(new ModConfigPage(m.defaultPage, false));
                    }
                }));
                if (hits.size() >= 12) break;
            }
        }

        if (hits.isEmpty()) return 0;

        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        nvg.drawLine(vg, x, y + 6f, x + w, y + 6f, 1f, RTConfigTheme.divider());
        nvg.drawText(vg, RTConfigI18n.tr("Other Modules"), x, y + 24f, RTConfigTheme.text85(), 13f, Fonts.SEMIBOLD);

        float gap = 12f;
        float rowGap = 10f;
        float cardW = (w - gap * 2f) / 3f;
        float cardH = 44f;
        float gridY = y + 36f;

        for (int i = 0; i < hits.size(); i++) {
            int col = i % 3;
            int row = i / 3;
            float cx = x + col * (cardW + gap);
            float cy = gridY + row * (cardH + rowGap);
            SearchModuleHit hit = hits.get(i);
            boolean hov = inputHandler.isAreaHovered((int) cx, (int) cy, (int) cardW, (int) cardH);

            int bg = hov ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard();
            int br = hov ? RTConfigTheme.accent() : RTConfigTheme.controlBorder();
            nvg.drawRoundedRect(vg, cx, cy, cardW, cardH, bg, 10f);
            nvg.drawHollowRoundRect(vg, cx, cy, cardW, cardH, br, 10f, hov ? 1.25f : 1f);

            String fittedTitle = fitText(nvg, vg, hit.title, cardW - 34f, 12f, Fonts.SEMIBOLD);
            String fittedSub = fitText(nvg, vg, hit.subLabel, cardW - 34f, 9.5f, Fonts.MEDIUM);
            nvg.drawText(vg, fittedTitle, cx + 12f, cy + 16f, RTConfigTheme.text100(), 12f, Fonts.SEMIBOLD);
            nvg.drawText(vg, fittedSub, cx + 12f, cy + 31.5f, hov ? RTConfigTheme.accentLight() : RTConfigTheme.text60(), 9.5f, Fonts.MEDIUM);
            nvg.drawCenteredText(vg, ">", cx + cardW - 14f, cy + cardH * 0.5f + 0.5f, hov ? RTConfigTheme.accent() : RTConfigTheme.text50(), 12f, Fonts.BOLD);

            if (hov && inputHandler.isClicked()) {
                hit.onClick.run();
                break;
            }
        }

        int rows = (hits.size() + 2) / 3;
        return Math.round(36f + rows * (cardH + rowGap) + 12f);
    }

    private static String fitText(NanoVGHelper nvg, long vg, String text, float maxW, float size, cc.polyfrost.oneconfig.renderer.font.Font font) {
        if (text == null || text.isEmpty()) return "";
        if (nvg.getTextWidth(vg, text, size, font) <= maxW) return text;
        String t = text;
        while (t.length() > 3 && nvg.getTextWidth(vg, t + "...", size, font) > maxW) {
            t = t.substring(0, t.length() - 1);
        }
        return t + "...";
    }

    private int drawModuleLivePreview(long vg, float x, float y, float w) {
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        if (bridge == null) return 0;
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;

        float h = "hud_potion".equals(clientModuleId) ? 104f : 92f;
        nvg.drawRoundedRect(vg, x, y, w, h, RTConfigTheme.bgCard(), 12f);
        nvg.drawHollowRoundRect(vg, x, y, w, h, RTConfigTheme.controlBorder(), 12f, 1f);

        if ("vis_crosshair".equals(clientModuleId)) {
            RTConfigClientBridge.CrosshairPreviewData data = bridge.getCrosshairPreviewData();
            if (data == null) return 0;

            String title = RTConfigI18n.tr("Live Crosshair Preview (1:1)");
            nvg.drawText(vg, title, x + 16f, y + 22f, RTConfigTheme.text100(), 13.5f, Fonts.SEMIBOLD);
            String sub = (data.gridSize + "x" + data.gridSize)
                    + "  •  "
                    + (data.frameCount > 1 ? (data.frameCount + " " + RTConfigI18n.tr("Frames")) : RTConfigI18n.tr("Static"))
                    + "  •  "
                    + String.format(Locale.US, "%.2fx", data.scale);
            nvg.drawText(vg, sub, x + 16f, y + 43f, RTConfigTheme.text60(), 11.5f, Fonts.REGULAR);

            // Split light/dark backdrop box on right
            float pw = 240f;
            float ph = 70f;
            float px = x + w - pw - 16f;
            float py = y + 11f;
            nvg.drawRoundedRect(vg, px, py, pw, ph, 0xFF1A2230, 8f);
            nvg.drawRoundedRect(vg, px + pw * 0.5f, py + 1f, pw * 0.5f - 1f, ph - 2f, 0xFFECEFF4, 7f);
            nvg.drawHollowRoundRect(vg, px, py, pw, ph, RTConfigTheme.controlBorder(), 8f, 1f);

            int gs = Math.max(1, data.gridSize);
            float userScale = Math.max(0.25f, Math.min(2.0f, data.scale));
            float totalSpan = 16.0f * userScale;
            float pScale = totalSpan / (float) gs;
            float startX = px + pw * 0.5f - totalSpan * 0.5f;
            float startY = py + ph * 0.5f - totalSpan * 0.5f;
            String grid = data.grid;
            int[] pixels = data.pixels;
            for (int row = 0; row < gs; row++) {
                for (int col = 0; col < gs; col++) {
                    int idx = row * gs + col;
                    int pxVal = (pixels != null && idx < pixels.length) ? pixels[idx] : ((idx < grid.length() && grid.charAt(idx) == '1') ? 1 : 0);
                    if (pxVal == 0) continue;
                    float rx = startX + col * pScale;
                    float ry = startY + row * pScale;
                    int cellCol;
                    if (pxVal == 1) {
                        cellCol = data.invert
                                ? (col < gs / 2 ? 0xFFF2F4F8 : 0xFF14161A)
                                : data.colorRgb;
                    } else {
                        cellCol = pxVal;
                    }
                    if (data.outline && !(pxVal == 1 && data.invert)) {
                        nvg.drawRect(vg, rx - 0.5f, ry - 0.5f, pScale + 1.0f, pScale + 1.0f, 0xFF0A0A0C);
                    }
                    nvg.drawRect(vg, rx, ry, pScale, pScale, cellCol);
                }
            }
            return (int) h + 16;
        }

        if ("vis_motionblur".equals(clientModuleId)) {
            RTConfigClientBridge.MotionBlurPreviewData mb = bridge.getMotionBlurPreviewData();
            if (mb == null) return 0;

            String title = RTConfigI18n.tr("Live Motion Blur Preview");
            nvg.drawText(vg, title, x + 16f, y + 22f, RTConfigTheme.text100(), 13.5f, Fonts.SEMIBOLD);
            String sub = RTConfigI18n.tr(mb.enabled ? "World-Only FBO Accumulation Active" : "Disabled (Enable switch below to preview)");
            nvg.drawText(vg, sub + "  •  " + Math.round(mb.strength) + "%", x + 16f, y + 43f, RTConfigTheme.text60(), 11.5f, Fonts.REGULAR);

            float pw = 280f;
            float ph = 70f;
            float px = x + w - pw - 16f;
            float py = y + 11f;
            nvg.drawRoundedRect(vg, px, py, pw, ph, RTConfigTheme.bgMain(), 8f);
            nvg.drawHollowRoundRect(vg, px, py, pw, ph, RTConfigTheme.controlBorder(), 8f, 1f);

            double t = (System.currentTimeMillis() % 2400L) / 2400.0;
            float headX = px + 24f + (float) (0.5 - 0.5 * Math.cos(t * Math.PI * 2.0)) * (pw - 68f);
            float boxY = py + 21f;
            int ghosts = mb.enabled ? Math.max(2, Math.round(mb.strength / 10f)) : 1;
            float dir = Math.sin(t * Math.PI * 2.0) >= 0 ? -1f : 1f;
            for (int g = ghosts; g >= 1; g--) {
                float gx = headX + dir * g * (mb.strength * 0.085f);
                int alpha = Math.max(18, Math.round((mb.strength / 100f) * (155f / (g * 0.85f))));
                nvg.drawRoundedRect(vg, gx, boxY, 28f, 28f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), alpha), 6f);
            }
            nvg.drawRoundedRect(vg, headX, boxY, 28f, 28f, RTConfigTheme.accent(), 6f);
            nvg.drawHollowRoundRect(vg, headX, boxY, 28f, 28f, 0xFFFFFFFF, 6f, 1.1f);
            return (int) h + 16;
        }

        if ("hud_potion".equals(clientModuleId)) {
            RTConfigClientBridge.PotionPreviewData pd = bridge.getPotionPreviewData();
            if (pd == null) return 0;

            boolean ru = RTConfigI18n.isRussian();
            String[] styleNames = ru
                    ? new String[]{"Иконка эффекта", "Цветной кружок", "Буква эффекта", "Текстовый тег", "Своя картинка"}
                    : new String[]{"Potion Icon", "Colored Dot", "Effect Letter", "Text Format", "Custom Image"};
            int st = Math.max(0, Math.min(styleNames.length - 1, pd.indicatorStyle));
            nvg.drawText(vg, RTConfigI18n.tr("Live Potion Status Preview"), x + 16f, y + 24f, RTConfigTheme.text100(), 13.5f, Fonts.SEMIBOLD);
            nvg.drawText(vg, (ru ? "Обозначение: " : "Indicator: ") + styleNames[st], x + 16f, y + 46f, RTConfigTheme.accentLight(), 11.5f, Fonts.MEDIUM);
            nvg.drawText(vg, ru ? "Изменения отображаются в реальном времени." : "Updates live as you change settings below.", x + 16f, y + 66f, RTConfigTheme.text60(), 11f, Fonts.REGULAR);

            float pw = 316f;
            float ph = h - 18f;
            float px = x + w - pw - 16f;
            float py = y + 9f;
            nvg.drawRoundedRect(vg, px, py, pw, ph, RTConfigTheme.bgMain(), 9f);
            nvg.drawHollowRoundRect(vg, px, py, pw, ph, RTConfigTheme.controlBorder(), 9f, 1f);

            String[] baseNames = ru ? new String[]{"Скорость", "Сила", "Огнестойкость"} : new String[]{"Speed", "Strength", "Fire Resistance"};
            String[] shortCodes = new String[]{"SPD", "STR", "FIR"};
            String[] amps = new String[]{"II", "I", ""};
            int[] numAmps = new int[]{2, 1, 1};
            String[] durs = new String[]{"02:45", "01:18", "00:04"};
            int[] cols = new int[]{0xFF5EEAD4, 0xFFFB7185, 0xFFFBBF24};
            float[] progs = new float[]{0.78f, 0.44f, 0.09f};
            boolean flashRed = pd.blinkExpiring && ((System.currentTimeMillis() / 320L) % 2L == 0L);

            float padX = 14f;
            float rowH = (ph - 12f) / 3f;
            float indOff = pd.indicatorStyle == 3 ? 32f : 22f;
            for (int i = 0; i < 3; i++) {
                float ry = py + 6f + i * rowH;
                float cy = ry + (pd.showDurationBar ? (rowH - 4f) : rowH) * 0.5f;
                int potCol = cols[i];
                boolean exp = (i == 2);

                if (pd.indicatorStyle == 0) {
                    nvg.drawRoundedRect(vg, px + padX, cy - 7f, 14f, 14f, RTConfigTheme.withAlpha(potCol, 42), 3.5f);
                    nvg.drawHollowRoundRect(vg, px + padX, cy - 7f, 14f, 14f, RTConfigTheme.withAlpha(potCol, 185), 3.5f, 0.9f);
                    // Stylized vector potion bottle flask
                    nvg.drawRoundedRect(vg, px + padX + 5f, cy - 5f, 4f, 2f, 0xFFE5E7EB, 0.8f);
                    nvg.drawCircle(vg, px + padX + 7f, cy + 1.5f, 4f, potCol);
                } else if (pd.indicatorStyle == 2) {
                    String ch = !pd.customBadgeText.trim().isEmpty()
                            ? pd.customBadgeText.trim().substring(0, 1).toUpperCase(Locale.ROOT)
                            : baseNames[i].substring(0, 1).toUpperCase(Locale.ROOT);
                    nvg.drawRoundedRect(vg, px + padX, cy - 7f, 14f, 14f, RTConfigTheme.withAlpha(potCol, 55), 4f);
                    nvg.drawHollowRoundRect(vg, px + padX, cy - 7f, 14f, 14f, potCol, 4f, 0.9f);
                    nvg.drawCenteredText(vg, ch, px + padX + 7f, cy + 0.5f, 0xFFFFFFFF, 9f, Fonts.BOLD);
                } else if (pd.indicatorStyle == 3) {
                    String tag = !pd.customBadgeText.trim().isEmpty()
                            ? pd.customBadgeText.trim().toUpperCase(Locale.ROOT)
                            : (shortCodes[i].substring(0, 2) + amps[i]);
                    nvg.drawRoundedRect(vg, px + padX, cy - 7f, 25f, 14f, RTConfigTheme.withAlpha(potCol, 50), 4f);
                    nvg.drawHollowRoundRect(vg, px + padX, cy - 7f, 25f, 14f, potCol, 4f, 0.9f);
                    nvg.drawCenteredText(vg, tag, px + padX + 12.5f, cy + 0.5f, 0xFFFFFFFF, 7.6f, Fonts.BOLD);
                } else if (pd.indicatorStyle == 4 && !pd.customImagePath.isEmpty()) {
                    if (!nvg.drawFileImage(vg, "rtconfig_potion_custom", pd.customImagePath, px + padX, cy - 7f, 14f, 14f, 3f, 1f, 128)) {
                        nvg.drawCircle(vg, px + padX + 6f, cy, 4f, potCol);
                    }
                } else {
                    nvg.drawCircle(vg, px + padX + 6f, cy, 5f, RTConfigTheme.withAlpha(potCol, 65));
                    nvg.drawCircle(vg, px + padX + 6f, cy, 3.4f, potCol);
                }

                String rowLbl;
                if (pd.textFormat == 1) rowLbl = baseNames[i] + " " + numAmps[i];
                else if (pd.textFormat == 2) rowLbl = shortCodes[i] + (amps[i].isEmpty() ? "" : " " + amps[i]);
                else if (pd.textFormat == 3) rowLbl = baseNames[i];
                else rowLbl = baseNames[i] + (amps[i].isEmpty() ? "" : " " + amps[i]);

                int txtCol = (exp && flashRed) ? 0xFFFCA5A5 : (pd.textColorRgb != 0 ? pd.textColorRgb : RTConfigTheme.text100());
                nvg.drawText(vg, rowLbl, px + padX + indOff, cy + 0.5f, txtCol, 10.5f, Fonts.MEDIUM);

                if (pd.showDuration) {
                    float dw = nvg.getTextWidth(vg, durs[i], 10f, Fonts.SEMIBOLD);
                    int dCol = exp ? (flashRed ? 0xFFF87171 : 0xFFFBBF24) : RTConfigTheme.accentLight();
                    if (pd.showDurationPill) {
                        float bw = dw + 10f;
                        float bx = px + pw - padX - bw;
                        nvg.drawRoundedRect(vg, bx, cy - 7f, bw, 14f, RTConfigTheme.withAlpha(exp ? dCol : potCol, 42), 4f);
                        nvg.drawHollowRoundRect(vg, bx, cy - 7f, bw, 14f, RTConfigTheme.withAlpha(exp ? dCol : potCol, 145), 4f, 0.8f);
                        nvg.drawCenteredText(vg, durs[i], bx + bw * 0.5f, cy + 0.5f, dCol, 9.8f, Fonts.SEMIBOLD);
                    } else {
                        nvg.drawText(vg, durs[i], px + pw - padX - dw, cy + 0.5f, dCol, 9.8f, Fonts.SEMIBOLD);
                    }
                }

                if (pd.showDurationBar) {
                    float bx = px + padX + indOff;
                    float bw = pw - padX * 2f - indOff;
                    float by = ry + rowH - 4f;
                    nvg.drawRoundedRect(vg, bx, by, bw, 2f, 0x26FFFFFF, 1f);
                    nvg.drawRoundedRect(vg, bx, by, Math.max(4f, bw * progs[i]), 2f, RTConfigTheme.withAlpha(exp && flashRed ? 0xFFEF4444 : potCol, 225), 1f);
                }
            }
            return (int) h + 16;
        }

        return 0;
    }

    @Override
    public int drawStatic(long vg, int x, int y, InputHandler inputHandler) {
        categoryY = 0;
        if (categories.size() <= 1) {
            if (clientModuleId == null) return 0;
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            RTConfigClientBridge bridge = RTConfigClientBridge.get();
            nvg.drawRoundedRect(vg, x, y, 1056, 46, RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 240), 0f);
            nvg.drawLine(vg, x + 30, y + 45, x + 1026, y + 45, 1f, RTConfigTheme.divider());

            // Back pill
            String backLbl = "← " + RTConfigI18n.tr("Back");
            float bw = Math.max(72f, nvg.getTextWidth(vg, backLbl, 11.2f, Fonts.SEMIBOLD) + 22f);
            float bx = x + 30f;
            float by = y + 9f;
            boolean backHov = inputHandler.isAreaHovered((int) bx, (int) by, (int) bw, 28);
            nvg.drawRoundedRect(vg, bx, by, bw, 28f, backHov ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard(), 8f);
            nvg.drawHollowRoundRect(vg, bx + 0.5f, by + 0.5f, bw - 1f, 27f, backHov ? RTConfigTheme.accent() : RTConfigTheme.controlBorder(), 8f, 1f);
            nvg.drawCenteredText(vg, backLbl, bx + bw * 0.5f, by + 14.5f, backHov ? RTConfigTheme.text100() : RTConfigTheme.text80(), 11.2f, Fonts.SEMIBOLD);
            if (backHov && inputHandler.isClicked() && OneConfigGui.INSTANCE != null) {
                if (bridge != null) bridge.playUiSound(0.94f);
                if (!parents.isEmpty()) {
                    OneConfigGui.INSTANCE.openPage(parents.get(0));
                } else {
                    OneConfigGui.INSTANCE.openPage(new ModsPage());
                }
                return 46;
            }

            nvg.drawText(vg, RTConfigI18n.tr(page.name), bx + bw + 14f, y + 23f, RTConfigTheme.text95(), 15f, Fonts.SEMIBOLD);

            // Reset to Default with 2-click confirmation
            long nowMs = System.currentTimeMillis();
            boolean confirmingReset = (nowMs <= pendingResetUntilMs);
            if (!confirmingReset) {
                pendingResetUntilMs = 0L;
            }
            String resetLbl = RTConfigI18n.tr(confirmingReset ? "Confirm Reset?" : "Reset to Default");
            float rw = Math.max(124f, nvg.getTextWidth(vg, resetLbl, 11.5f, Fonts.SEMIBOLD) + 26f);
            float rx = x + 1026f - rw;
            float ry = y + 9f;
            boolean hov = inputHandler.isAreaHovered((int) rx, (int) ry, (int) rw, 28);
            int bg = (hov || confirmingReset) ? RTConfigTheme.withAlpha(0xFFE11D2E, confirmingReset ? 235 : 210) : RTConfigTheme.bgCard();
            int br = (hov || confirmingReset) ? 0xFFE11D2E : RTConfigTheme.controlBorder();
            int tc = (hov || confirmingReset) ? 0xFFFFFFFF : RTConfigTheme.text85();
            nvg.drawRoundedRect(vg, rx, ry, rw, 28f, bg, 8f);
            nvg.drawHollowRoundRect(vg, rx, ry, rw, 28f, br, 8f, 1f);
            nvg.drawCenteredText(vg, resetLbl, rx + rw * 0.5f, ry + 14.5f, tc, 11.5f, Fonts.SEMIBOLD);

            if (hov && inputHandler.isClicked()) {
                if (!confirmingReset) {
                    pendingResetUntilMs = nowMs + 3000L;
                    if (bridge != null) bridge.playUiSound(0.96f);
                } else {
                    pendingResetUntilMs = 0L;
                    if (bridge != null) {
                        bridge.playUiSound(0.88f);
                        bridge.resetClientModuleDefaults(clientModuleId);
                        bridge.showToast(RTConfigI18n.tr(page.name), RTConfigI18n.tr("Reset to Default"));
                    }
                }
            }

            // Live ON / OFF toggle pill
            if (bridge != null) {
                boolean enabled = bridge.isClientModuleEnabled(clientModuleId);
                String toggleLbl = RTConfigI18n.tr(enabled ? "ON" : "OFF");
                float tw = Math.max(68f, nvg.getTextWidth(vg, toggleLbl, 11.2f, Fonts.SEMIBOLD) + 32f);
                float tx = rx - tw - 10f;
                float ty = y + 9f;
                boolean tHov = inputHandler.isAreaHovered((int) tx, (int) ty, (int) tw, 28);
                int tBg = enabled
                        ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), tHov ? 235 : 200)
                        : (tHov ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard());
                int tBr = enabled ? RTConfigTheme.accentLight() : (tHov ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());
                int tCol = enabled ? RTConfigTheme.onAccent(255) : RTConfigTheme.text75();
                nvg.drawRoundedRect(vg, tx, ty, tw, 28f, tBg, 8f);
                nvg.drawHollowRoundRect(vg, tx + 0.5f, ty + 0.5f, tw - 1f, 27f, tBr, 8f, 1f);
                nvg.drawCircle(vg, tx + 13f, ty + 14f, 3.6f, enabled ? 0xFF10B981 : RTConfigTheme.text40());
                nvg.drawText(vg, toggleLbl, tx + 22f, ty + 14.5f, tCol, 11.2f, Fonts.SEMIBOLD);
                if (tHov && inputHandler.isClicked()) {
                    bridge.toggleClientModule(clientModuleId);
                    bridge.playUiSound(enabled ? 0.9f : 1.12f);
                }
            }
            return 46;
        }
        int curLang = cc.polyfrost.oneconfig.internal.config.Preferences.language;
        boolean langChanged = curLang != lastLanguage;
        if (langChanged) {
            lastLanguage = curLang;
        }
        int buttonX = x + 16;
        int returned = 0;
        String q = OneConfigGui.INSTANCE.getSearchValue().trim();
        boolean searching = !q.isEmpty();

        for (BasicButton button : categories) {
            if (button.getWidth() == 0 || langChanged) {
                button.setWidth((int) (Math.ceil(NanoVGHelper.INSTANCE.getTextWidth(vg, RTConfigI18n.tr(button.getText()), 12f, Fonts.MEDIUM) / 8f) * 8 + 16));
            }
            if (buttonX + button.getWidth() >= x + 1024 - 16) {
                buttonX = x + 16;
                returned += 48;
                categoryY += 48;
            }
            boolean targetToggled = searching
                    ? (SearchUtils.isSimilar(button.getText(), q) || SearchUtils.isSimilar(RTConfigI18n.tr(button.getText()), q))
                    : button.getText().equals(selectedCategory);
            if (button.isToggled() != targetToggled) {
                button.setToggled(targetToggled);
            }
            button.draw(vg, buttonX, y + 16 + returned, inputHandler);
            buttonX += button.getWidth() + 16;
        }
        return 60 + returned;
    }

    @Override
    public void finishUpAndClose() {
        if (page != null && page.mod != null && page.mod.config != null) {
            page.mod.config.save();
        }
        OneConfigGui.INSTANCE.closeColorSelector();
        for (OptionSubcategory subCategory : getSubcategories()) {
            for (BasicOption option : subCategory.options) {
                option.finishUpAndClose();
            }
        }
    }

    @Override
    public void keyTyped(char key, int keyCode) {
        if (page.categories.isEmpty()) return;
        for (OptionSubcategory subCategory : getSubcategories()) {
            for (BasicOption option : subCategory.options) {
                option.keyTyped(key, keyCode);
            }
        }
    }

    private final ArrayList<OptionSubcategory> empty = new ArrayList<>();

    private List<OptionSubcategory> getSubcategories() {
        if (OneConfigGui.INSTANCE.getSearchValue().isEmpty()) {
            if (page.categories.isEmpty()) return empty;
            else return page.categories.get(selectedCategory).subcategories;
        } else {
            List<OptionSubcategory> subcategories = new ArrayList<>();
            String q = OneConfigGui.INSTANCE.getSearchValue();
            for (Map.Entry<String, OptionCategory> category : page.categories.entrySet()) {
                if (SearchUtils.isSimilar(category.getKey(), q) || SearchUtils.isSimilar(RTConfigI18n.tr(category.getKey()), q)) {
                    subcategories.addAll(category.getValue().subcategories);
                } else {
                    for (OptionSubcategory subcategory : category.getValue().subcategories) {
                        if (SearchUtils.isSimilar(subcategory.getName(), q) || SearchUtils.isSimilar(RTConfigI18n.tr(subcategory.getName()), q)) {
                            subcategories.add(subcategory);
                        } else {
                            for (BasicOption option : subcategory.options) {
                                if (SearchUtils.isSimilar(option.name, q) || SearchUtils.isSimilar(RTConfigI18n.tr(option.name), q)) {
                                    subcategories.add(subcategory);
                                    break;
                                }
                            }
                        }
                    }
                }
            }
            return subcategories;
        }
    }

    public void switchCategory(String newCategory) {
        if (!page.categories.containsKey(newCategory)) return;
        selectedCategory = newCategory;
        for (BasicButton button : categories) {
            button.setToggled(button.getText().equals(newCategory));
        }
        scrollTarget = 0;
        scrollAnimation = null;
        OneConfigGui.INSTANCE.closeColorSelector();
    }

    @Override
    public int getMaxScrollHeight() {
        return totalSize;
    }

    @Override
    public boolean isBase() {
        return base;
    }

    public OptionPage getPage() {
        return page;
    }

    public String getSelectedCategory() {
        return selectedCategory;
    }

    public String getClientModuleId() {
        return clientModuleId;
    }
}
