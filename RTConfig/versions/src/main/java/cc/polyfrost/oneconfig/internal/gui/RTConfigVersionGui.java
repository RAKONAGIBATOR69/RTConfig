package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.RTConfigVersionManager;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.List;

/**
 * Clean NanoVG Version Manager screen for Minecraft 1.8.9 up to 26.3.
 * Auto-detects ViaForge for real packet translation; otherwise overrides C00Handshake protocol version.
 */
public class RTConfigVersionGui extends GuiScreen {
    private static final String[] GROUP_IDS = {"all", "legacy", "mid", "1.21", "26.x"};
    private static final String[] GROUP_LABELS = {"All", "1.7–1.12", "1.13–1.20", "1.21", "26.x"};

    private final GuiScreen parentScreen;
    private int selectedGroup = 0;
    private float scrollY = 0f;

    private final float[] resetRect = new float[4];
    private final float[] doneRect = new float[4];
    private final float[] gridRect = new float[4];
    private final float[][] groupRects = new float[GROUP_IDS.length][4];

    public RTConfigVersionGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        RTConfigVersionManager.init();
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
        List<RTConfigVersionManager.VersionEntry> list = RTConfigVersionManager.getVersionsByGroup(GROUP_IDS[selectedGroup]);
        int cols = 4;
        int rows = (list.size() + cols - 1) / cols;
        float contentH = rows * 44f + 8f;
        float maxScroll = Math.max(0f, contentH - Math.max(40f, gridRect[3] - 6f));
        if (scrollY < 0f) scrollY = 0f;
        if (scrollY > maxScroll) scrollY = maxScroll;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        final boolean ru = RTConfigI18n.isRussian();
        final float sw = this.width;
        final float sh = this.height;

        float panelW = Math.min(sw - 24f, 520f);
        float panelH = Math.min(sh - 24f, 340f);
        float px = (sw - panelW) * 0.5f;
        float py = (sh - panelH) * 0.5f;

        NanoVGHelper.INSTANCE.setupAndDraw(vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            ScissorHelper shHelper = ScissorHelper.INSTANCE;

            nvg.drawRect(vg, 0, 0, sw, sh, 0xAA0A0C12);
            nvg.drawRoundedRect(vg, px, py, panelW, panelH, RTConfigTheme.bgMain(), 10f);
            nvg.drawHollowRoundRect(vg, px + 0.5f, py + 0.5f, panelW - 1f, panelH - 1f, RTConfigTheme.controlBorder(), 10f, 1.0f);

            // Header
            nvg.drawText(vg, ru ? "Менеджер версий" : "Version Manager", px + 16f, py + 22f, RTConfigTheme.text100(), 13.5f, Fonts.BOLD);
            String curVer = RTConfigVersionManager.getTargetName() + " (p" + RTConfigVersionManager.getTargetProtocol() + ")";
            nvg.drawText(vg, curVer, px + 158f, py + 22.5f,
                    RTConfigVersionManager.isOverrideEnabled() ? RTConfigTheme.accentLight() : RTConfigTheme.text60(), 9.2f, Fonts.SEMIBOLD);

            setRect(doneRect, px + panelW - 72f, py + 10f, 58f, 24f);
            setRect(resetRect, px + panelW - 160f, py + 10f, 82f, 24f);
            drawButton(nvg, vg, resetRect, ru ? "Сброс 1.8.9" : "Reset 1.8.9", false, inRect(mouseX, mouseY, resetRect));
            drawButton(nvg, vg, doneRect, ru ? "Готово" : "Done", false, inRect(mouseX, mouseY, doneRect));

            nvg.drawLine(vg, px + 12f, py + 42f, px + panelW - 12f, py + 42f, 1f, RTConfigTheme.divider());

            // Mode banner
            boolean via = RTConfigVersionManager.isViaForgeDetected();
            float by = py + 50f;
            float bw = panelW - 28f;
            float bh = 26f;
            nvg.drawRoundedRect(vg, px + 14f, by, bw, bh, via ? 0x2622C55E : 0x22F59E0B, 6f);
            nvg.drawHollowRoundRect(vg, px + 14.5f, by + 0.5f, bw - 1f, bh - 1f, via ? 0x8822C55E : 0x77F59E0B, 6f, 0.9f);
            String banner = via
                    ? (ru ? "ViaForge найден — включён полный перевод пакетов." : "ViaForge detected — full packet translation is active.")
                    : (ru ? "Режим обхода handshake (до 26.3). Для полного входа на 1.13–26.3 поставьте ViaForge."
                          : "Handshake override mode (up to 26.3). Add ViaForge for full 1.13–26.3 packet translation.");
            nvg.drawText(vg, banner, px + 24f, by + 13.5f, via ? 0xFF86EFAC : 0xFFFDE68A, 8.1f, Fonts.MEDIUM);

            // Group tabs
            float gy = py + 84f;
            float gx = px + 14f;
            for (int i = 0; i < GROUP_IDS.length; i++) {
                String lbl = (i == 0 && ru) ? "Все" : GROUP_LABELS[i];
                float tw = Math.max(54f, nvg.getTextWidth(vg, lbl, 8.4f, Fonts.SEMIBOLD) + 22f);
                setRect(groupRects[i], gx, gy, tw, 21f);
                drawButton(nvg, vg, groupRects[i], lbl, selectedGroup == i, inRect(mouseX, mouseY, groupRects[i]));
                gx += tw + 6f;
            }

            // Grid container
            float ly = py + 114f;
            float lh = panelH - 128f;
            setRect(gridRect, px + 14f, ly, panelW - 28f, lh);
            nvg.drawRoundedRect(vg, gridRect[0], gridRect[1], gridRect[2], gridRect[3], RTConfigTheme.bgSidebar(), 7f);
            nvg.drawHollowRoundRect(vg, gridRect[0] + 0.5f, gridRect[1] + 0.5f, gridRect[2] - 1f, gridRect[3] - 1f, RTConfigTheme.divider(), 7f, 1f);

            List<RTConfigVersionManager.VersionEntry> list = RTConfigVersionManager.getVersionsByGroup(GROUP_IDS[selectedGroup]);
            clampScroll();

            Scissor sc = shHelper.scissor(vg, gridRect[0] + 2f, gridRect[1] + 2f, gridRect[2] - 4f, gridRect[3] - 4f);
            int cols = 4;
            float pad = 8f;
            float gap = 7f;
            float cellW = (gridRect[2] - pad * 2f - gap * (cols - 1)) / cols;
            float cellH = 37f;
            int activeProtocol = RTConfigVersionManager.getTargetProtocol();

            for (int i = 0; i < list.size(); i++) {
                RTConfigVersionManager.VersionEntry v = list.get(i);
                int col = i % cols;
                int row = i / cols;
                float cx = gridRect[0] + pad + col * (cellW + gap);
                float cy = gridRect[1] + pad + row * (cellH + gap) - scrollY;
                if (cy + cellH < gridRect[1] || cy > gridRect[1] + gridRect[3]) continue;

                boolean isActive = (v.protocol == activeProtocol);
                boolean isHov = mouseX >= cx && mouseX <= cx + cellW && mouseY >= cy && mouseY <= cy + cellH
                        && mouseY >= gridRect[1] && mouseY <= gridRect[1] + gridRect[3];

                int bg = isActive
                        ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), 52)
                        : (isHov ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard());
                int bd = isActive ? RTConfigTheme.accent() : (isHov ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());
                nvg.drawRoundedRect(vg, cx, cy, cellW, cellH, bg, 6f);
                nvg.drawHollowRoundRect(vg, cx + 0.5f, cy + 0.5f, cellW - 1f, cellH - 1f, bd, 6f, 1.0f);

                nvg.drawText(vg, v.name, cx + 10f, cy + 13.5f, isActive ? RTConfigTheme.text100() : RTConfigTheme.text90(), 10.2f, Fonts.BOLD);
                String tag = v.nativeVersion ? (ru ? "Родная" : "Native") : ("p" + v.protocol);
                int tagCol = v.nativeVersion ? 0xFF4ADE80 : (isActive ? RTConfigTheme.accentLight() : RTConfigTheme.text50());
                nvg.drawText(vg, tag, cx + 10f, cy + 26.5f, tagCol, 7.6f, Fonts.MEDIUM);

                if (isActive) {
                    nvg.drawCircle(vg, cx + cellW - 11f, cy + 13f, 3.2f, RTConfigTheme.accentLight());
                } else if ("26.3".equals(v.name)) {
                    nvg.drawText(vg, "NEW", cx + cellW - 26f, cy + 13f, RTConfigTheme.accentLight(), 6.8f, Fonts.BOLD);
                }
            }
            shHelper.resetScissor(vg, sc);
        });
    }

    private void drawButton(NanoVGHelper nvg, long vg, float[] r, String text, boolean active, boolean hov) {
        int bg = active ? RTConfigTheme.accent() : (hov ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard());
        int bd = active ? RTConfigTheme.accentLight() : (hov ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());
        int fg = active ? RTConfigTheme.onAccent(255) : (hov ? RTConfigTheme.text100() : RTConfigTheme.text85());
        nvg.drawRoundedRect(vg, r[0], r[1], r[2], r[3], bg, 5.5f);
        nvg.drawHollowRoundRect(vg, r[0] + 0.5f, r[1] + 0.5f, r[2] - 1f, r[3] - 1f, bd, 5.5f, 0.9f);
        nvg.drawCenteredText(vg, text, r[0] + r[2] * 0.5f, r[1] + r[3] * 0.5f + 0.4f, fg, 8.2f, Fonts.SEMIBOLD);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton != 0) return;

        if (inRect(mouseX, mouseY, doneRect)) {
            click(0.95f);
            mc.displayGuiScreen(parentScreen);
            return;
        }
        if (inRect(mouseX, mouseY, resetRect)) {
            click(0.98f);
            RTConfigVersionManager.resetToNative();
            return;
        }
        for (int i = 0; i < groupRects.length; i++) {
            if (inRect(mouseX, mouseY, groupRects[i])) {
                click(1.06f);
                selectedGroup = i;
                scrollY = 0f;
                return;
            }
        }
        if (inRect(mouseX, mouseY, gridRect)) {
            List<RTConfigVersionManager.VersionEntry> list = RTConfigVersionManager.getVersionsByGroup(GROUP_IDS[selectedGroup]);
            int cols = 4;
            float pad = 8f;
            float gap = 7f;
            float cellW = (gridRect[2] - pad * 2f - gap * (cols - 1)) / cols;
            float cellH = 37f;
            for (int i = 0; i < list.size(); i++) {
                int col = i % cols;
                int row = i / cols;
                float cx = gridRect[0] + pad + col * (cellW + gap);
                float cy = gridRect[1] + pad + row * (cellH + gap) - scrollY;
                if (mouseX >= cx && mouseX <= cx + cellW && mouseY >= cy && mouseY <= cy + cellH) {
                    click(1.1f);
                    RTConfigVersionManager.selectVersion(list.get(i));
                    return;
                }
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parentScreen);
            return;
        }
        super.keyTyped(typedChar, keyCode);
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
