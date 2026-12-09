package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.RTConfigSkinManager;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ChatAllowedCharacters;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;

/**
 * Prism Launcher-inspired Skin & Cape Manager GUI:
 * - Left pane: Square checkerboard preview stage, bordered "Model" (Classic/Slim/Auto) radio group,
 *   and bordered "Cape" group with Elytra preview toggle, cape selector dropdown, and 2D flat cape/Elytra preview.
 * - Right pane: Quick Add Username / Upload Skin PNG / Upload Cape PNG bar above a horizontal wrapping grid
 *   of profile cards displaying crisp 2D Front + Back mini-sprites side-by-side and an active accent nameplate.
 */
public class RTConfigSkinMenuGui extends GuiScreen {
    private static final int PANEL_W = 684;
    private static final int PANEL_H = 448;
    private static final int GRID_COLS = 4;
    private static final int VISIBLE_GRID_ROWS = 3;

    private final GuiScreen parentScreen;
    private String usernameInput = "";
    private boolean inputFocused = false;
    private int scrollRow = 0;
    private boolean elytraPreview = false;
    private boolean capeDropdownOpen = false;

    private float modelYaw = 20f;
    private float modelPitch = 6f;
    private boolean showBackView = false;
    private boolean autoSpin = false;
    private boolean draggingPreview = false;
    private int dragStartX = 0;
    private int dragStartY = 0;
    private float dragStartYaw = 0f;
    private float dragStartPitch = 0f;
    private long lastTickMs = 0L;

    public RTConfigSkinMenuGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        Keyboard.enableRepeatEvents(true);
        RTConfigSkinManager.INSTANCE.init();
        if (usernameInput.isEmpty() && RTConfigVisualsConfig.customSkinUsername != null) {
            usernameInput = RTConfigVisualsConfig.customSkinUsername.trim();
        }
        lastTickMs = System.currentTimeMillis();
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        Keyboard.enableRepeatEvents(false);
        draggingPreview = false;
        capeDropdownOpen = false;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private float uiScale() {
        return RTConfigStudioWidgets.computeStudioScale(this.width, this.height, PANEL_W, PANEL_H, 24f);
    }

    private int localX(int rawX) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawX, RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, s), s);
    }

    private int localY(int rawY) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawY, RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, s), s);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && !capeDropdownOpen) {
            List<RTConfigSkinManager.SkinProfile> list = RTConfigSkinManager.INSTANCE.getProfiles();
            int totalRows = (int) Math.ceil(list.size() / (double) GRID_COLS);
            int maxScroll = Math.max(0, totalRows - VISIBLE_GRID_ROWS);
            if (wheel > 0) scrollRow = Math.max(0, scrollRow - 1);
            else scrollRow = Math.min(maxScroll, scrollRow + 1);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (capeDropdownOpen && keyCode == Keyboard.KEY_ESCAPE) {
            capeDropdownOpen = false;
            return;
        }
        if (inputFocused) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                inputFocused = false;
                return;
            }
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
                applyEnteredUsername();
                inputFocused = false;
                return;
            }
            if (keyCode == Keyboard.KEY_BACK) {
                if (!usernameInput.isEmpty()) {
                    usernameInput = usernameInput.substring(0, usernameInput.length() - 1);
                }
                return;
            }
            if (isKeyComboCtrlV(keyCode)) {
                String clip = GuiScreen.getClipboardString();
                if (clip != null) {
                    for (int i = 0; i < clip.length() && usernameInput.length() < 24; i++) {
                        char ch = clip.charAt(i);
                        if (ChatAllowedCharacters.isAllowedCharacter(ch) && ch != ' ') {
                            usernameInput += ch;
                        }
                    }
                }
                return;
            }
            if (ChatAllowedCharacters.isAllowedCharacter(typedChar) && typedChar != ' ' && usernameInput.length() < 24) {
                usernameInput += typedChar;
            }
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            this.mc.displayGuiScreen(parentScreen);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private void applyEnteredUsername() {
        String clean = usernameInput == null ? "" : usernameInput.trim();
        if (clean.isEmpty()) return;
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        cfg.enabled = true;
        RTConfigVisualsConfig.customSkinEnabled = true;
        RTConfigVisualsConfig.customSkinSource = 0;
        RTConfigVisualsConfig.customSkinUsername = clean;
        cfg.save();
        RTConfigSkinManager.INSTANCE.applyUsernameSkinAsync(clean, true);
    }

    private static String[] getCapeNames(boolean ru) {
        return ru ? new String[]{
                "Без плаща",
                "Mojang",
                "OptiFine",
                "Свой PNG",
                "Copper",
                "Migrator",
                "Vanilla",
                "Cherry"
        } : new String[]{
                "None",
                "Mojang",
                "OptiFine",
                "Custom PNG",
                "Copper",
                "Migrator",
                "Vanilla",
                "Cherry"
        };
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        final boolean ru = RTConfigI18n.isRussian();
        final int accent = RTConfigTheme.accent();
        final float scale = uiScale();
        final float tx = RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, scale);
        final float ty = RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, scale);
        final int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, tx, scale);
        final int my = RTConfigStudioWidgets.toStudioMouse(mouseY, ty, scale);

        long now = System.currentTimeMillis();
        float dt = lastTickMs == 0L ? 0.016f : Math.min(0.08f, Math.max(0.001f, (now - lastTickMs) / 1000.0f));
        lastTickMs = now;
        if (autoSpin && !draggingPreview) {
            modelYaw = (modelYaw + dt * 42f) % 360f;
        }

        if (this.mc != null && this.mc.theWorld == null) {
            RTConfigAssetBridgeImpl.INSTANCE.renderOutOfWorldBackdrop();
        } else {
            this.drawDefaultBackground();
        }

        final List<RTConfigSkinManager.SkinProfile> profiles = RTConfigSkinManager.INSTANCE.getProfiles();
        final int totalRows = (int) Math.ceil(profiles.size() / (double) GRID_COLS);
        final int maxScroll = Math.max(0, totalRows - VISIBLE_GRID_ROWS);
        if (scrollRow > maxScroll) scrollRow = maxScroll;
        final String activeId = RTConfigSkinManager.INSTANCE.getActiveProfileId();
        final boolean caretOn = ((now / 500L) % 2L) == 0L;

        long sinceSwitch = Math.max(0L, now - RTConfigSkinManager.INSTANCE.getLastSwitchMs());
        float popScale = 1.0f;
        if (sinceSwitch < 240L) {
            float p = sinceSwitch / 240.0f;
            popScale = 0.94f + 0.06f * (1f - (1f - p) * (1f - p));
        }

        final float stageX = 16f;
        final float stageY = 64f;
        final float stageW = 216f;
        final float stageH = 156f;
        final float finalPopScale = popScale;
        final boolean inWorld = this.mc != null && this.mc.theWorld != null && this.mc.thePlayer != null;

        final int activeCapeMode = RTConfigVisualsConfig.customSkinCapeEnabled
                ? Math.max(0, Math.min(7, RTConfigVisualsConfig.customSkinCapeMode))
                : 0;
        final String[] capeNames = getCapeNames(ru);

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0x9206050A);
            nvg.translate(vg, tx, ty);
            nvg.scale(vg, scale, scale);

            // Outer Window Frame
            RTConfigStudioWidgets.drawStudioPanel(vg, 0, 0, PANEL_W, PANEL_H, 16f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 250), RTConfigTheme.controlBorder());

            RTConfigStudioWidgets.drawStudioHeader(vg, 0, 0, PANEL_W, SVGs.USERS_02,
                    ru ? "Менеджер скинов и плащей" : "Skin & Cape Manager",
                    ru ? "Профили в стиле Prism Launcher: модель, плащ, Элитры и быстрые пресеты"
                            : "Prism-style skin library: classic/slim model, capes, Elytra & instant profiles");

            // Top-right header buttons: Scope Pill, Reset, Done
            boolean selfOnly = RTConfigVisualsConfig.customSkinScope == 0;
            boolean scHov = inBox(mx, my, PANEL_W - 310, 15, 106, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 310, 15, 106, 24, 7f,
                    selfOnly ? (ru ? "Цель: Только я" : "Scope: Self") : (ru ? "Цель: Все" : "Scope: All"),
                    9.6f, Fonts.SEMIBOLD, true, scHov,
                    RTConfigStudioWidgets.smoothHover("sk_scope", scHov), false, false);

            boolean rstHov = inBox(mx, my, PANEL_W - 196, 15, 88, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 196, 15, 88, 24, 7f,
                    ru ? "Сбросить" : "Reset", 10.0f, Fonts.SEMIBOLD, true, rstHov,
                    RTConfigStudioWidgets.smoothHover("sk_reset", rstHov), false, true);

            boolean doneHov = inBox(mx, my, PANEL_W - 102, 15, 86, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 102, 15, 86, 24, 7f,
                    ru ? "Готово" : "Done", 10.2f, Fonts.SEMIBOLD, true, doneHov,
                    RTConfigStudioWidgets.smoothHover("sk_done", doneHov), true, false);

            // ==================== LEFT COLUMN (PRISM STYLE) ====================
            // 1. Checkerboard Skin Stage
            drawCheckerboardStage(nvg, vg, stageX, stageY, stageW, stageH);

            if (!inWorld) {
                draw2DPreviewCharacter(vg,
                        stageX + stageW * 0.5f,
                        stageY + stageH * 0.48f,
                        3.5f * finalPopScale, showBackView,
                        RTConfigSkinManager.INSTANCE.getActiveSkinImage(),
                        RTConfigSkinManager.INSTANCE.getCapeImageForMode(activeCapeMode),
                        "slim".equalsIgnoreCase(RTConfigSkinManager.INSTANCE.getEffectiveSkinType()));
            }

            // Minimal corner toggles on Checkerboard stage
            boolean flipHov = inBox(mx, my, stageX + 6f, stageY + stageH - 22f, 54f, 16f);
            nvg.drawRoundedRect(vg, stageX + 6f, stageY + stageH - 22f, 54f, 16f, flipHov ? 0xCC1C1E26 : 0x99121318, 5f);
            nvg.drawCenteredText(vg, showBackView ? (ru ? "Сзади" : "Back") : (ru ? "Спереди" : "Front"),
                    stageX + 33f, stageY + stageH - 13.5f, RTConfigTheme.text85(), 8.4f, Fonts.MEDIUM);

            boolean spinHov = inBox(mx, my, stageX + stageW - 60f, stageY + stageH - 22f, 54f, 16f);
            nvg.drawRoundedRect(vg, stageX + stageW - 60f, stageY + stageH - 22f, 54f, 16f,
                    autoSpin ? RTConfigTheme.withAlpha(accent, 190) : (spinHov ? 0xCC1C1E26 : 0x99121318), 5f);
            nvg.drawCenteredText(vg, ru ? "Вращ." : "Spin",
                    stageX + stageW - 33f, stageY + stageH - 13.5f, autoSpin ? RTConfigTheme.onAccent(255) : RTConfigTheme.text85(), 8.4f, Fonts.MEDIUM);

            // 2. Bordered "Model" Group Box
            float modY = 228f;
            float modH = 44f;
            RTConfigStudioWidgets.drawStudioCard(vg, stageX, modY, stageW, modH, 8f,
                    RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());
            nvg.drawText(vg, ru ? "Модель" : "Model", stageX + 10f, modY + 11f, RTConfigTheme.text70(), 9.2f, Fonts.SEMIBOLD);

            int armModel = RTConfigVisualsConfig.customSkinArmModel;
            drawPrismRadio(nvg, vg, stageX + 10f, modY + 29f, armModel == 1,
                    ru ? "Классическая" : "Classic", inBox(mx, my, stageX + 6f, modY + 18f, 88f, 22f));
            drawPrismRadio(nvg, vg, stageX + 102f, modY + 29f, armModel == 2,
                    ru ? "Стройная" : "Slim", inBox(mx, my, stageX + 96f, modY + 18f, 70f, 22f));
            // Compact Auto badge on right side
            boolean autoArm = (armModel == 0);
            nvg.drawRoundedRect(vg, stageX + stageW - 44f, modY + 20f, 36f, 17f,
                    autoArm ? accent : RTConfigTheme.controlNormal(), 5f);
            nvg.drawCenteredText(vg, ru ? "Авто" : "Auto", stageX + stageW - 26f, modY + 29f,
                    autoArm ? RTConfigTheme.onAccent(255) : RTConfigTheme.text70(), 8.2f, Fonts.SEMIBOLD);

            // 3. Bordered "Cape" Group Box
            float capeBoxY = 280f;
            float capeBoxH = 154f;
            RTConfigStudioWidgets.drawStudioCard(vg, stageX, capeBoxY, stageW, capeBoxH, 8f,
                    RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());
            nvg.drawText(vg, ru ? "Плащ" : "Cape", stageX + 10f, capeBoxY + 11f, RTConfigTheme.text70(), 9.2f, Fonts.SEMIBOLD);

            // Elytra preview checkbox
            float cbX = stageX + 10f;
            float cbY = capeBoxY + 21f;
            boolean cbHov = inBox(mx, my, cbX, cbY - 2f, stageW - 20f, 16f);
            nvg.drawRoundedRect(vg, cbX, cbY, 12f, 12f,
                    elytraPreview ? accent : RTConfigTheme.bgInput(), 3f);
            nvg.drawHollowRoundRect(vg, cbX, cbY, 12f, 12f,
                    elytraPreview ? RTConfigTheme.accentLight() : (cbHov ? RTConfigTheme.text70() : RTConfigTheme.controlBorder()), 3f, 1f);
            if (elytraPreview) {
                nvg.drawLine(vg, cbX + 2.8f, cbY + 6.2f, cbX + 5.2f, cbY + 8.8f, 1.5f, RTConfigTheme.onAccent(255));
                nvg.drawLine(vg, cbX + 5.2f, cbY + 8.8f, cbX + 9.4f, cbY + 3.5f, 1.5f, RTConfigTheme.onAccent(255));
            }
            nvg.drawText(vg, ru ? "Просмотр Элитр (Elytra)" : "Elytra preview",
                    cbX + 18f, cbY + 6.5f, RTConfigTheme.text85(), 9.2f, Fonts.MEDIUM);

            // Cape Dropdown Selector
            float ddX = stageX + 10f;
            float ddY = capeBoxY + 39f;
            float ddW = stageW - 20f;
            float ddH = 22f;
            boolean ddHov = inBox(mx, my, ddX, ddY, ddW, ddH);
            nvg.drawRoundedRect(vg, ddX, ddY, ddW, ddH, ddHov || capeDropdownOpen ? RTConfigTheme.controlHover() : RTConfigTheme.bgInput(), 5f);
            nvg.drawHollowRoundRect(vg, ddX, ddY, ddW, ddH,
                    capeDropdownOpen ? accent : (ddHov ? RTConfigTheme.text60() : RTConfigTheme.controlBorder()), 5f, 1f);

            // Tiny cape swatch inside dropdown bar
            BufferedImage previewCapeImg = RTConfigSkinManager.INSTANCE.getCapeImageForMode(activeCapeMode);
            if (activeCapeMode > 0 && previewCapeImg != null) {
                drawImageRegion(vg, previewCapeImg, 1, 1, 10, 16, ddX + 6f, ddY + 3f, 1.0f, false);
            } else {
                nvg.drawRoundedRect(vg, ddX + 6f, ddY + 4f, 10f, 14f, RTConfigTheme.withAlpha(accent, 55), 2f);
            }
            nvg.drawText(vg, capeNames[activeCapeMode], ddX + 22f, ddY + 11.5f, RTConfigTheme.text100(), 9.6f, Fonts.MEDIUM);
            nvg.drawText(vg, capeDropdownOpen ? "▲" : "▼", ddX + ddW - 15f, ddY + 11.5f, RTConfigTheme.text70(), 8.0f, Fonts.SEMIBOLD);

            // Flat 2D Cape or Elytra Preview centered below dropdown
            float cpAreaY = ddY + ddH + 8f;
            float cpAreaH = capeBoxY + capeBoxH - cpAreaY - 8f;
            float cpCenterX = stageX + stageW * 0.5f;
            if (activeCapeMode > 0 && previewCapeImg != null) {
                if (!elytraPreview) {
                    float px = Math.min(5.0f, (cpAreaH - 2f) / 16f);
                    float cw = 10f * px;
                    float ch = 16f * px;
                    drawImageRegion(vg, previewCapeImg, 1, 1, 10, 16, cpCenterX - cw * 0.5f, cpAreaY + (cpAreaH - ch) * 0.5f, px, false);
                } else {
                    // Draw dual Elytra wings side-by-side cleanly from cape UV (24..35, 0..21)
                    float px = Math.min(3.5f, (cpAreaH - 2f) / 22f);
                    float wingW = 12f * px;
                    float wingH = 22f * px;
                    float wy = cpAreaY + (cpAreaH - wingH) * 0.5f;
                    drawImageRegion(vg, previewCapeImg, 24, 0, 12, 22, cpCenterX - wingW - 3f, wy, px, false);
                    drawImageRegion(vg, previewCapeImg, 24, 0, 12, 22, cpCenterX + 3f, wy, px, true);
                }
            } else {
                nvg.drawRoundedRect(vg, cpCenterX - 24f, cpAreaY + 4f, 48f, cpAreaH - 8f, 0x28FFFFFF, 4f);
                nvg.drawCenteredText(vg, ru ? "Нет плаща" : "No Cape", cpCenterX, cpAreaY + cpAreaH * 0.5f,
                        RTConfigTheme.text50(), 8.8f, Fonts.MEDIUM);
            }

            // ==================== RIGHT COLUMN: CONTROLS + HORIZONTAL PROFILE GRID ====================
            float rx = 246f;
            float rw = PANEL_W - rx - 16f;

            // Top Compact Action Strip
            RTConfigStudioWidgets.drawStudioTextField(vg, rx, stageY, 152f, 24f,
                    usernameInput, ru ? "Ник игрока..." : "Username...", inputFocused, caretOn);

            boolean addUserHov = inBox(mx, my, rx + 157f, stageY, 68f, 24f);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + 157f, stageY, 68f, 24f, 6.5f,
                    ru ? "+ Ник" : "+ Add", 9.6f, Fonts.SEMIBOLD, true, addUserHov,
                    RTConfigStudioWidgets.smoothHover("sk_add_user", addUserHov), true, false);

            boolean upSkinHov = inBox(mx, my, rx + 231f, stageY, 92f, 24f);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + 231f, stageY, 92f, 24f, 6.5f,
                    ru ? "+ Скин .png" : "+ Skin PNG", 9.3f, Fonts.SEMIBOLD, true, upSkinHov,
                    RTConfigStudioWidgets.smoothHover("sk_up_skin", upSkinHov), false, false);

            boolean upCapeHov = inBox(mx, my, rx + 329f, stageY, 93f, 24f);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + 329f, stageY, 93f, 24f, 6.5f,
                    ru ? "+ Плащ .png" : "+ Cape PNG", 9.3f, Fonts.SEMIBOLD, true, upCapeHov,
                    RTConfigStudioWidgets.smoothHover("sk_up_cape", upCapeHov), false, false);

            // Horizontal Wrapping Profile Card Grid Container
            float gridX = rx;
            float gridY = 96f;
            float gridW = rw;
            float gridH = 338f;
            RTConfigStudioWidgets.drawStudioCard(vg, gridX, gridY, gridW, gridH, 10f,
                    RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());

            if (profiles.isEmpty()) {
                nvg.drawCenteredText(vg, ru ? "Нет сохранённых скинов" : "No saved skin profiles",
                        gridX + gridW * 0.5f, gridY + gridH * 0.45f, RTConfigTheme.text60(), 11.2f, Fonts.MEDIUM);
                nvg.drawCenteredText(vg, ru ? "Введите лицензионный ник сверху или загрузите PNG-скин"
                                : "Enter a licensed username above or upload a local skin PNG",
                        gridX + gridW * 0.5f, gridY + gridH * 0.54f, RTConfigTheme.accentLight(), 9.6f, Fonts.REGULAR);
            } else {
                float pad = 10f;
                float colGap = 8f;
                float rowGap = 10f;
                float cardW = (gridW - pad * 2f - colGap * (GRID_COLS - 1)) / GRID_COLS;
                float cardH = 98f;

                int startIdx = scrollRow * GRID_COLS;
                int maxCards = VISIBLE_GRID_ROWS * GRID_COLS;
                for (int slot = 0; slot < maxCards; slot++) {
                    int idx = startIdx + slot;
                    if (idx >= profiles.size()) break;
                    int r = slot / GRID_COLS;
                    int c = slot % GRID_COLS;

                    RTConfigSkinManager.SkinProfile prof = profiles.get(idx);
                    float cx = gridX + pad + c * (cardW + colGap);
                    float cy = gridY + pad + r * (cardH + rowGap);

                    boolean isAct = prof.id != null && prof.id.equals(activeId) && RTConfigVisualsConfig.customSkinEnabled;
                    boolean hov = !capeDropdownOpen && inBox(mx, my, cx, cy, cardW, cardH);

                    int cardFill = isAct
                            ? RTConfigTheme.blend(RTConfigTheme.controlNormal(), accent, 0.14f)
                            : (hov ? RTConfigTheme.controlHover() : 0xFF1F2128);
                    int cardBorder = isAct ? accent : (hov ? RTConfigTheme.text50() : 0x26FFFFFF);
                    RTConfigStudioWidgets.drawStudioCard(vg, cx, cy, cardW, cardH, 7f, cardFill, cardBorder);

                    // Draw crisp Front + Back 2D mini-sprites side-by-side!
                    BufferedImage pSkin = RTConfigSkinManager.INSTANCE.getProfileSkinImage(prof);
                    BufferedImage pCape = (isAct && activeCapeMode > 0)
                            ? RTConfigSkinManager.INSTANCE.getCapeImageForMode(activeCapeMode)
                            : (prof.capeMode >= 4 && prof.capeMode <= 7 ? RTConfigSkinManager.INSTANCE.getCapeImageForMode(prof.capeMode) : null);
                    boolean pSlim = prof.armModel == 2;

                    float spriteStageCenterY = cy + 37f;
                    float spriteP = 1.75f; // ~28x56 px per mini sprite
                    if (pSkin != null) {
                        draw2DPreviewCharacter(vg, cx + cardW * 0.5f - 17f, spriteStageCenterY, spriteP, false, pSkin, pCape, pSlim);
                        draw2DPreviewCharacter(vg, cx + cardW * 0.5f + 17f, spriteStageCenterY, spriteP, true, pSkin, pCape, pSlim);
                    } else if (prof.headThumbPath != null && !prof.headThumbPath.isEmpty()) {
                        nvg.drawFileImage(vg, "skin_head_" + prof.id, prof.headThumbPath, cx + cardW * 0.5f - 18f, cy + 16f, 36f, 36f, 4f, 1.0f, 96);
                    } else {
                        String letter = (prof.name != null && !prof.name.isEmpty()) ? prof.name.substring(0, 1).toUpperCase() : "?";
                        nvg.drawCenteredText(vg, letter, cx + cardW * 0.5f, cy + 38f, RTConfigTheme.accentLight(), 15f, Fonts.BOLD);
                    }

                    // Delete [✕] button visible on hover
                    if (hov) {
                        boolean delHov = inBox(mx, my, cx + cardW - 18f, cy + 4f, 14f, 14f);
                        nvg.drawRoundedRect(vg, cx + cardW - 18f, cy + 4f, 14f, 14f, delHov ? 0xFFE11D2E : 0xAA101116, 4f);
                        nvg.drawCenteredText(vg, "✕", cx + cardW - 11f, cy + 11.5f, 0xFFFFFFFF, 8.0f, Fonts.BOLD);
                    }

                    // Bottom Nameplate Bar (Prism Blue/Accent Highlight on active profile)
                    float barH = 19f;
                    float barY = cy + cardH - barH - 3f;
                    float barX = cx + 3f;
                    float barW = cardW - 6f;
                    int barFill = isAct ? accent : 0x77101116;
                    nvg.drawRoundedRect(vg, barX, barY, barW, barH, barFill, 4.5f);

                    String pName = (prof.name == null || prof.name.isEmpty()) ? "Skin" : prof.name;
                    while (pName.length() > 3 && nvg.getTextWidth(vg, pName, 9.0f, Fonts.SEMIBOLD) > barW - 8f) {
                        pName = pName.substring(0, pName.length() - 2) + ".";
                    }
                    nvg.drawCenteredText(vg, pName, barX + barW * 0.5f, barY + barH * 0.5f + 0.5f,
                            isAct ? RTConfigTheme.onAccent(255) : RTConfigTheme.text85(), 9.0f,
                            isAct ? Fonts.BOLD : Fonts.MEDIUM);
                }

                // Vertical scrollbar if > 3 rows
                if (totalRows > VISIBLE_GRID_ROWS) {
                    float sbH = gridH - 20f;
                    float thumbFrac = VISIBLE_GRID_ROWS / (float) totalRows;
                    float thumbH = Math.max(24f, sbH * thumbFrac);
                    float posFrac = maxScroll == 0 ? 0f : (scrollRow / (float) maxScroll);
                    float thumbY = gridY + 10f + (sbH - thumbH) * posFrac;
                    nvg.drawRoundedRect(vg, gridX + gridW - 5f, thumbY, 2.5f, thumbH, RTConfigTheme.withAlpha(accent, 190), 1.2f);
                }
            }

            // Floating Cape Dropdown Menu rendered LAST on top
            if (capeDropdownOpen) {
                float menuW = ddW;
                float itemH = 20f;
                float menuH = capeNames.length * itemH + 8f;
                float menuX = ddX;
                float menuY = ddY - menuH - 4f; // Opens upward cleanly above cape dropdown
                RTConfigStudioWidgets.drawStudioPanel(vg, menuX, menuY, menuW, menuH, 7f,
                        RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 252), accent);
                for (int i = 0; i < capeNames.length; i++) {
                    float iy = menuY + 4f + i * itemH;
                    boolean ihov = inBox(mx, my, menuX + 4f, iy, menuW - 8f, itemH);
                    boolean isSel = (activeCapeMode == i);
                    if (isSel || ihov) {
                        nvg.drawRoundedRect(vg, menuX + 4f, iy, menuW - 8f, itemH - 1f,
                                isSel ? RTConfigTheme.withAlpha(accent, 190) : RTConfigTheme.controlHover(), 4f);
                    }
                    BufferedImage swatch = RTConfigSkinManager.INSTANCE.getCapeImageForMode(i);
                    if (i > 0 && swatch != null) {
                        drawImageRegion(vg, swatch, 1, 1, 10, 16, menuX + 9f, iy + 2f, 0.95f, false);
                    } else {
                        nvg.drawRoundedRect(vg, menuX + 9f, iy + 3f, 9f, 13f, i == 0 ? 0x26FFFFFF : RTConfigTheme.withAlpha(accent, 120), 2f);
                    }
                    nvg.drawText(vg, capeNames[i], menuX + 24f, iy + itemH * 0.5f,
                            isSel ? RTConfigTheme.onAccent(255) : RTConfigTheme.text90(), 9.4f,
                            isSel ? Fonts.SEMIBOLD : Fonts.MEDIUM);
                }
            }

            nvg.resetTransform(vg);
        });

        // Live Interactive 3D Minecraft Player inside Checkerboard Stage when in-world
        if (inWorld) {
            float entityCenterX = tx + (stageX + stageW * 0.5f) * scale;
            float entityBaseY = ty + (stageY + stageH - 28f) * scale;
            float entityScale = 54.0f * scale * finalPopScale;
            float effectiveYaw = modelYaw + (showBackView ? 180f : 0f);
            drawInteractive3DPlayer(entityCenterX, entityBaseY, entityScale, effectiveYaw, modelPitch);
        }
    }

    private static void drawCheckerboardStage(NanoVGHelper nvg, long vg, float x, float y, float w, float h) {
        nvg.drawRoundedRect(vg, x, y, w, h, 0xFF282A30, 8f);
        float tile = 12f;
        int cols = (int) Math.floor((w - 2f) / tile);
        int rows = (int) Math.floor((h - 2f) / tile);
        float ox = x + (w - cols * tile) * 0.5f;
        float oy = y + (h - rows * tile) * 0.5f;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                boolean dark = ((r + c) & 1) == 0;
                nvg.drawRect(vg, ox + c * tile, oy + r * tile, tile, tile, dark ? 0xFF2B2D33 : 0xFF393C44);
            }
        }
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, RTConfigTheme.controlBorder(), 8f, 1.0f);
    }

    private static void drawPrismRadio(NanoVGHelper nvg, long vg, float cx, float cy, boolean selected, String label, boolean hovered) {
        int accent = RTConfigTheme.accent();
        float rx = cx + 6f;
        nvg.drawCircle(vg, rx, cy, 5.5f, selected ? RTConfigTheme.withAlpha(accent, 45) : 0xFF15161B);
        nvg.drawCircle(vg, rx, cy, 5.2f, selected ? accent : (hovered ? RTConfigTheme.text60() : RTConfigTheme.controlBorder()));
        nvg.drawCircle(vg, rx, cy, 4.0f, 0xFF181A20);
        if (selected) {
            nvg.drawCircle(vg, rx, cy, 2.3f, 0xFFFFFFFF);
        }
        nvg.drawText(vg, label, rx + 10f, cy + 0.5f, selected ? RTConfigTheme.text100() : RTConfigTheme.text75(), 9.2f,
                selected ? Fonts.SEMIBOLD : Fonts.REGULAR);
    }

    private void drawInteractive3DPlayer(float posX, float posY, float scale, float yawDeg, float pitchDeg) {
        if (this.mc == null || this.mc.thePlayer == null) return;
        float prevYaw = this.mc.thePlayer.rotationYaw;
        float prevYawOffset = this.mc.thePlayer.renderYawOffset;
        float prevYawHead = this.mc.thePlayer.rotationYawHead;
        float prevPrevYawHead = this.mc.thePlayer.prevRotationYawHead;
        float prevPitch = this.mc.thePlayer.rotationPitch;

        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.enableColorMaterial();
        GlStateManager.enableDepth();
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(true);
        GL11.glDepthMask(true);
        GlStateManager.enableCull();
        GL11.glEnable(GL11.GL_CULL_FACE);

        GlStateManager.pushMatrix();
        GlStateManager.translate(posX, posY, 120.0F);
        GlStateManager.scale(-scale, scale, scale);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(pitchDeg, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(yawDeg, 0.0F, 1.0F, 0.0F);

        this.mc.thePlayer.renderYawOffset = 0.0F;
        this.mc.thePlayer.rotationYaw = 0.0F;
        this.mc.thePlayer.rotationYawHead = 0.0F;
        this.mc.thePlayer.prevRotationYawHead = 0.0F;
        this.mc.thePlayer.rotationPitch = pitchDeg * 0.35f;

        RenderManager rm = this.mc.getRenderManager();
        rm.setPlayerViewY(180.0F);
        rm.setRenderShadow(false);
        rm.renderEntityWithPosYaw(this.mc.thePlayer, 0.0D, 0.0D, 0.0D, 0.0F, 1.0F);
        rm.setRenderShadow(true);

        this.mc.thePlayer.rotationYaw = prevYaw;
        this.mc.thePlayer.renderYawOffset = prevYawOffset;
        this.mc.thePlayer.rotationYawHead = prevYawHead;
        this.mc.thePlayer.prevRotationYawHead = prevPrevYawHead;
        this.mc.thePlayer.rotationPitch = prevPitch;

        GlStateManager.popMatrix();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * Renders crisp 2D orthographic front or back Minecraft character + cape preview pixels in NanoVG.
     */
    private static void draw2DPreviewCharacter(long vg, float centerX, float centerY, float p, boolean backView,
                                               BufferedImage skin, BufferedImage cape, boolean slim) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        int armW = slim ? 3 : 4;
        float topY = centerY - 16f * p;

        if (skin == null) {
            int accent = RTConfigTheme.accent();
            nvg.drawRoundedRect(vg, centerX - 4 * p, topY, 8 * p, 8 * p, RTConfigTheme.withAlpha(accent, 115), 2.5f);
            nvg.drawRoundedRect(vg, centerX - 4 * p, topY + 8 * p, 8 * p, 12 * p, RTConfigTheme.controlHover(), 2f);
            nvg.drawRoundedRect(vg, centerX - (4 + armW) * p, topY + 8 * p, armW * p, 12 * p, RTConfigTheme.controlNormal(), 1.5f);
            nvg.drawRoundedRect(vg, centerX + 4 * p, topY + 8 * p, armW * p, 12 * p, RTConfigTheme.controlNormal(), 1.5f);
            nvg.drawRoundedRect(vg, centerX - 4 * p, topY + 20 * p, 4 * p, 12 * p, RTConfigTheme.controlNormal(), 1.5f);
            nvg.drawRoundedRect(vg, centerX, topY + 20 * p, 4 * p, 12 * p, RTConfigTheme.controlNormal(), 1.5f);
            return;
        }

        if (!backView) {
            drawImageRegion(vg, skin, 8, 8, 8, 8, centerX - 4 * p, topY, p, false);
            drawImageRegion(vg, skin, 40, 8, 8, 8, centerX - 4.2f * p, topY - 0.2f * p, p * 1.05f, false);
            drawImageRegion(vg, skin, 20, 20, 8, 12, centerX - 4 * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 20, 36, 8, 12, centerX - 4 * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 44, 20, armW, 12, centerX - (4 + armW) * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 36, 52, armW, 12, centerX + 4 * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 4, 20, 4, 12, centerX - 4 * p, topY + 20 * p, p, false);
            drawImageRegion(vg, skin, 20, 52, 4, 12, centerX, topY + 20 * p, p, false);
        } else {
            drawImageRegion(vg, skin, 24, 8, 8, 8, centerX - 4 * p, topY, p, false);
            drawImageRegion(vg, skin, 56, 8, 8, 8, centerX - 4.2f * p, topY - 0.2f * p, p * 1.05f, false);
            drawImageRegion(vg, skin, 32, 20, 8, 12, centerX - 4 * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 52, 20, armW, 12, centerX + 4 * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 44, 52, armW, 12, centerX - (4 + armW) * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 12, 20, 4, 12, centerX, topY + 20 * p, p, false);
            drawImageRegion(vg, skin, 28, 52, 4, 12, centerX - 4 * p, topY + 20 * p, p, false);
            if (cape != null) {
                drawImageRegion(vg, cape, 1, 1, 10, 16, centerX - 5f * p, topY + 8f * p, p, false);
            }
        }
    }

    private static void drawImageRegion(long vg, BufferedImage img, int sx, int sy, int sw, int sh,
                                        float dx, float dy, float pixelSize, boolean flipX) {
        if (img == null) return;
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        int texScale = Math.max(1, img.getWidth() / 64);
        int imgW = img.getWidth();
        int imgH = img.getHeight();
        for (int py = 0; py < sh; py++) {
            int ry = Math.min(imgH - 1, (sy + py) * texScale);
            int px = 0;
            while (px < sw) {
                int rx = Math.min(imgW - 1, (sx + (flipX ? (sw - 1 - px) : px)) * texScale);
                int argb = img.getRGB(rx, ry);
                if (((argb >>> 24) & 0xFF) < 20) {
                    px++;
                    continue;
                }
                int run = 1;
                while (px + run < sw) {
                    int nrx = Math.min(imgW - 1, (sx + (flipX ? (sw - 1 - (px + run)) : (px + run))) * texScale);
                    if (img.getRGB(nrx, ry) != argb) break;
                    run++;
                }
                nvg.drawRect(vg, dx + px * pixelSize, dy + py * pixelSize,
                        run * pixelSize + 0.3f, pixelSize + 0.3f, argb);
                px += run;
            }
        }
    }

    @Override
    protected void mouseClicked(int rawMouseX, int rawMouseY, int mouseButton) throws IOException {
        super.mouseClicked(rawMouseX, rawMouseY, mouseButton);
        int mx = localX(rawMouseX);
        int my = localY(rawMouseY);
        if (mouseButton != 0) return;

        float stageX = 16f;
        float stageY = 64f;
        float stageW = 216f;
        float stageH = 156f;
        float capeBoxY = 280f;
        float ddX = stageX + 10f;
        float ddY = capeBoxY + 39f;
        float ddW = stageW - 20f;
        float ddH = 22f;

        // 1. Handle Floating Cape Dropdown Menu first if open
        if (capeDropdownOpen) {
            float itemH = 20f;
            float menuH = 8 * itemH + 8f;
            float menuY = ddY - menuH - 4f;
            if (inBox(mx, my, ddX, menuY, ddW, menuH)) {
                for (int i = 0; i < 8; i++) {
                    float iy = menuY + 4f + i * itemH;
                    if (inBox(mx, my, ddX + 4f, iy, ddW - 8f, itemH)) {
                        capeDropdownOpen = false;
                        if (i == 3) {
                            RTConfigSkinManager.INSTANCE.updateActiveProfileArmAndCape(
                                    RTConfigVisualsConfig.customSkinArmModel, 3);
                            if (RTConfigVisualsConfig.customSkinCapePath == null || RTConfigVisualsConfig.customSkinCapePath.trim().isEmpty()) {
                                RTConfigSkinManager.INSTANCE.pickLocalCapeFile();
                            }
                        } else {
                            RTConfigSkinManager.INSTANCE.updateActiveProfileArmAndCape(
                                    RTConfigVisualsConfig.customSkinArmModel, i);
                        }
                        return;
                    }
                }
            }
            capeDropdownOpen = false;
            return;
        }

        // Top Header Actions
        if (inBox(mx, my, PANEL_W - 102, 15, 86, 24)) {
            this.mc.displayGuiScreen(parentScreen);
            return;
        }
        if (inBox(mx, my, PANEL_W - 196, 15, 88, 24)) {
            RTConfigSkinManager.INSTANCE.clearCustomSkin(true);
            return;
        }
        if (inBox(mx, my, PANEL_W - 310, 15, 106, 24)) {
            RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
            RTConfigVisualsConfig.customSkinScope = (RTConfigVisualsConfig.customSkinScope == 0) ? 1 : 0;
            cfg.save();
            return;
        }

        // Checkerboard Stage corners & 3D Drag
        if (inBox(mx, my, stageX + 6f, stageY + stageH - 22f, 54f, 16f)) {
            showBackView = !showBackView;
            return;
        }
        if (inBox(mx, my, stageX + stageW - 60f, stageY + stageH - 22f, 54f, 16f)) {
            autoSpin = !autoSpin;
            return;
        }
        if (inBox(mx, my, stageX, stageY, stageW, stageH)) {
            draggingPreview = true;
            dragStartX = mx;
            dragStartY = my;
            dragStartYaw = modelYaw;
            dragStartPitch = modelPitch;
            inputFocused = false;
            return;
        }

        // Model Radio Group (Classic / Slim / Auto)
        float modY = 228f;
        if (inBox(mx, my, stageX + 6f, modY + 18f, 88f, 22f)) {
            RTConfigSkinManager.INSTANCE.updateActiveProfileArmAndCape(1, RTConfigVisualsConfig.customSkinCapeMode);
            return;
        }
        if (inBox(mx, my, stageX + 96f, modY + 18f, 70f, 22f)) {
            RTConfigSkinManager.INSTANCE.updateActiveProfileArmAndCape(2, RTConfigVisualsConfig.customSkinCapeMode);
            return;
        }
        if (inBox(mx, my, stageX + stageW - 44f, modY + 18f, 38f, 22f)) {
            RTConfigSkinManager.INSTANCE.updateActiveProfileArmAndCape(0, RTConfigVisualsConfig.customSkinCapeMode);
            return;
        }

        // Cape Elytra Preview Checkbox & Dropdown
        if (inBox(mx, my, stageX + 10f, capeBoxY + 18f, stageW - 20f, 18f)) {
            elytraPreview = !elytraPreview;
            return;
        }
        if (inBox(mx, my, ddX, ddY, ddW, ddH)) {
            capeDropdownOpen = true;
            return;
        }

        // Right Pane Top Bar
        float rx = 246f;
        float rw = PANEL_W - rx - 16f;
        if (inBox(mx, my, rx, stageY, 152f, 24f)) {
            inputFocused = true;
            return;
        }
        inputFocused = false;

        if (inBox(mx, my, rx + 157f, stageY, 68f, 24f)) {
            applyEnteredUsername();
            return;
        }
        if (inBox(mx, my, rx + 231f, stageY, 92f, 24f)) {
            RTConfigSkinManager.INSTANCE.pickLocalSkinFile();
            return;
        }
        if (inBox(mx, my, rx + 329f, stageY, 93f, 24f)) {
            RTConfigSkinManager.INSTANCE.pickLocalCapeFile();
            return;
        }

        // Horizontal Wrapping Grid Profile Cards Click / Delete
        List<RTConfigSkinManager.SkinProfile> profiles = RTConfigSkinManager.INSTANCE.getProfiles();
        float gridY = 96f;
        float pad = 10f;
        float colGap = 8f;
        float rowGap = 10f;
        float cardW = (rw - pad * 2f - colGap * (GRID_COLS - 1)) / GRID_COLS;
        float cardH = 98f;

        int startIdx = scrollRow * GRID_COLS;
        int maxCards = VISIBLE_GRID_ROWS * GRID_COLS;
        for (int slot = 0; slot < maxCards; slot++) {
            int idx = startIdx + slot;
            if (idx >= profiles.size()) break;
            int r = slot / GRID_COLS;
            int c = slot % GRID_COLS;
            RTConfigSkinManager.SkinProfile prof = profiles.get(idx);
            float cx = rx + pad + c * (cardW + colGap);
            float cy = gridY + pad + r * (cardH + rowGap);

            if (inBox(mx, my, cx + cardW - 18f, cy + 4f, 14f, 14f)) {
                RTConfigSkinManager.INSTANCE.deleteProfile(prof.id);
                return;
            }
            if (inBox(mx, my, cx, cy, cardW, cardH)) {
                RTConfigSkinManager.INSTANCE.applyProfile(prof, true);
                if (prof.sourceType == 0 && prof.username != null && !prof.username.isEmpty()) {
                    usernameInput = prof.username;
                }
                return;
            }
        }
    }

    @Override
    protected void mouseClickMove(int rawMouseX, int rawMouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (!draggingPreview) return;
        int mx = localX(rawMouseX);
        int my = localY(rawMouseY);
        modelYaw = dragStartYaw + (mx - dragStartX) * 1.15f;
        modelPitch = Math.max(-28f, Math.min(28f, dragStartPitch + (my - dragStartY) * 0.55f));
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        draggingPreview = false;
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
