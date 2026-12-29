package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.RTConfigFavoritesManager;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptionSlider;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenOptionsSounds;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.gui.GuiScreenWorking;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.gui.GuiSleepMP;
import net.minecraft.client.gui.GuiSnooper;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.ServerListEntryNormal;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.client.GuiModList;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.lang.reflect.Field;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Universal Custom Menu Skin & Animation Engine for all Minecraft screens (1.8.9 Forge):
 * - Replaces dirt backgrounds across Singleplayer, Multiplayer, Options, Controls, Resource Packs, ModList, etc.
 *   with continuous 360° rotating panorama, configurable dimming/vignette, and theme-matched ambient particles
 * - Styles GuiIngameMenu (Pause screen) with a centered glowing glass panel
 * - Skins GuiButton & GuiOptionSlider with luminous NanoVG glass controls, hover bloom, SVG icons, and GL_SCISSOR_BOX sync
 * - Skins GuiSlot scrollable areas with a glowing crystal-framed container & header crown capsule
 */
public final class RTConfigMenuSkinRenderer {

    private static final class ButtonAnimState {
        float hoverAnim;
        long lastHoverMs;
        float sliderFrac = -1f;
        long lastSliderMs;
    }

    private static final class StarHitbox {
        final GuiScreen screen;
        final String key;
        final boolean isServer;
        final float x0;
        final float y0;
        final float x1;
        final float y1;

        StarHitbox(GuiScreen screen, String key, boolean isServer, float x0, float y0, float x1, float y1) {
            this.screen = screen;
            this.key = key;
            this.isServer = isServer;
            this.x0 = x0;
            this.y0 = y0;
            this.x1 = x1;
            this.y1 = y1;
        }
    }

    private static final class MoveHitbox {
        final GuiScreen screen;
        final int slotIndex;
        final int delta;
        final float x0;
        final float y0;
        final float x1;
        final float y1;

        MoveHitbox(GuiScreen screen, int slotIndex, int delta, float x0, float y0, float x1, float y1) {
            this.screen = screen;
            this.slotIndex = slotIndex;
            this.delta = delta;
            this.x0 = x0;
            this.y0 = y0;
            this.x1 = x1;
            this.y1 = y1;
        }
    }

    private static final WeakHashMap<GuiButton, ButtonAnimState> BUTTON_STATES = new WeakHashMap<>();
    private static final Map<Class<?>, Field> SLIDER_VALUE_FIELDS = new ConcurrentHashMap<>();
    private static final IntBuffer SCISSOR_BOX = BufferUtils.createIntBuffer(16);
    private static final List<StarHitbox> ACTIVE_STAR_HITBOXES = new ArrayList<>();
    private static final List<MoveHitbox> ACTIVE_MOVE_HITBOXES = new ArrayList<>();

    public static volatile boolean suppressVanillaButtonTextureDraw = false;
    public static volatile boolean skinningServerEntryIcon = false;
    public static volatile boolean suppressVanillaTitleDraw = false;

    private static GuiScreen lastScreen = null;
    private static long screenOpenMs = 0L;
    private static String lastPauseTooltipText = null;
    private static float lastPauseTooltipCx = 0f;
    private static float lastPauseTooltipY = 0f;
    private static long lastPauseTooltipMs = 0L;
    private static float lastSelectedRowCy = -1f;
    private static boolean lastSelectedRowValid = false;

    public static float computeAdaptiveUiScale(int sw, int sh) {
        return Math.max(0.60f, Math.min(1.55f, Math.min(sw / 760f, sh / 428f)));
    }

    private RTConfigMenuSkinRenderer() {
    }

    public static void beginSlotFrame() {
        ACTIVE_STAR_HITBOXES.clear();
        ACTIVE_MOVE_HITBOXES.clear();
        lastSelectedRowValid = false;
    }

    public static boolean tryHandleServerMoveClick(GuiScreen screen, float mx, float my) {
        if (!(screen instanceof IRtFavoriteSortableScreen)) return false;
        for (int i = ACTIVE_MOVE_HITBOXES.size() - 1; i >= 0; i--) {
            MoveHitbox hb = ACTIVE_MOVE_HITBOXES.get(i);
            if (hb.screen == screen && mx >= hb.x0 && mx <= hb.x1 && my >= hb.y0 && my <= hb.y1) {
                ((IRtFavoriteSortableScreen) screen).rtconfig$moveEntry(hb.slotIndex, hb.delta);
                return true;
            }
        }
        return false;
    }

    public static boolean tryHandleFavoriteStarClick(GuiScreen screen, float mx, float my) {
        if (!(screen instanceof IRtFavoriteSortableScreen)) return false;
        for (int i = ACTIVE_STAR_HITBOXES.size() - 1; i >= 0; i--) {
            StarHitbox hb = ACTIVE_STAR_HITBOXES.get(i);
            if (hb.screen == screen && mx >= hb.x0 && mx <= hb.x1 && my >= hb.y0 && my <= hb.y1) {
                boolean nowFav = hb.isServer
                        ? RTConfigFavoritesManager.toggleFavoriteServer(hb.key)
                        : RTConfigFavoritesManager.toggleFavoriteWorld(hb.key);
                RTConfigAssetBridgeImpl.INSTANCE.playUiSound(nowFav ? 1.14f : 0.92f);
                ((IRtFavoriteSortableScreen) screen).rtconfig$resortFavorites(hb.key);
                return true;
            }
        }
        return false;
    }

    private static String resolveEntryFavoriteKey(GuiScreen cur, Object slotInstance, int slotIndex) {
        if (cur instanceof GuiMultiplayer && slotInstance instanceof GuiListExtended) {
            try {
                GuiListExtended.IGuiListEntry entry = ((GuiListExtended) slotInstance).getListEntry(slotIndex);
                if (entry instanceof ServerListEntryNormal) {
                    ServerData sd = ((ServerListEntryNormal) entry).getServerData();
                    return sd != null ? sd.serverIP : null;
                }
            } catch (Throwable ignored) {
            }
            return null;
        }
        if (cur instanceof IRtFavoriteSortableScreen) {
            return ((IRtFavoriteSortableScreen) cur).rtconfig$getEntryFavoriteKey(slotIndex);
        }
        return null;
    }

    public static boolean isSliderButton(GuiButton button, Minecraft mc) {
        if (button == null) return false;
        if (button instanceof IRtSliderAccess || button instanceof GuiOptionSlider) return true;
        if (mc != null && mc.currentScreen instanceof GuiScreenOptionsSounds && button.id != 200) {
            return true;
        }
        String clsName = button.getClass().getName();
        return clsName.contains("GuiScreenOptionsSounds$") || clsName.endsWith("GuiSlider") || clsName.contains("Slider");
    }

    public static float resolveSliderFraction(GuiButton button, Minecraft mc) {
        if (button == null) return 0f;
        if (button instanceof IRtSliderAccess) {
            return Math.max(0f, Math.min(1f, ((IRtSliderAccess) button).rtconfig$getSliderValue()));
        }
        try {
            Class<?> cls = button.getClass();
            Field cached = SLIDER_VALUE_FIELDS.get(cls);
            if (cached == null) {
                Field best = null;
                for (Class<?> c = cls; c != null && c != GuiButton.class && c != Object.class; c = c.getSuperclass()) {
                    for (Field f : c.getDeclaredFields()) {
                        Class<?> t = f.getType();
                        if (t == float.class || t == double.class) {
                            f.setAccessible(true);
                            String fn = f.getName();
                            if ("sliderValue".equals(fn) || "volume".equals(fn) || "field_146156_o".equals(fn)) {
                                best = f;
                                break;
                            }
                            if (best == null) {
                                best = f;
                            }
                        }
                    }
                    if (best != null && ("sliderValue".equals(best.getName()) || "volume".equals(best.getName()) || "field_146156_o".equals(best.getName()))) {
                        break;
                    }
                }
                if (best != null) {
                    SLIDER_VALUE_FIELDS.put(cls, best);
                    cached = best;
                }
            }
            if (cached != null) {
                float val = (cached.getType() == double.class)
                        ? (float) cached.getDouble(button)
                        : cached.getFloat(button);
                if (!Float.isNaN(val) && !Float.isInfinite(val)) {
                    return Math.max(0f, Math.min(1f, val));
                }
            }
        } catch (Throwable ignored) {
        }

        // Fallback: parse percentage from displayString (e.g. "Master Volume: 75%")
        String txt = button.displayString;
        if (txt != null && txt.endsWith("%")) {
            int colon = txt.lastIndexOf(':');
            String tail = (colon >= 0 ? txt.substring(colon + 1) : txt).replace("%", "").trim();
            try {
                return Math.max(0f, Math.min(1f, Float.parseFloat(tail) / 100f));
            } catch (Throwable ignored) {
            }
        }
        return 0f;
    }

    public static void onScreenInit(GuiScreen screen) {
        if (screen == null) return;
        if (screen != lastScreen) {
            lastScreen = screen;
            screenOpenMs = System.currentTimeMillis();
        }
    }

    public static boolean shouldSkinCurrentScreen() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc != null && shouldSkinScreen(mc.currentScreen);
    }

    public static boolean isLoadingTransitionScreen(GuiScreen screen) {
        return screen instanceof GuiConnecting
                || screen instanceof GuiDownloadTerrain
                || screen instanceof GuiScreenWorking;
    }

    public static boolean shouldSkinScreen(GuiScreen screen) {
        if (screen == null) return false;
        boolean loadingScreen = isLoadingTransitionScreen(screen);
        if (loadingScreen) {
            if (!RTConfigMainMenuConfig.isUniversalMenusActive() && !RTConfigMainMenuConfig.isBetterLoadingActive()) {
                return false;
            }
            return true;
        }
        if (!RTConfigMainMenuConfig.isUniversalMenusActive()) return false;
        if (screen instanceof OneUIScreen) return false;
        if (screen instanceof GuiMainMenu) return false;
        if (screen instanceof GuiChat || screen instanceof GuiSleepMP) return false;
        if (screen instanceof GuiContainer) return false;
        String cls = screen.getClass().getName();
        return !cls.contains(".RTConfig");
    }

    public static float getScreenOpenProgress() {
        if (!RTConfigMainMenuConfig.menuAnimationsEnabled) return 1.0f;
        long elapsed = Math.max(0L, System.currentTimeMillis() - screenOpenMs);
        float t = Math.min(1.0f, elapsed / 240.0f);
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv;
    }

    public static boolean renderWorldBackground(GuiScreen screen) {
        if (!shouldSkinScreen(screen)) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return false;

        ScaledResolution sr = new ScaledResolution(mc);
        int sw = Math.max(1, sr.getScaledWidth());
        int sh = Math.max(1, sr.getScaledHeight());
        int mx = mc.displayWidth > 0 ? (Mouse.getX() * sw / mc.displayWidth) : (sw / 2);
        int my = mc.displayHeight > 0 ? (sh - Mouse.getY() * sh / mc.displayHeight - 1) : (sh / 2);

        if (mc.theWorld != null && !isLoadingTransitionScreen(screen)) {
            final float openProg = getScreenOpenProgress();
            final RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
            final int scaledDim = Math.round(RTConfigMainMenuConfig.menuBackdropTint * openProg);
            final int scaledVig = Math.round(RTConfigMainMenuConfig.menuVignetteIntensity * openProg);

            if (RTConfigMainMenuConfig.menuBackdropBlur > 0) {
                RTConfigShaderPipeline.renderFullscreenBlur(RTConfigMainMenuConfig.menuBackdropBlur * openProg);
            }

            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                RTConfigMenuThemeFX.drawBackdropOverlay(nvg, vg, sw, sh, scaledDim, scaledVig, true, prof);
                RTConfigMenuThemeFX.renderThemeParticles(nvg, vg, sw, sh, openProg);

                if (screen instanceof GuiIngameMenu) {
                    drawPauseMenuGlassCard(nvg, vg, sw, sh, openProg, prof);
                }
            });
            restoreMinecraftGuiState(false, 0, 0, 0, 0);
            return true;
        } else {
            RTConfigMainMenuRenderer.INSTANCE.renderSubmenuPanoramaLayer(sw, sh, mx, my);
            restoreMinecraftGuiState(false, 0, 0, 0, 0);
            return true;
        }
    }

    public static boolean renderDirtBackground(GuiScreen screen) {
        if (!shouldSkinScreen(screen)) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return false;
        ScaledResolution sr = new ScaledResolution(mc);
        int sw = Math.max(1, sr.getScaledWidth());
        int sh = Math.max(1, sr.getScaledHeight());
        int mx = mc.displayWidth > 0 ? (Mouse.getX() * sw / mc.displayWidth) : (sw / 2);
        int my = mc.displayHeight > 0 ? (sh - Mouse.getY() * sh / mc.displayHeight - 1) : (sh / 2);

        RTConfigMainMenuRenderer.INSTANCE.renderSubmenuPanoramaLayer(sw, sh, mx, my);
        restoreMinecraftGuiState(false, 0, 0, 0, 0);
        return true;
    }

    private static void drawPauseMenuGlassCard(NanoVGHelper nvg, long vg, int sw, int sh, float openProg,
                                               RTConfigMenuThemeFX.ThemeVisualProfile prof) {
        if (RTConfigTheme.isDarkMonoTheme()) {
            float uiScale = Math.max(0.68f, Math.min(1.45f, Math.min(sw / 640f, sh / 360f)));
            int btnSz = Math.max(30, Math.min(46, Math.round(38f * uiScale)));
            int gap = Math.max(8, Math.min(13, Math.round(10f * uiScale)));
            int gridH = btnSz * 3 + gap * 2;
            float gridTop = Math.max(76f, Math.round((sh - gridH) * 0.52f));
            float logoSize = Math.max(30f, Math.min(54f, gridTop * 0.52f));
            float logoCy = Math.max(logoSize * 0.5f + 6f, gridTop - logoSize * 0.5f - 22f);
            float cx = sw * 0.5f;
            float slideY = (1f - openProg) * 6f;

            RTConfigMenuThemeFX.drawRtcLogo(nvg, vg, cx, logoCy + slideY, logoSize, openProg);
            nvg.drawCenteredText(vg, "RTConfig", cx, logoCy + logoSize * 0.56f + 4f + slideY,
                    RTConfigTheme.withAlpha(0xFFF8FAFC, Math.round(openProg * 255f)),
                    Math.max(10.5f, Math.min(14.5f, 12.2f * uiScale)), Fonts.BOLD);
            return;
        }
        float cardW = Math.min(232f, Math.max(216f, sw - 28f));
        float cardH = 166f;
        float slideY = (1f - openProg) * 10f;
        float cardX = (sw - cardW) * 0.5f;
        float cardY = Math.max(12f, (sh / 4.0f) - 18f) + slideY;

        nvg.drawRoundedRect(vg, cardX - 4f, cardY - 4f, cardW + 8f, cardH + 8f,
                RTConfigTheme.withAlpha(prof.primary, Math.round(openProg * 28f)), 18f);
        int topFill = RTConfigMenuThemeFX.scaleAlpha(prof.glassTop, openProg);
        int botFill = RTConfigMenuThemeFX.scaleAlpha(prof.glassBot, openProg);
        nvg.drawGradientRoundedRect(vg, cardX, cardY, cardW, cardH, topFill, botFill, 14f, NanoVGHelper.GradientDirection.DOWN);
        nvg.drawLine(vg, cardX + 14f, cardY + 0.9f, cardX + cardW - 14f, cardY + 0.9f, 0.95f,
                RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(openProg * 48f)));
        nvg.drawHollowRoundRect(vg, cardX + 0.5f, cardY + 0.5f, cardW - 1f, cardH - 1f,
                RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.25f), Math.round(openProg * 200f)),
                14f, 1.15f);

        nvg.drawGradientRoundedRect(vg, cardX + 28f, cardY + 1f, cardW - 56f, 2f,
                RTConfigTheme.withAlpha(prof.primary, Math.round(openProg * 235f)),
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(openProg * 235f)), 1f, NanoVGHelper.GradientDirection.RIGHT);
        String badge = RTConfigI18n.isRussian() ? "ПАУЗА  •  RTConfig" : "PAUSED  •  RTConfig";
        nvg.drawSvg(vg, SVGs.MENU_CUBE, cardX + 12f, cardY + 9f, 11f, 11f,
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(openProg * 240f)));
        nvg.drawText(vg, badge, cardX + 27f, cardY + 14.5f,
                RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF0F172A : RTConfigTheme.text85(), Math.round(openProg * 235f)), 9.5f, Fonts.BOLD);
    }

    public static boolean isServerOrWorldScreen(GuiScreen screen) {
        return (screen instanceof GuiMultiplayer || screen instanceof GuiSelectWorld);
    }

    public static boolean isControlsScreen(GuiScreen screen) {
        return (screen instanceof GuiControls);
    }

    /**
     * Returns [frameX, frameY, frameW, frameH, listTop, listBottom, scrollBarX] for list screens.
     */
    public static float[] computeGlassFrameRect(GuiScreen screen, int sw, int sh) {
        if (isServerOrWorldScreen(screen)) {
            boolean mp = (screen instanceof GuiMultiplayer);
            boolean monoDark = RTConfigTheme.isDarkMonoTheme();
            if (monoDark) {
                Minecraft mc = Minecraft.getMinecraft();
                boolean inGameMp = mp && mc != null && mc.theWorld != null;
                float dockReserve = inGameMp ? Math.min(98f, Math.max(78f, sw * 0.16f)) : 0f;
                float frameW = Math.min(sw - (inGameMp ? dockReserve + 28f : 28f), Math.max(288f, Math.min(440f, sw * (inGameMp ? 0.66f : 0.78f))));
                float frameX = inGameMp ? Math.min(sw - frameW - 14f, (sw - frameW + dockReserve) * 0.5f) : (sw - frameW) * 0.5f;
                float frameY = 46f;
                float botReserve = 36f;
                float frameH = Math.max(96f, sh - frameY - botReserve);
                float listTop = Math.round(frameY);
                float listBottom = Math.round(frameY + frameH);
                float scrollBarX = Math.round(frameX + frameW + 8f);
                return new float[]{frameX, frameY, frameW, frameH, listTop, listBottom, scrollBarX};
            }
            float minW = mp ? 352f : 304f;
            float maxW = mp ? 436f : 392f;
            float ratio = mp ? 0.80f : 0.72f;
            float frameW = Math.min(sw - 14f, Math.max(minW, Math.min(maxW, sw * ratio)));
            float frameX = (sw - frameW) * 0.5f;
            int btnH = 20;
            int rowGap = 5;
            int botPad = 9;
            int row2Y = sh - botPad - btnH;
            int row1Y = row2Y - rowGap - btnH;
            float frameY = 32f;
            float frameH = Math.max(88f, (row1Y - 9f) - frameY);
            float listTop = Math.round(frameY + 8f);
            float listBottom = Math.round(frameY + frameH - 36f);
            if (listBottom < listTop + 26f) {
                listBottom = Math.max(listTop + 20f, Math.round(frameY + frameH - 14f));
            }
            float scrollBarX = Math.round(frameX + frameW - 11f);
            return new float[]{frameX, frameY, frameW, frameH, listTop, listBottom, scrollBarX};
        }
        if (isControlsScreen(screen)) {
            float frameW = Math.min(sw - 14f, Math.max(332f, Math.min(440f, sw * 0.78f)));
            float frameX = (sw - frameW) * 0.5f;
            float frameY = 69f;
            float frameH = Math.max(64f, sh - 101f);
            float listTop = Math.round(frameY + 4f);
            float listBottom = Math.round(sh - 32f);
            float scrollBarX = Math.round(frameX + frameW - 11f);
            return new float[]{frameX, frameY, frameW, frameH, listTop, listBottom, scrollBarX};
        }
        float frameW = Math.max(40f, sw - 12f);
        float frameX = 6f;
        float frameY = Math.max(4f, 30f);
        float frameH = Math.max(40f, sh - 64f);
        return new float[]{frameX, frameY, frameW, frameH, frameY + 2f, frameY + frameH - 2f, sw - 12f};
    }

    public static int computeSlotListWidth(int sw, int sh) {
        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen cur = mc != null ? mc.currentScreen : null;
        if (isServerOrWorldScreen(cur)) {
            float[] rect = computeGlassFrameRect(cur, sw, sh);
            return Math.max(200, Math.round(rect[2] - (RTConfigTheme.isDarkMonoTheme() ? 24f : 58f)));
        }
        if (isControlsScreen(cur)) {
            return 220;
        }
        return 220;
    }

    public static int computeSlotScrollBarX(int sw, int sh) {
        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen cur = mc != null ? mc.currentScreen : null;
        float[] rect = computeGlassFrameRect(cur, sw, sh);
        return Math.round(rect[6]);
    }

    public static void layoutMultiplayerButtons(List<GuiButton> buttons, int sw, int sh) {
        if (buttons == null || buttons.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen cur = mc != null ? mc.currentScreen : null;
        boolean monoDark = RTConfigTheme.isDarkMonoTheme();
        if (monoDark && cur instanceof GuiMultiplayer) {
            float[] rect = computeGlassFrameRect(cur, sw, sh);
            float frameX = rect[0];
            float frameY = rect[1];
            float frameW = rect[2];
            boolean inGame = (mc.theWorld != null);

            // Top-right "+ Add Server" pill aligned with the header
            int addW = Math.min(118, Math.max(82, Math.round(frameW * 0.28f)));
            int addX = Math.round(frameX + frameW - addW);
            int addY = 16;
            GuiButton addBtn = findButton(buttons, 3);
            if (addBtn != null) {
                addBtn.xPosition = addX;
                addBtn.yPosition = addY;
                addBtn.width = addW;
                addBtn.height = 20;
            }

            if (inGame) {
                // Floating left vertical action dock (Join, Edit, Delete, Refresh) matching Reference #6
                int dockW = Math.min(92, Math.max(72, Math.round(frameX - 16f)));
                int dockX = Math.max(6, Math.round(frameX - dockW - 10f));
                int dockStartY = Math.round(frameY + 6f);
                int dockH = 21;
                int dockGap = 4;
                int[] dockIds = {1, 7, 2, 8};
                for (int i = 0; i < dockIds.length; i++) {
                    GuiButton b = findButton(buttons, dockIds[i]);
                    if (b != null) {
                        b.xPosition = dockX;
                        b.yPosition = dockStartY + i * (dockH + dockGap);
                        b.width = dockW;
                        b.height = dockH;
                    }
                }
                // Compact bottom-center Direct Connect & Back pills
                int botY = sh - 28;
                int[] botIds = {4, 0};
                layoutButtonRowByIds(buttons, botIds, Math.round(frameX + frameW * 0.5f - 106), botY, 212, 20, 8);
            } else {
                // Main Menu Multiplayer: sleek single bottom row with compact pills
                int rowW = Math.min(sw - 16, Math.max(280, Math.round(frameW)));
                int startX = Math.round(frameX + (frameW - rowW) * 0.5f);
                int[] rowIds = {1, 7, 2, 8, 4, 0};
                layoutButtonRowByIds(buttons, rowIds, startX, sh - 28, rowW, 20, 5);
            }
            return;
        }

        float frameW;
        if (cur instanceof GuiMultiplayer) {
            frameW = computeGlassFrameRect(cur, sw, sh)[2];
        } else {
            frameW = Math.min(sw - 16f, Math.max(336f, Math.min(404f, sw * 0.78f)));
        }
        int rowW = Math.min(sw - 16, Math.max(240, Math.round(frameW + 4f)));
        int startX = (sw - rowW) / 2;
        int btnH = 20;
        int rowGap = 5;
        int botPad = 9;
        int row2Y = sh - botPad - btnH;
        int row1Y = row2Y - rowGap - btnH;
        int gap = 6;

        int[] row1Ids = {1, 4, 3}; // Join Server, Direct Connect, Add Server
        layoutButtonRowByIds(buttons, row1Ids, startX, row1Y, rowW, btnH, gap);

        int[] row2Ids = {7, 2, 8, 0}; // Edit, Delete, Refresh, Cancel
        layoutButtonRowByIds(buttons, row2Ids, startX, row2Y, rowW, btnH, gap);
    }

    public static void layoutSelectWorldButtons(List<GuiButton> buttons, int sw, int sh) {
        if (buttons == null || buttons.isEmpty()) return;
        GuiScreen cur = Minecraft.getMinecraft() != null ? Minecraft.getMinecraft().currentScreen : null;
        if (RTConfigTheme.isDarkMonoTheme() && cur instanceof GuiSelectWorld) {
            float[] rect = computeGlassFrameRect(cur, sw, sh);
            float frameX = rect[0];
            float frameW = rect[2];

            // Top-right "+ Create New World" pill aligned with the header
            int createW = Math.min(118, Math.max(82, Math.round(frameW * 0.28f)));
            GuiButton createBtn = findButton(buttons, 3);
            if (createBtn != null) {
                createBtn.xPosition = Math.round(frameX + frameW - createW);
                createBtn.yPosition = 16;
                createBtn.width = createW;
                createBtn.height = 20;
            }
            // Bottom single sleek row: Play (primary), Rename/Edit, Delete, Re-Create, Cancel
            int rowW = Math.min(sw - 16, Math.max(272, Math.round(frameW)));
            int startX = Math.round(frameX + (frameW - rowW) * 0.5f);
            int[] rowIds = {1, 6, 2, 7, 0};
            layoutButtonRowByIds(buttons, rowIds, startX, sh - 28, rowW, 20, 6);
            return;
        }
        float frameW;
        if (cur instanceof GuiSelectWorld) {
            frameW = computeGlassFrameRect(cur, sw, sh)[2];
        } else {
            frameW = Math.min(sw - 14f, Math.max(304f, Math.min(392f, sw * 0.72f)));
        }
        int rowW = Math.min(sw - 16, Math.max(240, Math.round(frameW + 4f)));
        int startX = (sw - rowW) / 2;
        int btnH = 20;
        int rowGap = 5;
        int botPad = 9;
        int row2Y = sh - botPad - btnH;
        int row1Y = row2Y - rowGap - btnH;
        int gap = 6;

        int[] row1Ids = {1, 3}; // Play Selected World, Create New World
        layoutButtonRowByIds(buttons, row1Ids, startX, row1Y, rowW, btnH, gap);

        int[] row2Ids = {6, 2, 7, 0}; // Rename, Delete, Re-Create, Cancel
        layoutButtonRowByIds(buttons, row2Ids, startX, row2Y, rowW, btnH, gap);
    }

    private static GuiButton findButton(List<GuiButton> buttons, int id) {
        for (GuiButton b : buttons) {
            if (b != null && b.id == id) return b;
        }
        return null;
    }

    public static void layoutControlsButtons(List<GuiButton> buttons, int sw, int sh) {
        if (buttons == null || buttons.isEmpty()) return;
        for (GuiButton b : buttons) {
            if (b == null) continue;
            if (b.yPosition <= 30) {
                b.yPosition = 22;
            } else if (b.yPosition < 60) {
                b.yPosition = 45;
            } else if (b.yPosition >= sh - 36) {
                b.yPosition = sh - 26;
            }
        }
    }

    private static void layoutButtonRowByIds(List<GuiButton> buttons, int[] ids, int startX, int y, int totalW, int h, int gap) {
        List<GuiButton> rowBtns = new ArrayList<>(ids.length);
        for (int id : ids) {
            for (GuiButton b : buttons) {
                if (b != null && b.id == id) {
                    rowBtns.add(b);
                    break;
                }
            }
        }
        int n = rowBtns.size();
        if (n == 0) return;
        int avail = Math.max(n * 36, totalW - gap * (n - 1));
        int baseW = avail / n;
        int rem = avail % n;
        int curX = startX;
        for (int i = 0; i < n; i++) {
            GuiButton b = rowBtns.get(i);
            int bw = baseW + (i < rem ? 1 : 0);
            b.xPosition = curX;
            b.yPosition = y;
            b.width = bw;
            b.height = h;
            curX += bw + gap;
        }
    }

    public static boolean renderSlotContainerBackground(int left, int top, int right, int bottom) {
        if (!shouldSkinCurrentScreen()) return false;
        int w = right - left;
        int h = bottom - top;
        if (w <= 0 || h <= 0) return false;

        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen cur = mc != null ? mc.currentScreen : null;
        if (RTConfigTheme.isDarkMonoTheme() && isServerOrWorldScreen(cur)) {
            // Reference design floats translucent row cards directly over the monochrome backdrop without an outer box
            return true;
        }
        float openProg = getScreenOpenProgress();
        double timeSec = (System.currentTimeMillis() % 120000L) / 1000.0;
        final RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();

        final float frameX;
        final float frameY;
        final float frameW;
        final float frameH;
        if (isServerOrWorldScreen(cur)) {
            ScaledResolution sr = new ScaledResolution(mc);
            float[] rect = computeGlassFrameRect(cur, sr.getScaledWidth(), sr.getScaledHeight());
            frameX = rect[0];
            frameY = rect[1];
            frameW = rect[2];
            frameH = rect[3];
        } else if (isControlsScreen(cur)) {
            ScaledResolution sr = new ScaledResolution(mc);
            float[] rect = computeGlassFrameRect(cur, sr.getScaledWidth(), sr.getScaledHeight());
            frameX = rect[0];
            frameY = rect[1];
            frameW = rect[2];
            frameH = rect[3];
        } else {
            frameW = Math.max(40f, w - 8f);
            frameX = left + (w - frameW) * 0.5f;
            frameY = Math.max(4f, top - 1f);
            frameH = Math.max(24f, h + 2f);
        }

        // Layer 2: Real-time dual-pass GLSL Gaussian FBO blur behind the glass container
        int blurTint = prof.lightSurface
                ? 0x60F4F7FC
                : RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF0A0814, prof.primary, 0.14f), 118);
        final boolean blurred = RTConfigShaderPipeline.renderFrostedGlassBackdrop(
                frameX, frameY, frameW, frameH, 14f, 5.5f, blurTint, 0.94f * openProg);

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            RTConfigMenuThemeFX.drawGlassFrameContainer(NanoVGHelper.INSTANCE, vg,
                    frameX, frameY, frameW, frameH, 14f, timeSec, openProg, blurred);
        });
        restoreMinecraftGuiState(false, 0, 0, 0, 0);
        return true;
    }

    public static void renderSlotRowCard(Object slotInstance, int slotIndex, int x, int y, int w, int h,
                                         int mouseX, int mouseY, boolean isSelected) {
        if (!shouldSkinCurrentScreen()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;

        final boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int glX = 0, glY = 0, glW = 0, glH = 0;
        if (wasScissor) {
            SCISSOR_BOX.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, SCISSOR_BOX);
            glX = SCISSOR_BOX.get(0);
            glY = SCISSOR_BOX.get(1);
            glW = SCISSOR_BOX.get(2);
            glH = SCISSOR_BOX.get(3);
            if (glW <= 0 || glH <= 0) return;
        }

        GuiScreen cur = mc.currentScreen;
        final boolean serverOrWorld = isServerOrWorldScreen(cur);
        final boolean controls = isControlsScreen(cur);
        final boolean denseTable = !serverOrWorld && !controls
                && (h < 18 || cur instanceof net.minecraft.client.gui.achievement.GuiStats || cur instanceof GuiSnooper);

        if (denseTable) {
            final float hx = x - 4f;
            final float hy = y;
            final float hw = w + 8f;
            final float hh = Math.max(1f, h);
            final boolean hovered = mouseX >= hx && mouseX <= hx + hw && mouseY >= hy && mouseY <= hy + hh;
            if (!hovered && !isSelected) {
                return;
            }
            final ScaledResolution sr = new ScaledResolution(mc);
            final int sf = Math.max(1, sr.getScaleFactor());
            final float scX = glX / (float) sf;
            final float scW = glW / (float) sf;
            final float scH = glH / (float) sf;
            final float scY = (mc.displayHeight - (glY + glH)) / (float) sf;
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                Scissor sc = wasScissor ? ScissorHelper.INSTANCE.scissor(vg, scX, scY, scW, scH) : null;
                RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
                int fill = RTConfigTheme.withAlpha(prof.primary, isSelected ? 52 : 24);
                NanoVGHelper.INSTANCE.drawRoundedRect(vg, hx, hy, hw, hh, fill, 2.5f);
                if (isSelected) {
                    NanoVGHelper.INSTANCE.drawHollowRoundRect(vg, hx + 0.5f, hy + 0.5f, hw - 1f, hh - 1f,
                            RTConfigTheme.withAlpha(prof.glowCore, 150), 2.5f, 0.8f);
                }
                if (sc != null) ScissorHelper.INSTANCE.resetScissor(vg, sc);
            });
            restoreMinecraftGuiState(wasScissor, glX, glY, glW, glH);
            return;
        }

        final boolean monoDark = RTConfigTheme.isDarkMonoTheme();
        final float cx;
        final float cy;
        final float cw;
        final float ch;
        if (controls) {
            ScaledResolution ctrlSr = new ScaledResolution(mc);
            float[] ctrlRect = computeGlassFrameRect(cur, ctrlSr.getScaledWidth(), ctrlSr.getScaledHeight());
            cx = ctrlRect[0] + 10f;
            cy = y - 0.5f;
            cw = Math.max(200f, ctrlRect[2] - 28f);
            ch = h + 1f;
        } else if (serverOrWorld && monoDark) {
            ScaledResolution mSr = new ScaledResolution(mc);
            float[] mRect = computeGlassFrameRect(cur, mSr.getScaledWidth(), mSr.getScaledHeight());
            cx = mRect[0] + 2f;
            cy = y - 1.0f;
            cw = Math.max(180f, mRect[2] - 4f);
            ch = h + 2.0f;
        } else {
            cx = serverOrWorld ? (x - 11f) : (x - 4f);
            cy = serverOrWorld ? (y - 1.5f) : (y - 0.5f);
            cw = serverOrWorld ? (w + 24f) : (w + 8f);
            ch = serverOrWorld ? (h + 3f) : (h + 2f);
        }
        if (serverOrWorld && isSelected) {
            lastSelectedRowCy = cy + ch * 0.5f;
            lastSelectedRowValid = true;
        }
        final float cardRadius = (serverOrWorld && monoDark) ? 7.5f : (serverOrWorld ? 5.5f : (controls ? 5.5f : 7.0f));
        final boolean hovered = mouseX >= cx && mouseX <= cx + cw && mouseY >= cy && mouseY <= cy + ch;
        final float hoverAnim = RTConfigStudioWidgets.smoothHover("slot_row_" + slotIndex, hovered);

        boolean isFav = false;
        if (serverOrWorld) {
            String favKey = resolveEntryFavoriteKey(cur, slotInstance, slotIndex);
            if (favKey != null) {
                isFav = (cur instanceof GuiMultiplayer)
                        ? RTConfigFavoritesManager.isFavoriteServer(favKey)
                        : RTConfigFavoritesManager.isFavoriteWorld(favKey);
            }
        }
        final boolean favoriteFlag = isFav;

        final ScaledResolution sr = new ScaledResolution(mc);
        final int sf = Math.max(1, sr.getScaleFactor());
        final float scX = glX / (float) sf;
        final float scW = glW / (float) sf;
        final float scH = glH / (float) sf;
        final float scY = (mc.displayHeight - (glY + glH)) / (float) sf;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            Scissor sc = null;
            if (wasScissor) {
                sc = ScissorHelper.INSTANCE.scissor(vg, scX, scY, scW, scH);
            }
            if (controls) {
                RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
                int fill = hovered
                        ? RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.lightSurface ? 0xFFFFFFFF : 0xFF1E2232, prof.primary, 0.16f), prof.lightSurface ? 132 : 96)
                        : RTConfigTheme.withAlpha(prof.lightSurface ? 0xFFFFFFFF : 0xFF151824, prof.lightSurface ? 72 : 52);
                int border = hovered
                        ? RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.25f), Math.round(70f + hoverAnim * 120f))
                        : RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF94A3B8 : 0xFFFFFFFF, prof.lightSurface ? 54 : 26);
                NanoVGHelper.INSTANCE.drawRoundedRect(vg, cx, cy, cw, ch, fill, cardRadius);
                NanoVGHelper.INSTANCE.drawHollowRoundRect(vg, cx + 0.5f, cy + 0.5f, cw - 1f, ch - 1f, border, cardRadius, 0.85f);
            } else {
                RTConfigMenuThemeFX.drawSlotRowGlassCard(NanoVGHelper.INSTANCE, vg,
                        cx, cy, cw, ch, cardRadius, hovered, isSelected, hoverAnim, favoriteFlag);
            }
            if (sc != null) {
                ScissorHelper.INSTANCE.resetScissor(vg, sc);
            }
        });
        restoreMinecraftGuiState(wasScissor, glX, glY, glW, glH);
    }

    public static void renderSlotRowOverlay(Object slotInstance, int slotIndex, int x, int y, int w, int h,
                                            int mouseX, int mouseY) {
        if (!shouldSkinCurrentScreen()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        GuiScreen cur = mc.currentScreen;
        if (!isServerOrWorldScreen(cur)) return;

        final String favKey = resolveEntryFavoriteKey(cur, slotInstance, slotIndex);
        if (favKey == null || favKey.trim().isEmpty()) return;
        final boolean isServer = (cur instanceof GuiMultiplayer);
        final boolean isFav = isServer
                ? RTConfigFavoritesManager.isFavoriteServer(favKey)
                : RTConfigFavoritesManager.isFavoriteWorld(favKey);

        final boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int glX = 0, glY = 0, glW = 0, glH = 0;
        if (wasScissor) {
            SCISSOR_BOX.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, SCISSOR_BOX);
            glX = SCISSOR_BOX.get(0);
            glY = SCISSOR_BOX.get(1);
            glW = SCISSOR_BOX.get(2);
            glH = SCISSOR_BOX.get(3);
            if (glW <= 0 || glH <= 0) return;
        }

        final boolean monoDark = RTConfigTheme.isDarkMonoTheme();
        final ScaledResolution sr = new ScaledResolution(mc);
        final float cx;
        final float cy;
        final float cw;
        final float ch;
        if (monoDark) {
            float[] mRect = computeGlassFrameRect(cur, sr.getScaledWidth(), sr.getScaledHeight());
            cx = mRect[0] + 2f;
            cy = y - 1.0f;
            cw = Math.max(180f, mRect[2] - 4f);
            ch = h + 2.0f;
        } else {
            cx = x - 11f;
            cy = y - 1.5f;
            cw = w + 24f;
            ch = h + 3f;
        }

        final float divX = cx + cw - 22f;
        final float chevCx = cx + cw - 11f;
        final float starCx = monoDark ? (isServer ? (divX - 10f) : (cx + cw - 29f)) : (cx + cw - 12.0f);
        final float starCy = monoDark ? (isServer ? (cy + ch - 9.0f) : (cy + ch * 0.5f)) : (isServer ? (cy + ch - 10.5f) : (cy + ch * 0.5f));

        final int sf = Math.max(1, sr.getScaleFactor());
        final float scX = glX / (float) sf;
        final float scW = glW / (float) sf;
        final float scH = glH / (float) sf;
        final float scY = (mc.displayHeight - (glY + glH)) / (float) sf;

        float hbX0 = starCx - 7.5f;
        float hbY0 = starCy - 7.5f;
        float hbX1 = starCx + 7.5f;
        float hbY1 = starCy + 7.5f;
        if (wasScissor) {
            hbX0 = Math.max(hbX0, scX);
            hbY0 = Math.max(hbY0, scY);
            hbX1 = Math.min(hbX1, scX + scW);
            hbY1 = Math.min(hbY1, scY + scH);
        }
        if (hbX1 - hbX0 >= 4f && hbY1 - hbY0 >= 4f) {
            ACTIVE_STAR_HITBOXES.add(new StarHitbox(cur, favKey, isServer, hbX0, hbY0, hbX1, hbY1));
        }

        final int totalEntries = (cur instanceof IRtFavoriteSortableScreen)
                ? ((IRtFavoriteSortableScreen) cur).rtconfig$getEntryCount()
                : 0;
        final boolean canMoveUp = isServer && slotIndex > 0;
        final boolean canMoveDown = isServer && totalEntries > 0 && slotIndex + 1 < totalEntries;

        final float upCx = monoDark ? chevCx : (starCx - 36.5f);
        final float upCy = monoDark ? (cy + ch * 0.31f) : starCy;
        final float downCx = monoDark ? chevCx : (starCx - 19.0f);
        final float downCy = monoDark ? (cy + ch * 0.69f) : starCy;
        if (canMoveDown) {
            float dX0 = Math.max(wasScissor ? scX : -1e6f, downCx - (monoDark ? 10f : 7.5f));
            float dY0 = Math.max(wasScissor ? scY : -1e6f, downCy - (monoDark ? (ch * 0.22f) : 7.5f));
            float dX1 = Math.min(wasScissor ? scX + scW : 1e6f, downCx + (monoDark ? 10f : 7.5f));
            float dY1 = Math.min(wasScissor ? scY + scH : 1e6f, downCy + (monoDark ? (ch * 0.22f) : 7.5f));
            if (dX1 - dX0 >= 4f && dY1 - dY0 >= 4f) {
                ACTIVE_MOVE_HITBOXES.add(new MoveHitbox(cur, slotIndex, 1, dX0, dY0, dX1, dY1));
            }
        }
        if (canMoveUp) {
            float uX0 = Math.max(wasScissor ? scX : -1e6f, upCx - (monoDark ? 10f : 7.5f));
            float uY0 = Math.max(wasScissor ? scY : -1e6f, upCy - (monoDark ? (ch * 0.22f) : 7.5f));
            float uX1 = Math.min(wasScissor ? scX + scW : 1e6f, upCx + (monoDark ? 10f : 7.5f));
            float uY1 = Math.min(wasScissor ? scY + scH : 1e6f, upCy + (monoDark ? (ch * 0.22f) : 7.5f));
            if (uX1 - uX0 >= 4f && uY1 - uY0 >= 4f) {
                ACTIVE_MOVE_HITBOXES.add(new MoveHitbox(cur, slotIndex, -1, uX0, uY0, uX1, uY1));
            }
        }

        final boolean starHov = (hbX1 > hbX0 && hbY1 > hbY0)
                && mouseX >= hbX0 && mouseX <= hbX1 && mouseY >= hbY0 && mouseY <= hbY1;
        final boolean upHov = canMoveUp && mouseX >= upCx - (monoDark ? 10f : 7.5f) && mouseX <= upCx + (monoDark ? 10f : 7.5f)
                && mouseY >= upCy - (monoDark ? ch * 0.22f : 7.5f) && mouseY <= upCy + (monoDark ? ch * 0.22f : 7.5f);
        final boolean downHov = canMoveDown && mouseX >= downCx - (monoDark ? 10f : 7.5f) && mouseX <= downCx + (monoDark ? 10f : 7.5f)
                && mouseY >= downCy - (monoDark ? ch * 0.22f : 7.5f) && mouseY <= downCy + (monoDark ? ch * 0.22f : 7.5f);
        final boolean rowHov = mouseX >= cx && mouseX <= cx + cw && mouseY >= cy && mouseY <= cy + ch;
        final float starAnim = RTConfigStudioWidgets.smoothHover("slot_star_" + (isServer ? "s_" : "w_") + slotIndex, starHov);

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            Scissor sc = null;
            if (wasScissor) {
                sc = ScissorHelper.INSTANCE.scissor(vg, scX, scY, scW, scH);
            }

            if (monoDark) {
                if (isServer) {
                    // Subtle vertical divider + stacked ^ / v reorder chevrons matching Screenshots #3–#5
                    nvg.drawLine(vg, divX, cy + 5f, divX, cy + ch - 5f, 0.85f, 0x22FFFFFF);
                    int upCol = canMoveUp ? (upHov ? 0xFFFFFFFF : 0xB8FFFFFF) : 0x33FFFFFF;
                    int dnCol = canMoveDown ? (downHov ? 0xFFFFFFFF : 0xB8FFFFFF) : 0x33FFFFFF;
                    nvg.drawSvg(vg, SVGs.CHEVRON_UP, upCx - 5f, upCy - 5f, 10f, 10f, upCol);
                    nvg.drawSvg(vg, SVGs.CHEVRON_DOWN, downCx - 5f, downCy - 5f, 10f, 10f, dnCol);
                } else {
                    // Clean right '>' chevron for Singleplayer world rows matching Screenshot #6
                    nvg.drawSvg(vg, SVGs.CARET_RIGHT, chevCx - 5f, cy + ch * 0.5f - 5f, 10f, 10f, rowHov ? 0xFFFFFFFF : 0xC8FFFFFF);
                }
                // Minimal unobtrusive favorite star (no chunky box unless hovered/favorited)
                if (isFav || rowHov || starHov) {
                    int favCol = isFav ? 0xFFFBBF24 : (starHov ? 0xFFFFFFFF : 0x7AFFFFFF);
                    nvg.drawStar(vg, starCx, starCy, 4.1f + starAnim * 0.45f, 1.82f + starAnim * 0.2f, favCol, true);
                }
            } else {
                if (isServer && (rowHov || upHov || downHov)) {
                    if (canMoveUp) {
                        int mBg = upHov ? RTConfigTheme.accent() : RTConfigTheme.bgInput();
                        int mBr = upHov ? RTConfigTheme.accentLight() : RTConfigTheme.controlBorder();
                        int mCol = upHov ? RTConfigTheme.onAccent(255) : RTConfigTheme.text85();
                        nvg.drawRoundedRect(vg, upCx - 7.5f, starCy - 7.5f, 15f, 15f, mBg, 4.5f);
                        nvg.drawHollowRoundRect(vg, upCx - 7.5f, starCy - 7.5f, 15f, 15f, mBr, 4.5f, 0.9f);
                        nvg.drawTriangle(vg, upCx, starCy - 2.8f, upCx - 3.6f, starCy + 2.4f, upCx + 3.6f, starCy + 2.4f, mCol);
                    }
                    if (canMoveDown) {
                        int mBg = downHov ? RTConfigTheme.accent() : RTConfigTheme.bgInput();
                        int mBr = downHov ? RTConfigTheme.accentLight() : RTConfigTheme.controlBorder();
                        int mCol = downHov ? RTConfigTheme.onAccent(255) : RTConfigTheme.text85();
                        nvg.drawRoundedRect(vg, downCx - 7.5f, starCy - 7.5f, 15f, 15f, mBg, 4.5f);
                        nvg.drawHollowRoundRect(vg, downCx - 7.5f, starCy - 7.5f, 15f, 15f, mBr, 4.5f, 0.9f);
                        nvg.drawTriangle(vg, downCx - 3.6f, starCy - 2.4f, downCx + 3.6f, starCy - 2.4f, downCx, starCy + 2.8f, mCol);
                    }
                }
                int favBg = isFav
                        ? RTConfigTheme.withAlpha(0xFFF59E0B, starHov ? 76 : 46)
                        : (starHov ? RTConfigTheme.controlHover() : RTConfigTheme.bgInput());
                int favBorder = isFav
                        ? RTConfigTheme.withAlpha(0xFFFBBF24, starHov ? 245 : 210)
                        : (starHov ? RTConfigTheme.accentLight() : RTConfigTheme.controlBorder());
                int favCol = isFav ? 0xFFFBBF24 : (starHov ? RTConfigTheme.text100() : RTConfigTheme.text60());
                nvg.drawRoundedRect(vg, starCx - 8.5f, starCy - 7.5f, 17f, 15f, favBg, 4.8f);
                nvg.drawHollowRoundRect(vg, starCx - 8.5f, starCy - 7.5f, 17f, 15f, favBorder, 4.8f, 0.95f);
                if (isFav) {
                    nvg.drawCircle(vg, starCx, starCy, 5.2f + starAnim * 1.2f, RTConfigTheme.withAlpha(0xFFF59E0B, starHov ? 74 : 38));
                }
                nvg.drawStar(vg, starCx, starCy, 4.6f + starAnim * 0.45f, 2.02f + starAnim * 0.2f, favCol, true);
            }

            if (sc != null) {
                ScissorHelper.INSTANCE.resetScissor(vg, sc);
            }
        });
        restoreMinecraftGuiState(wasScissor, glX, glY, glW, glH);
    }

    public static void renderServerIconAccentFrame(int x, int y, int mouseX, int mouseY, boolean isSelected) {
        renderServerEntryExtras(0, x, y, 220, mouseX, mouseY, isSelected, null);
    }

    public static void renderServerEntryExtras(int slotIndex, int x, int y, int listWidth,
                                               int mouseX, int mouseY, boolean isSelected, ServerData serverData) {
        if (!shouldSkinCurrentScreen()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;

        final boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int glX = 0, glY = 0, glW = 0, glH = 0;
        if (wasScissor) {
            SCISSOR_BOX.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, SCISSOR_BOX);
            glX = SCISSOR_BOX.get(0);
            glY = SCISSOR_BOX.get(1);
            glW = SCISSOR_BOX.get(2);
            glH = SCISSOR_BOX.get(3);
            if (glW <= 0 || glH <= 0) return;
        }

        final float ix = x + 1.5f;
        final float iy = y + 1.5f;
        final float isz = 29f;
        final boolean iconHovered = mouseX >= x && mouseX <= x + 32 && mouseY >= y && mouseY <= y + 32;
        final float hoverAnim = RTConfigStudioWidgets.smoothHover("srv_icon_" + x + "_" + y, iconHovered);
        final int totalEntries = (mc.currentScreen instanceof IRtFavoriteSortableScreen)
                ? ((IRtFavoriteSortableScreen) mc.currentScreen).rtconfig$getEntryCount()
                : 0;
        final boolean canMoveUp = slotIndex > 0;
        final boolean canMoveDown = totalEntries <= 0 || slotIndex + 1 < totalEntries;

        final boolean playZoneHov = iconHovered && mouseX >= x + 16;
        final boolean upZoneHov = canMoveUp && iconHovered && mouseX < x + 16 && mouseY < y + 16;
        final boolean downZoneHov = canMoveDown && iconHovered && mouseX < x + 16 && mouseY >= y + 16;

        final ScaledResolution sr = new ScaledResolution(mc);
        final int sf = Math.max(1, sr.getScaleFactor());
        final float scX = glX / (float) sf;
        final float scW = glW / (float) sf;
        final float scH = glH / (float) sf;
        final float scY = (mc.displayHeight - (glY + glH)) / (float) sf;

        // Parse ping & player population cleanly so it stays inside the card right margin
        final boolean hasPingData = serverData != null
                && (serverData.populationInfo != null || serverData.pingToServer != 0L);
        final long pingMs = serverData != null ? serverData.pingToServer : -1L;
        final String popText = (serverData != null && serverData.populationInfo != null)
                ? stripMinecraftFormatting(serverData.populationInfo).trim()
                : "";
        final boolean monoDark = RTConfigTheme.isDarkMonoTheme();
        final float cardRight;
        final float topRowMidY;
        if (monoDark) {
            float[] mRect = computeGlassFrameRect(mc.currentScreen, sr.getScaledWidth(), sr.getScaledHeight());
            cardRight = (mRect[0] + mRect[2] - 2f) - 28f; // cleanly left of ^/v divider zone
            topRowMidY = y + 15.5f;
        } else {
            cardRight = x - 11f + listWidth + 24f - 8f;
            topRowMidY = y + 5.5f;
        }

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
            Scissor sc = null;
            if (wasScissor) {
                sc = ScissorHelper.INSTANCE.scissor(vg, scX, scY, scW, scH);
            }

            // 1. Server Icon Overlay matching vanilla 1.8.9 click zones:
            //    RIGHT half = Play, TOP-LEFT = Move Up, BOTTOM-LEFT = Move Down
            if (iconHovered || hoverAnim > 0.05f || isSelected) {
                float p = iconHovered ? Math.max(0.55f, hoverAnim) : (isSelected ? 0.35f : hoverAnim);
                nvg.drawRoundedRect(vg, ix + 1f, iy + 1f, isz - 2f, isz - 2f,
                        RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF0F172A : 0xFF07050E, Math.round(p * 125f)), 3.2f);

                // Play triangle on RIGHT half (x + 23.5, y + 16)
                int playCol = playZoneHov
                        ? RTConfigTheme.withAlpha(0xFFFFFFFF, 250)
                        : RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 235f));
                float px = x + 23.0f;
                float py = y + 16.0f;
                nvg.drawTriangle(vg, px - 3.2f, py - 4.8f, px - 3.2f, py + 4.8f, px + 4.8f, py, playCol);

                // Move Up chevron at TOP-LEFT (x + 8.5, y + 9.0)
                if (canMoveUp) {
                    int upCol = upZoneHov
                            ? RTConfigTheme.withAlpha(0xFFFFFFFF, 250)
                            : RTConfigTheme.withAlpha(0xFFE2E8F0, Math.round(p * 205f));
                    float ux = x + 8.5f;
                    float uy = y + 9.0f;
                    nvg.drawTriangle(vg, ux, uy - 3.2f, ux - 3.8f, uy + 2.4f, ux + 3.8f, uy + 2.4f, upCol);
                }

                // Move Down chevron at BOTTOM-LEFT (x + 8.5, y + 23.0)
                if (canMoveDown) {
                    int dnCol = downZoneHov
                            ? RTConfigTheme.withAlpha(0xFFFFFFFF, 250)
                            : RTConfigTheme.withAlpha(0xFFE2E8F0, Math.round(p * 205f));
                    float dx = x + 8.5f;
                    float dy = y + 23.0f;
                    nvg.drawTriangle(vg, dx - 3.8f, dy - 2.4f, dx + 3.8f, dy - 2.4f, dx, dy + 3.2f, dnCol);
                }
            }
            int frameBorder = monoDark
                    ? ((iconHovered || isSelected) ? 0x99FFFFFF : 0x26FFFFFF)
                    : ((iconHovered || isSelected)
                        ? RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.4f), 215)
                        : RTConfigTheme.withAlpha(prof.secondary, 120));
            nvg.drawHollowRoundRect(vg, ix, iy, isz, isz, frameBorder, 4.0f, 1.0f);

            // 2. Custom Crisp NanoVG Signal Bars + Latency ms + Non-clipping Player Count
            if (hasPingData) {
                int bars;
                int pingCol;
                String pingLabel;
                if (pingMs < 0L) {
                    bars = 0;
                    pingCol = (pingMs == -2L) ? 0xFF94A3B8 : 0xFFEF4444;
                    pingLabel = (pingMs == -2L) ? "..." : "OFF";
                } else {
                    if (pingMs < 100L) {
                        bars = 5;
                        pingCol = 0xFF4ADE80;
                    } else if (pingMs < 200L) {
                        bars = 4;
                        pingCol = 0xFFA3E635;
                    } else if (pingMs < 350L) {
                        bars = 3;
                        pingCol = 0xFFFACC15;
                    } else if (pingMs < 650L) {
                        bars = 2;
                        pingCol = 0xFFFB923C;
                    } else {
                        bars = 1;
                        pingCol = 0xFFF87171;
                    }
                    pingLabel = pingMs + "ms";
                }

                float msW = nvg.getTextWidth(vg, pingLabel, 8.6f, Fonts.SEMIBOLD);
                float barsW = 14f;
                int emptyBarCol = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF94A3B8 : 0xFF475569, monoDark ? 95 : 130);
                int drawBarCol = (monoDark && pingMs >= 0L) ? 0xFFF8FAFC : pingCol;

                if (monoDark) {
                    // Reference layout: [user icon + count]  [5-bar signal]  [ms]  | ^/v
                    float msX = cardRight - msW - 2f;
                    float barsX = msX - barsW - 7f;
                    float barsBaseY = topRowMidY + 4.5f;
                    nvg.drawText(vg, pingLabel, msX, topRowMidY + 0.5f, (pingMs >= 0L) ? 0xFFEAECEF : pingCol, 8.6f, Fonts.MEDIUM);
                    for (int b = 0; b < 5; b++) {
                        float bh = 2.6f + b * 1.6f;
                        float bx = barsX + b * 2.9f;
                        float by = barsBaseY - bh;
                        nvg.drawRoundedRect(vg, bx, by, 2.0f, bh, b < bars ? drawBarCol : emptyBarCol, 0.8f);
                    }
                    if (!popText.isEmpty()) {
                        float popW = nvg.getTextWidth(vg, popText, 8.8f, Fonts.MEDIUM) + 14f;
                        float popX = barsX - popW - 10f;
                        nvg.drawSvg(vg, SVGs.USERS_02, popX, topRowMidY - 4.4f, 9f, 9f, 0xFFE2E8F0);
                        nvg.drawText(vg, popText, popX + 12f, topRowMidY + 0.5f, 0xFFEAECEF, 8.8f, Fonts.MEDIUM);
                    }
                } else {
                    float barsX = cardRight - barsW;
                    float barsBaseY = topRowMidY + 4.5f;
                    for (int b = 0; b < 5; b++) {
                        float bh = 2.6f + b * 1.6f;
                        float bx = barsX + b * 2.9f;
                        float by = barsBaseY - bh;
                        nvg.drawRoundedRect(vg, bx, by, 2.0f, bh, b < bars ? drawBarCol : emptyBarCol, 0.8f);
                    }
                    float msX = barsX - msW - 6f;
                    nvg.drawText(vg, pingLabel, msX, topRowMidY + 0.5f, pingCol, 8.6f, Fonts.SEMIBOLD);
                    if (!popText.isEmpty()) {
                        float popW = nvg.getTextWidth(vg, popText, 9.0f, Fonts.SEMIBOLD) + 9f;
                        float popX = msX - popW - 5f;
                        int popBg = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFFE2E8F0 : 0xFF0F172A, prof.lightSurface ? 210 : 165);
                        int popBr = RTConfigTheme.withAlpha(prof.secondary, 110);
                        int popTxt = prof.lightSurface ? 0xFF1E293B : 0xFFE2E8F0;
                        nvg.drawRoundedRect(vg, popX, topRowMidY - 5.5f, popW, 12.5f, popBg, 3.8f);
                        nvg.drawHollowRoundRect(vg, popX, topRowMidY - 5.5f, popW, 12.5f, popBr, 3.8f, 0.75f);
                        nvg.drawText(vg, popText, popX + 4.5f, topRowMidY + 0.8f, popTxt, 9.0f, Fonts.SEMIBOLD);
                    }
                }
            }

            if (sc != null) {
                ScissorHelper.INSTANCE.resetScissor(vg, sc);
            }
        });
        restoreMinecraftGuiState(wasScissor, glX, glY, glW, glH);
    }

    private static String stripMinecraftFormatting(String s) {
        if (s == null || s.isEmpty()) return "";
        if (s.indexOf('\u00a7') < 0) return s;
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00a7' && i + 1 < s.length()) {
                i++;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    public static void renderSlotPostOverlay(int screenW, int screenH, int slotTop, int slotBottom,
                                             int scrollBarX, float amountScrolled, int contentHeight,
                                             int itemCount, int mouseX, int mouseY) {
        if (!shouldSkinCurrentScreen()) return;
        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen cur = mc != null ? mc.currentScreen : null;
        final boolean serverOrWorld = isServerOrWorldScreen(cur);
        final boolean controls = isControlsScreen(cur);
        if (!serverOrWorld && !controls) return;

        final float[] sbGeom = computeScrollbarGeometry(slotTop, slotBottom, scrollBarX, amountScrolled, contentHeight);
        if (controls) {
            if (sbGeom != null) {
                NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                    float trackTop = sbGeom[0];
                    float trackH = sbGeom[1];
                    float innerTop = sbGeom[2];
                    float innerH = sbGeom[3];
                    float thumbTop = sbGeom[4];
                    float thumbH = sbGeom[5];
                    float barX = sbGeom[6];
                    boolean hasArrows = sbGeom[7] > 0.5f;
                    boolean inX = mouseX >= barX - 5f && mouseX <= barX + 9f;
                    boolean hovUp = hasArrows && inX && mouseY >= trackTop - 2f && mouseY <= innerTop;
                    boolean hovDown = hasArrows && inX && mouseY >= innerTop + innerH && mouseY <= trackTop + trackH + 2f;
                    boolean hovThumb = inX && mouseY >= innerTop && mouseY <= innerTop + innerH;
                    RTConfigMenuThemeFX.drawGlassScrollbar(NanoVGHelper.INSTANCE, vg, barX, trackTop, trackH, thumbTop, thumbH,
                            hovThumb, hovUp, hovDown);
                });
                restoreMinecraftGuiState(false, 0, 0, 0, 0);
            }
            return;
        }

        float[] rect = computeGlassFrameRect(cur, screenW, screenH);
        final float frameX = rect[0];
        final float frameY = rect[1];
        final float frameW = rect[2];
        final float frameH = rect[3];
        final float openProg = getScreenOpenProgress();
        final double timeSec = (System.currentTimeMillis() % 120000L) / 1000.0;
        final RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();

        final String crownTitle;
        if (cur instanceof GuiMultiplayer) {
            crownTitle = RTConfigI18n.isRussian() ? RTConfigI18n.tr("Play Multiplayer") : I18n.format("multiplayer.title");
        } else {
            crownTitle = RTConfigI18n.isRussian() ? RTConfigI18n.tr("Singleplayer") : I18n.format("selectWorld.title");
        }
        final SVG crownIcon = (cur instanceof GuiMultiplayer) ? SVGs.MENU_EARTH : SVGs.MENU_PLAY;
        final float[] crownBox = new float[4];

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;

            // 1. Sleek Glowing Pill Scrollbar + minimalist up/down arrows inside right border
            if (sbGeom != null) {
                float trackTop = sbGeom[0];
                float trackH = sbGeom[1];
                float innerTop = sbGeom[2];
                float innerH = sbGeom[3];
                float thumbTop = sbGeom[4];
                float thumbH = sbGeom[5];
                float barX = sbGeom[6];
                boolean hasArrows = sbGeom[7] > 0.5f;

                boolean inX = mouseX >= barX - 5f && mouseX <= barX + 9f;
                boolean hovUp = hasArrows && inX && mouseY >= trackTop - 2f && mouseY <= innerTop;
                boolean hovDown = hasArrows && inX && mouseY >= innerTop + innerH && mouseY <= trackTop + trackH + 2f;
                boolean hovThumb = inX && mouseY >= innerTop && mouseY <= innerTop + innerH;
                RTConfigMenuThemeFX.drawGlassScrollbar(nvg, vg, barX, trackTop, trackH, thumbTop, thumbH,
                        hovThumb, hovUp, hovDown);
            }

            // 2. Monochrome Reference Header & In-Game Left Action Dock Pointer OR classic crown capsule
            if (RTConfigTheme.isDarkMonoTheme()) {
                boolean isMp = (cur instanceof GuiMultiplayer);
                boolean ru = RTConfigI18n.isRussian();
                SVG hdrIcon = isMp ? SVGs.USERS_02 : SVGs.MENU_CUBE;
                String hdrTitle = isMp ? (ru ? "Мультиплеер" : "Multiplayer") : (ru ? "Одиночная игра" : "Singleplayer");
                String hdrSub = isMp ? (ru ? "Список серверов" : "Server list") : (ru ? "Выберите мир" : "Select a world");
                float hx = frameX + 2f;
                float hy = 12f;
                nvg.drawSvg(vg, hdrIcon, hx, hy + 2f, 20f, 20f, 0xFFFFFFFF);
                nvg.drawText(vg, hdrTitle, hx + 28f, hy + 7.5f, 0xFFF8FAFC, 12.5f, Fonts.SEMIBOLD);
                nvg.drawText(vg, hdrSub, hx + 28f, hy + 20.5f, 0xFFA6ADB9, 8.6f, Fonts.REGULAR);

                // In-game Multiplayer: triangular pointer from the left floating action dock aimed at the selected row
                if (isMp && mc != null && mc.theWorld != null) {
                    float dockX = frameX - 9.5f;
                    float rawPtrY = lastSelectedRowValid ? lastSelectedRowCy : (frameY + 22f);
                    float ptrY = Math.max(frameY + 12f, Math.min(frameY + frameH - 12f, rawPtrY));
                    nvg.drawTriangle(vg, dockX, ptrY - 4.2f, dockX, ptrY + 4.2f, dockX + 5.8f, ptrY, 0xEEFFFFFF);
                }
            } else {
                // Lower Glass Sub-Capsule (LAN Scan / Local Saves)
                if (cur instanceof GuiMultiplayer) {
                    String lanTxt = RTConfigI18n.tr("Scanning for games on your local network");
                    float boxW = Math.min(frameW - 22f, 248f);
                    float boxH = 26f;
                    float boxY = frameY + frameH - boxH - 7f;
                    RTConfigMenuThemeFX.drawGlassSubCapsule(nvg, vg, frameX + frameW * 0.5f, boxY, boxW, boxH, lanTxt, true, timeSec, openProg);
                } else {
                    String worldsTxt = RTConfigI18n.tr("Local Saves") + ": " + Math.max(0, itemCount);
                    float boxW = Math.min(frameW - 32f, 192f);
                    float boxH = 21f;
                    float boxY = frameY + frameH - boxH - 8f;
                    RTConfigMenuThemeFX.drawGlassSubCapsule(nvg, vg, frameX + frameW * 0.5f, boxY, boxW, boxH, worldsTxt, false, timeSec, openProg);
                }
                RTConfigMenuThemeFX.drawCrownHeaderPill(nvg, vg, frameX, frameY, frameW, crownTitle, crownIcon, timeSec, openProg);
            }

            float textW = nvg.getTextWidth(vg, crownTitle, 10.6f, Fonts.SEMIBOLD);
            float pillW = Math.min(frameW - 32f, Math.max(132f, textW + 10.5f + 6.5f + 34f));
            crownBox[0] = frameX + (frameW - pillW) * 0.5f;
            crownBox[1] = Math.max(4f, frameY - 21f - 5f);
            crownBox[2] = pillW;
            crownBox[3] = 21f;
        });

        restoreMinecraftGuiState(false, 0, 0, 0, 0);
    }

    public static float[] computeScrollbarGeometry(int slotTop, int slotBottom, int scrollBarX,
                                                   float amountScrolled, int contentHeight) {
        int viewH = Math.max(1, slotBottom - slotTop);
        if (contentHeight <= viewH || scrollBarX <= 0) {
            return null;
        }
        float trackTop = slotTop + 2f;
        float trackH = Math.max(12f, viewH - 4f);
        boolean hasArrows = trackH >= 28f;
        float arrowZone = hasArrows ? 10f : 0f;
        float innerTop = trackTop + arrowZone;
        float innerH = Math.max(6f, trackH - arrowZone * 2f);
        float maxScroll = Math.max(1f, contentHeight - viewH);
        float thumbH = Math.max(18f, Math.min(innerH, viewH * innerH / Math.max(1f, contentHeight)));
        float frac = Math.max(0f, Math.min(1f, amountScrolled / maxScroll));
        float thumbTop = innerTop + frac * Math.max(0f, innerH - thumbH);
        return new float[]{trackTop, trackH, innerTop, innerH, thumbTop, thumbH, scrollBarX - 2f, hasArrows ? 1f : 0f};
    }

    public static boolean renderSlotOverlayBar(int width, int startY, int endY) {
        if (!shouldSkinCurrentScreen()) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && (isServerOrWorldScreen(mc.currentScreen) || isControlsScreen(mc.currentScreen))) {
            // Keep backdrop crisp behind protruding top crown pill and bottom 2-row pill buttons
            return true;
        }
        int h = endY - startY;
        if (width <= 0 || h <= 0) return false;

        RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
        int topEdge = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFFE2E8F0 : 0xFF06040C, 90);
        int clear = 0x00000000;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            if (startY <= 2) {
                nvg.drawGradientRect(vg, 0f, startY, width, h, topEdge, clear, NanoVGHelper.GradientDirection.DOWN);
            } else {
                nvg.drawGradientRect(vg, 0f, startY, width, h, clear, topEdge, NanoVGHelper.GradientDirection.DOWN);
            }
        });
        restoreMinecraftGuiState(false, 0, 0, 0, 0);
        return true;
    }

    /**
     * Draws luminous symmetrical `────✦────` title ornaments on Settings / Options / Controls screens
     * matching Reference 4 after vanilla draws the screen title.
     */
    public static void renderScreenPostDecor(GuiScreen screen) {
        if (!shouldSkinScreen(screen)) return;
        if (screen instanceof GuiIngameMenu && RTConfigTheme.isDarkMonoTheme()) {
            long age = System.currentTimeMillis() - lastPauseTooltipMs;
            if (lastPauseTooltipText != null && !lastPauseTooltipText.isEmpty() && age < 140L) {
                final String tipText = lastPauseTooltipText;
                final float tipCx = lastPauseTooltipCx;
                final float tipY = lastPauseTooltipY;
                NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                    RTConfigMenuThemeFX.drawFloatingTooltipPill(NanoVGHelper.INSTANCE, vg, tipCx, tipY, tipText, 1.0f);
                });
                restoreMinecraftGuiState(false, 0, 0, 0, 0);
            }
            return;
        }
        boolean hasCenteredTitle = (screen instanceof GuiOptions)
                || (screen instanceof GuiVideoSettings)
                || (screen instanceof GuiControls)
                || (screen instanceof GuiScreenOptionsSounds)
                || (screen instanceof GuiLanguage)
                || (screen instanceof GuiScreenResourcePacks);
        if (!hasCenteredTitle && !(screen instanceof GuiSnooper)) {
            String cls = screen.getClass().getSimpleName();
            if (!cls.contains("ChatOptions") && !cls.contains("CustomizeSkin") && !cls.contains("Stream")) {
                return;
            }
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        ScaledResolution sr = new ScaledResolution(mc);
        final float sw = Math.max(1f, sr.getScaledWidth());
        final float cx = sw * 0.5f;
        final boolean isControls = (screen instanceof GuiControls);
        final float titleY = isControls ? 11.0f : ((screen instanceof GuiSnooper) ? 12.5f : 19.5f);
        final float lineLen = Math.min(82f, Math.max(24f, sw * 0.11f));
        final double timeSec = (System.currentTimeMillis() % 120000L) / 1000.0;
        final String controlsTitle = isControls
                ? (RTConfigI18n.isRussian() ? RTConfigI18n.tr("Controls") : I18n.format("controls.title"))
                : null;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            float gapHalf = Math.min(108f, Math.max(54f, sw * 0.135f));
            if (isControls && controlsTitle != null && !controlsTitle.isEmpty()) {
                RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
                float titleW = nvg.getTextWidth(vg, controlsTitle, 11.2f, Fonts.SEMIBOLD);
                gapHalf = Math.max(46f, titleW * 0.5f + 16f);
                int titleCol = prof.lightSurface ? 0xFF0F172A : 0xFFF8FAFC;
                nvg.drawCenteredText(vg, controlsTitle, cx, titleY + 0.4f, titleCol, 11.2f, Fonts.SEMIBOLD);
            }
            RTConfigMenuThemeFX.drawTitleDividerOrnaments(nvg, vg, cx, titleY, gapHalf, lineLen, timeSec);
        });
        restoreMinecraftGuiState(false, 0, 0, 0, 0);
    }

    public static boolean renderAnimatedButton(GuiButton button, Minecraft mc, int mouseX, int mouseY,
                                               boolean hovered, boolean isSlider, float sliderFraction) {
        return renderAnimatedButton(button, mc, mouseX, mouseY, hovered, isSlider, sliderFraction, null);
    }

    public static boolean renderAnimatedButton(GuiButton button, Minecraft mc, int mouseX, int mouseY,
                                               boolean hovered, boolean isSlider, float sliderFraction,
                                               String overrideLabel) {
        if (button == null || !button.visible || mc == null) return false;
        if (!shouldSkinCurrentScreen()) return false;

        final boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int glX = 0, glY = 0, glW = 0, glH = 0;
        if (wasScissor) {
            SCISSOR_BOX.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, SCISSOR_BOX);
            glX = SCISSOR_BOX.get(0);
            glY = SCISSOR_BOX.get(1);
            glW = SCISSOR_BOX.get(2);
            glH = SCISSOR_BOX.get(3);
            if (glW <= 0 || glH <= 0) {
                return true;
            }
        }

        long now = System.currentTimeMillis();
        ButtonAnimState st = BUTTON_STATES.get(button);
        if (st == null) {
            st = new ButtonAnimState();
            st.hoverAnim = (button.enabled && hovered) ? 1f : 0f;
            st.lastHoverMs = now;
            st.lastSliderMs = now;
            BUTTON_STATES.put(button, st);
        }
        float dt = Math.min(0.08f, Math.max(0.004f, (now - st.lastHoverMs) / 1000.0f));
        st.lastHoverMs = now;

        float targetHover = (button.enabled && hovered) ? 1f : 0f;
        float hoverLerp = 1.0f - (float) Math.exp(-dt * 38.0);
        float nextHover = st.hoverAnim + (targetHover - st.hoverAnim) * hoverLerp;
        final float hoverAnim = Math.abs(targetHover - nextHover) < 0.008f ? targetHover : nextHover;
        st.hoverAnim = hoverAnim;

        final boolean controlsKeybind = (mc.currentScreen instanceof GuiControls) && wasScissor;
        final float openProg = getScreenOpenProgress();
        final float slideY = wasScissor ? 0f : (1f - openProg) * 7f;
        final float bh = isSlider
                ? button.height
                : (controlsKeybind ? Math.max(16f, Math.min(18f, button.height - 1.5f)) : Math.max(15f, button.height * RTConfigTheme.buttonHeightScale()));
        final float hoverLift = (!isSlider && !wasScissor) ? (-hoverAnim * 0.55f) : 0f;
        final float bx = button.xPosition;
        final float by = (isSlider ? button.yPosition : (button.yPosition + (button.height - bh) * 0.5f)) + slideY + hoverLift;
        final float bw = button.width;
        final float r = controlsKeybind ? Math.min(5.5f, bh * 0.36f) : RTConfigTheme.buttonCornerRadiusPx(bh);

        final float alphaScale = wasScissor ? 1f : Math.max(0.15f, openProg);

        final ScaledResolution sr = new ScaledResolution(mc);
        final int sf = Math.max(1, sr.getScaleFactor());
        final float scX = glX / (float) sf;
        final float scW = glW / (float) sf;
        final float scH = glH / (float) sf;
        final float scY = (mc.displayHeight - (glY + glH)) / (float) sf;

        final String rawText = overrideLabel != null ? overrideLabel : (button.displayString == null ? "" : button.displayString);
        final ParsedLabel parsed = parseMinecraftLabel(rawText);
        final boolean singleBtn = RTConfigTheme.isButtonSingleColor();
        final SVG btnIcon = (isSlider || controlsKeybind) ? null : RTConfigMenuThemeFX.resolveScreenButtonIcon(mc.currentScreen, button, parsed.cleanText);
        final ButtonAnimState animStateRef = st;
        final float sliderDt = Math.min(0.08f, Math.max(0.004f, (now - st.lastSliderMs) / 1000.0f));
        st.lastSliderMs = now;

        final boolean monoPauseIconBtn = (mc.currentScreen instanceof GuiIngameMenu)
                && RTConfigTheme.isDarkMonoTheme()
                && (button.id == 4 || button.id == 5 || button.id == 6 || button.id == 7 || button.id == 9103 || button.id == 0 || button.id == 1);
        if (monoPauseIconBtn && hovered && button.enabled) {
            lastPauseTooltipText = parsed.cleanText;
            lastPauseTooltipCx = bx + bw * 0.5f;
            lastPauseTooltipY = by - 2.0f;
            lastPauseTooltipMs = System.currentTimeMillis();
        }

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
            Scissor sc = null;
            if (wasScissor) {
                sc = ScissorHelper.INSTANCE.scissor(vg, scX, scY, scW, scH);
            }

            if (monoPauseIconBtn) {
                float sqR = Math.min(10f, Math.min(bw, bh) * 0.24f);
                boolean activePrimary = (button.id == 4);
                RTConfigMenuThemeFX.drawGlowingGlassButton(nvg, vg, bx, by, bw, bh, sqR,
                        hoverAnim, alphaScale, button.enabled, activePrimary, false);
                SVG pIcon;
                if (button.id == 9103) pIcon = SVGs.ARROWS_CLOCKWISE_BOLD;
                else if (button.id == 4) pIcon = SVGs.MENU_PLAY;
                else if (button.id == 5) pIcon = SVGs.MENU_PERFORMANCE;
                else if (button.id == 6) pIcon = SVGs.GAUGE_FILL;
                else if (button.id == 7) pIcon = SVGs.MENU_EARTH;
                else if (button.id == 0) pIcon = SVGs.MENU_SETTINGS;
                else pIcon = SVGs.X_CLOSE;
                float iconSz = Math.max(13f, Math.min(20f, Math.min(bw, bh) * 0.44f));
                int icCol = RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alphaScale * (button.enabled ? (hovered || activePrimary ? 255f : 225f) : 130f)));
                nvg.drawSvg(vg, pIcon, bx + (bw - iconSz) * 0.5f, by + (bh - iconSz) * 0.5f, iconSz, iconSz, icCol);
                if (sc != null) ScissorHelper.INSTANCE.resetScissor(vg, sc);
                return;
            }

            if (isSlider) {
                float targetFrac = Math.max(0f, Math.min(1f, sliderFraction));
                boolean draggingNow = button.enabled && Mouse.isButtonDown(0) && hovered;
                float frac;
                if (animStateRef.sliderFrac < 0f || draggingNow) {
                    frac = targetFrac;
                } else {
                    float lerp = 1f - (float) Math.exp(-sliderDt * 45.0);
                    frac = animStateRef.sliderFrac + (targetFrac - animStateRef.sliderFrac) * lerp;
                    if (Math.abs(targetFrac - frac) < 0.0015f) frac = targetFrac;
                }
                animStateRef.sliderFrac = frac;

                if (singleBtn) {
                    int fill = scaleAlpha(RTConfigTheme.buttonFill(false, hovered, false, !button.enabled, false, 0), alphaScale);
                    nvg.drawRoundedRect(vg, bx, by, bw, bh, fill, r);
                    nvg.drawHollowRoundRect(vg, bx + 0.5f, by + 0.5f, bw - 1f, bh - 1f,
                            scaleAlpha(RTConfigTheme.buttonBorder(false, hovered, !button.enabled, false), alphaScale), r, 1.0f);
                } else {
                    RTConfigMenuThemeFX.drawGlowingGlassButton(nvg, vg, bx, by, bw, bh, r,
                            hoverAnim * 0.85f, alphaScale, button.enabled, false, false);
                }

                // Sleek monochrome white slider OR glowing themed bottom-track slider
                boolean monoDarkSlider = RTConfigTheme.isDarkMonoTheme();
                float padX = 11f;
                float trackW = Math.max(14f, bw - padX * 2f);
                float trackH = monoDarkSlider ? 3.8f : 3.2f;
                float trackY = by + bh - (monoDarkSlider ? 5.8f : 5.2f);
                nvg.drawRoundedRect(vg, bx + padX, trackY, trackW, trackH,
                        monoDarkSlider ? 0x30FFFFFF : RTConfigTheme.withAlpha(prof.lightSurface ? 0xFFCBD5E1 : 0xFF000000, 120), trackH * 0.5f);
                if (frac > 0.004f) {
                    float fillW = Math.max(trackH, trackW * frac);
                    if (monoDarkSlider) {
                        nvg.drawRoundedRect(vg, bx + padX, trackY, fillW, trackH, 0xFFF4F6FA, trackH * 0.5f);
                    } else {
                        nvg.drawRoundedRect(vg, bx + padX - 1f, trackY - 1.2f, fillW + 2f, trackH + 2.4f,
                                RTConfigTheme.withAlpha(prof.primary, Math.round(alphaScale * (45f + hoverAnim * 45f))), 2.5f);
                        nvg.drawGradientRoundedRect(vg, bx + padX, trackY, fillW, trackH,
                                RTConfigTheme.withAlpha(prof.primary, Math.round(alphaScale * 245f)),
                                RTConfigTheme.withAlpha(prof.glowCore, Math.round(alphaScale * 255f)),
                                1.6f, NanoVGHelper.GradientDirection.RIGHT);
                    }
                }

                float thumbCx = bx + padX + trackW * frac;
                float thumbCy = trackY + trackH * 0.5f;
                if (button.enabled && !monoDarkSlider) {
                    nvg.drawCircle(vg, thumbCx, thumbCy, 6.8f + hoverAnim * 2.2f,
                            RTConfigTheme.withAlpha(prof.primary, Math.round(alphaScale * (70f + hoverAnim * 75f))));
                    nvg.drawCircle(vg, thumbCx, thumbCy, 4.8f + hoverAnim * 0.9f,
                            RTConfigTheme.withAlpha(prof.glowCore, Math.round(alphaScale * 135f)));
                } else if (button.enabled && monoDarkSlider) {
                    nvg.drawCircle(vg, thumbCx, thumbCy, 5.4f + hoverAnim * 1.4f,
                            RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alphaScale * (38f + hoverAnim * 35f))));
                }
                float knobR = button.enabled ? (monoDarkSlider ? (3.8f + hoverAnim * 0.7f) : (3.4f + hoverAnim * 0.65f)) : 2.8f;
                nvg.drawCircle(vg, thumbCx, thumbCy, knobR,
                        RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alphaScale * (button.enabled ? 255f : 165f))));
            } else if (controlsKeybind) {
                boolean activeListen = rawText.contains("> ") && rawText.contains(" <");
                float kp = activeListen ? 1.0f : hoverAnim;
                int restFill = !button.enabled
                        ? (prof.lightSurface ? 0xDDE2E8F0 : 0xCC16181F)
                        : (prof.lightSurface ? 0xE6F1F5F9 : 0xD815171E);
                int activeFill = activeListen ? RTConfigTheme.withAlpha(prof.primary, 228) : (prof.lightSurface ? 0xFFFFFFFF : 0xE81E212B);
                int fill = button.enabled ? RTConfigTheme.blend(restFill, activeFill, kp) : restFill;
                nvg.drawRoundedRect(vg, bx, by, bw, bh, fill, r);
                int cBorder = button.enabled
                        ? RTConfigTheme.blend(prof.lightSurface ? 0xFFCBD5E1 : 0xFF282C38, prof.primary, kp * (activeListen ? 0.90f : 0.45f))
                        : (prof.lightSurface ? 0x88CBD5E1 : 0x552A2E39);
                nvg.drawHollowRoundRect(vg, bx + 0.5f, by + 0.5f, bw - 1f, bh - 1f, cBorder, r, 1.0f);
            } else {
                if (singleBtn) {
                    int restRaw = RTConfigTheme.buttonFill(false, false, false, !button.enabled, false, 0);
                    int hovRaw = RTConfigTheme.buttonFill(false, true, false, !button.enabled, false, 0);
                    int fill = scaleAlpha(button.enabled ? RTConfigTheme.blend(restRaw, hovRaw, hoverAnim) : restRaw, alphaScale);
                    int borderRest = RTConfigTheme.buttonBorder(false, false, !button.enabled, false);
                    int borderHov = RTConfigTheme.buttonBorder(false, true, !button.enabled, false);
                    int border = scaleAlpha(button.enabled ? RTConfigTheme.blend(borderRest, borderHov, hoverAnim) : borderRest, alphaScale);
                    nvg.drawRoundedRect(vg, bx, by, bw, bh, fill, r);
                    nvg.drawHollowRoundRect(vg, bx + 0.5f, by + 0.5f, bw - 1f, bh - 1f, border, r, 1.0f);
                } else {
                    RTConfigMenuThemeFX.drawGlowingGlassButton(nvg, vg, bx, by, bw, bh, r,
                            hoverAnim, alphaScale, button.enabled, false, false);
                }
            }

            if (!parsed.cleanText.isEmpty()) {
                int defaultTextCol;
                if (singleBtn) {
                    defaultTextCol = scaleAlpha(RTConfigTheme.buttonTextColor(false, hovered && button.enabled, !button.enabled, false), alphaScale);
                } else if (!button.enabled) {
                    defaultTextCol = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF64748B : 0xFF94A3B8, Math.round(alphaScale * 185f));
                } else if (prof.lightSurface) {
                    defaultTextCol = RTConfigTheme.withAlpha(hovered ? 0xFF020617 : 0xFF0F172A, Math.round(alphaScale * 255f));
                } else {
                    defaultTextCol = RTConfigTheme.withAlpha(hovered ? 0xFFFFFFFF : 0xFFF1F5F9, Math.round(alphaScale * 255f));
                }

                int finalCol = parsed.hasCustomColor
                        ? RTConfigTheme.withAlpha(parsed.customRgb, Math.round(alphaScale * (button.enabled ? 255f : 150f)))
                        : defaultTextCol;

                float baseFontSize = controlsKeybind ? 8.6f : (bh <= 18f ? 9.0f : (bh <= 22f ? 9.8f : 10.6f));
                float fontSize = baseFontSize * RTConfigTheme.buttonFontScale();
                float labelBy = isSlider ? (by - 2.0f) : by;
                float labelBh = isSlider ? Math.max(10f, bh - 4.5f) : bh;
                Scissor innerTextSc = ScissorHelper.INSTANCE.scissor(vg, bx + 2f, by + 1f, Math.max(4f, bw - 4f), Math.max(4f, bh - 2f));

                if (btnIcon != null && bw >= 86f) {
                    float iconSz = Math.max(8.5f, Math.min(11.5f, bh * 0.48f));
                    int iconCol = button.enabled
                            ? RTConfigTheme.withAlpha(RTConfigTheme.blend(finalCol, prof.glowCore, hovered ? 0.15f : 0.35f), Math.round(alphaScale * 245f))
                            : finalCol;

                    float rawTextW = nvg.getTextWidth(vg, parsed.cleanText, fontSize, Fonts.SEMIBOLD);
                    float gapIconText = 5f;
                    if (rawTextW + iconSz + gapIconText + 14f <= bw) {
                        float groupW = iconSz + gapIconText + rawTextW;
                        float groupX = bx + (bw - groupW) * 0.5f;
                        nvg.drawSvg(vg, btnIcon, groupX, labelBy + (labelBh - iconSz) * 0.5f, iconSz, iconSz, iconCol);
                        nvg.drawText(vg, parsed.cleanText, groupX + iconSz + gapIconText, labelBy + labelBh * 0.5f + 0.5f, finalCol, fontSize, Fonts.SEMIBOLD);
                    } else {
                        float iconX = bx + 7f;
                        float textLeft = iconX + iconSz + 4.5f;
                        float textBoxW = (bx + bw - 5f) - textLeft;
                        if (textBoxW >= 46f) {
                            nvg.drawSvg(vg, btnIcon, iconX, labelBy + (labelBh - iconSz) * 0.5f, iconSz, iconSz, iconCol);
                            drawWrappedButtonLabel(nvg, vg, parsed.cleanText, textLeft, labelBy, textBoxW, labelBh, finalCol, fontSize);
                        } else {
                            drawWrappedButtonLabel(nvg, vg, parsed.cleanText, bx, labelBy, bw, labelBh, finalCol, fontSize);
                        }
                    }
                } else {
                    drawWrappedButtonLabel(nvg, vg, parsed.cleanText, bx, labelBy, bw, labelBh, finalCol, fontSize);
                }

                ScissorHelper.INSTANCE.resetScissor(vg, innerTextSc);
            }

            if (sc != null) {
                ScissorHelper.INSTANCE.resetScissor(vg, sc);
            }
        });

        restoreMinecraftGuiState(wasScissor, glX, glY, glW, glH);
        return true;
    }

    public static boolean renderForgeCheckBox(GuiButton button, Minecraft mc, int mouseX, int mouseY,
                                              boolean hovered, boolean checked) {
        if (button == null || !button.visible || mc == null) return false;
        if (!shouldSkinCurrentScreen()) return false;

        final boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int glX = 0, glY = 0, glW = 0, glH = 0;
        if (wasScissor) {
            SCISSOR_BOX.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, SCISSOR_BOX);
            glX = SCISSOR_BOX.get(0);
            glY = SCISSOR_BOX.get(1);
            glW = SCISSOR_BOX.get(2);
            glH = SCISSOR_BOX.get(3);
            if (glW <= 0 || glH <= 0) return true;
        }

        final float openProg = getScreenOpenProgress();
        final float bx = button.xPosition;
        final float by = button.yPosition + (button.height - 12f) * 0.5f;
        final String label = parseMinecraftLabel(button.displayString == null ? "" : button.displayString).cleanText;

        final ScaledResolution sr = new ScaledResolution(mc);
        final int sf = Math.max(1, sr.getScaleFactor());
        final float scX = glX / (float) sf;
        final float scW = glW / (float) sf;
        final float scH = glH / (float) sf;
        final float scY = (mc.displayHeight - (glY + glH)) / (float) sf;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
            Scissor sc = wasScissor ? ScissorHelper.INSTANCE.scissor(vg, scX, scY, scW, scH) : null;

            int boxFill = checked
                    ? RTConfigTheme.withAlpha(prof.primary, Math.round(openProg * 230f))
                    : RTConfigTheme.withAlpha(prof.lightSurface ? 0xFFF1F5F9 : 0xFF0F172A, Math.round(openProg * (hovered ? 225f : 185f)));
            int boxBorder = checked
                    ? RTConfigTheme.withAlpha(prof.glowCore, Math.round(openProg * 245f))
                    : RTConfigTheme.withAlpha(hovered ? prof.glowCore : prof.secondary, Math.round(openProg * (hovered ? 220f : 145f)));
            nvg.drawRoundedRect(vg, bx, by, 12f, 12f, boxFill, 3.2f);
            nvg.drawHollowRoundRect(vg, bx + 0.5f, by + 0.5f, 11f, 11f, boxBorder, 3.2f, 1.0f);

            if (checked) {
                int chkCol = RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(openProg * 255f));
                nvg.drawLine(vg, bx + 2.8f, by + 6.2f, bx + 5.1f, by + 8.6f, 1.6f, chkCol);
                nvg.drawLine(vg, bx + 5.1f, by + 8.6f, bx + 9.4f, by + 3.4f, 1.6f, chkCol);
            }

            if (!label.isEmpty()) {
                int txtCol = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF0F172A : 0xFFF1F5F9,
                        Math.round(openProg * (button.enabled ? 255f : 160f)));
                nvg.drawText(vg, label, bx + 16f, by + 6.5f, txtCol, 9.5f, Fonts.SEMIBOLD);
            }

            if (sc != null) ScissorHelper.INSTANCE.resetScissor(vg, sc);
        });
        restoreMinecraftGuiState(wasScissor, glX, glY, glW, glH);
        return true;
    }

    public static void renderTextFieldOutline(int x, int y, int width, int height, boolean focused) {
        if (!shouldSkinCurrentScreen()) return;
        final boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int glX = 0, glY = 0, glW = 0, glH = 0;
        if (wasScissor) {
            SCISSOR_BOX.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, SCISSOR_BOX);
            glX = SCISSOR_BOX.get(0);
            glY = SCISSOR_BOX.get(1);
            glW = SCISSOR_BOX.get(2);
            glH = SCISSOR_BOX.get(3);
            if (glW <= 0 || glH <= 0) return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        final ScaledResolution sr = new ScaledResolution(mc);
        final int sf = Math.max(1, sr.getScaleFactor());
        final float scX = glX / (float) sf;
        final float scW = glW / (float) sf;
        final float scH = glH / (float) sf;
        final float scY = (mc.displayHeight - (glY + glH)) / (float) sf;

        final int border = focused
                ? RTConfigTheme.accent()
                : RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 210);

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            Scissor sc = null;
            if (wasScissor) {
                sc = ScissorHelper.INSTANCE.scissor(vg, scX, scY, scW, scH);
            }
            NanoVGHelper.INSTANCE.drawHollowRoundRect(vg, x - 0.5f, y - 0.5f, width + 1f, height + 1f, border, 3.5f, focused ? 1.5f : 1.15f);
            if (sc != null) {
                ScissorHelper.INSTANCE.resetScissor(vg, sc);
            }
        });

        restoreMinecraftGuiState(wasScissor, glX, glY, glW, glH);
    }

    private static final class ParsedLabel {
        final String cleanText;
        final boolean hasCustomColor;
        final int customRgb;

        ParsedLabel(String cleanText, boolean hasCustomColor, int customRgb) {
            this.cleanText = cleanText;
            this.hasCustomColor = hasCustomColor;
            this.customRgb = customRgb;
        }
    }

    private static ParsedLabel parseMinecraftLabel(String raw) {
        if (raw == null || raw.isEmpty()) return new ParsedLabel("", false, 0xFFFFFFFF);
        if (raw.indexOf('\u00a7') < 0) return new ParsedLabel(raw, false, 0xFFFFFFFF);

        StringBuilder sb = new StringBuilder(raw.length());
        boolean hasColor = false;
        int col = 0xFFFFFFFF;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\u00a7' && i + 1 < raw.length()) {
                char code = Character.toLowerCase(raw.charAt(++i));
                if (code == 'r') {
                    hasColor = false;
                } else {
                    int mcCol = minecraftColorCode(code);
                    if (mcCol != 0) {
                        col = mcCol;
                        hasColor = true;
                    }
                }
            } else {
                sb.append(c);
            }
        }
        return new ParsedLabel(sb.toString(), hasColor, col);
    }

    private static int minecraftColorCode(char code) {
        switch (code) {
            case '0': return 0xFF1A1A1A;
            case '1': return 0xFF3B82F6;
            case '2': return 0xFF22C55E;
            case '3': return 0xFF06B6D4;
            case '4': return 0xFFEF4444;
            case '5': return 0xFFA855F7;
            case '6': return 0xFFF59E0B;
            case '7': return 0xFFB0B0B8;
            case '8': return 0xFF71717A;
            case '9': return 0xFF60A5FA;
            case 'a': return 0xFF4ADE80;
            case 'b': return 0xFF22D3EE;
            case 'c': return 0xFFF87171;
            case 'd': return 0xFFE879F9;
            case 'e': return 0xFFFACC15;
            case 'f': return 0xFFFFFFFF;
            default: return 0;
        }
    }

    private static void drawWrappedButtonLabel(NanoVGHelper nvg, long vg, String text,
                                               float bx, float by, float bw, float bh, int color, float preferredSize) {
        float hPad = bw <= 85f ? 6f : 12f;
        float maxW = Math.max(8f, bw - hPad);
        float centerX = bx + bw * 0.5f;
        float centerY = by + bh * 0.5f + 0.5f;

        if (nvg.getTextWidth(vg, text, preferredSize, Fonts.SEMIBOLD) <= maxW) {
            nvg.drawCenteredText(vg, text, centerX, centerY, color, preferredSize, Fonts.SEMIBOLD);
            return;
        }

        // Try slightly smaller single-line font first so standard option strings stay on one crisp line
        float shrunkSingle = Math.max(7.8f, preferredSize * 0.84f);
        if (nvg.getTextWidth(vg, text, shrunkSingle, Fonts.SEMIBOLD) <= maxW) {
            nvg.drawCenteredText(vg, text, centerX, centerY, color, shrunkSingle, Fonts.SEMIBOLD);
            return;
        }

        // Word-wrap into up to 2 clean centered lines when a button label is long
        if (bh >= 17f) {
            float wrapSize = Math.max(7.2f, Math.min(8.4f, preferredSize * 0.78f));
            List<String> lines = wrapTextLines(nvg, vg, text, maxW, wrapSize, 2);
            if (lines.size() > 1) {
                float lineStep = Math.min(wrapSize + 1.4f, (bh - 3f) / lines.size());
                float startY = centerY - ((lines.size() - 1) * lineStep) * 0.5f;
                for (int i = 0; i < lines.size(); i++) {
                    String ln = fitTextToWidth(nvg, vg, lines.get(i), maxW, wrapSize);
                    nvg.drawCenteredText(vg, ln, centerX, startY + i * lineStep, color, wrapSize, Fonts.SEMIBOLD);
                }
                return;
            }
        }

        String fitted = fitTextToWidth(nvg, vg, text, maxW, shrunkSingle);
        nvg.drawCenteredText(vg, fitted, centerX, centerY, color, shrunkSingle, Fonts.SEMIBOLD);
    }

    private static List<String> wrapTextLines(NanoVGHelper nvg, long vg, String text, float maxW, float size, int maxLines) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        String[] words = text.trim().split("\\s+");
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (w.isEmpty()) continue;
            if (current.length() == 0) {
                current.append(w);
            } else {
                String candidate = current + " " + w;
                if (nvg.getTextWidth(vg, candidate, size, Fonts.SEMIBOLD) <= maxW) {
                    current.append(' ').append(w);
                } else {
                    out.add(current.toString());
                    current.setLength(0);
                    current.append(w);
                    if (out.size() >= maxLines - 1) {
                        for (int j = i + 1; j < words.length; j++) {
                            current.append(' ').append(words[j]);
                        }
                        break;
                    }
                }
            }
        }
        if (current.length() > 0) {
            out.add(current.toString());
        }
        return out;
    }

    private static String fitTextToWidth(NanoVGHelper nvg, long vg, String text, float maxW, float size) {
        if (text.length() <= 3) return text;
        if (nvg.getTextWidth(vg, text, size, Fonts.SEMIBOLD) <= maxW) return text;
        String cut = text;
        while (cut.length() > 3 && nvg.getTextWidth(vg, cut + "...", size, Fonts.SEMIBOLD) > maxW) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }

    private static int scaleAlpha(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int scaled = Math.max(0, Math.min(255, Math.round(a * factor)));
        return (argb & 0x00FFFFFF) | (scaled << 24);
    }

    private static void restoreMinecraftGuiState(boolean wasScissor, int glX, int glY, int glW, int glH) {
        GlStateManager.setActiveTexture(net.minecraft.client.renderer.OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(0);
        GlStateManager.disableBlend();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.disableAlpha();
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.disableLighting();
        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        if (wasScissor) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(glX, glY, glW, glH);
        } else {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }
}
