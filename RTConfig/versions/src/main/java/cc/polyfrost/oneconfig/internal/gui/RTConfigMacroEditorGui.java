package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigTweaks;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ChatAllowedCharacters;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.List;

/**
 * Pure OneConfig NanoVG Custom Macros (+) Studio:
 * - Zero GuiTextField / GuiButton / fontRendererObj
 * - Inline NanoVG text inputs for Name & Command/Message, Keybind recorder (keys + mouse),
 *   ON/OFF switch, Cooldown slider, Add / Delete / Save buttons
 */
public class RTConfigMacroEditorGui extends GuiScreen {
    private static final int PANEL_W = 528;
    private static final int PANEL_H = 332;
    private static final int FIELD_NONE = 0;
    private static final int FIELD_NAME = 1;
    private static final int FIELD_CMD = 2;

    private final GuiScreen parentScreen;
    private int selectedIdx = 0;
    private int focusedField = FIELD_NONE;
    private boolean recordingKey = false;
    private boolean draggingCooldown = false;
    private int scrollOffset = 0;
    private String nameText = "";
    private String cmdText = "";

    public RTConfigMacroEditorGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        Keyboard.enableRepeatEvents(true);
        List<RTConfigTweaks.MacroEntry> list = RTConfigTweaks.INSTANCE.getMacros();
        if (list.isEmpty()) selectedIdx = -1;
        else if (selectedIdx < 0 || selectedIdx >= list.size()) selectedIdx = 0;
        loadFieldsFromSelected();
    }

    private RTConfigTweaks.MacroEntry getSelected() {
        List<RTConfigTweaks.MacroEntry> list = RTConfigTweaks.INSTANCE.getMacros();
        if (selectedIdx >= 0 && selectedIdx < list.size()) {
            return list.get(selectedIdx);
        }
        return null;
    }

    private void loadFieldsFromSelected() {
        RTConfigTweaks.MacroEntry cur = getSelected();
        if (cur != null) {
            nameText = cur.name != null ? cur.name : "";
            cmdText = cur.message != null ? cur.message : "";
        } else {
            nameText = "";
            cmdText = "";
        }
    }

    private void syncSelectedFromFields() {
        RTConfigTweaks.MacroEntry cur = getSelected();
        if (cur == null) return;
        cur.name = nameText;
        cur.message = cmdText;
        RTConfigTweaks.INSTANCE.saveMacros();
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        Keyboard.enableRepeatEvents(false);
        syncSelectedFromFields();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (recordingKey) {
            RTConfigTweaks.MacroEntry cur = getSelected();
            if (cur != null) {
                cur.keyCode = (keyCode == Keyboard.KEY_ESCAPE) ? 0 : keyCode;
                RTConfigTweaks.INSTANCE.saveMacros();
            }
            recordingKey = false;
            return;
        }

        if (focusedField != FIELD_NONE) {
            if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_RETURN) {
                focusedField = FIELD_NONE;
                syncSelectedFromFields();
                return;
            }
            if (keyCode == Keyboard.KEY_TAB) {
                focusedField = (focusedField == FIELD_NAME) ? FIELD_CMD : FIELD_NAME;
                return;
            }
            String val = (focusedField == FIELD_NAME) ? nameText : cmdText;
            int maxLen = (focusedField == FIELD_NAME) ? 32 : 120;
            if (keyCode == Keyboard.KEY_BACK) {
                if (!val.isEmpty()) val = val.substring(0, val.length() - 1);
            } else if (isKeyComboCtrlV(keyCode)) {
                String clip = GuiScreen.getClipboardString();
                if (clip != null && !clip.isEmpty()) {
                    for (int i = 0; i < clip.length() && val.length() < maxLen; i++) {
                        char ch = clip.charAt(i);
                        if (ChatAllowedCharacters.isAllowedCharacter(ch)) val += ch;
                    }
                }
            } else if (ChatAllowedCharacters.isAllowedCharacter(typedChar) && val.length() < maxLen) {
                val += typedChar;
            }
            if (focusedField == FIELD_NAME) nameText = val;
            else cmdText = val;
            syncSelectedFromFields();
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            syncSelectedFromFields();
            this.mc.displayGuiScreen(parentScreen);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private float uiScale() {
        return RTConfigStudioWidgets.computeStudioScale(this.width, this.height, PANEL_W, PANEL_H, 24f);
    }

    private int localX(int rawX) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawX, RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, s), s);
    }

    private int localY(int rawY) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawY, RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, s), s);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        final boolean ru = RTConfigI18n.isRussian();
        final int accent = RTConfigTheme.accent();
        final float scale = uiScale();
        final float tx = RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, scale);
        final float ty = RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, scale);
        final int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, tx, scale);
        final int my = RTConfigStudioWidgets.toStudioMouse(mouseY, ty, scale);
        final int left = 0;
        final int top = 0;

        if (draggingCooldown) {
            RTConfigTweaks.MacroEntry cur = getSelected();
            if (cur != null) {
                int rx = left + 228;
                int rw = 280;
                float frac = Math.max(0f, Math.min(1f, (mx - rx) / (float) rw));
                cur.cooldownMs = Math.round((frac * 3000f) / 100f) * 100;
            }
        }

        final RTConfigTweaks.MacroEntry cur = getSelected();
        final List<RTConfigTweaks.MacroEntry> list = RTConfigTweaks.INSTANCE.getMacros();
        final boolean caretOn = ((System.currentTimeMillis() / 500L) % 2L) == 0L;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0xA2060508);
            nvg.translate(vg, tx, ty);
            nvg.scale(vg, scale, scale);

            RTConfigStudioWidgets.drawStudioPanel(vg, left, top, PANEL_W, PANEL_H, 16f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 248), RTConfigTheme.controlBorder());

            RTConfigStudioWidgets.drawStudioHeader(vg, left, top, PANEL_W, SVGs.NOTE_PENCIL_BOLD,
                    ru ? "Редактор ChatMacros" : "ChatMacros Editor",
                    ru ? "Бинды сообщений и команд с КД (включая стоковые GL и GG)" : "Bind chat messages or commands with cooldowns (includes stock GL & GG)");

            boolean doneHov = inBox(mx, my, left + PANEL_W - 102, top + 15, 86, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, left + PANEL_W - 102, top + 15, 86, 24, 7f,
                    ru ? "Готово" : "Done", 11f, Fonts.SEMIBOLD, true, doneHov,
                    RTConfigStudioWidgets.smoothHover("mc_done", doneHov), true, false);

            // Left Macro List
            int listX = left + 16;
            int listY = top + 64;
            int listW = 196;
            int listH = 222;
            RTConfigStudioWidgets.drawStudioCard(vg, listX, listY, listW, listH, 10f, RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());

            if (list.isEmpty()) {
                nvg.drawCenteredText(vg, ru ? "Нет макросов" : "No macros yet", listX + listW * 0.5f, listY + 96, RTConfigTheme.text60(), 11f, Fonts.MEDIUM);
                nvg.drawCenteredText(vg, ru ? "Нажмите + ниже" : "Click + below", listX + listW * 0.5f, listY + 114, RTConfigTheme.accentLight(), 10.5f, Fonts.SEMIBOLD);
            } else {
                for (int row = 0; row < 6; row++) {
                    int idx = scrollOffset + row;
                    if (idx >= list.size()) break;
                    RTConfigTweaks.MacroEntry m = list.get(idx);
                    float ry = listY + 6 + row * 35f;
                    boolean active = (idx == selectedIdx);
                    boolean hov = inBox(mx, my, listX + 6, ry, listW - 12, 31);
                    int cardFill = active
                            ? RTConfigTheme.blend(RTConfigTheme.controlNormal(), accent, 0.25f)
                            : (hov ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal());
                    RTConfigStudioWidgets.drawStudioCard(vg, listX + 6, ry, listW - 12, 31, 6.5f,
                            cardFill, active ? accent : RTConfigTheme.controlBorder());
                    String title = (m.name == null || m.name.isEmpty()) ? ("Macro #" + (idx + 1)) : m.name;
                    nvg.drawText(vg, title, listX + 14, ry + 11f, RTConfigTheme.text100(), 10.5f, Fonts.SEMIBOLD);
                    String sub = "[" + RTConfigTweaks.formatKeyCode(m.keyCode) + "] " + (m.message == null ? "" : m.message);
                    if (sub.length() > 26) sub = sub.substring(0, 24) + "..";
                    nvg.drawText(vg, sub, listX + 14, ry + 23f, m.enabled ? RTConfigTheme.text60() : RTConfigTheme.text50(), 9.2f, Fonts.REGULAR);
                }
            }

            boolean addHov = inBox(mx, my, listX, top + 294, listW, 24);
            RTConfigStudioWidgets.drawStudioButton(vg, listX, top + 294, listW, 24, 7f,
                    ru ? "+ Добавить макрос" : "+ Add Macro", 11f, Fonts.SEMIBOLD, true, addHov,
                    RTConfigStudioWidgets.smoothHover("mc_add", addHov), true, false);

            // Right Editor Panel
            int rx = left + 228;
            int rw = 280;

            if (cur == null) {
                RTConfigStudioWidgets.drawStudioCard(vg, rx, listY, rw, listH, 10f, RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());
                nvg.drawCenteredText(vg, ru ? "Создайте макрос слева" : "Add a macro on the left",
                        rx + rw * 0.5f, listY + listH * 0.5f, RTConfigTheme.text60(), 11.5f, Fonts.MEDIUM);
            } else {
                nvg.drawText(vg, ru ? "Название макроса:" : "Macro Name:", rx, top + 72, RTConfigTheme.text85(), 10.5f, Fonts.MEDIUM);
                RTConfigStudioWidgets.drawStudioTextField(vg, rx, top + 82, rw, 24,
                        nameText, ru ? "Например: Быстрый Hub" : "e.g. Quick Hub",
                        focusedField == FIELD_NAME, caretOn);

                nvg.drawText(vg, ru ? "Команда / Сообщение в чат:" : "Command / Chat Message:", rx, top + 120, RTConfigTheme.text85(), 10.5f, Fonts.MEDIUM);
                RTConfigStudioWidgets.drawStudioTextField(vg, rx, top + 130, rw, 24,
                        cmdText, "/hub", focusedField == FIELD_CMD, caretOn);

                // Keybind Button
                String keyStr = recordingKey ? (ru ? "Нажмите клавишу..." : "Press key...") : RTConfigTweaks.formatKeyCode(cur.keyCode);
                boolean hBind = inBox(mx, my, rx, top + 168, rw, 24);
                RTConfigStudioWidgets.drawStudioButton(vg, rx, top + 168, rw, 24, 7f,
                        (ru ? "Клавиша: " : "Keybind: ") + keyStr, 11f, Fonts.SEMIBOLD, true, hBind,
                        RTConfigStudioWidgets.smoothHover("mc_bind", hBind), recordingKey, false);

                // State Switch Card
                RTConfigStudioWidgets.drawStudioCard(vg, rx, top + 202, rw, 26, 7f, RTConfigTheme.bgCard(), RTConfigTheme.controlBorder());
                nvg.drawText(vg, ru ? "Статус макроса" : "Macro Enabled", rx + 10, top + 215.5f, RTConfigTheme.text90(), 10.8f, Fonts.MEDIUM);
                boolean hSw = inBox(mx, my, rx, top + 202, rw, 26);
                RTConfigStudioWidgets.drawStudioSwitch(vg, rx + rw - 44, top + 206, cur.enabled, hSw);

                // Cooldown Slider
                int cdY = top + 242;
                nvg.drawText(vg, (ru ? "Задержка (КД): " : "Cooldown: ") + cur.cooldownMs + " ms",
                        rx, cdY, RTConfigTheme.text85(), 10.5f, Fonts.MEDIUM);
                boolean hCd = inBox(mx, my, rx - 4, cdY + 7, rw + 8, 16);
                RTConfigStudioWidgets.drawStudioSlider(vg, rx, cdY, rw, cdY + 15f,
                        Math.max(0f, Math.min(1f, cur.cooldownMs / 3000f)), hCd, draggingCooldown);

                // Delete & Save
                int bw = (rw - 8) / 2;
                boolean hDel = inBox(mx, my, rx, top + 294, bw, 24);
                RTConfigStudioWidgets.drawStudioButton(vg, rx, top + 294, bw, 24, 7f,
                        ru ? "Удалить" : "Delete", 11f, Fonts.SEMIBOLD, true, hDel,
                        RTConfigStudioWidgets.smoothHover("mc_del", hDel), false, true);

                boolean hSav = inBox(mx, my, rx + bw + 8, top + 294, bw, 24);
                RTConfigStudioWidgets.drawStudioButton(vg, rx + bw + 8, top + 294, bw, 24, 7f,
                        ru ? "Сохранить" : "Save", 11f, Fonts.SEMIBOLD, true, hSav,
                        RTConfigStudioWidgets.smoothHover("mc_sav", hSav), true, false);
            }
            nvg.resetTransform(vg);
        });

        GlStateManager.color(1f, 1f, 1f, 1f);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (recordingKey) {
            RTConfigTweaks.MacroEntry cur = getSelected();
            if (cur != null) {
                cur.keyCode = mouseButton - 100;
                RTConfigTweaks.INSTANCE.saveMacros();
            }
            recordingKey = false;
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);

        if (mouseButton != 0) return;

        int mx = localX(mouseX);
        int my = localY(mouseY);
        boolean ru = RTConfigI18n.isRussian();
        int left = 0;
        int top = 0;

        if (inBox(mx, my, left + PANEL_W - 102, top + 15, 86, 24)) {
            syncSelectedFromFields();
            this.mc.displayGuiScreen(parentScreen);
            return;
        }

        int listX = left + 16;
        int listY = top + 64;
        int listW = 196;

        if (inBox(mx, my, listX, top + 294, listW, 24)) {
            syncSelectedFromFields();
            int num = RTConfigTweaks.INSTANCE.getMacros().size() + 1;
            RTConfigTweaks.INSTANCE.addMacro((ru ? "Макрос #" : "Macro #") + num, "/l", 0);
            selectedIdx = RTConfigTweaks.INSTANCE.getMacros().size() - 1;
            if (selectedIdx >= 6) scrollOffset = selectedIdx - 5;
            recordingKey = false;
            focusedField = FIELD_NAME;
            loadFieldsFromSelected();
            return;
        }

        List<RTConfigTweaks.MacroEntry> list = RTConfigTweaks.INSTANCE.getMacros();
        for (int row = 0; row < 6; row++) {
            int idx = scrollOffset + row;
            if (idx >= list.size()) break;
            float ry = listY + 6 + row * 35f;
            if (inBox(mx, my, listX + 6, ry, listW - 12, 31)) {
                syncSelectedFromFields();
                selectedIdx = idx;
                focusedField = FIELD_NONE;
                recordingKey = false;
                loadFieldsFromSelected();
                return;
            }
        }

        RTConfigTweaks.MacroEntry cur = getSelected();
        if (cur == null) return;

        int rx = left + 228;
        int rw = 280;

        if (inBox(mx, my, rx, top + 82, rw, 24)) {
            focusedField = FIELD_NAME;
            return;
        }
        if (inBox(mx, my, rx, top + 130, rw, 24)) {
            focusedField = FIELD_CMD;
            return;
        }
        focusedField = FIELD_NONE;

        if (inBox(mx, my, rx, top + 168, rw, 24)) {
            recordingKey = !recordingKey;
            return;
        }
        if (inBox(mx, my, rx, top + 202, rw, 26)) {
            cur.enabled = !cur.enabled;
            syncSelectedFromFields();
            return;
        }
        int cdY = top + 242;
        if (inBox(mx, my, rx - 4, cdY + 5, rw + 8, 20)) {
            draggingCooldown = true;
            float frac = Math.max(0f, Math.min(1f, (mx - rx) / (float) rw));
            cur.cooldownMs = Math.round((frac * 3000f) / 100f) * 100;
            return;
        }
        int bw = (rw - 8) / 2;
        if (inBox(mx, my, rx, top + 294, bw, 24)) {
            RTConfigTweaks.INSTANCE.removeMacro(selectedIdx);
            int size = RTConfigTweaks.INSTANCE.getMacros().size();
            selectedIdx = size == 0 ? -1 : Math.min(selectedIdx, size - 1);
            scrollOffset = Math.max(0, Math.min(scrollOffset, Math.max(0, size - 6)));
            recordingKey = false;
            loadFieldsFromSelected();
            return;
        }
        if (inBox(mx, my, rx + bw + 8, top + 294, bw, 24)) {
            syncSelectedFromFields();
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        if (draggingCooldown) {
            draggingCooldown = false;
            RTConfigTweaks.INSTANCE.saveMacros();
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            int maxScroll = Math.max(0, RTConfigTweaks.INSTANCE.getMacros().size() - 6);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + (wheel < 0 ? 1 : -1)));
        }
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
