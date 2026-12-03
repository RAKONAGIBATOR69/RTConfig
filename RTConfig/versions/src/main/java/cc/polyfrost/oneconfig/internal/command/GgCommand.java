package cc.polyfrost.oneconfig.internal.command;

import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.libs.universal.UChat;
import cc.polyfrost.oneconfig.utils.commands.annotations.Command;
import cc.polyfrost.oneconfig.utils.commands.annotations.Main;

/**
 * Quick /gg shortcut using the configured Auto-GG message.
 */
@Command(value = "gg", description = "Sends your configured RTConfig GG message")
public class GgCommand {

    @Main(description = "Send GG message to chat")
    private void main() {
        String msg = RTConfigTweaksConfig.autoGgMessage;
        if (msg == null || msg.trim().isEmpty()) {
            msg = "gg";
        }
        UChat.say(msg.trim());
    }
}
