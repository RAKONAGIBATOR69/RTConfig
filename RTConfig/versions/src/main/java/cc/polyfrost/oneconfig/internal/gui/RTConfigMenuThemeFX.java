package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigOptimizationConfig;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;

import java.util.Locale;
import java.util.Random;

/**
 * Shared Theme Atmosphere, Particle Field, Ornamental Vectors & Glowing Glass Button Engine
 * for RTConfig's Custom Main Menu, Universal Submenus, and Loading Screens.
 *
 * Tailored per-theme visual profiles for all 8 presets + custom palettes:
 *  0 Crimson Nocturne : rising volcanic embers & ruby sparks
 *  1 Obsidian Mono    : drifting silver frost motes & crisp graphite stars
 *  2 Azure Cobalt     : falling cryo ice crystals & cyan snow shimmer
 *  3 Velvet Amethyst  : floating violet crystal shards & arcane 4-point sparkles
 *  4 Jade Emerald     : bioluminescent emerald fireflies & forest spores
 *  5 Alabaster Light  : daylight pearl bokeh & rose-gold sunbeam sparkles
 *  6 Prismatic RGB    : shifting spectrum stars & chromatic prism shards
 *  7 Crystal Glass    : diamond refractions, frosted bokeh & luminous glints
 */
public final class RTConfigMenuThemeFX {

    public static final int STYLE_EMBER = 0;
    public static final int STYLE_MONO_STAR = 1;
    public static final int STYLE_ICE_CRYSTAL = 2;
    public static final int STYLE_AMETHYST_SHARD = 3;
    public static final int STYLE_FIREFLY = 4;
    public static final int STYLE_DAYLIGHT_PRISM = 5;
    public static final int STYLE_PRISMATIC_RGB = 6;
    public static final int STYLE_DIAMOND_GLASS = 7;

    public static final class ThemeVisualProfile {
        public final int style;
        public final int primary;
        public final int secondary;
        public final int glowCore;
        public final int mistBottom;
        public final int glassTop;
        public final int glassBot;
        public final int hoverTop;
        public final int hoverBot;
        public final boolean lightSurface;

        ThemeVisualProfile(int style, int primary, int secondary, int glowCore, int mistBottom,
                           int glassTop, int glassBot, int hoverTop, int hoverBot, boolean lightSurface) {
            this.style = style;
            this.primary = primary;
            this.secondary = secondary;
            this.glowCore = glowCore;
            this.mistBottom = mistBottom;
            this.glassTop = glassTop;
            this.glassBot = glassBot;
            this.hoverTop = hoverTop;
            this.hoverBot = hoverBot;
            this.lightSurface = lightSurface;
        }
    }

    private static final int MAX_PARTICLES = 42;
    private static final float[] P_X = new float[MAX_PARTICLES];
    private static final float[] P_Y = new float[MAX_PARTICLES];
    private static final float[] P_VX = new float[MAX_PARTICLES];
    private static final float[] P_VY = new float[MAX_PARTICLES];
    private static final float[] P_SIZE = new float[MAX_PARTICLES];
    private static final float[] P_PHASE = new float[MAX_PARTICLES];
    private static final float[] P_ALPHA = new float[MAX_PARTICLES];
    private static final int[] P_KIND = new int[MAX_PARTICLES]; // 0 = mote/circle, 1 = crystal shard, 2 = 4-pt star
    private static long lastParticleStepMs = 0L;
    private static boolean particlesInitialized = false;

    private RTConfigMenuThemeFX() {
    }

    private static void ensureParticles() {
        if (particlesInitialized) return;
        particlesInitialized = true;
        Random rng = new Random(0x52544346L);
        for (int i = 0; i < MAX_PARTICLES; i++) {
            P_X[i] = rng.nextFloat();
            P_Y[i] = rng.nextFloat();
            P_VX[i] = (rng.nextFloat() - 0.5f) * 0.018f;
            P_VY[i] = 0.012f + rng.nextFloat() * 0.028f;
            P_SIZE[i] = 1.6f + rng.nextFloat() * 3.8f;
            P_PHASE[i] = rng.nextFloat() * 6.28318f;
            P_ALPHA[i] = 0.35f + rng.nextFloat() * 0.65f;
            P_KIND[i] = (i % 5 == 0) ? 2 : ((i % 3 == 0) ? 1 : 0);
        }
    }

    public static ThemeVisualProfile getActiveProfile() {
        int preset = RTConfigTheme.getActivePresetIndex();
        int accent = RTConfigTheme.accent();
        int accentLight = RTConfigTheme.accentLight();
        int accentDark = RTConfigTheme.accentDark();

        if (preset == 0) {
            return new ThemeVisualProfile(
                    STYLE_EMBER,
                    0xFFE11D38, 0xFFFF7A45, 0xFFFFB4A2, 0x42660A18,
                    0xB8140B10, 0xCC0B0609, 0xD85E1122, 0xE22D0A14, false
            );
        } else if (preset == 1) {
            return new ThemeVisualProfile(
                    STYLE_MONO_STAR,
                    0xFFE4E4E7, 0xFF94A3B8, 0xFFFFFFFF, 0x26282C36,
                    0xB4101016, 0xCA09090D, 0xD4323442, 0xDF1B1C24, false
            );
        } else if (preset == 2) {
            return new ThemeVisualProfile(
                    STYLE_ICE_CRYSTAL,
                    0xFF3B82F6, 0xFF38BDF8, 0xFFBAE6FD, 0x3C0B254D,
                    0xB60C1322, 0xCB070B14, 0xD8153978, 0xE20D2148, false
            );
        } else if (preset == 3) {
            return new ThemeVisualProfile(
                    STYLE_AMETHYST_SHARD,
                    0xFFA855F7, 0xFFE879F9, 0xFFF3E8FF, 0x443B0F6E,
                    0xB4140D24, 0xCB0B0716, 0xD84E1D8A, 0xE229104F, false
            );
        } else if (preset == 4) {
            return new ThemeVisualProfile(
                    STYLE_FIREFLY,
                    0xFF10B981, 0xFF6EE7B7, 0xFFD1FAE5, 0x38083B29,
                    0xB4091511, 0xCA060E0B, 0xD80D4F39, 0xE2082B20, false
            );
        } else if (preset == 5) {
            return new ThemeVisualProfile(
                    STYLE_DAYLIGHT_PRISM,
                    0xFFE11D48, 0xFFF59E0B, 0xFFFFE4E6, 0x28FBCFE8,
                    0xD8F8FAFC, 0xE4E9EEF6, 0xEEFCE7F3, 0xF2FFE4EB, true
            );
        } else if (preset == RTConfigTheme.PRESET_FULL_RGB) {
            int rb1 = RTConfigTheme.rainbowColor(0f, 255);
            int rb2 = RTConfigTheme.rainbowColor(115f, 255);
            return new ThemeVisualProfile(
                    STYLE_PRISMATIC_RGB,
                    rb1, rb2, RTConfigTheme.blend(rb1, 0xFFFFFFFF, 0.55f),
                    RTConfigTheme.withAlpha(rb1, 56),
                    0xB80E0B16, 0xCC08060D,
                    RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF141020, rb1, 0.34f), 220),
                    RTConfigTheme.withAlpha(RTConfigTheme.blend(0xFF0A0810, rb2, 0.24f), 228),
                    false
            );
        } else if (preset == RTConfigTheme.PRESET_TRANSPARENT) {
            return new ThemeVisualProfile(
                    STYLE_DIAMOND_GLASS,
                    0xFFE2E8F0, 0xFFBAE6FD, 0xFFFFFFFF, 0x24FFFFFF,
                    0x2AFFFFFF, 0x16FFFFFF, 0x4CFFFFFF, 0x2CFFFFFF, false
            );
        }

        boolean light = RTConfigTheme.luminance(RTConfigTheme.bgMain()) > 0.52f && !RTConfigTheme.isTransparentTheme();
        return new ThemeVisualProfile(
                STYLE_AMETHYST_SHARD,
                accent, accentLight, RTConfigTheme.blend(accentLight, 0xFFFFFFFF, 0.45f),
                RTConfigTheme.withAlpha(accentDark, 56),
                light ? 0xD8F6F8FC : RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 196),
                light ? 0xE4E8EDF5 : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 214),
                RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgCard(), accent, 0.36f), 224),
                RTConfigTheme.withAlpha(RTConfigTheme.blend(RTConfigTheme.bgMain(), accentDark, 0.30f), 232),
                light
        );
    }

    /**
     * Renders adjustable backdrop darkening, top/bottom atmospheric cave gradient,
     * edge vignette, and subtle theme horizon glow behind menus.
     */
    public static void drawBackdropOverlay(NanoVGHelper nvg, long vg, float width, float height,
                                           int dimPct, int vignettePct, boolean submenu, ThemeVisualProfile prof) {
        int clampedDim = Math.max(0, Math.min(95, dimPct));
        int clampedVig = Math.max(0, Math.min(100, vignettePct));
        int baseScrim = prof.lightSurface ? 0xFFEAF0F8 : 0xFF05040A;

        if (clampedDim > 0) {
            float dimAlpha = clampedDim / 100.0f;
            int topAlpha = Math.round(dimAlpha * (submenu ? 235f : 225f));
            int botAlpha = Math.min(248, Math.round(dimAlpha * (submenu ? 248f : 240f)));
            int topCol = RTConfigTheme.withAlpha(RTConfigTheme.blend(baseScrim, prof.primary, prof.lightSurface ? 0.05f : 0.08f), topAlpha);
            int botCol = RTConfigTheme.withAlpha(RTConfigTheme.blend(baseScrim, prof.secondary, prof.lightSurface ? 0.06f : 0.14f), botAlpha);
            nvg.drawGradientRoundedRect(vg, 0f, 0f, width, height, topCol, botCol, 0f, NanoVGHelper.GradientDirection.DOWN);
        }

        if (clampedVig > 0) {
            float vf = clampedVig / 100.0f;
            int edgeDark = prof.lightSurface ? 0xFFCBD5E1 : 0xFF030207;
            float sideW = Math.min(260f, width * 0.24f);
            float topH = Math.min(165f, height * 0.26f);
            float botH = Math.min(210f, height * 0.32f);

            int sideA = Math.round(vf * (submenu ? 135f : 155f));
            int topA = Math.round(vf * 130f);
            int botA = Math.round(vf * 165f);

            nvg.drawGradientRect(vg, 0f, 0f, sideW, height,
                    RTConfigTheme.withAlpha(edgeDark, sideA), 0x00000000, NanoVGHelper.GradientDirection.RIGHT);
            nvg.drawGradientRect(vg, width - sideW, 0f, sideW, height,
                    0x00000000, RTConfigTheme.withAlpha(edgeDark, sideA), NanoVGHelper.GradientDirection.RIGHT);
            nvg.drawGradientRect(vg, 0f, 0f, width, topH,
                    RTConfigTheme.withAlpha(edgeDark, topA), 0x00000000, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawGradientRect(vg, 0f, height - botH, width, botH,
                    0x00000000, RTConfigTheme.withAlpha(RTConfigTheme.blend(edgeDark, prof.primary, 0.16f), botA),
                    NanoVGHelper.GradientDirection.DOWN);
        }

        // Subtle signature horizon/bottom mist in theme accent
        float mistH = Math.min(170f, height * 0.28f);
        nvg.drawGradientRect(vg, 0f, height - mistH, width, mistH,
                0x00000000, scaleAlpha(prof.mistBottom, submenu ? 0.65f : 0.95f),
                NanoVGHelper.GradientDirection.DOWN);
    }

    /**
     * Renders theme-tailored ambient particles (embers, crystals, amethyst shards, fireflies,
     * silver stars, rainbow prisms, or daylight bokeh). Respects Low-Spec mode.
     */
    public static void renderThemeParticles(NanoVGHelper nvg, long vg, float width, float height, float alphaScale) {
        if (!RTConfigMainMenuConfig.menuParticlesEnabled || !RTConfigMainMenuConfig.menuAnimationsEnabled) {
            return;
        }
        ensureParticles();
        boolean lowSpec = RTConfigOptimizationConfig.getInstance().enabled && RTConfigOptimizationConfig.lowSpecModeEnabled;
        int count = lowSpec ? 14 : MAX_PARTICLES;

        long now = System.currentTimeMillis();
        float dt = lastParticleStepMs == 0L ? 0.016f : Math.min(0.06f, Math.max(0.001f, (now - lastParticleStepMs) / 1000.0f));
        lastParticleStepMs = now;
        double timeSec = (now % 120000L) / 1000.0;

        ThemeVisualProfile prof = getActiveProfile();

        for (int i = 0; i < count; i++) {
            float vyDir;
            float speedMul;
            switch (prof.style) {
                case STYLE_EMBER:
                    vyDir = -1.15f;
                    speedMul = 1.25f;
                    break;
                case STYLE_ICE_CRYSTAL:
                    vyDir = 0.85f;
                    speedMul = 0.85f;
                    break;
                case STYLE_FIREFLY:
                    vyDir = -0.35f;
                    speedMul = 0.65f;
                    break;
                case STYLE_AMETHYST_SHARD:
                case STYLE_PRISMATIC_RGB:
                    vyDir = -0.55f;
                    speedMul = 0.80f;
                    break;
                case STYLE_DAYLIGHT_PRISM:
                    vyDir = 0.45f;
                    speedMul = 0.60f;
                    break;
                default:
                    vyDir = -0.40f;
                    speedMul = 0.72f;
                    break;
            }

            float sway = (float) Math.sin(timeSec * 1.35 + P_PHASE[i]) * 0.009f;
            P_X[i] = (P_X[i] + (P_VX[i] * speedMul + sway) * dt + 1.0f) % 1.0f;
            P_Y[i] = (P_Y[i] + P_VY[i] * vyDir * speedMul * dt + 1.0f) % 1.0f;

            float px = P_X[i] * width;
            float py = P_Y[i] * height;
            float twinkle = 0.55f + 0.45f * (float) Math.sin(timeSec * (2.1 + (i % 4) * 0.45) + P_PHASE[i]);
            float aFrac = Math.max(0.05f, Math.min(1f, P_ALPHA[i] * twinkle * alphaScale));
            int a = Math.round(aFrac * 225f);
            int glowA = Math.round(aFrac * 70f);

            int baseCol;
            if (prof.style == STYLE_PRISMATIC_RGB) {
                baseCol = RTConfigTheme.rainbowColor((float) (timeSec * 65.0 + P_X[i] * 240f + i * 19f), 255);
            } else {
                baseCol = (i % 3 == 0) ? prof.secondary : ((i % 5 == 0) ? prof.glowCore : prof.primary);
            }

            float sz = P_SIZE[i];
            int kind = P_KIND[i];

            if (prof.style == STYLE_EMBER) {
                nvg.drawCircle(vg, px, py, sz * 1.9f, RTConfigTheme.withAlpha(prof.secondary, glowA));
                if (kind == 1) {
                    drawCrystalShard(nvg, vg, px, py, sz * 1.15f, (float) (timeSec * 1.8 + P_PHASE[i]), RTConfigTheme.withAlpha(baseCol, a));
                } else {
                    nvg.drawCircle(vg, px, py, sz * 0.68f, RTConfigTheme.withAlpha(prof.glowCore, a));
                }
            } else if (prof.style == STYLE_FIREFLY) {
                nvg.drawCircle(vg, px, py, sz * 2.4f, RTConfigTheme.withAlpha(prof.primary, Math.round(glowA * 0.85f)));
                nvg.drawCircle(vg, px, py, sz * 0.85f, RTConfigTheme.withAlpha(prof.glowCore, a));
            } else if (prof.style == STYLE_ICE_CRYSTAL || prof.style == STYLE_AMETHYST_SHARD || prof.style == STYLE_DIAMOND_GLASS) {
                if (kind == 2) {
                    drawFourPointSparkle(nvg, vg, px, py, sz * 1.8f, RTConfigTheme.withAlpha(prof.glowCore, a), RTConfigTheme.withAlpha(baseCol, glowA));
                } else if (kind == 1) {
                    float rot = (float) (timeSec * 0.9 + P_PHASE[i]);
                    drawCrystalShard(nvg, vg, px, py, sz * 1.45f, rot, RTConfigTheme.withAlpha(baseCol, Math.round(a * 0.85f)));
                } else {
                    nvg.drawCircle(vg, px, py, sz * 1.7f, RTConfigTheme.withAlpha(baseCol, glowA));
                    nvg.drawCircle(vg, px, py, sz * 0.62f, RTConfigTheme.withAlpha(prof.glowCore, a));
                }
            } else {
                if (kind == 2) {
                    drawFourPointSparkle(nvg, vg, px, py, sz * 1.65f, RTConfigTheme.withAlpha(baseCol, a), RTConfigTheme.withAlpha(prof.primary, glowA));
                } else {
                    nvg.drawCircle(vg, px, py, sz * 1.6f, RTConfigTheme.withAlpha(baseCol, glowA));
                    nvg.drawCircle(vg, px, py, sz * 0.65f, RTConfigTheme.withAlpha(prof.glowCore, a));
                }
            }
        }
    }

    /**
     * Multi-layer frosted glass button renderer with rich outer ambient bloom on hover,
     * animated diagonal shimmer sheen, top Fresnel highlight, and glowing theme border.
     */
    public static void drawGlowingGlassButton(NanoVGHelper nvg, long vg,
                                              float x, float y, float w, float h, float radius,
                                              float hoverAnim, float appearAlpha,
                                              boolean enabled, boolean activeHighlight, boolean destructive) {
        ThemeVisualProfile prof = getActiveProfile();
        float ha = enabled ? Math.max(0f, Math.min(1f, hoverAnim)) : 0f;
        float glowPower = activeHighlight ? Math.max(0.75f, ha) : ha;
        float r = Math.max(2f, Math.min(radius, Math.min(w, h) * 0.5f));
        long now = System.currentTimeMillis();
        float pulse = 0.88f + 0.12f * (float) Math.sin((now % 8000L) / 340.0);

        int glowMain = destructive ? 0xFFEF4444 : prof.primary;
        int glowEdge = destructive ? 0xFFFCA5A5 : prof.secondary;

        // 1. Soft multi-pass outer bloom aura on hover / active
        if (enabled && glowPower > 0.02f) {
            float g = glowPower * pulse * appearAlpha;
            nvg.drawRoundedRect(vg, x - 5.5f, y - 5.5f, w + 11f, h + 11f,
                    RTConfigTheme.withAlpha(glowMain, Math.round(g * 24f)), r + 5.5f);
            nvg.drawRoundedRect(vg, x - 3.0f, y - 3.0f, w + 6f, h + 6f,
                    RTConfigTheme.withAlpha(glowMain, Math.round(g * 44f)), r + 3.0f);
            nvg.drawRoundedRect(vg, x - 1.2f, y - 1.2f, w + 2.4f, h + 2.4f,
                    RTConfigTheme.withAlpha(glowEdge, Math.round(g * 68f)), r + 1.2f);
        }

        // 2. Frosted glass body fill blended smoothly into luminous hovered fill
        int restTop;
        int restBot;
        int hovTop;
        int hovBot;
        if (!enabled) {
            restTop = prof.lightSurface ? 0x88E2E8F0 : 0x7A101118;
            restBot = prof.lightSurface ? 0x88CBD5E1 : 0x8A0A0B10;
            hovTop = restTop;
            hovBot = restBot;
        } else if (destructive) {
            restTop = 0xAA4A141A;
            restBot = 0xBD2B0A0E;
            hovTop = 0xD8991B2B;
            hovBot = 0xE65C101B;
        } else {
            restTop = prof.glassTop;
            restBot = prof.glassBot;
            hovTop = prof.hoverTop;
            hovBot = prof.hoverBot;
        }

        int finalTop = scaleAlpha(RTConfigTheme.blend(restTop, hovTop, glowPower), appearAlpha);
        int finalBot = scaleAlpha(RTConfigTheme.blend(restBot, hovBot, glowPower), appearAlpha);
        nvg.drawGradientRoundedRect(vg, x, y, w, h, finalTop, finalBot, r, NanoVGHelper.GradientDirection.DOWN);

        // 3. Inner central radiance wash on hover
        if (enabled && glowPower > 0.04f) {
            float washPad = Math.min(w * 0.14f, 24f);
            nvg.drawGradientRoundedRect(vg, x + 1f, y + 1f, Math.max(2f, w - 2f), Math.max(2f, h * 0.52f),
                    RTConfigTheme.withAlpha(prof.glowCore, Math.round(glowPower * appearAlpha * 38f)),
                    0x00FFFFFF, Math.max(1f, r - 1f), NanoVGHelper.GradientDirection.DOWN);
            // Animated shimmer glint bar sweeping horizontally on hover
            float sweepPeriod = (float) ((now % 1650L) / 1650.0);
            float glintW = Math.min(54f, Math.max(18f, w * 0.28f));
            float glintX = x + washPad * 0.2f + (w - glintW - washPad * 0.4f) * sweepPeriod;
            nvg.drawGradientRoundedRect(vg, glintX, y + 1.5f, glintW, Math.max(2f, h - 3f),
                    RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(glowPower * appearAlpha * 28f)),
                    0x00FFFFFF, Math.max(1f, r - 2f), NanoVGHelper.GradientDirection.RIGHT);
        } else if (enabled && h >= 14f) {
            nvg.drawGradientRoundedRect(vg, x + 1f, y + 1f, Math.max(2f, w - 2f), Math.min(9f, h * 0.40f),
                    RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(appearAlpha * (prof.lightSurface ? 45f : 16f))),
                    0x00FFFFFF, Math.max(1f, r - 1f), NanoVGHelper.GradientDirection.DOWN);
        }

        // 4. Crisp top Fresnel hairline + luminous glowing border
        if (enabled && w > r * 2.2f) {
            nvg.drawLine(vg, x + r, y + 0.9f, x + w - r, y + 0.9f, 0.95f,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(appearAlpha * (28f + glowPower * 125f))));
        }

        int restBorder = enabled
                ? RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.lightSurface ? 0xFF94A3B8 : 0xFFFFFFFF, glowEdge, 0.42f),
                prof.lightSurface ? 130 : 95)
                : RTConfigTheme.withAlpha(0xFF94A3B8, 60);
        int hovBorder = RTConfigTheme.blend(glowEdge, 0xFFFFFFFF, 0.35f);
        int finalBorder = scaleAlpha(RTConfigTheme.blend(restBorder, hovBorder, glowPower), appearAlpha);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, finalBorder, r,
                (enabled && glowPower > 0.15f) ? (1.05f + glowPower * 0.45f) : 0.95f);
    }

    /**
     * Draws a faceted glowing vertical crystal spire + elliptical orbital ring + twinkling 4-point sparkles
     * behind the Main Menu Hero Title, matching all active theme palettes.
     */
    public static void drawCrystalHeroOrnament(NanoVGHelper nvg, long vg,
                                               float cx, float cy, float titleW, float titleH,
                                               float progress, double timeSec) {
        ThemeVisualProfile prof = getActiveProfile();
        float breathe = 0.72f + 0.28f * (float) Math.sin(timeSec * 2.2);
        float p = Math.max(0f, Math.min(1f, progress));

        // 1. Soft radial bloom halo behind crystal + title
        float auraRx = Math.max(96f, titleW * 0.68f);
        float auraRy = Math.max(28f, titleH * 1.15f);
        nvg.drawEllipse(vg, cx, cy, auraRx, auraRy,
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * breathe * 28f)));
        nvg.drawEllipse(vg, cx, cy, auraRx * 0.55f, auraRy * 0.75f,
                RTConfigTheme.withAlpha(prof.secondary, Math.round(p * breathe * 36f)));

        // 2. Vertical faceted crystal spire peaking cleanly above & below the title
        float shardH = titleH * 1.38f + breathe * 2.5f;
        float shardW = Math.max(12f, titleH * 0.42f);
        float floatY = (float) Math.sin(timeSec * 1.8) * 1.8f;
        float scy = cy + floatY;

        // Outer crystal glow
        nvg.drawTriangle(vg, cx, scy - shardH - 4f, cx - shardW * 1.45f, scy, cx + shardW * 1.45f, scy,
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 65f)));
        nvg.drawTriangle(vg, cx, scy + shardH + 4f, cx - shardW * 1.45f, scy, cx + shardW * 1.45f, scy,
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 65f)));

        // Faceted crystal body (left lit facet, right shaded facet)
        int facetBright = RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 195f));
        int facetMid = RTConfigTheme.withAlpha(prof.secondary, Math.round(p * 185f));
        int facetDeep = RTConfigTheme.withAlpha(prof.primary, Math.round(p * 205f));

        // Top half left/right facets
        nvg.drawTriangle(vg, cx, scy - shardH, cx - shardW, scy, cx, scy, facetBright);
        nvg.drawTriangle(vg, cx, scy - shardH, cx, scy, cx + shardW, scy, facetMid);
        // Bottom half left/right facets
        nvg.drawTriangle(vg, cx, scy + shardH, cx - shardW, scy, cx, scy, facetMid);
        nvg.drawTriangle(vg, cx, scy + shardH, cx, scy, cx + shardW, scy, facetDeep);

        // 3. Elliptical tilted orbital ring around the title
        float orbitRx = Math.max(84f, titleW * 0.66f);
        float orbitRy = Math.max(15f, titleH * 0.48f);
        nvg.translate(vg, cx, cy);
        nvg.rotate(vg, -5.5);
        nvg.drawHollowEllipse(vg, 0f, 0f, orbitRx, orbitRy,
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * (72f + breathe * 40f))), 1.0f);
        // Orbiting glowing energy pearl riding along the ring
        double orbAngle = timeSec * 1.15;
        float ox = (float) Math.cos(orbAngle) * orbitRx;
        float oy = (float) Math.sin(orbAngle) * orbitRy;
        nvg.drawCircle(vg, ox, oy, 4.4f, RTConfigTheme.withAlpha(prof.primary, Math.round(p * 95f)));
        nvg.drawCircle(vg, ox, oy, 2.0f, RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 235f)));
        nvg.rotate(vg, 5.5);
        nvg.translate(vg, -cx, -cy);

        // 4. Symmetrical 4-point star glints framing the emblem
        float starTwinkleA = 0.6f + 0.4f * (float) Math.sin(timeSec * 3.1);
        float starTwinkleB = 0.6f + 0.4f * (float) Math.cos(timeSec * 2.6 + 1.0);
        drawFourPointSparkle(nvg, vg, cx + orbitRx * 0.68f, cy + orbitRy * 0.85f,
                5.5f + starTwinkleA * 1.8f,
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 235f * starTwinkleA)),
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 95f * starTwinkleA)));
        drawFourPointSparkle(nvg, vg, cx - orbitRx * 0.64f, cy - orbitRy * 0.90f,
                4.2f + starTwinkleB * 1.5f,
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 210f * starTwinkleB)),
                RTConfigTheme.withAlpha(prof.secondary, Math.round(p * 85f * starTwinkleB)));
    }

    /**
     * Draws symmetrical fading horizon lines + glowing 4-point stars flanking screen titles
     * like Options, Controls, Video Settings (matching Reference 4).
     */
    public static void drawTitleDividerOrnaments(NanoVGHelper nvg, long vg,
                                                 float cx, float y, float innerGapHalfW, float lineLen, double timeSec) {
        ThemeVisualProfile prof = getActiveProfile();
        float pulse = 0.72f + 0.28f * (float) Math.sin(timeSec * 2.5);
        float starLeftX = cx - innerGapHalfW;
        float starRightX = cx + innerGapHalfW;
        float starSize = 6.2f + pulse * 1.2f;

        // Horizontal fading accent lines outward from the stars
        nvg.drawGradientRect(vg, starLeftX - 8f - lineLen, y - 0.6f, lineLen, 1.2f,
                0x00000000, RTConfigTheme.withAlpha(prof.glowCore, 165), NanoVGHelper.GradientDirection.RIGHT);
        nvg.drawGradientRect(vg, starRightX + 8f, y - 0.6f, lineLen, 1.2f,
                RTConfigTheme.withAlpha(prof.glowCore, 165), 0x00000000, NanoVGHelper.GradientDirection.RIGHT);

        // Glowing 4-point star sparkles
        int coreCol = RTConfigTheme.withAlpha(prof.glowCore, Math.round(235f * pulse));
        int haloCol = RTConfigTheme.withAlpha(prof.primary, Math.round(90f * pulse));
        drawFourPointSparkle(nvg, vg, starLeftX, y, starSize, coreCol, haloCol);
        drawFourPointSparkle(nvg, vg, starRightX, y, starSize, coreCol, haloCol);

        // Delicate secondary micro-sparkles nearby
        drawFourPointSparkle(nvg, vg, starLeftX - 14f, y - 5.5f, 3.0f,
                RTConfigTheme.withAlpha(prof.secondary, Math.round(170f * pulse)), 0);
        drawFourPointSparkle(nvg, vg, starRightX + 14f, y - 5.5f, 3.0f,
                RTConfigTheme.withAlpha(prof.secondary, Math.round(170f * pulse)), 0);
    }

    /**
     * Draws the translucent glass container frame + luminous border + top crown capsule pill
     * for Multiplayer / Singleplayer / Mods list screens (matching Reference 1).
     */
    public static void drawGlassFrameContainer(NanoVGHelper nvg, long vg,
                                               float x, float y, float w, float h, float radius,
                                               String headerTitle, double timeSec, float openProg) {
        ThemeVisualProfile prof = getActiveProfile();
        float p = Math.max(0.15f, Math.min(1f, openProg));

        // Soft outer frame glow
        nvg.drawRoundedRect(vg, x - 4f, y - 4f, w + 8f, h + 8f,
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 28f)), radius + 4f);

        // Translucent frosted panel body
        int bodyTop = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFFEFF3F9 : 0xFF0A0812, Math.round(p * (prof.lightSurface ? 175f : 152f)));
        int bodyBot = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFFE2E8F0 : 0xFF07050C, Math.round(p * (prof.lightSurface ? 190f : 172f)));
        nvg.drawGradientRoundedRect(vg, x, y, w, h, bodyTop, bodyBot, radius, NanoVGHelper.GradientDirection.DOWN);

        // Glowing neon theme rim
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f,
                RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.25f), Math.round(p * 195f)),
                radius, 1.35f);

        // Top-right & bottom-left subtle sparkle ticks on frame border
        float pulse = 0.7f + 0.3f * (float) Math.sin(timeSec * 2.4);
        drawFourPointSparkle(nvg, vg, x + w - 14f, y + 3f, 4.2f,
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 220f * pulse)),
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 80f)));
        drawFourPointSparkle(nvg, vg, x + 14f, y + h - 3f, 3.6f,
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 185f * pulse)),
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 70f)));

        // Top centered crown capsule behind vanilla screen title text (vanilla titles sit at y=20..28 above slot top=32)
        if (headerTitle != null && !headerTitle.isEmpty()) {
            float pillW = Math.min(w - 36f, Math.max(146f, nvg.getTextWidth(vg, headerTitle, 10.5f, Fonts.SEMIBOLD) + 52f));
            float pillH = 20f;
            float pillX = x + (w - pillW) * 0.5f;
            float pillY = Math.max(4f, y - pillH * 0.80f);
            float pr = pillH * 0.5f;

            // Side flare ticks on the crown pill
            nvg.drawGradientRect(vg, pillX - 24f, pillY + pillH * 0.5f - 0.5f, 20f, 1.0f,
                    0x00000000, RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 170f)), NanoVGHelper.GradientDirection.RIGHT);
            nvg.drawGradientRect(vg, pillX + pillW + 4f, pillY + pillH * 0.5f - 0.5f, 20f, 1.0f,
                    RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 170f)), 0x00000000, NanoVGHelper.GradientDirection.RIGHT);

            nvg.drawRoundedRect(vg, pillX - 2f, pillY - 2f, pillW + 4f, pillH + 4f,
                    RTConfigTheme.withAlpha(prof.primary, Math.round(p * 52f)), pr + 2f);
            nvg.drawGradientRoundedRect(vg, pillX, pillY, pillW, pillH,
                    scaleAlpha(prof.hoverTop, p), scaleAlpha(prof.glassBot, p), pr, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawHollowRoundRect(vg, pillX + 0.5f, pillY + 0.5f, pillW - 1f, pillH - 1f,
                    RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.35f), Math.round(p * 230f)),
                    pr, 1.2f);
            nvg.drawSvg(vg, SVGs.MENU_EARTH, pillX + 10f, pillY + (pillH - 10f) * 0.5f, 10f, 10f,
                    RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 235f)));
        }
    }

    /**
     * Draws a rotating segmented crystal-diamond spinner matching Reference 3 (Connecting Screen).
     */
    public static void drawCrystalSpinner(NanoVGHelper nvg, long vg, float cx, float cy, float radius, double timeSec) {
        ThemeVisualProfile prof = getActiveProfile();
        final int petals = 8;
        int lead = (int) ((timeSec * 10.0) % petals);

        for (int i = 0; i < petals; i++) {
            double ang = (i * Math.PI * 2.0) / petals - Math.PI * 0.5;
            int dist = (i - lead + petals) % petals;
            float fade = 1.0f - (dist / (float) petals);
            fade = 0.16f + 0.84f * (fade * fade);

            float px = cx + (float) Math.cos(ang) * radius;
            float py = cy + (float) Math.sin(ang) * radius;
            int col = RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.primary, prof.glowCore, fade), Math.round(fade * 255f));
            drawCrystalShard(nvg, vg, px, py, 2.3f + fade * 1.4f, (float) ang, col);
        }
    }

    /**
     * Draws the bottom glass tip banner card with left/right glowing flare diamonds (`◆`),
     * `i` badge, bold status, muted tip subtitle, and bottom animated progress bar (Reference 3).
     */
    public static void drawTipBannerCard(NanoVGHelper nvg, long vg, float cx, float bottomY, float cardW,
                                         String statusText, String tipText, boolean showTip, boolean showBar, double timeSec) {
        ThemeVisualProfile prof = getActiveProfile();
        float cardH = showTip ? (showBar ? 48f : 40f) : (showBar ? 30f : 24f);
        float cardX = cx - cardW * 0.5f;
        float cardY = bottomY - cardH;
        float r = 11f;

        // Soft outer bloom + horizontal side flares with diamonds
        float midY = cardY + cardH * 0.5f;
        nvg.drawGradientRect(vg, cardX - 28f, midY - 0.6f, 24f, 1.2f,
                0x00000000, RTConfigTheme.withAlpha(prof.glowCore, 180), NanoVGHelper.GradientDirection.RIGHT);
        nvg.drawGradientRect(vg, cardX + cardW + 4f, midY - 0.6f, 24f, 1.2f,
                RTConfigTheme.withAlpha(prof.glowCore, 180), 0x00000000, NanoVGHelper.GradientDirection.RIGHT);
        drawCrystalShard(nvg, vg, cardX - 1f, midY, 3.6f, 0f, RTConfigTheme.withAlpha(prof.glowCore, 230));
        drawCrystalShard(nvg, vg, cardX + cardW + 1f, midY, 3.6f, 0f, RTConfigTheme.withAlpha(prof.glowCore, 230));

        nvg.drawRoundedRect(vg, cardX - 2f, cardY - 2f, cardW + 4f, cardH + 4f,
                RTConfigTheme.withAlpha(prof.primary, 32), r + 2f);
        nvg.drawGradientRoundedRect(vg, cardX, cardY, cardW, cardH, prof.glassTop, prof.glassBot, r, NanoVGHelper.GradientDirection.DOWN);
        nvg.drawLine(vg, cardX + r, cardY + 0.9f, cardX + cardW - r, cardY + 0.9f, 0.9f,
                RTConfigTheme.withAlpha(0xFFFFFFFF, prof.lightSurface ? 75 : 42));
        nvg.drawHollowRoundRect(vg, cardX + 0.5f, cardY + 0.5f, cardW - 1f, cardH - 1f,
                RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.25f), 175), r, 1.05f);

        // Info icon circle on the left
        float iconR = 8.5f;
        float iconCx = cardX + 19f;
        float iconCy = cardY + (showTip ? 20f : cardH * 0.5f - (showBar ? 2f : 0f));
        nvg.drawCircle(vg, iconCx, iconCy, iconR + 2.5f, RTConfigTheme.withAlpha(prof.primary, 45));
        nvg.drawCircle(vg, iconCx, iconCy, iconR, RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.primary, prof.glowCore, 0.35f), 235));
        nvg.drawCenteredText(vg, "i", iconCx, iconCy + 0.5f, prof.lightSurface ? 0xFFFFFFFF : 0xFF0A0812, 10f, Fonts.BOLD);

        float textX = cardX + 35f;
        float textMaxW = Math.max(60f, cardW - 48f);
        int titleCol = prof.lightSurface ? 0xFF0F172A : 0xFFF8FAFC;
        int subCol = prof.lightSurface ? 0xFF475569 : 0xFFB8C0D4;

        String fitStatus = fitText(nvg, vg, statusText, textMaxW, 9.6f, Fonts.SEMIBOLD);
        nvg.drawText(vg, fitStatus, textX, showTip ? (cardY + 14.5f) : (iconCy + 0.4f), titleCol, 9.6f, Fonts.SEMIBOLD);

        if (showTip && tipText != null && !tipText.isEmpty()) {
            String fitTip = fitText(nvg, vg, tipText, textMaxW, 8.4f, Fonts.REGULAR);
            nvg.drawText(vg, fitTip, textX, cardY + 28.5f, subCol, 8.4f, Fonts.REGULAR);
        }

        if (showBar) {
            float barW = Math.min(cardW * 0.48f, 180f);
            float barX = cx - barW * 0.5f;
            float barY = cardY + cardH - 5.0f;
            float barH = 2.4f;
            nvg.drawRoundedRect(vg, barX, barY, barW, barH, 0x26FFFFFF, barH * 0.5f);

            double phase = (timeSec * 0.72) % 1.0;
            float pulseW = Math.max(32f, barW * 0.36f);
            float travel = Math.max(0f, barW - pulseW);
            float px = barX + (float) (0.5 - 0.5 * Math.cos(phase * Math.PI * 2.0)) * travel;
            nvg.drawGradientRoundedRect(vg, px, barY, pulseW, barH,
                    RTConfigTheme.withAlpha(prof.primary, 240), RTConfigTheme.withAlpha(prof.glowCore, 255),
                    barH * 0.5f, NanoVGHelper.GradientDirection.RIGHT);
        }
    }

    /**
     * Resolves clean vector SVG icons for vanilla & Forge screen buttons (Options, Pause, Multiplayer, Worlds).
     */
    public static SVG resolveScreenButtonIcon(GuiScreen screen, GuiButton button, String cleanLabel) {
        if (button == null || cleanLabel == null) return null;
        String lower = cleanLabel.toLowerCase(Locale.ENGLISH);

        // Done / Back / Cancel
        if (button.id == 200 || lower.equals("done") || lower.equals("готово")
                || lower.equals("cancel") || lower.equals("отмена") || lower.contains("back to game")
                || lower.contains("вернуться к игре")) {
            return SVGs.ARROW_LEFT;
        }

        if (screen instanceof GuiOptions) {
            switch (button.id) {
                case 110: // Skin Customization
                    return SVGs.MENU_PROFILES;
                case 106: // Music & Sounds
                    return SVGs.MENU_VOLUME;
                case 101: // Video Settings
                    return SVGs.MENU_MONITOR;
                case 100: // Controls
                    return SVGs.MENU_KEYSTROKE;
                case 102: // Language
                    return SVGs.MENU_EARTH;
                case 105: // Resource Packs
                    return SVGs.MENU_CUBE;
                case 103: // Chat Settings
                    return SVGs.MENU_CHAT;
                case 104: // Snooper Settings
                    return SVGs.MENU_PERFORMANCE;
                case 107: // Stream / Broadcast Settings
                    return SVGs.APERTURE_FILL;
                case 8675309: // Super Secret Settings
                    return SVGs.MENU_SETTINGS;
                default:
                    break;
            }
        } else if (screen instanceof GuiIngameMenu) {
            switch (button.id) {
                case 4: // Back to game
                    return SVGs.MENU_PLAY;
                case 0: // Options
                    return SVGs.MENU_SETTINGS;
                case 12: // Mod Options
                    return SVGs.MENU_MODS;
                case 5: // Achievements
                    return SVGs.MENU_PERFORMANCE;
                case 6: // Statistics
                    return SVGs.GAUGE_FILL;
                case 7: // Open to LAN
                    return SVGs.MENU_EARTH;
                case 1: // Save & Quit
                    return SVGs.X_CLOSE;
                default:
                    break;
            }
        } else if (screen instanceof GuiMultiplayer || screen instanceof GuiSelectWorld) {
            if (lower.contains("join") || lower.contains("play") || lower.contains("войти") || lower.contains("играть")) {
                return SVGs.MENU_PLAY;
            }
            if (lower.contains("direct") || lower.contains("add") || lower.contains("create")
                    || lower.contains("адрес") || lower.contains("добавить") || lower.contains("создать")) {
                return SVGs.MENU_EARTH;
            }
            if (lower.contains("refresh") || lower.contains("обнов")) {
                return SVGs.ARROWS_CLOCKWISE_BOLD;
            }
            if (lower.contains("edit") || lower.contains("rename") || lower.contains("измен") || lower.contains("переим")) {
                return SVGs.NOTE_PENCIL_BOLD;
            }
            if (lower.contains("delete") || lower.contains("удал")) {
                return SVGs.X_CIRCLE_BOLD;
            }
        }

        // General keyword fallback across subscreens (Video Settings, Controls, etc.)
        if (lower.contains("skin") || lower.contains("скин")) return SVGs.MENU_PROFILES;
        if (lower.contains("music") || lower.contains("sound") || lower.contains("музык") || lower.contains("звук")) return SVGs.MENU_VOLUME;
        if (lower.contains("video") || lower.contains("shader") || lower.contains("график") || lower.contains("шейдер")) return SVGs.MENU_MONITOR;
        if (lower.contains("language") || lower.contains("язык")) return SVGs.MENU_EARTH;
        if (lower.contains("resource") || lower.contains("pack") || lower.contains("ресурс") || lower.contains("пак")) return SVGs.MENU_CUBE;
        if (lower.contains("control") || lower.contains("управлен")) return SVGs.MENU_KEYSTROKE;
        if (lower.contains("chat") || lower.contains("чат")) return SVGs.MENU_CHAT;
        if (lower.contains("snooper") || lower.contains("perf") || lower.contains("сбор")) return SVGs.MENU_PERFORMANCE;
        if (lower.contains("mod") || lower.contains("мод")) return SVGs.MENU_MODS;
        if (lower.contains("option") || lower.contains("setting") || lower.contains("настрой")) return SVGs.MENU_SETTINGS;
        return null;
    }

    public static void drawFourPointSparkle(NanoVGHelper nvg, long vg, float cx, float cy, float size, int coreColor, int haloColor) {
        if (((haloColor >>> 24) & 0xFF) > 0) {
            nvg.drawCircle(vg, cx, cy, size * 0.95f, haloColor);
        }
        float arm = Math.max(2.0f, size);
        float waist = Math.max(0.75f, size * 0.24f);
        nvg.drawTriangle(vg, cx, cy - arm, cx - waist, cy, cx + waist, cy, coreColor);
        nvg.drawTriangle(vg, cx, cy + arm, cx - waist, cy, cx + waist, cy, coreColor);
        nvg.drawTriangle(vg, cx - arm, cy, cx, cy - waist, cx, cy + waist, coreColor);
        nvg.drawTriangle(vg, cx + arm, cy, cx, cy - waist, cx, cy + waist, coreColor);
        nvg.drawCircle(vg, cx, cy, waist * 1.15f, coreColor);
    }

    public static void drawCrystalShard(NanoVGHelper nvg, long vg, float cx, float cy, float radius, float angleRad, int color) {
        float cos = (float) Math.cos(angleRad);
        float sin = (float) Math.sin(angleRad);
        float len = radius * 1.25f;
        float wid = radius * 0.58f;

        float xTop = cx + (-sin) * len;
        float yTop = cy + (cos) * len;
        float xBot = cx - (-sin) * len;
        float yBot = cy - (cos) * len;
        float xL = cx - cos * wid;
        float yL = cy - sin * wid;
        float xR = cx + cos * wid;
        float yR = cy + sin * wid;

        nvg.drawTriangle(vg, xTop, yTop, xL, yL, xR, yR, color);
        nvg.drawTriangle(vg, xBot, yBot, xL, yL, xR, yR, color);
    }

    public static int scaleAlpha(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int scaled = Math.max(0, Math.min(255, Math.round(a * factor)));
        return (argb & 0x00FFFFFF) | (scaled << 24);
    }

    private static String fitText(NanoVGHelper nvg, long vg, String text, float maxW, float size, cc.polyfrost.oneconfig.renderer.font.Font font) {
        if (text == null || text.isEmpty()) return "";
        if (nvg.getTextWidth(vg, text, size, font) <= maxW) return text;
        String cut = text;
        while (cut.length() > 2 && nvg.getTextWidth(vg, cut + "...", size, font) > maxW) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }
}
