package cc.polyfrost.oneconfig.internal.gui;

/**
 * Duck interface implemented by GuiNewChatMixin so GuiChatMixin can resolve
 * clean chat messages on double-click without casting to a @Mixin class.
 */
public interface IRtChatAccess {
    String rtconfig$getCleanMessageAtGuiPos(int mouseX, int mouseY);
}
