package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAccountManager;
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure NanoVG InGameAccountSwitcher (IAS) UI for RTConfig 1.8.9:
 * - Instant switching between Microsoft (MSA) and Cracked/Offline accounts
 * - Live skin head avatars, search filter, and active session status bar
 * - Inline Offline account creator + Microsoft Device Code sign-in flow
 */
public class RTConfigAccountSwitcherGui extends GuiScreen {
    private static final int FOCUS_NONE = 0;
    private static final int FOCUS_SEARCH = 1;
    private static final int FOCUS_OFFLINE_NAME = 2;
    private static final int FOCUS_CLIENT_ID = 3;

    private final GuiScreen parentScreen;
    private String searchText = "";
    private String offlineInput = "";
    private String clientIdInput = RTConfigAccountManager.INSTANCE.getClientId();
    private int focusedField = FOCUS_NONE;
    private float scrollY = 0f;
    private float maxScrollY = 0f;
    private boolean showMsaModal = false;
    private boolean showAdvancedClientId = false;

    private float panelX, panelY, panelW, panelH;
    private float listX, listY, listW, listH;
    private final float[] closeRect = new float[4];
    private final float[] searchRect = new float[4];
    private final float[] offlineInputRect = new float[4];
    private final float[] addOfflineBtnRect = new float[4];
    private final float[] msaLoginBtnRect = new float[4];
    private final float[] modalCopyBtnRect = new float[4];
    private final float[] modalCancelBtnRect = new float[4];
    private final float[] modalAdvToggleRect = new float[4];
    private final float[] modalClientIdRect = new float[4];

    private final List<RowHit> rowHits = new ArrayList<>();

    private static final class RowHit {
        final String accountId;
        final float rx, ry, rw, rh;
        final float delX, delY, delW, delH;

        RowHit(String accountId, float rx, float ry, float rw, float rh, float delX, float delY, float delW, float delH) {
            this.accountId = accountId;
            this.rx = rx;
            this.ry = ry;
            this.rw = rw;
            this.rh = rh;
            this.delX = delX;
            this.delY = delY;
            this.delW = delW;
            this.delH = delH;
        }
    }

    public RTConfigAccountSwitcherGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        Keyboard.enableRepeatEvents(true);
        RTConfigAccountManager.INSTANCE.clearBanner();
        clientIdInput = RTConfigAccountManager.INSTANCE.getClientId();
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        Keyboard.enableRepeatEvents(false);
        RTConfigAccountManager.INSTANCE.cancelMicrosoftLogin();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void closeGui() {
        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.92f);
        this.mc.displayGuiScreen(parentScreen);
    }

    private static final float DESIGN_W = 720f;
    private static final float DESIGN_H = 440f;

    private float uiScale() {
        return RTConfigStudioWidgets.computeStudioScale(this.width, this.height, DESIGN_W, DESIGN_H, 24f);
    }

    private int localX(int rawX) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawX, RTConfigStudioWidgets.computeStudioOriginX(this.width, DESIGN_W, s), s);
    }

    private int localY(int rawY) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawY, RTConfigStudioWidgets.computeStudioOriginY(this.height, DESIGN_H, s), s);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        RTConfigMainMenuRenderer.INSTANCE.renderBackgroundLayer(this.width, this.height);

        final boolean ru = RTConfigI18n.isRussian();
        final int accent = RTConfigTheme.accent();
        final int accentLight = RTConfigTheme.accentLight();
        final boolean caretOn = (System.currentTimeMillis() / 480L) % 2L == 0L;

        final float scale = uiScale();
        final float tx = RTConfigStudioWidgets.computeStudioOriginX(this.width, DESIGN_W, scale);
        final float ty = RTConfigStudioWidgets.computeStudioOriginY(this.height, DESIGN_H, scale);
        final int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, tx, scale);
        final int my = RTConfigStudioWidgets.toStudioMouse(mouseY, ty, scale);

        panelW = DESIGN_W;
        panelH = DESIGN_H;
        panelX = 0f;
        panelY = 0f;

        final String activeUser = RTConfigAccountManager.INSTANCE.getActiveUsername();
        final String activeType = RTConfigAccountManager.INSTANCE.getActiveAccountTypeLabel();
        final List<RTConfigAccountManager.AccountView> allAccounts = RTConfigAccountManager.INSTANCE.getAccounts();
        final String query = searchText.trim().toLowerCase(Locale.ENGLISH);
        final List<RTConfigAccountManager.AccountView> filtered = new ArrayList<>();
        for (RTConfigAccountManager.AccountView v : allAccounts) {
            if (query.isEmpty() || (v.username != null && v.username.toLowerCase(Locale.ENGLISH).contains(query))) {
                filtered.add(v);
            }
        }

        rowHits.clear();

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            ScissorHelper sc = ScissorHelper.INSTANCE;

            nvg.drawRect(vg, 0, 0, this.width, this.height, 0x88060408);
            nvg.translate(vg, tx, ty);
            nvg.scale(vg, scale, scale);

            RTConfigStudioWidgets.drawStudioPanel(vg, panelX, panelY, panelW, panelH, 14f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 246), RTConfigTheme.controlBorder());

            String title = ru ? "Менеджер аккаунтов (IAS)" : "Account Switcher (IAS)";
            String sub = (ru ? "Текущая сессия: " : "Active Session: ") + activeUser + "  [" + activeType + "]";
            RTConfigStudioWidgets.drawStudioHeader(vg, panelX, panelY, panelW, SVGs.USERS_02, title, sub);

            // Top-right Close button
            float cw = 72f;
            float ch = 26f;
            float cx = panelX + panelW - cw - 16f;
            float cy = panelY + 14f;
            setRect(closeRect, cx, cy, cw, ch);
            boolean closeHov = !showMsaModal && inBox(mx, my, closeRect);
            RTConfigStudioWidgets.drawStudioButton(vg, cx, cy, cw, ch, 7f,
                    ru ? "Закрыть" : "Close", 11f, Fonts.SEMIBOLD, true, closeHov,
                    RTConfigStudioWidgets.smoothHover("ias_close", closeHov), false, false);

            // Action & Search Toolbar inside panel
            float barY = panelY + 66f;
            float searchW = Math.max(160f, panelW - 386f);
            setRect(searchRect, panelX + 16f, barY, searchW, 28f);
            RTConfigStudioWidgets.drawStudioTextField(vg, searchRect[0], searchRect[1], searchRect[2], searchRect[3],
                    searchText, ru ? "Поиск ника..." : "Search accounts...",
                    focusedField == FOCUS_SEARCH, caretOn);

            float offW = 148f;
            float offX = searchRect[0] + searchW + 8f;
            setRect(offlineInputRect, offX, barY, offW, 28f);
            RTConfigStudioWidgets.drawStudioTextField(vg, offlineInputRect[0], offlineInputRect[1], offlineInputRect[2], offlineInputRect[3],
                    offlineInput, ru ? "Offline ник..." : "Offline username...",
                    focusedField == FOCUS_OFFLINE_NAME, caretOn);

            float addW = 86f;
            float addX = offX + offW + 6f;
            setRect(addOfflineBtnRect, addX, barY, addW, 28f);
            boolean addHov = !showMsaModal && inBox(mx, my, addOfflineBtnRect);
            RTConfigStudioWidgets.drawStudioButton(vg, addOfflineBtnRect[0], addOfflineBtnRect[1], addOfflineBtnRect[2], addOfflineBtnRect[3],
                    7f, ru ? "+ Offline" : "+ Offline", 10.5f, Fonts.SEMIBOLD, true, addHov,
                    RTConfigStudioWidgets.smoothHover("ias_addoff", addHov), false, false);

            float msaW = Math.max(96f, (panelX + panelW - 16f) - (addX + addW + 6f));
            float msaX = addX + addW + 6f;
            setRect(msaLoginBtnRect, msaX, barY, msaW, 28f);
            boolean msaHov = !showMsaModal && inBox(mx, my, msaLoginBtnRect);
            RTConfigStudioWidgets.drawStudioButton(vg, msaLoginBtnRect[0], msaLoginBtnRect[1], msaLoginBtnRect[2], msaLoginBtnRect[3],
                    7f, ru ? "+ Microsoft" : "+ Microsoft", 10.5f, Fonts.SEMIBOLD, true, msaHov,
                    RTConfigStudioWidgets.smoothHover("ias_msa", msaHov), true, false);

            // Accounts List Area
            listX = panelX + 16f;
            listY = barY + 38f;
            listW = panelW - 32f;
            listH = panelH - (listY - panelY) - 40f;

            float rowH = 44f;
            float rowGap = 6f;
            float contentH = filtered.size() * (rowH + rowGap);
            maxScrollY = Math.max(0f, contentH - listH);
            if (scrollY > maxScrollY) scrollY = maxScrollY;
            if (scrollY < 0f) scrollY = 0f;

            RTConfigStudioWidgets.drawStudioCard(vg, listX, listY, listW, listH, 10f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 160), RTConfigTheme.divider());

            Scissor listScissor = sc.scissor(vg, listX + 2f, listY + 2f, listW - 4f, listH - 4f);
            if (filtered.isEmpty()) {
                nvg.drawCenteredText(vg,
                        ru ? "Аккаунты не найдены. Добавьте Offline или Microsoft." : "No accounts found. Add Offline or sign in with Microsoft.",
                        listX + listW * 0.5f, listY + listH * 0.5f, RTConfigTheme.text60(), 12f, Fonts.MEDIUM);
            } else {
                float ry = listY + 8f - scrollY;
                float rw = listW - 16f;
                float rx = listX + 8f;
                for (RTConfigAccountManager.AccountView acc : filtered) {
                    if (ry + rowH >= listY && ry <= listY + listH) {
                        float delW = 54f;
                        float delH = 24f;
                        float delX = rx + rw - delW - 10f;
                        float delY = ry + (rowH - delH) * 0.5f;

                        boolean delHov = !showMsaModal && inBox(mx, my, delX, delY, delW, delH);
                        boolean rowHov = !showMsaModal && !delHov && inBox(mx, my, rx, ry, rw, rowH);

                        int rBg = acc.active
                                ? RTConfigTheme.withAlpha(accent, rowHov ? 48 : 34)
                                : (rowHov ? RTConfigTheme.controlHover() : RTConfigTheme.bgMain());
                        int rBorder = acc.active
                                ? accent
                                : (rowHov ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());
                        RTConfigStudioWidgets.drawStudioCard(vg, rx, ry, rw, rowH, 9f, rBg, rBorder);

                        // Skin head avatar
                        float avX = rx + 10f;
                        float avY = ry + 8f;
                        float avSize = 28f;
                        String headPath = RTConfigAccountManager.INSTANCE.getCachedHeadPath(acc.username);
                        boolean drewHead = headPath != null && nvg.drawFileImage(vg, "ias_head_" + acc.username, headPath, avX, avY, avSize, avSize, 5f, 1f, 64);
                        if (!drewHead) {
                            nvg.drawRoundedRect(vg, avX, avY, avSize, avSize, RTConfigTheme.controlNormal(), 5f);
                            String initial = (acc.username != null && !acc.username.isEmpty()) ? acc.username.substring(0, 1).toUpperCase(Locale.ENGLISH) : "?";
                            nvg.drawCenteredText(vg, initial, avX + avSize * 0.5f, avY + avSize * 0.5f + 0.5f, RTConfigTheme.text85(), 13f, Fonts.BOLD);
                        }

                        // Username & Type Badge (fitted safely so long names never collide with ACTIVE/click badge)
                        String uname = acc.username == null ? "" : acc.username;
                        float maxUnameW = Math.max(48f, delX - (avX + avSize + 12f) - 96f);
                        while (uname.length() > 3 && nvg.getTextWidth(vg, uname, 13f, Fonts.SEMIBOLD) > maxUnameW) {
                            uname = uname.substring(0, uname.length() - 2) + "...";
                        }
                        nvg.drawText(vg, uname, avX + avSize + 12f, ry + 15f, RTConfigTheme.text100(), 13f, Fonts.SEMIBOLD);
                        boolean isMsa = RTConfigAccountManager.TYPE_MICROSOFT.equals(acc.accountType);
                        String typeBadge = isMsa ? "MICROSOFT" : "OFFLINE";
                        float badgeW = nvg.getTextWidth(vg, typeBadge, 9f, Fonts.BOLD) + 12f;
                        float badgeX = avX + avSize + 12f;
                        float badgeY = ry + 25f;
                        nvg.drawRoundedRect(vg, badgeX, badgeY, badgeW, 13f,
                                isMsa ? RTConfigTheme.withAlpha(0xFF10B981, 42) : RTConfigTheme.withAlpha(0xFF9CA3AF, 34), 4f);
                        nvg.drawText(vg, typeBadge, badgeX + 6f, badgeY + 7f,
                                isMsa ? 0xFF6EE7B7 : RTConfigTheme.text70(), 9f, Fonts.BOLD);

                        if (acc.active) {
                            String actLbl = ru ? "АКТИВЕН" : "ACTIVE";
                            float actW = nvg.getTextWidth(vg, actLbl, 9.5f, Fonts.BOLD) + 14f;
                            float actX = delX - actW - 8f;
                            float actY = ry + 13f;
                            nvg.drawRoundedRect(vg, actX, actY, actW, 18f, accent, 6f);
                            nvg.drawCenteredText(vg, actLbl, actX + actW * 0.5f, actY + 9.5f, RTConfigTheme.onAccent(255), 9.5f, Fonts.BOLD);
                        } else if (rowHov) {
                            String swLbl = ru ? "Нажмите чтобы выбрать" : "Click to switch";
                            nvg.drawText(vg, swLbl, delX - nvg.getTextWidth(vg, swLbl, 10f, Fonts.MEDIUM) - 10f,
                                    ry + rowH * 0.5f + 0.5f, accentLight, 10f, Fonts.MEDIUM);
                        }

                        RTConfigStudioWidgets.drawStudioButton(vg, delX, delY, delW, delH, 6f,
                                ru ? "Удал." : "Del", 10f, Fonts.SEMIBOLD, true, delHov,
                                RTConfigStudioWidgets.smoothHover("ias_del_" + acc.id, delHov), false, true);

                        rowHits.add(new RowHit(acc.id, rx, ry, rw, rowH, delX, delY, delW, delH));
                    }
                    ry += rowH + rowGap;
                }
            }
            sc.resetScissor(vg, listScissor);

            // Bottom Banner / Status Strip
            String banner = RTConfigAccountManager.INSTANCE.getBannerMessage();
            boolean bannerErr = RTConfigAccountManager.INSTANCE.isBannerError();
            String footerText = (banner != null && !banner.isEmpty())
                    ? banner
                    : (ru ? "ЛКМ: сменить сессию без перезапуска  •  Хранилище зашифровано (AES-GCM)"
                    : "LMB: Switch session instantly without restart  •  Encrypted local vault (AES-GCM)");
            int footerCol = (banner != null && !banner.isEmpty())
                    ? (bannerErr ? 0xFFFCA5A5 : 0xFF6EE7B7)
                    : RTConfigTheme.text60();
            nvg.drawText(vg, footerText, panelX + 18f, panelY + panelH - 18f, footerCol, 10.5f, Fonts.MEDIUM);

            // Microsoft Device Code Modal Overlay
            if (showMsaModal) {
                drawMsaDeviceModal(vg, nvg, mx, my, ru, caretOn);
            }
            nvg.resetTransform(vg);
        });

        GlStateManager.color(1f, 1f, 1f, 1f);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawMsaDeviceModal(long vg, NanoVGHelper nvg, int mouseX, int mouseY, boolean ru, boolean caretOn) {
        nvg.drawRect(vg, panelX, panelY, panelW, panelH, 0xA8050408);
        float mw = Math.min(460f, panelW - 40f);
        float mh = showAdvancedClientId ? 276f : 226f;
        float mx = panelX + (panelW - mw) * 0.5f;
        float my = panelY + (panelH - mh) * 0.5f;

        RTConfigStudioWidgets.drawStudioPanel(vg, mx, my, mw, mh, 12f,
                RTConfigTheme.bgMain(), RTConfigTheme.accent());

        nvg.drawText(vg, ru ? "Вход через Microsoft (Device Code)" : "Microsoft Sign-In (Device Code)",
                mx + 18f, my + 24f, RTConfigTheme.text100(), 14f, Fonts.SEMIBOLD);

        RTConfigAccountManager.DeviceLoginStatus st = RTConfigAccountManager.INSTANCE.getDeviceLoginStatus();
        String msg = st.message != null ? st.message : "";
        nvg.drawText(vg, msg, mx + 18f, my + 48f, st.failed ? 0xFFFCA5A5 : RTConfigTheme.text75(), 11f, Fonts.REGULAR);

        // Big Code Capsule
        float codeBoxY = my + 66f;
        RTConfigStudioWidgets.drawStudioCard(vg, mx + 18f, codeBoxY, mw - 36f, 52f, 9f,
                RTConfigTheme.bgInput(), RTConfigTheme.controlBorder());
        String codeText = (st.userCode == null || st.userCode.isEmpty()) ? "••••-••••" : st.userCode;
        nvg.drawCenteredText(vg, codeText, mx + mw * 0.5f, codeBoxY + 26f, RTConfigTheme.accentLight(), 20f, Fonts.BOLD);

        // Optional Public Azure Client ID toggle
        String advLbl = (showAdvancedClientId ? "▾ " : "▸ ") + (ru ? "Свой Azure Client ID (опционально)" : "Custom Azure Public Client ID (Optional)");
        float advW = nvg.getTextWidth(vg, advLbl, 10f, Fonts.MEDIUM) + 8f;
        setRect(modalAdvToggleRect, mx + 18f, codeBoxY + 62f, advW, 18f);
        boolean advHov = inBox(mouseX, mouseY, modalAdvToggleRect);
        nvg.drawText(vg, advLbl, mx + 18f, codeBoxY + 71f, advHov ? RTConfigTheme.text100() : RTConfigTheme.text60(), 10f, Fonts.MEDIUM);

        if (showAdvancedClientId) {
            setRect(modalClientIdRect, mx + 18f, codeBoxY + 86f, mw - 36f, 26f);
            RTConfigStudioWidgets.drawStudioTextField(vg, modalClientIdRect[0], modalClientIdRect[1], modalClientIdRect[2], modalClientIdRect[3],
                    clientIdInput, RTConfigAccountManager.DEFAULT_PUBLIC_CLIENT_ID, focusedField == FOCUS_CLIENT_ID, caretOn);
        }

        float btnY = my + mh - 42f;
        float copyW = mw - 146f;
        setRect(modalCopyBtnRect, mx + 18f, btnY, copyW, 28f);
        boolean copyHov = inBox(mouseX, mouseY, modalCopyBtnRect);
        String copyLabel = (st.completed)
                ? (ru ? "Готово" : "Done")
                : (ru ? "Копировать код и открыть сайт" : "Copy Code & Open Link");
        RTConfigStudioWidgets.drawStudioButton(vg, modalCopyBtnRect[0], modalCopyBtnRect[1], modalCopyBtnRect[2], modalCopyBtnRect[3],
                7f, copyLabel, 11f, Fonts.SEMIBOLD, true, copyHov,
                RTConfigStudioWidgets.smoothHover("ias_mcopy", copyHov), true, false);

        float cancelW = 100f;
        setRect(modalCancelBtnRect, mx + mw - cancelW - 18f, btnY, cancelW, 28f);
        boolean cancelHov = inBox(mouseX, mouseY, modalCancelBtnRect);
        RTConfigStudioWidgets.drawStudioButton(vg, modalCancelBtnRect[0], modalCancelBtnRect[1], modalCancelBtnRect[2], modalCancelBtnRect[3],
                7f, ru ? "Отмена" : "Cancel", 11f, Fonts.SEMIBOLD, true, cancelHov,
                RTConfigStudioWidgets.smoothHover("ias_mcancel", cancelHov), false, true);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton != 0) return;

        int mx = localX(mouseX);
        int my = localY(mouseY);

        if (showMsaModal) {
            if (inBox(mx, my, modalAdvToggleRect)) {
                showAdvancedClientId = !showAdvancedClientId;
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.04f);
                return;
            }
            if (showAdvancedClientId && inBox(mx, my, modalClientIdRect)) {
                focusedField = FOCUS_CLIENT_ID;
                return;
            }
            if (inBox(mx, my, modalCopyBtnRect)) {
                RTConfigAccountManager.DeviceLoginStatus st = RTConfigAccountManager.INSTANCE.getDeviceLoginStatus();
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.12f);
                if (st.completed) {
                    showMsaModal = false;
                    return;
                }
                if (st.userCode != null && !st.userCode.isEmpty()) {
                    try {
                        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(st.userCode), null);
                    } catch (Throwable ignored) {
                    }
                }
                RTConfigAssetBridgeImpl.INSTANCE.openUrl(
                        (st.verificationUri != null && !st.verificationUri.isEmpty()) ? st.verificationUri : "https://microsoft.com/link"
                );
                return;
            }
            if (inBox(mx, my, modalCancelBtnRect)) {
                RTConfigAccountManager.INSTANCE.cancelMicrosoftLogin();
                showMsaModal = false;
                focusedField = FOCUS_NONE;
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.90f);
                return;
            }
            focusedField = FOCUS_NONE;
            return;
        }

        if (inBox(mx, my, closeRect)) {
            closeGui();
            return;
        }
        if (inBox(mx, my, searchRect)) {
            focusedField = FOCUS_SEARCH;
            return;
        }
        if (inBox(mx, my, offlineInputRect)) {
            focusedField = FOCUS_OFFLINE_NAME;
            return;
        }
        focusedField = FOCUS_NONE;

        if (inBox(mx, my, addOfflineBtnRect)) {
            if (RTConfigAccountManager.INSTANCE.addOfflineAccount(offlineInput, true)) {
                offlineInput = "";
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.15f);
            } else {
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.75f);
            }
            return;
        }

        if (inBox(mx, my, msaLoginBtnRect)) {
            if (clientIdInput != null && !clientIdInput.trim().isEmpty()) {
                RTConfigAccountManager.INSTANCE.setClientId(clientIdInput);
            }
            showMsaModal = true;
            RTConfigAccountManager.INSTANCE.startMicrosoftDeviceLogin();
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.08f);
            return;
        }

        for (RowHit hit : rowHits) {
            if (inBox(mx, my, hit.delX, hit.delY, hit.delW, hit.delH)) {
                RTConfigAccountManager.INSTANCE.removeAccount(hit.accountId);
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.86f);
                return;
            }
            if (inBox(mx, my, hit.rx, hit.ry, hit.rw, hit.rh)) {
                RTConfigAccountManager.INSTANCE.switchAccountAsync(hit.accountId);
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.14f);
                return;
            }
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && !showMsaModal) {
            scrollY = Math.max(0f, Math.min(maxScrollY, scrollY - (wheel > 0 ? 28f : -28f)));
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (showMsaModal) {
                RTConfigAccountManager.INSTANCE.cancelMicrosoftLogin();
                showMsaModal = false;
                focusedField = FOCUS_NONE;
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.90f);
                return;
            }
            if (focusedField != FOCUS_NONE) {
                focusedField = FOCUS_NONE;
                return;
            }
            closeGui();
            return;
        }

        if (focusedField == FOCUS_SEARCH) {
            if (keyCode == Keyboard.KEY_BACK && !searchText.isEmpty()) {
                searchText = searchText.substring(0, searchText.length() - 1);
            } else if (isPrintable(typedChar) && searchText.length() < 24) {
                searchText += typedChar;
            }
            return;
        }

        if (focusedField == FOCUS_OFFLINE_NAME) {
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
                if (RTConfigAccountManager.INSTANCE.addOfflineAccount(offlineInput, true)) {
                    offlineInput = "";
                    focusedField = FOCUS_NONE;
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.15f);
                } else {
                    RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.75f);
                }
                return;
            }
            if (keyCode == Keyboard.KEY_BACK && !offlineInput.isEmpty()) {
                offlineInput = offlineInput.substring(0, offlineInput.length() - 1);
            } else if ((Character.isLetterOrDigit(typedChar) || typedChar == '_') && offlineInput.length() < 16) {
                offlineInput += typedChar;
            }
            return;
        }

        if (focusedField == FOCUS_CLIENT_ID && showMsaModal) {
            if (keyCode == Keyboard.KEY_BACK && !clientIdInput.isEmpty()) {
                clientIdInput = clientIdInput.substring(0, clientIdInput.length() - 1);
                RTConfigAccountManager.INSTANCE.setClientId(clientIdInput);
            } else if ((Character.isLetterOrDigit(typedChar) || typedChar == '-') && clientIdInput.length() < 48) {
                clientIdInput += typedChar;
                RTConfigAccountManager.INSTANCE.setClientId(clientIdInput);
            }
            return;
        }

        super.keyTyped(typedChar, keyCode);
    }

    private static boolean isPrintable(char c) {
        return c >= 32 && c != 127;
    }

    private static void setRect(float[] out, float x, float y, float w, float h) {
        out[0] = x;
        out[1] = y;
        out[2] = w;
        out[3] = h;
    }

    private static boolean inBox(int mx, int my, float[] rect) {
        return inBox(mx, my, rect[0], rect[1], rect[2], rect[3]);
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
