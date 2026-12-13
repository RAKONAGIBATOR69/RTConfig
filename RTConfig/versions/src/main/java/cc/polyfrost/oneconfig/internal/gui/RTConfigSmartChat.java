package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.internal.theme.RTConfigThemeAccessor;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.network.play.client.C14PacketTabComplete;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.lang.reflect.Field;
import java.util.*;

/**
 * Modern Terminal-Style Smart Chat Autocomplete & Inline Ghost Completion for RTConfig (1.8.9).
 */
public final class RTConfigSmartChat {
    public static final RTConfigSmartChat INSTANCE = new RTConfigSmartChat();

    private static final List<String> SUGGESTIONS = new ArrayList<>();
    private static int selectedIndex = 0;
    private static int scrollOffset = 0;
    private static String lastTypedInput = null;
    private static long lastServerTabRequestMs = 0L;
    private static boolean serverTabActive = false;
    private static boolean dismissedForCurrentText = false;

    private RTConfigSmartChat() {
    }

    public static void reset() {
        SUGGESTIONS.clear();
        selectedIndex = 0;
        scrollOffset = 0;
        lastTypedInput = null;
        serverTabActive = false;
        dismissedForCurrentText = false;
    }

    public static void onChatOpen() {
        reset();
    }

    public static boolean isActive() {
        return !SUGGESTIONS.isEmpty() && !dismissedForCurrentText;
    }

    public static void onAutocompleteResponse(String[] responses) {
        if (responses != null && serverTabActive) {
            for (String r : responses) {
                if (r != null && !r.isEmpty() && !SUGGESTIONS.contains(r)) {
                    SUGGESTIONS.add(r);
                }
            }
            if (selectedIndex >= SUGGESTIONS.size()) {
                selectedIndex = Math.max(0, SUGGESTIONS.size() - 1);
            }
        }
    }

    public static void updateSuggestions(String text) {
        if (text == null || text.isEmpty()) {
            reset();
            return;
        }
        if (!Objects.equals(text, lastTypedInput)) {
            lastTypedInput = text;
            dismissedForCurrentText = false;
            updateCandidates(text);
        }
    }

    private static void updateCandidates(String text) {
        SUGGESTIONS.clear();
        selectedIndex = 0;
        scrollOffset = 0;

        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.smartChatEnabled) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;

        String lower = text.toLowerCase(Locale.ENGLISH);
        int maxHints = RTConfigInterfaceConfig.smartChatMaxSuggestions;

        if (text.startsWith("/")) {
            // Command suggestions (Forge client commands + OneConfig commands + common commands)
            List<String> cmds = new ArrayList<>();
            cmds.add("/help");
            cmds.add("/rtconfig");
            cmds.add("/reload");
            cmds.add("/clear");
            cmds.add("/ping");
            try {
                if (net.minecraftforge.client.ClientCommandHandler.instance != null &&
                        net.minecraftforge.client.ClientCommandHandler.instance.getCommands() != null) {
                    for (String name : net.minecraftforge.client.ClientCommandHandler.instance.getCommands().keySet()) {
                        if (name != null) {
                            String c = "/" + name.toLowerCase(Locale.ENGLISH);
                            if (!cmds.contains(c)) cmds.add(c);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }

            for (String c : cmds) {
                if (c.startsWith(lower) && !c.equalsIgnoreCase(lower)) {
                    SUGGESTIONS.add(c);
                    if (SUGGESTIONS.size() >= maxHints) break;
                }
            }

            // Trigger throttled silent C14PacketTabComplete for server-side commands
            if (RTConfigInterfaceConfig.smartChatServerSync && mc.getNetHandler() != null) {
                long now = System.currentTimeMillis();
                if (now - lastServerTabRequestMs > 180L) {
                    lastServerTabRequestMs = now;
                    serverTabActive = true;
                    try {
                        mc.getNetHandler().addToSendQueue(new C14PacketTabComplete(text));
                    } catch (Throwable ignored) {
                    }
                }
            }
        } else if (text.startsWith("@") || (!text.contains(" ") && text.length() >= 2)) {
            // Player nickname suggestions
            NetHandlerPlayClient net = mc.getNetHandler();
            if (net != null && net.getPlayerInfoMap() != null) {
                boolean prefixAt = text.startsWith("@");
                String query = prefixAt ? text.substring(1).toLowerCase(Locale.ENGLISH) : lower;
                List<String> players = new ArrayList<>();
                for (NetworkPlayerInfo info : net.getPlayerInfoMap()) {
                    if (info != null && info.getGameProfile() != null) {
                        String name = info.getGameProfile().getName();
                        if (name != null && !name.isEmpty()) {
                            players.add(prefixAt ? "@" + name : name);
                        }
                    }
                }
                for (String p : players) {
                    String pLower = p.toLowerCase(Locale.ENGLISH);
                    if (pLower.startsWith(query) && !p.equalsIgnoreCase(text)) {
                        SUGGESTIONS.add(p);
                        if (SUGGESTIONS.size() >= maxHints) break;
                    }
                }
            }
        }
    }

    public static String getGhostCompletion(String text) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.smartChatEnabled || !RTConfigInterfaceConfig.smartChatGhostText) {
            return null;
        }
        if (SUGGESTIONS.isEmpty() || dismissedForCurrentText) return null;
        String first = SUGGESTIONS.get(0);
        if (first != null && first.toLowerCase(Locale.ENGLISH).startsWith(text.toLowerCase(Locale.ENGLISH)) && !first.equalsIgnoreCase(text)) {
            return first.substring(text.length());
        }
        return null;
    }

    public static boolean handleKeyTyped(GuiTextField inputField, char typedChar, int keyCode) {
        if (!isActive() || inputField == null) return false;

        if (keyCode == Keyboard.KEY_ESCAPE) {
            dismissedForCurrentText = true;
            SUGGESTIONS.clear();
            return true;
        }

        if (keyCode == Keyboard.KEY_UP) {
            selectedIndex = (selectedIndex - 1 + SUGGESTIONS.size()) % SUGGESTIONS.size();
            if (selectedIndex < scrollOffset) scrollOffset = selectedIndex;
            return true;
        }

        if (keyCode == Keyboard.KEY_DOWN) {
            selectedIndex = (selectedIndex + 1) % SUGGESTIONS.size();
            if (selectedIndex >= scrollOffset + 6) scrollOffset = selectedIndex - 5;
            return true;
        }

        if (keyCode == Keyboard.KEY_TAB || keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            if (selectedIndex >= 0 && selectedIndex < SUGGESTIONS.size()) {
                inputField.setText(SUGGESTIONS.get(selectedIndex));
                inputField.setCursorPositionEnd();
                reset();
                return true;
            }
        }

        if (keyCode == Keyboard.KEY_RIGHT) {
            int cursorPos = 0;
            try {
                Field f = GuiTextField.class.getDeclaredField("cursorPosition");
                f.setAccessible(true);
                cursorPos = f.getInt(inputField);
            } catch (Throwable ignored) {
                cursorPos = inputField.getText().length();
            }
            if (cursorPos >= inputField.getText().length()) {
                String ghost = getGhostCompletion(inputField.getText());
                if (ghost != null && !ghost.isEmpty()) {
                    inputField.setText(inputField.getText() + ghost);
                    inputField.setCursorPositionEnd();
                    reset();
                    return true;
                }
            }
        }

        return false;
    }

    public static boolean handleMouseInput(int mouseX, int mouseY, int wheel) {
        if (!isActive()) return false;
        if (wheel != 0) {
            int dir = wheel > 0 ? -1 : 1;
            scrollOffset = Math.max(0, Math.min(Math.max(0, SUGGESTIONS.size() - 6), scrollOffset + dir));
            return true;
        }
        return false;
    }

    public static boolean onMouseClicked(GuiTextField inputField, int mouseX, int mouseY, int mouseButton) {
        if (!isActive() || inputField == null || mouseButton != 0) return false;
        // Check if click is inside the popup box
        // Rendered above input bar
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return false;
        net.minecraft.client.gui.ScaledResolution sr = new net.minecraft.client.gui.ScaledResolution(mc);
        int screenH = sr.getScaledHeight();

        int boxW = 220;
        int maxRows = Math.min(6, SUGGESTIONS.size());
        int rowH = 18;
        int boxH = maxRows * rowH + 6;
        int boxX = 14;
        int boxY = screenH - 14 - 18 - boxH;

        if (mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= boxY && mouseY <= boxY + boxH) {
            int clickedRow = (mouseY - boxY - 3) / rowH + scrollOffset;
            if (clickedRow >= 0 && clickedRow < SUGGESTIONS.size()) {
                selectedIndex = clickedRow;
                inputField.setText(SUGGESTIONS.get(selectedIndex));
                inputField.setCursorPositionEnd();
                reset();
                return true;
            }
        }
        return false;
    }

    public static void renderPopup(GuiTextField inputField) {
        if (!isActive() || inputField == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;

        net.minecraft.client.gui.ScaledResolution sr = new net.minecraft.client.gui.ScaledResolution(mc);
        int screenH = sr.getScaledHeight();

        int boxW = 220;
        int maxRows = Math.min(6, SUGGESTIONS.size());
        int rowH = 18;
        int boxH = maxRows * rowH + 6;
        int boxX = 14;
        int boxY = screenH - 14 - 18 - boxH;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            // Glass background
            NanoVGHelper.INSTANCE.drawRoundedRect(vg, boxX, boxY, boxW, boxH, RTConfigTheme.withAlpha(RTConfigThemeAccessor.surface(), 235), 6f);
            NanoVGHelper.INSTANCE.drawHollowRoundRect(vg, boxX, boxY, boxW, boxH, RTConfigTheme.withAlpha(RTConfigThemeAccessor.border(), 180), 6f, 1.2f);

            int accent = RTConfigTheme.accent();
            for (int i = 0; i < maxRows; i++) {
                int idx = i + scrollOffset;
                if (idx >= SUGGESTIONS.size()) break;
                String item = SUGGESTIONS.get(idx);

                float rx = boxX + 3;
                float ry = boxY + 3 + i * rowH;
                float rw = boxW - 6;
                float rh = rowH - 2;

                if (idx == selectedIndex) {
                    NanoVGHelper.INSTANCE.drawRoundedRect(vg, rx, ry, rw, rh, RTConfigTheme.withAlpha(accent, 55), 4f);
                }

                String badge = item.startsWith("/") ? "CMD" : (item.startsWith("@") ? "@" : "TXT");
                int badgeCol = item.startsWith("/") ? accent : (item.startsWith("@") ? 0xFF3B82F6 : 0xFF10B981);
                NanoVGHelper.INSTANCE.drawRoundedRect(vg, rx + 4, ry + 3, 26, rh - 6, RTConfigTheme.withAlpha(badgeCol, 40), 3f);
                NanoVGHelper.INSTANCE.drawCenteredText(vg, badge, rx + 17, ry + rh * 0.5f, badgeCol, 8.5f, Fonts.BOLD);

                String label = item.length() > 28 ? item.substring(0, 25) + "..." : item;
                NanoVGHelper.INSTANCE.drawText(vg, label, rx + 36, ry + rh * 0.5f, RTConfigTheme.text100(), 9.5f, Fonts.SEMIBOLD);
            }
        });
    }
}
