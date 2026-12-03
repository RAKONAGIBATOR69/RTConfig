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
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * Custom Inventory & Container Theme Renderer for 1.8.9 Forge:
 * - Replaces vanilla gray container backgrounds & slots with theme-synced RTConfig / Glass / Obsidian / Neon styles
 * - Supports custom PNG/JPG/GIF wallpaper inside inventory panels
 * - Styles InventoryEffectRenderer active potion cards to match
 * - Adapts unreadable 0x404040 container labels onto dark or light themes
 * - Renders a Badlion-style RTConfig top brand header with clickable quick-settings gear button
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

    private static boolean foregroundPass = false;
    private static GuiContainer activeFrameContainer = null;

    // Cached clickable bounds (in MC ScaledResolution coordinates) for the top RTConfig brand bar
    private static GuiContainer lastHeaderGui = null;
    private static float lastHeaderX = -1f;
    private static float lastHeaderY = -1f;
    private static float lastHeaderW = 0f;
    private static float lastHeaderH = 0f;
    private static long lastHeaderFrameMs = 0L;

    private RTConfigInventoryRenderer() {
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
     * Replaces vanilla GuiScreen.drawDefaultBackground() on styled containers with a smooth themed backdrop.
     *
     * @return true to cancel vanilla drawDefaultBackground()
     */
    public static boolean renderScreenBackdrop(GuiContainer gui) {
        if (!isActiveFor(gui)) return false;
        if (!RTConfigVisualsConfig.inventoryDarkenBackground || RTConfigVisualsConfig.inventoryBackgroundDim <= 0) {
            return true;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return false;
        ScaledResolution sr = new ScaledResolution(mc);
        float w = sr.getScaledWidth();
        float h = sr.getScaledHeight();

        float dimFactor = Math.max(0f, Math.min(0.92f, RTConfigVisualsConfig.inventoryBackgroundDim / 100f));
        int preset = RTConfigVisualsConfig.inventoryStylePreset;
        if (preset == PRESET_TRANSPARENT) {
            return true;
        }
        int baseBg = preset == PRESET_RTCONFIG
                ? RTConfigTheme.bgMain()
                : 0xFF0A080C;
        if (RTConfigTheme.luminance(baseBg) > 0.5f) {
            baseBg = 0xFF141016;
        }
        int accent = getEffectiveAccent(preset);
        int topCol = RTConfigTheme.withAlpha(baseBg, Math.round(dimFactor * 235f));
        int botCol = RTConfigTheme.withAlpha(RTConfigTheme.blend(baseBg, accent, 0.14f), Math.round(dimFactor * 255f));

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper.INSTANCE.drawGradientRoundedRect(vg, 0f, 0f, w, h, topCol, botCol, 0f, NanoVGHelper.GradientDirection.DOWN);
        });
        restoreMinecraftGuiState();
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

        // InventoryEffectRenderer active potion card background (140x32 at tex 0,166)
        if (texX == 0 && texY == 166 && w == 140 && h == 32 && RTConfigVisualsConfig.inventoryStylePreset != PRESET_VANILLA) {
            drawStyledPotionCard(x, y, w, h);
            restoreMinecraftGuiState();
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

        // GuiChest draws its bottom half separately at texX=0, texY=126, w=xSize, h=96 -> skip because main draw already covers ySize
        if (gui instanceof GuiChest && x == guiLeft && texX == 0 && texY == 126 && w == xSize && h == 96) {
            return true;
        }

        // Main panel draw (all standard 1.8.9 containers call drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ...))
        if (x == guiLeft && y == guiTop && texX == 0 && texY == 0 && w == xSize) {
            drawStyledContainerPanel(gui, guiLeft, guiTop, xSize, ySize, acc.rtconfig$getInventorySlots());
            restoreMinecraftGuiState();
            return true;
        }

        return false;
    }

    private static void drawStyledPotionCard(int x, int y, int w, int h) {
        int preset = RTConfigVisualsConfig.inventoryStylePreset;
        if (preset == PRESET_TRANSPARENT) {
            return;
        }
        int accent = getEffectiveAccent(preset);
        float alphaPct = Math.max(0.25f, Math.min(1f, RTConfigVisualsConfig.inventoryOpacity / 100f));
        float r = Math.min(8f, Math.max(3f, RTConfigVisualsConfig.inventoryCornerRadius * 0.7f));
        int bgTop = resolvePanelTopColor(preset, accent, alphaPct);
        int bgBot = resolvePanelBottomColor(preset, accent, alphaPct);
        int border = resolvePanelBorderColor(preset, accent, alphaPct);

        // Prevent vanilla 140px-wide effect box from overlapping the left edge / armor slots of GuiInventory
        float drawW = Math.min(w, 118f);
        if (activeFrameContainer instanceof IRtGuiContainerAccess) {
            int guiLeft = ((IRtGuiContainerAccess) activeFrameContainer).rtconfig$getGuiLeft();
            if (x < guiLeft) {
                drawW = Math.max(88f, Math.min(drawW, (guiLeft - 6f) - x));
            }
        }
        final float finalW = drawW;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            if (preset == PRESET_FULL_RGB) {
                nvg.drawGradientRoundedRect(vg, x, y, finalW, h, bgTop, bgBot, r, NanoVGHelper.GradientDirection.RIGHT);
            } else {
                nvg.drawGradientRoundedRect(vg, x, y, finalW, h, bgTop, bgBot, r, NanoVGHelper.GradientDirection.DOWN);
            }
            nvg.drawHollowRoundRect(vg, x, y, finalW, h, border, r, 1f);
            nvg.drawRoundedRect(vg, x + 3f, y + 6f, 2f, h - 12f, RTConfigTheme.withAlpha(accent, 230), 1f);
        });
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
        String customBgPath = RTConfigVisualsConfig.inventoryCustomBgPath;
        float customBgAlpha = Math.max(0.08f, Math.min(1f, RTConfigVisualsConfig.inventoryCustomBgOpacity / 100f));

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;

            // 1. Main container fill (skip for Fully Transparent)
            if (preset != PRESET_TRANSPARENT) {
                if (preset == PRESET_FULL_RGB) {
                    nvg.drawGradientRoundedRect(vg, gx, gy, gw, gh, bgTop, bgBot, radius, NanoVGHelper.GradientDirection.RIGHT);
                } else {
                    nvg.drawGradientRoundedRect(vg, gx, gy, gw, gh, bgTop, bgBot, radius, NanoVGHelper.GradientDirection.DOWN);
                }
            }

            // 2. Optional user-chosen PNG/JPG/GIF wallpaper
            if (preset != PRESET_TRANSPARENT && customBgPath != null && !customBgPath.trim().isEmpty()) {
                if (nvg.drawFileImageCover(vg, "rtconfig_inventory_bg", customBgPath, gx, gy, gw, gh, radius, customBgAlpha, 768)) {
                    int scrimBase = darkPanel ? 0xFF0A080C : 0xFFF4EFF2;
                    int scrimAlpha = Math.round(Math.max(0.18f, Math.min(0.55f, 0.50f - customBgAlpha * 0.25f)) * 255f);
                    nvg.drawRoundedRect(vg, gx, gy, gw, gh, RTConfigTheme.withAlpha(scrimBase, scrimAlpha), radius);
                }
            }

            // 3. Glass sheen / Neon accent top rim
            if (preset == PRESET_LIQUID_GLASS || preset == PRESET_FROSTED_GLASS) {
                nvg.drawGradientRoundedRect(
                        vg,
                        gx + 1f, gy + 1f, gw - 2f, Math.min(34f, gh * 0.22f),
                        0x24FFFFFF, 0x00FFFFFF,
                        Math.max(0f, radius - 1f),
                        NanoVGHelper.GradientDirection.DOWN
                );
            } else if (preset == PRESET_NEON) {
                nvg.drawRoundedRect(vg, gx + 14f, gy + 0.5f, gw - 28f, 1.5f, RTConfigTheme.withAlpha(accent, 235), 0.75f);
            }

            // 4. Outer border (clean hairline outline; skip when Fully Transparent)
            if (preset != PRESET_TRANSPARENT) {
                float borderThick = (preset == PRESET_NEON || preset == PRESET_FULL_RGB) ? 1.3f : 1.0f;
                nvg.drawHollowRoundRect(vg, gx, gy, gw, gh, borderCol, radius, borderThick);
            }

            // 5. Player model showcase box & 2x2 craft arrow on GuiInventory
            if (gui instanceof GuiInventory) {
                if (preset != PRESET_TRANSPARENT) {
                    float boxR = Math.min(6f, Math.max(2f, radius * 0.6f));
                    int pedFill = darkPanel ? 0x55050407 : 0x22000000;
                    int pedBorder = RTConfigTheme.withAlpha(borderCol, 145);
                    nvg.drawRoundedRect(vg, gx + 25f, gy + 7f, 54f, 72f, pedFill, boxR);
                    nvg.drawHollowRoundRect(vg, gx + 25f, gy + 7f, 54f, 72f, pedBorder, boxR, 1f);
                }
                drawCraftArrow(nvg, vg, gx + 125f, gy + 44f, (preset == PRESET_TRANSPARENT || darkPanel) ? 0xBBFFFFFF : 0xAA2A2026);
            } else if (gui instanceof GuiCrafting) {
                drawCraftArrow(nvg, vg, gx + 92f, gy + 43f, (preset == PRESET_TRANSPARENT || darkPanel) ? 0xBBFFFFFF : 0xAA2A2026);
            }

            // 6. Subtle divider above hotbar row on standard containers
            if (preset != PRESET_TRANSPARENT && gh >= 160 && !(gui instanceof GuiContainerCreative)) {
                int divCol = darkPanel ? 0x1EFFFFFF : 0x1A000000;
                nvg.drawLine(vg, gx + 8f, gy + gh - 28.5f, gx + gw - 8f, gy + gh - 28.5f, 1f, divCol);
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
    }

    private static void drawCraftArrow(NanoVGHelper nvg, long vg, float cx, float cy, int color) {
        nvg.drawLine(vg, cx - 7f, cy, cx + 2f, cy, 1.6f, color);
        nvg.drawTriangle(vg, cx + 1f, cy - 3.6f, cx + 7f, cy, cx + 1f, cy + 3.6f, color);
    }

    private static void drawStyledSlot(NanoVGHelper nvg, long vg, float sx, float sy, float sw, float sh,
                                       int slotStyle, float slotRadius, int accent, boolean darkPanel) {
        switch (slotStyle) {
            case SLOT_FROSTED_ROUNDED: {
                int top = darkPanel ? 0x1CFFFFFF : 0x45FFFFFF;
                int bot = darkPanel ? 0x0CFFFFFF : 0x20FFFFFF;
                int rim = darkPanel ? 0x36FFFFFF : 0x55000000;
                nvg.drawGradientRoundedRect(vg, sx, sy, sw, sh, top, bot, slotRadius, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, sx, sy, sw, sh, rim, slotRadius, 0.9f);
                break;
            }
            case SLOT_ACCENT_OUTLINE: {
                int fill = darkPanel ? 0x62060508 : 0x22000000;
                int rim = RTConfigTheme.withAlpha(accent, 118);
                nvg.drawRoundedRect(vg, sx, sy, sw, sh, fill, slotRadius);
                nvg.drawHollowRoundRect(vg, sx, sy, sw, sh, rim, slotRadius, 0.95f);
                break;
            }
            case SLOT_MINIMAL_GRID: {
                int fill = darkPanel ? 0x42000000 : 0x16000000;
                int rim = darkPanel ? 0x12FFFFFF : 0x16000000;
                nvg.drawRoundedRect(vg, sx, sy, sw, sh, fill, slotRadius);
                nvg.drawHollowRoundRect(vg, sx, sy, sw, sh, rim, slotRadius, 0.75f);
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
                int fill = darkPanel ? 0x66050407 : 0x1A000000;
                int rim = darkPanel ? 0x22FFFFFF : 0x28000000;
                nvg.drawRoundedRect(vg, sx, sy, sw, sh, fill, slotRadius);
                nvg.drawHollowRoundRect(vg, sx, sy, sw, sh, rim, slotRadius, 0.9f);
                break;
            }
        }
    }

    /**
     * Draws the Badlion-style RTConfig top brand header above the inventory with logo, title, and settings icon.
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
        float topClearance = (gui instanceof GuiContainerCreative) ? 30f : 0f;

        float bx, by, bw, bh, br;
        if (style == 1) {
            // Attached Header matching panel width
            bw = xSize;
            bh = 23f;
            bx = guiLeft;
            by = Math.max(4f, guiTop - topClearance - bh - 3f);
            br = Math.min(10f, Math.max(4f, RTConfigVisualsConfig.inventoryCornerRadius));
        } else if (style == 2) {
            // Minimal Floating
            bw = 112f;
            bh = 20f;
            bx = guiLeft + (xSize - bw) * 0.5f;
            by = Math.max(4f, guiTop - topClearance - bh - 6f);
            br = 10f;
        } else {
            // 0 = Sleek Pill (Badlion style)
            bw = 128f;
            bh = 22f;
            bx = guiLeft + (xSize - bw) * 0.5f;
            by = Math.max(4f, guiTop - topClearance - bh - 7f);
            br = 11f;
        }

        lastHeaderGui = gui;
        lastHeaderX = bx;
        lastHeaderY = by;
        lastHeaderW = bw;
        lastHeaderH = bh;
        lastHeaderFrameMs = System.currentTimeMillis();

        boolean hovered = mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + bh;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            int bgTop = RTConfigTheme.withAlpha(RTConfigTheme.bgSidebar(), style == 2 ? (hovered ? 175 : 85) : 235);
            int bgBot = RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), style == 2 ? (hovered ? 175 : 85) : 235);
            int border = hovered
                    ? RTConfigTheme.withAlpha(accent, 225)
                    : RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.controlBorder(), accent, 0.35f), style == 2 ? 120 : 195);

            if (style == 1) {
                nvg.drawRoundedRectVaried(vg, bx, by, bw, bh, bgTop, br, br, 4f, 4f);
                nvg.drawHollowRoundRect(vg, bx, by, bw, bh, border, 6f, 1f);
            } else {
                nvg.drawGradientRoundedRect(vg, bx, by, bw, bh, bgTop, bgBot, br, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, bx, by, bw, bh, border, br, 1f);
            }

            float iconSize = 13f;
            float iconX = style == 1 ? bx + 9f : bx + 10f;
            float iconY = by + (bh - iconSize) * 0.5f;
            nvg.drawSvg(vg, SVGs.ONECONFIG_HEAD_DARK, iconX, iconY, iconSize, iconSize, accent);

            float textX = iconX + iconSize + 6f;
            float textY = by + bh * 0.5f + 0.5f;
            int titleColor = style == 2 && RTConfigTheme.luminance(RTConfigTheme.bgMain()) > 0.5f
                    ? 0xFFFFFFFF
                    : RTConfigTheme.text100();
            nvg.drawText(vg, "RTConfig", textX, textY, titleColor, 11.5f, Fonts.BOLD);

            // Settings gear button on the right side of the header
            float gearSize = 11f;
            float gearBtnX = bx + bw - 22f;
            float gearBtnY = by + (bh - 16f) * 0.5f;
            if (hovered) {
                nvg.drawRoundedRect(vg, gearBtnX, gearBtnY, 16f, 16f, RTConfigTheme.withAlpha(accent, 55), 5f);
            }
            nvg.drawLine(vg, gearBtnX - 4f, by + 5f, gearBtnX - 4f, by + bh - 5f, 1f, RTConfigTheme.withAlpha(RTConfigTheme.divider(), 190));
            nvg.drawSvg(vg, SVGs.GEAR_SIX_FILL, gearBtnX + 2.5f, by + (bh - gearSize) * 0.5f, gearSize, gearSize,
                    hovered ? accent : RTConfigTheme.text75());
        });
        restoreMinecraftGuiState();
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
        // Glass, Obsidian, Neon, Clean Transparent are dark-tinted surfaces -> light crisp label
        return 0x00EDE7F0 | alpha;
    }

    private static int getEffectiveAccent(int preset) {
        if (preset == PRESET_FULL_RGB) {
            return RTConfigTheme.rainbowColor(0f, 255);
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
                return RTConfigTheme.withAlpha(0xFF1A1622, Math.round(alphaPct * 200f));
            case PRESET_FROSTED_GLASS:
                return RTConfigTheme.withAlpha(0xFF282230, Math.round(alphaPct * 218f));
            case PRESET_OBSIDIAN:
                return RTConfigTheme.withAlpha(0xFF0B090D, Math.round(alphaPct * 246f));
            case PRESET_NEON:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF100C14, accent, 0.16f), Math.round(alphaPct * 238f));
            case PRESET_TRANSPARENT:
                return 0x00000000;
            case PRESET_FULL_RGB:
                return RTConfigTheme.blend(RTConfigTheme.rainbowColor(0f, Math.round(alphaPct * 225f)), 0xCC0D0A10, 0.30f);
            case PRESET_RTCONFIG:
            default:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgCard(), RTConfigTheme.bgMain(), 0.25f), a);
        }
    }

    private static int resolvePanelBottomColor(int preset, int accent, float alphaPct) {
        int a = Math.round(alphaPct * 255f);
        switch (preset) {
            case PRESET_LIQUID_GLASS:
                return RTConfigTheme.withAlpha(0xFF0E0C14, Math.round(alphaPct * 218f));
            case PRESET_FROSTED_GLASS:
                return RTConfigTheme.withAlpha(0xFF18141F, Math.round(alphaPct * 226f));
            case PRESET_OBSIDIAN:
                return RTConfigTheme.withAlpha(0xFF050406, Math.round(alphaPct * 250f));
            case PRESET_NEON:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF08060B, accent, 0.08f), Math.round(alphaPct * 244f));
            case PRESET_TRANSPARENT:
                return 0x00000000;
            case PRESET_FULL_RGB:
                return RTConfigTheme.blend(RTConfigTheme.rainbowColor(135f, Math.round(alphaPct * 235f)), 0xCC09070C, 0.30f);
            case PRESET_RTCONFIG:
            default:
                return RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), a);
        }
    }

    private static int resolvePanelBorderColor(int preset, int accent, float alphaPct) {
        switch (preset) {
            case PRESET_LIQUID_GLASS:
                return 0x48FFFFFF;
            case PRESET_FROSTED_GLASS:
                return 0x58FFFFFF;
            case PRESET_OBSIDIAN:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF2B242F, accent, 0.25f), 210);
            case PRESET_NEON:
                return RTConfigTheme.withAlpha(accent, 235);
            case PRESET_TRANSPARENT:
                return 0x00000000;
            case PRESET_FULL_RGB:
                return RTConfigTheme.rainbowColor(70f, 245);
            case PRESET_RTCONFIG:
            default:
                return RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.controlBorder(), accent, 0.30f), Math.max(150, Math.round(alphaPct * 255f)));
        }
    }

    private static boolean isDarkPanel(int preset, int topColor) {
        if (preset == PRESET_RTCONFIG) {
            return RTConfigTheme.luminance(topColor) < 0.5f;
        }
        return true;
    }

    private static void restoreMinecraftGuiState() {
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.enableAlpha();
        GlStateManager.disableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
