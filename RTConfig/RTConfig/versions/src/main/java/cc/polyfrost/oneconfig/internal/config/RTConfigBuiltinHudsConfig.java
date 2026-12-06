package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.HUD;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.hud.SingleTextHud;
import cc.polyfrost.oneconfig.hud.TextHud;
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.RTConfigTweaks;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.TextRenderer;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Built-in RTConfig HUD modules for Minecraft 1.8.9 Forge:
 * - FPS, CPS, Ping, Coordinates (+ Facing & Nether), Speed (b/s or km/h), Session Timer, Potion Status, Bedwars Resources
 * - One-click Style Copy (FPS -> all counters) & Global HUD Themes
 */
public class RTConfigBuiltinHudsConfig extends Config {
    private static RTConfigBuiltinHudsConfig INSTANCE;

    @Button(
            name = "Copy FPS Style to Other HUDs",
            description = "Clone FPS HUD colors, border, corner radius, scale & brackets to CPS, Ping, XYZ, Speed, Session, Potion & Resources.",
            text = "Copy FPS Style",
            category = "HUD Style & Copy",
            subcategory = "Quick Copy",
            size = 2
    )
    public void copyFpsStyle() {
        RTConfigAssetBridgeImpl.INSTANCE.copyHudStyleFromFps();
    }

    @Dropdown(
            name = "HUD Theme Preset",
            description = "Choose a preset style to apply across all built-in HUD counters at once.",
            category = "HUD Style & Copy",
            subcategory = "Theme Presets",
            options = {"RTConfig Crimson", "Frosted Minimal", "Neon Accent", "Clean No-Box", "Left Accent Bar", "Minecraft Cobblestone", "Full RGB", "Fully Transparent"}
    )
    public static int hudThemePreset = 0;

    @Button(
            name = "Apply Theme to All HUDs",
            description = "Apply the selected theme preset across FPS, CPS, Ping, XYZ, Speed, Session, Potion Status & Bedwars Resources.",
            text = "Apply Theme",
            category = "HUD Style & Copy",
            subcategory = "Theme Presets",
            size = 2
    )
    public void applyHudTheme() {
        RTConfigAssetBridgeImpl.INSTANCE.applyHudThemeToAll(hudThemePreset);
    }

    @HUD(
            name = "FPS Counter",
            category = "Performance"
    )
    public FpsHud fpsHud = new FpsHud();

    @HUD(
            name = "CPS Counter",
            category = "Combat"
    )
    public CpsHud cpsHud = new CpsHud();

    @HUD(
            name = "Ping Counter",
            category = "Performance"
    )
    public PingHud pingHud = new PingHud();

    @HUD(
            name = "Coordinates",
            category = "World"
    )
    public CoordsHud coordsHud = new CoordsHud();

    @HUD(
            name = "Speed (b/s)",
            category = "Movement"
    )
    public SpeedHud speedHud = new SpeedHud();

    @HUD(
            name = "Session Timer",
            category = "Session"
    )
    public SessionHud sessionHud = new SessionHud();

    @HUD(
            name = "Potion Status",
            category = "Combat"
    )
    public PotionStatusHud potionHud = new PotionStatusHud();

    @HUD(
            name = "Bedwars Resources",
            category = "Combat"
    )
    public BedwarsResourcesHud bwResourcesHud = new BedwarsResourcesHud();

    public RTConfigBuiltinHudsConfig() {
        super(new cc.polyfrost.oneconfig.config.data.Mod("RTConfig HUDs", cc.polyfrost.oneconfig.config.data.ModType.HUD, SVGs.GAUGE_FILL.filePath), "rtconfig_huds.json");
        initialize();
        INSTANCE = this;
    }

    public static RTConfigBuiltinHudsConfig getInstance() {
        return INSTANCE == null ? (INSTANCE = new RTConfigBuiltinHudsConfig()) : INSTANCE;
    }

    private static cc.polyfrost.oneconfig.config.core.OneColor defaultHudBg() {
        return new cc.polyfrost.oneconfig.config.core.OneColor(14, 10, 14, 210);
    }

    private static cc.polyfrost.oneconfig.config.core.OneColor defaultHudBorder() {
        int acc = RTConfigTheme.accent();
        return new cc.polyfrost.oneconfig.config.core.OneColor((acc >> 16) & 0xFF, (acc >> 8) & 0xFF, acc & 0xFF, 145);
    }

    public static class FpsHud extends SingleTextHud {
        @Switch(
                name = "Color-Code FPS"
        )
        public boolean dynamicColor = false;

        @Switch(
                name = "Show Indicator Dot"
        )
        public boolean showDot = false;

        public FpsHud() {
            super("FPS", true, 12, 12, 1.0f, true, true, 6f, 8f, 5f, defaultHudBg(), true, 1.1f, defaultHudBorder());
        }

        private int getFps(boolean example) {
            return example ? 240 : Math.max(0, Minecraft.getDebugFPS());
        }

        private int fpsHealthColor(int fps) {
            if (fps >= 120) return 0xFF4ADE80;
            if (fps >= 60) return 0xFFFACC15;
            if (fps >= 30) return 0xFFFB923C;
            return 0xFFF87171;
        }

        @Override
        protected int getValueColor(boolean example) {
            if (dynamicColor) {
                return fpsHealthColor(getFps(example));
            }
            return super.getValueColor(example);
        }

        @Override
        protected int getIndicatorDotColor(boolean example) {
            return showDot ? fpsHealthColor(getFps(example)) : 0;
        }

        @Override
        protected String getText(boolean example) {
            return String.valueOf(getFps(example));
        }
    }

    public static class CpsHud extends SingleTextHud {
        @Switch(
                name = "Show Right Click (RMB)"
        )
        public boolean showRmb = true;

        @Switch(
                name = "Highlight Active Clicks"
        )
        public boolean highlightClicks = true;

        public CpsHud() {
            super("CPS", true, 12, 42, 1.0f, true, true, 6f, 8f, 5f, defaultHudBg(), true, 1.1f, defaultHudBorder());
        }

        @Override
        protected int getValueColor(boolean example) {
            if (highlightClicks && !example) {
                int lmb = RTConfigTweaks.INSTANCE.getLeftCps();
                int rmb = showRmb ? RTConfigTweaks.INSTANCE.getRightCps() : 0;
                if (lmb > 0 || rmb > 0) {
                    int base = super.getValueColor(false);
                    return RTConfigTheme.blend(base, RTConfigTheme.accentLight(), 0.42f);
                }
            }
            return super.getValueColor(example);
        }

        @Override
        protected String getText(boolean example) {
            int lmb = example ? 12 : RTConfigTweaks.INSTANCE.getLeftCps();
            if (!showRmb) {
                return String.valueOf(lmb);
            }
            int rmb = example ? 4 : RTConfigTweaks.INSTANCE.getRightCps();
            return lmb + " | " + rmb;
        }
    }

    public static class PingHud extends SingleTextHud {
        @Switch(
                name = "Color-Code Ping"
        )
        public boolean colorCodePing = true;

        @Switch(
                name = "Show Signal Dot"
        )
        public boolean showSignalDot = true;

        public PingHud() {
            super("Ping", false, 12, 72, 1.0f, true, true, 6f, 8f, 5f, defaultHudBg(), true, 1.1f, defaultHudBorder());
        }

        private int getPingMs(boolean example) {
            if (example) return 24;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.thePlayer == null) return 0;
            NetHandlerPlayClient handler = mc.getNetHandler();
            if (handler == null) return 0;
            NetworkPlayerInfo info = handler.getPlayerInfo(mc.thePlayer.getUniqueID());
            return info != null ? Math.max(0, info.getResponseTime()) : 0;
        }

        private static int pingColor(int ping) {
            if (ping <= 55) return 0xFF4ADE80;
            if (ping <= 120) return 0xFFFACC15;
            if (ping <= 200) return 0xFFFB923C;
            return 0xFFF87171;
        }

        @Override
        protected int getValueColor(boolean example) {
            if (colorCodePing) {
                return pingColor(getPingMs(example));
            }
            return super.getValueColor(example);
        }

        @Override
        protected int getIndicatorDotColor(boolean example) {
            return showSignalDot ? pingColor(getPingMs(example)) : 0;
        }

        @Override
        protected String getText(boolean example) {
            return getPingMs(example) + " ms";
        }
    }

    public static class CoordsHud extends SingleTextHud {
        @Switch(
                name = "Compact Format"
        )
        public boolean compact = false;

        @Switch(
                name = "Show Facing Direction"
        )
        public boolean showFacing = true;

        @Switch(
                name = "Show Nether Coords"
        )
        public boolean showNether = false;

        public CoordsHud() {
            super("XYZ", true, 12, 102, 1.0f, true, true, 6f, 8f, 5f, defaultHudBg(), true, 1.1f, defaultHudBorder());
        }

        private static String facingShort(float yaw) {
            int idx = MathHelper.floor_double(((yaw * 8.0 / 360.0) + 0.5)) & 7;
            String[] dirs = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
            return dirs[idx];
        }

        @Override
        protected String getText(boolean example) {
            if (example) {
                String base = compact ? "128 64 -256" : "128, 64, -256";
                if (showNether) base += " (16, -32)";
                if (showFacing) base += " [NW]";
                return base;
            }
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.thePlayer == null) {
                return "0, 0, 0";
            }
            int x = MathHelper.floor_double(mc.thePlayer.posX);
            int y = MathHelper.floor_double(mc.thePlayer.posY);
            int z = MathHelper.floor_double(mc.thePlayer.posZ);
            StringBuilder sb = new StringBuilder();
            sb.append(compact ? (x + " " + y + " " + z) : (x + ", " + y + ", " + z));
            if (showNether && mc.theWorld != null && mc.theWorld.provider != null) {
                int dim = mc.theWorld.provider.getDimensionId();
                if (dim == 0) {
                    sb.append(" (").append(x >> 3).append(", ").append(z >> 3).append(")");
                } else if (dim == -1) {
                    sb.append(" (").append(x << 3).append(", ").append(z << 3).append(")");
                }
            }
            if (showFacing) {
                sb.append(" [").append(facingShort(mc.thePlayer.rotationYaw)).append("]");
            }
            return sb.toString();
        }
    }

    public static class SpeedHud extends SingleTextHud {
        @Switch(
                name = "Include Vertical (Y)"
        )
        public boolean includeVertical = false;

        @Dropdown(
                name = "Speed Unit",
                options = {"Blocks/s (b/s)", "km/h"}
        )
        public int unitMode = 0;

        public SpeedHud() {
            super("Speed", false, 12, 132, 1.0f, true, true, 6f, 8f, 5f, defaultHudBg(), true, 1.1f, defaultHudBorder());
        }

        @Override
        protected String getText(boolean example) {
            double speed = example ? 5.61 : RTConfigTweaks.INSTANCE.getSpeedBps(includeVertical);
            if (unitMode == 1) {
                return String.format(Locale.US, "%.1f km/h", speed * 3.6);
            }
            return String.format(Locale.US, "%.2f b/s", speed);
        }
    }

    public static class SessionHud extends SingleTextHud {
        @Dropdown(
                name = "Display Mode",
                options = {"Session + Server", "Session + Total", "Session Only", "Full (S | Srv | All)"}
        )
        public int displayMode = 0;

        public SessionHud() {
            super("Session", false, 12, 162, 1.0f, true, true, 6f, 8f, 5f, defaultHudBg(), true, 1.1f, defaultHudBorder());
        }

        @Override
        protected String getText(boolean example) {
            Minecraft mc = Minecraft.getMinecraft();
            long elapsedMs = example
                    ? (42 * 60 + 18) * 1000L
                    : Math.max(0L, System.currentTimeMillis() - RTConfigTweaks.INSTANCE.getSessionStartMs());
            String sessionStr = RTConfigTweaks.formatDuration(elapsedMs);
            if (displayMode == 2) {
                return sessionStr;
            }
            long srvMs = example ? (18L * 3600000L + 1440000L) : RTConfigTweaks.INSTANCE.getCurrentServerPlaytimeMs(mc);
            long totalMs = example ? (142L * 3600000L + 720000L) : RTConfigTweaks.INSTANCE.getTotalPlaytimeMs();
            String srvStr = RTConfigTweaks.formatHoursCompact(srvMs);
            String allStr = RTConfigTweaks.formatHoursCompact(totalMs);
            if (displayMode == 1) {
                return sessionStr + " | All " + allStr;
            }
            if (displayMode == 3) {
                return sessionStr + " | Srv " + srvStr + " | All " + allStr;
            }
            return sessionStr + " | Srv " + srvStr;
        }
    }

    public static class PotionStatusHud extends TextHud {
        @Switch(
                name = "Show Duration"
        )
        public boolean showDuration = true;

        @Switch(
                name = "Show Duration Bar"
        )
        public boolean showDurationBar = true;

        @Switch(
                name = "Show Pill Badges"
        )
        public boolean showDurationPill = true;

        @Switch(
                name = "Blink When Expiring (<5s)"
        )
        public boolean blinkExpiring = true;

        @Switch(
                name = "Compact Layout"
        )
        public boolean compactMode = false;

        @Switch(
                name = "Show Ambient Beacons"
        )
        public boolean showAmbient = true;

        private transient final List<PotionRow> rows = new ArrayList<>();
        private transient final Map<Integer, Integer> maxDurationTicks = new HashMap<>();
        private transient float measuredBaseWidth = 118f;

        private static final class PotionRow {
            final String label;
            final String durationText;
            final int dotColor;
            final boolean expiring;
            final float progress;

            PotionRow(String label, String durationText, int dotColor, boolean expiring, float progress) {
                this.label = label;
                this.durationText = durationText;
                this.dotColor = dotColor;
                this.expiring = expiring;
                this.progress = progress;
            }
        }

        public PotionStatusHud() {
            super(false, 12, 196, 1.0f, true, true, 6f, 8f, 6f, defaultHudBg(), true, 1.1f, defaultHudBorder());
        }

        private void rebuildRows(boolean example) {
            if (rows == null) return;
            rows.clear();
            if (example) {
                boolean ru = RTConfigI18n.isRussian();
                rows.add(new PotionRow(ru ? "Скорость II" : "Speed II", "02:45", 0xFF5EEAD4, false, 0.78f));
                rows.add(new PotionRow(ru ? "Сила I" : "Strength I", "01:18", 0xFFFB7185, false, 0.44f));
                rows.add(new PotionRow(ru ? "Огнестойкость" : "Fire Resistance", "00:04", 0xFFFBBF24, true, 0.08f));
            } else {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.thePlayer != null) {
                    Collection<PotionEffect> effects = mc.thePlayer.getActivePotionEffects();
                    if (effects != null && !effects.isEmpty()) {
                        for (PotionEffect effect : effects) {
                            if (effect == null) continue;
                            if (!showAmbient && effect.getIsAmbient()) continue;
                            int id = effect.getPotionID();
                            if (id < 0 || id >= Potion.potionTypes.length) continue;
                            Potion potion = Potion.potionTypes[id];
                            if (potion == null) continue;
                            String name = I18n.format(potion.getName());
                            String amp = romanAmplifier(effect.getAmplifier());
                            String label = amp.isEmpty() ? name : (name + " " + amp);
                            boolean isMax = effect.getIsPotionDurationMax();
                            String dur = isMax ? "**:**" : Potion.getDurationString(effect);
                            int col = 0xFF000000 | (potion.getLiquidColor() & 0x00FFFFFF);
                            int remTicks = Math.max(0, effect.getDuration());
                            boolean expiring = !isMax && remTicks > 0 && remTicks <= 100;

                            float frac = 1.0f;
                            if (!isMax && remTicks > 0) {
                                int key = (id << 6) | (effect.getAmplifier() & 0x3F);
                                if (maxDurationTicks.size() > 64) {
                                    maxDurationTicks.clear();
                                }
                                Integer prevMax = maxDurationTicks.get(key);
                                int cap = (prevMax == null || remTicks > prevMax) ? Math.max(200, remTicks) : prevMax;
                                maxDurationTicks.put(key, cap);
                                frac = Math.max(0.03f, Math.min(1.0f, (float) remTicks / (float) cap));
                            }
                            rows.add(new PotionRow(label, dur, col, expiring, frac));
                        }
                    }
                }
            }

            if (!rows.isEmpty()) {
                final float baseFont = compactMode ? 9.5f : 10.5f;
                final float durFont = compactMode ? 9.0f : 9.8f;
                final float pillPad = showDurationPill ? 10f : 2f;
                final float gap = showDuration ? 14f : 4f;
                final float[] best = new float[]{compactMode ? 92f : 108f};
                if (modernFont) {
                    NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                        for (PotionRow r : rows) {
                            float lw = nvg.getTextWidth(vg, r.label, baseFont, Fonts.MEDIUM);
                            float dw = showDuration ? (nvg.getTextWidth(vg, r.durationText, durFont, Fonts.SEMIBOLD) + pillPad) : 0f;
                            float total = 14f + lw + gap + dw;
                            if (total > best[0]) best[0] = total;
                        }
                    });
                } else {
                    for (PotionRow r : rows) {
                        float lw = Platform.getGLPlatform().getStringWidth(r.label);
                        float dw = showDuration ? (Platform.getGLPlatform().getStringWidth(r.durationText) + pillPad) : 0f;
                        float total = 14f + lw + gap + dw;
                        if (total > best[0]) best[0] = total;
                    }
                }
                measuredBaseWidth = best[0];
            }
        }

        @Override
        protected void getLines(List<String> lines, boolean example) {
            rebuildRows(example);
            if (rows != null) {
                for (PotionRow r : rows) {
                    lines.add(showDuration ? (r.label + " " + r.durationText) : r.label);
                }
            }
        }

        @Override
        protected void preRender(boolean example) {
            rebuildRows(example);
            if (lines == null) {
                lines = new ArrayList<>();
            }
            lines.clear();
            if (rows != null) {
                for (PotionRow r : rows) {
                    lines.add(showDuration ? (r.label + " " + r.durationText) : r.label);
                }
            }
        }

        @Override
        public boolean shouldDrawBackground() {
            return super.shouldDrawBackground() && rows != null && !rows.isEmpty();
        }

        private float rowBaseHeight() {
            if (showDurationBar) {
                return compactMode ? 15.5f : 18f;
            }
            return compactMode ? 13.5f : 15.5f;
        }

        @Override
        public void draw(UMatrixStack matrices, float x, float y, float scale, boolean example) {
            if (rows == null || rows.isEmpty()) return;
            float rowH = rowBaseHeight() * scale;
            float fontSize = (compactMode ? 9.5f : 10.5f) * scale;
            float durFontSize = (compactMode ? 9.0f : 9.8f) * scale;
            float boxW = getWidth(scale, example);
            boolean flashRed = blinkExpiring && ((System.currentTimeMillis() / 320L) % 2L == 0L);
            int baseRgb = color != null ? color.getRGB() : 0xFFF5F5F7;

            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                for (int i = 0; i < rows.size(); i++) {
                    PotionRow row = rows.get(i);
                    float ry = y + i * rowH;
                    float textBlockH = showDurationBar ? (rowH - 3.5f * scale) : rowH;
                    float cy = ry + textBlockH * 0.5f;

                    float orbX = x + 4.5f * scale;
                    nvg.drawCircle(vg, orbX, cy, 4.4f * scale, RTConfigTheme.withAlpha(row.dotColor, 58));
                    nvg.drawCircle(vg, orbX, cy, 3.0f * scale, row.dotColor);
                    nvg.drawCircle(vg, orbX - 0.8f * scale, cy - 0.8f * scale, 1.0f * scale, 0x88FFFFFF);

                    if (modernFont) {
                        int textCol = (row.expiring && flashRed) ? 0xFFFCA5A5 : baseRgb;
                        drawModernText(nvg, vg, row.label, x + 13f * scale, cy + 0.5f * scale, textCol, fontSize, scale, Fonts.MEDIUM);

                        if (showDuration) {
                            float dw = nvg.getTextWidth(vg, row.durationText, durFontSize, Fonts.SEMIBOLD);
                            int durCol = row.expiring ? (flashRed ? 0xFFF87171 : 0xFFFBBF24) : RTConfigTheme.accentLight();
                            if (showDurationPill) {
                                float pw = dw + 8f * scale;
                                float ph = (compactMode ? 11f : 12.5f) * scale;
                                float px = x + boxW - pw;
                                float py = cy - ph * 0.5f;
                                int pillBg = row.expiring
                                        ? RTConfigTheme.withAlpha(flashRed ? 0xFFEF4444 : 0xFFF59E0B, 42)
                                        : RTConfigTheme.withAlpha(row.dotColor, 34);
                                int pillBorder = row.expiring
                                        ? RTConfigTheme.withAlpha(flashRed ? 0xFFEF4444 : 0xFFF59E0B, 150)
                                        : RTConfigTheme.withAlpha(row.dotColor, 110);
                                nvg.drawRoundedRect(vg, px, py, pw, ph, pillBg, 3.5f * scale);
                                nvg.drawHollowRoundRect(vg, px, py, pw, ph, pillBorder, 3.5f * scale, 0.75f * scale);
                                drawModernText(nvg, vg, row.durationText, px + (pw - dw) * 0.5f, cy + 0.5f * scale, durCol, durFontSize, scale, Fonts.SEMIBOLD);
                            } else {
                                drawModernText(nvg, vg, row.durationText, x + boxW - dw, cy + 0.5f * scale, durCol, durFontSize, scale, Fonts.SEMIBOLD);
                            }
                        }
                    } else if (showDuration && showDurationPill) {
                        float dw = Platform.getGLPlatform().getStringWidth(row.durationText) * scale;
                        float pw = dw + 8f * scale;
                        float ph = (compactMode ? 11f : 12.5f) * scale;
                        float px = x + boxW - pw;
                        float py = cy - ph * 0.5f;
                        int pillBg = row.expiring
                                ? RTConfigTheme.withAlpha(flashRed ? 0xFFEF4444 : 0xFFF59E0B, 42)
                                : RTConfigTheme.withAlpha(row.dotColor, 34);
                        int pillBorder = row.expiring
                                ? RTConfigTheme.withAlpha(flashRed ? 0xFFEF4444 : 0xFFF59E0B, 150)
                                : RTConfigTheme.withAlpha(row.dotColor, 110);
                        nvg.drawRoundedRect(vg, px, py, pw, ph, pillBg, 3.5f * scale);
                        nvg.drawHollowRoundRect(vg, px, py, pw, ph, pillBorder, 3.5f * scale, 0.75f * scale);
                    }

                    if (showDurationBar) {
                        float barX = x + 13f * scale;
                        float barW = Math.max(12f * scale, boxW - 13f * scale);
                        float barY = ry + rowH - 3.2f * scale;
                        float barH = 1.6f * scale;
                        nvg.drawRoundedRect(vg, barX, barY, barW, barH, 0x26FFFFFF, barH * 0.5f);
                        float fillW = Math.max(barH, barW * row.progress);
                        int barCol = row.expiring ? (flashRed ? 0xFFEF4444 : 0xFFF59E0B) : row.dotColor;
                        nvg.drawRoundedRect(vg, barX, barY, fillW, barH, RTConfigTheme.withAlpha(barCol, 230), barH * 0.5f);
                    }
                }
            });

            if (!modernFont) {
                TextRenderer.TextType tt = TextRenderer.TextType.toType(textType);
                for (int i = 0; i < rows.size(); i++) {
                    PotionRow row = rows.get(i);
                    float ry = y + i * rowH;
                    float textBlockH = showDurationBar ? (rowH - 3.5f * scale) : rowH;
                    float textY = ry + (textBlockH - 8f * scale) * 0.5f;
                    int textCol = (row.expiring && flashRed) ? 0xFFFCA5A5 : baseRgb;
                    TextRenderer.drawScaledString(row.label, x + 13f * scale, textY, textCol, tt, scale);
                    if (showDuration) {
                        float dw = Platform.getGLPlatform().getStringWidth(row.durationText) * scale;
                        int durCol = row.expiring ? (flashRed ? 0xFFF87171 : 0xFFFBBF24) : RTConfigTheme.accentLight();
                        float dx = showDurationPill ? (x + boxW - dw - 4f * scale) : (x + boxW - dw);
                        TextRenderer.drawScaledString(row.durationText, dx, textY, durCol, tt, scale);
                    }
                }
            }
        }

        @Override
        protected float getWidth(float scale, boolean example) {
            if (rows == null || rows.isEmpty()) {
                return (compactMode ? 112f : 132f) * scale;
            }
            return measuredBaseWidth * scale;
        }

        @Override
        protected float getHeight(float scale, boolean example) {
            float rowH = rowBaseHeight();
            if (rows == null || rows.isEmpty()) {
                return (example ? 3 : 1) * rowH * scale;
            }
            return rows.size() * rowH * scale;
        }

        private static String romanAmplifier(int amplifier) {
            if (amplifier <= 0) return "";
            switch (amplifier) {
                case 1: return "II";
                case 2: return "III";
                case 3: return "IV";
                case 4: return "V";
                default: return String.valueOf(amplifier + 1);
            }
        }
    }

    public static class BedwarsResourcesHud extends TextHud {
        @Switch(
                name = "Horizontal Layout"
        )
        public boolean horizontal = true;

        @Switch(
                name = "Show Item Icons"
        )
        public boolean showIcons = true;

        @Switch(
                name = "Hide Zero Counts"
        )
        public boolean hideZeros = false;

        @Switch(
                name = "Show Resource Labels"
        )
        public boolean showLabels = false;

        private transient final List<ResourceEntry> entries = new ArrayList<>();
        private transient ItemStack ironStack;
        private transient ItemStack goldStack;
        private transient ItemStack diamondStack;
        private transient ItemStack emeraldStack;

        private static final class ResourceEntry {
            final String shortName;
            final String countText;
            final int accentColor;
            final ItemStack stack;

            ResourceEntry(String shortName, String countText, int accentColor, ItemStack stack) {
                this.shortName = shortName;
                this.countText = countText;
                this.accentColor = accentColor;
                this.stack = stack;
            }
        }

        public BedwarsResourcesHud() {
            super(false, 12, 260, 1.0f, true, true, 6f, 8f, 5f, defaultHudBg(), true, 1.1f, defaultHudBorder());
        }

        private void ensureStacks() {
            if (ironStack == null && Items.iron_ingot != null) ironStack = new ItemStack(Items.iron_ingot);
            if (goldStack == null && Items.gold_ingot != null) goldStack = new ItemStack(Items.gold_ingot);
            if (diamondStack == null && Items.diamond != null) diamondStack = new ItemStack(Items.diamond);
            if (emeraldStack == null && Items.emerald != null) emeraldStack = new ItemStack(Items.emerald);
        }

        private int countItem(Item target) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.thePlayer == null || mc.thePlayer.inventory == null || target == null) return 0;
            int total = 0;
            ItemStack[] main = mc.thePlayer.inventory.mainInventory;
            if (main != null) {
                for (ItemStack stack : main) {
                    if (stack != null && stack.getItem() == target) {
                        total += stack.stackSize;
                    }
                }
            }
            return total;
        }

        private void rebuildEntries(boolean example) {
            if (entries == null) return;
            entries.clear();
            ensureStacks();
            int iron = example ? 48 : countItem(Items.iron_ingot);
            int gold = example ? 12 : countItem(Items.gold_ingot);
            int diamond = example ? 6 : countItem(Items.diamond);
            int emerald = example ? 2 : countItem(Items.emerald);

            addEntry("Iron", iron, 0xFFE5E7EB, ironStack);
            addEntry("Gold", gold, 0xFFFACC15, goldStack);
            addEntry("Dia", diamond, 0xFF38BDF8, diamondStack);
            addEntry("Em", emerald, 0xFF4ADE80, emeraldStack);
        }

        private void addEntry(String name, int count, int col, ItemStack stack) {
            if (hideZeros && count <= 0) return;
            entries.add(new ResourceEntry(name, String.valueOf(count), col, stack));
        }

        private String formatEntryText(ResourceEntry e) {
            return showLabels ? (e.shortName + ": " + e.countText) : e.countText;
        }

        @Override
        protected void getLines(List<String> lines, boolean example) {
            rebuildEntries(example);
            if (entries == null) return;
            if (horizontal) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < entries.size(); i++) {
                    if (i > 0) sb.append("  ");
                    sb.append(formatEntryText(entries.get(i)));
                }
                if (sb.length() > 0) lines.add(sb.toString());
            } else {
                for (ResourceEntry e : entries) {
                    lines.add(formatEntryText(e));
                }
            }
        }

        @Override
        protected void preRender(boolean example) {
            rebuildEntries(example);
            if (lines == null) lines = new ArrayList<>();
            lines.clear();
            if (entries != null) {
                if (horizontal) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < entries.size(); i++) {
                        if (i > 0) sb.append("  ");
                        sb.append(formatEntryText(entries.get(i)));
                    }
                    if (sb.length() > 0) lines.add(sb.toString());
                } else {
                    for (ResourceEntry e : entries) {
                        lines.add(formatEntryText(e));
                    }
                }
            }
        }

        @Override
        public boolean shouldDrawBackground() {
            return super.shouldDrawBackground() && entries != null && !entries.isEmpty();
        }

        private float measureTextBase(String s) {
            if (s == null || s.isEmpty()) return 0f;
            if (modernFont) {
                return measureModernBaseWidth(s);
            }
            return Platform.getGLPlatform().getStringWidth(s);
        }

        private float entrySlotBaseWidth(ResourceEntry e) {
            float tw = measureTextBase(formatEntryText(e));
            return (showIcons ? 14f : 0f) + tw;
        }

        @Override
        protected float getWidth(float scale, boolean example) {
            if (entries == null || entries.isEmpty()) return 0f;
            if (horizontal) {
                float total = 0f;
                for (int i = 0; i < entries.size(); i++) {
                    if (i > 0) total += 9f;
                    total += entrySlotBaseWidth(entries.get(i));
                }
                return total * scale;
            }
            float maxW = 0f;
            for (ResourceEntry e : entries) {
                maxW = Math.max(maxW, entrySlotBaseWidth(e));
            }
            return maxW * scale;
        }

        @Override
        protected float getHeight(float scale, boolean example) {
            if (entries == null || entries.isEmpty()) return 0f;
            if (horizontal) {
                return 13f * scale;
            }
            return Math.max(0f, entries.size() * 14f - 2f) * scale;
        }

        @Override
        public void draw(UMatrixStack matrices, float x, float y, float scale, boolean example) {
            if (entries == null || entries.isEmpty()) return;
            final int baseRgb = color != null ? color.getRGB() : 0xFFFFFFFF;
            final float fontSize = 9.5f * scale;

            if (showIcons) {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.getRenderItem() != null) {
                    GlStateManager.pushMatrix();
                    RenderHelper.enableGUIStandardItemLighting();
                    GlStateManager.enableDepth();
                    float itemScale = 0.72f * scale;
                    float curX = x;
                    float curY = y;
                    for (int i = 0; i < entries.size(); i++) {
                        ResourceEntry e = entries.get(i);
                        float ix = horizontal ? curX : x;
                        float iy = horizontal ? (y + 0.8f * scale) : (y + i * 14f * scale + 0.5f * scale);
                        if (e.stack != null) {
                            GlStateManager.pushMatrix();
                            GlStateManager.translate(ix, iy, 0f);
                            GlStateManager.scale(itemScale, itemScale, 1f);
                            mc.getRenderItem().renderItemAndEffectIntoGUI(e.stack, 0, 0);
                            GlStateManager.popMatrix();
                        }
                        if (horizontal) {
                            curX += (entrySlotBaseWidth(e) + 9f) * scale;
                        } else {
                            curY += 14f * scale;
                        }
                    }
                    RenderHelper.disableStandardItemLighting();
                    GlStateManager.disableDepth();
                    GlStateManager.enableBlend();
                    GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
                    GlStateManager.color(1f, 1f, 1f, 1f);
                    GlStateManager.popMatrix();
                }
            }

            if (modernFont) {
                NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                    NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                    float curX = x;
                    for (int i = 0; i < entries.size(); i++) {
                        ResourceEntry e = entries.get(i);
                        float slotX = horizontal ? curX : x;
                        float textX = slotX + (showIcons ? 13.5f * scale : 0f);
                        float textY = horizontal ? (y + 6.5f * scale) : (y + i * 14f * scale + 6.5f * scale);
                        String txt = formatEntryText(e);
                        int col = (baseRgb & 0x00FFFFFF) == 0x00FFFFFF ? e.accentColor : baseRgb;
                        drawModernText(nvg, vg, txt, textX, textY, col, fontSize, scale, Fonts.SEMIBOLD);
                        if (horizontal) {
                            curX += (entrySlotBaseWidth(e) + 9f) * scale;
                        }
                    }
                });
            } else {
                TextRenderer.TextType tt = TextRenderer.TextType.toType(textType);
                float curX = x;
                for (int i = 0; i < entries.size(); i++) {
                    ResourceEntry e = entries.get(i);
                    float slotX = horizontal ? curX : x;
                    float textX = slotX + (showIcons ? 13.5f * scale : 0f);
                    float textY = horizontal ? (y + 2.5f * scale) : (y + i * 14f * scale + 2.5f * scale);
                    String txt = formatEntryText(e);
                    int col = (baseRgb & 0x00FFFFFF) == 0x00FFFFFF ? e.accentColor : baseRgb;
                    TextRenderer.drawScaledString(txt, textX, textY, col, tt, scale);
                    if (horizontal) {
                        curX += (entrySlotBaseWidth(e) + 9f) * scale;
                    }
                }
            }
        }
    }
}
