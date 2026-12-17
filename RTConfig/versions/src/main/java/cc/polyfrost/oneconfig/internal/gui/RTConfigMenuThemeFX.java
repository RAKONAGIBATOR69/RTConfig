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
 *  6 Chroma RGB       : shifting spectrum stars & chromatic shards
 *  7 Crystal Glass    : diamond refractions & luminous glints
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
                    0xFFE11D48, 0xFFF59E0B, 0xFFFECDD3, 0x28F43F5E,
                    0xDCC6CEDB, 0xE6B0BCCF, 0xEEDAC8D2, 0xF4CCAFC0, true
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
                    0xFF7DD3FC, 0xFFBAE6FD, 0xFFFFFFFF, 0x2A38BDF8,
                    0x64121B2E, 0x7A0A0F1C, 0x8A1E3254, 0x96111D33, false
            );
        } else if (preset == 8) {
            return new ThemeVisualProfile(
                    STYLE_DAYLIGHT_PRISM,
                    0xFFE11D48, 0xFFFB7185, 0xFFFECDD3, 0x28E11D48,
                    0xDCD2BAC2, 0xE8BEA2AC, 0xF0DFC4CE, 0xF6CFA8B6, true
            );
        } else if (preset == 9) {
            return new ThemeVisualProfile(
                    STYLE_ICE_CRYSTAL,
                    0xFF2563EB, 0xFF60A5FA, 0xFFBFDBFE, 0x2A2563EB,
                    0xDCC0CCE2, 0xE8AABBD6, 0xF0CCD9EE, 0xF6B0C6E6, true
            );
        } else if (preset == 10) {
            return new ThemeVisualProfile(
                    STYLE_AMETHYST_SHARD,
                    0xFF9333EA, 0xFFC084FC, 0xFFE9D5FF, 0x2A9333EA,
                    0xDCCBC0DC, 0xE8B8A7CE, 0xF0D8CBEB, 0xF6C2AEDF, true
            );
        } else if (preset == 11) {
            return new ThemeVisualProfile(
                    STYLE_FIREFLY,
                    0xFF059669, 0xFF34D399, 0xFFA7F3D0, 0x28059669,
                    0xDCB8D3C6, 0xE8A0C2B3, 0xF0C7E1D5, 0xF6ABD3C0, true
            );
        } else if (preset == RTConfigTheme.PRESET_PARADISE_ISLAND) {
            return new ThemeVisualProfile(
                    STYLE_DAYLIGHT_PRISM,
                    0xFFE5A918, 0xFFFACC15, 0xFFFEF08A, 0x32D97706,
                    0xE6D7CCAE, 0xF0C7B58C, 0xF4E2D3AD, 0xF8D5BC7C, true
            );
        }

        boolean light = RTConfigTheme.luminance(RTConfigTheme.bgMain()) > 0.48f && !RTConfigTheme.isTransparentTheme();
        return new ThemeVisualProfile(
                STYLE_AMETHYST_SHARD,
                accent, accentLight, RTConfigTheme.blend(accentLight, 0xFFFFFFFF, 0.45f),
                RTConfigTheme.withAlpha(accentDark, 56),
                light ? 0xD8C2CCD9 : RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 196),
                light ? 0xE4AEBACB : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 214),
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
        boolean paradise = RTConfigTheme.isParadiseTheme();
        int baseScrim = paradise ? 0xFF0A2438 : (prof.lightSurface ? 0xFF9EAAC0 : 0xFF05040A);

        if (clampedDim > 0) {
            float dimAlpha = (clampedDim / 100.0f) * (paradise ? 0.56f : 1.0f);
            int topAlpha = Math.round(dimAlpha * (submenu ? 235f : 225f));
            int botAlpha = Math.min(248, Math.round(dimAlpha * (submenu ? 248f : 240f)));
            int topCol = RTConfigTheme.withAlpha(RTConfigTheme.blend(baseScrim, prof.primary, prof.lightSurface ? 0.05f : 0.08f), topAlpha);
            int botCol = RTConfigTheme.withAlpha(RTConfigTheme.blend(baseScrim, prof.secondary, prof.lightSurface ? 0.06f : 0.14f), botAlpha);
            nvg.drawGradientRoundedRect(vg, 0f, 0f, width, height, topCol, botCol, 0f, NanoVGHelper.GradientDirection.DOWN);
        }

        if (clampedVig > 0) {
            float vf = clampedVig / 100.0f;
            int edgeDark = paradise ? 0xFF082032 : (prof.lightSurface ? 0xFF8896AD : 0xFF030207);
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
        renderAmbientParticles(nvg, vg, width, height, alphaScale, 0, MAX_PARTICLES, 1.0f);
    }

    /**
     * Renders gentle theme-matched or style-overridden ambient particles for Main Menu,
     * Config UI, Inventory screens, and Loading backdrops.
     */
    public static void renderAmbientParticles(NanoVGHelper nvg, long vg, float width, float height,
                                              float alphaScale, int styleOverride, int maxParticles, float speedScale) {
        if (width <= 1f || height <= 1f || alphaScale <= 0.01f) {
            return;
        }
        ensureParticles();
        boolean lowSpec = RTConfigOptimizationConfig.isLowSpecMode();
        int requested = Math.max(4, Math.min(MAX_PARTICLES, maxParticles));
        int count = lowSpec ? Math.min(requested, 12) : requested;

        long now = System.currentTimeMillis();
        float dt = lastParticleStepMs == 0L ? 0.016f : Math.min(0.06f, Math.max(0.001f, (now - lastParticleStepMs) / 1000.0f));
        lastParticleStepMs = now;
        double timeSec = (now % 120000L) / 1000.0;

        ThemeVisualProfile prof = getActiveProfile();
        int activeStyle = prof.style;
        if (styleOverride == 1) activeStyle = STYLE_AMETHYST_SHARD;
        else if (styleOverride == 2) activeStyle = STYLE_EMBER;
        else if (styleOverride == 3) activeStyle = STYLE_ICE_CRYSTAL;
        else if (styleOverride == 4) activeStyle = STYLE_FIREFLY;
        else if (styleOverride == 5) activeStyle = STYLE_PRISMATIC_RGB;

        for (int i = 0; i < count; i++) {
            float vyDir;
            float speedMul;
            switch (activeStyle) {
                case STYLE_EMBER:
                    vyDir = -1.10f;
                    speedMul = 1.15f;
                    break;
                case STYLE_ICE_CRYSTAL:
                    vyDir = 0.80f;
                    speedMul = 0.80f;
                    break;
                case STYLE_FIREFLY:
                    vyDir = -0.35f;
                    speedMul = 0.65f;
                    break;
                case STYLE_AMETHYST_SHARD:
                case STYLE_PRISMATIC_RGB:
                    vyDir = -0.52f;
                    speedMul = 0.78f;
                    break;
                case STYLE_DAYLIGHT_PRISM:
                    vyDir = 0.42f;
                    speedMul = 0.58f;
                    break;
                default:
                    vyDir = -0.40f;
                    speedMul = 0.70f;
                    break;
            }
            speedMul *= Math.max(0.25f, speedScale);

            float sway = (float) Math.sin(timeSec * 1.35 + P_PHASE[i]) * 0.008f;
            P_X[i] = (P_X[i] + (P_VX[i] * speedMul + sway) * dt + 1.0f) % 1.0f;
            P_Y[i] = (P_Y[i] + P_VY[i] * vyDir * speedMul * dt + 1.0f) % 1.0f;

            float px = P_X[i] * width;
            float py = P_Y[i] * height;
            float bandMargin = 46f;
            float edgeFade = 1.0f;
            if (py < bandMargin) {
                edgeFade = Math.max(0f, (py - 14f) / (bandMargin - 14f));
            } else if (py > height - bandMargin) {
                edgeFade = Math.max(0f, ((height - py) - 14f) / (bandMargin - 14f));
            }
            if (edgeFade <= 0.02f) continue;
            float twinkle = 0.55f + 0.45f * (float) Math.sin(timeSec * (2.1 + (i % 4) * 0.45) + P_PHASE[i]);
            float aFrac = Math.max(0.03f, Math.min(1f, P_ALPHA[i] * twinkle * alphaScale * edgeFade));
            int a = Math.round(aFrac * 220f);
            int glowA = Math.round(aFrac * 68f);

            int baseCol;
            if (activeStyle == STYLE_PRISMATIC_RGB) {
                baseCol = RTConfigTheme.rainbowColor((float) (timeSec * 65.0 + P_X[i] * 240f + i * 19f), 255);
            } else {
                baseCol = (i % 3 == 0) ? prof.secondary : ((i % 5 == 0) ? prof.glowCore : prof.primary);
            }

            float sz = P_SIZE[i] * (alphaScale < 0.35f ? 0.55f : 1.0f);
            int kind = P_KIND[i];

            if (activeStyle == STYLE_EMBER) {
                if (kind == 2) {
                    drawFourPointSparkle(nvg, vg, px, py, sz * 1.15f, RTConfigTheme.withAlpha(prof.glowCore, a), 0);
                } else if (kind == 1) {
                    drawCrystalShard(nvg, vg, px, py, sz * 1.05f, (float) (timeSec * 1.8 + P_PHASE[i]), RTConfigTheme.withAlpha(baseCol, a));
                } else {
                    nvg.drawCircle(vg, px, py, Math.max(0.85f, sz * 0.44f), RTConfigTheme.withAlpha(prof.glowCore, a));
                }
            } else if (activeStyle == STYLE_FIREFLY) {
                if (kind == 2) {
                    drawFourPointSparkle(nvg, vg, px, py, sz * 1.20f, RTConfigTheme.withAlpha(prof.glowCore, a), 0);
                } else {
                    nvg.drawCircle(vg, px, py, Math.max(0.90f, sz * 0.48f), RTConfigTheme.withAlpha(prof.glowCore, a));
                }
            } else if (activeStyle == STYLE_ICE_CRYSTAL || activeStyle == STYLE_AMETHYST_SHARD || activeStyle == STYLE_DIAMOND_GLASS) {
                if (kind == 2) {
                    drawFourPointSparkle(nvg, vg, px, py, sz * 1.45f, RTConfigTheme.withAlpha(prof.glowCore, a), 0);
                } else if (kind == 1) {
                    float rot = (float) (timeSec * 0.9 + P_PHASE[i]);
                    drawCrystalShard(nvg, vg, px, py, sz * 1.22f, rot, RTConfigTheme.withAlpha(baseCol, Math.round(a * 0.85f)));
                } else {
                    float rot = (float) (timeSec * 0.6 + P_PHASE[i]);
                    drawCrystalShard(nvg, vg, px, py, sz * 0.72f, rot, RTConfigTheme.withAlpha(prof.glowCore, Math.round(a * 0.82f)));
                }
            } else {
                if (kind == 2) {
                    drawFourPointSparkle(nvg, vg, px, py, sz * 1.40f, RTConfigTheme.withAlpha(baseCol, a), 0);
                } else if (kind == 1) {
                    float rot = (float) (timeSec * 0.7 + P_PHASE[i]);
                    drawCrystalShard(nvg, vg, px, py, sz * 0.95f, rot, RTConfigTheme.withAlpha(baseCol, Math.round(a * 0.80f)));
                } else {
                    nvg.drawCircle(vg, px, py, Math.max(0.85f, sz * 0.42f), RTConfigTheme.withAlpha(prof.glowCore, a));
                }
            }
        }
    }

    /**
     * Procedural textured & atmospheric backdrop renderer for themes without a dedicated JPG
     * (Bedrock, White, RGB, Glass) or fallback accents, matching each theme's visual identity.
     */
    public static void drawPresetAtmosphereBackdrop(NanoVGHelper nvg, long vg, float width, float height,
                                                    int modeIdx, double timeSec) {
        if (modeIdx == 6) {
            // Bedrock / Obsidian: layered basalt stone blocks + subtle mineral veins
            nvg.drawGradientRoundedRect(vg, 0f, 0f, width, height, 0xFF0E1016, 0xFF050609, 0f, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawEllipse(vg, width * 0.5f, height * 0.24f, width * 0.44f, height * 0.28f, 0x1EE2E8F0);
            nvg.drawEllipse(vg, width * 0.18f, height * 0.82f, width * 0.30f, height * 0.22f, 0x1694A3B8);
            float tile = Math.max(46f, Math.min(72f, width * 0.065f));
            for (int r = 0; r * tile < height; r++) {
                float off = (r % 2 == 0) ? 0f : tile * 0.5f;
                for (int c = -1; c * tile < width; c++) {
                    int h = ((r * 73856093) ^ (c * 19349663)) & 0xFF;
                    if (h < 52) {
                        nvg.drawRect(vg, c * tile + off, r * tile, tile - 1.5f, tile - 1.5f, 0x0CFFFFFF);
                    } else if (h > 215) {
                        nvg.drawRect(vg, c * tile + off, r * tile, tile - 1.5f, tile - 1.5f, 0x14000000);
                    }
                    if ((h & 31) == 7) {
                        nvg.drawCircle(vg, c * tile + off + tile * 0.5f, r * tile + tile * 0.5f, 1.5f, 0x2AE2E8F0);
                    }
                }
            }
        } else if (modeIdx == 7) {
            // White / Quartz Light: comfortable matte slate-quartz backdrop
            nvg.drawGradientRoundedRect(vg, 0f, 0f, width, height, 0xFFBBC5D5, 0xFF9EABC0, 0f, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawEllipse(vg, width * 0.28f, height * 0.22f, width * 0.40f, height * 0.28f, 0x24FB7185);
            nvg.drawEllipse(vg, width * 0.74f, height * 0.28f, width * 0.36f, height * 0.26f, 0x2060A5FA);
            nvg.drawEllipse(vg, width * 0.50f, height * 0.85f, width * 0.48f, height * 0.22f, 0x18FBBF24);
            nvg.drawTriangle(vg, 0f, height, width * 0.36f, height, 0f, height * 0.62f, 0x12FFFFFF);
            nvg.drawTriangle(vg, width, 0f, width * 0.64f, 0f, width, height * 0.40f, 0x14FFFFFF);
            nvg.drawLine(vg, 0f, height * 0.62f, width * 0.36f, height, 1.0f, 0x1EFFFFFF);
            nvg.drawLine(vg, width * 0.64f, 0f, width, height * 0.40f, 1.0f, 0x20FFFFFF);
        } else if (modeIdx == 8) {
            // RGB: dark backdrop with shifting chromatic aurora clouds + subtle horizon ribbon
            nvg.drawGradientRoundedRect(vg, 0f, 0f, width, height, 0xFF090711, 0xFF040308, 0f, NanoVGHelper.GradientDirection.DOWN);
            int c1 = RTConfigTheme.rainbowColor((float) (timeSec * 36.0), 46);
            int c2 = RTConfigTheme.rainbowColor((float) (timeSec * 36.0 + 115.0), 42);
            int c3 = RTConfigTheme.rainbowColor((float) (timeSec * 36.0 + 230.0), 38);
            nvg.drawEllipse(vg, width * (0.28f + 0.05f * (float) Math.sin(timeSec * 0.6)), height * 0.28f,
                    width * 0.38f, height * 0.26f, c1);
            nvg.drawEllipse(vg, width * (0.72f + 0.05f * (float) Math.cos(timeSec * 0.5)), height * 0.34f,
                    width * 0.36f, height * 0.24f, c2);
            nvg.drawEllipse(vg, width * 0.50f, height * 0.84f, width * 0.50f, height * 0.24f, c3);
            nvg.drawGradientRect(vg, 0f, height - 3f, width, 3f, c1, c2, NanoVGHelper.GradientDirection.RIGHT);
        } else if (modeIdx == 9) {
            // Glass: crystalline ice-twilight backdrop with diagonal specular glass reflections
            nvg.drawGradientRoundedRect(vg, 0f, 0f, width, height, 0x90101A2C, 0xA8070B14, 0f, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawEllipse(vg, width * 0.50f, height * 0.24f, width * 0.46f, height * 0.26f, 0x26BAE6FD);
            nvg.drawEllipse(vg, width * 0.22f, height * 0.78f, width * 0.32f, height * 0.22f, 0x1AFFFFFF);
            nvg.drawTriangle(vg, width * 0.08f, 0f, width * 0.32f, 0f, 0f, height * 0.42f, 0x14FFFFFF);
            nvg.drawTriangle(vg, width * 0.74f, height, width, height, width, height * 0.58f, 0x12BAE6FD);
        } else if (modeIdx == 10 || modeIdx == 11 || modeIdx == 12 || modeIdx == 13) {
            // Light Redstone (10), Light Lapis (11), Light Amethyst (12), Light Emerald (13) matte pastel crystal backdrops
            int skyTop;
            int skyBot;
            int tintA;
            int tintB;
            if (modeIdx == 10) {
                skyTop = 0xFFCEB7BF; skyBot = 0xFFB89BA5; tintA = 0x30E11D48; tintB = 0x24FB7185;
            } else if (modeIdx == 11) {
                skyTop = 0xFFB5C4DB; skyBot = 0xFF9AAEC9; tintA = 0x323B82F6; tintB = 0x2460A5FA;
            } else if (modeIdx == 12) {
                skyTop = 0xFFC4B6D6; skyBot = 0xFFAB9AC3; tintA = 0x30A855F7; tintB = 0x24C084FC;
            } else {
                skyTop = 0xFFB0CBBF; skyBot = 0xFF95B8A8; tintA = 0x3010B981; tintB = 0x2434D399;
            }
            nvg.drawGradientRoundedRect(vg, 0f, 0f, width, height, skyTop, skyBot, 0f, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawEllipse(vg, width * 0.24f, height * 0.22f, width * 0.42f, height * 0.28f, tintA);
            nvg.drawEllipse(vg, width * 0.76f, height * 0.30f, width * 0.38f, height * 0.26f, tintB);
            nvg.drawEllipse(vg, width * 0.50f, height * 0.86f, width * 0.48f, height * 0.22f, tintA);
            nvg.drawTriangle(vg, 0f, height, width * 0.40f, height, 0f, height * 0.56f, 0x16FFFFFF);
            nvg.drawTriangle(vg, width, 0f, width * 0.60f, 0f, width, height * 0.44f, 0x18FFFFFF);
            nvg.drawLine(vg, 0f, height * 0.56f, width * 0.40f, height, 1.1f, 0x28FFFFFF);
            nvg.drawLine(vg, width * 0.60f, 0f, width, height * 0.44f, 1.1f, 0x2AFFFFFF);
        } else if (modeIdx == 14) {
            // Paradise Island procedural fallback (turquoise lagoon, golden horizon, sun glow)
            nvg.drawGradientRoundedRect(vg, 0f, 0f, width, height, 0xFF38BDF8, 0xFF0284C7, 0f, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawEllipse(vg, width * 0.50f, height * 0.30f, width * 0.34f, height * 0.24f, 0x66FDE047);
            nvg.drawCircle(vg, width * 0.50f, height * 0.28f, Math.min(width, height) * 0.11f, 0x99FEF08A);
            nvg.drawGradientRect(vg, 0f, height * 0.56f, width, height * 0.44f, 0xCC06B6D4, 0xFF0E7490, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawEllipse(vg, width * 0.50f, height * 0.88f, width * 0.55f, height * 0.18f, 0x48FDE68A);
        } else {
            ThemeVisualProfile prof = getActiveProfile();
            nvg.drawGradientRoundedRect(vg, 0f, 0f, width, height,
                    RTConfigTheme.blend(0xFF09070F, prof.primary, 0.16f),
                    RTConfigTheme.blend(0xFF040308, prof.secondary, 0.10f),
                    0f, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawEllipse(vg, width * 0.50f, height * 0.32f, width * 0.45f, height * 0.28f,
                    RTConfigTheme.withAlpha(prof.primary, 40));
        }
    }

    /**
     * Minimalist frosted glass button renderer:
     * - Clean smooth fill with zero internal ellipse or shimmer animations
     * - Subtle, crisp outer edge glow strictly on hover or active highlight
     */
    private static int[] getWallpaperAccentPaletteIfActive() {
        return RTConfigMainMenuRenderer.INSTANCE.getActiveWallpaperPalette();
    }

    public static void drawGlowingGlassButton(NanoVGHelper nvg, long vg,
                                              float x, float y, float w, float h, float radius,
                                              float hoverAnim, float appearAlpha,
                                              boolean enabled, boolean activeHighlight, boolean destructive) {
        drawGlowingGlassButton(nvg, vg, x, y, w, h, radius, hoverAnim, appearAlpha, enabled, activeHighlight, destructive, null);
    }

    public static void drawGlowingGlassButton(NanoVGHelper nvg, long vg,
                                              float x, float y, float w, float h, float radius,
                                              float hoverAnim, float appearAlpha,
                                              boolean enabled, boolean activeHighlight, boolean destructive,
                                              int[] customPalette) {
        ThemeVisualProfile prof = getActiveProfile();
        float ha = enabled ? Math.max(0f, Math.min(1f, hoverAnim)) : 0f;
        float glowPower = activeHighlight ? Math.max(0.75f, ha) : ha;
        float r = Math.max(0f, Math.min(radius, Math.min(w, h) * 0.5f));

        boolean usePal = !destructive && customPalette != null && customPalette.length > 0;
        int palA = usePal ? customPalette[0] : prof.primary;
        int palB = usePal ? customPalette[customPalette.length >= 2 ? 1 : 0] : prof.secondary;
        int palC = usePal ? customPalette[customPalette.length >= 3 ? 2 : (customPalette.length >= 2 ? 1 : 0)] : palB;
        int glowMain = destructive ? 0xFFEF4444 : palA;
        int glowEdge = destructive ? 0xFFFCA5A5 : palB;

        // 1. Minimalist outer edge halo ONLY when hovered or active
        if (enabled && glowPower > 0.02f) {
            float g = glowPower * appearAlpha;
            nvg.drawHollowRoundRect(vg, x - 2.2f, y - 2.2f, w + 4.4f, h + 4.4f,
                    RTConfigTheme.withAlpha(glowMain, Math.round(g * 44f)), r + 2.2f, 2.0f);
            nvg.drawHollowRoundRect(vg, x - 0.8f, y - 0.8f, w + 1.6f, h + 1.6f,
                    RTConfigTheme.withAlpha(glowEdge, Math.round(g * 92f)), r + 0.8f, 1.3f);
            if (usePal && customPalette.length >= 3) {
                nvg.drawHollowRoundRect(vg, x - 3.4f, y - 3.4f, w + 6.8f, h + 6.8f,
                        RTConfigTheme.withAlpha(palC, Math.round(g * 26f)), r + 3.4f, 1.6f);
            }
        }

        // 2. Clean frosted glass body fill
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
            hovTop = 0xDC9F1239;
            hovBot = 0xEA640D22;
        } else {
            restTop = prof.glassTop;
            restBot = prof.glassBot;
            hovTop = usePal ? RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.glassTop, palA, 0.36f), 224) : prof.hoverTop;
            hovBot = usePal ? RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.glassBot, palC, 0.30f), 232) : prof.hoverBot;
        }

        int finalTop = scaleAlpha(RTConfigTheme.blend(restTop, hovTop, glowPower * 0.65f), appearAlpha);
        int finalBot = scaleAlpha(RTConfigTheme.blend(restBot, hovBot, glowPower * 0.65f), appearAlpha);
        nvg.drawGradientRoundedRect(vg, x, y, w, h, finalTop, finalBot, r, NanoVGHelper.GradientDirection.DOWN);

        // 3. Crisp top highlight hairline
        if (enabled && w > r * 2.2f + 2f) {
            int sheenTint = usePal ? RTConfigTheme.blend(0xFFFFFFFF, palB, 0.28f) : 0xFFFFFFFF;
            nvg.drawLine(vg, x + Math.max(2f, r), y + 0.8f, x + w - Math.max(2f, r), y + 0.8f, 0.85f,
                    RTConfigTheme.withAlpha(sheenTint, Math.round(appearAlpha * (26f + glowPower * 75f))));
        }

        // 4. Minimalist luminous border
        boolean paradise = RTConfigTheme.isParadiseTheme() && !usePal;
        int restBorder = enabled
                ? (paradise
                    ? 0xCCE5B84B
                    : RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.lightSurface ? 0xFF94A3B8 : 0xFFFFFFFF, glowEdge, usePal ? 0.62f : 0.45f),
                    prof.lightSurface ? 140 : (usePal ? 132 : 108)))
                : RTConfigTheme.withAlpha(paradise ? 0xFFD9A93E : 0xFF94A3B8, 56);
        int hovBorder = paradise ? 0xFFF59E0B : RTConfigTheme.blend(glowEdge, 0xFFFFFFFF, 0.38f);
        int finalBorder = scaleAlpha(RTConfigTheme.blend(restBorder, hovBorder, glowPower), appearAlpha);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, finalBorder, r,
                (enabled && glowPower > 0.08f) ? (1.1f + glowPower * 0.4f) : (paradise ? 1.1f : 1.0f));
    }

    /**
     * Renders selectable decorative backdrop FX (Orbit Ring, White Halo, Glow Aura, None)
     * behind either the Crystal Hero Emblem (for3DBlock = false) or the Rotating 3D Block (for3DBlock = true).
     */
    public static void drawHeroBackdropEffect(NanoVGHelper nvg, long vg,
                                              float cx, float cy, float titleH,
                                              float progress, double timeSec, boolean for3DBlock) {
        int mode = RTConfigMainMenuConfig.heroBackdropStyle;
        if (mode == 3) return; // None
        float p = Math.max(0f, Math.min(1f, progress));
        if (p <= 0.01f) return;

        ThemeVisualProfile prof = getActiveProfile();
        int[] wpPal = getWallpaperAccentPaletteIfActive();
        int colPrimary = (wpPal != null && wpPal.length >= 1) ? wpPal[0] : prof.primary;
        int colSecondary = (wpPal != null && wpPal.length >= 2) ? wpPal[1] : prof.secondary;
        int colThird = (wpPal != null && wpPal.length >= 3) ? wpPal[2] : colSecondary;
        int colGlowCore = (wpPal != null && wpPal.length >= 1)
                ? RTConfigTheme.blend(wpPal[wpPal.length >= 2 ? 1 : 0], 0xFFFFFFFF, 0.42f)
                : prof.glowCore;

        float breathe = 0.76f + 0.24f * (float) Math.sin(timeSec * 2.1);
        float baseR = Math.max(24f, titleH * (for3DBlock ? 1.10f : 1.05f));

        if (mode == 0) {
            // Orbit Ring: tilted luminous elliptical halo + orbiting star node(s)
            float orbitRx = for3DBlock ? Math.max(46f, baseR * 1.36f) : Math.max(82f, titleH * 2.12f);
            float orbitRy = for3DBlock ? Math.max(16f, baseR * 0.46f) : Math.max(16f, titleH * 0.52f);
            float tiltDeg = for3DBlock ? -14.0f : -5.5f;

            nvg.translate(vg, cx, cy);
            nvg.rotate(vg, tiltDeg);
            nvg.drawHollowEllipse(vg, 0f, 0f, orbitRx, orbitRy,
                    RTConfigTheme.withAlpha(colPrimary, Math.round(p * (48f + breathe * 28f))), 3.0f);
            if (wpPal != null && wpPal.length >= 2) {
                nvg.drawHollowEllipse(vg, 0f, 0f, orbitRx * 1.04f, orbitRy * 1.04f,
                        RTConfigTheme.withAlpha(colThird, Math.round(p * (34f + breathe * 22f))), 2.2f);
            }
            nvg.drawHollowEllipse(vg, 0f, 0f, orbitRx, orbitRy,
                    RTConfigTheme.withAlpha(colGlowCore, Math.round(p * (96f + breathe * 52f))), 1.15f);

            double orbAngle = timeSec * 1.15;
            float ox = (float) Math.cos(orbAngle) * orbitRx;
            float oy = (float) Math.sin(orbAngle) * orbitRy;
            nvg.drawCircle(vg, ox, oy, 5.2f, RTConfigTheme.withAlpha(colPrimary, Math.round(p * 110f)));
            nvg.drawCircle(vg, ox, oy, 2.2f, RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 245f)));

            double oppAngle = orbAngle + Math.PI;
            float ox2 = (float) Math.cos(oppAngle) * orbitRx;
            float oy2 = (float) Math.sin(oppAngle) * orbitRy;
            nvg.drawCircle(vg, ox2, oy2, 3.0f, RTConfigTheme.withAlpha(colSecondary, Math.round(p * 95f)));
            nvg.drawCircle(vg, ox2, oy2, 1.3f, RTConfigTheme.withAlpha(colGlowCore, Math.round(p * 210f)));

            if (wpPal != null && wpPal.length >= 3) {
                double triAngle = orbAngle + Math.PI * 0.55;
                float ox3 = (float) Math.cos(triAngle) * orbitRx;
                float oy3 = (float) Math.sin(triAngle) * orbitRy;
                nvg.drawCircle(vg, ox3, oy3, 3.4f, RTConfigTheme.withAlpha(colThird, Math.round(p * 95f)));
                nvg.drawCircle(vg, ox3, oy3, 1.4f, RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 215f)));
            }
            nvg.rotate(vg, -tiltDeg);
            nvg.translate(vg, -cx, -cy);
        } else if (mode == 1) {
            // White Halo: luminous feathered white glow disc + crisp concentric white halo rings
            float discR = baseR * (for3DBlock ? 1.34f : 1.56f);
            nvg.drawCircle(vg, cx, cy, discR * 1.24f, RTConfigTheme.withAlpha(wpPal != null ? colPrimary : 0xFFFFFFFF, Math.round(p * 28f)));
            nvg.drawCircle(vg, cx, cy, discR, RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 48f)));
            nvg.drawCircle(vg, cx, cy, discR * 0.74f, RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 78f)));
            nvg.drawCircle(vg, cx, cy, discR * 0.46f, RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 95f)));

            float ringR = discR * 0.96f;
            nvg.drawHollowEllipse(vg, cx, cy, ringR, ringR,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * (140f + breathe * 55f))), 1.35f);
            nvg.drawHollowEllipse(vg, cx, cy, ringR * 0.78f, ringR * 0.78f,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 74f)), 0.85f);

            float tw = 0.65f + 0.35f * (float) Math.sin(timeSec * 2.8);
            drawFourPointSparkle(nvg, vg, cx - ringR * 0.72f, cy - ringR * 0.70f, 4.4f * tw,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 220f)),
                    RTConfigTheme.withAlpha(colPrimary, Math.round(p * 70f)));
            drawFourPointSparkle(nvg, vg, cx + ringR * 0.72f, cy + ringR * 0.70f, 4.0f * tw,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 200f)),
                    RTConfigTheme.withAlpha(colSecondary, Math.round(p * 65f)));
        } else {
            // Glow Aura: multi-layered theme or multi-color wallpaper radial bloom halo + accent diamonds
            float auraR = baseR * (for3DBlock ? 1.44f : 1.72f);
            nvg.drawCircle(vg, cx, cy, auraR * 1.15f, RTConfigTheme.withAlpha(colPrimary, Math.round(p * breathe * 38f)));
            nvg.drawCircle(vg, cx, cy, auraR * 0.82f, RTConfigTheme.withAlpha(colSecondary, Math.round(p * breathe * 52f)));
            nvg.drawCircle(vg, cx, cy, auraR * 0.48f, RTConfigTheme.withAlpha(wpPal != null && wpPal.length >= 3 ? colThird : colGlowCore, Math.round(p * breathe * 48f)));

            float pulseR = auraR * (0.94f + 0.04f * breathe);
            nvg.drawHollowEllipse(vg, cx, cy, pulseR, pulseR,
                    RTConfigTheme.withAlpha(colGlowCore, Math.round(p * (72f + breathe * 40f))), 1.1f);
            for (int i = 0; i < 4; i++) {
                double a = timeSec * 0.55 + i * (Math.PI * 0.5);
                float sx = cx + (float) Math.cos(a) * pulseR;
                float sy = cy + (float) Math.sin(a) * pulseR;
                int starC = (wpPal != null && wpPal.length > 0) ? wpPal[i % wpPal.length] : colGlowCore;
                drawFourPointSparkle(nvg, vg, sx, sy, 3.6f,
                        RTConfigTheme.withAlpha(RTConfigTheme.blend(starC, 0xFFFFFFFF, 0.35f), Math.round(p * 200f)),
                        RTConfigTheme.withAlpha(starC, Math.round(p * 80f)));
            }
        }
    }

    /**
     * Draws a rich, multi-faceted luminous crystal spire emblem with side wing shards,
     * specular bevel lines, glowing inner core, and 4-point sparkles behind the Hero Title.
     */
    public static void drawCrystalHeroOrnament(NanoVGHelper nvg, long vg,
                                               float cx, float cy, float titleW, float titleH,
                                               float progress, double timeSec) {
        ThemeVisualProfile prof = getActiveProfile();
        int[] wpPal = getWallpaperAccentPaletteIfActive();
        int c0 = (wpPal != null && wpPal.length >= 1) ? wpPal[0] : prof.primary;
        int c1 = (wpPal != null && wpPal.length >= 2) ? wpPal[1] : prof.secondary;
        int c2 = (wpPal != null && wpPal.length >= 3) ? wpPal[2] : c1;
        int glowCore = (wpPal != null && wpPal.length >= 1)
                ? RTConfigTheme.blend(c1, 0xFFFFFFFF, 0.42f)
                : prof.glowCore;

        float breathe = 0.74f + 0.26f * (float) Math.sin(timeSec * 2.2);
        float p = Math.max(0f, Math.min(1f, progress));

        // 1. Subtle immediate jewel glow around crystal core (cycles across multi-color palette if present)
        float auraRx = Math.max(64f, titleW * 0.44f);
        float auraRy = Math.max(24f, titleH * 0.92f);
        nvg.drawEllipse(vg, cx, cy, auraRx, auraRy,
                RTConfigTheme.withAlpha(c0, Math.round(p * breathe * 28f)));
        if (wpPal != null && wpPal.length >= 2) {
            nvg.drawEllipse(vg, cx - auraRx * 0.22f, cy, auraRx * 0.65f, auraRy * 0.85f,
                    RTConfigTheme.withAlpha(c1, Math.round(p * breathe * 20f)));
            nvg.drawEllipse(vg, cx + auraRx * 0.22f, cy, auraRx * 0.65f, auraRy * 0.85f,
                    RTConfigTheme.withAlpha(c2, Math.round(p * breathe * 20f)));
        }

        // 2. Main crystal geometry + side crystal shards
        float shardH = titleH * 1.42f + breathe * 2.5f;
        float shardW = Math.max(13f, titleH * 0.44f);
        float shoulderY = shardH * 0.24f;
        float floatY = (float) Math.sin(timeSec * 1.8) * 1.8f;
        float scy = cy + floatY;

        // Soft outer crystal silhouette bloom
        nvg.drawTriangle(vg, cx, scy - shardH - 5f, cx - shardW * 1.48f, scy, cx + shardW * 1.48f, scy,
                RTConfigTheme.withAlpha(c0, Math.round(p * 48f)));
        nvg.drawTriangle(vg, cx, scy + shardH + 5f, cx - shardW * 1.48f, scy, cx + shardW * 1.48f, scy,
                RTConfigTheme.withAlpha(wpPal != null && wpPal.length >= 2 ? c1 : c0, Math.round(p * 48f)));

        // Flanking miniature side crystal wings for refined jewel silhouette
        float sideOffX = shardW * 0.92f;
        float sideH = shardH * 0.56f;
        float sideW = shardW * 0.44f;
        nvg.drawTriangle(vg, cx - sideOffX - sideW * 0.5f, scy - sideH, cx - sideOffX - sideW * 1.3f, scy + sideH * 0.2f, cx - sideOffX + sideW * 0.2f, scy - sideH * 0.1f,
                RTConfigTheme.withAlpha(c1, Math.round(p * 155f)));
        nvg.drawTriangle(vg, cx + sideOffX + sideW * 0.5f, scy - sideH, cx + sideOffX + sideW * 1.3f, scy + sideH * 0.2f, cx + sideOffX - sideW * 0.2f, scy - sideH * 0.1f,
                RTConfigTheme.withAlpha(c2, Math.round(p * 165f)));

        // Outer crystal 6-point hexagonal beveled diamond
        int fTopLeft = RTConfigTheme.withAlpha(RTConfigTheme.blend(glowCore, c0, 0.35f), Math.round(p * 215f));
        int fTopRight = RTConfigTheme.withAlpha(c1, Math.round(p * 200f));
        int fMidLeft = RTConfigTheme.withAlpha(c0, Math.round(p * 185f));
        int fMidRight = RTConfigTheme.withAlpha(c2, Math.round(p * 205f));
        int fBotLeft = RTConfigTheme.withAlpha(RTConfigTheme.blend(c0, c1, 0.48f), Math.round(p * 200f));
        int fBotRight = RTConfigTheme.withAlpha(RTConfigTheme.blend(c2, 0xFF090612, 0.30f), Math.round(p * 220f));

        // Upper pyramid facets
        nvg.drawTriangle(vg, cx, scy - shardH, cx - shardW, scy - shoulderY, cx, scy, fTopLeft);
        nvg.drawTriangle(vg, cx, scy - shardH, cx, scy, cx + shardW, scy - shoulderY, fTopRight);
        // Middle girdle facets
        nvg.drawTriangle(vg, cx - shardW, scy - shoulderY, cx - shardW * 0.92f, scy + shoulderY, cx, scy, fMidLeft);
        nvg.drawTriangle(vg, cx + shardW, scy - shoulderY, cx, scy, cx + shardW * 0.92f, scy + shoulderY, fMidRight);
        // Lower pyramid facets
        nvg.drawTriangle(vg, cx, scy + shardH, cx - shardW * 0.92f, scy + shoulderY, cx, scy, fBotLeft);
        nvg.drawTriangle(vg, cx, scy + shardH, cx, scy, cx + shardW * 0.92f, scy + shoulderY, fBotRight);

        // Glowing inner luminous core gem
        float coreH = shardH * 0.56f;
        float coreW = shardW * 0.46f;
        nvg.drawTriangle(vg, cx, scy - coreH, cx - coreW, scy, cx, scy,
                RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * (145f + breathe * 65f))));
        nvg.drawTriangle(vg, cx, scy - coreH, cx, scy, cx + coreW, scy,
                RTConfigTheme.withAlpha(glowCore, Math.round(p * (150f + breathe * 55f))));
        nvg.drawTriangle(vg, cx, scy + coreH, cx - coreW, scy, cx, scy,
                RTConfigTheme.withAlpha(RTConfigTheme.blend(c1, glowCore, 0.45f), Math.round(p * 165f)));
        nvg.drawTriangle(vg, cx, scy + coreH, cx, scy, cx + coreW, scy,
                RTConfigTheme.withAlpha(c2, Math.round(p * 175f)));

        // Crisp specular bevel edge lines & central ridge highlight
        int ridgeCol = RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 195f));
        int edgeCol = RTConfigTheme.withAlpha(RTConfigTheme.blend(glowCore, 0xFFFFFFFF, 0.50f), Math.round(p * 185f));
        nvg.drawLine(vg, cx, scy - shardH, cx, scy + shardH, 0.95f, ridgeCol);
        nvg.drawLine(vg, cx - shardW, scy - shoulderY, cx + shardW, scy - shoulderY, 0.75f,
                RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 115f)));
        nvg.drawLine(vg, cx, scy - shardH, cx - shardW, scy - shoulderY, 1.0f, edgeCol);
        nvg.drawLine(vg, cx, scy - shardH, cx + shardW, scy - shoulderY, 1.0f, edgeCol);
        nvg.drawLine(vg, cx - shardW, scy - shoulderY, cx - shardW * 0.92f, scy + shoulderY, 0.9f, edgeCol);
        nvg.drawLine(vg, cx + shardW, scy - shoulderY, cx + shardW * 0.92f, scy + shoulderY, 0.9f, edgeCol);
        nvg.drawLine(vg, cx - shardW * 0.92f, scy + shoulderY, cx, scy + shardH, 1.0f, edgeCol);
        nvg.drawLine(vg, cx + shardW * 0.92f, scy + shoulderY, cx, scy + shardH, 1.0f, edgeCol);

        // Luminous apex flares + framing 4-point sparkles
        float flareTw = 0.65f + 0.35f * (float) Math.sin(timeSec * 3.4);
        drawFourPointSparkle(nvg, vg, cx, scy - shardH, 4.6f + flareTw * 1.4f,
                RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 235f * flareTw)),
                RTConfigTheme.withAlpha(glowCore, Math.round(p * 95f)));
        float starSpreadX = Math.max(48f, titleW * 0.45f);
        float starSpreadY = Math.max(16f, titleH * 0.42f);
        float starTwinkleA = 0.6f + 0.4f * (float) Math.sin(timeSec * 3.1);
        float starTwinkleB = 0.6f + 0.4f * (float) Math.cos(timeSec * 2.6 + 1.0);
        drawFourPointSparkle(nvg, vg, cx + starSpreadX, scy + starSpreadY,
                5.2f + starTwinkleA * 1.7f,
                RTConfigTheme.withAlpha(RTConfigTheme.blend(c1, 0xFFFFFFFF, 0.35f), Math.round(p * 235f * starTwinkleA)),
                RTConfigTheme.withAlpha(c0, Math.round(p * 95f * starTwinkleA)));
        drawFourPointSparkle(nvg, vg, cx - starSpreadX * 0.94f, scy - starSpreadY * 0.96f,
                4.1f + starTwinkleB * 1.4f,
                RTConfigTheme.withAlpha(RTConfigTheme.blend(c2, 0xFFFFFFFF, 0.35f), Math.round(p * 210f * starTwinkleB)),
                RTConfigTheme.withAlpha(c1, Math.round(p * 85f * starTwinkleB)));
    }

    /**
     * Draws symmetrical fading horizon lines + glowing 4-point stars flanking screen titles
     * like Options, Controls, Video Settings.
     */
    public static void drawTitleDividerOrnaments(NanoVGHelper nvg, long vg,
                                                 float cx, float y, float innerGapHalfW, float lineLen, double timeSec) {
        ThemeVisualProfile prof = getActiveProfile();
        float pulse = 0.72f + 0.28f * (float) Math.sin(timeSec * 2.5);
        float starLeftX = cx - innerGapHalfW;
        float starRightX = cx + innerGapHalfW;
        float starSize = 6.2f + pulse * 1.2f;

        nvg.drawGradientRect(vg, starLeftX - 8f - lineLen, y - 0.6f, lineLen, 1.2f,
                0x00000000, RTConfigTheme.withAlpha(prof.glowCore, 165), NanoVGHelper.GradientDirection.RIGHT);
        nvg.drawGradientRect(vg, starRightX + 8f, y - 0.6f, lineLen, 1.2f,
                RTConfigTheme.withAlpha(prof.glowCore, 165), 0x00000000, NanoVGHelper.GradientDirection.RIGHT);

        int coreCol = RTConfigTheme.withAlpha(prof.glowCore, Math.round(235f * pulse));
        int haloCol = RTConfigTheme.withAlpha(prof.primary, Math.round(90f * pulse));
        drawFourPointSparkle(nvg, vg, starLeftX, y, starSize, coreCol, haloCol);
        drawFourPointSparkle(nvg, vg, starRightX, y, starSize, coreCol, haloCol);

        drawFourPointSparkle(nvg, vg, starLeftX - 14f, y - 5.5f, 3.0f,
                RTConfigTheme.withAlpha(prof.secondary, Math.round(170f * pulse)), 0);
        drawFourPointSparkle(nvg, vg, starRightX + 14f, y - 5.5f, 3.0f,
                RTConfigTheme.withAlpha(prof.secondary, Math.round(170f * pulse)), 0);
    }

    /**
     * Draws the translucent glass container frame with double concentric glowing borders
     * and corner diamond sparkles for Multiplayer / Singleplayer / List screens (Screenshot 2).
     */
    public static void drawGlassFrameContainer(NanoVGHelper nvg, long vg,
                                               float x, float y, float w, float h, float radius,
                                               double timeSec, float openProg, boolean blurredBackdropActive) {
        ThemeVisualProfile prof = getActiveProfile();
        float p = Math.max(0.15f, Math.min(1f, openProg));
        float r = Math.max(6f, Math.min(radius, Math.min(w, h) * 0.25f));

        // Soft outer frame bloom halo
        nvg.drawRoundedRect(vg, x - 5f, y - 5f, w + 10f, h + 10f,
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 30f)), r + 5f);
        nvg.drawRoundedRect(vg, x - 2f, y - 2f, w + 4f, h + 4f,
                RTConfigTheme.withAlpha(prof.secondary, Math.round(p * 42f)), r + 2f);

        // Translucent frosted panel body (lighter tint when FBO blur shader is underneath)
        float baseAlphaMul = blurredBackdropActive ? 0.56f : 1.0f;
        int baseTop = prof.lightSurface ? 0xFFC2CCDA : RTConfigTheme.blend(0xFF0A0812, prof.primary, 0.08f);
        int baseBot = prof.lightSurface ? 0xFFADB9CA : RTConfigTheme.blend(0xFF06040C, prof.secondary, 0.06f);
        int bodyTop = RTConfigTheme.withAlpha(baseTop, Math.round(p * baseAlphaMul * (prof.lightSurface ? 190f : 148f)));
        int bodyBot = RTConfigTheme.withAlpha(baseBot, Math.round(p * baseAlphaMul * (prof.lightSurface ? 205f : 172f)));
        nvg.drawGradientRoundedRect(vg, x, y, w, h, bodyTop, bodyBot, r, NanoVGHelper.GradientDirection.DOWN);

        // Top interior sheen
        nvg.drawGradientRoundedRect(vg, x + 2f, y + 1.5f, w - 4f, Math.min(28f, h * 0.14f),
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * (prof.lightSurface ? 28f : 18f))),
                0x00FFFFFF, Math.max(4f, r - 2f), NanoVGHelper.GradientDirection.DOWN);

        // Outer neon border
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f,
                RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.34f), Math.round(p * 215f)),
                r, 1.35f);

        // Inner concentric glowing hairline border (3.5px inset — matches Screenshot 2 double border)
        if (w > 24f && h > 24f) {
            float inset = 3.5f;
            float innerR = Math.max(3f, r - inset);
            nvg.drawHollowRoundRect(vg, x + inset, y + inset, w - inset * 2f, h - inset * 2f,
                    RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.primary, prof.glowCore, 0.55f), Math.round(p * 110f)),
                    innerR, 0.9f);
        }

        // Corner 4-point sparkles framing the glass frame
        float pulse = 0.68f + 0.32f * (float) Math.sin(timeSec * 2.4);
        drawFourPointSparkle(nvg, vg, x + 13f, y + 3f, 3.6f,
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 190f * pulse)),
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 72f)));
        drawFourPointSparkle(nvg, vg, x + w - 13f, y + 3f, 4.3f,
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 225f * pulse)),
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 85f)));
        drawFourPointSparkle(nvg, vg, x + 13f, y + h - 3f, 3.8f,
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 195f * pulse)),
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 75f)));
        drawFourPointSparkle(nvg, vg, x + w - 13f, y + h - 3f, 3.6f,
                RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 185f * pulse)),
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 70f)));
    }

    /**
     * Draws the protruding top crown pill header with horizontal glowing wings & diamond tips (`◆`),
     * vector icon, and crisp title (drawn in postOverlay above scrolled items).
     */
    public static void drawCrownHeaderPill(NanoVGHelper nvg, long vg,
                                           float frameX, float frameY, float frameW,
                                           String title, SVG icon, double timeSec, float openProg) {
        if (title == null || title.isEmpty()) return;
        ThemeVisualProfile prof = getActiveProfile();
        float p = Math.max(0.15f, Math.min(1f, openProg));
        float pulse = 0.85f + 0.15f * (float) Math.sin(timeSec * 2.2);

        float fontSize = 10.6f;
        float iconSz = icon != null ? 10.5f : 0f;
        float textW = nvg.getTextWidth(vg, title, fontSize, Fonts.SEMIBOLD);
        float contentW = textW + (icon != null ? (iconSz + 6.5f) : 0f);
        float pillW = Math.min(frameW - 32f, Math.max(132f, contentW + 34f));
        float pillH = 21f;
        float pillX = frameX + (frameW - pillW) * 0.5f;
        float pillY = Math.max(4f, frameY - pillH - 5f);
        float pr = pillH * 0.5f;
        float midY = pillY + pillH * 0.5f;

        // Outer pill glow + opaque frosted matte backing so nothing bleeds through pill
        nvg.drawRoundedRect(vg, pillX - 3.5f, pillY - 3.5f, pillW + 7f, pillH + 7f,
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 42f * pulse)), pr + 3.5f);
        nvg.drawRoundedRect(vg, pillX - 1.5f, pillY - 1.5f, pillW + 3f, pillH + 3f,
                RTConfigTheme.withAlpha(prof.secondary, Math.round(p * 56f * pulse)), pr + 1.5f);

        int opaqueBaseTop = RTConfigTheme.blend(prof.lightSurface ? 0xFFC8D2E2 : 0xFF0B0E17, prof.primary, 0.24f);
        int opaqueBaseBot = RTConfigTheme.blend(prof.lightSurface ? 0xFFB2BFD3 : 0xFF070910, prof.secondary, 0.14f);
        nvg.drawGradientRoundedRect(vg, pillX, pillY, pillW, pillH,
                RTConfigTheme.withAlpha(opaqueBaseTop, Math.round(p * 252f)),
                RTConfigTheme.withAlpha(opaqueBaseBot, Math.round(p * 252f)),
                pr, NanoVGHelper.GradientDirection.DOWN);
        int topCol = scaleAlpha(RTConfigTheme.blend(prof.hoverTop, prof.primary, 0.22f), p * 0.85f);
        int botCol = scaleAlpha(prof.glassBot, p * 0.85f);
        nvg.drawGradientRoundedRect(vg, pillX, pillY, pillW, pillH, topCol, botCol, pr, NanoVGHelper.GradientDirection.DOWN);
        if (pillW > pr * 2.2f) {
            nvg.drawLine(vg, pillX + pr, pillY + 0.9f, pillX + pillW - pr, pillY + 0.9f, 0.9f,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(p * 145f)));
        }
        nvg.drawHollowRoundRect(vg, pillX + 0.5f, pillY + 0.5f, pillW - 1f, pillH - 1f,
                RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.45f), Math.round(p * 235f)),
                pr, 1.25f);

        // Centered icon + title text
        int txtCol = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF0F172A : 0xFFFFFFFF, Math.round(p * 255f));
        String fitted = fitText(nvg, vg, title, pillW - (icon != null ? iconSz + 22f : 18f), fontSize, Fonts.SEMIBOLD);
        float fitW = nvg.getTextWidth(vg, fitted, fontSize, Fonts.SEMIBOLD);
        float groupW = fitW + (icon != null ? (iconSz + 6f) : 0f);
        float gx = pillX + (pillW - groupW) * 0.5f;
        if (icon != null) {
            nvg.drawSvg(vg, icon, gx, midY - iconSz * 0.5f, iconSz, iconSz,
                    RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 245f)));
            nvg.drawText(vg, fitted, gx + iconSz + 6f, midY + 0.45f, txtCol, fontSize, Fonts.SEMIBOLD);
        } else {
            nvg.drawCenteredText(vg, fitted, pillX + pillW * 0.5f, midY + 0.45f, txtCol, fontSize, Fonts.SEMIBOLD);
        }
    }

    /**
     * Draws the sleek lower inner glass sub-capsule (Multiplayer LAN scan indicator / Singleplayer summary)
     * with glowing border wings and optional 3 pulsing rings (`o o o`).
     */
    public static void drawGlassSubCapsule(NanoVGHelper nvg, long vg,
                                           float cx, float boxY, float boxW, float boxH,
                                           String text, boolean scanningDots, double timeSec, float openProg) {
        ThemeVisualProfile prof = getActiveProfile();
        float p = Math.max(0.15f, Math.min(1f, openProg));
        float x = cx - boxW * 0.5f;
        float r = boxH * 0.5f;
        float midY = boxY + boxH * 0.5f;

        nvg.drawRoundedRect(vg, x - 2f, boxY - 2f, boxW + 4f, boxH + 4f,
                RTConfigTheme.withAlpha(prof.primary, Math.round(p * 26f)), r + 2f);
        int fillTop = scaleAlpha(prof.glassTop, p * 0.92f);
        int fillBot = scaleAlpha(prof.glassBot, p * 0.95f);
        nvg.drawGradientRoundedRect(vg, x, boxY, boxW, boxH, fillTop, fillBot, r, NanoVGHelper.GradientDirection.DOWN);
        nvg.drawHollowRoundRect(vg, x + 0.5f, boxY + 0.5f, boxW - 1f, boxH - 1f,
                RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.30f), Math.round(p * 175f)),
                r, 1.0f);

        // Delicate left/right diamond dots on pill edge
        drawCrystalShard(nvg, vg, x + 6f, midY, 2.0f, 0f, RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 185f)));
        drawCrystalShard(nvg, vg, x + boxW - 6f, midY, 2.0f, 0f, RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * 185f)));

        int txtCol = RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF1E293B : 0xFFE2E8F0, Math.round(p * 235f));
        String fitted = fitText(nvg, vg, text, Math.max(40f, boxW - 24f), 8.2f, Fonts.MEDIUM);
        if (scanningDots) {
            nvg.drawCenteredText(vg, fitted, cx, boxY + boxH * 0.34f, txtCol, 8.2f, Fonts.MEDIUM);
            float dotY = boxY + boxH * 0.72f;
            float spacing = 7.5f;
            for (int i = 0; i < 3; i++) {
                double phase = (timeSec * 2.8 - i * 0.45);
                float pulse = 0.38f + 0.62f * (float) (0.5 + 0.5 * Math.sin(phase));
                float dx = cx + (i - 1) * spacing;
                float dr = 1.9f + pulse * 0.45f;
                nvg.drawCircle(vg, dx, dotY, dr + 1.4f, RTConfigTheme.withAlpha(prof.primary, Math.round(p * pulse * 75f)));
                nvg.drawHollowEllipse(vg, dx, dotY, dr, dr, RTConfigTheme.withAlpha(prof.glowCore, Math.round(p * (135f + pulse * 120f))), 0.95f);
            }
        } else {
            nvg.drawCenteredText(vg, fitted, cx, midY + 0.4f, txtCol, 8.4f, Fonts.MEDIUM);
        }
    }

    /**
     * Draws a translucent themed glass card behind a GuiSlot server or world row matching Screenshot 2.
     */
    public static void drawSlotRowGlassCard(NanoVGHelper nvg, long vg,
                                            float x, float y, float w, float h, float radius,
                                            boolean hovered, boolean selected, float hoverAnim) {
        drawSlotRowGlassCard(nvg, vg, x, y, w, h, radius, hovered, selected, hoverAnim, false);
    }

    public static void drawSlotRowGlassCard(NanoVGHelper nvg, long vg,
                                            float x, float y, float w, float h, float radius,
                                            boolean hovered, boolean selected, float hoverAnim, boolean favorite) {
        ThemeVisualProfile prof = getActiveProfile();
        float power = selected ? Math.max(0.85f, hoverAnim) : hoverAnim * 0.72f;
        float r = Math.max(3f, Math.min(radius, Math.min(w, h) * 0.35f));

        if (power > 0.04f || favorite) {
            int glowCol = favorite
                    ? RTConfigTheme.withAlpha(0xFFFBBF24, Math.round(Math.max(0.28f, power) * 34f))
                    : RTConfigTheme.withAlpha(prof.primary, Math.round(power * 34f));
            nvg.drawRoundedRect(vg, x - 1.5f, y - 1.5f, w + 3f, h + 3f, glowCol, r + 1.5f);
        }

        boolean paradise = RTConfigTheme.isParadiseTheme();
        int idleTop = paradise ? 0xCCD7CBAF : (prof.lightSurface ? 0x9AC5CFDE : 0x4E120E1D);
        int idleBot = paradise ? 0xD4C5B389 : (prof.lightSurface ? 0xAAAEBBD0 : 0x64090710);
        if (favorite) {
            idleTop = RTConfigTheme.blend(idleTop, 0xFFFEF3C7, prof.lightSurface ? 0.24f : 0.10f);
            idleBot = RTConfigTheme.blend(idleBot, 0xFFF59E0B, prof.lightSurface ? 0.14f : 0.08f);
        }
        int topCol = RTConfigTheme.blend(idleTop, prof.hoverTop, power * 0.86f);
        int botCol = RTConfigTheme.blend(idleBot, prof.hoverBot, power * 0.88f);
        nvg.drawGradientRoundedRect(vg, x, y, w, h, topCol, botCol, r, NanoVGHelper.GradientDirection.DOWN);

        if (power > 0.08f) {
            nvg.drawGradientRoundedRect(vg, x + 1f, y + 1f, Math.max(2f, w - 2f), Math.max(2f, h * 0.48f),
                    RTConfigTheme.withAlpha(prof.glowCore, Math.round(power * 26f)),
                    0x00FFFFFF, Math.max(1f, r - 1f), NanoVGHelper.GradientDirection.DOWN);
        }

        if (favorite && h > 10f) {
            nvg.drawGradientRoundedRect(vg, x + 1.8f, y + 4.5f, 2.2f, Math.max(4f, h - 9f),
                    0xFFFDE68A, 0xFFF59E0B, 1.1f, NanoVGHelper.GradientDirection.DOWN);
        }

        int restBorder = favorite
                ? 0xCCF59E0B
                : (paradise ? 0xB8E5B84B : RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.25f), prof.lightSurface ? 80 : 48));
        int activeBorder = favorite
                ? 0xFFFBBF24
                : (paradise ? 0xFFF59E0B : RTConfigTheme.withAlpha(RTConfigTheme.blend(prof.secondary, 0xFFFFFFFF, 0.45f), selected ? 235 : 195));
        int borderCol = RTConfigTheme.blend(restBorder, activeBorder, power);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, borderCol, r, (selected || favorite) ? 1.2f : 0.85f);
    }

    /**
     * Draws a glowing vertical pill scrollbar track, thumb, and minimalist themed up/down arrow buttons.
     */
    public static void drawGlassScrollbar(NanoVGHelper nvg, long vg,
                                          float barX, float trackTop, float trackH,
                                          float thumbTop, float thumbH, boolean hoveringThumb) {
        drawGlassScrollbar(nvg, vg, barX, trackTop, trackH, thumbTop, thumbH, hoveringThumb, false, false);
    }

    public static void drawGlassScrollbar(NanoVGHelper nvg, long vg,
                                          float barX, float trackTop, float trackH,
                                          float thumbTop, float thumbH,
                                          boolean hoveringThumb, boolean hoverUpArrow, boolean hoverDownArrow) {
        if (trackH <= 4f || thumbH <= 2f) return;
        ThemeVisualProfile prof = getActiveProfile();
        float trackW = 4.0f;
        float rx = barX;
        float cx = rx + trackW * 0.5f;

        boolean hasArrows = trackH >= 28f;
        float arrowZone = hasArrows ? 10f : 0f;
        float innerTop = trackTop + arrowZone;
        float innerH = Math.max(6f, trackH - arrowZone * 2f);

        if (hasArrows) {
            int upCol = RTConfigTheme.withAlpha(
                    hoverUpArrow ? prof.glowCore : (prof.lightSurface ? 0xFF334155 : 0xFFCBD5E1),
                    hoverUpArrow ? 250 : 185
            );
            int downCol = RTConfigTheme.withAlpha(
                    hoverDownArrow ? prof.glowCore : (prof.lightSurface ? 0xFF334155 : 0xFFCBD5E1),
                    hoverDownArrow ? 250 : 185
            );
            if (hoverUpArrow) {
                nvg.drawCircle(vg, cx, trackTop + 4.2f, 5.4f, RTConfigTheme.withAlpha(prof.primary, 72));
            }
            if (hoverDownArrow) {
                nvg.drawCircle(vg, cx, trackTop + trackH - 4.2f, 5.4f, RTConfigTheme.withAlpha(prof.primary, 72));
            }
            nvg.drawTriangle(vg, cx, trackTop + 1.8f, cx - 3.2f, trackTop + 6.2f, cx + 3.2f, trackTop + 6.2f, upCol);
            float botBaseY = trackTop + trackH - 6.2f;
            float botTipY = trackTop + trackH - 1.8f;
            nvg.drawTriangle(vg, cx - 3.2f, botBaseY, cx + 3.2f, botBaseY, cx, botTipY, downCol);
        }

        nvg.drawRoundedRect(vg, rx, innerTop, trackW, innerH,
                RTConfigTheme.withAlpha(prof.lightSurface ? 0xFF94A3B8 : 0xFF000000, 90), trackW * 0.5f);

        float clampedTop = Math.max(innerTop, Math.min(innerTop + innerH - thumbH, thumbTop));
        float glowPad = hoveringThumb ? 2.2f : 1.4f;
        nvg.drawRoundedRect(vg, rx - glowPad, clampedTop - glowPad, trackW + glowPad * 2f, thumbH + glowPad * 2f,
                RTConfigTheme.withAlpha(prof.primary, hoveringThumb ? 95 : 54), (trackW + glowPad * 2f) * 0.5f);
        nvg.drawGradientRoundedRect(vg, rx, clampedTop, trackW, thumbH,
                RTConfigTheme.withAlpha(prof.glowCore, 235),
                RTConfigTheme.withAlpha(prof.primary, 240),
                trackW * 0.5f, NanoVGHelper.GradientDirection.DOWN);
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
