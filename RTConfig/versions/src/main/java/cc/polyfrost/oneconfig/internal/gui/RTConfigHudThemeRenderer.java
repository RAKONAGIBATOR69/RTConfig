package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

/**
 * Custom HUD renderer for Hotbar presets, glowing sliding slot selection,
 * Health/Absorption Hearts themes, Food bar themes, and XP Bar themes (1.8.9 Forge).
 */
public final class RTConfigHudThemeRenderer {
    private static float smoothSlotX = Float.NaN;
    private static long lastSlotTickMs = 0L;

    private RTConfigHudThemeRenderer() {
    }

    public static boolean isCustomHotbarActive() {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        return cfg.enabled && RTConfigVisualsConfig.hotbarStyle > 0;
    }

    public static boolean isCustomHeartsActive() {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        return cfg.enabled && RTConfigVisualsConfig.heartsTheme > 0;
    }

    public static boolean isCustomFoodActive() {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        return cfg.enabled && RTConfigVisualsConfig.foodTheme > 0;
    }

    public static boolean isCustomXpBarActive() {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        return cfg.enabled && RTConfigVisualsConfig.xpBarTheme > 0;
    }

    public static void renderHotbarBackground(int x, int y, int width, int height) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;

        ScaledResolution sr = new ScaledResolution(mc);
        float anchorX = sr.getScaledWidth() * 0.5f;
        float anchorY = sr.getScaledHeight();
        float s = Math.max(0.25f, RTConfigInterfaceConfig.hotbarScale);
        float ox = RTConfigInterfaceConfig.hotbarOffsetX;
        float oy = RTConfigInterfaceConfig.hotbarOffsetY;

        final float rx = ox + anchorX + (x - anchorX) * s;
        final float ry = oy + anchorY + (y - anchorY) * s;
        final float rw = width * s;
        final float rh = height * s;
        final float radius = Math.max(0f, Math.min(RTConfigVisualsConfig.hotbarCornerRadius * s, rh * 0.5f));
        final int style = RTConfigVisualsConfig.hotbarStyle;
        final float op = Math.max(0.10f, Math.min(1.0f, RTConfigVisualsConfig.hotbarBgOpacity / 100.0f));
        final double timeSec = (System.currentTimeMillis() % 120000L) / 1000.0;

        int prevTex = captureBoundTexture2D();
        try {
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();

                if (style == 6) {
                    // Clear minimalist glass rim only
                    nvg.drawRoundedRect(vg, rx, ry, rw, rh, RTConfigTheme.withAlpha(0xFF0A0D16, 46), radius);
                    nvg.drawHollowRoundRect(vg, rx + 0.5f, ry + 0.5f, rw - 1f, rh - 1f,
                            RTConfigTheme.withAlpha(0xFFFFFFFF, 88), radius, 0.9f);
                } else if (style == 1) {
                    // Theme preset
                    nvg.drawGradientRoundedRect(vg, rx, ry, rw, rh,
                            RTConfigTheme.withAlpha(prof.glassTop, Math.round(215 * op)),
                            RTConfigTheme.withAlpha(prof.glassBot, Math.round(230 * op)),
                            radius, NanoVGHelper.GradientDirection.DOWN);
                    nvg.drawHollowRoundRect(vg, rx + 0.5f, ry + 0.5f, rw - 1f, rh - 1f,
                            RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.30f), 195),
                            radius, 1.05f);
                } else if (style == 2) {
                    // Liquid Glass
                    nvg.drawGradientRoundedRect(vg, rx, ry, rw, rh,
                            RTConfigTheme.withAlpha(0xFF1C2A40, Math.round(170 * op)),
                            RTConfigTheme.withAlpha(0xFF0C101C, Math.round(195 * op)),
                            radius, NanoVGHelper.GradientDirection.DOWN);
                    if (rw > radius * 2.2f + 4f) {
                        nvg.drawLine(vg, rx + Math.max(2f, radius), ry + 0.9f, rx + rw - Math.max(2f, radius), ry + 0.9f, 0.95f,
                                RTConfigTheme.withAlpha(0xFFE0F2FE, Math.round(165 * op)));
                    }
                    nvg.drawHollowRoundRect(vg, rx + 0.5f, ry + 0.5f, rw - 1f, rh - 1f,
                            RTConfigTheme.withAlpha(prof.glowCore, Math.round(160 * op)), radius, 1.0f);
                } else if (style == 3) {
                    // Frosted Glass
                    nvg.drawGradientRoundedRect(vg, rx, ry, rw, rh,
                            RTConfigTheme.withAlpha(0xFF282D3B, Math.round(196 * op)),
                            RTConfigTheme.withAlpha(0xFF161923, Math.round(212 * op)),
                            radius, NanoVGHelper.GradientDirection.DOWN);
                    nvg.drawHollowRoundRect(vg, rx + 0.5f, ry + 0.5f, rw - 1f, rh - 1f,
                            RTConfigTheme.withAlpha(0xFFD8E4F8, Math.round(118 * op)), radius, 1.0f);
                } else if (style == 4) {
                    // Obsidian
                    nvg.drawGradientRoundedRect(vg, rx, ry, rw, rh,
                            RTConfigTheme.withAlpha(0xFF101116, Math.round(230 * op)),
                            RTConfigTheme.withAlpha(0xFF06070A, Math.round(240 * op)),
                            radius, NanoVGHelper.GradientDirection.DOWN);
                    nvg.drawHollowRoundRect(vg, rx + 0.5f, ry + 0.5f, rw - 1f, rh - 1f,
                            RTConfigTheme.withAlpha(prof.primary, Math.round(165 * op)), radius, 1.05f);
                } else if (style == 5) {
                    // Neon
                    nvg.drawRoundedRect(vg, rx - 1.5f, ry - 1.5f, rw + 3f, rh + 3f,
                            RTConfigTheme.withAlpha(prof.primary, 42), radius + 1.5f);
                    nvg.drawGradientRoundedRect(vg, rx, ry, rw, rh,
                            RTConfigTheme.withAlpha(0xFF0D0A14, Math.round(210 * op)),
                            RTConfigTheme.withAlpha(0xFF160E20, Math.round(225 * op)),
                            radius, NanoVGHelper.GradientDirection.DOWN);
                    nvg.drawHollowRoundRect(vg, rx + 0.5f, ry + 0.5f, rw - 1f, rh - 1f,
                            RTConfigTheme.withAlpha(prof.glowCore, 230), radius, 1.25f);
                } else {
                    // RGB
                    int c1 = RTConfigTheme.rainbowColor((float) (timeSec * 65.0), Math.round(215 * op));
                    int c2 = RTConfigTheme.rainbowColor((float) (timeSec * 65.0 + 135.0), Math.round(225 * op));
                    nvg.drawGradientRoundedRect(vg, rx, ry, rw, rh,
                            RTConfigTheme.blend(0xD80A0810, c1, 0.24f),
                            RTConfigTheme.blend(0xE006050A, c2, 0.24f),
                            radius, NanoVGHelper.GradientDirection.RIGHT);
                    nvg.drawHollowRoundRect(vg, rx + 0.5f, ry + 0.5f, rw - 1f, rh - 1f,
                            RTConfigTheme.rainbowColor((float) (timeSec * 65.0 + 60.0), 235), radius, 1.2f);
                }

                // Subtle crisp slot separators between 9 slots
                float slotStep = rw / 9.0f;
                int divCol = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF64748B : 0xFFFFFFFF, style == 6 ? 34 : 28);
                for (int i = 1; i < 9; i++) {
                    float dx = rx + slotStep * i;
                    nvg.drawLine(vg, dx, ry + 4f * s, dx, ry + rh - 4f * s, 0.85f, divCol);
                }
            });
        } finally {
            restoreHudGlState(prevTex);
        }
    }

    public static void renderHotbarSelectedSlot(int x, int y, int width, int height) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;

        long now = System.currentTimeMillis();
        float dt = lastSlotTickMs == 0L ? 0.016f : Math.min(0.08f, Math.max(0.001f, (now - lastSlotTickMs) / 1000.0f));
        lastSlotTickMs = now;

        float targetX = x + 1f;
        if (Float.isNaN(smoothSlotX) || Math.abs(targetX - smoothSlotX) > 190f) {
            smoothSlotX = targetX;
        } else {
            float lerp = 1.0f - (float) Math.exp(-dt * 30.0);
            smoothSlotX += (targetX - smoothSlotX) * lerp;
            if (Math.abs(targetX - smoothSlotX) < 0.15f) smoothSlotX = targetX;
        }

        ScaledResolution sr = new ScaledResolution(mc);
        float anchorX = sr.getScaledWidth() * 0.5f;
        float anchorY = sr.getScaledHeight();
        float s = Math.max(0.25f, RTConfigInterfaceConfig.hotbarScale);
        float ox = RTConfigInterfaceConfig.hotbarOffsetX;
        float oy = RTConfigInterfaceConfig.hotbarOffsetY;

        final float sx = ox + anchorX + (smoothSlotX - anchorX) * s;
        final float sy = oy + anchorY + ((y + 1f) - anchorY) * s;
        final float swBox = 22f * s;
        final float shBox = 22f * s;
        final float radius = Math.max(1f, Math.min(RTConfigVisualsConfig.hotbarCornerRadius * s, shBox * 0.45f));
        final boolean glow = RTConfigVisualsConfig.hotbarSlotGlow;
        final int style = RTConfigVisualsConfig.hotbarStyle;
        final double timeSec = (now % 120000L) / 1000.0;

        int prevTex = captureBoundTexture2D();
        try {
            final RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
            final int prim = (style == 7) ? RTConfigTheme.rainbowColor((float) (timeSec * 80.0), 255) : prof.primary;
            final int core = (style == 7) ? RTConfigTheme.rainbowColor((float) (timeSec * 80.0 + 90.0), 255) : prof.glowCore;

            if (glow && RTConfigShaderPipeline.isAvailable()) {
                RTConfigShaderPipeline.renderAdditiveBloom(sx, sy, swBox, shBox, radius, prim, core, 0.56f, 5.5f * s);
            }

            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                if (glow) {
                    nvg.drawHollowRoundRect(vg, sx - 1.0f, sy - 1.0f, swBox + 2.0f, shBox + 2.0f,
                            RTConfigTheme.withAlpha(prim, 82), radius + 1.0f, 1.4f);
                }
                nvg.drawGradientRoundedRect(vg, sx, sy, swBox, shBox,
                        RTConfigTheme.withAlpha(core, glow ? 54 : 34),
                        RTConfigTheme.withAlpha(prim, glow ? 34 : 20),
                        radius, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawHollowRoundRect(vg, sx + 0.5f, sy + 0.5f, swBox - 1f, shBox - 1f,
                        RTConfigTheme.withAlpha(RTConfigTheme.blend(core, 0xFFFFFFFF, 0.48f), 240),
                        radius, 1.35f);
            });
        } finally {
            restoreHudGlState(prevTex);
        }
    }

    public static void renderCustomHearts(int screenW, int screenH, int leftHeight) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.theWorld == null) return;
        EntityPlayer player = mc.thePlayer;

        int theme = RTConfigVisualsConfig.heartsTheme;
        if (theme <= 0) return;

        int health = MathHelper.ceiling_float_int(player.getHealth());
        float absorb = MathHelper.ceiling_float_int(player.getAbsorptionAmount());
        float maxHp = Math.max(2f, player.getMaxHealth());
        int healthRows = MathHelper.ceiling_float_int((maxHp + absorb) / 2.0F / 10.0F);
        int rowHeight = Math.max(10 - (healthRows - 2), 3);

        boolean poison = player.isPotionActive(Potion.poison);
        boolean wither = player.isPotionActive(Potion.wither);
        int regenIdx = player.isPotionActive(Potion.regeneration) ? (mc.ingameGUI.getUpdateCounter() % 25) : -1;
        boolean lowHp = health <= 4;

        final int baseLeft = screenW / 2 - 91;
        final int baseTop = screenH - leftHeight;
        final int totalSlots = MathHelper.ceiling_float_int((maxHp + absorb) / 2.0F);
        final int regHeartSlots = MathHelper.ceiling_float_int(maxHp / 2.0F);
        final double timeSec = (System.currentTimeMillis() % 120000L) / 1000.0;

        int prevTex = captureBoundTexture2D();
        try {
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();

                for (int i = totalSlots - 1; i >= 0; --i) {
                    int row = MathHelper.ceiling_float_int((float) (i + 1) / 10.0F) - 1;
                    float x = baseLeft + (i % 10) * 8.0f;
                    float y = baseTop - row * rowHeight;

                    if (lowHp) {
                        y += (float) Math.sin(timeSec * 22.0 + i * 1.4) * 1.0f;
                    }
                    if (i == regenIdx) {
                        y -= 2.0f;
                    }

                    boolean isAbsorb = i >= regHeartSlots;
                    int halfState; // 0 = empty, 1 = half, 2 = full
                    if (isAbsorb) {
                        int absHp = Math.round(absorb);
                        int absIdx = i - regHeartSlots;
                        int val = absHp - absIdx * 2;
                        halfState = val >= 2 ? 2 : (val == 1 ? 1 : 0);
                    } else {
                        int val = health - i * 2;
                        halfState = val >= 2 ? 2 : (val == 1 ? 1 : 0);
                    }

                    drawThemedHeart(nvg, vg, x, y, theme, halfState, isAbsorb, poison, wither, prof, timeSec);
                }
            });
        } finally {
            restoreHudGlState(prevTex);
        }
    }

    private static void drawThemedHeart(NanoVGHelper nvg, long vg, float x, float y, int theme,
                                        int halfState, boolean absorb, boolean poison, boolean wither,
                                        RTConfigMenuThemeFX.ThemeVisualProfile prof, double timeSec) {
        float cx = x + 4.2f;
        float cy = y + 4.3f;
        float r = 2.05f;

        int rimCol;
        int emptyCol;
        int fillCol;
        int sheenCol = 0xAAFFFFFF;

        if (theme == 1) {
            // Terrarian: gilded ornate frame with vibrant ruby/gold crystal heart
            rimCol = absorb ? 0xFFFDE047 : 0xFFD97706;
            emptyCol = 0xAA1C1214;
            if (wither) {
                fillCol = 0xFF3F3F46;
            } else if (poison) {
                fillCol = 0xFF65A30D;
            } else if (absorb) {
                fillCol = 0xFFFACC15;
            } else {
                fillCol = 0xFFEF4444;
            }
        } else if (theme == 2) {
            // Amethyst: crystalline glowing facets
            rimCol = absorb ? 0xFFFDE047 : RTConfigTheme.withAlpha(prof.glowCore, 235);
            emptyCol = 0x99120B1F;
            if (wither) {
                fillCol = 0xFF52525B;
            } else if (poison) {
                fillCol = 0xFF4ADE80;
            } else if (absorb) {
                fillCol = 0xFFFB923C;
            } else {
                fillCol = RTConfigTheme.blend(prof.primary, prof.glowCore, 0.35f);
            }
        } else {
            // Minimal Glass
            rimCol = absorb ? 0xE8FACC15 : 0xD0E2E8F0;
            emptyCol = 0x550F172A;
            if (wither) {
                fillCol = 0xCC52525B;
            } else if (poison) {
                fillCol = 0xDD4ADE80;
            } else if (absorb) {
                fillCol = 0xEEFACC15;
            } else {
                fillCol = RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFFFB7185, prof.primary, 0.25f), 235);
            }
        }

        // Outer heart backdrop + rim
        paintHeartSilhouette(nvg, vg, cx, cy, r + 0.55f, rimCol, false);
        paintHeartSilhouette(nvg, vg, cx, cy, r, emptyCol, false);

        if (halfState > 0) {
            boolean halfOnly = (halfState == 1);
            paintHeartSilhouette(nvg, vg, cx, cy, r - 0.15f, fillCol, halfOnly);
            // Crisp specular glint on upper-left lobe
            nvg.drawCircle(vg, cx - r * 0.68f, cy - r * 0.42f, 0.85f, sheenCol);
        }

        if (theme == 2 && halfState == 2) {
            float pulse = 0.65f + 0.35f * (float) Math.sin(timeSec * 3.0);
            nvg.drawTriangle(vg, cx, cy - r * 0.1f, cx - r * 0.55f, cy + r * 0.25f, cx + r * 0.55f, cy + r * 0.25f,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(pulse * 52f)));
        }
    }

    private static void paintHeartSilhouette(NanoVGHelper nvg, long vg, float cx, float cy, float r, int color, boolean leftHalfOnly) {
        float lx = cx - r * 0.72f;
        float rx = cx + r * 0.72f;
        float topY = cy - r * 0.45f;
        float tipY = cy + r * 1.48f;
        float midY = cy + r * 0.12f;

        if (leftHalfOnly) {
            nvg.drawCircle(vg, lx, topY, r, color);
            nvg.drawTriangle(vg, lx - r * 0.88f, topY + r * 0.25f, cx, topY + r * 0.1f, cx, tipY, color);
        } else {
            nvg.drawCircle(vg, lx, topY, r, color);
            nvg.drawCircle(vg, rx, topY, r, color);
            nvg.drawTriangle(vg, lx - r * 0.88f, midY - r * 0.15f, rx + r * 0.88f, midY - r * 0.15f, cx, tipY, color);
        }
    }

    public static void renderCustomFood(int screenW, int screenH, int rightHeight) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.theWorld == null) return;
        EntityPlayer player = mc.thePlayer;

        final int theme = RTConfigVisualsConfig.foodTheme;
        if (theme <= 0) return;

        final int foodLevel = player.getFoodStats().getFoodLevel();
        final boolean hungerEffect = player.isPotionActive(Potion.hunger);
        final boolean lowSaturation = player.getFoodStats().getSaturationLevel() <= 0.0F;
        final boolean jitterTick = lowSaturation && (mc.ingameGUI.getUpdateCounter() % (foodLevel * 3 + 1) == 0);
        final int baseRight = screenW / 2 + 91;
        final int baseTop = screenH - rightHeight;
        final double timeSec = (System.currentTimeMillis() % 120000L) / 1000.0;

        int prevTex = captureBoundTexture2D();
        try {
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();

                for (int i = 0; i < 10; i++) {
                    float x = baseRight - i * 8.0f - 9.0f;
                    float y = baseTop;
                    if (jitterTick) {
                        y += (float) Math.sin(timeSec * 24.0 + i * 1.7) * 0.9f;
                    }

                    int idx = i * 2 + 1;
                    int halfState = (idx < foodLevel) ? 2 : (idx == foodLevel ? 1 : 0);
                    drawThemedFoodIcon(nvg, vg, x, y, theme, halfState, hungerEffect, prof, timeSec);
                }
            });
        } finally {
            restoreHudGlState(prevTex);
        }
    }

    private static void drawThemedFoodIcon(NanoVGHelper nvg, long vg, float x, float y, int theme,
                                           int halfState, boolean hunger,
                                           RTConfigMenuThemeFX.ThemeVisualProfile prof, double timeSec) {
        float cx = x + 4.4f;
        float cy = y + 4.5f;
        float r = 3.25f;

        int rimCol;
        int emptyCol;
        int fillCol;

        if (theme == 1) {
            // Terrarian: gilded bronze frame + rich roasted amber-crimson drumstick orb
            rimCol = 0xFFD97706;
            emptyCol = 0xAA1C1210;
            fillCol = hunger ? 0xFF65A30D : 0xFFF97316;
        } else if (theme == 2) {
            // Amethyst: luminous crystalline food jewel
            rimCol = RTConfigTheme.withAlpha(prof.glowCore, 235);
            emptyCol = 0x99120B1F;
            fillCol = hunger ? 0xFF4ADE80 : RTConfigTheme.blend(prof.secondary, 0xFFF59E0B, 0.35f);
        } else {
            // Glass: sleek translucent hunger orb
            rimCol = 0xD0E2E8F0;
            emptyCol = 0x550F172A;
            fillCol = hunger ? 0xDD4ADE80 : 0xEEFB923C;
        }

        if (theme == 2) {
            // Faceted crystal diamond gem icon
            nvg.drawTriangle(vg, cx, cy - r - 0.6f, cx - r - 0.5f, cy, cx + r + 0.5f, cy, rimCol);
            nvg.drawTriangle(vg, cx, cy + r + 0.6f, cx - r - 0.5f, cy, cx + r + 0.5f, cy, rimCol);
            nvg.drawTriangle(vg, cx, cy - r + 0.2f, cx - r + 0.2f, cy, cx + r - 0.2f, cy, emptyCol);
            nvg.drawTriangle(vg, cx, cy + r - 0.2f, cx - r + 0.2f, cy, cx + r - 0.2f, cy, emptyCol);
            if (halfState == 2) {
                nvg.drawTriangle(vg, cx, cy - r + 0.35f, cx - r + 0.35f, cy, cx + r - 0.35f, cy, fillCol);
                nvg.drawTriangle(vg, cx, cy + r - 0.35f, cx - r + 0.35f, cy, cx + r - 0.35f, cy, fillCol);
                nvg.drawCircle(vg, cx - 0.7f, cy - 0.9f, 0.75f, 0xCCFFFFFF);
            } else if (halfState == 1) {
                // Right half filled (hunger drains left-to-right)
                nvg.drawTriangle(vg, cx, cy - r + 0.35f, cx, cy, cx + r - 0.35f, cy, fillCol);
                nvg.drawTriangle(vg, cx, cy + r - 0.35f, cx, cy, cx + r - 0.35f, cy, fillCol);
            }
        } else {
            // Rounded crimson/amber meat drumstick capsule
            nvg.drawCircle(vg, cx, cy, r + 0.45f, rimCol);
            nvg.drawCircle(vg, cx, cy, r - 0.15f, emptyCol);
            if (halfState == 2) {
                nvg.drawCircle(vg, cx, cy, r - 0.35f, fillCol);
                nvg.drawCircle(vg, cx - r * 0.28f, cy - r * 0.28f, 0.85f, 0xB8FFFFFF);
                // Small bone handle glint at bottom-left for Terrarian silhouette
                nvg.drawCircle(vg, cx - r * 0.65f, cy + r * 0.65f, 0.95f, 0xFFE2E8F0);
            } else if (halfState == 1) {
                nvg.drawTriangle(vg, cx, cy - r + 0.35f, cx + r - 0.2f, cy, cx, cy + r - 0.35f, fillCol);
                nvg.drawCircle(vg, cx + r * 0.30f, cy, r * 0.42f, fillCol);
            }
        }
    }

    public static void renderCustomXpBar(int screenW, int screenH) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return;
        int theme = RTConfigVisualsConfig.xpBarTheme;
        if (theme <= 0) return;

        final float x = screenW * 0.5f - 91f;
        final float y = screenH - 29f;
        final float w = 182f;
        final float h = 5.2f;
        final float frac = Math.max(0f, Math.min(1f, mc.thePlayer.experience));
        final double timeSec = (System.currentTimeMillis() % 120000L) / 1000.0;

        int prevTex = captureBoundTexture2D();
        try {
            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                RTConfigMenuThemeFX.ThemeVisualProfile prof = RTConfigMenuThemeFX.getActiveProfile();
                float r = (theme == 1) ? 1.8f : h * 0.5f;

                if (theme == 1) {
                    // Terrarian: gilded bronze border + glowing emerald/aqua mana fill + notch ticks
                    nvg.drawRoundedRect(vg, x, y, w, h, 0xCC120E14, r);
                    if (frac > 0.005f) {
                        float fw = Math.max(h, w * frac);
                        nvg.drawGradientRoundedRect(vg, x, y, fw, h,
                                0xFF10B981, 0xFF38BDF8, r, NanoVGHelper.GradientDirection.RIGHT);
                    }
                    nvg.drawHollowRoundRect(vg, x + 0.3f, y + 0.3f, w - 0.6f, h - 0.6f, 0xFFD97706, r, 0.95f);
                    for (int i = 1; i < 10; i++) {
                        float nx = x + (w / 10f) * i;
                        nvg.drawLine(vg, nx, y + 0.8f, nx, y + h - 0.8f, 0.7f, 0x48FFFFFF);
                    }
                } else if (theme == 2) {
                    // Amethyst: radiant glowing glass track
                    nvg.drawRoundedRect(vg, x - 1.2f, y - 1.2f, w + 2.4f, h + 2.4f,
                            RTConfigTheme.withAlpha(prof.primary, 40), r + 1.2f);
                    nvg.drawRoundedRect(vg, x, y, w, h, 0x990D0918, r);
                    if (frac > 0.005f) {
                        float fw = Math.max(h, w * frac);
                        nvg.drawGradientRoundedRect(vg, x, y, fw, h,
                                RTConfigTheme.withAlpha(prof.primary, 245),
                                RTConfigTheme.withAlpha(prof.glowCore, 255),
                                r, NanoVGHelper.GradientDirection.RIGHT);
                        // Subtle moving highlight bead near tip
                        float tipX = x + fw - 2.5f;
                        float pulse = 0.65f + 0.35f * (float) Math.sin(timeSec * 4.0);
                        nvg.drawCircle(vg, tipX, y + h * 0.5f, 1.9f, RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(180 * pulse)));
                    }
                    nvg.drawHollowRoundRect(vg, x + 0.3f, y + 0.3f, w - 0.6f, h - 0.6f,
                            RTConfigTheme.withAlpha(prof.glowCore, 165), r, 0.85f);
                } else {
                    // Minimal Glass
                    nvg.drawRoundedRect(vg, x, y, w, h, 0x700B1120, r);
                    if (frac > 0.005f) {
                        float fw = Math.max(h, w * frac);
                        nvg.drawGradientRoundedRect(vg, x, y, fw, h,
                                0xEE4ADE80, 0xEE22D3EE, r, NanoVGHelper.GradientDirection.RIGHT);
                    }
                    nvg.drawHollowRoundRect(vg, x + 0.3f, y + 0.3f, w - 0.6f, h - 0.6f, 0x99E2E8F0, r, 0.8f);
                }
            });
        } finally {
            restoreHudGlState(prevTex);
        }
    }

    private static int captureBoundTexture2D() {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        return GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
    }

    private static void restoreHudGlState(int prevTex) {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(prevTex == 0 ? 1 : 0);
        GlStateManager.bindTexture(prevTex);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.disableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
