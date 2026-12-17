package cc.polyfrost.oneconfig.internal.gui;

/**
 * Implemented via Mixin on GuiMultiplayer and GuiSelectWorld to support
 * starring entries and instantly resorting favorited servers/worlds to the top.
 */
public interface IRtFavoriteSortableScreen {
    void rtconfig$resortFavorites(String focusKey);

    String rtconfig$getEntryFavoriteKey(int index);

    default void rtconfig$moveEntry(int index, int delta) {
    }

    default int rtconfig$getEntryCount() {
        return 0;
    }
}
