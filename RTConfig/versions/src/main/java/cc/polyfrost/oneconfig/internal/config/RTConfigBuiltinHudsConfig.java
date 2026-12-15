package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Color;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.HUD;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.annotations.Text;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.hud.BasicHud;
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
import net.minecraft.client.gui.Gui;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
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
            name = "Copy FPS",
            description = "Copy the colors, border, radius, scale, and brackets from your FPS counter to every other built-in HUD.",
            text = "Sync All",
            category = "HUD Style",
            subcategory = "Quick Copy",
            size = 2
    )
    public void copyFpsStyle() {
        RTConfigAssetBridgeImpl.INSTANCE.copyHudStyleFromFps();
    }

    @Dropdown(
            name = "HUD Preset",
            description = "Apply a cohesive visual style to all built-in HUD counters at once.",
            category = "HUD Style",
            subcategory = "Theme Presets",
            options = {"Crimson", "Frosted", "Neon", "Minimal", "Accent Bar", "Stone", "RGB", "Glass"}
    )
    public static int hudThemePreset = 0;

    @Button(
            name = "Apply Preset",
            description = "Instantly apply the selected visual preset across all built-in HUD elements.",
            text = "Apply Preset",
            category = "HUD Style",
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
            name = "Speed Meter",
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

    @HUD(
            name = "Keystrokes",
            category = "Combat"
    )
    public KeystrokesHud keystrokesHud = new KeystrokesHud();

    @HUD(
            name = "Armor Status",
            category = "Combat"
    )
    public ArmorStatusHud armorHud = new ArmorStatusHud();

    @HUD(
            name = "Toggle Sprint",
            category = "Movement"
    )
    public ToggleSprintHud toggleSprintHud = new ToggleSprintHud();

    public RTConfigBuiltinHudsConfig() {
        super(new cc.polyfrost.oneconfig.config.data.Mod("HUDs", cc.polyfrost.oneconfig.config.data.ModType.HUD, SVGs.GAUGE_FILL.filePath), "rtconfig_huds.json");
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
                name = "Color-Code FPS",
                description = "Color FPS values green, yellow, orange, or red based on frame rate.",
                subcategory = "Module Settings"
        )
        public boolean dynamicColor = false;

        @Switch(
                name = "Status Dot",
                description = "Show a colored status indicator dot next to your FPS counter.",
                subcategory = "Module Settings"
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
                name = "Show RMB",
                description = "Display both Left (LMB) and Right (RMB) click counters side by side.",
                subcategory = "Module Settings"
        )
        public boolean showRmb = true;

        @Switch(
                name = "Click Highlight",
                description = "Tint the CPS number with your theme accent while actively clicking.",
                subcategory = "Module Settings"
        )
        public boolean highlightClicks = true;

        @Switch(
                name = "Peak Alert",
                description = "Display a toast notification when your left-click CPS reaches the threshold.",
                subcategory = "Module Settings"
        )
        public boolean cpsPeakToastEnabled = false;

        @Slider(
                name = "CPS Threshold",
                min = 8f,
                max = 30f,
                step = 1,
                description = "Minimum LMB CPS required to trigger a peak toast alert.",
                subcategory = "Module Settings"
        )
        public int cpsPeakThreshold = 14;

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
                name = "Color-Code Ping",
                description = "Color your ping reading automatically by latency quality.",
                subcategory = "Module Settings"
        )
        public boolean colorCodePing = true;

        @Switch(
                name = "Signal Dot",
                description = "Display a colored latency dot beside the ping counter.",
                subcategory = "Module Settings"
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
                name = "Compact Format",
                description = "Remove commas between coordinates for a tighter readout.",
                subcategory = "Module Settings"
        )
        public boolean compact = false;

        @Switch(
                name = "Show Facing",
                description = "Append the cardinal direction [N/NE/E/...] next to your coordinates.",
                subcategory = "Module Settings"
        )
        public boolean showFacing = true;

        @Switch(
                name = "Nether Coords",
                description = "Display corresponding Nether / Overworld coordinates in parentheses.",
                subcategory = "Module Settings",
                size = 2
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
        @Dropdown(
                name = "Speed Unit",
                description = "Choose between blocks per second (b/s) and kilometers per hour (km/h).",
                subcategory = "Module Settings",
                options = {"b/s", "km/h"}
        )
        public int unitMode = 0;

        @Switch(
                name = "Include Y",
                description = "Include vertical velocity (jumping/falling) in total speed.",
                subcategory = "Module Settings"
        )
        public boolean includeVertical = false;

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
                description = "Choose which timers appear: current session, per-server total, all-time total, or full readout.",
                subcategory = "Module Settings",
                size = 2,
                options = {"Srv Time", "Total Time", "Session", "Full"}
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
        @Dropdown(
                name = "Icon Style",
                description = "Choose whether effects display native icons, colored dots, letters, tags, or a custom PNG.",
                subcategory = "Module Settings",
                options = {"Potion Icon", "Colored Dot", "Effect Letter", "Text Format", "Custom Image"}
        )
        public int indicatorStyle = 0;

        @Dropdown(
                name = "Text Format",
                description = "Format used for effect names and Roman or numeric amplifier levels.",
                subcategory = "Module Settings",
                options = {"Roman", "Numeric", "Short Tag", "Name Only"}
        )
        public int effectTextFormat = 0;

        @Text(
                name = "Custom Tag",
                description = "Optional custom short label used by Effect Letter and Text Format styles.",
                subcategory = "Module Settings",
                size = 2,
                placeholder = "EFX"
        )
        public String customBadgeText = "";

        @Button(
                name = "Custom Icon",
                description = "Choose a local PNG image used when Icon Style is set to Custom Image.",
                subcategory = "Module Settings",
                text = "Choose PNG",
                size = 1
        )
        public void pickCustomIndicatorImage() {
            RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(
                    RTConfigI18n.isRussian() ? "Выберите PNG-иконку эффекта" : "Select Potion Indicator PNG",
                    new String[]{"png", "jpg", "jpeg"},
                    path -> {
                        if (path != null && new java.io.File(path).isFile()) {
                            customIndicatorPath = path;
                            indicatorStyle = 4;
                            RTConfigBuiltinHudsConfig.getInstance().save();
                            cc.polyfrost.oneconfig.renderer.asset.AssetHelper.INSTANCE.invalidateDynamicImage("rtconfig_potion_custom");
                        }
                    }
            );
        }

        @Button(
                name = "Clear Icon",
                description = "Remove the custom potion indicator image.",
                subcategory = "Module Settings",
                text = "Clear",
                size = 1
        )
        public void clearCustomIndicatorImage() {
            customIndicatorPath = "";
            if (indicatorStyle == 4) {
                indicatorStyle = 0;
            }
            RTConfigBuiltinHudsConfig.getInstance().save();
            cc.polyfrost.oneconfig.renderer.asset.AssetHelper.INSTANCE.invalidateDynamicImage("rtconfig_potion_custom");
        }

        public String customIndicatorPath = "";

        @Switch(
                name = "Show Duration",
                description = "Display remaining effect duration alongside each active potion.",
                subcategory = "Module Settings"
        )
        public boolean showDuration = true;

        @Switch(
                name = "Duration Bar",
                description = "Draw a thin progress bar below each active effect row.",
                subcategory = "Module Settings"
        )
        public boolean showDurationBar = true;

        @Switch(
                name = "Timer Pills",
                description = "Highlight effect durations inside rounded pills.",
                subcategory = "Module Settings"
        )
        public boolean showDurationPill = true;

        @Switch(
                name = "Expire Blink",
                description = "Flash the duration warning red/amber when under 5 seconds remain.",
                subcategory = "Module Settings"
        )
        public boolean blinkExpiring = true;

        @Switch(
                name = "Compact Layout",
                description = "Reduce row spacing and badge padding for a smaller footprint.",
                subcategory = "Module Settings"
        )
        public boolean compactMode = false;

        @Switch(
                name = "Beacon Effects",
                description = "Include ambient beacon and environmental effects in the list.",
                subcategory = "Module Settings"
        )
        public boolean showAmbient = true;

        private static final ResourceLocation INVENTORY_TEX = new ResourceLocation("textures/gui/container/inventory.png");
        private transient final List<PotionRow> rows = new ArrayList<>();
        private transient final Map<Integer, Integer> maxDurationTicks = new HashMap<>();
        private transient float measuredBaseWidth = 122f;

        private static final class PotionRow {
            final String label;
            final String durationText;
            final int dotColor;
            final boolean expiring;
            final float progress;
            final int iconIndex;
            final String letterBadge;
            final String tagBadge;
            final Potion potionRef;
            final PotionEffect rawEffect;

            PotionRow(String label, String durationText, int dotColor, boolean expiring, float progress,
                      int iconIndex, String letterBadge, String tagBadge, Potion potionRef, PotionEffect rawEffect) {
                this.label = label;
                this.durationText = durationText;
                this.dotColor = dotColor;
                this.expiring = expiring;
                this.progress = progress;
                this.iconIndex = iconIndex;
                this.letterBadge = letterBadge;
                this.tagBadge = tagBadge;
                this.potionRef = potionRef;
                this.rawEffect = rawEffect;
            }
        }

        public PotionStatusHud() {
            super(false, 12, 196, 1.0f, true, true, 6f, 8f, 6f, defaultHudBg(), true, 1.1f, defaultHudBorder());
        }

        private float indicatorOffsetBase() {
            if (indicatorStyle == 3) return compactMode ? 24f : 27f;
            if (indicatorStyle == 0 || indicatorStyle == 4) return compactMode ? 16f : 18f;
            if (indicatorStyle == 2) return compactMode ? 15f : 16.5f;
            return 13f;
        }

        private String formatPotionLabel(String name, int amplifier) {
            String shortTag = buildShortCode(name);
            switch (effectTextFormat) {
                case 1:
                    return amplifier <= 0 ? (name + " 1") : (name + " " + (amplifier + 1));
                case 2: {
                    String amp = romanAmplifier(amplifier);
                    return amp.isEmpty() ? shortTag : (shortTag + " " + amp);
                }
                case 3:
                    return name;
                case 0:
                default: {
                    String amp = romanAmplifier(amplifier);
                    return amp.isEmpty() ? name : (name + " " + amp);
                }
            }
        }

        private String resolveLetterBadge(String rawName) {
            if (customBadgeText != null && !customBadgeText.trim().isEmpty()) {
                String clean = customBadgeText.trim();
                return clean.substring(0, 1).toUpperCase(Locale.ROOT);
            }
            if (rawName != null && !rawName.trim().isEmpty()) {
                return rawName.trim().substring(0, 1).toUpperCase(Locale.ROOT);
            }
            return "P";
        }

        private String resolveTagBadge(String rawName, int amplifier) {
            if (customBadgeText != null && !customBadgeText.trim().isEmpty()) {
                String clean = customBadgeText.trim().toUpperCase(Locale.ROOT);
                return clean.length() > 4 ? clean.substring(0, 4) : clean;
            }
            String base = buildShortCode(rawName);
            String amp = romanAmplifier(amplifier);
            return amp.isEmpty() ? base : (base.length() > 2 ? base.substring(0, 2) : base) + amp;
        }

        private static String buildShortCode(String name) {
            if (name == null || name.trim().isEmpty()) return "EFX";
            String clean = name.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-ZА-ЯЁ0-9]", "");
            if (clean.length() <= 3) return clean.isEmpty() ? "EFX" : clean;
            return clean.substring(0, 3);
        }

        private void rebuildRows(boolean example) {
            if (rows == null) return;
            rows.clear();
            if (example) {
                boolean ru = RTConfigI18n.isRussian();
                String sName = ru ? "Скорость" : "Speed";
                String stName = ru ? "Сила" : "Strength";
                String frName = ru ? "Огнестойкость" : "Fire Resistance";
                rows.add(new PotionRow(formatPotionLabel(sName, 1), "02:45", 0xFF5EEAD4, false, 0.78f,
                        0, resolveLetterBadge(sName), resolveTagBadge(sName, 1), Potion.moveSpeed, null));
                rows.add(new PotionRow(formatPotionLabel(stName, 0), "01:18", 0xFFFB7185, false, 0.44f,
                        4, resolveLetterBadge(stName), resolveTagBadge(stName, 0), Potion.damageBoost, null));
                rows.add(new PotionRow(formatPotionLabel(frName, 0), "00:04", 0xFFFBBF24, true, 0.08f,
                        12, resolveLetterBadge(frName), resolveTagBadge(frName, 0), Potion.fireResistance, null));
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
                            String label = formatPotionLabel(name, effect.getAmplifier());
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
                            int iconIdx = potion.hasStatusIcon() ? potion.getStatusIconIndex() : -1;
                            rows.add(new PotionRow(label, dur, col, expiring, frac, iconIdx,
                                    resolveLetterBadge(name), resolveTagBadge(name, effect.getAmplifier()), potion, effect));
                        }
                    }
                }
            }

            if (!rows.isEmpty()) {
                final float baseFont = compactMode ? 9.5f : 10.5f;
                final float durFont = compactMode ? 9.0f : 9.8f;
                final float pillPad = showDurationPill ? 10f : 2f;
                final float gap = showDuration ? 14f : 4f;
                final float indOffset = indicatorOffsetBase();
                final float[] best = new float[]{compactMode ? 94f : 112f};
                if (modernFont) {
                    NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                        for (PotionRow r : rows) {
                            float lw = nvg.getTextWidth(vg, r.label, baseFont, Fonts.MEDIUM);
                            float dw = showDuration ? (nvg.getTextWidth(vg, r.durationText, durFont, Fonts.SEMIBOLD) + pillPad) : 0f;
                            float total = indOffset + lw + gap + dw;
                            if (total > best[0]) best[0] = total;
                        }
                    });
                } else {
                    for (PotionRow r : rows) {
                        float lw = Platform.getGLPlatform().getStringWidth(r.label);
                        float dw = showDuration ? (Platform.getGLPlatform().getStringWidth(r.durationText) + pillPad) : 0f;
                        float total = indOffset + lw + gap + dw;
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
            final float rowH = rowBaseHeight() * scale;
            final float fontSize = (compactMode ? 9.5f : 10.5f) * scale;
            final float durFontSize = (compactMode ? 9.0f : 9.8f) * scale;
            final float boxW = getWidth(scale, example);
            final boolean flashRed = blinkExpiring && ((System.currentTimeMillis() / 320L) % 2L == 0L);
            final int baseRgb = color != null ? color.getRGB() : 0xFFF5F5F7;
            final float indOff = indicatorOffsetBase() * scale;

            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                for (int i = 0; i < rows.size(); i++) {
                    PotionRow row = rows.get(i);
                    float ry = y + i * rowH;
                    float textBlockH = showDurationBar ? (rowH - 3.5f * scale) : rowH;
                    float cy = ry + textBlockH * 0.5f;

                    if (indicatorStyle == 2) { // Effect Letter Badge
                        float bs = (compactMode ? 11f : 12.5f) * scale;
                        float bx = x + 1f * scale;
                        float by = cy - bs * 0.5f;
                        nvg.drawRoundedRect(vg, bx, by, bs, bs, RTConfigTheme.withAlpha(row.dotColor, 54), 3.5f * scale);
                        nvg.drawHollowRoundRect(vg, bx, by, bs, bs, RTConfigTheme.withAlpha(row.dotColor, 185), 3.5f * scale, 0.85f * scale);
                        nvg.drawCenteredText(vg, row.letterBadge, bx + bs * 0.5f, cy + 0.5f * scale, 0xFFFFFFFF, (compactMode ? 7.5f : 8.5f) * scale, Fonts.BOLD);
                    } else if (indicatorStyle == 3) { // Text Format Pill Badge
                        float bw = (compactMode ? 20f : 23f) * scale;
                        float bh = (compactMode ? 11f : 12.5f) * scale;
                        float bx = x + 0.5f * scale;
                        float by = cy - bh * 0.5f;
                        nvg.drawRoundedRect(vg, bx, by, bw, bh, RTConfigTheme.withAlpha(row.dotColor, 48), 3.5f * scale);
                        nvg.drawHollowRoundRect(vg, bx, by, bw, bh, RTConfigTheme.withAlpha(row.dotColor, 175), 3.5f * scale, 0.8f * scale);
                        nvg.drawCenteredText(vg, row.tagBadge, bx + bw * 0.5f, cy + 0.4f * scale, RTConfigTheme.blend(row.dotColor, 0xFFFFFFFF, 0.45f), (compactMode ? 6.8f : 7.4f) * scale, Fonts.BOLD);
                    } else if (indicatorStyle == 4 && customIndicatorPath != null && !customIndicatorPath.trim().isEmpty()) {
                        float isz = (compactMode ? 11.5f : 13f) * scale;
                        float ix = x + 1f * scale;
                        float iy = cy - isz * 0.5f;
                        boolean drew = nvg.drawFileImage(vg, "rtconfig_potion_custom", customIndicatorPath, ix, iy, isz, isz, 3f * scale, 1.0f, 128);
                        if (!drew) {
                            nvg.drawCircle(vg, x + 5f * scale, cy, 3.2f * scale, row.dotColor);
                        }
                    } else if (indicatorStyle == 0) { // Potion Icon soft plate (GL icon draws right after)
                        float isz = (compactMode ? 12f : 13.5f) * scale;
                        float ix = x + 0.8f * scale;
                        float iy = cy - isz * 0.5f;
                        nvg.drawRoundedRect(vg, ix, iy, isz, isz, RTConfigTheme.withAlpha(row.dotColor, 28), 3f * scale);
                        if (row.iconIndex < 0) {
                            nvg.drawCircle(vg, ix + isz * 0.5f, cy, 3.0f * scale, row.dotColor);
                        }
                    } else { // 1 = Colored Dot (and fallback)
                        float orbX = x + 4.5f * scale;
                        nvg.drawCircle(vg, orbX, cy, 4.4f * scale, RTConfigTheme.withAlpha(row.dotColor, 58));
                        nvg.drawCircle(vg, orbX, cy, 3.0f * scale, row.dotColor);
                        nvg.drawCircle(vg, orbX - 0.8f * scale, cy - 0.8f * scale, 1.0f * scale, 0x88FFFFFF);
                    }

                    if (modernFont) {
                        int textCol = (row.expiring && flashRed) ? 0xFFFCA5A5 : baseRgb;
                        drawModernText(nvg, vg, row.label, x + indOff, cy + 0.5f * scale, textCol, fontSize, scale, Fonts.MEDIUM);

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
                        float barX = x + indOff;
                        float barW = Math.max(12f * scale, boxW - indOff);
                        float barY = ry + rowH - 3.2f * scale;
                        float barH = 1.6f * scale;
                        nvg.drawRoundedRect(vg, barX, barY, barW, barH, 0x26FFFFFF, barH * 0.5f);
                        float fillW = Math.max(barH, barW * row.progress);
                        int barCol = row.expiring ? (flashRed ? 0xFFEF4444 : 0xFFF59E0B) : row.dotColor;
                        nvg.drawRoundedRect(vg, barX, barY, fillW, barH, RTConfigTheme.withAlpha(barCol, 230), barH * 0.5f);
                    }
                }
            });

            // Draw Minecraft native 18x18 potion sprite cleanly when Indicator Style == 0 ("Potion Icon")
            if (indicatorStyle == 0) {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.getTextureManager() != null) {
                    GlStateManager.pushMatrix();
                    GlStateManager.enableTexture2D();
                    GlStateManager.enableBlend();
                    GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
                    GlStateManager.disableLighting();
                    GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                    for (int i = 0; i < rows.size(); i++) {
                        PotionRow row = rows.get(i);
                        if (row.iconIndex < 0) continue;
                        float ry = y + i * rowH;
                        float textBlockH = showDurationBar ? (rowH - 3.5f * scale) : rowH;
                        float cy = ry + textBlockH * 0.5f;
                        int isz = Math.max(8, Math.round((compactMode ? 11f : 12.5f) * scale));
                        int ix = Math.round(x + 1.2f * scale);
                        int iy = Math.round(cy - isz * 0.5f);
                        mc.getTextureManager().bindTexture(INVENTORY_TEX);
                        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                        Gui.drawScaledCustomSizeModalRect(
                                ix, iy,
                                (row.iconIndex % 8) * 18,
                                198 + (row.iconIndex / 8) * 18,
                                18, 18,
                                isz, isz,
                                256.0F, 256.0F
                        );
                    }
                    GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                    GlStateManager.popMatrix();
                }
            }

            if (!modernFont) {
                TextRenderer.TextType tt = TextRenderer.TextType.toType(textType);
                for (int i = 0; i < rows.size(); i++) {
                    PotionRow row = rows.get(i);
                    float ry = y + i * rowH;
                    float textBlockH = showDurationBar ? (rowH - 3.5f * scale) : rowH;
                    float textY = ry + (textBlockH - 8f * scale) * 0.5f;
                    int textCol = (row.expiring && flashRed) ? 0xFFFCA5A5 : baseRgb;
                    TextRenderer.drawScaledString(row.label, x + indOff, textY, textCol, tt, scale);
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
                name = "Horizontal Layout",
                description = "Arrange resource counters in one horizontal row instead of a vertical list.",
                subcategory = "Module Settings"
        )
        public boolean horizontal = true;

        @Switch(
                name = "Item Icons",
                description = "Render Iron, Gold, Diamond, and Emerald sprites beside each count.",
                subcategory = "Module Settings"
        )
        public boolean showIcons = true;

        @Switch(
                name = "Hide Zeros",
                description = "Hide resources with 0 count in your inventory.",
                subcategory = "Module Settings"
        )
        public boolean hideZeros = false;

        @Switch(
                name = "Resource Labels",
                description = "Show short resource names before each amount.",
                subcategory = "Module Settings"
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

    public static class KeystrokesHud extends BasicHud {
        @Switch(
                name = "Mouse Buttons",
                description = "Include Left (LMB) and Right (RMB) click tiles beneath WASD.",
                subcategory = "Module Settings"
        )
        public boolean showMouseButtons = true;

        @Switch(
                name = "Show CPS",
                description = "Display live Left and Right CPS inside the mouse button tiles.",
                subcategory = "Module Settings"
        )
        public boolean showCps = true;

        @Switch(
                name = "Spacebar",
                description = "Include a bottom Spacebar jump bar tile.",
                subcategory = "Module Settings"
        )
        public boolean showSpacebar = true;

        @Switch(
                name = "Arrow Labels",
                description = "Render directional chevrons instead of key letters on movement keys.",
                subcategory = "Module Settings"
        )
        public boolean useArrows = false;

        @Switch(
                name = "Chroma Press",
                description = "Highlight pressed key tiles with a rotating rainbow gradient instead of theme accent.",
                subcategory = "Module Settings"
        )
        public boolean chromaMode = false;

        @Slider(
                name = "Key Spacing",
                min = 1f,
                max = 6f,
                step = 0.5f,
                description = "Gap in pixels between individual key tiles.",
                subcategory = "Module Settings"
        )
        public float keyGap = 2.5f;

        @Color(
                name = "Key Text",
                description = "Label color when a key tile is not pressed.",
                subcategory = "Text & Title"
        )
        public OneColor textColor = new OneColor(255, 255, 255, 255);

        @Color(
                name = "Pressed Text",
                description = "Label color when a key tile is actively pressed.",
                subcategory = "Text & Title"
        )
        public OneColor pressedTextColor = new OneColor(16, 14, 20, 255);

        private transient final float[] pressAnim = new float[7];
        private transient long lastAnimMs = 0L;

        private static final float KEY_SIZE = 28f;
        private static final float MOUSE_HEIGHT = 22f;
        private static final float SPACE_HEIGHT = 15f;

        public KeystrokesHud() {
            super(false, 12, 294, 1.0f, true, true, 5f, 0f, 0f, defaultHudBg(), true, 1.1f, defaultHudBorder());
        }

        @Override
        protected boolean shouldDrawBackground() {
            return false;
        }

        private float baseWidth() {
            return KEY_SIZE * 3f + keyGap * 2f;
        }

        @Override
        protected float getWidth(float scale, boolean example) {
            return baseWidth() * scale;
        }

        @Override
        protected float getHeight(float scale, boolean example) {
            float h = KEY_SIZE * 2f + keyGap;
            if (showMouseButtons) {
                h += keyGap + MOUSE_HEIGHT;
            }
            if (showSpacebar) {
                h += keyGap + SPACE_HEIGHT;
            }
            return h * scale;
        }

        private static boolean isBindingDown(KeyBinding kb) {
            return kb != null && kb.getKeyCode() != 0 && RTConfigTweaks.isSingleCodePressed(kb.getKeyCode());
        }

        private static String keyLabel(KeyBinding kb, String fallback) {
            if (kb == null || kb.getKeyCode() == 0) return fallback;
            String raw = RTConfigTweaks.formatKeyCode(kb.getKeyCode());
            if (raw == null || raw.isEmpty() || "NONE".equals(raw)) return fallback;
            if (raw.length() <= 3) return raw;
            return raw.substring(0, 2);
        }

        @Override
        public void draw(UMatrixStack matrices, float x, float y, float scale, boolean example) {
            Minecraft mc = Minecraft.getMinecraft();
            long now = System.currentTimeMillis();
            float dt = lastAnimMs == 0L ? 0.016f : Math.max(0.001f, Math.min(0.1f, (now - lastAnimMs) / 1000f));
            lastAnimMs = now;

            boolean[] down = new boolean[7];
            String wLbl = "W", aLbl = "A", sLbl = "S", dLbl = "D";
            if (example) {
                long phase = (now / 420L) % 4L;
                down[0] = (phase == 0L || phase == 1L);
                down[4] = (phase == 1L || phase == 2L);
                down[6] = (phase == 3L);
            } else if (mc != null && mc.gameSettings != null && mc.currentScreen == null) {
                down[0] = isBindingDown(mc.gameSettings.keyBindForward);
                down[1] = isBindingDown(mc.gameSettings.keyBindLeft);
                down[2] = isBindingDown(mc.gameSettings.keyBindBack);
                down[3] = isBindingDown(mc.gameSettings.keyBindRight);
                down[4] = isBindingDown(mc.gameSettings.keyBindAttack);
                down[5] = isBindingDown(mc.gameSettings.keyBindUseItem);
                down[6] = isBindingDown(mc.gameSettings.keyBindJump);
                wLbl = keyLabel(mc.gameSettings.keyBindForward, "W");
                aLbl = keyLabel(mc.gameSettings.keyBindLeft, "A");
                sLbl = keyLabel(mc.gameSettings.keyBindBack, "S");
                dLbl = keyLabel(mc.gameSettings.keyBindRight, "D");
            } else if (mc != null && mc.gameSettings != null) {
                wLbl = keyLabel(mc.gameSettings.keyBindForward, "W");
                aLbl = keyLabel(mc.gameSettings.keyBindLeft, "A");
                sLbl = keyLabel(mc.gameSettings.keyBindBack, "S");
                dLbl = keyLabel(mc.gameSettings.keyBindRight, "D");
            }

            for (int i = 0; i < 7; i++) {
                float target = down[i] ? 1f : 0f;
                float speed = down[i] ? 24f : 14f;
                pressAnim[i] += (target - pressAnim[i]) * Math.min(1f, dt * speed);
                if (Math.abs(target - pressAnim[i]) < 0.005f) pressAnim[i] = target;
            }

            final String fW = wLbl, fA = aLbl, fS = sLbl, fD = dLbl;
            final int lmbCps = example ? 12 : RTConfigTweaks.INSTANCE.getLeftCps();
            final int rmbCps = example ? 4 : RTConfigTweaks.INSTANCE.getRightCps();

            final float ks = KEY_SIZE * scale;
            final float gap = keyGap * scale;
            final float totalW = baseWidth() * scale;
            final float rad = rounded ? Math.min(cornerRadius * scale, ks * 0.45f) : 0f;
            final float stroke = Math.max(0.75f, borderSize * scale);

            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                float rowY = y;
                // W key centered in top row
                drawKeyTile(nvg, vg, x + ks + gap, rowY, ks, ks, rad, stroke, scale, pressAnim[0], fW, null, 0, useArrows ? 1 : 0);

                // A S D row
                rowY += ks + gap;
                drawKeyTile(nvg, vg, x, rowY, ks, ks, rad, stroke, scale, pressAnim[1], fA, null, 1, useArrows ? 2 : 0);
                drawKeyTile(nvg, vg, x + ks + gap, rowY, ks, ks, rad, stroke, scale, pressAnim[2], fS, null, 2, useArrows ? 3 : 0);
                drawKeyTile(nvg, vg, x + (ks + gap) * 2f, rowY, ks, ks, rad, stroke, scale, pressAnim[3], fD, null, 3, useArrows ? 4 : 0);
                rowY += ks;

                if (showMouseButtons) {
                    rowY += gap;
                    float mh = MOUSE_HEIGHT * scale;
                    float mw = (totalW - gap) * 0.5f;
                    String lSub = showCps ? (lmbCps + " CPS") : null;
                    String rSub = showCps ? (rmbCps + " CPS") : null;
                    drawKeyTile(nvg, vg, x, rowY, mw, mh, rad, stroke, scale, pressAnim[4], "LMB", lSub, 4, 0);
                    drawKeyTile(nvg, vg, x + mw + gap, rowY, mw, mh, rad, stroke, scale, pressAnim[5], "RMB", rSub, 5, 0);
                    rowY += mh;
                }

                if (showSpacebar) {
                    rowY += gap;
                    float sh = SPACE_HEIGHT * scale;
                    drawKeyTile(nvg, vg, x, rowY, totalW, sh, rad, stroke, scale, pressAnim[6], "", null, 6, 5);
                }
            });
        }

        private void drawKeyTile(NanoVGHelper nvg, long vg, float x, float y, float w, float h,
                                 float rad, float stroke, float scale, float press,
                                 String title, String sub, int idx, int glyphMode) {
            int accent = (chromaMode || cardStyle == 6)
                    ? RTConfigTheme.rainbowColor(idx * 38f, 255)
                    : RTConfigTheme.accentLight();
            int baseBg = bgColor != null ? bgColor.getRGB() : 0xD20E0A0E;
            if (cardStyle == 7) {
                baseBg = 0x1A000000;
            }
            int pressFill = RTConfigTheme.withAlpha(accent, 235);
            int fillCol = RTConfigTheme.blend(baseBg, pressFill, press);

            if (dropShadow && cardStyle != 7) {
                nvg.drawDropShadow(vg, x, y + 0.8f * scale, w, h, 7f * scale, 1.0f * scale, rad);
            }

            if (cardStyle == 5) {
                int stoneBorder = borderColor != null ? borderColor.getRGB() : 0xFF8A888A;
                RTConfigTheme.drawMinecraftStoneCard(nvg, vg, x, y, w, h, scale, fillCol, RTConfigTheme.blend(stoneBorder, accent, press));
            } else {
                if (rounded && rad > 0.2f) {
                    nvg.drawRoundedRect(vg, x, y, w, h, fillCol, rad);
                } else {
                    nvg.drawRect(vg, x, y, w, h, fillCol);
                }
                if (border && stroke > 0.1f && cardStyle != 7) {
                    int baseBorder = borderColor != null ? borderColor.getRGB() : RTConfigTheme.withAlpha(accent, 155);
                    int bCol = RTConfigTheme.blend(baseBorder, RTConfigTheme.withAlpha(accent, 245), press);
                    float half = stroke * 0.5f;
                    nvg.drawHollowRoundRect(vg, x + half, y + half, Math.max(1f, w - stroke), Math.max(1f, h - stroke), bCol, Math.max(0f, rad - half), stroke);
                }
            }

            int idleCol = textColor != null ? textColor.getRGB() : 0xFFFFFFFF;
            int activeCol = pressedTextColor != null ? pressedTextColor.getRGB() : 0xFF100E14;
            int fg = RTConfigTheme.blend(idleCol, activeCol, press);
            float cx = x + w * 0.5f;
            float cy = y + h * 0.5f;

            if (glyphMode >= 1 && glyphMode <= 4) {
                float r = 4.0f * scale;
                float sw = 1.5f * scale;
                if (glyphMode == 1) { // Up
                    nvg.drawLine(vg, cx - r, cy + r * 0.45f, cx, cy - r * 0.55f, sw, fg);
                    nvg.drawLine(vg, cx, cy - r * 0.55f, cx + r, cy + r * 0.45f, sw, fg);
                } else if (glyphMode == 2) { // Left
                    nvg.drawLine(vg, cx + r * 0.45f, cy - r, cx - r * 0.55f, cy, sw, fg);
                    nvg.drawLine(vg, cx - r * 0.55f, cy, cx + r * 0.45f, cy + r, sw, fg);
                } else if (glyphMode == 3) { // Down
                    nvg.drawLine(vg, cx - r, cy - r * 0.45f, cx, cy + r * 0.55f, sw, fg);
                    nvg.drawLine(vg, cx, cy + r * 0.55f, cx + r, cy - r * 0.45f, sw, fg);
                } else { // Right
                    nvg.drawLine(vg, cx - r * 0.45f, cy - r, cx + r * 0.55f, cy, sw, fg);
                    nvg.drawLine(vg, cx + r * 0.55f, cy, cx - r * 0.45f, cy + r, sw, fg);
                }
            } else if (glyphMode == 5) { // Spacebar pill
                float barW = Math.max(14f * scale, w * 0.46f);
                float barH = Math.max(1.8f, 2.2f * scale);
                nvg.drawRoundedRect(vg, cx - barW * 0.5f, cy - barH * 0.5f, barW, barH, fg, barH * 0.5f);
            } else if (sub != null && !sub.isEmpty()) {
                nvg.drawCenteredText(vg, title, cx, cy - 3.6f * scale, fg, 8.2f * scale, Fonts.BOLD);
                int subCol = RTConfigTheme.withAlpha(fg, 200);
                nvg.drawCenteredText(vg, sub, cx, cy + 4.8f * scale, subCol, 6.6f * scale, Fonts.MEDIUM);
            } else if (title != null && !title.isEmpty()) {
                nvg.drawCenteredText(vg, title, cx, cy + 0.5f * scale, fg, (title.length() > 2 ? 8.2f : 9.8f) * scale, Fonts.BOLD);
            }
        }
    }

    public static class ArmorStatusHud extends BasicHud {
        @Switch(
                name = "Horizontal Layout",
                description = "Arrange equipped armor pieces and held item horizontally instead of vertically.",
                subcategory = "Module Settings"
        )
        public boolean horizontal = false;

        @Switch(
                name = "Show Held Item",
                description = "Display your currently held item alongside equipped armor.",
                subcategory = "Module Settings"
        )
        public boolean showHeldItem = true;

        @Switch(
                name = "Reverse Order",
                description = "Display boots first instead of helmet first.",
                subcategory = "Module Settings"
        )
        public boolean reverseOrder = false;

        @Dropdown(
                name = "Durability Display",
                description = "Choose how item durability is shown beside each piece.",
                subcategory = "Module Settings",
                options = {"Percentage (%)", "Remaining Uses", "Bar Only", "None"}
        )
        public int durabilityMode = 0;

        @Switch(
                name = "Durability Bar",
                description = "Draw a color-coded durability progress bar beneath damageable items.",
                subcategory = "Module Settings"
        )
        public boolean showDurabilityBar = true;

        @Color(
                name = "Text Color",
                description = "Fallback text color for non-damageable items.",
                subcategory = "Text & Title"
        )
        public OneColor textColor = new OneColor(255, 255, 255, 255);

        private static final class ArmorEntry {
            final ItemStack stack;
            final String label;
            final int labelColor;
            final float ratio;
            final boolean damageable;

            ArmorEntry(ItemStack stack, String label, int labelColor, float ratio, boolean damageable) {
                this.stack = stack;
                this.label = label;
                this.labelColor = labelColor;
                this.ratio = ratio;
                this.damageable = damageable;
            }
        }

        private transient final List<ArmorEntry> entries = new ArrayList<>();
        private transient ItemStack[] exampleStacks;
        private transient float measuredMaxTextW = 24f;

        public ArmorStatusHud() {
            super(false, 12, 408, 1.0f, true, true, 6f, 6f, 5f, defaultHudBg(), true, 1.1f, defaultHudBorder());
        }

        private void ensureExampleStacks() {
            if (exampleStacks != null) return;
            exampleStacks = new ItemStack[]{
                    new ItemStack(Items.diamond_helmet),
                    new ItemStack(Items.diamond_chestplate),
                    new ItemStack(Items.diamond_leggings),
                    new ItemStack(Items.diamond_boots),
                    new ItemStack(Items.diamond_sword)
            };
        }

        private static int durabilityColor(float ratio) {
            if (ratio >= 0.60f) return 0xFF4ADE80;
            if (ratio >= 0.25f) return 0xFFFACC15;
            return 0xFFF87171;
        }

        private void addStackEntry(ItemStack stack, float sampleRatio) {
            if (stack == null || stack.getItem() == null) return;
            boolean damageable = stack.isItemStackDamageable() && stack.getMaxDamage() > 0;
            int max = damageable ? stack.getMaxDamage() : 0;
            float ratio = sampleRatio >= 0f
                    ? sampleRatio
                    : (damageable ? Math.max(0f, Math.min(1f, (float) (max - stack.getItemDamage()) / (float) max)) : 1f);
            int remaining = damageable ? Math.max(0, Math.round(max * ratio)) : stack.stackSize;
            String lbl = "";
            if (durabilityMode == 0 && damageable) {
                lbl = Math.round(ratio * 100f) + "%";
            } else if (durabilityMode == 1) {
                lbl = damageable ? String.valueOf(remaining) : (stack.stackSize > 1 ? ("x" + stack.stackSize) : "");
            }
            int col = damageable ? durabilityColor(ratio) : (textColor != null ? textColor.getRGB() : 0xFFFFFFFF);
            entries.add(new ArmorEntry(stack, lbl, col, ratio, damageable));
        }

        private void rebuildEntries(boolean example) {
            if (entries == null) return;
            entries.clear();
            if (example) {
                ensureExampleStacks();
                float[] ratios = new float[]{0.94f, 0.78f, 0.52f, 0.21f};
                if (reverseOrder) {
                    for (int i = 3; i >= 0; i--) addStackEntry(exampleStacks[i], ratios[i]);
                } else {
                    for (int i = 0; i < 4; i++) addStackEntry(exampleStacks[i], ratios[i]);
                }
                if (showHeldItem) {
                    addStackEntry(exampleStacks[4], 0.88f);
                }
            } else {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.thePlayer != null && mc.thePlayer.inventory != null) {
                    ItemStack[] arm = mc.thePlayer.inventory.armorInventory;
                    if (arm != null && arm.length >= 4) {
                        if (reverseOrder) {
                            for (int i = 0; i < 4; i++) addStackEntry(arm[i], -1f);
                        } else {
                            for (int i = 3; i >= 0; i--) addStackEntry(arm[i], -1f);
                        }
                    }
                    if (showHeldItem) {
                        addStackEntry(mc.thePlayer.getHeldItem(), -1f);
                    }
                }
            }

            final float[] maxW = new float[]{0f};
            if (durabilityMode < 2 && !entries.isEmpty()) {
                NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                    for (ArmorEntry e : entries) {
                        if (!e.label.isEmpty()) {
                            float w = NanoVGHelper.INSTANCE.getTextWidth(vg, e.label, 8.8f, Fonts.SEMIBOLD);
                            if (w > maxW[0]) maxW[0] = w;
                        }
                    }
                });
            }
            measuredMaxTextW = maxW[0];
        }

        @Override
        protected void preRender(boolean example) {
            rebuildEntries(example);
        }

        @Override
        public boolean shouldDrawBackground() {
            return super.shouldDrawBackground() && entries != null && !entries.isEmpty();
        }

        private float slotBaseWidth() {
            return 16f + (durabilityMode < 2 && measuredMaxTextW > 0f ? (4f + measuredMaxTextW) : 0f);
        }

        private float slotBaseHeight() {
            return (showDurabilityBar && durabilityMode != 3) ? 18f : 16f;
        }

        @Override
        protected float getWidth(float scale, boolean example) {
            if (entries == null || entries.isEmpty()) return 0f;
            float sw = slotBaseWidth();
            if (horizontal) {
                return (entries.size() * sw + Math.max(0, entries.size() - 1) * 5f) * scale;
            }
            return sw * scale;
        }

        @Override
        protected float getHeight(float scale, boolean example) {
            if (entries == null || entries.isEmpty()) return 0f;
            float sh = slotBaseHeight();
            if (horizontal) {
                return sh * scale;
            }
            return (entries.size() * sh + Math.max(0, entries.size() - 1) * 2f) * scale;
        }

        @Override
        public void draw(UMatrixStack matrices, float x, float y, float scale, boolean example) {
            if (entries == null || entries.isEmpty()) return;
            Minecraft mc = Minecraft.getMinecraft();
            final float sw = slotBaseWidth() * scale;
            final float sh = slotBaseHeight() * scale;
            final float stepX = sw + 5f * scale;
            final float stepY = sh + 2f * scale;

            if (mc != null && mc.getRenderItem() != null) {
                GlStateManager.pushMatrix();
                RenderHelper.enableGUIStandardItemLighting();
                GlStateManager.enableDepth();
                for (int i = 0; i < entries.size(); i++) {
                    ArmorEntry e = entries.get(i);
                    float sx = horizontal ? (x + i * stepX) : x;
                    float sy = horizontal ? y : (y + i * stepY);
                    GlStateManager.pushMatrix();
                    GlStateManager.translate(sx, sy, 0f);
                    GlStateManager.scale(scale, scale, 1f);
                    mc.getRenderItem().renderItemAndEffectIntoGUI(e.stack, 0, 0);
                    GlStateManager.popMatrix();
                }
                RenderHelper.disableStandardItemLighting();
                GlStateManager.disableDepth();
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
                GlStateManager.color(1f, 1f, 1f, 1f);
                GlStateManager.popMatrix();
            }

            NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
                NanoVGHelper nvg = NanoVGHelper.INSTANCE;
                for (int i = 0; i < entries.size(); i++) {
                    ArmorEntry e = entries.get(i);
                    float sx = horizontal ? (x + i * stepX) : x;
                    float sy = horizontal ? y : (y + i * stepY);
                    if (durabilityMode < 2 && !e.label.isEmpty()) {
                        nvg.drawText(vg, e.label, sx + 19.5f * scale + 0.6f * scale, sy + 8.5f * scale + 0.6f * scale, 0x99000000, 8.8f * scale, Fonts.SEMIBOLD);
                        nvg.drawText(vg, e.label, sx + 19.5f * scale, sy + 8.5f * scale, e.labelColor, 8.8f * scale, Fonts.SEMIBOLD);
                    }
                    if (showDurabilityBar && durabilityMode != 3 && e.damageable) {
                        float barX = sx + 1.5f * scale;
                        float barW = 13f * scale;
                        float barY = sy + 16.0f * scale;
                        float barH = 1.6f * scale;
                        nvg.drawRoundedRect(vg, barX, barY, barW, barH, 0x66000000, barH * 0.5f);
                        float fillW = Math.max(barH, barW * e.ratio);
                        nvg.drawRoundedRect(vg, barX, barY, fillW, barH, e.labelColor, barH * 0.5f);
                    }
                }
            });
        }
    }

    public static class ToggleSprintHud extends SingleTextHud {
        @Switch(
                name = "Sprint Always On",
                description = "Keep sprinting automatically while moving without holding the Sprint key.",
                subcategory = "Module Settings"
        )
        public boolean sprintToggled = true;

        @Switch(
                name = "Use Vanilla Sprint Key",
                description = "Pressing your Minecraft Sprint key toggles auto-sprint on or off.",
                subcategory = "Module Settings"
        )
        public boolean toggleWithSprintKey = true;

        @Switch(
                name = "Toggle Sneak",
                description = "Pressing your Minecraft Sneak key toggles sneaking on or off in-world.",
                subcategory = "Module Settings"
        )
        public boolean toggleSneakFeature = false;

        @Switch(
                name = "Show When Idle",
                description = "Keep this HUD visible even when neither sprinting, sneaking, nor flying.",
                subcategory = "Module Settings"
        )
        public boolean showIdleText = true;

        public ToggleSprintHud() {
            super("", false, 12, 496, 1.0f, true, true, 6f, 8f, 5f, defaultHudBg(), true, 1.1f, defaultHudBorder());
            this.brackets = true;
        }

        @Override
        protected boolean shouldShow() {
            if (!super.shouldShow()) return false;
            if (!showIdleText && RTConfigTweaks.INSTANCE.isToggleSprintHudIdleNow()) {
                return false;
            }
            return true;
        }

        @Override
        protected int getIndicatorDotColor(boolean example) {
            if (example || RTConfigTweaks.INSTANCE.isSprintToggledOn()) {
                return RTConfigTheme.accentLight();
            }
            if (RTConfigTweaks.INSTANCE.isSneakToggledActive()) {
                return 0xFFFACC15;
            }
            return 0;
        }

        @Override
        protected String getText(boolean example) {
            return RTConfigTweaks.INSTANCE.getToggleSprintStatusText(example);
        }
    }
}
