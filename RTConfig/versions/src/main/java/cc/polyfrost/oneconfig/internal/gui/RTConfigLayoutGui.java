package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.Locale;

/**
 * Pure OneConfig NanoVG Vanilla HUD Layout Studio:
 * Drag, nudge, and mouse-wheel scale Chat, Tab List, F3 Debug, Scoreboard, BossBar, and Hotbar.
 */
public class RTConfigLayoutGui extends GuiScreen {
    private static final int ID_CHAT = 0;
    private static final int ID_TAB = 1;
    private static final int ID_F3 = 2;
    private static final int ID_SCOREBOARD = 3;
    private static final int ID_BOSSBAR = 4;
    private static final int ID_HOTBAR = 5;
    private static final int ELEMENT_COUNT = 6;
    private static final int GRID_STEP = 6;

    private static final int TB_SNAP = 0;
    private static final int TB_SAFE = 1;
    private static final int TB_RESET_SEL = 2;
    private static final int TB_RESET_ALL = 3;
    private static final int TB_DONE = 4;

    private final GuiScreen parentScreen;
    private int selectedElement = ID_CHAT;
    private boolean snapEnabled = true;
    private long confirmResetAllUntilMs = 0L;
    private boolean draggingMove = false;
    private boolean draggingResize = false;
    private int dragStartMouseX = 0;
    private int dragStartMouseY = 0;
    private float dragStartOffsetX = 0f;
    private float dragStartOffsetY = 0f;
    private float dragStartScale = 1f;

    private float tbX = 0f;
    private float tbY = 8f;
    private float tbW = 0f;
    private float tbH = 30f;
    private final float[][] tbBtns = new float[5][4];
    private boolean tbReady = false;

    public RTConfigLayoutGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        RTConfigInterfaceConfig.getInstance().save();
    }

    private void closeEditor() {
        RTConfigInterfaceConfig.getInstance().save();
        this.mc.displayGuiScreen(parentScreen);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            closeEditor();
            return;
        }
        if (keyCode == Keyboard.KEY_G) {
            snapEnabled = !snapEnabled;
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(snapEnabled ? 1.12f : 0.90f);
            return;
        }
        if (keyCode == Keyboard.KEY_S) {
            RTConfigInterfaceConfig.hudSafeZoneEnabled = !RTConfigInterfaceConfig.hudSafeZoneEnabled;
            RTConfigInterfaceConfig.getInstance().save();
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(RTConfigInterfaceConfig.hudSafeZoneEnabled ? 1.12f : 0.90f);
            return;
        }
        if (keyCode == Keyboard.KEY_R && selectedElement >= 0 && selectedElement < ELEMENT_COUNT) {
            setOffset(selectedElement, 0f, 0f);
            setScale(selectedElement, 1.0f);
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.90f);
            return;
        }
        if (selectedElement >= 0 && selectedElement < ELEMENT_COUNT) {
            float step = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT) ? 5f : 1f;
            float ox = getOffsetX(selectedElement);
            float oy = getOffsetY(selectedElement);
            if (keyCode == Keyboard.KEY_LEFT) { setOffset(selectedElement, ox - step, oy); return; }
            if (keyCode == Keyboard.KEY_RIGHT) { setOffset(selectedElement, ox + step, oy); return; }
            if (keyCode == Keyboard.KEY_UP) { setOffset(selectedElement, ox, oy - step); return; }
            if (keyCode == Keyboard.KEY_DOWN) { setOffset(selectedElement, ox, oy + step); return; }
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        final boolean ru = RTConfigI18n.isRussian();
        final int accent = RTConfigTheme.accent();
        final int accentLight = RTConfigTheme.accentLight();
        final int hovered = getHoveredElement(mouseX, mouseY);

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0x82060508);

            // Subtle grid & center alignment guides
            if (snapEnabled) {
                for (int gx = GRID_STEP * 4; gx < this.width; gx += GRID_STEP * 4) {
                    nvg.drawLine(vg, gx, 0, gx, this.height, 1.0f, RTConfigTheme.withAlpha(0xFFFFFFFF, 12));
                }
                for (int gy = GRID_STEP * 4; gy < this.height; gy += GRID_STEP * 4) {
                    nvg.drawLine(vg, 0, gy, this.width, gy, 1.0f, RTConfigTheme.withAlpha(0xFFFFFFFF, 12));
                }
            }
            boolean centerXAligned = false;
            boolean centerYAligned = false;
            if (selectedElement >= 0 && selectedElement < ELEMENT_COUNT) {
                float[] sb = getElementBounds(selectedElement);
                centerXAligned = Math.abs((sb[0] + sb[2] * 0.5f) - (this.width * 0.5f)) <= 4f;
                centerYAligned = Math.abs((sb[1] + sb[3] * 0.5f) - (this.height * 0.5f)) <= 4f;
            }
            nvg.drawLine(vg, this.width * 0.5f, 0f, this.width * 0.5f, this.height,
                    centerXAligned ? 1.8f : 1.1f,
                    centerXAligned ? RTConfigTheme.withAlpha(accentLight, 210) : RTConfigTheme.withAlpha(0xFFFFFFFF, 44));
            nvg.drawLine(vg, 0f, this.height * 0.5f, this.width, this.height * 0.5f,
                    centerYAligned ? 1.8f : 1.1f,
                    centerYAligned ? RTConfigTheme.withAlpha(accentLight, 210) : RTConfigTheme.withAlpha(0xFFFFFFFF, 44));

            int safeMargin = RTConfigInterfaceConfig.hudSafeZoneEnabled ? Math.max(0, RTConfigInterfaceConfig.hudSafeZoneMargin) : 0;
            if (safeMargin > 0) {
                float sx1 = safeMargin;
                float sy1 = safeMargin;
                float sx2 = Math.max(sx1 + 2f, this.width - safeMargin);
                float sy2 = Math.max(sy1 + 2f, this.height - safeMargin);
                int dashCol = 0x9934D399;
                for (float gx = sx1; gx < sx2; gx += 11f) {
                    float end = Math.min(sx2, gx + 6f);
                    nvg.drawLine(vg, gx, sy1, end, sy1, 1.1f, dashCol);
                    nvg.drawLine(vg, gx, sy2, end, sy2, 1.1f, dashCol);
                }
                for (float gy = sy1; gy < sy2; gy += 11f) {
                    float end = Math.min(sy2, gy + 6f);
                    nvg.drawLine(vg, sx1, gy, sx1, end, 1.1f, dashCol);
                    nvg.drawLine(vg, sx2, gy, sx2, end, 1.1f, dashCol);
                }
            }

            for (int id = 0; id < ELEMENT_COUNT; id++) {
                float[] box = getElementBounds(id);
                float bx = box[0];
                float by = box[1];
                float bw = box[2];
                float bh = box[3];

                boolean isSelected = (id == selectedElement);
                boolean isHovered = (id == hovered);
                int fillColor = isSelected
                        ? RTConfigTheme.withAlpha(accent, 42)
                        : (isHovered ? RTConfigTheme.withAlpha(accent, 22) : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 175));
                int borderColor = isSelected
                        ? accent
                        : (isHovered ? accentLight : RTConfigTheme.withAlpha(0xFFFFFFFF, 130));

                nvg.drawRoundedRect(vg, bx, by, bw, bh, fillColor, 6f);
                drawElementMockPreview(nvg, vg, id, bx, by, bw, bh);
                nvg.drawHollowRoundRect(vg, bx + 0.5f, by + 0.5f, bw - 1f, bh - 1f, borderColor, 6f, isSelected ? 1.5f : 1.0f);

                // Bottom-right resize grip
                if (isSelected || isHovered) {
                    nvg.drawRoundedRect(vg, bx + bw - 8f, by + bh - 8f, 7f, 7f, isSelected ? accent : accentLight, 2f);
                }

                // Floating label tag
                String label = getElementLabel(id) + "  •  " + String.format(Locale.US, "%.2fx", getScale(id));
                float tw = nvg.getTextWidth(vg, label, 9.5f, Fonts.SEMIBOLD) + 12f;
                float th = 14f;
                float tagX = Math.max(4f, Math.min(this.width - tw - 4f, bx + 2f));
                float tagY = (by > 62f) ? (by - th - 3f) : (by + bh + 3f);
                nvg.drawRoundedRect(vg, tagX, tagY, tw, th, RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 235), 4.5f);
                nvg.drawHollowRoundRect(vg, tagX, tagY, tw, th, isSelected ? accent : RTConfigTheme.controlBorder(), 4.5f, 0.9f);
                nvg.drawText(vg, label, tagX + 6f, tagY + th * 0.5f + 0.5f,
                        isSelected ? accentLight : RTConfigTheme.text90(), 9.5f, Fonts.SEMIBOLD);
            }

            // Top Pill Toolbar (5 buttons: Snap, Safe Zone, Reset Item, Reset All w/ 3s confirm, Done)
            boolean confirmingAll = System.currentTimeMillis() < confirmResetAllUntilMs;
            String[] labels = {
                    (ru ? "Сетка: " : "Snap: ") + (snapEnabled ? "ON" : "OFF"),
                    (ru ? "Рамка: " : "Safe: ") + (RTConfigInterfaceConfig.hudSafeZoneEnabled ? "ON" : "OFF"),
                    ru ? "Сброс эл-та" : "Reset Item",
                    confirmingAll ? (ru ? "Точно?" : "Confirm?") : (ru ? "Сбросить всё" : "Reset All"),
                    ru ? "Готово" : "Done"
            };
            float[] widths = new float[5];
            float gap = 5f;
            float totalW = 12f;
            for (int i = 0; i < 5; i++) {
                widths[i] = Math.max(64f, nvg.getTextWidth(vg, labels[i], 10f, Fonts.SEMIBOLD) + 18f);
                totalW += widths[i] + (i < 4 ? gap : 0f);
            }
            float maxW = this.width - 16f;
            float sDown = totalW > maxW ? (maxW / totalW) : 1f;
            tbW = totalW * sDown;
            tbX = (this.width - tbW) * 0.5f;
            tbY = 8f;
            tbH = 30f;

            RTConfigStudioWidgets.drawStudioPanel(vg, tbX, tbY, tbW, tbH, 9.5f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 244), RTConfigTheme.controlBorder());

            float cx = tbX + 6f * sDown;
            for (int i = 0; i < 5; i++) {
                float bw = widths[i] * sDown;
                float by = tbY + 4f;
                float bh = 22f;
                tbBtns[i][0] = cx;
                tbBtns[i][1] = by;
                tbBtns[i][2] = bw;
                tbBtns[i][3] = bh;
                boolean hov = inBox(mouseX, mouseY, cx, by, bw, bh);
                boolean hi = (i == TB_DONE) || (i == TB_SNAP && snapEnabled) || (i == TB_SAFE && RTConfigInterfaceConfig.hudSafeZoneEnabled);
                boolean dest = (i == TB_RESET_ALL);
                RTConfigStudioWidgets.drawStudioButton(vg, cx, by, bw, bh, 6f, labels[i],
                        10f * Math.max(0.85f, sDown), Fonts.SEMIBOLD, i != TB_RESET_SEL || selectedElement != -1,
                        hov, RTConfigStudioWidgets.smoothHover("ly_" + i, hov), hi, dest);
                cx += bw + gap * sDown;
            }
            tbReady = true;

            // Selected Element Inspector Capsule
            if (selectedElement >= 0 && selectedElement < ELEMENT_COUNT) {
                String info = String.format(Locale.US, "%s   |   X: %+.0f  Y: %+.0f   |   %.2fx",
                        getElementLabel(selectedElement),
                        getOffsetX(selectedElement),
                        getOffsetY(selectedElement),
                        getScale(selectedElement));
                float iw = Math.min(this.width - 20f, nvg.getTextWidth(vg, info, 10f, Fonts.MEDIUM) + 22f);
                float ix = (this.width - iw) * 0.5f;
                RTConfigStudioWidgets.drawStudioCard(vg, ix, 42f, iw, 18f, 6.5f,
                        RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 225), RTConfigTheme.controlBorder());
                nvg.drawCenteredText(vg, info, this.width * 0.5f, 51.5f, RTConfigTheme.text90(), 10f, Fonts.MEDIUM);
            }

            // Hint Capsule docked cleanly below top toolbar / inspector (leaves Hotbar unobstructed)
            String help = ru
                    ? "ЛКМ: двигать  •  Колёсико / Угол: масштаб  •  G: сетка  •  S: рамка  •  R / ПКМ: сброс"
                    : "LMB: Drag  •  Wheel / Corner: Resize  •  G: Snap  •  S: Safe  •  R / RMB: Reset";
            float helpFont = Math.min(9.2f, Math.max(7.2f, this.width / 58f));
            float hw = Math.min(this.width - 16f, nvg.getTextWidth(vg, help, helpFont, Fonts.MEDIUM) + 18f);
            float helpY = (selectedElement >= 0 && selectedElement < ELEMENT_COUNT) ? 63f : 42f;
            RTConfigStudioWidgets.drawStudioCard(vg, (this.width - hw) * 0.5f, helpY, hw, 16f, 6f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 218), RTConfigTheme.controlBorder());
            nvg.drawCenteredText(vg, help, this.width * 0.5f, helpY + 8.5f, RTConfigTheme.text75(), helpFont, Fonts.MEDIUM);
        });

        GlStateManager.color(1f, 1f, 1f, 1f);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawElementMockPreview(NanoVGHelper nvg, long vg, int id, float x, float y, float w, float h) {
        int accent = RTConfigTheme.accent();
        switch (id) {
            case ID_CHAT:
                if (h >= 34f) {
                    nvg.drawText(vg, "[BEDWARS] Bed destroyed!", x + 6f, y + h - 30f, 0xFFFF7A7A, 9.5f, Fonts.SEMIBOLD);
                    nvg.drawText(vg, "[MVP+] Alex: bridge mid", x + 6f, y + h - 19f, 0xFF8CFF9E, 9.5f, Fonts.MEDIUM);
                    nvg.drawText(vg, "Steve: gg wp", x + 6f, y + h - 8f, 0xFF9ED8FF, 9.5f, Fonts.MEDIUM);
                }
                break;
            case ID_TAB:
                if (h >= 34f) {
                    nvg.drawText(vg, "Steve", x + 10f, y + 18f, RTConfigTheme.text95(), 10f, Fonts.MEDIUM);
                    nvg.drawText(vg, "24ms", x + w - 36f, y + 18f, 0xFF55FF77, 10f, Fonts.SEMIBOLD);
                    nvg.drawText(vg, "Alex", x + 10f, y + 32f, RTConfigTheme.text95(), 10f, Fonts.MEDIUM);
                    nvg.drawText(vg, "58ms", x + w - 36f, y + 32f, 0xFF55FF77, 10f, Fonts.SEMIBOLD);
                }
                break;
            case ID_F3:
                if (h >= 28f) {
                    nvg.drawText(vg, "Minecraft 1.8.9 (240 fps)", x + 6f, y + 16f, RTConfigTheme.text90(), 9.5f, Fonts.MEDIUM);
                    nvg.drawText(vg, "XYZ: 128.4 / 64.0 / -256.2", x + 6f, y + 29f, RTConfigTheme.text80(), 9.5f, Fonts.MEDIUM);
                }
                break;
            case ID_SCOREBOARD:
                if (h >= 38f) {
                    nvg.drawCenteredText(vg, "BED WARS", x + w * 0.5f, y + 16f, 0xFFFFE066, 10.5f, Fonts.BOLD);
                    nvg.drawText(vg, "R Red: OK", x + 8f, y + 32f, 0xFFFF8888, 9.5f, Fonts.SEMIBOLD);
                    nvg.drawText(vg, "B Blue: OK", x + 8f, y + 45f, 0xFF88BBFF, 9.5f, Fonts.SEMIBOLD);
                }
                break;
            case ID_BOSSBAR:
                float barW = Math.max(20f, w - 16f);
                nvg.drawRoundedRect(vg, x + 8f, y + h - 8f, barW, 4.5f, 0xFF3A183D, 2.25f);
                nvg.drawRoundedRect(vg, x + 8f, y + h - 8f, barW * 0.74f, 4.5f, 0xFFD946EF, 2.25f);
                break;
            case ID_HOTBAR:
                int slots = 9;
                float slotW = Math.max(8f, (w - 8f) / slots);
                for (int s = 0; s < slots; s++) {
                    float sx = x + 4f + s * slotW;
                    nvg.drawRoundedRect(vg, sx + 1f, y + 3f, slotW - 2f, h - 6f,
                            s == 0 ? RTConfigTheme.withAlpha(accent, 140) : 0x33FFFFFF, 2.5f);
                }
                break;
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);

        if (mouseButton == 0 && tbReady && mouseY <= tbY + tbH + 4f && mouseX >= tbX - 4f && mouseX <= tbX + tbW + 4f) {
            for (int i = 0; i < 5; i++) {
                float[] r = tbBtns[i];
                if (inBox(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
                    if (i == TB_SNAP) {
                        snapEnabled = !snapEnabled;
                        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(snapEnabled ? 1.12f : 0.90f);
                    } else if (i == TB_SAFE) {
                        RTConfigInterfaceConfig.hudSafeZoneEnabled = !RTConfigInterfaceConfig.hudSafeZoneEnabled;
                        RTConfigInterfaceConfig.getInstance().save();
                        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(RTConfigInterfaceConfig.hudSafeZoneEnabled ? 1.12f : 0.90f);
                    } else if (i == TB_RESET_SEL && selectedElement != -1) {
                        setOffset(selectedElement, 0f, 0f);
                        setScale(selectedElement, 1.0f);
                        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.90f);
                    } else if (i == TB_RESET_ALL) {
                        long now = System.currentTimeMillis();
                        if (now < confirmResetAllUntilMs) {
                            confirmResetAllUntilMs = 0L;
                            RTConfigInterfaceConfig.resetAllLayouts();
                            RTConfigInterfaceConfig.getInstance().save();
                            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.84f);
                        } else {
                            confirmResetAllUntilMs = now + 3000L;
                            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.04f);
                        }
                    } else if (i == TB_DONE) {
                        RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.95f);
                        closeEditor();
                    }
                    return;
                }
            }
            return;
        }

        int hit = getHoveredElement(mouseX, mouseY);
        if (hit == -1) {
            selectedElement = -1;
            return;
        }

        selectedElement = hit;
        if (mouseButton == 1) {
            setOffset(hit, 0f, 0f);
            setScale(hit, 1.0f);
            return;
        }

        if (mouseButton == 0) {
            float[] box = getElementBounds(hit);
            boolean onResizeHandle = mouseX >= box[0] + box[2] - 12f && mouseY >= box[1] + box[3] - 12f;
            dragStartMouseX = mouseX;
            dragStartMouseY = mouseY;
            dragStartOffsetX = getOffsetX(hit);
            dragStartOffsetY = getOffsetY(hit);
            dragStartScale = getScale(hit);
            draggingResize = onResizeHandle;
            draggingMove = !onResizeHandle;
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        if (clickedMouseButton != 0 || selectedElement == -1) return;

        int dx = mouseX - dragStartMouseX;
        int dy = mouseY - dragStartMouseY;
        if (draggingMove) {
            float nextX = dragStartOffsetX + dx;
            float nextY = dragStartOffsetY + dy;
            if (snapEnabled) {
                nextX = Math.round(nextX / GRID_STEP) * (float) GRID_STEP;
                nextY = Math.round(nextY / GRID_STEP) * (float) GRID_STEP;
            }
            if (Math.abs(nextX) <= 5f && Math.abs(nextY) <= 5f) {
                nextX = 0f;
                nextY = 0f;
            }
            setOffset(selectedElement, nextX, nextY);
            if (RTConfigInterfaceConfig.hudSafeZoneEnabled && RTConfigInterfaceConfig.hudSafeZoneMargin > 0) {
                int m = RTConfigInterfaceConfig.hudSafeZoneMargin;
                float[] b = getElementBounds(selectedElement);
                float curX = getOffsetX(selectedElement);
                float curY = getOffsetY(selectedElement);
                float adjX = curX;
                float adjY = curY;
                if (b[0] < m) adjX += (m - b[0]);
                else if (b[0] + b[2] > this.width - m) adjX -= (b[0] + b[2] - (this.width - m));
                if (b[1] < m) adjY += (m - b[1]);
                else if (b[1] + b[3] > this.height - m) adjY -= (b[1] + b[3] - (this.height - m));
                if (adjX != curX || adjY != curY) {
                    setOffset(selectedElement, adjX, adjY);
                }
            }
        } else if (draggingResize) {
            float delta = (dx + dy) * 0.005f;
            setScale(selectedElement, dragStartScale + delta);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        draggingMove = false;
        draggingResize = false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            int mouseX = Mouse.getEventX() * this.width / Math.max(1, this.mc.displayWidth);
            int mouseY = this.height - Mouse.getEventY() * this.height / Math.max(1, this.mc.displayHeight) - 1;
            int target = getHoveredElement(mouseX, mouseY);
            if (target == -1) target = selectedElement;
            if (target != -1) {
                selectedElement = target;
                float step = wheel > 0 ? 0.05f : -0.05f;
                setScale(target, getScale(target) + step);
            }
        }
    }

    private int getHoveredElement(int mouseX, int mouseY) {
        for (int id = ELEMENT_COUNT - 1; id >= 0; id--) {
            float[] b = getElementBounds(id);
            if (mouseX >= b[0] && mouseX <= b[0] + b[2] && mouseY >= b[1] && mouseY <= b[1] + b[3]) {
                return id;
            }
        }
        return -1;
    }

    private float[] getElementBounds(int id) {
        float scale = getScale(id);
        float ox = getOffsetX(id);
        float oy = getOffsetY(id);
        switch (id) {
            case ID_CHAT: {
                float w = 220f * scale;
                float h = 90f * scale;
                return new float[]{ox + 2f, oy + (this.height - 48f) - h, w, h};
            }
            case ID_TAB: {
                float w = 220f * scale;
                float h = 84f * scale;
                return new float[]{ox + (this.width / 2f) - w / 2f, oy + 10f, w, h};
            }
            case ID_F3: {
                float w = 175f * scale;
                float h = 76f * scale;
                return new float[]{ox + 4f, oy + 4f, w, h};
            }
            case ID_SCOREBOARD: {
                float w = 124f * scale;
                float h = 110f * scale;
                return new float[]{ox + (this.width - 2f) - w, oy + (this.height / 2f) - h / 2f, w, h};
            }
            case ID_BOSSBAR: {
                float w = 182f * scale;
                float h = 24f * scale;
                return new float[]{ox + (this.width / 2f) - w / 2f, oy + 12f, w, h};
            }
            case ID_HOTBAR:
            default: {
                float w = 182f * scale;
                float h = 22f * scale;
                return new float[]{ox + (this.width / 2f) - w / 2f, oy + this.height - h, w, h};
            }
        }
    }

    private static String getElementLabel(int id) {
        boolean ru = RTConfigI18n.isRussian();
        switch (id) {
            case ID_CHAT: return ru ? "Чат" : "Chat";
            case ID_TAB: return "Tab";
            case ID_F3: return "F3 Debug";
            case ID_SCOREBOARD: return ru ? "Скорборд" : "Scoreboard";
            case ID_BOSSBAR: return ru ? "Боссбар" : "BossBar";
            case ID_HOTBAR: default: return ru ? "Хотбар" : "Hotbar";
        }
    }

    private static float getOffsetX(int id) {
        switch (id) {
            case ID_CHAT: return RTConfigInterfaceConfig.chatOffsetX;
            case ID_TAB: return RTConfigInterfaceConfig.tabOffsetX;
            case ID_F3: return RTConfigInterfaceConfig.f3OffsetX;
            case ID_SCOREBOARD: return RTConfigInterfaceConfig.scoreboardOffsetX;
            case ID_BOSSBAR: return RTConfigInterfaceConfig.bossBarOffsetX;
            case ID_HOTBAR: default: return RTConfigInterfaceConfig.hotbarOffsetX;
        }
    }

    private static float getOffsetY(int id) {
        switch (id) {
            case ID_CHAT: return RTConfigInterfaceConfig.chatOffsetY;
            case ID_TAB: return RTConfigInterfaceConfig.tabOffsetY;
            case ID_F3: return RTConfigInterfaceConfig.f3OffsetY;
            case ID_SCOREBOARD: return RTConfigInterfaceConfig.scoreboardOffsetY;
            case ID_BOSSBAR: return RTConfigInterfaceConfig.bossBarOffsetY;
            case ID_HOTBAR: default: return RTConfigInterfaceConfig.hotbarOffsetY;
        }
    }

    private static float getScale(int id) {
        switch (id) {
            case ID_CHAT: return RTConfigInterfaceConfig.chatScale;
            case ID_TAB: return RTConfigInterfaceConfig.tabScale;
            case ID_F3: return RTConfigInterfaceConfig.f3Scale;
            case ID_SCOREBOARD: return RTConfigInterfaceConfig.scoreboardScale;
            case ID_BOSSBAR: return RTConfigInterfaceConfig.bossBarScale;
            case ID_HOTBAR: default: return RTConfigInterfaceConfig.hotbarScale;
        }
    }

    private static void setOffset(int id, float x, float y) {
        switch (id) {
            case ID_CHAT:
                RTConfigInterfaceConfig.chatOffsetX = clamp(x, -400f, 600f);
                RTConfigInterfaceConfig.chatOffsetY = clamp(y, -400f, 300f);
                break;
            case ID_TAB:
                RTConfigInterfaceConfig.tabOffsetX = clamp(x, -500f, 500f);
                RTConfigInterfaceConfig.tabOffsetY = clamp(y, -200f, 400f);
                break;
            case ID_F3:
                RTConfigInterfaceConfig.f3OffsetX = clamp(x, -300f, 500f);
                RTConfigInterfaceConfig.f3OffsetY = clamp(y, -200f, 400f);
                break;
            case ID_SCOREBOARD:
                RTConfigInterfaceConfig.scoreboardOffsetX = clamp(x, -600f, 300f);
                RTConfigInterfaceConfig.scoreboardOffsetY = clamp(y, -300f, 300f);
                break;
            case ID_BOSSBAR:
                RTConfigInterfaceConfig.bossBarOffsetX = clamp(x, -500f, 500f);
                RTConfigInterfaceConfig.bossBarOffsetY = clamp(y, -100f, 400f);
                break;
            case ID_HOTBAR:
                RTConfigInterfaceConfig.hotbarOffsetX = clamp(x, -500f, 500f);
                RTConfigInterfaceConfig.hotbarOffsetY = clamp(y, -400f, 150f);
                break;
        }
    }

    private static void setScale(int id, float s) {
        float clamped = Math.round(clamp(s, 0.4f, id == ID_F3 ? 1.8f : 2.0f) * 20f) / 20f;
        switch (id) {
            case ID_CHAT: RTConfigInterfaceConfig.chatScale = clamped; break;
            case ID_TAB: RTConfigInterfaceConfig.tabScale = clamped; break;
            case ID_F3: RTConfigInterfaceConfig.f3Scale = clamped; break;
            case ID_SCOREBOARD: RTConfigInterfaceConfig.scoreboardScale = clamped; break;
            case ID_BOSSBAR: RTConfigInterfaceConfig.bossBarScale = clamped; break;
            case ID_HOTBAR: RTConfigInterfaceConfig.hotbarScale = clamped; break;
        }
    }

    private static float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
