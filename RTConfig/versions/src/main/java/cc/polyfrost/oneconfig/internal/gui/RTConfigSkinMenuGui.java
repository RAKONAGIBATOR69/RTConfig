package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.RTConfigSkinManager;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.Minecraft;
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
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Prism Launcher-style Skin & Cape Manager GUI for CustomSkinLoader:
 * - Left pane: Interactive 360-degree rotatable live 3D player + cape preview (with Main Menu 2D fallback)
 *   plus Arm Model (Auto / Classic / Slim), Cape Mode (None / Mojang / OptiFine / Custom), and Scope controls
 * - Right pane: Username loader, local skin & cape PNG uploaders, and scrollable Prism profile cards
 *   with cropped 32x32 head thumbnails, quick apply, switch pop animation, and profile removal.
 */
public class RTConfigSkinMenuGui extends GuiScreen {
    private static final int PANEL_W = 636;
    private static final int PANEL_H = 412;
    private static final int VISIBLE_PROFILE_ROWS = 5;

    private final GuiScreen parentScreen;
    private String usernameInput = "";
    private boolean inputFocused = false;
    private int scrollOffset = 0;

    private float modelYaw = 18f;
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
        if (wheel != 0) {
            List<RTConfigSkinManager.SkinProfile> list = RTConfigSkinManager.INSTANCE.getProfiles();
            int maxScroll = Math.max(0, list.size() - VISIBLE_PROFILE_ROWS);
            if (wheel > 0) scrollOffset = Math.max(0, scrollOffset - 1);
            else scrollOffset = Math.min(maxScroll, scrollOffset + 1);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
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
        final int maxScroll = Math.max(0, profiles.size() - VISIBLE_PROFILE_ROWS);
        if (scrollOffset > maxScroll) scrollOffset = maxScroll;
        final String activeId = RTConfigSkinManager.INSTANCE.getActiveProfileId();
        final boolean caretOn = ((now / 500L) % 2L) == 0L;

        // Smooth pop animation right after switching profiles
        long sinceSwitch = Math.max(0L, now - RTConfigSkinManager.INSTANCE.getLastSwitchMs());
        float popScale = 1.0f;
        if (sinceSwitch < 260L) {
            float p = sinceSwitch / 260.0f;
            popScale = 0.94f + 0.06f * (1f - (1f - p) * (1f - p));
        }

        final float previewStageX = 16f;
        final float previewStageY = 66f;
        final float previewStageW = 224f;
        final float previewStageH = 192f;
        final float finalPopScale = popScale;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0x9206050A);
            nvg.translate(vg, tx, ty);
            nvg.scale(vg, scale, scale);

            RTConfigStudioWidgets.drawStudioPanel(vg, 0, 0, PANEL_W, PANEL_H, 16f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 248), RTConfigTheme.controlBorder());

            RTConfigStudioWidgets.drawStudioHeader(vg, 0, 0, PANEL_W, SVGs.USERS_02,
                    ru ? "Менеджер скинов и плащей" : "Skin & Cape Manager",
                    ru ? "Библиотека скинов в стиле Prism: ники, PNG и плащи (Mojang / OptiFine / PNG)"
                            : "Prism-style skin & cape profiles: usernames, local PNG & capes");

            // Top right controls: Reset + Done
            boolean rstHov = inBox(mx, my, PANEL_W - 196, 15, 88, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 196, 15, 88, 24, 7f,
                    ru ? "Сбросить" : "Reset", 10.2f, Fonts.SEMIBOLD, true, rstHov,
                    RTConfigStudioWidgets.smoothHover("sk_reset", rstHov), false, true);

            boolean doneHov = inBox(mx, my, PANEL_W - 102, 15, 86, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 102, 15, 86, 24, 7f,
                    ru ? "Готово" : "Done", 10.5f, Fonts.SEMIBOLD, true, doneHov,
                    RTConfigStudioWidgets.smoothHover("sk_done", doneHov), true, false);

            // LEFT PANE: 3D Preview Stage
            RTConfigStudioWidgets.drawStudioCard(vg, previewStageX, previewStageY, previewStageW, previewStageH,
                    12f, RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());

            // Floor glow disc inside stage
            nvg.drawCircle(vg, previewStageX + previewStageW * 0.5f, previewStageY + previewStageH - 28f,
                    48f, RTConfigTheme.withAlpha(accent, 34));

            // Front / Back and Spin pills at bottom of stage
            boolean flipHov = inBox(mx, my, previewStageX + 8f, previewStageY + previewStageH - 26f, 68f, 20f);
            RTConfigStudioWidgets.drawStudioPill(vg, previewStageX + 8f, previewStageY + previewStageH - 26f, 68f, 20f,
                    6f, showBackView, showBackView ? (ru ? "Сзади" : "Back") : (ru ? "Спереди" : "Front"), 9.3f);
            if (flipHov) {
                nvg.drawHollowRoundRect(vg, previewStageX + 8f, previewStageY + previewStageH - 26f, 68f, 20f,
                        RTConfigTheme.accentLight(), 6f, 1.1f);
            }

            boolean spinHov = inBox(mx, my, previewStageX + previewStageW - 76f, previewStageY + previewStageH - 26f, 68f, 20f);
            RTConfigStudioWidgets.drawStudioPill(vg, previewStageX + previewStageW - 76f, previewStageY + previewStageH - 26f, 68f, 20f,
                    6f, autoSpin, ru ? "Вращать" : "Spin", 9.3f);
            if (spinHov) {
                nvg.drawHollowRoundRect(vg, previewStageX + previewStageW - 76f, previewStageY + previewStageH - 26f, 68f, 20f,
                        RTConfigTheme.accentLight(), 6f, 1.1f);
            }

            // When out of world (Main Menu), draw crisp orthographic pixel preview from BufferedImage
            if (this.mc == null || this.mc.theWorld == null || this.mc.thePlayer == null) {
                draw2DPreviewCharacter(vg,
                        previewStageX + previewStageW * 0.5f,
                        previewStageY + previewStageH * 0.44f,
                        finalPopScale, showBackView);
            }

            // Active status caption under stage header
            String activeLabel = RTConfigSkinManager.INSTANCE.getActiveDescription();
            if (activeLabel == null || activeLabel.isEmpty()) {
                activeLabel = ru ? "Стандартный скин" : "Default Skin";
            }
            if (activeLabel.length() > 24) activeLabel = activeLabel.substring(0, 22) + "..";
            nvg.drawText(vg, activeLabel, previewStageX + 10f, previewStageY + 13f,
                    RTConfigTheme.text85(), 10.0f, Fonts.SEMIBOLD);

            // Left Controls below preview stage: Arm Model, Cape Mode, Scope
            float lcY = 266f;
            nvg.drawText(vg, ru ? "Модель рук:" : "Arm Model:", previewStageX, lcY, RTConfigTheme.text70(), 9.6f, Fonts.MEDIUM);
            String[] armLabels = ru ? new String[]{"Авто", "Steve", "Alex"} : new String[]{"Auto", "Classic", "Slim"};
            float armW = (previewStageW - 8f) / 3f;
            for (int i = 0; i < 3; i++) {
                float ax = previewStageX + i * (armW + 4f);
                RTConfigStudioWidgets.drawStudioPill(vg, ax, lcY + 9f, armW, 20f, 6f,
                        RTConfigVisualsConfig.customSkinArmModel == i, armLabels[i], 9.2f);
            }

            float capY = 303f;
            nvg.drawText(vg, ru ? "Плащ (Cape):" : "Cape Source:", previewStageX, capY, RTConfigTheme.text70(), 9.6f, Fonts.MEDIUM);
            String[] capeLabels = ru
                    ? new String[]{"Выкл", "Mojang", "OptiFine", "PNG"}
                    : new String[]{"None", "Mojang", "OptiFine", "PNG"};
            float capW = (previewStageW - 9f) / 4f;
            int activeCapeMode = RTConfigVisualsConfig.customSkinCapeEnabled ? RTConfigVisualsConfig.customSkinCapeMode : 0;
            for (int i = 0; i < 4; i++) {
                float cx = previewStageX + i * (capW + 3f);
                RTConfigStudioWidgets.drawStudioPill(vg, cx, capY + 9f, capW, 20f, 6f,
                        activeCapeMode == i, capeLabels[i], 8.8f);
            }

            float scY = 340f;
            nvg.drawText(vg, ru ? "Применять к:" : "Apply Scope:", previewStageX, scY, RTConfigTheme.text70(), 9.6f, Fonts.MEDIUM);
            String[] scLabels = ru ? new String[]{"Только я", "Все игроки"} : new String[]{"Self Only", "All Players"};
            float scW = (previewStageW - 6f) / 2f;
            for (int i = 0; i < 2; i++) {
                float sx = previewStageX + i * (scW + 6f);
                RTConfigStudioWidgets.drawStudioPill(vg, sx, scY + 9f, scW, 20f, 6f,
                        RTConfigVisualsConfig.customSkinScope == i, scLabels[i], 9.2f);
            }

            // Upload PNG buttons at bottom left
            boolean upSkinHov = inBox(mx, my, previewStageX, 377f, 109f, 22f);
            RTConfigStudioWidgets.drawStudioButton(vg, previewStageX, 377f, 109f, 22f, 6.5f,
                    ru ? "+ Скин .png" : "+ Skin .png", 9.6f, Fonts.SEMIBOLD, true, upSkinHov,
                    RTConfigStudioWidgets.smoothHover("sk_up_skin", upSkinHov), false, false);

            boolean upCapeHov = inBox(mx, my, previewStageX + 115f, 377f, 109f, 22f);
            RTConfigStudioWidgets.drawStudioButton(vg, previewStageX + 115f, 377f, 109f, 22f, 6.5f,
                    ru ? "+ Плащ .png" : "+ Cape .png", 9.6f, Fonts.SEMIBOLD, true, upCapeHov,
                    RTConfigStudioWidgets.smoothHover("sk_up_cape", upCapeHov), false, false);

            // RIGHT PANE: Username Adder + Saved Profiles Grid/List
            float rx = 254f;
            float rw = 366f;

            nvg.drawText(vg, ru ? "Добавить по нику (Mojang / Лицензия):" : "Add by Licensed Username:",
                    rx, 72f, RTConfigTheme.text85(), 10.0f, Fonts.MEDIUM);

            RTConfigStudioWidgets.drawStudioTextField(vg, rx, 82f, rw - 98f, 24f,
                    usernameInput, "Notch", inputFocused, caretOn);

            boolean addUserHov = inBox(mx, my, rx + rw - 92f, 82f, 92f, 24f);
            RTConfigStudioWidgets.drawStudioButton(vg, rx + rw - 92f, 82f, 92f, 24f, 7f,
                    ru ? "Применить" : "Apply / Add", 10.0f, Fonts.SEMIBOLD, true, addUserHov,
                    RTConfigStudioWidgets.smoothHover("sk_add_user", addUserHov), true, false);

            // Profiles Section Header
            nvg.drawText(vg, (ru ? "Сохранённые профили" : "Saved Skin Profiles") + " (" + profiles.size() + ")",
                    rx, 121f, RTConfigTheme.text90(), 10.5f, Fonts.SEMIBOLD);

            float listY = 132f;
            float listH = 268f;
            RTConfigStudioWidgets.drawStudioCard(vg, rx, listY, rw, listH, 10f,
                    RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());

            if (profiles.isEmpty()) {
                nvg.drawCenteredText(vg, ru ? "Пока нет профилей скинов" : "No saved skin profiles yet",
                        rx + rw * 0.5f, listY + listH * 0.45f, RTConfigTheme.text60(), 11.0f, Fonts.MEDIUM);
                nvg.drawCenteredText(vg, ru ? "Введите ник сверху или загрузите PNG слева"
                                : "Enter a username above or upload a PNG skin",
                        rx + rw * 0.5f, listY + listH * 0.55f, RTConfigTheme.accentLight(), 9.8f, Fonts.REGULAR);
            } else {
                float cardH = 46f;
                float gap = 5f;
                for (int r = 0; r < VISIBLE_PROFILE_ROWS; r++) {
                    int idx = scrollOffset + r;
                    if (idx >= profiles.size()) break;
                    RTConfigSkinManager.SkinProfile prof = profiles.get(idx);
                    float cy = listY + 8f + r * (cardH + gap);
                    float cx = rx + 8f;
                    float cw = rw - 16f;
                    boolean isAct = prof.id != null && prof.id.equals(activeId) && RTConfigVisualsConfig.customSkinEnabled;
                    boolean cardHov = inBox(mx, my, cx, cy, cw, cardH);

                    int fill = isAct
                            ? RTConfigTheme.blend(RTConfigTheme.controlNormal(), accent, 0.25f)
                            : (cardHov ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal());
                    RTConfigStudioWidgets.drawStudioCard(vg, cx, cy, cw, cardH, 8f,
                            fill, isAct ? accent : RTConfigTheme.controlBorder());

                    // Cropped Head Avatar
                    float avX = cx + 7f;
                    float avY = cy + 6f;
                    float avS = 34f;
                    nvg.drawRoundedRect(vg, avX, avY, avS, avS, 0xFF14131B, 5f);
                    if (prof.headThumbPath != null && !prof.headThumbPath.isEmpty() && new File(prof.headThumbPath).isFile()) {
                        nvg.drawFileImage(vg, "skin_head_" + prof.id, prof.headThumbPath, avX + 1f, avY + 1f, avS - 2f, avS - 2f, 4f, 1.0f, 96);
                    } else {
                        String letter = (prof.name != null && !prof.name.isEmpty())
                                ? prof.name.substring(0, 1).toUpperCase()
                                : "?";
                        nvg.drawCenteredText(vg, letter, avX + avS * 0.5f, avY + avS * 0.5f + 1f,
                                RTConfigTheme.accentLight(), 13f, Fonts.BOLD);
                    }
                    nvg.drawHollowRoundRect(vg, avX, avY, avS, avS,
                            isAct ? accent : RTConfigTheme.controlBorder(), 5f, 1f);

                    // Profile Info
                    String pName = (prof.name == null || prof.name.isEmpty()) ? "Skin" : prof.name;
                    if (pName.length() > 24) pName = pName.substring(0, 22) + "..";
                    nvg.drawText(vg, pName, cx + 49f, cy + 16f, RTConfigTheme.text100(), 11.0f, Fonts.SEMIBOLD);

                    String srcTag = prof.sourceType == 1 ? "PNG" : "Mojang";
                    String armTag = prof.armModel == 2 ? "Slim" : (prof.armModel == 1 ? "Classic" : "Auto");
                    String capeTag = prof.capeMode == 1 ? "Mojang Cape" : (prof.capeMode == 2 ? "OF Cape" : (prof.capeMode == 3 ? "PNG Cape" : "No Cape"));
                    nvg.drawText(vg, srcTag + "  •  " + armTag + "  •  " + capeTag,
                            cx + 49f, cy + 31f, RTConfigTheme.text60(), 9.0f, Fonts.REGULAR);

                    if (isAct) {
                        nvg.drawRoundedRect(vg, cx + cw - 92f, cy + 14f, 54f, 18f, accent, 5f);
                        nvg.drawCenteredText(vg, ru ? "АКТИВЕН" : "ACTIVE", cx + cw - 65f, cy + 23.5f,
                                RTConfigTheme.onAccent(255), 8.2f, Fonts.BOLD);
                    }

                    // Delete Profile [X]
                    boolean delHov = inBox(mx, my, cx + cw - 28f, cy + 12f, 20f, 22f);
                    RTConfigStudioWidgets.drawStudioButton(vg, cx + cw - 28f, cy + 12f, 20f, 22f, 5f,
                            "✕", 9.0f, Fonts.BOLD, true, delHov,
                            RTConfigStudioWidgets.smoothHover("sk_del_" + prof.id, delHov), false, true);
                }

                // Scroll indicator if more profiles
                if (profiles.size() > VISIBLE_PROFILE_ROWS) {
                    float sbH = listH - 16f;
                    float thumbFrac = VISIBLE_PROFILE_ROWS / (float) profiles.size();
                    float thumbH = Math.max(24f, sbH * thumbFrac);
                    float posFrac = maxScroll == 0 ? 0f : (scrollOffset / (float) maxScroll);
                    float thumbY = listY + 8f + (sbH - thumbH) * posFrac;
                    nvg.drawRoundedRect(vg, rx + rw - 5f, thumbY, 2.5f, thumbH, RTConfigTheme.withAlpha(accent, 180), 1.2f);
                }
            }

            nvg.resetTransform(vg);
        });

        // Render live 3D Minecraft Player + Cape over the left stage when in-world!
        if (this.mc != null && this.mc.theWorld != null && this.mc.thePlayer != null) {
            float entityCenterX = tx + (previewStageX + previewStageW * 0.5f) * scale;
            float entityBaseY = ty + (previewStageY + previewStageH - 36f) * scale;
            float entityScale = 64.0f * scale * finalPopScale;
            float effectiveYaw = modelYaw + (showBackView ? 180f : 0f);
            drawInteractive3DPlayer(entityCenterX, entityBaseY, entityScale, effectiveYaw, modelPitch);
        }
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
     * Renders an accurate orthographic Minecraft character + cape preview in NanoVG when opened from Main Menu.
     */
    private void draw2DPreviewCharacter(long vg, float centerX, float centerY, float popScale, boolean backView) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        BufferedImage skin = RTConfigSkinManager.INSTANCE.getActiveSkinImage();
        BufferedImage cape = RTConfigSkinManager.INSTANCE.getActiveCapeImage();
        float p = 3.8f * popScale; // 32px tall character -> ~122px tall
        boolean slim = "slim".equalsIgnoreCase(RTConfigSkinManager.INSTANCE.getEffectiveSkinType());
        int armW = slim ? 3 : 4;

        float topY = centerY - 16f * p;
        if (skin == null) {
            // Clean silhouette fallback when default skin hasn't been overridden yet
            int accent = RTConfigTheme.accent();
            nvg.drawRoundedRect(vg, centerX - 4 * p, topY, 8 * p, 8 * p, RTConfigTheme.withAlpha(accent, 115), 3f);
            nvg.drawRoundedRect(vg, centerX - 4 * p, topY + 8 * p, 8 * p, 12 * p, RTConfigTheme.controlHover(), 2f);
            nvg.drawRoundedRect(vg, centerX - (4 + armW) * p, topY + 8 * p, armW * p, 12 * p, RTConfigTheme.controlNormal(), 2f);
            nvg.drawRoundedRect(vg, centerX + 4 * p, topY + 8 * p, armW * p, 12 * p, RTConfigTheme.controlNormal(), 2f);
            nvg.drawRoundedRect(vg, centerX - 4 * p, topY + 20 * p, 4 * p, 12 * p, RTConfigTheme.controlNormal(), 2f);
            nvg.drawRoundedRect(vg, centerX, topY + 20 * p, 4 * p, 12 * p, RTConfigTheme.controlNormal(), 2f);
            return;
        }

        if (!backView) {
            // Draw cape subtly behind body on front view
            if (cape != null && RTConfigVisualsConfig.customSkinCapeEnabled && RTConfigVisualsConfig.customSkinCapeMode > 0) {
                drawImageRegion(vg, cape, 1, 1, 10, 16, centerX - 5f * p, topY + 8.5f * p, p, false);
            }
            // Head + Hat (8,8 and 40,8)
            drawImageRegion(vg, skin, 8, 8, 8, 8, centerX - 4 * p, topY, p, false);
            drawImageRegion(vg, skin, 40, 8, 8, 8, centerX - 4.2f * p, topY - 0.2f * p, p * 1.05f, false);
            // Torso (20,20)
            drawImageRegion(vg, skin, 20, 20, 8, 12, centerX - 4 * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 20, 36, 8, 12, centerX - 4 * p, topY + 8 * p, p, false);
            // Right Arm (44,20) & Left Arm (36,52)
            drawImageRegion(vg, skin, 44, 20, armW, 12, centerX - (4 + armW) * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 36, 52, armW, 12, centerX + 4 * p, topY + 8 * p, p, false);
            // Legs (4,20 & 20,52)
            drawImageRegion(vg, skin, 4, 20, 4, 12, centerX - 4 * p, topY + 20 * p, p, false);
            drawImageRegion(vg, skin, 20, 52, 4, 12, centerX, topY + 20 * p, p, false);
        } else {
            // Back view: Back of head, arms, legs, torso + full cape over back
            drawImageRegion(vg, skin, 24, 8, 8, 8, centerX - 4 * p, topY, p, false);
            drawImageRegion(vg, skin, 56, 8, 8, 8, centerX - 4.2f * p, topY - 0.2f * p, p * 1.05f, false);
            drawImageRegion(vg, skin, 32, 20, 8, 12, centerX - 4 * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 52, 20, armW, 12, centerX + 4 * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 44, 52, armW, 12, centerX - (4 + armW) * p, topY + 8 * p, p, false);
            drawImageRegion(vg, skin, 12, 20, 4, 12, centerX, topY + 20 * p, p, false);
            drawImageRegion(vg, skin, 28, 52, 4, 12, centerX - 4 * p, topY + 20 * p, p, false);
            if (cape != null && RTConfigVisualsConfig.customSkinCapeEnabled && RTConfigVisualsConfig.customSkinCapeMode > 0) {
                drawImageRegion(vg, cape, 1, 1, 10, 16, centerX - 5f * p, topY + 8f * p, p, false);
            }
        }
    }

    private static void drawImageRegion(long vg, BufferedImage img, int sx, int sy, int sw, int sh,
                                        float dx, float dy, float pixelSize, boolean flipX) {
        if (img == null) return;
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        int texScale = Math.max(1, img.getWidth() / 64);
        for (int py = 0; py < sh; py++) {
            for (int px = 0; px < sw; px++) {
                int rx = Math.min(img.getWidth() - 1, (sx + (flipX ? (sw - 1 - px) : px)) * texScale);
                int ry = Math.min(img.getHeight() - 1, (sy + py) * texScale);
                int argb = img.getRGB(rx, ry);
                if (((argb >>> 24) & 0xFF) < 20) continue;
                nvg.drawRect(vg, dx + px * pixelSize, dy + py * pixelSize, pixelSize + 0.35f, pixelSize + 0.35f, argb);
            }
        }
    }

    @Override
    protected void mouseClicked(int rawMouseX, int rawMouseY, int mouseButton) throws IOException {
        super.mouseClicked(rawMouseX, rawMouseY, mouseButton);
        int mx = localX(rawMouseX);
        int my = localY(rawMouseY);
        if (mouseButton != 0) return;

        // Top bar buttons
        if (inBox(mx, my, PANEL_W - 102, 15, 86, 24)) {
            this.mc.displayGuiScreen(parentScreen);
            return;
        }
        if (inBox(mx, my, PANEL_W - 196, 15, 88, 24)) {
            RTConfigSkinManager.INSTANCE.clearCustomSkin(true);
            return;
        }

        // Preview Flip / Spin pills
        float previewStageX = 16f;
        float previewStageY = 66f;
        float previewStageW = 224f;
        float previewStageH = 192f;
        if (inBox(mx, my, previewStageX + 8f, previewStageY + previewStageH - 26f, 68f, 20f)) {
            showBackView = !showBackView;
            return;
        }
        if (inBox(mx, my, previewStageX + previewStageW - 76f, previewStageY + previewStageH - 26f, 68f, 20f)) {
            autoSpin = !autoSpin;
            return;
        }
        if (inBox(mx, my, previewStageX, previewStageY, previewStageW, previewStageH)) {
            draggingPreview = true;
            dragStartX = mx;
            dragStartY = my;
            dragStartYaw = modelYaw;
            dragStartPitch = modelPitch;
            inputFocused = false;
            return;
        }

        // Left Arm Model pills
        float armW = (previewStageW - 8f) / 3f;
        for (int i = 0; i < 3; i++) {
            if (inBox(mx, my, previewStageX + i * (armW + 4f), 275f, armW, 20f)) {
                RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
                RTConfigVisualsConfig.customSkinArmModel = i;
                cfg.save();
                return;
            }
        }

        // Left Cape Mode pills
        float capW = (previewStageW - 9f) / 4f;
        for (int i = 0; i < 4; i++) {
            if (inBox(mx, my, previewStageX + i * (capW + 3f), 312f, capW, 20f)) {
                RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
                cfg.enabled = true;
                RTConfigVisualsConfig.customSkinCapeMode = i;
                RTConfigVisualsConfig.customSkinCapeEnabled = (i > 0);
                cfg.save();
                if (i == 3 && (RTConfigVisualsConfig.customSkinCapePath == null || RTConfigVisualsConfig.customSkinCapePath.isEmpty())) {
                    RTConfigSkinManager.INSTANCE.pickLocalCapeFile();
                } else {
                    RTConfigSkinManager.INSTANCE.reloadCapeFromConfig(true);
                }
                return;
            }
        }

        // Scope pills
        float scW = (previewStageW - 6f) / 2f;
        for (int i = 0; i < 2; i++) {
            if (inBox(mx, my, previewStageX + i * (scW + 6f), 349f, scW, 20f)) {
                RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
                RTConfigVisualsConfig.customSkinScope = i;
                cfg.save();
                return;
            }
        }

        // Upload Skin & Cape buttons
        if (inBox(mx, my, previewStageX, 377f, 109f, 22f)) {
            RTConfigSkinManager.INSTANCE.pickLocalSkinFile();
            return;
        }
        if (inBox(mx, my, previewStageX + 115f, 377f, 109f, 22f)) {
            RTConfigSkinManager.INSTANCE.pickLocalCapeFile();
            return;
        }

        // Right Pane: Username text field + Apply button
        float rx = 254f;
        float rw = 366f;
        if (inBox(mx, my, rx, 82f, rw - 98f, 24f)) {
            inputFocused = true;
            return;
        }
        inputFocused = false;

        if (inBox(mx, my, rx + rw - 92f, 82f, 92f, 24f)) {
            applyEnteredUsername();
            return;
        }

        // Profile cards click (Apply or Delete)
        List<RTConfigSkinManager.SkinProfile> profiles = RTConfigSkinManager.INSTANCE.getProfiles();
        float listY = 132f;
        float cardH = 46f;
        float gap = 5f;
        for (int r = 0; r < VISIBLE_PROFILE_ROWS; r++) {
            int idx = scrollOffset + r;
            if (idx >= profiles.size()) break;
            RTConfigSkinManager.SkinProfile prof = profiles.get(idx);
            float cy = listY + 8f + r * (cardH + gap);
            float cx = rx + 8f;
            float cw = rw - 16f;
            if (inBox(mx, my, cx + cw - 28f, cy + 12f, 20f, 22f)) {
                RTConfigSkinManager.INSTANCE.deleteProfile(prof.id);
                return;
            }
            if (inBox(mx, my, cx, cy, cw, cardH)) {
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
