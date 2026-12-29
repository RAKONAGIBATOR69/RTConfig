package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.RTConfigProxyManager;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.io.IOException;
import java.util.List;

/**
 * Clean NanoVG Proxy Manager screen for Minecraft 1.8.9.
 * Opened from Multiplayer screen or RTConfig -> Misc -> Proxy Manager.
 */
public class RTConfigProxyGui extends GuiScreen {
    private final GuiScreen parentScreen;

    private String inputText = "";
    private boolean inputFocused = false;
    private RTConfigProxyManager.ProxyType selectedType = RTConfigProxyManager.ProxyType.SOCKS5;
    private float scrollY = 0f;
    private String localNote = "";

    private final float[] toggleRect = new float[4];
    private final float[] doneRect = new float[4];
    private final float[] inputRect = new float[4];
    private final float[] typeRect = new float[4];
    private final float[] addRect = new float[4];
    private final float[] fetchRect = new float[4];
    private final float[] pingAllRect = new float[4];
    private final float[] clearPubRect = new float[4];
    private final float[] listRect = new float[4];

    private int hoveredRow = -1;
    private float lastPanelX, lastPanelY, lastPanelW, lastPanelH;

    public RTConfigProxyGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        RTConfigProxyManager.init();
        if (RTConfigProxyManager.getProxies().isEmpty() && !RTConfigProxyManager.isFetchingPublic()) {
            RTConfigProxyManager.fetchPublicProxiesAsync(RTConfigProxyManager.ProxyType.SOCKS5);
        }
        Keyboard.enableRepeatEvents(true);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        super.onGuiClosed();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            scrollY -= (wheel > 0 ? 34f : -34f);
            clampScroll();
        }
    }

    private void clampScroll() {
        List<RTConfigProxyManager.ProxyEntry> list = RTConfigProxyManager.getProxies();
        float rowH = 34f;
        float contentH = list.size() * rowH;
        float maxScroll = Math.max(0f, contentH - Math.max(40f, listRect[3] - 6f));
        if (scrollY < 0f) scrollY = 0f;
        if (scrollY > maxScroll) scrollY = maxScroll;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        final boolean ru = RTConfigI18n.isRussian();
        final boolean monoDark = RTConfigTheme.isDarkMonoTheme();
        final float sw = this.width;
        final float sh = this.height;

        float panelW = Math.min(sw - 20f, Math.max(300f, sw * 0.84f));
        float panelH = Math.min(sh - 20f, Math.max(210f, sh * 0.84f));
        float px = (sw - panelW) * 0.5f;
        float py = (sh - panelH) * 0.5f;
        lastPanelX = px;
        lastPanelY = py;
        lastPanelW = panelW;
        lastPanelH = panelH;

        NanoVGHelper.INSTANCE.setupAndDraw(vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            ScissorHelper shHelper = ScissorHelper.INSTANCE;

            // Backdrop
            nvg.drawRect(vg, 0, 0, sw, sh, monoDark ? 0xB806070A : 0xAA0A0C12);

            // Outer container
            int panelFill = monoDark ? 0xE60B0C10 : RTConfigTheme.bgMain();
            int panelBorder = monoDark ? 0x2EFFFFFF : RTConfigTheme.controlBorder();
            nvg.drawRoundedRect(vg, px, py, panelW, panelH, panelFill, 12f);
            nvg.drawHollowRoundRect(vg, px + 0.5f, py + 0.5f, panelW - 1f, panelH - 1f, panelBorder, 12f, 1.0f);

            // Header
            boolean active = RTConfigProxyManager.isActive();
            String titleTxt = ru ? "Менеджер прокси" : "Proxy Manager";
            nvg.drawText(vg, titleTxt, px + 16f, py + 22f, RTConfigTheme.text100(), 13.5f, Fonts.BOLD);
            float titleW = nvg.getTextWidth(vg, titleTxt, 13.5f, Fonts.BOLD);
            nvg.drawCircle(vg, px + 26f + titleW, py + 22f, 3.2f, active ? 0xFF22C55E : RTConfigTheme.text50());
            nvg.drawText(vg, active ? (ru ? "ВКЛ" : "ON") : (ru ? "ВЫКЛ" : "OFF"), px + 34f + titleW, py + 22.5f,
                    active ? 0xFF4ADE80 : RTConfigTheme.text50(), 9.2f, Fonts.SEMIBOLD);

            // Toggle & Done buttons
            float doneW = Math.min(68f, Math.max(54f, panelW * 0.12f));
            float togW = Math.min(86f, Math.max(66f, panelW * 0.16f));
            setRect(doneRect, px + panelW - doneW - 14f, py + 10f, doneW, 24f);
            setRect(toggleRect, doneRect[0] - togW - 6f, py + 10f, togW, 24f);
            drawButton(nvg, vg, toggleRect,
                    RTConfigProxyManager.isEnabled() ? (ru ? "Выключить" : "Disable") : (ru ? "Включить" : "Enable"),
                    RTConfigProxyManager.isEnabled(), inRect(mouseX, mouseY, toggleRect));
            drawButton(nvg, vg, doneRect, ru ? "Готово" : "Done", false, inRect(mouseX, mouseY, doneRect));

            // Header divider
            nvg.drawLine(vg, px + 12f, py + 42f, px + panelW - 12f, py + 42f, 0.9f, monoDark ? 0x20FFFFFF : RTConfigTheme.divider());

            // Input bar
            float iy = py + 51f;
            float addW = Math.min(72f, Math.max(56f, panelW * 0.13f));
            float typeW = Math.min(68f, Math.max(56f, panelW * 0.12f));
            float inputW = Math.max(90f, panelW - 28f - addW - typeW - 12f);
            setRect(inputRect, px + 14f, iy, inputW, 24f);
            setRect(typeRect, px + 14f + inputW + 6f, iy, typeW, 24f);
            setRect(addRect, px + 14f + inputW + typeW + 12f, iy, addW, 24f);

            nvg.drawRoundedRect(vg, inputRect[0], inputRect[1], inputRect[2], inputRect[3], monoDark ? 0xCC111319 : RTConfigTheme.bgInput(), 7f);
            nvg.drawHollowRoundRect(vg, inputRect[0] + 0.5f, inputRect[1] + 0.5f, inputRect[2] - 1f, inputRect[3] - 1f,
                    inputFocused ? (monoDark ? 0xEEFFFFFF : RTConfigTheme.accent()) : (monoDark ? 0x2CFFFFFF : RTConfigTheme.controlBorder()), 7f, 1f);
            String placeholder = ru ? "host:port или host:port:user:pass (Ctrl+V)" : "host:port or host:port:user:pass (Ctrl+V)";
            String showText = inputText.isEmpty() ? placeholder : inputText;
            int textCol = inputText.isEmpty() ? RTConfigTheme.text50() : RTConfigTheme.text95();
            Scissor inSc = shHelper.scissor(vg, inputRect[0] + 6f, inputRect[1], inputRect[2] - 12f, inputRect[3]);
            nvg.drawText(vg, showText, inputRect[0] + 8f, inputRect[1] + 12.5f, textCol, 8.8f, Fonts.MEDIUM);
            if (inputFocused && ((System.currentTimeMillis() / 500L) % 2L == 0L)) {
                float tw = inputText.isEmpty() ? 0f : nvg.getTextWidth(vg, inputText, 8.8f, Fonts.MEDIUM);
                nvg.drawRect(vg, inputRect[0] + 9f + tw, inputRect[1] + 6f, 1f, 12f, monoDark ? 0xFFFFFFFF : RTConfigTheme.accentLight());
            }
            shHelper.resetScissor(vg, inSc);

            drawButton(nvg, vg, typeRect, selectedType.label, false, inRect(mouseX, mouseY, typeRect));
            drawButton(nvg, vg, addRect, ru ? "Добавить" : "Add", true, inRect(mouseX, mouseY, addRect));

            // Action toolbar
            float ay = py + 83f;
            float fetchW = Math.min(126f, Math.max(88f, panelW * 0.24f));
            float pingW = Math.min(86f, Math.max(66f, panelW * 0.16f));
            float clearW = Math.min(104f, Math.max(76f, panelW * 0.19f));
            setRect(fetchRect, px + 14f, ay, fetchW, 21f);
            setRect(pingAllRect, fetchRect[0] + fetchW + 6f, ay, pingW, 21f);
            setRect(clearPubRect, pingAllRect[0] + pingW + 6f, ay, clearW, 21f);
            drawButton(nvg, vg, fetchRect,
                    RTConfigProxyManager.isFetchingPublic() ? (ru ? "Загрузка..." : "Fetching...") : (ru ? "Найти " + selectedType.label : "Fetch " + selectedType.label),
                    false, inRect(mouseX, mouseY, fetchRect));
            drawButton(nvg, vg, pingAllRect, ru ? "Пинг всех" : "Ping All", false, inRect(mouseX, mouseY, pingAllRect));
            drawButton(nvg, vg, clearPubRect, ru ? "Очистить общ." : "Clear Public", false, inRect(mouseX, mouseY, clearPubRect));

            String status = !localNote.isEmpty() ? localNote : RTConfigProxyManager.getStatusMessage();
            if (!status.isEmpty()) {
                float stW = nvg.getTextWidth(vg, status, 8.2f, Fonts.MEDIUM);
                if (clearPubRect[0] + clearW + 8f + stW < px + panelW - 14f) {
                    nvg.drawText(vg, status, px + panelW - 14f - stW,
                            ay + 10.5f, monoDark ? 0xFFDCE4F2 : RTConfigTheme.accentLight(), 8.2f, Fonts.MEDIUM);
                }
            }

            // List container
            float ly = py + 112f;
            float lh = Math.max(64f, panelH - 126f);
            setRect(listRect, px + 14f, ly, panelW - 28f, lh);
            nvg.drawRoundedRect(vg, listRect[0], listRect[1], listRect[2], listRect[3], monoDark ? 0x9908090C : RTConfigTheme.bgSidebar(), 9f);
            nvg.drawHollowRoundRect(vg, listRect[0] + 0.5f, listRect[1] + 0.5f, listRect[2] - 1f, listRect[3] - 1f, monoDark ? 0x22FFFFFF : RTConfigTheme.divider(), 9f, 1f);

            List<RTConfigProxyManager.ProxyEntry> proxies = RTConfigProxyManager.getProxies();
            clampScroll();
            hoveredRow = -1;

            if (proxies.isEmpty()) {
                String empty = RTConfigProxyManager.isFetchingPublic()
                        ? (ru ? "Загрузка бесплатных публичных прокси..." : "Fetching free public proxies...")
                        : (ru ? "Список пуст. Добавьте свой прокси или нажмите «Найти " + selectedType.label + "»."
                              : "No proxies yet. Add one above or click \"Fetch " + selectedType.label + "\".");
                nvg.drawCenteredText(vg, empty, listRect[0] + listRect[2] * 0.5f, listRect[1] + listRect[3] * 0.5f,
                        RTConfigTheme.text60(), 9.2f, Fonts.MEDIUM);
            } else {
                float contentH = proxies.size() * 34f;
                boolean hasBar = contentH > listRect[3] - 6f;
                float barReserve = hasBar ? 10f : 0f;
                Scissor listSc = shHelper.scissor(vg, listRect[0] + 2f, listRect[1] + 2f, listRect[2] - 4f, listRect[3] - 4f);
                float rowH = 34f;
                String activeId = RTConfigProxyManager.getActiveProxyId();
                boolean proxyOn = RTConfigProxyManager.isEnabled();

                for (int i = 0; i < proxies.size(); i++) {
                    RTConfigProxyManager.ProxyEntry e = proxies.get(i);
                    float ry = listRect[1] + 4f + i * rowH - scrollY;
                    if (ry + rowH < listRect[1] || ry > listRect[1] + listRect[3]) continue;

                    float rx = listRect[0] + 6f;
                    float rw = listRect[2] - 12f - barReserve;
                    float rh = rowH - 4f;
                    boolean isSel = proxyOn && e.id.equals(activeId);
                    boolean isHov = mouseX >= rx && mouseX <= rx + rw && mouseY >= ry && mouseY <= ry + rh
                            && mouseY >= listRect[1] && mouseY <= listRect[1] + listRect[3];
                    if (isHov) hoveredRow = i;

                    if (monoDark && isSel) {
                        RTConfigMenuThemeFX.drawWhiteGlowBorder(nvg, vg, rx, ry, rw, rh, 7f, 0.85f, 0xFFFFFFFF);
                    }
                    int rowBg = isSel
                            ? (monoDark ? 0xCC181B24 : RTConfigTheme.withAlpha(RTConfigTheme.accent(), 42))
                            : (isHov ? (monoDark ? 0xCC151820 : RTConfigTheme.controlHover()) : (monoDark ? 0xA80F1116 : RTConfigTheme.bgCard()));
                    int rowBorder = isSel
                            ? (monoDark ? 0xEEFFFFFF : RTConfigTheme.accent())
                            : (isHov ? (monoDark ? 0x55FFFFFF : RTConfigTheme.controlBorder()) : (monoDark ? 0x20FFFFFF : RTConfigTheme.divider()));
                    nvg.drawRoundedRect(vg, rx, ry, rw, rh, rowBg, 7f);
                    nvg.drawHollowRoundRect(vg, rx + 0.5f, ry + 0.5f, rw - 1f, rh - 1f, rowBorder, 7f, isSel ? 1.25f : 0.9f);

                    // Ping dot
                    int dotCol = pingColor(e.lastPingMs);
                    nvg.drawCircle(vg, rx + 12f, ry + rh * 0.5f, 3.2f, dotCol);

                    // Label & address
                    nvg.drawText(vg, e.displayName(), rx + 22f, ry + 10.5f, RTConfigTheme.text95(), 9.0f, Fonts.SEMIBOLD);
                    String meta = e.address() + " • " + e.type.label
                            + ((e.username != null && !e.username.isEmpty()) ? " • AUTH" : "")
                            + ("Public".equalsIgnoreCase(e.source) ? (ru ? " • Общий" : " • Public") : "");
                    nvg.drawText(vg, meta, rx + 22f, ry + 21.5f, RTConfigTheme.text50(), 7.4f, Fonts.MEDIUM);

                    // Responsive row buttons: Ping | Use | X
                    float bDelW = 20f;
                    float bUseW = Math.min(48f, Math.max(38f, rw * 0.11f));
                    float bPingW = Math.min(38f, Math.max(30f, rw * 0.09f));
                    float[] rDel = {rx + rw - bDelW - 6f, ry + 5f, bDelW, rh - 10f};
                    float[] rUse = {rDel[0] - bUseW - 4f, ry + 5f, bUseW, rh - 10f};
                    float[] rPing = {rUse[0] - bPingW - 4f, ry + 5f, bPingW, rh - 10f};

                    String pingTxt = e.lastPingMs > 0 ? (e.lastPingMs + " ms")
                            : (e.lastPingMs == 0 ? "..." : (e.lastPingMs == -2 ? "FAIL" : "—"));
                    float ptW = nvg.getTextWidth(vg, pingTxt, 8.0f, Fonts.SEMIBOLD);
                    nvg.drawText(vg, pingTxt, rPing[0] - ptW - 8f, ry + rh * 0.5f + 0.5f, dotCol, 8.0f, Fonts.SEMIBOLD);

                    drawButton(nvg, vg, rPing, ru ? "Пинг" : "Ping", false, inRect(mouseX, mouseY, rPing));
                    drawButton(nvg, vg, rUse, isSel ? (ru ? "Акт." : "On") : (ru ? "Выбр." : "Use"), isSel, inRect(mouseX, mouseY, rUse));
                    drawButton(nvg, vg, rDel, "×", false, inRect(mouseX, mouseY, rDel));
                }
                shHelper.resetScissor(vg, listSc);

                if (hasBar) {
                    float trackX = listRect[0] + listRect[2] - 7f;
                    float trackTop = listRect[1] + 6f;
                    float trackH = Math.max(16f, listRect[3] - 12f);
                    float thumbH = Math.max(18f, trackH * (listRect[3] / contentH));
                    float maxScroll = Math.max(1f, contentH - (listRect[3] - 6f));
                    float thumbTop = trackTop + (scrollY / maxScroll) * Math.max(0f, trackH - thumbH);
                    RTConfigMenuThemeFX.drawGlassScrollbar(nvg, vg, trackX, trackTop, trackH, thumbTop, thumbH, false);
                }
            }
        });
    }

    private int pingColor(int pingMs) {
        if (pingMs > 0 && pingMs <= 120) return 0xFF22C55E;
        if (pingMs > 120 && pingMs <= 280) return 0xFFFACC15;
        if (pingMs > 280 || pingMs == -2) return 0xFFEF4444;
        if (pingMs == 0) return RTConfigTheme.accentLight();
        return RTConfigTheme.text50();
    }

    private void drawButton(NanoVGHelper nvg, long vg, float[] r, String text, boolean active, boolean hov) {
        boolean monoDark = RTConfigTheme.isDarkMonoTheme();
        if (monoDark && (active || hov)) {
            RTConfigMenuThemeFX.drawWhiteGlowBorder(nvg, vg, r[0], r[1], r[2], r[3], 6f, active ? 0.85f : 0.45f, 0xFFFFFFFF);
        }
        int bg = monoDark
                ? (active ? 0xCC1E222D : (hov ? 0xCC191C24 : 0xB8111319))
                : (active ? RTConfigTheme.accent() : (hov ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard()));
        int bd = monoDark
                ? (active ? 0xF0FFFFFF : (hov ? 0x88FFFFFF : 0x2AFFFFFF))
                : (active ? RTConfigTheme.accentLight() : (hov ? RTConfigTheme.controlBorder() : RTConfigTheme.divider()));
        int fg = monoDark
                ? (active || hov ? 0xFFFFFFFF : 0xFFE2E8F0)
                : (active ? RTConfigTheme.onAccent(255) : (hov ? RTConfigTheme.text100() : RTConfigTheme.text85()));
        nvg.drawRoundedRect(vg, r[0], r[1], r[2], r[3], bg, 6f);
        nvg.drawHollowRoundRect(vg, r[0] + 0.5f, r[1] + 0.5f, r[2] - 1f, r[3] - 1f, bd, 6f, active ? 1.2f : 0.9f);
        nvg.drawCenteredText(vg, text, r[0] + r[2] * 0.5f, r[1] + r[3] * 0.5f + 0.4f, fg, 8.2f, Fonts.SEMIBOLD);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton != 0) return;

        inputFocused = inRect(mouseX, mouseY, inputRect);
        localNote = "";

        if (inRect(mouseX, mouseY, doneRect)) {
            click(0.95f);
            mc.displayGuiScreen(parentScreen);
            return;
        }
        if (inRect(mouseX, mouseY, toggleRect)) {
            click(1.05f);
            RTConfigProxyManager.setEnabled(!RTConfigProxyManager.isEnabled());
            return;
        }
        if (inRect(mouseX, mouseY, typeRect)) {
            click(1.08f);
            selectedType = selectedType.next();
            return;
        }
        if (inRect(mouseX, mouseY, addRect)) {
            addFromInput();
            return;
        }
        if (inRect(mouseX, mouseY, fetchRect)) {
            click(1.05f);
            RTConfigProxyManager.fetchPublicProxiesAsync(selectedType);
            return;
        }
        if (inRect(mouseX, mouseY, pingAllRect)) {
            click(1.02f);
            RTConfigProxyManager.pingAllAsync();
            return;
        }
        if (inRect(mouseX, mouseY, clearPubRect)) {
            click(0.9f);
            RTConfigProxyManager.clearPublicProxies();
            return;
        }

        if (inRect(mouseX, mouseY, listRect)) {
            List<RTConfigProxyManager.ProxyEntry> proxies = RTConfigProxyManager.getProxies();
            float rowH = 34f;
            float contentH = proxies.size() * rowH;
            float barReserve = contentH > listRect[3] - 6f ? 10f : 0f;
            for (int i = 0; i < proxies.size(); i++) {
                float ry = listRect[1] + 4f + i * rowH - scrollY;
                float rx = listRect[0] + 6f;
                float rw = listRect[2] - 12f - barReserve;
                float rh = rowH - 4f;
                if (mouseY < ry || mouseY > ry + rh) continue;
                RTConfigProxyManager.ProxyEntry e = proxies.get(i);
                float bDelW = 20f;
                float bUseW = Math.min(48f, Math.max(38f, rw * 0.11f));
                float bPingW = Math.min(38f, Math.max(30f, rw * 0.09f));
                float[] rDel = {rx + rw - bDelW - 6f, ry + 5f, bDelW, rh - 10f};
                float[] rUse = {rDel[0] - bUseW - 4f, ry + 5f, bUseW, rh - 10f};
                float[] rPing = {rUse[0] - bPingW - 4f, ry + 5f, bPingW, rh - 10f};

                if (inRect(mouseX, mouseY, rDel)) {
                    click(0.86f);
                    RTConfigProxyManager.deleteProxy(e.id);
                } else if (inRect(mouseX, mouseY, rPing)) {
                    click(1.04f);
                    RTConfigProxyManager.pingProxyAsync(e);
                } else if (inRect(mouseX, mouseY, rUse) || (mouseX >= rx && mouseX <= rPing[0] - 6f)) {
                    click(1.1f);
                    if (RTConfigProxyManager.isEnabled() && e.id.equals(RTConfigProxyManager.getActiveProxyId())) {
                        RTConfigProxyManager.setEnabled(false);
                    } else {
                        RTConfigProxyManager.selectProxy(e.id);
                    }
                }
                return;
            }
        }
    }

    private void addFromInput() {
        boolean ru = RTConfigI18n.isRussian();
        RTConfigProxyManager.ProxyEntry added = RTConfigProxyManager.addOrParse(inputText, "", selectedType, "", "");
        if (added == null) {
            click(0.82f);
            localNote = ru ? "Неверный формат" : "Invalid format";
            return;
        }
        click(1.12f);
        inputText = "";
        localNote = (ru ? "Добавлен " : "Added ") + added.address();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (inputFocused) {
                inputFocused = false;
                return;
            }
            mc.displayGuiScreen(parentScreen);
            return;
        }
        if (!inputFocused) {
            super.keyTyped(typedChar, keyCode);
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            addFromInput();
            return;
        }
        if (keyCode == Keyboard.KEY_BACK) {
            if (!inputText.isEmpty()) {
                inputText = inputText.substring(0, inputText.length() - 1);
            }
            return;
        }
        if (keyCode == Keyboard.KEY_V && (Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL))) {
            try {
                Object clip = Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
                if (clip != null) {
                    String s = clip.toString().replace("\r", "").replace("\n", "").trim();
                    if (inputText.length() + s.length() > 140) {
                        s = s.substring(0, Math.max(0, 140 - inputText.length()));
                    }
                    inputText += s;
                }
            } catch (Throwable ignored) {
            }
            return;
        }
        if (typedChar >= 32 && typedChar < 127 && inputText.length() < 140) {
            inputText += typedChar;
        }
    }

    private static void setRect(float[] r, float x, float y, float w, float h) {
        r[0] = x;
        r[1] = y;
        r[2] = w;
        r[3] = h;
    }

    private static boolean inRect(int mx, int my, float[] r) {
        return mx >= r[0] && mx <= r[0] + r[2] && my >= r[1] && my <= r[1] + r[3];
    }

    private static void click(float pitch) {
        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(pitch);
    }
}
