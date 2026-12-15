/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 *   OneConfig is licensed under the terms of version 3 of the GNU Lesser
 * General Public License as published by the Free Software Foundation, AND
 * under the Additional Terms Applicable to OneConfig, as published by Polyfrost,
 * either version 1.0 of the Additional Terms, or (at your option) any later
 * version.
 *
 *   This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 * License.  If not, see <https://www.gnu.org/licenses/>. You should
 * have also received a copy of the Additional Terms Applicable
 * to OneConfig, as published by Polyfrost. If not, see
 * <https://polyfrost.cc/legal/oneconfig/additional-terms>
 */

package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.config.annotations.HUD;
import cc.polyfrost.oneconfig.gui.GuiPause;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.hud.Position;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.config.core.ConfigCore;
import cc.polyfrost.oneconfig.internal.hud.HudCore;
import cc.polyfrost.oneconfig.internal.hud.utils.GrabOffset;
import cc.polyfrost.oneconfig.internal.hud.utils.SnappingLine;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.universal.UGraphics;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.libs.universal.UScreen;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.renderer.asset.NVGAsset;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.MathUtils;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public class HudGui extends UScreen implements GuiPause {
    private static final int SNAPPING_DISTANCE = 10;
    private static final int TB_BTN_COUNT = 8;
    private static final int TB_SNAP = 0;
    private static final int TB_GRID = 1;
    private static final int TB_SAFEZONE = 2;
    private static final int TB_UNDO = 3;
    private static final int TB_RESET = 4;
    private static final int TB_COPY_FPS = 5;
    private static final int TB_VANILLA_LAYOUT = 6;
    private static final int TB_DONE = 7;

    private final HashMap<Hud, GrabOffset> editingHuds = new HashMap<>();
    private final Deque<Map<Hud, float[]>> undoStack = new ArrayDeque<>();
    private boolean isDragging;
    private boolean isSelecting;
    private float selectX;
    private float selectY;
    private boolean isScaling;
    private boolean snapEnabled = true;
    private boolean gridEnabled = false;
    private long lastWheelUndoMs = 0L;
    private Hud lastClickedHud = null;
    private long lastClickTimeMs = 0L;
    private boolean suppressReturnGui = false;

    private float toolbarX = 0f;
    private float toolbarY = 8f;
    private float toolbarW = 0f;
    private float toolbarH = 30f;
    private final float[][] toolbarBtnRects = new float[TB_BTN_COUNT][4];
    private boolean toolbarRectsReady = false;

    public HudGui() {
        super();
    }

    @Override
    public void initScreen(int width, int height) {
        HudCore.editing = true;
        UKeyboard.allowRepeatEvents(true);
        super.initScreen(width, height);
    }

    @Override
    public void onDrawScreen(@NotNull UMatrixStack matrixStack, int mouseX, int mouseY, float partialTicks) {
        final NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;
        final float scaledW = Math.max(320f, UResolution.getScaledWidth());
        final float scaledH = Math.max(200f, UResolution.getScaledHeight());

        double wheel = Platform.getMousePlatform().getDWheel();
        if (wheel != 0.0) {
            handleScrollWheel(wheel, mouseX, mouseY);
        }

        int lineWidth = Math.max(1, Math.round(Math.min(UResolution.getWindowWidth() / 1920f, UResolution.getWindowHeight() / 1080f)));
        if (isDragging) {
            nanoVGHelper.setupAndDraw(vg -> setHudPositions(vg, mouseX, mouseY, snapEnabled, true, lineWidth));
        } else if (isSelecting) {
            getHudsInRegion(selectX, selectY, mouseX, mouseY);
        } else if (isScaling && editingHuds.size() == 1) {
            nanoVGHelper.setupAndDraw(vg -> {
                Hud hud = (Hud) editingHuds.keySet().toArray()[0];
                Position position = hud.position;
                float rawWidth = snapEnabled ? getXSnapping(vg, lineWidth, mouseX, position.getWidth(), false) : mouseX;
                float baseW = Math.max(1f, position.getWidth() / Math.max(0.1f, hud.getScale()));
                hud.setScale(MathUtils.clamp((rawWidth - position.getX()) / baseW, 0.35f, 4.0f), true);
            });
        }

        final int accent = RTConfigTheme.accent();
        final int accentLight = RTConfigTheme.accentLight();
        final boolean ru = RTConfigI18n.isRussian();

        // Draw HUD contents + themed highlights
        Hud hoveredHud = findHudAt(mouseX, mouseY);
        for (Hud hud : HudCore.huds.values()) {
            if (!hud.isEnabled()) continue;
            UGraphics.enableAlpha();
            UGraphics.enableBlend();
            hud.drawAll(matrixStack, true);
        }

        nanoVGHelper.setupAndDraw(true, vg -> {
            // Light scrim so HUD cards and alignment guides remain crisp without heavy dark frame
            nanoVGHelper.drawRect(vg, 0f, 0f, scaledW, scaledH, 0x16000000);

            if (gridEnabled) {
                int gridLine = RTConfigTheme.withAlpha(0xFFFFFFFF, 24);
                int centerLine = RTConfigTheme.withAlpha(accent, 72);
                for (float gx = 24f; gx < scaledW; gx += 24f) {
                    nanoVGHelper.drawLine(vg, gx, 0f, gx, scaledH, 0.8f, gridLine);
                }
                for (float gy = 24f; gy < scaledH; gy += 24f) {
                    nanoVGHelper.drawLine(vg, 0f, gy, scaledW, gy, 0.8f, gridLine);
                }
                nanoVGHelper.drawLine(vg, scaledW * 0.5f, 0f, scaledW * 0.5f, scaledH, 1.0f, centerLine);
                nanoVGHelper.drawLine(vg, 0f, scaledH * 0.5f, scaledW, scaledH * 0.5f, 1.0f, centerLine);
            }

            int safeMargin = getSafeZoneMargin();
            if (safeMargin > 0) {
                drawDashedSafeZone(nanoVGHelper, vg, scaledW, scaledH, safeMargin, ru);
            }

            for (Map.Entry<Map.Entry<Field, Object>, Hud> entry : HudCore.huds.entrySet()) {
                Hud hud = entry.getValue();
                if (hud == null || !hud.isEnabled()) continue;
                Position position = hud.position;
                float hx = position.getX();
                float hy = position.getY();
                float hw = position.getWidth();
                float hh = position.getHeight();
                boolean selected = editingHuds.containsKey(hud);
                boolean hovered = (hud == hoveredHud);
                boolean locked = hud.isLocked();

                if (locked) {
                    nanoVGHelper.drawRoundedRect(vg, hx, hy, hw, hh, RTConfigTheme.withAlpha(0xFFE53935, 48), 4f);
                } else if (selected) {
                    nanoVGHelper.drawRoundedRect(vg, hx, hy, hw, hh, RTConfigTheme.withAlpha(accent, 40), 4f);
                } else if (hovered) {
                    nanoVGHelper.drawRoundedRect(vg, hx, hy, hw, hh, RTConfigTheme.withAlpha(accent, 22), 4f);
                }

                int borderColor = locked
                        ? RTConfigTheme.withAlpha(0xFFE53935, 220)
                        : (selected ? accent : (hovered ? RTConfigTheme.withAlpha(accentLight, 210) : RTConfigTheme.withAlpha(0xFFFFFFFF, 120)));
                nanoVGHelper.drawHollowRoundRect(vg, hx - 0.5f, hy - 0.5f, hw + 1f, hh + 1f, borderColor, 4f, selected ? 1.35f : 0.95f);

                if (selected && !locked) {
                    // Crisp 4-corner L-brackets for precision alignment feel
                    float arm = Math.min(7f, Math.min(hw, hh) * 0.35f);
                    float bx1 = hx - 1.5f;
                    float by1 = hy - 1.5f;
                    float bx2 = hx + hw + 1.5f;
                    float by2 = hy + hh + 1.5f;
                    int cornerCol = accentLight;
                    nanoVGHelper.drawLine(vg, bx1, by1, bx1 + arm, by1, 1.8f, cornerCol);
                    nanoVGHelper.drawLine(vg, bx1, by1, bx1, by1 + arm, 1.8f, cornerCol);
                    nanoVGHelper.drawLine(vg, bx2 - arm, by1, bx2, by1, 1.8f, cornerCol);
                    nanoVGHelper.drawLine(vg, bx2, by1, bx2, by1 + arm, 1.8f, cornerCol);
                    nanoVGHelper.drawLine(vg, bx1, by2, bx1 + arm, by2, 1.8f, cornerCol);
                    nanoVGHelper.drawLine(vg, bx1, by2 - arm, bx1, by2, 1.8f, cornerCol);
                }

                if (selected && editingHuds.size() == 1 && !locked) {
                    boolean handleHov = mouseX >= position.getRightX() - 7 && mouseX <= position.getRightX() + 7
                            && mouseY >= position.getBottomY() - 7 && mouseY <= position.getBottomY() + 7;
                    float hSize = handleHov ? 9f : 8f;
                    float rx = hx + hw - hSize * 0.5f;
                    float ry = hy + hh - hSize * 0.5f;
                    if (handleHov || isScaling) {
                        nanoVGHelper.drawCircle(vg, hx + hw, hy + hh, 7f, RTConfigTheme.withAlpha(accent, 80));
                    }
                    nanoVGHelper.drawRoundedRect(vg, rx, ry, hSize, hSize, handleHov ? accentLight : accent, 2.5f);
                    nanoVGHelper.drawHollowRoundRect(vg, rx, ry, hSize, hSize, 0xFFFFFFFF, 2.5f, 0.9f);
                }

                if (selected || hovered) {
                    String hudName = resolveHudName(entry.getKey(), hud);
                    String tag = hudName + "  •  " + Math.round(hx) + ", " + Math.round(hy) + "  •  " + String.format(Locale.US, "%.2fx", hud.getScale());
                    float tw = nanoVGHelper.getTextWidth(vg, tag, 9.5f, Fonts.SEMIBOLD) + 12f;
                    float th = 14f;
                    float tx = MathUtils.clamp(hx, 6f, Math.max(6f, scaledW - tw - 6f));
                    float ty = (hy > 54f) ? (hy - th - 4f) : (hy + hh + 4f);
                    nanoVGHelper.drawRoundedRect(vg, tx, ty, tw, th, RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 235), 4.5f);
                    nanoVGHelper.drawHollowRoundRect(vg, tx, ty, tw, th, selected ? accent : RTConfigTheme.controlBorder(), 4.5f, 0.9f);
                    nanoVGHelper.drawText(vg, tag, tx + 6f, ty + th * 0.5f + 0.5f,
                            selected ? accentLight : RTConfigTheme.text90(), 9.5f, Fonts.SEMIBOLD);
                }
            }

            if (isSelecting) {
                float rx = Math.min(selectX, mouseX);
                float ry = Math.min(selectY, mouseY);
                float rw = Math.abs(mouseX - selectX);
                float rh = Math.abs(mouseY - selectY);
                nanoVGHelper.drawRoundedRect(vg, rx, ry, rw, rh, RTConfigTheme.withAlpha(accent, 44), 4f);
                nanoVGHelper.drawHollowRoundRect(vg, rx, ry, rw, rh, RTConfigTheme.withAlpha(accent, 210), 4f, 1.1f);
            }

            // Pure NanoVG Top Pill Toolbar
            drawToolbar(nanoVGHelper, vg, scaledW, scaledH, mouseX, mouseY, ru, accent);
        });
    }

    private void drawToolbar(NanoVGHelper nvg, long vg, float scaledW, float scaledH, int mouseX, int mouseY, boolean ru, int accent) {
        boolean narrow = scaledW < 560f;
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        boolean safeZoneOn = bridge != null && bridge.isHudSafeZoneEnabled();
        String[] labels = {
                (ru ? (narrow ? "Прив: " : "Привязка: ") : "Snap: ") + (snapEnabled ? "ON" : "OFF"),
                (ru ? "Сетка: " : "Grid: ") + (gridEnabled ? "ON" : "OFF"),
                (ru ? "Зона: " : "Safe: ") + (safeZoneOn ? "ON" : "OFF"),
                ru ? ("Отмена" + (undoStack.isEmpty() ? "" : " (" + undoStack.size() + ")")) : ("Undo" + (undoStack.isEmpty() ? "" : " (" + undoStack.size() + ")")),
                editingHuds.isEmpty() ? (ru ? (narrow ? "Сброс" : "Сбросить все") : (narrow ? "Reset" : "Reset All")) : (ru ? "Сбросить" : "Reset"),
                ru ? "Стиль FPS" : "Copy FPS",
                ru ? (narrow ? "Макет" : "Макет HUD") : (narrow ? "Layout" : "Vanilla Layout"),
                ru ? "Готово" : "Done"
        };

        float[] btnWidths = new float[TB_BTN_COUNT];
        float padH = narrow ? 10f : 14f;
        float gap = narrow ? 3.5f : 5f;
        float fontBase = narrow ? 9.2f : 9.8f;
        float totalW = 10f;
        for (int i = 0; i < TB_BTN_COUNT; i++) {
            float measured = nvg.getTextWidth(vg, labels[i], fontBase, Fonts.SEMIBOLD) + padH;
            btnWidths[i] = Math.max(narrow ? 44f : 54f, measured);
            totalW += btnWidths[i];
            if (i < TB_BTN_COUNT - 1) totalW += gap;
        }
        float maxAvail = scaledW - 14f;
        float scaleDown = totalW > maxAvail ? (maxAvail / totalW) : 1.0f;

        toolbarW = totalW * scaleDown;
        toolbarH = 26f;
        toolbarX = (scaledW - toolbarW) * 0.5f;
        toolbarY = 6f;

        int toolbarFill = RTConfigTheme.isTransparentTheme() ? 0x26FFFFFF : RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 236);
        nvg.drawRoundedRect(vg, toolbarX, toolbarY, toolbarW, toolbarH, toolbarFill, 9f);
        nvg.drawHollowRoundRect(vg, toolbarX + 0.5f, toolbarY + 0.5f, toolbarW - 1f, toolbarH - 1f, RTConfigTheme.controlBorder(), 9f, 1.0f);

        float cx = toolbarX + 5f * scaleDown;
        float by = toolbarY + 3f;
        float bh = 20f;
        float btnRadius = RTConfigTheme.buttonCornerRadiusPx(bh);
        float fontScale = RTConfigTheme.buttonFontScale();
        for (int i = 0; i < TB_BTN_COUNT; i++) {
            float bw = btnWidths[i] * scaleDown;
            toolbarBtnRects[i][0] = cx;
            toolbarBtnRects[i][1] = by;
            toolbarBtnRects[i][2] = bw;
            toolbarBtnRects[i][3] = bh;

            boolean disabled = (i == TB_UNDO && undoStack.isEmpty());
            boolean hovered = !disabled && inRect(mouseX, mouseY, cx, by, bw, bh);
            boolean active = (i == TB_DONE) || (i == TB_SNAP && snapEnabled) || (i == TB_GRID && gridEnabled)
                    || (i == TB_SAFEZONE && safeZoneOn);
            int fallback = active
                    ? (hovered ? RTConfigTheme.accentHover() : accent)
                    : (hovered ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal());
            int fill = RTConfigTheme.buttonFill(active, hovered, false, disabled, false, fallback);
            int border = RTConfigTheme.buttonBorder(active, hovered, disabled, false);

            nvg.drawRoundedRect(vg, cx, by, bw, bh, fill, btnRadius);
            nvg.drawHollowRoundRect(vg, cx + 0.5f, by + 0.5f, bw - 1f, bh - 1f, border, btnRadius, 1.0f);
            int textCol = RTConfigTheme.buttonTextColor(active, hovered, disabled, false);
            nvg.drawCenteredText(vg, labels[i], cx + bw * 0.5f, by + bh * 0.5f + 0.5f,
                    textCol,
                    fontBase * Math.max(0.84f, scaleDown) * fontScale, Fonts.SEMIBOLD);

            cx += bw + gap * scaleDown;
        }
        toolbarRectsReady = true;

        // Dock compact hint capsule cleanly below top toolbar so the hotbar/health bar stay unobstructed
        int activeCount = 0;
        for (Hud h : HudCore.huds.values()) {
            if (h != null && h.isEnabled()) activeCount++;
        }
        String hint = ru
                ? (narrow
                    ? ("Активных: " + activeCount + " • 2x ЛКМ: Настр. • Колесо: Размер • ПКМ: Сброс")
                    : ("Активных: " + activeCount + "  •  2x ЛКМ: Настройки  •  Колёсико/угол: Размер  •  ПКМ: Сброс  •  Ctrl+Z: Отмена"))
                : (narrow
                    ? ("Active: " + activeCount + " • 2x LMB: Config • Wheel: Scale • RMB: Reset")
                    : ("Active: " + activeCount + "  •  2x LMB: Settings  •  Wheel/Corner: Scale  •  RMB: Reset  •  Ctrl+Z: Undo"));
        float hintFont = narrow ? 8.6f : 9.2f;
        float hw = Math.min(scaledW - 20f, nvg.getTextWidth(vg, hint, hintFont, Fonts.MEDIUM) + 18f);
        float hx = (scaledW - hw) * 0.5f;
        float hy = toolbarY + toolbarH + 4f;
        nvg.drawRoundedRect(vg, hx, hy, hw, 15f, RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 218), 6f);
        nvg.drawHollowRoundRect(vg, hx + 0.5f, hy + 0.5f, hw - 1f, 14f, RTConfigTheme.controlBorder(), 6f, 0.85f);
        nvg.drawCenteredText(vg, hint, scaledW * 0.5f, hy + 8f, RTConfigTheme.text75(), hintFont, Fonts.MEDIUM);
    }

    private void pushUndoSnapshot() {
        Map<Hud, float[]> snap = new HashMap<>();
        for (Hud hud : HudCore.huds.values()) {
            if (hud != null) {
                snap.put(hud, new float[]{hud.position.getX(), hud.position.getY(), hud.getScale()});
            }
        }
        if (undoStack.size() >= 30) {
            undoStack.removeLast();
        }
        undoStack.push(snap);
    }

    private void undoLast() {
        if (undoStack.isEmpty()) return;
        Map<Hud, float[]> snap = undoStack.pop();
        for (Map.Entry<Hud, float[]> e : snap.entrySet()) {
            Hud hud = e.getKey();
            float[] vals = e.getValue();
            if (hud != null && vals != null && vals.length >= 3) {
                hud.setScale(vals[2], false);
                hud.position.setPosition(vals[0], vals[1]);
            }
        }
        ConfigCore.saveAll();
    }

    private void handleScrollWheel(double wheel, int mouseX, int mouseY) {
        float step = wheel > 0.0 ? 0.05f : -0.05f;
        Hud target = findHudAt(mouseX, mouseY);
        long now = System.currentTimeMillis();
        if ((target != null && !target.isLocked()) || !editingHuds.isEmpty()) {
            if (now - lastWheelUndoMs > 450L) {
                pushUndoSnapshot();
            }
            lastWheelUndoMs = now;
        }
        if (target != null && !target.isLocked()) {
            target.setScale(MathUtils.clamp(target.getScale() + step, 0.35f, 4.0f), true);
            return;
        }
        if (!editingHuds.isEmpty()) {
            for (Hud hud : editingHuds.keySet()) {
                if (!hud.isLocked()) {
                    hud.setScale(MathUtils.clamp(hud.getScale() + step, 0.35f, 4.0f), true);
                }
            }
        }
    }

    private Hud findHudAt(float mouseX, float mouseY) {
        for (Hud hud : HudCore.huds.values()) {
            if (!hud.isEnabled()) continue;
            if (mouseClickedHud(hud, mouseX, mouseY)) return hud;
        }
        return null;
    }

    private static String resolveHudName(Map.Entry<Field, Object> key, Hud hud) {
        if (key != null && key.getKey() != null) {
            HUD ann = key.getKey().getAnnotation(HUD.class);
            if (ann != null && ann.name() != null && !ann.name().isEmpty()) {
                return RTConfigI18n.tr(ann.name());
            }
        }
        String cls = hud.getClass().getSimpleName().replace("Hud", "");
        if (cls.isEmpty()) return "HUD";
        return RTConfigI18n.tr(cls);
    }

    @Override
    public void onMouseClicked(double mouseX, double mouseY, int mouseButton) {
        super.onMouseClicked(mouseX, mouseY, mouseButton);

        // Guard top toolbar clicks first
        if (mouseButton == 0 && toolbarRectsReady
                && mouseY <= toolbarY + toolbarH + 4f
                && mouseX >= toolbarX - 4f && mouseX <= toolbarX + toolbarW + 4f) {
            for (int i = 0; i < TB_BTN_COUNT; i++) {
                float[] r = toolbarBtnRects[i];
                if (inRect((float) mouseX, (float) mouseY, r[0], r[1], r[2], r[3])) {
                    handleToolbarAction(i);
                    return;
                }
            }
            return;
        }

        if (mouseButton == 1) {
            Hud clicked = findHudAt((float) mouseX, (float) mouseY);
            if (clicked != null && !clicked.isLocked()) {
                pushUndoSnapshot();
                clicked.resetPosition();
                clicked.setScale(clicked.getScale(), true);
                ConfigCore.saveAll();
                playUiSound(0.90f);
            }
            return;
        }

        if (mouseButton != 0) return;
        isDragging = false;
        isSelecting = false;
        isScaling = false;
        if (editingHuds.size() == 1) {
            Position position = ((Hud) editingHuds.keySet().toArray()[0]).position;
            if (mouseX >= position.getRightX() - 7 && mouseX <= position.getRightX() + 7 && mouseY >= position.getBottomY() - 7 && mouseY <= position.getBottomY() + 7) {
                pushUndoSnapshot();
                isScaling = true;
                playUiSound(1.06f);
                return;
            }
        }
        for (Hud hud : HudCore.huds.values()) {
            if (!hud.isEnabled() || !mouseClickedHud(hud, (float) mouseX, (float) mouseY) || hud.isLocked()) continue;
            long now = System.currentTimeMillis();
            if (hud == lastClickedHud && (now - lastClickTimeMs) <= 320L) {
                lastClickedHud = null;
                lastClickTimeMs = 0L;
                RTConfigClientBridge bridge = RTConfigClientBridge.get();
                if (bridge != null) {
                    suppressReturnGui = true;
                    if (bridge.openHudSettingsPage(hud)) {
                        playUiSound(1.15f);
                        return;
                    }
                    suppressReturnGui = false;
                }
            }
            lastClickedHud = hud;
            lastClickTimeMs = now;
            if (!editingHuds.containsKey(hud)) {
                if (!UKeyboard.isCtrlKeyDown()) editingHuds.clear();
                editingHuds.put(hud, new GrabOffset());
            }
            pushUndoSnapshot();
            isDragging = true;
            playUiSound(1.06f);
            editingHuds.forEach((hud2, grabOffset) -> grabOffset.setOffset((float) (mouseX - hud2.position.getX()), (float) (mouseY - hud2.position.getY())));
            return;
        }
        lastClickedHud = null;
        lastClickTimeMs = 0L;
        editingHuds.clear();
        isSelecting = true;
        selectX = (float) mouseX;
        selectY = (float) mouseY;
    }

    private void handleToolbarAction(int btnId) {
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        switch (btnId) {
            case TB_SNAP:
                snapEnabled = !snapEnabled;
                playUiSound(snapEnabled ? 1.12f : 0.90f);
                break;
            case TB_GRID:
                gridEnabled = !gridEnabled;
                playUiSound(gridEnabled ? 1.12f : 0.90f);
                break;
            case TB_SAFEZONE:
                if (bridge != null) {
                    boolean safeNow = bridge.toggleHudSafeZoneEnabled();
                    playUiSound(safeNow ? 1.14f : 0.88f);
                }
                break;
            case TB_UNDO:
                undoLast();
                playUiSound(0.94f);
                break;
            case TB_RESET:
                pushUndoSnapshot();
                if (editingHuds.isEmpty()) {
                    for (Hud hud : HudCore.huds.values()) {
                        if (hud != null && !hud.isLocked()) {
                            hud.resetPosition();
                            hud.setScale(hud.getScale(), true);
                        }
                    }
                } else {
                    for (Hud hud : editingHuds.keySet()) {
                        if (hud != null && !hud.isLocked()) {
                            hud.resetPosition();
                            hud.setScale(hud.getScale(), true);
                        }
                    }
                }
                ConfigCore.saveAll();
                playUiSound(0.88f);
                break;
            case TB_COPY_FPS:
                if (bridge != null) {
                    bridge.copyHudStyleFromFps();
                    playUiSound(1.12f);
                }
                break;
            case TB_VANILLA_LAYOUT:
                if (bridge != null) {
                    playUiSound(1.02f);
                    suppressReturnGui = true;
                    HudCore.editing = false;
                    ConfigCore.saveAll();
                    bridge.openLayoutEditor();
                }
                break;
            case TB_DONE:
                playUiSound(0.95f);
                GuiUtils.closeScreen();
                break;
        }
    }

    @Override
    public void onMouseReleased(double mouseX, double mouseY, int state) {
        isDragging = false;
        isSelecting = false;
        isScaling = false;
        super.onMouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, @Nullable UKeyboard.Modifiers modifiers) {
        if (UKeyboard.isCtrlKeyDown() && keyCode == UKeyboard.KEY_Z) {
            undoLast();
            return;
        }
        if (isDragging) return;
        editingHuds.forEach((hud, grabOffset) -> grabOffset.setOffset(-hud.position.getX(), -hud.position.getY()));
        float step = UKeyboard.isShiftKeyDown() ? 5f : 1f;
        if (keyCode == UKeyboard.KEY_UP) {
            if (!editingHuds.isEmpty()) pushUndoSnapshot();
            setHudPositions(0f, -step, false);
        } else if (keyCode == UKeyboard.KEY_DOWN) {
            if (!editingHuds.isEmpty()) pushUndoSnapshot();
            setHudPositions(0f, step, false);
        } else if (keyCode == UKeyboard.KEY_LEFT) {
            if (!editingHuds.isEmpty()) pushUndoSnapshot();
            setHudPositions(-step, 0f, false);
        } else if (keyCode == UKeyboard.KEY_RIGHT) {
            if (!editingHuds.isEmpty()) pushUndoSnapshot();
            setHudPositions(step, 0f, false);
        }
        superSecretMethod(typedChar);
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }

    @Override
    public void onScreenClose() {
        super.onScreenClose();
        HudCore.editing = false;
        UKeyboard.allowRepeatEvents(false);
        ConfigCore.saveAll();
        if (!suppressReturnGui) {
            GuiUtils.displayScreen(OneConfigGui.create());
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void getHudsInRegion(float x1, float y1, float x2, float y2) {
        if (x1 > x2) {
            float temp = x1;
            x1 = x2;
            x2 = temp;
        }
        if (y1 > y2) {
            float temp = y1;
            y1 = y2;
            y2 = temp;
        }

        editingHuds.clear();
        for (Hud hud : HudCore.huds.values()) {
            if (!hud.isEnabled() || hud.isLocked()) continue;
            Position pos = hud.position;
            if ((x1 <= pos.getX() && x2 >= pos.getX() || x1 <= pos.getRightX() && x2 >= pos.getRightX())
                    && (y1 <= pos.getY() && y2 >= pos.getY() || y1 <= pos.getBottomY() && y2 >= pos.getBottomY()))
                editingHuds.put(hud, new GrabOffset());
        }
    }

    private void setHudPositions(long vg, float mouseX, float mouseY, boolean snap, boolean locked, int lineWidth) {
        float safeMargin = getSafeZoneMargin();
        float sw = UResolution.getScaledWidth();
        float sh = UResolution.getScaledHeight();
        for (Hud hud : editingHuds.keySet()) {
            GrabOffset grabOffset = editingHuds.get(hud);
            Position position = hud.position;
            float x = mouseX - grabOffset.getX();
            float y = mouseY - grabOffset.getY();

            if (editingHuds.size() == 1 && snap) {
                x = getXSnapping(vg, lineWidth, x, position.getWidth(), true);
                y = getYSnapping(vg, lineWidth, y, position.getHeight(), true);
            }

            if (locked) {
                float maxX = Math.max(safeMargin, sw - position.getWidth() - safeMargin);
                float maxY = Math.max(safeMargin, sh - position.getHeight() - safeMargin);
                if (x < safeMargin) x = safeMargin;
                else if (x > maxX) x = maxX;
                if (y < safeMargin) y = safeMargin;
                else if (y > maxY) y = maxY;
            }

            position.setPosition(x, y);
        }
    }

    private static int getSafeZoneMargin() {
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        return bridge != null ? bridge.getHudSafeZoneMargin() : 0;
    }

    private static void playUiSound(float pitch) {
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        if (bridge != null) {
            bridge.playUiSound(pitch);
        }
    }

    private static void drawDashedSafeZone(NanoVGHelper nvg, long vg, float sw, float sh, int margin, boolean ru) {
        float x1 = margin;
        float y1 = margin;
        float x2 = Math.max(margin + 2f, sw - margin);
        float y2 = Math.max(margin + 2f, sh - margin);
        int dashCol = 0x9934D399;
        float dash = 6f;
        float gap = 5f;
        for (float hx = x1; hx < x2; hx += dash + gap) {
            float end = Math.min(x2, hx + dash);
            nvg.drawLine(vg, hx, y1, end, y1, 1.1f, dashCol);
            nvg.drawLine(vg, hx, y2, end, y2, 1.1f, dashCol);
        }
        for (float vy = y1; vy < y2; vy += dash + gap) {
            float end = Math.min(y2, vy + dash);
            nvg.drawLine(vg, x1, vy, x1, end, 1.1f, dashCol);
            nvg.drawLine(vg, x2, vy, x2, end, 1.1f, dashCol);
        }
        String tag = (ru ? "Безопасная зона " : "Safe Zone ") + margin + "px";
        float tw = nvg.getTextWidth(vg, tag, 9f, Fonts.SEMIBOLD) + 10f;
        nvg.drawRoundedRect(vg, x1 + 4f, y1 + 4f, tw, 13f, 0xCC0C1A15, 4f);
        nvg.drawHollowRoundRect(vg, x1 + 4f, y1 + 4f, tw, 13f, 0x9934D399, 4f, 0.8f);
        nvg.drawText(vg, tag, x1 + 9f, y1 + 10.5f, 0xFF6EE7B7, 9f, Fonts.SEMIBOLD);
    }

    private void setHudPositions(float mouseX, float mouseY, boolean locked) {
        setHudPositions(0, mouseX, mouseY, false, locked, 0);
    }

    private boolean mouseClickedHud(Hud hud, float mouseX, float mouseY) {
        Position position = hud.position;
        return mouseX >= position.getX() && mouseX <= position.getRightX() &&
                mouseY >= position.getY() && mouseY <= position.getBottomY();
    }

    private static boolean inRect(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private float getXSnapping(long vg, float lineWidth, float x, float width, boolean multipleSides) {
        ArrayList<Float> lines = getXSnappingLines();
        ArrayList<SnappingLine> snappingLines = new ArrayList<>();
        float closest = (float) (SNAPPING_DISTANCE / UResolution.getScaleFactor());
        for (Float line : lines) {
            SnappingLine snappingLine = new SnappingLine(line, x, width, multipleSides);
            if (Math.round(snappingLine.getDistance()) == Math.round(closest)) snappingLines.add(snappingLine);
            else if (snappingLine.getDistance() < closest) {
                closest = snappingLine.getDistance();
                snappingLines.clear();
                snappingLines.add(snappingLine);
            }
        }
        if (snappingLines.isEmpty()) return x;
        for (SnappingLine snappingLine : snappingLines) {
            snappingLine.drawLine(vg, lineWidth, true);
        }
        return snappingLines.get(0).getPosition();
    }

    private ArrayList<Float> getXSnappingLines() {
        ArrayList<Float> lines = new ArrayList<>();
        lines.add(UResolution.getScaledWidth() / 2f);
        int safe = getSafeZoneMargin();
        if (safe > 0) {
            lines.add((float) safe);
            lines.add((float) (UResolution.getScaledWidth() - safe));
        }
        for (Hud hud : HudCore.huds.values()) {
            if (!hud.isEnabled() || editingHuds.containsKey(hud)) continue;
            lines.add(hud.position.getX());
            lines.add(hud.position.getCenterX());
            lines.add(hud.position.getRightX());
        }
        return lines;
    }

    private float getYSnapping(long vg, float lineWidth, float y, float height, boolean multipleSides) {
        ArrayList<Float> lines = getYSnappingLines();
        ArrayList<SnappingLine> snappingLines = new ArrayList<>();
        float closest = (float) (SNAPPING_DISTANCE / UResolution.getScaleFactor());
        for (Float line : lines) {
            SnappingLine snappingLine = new SnappingLine(line, y, height, multipleSides);
            if (Math.round(snappingLine.getDistance()) == Math.round(closest)) snappingLines.add(snappingLine);
            else if (snappingLine.getDistance() < closest) {
                closest = snappingLine.getDistance();
                snappingLines.clear();
                snappingLines.add(snappingLine);
            }
        }
        if (snappingLines.isEmpty()) return y;
        for (SnappingLine snappingLine : snappingLines) {
            snappingLine.drawLine(vg, lineWidth, false);
        }
        return snappingLines.get(0).getPosition();
    }

    private ArrayList<Float> getYSnappingLines() {
        ArrayList<Float> lines = new ArrayList<>();
        lines.add(UResolution.getScaledHeight() / 2f);
        int safe = getSafeZoneMargin();
        if (safe > 0) {
            lines.add((float) safe);
            lines.add((float) (UResolution.getScaledHeight() - safe));
        }
        for (Hud hud : HudCore.huds.values()) {
            if (!hud.isEnabled() || editingHuds.containsKey(hud)) continue;
            lines.add(hud.position.getY());
            lines.add(hud.position.getCenterY());
            lines.add(hud.position.getBottomY());
        }
        return lines;
    }

    private String superSecretString = "";

    private void superSecretMethod(char charTyped) {
        superSecretString += charTyped;
        superSecretString = superSecretString.toLowerCase();
        if (!"blahaj".substring(0, superSecretString.length()).equals(superSecretString)
                && !"blåhaj".substring(0, superSecretString.length()).equals(superSecretString)
                && !"bigrat".substring(0, superSecretString.length()).equals(superSecretString)) {
            superSecretString = "";
            return;
        } else if (!"blahaj".equals(superSecretString)
                && !"blåhaj".equals(superSecretString)
                && !"bigrat".equals(superSecretString)) {
            return;
        }
        String url;
        switch (superSecretString) {
            case "blahaj":
            case "blåhaj":
                url = "https://blahaj.shop/api/random/image?" + UUID.randomUUID();
                break;
            case "bigrat":
                url = "https://bigrat.monster/media/bigrat.png";
                break;
            default:
                return;
        }
        superSecretString = "";
        AtomicBoolean loaded = new AtomicBoolean();
        AssetHelper assetHelper = AssetHelper.INSTANCE;
        NanoVGHelper.INSTANCE.setupAndDraw((vg) -> loaded.set(assetHelper.loadImage(vg, url, HudGui.class)));
        if (!loaded.get()) return;
        NVGAsset image = assetHelper.getNVGImage(url);
        int w = image.getWidth();
        int h = image.getHeight();
        float s = Math.min(300f / w, 300f / h);
        float width = w * s;
        float height = h * s;
        HudCore.huds.put(new Map.Entry<Field, Object>() {
            @Override
            public Field getKey() {
                return null;
            }

            @Override
            public Object getValue() {
                return null;
            }

            @Override
            public Object setValue(Object o) {
                return null;
            }
        }, new Hud(true) {
            @Override
            protected void draw(UMatrixStack matrices, float x, float y, float scale, boolean example) {
                NanoVGHelper.INSTANCE.setupAndDraw(true, (vg) -> NanoVGHelper.INSTANCE.drawImage(vg, url, x, y, width * scale, height * scale));
            }

            @Override
            protected float getWidth(float scale, boolean example) {
                return width * scale;
            }

            @Override
            protected float getHeight(float scale, boolean example) {
                return height * scale;
            }
        });
    }
}