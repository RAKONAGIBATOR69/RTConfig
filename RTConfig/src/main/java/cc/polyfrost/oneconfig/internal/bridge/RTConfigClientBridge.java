package cc.polyfrost.oneconfig.internal.bridge;

import java.util.Collections;
import java.util.List;

/**
 * Pure-Java client bridge connecting platform-agnostic NanoVG UI pages/cards in /src/
 * to Forge / Minecraft 1.8.9 runtime services implemented in /versions/.
 */
public interface RTConfigClientBridge {
    final class Holder {
        private static volatile RTConfigClientBridge instance;

        public static RTConfigClientBridge get() {
            return instance;
        }

        public static void set(RTConfigClientBridge bridge) {
            instance = bridge;
        }
    }

    static RTConfigClientBridge get() {
        return Holder.get();
    }

    final class ShaderPackEntry {
        public final String id;
        public final String name;
        public final boolean active;
        public final boolean favorite;
        public final boolean directory;
        public final long sizeBytes;

        public ShaderPackEntry(String id, String name, boolean active, boolean favorite, boolean directory, long sizeBytes) {
            this.id = id;
            this.name = name;
            this.active = active;
            this.favorite = favorite;
            this.directory = directory;
            this.sizeBytes = sizeBytes;
        }
    }

    final class ResourcePackEntry {
        public final String id;
        public final String name;
        public final String description;
        public final boolean active;
        public final boolean favorite;

        public ResourcePackEntry(String id, String name, String description, boolean active, boolean favorite) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.active = active;
            this.favorite = favorite;
        }
    }

    final class RemotePackResult {
        public final String id;
        public final String title;
        public final String summary;
        public final String author;
        public final String source; // "modrinth" or "minecraft-inside"
        public final String projectType; // "shader" or "resourcepack"
        public final String pageUrl;
        public final String directDownloadUrl;
        public final long downloads;
        public final String iconUrl;
        public final String galleryUrl;
        public final String versions;

        public RemotePackResult(String id, String title, String summary, String author, String source,
                                String projectType, String pageUrl, String directDownloadUrl, long downloads) {
            this(id, title, summary, author, source, projectType, pageUrl, directDownloadUrl, downloads, "", "", "");
        }

        public RemotePackResult(String id, String title, String summary, String author, String source,
                                String projectType, String pageUrl, String directDownloadUrl, long downloads,
                                String iconUrl, String galleryUrl, String versions) {
            this.id = id;
            this.title = title;
            this.summary = summary;
            this.author = author;
            this.source = source;
            this.projectType = projectType;
            this.pageUrl = pageUrl;
            this.directDownloadUrl = directDownloadUrl;
            this.downloads = downloads;
            this.iconUrl = iconUrl == null ? "" : iconUrl;
            this.galleryUrl = galleryUrl == null ? "" : galleryUrl;
            this.versions = versions == null ? "" : versions;
        }
    }

    final class PackDetails {
        public final String fullDescription;
        public final String iconUrl;
        public final String galleryUrl;
        public final String versions;

        public PackDetails(String fullDescription, String iconUrl, String galleryUrl, String versions) {
            this.fullDescription = fullDescription == null ? "" : fullDescription;
            this.iconUrl = iconUrl == null ? "" : iconUrl;
            this.galleryUrl = galleryUrl == null ? "" : galleryUrl;
            this.versions = versions == null ? "" : versions;
        }
    }

    final class DownloadResult {
        public final boolean success;
        public final String message;
        public final String savedFileName;

        public DownloadResult(boolean success, String message, String savedFileName) {
            this.success = success;
            this.message = message;
            this.savedFileName = savedFileName;
        }
    }

    // ---- Shaders ----
    default boolean isOptiFineShadersAvailable() {
        return false;
    }

    default String getActiveShaderName() {
        return "";
    }

    default List<ShaderPackEntry> getShaderPacks() {
        return Collections.emptyList();
    }

    default boolean toggleShaderPack(String id) {
        return false;
    }

    default boolean disableShaders() {
        return false;
    }

    default boolean toggleFavoriteShader(String id) {
        return false;
    }

    default void refreshShaderPacks() {
    }

    default void openShadersFolder() {
    }

    // ---- Resource Packs ----
    default List<ResourcePackEntry> getResourcePacks() {
        return Collections.emptyList();
    }

    default boolean toggleResourcePack(String id) {
        return false;
    }

    default boolean moveResourcePackUp(String id) {
        return false;
    }

    default boolean moveResourcePackDown(String id) {
        return false;
    }

    default boolean toggleFavoriteResourcePack(String id) {
        return false;
    }

    default void applyResourcePacks() {
    }

    default void refreshResourcePacks() {
    }

    default void openResourcePacksFolder() {
    }

    // ---- Online Pack Downloader (Modrinth & Minecraft-Inside) ----
    default List<RemotePackResult> searchOnlinePacks(String query, String projectType, String source) {
        return Collections.emptyList();
    }

    default PackDetails fetchOnlinePackDetails(RemotePackResult result) {
        return new PackDetails(result != null ? result.summary : "", result != null ? result.iconUrl : "", result != null ? result.galleryUrl : "", result != null ? result.versions : "");
    }

    default String getCachedRemoteImagePath(String url) {
        return null;
    }

    default String getInstalledPackIconPath(String id, boolean isShader) {
        return null;
    }

    default void openUrl(String url) {
    }

    default DownloadResult downloadOnlinePack(RemotePackResult result) {
        return new DownloadResult(false, "Bridge unavailable", null);
    }

    default DownloadResult downloadDirectPackUrl(String url, String fileNameHint, String projectType) {
        return new DownloadResult(false, "Bridge unavailable", null);
    }

    // ---- Custom Mod Icons, Backgrounds & Studios ----
    default String pickFile(String title, String[] extensions) {
        return null;
    }

    default void pickFileAsync(String title, String[] extensions, java.util.function.Consumer<String> callback) {
        if (callback != null) {
            callback.accept(pickFile(title, extensions));
        }
    }

    default String getCustomModIconPath(String modName) {
        return null;
    }

    default void clearCustomModIcon(String modName) {
    }

    default void openModIconEditor(String modName) {
    }

    default void openCrosshairEditor() {
    }

    default void openAnimationEditor(int mode) {
    }

    default void openLayoutEditor() {
    }

    default void openBlockPatternEditor() {
    }

    default void openMacroEditor() {
    }

    default void openCursorEditor() {
    }

    default void openMainMenuEditor() {
    }

    default void openScreenshotGallery() {
    }

    default void openMinigameArcade() {
    }

    default void openSkinMenu() {
    }

    default void copyHudStyleFromFps() {
    }

    default void applyHudThemeToAll(int themeIndex) {
    }

    default boolean openHudSettingsPage(cc.polyfrost.oneconfig.hud.Hud hud) {
        return false;
    }

    final class ClientModuleEntry {
        public final String id;
        public final String section; // "HUD", "VISUAL", "MISC"
        public final String name;
        public final String description;
        public final String svgPath;
        public final String modIconGroup;
        public final boolean enabled;
        public final boolean canToggle;
        public final int bindCode;
        public final boolean bindIsAction;
        public final String studioActionId;

        public ClientModuleEntry(
                String id,
                String section,
                String name,
                String description,
                String svgPath,
                String modIconGroup,
                boolean enabled,
                boolean canToggle,
                int bindCode,
                boolean bindIsAction,
                String studioActionId
        ) {
            this.id = id;
            this.section = section;
            this.name = name;
            this.description = description;
            this.svgPath = svgPath;
            this.modIconGroup = modIconGroup;
            this.enabled = enabled;
            this.canToggle = canToggle;
            this.bindCode = bindCode;
            this.bindIsAction = bindIsAction;
            this.studioActionId = studioActionId;
        }
    }

    final class CrosshairPreviewData {
        public final int gridSize;
        public final int frameCount;
        public final int activeFrame;
        public final String grid;
        public final boolean invert;
        public final int colorRgb;
        public final boolean outline;
        public final float scale;
        public final boolean spread;
        public final int[] pixels;

        public CrosshairPreviewData(int gridSize, int frameCount, int activeFrame, String grid,
                                    boolean invert, int colorRgb, boolean outline, float scale, boolean spread) {
            this(gridSize, frameCount, activeFrame, grid, invert, colorRgb, outline, scale, spread, null);
        }

        public CrosshairPreviewData(int gridSize, int frameCount, int activeFrame, String grid,
                                    boolean invert, int colorRgb, boolean outline, float scale, boolean spread, int[] pixels) {
            this.gridSize = gridSize;
            this.frameCount = frameCount;
            this.activeFrame = activeFrame;
            this.grid = grid == null ? "" : grid;
            this.invert = invert;
            this.colorRgb = colorRgb;
            this.outline = outline;
            this.scale = scale;
            this.spread = spread;
            this.pixels = pixels;
        }
    }

    final class MotionBlurPreviewData {
        public final boolean enabled;
        public final float strength;

        public MotionBlurPreviewData(boolean enabled, float strength) {
            this.enabled = enabled;
            this.strength = strength;
        }
    }

    final class PotionPreviewData {
        public final boolean enabled;
        public final int indicatorStyle;
        public final int textFormat;
        public final String customBadgeText;
        public final String customImagePath;
        public final boolean showDuration;
        public final boolean showDurationBar;
        public final boolean showDurationPill;
        public final boolean blinkExpiring;
        public final boolean compactMode;
        public final int textColorRgb;

        public PotionPreviewData(boolean enabled, int indicatorStyle, int textFormat, String customBadgeText,
                                 String customImagePath, boolean showDuration, boolean showDurationBar,
                                 boolean showDurationPill, boolean blinkExpiring, boolean compactMode, int textColorRgb) {
            this.enabled = enabled;
            this.indicatorStyle = indicatorStyle;
            this.textFormat = textFormat;
            this.customBadgeText = customBadgeText == null ? "" : customBadgeText;
            this.customImagePath = customImagePath == null ? "" : customImagePath;
            this.showDuration = showDuration;
            this.showDurationBar = showDurationBar;
            this.showDurationPill = showDurationPill;
            this.blinkExpiring = blinkExpiring;
            this.compactMode = compactMode;
            this.textColorRgb = textColorRgb;
        }
    }

    default void showToast(String title, String message) {
    }

    // ---- Badlion-Style Grouped Modules (HUD / Visual / Misc) ----
    default List<ClientModuleEntry> getClientModules(String section) {
        return Collections.emptyList();
    }

    default boolean isClientModuleEnabled(String id) {
        return false;
    }

    default boolean toggleClientModule(String id) {
        return false;
    }

    default int getClientModuleBindCode(String id) {
        return 0;
    }

    default void setClientModuleBindCode(String id, int keyCode) {
    }

    default boolean isClientModuleFavorite(String id) {
        return false;
    }

    default boolean toggleClientModuleFavorite(String id) {
        return false;
    }

    default boolean matchesClientModuleSearch(String id, String query) {
        return false;
    }

    default boolean matchesClientModuleInnerOption(String id, String query) {
        return false;
    }

    default void resetClientModuleDefaults(String id) {
    }

    default CrosshairPreviewData getCrosshairPreviewData() {
        return null;
    }

    default MotionBlurPreviewData getMotionBlurPreviewData() {
        return null;
    }

    default PotionPreviewData getPotionPreviewData() {
        return null;
    }

    default String formatKeyCode(int keyCode) {
        if (keyCode == 0) return "NONE";
        if (keyCode < 0) return "MOUSE " + (keyCode + 100);
        return "KEY " + keyCode;
    }

    default cc.polyfrost.oneconfig.config.elements.OptionPage openClientModulePage(String id) {
        return null;
    }

    default cc.polyfrost.oneconfig.config.elements.OptionPage getChatTabPage() {
        return null;
    }

    default void runClientModuleStudio(String studioActionId) {
    }

    // ---- UI Sound Feedback, HUD Safe Zone, Account Switcher & Last Server ----
    default void playUiSound(float pitch) {
    }

    default int getHudSafeZoneMargin() {
        return 0;
    }

    default boolean isHudSafeZoneEnabled() {
        return getHudSafeZoneMargin() > 0;
    }

    default boolean toggleHudSafeZoneEnabled() {
        return isHudSafeZoneEnabled();
    }

    default void openAccountSwitcher() {
    }

    default void connectLastServer() {
    }

    default String getLastServerDisplay() {
        return "";
    }

    default String getActiveAccountName() {
        return "";
    }

    default boolean isHudHidden() {
        return false;
    }

    default void renderOutOfWorldBackdrop() {
    }

    default void renderUiParticles(long vg, float width, float height, float alphaScale, int styleOverride, int maxParticles, float speedScale) {
    }
}
