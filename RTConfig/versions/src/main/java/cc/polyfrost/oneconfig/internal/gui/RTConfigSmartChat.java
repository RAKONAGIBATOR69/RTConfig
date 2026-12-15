package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.network.play.client.C14PacketTabComplete;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

import java.util.*;

/**
 * Modern Minecraft Java 1.13-1.21 Brigadier-Style Chat Suggestions & Token Autocomplete.
 */
public final class RTConfigSmartChat {
    public static final RTConfigSmartChat INSTANCE = new RTConfigSmartChat();

    private static final List<String> SUGGESTIONS = new ArrayList<>();
    private static final List<String> SERVER_ROOT_COMMANDS = new ArrayList<>();
    private static final List<String> BUILTIN_COMMANDS = Arrays.asList(
            "/help", "/rtconfig", "/reload", "/clear", "/ping", "/gg",
            "/msg", "/tell", "/w", "/r", "/tp", "/give", "/gamemode",
            "/time", "/weather", "/effect", "/list", "/me", "/say", "/seed",
            "/party", "/p", "/friend", "/f", "/lobby", "/hub", "/play",
            "/spawn", "/home", "/warp", "/tpa", "/kill", "/xp", "/enchant",
            "/difficulty", "/gamerule", "/scoreboard", "/title", "/playsound"
    );
    private static final List<String> TARGET_SELECTORS = Arrays.asList("@p", "@a", "@r", "@e", "@s");

    private static int selectedIndex = 0;
    private static int scrollOffset = 0;
    private static String lastTypedInput = null;
    private static int lastCursorPos = -1;
    private static long lastServerTabRequestMs = 0L;
    private static long lastRootSyncMs = 0L;
    private static boolean serverTabActive = false;
    private static String serverRequestPrefix = "";
    private static boolean serverRequestWasRoot = false;
    private static boolean dismissedForCurrentText = false;

    private static final int ROW_HEIGHT = 12;
    private static final int PAD_X = 4;
    private static final int PAD_Y = 2;

    private RTConfigSmartChat() {
    }

    public static void reset() {
        SUGGESTIONS.clear();
        selectedIndex = 0;
        scrollOffset = 0;
        lastTypedInput = null;
        lastCursorPos = -1;
        serverTabActive = false;
        serverRequestPrefix = "";
        serverRequestWasRoot = false;
        dismissedForCurrentText = false;
    }

    public static void onChatOpen() {
        reset();
    }

    public static boolean isActive() {
        return !SUGGESTIONS.isEmpty() && !dismissedForCurrentText;
    }

    public static boolean consumeServerTab(String[] responses) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.smartChatEnabled || !serverTabActive) {
            return false;
        }
        serverTabActive = false;
        onAutocompleteResponse(responses);
        return true;
    }

    public static void onAutocompleteResponse(String[] responses) {
        if (responses == null || responses.length == 0) return;

        List<String> cleaned = new ArrayList<>();
        for (String r : responses) {
            if (r == null) continue;
            String trimmed = EnumChatFormatting.getTextWithoutFormattingCodes(r).trim();
            if (!trimmed.isEmpty() && !cleaned.contains(trimmed)) {
                cleaned.add(trimmed);
            }
        }
        if (cleaned.isEmpty()) return;

        if (serverRequestWasRoot) {
            for (String cmd : cleaned) {
                String normalized = cmd.startsWith("/") ? cmd : ("/" + cmd);
                if (!containsIgnoreCase(SERVER_ROOT_COMMANDS, normalized)) {
                    SERVER_ROOT_COMMANDS.add(normalized);
                }
            }
            Collections.sort(SERVER_ROOT_COMMANDS, String.CASE_INSENSITIVE_ORDER);
        }

        if (lastTypedInput == null) return;
        TokenSlice slice = extractToken(lastTypedInput, lastCursorPos < 0 ? lastTypedInput.length() : lastCursorPos);
        String activePrefixLower = slice.prefix.toLowerCase(Locale.ENGLISH);

        // Merge matching server responses cleanly into active SUGGESTIONS (preserving existing prefix relevance)
        List<String> merged = new ArrayList<>();
        for (String item : cleaned) {
            String candidate = (slice.tokenStart == 0 && lastTypedInput.startsWith("/") && !item.startsWith("/"))
                    ? ("/" + item)
                    : item;
            if (activePrefixLower.isEmpty() || candidate.toLowerCase(Locale.ENGLISH).startsWith(activePrefixLower)) {
                if (!containsIgnoreCase(merged, candidate)) {
                    merged.add(candidate);
                }
            }
        }
        for (String existing : SUGGESTIONS) {
            if (!containsIgnoreCase(merged, existing)) {
                merged.add(existing);
            }
        }

        int cap = Math.max(24, RTConfigInterfaceConfig.smartChatMaxSuggestions * 3);
        SUGGESTIONS.clear();
        for (int i = 0; i < merged.size() && i < cap; i++) {
            SUGGESTIONS.add(merged.get(i));
        }
        if (selectedIndex >= SUGGESTIONS.size()) {
            selectedIndex = Math.max(0, SUGGESTIONS.size() - 1);
        }
        clampScroll();
    }

    public static void updateSuggestions(String text) {
        updateSuggestions(text, text != null ? text.length() : 0);
    }

    public static void updateSuggestions(String text, int cursorPos) {
        if (text == null || text.isEmpty()) {
            reset();
            return;
        }
        int clampedCursor = Math.max(0, Math.min(cursorPos, text.length()));
        if (!Objects.equals(text, lastTypedInput) || clampedCursor != lastCursorPos) {
            boolean textChanged = !Objects.equals(text, lastTypedInput);
            lastTypedInput = text;
            lastCursorPos = clampedCursor;
            if (textChanged) {
                dismissedForCurrentText = false;
            }
            if (!dismissedForCurrentText) {
                updateCandidates(text, clampedCursor);
            }
        }
    }

    private static void updateCandidates(String text, int cursorPos) {
        SUGGESTIONS.clear();
        selectedIndex = 0;
        scrollOffset = 0;

        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.smartChatEnabled) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;

        TokenSlice slice = extractToken(text, cursorPos);
        String prefix = slice.prefix;
        String lowerPrefix = prefix.toLowerCase(Locale.ENGLISH);
        int cap = Math.max(24, RTConfigInterfaceConfig.smartChatMaxSuggestions * 3);

        if (slice.tokenStart == 0 && prefix.startsWith("/")) {
            List<String> pool = new ArrayList<>();
            addUniqueIgnoreCase(pool, BUILTIN_COMMANDS);
            addUniqueIgnoreCase(pool, SERVER_ROOT_COMMANDS);

            try {
                if (net.minecraftforge.client.ClientCommandHandler.instance != null
                        && net.minecraftforge.client.ClientCommandHandler.instance.getCommands() != null) {
                    for (String name : net.minecraftforge.client.ClientCommandHandler.instance.getCommands().keySet()) {
                        if (name != null && !name.isEmpty()) {
                            String c = name.startsWith("/") ? name : ("/" + name);
                            if (!containsIgnoreCase(pool, c)) {
                                pool.add(c);
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
            }

            Collections.sort(pool, String.CASE_INSENSITIVE_ORDER);
            for (String cmd : pool) {
                if (cmd.toLowerCase(Locale.ENGLISH).startsWith(lowerPrefix)) {
                    if (!cmd.equalsIgnoreCase(prefix) || prefix.equals("/")) {
                        SUGGESTIONS.add(cmd);
                        if (SUGGESTIONS.size() >= cap) break;
                    }
                }
            }

            requestServerSuggestions(mc, text.substring(0, cursorPos), true);
        } else if (slice.tokenStart > 0 && text.startsWith("/")) {
            List<String> pool = new ArrayList<>();
            collectCommandArgumentHints(text, slice.tokenStart, pool);
            if (prefix.startsWith("@") || prefix.isEmpty()) {
                for (String sel : TARGET_SELECTORS) {
                    if (!containsIgnoreCase(pool, sel)) pool.add(sel);
                }
            }
            collectOnlinePlayers(mc, pool, false);

            for (String cand : pool) {
                if (lowerPrefix.isEmpty() || cand.toLowerCase(Locale.ENGLISH).startsWith(lowerPrefix)) {
                    if (!cand.equalsIgnoreCase(prefix)) {
                        SUGGESTIONS.add(cand);
                        if (SUGGESTIONS.size() >= cap) break;
                    }
                }
            }

            requestServerSuggestions(mc, text.substring(0, cursorPos), false);
        } else if (prefix.startsWith("@") || (!text.startsWith("/") && prefix.length() >= 2)) {
            boolean prefixAt = prefix.startsWith("@");
            if (prefixAt) {
                for (String sel : TARGET_SELECTORS) {
                    if (sel.toLowerCase(Locale.ENGLISH).startsWith(lowerPrefix) && !sel.equalsIgnoreCase(prefix)) {
                        SUGGESTIONS.add(sel);
                    }
                }
            }
            List<String> players = new ArrayList<>();
            collectOnlinePlayers(mc, players, prefixAt);
            for (String cand : players) {
                if (cand.toLowerCase(Locale.ENGLISH).startsWith(lowerPrefix) && !cand.equalsIgnoreCase(prefix)) {
                    if (!containsIgnoreCase(SUGGESTIONS, cand)) {
                        SUGGESTIONS.add(cand);
                        if (SUGGESTIONS.size() >= cap) break;
                    }
                }
            }
        }
    }

    private static void requestServerSuggestions(Minecraft mc, String textUpToCursor, boolean isRootQuery) {
        if (!RTConfigInterfaceConfig.smartChatServerSync || mc.getNetHandler() == null) return;
        long now = System.currentTimeMillis();
        if (isRootQuery && !SERVER_ROOT_COMMANDS.isEmpty() && now - lastRootSyncMs < 15000L && !"/".equals(textUpToCursor)) {
            return;
        }
        if (Objects.equals(textUpToCursor, serverRequestPrefix) && now - lastServerTabRequestMs < 600L) {
            return;
        }
        if (now - lastServerTabRequestMs < 160L) return;

        lastServerTabRequestMs = now;
        if (isRootQuery && "/".equals(textUpToCursor)) {
            lastRootSyncMs = now;
        }
        serverTabActive = true;
        serverRequestPrefix = textUpToCursor;
        serverRequestWasRoot = isRootQuery;
        try {
            mc.getNetHandler().addToSendQueue(new C14PacketTabComplete(textUpToCursor));
        } catch (Throwable ignored) {
        }
    }

    private static void collectCommandArgumentHints(String fullText, int tokenStart, List<String> out) {
        String before = fullText.substring(0, Math.min(tokenStart, fullText.length())).trim();
        if (before.isEmpty()) return;
        String[] parts = before.split("\\s+");
        if (parts.length == 0) return;

        String root = parts[0].toLowerCase(Locale.ENGLISH);
        if (root.startsWith("/")) root = root.substring(1);

        if ("gamemode".equals(root) && parts.length == 1) {
            addUniqueIgnoreCase(out, Arrays.asList("survival", "creative", "adventure", "spectator"));
        } else if ("time".equals(root)) {
            if (parts.length == 1) {
                addUniqueIgnoreCase(out, Arrays.asList("set", "add", "query"));
            } else if (parts.length == 2 && "set".equalsIgnoreCase(parts[1])) {
                addUniqueIgnoreCase(out, Arrays.asList("day", "noon", "night", "midnight"));
            }
        } else if ("weather".equals(root) && parts.length == 1) {
            addUniqueIgnoreCase(out, Arrays.asList("clear", "rain", "thunder"));
        } else if ("difficulty".equals(root) && parts.length == 1) {
            addUniqueIgnoreCase(out, Arrays.asList("peaceful", "easy", "normal", "hard"));
        } else if (("party".equals(root) || "p".equals(root)) && parts.length == 1) {
            addUniqueIgnoreCase(out, Arrays.asList("invite", "accept", "leave", "kick", "list", "warp", "chat", "disband"));
        } else if (("friend".equals(root) || "f".equals(root)) && parts.length == 1) {
            addUniqueIgnoreCase(out, Arrays.asList("add", "remove", "list", "accept", "requests"));
        } else if ("effect".equals(root) && parts.length == 2) {
            out.add("clear");
        }
    }

    private static void collectOnlinePlayers(Minecraft mc, List<String> out, boolean prefixAt) {
        NetHandlerPlayClient net = mc.getNetHandler();
        if (net == null || net.getPlayerInfoMap() == null) return;
        List<String> sorted = new ArrayList<>();
        for (NetworkPlayerInfo info : net.getPlayerInfoMap()) {
            if (info != null && info.getGameProfile() != null) {
                String name = info.getGameProfile().getName();
                if (name != null && !name.isEmpty()) {
                    String cand = prefixAt ? ("@" + name) : name;
                    if (!containsIgnoreCase(sorted, cand)) {
                        sorted.add(cand);
                    }
                }
            }
        }
        Collections.sort(sorted, String.CASE_INSENSITIVE_ORDER);
        addUniqueIgnoreCase(out, sorted);
    }

    public static String getGhostCompletion(String text) {
        return getGhostCompletion(text, text != null ? text.length() : 0);
    }

    public static String getGhostCompletion(String text, int cursorPos) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (!cfg.enabled || !RTConfigInterfaceConfig.smartChatEnabled || !RTConfigInterfaceConfig.smartChatGhostText) {
            return null;
        }
        if (SUGGESTIONS.isEmpty() || dismissedForCurrentText || text == null || text.isEmpty()) return null;

        int clampedIdx = Math.max(0, Math.min(selectedIndex, SUGGESTIONS.size() - 1));
        String chosen = SUGGESTIONS.get(clampedIdx);
        if (chosen == null || chosen.isEmpty()) return null;

        TokenSlice slice = extractToken(text, cursorPos);
        if (slice.prefix.isEmpty()) return null;

        if (chosen.toLowerCase(Locale.ENGLISH).startsWith(slice.prefix.toLowerCase(Locale.ENGLISH))
                && !chosen.equalsIgnoreCase(slice.prefix)) {
            return chosen.substring(slice.prefix.length());
        }
        return null;
    }

    public static boolean isCursorAtEnd(GuiTextField inputField) {
        if (inputField == null) return false;
        return inputField.getCursorPosition() >= inputField.getText().length();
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
            ensureSelectionVisible();
            return true;
        }

        if (keyCode == Keyboard.KEY_DOWN) {
            selectedIndex = (selectedIndex + 1) % SUGGESTIONS.size();
            ensureSelectionVisible();
            return true;
        }

        if (keyCode == Keyboard.KEY_TAB) {
            if (selectedIndex >= 0 && selectedIndex < SUGGESTIONS.size()) {
                applyCompletion(inputField, SUGGESTIONS.get(selectedIndex));
                return true;
            }
        }

        if (keyCode == Keyboard.KEY_RIGHT && isCursorAtEnd(inputField)) {
            String ghost = getGhostCompletion(inputField.getText(), inputField.getCursorPosition());
            if (ghost != null && !ghost.isEmpty()) {
                applyCompletion(inputField, SUGGESTIONS.get(Math.max(0, Math.min(selectedIndex, SUGGESTIONS.size() - 1))));
                return true;
            }
        }

        return false;
    }

    public static boolean handleMouseInput(int mouseX, int mouseY, int wheel) {
        if (!isActive()) return false;
        if (wheel != 0) {
            int maxRows = getVisibleRowLimit();
            if (SUGGESTIONS.size() > maxRows) {
                int dir = wheel > 0 ? -1 : 1;
                scrollOffset = Math.max(0, Math.min(SUGGESTIONS.size() - maxRows, scrollOffset + dir));
                return true;
            }
        }
        return false;
    }

    public static boolean onMouseClicked(GuiTextField inputField, int mouseX, int mouseY, int mouseButton) {
        if (!isActive() || inputField == null || mouseButton != 0) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.fontRendererObj == null) return false;

        PopupLayout layout = computePopupLayout(mc, inputField);
        if (layout == null) return false;

        if (mouseX >= layout.x && mouseX <= layout.x + layout.width
                && mouseY >= layout.y && mouseY <= layout.y + layout.height) {
            int localY = mouseY - (layout.y + PAD_Y);
            if (localY >= 0) {
                int clickedRow = localY / ROW_HEIGHT + scrollOffset;
                if (clickedRow >= 0 && clickedRow < SUGGESTIONS.size()) {
                    selectedIndex = clickedRow;
                    applyCompletion(inputField, SUGGESTIONS.get(clickedRow));
                    return true;
                }
            }
            return true;
        }
        return false;
    }

    public static void renderPopup(GuiTextField inputField) {
        renderPopup(inputField, -1, -1);
    }

    public static void renderPopup(GuiTextField inputField, int mouseX, int mouseY) {
        if (!isActive() || inputField == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.fontRendererObj == null) return;

        PopupLayout layout = computePopupLayout(mc, inputField);
        if (layout == null) return;

        GlStateManager.pushMatrix();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        // Minecraft Java 1.13-1.21 Brigadier compact translucent dark box
        int x0 = layout.x;
        int y0 = layout.y;
        int x1 = layout.x + layout.width;
        int y1 = layout.y + layout.height;

        Gui.drawRect(x0, y0, x1, y1, 0xD2080A10);
        // Subtle 1px edge hairline so the box always reads cleanly over both bright sky and dark stone
        Gui.drawRect(x0, y0, x1, y0 + 1, 0x38FFFFFF);
        Gui.drawRect(x0, y1 - 1, x1, y1, 0x38FFFFFF);
        Gui.drawRect(x0, y0 + 1, x0 + 1, y1 - 1, 0x2CFFFFFF);
        Gui.drawRect(x1 - 1, y0 + 1, x1, y1 - 1, 0x2CFFFFFF);

        for (int i = 0; i < layout.visibleRows; i++) {
            int idx = i + scrollOffset;
            if (idx >= SUGGESTIONS.size()) break;
            String item = SUGGESTIONS.get(idx);

            int ry = y0 + PAD_Y + i * ROW_HEIGHT;
            boolean selected = (idx == selectedIndex);
            boolean hovered = !selected && mouseX >= x0 && mouseX <= x1 && mouseY >= ry && mouseY < ry + ROW_HEIGHT;

            if (selected) {
                Gui.drawRect(x0 + 1, ry, x1 - 1, ry + ROW_HEIGHT, 0x24FFFFFF);
            } else if (hovered) {
                Gui.drawRect(x0 + 1, ry, x1 - 1, ry + ROW_HEIGHT, 0x14FFFFFF);
            }

            int textColor = selected ? 0xFFFFFF55 : (hovered ? 0xFFE6ECF5 : 0xFFAAAAAA);
            String label = mc.fontRendererObj.trimStringToWidth(item, Math.max(24, layout.width - PAD_X * 2 - 4));
            mc.fontRendererObj.drawStringWithShadow(label, x0 + PAD_X, ry + 2, textColor);
        }

        // Subtle 2px scrollbar thumb on the right when list is scrollable
        if (SUGGESTIONS.size() > layout.visibleRows) {
            int trackTop = y0 + PAD_Y;
            int trackH = layout.visibleRows * ROW_HEIGHT;
            int thumbH = Math.max(8, (int) ((float) layout.visibleRows / SUGGESTIONS.size() * trackH));
            int maxScroll = Math.max(1, SUGGESTIONS.size() - layout.visibleRows);
            int thumbY = trackTop + (int) ((float) scrollOffset / maxScroll * Math.max(0, trackH - thumbH));
            Gui.drawRect(x1 - 3, thumbY, x1 - 1, thumbY + thumbH, 0x90FFFFFF);
        }

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    private static PopupLayout computePopupLayout(Minecraft mc, GuiTextField inputField) {
        if (SUGGESTIONS.isEmpty()) return null;
        ScaledResolution sr = new ScaledResolution(mc);
        int screenW = sr.getScaledWidth();

        int visibleRows = Math.min(getVisibleRowLimit(), SUGGESTIONS.size());
        if (visibleRows <= 0) return null;

        int maxTextW = 0;
        for (int i = 0; i < SUGGESTIONS.size(); i++) {
            int w = mc.fontRendererObj.getStringWidth(SUGGESTIONS.get(i));
            if (w > maxTextW) maxTextW = w;
        }

        int boxW = Math.max(54, Math.min(screenW - 12, maxTextW + PAD_X * 2 + 8));
        int boxH = visibleRows * ROW_HEIGHT + PAD_Y * 2;

        String text = inputField.getText();
        TokenSlice slice = extractToken(text, inputField.getCursorPosition());
        int inputBaseX = inputField.getEnableBackgroundDrawing() ? (inputField.xPosition + 4) : inputField.xPosition;
        String beforeToken = text.substring(0, Math.min(slice.tokenStart, text.length()));
        int tokenX = inputBaseX + mc.fontRendererObj.getStringWidth(beforeToken);

        int boxX = Math.max(2, Math.min(screenW - boxW - 2, tokenX - PAD_X));
        int boxY = Math.max(4, (inputField.yPosition - 2) - boxH);

        return new PopupLayout(boxX, boxY, boxW, boxH, visibleRows);
    }

    private static void applyCompletion(GuiTextField inputField, String completion) {
        if (inputField == null || completion == null) return;
        String text = inputField.getText();
        int cursor = inputField.getCursorPosition();
        TokenSlice slice = extractToken(text, cursor);

        String before = text.substring(0, slice.tokenStart);
        String after = text.substring(slice.tokenEnd);
        String newText = before + completion + after;
        int newCursor = before.length() + completion.length();

        inputField.setText(newText);
        inputField.setCursorPosition(newCursor);
        lastTypedInput = newText;
        lastCursorPos = newCursor;
        dismissedForCurrentText = true;
        SUGGESTIONS.clear();
        selectedIndex = 0;
        scrollOffset = 0;
    }

    private static int getVisibleRowLimit() {
        return Math.max(1, Math.min(10, RTConfigInterfaceConfig.smartChatMaxSuggestions));
    }

    private static void clampScroll() {
        int maxRows = getVisibleRowLimit();
        int maxOffset = Math.max(0, SUGGESTIONS.size() - maxRows);
        if (scrollOffset > maxOffset) scrollOffset = maxOffset;
        if (scrollOffset < 0) scrollOffset = 0;
    }

    private static void ensureSelectionVisible() {
        int maxRows = getVisibleRowLimit();
        if (selectedIndex < scrollOffset) {
            scrollOffset = selectedIndex;
        } else if (selectedIndex >= scrollOffset + maxRows) {
            scrollOffset = selectedIndex - maxRows + 1;
        }
        clampScroll();
    }

    private static TokenSlice extractToken(String text, int cursorPos) {
        if (text == null || text.isEmpty()) {
            return new TokenSlice(0, 0, "");
        }
        int cursor = Math.max(0, Math.min(cursorPos, text.length()));
        int start = cursor;
        while (start > 0 && text.charAt(start - 1) != ' ') {
            start--;
        }
        int end = cursor;
        while (end < text.length() && text.charAt(end) != ' ') {
            end++;
        }
        return new TokenSlice(start, end, text.substring(start, cursor));
    }

    private static boolean containsIgnoreCase(List<String> list, String value) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).equalsIgnoreCase(value)) return true;
        }
        return false;
    }

    private static void addUniqueIgnoreCase(List<String> target, List<String> source) {
        for (int i = 0; i < source.size(); i++) {
            String item = source.get(i);
            if (!containsIgnoreCase(target, item)) {
                target.add(item);
            }
        }
    }

    private static final class TokenSlice {
        final int tokenStart;
        final int tokenEnd;
        final String prefix;

        TokenSlice(int tokenStart, int tokenEnd, String prefix) {
            this.tokenStart = tokenStart;
            this.tokenEnd = tokenEnd;
            this.prefix = prefix;
        }
    }

    private static final class PopupLayout {
        final int x;
        final int y;
        final int width;
        final int height;
        final int visibleRows;

        PopupLayout(int x, int y, int width, int height, int visibleRows) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.visibleRows = visibleRows;
        }
    }
}
