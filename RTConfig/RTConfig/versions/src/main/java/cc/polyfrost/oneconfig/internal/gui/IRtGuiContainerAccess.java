package cc.polyfrost.oneconfig.internal.gui;

import net.minecraft.inventory.Container;

public interface IRtGuiContainerAccess {
    int rtconfig$getGuiLeft();

    void rtconfig$setGuiLeft(int guiLeft);

    int rtconfig$getGuiTop();

    int rtconfig$getXSize();

    int rtconfig$getYSize();

    Container rtconfig$getInventorySlots();
}
