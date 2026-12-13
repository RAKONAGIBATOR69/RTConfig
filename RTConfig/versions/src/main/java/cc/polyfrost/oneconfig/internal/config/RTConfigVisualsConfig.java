package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Color;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.KeyBind;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.annotations.Text;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.RTConfigSkinManager;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.gui.RTConfigBlockPatternGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigCrosshairEditorGui;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.utils.Notifications;
import cc.polyfrost.oneconfig.utils.TickDelay;
import net.minecraft.client.Minecraft;

import java.io.File;

/**
 * Signature visual modules for 1.8.9 Forge:
 * 1. Animated Pixel Crosshair (15x15 / 24x24 / 32x32, 1 / 8 / 16 frames)
 * 2. Custom Entity Hit Color (fixed LWJGL GL11 glTexEnv target)
 * 3. Client Time & Weather Changer + Symmetric Optical Smooth FOV Zoom
 * 4. FreeLook 360-degree Camera (F7 default, Hold or Toggle)
 * 5. Shader-Safe Block Overlay (6 styles + Blinking 16x16 Drawn Pattern)
 * 6. Entity Reach Overlay (Players / Mobs within reach distance)
 * 7. 3D Kill Effects (Cube Shatter, Lightning & Shockwave, Soul Vortex)
 */
public class RTConfigVisualsConfig extends Config {
    private static RTConfigVisualsConfig INSTANCE;

    public static final transient int CROSSHAIR_GRID_SIZE = 15;
    public static final transient int CROSSHAIR_PIXEL_DEFAULT = 1;
    public static final transient int BLOCK_PATTERN_GRID_SIZE = 16;
    public static final transient String DEFAULT_VANILLA_CROSSHAIR_GRID = buildVanillaCrosshairGrid(CROSSHAIR_GRID_SIZE);
    public static final transient String DEFAULT_BLOCK_PATTERN_GRID = buildDefaultBlockPatternGrid();

    // ==================== 1. Drawable & Animated Crosshair ====================
    @Switch(
            name = "Custom Crosshair",
            description = "Replace the vanilla crosshair with your own custom multi-color pixel-art or animated crosshair.",
            category = "Crosshair",
            subcategory = "Crosshair"
    )
    public static boolean customCrosshairEnabled = false;

    @Button(
            name = "Crosshair Studio",
            description = "Open the multi-color pixel & frame-animation studio (15x15, 30x30, 60x60, 120x120 and up to 16 frames).",
            text = "Open Studio",
            category = "Crosshair",
            subcategory = "Crosshair",
            size = 2
    )
    public void openCrosshairEditor() {
        new TickDelay(() -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null) {
                mc.displayGuiScreen(new RTConfigCrosshairEditorGui(OneConfigGui.create()));
            }
        }, 1);
    }

    @Dropdown(
            name = "Grid Size",
            description = "Canvas size for drawing your crosshair (15x15, 30x30, 60x60, or 120x120).",
            category = "Crosshair",
            subcategory = "Crosshair",
            options = {"15x15", "30x30", "60x60", "120x120"}
    )
    public static int crosshairGridSizeMode = 0;

    @Dropdown(
            name = "Animation Frames",
            description = "Use a static crosshair or cycle through 8 or 16 frames.",
            category = "Crosshair",
            subcategory = "Crosshair",
            options = {"Static", "8 Frames", "16 Frames"}
    )
    public static int crosshairAnimFramesMode = 0;

    @Slider(
            name = "Animation FPS",
            description = "Playback speed in frames per second for animated crosshairs.",
            category = "Crosshair",
            subcategory = "Crosshair",
            min = 1f,
            max = 24f,
            step = 1
    )
    public static int crosshairAnimFps = 8;

    @Switch(
            name = "Color Inversion",
            description = "Use Minecraft's color inversion so the crosshair stays readable on any block.",
            category = "Crosshair",
            subcategory = "Crosshair"
    )
    public static boolean crosshairVanillaInvert = true;

    @Color(
            name = "Crosshair Color",
            description = "Color used for pixels when Vanilla Color Inversion is off.",
            category = "Crosshair",
            subcategory = "Crosshair",
            allowAlpha = true
    )
    public static OneColor crosshairColor = new OneColor(255, 255, 255, 255);

    @Switch(
            name = "Outline",
            description = "Draw a 1px dark outline around colored crosshair pixels.",
            category = "Crosshair",
            subcategory = "Crosshair"
    )
    public static boolean crosshairOutline = false;

    @Slider(
            name = "Pixel Scale",
            description = "1.0x matches vanilla pixel size (0.5x recommended for 30x30, 0.25x for 60x60/120x120).",
            category = "Crosshair",
            subcategory = "Crosshair",
            min = 0.25f,
            max = 2.0f
    )
    public static float crosshairPixelScale = 1.0f;

    @Switch(
            name = "Dynamic Spread",
            description = "Expand outer crosshair pixels slightly while sprinting or airborne.",
            category = "Crosshair",
            subcategory = "Crosshair"
    )
    public static boolean crosshairDynamicSpread = false;

    public static String customCrosshairGrid = DEFAULT_VANILLA_CROSSHAIR_GRID;
    public static String customCrosshairFramesSerialized = "";

    // ==================== 2. Custom Hit Color ====================
    @Switch(
            name = "Hit Color",
            description = "Replace the red damage flash on entities with a custom color & alpha.",
            category = "Hit Color",
            subcategory = "Hit Color"
    )
    public static boolean customHitColorEnabled = false;

    @Color(
            name = "Hit Tint",
            description = "Color and opacity applied to entities taking damage.",
            category = "Hit Color",
            subcategory = "Hit Color",
            allowAlpha = true
    )
    public static OneColor hitColor = new OneColor(230, 38, 48, 125);

    @Switch(
            name = "Include Self",
            description = "Also tint your own player model with the custom hit color.",
            category = "Hit Color",
            subcategory = "Hit Color"
    )
    public static boolean hitColorIncludeSelf = true;

    // ==================== 3. Time & Weather Changer ====================
    @Switch(
            name = "Time Changer",
            description = "Override the client-side sky and world time without server-packet flickering.",
            category = "Atmosphere",
            subcategory = "Atmosphere"
    )
    public static boolean timeChangerEnabled = false;

    @Dropdown(
            name = "Time Preset",
            description = "Quick preset or use custom slider time below.",
            category = "Atmosphere",
            subcategory = "Atmosphere",
            options = {"Custom", "Sunrise", "Noon", "Sunset", "Midnight"}
    )
    public static int timePreset = 4;

    @Slider(
            name = "World Time",
            description = "Exact world time in ticks (0 = dawn, 6000 = noon, 18000 = midnight).",
            category = "Atmosphere",
            subcategory = "Atmosphere",
            min = 0f,
            max = 24000f,
            step = 250
    )
    public static int customWorldTime = 18000;

    @Switch(
            name = "Weather Changer",
            description = "Override client-side weather appearance.",
            category = "Atmosphere",
            subcategory = "Atmosphere"
    )
    public static boolean weatherChangerEnabled = false;

    @Dropdown(
            name = "Weather Type",
            description = "Forced client weather mode.",
            category = "Atmosphere",
            subcategory = "Atmosphere",
            options = {"Clear", "Rain", "Thunder"}
    )
    public static int customWeather = 0;

    // ==================== 4. PvP View & Smooth FOV Zoom ====================
    @Switch(
            name = "Smooth Zoom",
            description = "Smoothly zooms FOV in and out symmetrically while holding the keybind.",
            category = "Camera",
            subcategory = "Zoom"
    )
    public static boolean zoomEnabled = true;

    @KeyBind(
            name = "Zoom Keybind",
            description = "Hold this key in-game to smoothly zoom FOV.",
            category = "Camera",
            subcategory = "Zoom",
            size = 2
    )
    public static OneKeyBind zoomKeyBind = new OneKeyBind(UKeyboard.KEY_C);

    @Slider(
            name = "Target FOV",
            description = "Target camera FOV while holding the zoom key.",
            category = "Camera",
            subcategory = "Zoom",
            min = 10f,
            max = 50f,
            step = 1
    )
    public static float zoomTargetFov = 22f;

    @Slider(
            name = "Zoom Smoothness",
            description = "Controls how smoothly and quickly FOV zooms in and out.",
            category = "Camera",
            subcategory = "Zoom",
            min = 1f,
            max = 25f,
            step = 1
    )
    public static float zoomSmoothSpeed = 9f;

    @Dropdown(
            name = "Zoom Curve",
            description = "Easing curve used when zooming FOV in and out.",
            category = "Camera",
            subcategory = "Zoom",
            options = {"Smooth Expo", "Cubic Ease", "Linear"}
    )
    public static int zoomEasingMode = 0;

    @Switch(
            name = "Scroll Zoom",
            description = "Adjust zoom magnification with the mouse wheel while holding Zoom (locks hotbar slot).",
            category = "Camera",
            subcategory = "Zoom"
    )
    public static boolean zoomScrollEnabled = true;

    @Slider(
            name = "Min FOV",
            description = "Closest zoom FOV reachable via mouse wheel.",
            category = "Camera",
            subcategory = "Zoom",
            min = 4f,
            max = 20f,
            step = 1
    )
    public static float zoomMinFov = 5f;

    @Slider(
            name = "Max FOV",
            description = "Widest zoom FOV reachable when scrolling back out.",
            category = "Camera",
            subcategory = "Zoom",
            min = 30f,
            max = 80f,
            step = 1
    )
    public static float zoomMaxFov = 65f;

    @Switch(
            name = "Motion Blur",
            description = "Smooth world-only camera motion blur rendered via an accumulation FBO before the HUD.",
            category = "Camera",
            subcategory = "Motion Blur"
    )
    public static boolean motionBlurEnabled = false;

    @Slider(
            name = "Blur Strength",
            description = "Controls previous-frame blending intensity for world motion blur.",
            category = "Camera",
            subcategory = "Motion Blur",
            min = 5f,
            max = 85f,
            step = 1
    )
    public static float motionBlurStrength = 45f;

    @Switch(
            name = "Fullbright",
            description = "Boosts client gamma so caves and shadows stay clearly visible.",
            category = "Camera",
            subcategory = "Visibility"
    )
    public static boolean fullbrightEnabled = false;

    @Switch(
            name = "No HurtCam",
            description = "Removes camera tilt when taking damage.",
            category = "Camera",
            subcategory = "Visibility"
    )
    public static boolean noHurtCamEnabled = false;

    // ==================== 5. FreeLook (360°) ====================
    @Switch(
            name = "FreeLook",
            description = "Orbit the camera 360 degrees around your player while keeping movement/aim locked.",
            category = "FreeLook",
            subcategory = "FreeLook"
    )
    public static boolean freeLookEnabled = true;

    @KeyBind(
            name = "FreeLook Keybind",
            description = "Keybind to activate 360-degree FreeLook camera (default F7).",
            category = "FreeLook",
            subcategory = "FreeLook",
            size = 2
    )
    public static OneKeyBind freeLookKeyBind = new OneKeyBind(UKeyboard.KEY_F7);

    @Dropdown(
            name = "FreeLook Mode",
            description = "Choose between Hold-to-orbit or Toggle press.",
            category = "FreeLook",
            subcategory = "FreeLook",
            options = {"Hold", "Toggle"}
    )
    public static int freeLookMode = 0;

    @Switch(
            name = "Invert Pitch",
            description = "Invert vertical mouse movement inside FreeLook.",
            category = "FreeLook",
            subcategory = "FreeLook"
    )
    public static boolean freeLookInvertPitch = false;

    // ==================== 6. Shader-Safe Block Overlay + Blinking Pattern ====================
    @Switch(
            name = "Block Overlay",
            description = "Highlight the aimed block with shader-compatible styles, animated gradients, and a faint pattern.",
            category = "Block Overlay",
            subcategory = "Block Overlay"
    )
    public static boolean blockOverlayEnabled = false;

    @Dropdown(
            name = "Overlay Style",
            description = "Visual effect for block selection outline & fill (works with OptiFine Shaders).",
            category = "Block Overlay",
            subcategory = "Block Overlay",
            options = {"Solid", "Glint Gradient", "Rainbow", "Inverted", "Pulsing", "Brackets"}
    )
    public static int blockOverlayStyle = 0;

    @Color(
            name = "Outline Color",
            description = "Primary color of the targeted block wireframe.",
            category = "Block Overlay",
            subcategory = "Block Overlay",
            allowAlpha = true
    )
    public static OneColor blockOverlayColor = new OneColor(224, 36, 52, 220);

    @Color(
            name = "Secondary Color",
            description = "Second palette color used for 2-Color Gradient & Pulsing styles.",
            category = "Block Overlay",
            subcategory = "Block Overlay",
            allowAlpha = true
    )
    public static OneColor blockOverlayColor2 = new OneColor(255, 174, 52, 220);

    @Slider(
            name = "Animation Speed",
            description = "Speed multiplier for animated Rainbow, Gradient, and Pulsing styles.",
            category = "Block Overlay",
            subcategory = "Block Overlay",
            min = 0.4f,
            max = 5.0f
    )
    public static float blockOverlayAnimSpeed = 1.8f;

    @Slider(
            name = "Outline Width",
            description = "Line thickness of the block selection box.",
            category = "Block Overlay",
            subcategory = "Block Overlay",
            min = 1.0f,
            max = 6.0f
    )
    public static float blockOverlayWidth = 2.5f;

    @Switch(
            name = "Fill Block",
            description = "Render a translucent colored fill on the targeted block faces.",
            category = "Block Overlay",
            subcategory = "Block Overlay"
    )
    public static boolean blockOverlayFill = true;

    @Color(
            name = "Fill Color",
            description = "Translucent face fill color for targeted blocks.",
            category = "Block Overlay",
            subcategory = "Block Overlay",
            allowAlpha = true
    )
    public static OneColor blockOverlayFillColor = new OneColor(224, 36, 52, 48);

    @Switch(
            name = "Blinking Pattern",
            description = "Project a faint, gently blinking custom pixel pattern onto the aimed block face.",
            category = "Block Overlay",
            subcategory = "Surface Pattern"
    )
    public static boolean blockOverlayPatternEnabled = false;

    @Button(
            name = "Pattern Studio",
            description = "Open the 16x16 painter to draw your custom faint blinking block emblem.",
            text = "Open Studio",
            category = "Block Overlay",
            subcategory = "Surface Pattern",
            size = 2
    )
    public void openBlockPatternEditor() {
        new TickDelay(() -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null) {
                mc.displayGuiScreen(new RTConfigBlockPatternGui(OneConfigGui.create()));
            }
        }, 1);
    }

    @Color(
            name = "Pattern Color",
            description = "Base color of the drawn pattern projected on the block face.",
            category = "Block Overlay",
            subcategory = "Surface Pattern",
            allowAlpha = true
    )
    public static OneColor blockOverlayPatternColor = new OneColor(255, 255, 255, 255);

    @Slider(
            name = "Pattern Opacity",
            description = "Keeps the pattern subtle and barely visible (default 15%).",
            category = "Block Overlay",
            subcategory = "Surface Pattern",
            min = 0.04f,
            max = 0.50f
    )
    public static float blockOverlayPatternAlpha = 0.15f;

    @Slider(
            name = "Blink Speed",
            description = "Rate at which the faint block drawing pulses/blinks.",
            category = "Block Overlay",
            subcategory = "Surface Pattern",
            min = 0.2f,
            max = 4.0f
    )
    public static float blockOverlayPatternBlinkSpeed = 1.4f;

    public static String blockOverlayPatternGrid = DEFAULT_BLOCK_PATTERN_GRID;

    // ==================== 7. Entity Reach Overlay ====================
    @Switch(
            name = "Entity Overlay",
            description = "Highlight the player or mob under your crosshair within reach.",
            category = "Entity Overlay",
            subcategory = "Entity Overlay"
    )
    public static boolean entityOverlayEnabled = false;

    @Slider(
            name = "Reach Distance",
            description = "Maximum reach distance to entity hitbox for highlighting (3.0 = melee reach).",
            category = "Entity Overlay",
            subcategory = "Entity Overlay",
            min = 2.0f,
            max = 6.0f
    )
    public static float entityOverlayRange = 3.2f;

    @Dropdown(
            name = "Target Filter",
            description = "Choose which entities receive the reach highlight overlay.",
            category = "Entity Overlay",
            subcategory = "Entity Overlay",
            options = {"All Entities", "Players Only", "Mobs Only"}
    )
    public static int entityOverlayFilter = 0;

    @Dropdown(
            name = "Overlay Mode",
            description = "Choose between outlining the 3D articulated entity model silhouette or hitbox box.",
            category = "Entity Overlay",
            subcategory = "Entity Overlay",
            options = {"3D Outline", "Hitbox"}
    )
    public static int entityOverlayShape = 0;

    @Dropdown(
            name = "Overlay Style",
            description = "Visual style for entities in range.",
            category = "Entity Overlay",
            subcategory = "Entity Overlay",
            options = {"Solid", "Glint Gradient", "Rainbow", "Inverted", "Pulsing", "Brackets"}
    )
    public static int entityOverlayStyle = 4;

    @Color(
            name = "Outline Color",
            description = "Primary color of entity hitbox highlight.",
            category = "Entity Overlay",
            subcategory = "Entity Overlay",
            allowAlpha = true
    )
    public static OneColor entityOverlayColor = new OneColor(225, 29, 46, 225);

    @Color(
            name = "Secondary Color",
            description = "Secondary color for gradient & animated entity highlight modes.",
            category = "Entity Overlay",
            subcategory = "Entity Overlay",
            allowAlpha = true
    )
    public static OneColor entityOverlayColor2 = new OneColor(255, 180, 56, 225);

    @Slider(
            name = "Outline Width",
            description = "Line thickness around entities within reach.",
            category = "Entity Overlay",
            subcategory = "Entity Overlay",
            min = 1.0f,
            max = 5.0f
    )
    public static float entityOverlayWidth = 2.2f;

    @Switch(
            name = "Entity Fill",
            description = "Also render a soft translucent box fill over entities within reach.",
            category = "Entity Overlay",
            subcategory = "Entity Overlay"
    )
    public static boolean entityOverlayFill = false;

    @Color(
            name = "Fill Color",
            description = "Fill tint color for entities inside reach.",
            category = "Entity Overlay",
            subcategory = "Entity Overlay",
            allowAlpha = true
    )
    public static OneColor entityOverlayFillColor = new OneColor(225, 29, 46, 38);

    // ==================== 8. 3D Kill Effects ====================
    @Switch(
            name = "Kill Effects",
            description = "Spawn 3D particle/shader effects when you eliminate a player or mob.",
            category = "Kill Effects",
            subcategory = "Kill Effects"
    )
    public static boolean killEffectsEnabled = false;

    @Dropdown(
            name = "Effect Style",
            description = "Choose between Cube Shatter, Lightning & Shockwave, or Soul Vortex.",
            category = "Kill Effects",
            subcategory = "Kill Effects",
            options = {"Cube Shatter", "Lightning", "Soul Vortex"}
    )
    public static int killEffectType = 0;

    @Color(
            name = "Effect Color",
            description = "Primary accent color of the kill animation.",
            category = "Kill Effects",
            subcategory = "Kill Effects",
            allowAlpha = true
    )
    public static OneColor killEffectColor = new OneColor(225, 29, 46, 240);

    @Slider(
            name = "Duration (s)",
            description = "Duration of the kill effect animation in seconds.",
            category = "Kill Effects",
            subcategory = "Kill Effects",
            min = 0.6f,
            max = 2.5f
    )
    public static float killEffectDuration = 1.3f;

    // ==================== 9. Custom Inventory & Containers ====================
    @Switch(
            name = "Custom Inventory",
            description = "Style Minecraft's inventory and containers to match RTConfig's theme with customizable backgrounds, slots, and top branding.",
            category = "Inventory",
            subcategory = "Appearance"
    )
    public static boolean inventoryStyleEnabled = true;

    @Dropdown(
            name = "Inventory Style",
            description = "Visual theme for inventory panels (RTConfig Theme follows your active palette).",
            category = "Inventory",
            subcategory = "Appearance",
            options = {"Active Theme", "Liquid Glass", "Frosted Glass", "Dark", "Neon", "Transparent", "Vanilla", "RGB"}
    )
    public static int inventoryStylePreset = 0;

    @Dropdown(
            name = "Slot Style",
            description = "Visual style for item slots inside inventory and containers.",
            category = "Inventory",
            subcategory = "Appearance",
            options = {"Dark Rounded", "Frosted", "Accent Outline", "Grid", "Vanilla"}
    )
    public static int inventorySlotStyle = 0;

    @Dropdown(
            name = "Scope",
            description = "Apply custom styling only to your player inventory or to all containers (chests, crafting, furnaces).",
            category = "Inventory",
            subcategory = "Appearance",
            options = {"Player Only", "All Containers"}
    )
    public static int inventoryScope = 1;

    @Slider(
            name = "Panel Opacity",
            description = "Opacity of the custom inventory panel.",
            category = "Inventory",
            subcategory = "Appearance",
            min = 25f,
            max = 100f,
            step = 5
    )
    public static int inventoryOpacity = 90;

    @Slider(
            name = "Corner Radius",
            description = "Roundness of inventory window corners.",
            category = "Inventory",
            subcategory = "Appearance",
            min = 0f,
            max = 16f,
            step = 1
    )
    public static int inventoryCornerRadius = 10;

    @Switch(
            name = "Custom Tint",
            description = "Use a custom color instead of the active theme accent for inventory highlights and borders.",
            category = "Inventory",
            subcategory = "Appearance"
    )
    public static boolean inventoryCustomTintEnabled = false;

    @Color(
            name = "Accent Color",
            description = "Custom RGBA color used for inventory borders and slot accents.",
            category = "Inventory",
            subcategory = "Appearance",
            allowAlpha = true
    )
    public static OneColor inventoryTintColor = new OneColor(225, 29, 46, 220);

    @Switch(
            name = "Darken Backdrop",
            description = "Dim the screen behind the open inventory.",
            category = "Inventory",
            subcategory = "Appearance"
    )
    public static boolean inventoryDarkenBackground = true;

    @Slider(
            name = "Backdrop Dim",
            description = "How dark the background appears behind the open inventory.",
            category = "Inventory",
            subcategory = "Appearance",
            min = 0f,
            max = 90f,
            step = 5
    )
    public static int inventoryBackgroundDim = 55;

    @Switch(
            name = "Adaptive Labels",
            description = "Adjust container title text (Crafting, Chest, Inventory) to stay readable on dark or light panels.",
            category = "Inventory",
            subcategory = "Appearance"
    )
    public static boolean inventoryStyleContainerText = true;

    @Dropdown(
            name = "Hover Style",
            description = "Highlight style drawn on the inventory slot under your cursor.",
            category = "Inventory",
            subcategory = "Hover Highlight",
            options = {"Vanilla", "White Frame", "Soft Fill", "Accent Glow", "Brackets", "Neon Line", "RGB"}
    )
    public static int inventorySlotHoverPreset = 3;

    @Switch(
            name = "Theme Accent",
            description = "Use the active RTConfig theme accent for slot hover highlights.",
            category = "Inventory",
            subcategory = "Hover Highlight"
    )
    public static boolean inventorySlotHoverFollowTheme = true;

    @Color(
            name = "Hover Color",
            description = "Custom RGBA color used for inventory slot hover highlights.",
            category = "Inventory",
            subcategory = "Hover Highlight",
            allowAlpha = true
    )
    public static OneColor inventorySlotHoverColor = new OneColor(255, 255, 255, 195);

    @Switch(
            name = "Brand Header",
            description = "Show the RTConfig logo bar above the inventory with a quick settings button.",
            category = "Inventory",
            subcategory = "Top Header"
    )
    public static boolean inventoryBrandHeader = true;

    @Dropdown(
            name = "Header Style",
            description = "Choose how the RTConfig header bar is displayed above the inventory.",
            category = "Inventory",
            subcategory = "Top Header",
            options = {"Top Pill", "Attached", "Compact"}
    )
    public static int inventoryHeaderStyle = 0;

    @Button(
            name = "Choose Background",
            description = "Pick a local .png, .jpg, .jpeg, .gif, .bmp, or .tga image to display inside your inventory panel.",
            text = "Choose Image",
            category = "Inventory",
            subcategory = "Background Image",
            size = 1
    )
    public void pickInventoryBackground() {
        RTConfigAssetBridgeImpl.INSTANCE.pickFileAsync(
                RTConfigI18n.isRussian() ? "Выберите фон инвентаря (PNG/JPG/GIF/BMP/TGA)" : "Select Inventory Background (PNG/JPG/GIF/BMP/TGA)",
                new String[]{"png", "jpg", "jpeg", "gif", "bmp", "tga"},
                path -> {
                    if (path != null && new File(path).isFile()) {
                        inventoryCustomBgPath = path;
                        save();
                        AssetHelper.INSTANCE.invalidateDynamicImage("rtconfig_inventory_bg");
                        Notifications.INSTANCE.send("RTConfig Inventory",
                                RTConfigI18n.isRussian() ? "Фон инвентаря обновлён!" : "Inventory background updated!");
                    }
                }
        );
    }

    @Button(
            name = "Clear Background",
            description = "Remove the custom background image from the inventory panel.",
            text = "Clear",
            category = "Inventory",
            subcategory = "Background Image",
            size = 1
    )
    public void clearInventoryBackground() {
        inventoryCustomBgPath = "";
        save();
        AssetHelper.INSTANCE.invalidateDynamicImage("rtconfig_inventory_bg");
    }

    @Slider(
            name = "Image Opacity",
            description = "Adjust brightness/opacity of your custom inventory wallpaper.",
            category = "Inventory",
            subcategory = "Background Image",
            min = 10f,
            max = 100f,
            step = 5
    )
    public static int inventoryCustomBgOpacity = 65;

    public static String inventoryCustomBgPath = "";

    @Switch(
            name = "Particles",
            description = "Show floating ambient particles behind open inventory containers.",
            category = "Inventory",
            subcategory = "Background Image"
    )
    public static boolean inventoryParticlesEnabled = true;

    @Dropdown(
            name = "Particle Style",
            description = "Choose floating particle style shown in open inventory screens.",
            category = "Inventory",
            subcategory = "Background Image",
            options = {"Theme", "Sparkles", "Embers", "Frost", "Fireflies", "RGB"}
    )
    public static int inventoryParticleStyle = 0;

    // Hotbar & HUD Bars inside Custom Inventory
    @Dropdown(
            name = "Hotbar Style",
            description = "Customize hotbar backdrop preset.",
            category = "Inventory",
            subcategory = "Hotbar",
            options = {"Vanilla", "Theme", "Liquid Glass", "Frosted Glass", "Obsidian", "Neon", "Clear", "RGB"}
    )
    public static int hotbarStyle = 0;

    @Slider(
            name = "Hotbar Opacity",
            description = "Background opacity for custom hotbar styles.",
            category = "Inventory",
            subcategory = "Hotbar",
            min = 10f,
            max = 100f,
            step = 5
    )
    public static int hotbarBgOpacity = 75;

    @Slider(
            name = "Hotbar Radius",
            description = "Corner rounding radius for the custom hotbar.",
            category = "Inventory",
            subcategory = "Hotbar",
            min = 0f,
            max = 10f
    )
    public static float hotbarCornerRadius = 4.0f;

    @Switch(
            name = "Slot Glow",
            description = "Add smooth glow and sliding highlight on the selected hotbar slot.",
            category = "Inventory",
            subcategory = "Hotbar"
    )
    public static boolean hotbarSlotGlow = true;

    @Dropdown(
            name = "Hearts Theme",
            description = "Visual style for health and absorption hearts.",
            category = "Inventory",
            subcategory = "HUD Bars",
            options = {"Vanilla", "Terrarian", "Amethyst", "Glass"}
    )
    public static int heartsTheme = 0;

    @Dropdown(
            name = "Food Theme",
            description = "Visual style for the hunger / food bar.",
            category = "Inventory",
            subcategory = "HUD Bars",
            options = {"Vanilla", "Terrarian", "Amethyst", "Glass"}
    )
    public static int foodTheme = 0;

    @Dropdown(
            name = "XP Theme",
            description = "Visual style for the experience bar.",
            category = "Inventory",
            subcategory = "HUD Bars",
            options = {"Vanilla", "Terrarian", "Amethyst", "Glass"}
    )
    public static int xpBarTheme = 0;

    // ==================== 10. Custom Hand / Viewmodel ====================
    @Switch(
            name = "Custom Viewmodel",
            description = "Customize 3D first-person hand & held item offset, scale, rotation, and swing speed.",
            category = "Viewmodel",
            subcategory = "Hand Position"
    )
    public static boolean viewmodelEnabled = false;

    @Slider(
            name = "Offset X",
            description = "Horizontal position of your hand and held item (-left / +right).",
            category = "Viewmodel",
            subcategory = "Hand Position",
            min = -1.5f,
            max = 1.5f
    )
    public static float viewmodelHandX = 0.0f;

    @Slider(
            name = "Offset Y",
            description = "Vertical position of your hand and held item (-down / +up).",
            category = "Viewmodel",
            subcategory = "Hand Position",
            min = -1.5f,
            max = 1.5f
    )
    public static float viewmodelHandY = 0.0f;

    @Slider(
            name = "Offset Z",
            description = "Depth position of your hand and held item (-closer / +further).",
            category = "Viewmodel",
            subcategory = "Hand Position",
            min = -1.5f,
            max = 1.5f
    )
    public static float viewmodelHandZ = 0.0f;

    @Slider(
            name = "Hand Scale",
            description = "Overall 3D size multiplier of held items and first-person hand.",
            category = "Viewmodel",
            subcategory = "Hand Position",
            min = 0.25f,
            max = 2.0f
    )
    public static float viewmodelScale = 1.0f;

    @Slider(
            name = "Rotation X",
            description = "Pitch angle adjustment for held items in first person.",
            category = "Viewmodel",
            subcategory = "Rotation",
            min = -180f,
            max = 180f,
            step = 1
    )
    public static float viewmodelRotX = 0.0f;

    @Slider(
            name = "Rotation Y",
            description = "Yaw angle adjustment for held items in first person.",
            category = "Viewmodel",
            subcategory = "Rotation",
            min = -180f,
            max = 180f,
            step = 1
    )
    public static float viewmodelRotY = 0.0f;

    @Slider(
            name = "Rotation Z",
            description = "Roll tilt adjustment for held items in first person.",
            category = "Viewmodel",
            subcategory = "Rotation",
            min = -180f,
            max = 180f,
            step = 1
    )
    public static float viewmodelRotZ = 0.0f;

    @Slider(
            name = "Swing Speed",
            description = "Adjust hand swing animation speed multiplier.",
            category = "Viewmodel",
            subcategory = "Rotation",
            min = 0.3f,
            max = 2.5f
    )
    public static float viewmodelSwingSpeed = 1.0f;

    // ==================== 11. Chunk Animator ====================
    @Switch(
            name = "Chunk Animator",
            description = "Smoothly animate newly loaded world chunks gliding into place instead of popping in.",
            category = "Chunk Animator",
            subcategory = "Chunk Animator"
    )
    public static boolean chunkAnimatorEnabled = false;

    @Dropdown(
            name = "Direction",
            description = "Direction newly loaded chunks slide in from.",
            category = "Chunk Animator",
            subcategory = "Chunk Animator",
            options = {"From Below", "From Above", "From Player", "Horizontal"}
    )
    public static int chunkAnimMode = 0;

    @Dropdown(
            name = "Chunk Easing",
            description = "Easing curve applied to chunk appearance animations.",
            category = "Chunk Animator",
            subcategory = "Chunk Animator",
            options = {"Expo Out", "Quad Out", "Cubic Out", "Back Out", "Linear"}
    )
    public static int chunkAnimEasing = 0;

    @Slider(
            name = "Duration (ms)",
            description = "Duration of the chunk entrance animation in milliseconds.",
            category = "Chunk Animator",
            subcategory = "Chunk Animator",
            min = 150f,
            max = 1500f,
            step = 25
    )
    public static int chunkAnimDurationMs = 550;

    @Slider(
            name = "Slide Distance",
            description = "Starting offset distance in blocks when a chunk begins animating.",
            category = "Chunk Animator",
            subcategory = "Chunk Animator",
            min = 16f,
            max = 96f,
            step = 4
    )
    public static float chunkAnimOffsetBlocks = 48f;

    // ==================== 12. CustomSkinLoader ====================
    @Switch(
            name = "Custom Skins",
            description = "Override your in-game Minecraft skin and cape via licensed nickname or local PNG (client-side).",
            category = "Skins",
            subcategory = "Skins"
    )
    public static boolean customSkinEnabled = false;

    @Dropdown(
            name = "Skin Source",
            description = "Choose between fetching a skin from a licensed username or a local PNG file.",
            category = "Skins",
            subcategory = "Skins",
            options = {"Username", "Custom PNG"}
    )
    public static int customSkinSource = 0;

    @Text(
            name = "Username",
            placeholder = "Notch",
            description = "Licensed Minecraft nickname whose skin you want to display visually.",
            category = "Skins",
            subcategory = "Skins"
    )
    public static String customSkinUsername = "";

    @Button(
            name = "Apply Skin",
            description = "Fetch and equip the skin for the entered Minecraft nickname immediately.",
            text = "Apply Skin",
            category = "Skins",
            subcategory = "Skins",
            size = 1
    )
    public void applyUsernameSkinBtn() {
        enabled = true;
        customSkinEnabled = true;
        customSkinSource = 0;
        save();
        RTConfigSkinManager.INSTANCE.applyUsernameSkinAsync(customSkinUsername, true);
    }

    @Button(
            name = "Upload Skin",
            description = "Pick a local 64x64 or 64x32 skin .png texture from your computer.",
            text = "Choose PNG",
            category = "Skins",
            subcategory = "Skins",
            size = 1
    )
    public void pickCustomSkinFileBtn() {
        RTConfigSkinManager.INSTANCE.pickLocalSkinFile();
    }

    @Button(
            name = "Skin Studio",
            description = "Open the interactive Prism-style Skin & Cape Manager with saved profiles and Elytra preview.",
            text = "Open Studio",
            category = "Skins",
            subcategory = "Skins",
            size = 2
    )
    public void openSkinMenuBtn() {
        RTConfigAssetBridgeImpl.INSTANCE.openSkinMenu();
    }

    @Switch(
            name = "Custom Cape",
            description = "Equip a built-in, Mojang, OptiFine, or local .png cape alongside your skin.",
            category = "Skins",
            subcategory = "Cape Model"
    )
    public static boolean customSkinCapeEnabled = false;

    @Dropdown(
            name = "Cape Source",
            description = "Select a built-in Minecraft cape, remote account cape, or custom local PNG.",
            category = "Skins",
            subcategory = "Cape Model",
            options = {"None", "Mojang", "OptiFine", "Custom PNG", "Copper", "Migrator", "Vanilla", "Cherry"}
    )
    public static int customSkinCapeMode = 1;

    @Button(
            name = "Upload Cape",
            description = "Pick a local 64x32 or HD cape .png texture from your computer.",
            text = "Choose PNG",
            category = "Skins",
            subcategory = "Cape Model",
            size = 1
    )
    public void pickCustomCapeFileBtn() {
        RTConfigSkinManager.INSTANCE.pickLocalCapeFile();
    }

    @Dropdown(
            name = "Arm Model",
            description = "Select Classic (Steve 4px), Slim (Alex 3px), or Auto-detect from the skin texture.",
            category = "Skins",
            subcategory = "Cape Model",
            options = {"Auto", "Classic", "Slim"}
    )
    public static int customSkinArmModel = 0;

    @Dropdown(
            name = "Scope",
            description = "Apply your selected skin only to yourself or across all visible players.",
            category = "Skins",
            subcategory = "Cape Model",
            options = {"Self Only", "All Players"}
    )
    public static int customSkinScope = 0;

    @Button(
            name = "Reset Skin",
            description = "Remove active skin overrides and restore the default account skin.",
            text = "Reset Skin",
            category = "Skins",
            subcategory = "Cape Model",
            size = 2
    )
    public void clearCustomSkinBtn() {
        RTConfigSkinManager.INSTANCE.clearCustomSkin(true);
    }

    public static String customSkinFilePath = "";
    public static String customSkinCapePath = "";

    public RTConfigVisualsConfig() {
        super(new Mod("Visuals", ModType.PVP, SVGs.APERTURE_FILL.filePath), "rtconfig_visuals.json");
        initialize();

        addDependency("crosshairGridSizeMode", "customCrosshairEnabled");
        addDependency("crosshairAnimFramesMode", "customCrosshairEnabled");
        addDependency("crosshairAnimFps", () -> customCrosshairEnabled && crosshairAnimFramesMode > 0);
        addDependency("crosshairVanillaInvert", "customCrosshairEnabled");
        addDependency("crosshairColor", () -> customCrosshairEnabled && !crosshairVanillaInvert);
        addDependency("crosshairOutline", () -> customCrosshairEnabled && !crosshairVanillaInvert);
        addDependency("crosshairPixelScale", "customCrosshairEnabled");
        addDependency("crosshairDynamicSpread", "customCrosshairEnabled");

        addDependency("hitColor", "customHitColorEnabled");
        addDependency("hitColorIncludeSelf", "customHitColorEnabled");

        addDependency("timePreset", "timeChangerEnabled");
        addDependency("customWorldTime", () -> timeChangerEnabled && timePreset == 0);
        addDependency("customWeather", "weatherChangerEnabled");

        addDependency("zoomKeyBind", "zoomEnabled");
        addDependency("zoomTargetFov", "zoomEnabled");
        addDependency("zoomSmoothSpeed", "zoomEnabled");
        addDependency("zoomEasingMode", "zoomEnabled");
        addDependency("zoomScrollEnabled", "zoomEnabled");
        addDependency("zoomMinFov", () -> zoomEnabled && zoomScrollEnabled);
        addDependency("zoomMaxFov", () -> zoomEnabled && zoomScrollEnabled);
        addDependency("motionBlurStrength", "motionBlurEnabled");

        addDependency("freeLookKeyBind", "freeLookEnabled");
        addDependency("freeLookMode", "freeLookEnabled");
        addDependency("freeLookInvertPitch", "freeLookEnabled");

        addDependency("blockOverlayStyle", "blockOverlayEnabled");
        addDependency("blockOverlayColor", "blockOverlayEnabled");
        addDependency("blockOverlayColor2", () -> blockOverlayEnabled && (blockOverlayStyle == 1 || blockOverlayStyle == 4));
        addDependency("blockOverlayAnimSpeed", () -> blockOverlayEnabled && (blockOverlayStyle == 1 || blockOverlayStyle == 2 || blockOverlayStyle == 4));
        addDependency("blockOverlayWidth", "blockOverlayEnabled");
        addDependency("blockOverlayFill", "blockOverlayEnabled");
        addDependency("blockOverlayFillColor", () -> blockOverlayEnabled && blockOverlayFill);
        addDependency("blockOverlayPatternEnabled", "blockOverlayEnabled");
        addDependency("openBlockPatternEditor", () -> blockOverlayEnabled && blockOverlayPatternEnabled);
        addDependency("blockOverlayPatternColor", () -> blockOverlayEnabled && blockOverlayPatternEnabled);
        addDependency("blockOverlayPatternAlpha", () -> blockOverlayEnabled && blockOverlayPatternEnabled);
        addDependency("blockOverlayPatternBlinkSpeed", () -> blockOverlayEnabled && blockOverlayPatternEnabled);

        addDependency("entityOverlayRange", "entityOverlayEnabled");
        addDependency("entityOverlayFilter", "entityOverlayEnabled");
        addDependency("entityOverlayShape", "entityOverlayEnabled");
        addDependency("entityOverlayStyle", "entityOverlayEnabled");
        addDependency("entityOverlayColor", "entityOverlayEnabled");
        addDependency("entityOverlayColor2", () -> entityOverlayEnabled && (entityOverlayStyle == 1 || entityOverlayStyle == 4));
        addDependency("entityOverlayWidth", "entityOverlayEnabled");
        addDependency("entityOverlayFill", "entityOverlayEnabled");
        addDependency("entityOverlayFillColor", () -> entityOverlayEnabled && entityOverlayFill);

        addDependency("killEffectType", "killEffectsEnabled");
        addDependency("killEffectColor", "killEffectsEnabled");
        addDependency("killEffectDuration", "killEffectsEnabled");

        addDependency("inventoryStylePreset", "inventoryStyleEnabled");
        addDependency("inventorySlotStyle", () -> inventoryStyleEnabled && inventoryStylePreset != 6);
        addDependency("inventoryScope", () -> inventoryStyleEnabled || inventoryBrandHeader);
        addDependency("inventoryOpacity", () -> inventoryStyleEnabled && inventoryStylePreset != 6);
        addDependency("inventoryCornerRadius", () -> inventoryStyleEnabled && inventoryStylePreset != 6);
        addDependency("inventoryCustomTintEnabled", "inventoryStyleEnabled");
        addDependency("inventoryTintColor", () -> inventoryStyleEnabled && inventoryCustomTintEnabled);
        addDependency("inventoryDarkenBackground", "inventoryStyleEnabled");
        addDependency("inventoryBackgroundDim", () -> inventoryStyleEnabled && inventoryDarkenBackground);
        addDependency("inventoryStyleContainerText", () -> inventoryStyleEnabled && inventoryStylePreset != 6);
        addDependency("inventorySlotHoverPreset", "inventoryStyleEnabled");
        addDependency("inventorySlotHoverFollowTheme", () -> inventoryStyleEnabled && inventorySlotHoverPreset != 0 && inventorySlotHoverPreset != 6);
        addDependency("inventorySlotHoverColor", () -> inventoryStyleEnabled && !inventorySlotHoverFollowTheme && inventorySlotHoverPreset != 0 && inventorySlotHoverPreset != 6);
        addDependency("inventoryHeaderStyle", "inventoryBrandHeader");
        addDependency("pickInventoryBackground", () -> inventoryStyleEnabled && inventoryStylePreset != 6);
        addDependency("clearInventoryBackground", () -> inventoryStyleEnabled && inventoryStylePreset != 6);
        addDependency("inventoryCustomBgOpacity", () -> inventoryStyleEnabled && inventoryStylePreset != 6);
        addDependency("inventoryParticlesEnabled", "inventoryStyleEnabled");
        addDependency("inventoryParticleStyle", () -> inventoryStyleEnabled && inventoryParticlesEnabled);

        addDependency("hotbarBgOpacity", () -> hotbarStyle > 0 && hotbarStyle != 6);
        addDependency("hotbarCornerRadius", () -> hotbarStyle > 0);
        addDependency("hotbarSlotGlow", () -> hotbarStyle > 0);

        addDependency("viewmodelHandX", "viewmodelEnabled");
        addDependency("viewmodelHandY", "viewmodelEnabled");
        addDependency("viewmodelHandZ", "viewmodelEnabled");
        addDependency("viewmodelScale", "viewmodelEnabled");
        addDependency("viewmodelRotX", "viewmodelEnabled");
        addDependency("viewmodelRotY", "viewmodelEnabled");
        addDependency("viewmodelRotZ", "viewmodelEnabled");
        addDependency("viewmodelSwingSpeed", "viewmodelEnabled");

        addDependency("chunkAnimMode", "chunkAnimatorEnabled");
        addDependency("chunkAnimEasing", "chunkAnimatorEnabled");
        addDependency("chunkAnimDurationMs", "chunkAnimatorEnabled");
        addDependency("chunkAnimOffsetBlocks", "chunkAnimatorEnabled");

        addDependency("customSkinSource", "customSkinEnabled");
        addDependency("customSkinUsername", "customSkinEnabled");
        addDependency("applyUsernameSkinBtn", "customSkinEnabled");
        addDependency("pickCustomSkinFileBtn", "customSkinEnabled");
        addDependency("customSkinArmModel", "customSkinEnabled");
        addDependency("customSkinScope", "customSkinEnabled");
        addDependency("customSkinCapeMode", "customSkinCapeEnabled");
        addDependency("pickCustomCapeFileBtn", () -> customSkinCapeEnabled && customSkinCapeMode == 3);

        INSTANCE = this;
    }

    public static int getActiveCrosshairSize() {
        switch (crosshairGridSizeMode) {
            case 1:
                return 30;
            case 2:
                return 60;
            case 3:
                return 120;
            case 0:
            default:
                return 15;
        }
    }

    public static int crosshairModeForSize(int size) {
        if (size >= 120) return 3;
        if (size >= 60) return 2;
        if (size >= 30) return 1;
        return 0;
    }

    public static int getActiveCrosshairFrameCount() {
        switch (crosshairAnimFramesMode) {
            case 1:
                return 8;
            case 2:
                return 16;
            case 0:
            default:
                return 1;
        }
    }

    public static String getSanitizedCrosshairGrid() {
        return getCrosshairFrameGrid(0);
    }

    public static String getCrosshairFrameGrid(int frameIdx) {
        int size = getActiveCrosshairSize();
        int[][] px = getCrosshairFramePixels(frameIdx);
        StringBuilder sb = new StringBuilder(size * size);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                sb.append(px[y][x] != 0 ? '1' : '0');
            }
        }
        return sb.toString();
    }

    public static int[][] getCrosshairFramePixels(int frameIdx) {
        int size = getActiveCrosshairSize();
        int expected = size * size;
        String serialized = customCrosshairFramesSerialized;
        if (serialized != null && serialized.startsWith("RTXC2:")) {
            String rest = serialized.substring(6);
            String[] parts = rest.split("\\|", -1);
            if (parts.length >= 2) {
                int storedSize = 15;
                try {
                    storedSize = Math.max(15, Integer.parseInt(parts[0].trim()));
                } catch (Throwable ignored) {
                }
                int fCount = parts.length - 1;
                int idx = Math.max(0, Math.min(fCount - 1, frameIdx));
                int[][] decoded = decodeRleFrame(parts[idx + 1], storedSize);
                if (decoded != null) {
                    return storedSize == size ? decoded : adaptPixelGrid(decoded, storedSize, size);
                }
            }
        }

        if (serialized != null && !serialized.isEmpty() && !serialized.startsWith("RTXC2:")) {
            String[] parts = serialized.split("\\|", -1);
            if (parts.length > 0) {
                int idx = Math.max(0, Math.min(parts.length - 1, frameIdx));
                String candidate = parts[idx];
                if (candidate != null && !candidate.isEmpty()) {
                    int side = (int) Math.round(Math.sqrt(candidate.length()));
                    if (side * side == candidate.length() && side >= 15) {
                        int[][] binary = binaryStringToPixels(candidate, side);
                        return side == size ? binary : adaptPixelGrid(binary, side, size);
                    }
                }
            }
        }

        String legacy = customCrosshairGrid;
        if (legacy != null && legacy.length() == expected) {
            return binaryStringToPixels(legacy, size);
        }
        if (legacy != null && !legacy.isEmpty()) {
            int side = (int) Math.round(Math.sqrt(legacy.length()));
            if (side * side == legacy.length() && side >= 15) {
                return adaptPixelGrid(binaryStringToPixels(legacy, side), side, size);
            }
        }
        return binaryStringToPixels(buildVanillaCrosshairGrid(size), size);
    }

    public static void saveCrosshairPixelFrames(int[][][] frames, int gridSize, int frameCount) {
        if (frames == null || frameCount <= 0 || gridSize <= 0) return;
        StringBuilder sb = new StringBuilder();
        sb.append("RTXC2:").append(gridSize);
        for (int f = 0; f < frameCount; f++) {
            sb.append('|');
            encodeRleFrame(sb, frames[f], gridSize);
        }
        customCrosshairFramesSerialized = sb.toString();

        StringBuilder bin0 = new StringBuilder(gridSize * gridSize);
        for (int y = 0; y < gridSize; y++) {
            for (int x = 0; x < gridSize; x++) {
                bin0.append(frames[0][y][x] != 0 ? '1' : '0');
            }
        }
        customCrosshairGrid = bin0.toString();
    }

    public static void saveCrosshairFrames(String[] frames) {
        if (frames == null || frames.length == 0) return;
        customCrosshairGrid = frames[0];
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < frames.length; i++) {
            if (i > 0) sb.append('|');
            sb.append(frames[i] == null ? "" : frames[i]);
        }
        customCrosshairFramesSerialized = sb.toString();
    }

    public static void encodeRleFrame(StringBuilder sb, int[][] grid, int size) {
        int total = size * size;
        int prevVal = grid[0][0];
        int run = 1;
        boolean first = true;
        for (int i = 1; i < total; i++) {
            int val = grid[i / size][i % size];
            if (val == prevVal) {
                run++;
            } else {
                if (!first) sb.append(',');
                appendRleToken(sb, prevVal, run);
                first = false;
                prevVal = val;
                run = 1;
            }
        }
        if (!first) sb.append(',');
        appendRleToken(sb, prevVal, run);
    }

    private static void appendRleToken(StringBuilder sb, int val, int run) {
        if (val == 0) {
            sb.append('0');
        } else if (val == CROSSHAIR_PIXEL_DEFAULT) {
            sb.append('1');
        } else {
            sb.append(Integer.toHexString(val));
        }
        if (run > 1) {
            sb.append('*').append(run);
        }
    }

    public static int[][] decodeRleFrame(String data, int size) {
        if (data == null || data.isEmpty() || size <= 0 || size > 256) return null;
        int[][] out = new int[size][size];
        int total = size * size;
        int idx = 0;
        String[] tokens = data.split(",", -1);
        for (int t = 0; t < tokens.length && idx < total; t++) {
            String tok = tokens[t].trim();
            if (tok.isEmpty()) continue;
            int star = tok.indexOf('*');
            String valStr = star >= 0 ? tok.substring(0, star) : tok;
            int count = 1;
            if (star >= 0) {
                try {
                    count = Math.max(1, Integer.parseInt(tok.substring(star + 1)));
                } catch (Throwable ignored) {
                }
            }
            int val;
            if ("0".equals(valStr)) {
                val = 0;
            } else if ("1".equals(valStr)) {
                val = CROSSHAIR_PIXEL_DEFAULT;
            } else {
                try {
                    val = (int) Long.parseLong(valStr, 16);
                } catch (Throwable ignored) {
                    val = 0;
                }
            }
            for (int r = 0; r < count && idx < total; r++) {
                out[idx / size][idx % size] = val;
                idx++;
            }
        }
        return out;
    }

    private static int[][] binaryStringToPixels(String src, int size) {
        int[][] out = new int[size][size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int i = y * size + x;
                out[y][x] = (i < src.length() && src.charAt(i) == '1') ? CROSSHAIR_PIXEL_DEFAULT : 0;
            }
        }
        return out;
    }

    public static int[][] adaptPixelGrid(int[][] src, int srcSize, int dstSize) {
        int[][] out = new int[dstSize][dstSize];
        if (src == null || srcSize <= 0) return out;
        if (dstSize >= srcSize) {
            int offset = (dstSize - srcSize) / 2;
            for (int y = 0; y < srcSize; y++) {
                for (int x = 0; x < srcSize; x++) {
                    int nx = x + offset;
                    int ny = y + offset;
                    if (nx >= 0 && nx < dstSize && ny >= 0 && ny < dstSize) {
                        out[ny][nx] = src[y][x];
                    }
                }
            }
        } else {
            for (int y = 0; y < dstSize; y++) {
                int sy = Math.min(srcSize - 1, (y * srcSize) / dstSize);
                for (int x = 0; x < dstSize; x++) {
                    int sx = Math.min(srcSize - 1, (x * srcSize) / dstSize);
                    out[y][x] = src[sy][sx];
                }
            }
        }
        return out;
    }

    public static String centerExpandGrid(String src, int srcSize, int dstSize) {
        if (src == null || src.length() != srcSize * srcSize) {
            return buildVanillaCrosshairGrid(dstSize);
        }
        char[] out = new char[dstSize * dstSize];
        for (int i = 0; i < out.length; i++) out[i] = '0';
        int offset = (dstSize - srcSize) / 2;
        for (int y = 0; y < srcSize; y++) {
            for (int x = 0; x < srcSize; x++) {
                int dx = x + offset;
                int dy = y + offset;
                if (dx >= 0 && dx < dstSize && dy >= 0 && dy < dstSize) {
                    out[dy * dstSize + dx] = src.charAt(y * srcSize + x);
                }
            }
        }
        return new String(out);
    }

    public static String buildVanillaCrosshairGrid(int size) {
        StringBuilder sb = new StringBuilder(size * size);
        int center = (size - 1) / 2;
        int arm = Math.max(3, size / 4);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean hBar = (y == center && x >= center - arm && x <= center + arm);
                boolean vBar = (x == center && y >= center - arm && y <= center + arm);
                sb.append((hBar || vBar) ? '1' : '0');
            }
        }
        return sb.toString();
    }

    public static String getSanitizedBlockPatternGrid() {
        int expected = BLOCK_PATTERN_GRID_SIZE * BLOCK_PATTERN_GRID_SIZE;
        String grid = blockOverlayPatternGrid;
        if (grid == null || grid.length() != expected) {
            return DEFAULT_BLOCK_PATTERN_GRID;
        }
        return grid;
    }

    public static String buildDefaultBlockPatternGrid() {
        StringBuilder sb = new StringBuilder(256);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean corner = ((x <= 3 || x >= 12) && (y == 1 || y == 14))
                        || ((y <= 3 || y >= 12) && (x == 1 || x == 14));
                boolean diamond = (Math.abs(x - 7) + Math.abs(y - 7) == 4)
                        || (x >= 7 && x <= 8 && y >= 7 && y <= 8);
                sb.append((corner || diamond) ? '1' : '0');
            }
        }
        return sb.toString();
    }

    public static long getEffectiveWorldTime() {
        switch (timePreset) {
            case 1:
                return 0L;
            case 2:
                return 6000L;
            case 3:
                return 12500L;
            case 4:
                return 18000L;
            case 0:
            default:
                return Math.max(0L, customWorldTime);
        }
    }

    public static RTConfigVisualsConfig getInstance() {
        return INSTANCE == null ? (INSTANCE = new RTConfigVisualsConfig()) : INSTANCE;
    }
}
