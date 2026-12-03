package cc.polyfrost.oneconfig.internal.gui.pages;

import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.elements.text.TextInputField;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shared base page for Shaders and Resource Packs tabs:
 * - Installed list with pack thumbnails, Favorites pinned at top, active highlights & priority/apply controls
 * - Online Downloader with pack thumbnails, screenshots, and clickable detail pages (Modrinth & Minecraft-Inside)
 */
public abstract class AbstractPackManagerPage extends Page {
    private static final int TAB_INSTALLED = 0;
    private static final int TAB_DOWNLOADER = 1;

    private static final int SRC_MODRINTH = 0;
    private static final int SRC_MINECRAFT_INSIDE = 1;

    protected final boolean isShadersMode;
    private int activeTab = TAB_INSTALLED;
    private int onlineSource = SRC_MODRINTH;

    private final BasicButton tabInstalledBtn = new BasicButton(148, BasicButton.SIZE_36, "Installed", BasicButton.ALIGNMENT_CENTER, ColorPalette.PRIMARY);
    private final BasicButton tabDownloaderBtn = new BasicButton(166, BasicButton.SIZE_36, "Downloader", BasicButton.ALIGNMENT_CENTER, ColorPalette.SECONDARY);
    private final BasicButton refreshBtn = new BasicButton(112, BasicButton.SIZE_36, "Refresh", SVGs.ARROWS_CLOCKWISE_BOLD, null, BasicButton.ALIGNMENT_CENTER, ColorPalette.SECONDARY);
    private final BasicButton openFolderBtn = new BasicButton(136, BasicButton.SIZE_36, "Open Folder", BasicButton.ALIGNMENT_CENTER, ColorPalette.SECONDARY);
    private final BasicButton primaryActionBtn;

    private final BasicButton sourceModrinthBtn = new BasicButton(132, BasicButton.SIZE_32, "Modrinth", BasicButton.ALIGNMENT_CENTER, ColorPalette.PRIMARY);
    private final BasicButton sourceMcInsideBtn = new BasicButton(168, BasicButton.SIZE_32, "Minecraft-Inside", BasicButton.ALIGNMENT_CENTER, ColorPalette.SECONDARY);
    private final TextInputField queryField = new TextInputField(490, 36, "Search Modrinth / Minecraft-Inside or paste .zip URL...", false, false, SVGs.SEARCH_SM, 10f);
    private final BasicButton searchBtn = new BasicButton(130, BasicButton.SIZE_36, "Search", BasicButton.ALIGNMENT_CENTER, ColorPalette.PRIMARY);

    private volatile boolean searching = false;
    private volatile String statusMessage = "";
    private volatile String activeDownloadingId = null;
    private volatile List<RTConfigClientBridge.RemotePackResult> remoteResults = new ArrayList<>();
    private int lastContentHeight = 640;

    // Detail View state
    private volatile RTConfigClientBridge.RemotePackResult selectedPack = null;
    private volatile RTConfigClientBridge.PackDetails selectedDetails = null;
    private volatile boolean loadingDetails = false;

    protected AbstractPackManagerPage(String title, boolean isShadersMode) {
        super(title);
        this.isShadersMode = isShadersMode;
        this.primaryActionBtn = new BasicButton(
                148,
                BasicButton.SIZE_36,
                isShadersMode ? "Disable Shaders" : "Apply Packs",
                BasicButton.ALIGNMENT_CENTER,
                isShadersMode ? ColorPalette.SECONDARY_DESTRUCTIVE : ColorPalette.PRIMARY
        );

        tabInstalledBtn.setClickAction(() -> {
            activeTab = TAB_INSTALLED;
            selectedPack = null;
            selectedDetails = null;
            scrollTarget = 0f;
            scrollAnimation = null;
        });
        tabDownloaderBtn.setClickAction(() -> {
            activeTab = TAB_DOWNLOADER;
            selectedPack = null;
            selectedDetails = null;
            scrollTarget = 0f;
            scrollAnimation = null;
            if (remoteResults.isEmpty() && !searching) {
                triggerRemoteSearch();
            }
        });
        refreshBtn.setClickAction(() -> {
            RTConfigClientBridge b = RTConfigClientBridge.get();
            if (b != null) {
                if (isShadersMode) b.refreshShaderPacks();
                else b.refreshResourcePacks();
            }
        });
        openFolderBtn.setClickAction(() -> {
            RTConfigClientBridge b = RTConfigClientBridge.get();
            if (b != null) {
                if (isShadersMode) b.openShadersFolder();
                else b.openResourcePacksFolder();
            }
        });
        primaryActionBtn.setClickAction(() -> {
            RTConfigClientBridge b = RTConfigClientBridge.get();
            if (b != null) {
                if (isShadersMode) b.disableShaders();
                else b.applyResourcePacks();
            }
        });
        sourceModrinthBtn.setClickAction(() -> {
            onlineSource = SRC_MODRINTH;
            selectedPack = null;
            selectedDetails = null;
            triggerRemoteSearch();
        });
        sourceMcInsideBtn.setClickAction(() -> {
            onlineSource = SRC_MINECRAFT_INSIDE;
            selectedPack = null;
            selectedDetails = null;
            triggerRemoteSearch();
        });
        searchBtn.setClickAction(() -> {
            selectedPack = null;
            selectedDetails = null;
            triggerRemoteSearch();
        });
    }

    private void triggerRemoteSearch() {
        RTConfigClientBridge b = RTConfigClientBridge.get();
        if (b == null || searching) return;
        String rawQuery = queryField.getInput() == null ? "" : queryField.getInput().trim();
        String projectType = isShadersMode ? "shader" : "resourcepack";

        if (rawQuery.startsWith("http://") || rawQuery.startsWith("https://")) {
            searching = true;
            statusMessage = RTConfigI18n.tr("Downloading from direct URL...");
            Thread t = new Thread(() -> {
                try {
                    RTConfigClientBridge.DownloadResult res = b.downloadDirectPackUrl(rawQuery, "", projectType);
                    statusMessage = res != null && res.message != null ? res.message : "";
                } finally {
                    searching = false;
                }
            }, "RTConfig-DirectDownload");
            t.setDaemon(true);
            t.start();
            return;
        }

        final String source = onlineSource == SRC_MODRINTH ? "modrinth" : "minecraft-inside";
        searching = true;
        statusMessage = RTConfigI18n.tr("Searching...");
        Thread t = new Thread(() -> {
            try {
                List<RTConfigClientBridge.RemotePackResult> list = b.searchOnlinePacks(rawQuery, projectType, source);
                remoteResults = list != null ? list : new ArrayList<>();
                statusMessage = remoteResults.isEmpty() ? RTConfigI18n.tr("No results found. Try another keyword or direct URL.") : "";
            } catch (Throwable ex) {
                statusMessage = RTConfigI18n.tr("Search failed: ") + ex.getMessage();
            } finally {
                searching = false;
            }
        }, "RTConfig-PackSearch");
        t.setDaemon(true);
        t.start();
    }

    private void openPackDetails(final RTConfigClientBridge bridge, final RTConfigClientBridge.RemotePackResult res) {
        if (res == null) return;
        selectedPack = res;
        selectedDetails = null;
        loadingDetails = true;
        scrollTarget = 0f;
        scrollAnimation = null;

        Thread t = new Thread(() -> {
            try {
                if (bridge != null) {
                    selectedDetails = bridge.fetchOnlinePackDetails(res);
                }
            } catch (Throwable ignored) {
            } finally {
                loadingDetails = false;
            }
        }, "RTConfig-PackDetails");
        t.setDaemon(true);
        t.start();
    }

    private void startDownload(final RTConfigClientBridge bridge, final RTConfigClientBridge.RemotePackResult res) {
        if (bridge == null || res == null) return;
        if (res.id.equals(activeDownloadingId)) return;
        activeDownloadingId = res.id;
        statusMessage = RTConfigI18n.tr("Downloading ") + res.title + "...";
        Thread dl = new Thread(() -> {
            try {
                RTConfigClientBridge.DownloadResult dr = bridge.downloadOnlinePack(res);
                statusMessage = dr != null && dr.message != null ? dr.message : "";
            } finally {
                activeDownloadingId = null;
            }
        }, "RTConfig-PackDownload");
        dl.setDaemon(true);
        dl.start();
    }

    private String resolveRemoteImagePath(final RTConfigClientBridge bridge, final String url) {
        if (bridge == null || url == null || url.trim().isEmpty()) return null;
        return bridge.getCachedRemoteImagePath(url);
    }

    private String resolveInstalledIconPath(final RTConfigClientBridge bridge, final String id, final boolean shader) {
        if (bridge == null || id == null || id.isEmpty()) return null;
        return bridge.getInstalledPackIconPath(id, shader);
    }

    @Override
    public int drawStatic(long vg, int x, int y, InputHandler inputHandler) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        int padX = x + 30;
        int topY = y + 16;

        tabInstalledBtn.setColorPalette(activeTab == TAB_INSTALLED ? ColorPalette.PRIMARY : ColorPalette.SECONDARY);
        tabDownloaderBtn.setColorPalette(activeTab == TAB_DOWNLOADER ? ColorPalette.PRIMARY : ColorPalette.SECONDARY);

        tabInstalledBtn.draw(vg, padX, topY, inputHandler);
        tabDownloaderBtn.draw(vg, padX + 158, topY, inputHandler);

        refreshBtn.draw(vg, padX + 584, topY, inputHandler);
        openFolderBtn.draw(vg, padX + 704, topY, inputHandler);
        primaryActionBtn.draw(vg, padX + 848, topY, inputHandler);

        if (activeTab == TAB_DOWNLOADER && selectedPack == null) {
            int row2Y = topY + 46;
            sourceModrinthBtn.setColorPalette(onlineSource == SRC_MODRINTH ? ColorPalette.PRIMARY : ColorPalette.SECONDARY);
            sourceMcInsideBtn.setColorPalette(onlineSource == SRC_MINECRAFT_INSIDE ? ColorPalette.PRIMARY : ColorPalette.SECONDARY);
            sourceModrinthBtn.draw(vg, padX, row2Y + 2, inputHandler);
            sourceMcInsideBtn.draw(vg, padX + 140, row2Y + 2, inputHandler);
            queryField.draw(vg, padX + 320, row2Y, inputHandler);
            searchBtn.draw(vg, padX + 822, row2Y, inputHandler);
            nvg.drawLine(vg, x + 20, topY + 94, x + 1036, topY + 94, 1f, RTConfigTheme.divider());
            return 116;
        }

        nvg.drawLine(vg, x + 20, topY + 48, x + 1036, topY + 48, 1f, RTConfigTheme.divider());
        return 70;
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        if (activeTab == TAB_INSTALLED) {
            if (isShadersMode) drawInstalledShaders(vg, x, y, inputHandler);
            else drawInstalledResourcePacks(vg, x, y, inputHandler);
        } else if (selectedPack != null) {
            drawPackDetails(vg, x, y, inputHandler);
        } else {
            drawDownloaderResults(vg, x, y, inputHandler);
        }
    }

    private void drawInstalledShaders(long vg, int x, int y, InputHandler inputHandler) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        int padX = x + 30;
        int curY = y + 84;

        if (bridge == null || !bridge.isOptiFineShadersAvailable()) {
            nvg.drawRoundedRect(vg, padX, curY, 996, 92, RTConfigTheme.bgCard(), 16f);
            nvg.drawHollowRoundRect(vg, padX, curY, 996, 92, RTConfigTheme.controlBorder(), 16f, 1f);
            nvg.drawText(vg, RTConfigI18n.tr("OptiFine Shaders not detected"), padX + 20, curY + 34, RTConfigTheme.text95(), 18f, Fonts.SEMIBOLD);
            nvg.drawText(vg, RTConfigI18n.tr("Install OptiFine to enable shader switching. You can still download shaders into shaderpacks/."), padX + 20, curY + 60, RTConfigTheme.text60(), 13f, Fonts.REGULAR);
            curY += 108;
        }

        String filter = getGlobalSearchFilter();
        List<RTConfigClientBridge.ShaderPackEntry> all = bridge != null ? bridge.getShaderPacks() : new ArrayList<>();
        List<RTConfigClientBridge.ShaderPackEntry> favs = new ArrayList<>();
        List<RTConfigClientBridge.ShaderPackEntry> regular = new ArrayList<>();
        for (RTConfigClientBridge.ShaderPackEntry e : all) {
            if (!filter.isEmpty() && !e.name.toLowerCase(Locale.ENGLISH).contains(filter)) continue;
            if (e.favorite) favs.add(e);
            else regular.add(e);
        }

        if (!favs.isEmpty()) {
            nvg.drawText(vg, RTConfigI18n.tr("Favorite Shaders") + " (" + favs.size() + ")", padX, curY + 10, RTConfigTheme.accent(), 14f, Fonts.SEMIBOLD);
            curY += 26;
            for (RTConfigClientBridge.ShaderPackEntry entry : favs) {
                drawShaderRow(nvg, vg, bridge, entry, padX, curY, inputHandler);
                curY += 68;
            }
            curY += 10;
        }

        nvg.drawText(vg, RTConfigI18n.tr("All Shader Packs") + " (" + regular.size() + ")", padX, curY + 10, RTConfigTheme.text75(), 14f, Fonts.SEMIBOLD);
        curY += 26;
        if (regular.isEmpty() && favs.isEmpty()) {
            drawEmptyCard(nvg, vg, padX, curY, RTConfigI18n.tr("No shader packs found in shaderpacks/. Open Downloader to fetch shaders."));
            curY += 96;
        } else {
            for (RTConfigClientBridge.ShaderPackEntry entry : regular) {
                drawShaderRow(nvg, vg, bridge, entry, padX, curY, inputHandler);
                curY += 68;
            }
        }
        lastContentHeight = Math.max(640, (curY - y) + 40);
    }

    private void drawShaderRow(NanoVGHelper nvg, long vg, RTConfigClientBridge bridge, RTConfigClientBridge.ShaderPackEntry entry, int x, int y, InputHandler inputHandler) {
        int cardW = 996;
        int cardH = 60;
        boolean hovered = inputHandler.isAreaHovered(x, y, cardW - 210, cardH);
        int bg = entry.active
                ? RTConfigTheme.blend(RTConfigTheme.bgCard(), RTConfigTheme.accent(), 0.14f)
                : (hovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard());
        int border = entry.active ? RTConfigTheme.accent() : RTConfigTheme.controlBorder();

        nvg.drawRoundedRect(vg, x, y, cardW, cardH, bg, 14f);
        nvg.drawHollowRoundRect(vg, x, y, cardW, cardH, border, 14f, entry.active ? 1.8f : 1f);

        // Favorite star button
        boolean starHovered = inputHandler.isAreaHovered(x + 12, y + 14, 32, 32);
        nvg.drawRoundedRect(vg, x + 12, y + 14, 32, 32, starHovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgInput(), 9f);
        nvg.drawSvg(vg, entry.favorite ? SVGs.HEART_FILL : SVGs.HEART_OUTLINE, x + 19, y + 21, 18, 18,
                entry.favorite ? RTConfigTheme.accent() : RTConfigTheme.text60());
        if (starHovered && inputHandler.isClicked() && bridge != null) {
            bridge.toggleFavoriteShader(entry.id);
        }

        // Pack icon thumbnail (pack.png or fallback icon)
        String iconPath = resolveInstalledIconPath(bridge, entry.id, true);
        drawPackThumb(nvg, vg, "inst_shader_" + entry.id, iconPath, x + 52, y + 10, 40, 10f, true);

        Scissor textScissor = ScissorHelper.INSTANCE.scissor(vg, x + 102, y, 610, cardH);
        nvg.drawText(vg, entry.name, x + 104, y + 21, RTConfigTheme.text100(), 15f, Fonts.SEMIBOLD);
        String meta = (entry.directory ? RTConfigI18n.tr("Folder") : formatBytes(entry.sizeBytes))
                + (entry.active ? "  •  " + RTConfigI18n.tr("Active") : "");
        nvg.drawText(vg, meta, x + 104, y + 41, entry.active ? RTConfigTheme.accent() : RTConfigTheme.text60(), 12f, Fonts.REGULAR);
        ScissorHelper.INSTANCE.resetScissor(vg, textScissor);

        // Enable / Active button
        int btnX = x + cardW - 144;
        int btnY = y + 13;
        int btnW = 128;
        int btnH = 34;
        boolean btnHover = inputHandler.isAreaHovered(btnX, btnY, btnW, btnH);
        int btnBg = entry.active ? RTConfigTheme.accent() : (btnHover ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal());
        nvg.drawRoundedRect(vg, btnX, btnY, btnW, btnH, btnBg, 10f);
        nvg.drawCenteredText(vg, RTConfigI18n.tr(entry.active ? "Active" : "Enable"), btnX + btnW / 2f, btnY + 18,
                entry.active ? RTConfigTheme.onAccent(255) : RTConfigTheme.text95(), 13f, Fonts.SEMIBOLD);

        if (((btnHover && inputHandler.isClicked()) || (hovered && !starHovered && inputHandler.isClicked())) && bridge != null) {
            bridge.toggleShaderPack(entry.id);
        }
    }

    private void drawInstalledResourcePacks(long vg, int x, int y, InputHandler inputHandler) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        int padX = x + 30;
        int curY = y + 84;

        String filter = getGlobalSearchFilter();
        List<RTConfigClientBridge.ResourcePackEntry> all = bridge != null ? bridge.getResourcePacks() : new ArrayList<>();
        List<RTConfigClientBridge.ResourcePackEntry> favs = new ArrayList<>();
        List<RTConfigClientBridge.ResourcePackEntry> regular = new ArrayList<>();
        for (RTConfigClientBridge.ResourcePackEntry e : all) {
            if (!filter.isEmpty() && !e.name.toLowerCase(Locale.ENGLISH).contains(filter)) continue;
            if (e.favorite) favs.add(e);
            else regular.add(e);
        }

        if (!favs.isEmpty()) {
            nvg.drawText(vg, RTConfigI18n.tr("Favorite Resource Packs") + " (" + favs.size() + ")", padX, curY + 10, RTConfigTheme.accent(), 14f, Fonts.SEMIBOLD);
            curY += 26;
            for (RTConfigClientBridge.ResourcePackEntry entry : favs) {
                drawResourcePackRow(nvg, vg, bridge, entry, padX, curY, inputHandler);
                curY += 68;
            }
            curY += 10;
        }

        nvg.drawText(vg, RTConfigI18n.tr("All Resource Packs") + " (" + regular.size() + ")", padX, curY + 10, RTConfigTheme.text75(), 14f, Fonts.SEMIBOLD);
        curY += 26;
        if (regular.isEmpty() && favs.isEmpty()) {
            drawEmptyCard(nvg, vg, padX, curY, RTConfigI18n.tr("No resource packs found in resourcepacks/. Open Downloader to fetch packs."));
            curY += 96;
        } else {
            for (RTConfigClientBridge.ResourcePackEntry entry : regular) {
                drawResourcePackRow(nvg, vg, bridge, entry, padX, curY, inputHandler);
                curY += 68;
            }
        }
        lastContentHeight = Math.max(640, (curY - y) + 40);
    }

    private void drawResourcePackRow(NanoVGHelper nvg, long vg, RTConfigClientBridge bridge, RTConfigClientBridge.ResourcePackEntry entry, int x, int y, InputHandler inputHandler) {
        int cardW = 996;
        int cardH = 60;
        int bg = entry.active
                ? RTConfigTheme.blend(RTConfigTheme.bgCard(), RTConfigTheme.accent(), 0.14f)
                : RTConfigTheme.bgCard();
        int border = entry.active ? RTConfigTheme.accent() : RTConfigTheme.controlBorder();

        nvg.drawRoundedRect(vg, x, y, cardW, cardH, bg, 14f);
        nvg.drawHollowRoundRect(vg, x, y, cardW, cardH, border, 14f, entry.active ? 1.8f : 1f);

        // Favorite star
        boolean starHover = inputHandler.isAreaHovered(x + 12, y + 14, 32, 32);
        nvg.drawRoundedRect(vg, x + 12, y + 14, 32, 32, starHover ? RTConfigTheme.controlHover() : RTConfigTheme.bgInput(), 9f);
        nvg.drawSvg(vg, entry.favorite ? SVGs.HEART_FILL : SVGs.HEART_OUTLINE, x + 19, y + 21, 18, 18,
                entry.favorite ? RTConfigTheme.accent() : RTConfigTheme.text60());
        if (starHover && inputHandler.isClicked() && bridge != null) {
            bridge.toggleFavoriteResourcePack(entry.id);
        }

        // Pack icon thumbnail
        String iconPath = resolveInstalledIconPath(bridge, entry.id, false);
        drawPackThumb(nvg, vg, "inst_rp_" + entry.id, iconPath, x + 52, y + 10, 40, 10f, false);

        Scissor textScissor = ScissorHelper.INSTANCE.scissor(vg, x + 102, y, 540, cardH);
        nvg.drawText(vg, entry.name, x + 104, y + 21, RTConfigTheme.text100(), 15f, Fonts.SEMIBOLD);
        String desc = (entry.description == null || entry.description.trim().isEmpty())
                ? (entry.active ? RTConfigI18n.tr("Selected (click Apply Packs)") : RTConfigI18n.tr("Available"))
                : entry.description;
        nvg.drawText(vg, desc, x + 104, y + 41, entry.active ? RTConfigTheme.accent() : RTConfigTheme.text60(), 12f, Fonts.REGULAR);
        ScissorHelper.INSTANCE.resetScissor(vg, textScissor);

        if (entry.active) {
            int upX = x + cardW - 224;
            int dnX = x + cardW - 186;
            boolean upHover = inputHandler.isAreaHovered(upX, y + 13, 32, 34);
            boolean dnHover = inputHandler.isAreaHovered(dnX, y + 13, 32, 34);
            nvg.drawRoundedRect(vg, upX, y + 13, 32, 34, upHover ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal(), 9f);
            nvg.drawSvg(vg, SVGs.CHEVRON_UP, upX + 8, y + 19, 16, 16, RTConfigTheme.text90());
            nvg.drawRoundedRect(vg, dnX, y + 13, 32, 34, dnHover ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal(), 9f);
            nvg.drawSvg(vg, SVGs.CHEVRON_DOWN, dnX + 8, y + 19, 16, 16, RTConfigTheme.text90());
            if (upHover && inputHandler.isClicked() && bridge != null) bridge.moveResourcePackUp(entry.id);
            if (dnHover && inputHandler.isClicked() && bridge != null) bridge.moveResourcePackDown(entry.id);
        }

        int btnX = x + cardW - 144;
        int btnY = y + 13;
        int btnW = 128;
        int btnH = 34;
        boolean btnHover = inputHandler.isAreaHovered(btnX, btnY, btnW, btnH);
        int btnBg = entry.active ? RTConfigTheme.accent() : (btnHover ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal());
        nvg.drawRoundedRect(vg, btnX, btnY, btnW, btnH, btnBg, 10f);
        nvg.drawCenteredText(vg, RTConfigI18n.tr(entry.active ? "Disable" : "Enable"), btnX + btnW / 2f, btnY + 18,
                entry.active ? RTConfigTheme.onAccent(255) : RTConfigTheme.text95(), 13f, Fonts.SEMIBOLD);
        if (btnHover && inputHandler.isClicked() && bridge != null) {
            bridge.toggleResourcePack(entry.id);
        }
    }

    private void drawDownloaderResults(long vg, int x, int y, InputHandler inputHandler) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        int padX = x + 30;
        int curY = y + 128;

        if (statusMessage != null && !statusMessage.isEmpty()) {
            nvg.drawRoundedRect(vg, padX, curY, 996, 40, RTConfigTheme.bgCard(), 12f);
            nvg.drawHollowRoundRect(vg, padX, curY, 996, 40, RTConfigTheme.controlBorder(), 12f, 1f);
            nvg.drawText(vg, statusMessage, padX + 16, curY + 21, RTConfigTheme.text85(), 13f, Fonts.MEDIUM);
            curY += 50;
        }

        List<RTConfigClientBridge.RemotePackResult> results = remoteResults;
        if (results == null || results.isEmpty()) {
            if (!searching && (statusMessage == null || statusMessage.isEmpty())) {
                drawEmptyCard(nvg, vg, padX, curY, RTConfigI18n.tr("Enter a name or paste a direct .zip URL and press Search."));
                curY += 96;
            }
            lastContentHeight = Math.max(640, (curY - y) + 40);
            return;
        }

        for (RTConfigClientBridge.RemotePackResult res : results) {
            drawRemoteCard(nvg, vg, bridge, res, padX, curY, inputHandler);
            curY += 96;
        }
        lastContentHeight = Math.max(640, (curY - y) + 40);
    }

    private void drawRemoteCard(NanoVGHelper nvg, long vg, RTConfigClientBridge bridge, RTConfigClientBridge.RemotePackResult res, int x, int y, InputHandler inputHandler) {
        int cardW = 996;
        int cardH = 86;
        boolean cardInfoHover = inputHandler.isAreaHovered(x, y, cardW - 170, cardH);

        int bg = cardInfoHover ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard();
        int border = cardInfoHover ? RTConfigTheme.blend(RTConfigTheme.controlBorder(), RTConfigTheme.accent(), 0.6f) : RTConfigTheme.controlBorder();
        nvg.drawRoundedRect(vg, x, y, cardW, cardH, bg, 14f);
        nvg.drawHollowRoundRect(vg, x, y, cardW, cardH, border, 14f, 1f);

        // Remote Icon Thumbnail (62x62)
        String thumbUrl = (res.iconUrl != null && !res.iconUrl.isEmpty()) ? res.iconUrl : res.galleryUrl;
        String localThumb = resolveRemoteImagePath(bridge, thumbUrl);
        drawPackThumb(nvg, vg, "rem_icon_" + res.id, localThumb, x + 14, y + 12, 62, 12f, isShadersMode);

        Scissor textScissor = ScissorHelper.INSTANCE.scissor(vg, x + 88, y, 730, cardH);
        nvg.drawText(vg, res.title, x + 90, y + 23,
                cardInfoHover ? RTConfigTheme.accentLight() : RTConfigTheme.text100(), 16f, Fonts.SEMIBOLD);

        StringBuilder metaSb = new StringBuilder();
        metaSb.append(res.source.toUpperCase(Locale.ENGLISH));
        if (res.author != null && !res.author.isEmpty()) metaSb.append("  \u2022  ").append(res.author);
        if (res.downloads > 0) metaSb.append("  \u2022  ").append(formatDownloads(res.downloads)).append(" DL");
        if (res.versions != null && !res.versions.isEmpty()) metaSb.append("  \u2022  ").append(res.versions);
        if (cardInfoHover) metaSb.append("  \u2022  ").append(RTConfigI18n.tr("Click for details & preview"));
        nvg.drawText(vg, metaSb.toString(), x + 90, y + 44, RTConfigTheme.accent(), 11.5f, Fonts.MEDIUM);

        String summary = res.summary == null ? "" : res.summary;
        nvg.drawText(vg, summary, x + 90, y + 64, RTConfigTheme.text60(), 12.5f, Fonts.REGULAR);
        ScissorHelper.INSTANCE.resetScissor(vg, textScissor);

        boolean isBusy = res.id.equals(activeDownloadingId);
        int btnX = x + cardW - 156;
        int btnY = y + 25;
        int btnW = 140;
        int btnH = 36;
        boolean btnHover = inputHandler.isAreaHovered(btnX, btnY, btnW, btnH);
        int btnBg = isBusy ? RTConfigTheme.controlNormal() : (btnHover ? RTConfigTheme.accentHover() : RTConfigTheme.accent());
        nvg.drawRoundedRect(vg, btnX, btnY, btnW, btnH, btnBg, 10f);
        nvg.drawCenteredText(vg, RTConfigI18n.tr(isBusy ? "Downloading..." : "Download"), btnX + btnW / 2f, btnY + 19,
                isBusy ? RTConfigTheme.text80() : RTConfigTheme.onAccent(255), 13f, Fonts.SEMIBOLD);

        if (btnHover && inputHandler.isClicked() && !isBusy && bridge != null) {
            startDownload(bridge, res);
        } else if (cardInfoHover && inputHandler.isClicked() && bridge != null) {
            openPackDetails(bridge, res);
        }
    }

    private void drawPackDetails(long vg, int x, int y, InputHandler inputHandler) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        RTConfigClientBridge.RemotePackResult res = selectedPack;
        if (res == null) return;
        RTConfigClientBridge.PackDetails det = selectedDetails;

        int padX = x + 30;
        int curY = y + 84;
        int cardW = 996;

        // Back button
        boolean backHover = inputHandler.isAreaHovered(padX, curY, 136, 32);
        nvg.drawRoundedRect(vg, padX, curY, 136, 32, backHover ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal(), 9f);
        nvg.drawHollowRoundRect(vg, padX, curY, 136, 32, RTConfigTheme.controlBorder(), 9f, 1f);
        nvg.drawCenteredText(vg, "\u2190 " + RTConfigI18n.tr("Back"), padX + 68, curY + 17, RTConfigTheme.text95(), 13f, Fonts.SEMIBOLD);
        if (backHover && inputHandler.isClicked()) {
            selectedPack = null;
            selectedDetails = null;
            scrollTarget = 0f;
            scrollAnimation = null;
            return;
        }
        curY += 44;

        // Header Card (Icon + Title + Actions)
        int headerH = 104;
        nvg.drawRoundedRect(vg, padX, curY, cardW, headerH, RTConfigTheme.bgCard(), 16f);
        nvg.drawHollowRoundRect(vg, padX, curY, cardW, headerH, RTConfigTheme.controlBorder(), 16f, 1f);

        String iconUrl = (det != null && det.iconUrl != null && !det.iconUrl.isEmpty()) ? det.iconUrl : res.iconUrl;
        if (iconUrl == null || iconUrl.isEmpty()) iconUrl = res.galleryUrl;
        String localIcon = resolveRemoteImagePath(bridge, iconUrl);
        drawPackThumb(nvg, vg, "det_icon_" + res.id, localIcon, padX + 16, curY + 14, 76, 14f, isShadersMode);

        Scissor titleScissor = ScissorHelper.INSTANCE.scissor(vg, padX + 106, curY, 590, headerH);
        nvg.drawText(vg, res.title, padX + 108, curY + 29, RTConfigTheme.text100(), 20f, Fonts.BOLD);
        String versions = (det != null && det.versions != null && !det.versions.isEmpty()) ? det.versions : res.versions;
        String meta = res.source.toUpperCase(Locale.ENGLISH)
                + (res.author != null && !res.author.isEmpty() ? "  \u2022  " + res.author : "")
                + (res.downloads > 0 ? "  \u2022  " + formatDownloads(res.downloads) + " DL" : "")
                + (versions != null && !versions.isEmpty() ? "  \u2022  MC: " + versions : "");
        nvg.drawText(vg, meta, padX + 108, curY + 54, RTConfigTheme.accentLight(), 12.5f, Fonts.SEMIBOLD);
        if (res.summary != null && !res.summary.isEmpty()) {
            nvg.drawText(vg, res.summary, padX + 108, curY + 76, RTConfigTheme.text60(), 12.5f, Fonts.REGULAR);
        }
        ScissorHelper.INSTANCE.resetScissor(vg, titleScissor);

        // Open Site + Download buttons
        boolean siteHover = res.pageUrl != null && !res.pageUrl.isEmpty() && inputHandler.isAreaHovered(padX + cardW - 294, curY + 34, 128, 36);
        nvg.drawRoundedRect(vg, padX + cardW - 294, curY + 34, 128, 36,
                siteHover ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal(), 10f);
        nvg.drawCenteredText(vg, RTConfigI18n.tr("Open Site"), padX + cardW - 230, curY + 53, RTConfigTheme.text95(), 12.5f, Fonts.SEMIBOLD);
        if (siteHover && inputHandler.isClicked() && bridge != null) {
            bridge.openUrl(res.pageUrl);
        }

        boolean isBusy = res.id.equals(activeDownloadingId);
        boolean dlHover = inputHandler.isAreaHovered(padX + cardW - 156, curY + 34, 140, 36);
        nvg.drawRoundedRect(vg, padX + cardW - 156, curY + 34, 140, 36,
                isBusy ? RTConfigTheme.controlNormal() : (dlHover ? RTConfigTheme.accentHover() : RTConfigTheme.accent()), 10f);
        nvg.drawCenteredText(vg, RTConfigI18n.tr(isBusy ? "Downloading..." : "Download"), padX + cardW - 86, curY + 53,
                isBusy ? RTConfigTheme.text80() : RTConfigTheme.onAccent(255), 13f, Fonts.SEMIBOLD);
        if (dlHover && inputHandler.isClicked() && !isBusy && bridge != null) {
            startDownload(bridge, res);
        }
        curY += headerH + 16;

        // Preview Screenshot Card
        String galUrl = (det != null && det.galleryUrl != null && !det.galleryUrl.isEmpty()) ? det.galleryUrl : res.galleryUrl;
        if (galUrl != null && !galUrl.isEmpty()) {
            int galH = 264;
            nvg.drawRoundedRect(vg, padX, curY, cardW, galH, RTConfigTheme.bgCard(), 16f);
            nvg.drawHollowRoundRect(vg, padX, curY, cardW, galH, RTConfigTheme.controlBorder(), 16f, 1f);
            String localGal = resolveRemoteImagePath(bridge, galUrl);
            if (localGal == null || !nvg.drawFileImageCover(vg, "det_gal_" + res.id, localGal, padX + 10, curY + 10, cardW - 20, galH - 20, 12f, 1.0f, 960)) {
                nvg.drawCenteredText(vg, RTConfigI18n.tr("Loading preview image..."), padX + cardW * 0.5f, curY + galH * 0.5f, RTConfigTheme.text60(), 13f, Fonts.MEDIUM);
            }
            curY += galH + 16;
        }

        // Full Description Card
        String rawDesc;
        if (loadingDetails) {
            rawDesc = RTConfigI18n.tr("Loading description...");
        } else if (det != null && det.fullDescription != null && !det.fullDescription.trim().isEmpty()) {
            rawDesc = det.fullDescription.trim();
        } else {
            rawDesc = (res.summary != null && !res.summary.isEmpty()) ? res.summary : RTConfigI18n.tr("No description available.");
        }

        float textW = cardW - 40f;
        float textH = Math.max(44f, nvg.getWrappedStringHeight(vg, rawDesc, textW, 13.5f, 1.42f, Fonts.REGULAR));
        int descCardH = Math.round(textH + 56f);
        nvg.drawRoundedRect(vg, padX, curY, cardW, descCardH, RTConfigTheme.bgCard(), 16f);
        nvg.drawHollowRoundRect(vg, padX, curY, cardW, descCardH, RTConfigTheme.controlBorder(), 16f, 1f);
        nvg.drawText(vg, RTConfigI18n.tr("Description"), padX + 20, curY + 24, RTConfigTheme.text100(), 15f, Fonts.SEMIBOLD);
        nvg.drawWrappedString(vg, rawDesc, padX + 20, curY + 46, textW, RTConfigTheme.text80(), 13.5f, 1.42f, Fonts.REGULAR);
        curY += descCardH + 24;

        lastContentHeight = Math.max(640, (curY - y) + 40);
    }

    private void drawPackThumb(NanoVGHelper nvg, long vg, String cacheKey, String filePath, float x, float y, float size, float radius, boolean shaderMode) {
        nvg.drawRoundedRect(vg, x, y, size, size, RTConfigTheme.bgInput(), radius);
        boolean drew = filePath != null && !filePath.isEmpty()
                && nvg.drawFileImageCover(vg, cacheKey, filePath, x, y, size, size, radius, 1.0f, 160);
        if (!drew) {
            float iconSize = size * 0.48f;
            float ix = x + (size - iconSize) * 0.5f;
            float iy = y + (size - iconSize) * 0.5f;
            nvg.drawSvg(vg, shaderMode ? SVGs.APERTURE_FILL : SVGs.PAINT_BRUSH_BROAD_FILL, ix, iy, iconSize, iconSize,
                    RTConfigTheme.withAlpha(RTConfigTheme.accent(), 200));
        }
        nvg.drawHollowRoundRect(vg, x, y, size, size, RTConfigTheme.controlBorder(), radius, 1f);
    }

    private void drawEmptyCard(NanoVGHelper nvg, long vg, int x, int y, String msg) {
        nvg.drawRoundedRect(vg, x, y, 996, 80, RTConfigTheme.bgCard(), 14f);
        nvg.drawHollowRoundRect(vg, x, y, 996, 80, RTConfigTheme.controlBorder(), 14f, 1f);
        nvg.drawCenteredText(vg, msg, x + 498, y + 40, RTConfigTheme.text60(), 14f, Fonts.MEDIUM);
    }

    private static String getGlobalSearchFilter() {
        if (OneConfigGui.INSTANCE == null || OneConfigGui.INSTANCE.getSearchValue() == null) return "";
        return OneConfigGui.INSTANCE.getSearchValue().trim().toLowerCase(Locale.ENGLISH);
    }

    private static String formatBytes(long bytes) {
        if (bytes <= 0) return "ZIP";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f));
    }

    private static String formatDownloads(long dl) {
        if (dl >= 1_000_000) return String.format(Locale.US, "%.1fM", dl / 1_000_000f);
        if (dl >= 1_000) return String.format(Locale.US, "%.1fK", dl / 1_000f);
        return String.valueOf(dl);
    }

    @Override
    public void keyTyped(char key, int keyCode) {
        if (activeTab == TAB_DOWNLOADER) {
            if (selectedPack != null && keyCode == UKeyboard.KEY_ESCAPE) {
                selectedPack = null;
                selectedDetails = null;
                scrollTarget = 0f;
                scrollAnimation = null;
                return;
            }
            if (selectedPack == null) {
                queryField.keyTyped(key, keyCode);
                if (queryField.isToggled() && keyCode == UKeyboard.KEY_ENTER) {
                    triggerRemoteSearch();
                }
            }
        }
    }

    @Override
    public void finishUpAndClose() {
        super.finishUpAndClose();
        queryField.setToggled(false);
        selectedPack = null;
        selectedDetails = null;
        loadingDetails = false;
    }

    @Override
    public int getMaxScrollHeight() {
        return lastContentHeight;
    }

    @Override
    public boolean isBase() {
        return true;
    }
}
