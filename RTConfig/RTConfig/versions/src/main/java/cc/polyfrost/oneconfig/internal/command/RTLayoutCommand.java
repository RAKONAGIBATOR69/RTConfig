package cc.polyfrost.oneconfig.internal.command;

import cc.polyfrost.oneconfig.internal.gui.RTConfigLayoutGui;
import cc.polyfrost.oneconfig.utils.commands.annotations.Command;
import cc.polyfrost.oneconfig.utils.commands.annotations.Main;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import net.minecraft.client.Minecraft;

/**
 * Opens the interactive RTConfig layout editor for vanilla UI elements.
 */
@Command(value = "rtlayout", aliases = {"layouteditor"}, description = "Opens the RTConfig vanilla HUD layout editor")
public class RTLayoutCommand {

    @Main(description = "Open interactive layout editor for Chat, Tab, F3, Scoreboard, BossBar, and Hotbar")
    private void main() {
        GuiUtils.displayScreen(new RTConfigLayoutGui(Minecraft.getMinecraft().currentScreen));
    }
}
