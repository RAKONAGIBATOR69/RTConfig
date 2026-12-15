package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.TickDelay;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiCrafting;
import net.minecraft.client.gui.inventory.GuiFurnace;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import cc.polyfrost.oneconfig.internal.renderer.RTConfigGifDecoder;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.system.MemoryUtil;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Custom Inventory & Container Theme Renderer for 1.8.9 Forge:
 * - Minimalist, subdued theme-synced panels & slots (no noisy boxes or harsh rims)
 * - Supports custom PNG/JPG/GIF wallpaper inside inventory panels
 * - Non-overlapping, adaptive compact potion effect cards (never clip off-screen or cover slots)
 * - Clean GuiContainerCreative tab plates, scrollbar track/thumb, search capsule, and zero vanilla sprite bleed
 * - Adapts unreadable 0x404040 container labels onto dark or light themes
 * - Renders a sleek RTConfig top brand header with clickable quick-settings gear button
 */
public final class RTConfigInventoryRenderer {

    private static final int PRESET_RTCONFIG = 0;
    private static final int PRESET_LIQUID_GLASS = 1;
    private static final int PRESET_FROSTED_GLASS = 2;
    private static final int PRESET_OBSIDIAN = 3;
    private static final int PRESET_NEON = 4;
    private static final int PRESET_TRANSPARENT = 5;
    private static final int PRESET_VANILLA = 6;
    private static final int PRESET_FULL_RGB = 7;

    private static final int SLOT_MODERN_DARK = 0;
    private static final int SLOT_FROSTED_ROUNDED = 1;
    private static final int SLOT_ACCENT_OUTLINE = 2;
    private static final int SLOT_MINIMAL_GRID = 3;
    private static final int SLOT_VANILLA = 4;

    private static final ResourceLocation INVENTORY_TEXTURE = new ResourceLocation("textures/gui/container/inventory.png");

    private static boolean foregroundPass = false;
    private static GuiContainer activeFrameContainer = null;

    // Cached clickable bounds (in MC ScaledResolution coordinates) for the top RTConfig brand bar
    private static GuiContainer lastHeaderGui = null;
    private static float lastHeaderX = -1f;
    private static float lastHeaderY = -1f;
    private static float lastHeaderW = 0f;
    private static float lastHeaderH = 0f;
    private static long lastHeaderFrameMs = 0L;

    // Smooth slot hover tracking
    private static GuiContainer lastHoverGui = null;
    private static float smoothSlotX = -1f;
    private static float smoothSlotY = -1f;
    private static long lastHoverStepMs = 0L;

    // Smooth player preview hover spin state (used by GuiInventoryMixin)
    private static boolean playerPreviewHovered = false;
    private static float playerHoverSpinDeg = 0f;
    private static float playerHoverTargetDeg = 0f;
    private static long lastPlayerSpinMs = 0L;
    private static final FloatBuffer SOFT_AMBIENT_BUF = BufferUtils.createFloatBuffer(4);

    // Managed OpenGL texture state for Inventory Custom Wallpaper (avoids NanoVG dynamic NPOT issues)
    private static String invBgPath = null;
    private static volatile RTConfigGifDecoder.DecodedMedia invBgMedia = null;
    private static volatile boolean invBgLoading = false;
    private static long invBgLastRetryMs = 0L;
    private static int invBgTexId = 0;
    private static int invBgTexW = 0;
    private static int invBgTexH = 0;
    private static int invBgFrameIdx = 0;
    private static long invBgLastFrameMs = 0L;
    private static final List<Integer> invBgPendingDeletes = new ArrayList<>();

    private RTConfigInventoryRenderer() {
    }

    public static synchronized void invalidateCustomBackground() {
        invBgPath = null;
        invBgMedia = null;
        invBgLoading = false;
        invBgLastRetryMs = 0L;
        invBgFrameIdx = 0;
        invBgLastFrameMs = 0L;
        if (invBgTexId != 0) {
            invBgPendingDeletes.add(invBgTexId);
            invBgTexId = 0;
            invBgTexW = 0;
            invBgTexH = 0;
        }
    }

    private static void flushPendingInvBgTextures() {
        List<Integer> toDel = null;
        synchronized (RTConfigInventoryRenderer.class) {
            if (!invBgPendingDeletes.isEmpty()) {
                toDel = new ArrayList<>(invBgPendingDeletes);
                invBgPendingDeletes.clear();
            }
        }
        if (toDel != null) {
            for (Integer id : toDel) {
                if (id != null && id != 0) {
                    try {
                        GL11.glDeleteTextures(id);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
    }

    private static void uploadInvBgFrame(RTConfigGifDecoder.DecodedFrame frame) {
        if (frame == null || frame.width <= 0 || frame.height <= 0 || frame.argbPixels == null) return;
        ByteBuffer rgbaBuf = null;
        int prevAlign = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int prevRow = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int prevSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int prevSkipPx = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        int prevPbo = RTConfigShaderCompat.unbindPixelUnpackBufferSafe();
        try {
            rgbaBuf = frame.toRgbaDirectBuffer();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(0);

            boolean recreate = (invBgTexId == 0 || !GL11.glIsTexture(invBgTexId)
                    || invBgTexW != frame.width || invBgTexH != frame.height);
            if (recreate) {
                if (invBgTexId != 0) {
                    try {
                        GL11.glDeleteTextures(invBgTexId);
                    } catch (Throwable ignored) {
                    }
                }
                invBgTexId = GL11.glGenTextures();
                invBgTexW = frame.width;
                invBgTexH = frame.height;
            }
            GlStateManager.bindTexture(invBgTexId);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, invBgTexId);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);

            if (recreate) {
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, frame.width, frame.height, 0,
                        GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgbaBuf);
            } else {
                GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, frame.width, frame.height,
                        GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgbaBuf);
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            GlStateManager.bindTexture(0);
        } catch (Throwable ignored) {
            invBgTexId = 0;
        } finally {
            RTConfigShaderCompat.restorePixelUnpackBufferSafe(prevPbo);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, prevAlign);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, prevRow);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, prevSkipRows);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, prevSkipPx);
            if (rgbaBuf != null) {
                try {
                    MemoryUtil.memFree(rgbaBuf);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static boolean drawCustomInventoryImage(String rawPath, float x, float y, float w, float h, float radius, float alpha) {
        flushPendingInvBgTextures();
        String path = RTConfigAssetBridgeImpl.sanitizePickedPath(rawPath);
        if (path.isEmpty()) return false;

        if (!path.equals(invBgPath)) {
            invalidateCustomBackground();
            flushPendingInvBgTextures();
            invBgPath = path;
        }
        long nowMs = System.currentTimeMillis();
        if (invBgMedia == null && !invBgLoading && (invBgLastRetryMs == 0L || nowMs - invBgLastRetryMs > 2500L)) {
            invBgLoading = true;
            invBgLastRetryMs = nowMs;
            final String targetPath = path;
            Thread loader = new Thread(() -> {
                try {
                    File f = new File(targetPath);
                    if (f.isFile()) {
                        int maxDim = f.getName().toLowerCase(Locale.ENGLISH).endsWith(".gif") ? 640 : 1024;
                        RTConfigGifDecoder.DecodedMedia media = RTConfigGifDecoder.decodeFile(f, maxDim);
                        if (media != null && !media.frames.isEmpty()) {
                            synchronized (RTConfigInventoryRenderer.class) {
                                if (targetPath.equals(invBgPath)) {
                                    invBgMedia = media;
                                    invBgLastFrameMs = System.currentTimeMillis();
                                }
                            }
                        }
                    }
                } catch (Throwable ignored) {
                } finally {
                    synchronized (RTConfigInventoryRenderer.class) {
                        if (targetPath.equals(invBgPath)) {
                            invBgLoading = false;
                        }
                    }
                }
            }, "RTConfig-InvBg-Loader");
            loader.setDaemon(true);
            loader.start();
        }

        if (invBgMedia != null && !invBgMedia.frames.isEmpty() && (invBgTexId == 0 || !GL11.glIsTexture(invBgTexId))) {
            int idx = Math.max(0, Math.min(invBgFrameIdx, invBgMedia.frames.size() - 1));
            uploadInvBgFrame(invBgMedia.frames.get(idx));
            invBgLastFrameMs = nowMs;
        }
        if (invBgMedia == null || invBgTexId == 0) {
            return false;
        }
        if (invBgMedia.animated && invBgMedia.frames.size() > 1) {
            RTConfigGifDecoder.DecodedFrame cur = invBgMedia.frames.get(invBgFrameIdx);
            if (nowMs - invBgLastFrameMs >= cur.delayMs) {
                invBgLastFrameMs = nowMs;
                invBgFrameIdx = (invBgFrameIdx + 1) % invBgMedia.frames.size();
                uploadInvBgFrame(invBgMedia.frames.get(invBgFrameIdx));
            }
        }

        float imgAspect = (float) invBgMedia.width / Math.max(1f, invBgMedia.height);
        float boxAspect = w / Math.max(1f, h);
        float u0 = 0f, v0 = 0f, u1 = 1f, v1 = 1f;
        if (imgAspect > boxAspect) {
            float crop = (1f - (boxAspect / imgAspect)) * 0.5f;
            u0 = crop;
            u1 = 1f - crop;
        } else {
            float crop = (1f - (imgAspect / boxAspect)) * 0.5f;
            v0 = crop;
            v1 = 1f - crop;
        }
        RTConfigShaderPipeline.renderTexturedRoundedRect(invBgTexId, x, y, w, h, radius, u0, v0, u1, v1, alpha);
        return true;
    }

    public static boolean isActiveFor(GuiContainer gui) {
        if (gui == null) return false;
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.inventoryStyleEnabled) return false;
        if (RTConfigVisualsConfig.inventoryScope == 0) {
            return gui instanceof GuiInventory || gui instanceof GuiContainerCreative;
        }
        return true;
    }

    public static boolean isBrandHeaderActiveFor(GuiContainer gui) {
        if (gui == null) return false;
        RTConfigVisualsConfig.getInstance();
        if (!RTConfigVisualsConfig.inventoryBrandHeader) return false;
        if (RTConfigVisualsConfig.inventoryScope == 0) {
            return gui instanceof GuiInventory || gui instanceof GuiContainerCreative;
        }
        return true;
    }

    public static void beginContainerFrame(GuiContainer gui) {
        activeFrameContainer = gui;
        foregroundPass = false;
        if (gui != lastHoverGui) {
            lastHoverGui = gui;
            smoothSlotX = -1f;
            smoothSlotY = -1f;
            playerPreviewHovered = false;
            playerHoverSpinDeg = 0f;
        }
    }

    public static void endContainerFrame(GuiContainer gui) {
        foregroundPass = false;
        if (activeFrameContainer == gui) {
            activeFrameContainer = null;
        }
    }

    public static void setForegroundPass(boolean active) {
        foregroundPass = active;
    }

    /**
     * Prevents vanilla InventoryEffectRenderer from shifting guiLeft awkwardly or clipping potion cards off-screen.
     */
    public static void adjustPotionGuiLeft(GuiContainer gui, boolean hasActiveEffects) {
        if (gui == null || !hasActiveEffects || !isActiveFor(gui)) return;
        if (RTConfigVisualsConfig.inventoryStylePreset == PRESET_VANILLA) return;
        if (!(gui instanceof IRtGuiContainerAccess)) return;

        IRtGuiContainerAccess acc = (IRtGuiContainerAccess) gui;
        int winW = gui.width;
        int xSize = acc.rtconfig$getXSize();
        int centeredLeft = Math.max(4, (winW - xSize) / 2);

        // Compact potion card needs ~96-106px + 6px gap + 4px screen margin = ~112px on the left
        int requiredLeft = 112;
        if (centeredLeft >= requiredLeft) {
            // Keep inventory centered when there is plenty of space on the left
            acc.rtconfig$setGuiLeft(centeredLeft);
        } else if (winW >= xSize + 94) {
            // Shift just enough to clear left cards without pushing past the right screen margin
            int maxSafeLeft = Math.max(centeredLeft, winW - xSize - 4);
            acc.rtconfig$setGuiLeft(Math.min(requiredLeft, maxSafeLeft));
        } else {
            acc.rtconfig$setGuiLeft(centeredLeft);
        }
    }

    /**
     * Renders minimalist compact active potion cards positioned without overlapping slots or going off-screen.
     */
    public static boolean renderActivePotionCards(GuiContainer gui) {
        if (gui == null || !isActiveFor(gui)) return false;
        int preset = RTConfigVisualsConfig.inventoryStylePreset;
        if (preset == PRESET_VANILLA) return false;
        if (!(gui instanceof IRtGuiContainerAccess)) return false;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return false;

        Collection<PotionEffect> rawEffects = mc.thePlayer.getActivePotionEffects();
        if (rawEffects == null || rawEffects.isEmpty()) return true;

        List<PotionEffect> visible = new ArrayList<>();
        for (PotionEffect effect : rawEffects) {
            if (effect == null) continue;
            int id = effect.getPotionID();
            if (id < 0 || id >= Potion.potionTypes.length) continue;
            Potion potion = Potion.potionTypes[id];
            if (potion == null || !potion.shouldRender(effect)) continue;
            visible.add(effect);
        }
        if (visible.isEmpty()) return true;

        IRtGuiContainerAccess acc = (IRtGuiContainerAccess) gui;
        int gx = acc.rtconfig$getGuiLeft();
        int gy = acc.rtconfig$getGuiTop();
        int gw = acc.rtconfig$getXSize();
        int gh = acc.rtconfig$getYSize();

        int winW = Math.max(1, gui.width);
        int winH = Math.max(1, gui.height);

        int availLeft = gx - 10;
        int availRight = winW - (gx + gw) - 10;

        final boolean compactChip;
        final float cardW;
        final float cardX;
        final boolean horizontalStrip;

        if (availLeft >= 82) {
            compactChip = false;
            cardW = Math.min(108f, Math.max(82f, availLeft));
            cardX = Math.max(4f, gx - cardW - 6f);
            horizontalStrip = false;
        } else if (availRight >= 82) {
            compactChip = false;
            cardW = Math.min(108f, Math.max(82f, availRight));
            cardX = Math.min(winW - cardW - 4f, gx + gw + 6f);
            horizontalStrip = false;
        } else if (availLeft >= 50) {
            compactChip = true;
            cardW = Math.min(62f, availLeft);
            cardX = Math.max(3f, gx - cardW - 5f);
            horizontalStrip = false;
        } else if (availRight >= 50) {
            compactChip = true;
            cardW = Math.min(62f, availRight);
            cardX = Math.min(winW - cardW - 3f, gx + gw + 5f);
            horizontalStrip = false;
        } else {
            compactChip = true;
            cardW = 54f;
            cardX = Math.max(4f, gx);
            horizontalStrip = true;
        }

        final float cardH = 22f;
        final float gap = 3f;
        final float startY;
        final float stepY;
        if (horizontalStrip) {
            startY = Math.max(4f, gy - cardH - 6f);
            stepY = 0f;
        } else {
            startY = Math.max(4f, gy);
            float maxSpan = Math.max(96f, Math.min(Math.max(gh, 166), winH - startY - 6f));
            stepY = visible.size() <= 1
                    ? 0f
                    : Math.min(cardH + gap, Math.max(17f, (maxSpan - cardH) / (visible.size() - 1)));
        }

        final int accent = getEffectiveAccent(preset);
        final float alphaPct = Math.max(0.25f, Math.min(1f, RTConfigVisualsConfig.inventoryOpacity / 100f));
        final float r = Math.min(6f, Math.max(3f, RTConfigVisualsConfig.inventoryCornerRadius * 0.6f));
        final int bgTop = preset == PRESET_TRANSPARENT ? 0x6209080C : resolvePanelTopColor(preset, accent, alphaPct);
        final int bgBot = preset == PRESET_TRANSPARENT ? 0x5209080C : resolvePanelBottomColor(preset, accent, alphaPct);
        final int border = preset == PRESET_TRANSPARENT ? 0x20FFFFFF : resolvePanelBorderColor(preset, accent, alphaPct);
        final boolean darkPanel = preset == PRESET_TRANSPARENT || isDarkPanel(preset, bgTop);
        final int titleCol = darkPanel ? 0xFFEAE5EE : RTConfigTheme.text100();
        final int timeCol = darkPanel ? 0xFFA49DAE : RTConfigTheme.text65();

        final float[] cardXs = new float[visible.size()];
        final float[] cardYs = new float[visible.size()];
        for (int i = 0; i < visible.size(); i++) {
            if (horizontalStrip) {
                float cx = cardX + i * (cardW + 4f);
                if (cx + cardW > winW - 4f) {
                    cx = -1000f;
                }
                cardXs[i] = cx;
                cardYs[i] = startY;
            } else {
                cardXs[i] = cardX;
                cardYs[i] = startY + i * stepY;
            }
        }

        final int prevTex = captureBoundTexture2D();
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            for (int i = 0; i < visible.size(); i++) {
                float cx = cardXs[i];
                float cy = cardYs[i];
                if (cx < 0f) continue;

                PotionEffect effect = visible.get(i);
                Potion potion = Potion.potionTypes[effect.getPotionID()];
                int potCol = RTConfigTheme.blend(0xFF000000 | (potion.getLiquidColor() & 0x00FFFFFF), darkPanel ? 0xFFEAE5EE : 0xFF2B2430, 0.28f);

                nvg.drawGradientRoundedRect(vg, cx, cy, cardW, cardH, bgTop, bgBot, r, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, cx, cy, cardW, cardH, border, r, 0.8f);
                nvg.drawRoundedRect(vg, cx + 2.5f, cy + 5f, 1.5f, cardH - 10f, RTConfigTheme.withAlpha(potCol, 185), 0.75f);

                if (potion.shouldRenderInvText(effect)) {
                    String duration = effect.getIsPotionDurationMax() ? "**:**" : Potion.getDurationString(effect);
                    float textLeft = cx + 24f;
                    float maxTextW = Math.max(12f, cardW - 28f);

                    if (compactChip) {
                        nvg.drawText(vg, duration, textLeft, cy + cardH * 0.5f + 0.5f, titleCol, 8.2f, Fonts.MEDIUM);
                    } else {
                        String rawName = I18n.format(potion.getName());
                        String amp = romanAmplifier(effect.getAmplifier());
                        String label = amp.isEmpty() ? rawName : (rawName + " " + amp);
                        label = fitText(nvg, vg, label, maxTextW, 8.3f, Fonts.MEDIUM);
                        nvg.drawText(vg, label, textLeft, cy + 7.2f, titleCol, 8.3f, Fonts.MEDIUM);
                        nvg.drawText(vg, duration, textLeft, cy + 15.6f, timeCol, 7.6f, Fonts.REGULAR);
                    }
                }
            }
        });

        // Draw crisp 14x14 status icons (or custom mod effect icons) cleanly over the card left slot
        restoreMinecraftGuiState(prevTex);
        for (int i = 0; i < visible.size(); i++) {
            float cx = cardXs[i];
            float cy = cardYs[i];
            if (cx < 0f) continue;

            PotionEffect effect = visible.get(i);
            Potion potion = Potion.potionTypes[effect.getPotionID()];
            int ix = Math.round(cx + 6f);
            int iy = Math.round(cy + 4f);

            if (potion.hasStatusIcon()) {
                int iconIndex = potion.getStatusIconIndex();
                mc.getTextureManager().bindTexture(INVENTORY_TEXTURE);
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                Gui.drawScaledCustomSizeModalRect(
                        ix, iy,
                        (iconIndex % 8) * 18,
                        198 + (iconIndex / 8) * 18,
                        18, 18,
                        14, 14,
                        256.0F, 256.0F
                );
            } else {
                try {
                    potion.renderInventoryEffect(Math.round(cx), Math.round(cy), effect, mc);
                } catch (Throwable ignored) {
                }
            }
        }
        restoreMinecraftGuiState(prevTex);
        return true;
    }

    private static String romanAmplifier(int amplifier) {
        if (amplifier <= 0) return "";
        switch (amplifier) {
            case 1:
                return "II";
            case 2:
                return "III";
            case 3:
                return "IV";
            case 4:
                return "V";
            default:
                return String.valueOf(amplifier + 1);
        }
    }

    private static String fitText(NanoVGHelper nvg, long vg, String text, float maxW, float size, cc.polyfrost.oneconfig.renderer.font.Font font) {
        if (text == null || text.isEmpty()) return "";
        if (nvg.getTextWidth(vg, text, size, font) <= maxW) return text;
        int len = text.length();
        while (len > 1 && nvg.getTextWidth(vg, text.substring(0, len) + "..", size, font) > maxW) {
            len--;
        }
        return text.substring(0, Math.max(1, len)) + "..";
    }

    /**
     * Replaces vanilla GuiScreen.drawDefaultBackground() on styled containers with a smooth themed backdrop.
     *
     * @return true to cancel vanilla drawDefaultBackground()
     */
    public static boolean renderScreenBackdrop(GuiContainer gui) {
        if (!isActiveFor(gui)) return false;
        int preset = RTConfigVisualsConfig.inventoryStylePreset;
        boolean doDim = RTConfigVisualsConfig.inventoryDarkenBackground
                && RTConfigVisualsConfig.inventoryBackgroundDim > 0
                && preset != PRESET_TRANSPARENT;
        boolean doParticles = RTConfigVisualsConfig.inventoryParticlesEnabled;
        if (!doDim && !doParticles) {
            return true;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return false;
        ScaledResolution sr = new ScaledResolution(mc);
        float w = sr.getScaledWidth();
        float h = sr.getScaledHeight();

        float dimFactor = Math.max(0f, Math.min(0.92f, RTConfigVisualsConfig.inventoryBackgroundDim / 100f));
        int baseBg = preset == PRESET_RTCONFIG
                ? RTConfigTheme.bgMain()
                : 0xFF0A080C;
        if (RTConfigTheme.luminance(baseBg) > 0.5f) {
            baseBg = 0xFF141016;
        }
        int accent = getEffectiveAccent(preset);
        int topCol = RTConfigTheme.withAlpha(baseBg, Math.round(dimFactor * 225f));
        int botCol = RTConfigTheme.withAlpha(RTConfigTheme.blend(baseBg, accent, 0.06f), Math.round(dimFactor * 245f));

        final int prevTex = captureBoundTexture2D();
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            if (doDim) {
                nvg.drawGradientRoundedRect(vg, 0f, 0f, w, h, topCol, botCol, 0f, NanoVGHelper.GradientDirection.DOWN);
            }
            if (doParticles) {
                RTConfigMenuThemeFX.renderAmbientParticles(nvg, vg, w, h, 0.55f,
                        RTConfigVisualsConfig.inventoryParticleStyle, 24, 0.72f);
            }
        });
        restoreMinecraftGuiState(prevTex);
        return true;
    }

    /**
     * Intercepts vanilla Gui.drawTexturedModalRect(x, y, texX, texY, w, h) calls made while rendering a styled GuiContainer.
     *
     * @return true if this method handled rendering and the vanilla texture draw should be cancelled
     */
    public static boolean handleDrawTexturedModalRect(Gui self, int x, int y, int texX, int texY, int w, int h) {
        if (!(self instanceof GuiContainer)) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.currentScreen != self) return false;

        GuiContainer gui = (GuiContainer) self;
        if (!isActiveFor(gui)) return false;

        // Fallback interception for vanilla 140x32 potion card sprite if drawn by a subclass
        if (texX == 0 && texY == 166 && w == 140 && h == 32 && RTConfigVisualsConfig.inventoryStylePreset != PRESET_VANILLA) {
            drawStyledPotionCardFallback(x, y, w, h);
            return true;
        }

        if (RTConfigVisualsConfig.inventoryStylePreset == PRESET_VANILLA) {
            return false;
        }

        if (!(gui instanceof IRtGuiContainerAccess)) return false;
        IRtGuiContainerAccess acc = (IRtGuiContainerAccess) gui;
        int guiLeft = acc.rtconfig$getGuiLeft();
        int guiTop = acc.rtconfig$getGuiTop();
        int xSize = acc.rtconfig$getXSize();
        int ySize = acc.rtconfig$getYSize();

        // GuiContainerCreative tabs (28x32 plates at texX in 0..140 step 28, texY in {0, 32, 64, 96})
        if (gui instanceof GuiContainerCreative
                && w == 28 && h == 32
                && texX >= 0 && texX <= 140 && (texX % 28) == 0
                && (texY == 0 || texY == 32 || texY == 64 || texY == 96)) {
            drawStyledCreativeTabPlate(x, y, texY, guiTop, ySize);
            return true;
        }

        // GuiContainerCreative scrollbar thumb (12x15 at texY=0, texX=232 or 244)
        if (gui instanceof GuiContainerCreative && w == 12 && h == 15 && texY == 0 && (texX == 232 || texX == 244)) {
            drawStyledCreativeScrollbarThumb(x, y, texX == 232);
            return true;
        }

        // GuiFurnace fuel flame & smelting arrow progress overlays
        if (gui instanceof GuiFurnace) {
            if (texX == 176 && texY >= 0 && texY <= 13 && w == 14 && h >= 1 && h <= 14) {
                drawStyledFurnaceFlame(x, y, w, h, guiLeft, guiTop);
                return true;
            }
            if (texX == 176 && texY == 14 && h == 16 && w >= 1 && w <= 24) {
                drawStyledFurnaceArrow(x, y, w, guiLeft, guiTop);
                return true;
            }
        }

        // GuiChest draws its bottom half separately at texX=0, texY=126, w=xSize, h=96 -> skip because main draw covers full ySize
        if (gui instanceof GuiChest && x == guiLeft && texX == 0 && texY == 126 && w == xSize && h == 96) {
            return true;
        }

        // Main panel draw (all standard 1.8.9 containers call drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ...))
        if (x == guiLeft && y == guiTop && texX == 0 && texY == 0 && w == xSize) {
            drawStyledContainerPanel(gui, guiLeft, guiTop, xSize, ySize, acc.rtconfig$getInventorySlots());
            return true;
        }

        return false;
    }

    private static void drawStyledPotionCardFallback(int x, int y, int w, int h) {
        int preset = RTConfigVisualsConfig.inventoryStylePreset;
        if (preset == PRESET_TRANSPARENT) {
            return;
        }
        int accent = getEffectiveAccent(preset);
        float alphaPct = Math.max(0.25f, Math.min(1f, RTConfigVisualsConfig.inventoryOpacity / 100f));
        float r = Math.min(6f, Math.max(3f, RTConfigVisualsConfig.inventoryCornerRadius * 0.6f));
        int bgTop = resolvePanelTopColor(preset, accent, alphaPct);
        int bgBot = resolvePanelBottomColor(preset, accent, alphaPct);
        int border = resolvePanelBorderColor(preset, accent, alphaPct);

        float drawW = Math.min(w, 108f);
        if (activeFrameContainer instanceof IRtGuiContainerAccess) {
            int guiLeft = ((IRtGuiContainerAccess) activeFrameContainer).rtconfig$getGuiLeft();
            if (x < guiLeft) {
                drawW = Math.max(82f, Math.min(drawW, (guiLeft - 6f) - x));
            }
        }
        final float finalW = drawW;

        final int prevTex = captureBoundTexture2D();
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawGradientRoundedRect(vg, x, y, finalW, h, bgTop, bgBot, r, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawHollowRoundRect(vg, x, y, finalW, h, border, r, 0.8f);
        });
        restoreMinecraftGuiState(prevTex);
    }

    private static void drawStyledCreativeTabPlate(int x, int y, int texY, int guiTop, int ySize) {
        int preset = RTConfigVisualsConfig.inventoryStylePreset;
        boolean topRow = (texY == 0 || texY == 32);
        boolean selected = (texY == 32 || texY == 96);

        if (preset == PRESET_TRANSPARENT) {
            if (!selected) return;
            final int prevTex = captureBoundTexture2D();
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                float px = x + 2f;
                float pw = 24f;
                float py = topRow ? y + 1f : guiTop + ySize;
                float ph = 26f;
                NanoVGHelper.INSTANCE.drawHollowRoundRect(vg, px, py, pw, ph, 0x30FFFFFF, 5f, 0.8f);
            });
            restoreMinecraftGuiState(prevTex);
            return;
        }

        int accent = getEffectiveAccent(preset);
        float alphaPct = Math.max(0.25f, Math.min(1f, RTConfigVisualsConfig.inventoryOpacity / 100f));
        int bgTop = resolvePanelTopColor(preset, accent, alphaPct);
        int bgBot = resolvePanelBottomColor(preset, accent, alphaPct);
        int borderCol = resolvePanelBorderColor(preset, accent, alphaPct);
        boolean darkPanel = isDarkPanel(preset, bgTop);

        float tabRadius = Math.min(6f, Math.max(3f, RTConfigVisualsConfig.inventoryCornerRadius * 0.65f));

        final int prevTex = captureBoundTexture2D();
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            if (selected) {
                float px = x + 1f;
                float pw = 26f;
                int fillCol = topRow ? bgTop : bgBot;
                if (topRow) {
                    float baseH = Math.max(20f, guiTop - y);
                    nvg.drawRoundedRectVaried(vg, px, y, pw, baseH + 1f, fillCol, tabRadius, tabRadius, 0f, 0f);
                    nvg.drawHollowRoundRect(vg, px, y, pw, baseH + 2f, borderCol, tabRadius, 0.9f);
                    // Cover the bottom border seam cleanly so the active tab connects seamlessly into the panel
                    nvg.drawRect(vg, px + 0.9f, guiTop - 0.5f, pw - 1.8f, 3f, fillCol);
                    nvg.drawRoundedRect(vg, px + 7f, y + 2.2f, pw - 14f, 1.4f, RTConfigTheme.withAlpha(accent, 145), 0.7f);
                } else {
                    float py = guiTop + ySize - 1f;
                    float baseH = Math.max(20f, (y + 31f) - py);
                    nvg.drawRoundedRectVaried(vg, px, py, pw, baseH, fillCol, 0f, 0f, tabRadius, tabRadius);
                    nvg.drawHollowRoundRect(vg, px, py - 1f, pw, baseH + 1f, borderCol, tabRadius, 0.9f);
                    nvg.drawRect(vg, px + 0.9f, guiTop + ySize - 2.5f, pw - 1.8f, 3f, fillCol);
                    nvg.drawRoundedRect(vg, px + 7f, py + baseH - 3.6f, pw - 14f, 1.4f, RTConfigTheme.withAlpha(accent, 145), 0.7f);
                }
            } else {
                float px = x + 2.5f;
                float pw = 23f;
                int mutedFill = darkPanel
                        ? RTConfigTheme.withAlpha(RTConfigTheme.blend(bgBot, 0xFF050408, 0.42f), Math.round(alphaPct * 215f))
                        : RTConfigTheme.withAlpha(RTConfigTheme.blend(bgBot, 0xFF1A161E, 0.12f), Math.round(alphaPct * 215f));
                int mutedBorder = RTConfigTheme.withAlpha(borderCol, 95);
                if (topRow) {
                    float py = y + 2.5f;
                    float ph = Math.max(18f, guiTop - py);
                    nvg.drawRoundedRectVaried(vg, px, py, pw, ph, mutedFill, tabRadius - 1f, tabRadius - 1f, 0f, 0f);
                    nvg.drawHollowRoundRect(vg, px, py, pw, ph + 1f, mutedBorder, tabRadius - 1f, 0.75f);
                } else {
                    float py = guiTop + ySize;
                    float ph = 25.5f;
                    nvg.drawRoundedRectVaried(vg, px, py, pw, ph, mutedFill, 0f, 0f, tabRadius - 1f, tabRadius - 1f);
                    nvg.drawHollowRoundRect(vg, px, py - 1f, pw, ph + 1f, mutedBorder, tabRadius - 1f, 0.75f);
                }
            }
        });
        restoreMinecraftGuiState(prevTex);
    }

    private static void drawStyledCreativeScrollbarThumb(int x, int y, boolean enabled) {
        int preset = RTConfigVisualsConfig.inventoryStylePreset;
        int accent = getEffectiveAccent(preset);
        boolean darkPanel = isDarkPanel(preset, resolvePanelTopColor(preset, accent, 0.9f));

        final int prevTex = captureBoundTexture2D();
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            float tx = x + 3f;
            float ty = y + 1f;
            float tw = 6f;
            float th = 13f;
            int thumbCol = enabled
                    ? RTConfigTheme.withAlpha(RTConfigTheme.blend(darkPanel ? 0xFFC5BED0 : 0xFF5A5362, accent, 0.20f), 165)
                    : (darkPanel ? 0x26FFFFFF : 0x1E000000);
            NanoVGHelper.INSTANCE.drawRoundedRect(vg, tx, ty, tw, th, thumbCol, 3f);
        });
        restoreMinecraftGuiState(prevTex);
    }

    private static void drawStyledFurnaceFlame(int x, int y, int w, int h, int guiLeft, int guiTop) {
        float fx = guiLeft + 56f;
        float fy = guiTop + 36f;
        float pct = Math.max(0f, Math.min(1f, h / 14f));
        float fillH = 12f * pct;
        final int prevTex = captureBoundTexture2D();
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            float barY = fy + 13f - fillH;
            nvg.drawRoundedRect(vg, fx + 2f, barY, 2.8f, Math.max(2f, fillH * 0.82f), 0xFFFF882A, 1.3f);
            nvg.drawRoundedRect(vg, fx + 5.6f, barY - 1f, 3.0f, Math.max(2f, fillH), 0xFFFFCF48, 1.4f);
            nvg.drawRoundedRect(vg, fx + 9.4f, barY + 0.5f, 2.6f, Math.max(2f, fillH * 0.78f), 0xFFFF7A26, 1.2f);
        });
        restoreMinecraftGuiState(prevTex);
    }

    private static void drawStyledFurnaceArrow(int x, int y, int w, int guiLeft, int guiTop) {
        int preset = RTConfigVisualsConfig.inventoryStylePreset;
        int accent = getEffectiveAccent(preset);
        float pct = Math.max(0f, Math.min(1f, w / 24f));
        float ax = guiLeft + 81f;
        float ay = guiTop + 42f;
        final int prevTex = captureBoundTexture2D();
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            float shaftFill = Math.min(15f, 21f * pct);
            nvg.drawRoundedRect(vg, ax, ay - 1.6f, shaftFill, 3.2f, RTConfigTheme.ensureAlpha(accent, 235), 1.4f);
            if (pct > 0.72f) {
                nvg.drawTriangle(vg, ax + 14.5f, ay - 4.4f, ax + 21.0f, ay, ax + 14.5f, ay + 4.4f,
                        RTConfigTheme.ensureAlpha(accent, 235));
            }
        });
        restoreMinecraftGuiState(prevTex);
    }

    private static void drawStyledContainerPanel(GuiContainer gui, int gx, int gy, int gw, int gh, Container container) {
        int preset = RTConfigVisualsConfig.inventoryStylePreset;
        int slotStyle = RTConfigVisualsConfig.inventorySlotStyle;
        int accent = getEffectiveAccent(preset);
        float radius = Math.max(0f, Math.min(16f, RTConfigVisualsConfig.inventoryCornerRadius));
        float alphaPct = Math.max(0.25f, Math.min(1f, RTConfigVisualsConfig.inventoryOpacity / 100f));

        int bgTop = resolvePanelTopColor(preset, accent, alphaPct);
        int bgBot = resolvePanelBottomColor(preset, accent, alphaPct);
        int borderCol = resolvePanelBorderColor(preset, accent, alphaPct);
        boolean darkPanel = isDarkPanel(preset, bgTop);
        String customBgPath = RTConfigAssetBridgeImpl.sanitizePickedPath(RTConfigVisualsConfig.inventoryCustomBgPath);
        boolean hasCustomBg = (preset != PRESET_TRANSPARENT && !customBgPath.isEmpty());
        float customBgAlpha = Math.max(0.08f, Math.min(1f, RTConfigVisualsConfig.inventoryCustomBgOpacity / 100f));

        final boolean creativeSearchTab;
        if (gui instanceof GuiContainerCreative) {
            creativeSearchTab = ((GuiContainerCreative) gui).getSelectedTabIndex() == CreativeTabs.tabAllSearch.getTabIndex();
        } else {
            creativeSearchTab = false;
        }

        final int prevTex = captureBoundTexture2D();

        // 1. Main container fill (drawn before OpenGL wallpaper if a custom image is active)
        if (preset != PRESET_TRANSPARENT) {
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                if (preset == PRESET_FULL_RGB) {
                    nvg.drawGradientRoundedRect(vg, gx, gy, gw, gh, bgTop, bgBot, radius, NanoVGHelper.GradientDirection.RIGHT);
                } else {
                    nvg.drawGradientRoundedRect(vg, gx, gy, gw, gh, bgTop, bgBot, radius, NanoVGHelper.GradientDirection.DOWN);
                }
            });
            restoreMinecraftGuiState(prevTex);
        }

        // 2. Optional user-chosen PNG/JPG/GIF wallpaper rendered cleanly via OpenGL rounded SDF texture pass
        final boolean drewCustomBg = hasCustomBg && drawCustomInventoryImage(customBgPath, gx, gy, gw, gh, radius, customBgAlpha);

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;

            // Readability scrim over custom wallpaper so item slots and labels always stay crisp
            if (drewCustomBg) {
                int scrimBase = darkPanel ? 0xFF0A080C : 0xFFF4EFF2;
                int scrimAlpha = Math.round(Math.max(0.18f, Math.min(0.55f, 0.48f - customBgAlpha * 0.24f)) * 255f);
                nvg.drawRoundedRect(vg, gx, gy, gw, gh, RTConfigTheme.withAlpha(scrimBase, scrimAlpha), radius);
            }

            // 3. Subtle muted glass sheen / understated Neon hairline (no harsh bright glare)
            if (preset == PRESET_LIQUID_GLASS || preset == PRESET_FROSTED_GLASS) {
                nvg.drawGradientRoundedRect(
                        vg,
                        gx + 1f, gy + 1f, gw - 2f, Math.min(28f, gh * 0.18f),
                        0x14FFFFFF, 0x00FFFFFF,
                        Math.max(0f, radius - 1f),
                        NanoVGHelper.GradientDirection.DOWN
                );
            } else if (preset == PRESET_NEON) {
                nvg.drawRoundedRect(vg, gx + 18f, gy + 0.6f, gw - 36f, 1.0f, RTConfigTheme.withAlpha(accent, 115), 0.5f);
            }

            // 4. Clean hairline outer border (skip when Fully Transparent)
            if (preset != PRESET_TRANSPARENT) {
                nvg.drawHollowRoundRect(vg, gx, gy, gw, gh, borderCol, radius, 0.9f);
            }

            // 5. Minimalist crafting / furnace indicators
            int guideCol = (preset == PRESET_TRANSPARENT || darkPanel) ? 0x76FFFFFF : 0x762A2026;
            if (gui instanceof GuiInventory) {
                drawCraftArrow(nvg, vg, gx + 140f, gy + 36f, guideCol);
            } else if (gui instanceof GuiCrafting) {
                drawCraftArrow(nvg, vg, gx + 96f, gy + 43f, guideCol);
            } else if (gui instanceof GuiFurnace) {
                int muted = (preset == PRESET_TRANSPARENT || darkPanel) ? 0x26FFFFFF : 0x26000000;
                // Unlit fuel flame track
                nvg.drawRoundedRect(vg, gx + 58f, gy + 37f, 2.8f, 11f, muted, 1.3f);
                nvg.drawRoundedRect(vg, gx + 61.6f, gy + 36f, 3.0f, 12f, muted, 1.4f);
                nvg.drawRoundedRect(vg, gx + 65.4f, gy + 37.5f, 2.6f, 10.5f, muted, 1.2f);
                // Unlit cook arrow outline track
                nvg.drawRoundedRect(vg, gx + 81f, gy + 40.4f, 15f, 3.2f, muted, 1.4f);
                nvg.drawTriangle(vg, gx + 95.5f, gy + 37.6f, gx + 102.0f, gy + 42f, gx + 95.5f, gy + 46.4f, muted);
            }

            // 6. GuiContainerCreative scrollbar track & search input capsule
            if (gui instanceof GuiContainerCreative) {
                int trackFill = darkPanel ? 0x36040307 : 0x16000000;
                int trackBorder = darkPanel ? 0x14FFFFFF : 0x14000000;
                nvg.drawRoundedRect(vg, gx + 178f, gy + 18f, 6f, 110f, trackFill, 3f);
                nvg.drawHollowRoundRect(vg, gx + 178f, gy + 18f, 6f, 110f, trackBorder, 3f, 0.7f);

                if (creativeSearchTab && preset != PRESET_TRANSPARENT) {
                    int searchFill = darkPanel ? 0x4E050408 : 0x1C000000;
                    int searchBorder = darkPanel ? 0x20FFFFFF : 0x1E000000;
                    nvg.drawRoundedRect(vg, gx + 80f, gy + 4f, 89f, 12f, searchFill, 3.5f);
                    nvg.drawHollowRoundRect(vg, gx + 80f, gy + 4f, 89f, 12f, searchBorder, 3.5f, 0.75f);
                }
            }

            // 7. Styled item slots read dynamically from live Container slots
            if (container != null && container.inventorySlots != null) {
                List<Slot> slots = container.inventorySlots;
                float slotRadius = slotStyle == SLOT_FROSTED_ROUNDED ? 4.5f
                        : (slotStyle == SLOT_MINIMAL_GRID ? 2.5f
                        : (slotStyle == SLOT_VANILLA ? 0f : 3.5f));
                for (int i = 0; i < slots.size(); i++) {
                    Slot s = slots.get(i);
                    if (s == null) continue;
                    int sxPos = s.xDisplayPosition;
                    int syPos = s.yDisplayPosition;
                    if (sxPos < 0 || syPos < 0 || sxPos + 16 > gw || syPos + 16 > gh) {
                        continue;
                    }
                    float sx = gx + sxPos - 1f;
                    float sy = gy + syPos - 1f;
                    drawStyledSlot(nvg, vg, sx, sy, 18f, 18f, slotStyle, slotRadius, accent, darkPanel);
                }
            }
        });
        restoreMinecraftGuiState(prevTex);
    }

    private static void drawCraftArrow(NanoVGHelper nvg, long vg, float cx, float cy, int color) {
        nvg.drawLine(vg, cx - 6f, cy, cx + 2f, cy, 1.3f, color);
        nvg.drawTriangle(vg, cx + 1f, cy - 3.0f, cx + 6f, cy, cx + 1f, cy + 3.0f, color);
    }

    private static void drawStyledSlot(NanoVGHelper nvg, long vg, float sx, float sy, float sw, float sh,
                                       int slotStyle, float slotRadius, int accent, boolean darkPanel) {
        switch (slotStyle) {
            case SLOT_FROSTED_ROUNDED: {
                int top = darkPanel ? 0x16FFFFFF : 0x38FFFFFF;
                int bot = darkPanel ? 0x0AFFFFFF : 0x18FFFFFF;
                int rim = darkPanel ? 0x22FFFFFF : 0x38000000;
                nvg.drawGradientRoundedRect(vg, sx, sy, sw, sh, top, bot, slotRadius, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, sx, sy, sw, sh, rim, slotRadius, 0.75f);
                break;
            }
            case SLOT_ACCENT_OUTLINE: {
                int fill = darkPanel ? 0x4E060508 : 0x18000000;
                int mutedAccent = RTConfigTheme.blend(darkPanel ? 0xFF3A3542 : 0xFF6B6572, accent, 0.45f);
                int rim = RTConfigTheme.withAlpha(mutedAccent, 78);
                nvg.drawRoundedRect(vg, sx, sy, sw, sh, fill, slotRadius);
                nvg.drawHollowRoundRect(vg, sx, sy, sw, sh, rim, slotRadius, 0.8f);
                break;
            }
            case SLOT_MINIMAL_GRID: {
                int fill = darkPanel ? 0x38000000 : 0x12000000;
                int rim = darkPanel ? 0x0EFFFFFF : 0x12000000;
                nvg.drawRoundedRect(vg, sx, sy, sw, sh, fill, slotRadius);
                nvg.drawHollowRoundRect(vg, sx, sy, sw, sh, rim, slotRadius, 0.7f);
                break;
            }
            case SLOT_VANILLA: {
                nvg.drawRect(vg, sx, sy, sw, sh, 0xFF8B8B8B);
                nvg.drawLine(vg, sx, sy + 0.5f, sx + sw, sy + 0.5f, 1f, 0xFF373737);
                nvg.drawLine(vg, sx + 0.5f, sy, sx + 0.5f, sy + sh, 1f, 0xFF373737);
                nvg.drawLine(vg, sx, sy + sh - 0.5f, sx + sw, sy + sh - 0.5f, 1f, 0xFFFFFFFF);
                nvg.drawLine(vg, sx + sw - 0.5f, sy, sx + sw - 0.5f, sy + sh, 1f, 0xFFFFFFFF);
                break;
            }
            case SLOT_MODERN_DARK:
            default: {
                int fill = darkPanel ? 0x4C050407 : 0x15000000;
                int rim = darkPanel ? 0x16FFFFFF : 0x1C000000;
                nvg.drawRoundedRect(vg, sx, sy, sw, sh, fill, slotRadius);
                nvg.drawHollowRoundRect(vg, sx, sy, sw, sh, rim, slotRadius, 0.75f);
                break;
            }
        }
    }

    /**
     * Draws the sleek RTConfig top brand header above the inventory with logo, title, and settings icon.
     */
    public static void renderTopBrandOverlay(GuiContainer gui, int mouseX, int mouseY) {
        if (!isBrandHeaderActiveFor(gui)) {
            if (lastHeaderGui == gui) {
                lastHeaderW = 0f;
            }
            return;
        }
        if (!(gui instanceof IRtGuiContainerAccess)) return;
        IRtGuiContainerAccess acc = (IRtGuiContainerAccess) gui;
        int guiLeft = acc.rtconfig$getGuiLeft();
        int guiTop = acc.rtconfig$getGuiTop();
        int xSize = acc.rtconfig$getXSize();

        int style = RTConfigVisualsConfig.inventoryHeaderStyle;
        int accent = getEffectiveAccent(RTConfigVisualsConfig.inventoryStylePreset);
        float topClearance = 0f;
        if (gui instanceof GuiContainerCreative) {
            boolean multiTabPages = CreativeTabs.creativeTabArray != null && CreativeTabs.creativeTabArray.length > 12;
            topClearance = multiTabPages ? 54f : 32f;
        }

        float bx, by, bw, bh, br;
        if (style == 1) {
            bw = xSize;
            bh = 20f;
            bx = guiLeft;
            by = Math.max(4f, guiTop - topClearance - bh - 4f);
            br = Math.min(8f, Math.max(4f, RTConfigVisualsConfig.inventoryCornerRadius));
        } else {
            bw = 96f;
            bh = 18f;
            bx = guiLeft + (xSize - bw) * 0.5f;
            by = Math.max(4f, guiTop - topClearance - bh - 5f);
            br = 6f;
        }

        lastHeaderGui = gui;
        lastHeaderX = bx;
        lastHeaderY = by;
        lastHeaderW = bw;
        lastHeaderH = bh;
        lastHeaderFrameMs = System.currentTimeMillis();

        boolean hovered = mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + bh;

        final int prevTex = captureBoundTexture2D();
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            if (style == 1) {
                int barBg = hovered ? 0x9C12141A : 0x78101216;
                int border = hovered ? RTConfigTheme.withAlpha(accent, 140) : 0x24FFFFFF;
                nvg.drawRoundedRectVaried(vg, bx, by, bw, bh, barBg, br, br, 3f, 3f);
                nvg.drawHollowRoundRect(vg, bx, by, bw, bh, border, br, 0.8f);
            } else if (hovered || style == 0) {
                // Badlion-style subtle translucent minimal pill/wordmark above inventory
                int pillBg = hovered ? 0x8C101218 : (style == 2 ? 0x280C0E12 : 0x580C0E14);
                nvg.drawRoundedRect(vg, bx, by, bw, bh, pillBg, br);
                if (hovered) {
                    nvg.drawHollowRoundRect(vg, bx, by, bw, bh, 0x38FFFFFF, br, 0.75f);
                }
            }

            float iconSize = 10.5f;
            float gearSpace = hovered ? 14f : 0f;
            float wordW = nvg.getTextWidth(vg, "RTConfig", 10.5f, Fonts.SEMIBOLD);
            float contentW = iconSize + 5f + wordW + gearSpace;
            float startX = style == 1 ? (bx + 9f) : (bx + (bw - contentW) * 0.5f);
            float iconY = by + (bh - iconSize) * 0.5f;

            nvg.drawSvg(vg, SVGs.ONECONFIG_HEAD_DARK, startX, iconY, iconSize, iconSize,
                    hovered ? accent : 0xE6FFFFFF);
            nvg.drawText(vg, "RTConfig", startX + iconSize + 5f, by + bh * 0.5f + 0.4f,
                    hovered ? 0xFFFFFFFF : 0xE2F0F4F8, 10.5f, Fonts.SEMIBOLD);

            if (hovered || style == 1) {
                float gearSize = 9.5f;
                float gx = style == 1 ? (bx + bw - 16f) : (startX + iconSize + 5f + wordW + 5f);
                nvg.drawSvg(vg, SVGs.GEAR_SIX_FILL, gx, by + (bh - gearSize) * 0.5f, gearSize, gearSize,
                        hovered ? accent : 0xAAFFFFFF);
            }
        });
        restoreMinecraftGuiState(prevTex);
    }

    /**
     * Tracks hover over the player preview box in GuiInventory for smooth turntable rotation.
     */
    public static void updatePlayerPreviewHover(GuiContainer gui, int mouseX, int mouseY) {
        if (!(gui instanceof IRtGuiContainerAccess) || !isActiveFor(gui)) {
            playerPreviewHovered = false;
            return;
        }
        IRtGuiContainerAccess acc = (IRtGuiContainerAccess) gui;
        int gl = acc.rtconfig$getGuiLeft();
        int gt = acc.rtconfig$getGuiTop();
        playerPreviewHovered = (mouseX >= gl + 24 && mouseX <= gl + 78 && mouseY >= gt + 7 && mouseY <= gt + 79);

        long now = System.currentTimeMillis();
        float dt = lastPlayerSpinMs == 0L ? 0.016f : Math.min(0.05f, Math.max(0.001f, (now - lastPlayerSpinMs) / 1000.0f));
        lastPlayerSpinMs = now;

        if (playerPreviewHovered) {
            // Smooth continuous gentle turn + tilt toward cursor while hovered
            playerHoverTargetDeg += dt * 42f;
            if (playerHoverTargetDeg > 360f) playerHoverTargetDeg -= 360f;
            float diff = wrapAngle180(playerHoverTargetDeg - playerHoverSpinDeg);
            playerHoverSpinDeg += diff * Math.min(1f, dt * 10f);
        } else {
            // Gently settle back to front-facing 0 deg
            float diff = wrapAngle180(0f - playerHoverSpinDeg);
            playerHoverSpinDeg += diff * Math.min(1f, dt * 8f);
            playerHoverTargetDeg = playerHoverSpinDeg;
        }
    }

    private static float wrapAngle180(float deg) {
        float d = deg % 360f;
        if (d >= 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return d;
    }

    /**
     * Renders the inventory player model with guaranteed Z-depth sorting (GL_DEPTH_TEST + GL_LEQUAL + depthMask),
     * proper front/back culling, soft ambient lighting, and smooth hover rotation.
     */
    public static boolean renderInventoryPlayerModel(int posX, int posY, int scale, float mouseX, float mouseY, EntityLivingBase ent) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || ent == null) return false;
        if (!(mc.currentScreen instanceof GuiContainer) || !isActiveFor((GuiContainer) mc.currentScreen)) {
            return false;
        }

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            // Synchronize GlStateManager shadow flags AND raw OpenGL depth/culling state after NanoVG passes
            GlStateManager.disableDepth();
            GlStateManager.enableDepth();
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(false);
            GlStateManager.depthMask(true);
            GL11.glDepthMask(true);

            GlStateManager.disableCull();
            GlStateManager.enableCull();
            GL11.glEnable(GL11.GL_CULL_FACE);
            GlStateManager.cullFace(GL11.GL_BACK);
            GlStateManager.colorMask(true, true, true, true);
            GlStateManager.disableBlend();
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);

            // Clear stale 2D/HUD depth values so player geometry strictly depth-sorts against itself
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);

            GlStateManager.enableColorMaterial();
            GlStateManager.pushMatrix();
            GlStateManager.translate((float) posX, (float) posY, 60.0F);
            GlStateManager.scale((float) (-scale), (float) scale, (float) scale);
            GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);

            float prevYawOffset = ent.renderYawOffset;
            float prevYaw = ent.rotationYaw;
            float prevPitch = ent.rotationPitch;
            float prevHeadYawOld = ent.prevRotationYawHead;
            float prevHeadYaw = ent.rotationYawHead;

            GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
            RenderHelper.enableStandardItemLighting();

            // Soft balanced ambient light so chest, face, and limbs never turn harsh black
            SOFT_AMBIENT_BUF.clear();
            SOFT_AMBIENT_BUF.put(0.46F).put(0.46F).put(0.50F).put(1.0F);
            SOFT_AMBIENT_BUF.flip();
            GL11.glLightModel(GL11.GL_LIGHT_MODEL_AMBIENT, SOFT_AMBIENT_BUF);

            GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);

            float lookPitch = -((float) Math.atan(mouseY / 40.0F)) * 20.0F;
            float lookYaw = (float) Math.atan(mouseX / 40.0F);
            GlStateManager.rotate(lookPitch, 1.0F, 0.0F, 0.0F);

            if (Math.abs(playerHoverSpinDeg) > 0.05f) {
                GlStateManager.rotate(playerHoverSpinDeg, 0.0F, 1.0F, 0.0F);
            }

            ent.renderYawOffset = lookYaw * 20.0F;
            ent.rotationYaw = lookYaw * 40.0F;
            ent.rotationPitch = -((float) Math.atan(mouseY / 40.0F)) * 20.0F;
            ent.rotationYawHead = ent.rotationYaw;
            ent.prevRotationYawHead = ent.rotationYaw;

            GlStateManager.translate(0.0F, 0.0F, 0.0F);
            RenderManager rendermanager = mc.getRenderManager();
            rendermanager.setPlayerViewY(180.0F);
            rendermanager.setRenderShadow(false);
            rendermanager.doRenderEntity(ent, 0.0D, 0.0D, 0.0D, 0.0F, 1.0F, false);
            rendermanager.setRenderShadow(true);

            ent.renderYawOffset = prevYawOffset;
            ent.rotationYaw = prevYaw;
            ent.rotationPitch = prevPitch;
            ent.prevRotationYawHead = prevHeadYawOld;
            ent.rotationYawHead = prevHeadYaw;

            GlStateManager.popMatrix();
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.disableTexture2D();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        } finally {
            GL11.glPopAttrib();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }
        return true;
    }

    /**
     * Renders customized hover highlights over hovered 16x16 inventory slots in place of vanilla's flat translucent white rect.
     * Binds strictly to slot screen coordinates (guiLeft + slot.xDisplayPosition, guiTop + slot.yDisplayPosition)
     * with smooth glide interpolation, gradient rim, and gentle pulsing glow.
     */
    public static boolean handleSlotHoverHighlight(GuiContainer gui, int x, int y) {
        if (!isActiveFor(gui)) return false;
        int preset = RTConfigVisualsConfig.inventorySlotHoverPreset;
        if (preset <= 0) return false;

        int resolvedX = x;
        int resolvedY = y;
        if (gui instanceof IRtGuiContainerAccess) {
            IRtGuiContainerAccess acc = (IRtGuiContainerAccess) gui;
            int gl = acc.rtconfig$getGuiLeft();
            int gt = acc.rtconfig$getGuiTop();
            Container container = acc.rtconfig$getInventorySlots();
            boolean matchedSlot = false;
            if (container != null && container.inventorySlots != null) {
                List<Slot> slots = container.inventorySlots;
                for (int i = 0; i < slots.size(); i++) {
                    Slot s = slots.get(i);
                    if (s != null && s.xDisplayPosition == x && s.yDisplayPosition == y) {
                        resolvedX = gl + s.xDisplayPosition;
                        resolvedY = gt + s.yDisplayPosition;
                        matchedSlot = true;
                        break;
                    }
                }
            }
            if (!matchedSlot) {
                resolvedX = gl + x;
                resolvedY = gt + y;
            }
        }

        // Instantaneous 0ms slot tracking (no interpolation lag)
        long now = System.currentTimeMillis();
        lastHoverStepMs = now;
        lastHoverGui = gui;
        smoothSlotX = resolvedX;
        smoothSlotY = resolvedY;
        final float sx = resolvedX;
        final float sy = resolvedY;
        final float pulse = 0.84f + 0.16f * (float) Math.sin(now * 0.0065);

        int hoverColor;
        if (preset == 6) {
            hoverColor = RTConfigTheme.rainbowColor(0f, 225);
        } else if (RTConfigVisualsConfig.inventorySlotHoverFollowTheme || RTConfigVisualsConfig.inventorySlotHoverColor == null) {
            hoverColor = RTConfigTheme.ensureAlpha(getEffectiveAccent(RTConfigVisualsConfig.inventoryStylePreset), 220);
        } else {
            hoverColor = RTConfigVisualsConfig.inventorySlotHoverColor.getRGB();
        }
        int alpha = Math.max(40, (hoverColor >>> 24) & 0xFF);
        int solid = RTConfigTheme.ensureAlpha(hoverColor, 255);
        float slotR = RTConfigVisualsConfig.inventorySlotStyle == SLOT_VANILLA ? 0f : 3f;

        final int prevTex = captureBoundTexture2D();
        GlStateManager.colorMask(true, true, true, true);
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            switch (preset) {
                case 1: { // Classic White Frame
                    int fill = RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(Math.min(alpha, 56) * pulse));
                    int frame = RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(Math.max(190, alpha) * pulse));
                    nvg.drawRoundedRect(vg, sx, sy, 16f, 16f, fill, slotR);
                    nvg.drawHollowRoundRect(vg, sx + 0.35f, sy + 0.35f, 15.3f, 15.3f, frame, slotR, 1.15f);
                    break;
                }
                case 2: { // Soft Tint Fill
                    int fillTop = RTConfigTheme.withAlpha(solid, Math.round(Math.min(135, alpha * 0.48f) * pulse));
                    int fillBot = RTConfigTheme.withAlpha(solid, Math.round(Math.min(95, alpha * 0.28f) * pulse));
                    int border = RTConfigTheme.withAlpha(solid, Math.round(Math.min(195, alpha * 0.72f) * pulse));
                    nvg.drawGradientRoundedRect(vg, sx, sy, 16f, 16f, fillTop, fillBot, slotR, NanoVGHelper.GradientDirection.DOWN);
                    nvg.drawHollowRoundRect(vg, sx + 0.25f, sy + 0.25f, 15.5f, 15.5f, border, slotR, 0.8f);
                    break;
                }
                case 4: { // Corner Brackets
                    int fill = RTConfigTheme.withAlpha(solid, Math.round(30 * pulse));
                    int tick = RTConfigTheme.withAlpha(solid, Math.round(Math.max(205, alpha) * pulse));
                    nvg.drawRoundedRect(vg, sx, sy, 16f, 16f, fill, slotR);
                    float len = 4.2f;
                    float w = 1.25f;
                    nvg.drawRect(vg, sx, sy, len, w, tick);
                    nvg.drawRect(vg, sx, sy, w, len, tick);
                    nvg.drawRect(vg, sx + 16f - len, sy, len, w, tick);
                    nvg.drawRect(vg, sx + 16f - w, sy, w, len, tick);
                    nvg.drawRect(vg, sx, sy + 16f - w, len, w, tick);
                    nvg.drawRect(vg, sx, sy + 16f - len, w, len, tick);
                    nvg.drawRect(vg, sx + 16f - len, sy + 16f - w, len, w, tick);
                    nvg.drawRect(vg, sx + 16f - w, sy + 16f - len, w, len, tick);
                    break;
                }
                case 5: { // Neon Underline
                    int fill = RTConfigTheme.withAlpha(solid, Math.round(28 * pulse));
                    int bar = RTConfigTheme.withAlpha(solid, Math.round(Math.max(220, alpha) * pulse));
                    nvg.drawRoundedRect(vg, sx, sy, 16f, 16f, fill, slotR);
                    nvg.drawRoundedRect(vg, sx + 1.5f, sy + 13.7f, 13f, 1.8f, bar, 0.9f);
                    break;
                }
                case 6: { // Full RGB
                    int c1 = RTConfigTheme.rainbowColor(0f, Math.round(235 * pulse));
                    int c2 = RTConfigTheme.rainbowColor(140f, Math.round(235 * pulse));
                    int fill = RTConfigTheme.withAlpha(c1, 46);
                    nvg.drawDropShadow(vg, sx, sy, 16f, 16f, 4f, 0f, slotR);
                    nvg.drawRoundedRect(vg, sx, sy, 16f, 16f, fill, slotR);
                    nvg.drawHollowRoundRect(vg, sx - 0.6f, sy - 0.6f, 17.2f, 17.2f, RTConfigTheme.withAlpha(c2, 110), slotR + 0.6f, 1.8f);
                    nvg.drawHollowRoundRect(vg, sx + 0.25f, sy + 0.25f, 15.5f, 15.5f, c1, slotR, 1.15f);
                    break;
                }
                case 3: // Accent Outline & Glow
                default: {
                    int fillTop = RTConfigTheme.withAlpha(solid, Math.round(Math.max(36, alpha * 0.24f) * pulse));
                    int fillBot = RTConfigTheme.withAlpha(solid, Math.round(Math.max(16, alpha * 0.10f) * pulse));
                    int rim = RTConfigTheme.withAlpha(solid, Math.round(Math.max(200, alpha) * pulse));
                    nvg.drawDropShadow(vg, sx, sy, 16f, 16f, 3.5f, 0f, slotR);
                    nvg.drawGradientRoundedRect(vg, sx, sy, 16f, 16f, fillTop, fillBot, slotR, NanoVGHelper.GradientDirection.DOWN);
                    nvg.drawHollowRoundRect(vg, sx - 0.5f, sy - 0.5f, 17.0f, 17.0f, RTConfigTheme.withAlpha(solid, Math.round(92 * pulse)), slotR + 0.5f, 1.6f);
                    nvg.drawHollowRoundRect(vg, sx + 0.3f, sy + 0.3f, 15.4f, 15.4f, rim, slotR, 1.05f);
                    break;
                }
            }
        });
        restoreMinecraftGuiState(prevTex);
        GlStateManager.colorMask(true, true, true, false);
        return true;
    }

    /**
     * Opens the RTConfig Custom Inventory configuration page when clicking the top RTConfig brand header.
     */
    public static boolean handleMouseClick(GuiContainer gui, int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || gui == null) return false;
        if (!isBrandHeaderActiveFor(gui)) return false;
        if (lastHeaderGui != gui || lastHeaderW <= 0f) return false;
        if (System.currentTimeMillis() - lastHeaderFrameMs > 1000L) return false;

        if (mouseX >= lastHeaderX && mouseX <= lastHeaderX + lastHeaderW
                && mouseY >= lastHeaderY && mouseY <= lastHeaderY + lastHeaderH) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null) {
                try {
                    mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
                } catch (Throwable ignored) {
                }
            }
            OneConfigGui cfgGui = OneConfigGui.create();
            GuiUtils.displayScreen(cfgGui, 1);
            new TickDelay(() -> {
                OptionPage page = RTConfigAssetBridgeImpl.INSTANCE.openClientModulePage("vis_inventory");
                if (page != null && OneConfigGui.INSTANCE != null) {
                    OneConfigGui.INSTANCE.openPage(new ModConfigPage(page, false, "vis_inventory"));
                }
            }, 2);
            return true;
        }
        return false;
    }

    /**
     * Converts Minecraft's hardcoded 0x404040 container text color into a theme-readable foreground color
     * during GuiContainer.drawGuiContainerForegroundLayer().
     */
    public static int transformContainerForegroundTextColor(int color) {
        if (!foregroundPass || activeFrameContainer == null) return color;
        if (!isActiveFor(activeFrameContainer)) return color;
        if (!RTConfigVisualsConfig.inventoryStyleContainerText || RTConfigVisualsConfig.inventoryStylePreset == PRESET_VANILLA) {
            return color;
        }
        if ((color & 0x00FFFFFF) != 0x404040) {
            return color;
        }
        int alpha = (color & 0xFF000000);
        if (alpha == 0) alpha = 0xFF000000;

        int preset = RTConfigVisualsConfig.inventoryStylePreset;
        if (preset == PRESET_RTCONFIG) {
            boolean darkTheme = RTConfigTheme.luminance(RTConfigTheme.bgMain()) < 0.5f;
            int base = darkTheme ? RTConfigTheme.text90() : RTConfigTheme.text100();
            return (base & 0x00FFFFFF) | alpha;
        }
        return 0x00DFD9E4 | alpha;
    }

    private static int getEffectiveAccent(int preset) {
        if (preset == PRESET_FULL_RGB) {
            return RTConfigTheme.blend(RTConfigTheme.rainbowColor(0f, 255), 0xFF9A92A6, 0.35f);
        }
        if (RTConfigVisualsConfig.inventoryCustomTintEnabled && RTConfigVisualsConfig.inventoryTintColor != null) {
            return RTConfigTheme.ensureAlpha(RTConfigVisualsConfig.inventoryTintColor.getRGB(), 255);
        }
        return RTConfigTheme.accent();
    }

    private static int resolvePanelTopColor(int preset, int accent, float alphaPct) {
        int a = Math.round(alphaPct * 255f);
        switch (preset) {
            case PRESET_LIQUID_GLASS:
                return RTConfigTheme.withAlpha(0xFF15131B, Math.round(alphaPct * 195f));
            case PRESET_FROSTED_GLASS:
                return RTConfigTheme.withAlpha(0xFF211E28, Math.round(alphaPct * 212f));
            case PRESET_OBSIDIAN:
                return RTConfigTheme.withAlpha(0xFF0B0A0E, Math.round(alphaPct * 242f));
            case PRESET_NEON:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF100E14, accent, 0.08f), Math.round(alphaPct * 234f));
            case PRESET_TRANSPARENT:
                return 0x00000000;
            case PRESET_FULL_RGB:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF121016, RTConfigTheme.rainbowColor(0f, 255), 0.14f), Math.round(alphaPct * 228f));
            case PRESET_RTCONFIG:
            default:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgCard(), RTConfigTheme.bgMain(), 0.42f), a);
        }
    }

    private static int resolvePanelBottomColor(int preset, int accent, float alphaPct) {
        int a = Math.round(alphaPct * 255f);
        switch (preset) {
            case PRESET_LIQUID_GLASS:
                return RTConfigTheme.withAlpha(0xFF0D0C11, Math.round(alphaPct * 210f));
            case PRESET_FROSTED_GLASS:
                return RTConfigTheme.withAlpha(0xFF17141D, Math.round(alphaPct * 222f));
            case PRESET_OBSIDIAN:
                return RTConfigTheme.withAlpha(0xFF060508, Math.round(alphaPct * 246f));
            case PRESET_NEON:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF09080C, accent, 0.04f), Math.round(alphaPct * 240f));
            case PRESET_TRANSPARENT:
                return 0x00000000;
            case PRESET_FULL_RGB:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF0B0A0E, RTConfigTheme.rainbowColor(135f, 255), 0.14f), Math.round(alphaPct * 234f));
            case PRESET_RTCONFIG:
            default:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgMain(), RTConfigTheme.bgSidebar(), 0.25f), a);
        }
    }

    private static int resolvePanelBorderColor(int preset, int accent, float alphaPct) {
        switch (preset) {
            case PRESET_LIQUID_GLASS:
                return 0x26FFFFFF;
            case PRESET_FROSTED_GLASS:
                return 0x2EFFFFFF;
            case PRESET_OBSIDIAN:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF282430, accent, 0.12f), 125);
            case PRESET_NEON:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF2D2835, accent, 0.42f), 135);
            case PRESET_TRANSPARENT:
                return 0x00000000;
            case PRESET_FULL_RGB:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF332F3B, RTConfigTheme.rainbowColor(70f, 255), 0.35f), 125);
            case PRESET_RTCONFIG:
            default:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.controlBorder(), accent, 0.14f), Math.max(95, Math.round(alphaPct * 145f)));
        }
    }

    private static boolean isDarkPanel(int preset, int topColor) {
        if (preset == PRESET_RTCONFIG) {
            return RTConfigTheme.luminance(topColor) < 0.5f;
        }
        return true;
    }

    private static int captureBoundTexture2D() {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        return GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
    }

    private static void restoreMinecraftGuiState() {
        GlStateManager.disableTexture2D();
        GlStateManager.enableTexture2D();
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
    }

    private static void restoreMinecraftGuiState(int prevTex) {
        restoreMinecraftGuiState();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        // Invalidate GlStateManager's internal cached textureName before restoring prevTex
        GlStateManager.bindTexture(prevTex == 0 ? 1 : 0);
        GlStateManager.bindTexture(prevTex);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
