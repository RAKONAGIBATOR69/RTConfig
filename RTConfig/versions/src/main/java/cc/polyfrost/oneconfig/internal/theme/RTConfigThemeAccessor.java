package cc.polyfrost.oneconfig.internal.theme;

import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;

public final class RTConfigThemeAccessor {
    private RTConfigThemeAccessor() {
    }

    public static int surface() {
        return RTConfigTheme.bgCard();
    }

    public static int border() {
        return RTConfigTheme.controlBorder();
    }
}
