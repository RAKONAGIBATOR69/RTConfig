package cc.polyfrost.oneconfig.gui.pages;

import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.config.elements.SubConfig;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.elements.ClientModuleCard;
import cc.polyfrost.oneconfig.gui.elements.ModCard;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.config.OneConfigConfig;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.config.core.ConfigCore;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.SearchUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Module grid supporting both:
 * - New Menu HUD (HUD, Visual, Misc sections with 320x138 cards + bind pills + 3rd-party mods in Misc)
 * - Classic Old HUD (Mods section with classic 244x119 cards sorted logically)
 */
public class ModsPage extends Page {
    public enum Section {
        ALL("All", "ALL"),
        HUD("HUD", "HUD"),
        VISUAL("Visual", "VISUAL"),
        MISC("Misc", "MISC"),
        CLASSIC("Mods", "CLASSIC");

        public final String pageTitle;
        public final String bridgeKey;

        Section(String pageTitle, String bridgeKey) {
            this.pageTitle = pageTitle;
            this.bridgeKey = bridgeKey;
        }
    }

    public enum FilterMode {
        ALL("All"),
        ENABLED("Enabled"),
        FAVORITES("Favorites"),
        BOUND("Bound");

        public final String label;

        FilterMode(String label) {
            this.label = label;
        }
    }

    public enum ClassicFilter {
        ALL("All"),
        HUD("HUD"),
        COMBAT("Combat"),
        UTIL("Utility"),
        THIRD_PARTY("3rd Party"),
        FAVORITES("Favorites");

        public final String label;

        ClassicFilter(String label) {
            this.label = label;
        }
    }

    private static final Set<String> INTERNAL_CONFIG_NAMES = new HashSet<>(Arrays.asList(
            "HUDs",
            "Visuals",
            "Tweaks",
            "Interface",
            "Optimizer",
            "Main Menu",
            "RTConfig HUDs",
            "RTConfig Visuals",
            "RTConfig Tweaks",
            "RTConfig Interface",
            "RTConfig Optimizer",
            "RTConfig Main Menu",
            "RTConfig Cursor",
            "Custom Cursor",
            "RTConfig Theme",
            "OneConfig",
            "Preferences"
    ));

    private static final Set<String> SYSTEM_INTERNAL_NAMES = new HashSet<>(Arrays.asList(
            "RTConfig Theme",
            "OneConfig",
            "Preferences"
    ));

    public final ArrayList<ModCard> modCards = new ArrayList<>();
    private final ArrayList<ClientModuleCard> clientCards = new ArrayList<>();
    private final Section section;
    private FilterMode filterMode = FilterMode.ALL;
    private ClassicFilter classicFilter = ClassicFilter.ALL;
    private int size;

    public ModsPage() {
        this(Preferences.useNewMenuHud ? Section.ALL : Section.CLASSIC);
    }

    public ModsPage(Section section) {
        super(section != null ? section.pageTitle : (Preferences.useNewMenuHud ? "All" : "Mods"));
        this.section = section != null ? section : (Preferences.useNewMenuHud ? Section.ALL : Section.CLASSIC);
        reloadMods();
    }

    public Section getSection() {
        return section;
    }

    public void stopAllBindRecordings(ClientModuleCard except) {
        for (ClientModuleCard card : clientCards) {
            if (card != except && card.isRecordingBind()) {
                card.dispose();
            }
        }
    }

    @Override
    public void keyTyped(char key, int keyCode) {
        for (ClientModuleCard card : clientCards) {
            if (card.isRecordingBind()) {
                card.handleKeyTyped(keyCode);
            }
        }
    }

    @Override
    public void finishUpAndClose() {
        for (ClientModuleCard card : clientCards) {
            card.dispose();
        }
        ConfigCore.saveAll();
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        String filter = OneConfigGui.INSTANCE == null ? "" : OneConfigGui.INSTANCE.getSearchValue().toLowerCase().trim();
        boolean searching = !filter.isEmpty();

        if (section == Section.CLASSIC) {
            drawClassicMods(vg, x, y, inputHandler, filter, searching);
            return;
        }

        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        boolean showFilterHeader = !(this instanceof SubModsPage) && !clientCards.isEmpty();

        // Build global bind conflict lookup across all modules
        Map<Integer, List<String>> bindOwners = new HashMap<>();
        for (ClientModuleCard card : clientCards) {
            int code = bridge != null ? bridge.getClientModuleBindCode(card.getEntry().id) : card.getBindCode();
            if (code != 0) {
                List<String> list = bindOwners.computeIfAbsent(code, k -> new ArrayList<>());
                list.add(RTConfigI18n.tr(card.getEntry().name));
            }
        }

        List<ClientModuleCard> favList = new ArrayList<>();
        List<ClientModuleCard> normalList = new ArrayList<>();
        for (ClientModuleCard card : clientCards) {
            RTConfigClientBridge.ClientModuleEntry e = card.getEntry();
            boolean directMatch = SearchUtils.isSimilar(e.name, filter)
                    || SearchUtils.isSimilar(RTConfigI18n.tr(e.name), filter)
                    || SearchUtils.isSimilar(e.description, filter)
                    || SearchUtils.isSimilar(RTConfigI18n.tr(e.description), filter);
            boolean deepMatch = searching && bridge != null && bridge.matchesClientModuleSearch(e.id, filter);

            if (searching) {
                if (!directMatch && !deepMatch) {
                    continue;
                }
            } else if (section != Section.ALL && !section.bridgeKey.equalsIgnoreCase(e.section)) {
                continue;
            }

            boolean enabled = bridge != null ? bridge.isClientModuleEnabled(e.id) : card.isActiveNow();
            boolean fav = bridge != null && bridge.isClientModuleFavorite(e.id);
            int code = bridge != null ? bridge.getClientModuleBindCode(e.id) : card.getBindCode();

            if (filterMode == FilterMode.ENABLED && !enabled) continue;
            if (filterMode == FilterMode.FAVORITES && !fav) continue;
            if (filterMode == FilterMode.BOUND && code == 0) continue;

            // Bind conflict text (exclude self)
            String conflictNames = null;
            if (code != 0) {
                List<String> owners = bindOwners.get(code);
                if (owners != null && owners.size() > 1) {
                    String selfName = RTConfigI18n.tr(e.name);
                    StringBuilder sb = new StringBuilder();
                    for (String o : owners) {
                        if (!o.equals(selfName)) {
                            if (sb.length() > 0) sb.append(", ");
                            sb.append(o);
                        }
                    }
                    if (sb.length() > 0) {
                        conflictNames = sb.toString();
                    }
                }
            }

            card.setFavorited(fav);
            card.setBindConflict(conflictNames);
            card.setSearchSubMatch(searching && !directMatch && deepMatch);

            if (fav) {
                favList.add(card);
            } else {
                normalList.add(card);
            }
        }

        List<ClientModuleCard> activeList = new ArrayList<>(favList.size() + normalList.size());
        activeList.addAll(favList);
        activeList.addAll(normalList);

        int startY = showFilterHeader ? (y + 52) : (y + 20);
        int iX = x + 28;
        int iY = startY;
        for (ClientModuleCard card : activeList) {
            if (iY + 156 >= y - scroll && iY <= y + 728 - scroll) {
                card.draw(vg, iX, iY, inputHandler);
            }
            iX += 338;
            if (iX > x + 760) {
                iX = x + 28;
                iY += 164;
            }
        }

        // External Forge / 3rd-party mods rendered in unified 320x148 new style inside All, Misc or search
        if ((section == Section.ALL || section == Section.MISC || searching) && (filterMode == FilterMode.ALL || filterMode == FilterMode.ENABLED || filterMode == FilterMode.FAVORITES)) {
            for (ModCard modCard : modCards) {
                String mName = modCard.getModData().name;
                if (searching && !SearchUtils.isSimilar(mName, filter) && !SearchUtils.isSimilar(RTConfigI18n.tr(mName), filter)) {
                    continue;
                }
                if (filterMode == FilterMode.ENABLED && !modCard.isActive()) continue;
                if (filterMode == FilterMode.FAVORITES && !modCard.isFavorite()) continue;
                if (iY + 156 >= y - scroll && iY <= y + 728 - scroll) {
                    modCard.draw(vg, iX, iY, inputHandler);
                }
                iX += 338;
                if (iX > x + 760) {
                    iX = x + 28;
                    iY += 164;
                }
            }
        }

        size = (iY - y) + 180;
        if (iX == x + 28 && iY == startY) {
            NanoVGHelper.INSTANCE.drawText(
                    vg,
                    RTConfigI18n.tr("Looks like there is nothing here. Try another search?"),
                    x + 28,
                    startY + 18,
                    RTConfigTheme.text60(),
                    14f,
                    Fonts.MEDIUM
            );
        }
    }

    private void drawClassicMods(long vg, int x, int y, InputHandler inputHandler, String filter, boolean searching) {
        int startY = y + 58;
        int iX = x + 16;
        int iY = startY;
        boolean drewAny = false;

        for (ModCard modCard : modCards) {
            Mod m = modCard.getModData();
            if (searching && !SearchUtils.isSimilar(m.name, filter) && !SearchUtils.isSimilar(RTConfigI18n.tr(m.name), filter)) {
                continue;
            }
            if (!matchesClassicFilter(modCard, m)) {
                continue;
            }
            drewAny = true;
            if (iY + 135 >= y - scroll && iY <= y + 728 - scroll) {
                modCard.draw(vg, iX, iY, inputHandler);
            }
            iX += 260;
            if (iX > x + 796) {
                iX = x + 16;
                iY += 135;
            }
        }

        size = (iY - y) + 150;
        if (!drewAny) {
            NanoVGHelper.INSTANCE.drawText(
                    vg,
                    RTConfigI18n.tr("Looks like there is nothing here. Try another category?"),
                    x + 28,
                    startY + 18,
                    RTConfigTheme.text60(),
                    14f,
                    Fonts.MEDIUM
            );
        }
    }

    private boolean matchesClassicFilter(ModCard card, Mod mod) {
        switch (classicFilter) {
            case HUD:
                return mod.modType == ModType.HUD;
            case COMBAT:
                return mod.modType == ModType.PVP;
            case UTIL:
                return mod.modType == ModType.UTIL_QOL || mod.modType == ModType.HYPIXEL || mod.modType == ModType.SKYBLOCK;
            case THIRD_PARTY:
                return mod.modType == ModType.THIRD_PARTY;
            case FAVORITES:
                return card.isFavorite();
            case ALL:
            default:
                return true;
        }
    }

    @Override
    public int drawStatic(long vg, int x, int y, InputHandler inputHandler) {
        if (this instanceof SubModsPage) {
            return 0;
        }
        if (section == Section.CLASSIC) {
            return drawClassicFilterBar(vg, x, y, inputHandler);
        }
        if (clientCards.isEmpty()) {
            return 0;
        }
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        nvg.drawRoundedRect(vg, x, y, 1056, 44, RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 240), 0f);
        nvg.drawLine(vg, x + 28, y + 43, x + 1028, y + 43, 1f, RTConfigTheme.divider());

        float px = x + 28f;
        float py = y + 9f;
        for (FilterMode mode : FilterMode.values()) {
            String lbl = RTConfigI18n.tr(mode.label);
            float pw = Math.max(66f, nvg.getTextWidth(vg, lbl, 11.5f, Fonts.SEMIBOLD) + 24f);
            boolean active = (filterMode == mode);
            boolean hov = inputHandler.isAreaHovered((int) px, (int) py, (int) pw, 26);

            int bg = active
                    ? RTConfigTheme.accent()
                    : (hov ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard());
            int br = active
                    ? RTConfigTheme.accent()
                    : (hov ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());
            int tc = active
                    ? RTConfigTheme.onAccent(255)
                    : (hov ? RTConfigTheme.text100() : RTConfigTheme.text70());

            nvg.drawRoundedRect(vg, px, py, pw, 26, bg, 8f);
            nvg.drawHollowRoundRect(vg, px, py, pw, 26, br, 8f, 1f);
            nvg.drawCenteredText(vg, lbl, px + pw * 0.5f, py + 13.5f, tc, 11.5f, Fonts.SEMIBOLD);

            if (hov && inputHandler.isClicked()) {
                filterMode = mode;
                scrollTarget = 0f;
                scrollAnimation = null;
                RTConfigClientBridge bridge = RTConfigClientBridge.get();
                if (bridge != null) bridge.playUiSound(1.06f);
            }
            px += pw + 8f;
        }
        return 44;
    }

    private int drawClassicFilterBar(long vg, int x, int y, InputHandler inputHandler) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        nvg.drawRoundedRect(vg, x, y, 1056, 44, RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 240), 0f);
        nvg.drawLine(vg, x + 16, y + 43, x + 1040, y + 43, 1f, RTConfigTheme.divider());

        float px = x + 16f;
        float py = y + 9f;
        for (ClassicFilter mode : ClassicFilter.values()) {
            String lbl = RTConfigI18n.tr(mode.label);
            float pw = Math.max(62f, nvg.getTextWidth(vg, lbl, 11.5f, Fonts.SEMIBOLD) + 24f);
            boolean active = (classicFilter == mode);
            boolean hov = inputHandler.isAreaHovered((int) px, (int) py, (int) pw, 26);

            int bg = active
                    ? RTConfigTheme.accent()
                    : (hov ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard());
            int br = active
                    ? RTConfigTheme.accent()
                    : (hov ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());
            int tc = active
                    ? RTConfigTheme.onAccent(255)
                    : (hov ? RTConfigTheme.text100() : RTConfigTheme.text70());

            nvg.drawRoundedRect(vg, px, py, pw, 26, bg, 8f);
            nvg.drawHollowRoundRect(vg, px, py, pw, 26, br, 8f, 1f);
            nvg.drawCenteredText(vg, lbl, px + pw * 0.5f, py + 13.5f, tc, 11.5f, Fonts.SEMIBOLD);

            if (hov && inputHandler.isClicked()) {
                classicFilter = mode;
                scrollTarget = 0f;
                scrollAnimation = null;
                RTConfigClientBridge bridge = RTConfigClientBridge.get();
                if (bridge != null) bridge.playUiSound(1.06f);
            }
            px += pw + 8f;
        }
        return 44;
    }

    public void reloadMods() {
        for (ClientModuleCard card : clientCards) {
            card.dispose();
        }
        clientCards.clear();
        modCards.clear();

        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        if (bridge != null && !(this instanceof SubModsPage) && section != Section.CLASSIC) {
            List<RTConfigClientBridge.ClientModuleEntry> entries = bridge.getClientModules("ALL");
            for (RTConfigClientBridge.ClientModuleEntry entry : entries) {
                clientCards.add(new ClientModuleCard(entry, this));
            }
        }

        ConfigCore.sortMods();
        for (Mod modData : ConfigCore.mods) {
            if (this instanceof SubModsPage) {
                Mod parentMod = ((SubModsPage) this).parentMod;
                if (parentMod != null && !ConfigCore.subMods.get(parentMod).contains(modData)) continue;
            } else {
                if (modData.config instanceof SubConfig) continue;
                if (section == Section.CLASSIC) {
                    if (SYSTEM_INTERNAL_NAMES.contains(modData.name) && modData.modType != ModType.THIRD_PARTY) {
                        continue;
                    }
                } else {
                    if (INTERNAL_CONFIG_NAMES.contains(modData.name) && modData.modType != ModType.THIRD_PARTY) {
                        continue;
                    }
                }
            }
            modCards.add(new ModCard(modData, modData.config == null || modData.config.enabled, false, OneConfigConfig.favoriteMods.contains(modData.name), this));
        }

        if (section == Section.CLASSIC) {
            modCards.sort((a, b) -> {
                if (a.isFavorite() != b.isFavorite()) {
                    return a.isFavorite() ? -1 : 1;
                }
                Mod ma = a.getModData();
                Mod mb = b.getModData();
                int pa = getClassicGroupPriority(ma.modType);
                int pb = getClassicGroupPriority(mb.modType);
                if (pa != pb) {
                    return Integer.compare(pa, pb);
                }
                int ca = getCanonicalModuleRank(ma.name);
                int cb = getCanonicalModuleRank(mb.name);
                if (ca != cb) {
                    return Integer.compare(ca, cb);
                }
                return RTConfigI18n.tr(ma.name).compareToIgnoreCase(RTConfigI18n.tr(mb.name));
            });
        }
    }

    private static int getClassicGroupPriority(ModType type) {
        if (type == null) return 6;
        switch (type) {
            case HUD: return 0;
            case PVP: return 1;
            case UTIL_QOL: return 2;
            case HYPIXEL: return 3;
            case SKYBLOCK: return 4;
            case THIRD_PARTY: return 5;
            default: return 6;
        }
    }

    private static int getCanonicalModuleRank(String name) {
        if (name == null) return 100;
        if ("HUDs".equals(name) || "RTConfig HUDs".equals(name)) return 0;
        if ("Interface".equals(name) || "RTConfig Interface".equals(name)) return 1;
        if ("Visuals".equals(name) || "RTConfig Visuals".equals(name)) return 2;
        if ("Tweaks".equals(name) || "RTConfig Tweaks".equals(name)) return 3;
        if ("Optimizer".equals(name) || "RTConfig Optimizer".equals(name)) return 4;
        if ("Main Menu".equals(name) || "RTConfig Main Menu".equals(name)) return 5;
        if ("Custom Cursor".equals(name) || "RTConfig Cursor".equals(name)) return 6;
        return 100;
    }

    @Override
    public int getMaxScrollHeight() {
        return size;
    }

    @Override
    public boolean isBase() {
        return true;
    }
}
