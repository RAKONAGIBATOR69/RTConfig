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

    private int getGridCols() {
        float w = gridRect[2] > 10f ? gridRect[2] : Math.min(this.width - 48f, Math.max(272f, this.width * 0.84f - 28f));
        return w >= 460f ? 4 : (w >= 330f ? 3 : 2);
    }

    private void clampScroll() {
        List<RTConfigVersionManager.VersionEntry> list = RTConfigVersionManager.getVersionsByGroup(GROUP_IDS[selectedGroup]);
        int cols = getGridCols();
        int rows = (list.size() + cols - 1) / cols;
        float contentH = rows * 44f + 8f;
        float maxScroll = Math.max(0f, contentH - Math.max(40f, gridRect[3] - 6f));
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

        NanoVGHelper.INSTANCE.setupAndDraw(vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            ScissorHelper shHelper = ScissorHelper.INSTANCE;

            nvg.drawRect(vg, 0, 0, sw, sh, monoDark ? 0xB806070A : 0xAA0A0C12);
            nvg.drawRoundedRect(vg, px, py, panelW, panelH, monoDark ? 0xE60B0C10 : RTConfigTheme.bgMain(), 12f);
            nvg.drawHollowRoundRect(vg, px + 0.5f, py + 0.5f, panelW - 1f, panelH - 1f, monoDark ? 0x2EFFFFFF : RTConfigTheme.controlBorder(), 12f, 1.0f);

            // Header
            String titleTxt = ru ? "Менеджер версий" : "Version Manager";
            nvg.drawText(vg, titleTxt, px + 16f, py + 22f, RTConfigTheme.text100(), 13.5f, Fonts.BOLD);
            float titleW = nvg.getTextWidth(vg, titleTxt, 13.5f, Fonts.BOLD);
            String curVer = RTConfigVersionManager.getTargetName() + " (p" + RTConfigVersionManager.getTargetProtocol() + ")";
            nvg.drawText(vg, curVer, px + 26f + titleW, py + 22.5f,
                    RTConfigVersionManager.isOverrideEnabled() ? (monoDark ? 0xFFFFFFFF : RTConfigTheme.accentLight()) : RTConfigTheme.text60(), 9.2f, Fonts.SEMIBOLD);

            float doneW = Math.min(68f, Math.max(54f, panelW * 0.12f));
            float rstW = Math.min(92f, Math.max(70f, panelW * 0.17f));
            setRect(doneRect, px + panelW - doneW - 14f, py + 10f, doneW, 24f);
            setRect(resetRect, doneRect[0] - rstW - 6f, py + 10f, rstW, 24f);
            drawButton(nvg, vg, resetRect, ru ? "Сброс 1.8.9" : "Reset 1.8.9", false, inRect(mouseX, mouseY, resetRect));
            drawButton(nvg, vg, doneRect, ru ? "Готово" : "Done", false, inRect(mouseX, mouseY, doneRect));

            nvg.drawLine(vg, px + 12f, py + 42f, px + panelW - 12f, py + 42f, 0.9f, monoDark ? 0x20FFFFFF : RTConfigTheme.divider());

            // Mode banner
            boolean via = RTConfigVersionManager.isViaForgeDetected();
            float by = py + 50f;
            float bw = panelW - 28f;
            float bh = 25f;
            nvg.drawRoundedRect(vg, px + 14f, by, bw, bh, via ? 0x2422C55E : (monoDark ? 0x22FFFFFF : 0x22F59E0B), 7f);
            nvg.drawHollowRoundRect(vg, px + 14.5f, by + 0.5f, bw - 1f, bh - 1f, via ? 0x8022C55E : (monoDark ? 0x38FFFFFF : 0x77F59E0B), 7f, 0.9f);
            String banner = via
                    ? (ru ? "ViaForge найден — включён полный перевод пакетов." : "ViaForge detected — full packet translation is active.")
                    : (ru ? "Режим обхода handshake (до 26.3). Для полного входа на 1.13–26.3 поставьте ViaForge."
                          : "Handshake override mode (up to 26.3). Add ViaForge for full 1.13–26.3 packet translation.");
            Scissor bSc = shHelper.scissor(vg, px + 20f, by, bw - 12f, bh);
            nvg.drawText(vg, banner, px + 24f, by + 13f, via ? 0xFF86EFAC : (monoDark ? 0xFFD0D5DD : 0xFFFDE68A), 8.1f, Fonts.MEDIUM);
            shHelper.resetScissor(vg, bSc);

            // Group tabs
            float gy = py + 83f;
            float gx = px + 14f;
            for (int i = 0; i < GROUP_IDS.length; i++) {
                String lbl = (i == 0 && ru) ? "Все" : GROUP_LABELS[i];
                float tw = Math.max(46f, nvg.getTextWidth(vg, lbl, 8.4f, Fonts.SEMIBOLD) + 20f);
                setRect(groupRects[i], gx, gy, tw, 21f);
                drawButton(nvg, vg, groupRects[i], lbl, selectedGroup == i, inRect(mouseX, mouseY, groupRects[i]));
                gx += tw + 6f;
            }

            // Grid container
            float ly = py + 112f;
            float lh = Math.max(64f, panelH - 126f);
            setRect(gridRect, px + 14f, ly, panelW - 28f, lh);
            nvg.drawRoundedRect(vg, gridRect[0], gridRect[1], gridRect[2], gridRect[3], monoDark ? 0x9908090C : RTConfigTheme.bgSidebar(), 9f);
            nvg.drawHollowRoundRect(vg, gridRect[0] + 0.5f, gridRect[1] + 0.5f, gridRect[2] - 1f, gridRect[3] - 1f, monoDark ? 0x22FFFFFF : RTConfigTheme.divider(), 9f, 1f);

            List<RTConfigVersionManager.VersionEntry> list = RTConfigVersionManager.getVersionsByGroup(GROUP_IDS[selectedGroup]);
            clampScroll();

            int cols = getGridCols();
            int rows = (list.size() + cols - 1) / cols;
            float contentH = rows * 44f + 8f;
            boolean hasBar = contentH > gridRect[3] - 6f;
            float barReserve = hasBar ? 10f : 0f;

            Scissor sc = shHelper.scissor(vg, gridRect[0] + 2f, gridRect[1] + 2f, gridRect[2] - 4f, gridRect[3] - 4f);
            float pad = 8f;
            float gap = 7f;
            float cellW = (gridRect[2] - barReserve - pad * 2f - gap * (cols - 1)) / cols;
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

                if (monoDark && (isActive || isHov)) {
                    RTConfigMenuThemeFX.drawWhiteGlowBorder(nvg, vg, cx, cy, cellW, cellH, 7f, isActive ? 0.90f : 0.45f, 0xFFFFFFFF);
                }
                int bg = isActive
                        ? (monoDark ? 0xCC1B1E28 : RTConfigTheme.withAlpha(RTConfigTheme.accent(), 52))
                        : (isHov ? (monoDark ? 0xCC151820 : RTConfigTheme.controlHover()) : (monoDark ? 0xA80F1116 : RTConfigTheme.bgCard()));
                int bd = isActive
                        ? (monoDark ? 0xF0FFFFFF : RTConfigTheme.accent())
                        : (isHov ? (monoDark ? 0x66FFFFFF : RTConfigTheme.controlBorder()) : (monoDark ? 0x20FFFFFF : RTConfigTheme.divider()));
                nvg.drawRoundedRect(vg, cx, cy, cellW, cellH, bg, 7f);
                nvg.drawHollowRoundRect(vg, cx + 0.5f, cy + 0.5f, cellW - 1f, cellH - 1f, bd, 7f, isActive ? 1.25f : 0.95f);

                nvg.drawText(vg, v.name, cx + 10f, cy + 13.5f, isActive ? RTConfigTheme.text100() : RTConfigTheme.text90(), 10.2f, Fonts.BOLD);
                String tag = v.nativeVersion ? (ru ? "Родная" : "Native") : ("p" + v.protocol);
                int tagCol = v.nativeVersion ? 0xFF4ADE80 : (isActive ? (monoDark ? 0xFFEAECEF : RTConfigTheme.accentLight()) : RTConfigTheme.text50());
                nvg.drawText(vg, tag, cx + 10f, cy + 26.5f, tagCol, 7.6f, Fonts.MEDIUM);

                if (isActive) {
                    nvg.drawCircle(vg, cx + cellW - 11f, cy + 13f, 3.0f, monoDark ? 0xFFFFFFFF : RTConfigTheme.accentLight());
                } else if ("26.3".equals(v.name)) {
                    nvg.drawText(vg, "NEW", cx + cellW - 26f, cy + 13f, monoDark ? 0xFFD0D5DD : RTConfigTheme.accentLight(), 6.8f, Fonts.BOLD);
                }
            }
            shHelper.resetScissor(vg, sc);

            if (hasBar) {
                float trackX = gridRect[0] + gridRect[2] - 7f;
                float trackTop = gridRect[1] + 6f;
                float trackH = Math.max(16f, gridRect[3] - 12f);
                float thumbH = Math.max(18f, trackH * (gridRect[3] / contentH));
                float maxScroll = Math.max(1f, contentH - (gridRect[3] - 6f));
                float thumbTop = trackTop + (scrollY / maxScroll) * Math.max(0f, trackH - thumbH);
                RTConfigMenuThemeFX.drawGlassScrollbar(nvg, vg, trackX, trackTop, trackH, thumbTop, thumbH, false);
            }
        });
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
            int cols = getGridCols();
            int rows = (list.size() + cols - 1) / cols;
            float contentH = rows * 44f + 8f;
            float barReserve = contentH > gridRect[3] - 6f ? 10f : 0f;
            float pad = 8f;
            float gap = 7f;
            float cellW = (gridRect[2] - barReserve - pad * 2f - gap * (cols - 1)) / cols;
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
