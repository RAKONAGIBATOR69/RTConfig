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

package cc.polyfrost.oneconfig.gui.elements.config;

import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.DummyAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutCubic;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutQuart;
import cc.polyfrost.oneconfig.gui.animations.EaseOutExpo;
import cc.polyfrost.oneconfig.gui.elements.IFocusable;
import cc.polyfrost.oneconfig.gui.elements.text.NumberInputField;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.MathUtils;

import java.lang.reflect.Field;

public class ConfigSlider extends BasicOption implements IFocusable {
    private static final int STEP_POPUP_DURATION = 400;
    private static final int INDICATOR_POPUP_DURATION = 200;

    private static final float STEP_HEIGHT_TOTAL = 16;
    private static final float STEP_HEIGHT_HOVER = 10;
    private static final float STEP_HEIGHT_DRAG = 16;
    private static final float TOUCH_TARGET_TOTAL = 16;
    private static final float TOUCH_TARGET_HOVER = 16;
    private static final float TOUCH_TARGET_DRAG = 10;

    private final NumberInputField inputField;
    private final float min, max;
    private final int step;
    private final boolean instant;
    private boolean isFloat = true;
    private boolean dragging = false;
    private boolean mouseWasDown = false;
    private Animation stepsAnimation;
    private Animation targetAnimation;
    private Animation stepSlideAnimation;
    private float animationStart;
    private float lastSliderTarget = 1;
    private boolean animReset;
    private float lastX = -1;

    public ConfigSlider(Field field, Object parent, String name, String description, String category, String subcategory, float min, float max, int step) {
        this(field, parent, name, description, category, subcategory, min, max, step, false);
    }

    public ConfigSlider(Field field, Object parent, String name, String description, String category, String subcategory, float min, float max, int step, boolean instant) {
        super(field, parent, name, description, category, subcategory, 2);
        this.min = min;
        this.max = max;
        this.step = step;
        this.instant = instant;
        if (field != null) {
            Class<?> ft = field.getType();
            this.isFloat = (ft == float.class || ft == Float.class || ft == double.class || ft == Double.class);
        }
        float defaultStep = step > 0 ? step : (!this.isFloat || Math.abs(max - min) >= 9.5f ? 1f : 0.05f);
        this.inputField = new NumberInputField(84, 32, min, min, max, defaultStep);
        this.stepsAnimation = new DummyAnimation(0);
        this.targetAnimation = new DummyAnimation(0);
        this.stepSlideAnimation = new DummyAnimation(1);
    }

    public static ConfigSlider create(Field field, Object parent) {
        Slider slider = field.getAnnotation(Slider.class);
        return new ConfigSlider(field, parent, slider.name(), slider.description(), slider.category(), slider.subcategory(), slider.min(), slider.max(), slider.step(), slider.instant());
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        final NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;
        int xCoordinate = 0;
        float value = 0;
        boolean hovered = inputHandler.isAreaHovered(x + 352, y, 512, 32) && isEnabled();

        inputField.disable(!isEnabled());
        if (!isEnabled()) nanoVGHelper.setAlpha(vg, 0.5f);

        boolean isMouseDown = Platform.getMousePlatform().isButtonDown(0);
        boolean startedDragging = false;
        if (hovered && isMouseDown && !mouseWasDown) {
            dragging = true;
            startedDragging = true;
            RTConfigClientBridge bridge = RTConfigClientBridge.get();
            if (bridge != null) bridge.playUiSound(1.06f);
        }
        mouseWasDown = isMouseDown;
        if (dragging) {
            float rawX = MathUtils.clamp(inputHandler.mouseX(), x + 352f, x + 864f);
            float rawVal = MathUtils.map(rawX, x + 352f, x + 864f, min, max);
            value = quantizeDragValue(rawVal);
            xCoordinate = Math.round(MathUtils.clamp(MathUtils.map(value, min, max, x + 352f, x + 864f), x + 352f, x + 864f));
        } else if (inputField.isToggled() || inputField.arrowsClicked()) {
            if (inputField.isValidValue()) {
                value = inputField.getCurrentValue();
                xCoordinate = Math.round(MathUtils.clamp(MathUtils.map(value, min, max, x + 352f, x + 864f), x + 352f, x + 864f));
            }
        }
        if (dragging && (!isMouseDown || inputHandler.isClicked())) {
            dragging = false;
            setValue(value);
            RTConfigClientBridge bridge = RTConfigClientBridge.get();
            if (bridge != null) bridge.playUiSound(0.95f);
        } else if ((inputField.isToggled() || inputField.arrowsClicked()) && inputField.isValidValue()) {
            setValue(value);
        } else if (dragging && instant) {
            setValue(value);
        }

        float stepPercent = stepsAnimation.get();
        float targetPercent = targetAnimation.get();
        if (isEnabled()) {
            if (dragging && startedDragging) {
                stepsAnimation = new EaseOutExpo(STEP_POPUP_DURATION, stepPercent, 1, false);
                targetAnimation = new EaseOutExpo(INDICATOR_POPUP_DURATION, targetPercent, TOUCH_TARGET_DRAG / TOUCH_TARGET_TOTAL, false);
                animReset = true;
            } else if (!dragging && hovered) {
                if (targetAnimation.getEnd() != 1) {
                    stepsAnimation = new EaseOutExpo(STEP_POPUP_DURATION, stepPercent, STEP_HEIGHT_HOVER / STEP_HEIGHT_TOTAL, false);
                    targetAnimation = new EaseInOutQuart(INDICATOR_POPUP_DURATION, targetPercent, 1, false);
                    animReset = true;
                }
            } else if (!dragging && animReset) {
                stepsAnimation = new EaseOutExpo(STEP_POPUP_DURATION, stepPercent, 0, false);
                targetAnimation = new EaseOutExpo(INDICATOR_POPUP_DURATION, targetPercent, 0, false);
                animReset = false;
            }
        }

        if (!dragging && !inputField.isToggled()) {
            try {
                Object object = get();
                if (object instanceof Integer) {
                    isFloat = false;
                }
                if (isFloat) value = (float) object;
                else value = (int) object;
                xCoordinate = Math.round(MathUtils.clamp(MathUtils.map(value, min, max, x + 352f, x + 864f), x + 352f, x + 864f));
            } catch (IllegalAccessException ignored) {
            }
        }
        if (!inputField.isToggled()) {
            inputField.setCurrentValue(value);
        }

        // Zero-lag thumb locking while dragging; crisp quick slide only for jump clicks
        if (dragging || startedDragging) {
            animationStart = xCoordinate;
            stepSlideAnimation = new DummyAnimation(1);
        } else if (stepSlideAnimation.isFinished() && lastSliderTarget != -1 && Math.abs(lastSliderTarget - xCoordinate) > 0.5f && lastX == x) {
            animationStart = lastSliderTarget;
            stepSlideAnimation = new EaseInOutCubic((int) Preferences.trackerResponseDuration, 0f, 1f, false);
        }
        float progress = dragging ? 1f : stepSlideAnimation.get();
        lastSliderTarget = xCoordinate;
        lastX = x;
        float drawX = dragging ? xCoordinate : (xCoordinate * progress + animationStart * (1f - progress));

        float radius = 3.5f;
        if (step > 0) {
            radius *= 1f - (Math.min(stepPercent, STEP_HEIGHT_HOVER / STEP_HEIGHT_TOTAL) * STEP_HEIGHT_TOTAL / STEP_HEIGHT_HOVER);
        }

        float trackX = x + 352f;
        float trackW = 512f;
        float trackCy = y + 16f;
        float trackH = (hovered || dragging) ? 7.0f : 6.4f;
        float fillW = Math.max(0f, Math.min(trackW, drawX - trackX));

        boolean monoDark = RTConfigTheme.isDarkMonoTheme();
        nanoVGHelper.drawText(vg, RTConfigI18n.tr(name), x, y + 17, nameColor, 14f, Fonts.MEDIUM);
        if (monoDark) {
            float mTrackH = 6.0f;
            nanoVGHelper.drawRoundedRect(vg, trackX, trackCy - mTrackH * 0.5f, trackW, mTrackH, 0x26FFFFFF, 3.0f);
            if (fillW > 2f) {
                nanoVGHelper.drawRoundedRect(vg, trackX, trackCy - mTrackH * 0.5f, fillW, mTrackH, 0xFFF4F6FA, 3.0f);
            }
            float knobR = (dragging || hovered) ? 9.2f : 8.4f;
            nanoVGHelper.drawCircle(vg, drawX, trackCy, knobR + 1.5f, 0x1EFFFFFF);
            nanoVGHelper.drawCircle(vg, drawX, trackCy, knobR, 0xFFF8FAFC);
            nanoVGHelper.drawHollowRoundRect(vg, drawX - knobR, trackCy - knobR, knobR * 2f, knobR * 2f, 0xFFFFFFFF, knobR, 1.0f);
        } else {
            nanoVGHelper.drawRoundedRect(vg, trackX, trackCy - trackH * 0.5f, trackW, trackH, RTConfigTheme.bgInput(), Math.max(1.8f, radius));
            nanoVGHelper.drawHollowRoundRect(vg, trackX, trackCy - trackH * 0.5f, trackW, trackH, RTConfigTheme.controlBorder(), Math.max(1.8f, radius), 0.85f);

            if (fillW > 2f) {
                nanoVGHelper.drawRoundedRect(vg, trackX, trackCy - trackH * 0.5f, fillW, trackH,
                        RTConfigTheme.accent(), Math.max(1.8f, radius));
            }

            if (step > 0 && stepPercent > 0.05f) {
                float stepOffset = Math.max(4f, stepPercent * 12f);
                float stepInterval = trackW / ((max - min) / step);
                if (stepInterval >= 6f) {
                    for (float i = trackX + 2f; i <= trackX + trackW; i += stepInterval) {
                        int color = drawX > i - 2 ? RTConfigTheme.accentLight() : RTConfigTheme.controlBorder();
                        nanoVGHelper.drawRoundedRect(vg, i - 1.5f, trackCy - (stepOffset * 0.5f), 3f, stepOffset, color, 1.5f);
                    }
                }
            } else if (step == 0 && (hovered || dragging) && Math.abs(max - min) >= 9.5f) {
                for (int m = 1; m <= 9; m++) {
                    float tickX = trackX + trackW * (m / 10f);
                    int color = drawX >= tickX ? RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 190) : RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 165);
                    nanoVGHelper.drawRoundedRect(vg, tickX - 0.8f, trackCy - 4f, 1.6f, 8f, color, 0.8f);
                }
            }

            nanoVGHelper.drawCircle(vg, drawX, trackCy, 9.2f, RTConfigTheme.text100());
            nanoVGHelper.drawHollowRoundRect(vg, drawX - 9.2f, trackCy - 9.2f, 18.4f, 18.4f,
                    (dragging || hovered) ? RTConfigTheme.accentLight() : RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 190), 9.2f, 1.15f);
            float innerRadius = 3.4f + targetPercent * 2.8f;
            nanoVGHelper.drawCircle(vg, drawX, trackCy, innerRadius, RTConfigTheme.accent());
        }

        inputField.draw(vg, x + 892, y, inputHandler);
        nanoVGHelper.setAlpha(vg, 1f);
    }

    private float quantizeDragValue(float raw) {
        float clamped = MathUtils.clamp(raw, min, max);
        if (step > 0) {
            float snapped = min + Math.round((clamped - min) / step) * step;
            return MathUtils.clamp(snapped, min, max);
        }
        if (!isFloat) {
            return MathUtils.clamp(Math.round(clamped), min, max);
        }
        float span = Math.abs(max - min);
        if (span >= 9.5f) {
            return MathUtils.clamp(Math.round(clamped), min, max);
        } else if (span >= 2.5f) {
            return MathUtils.clamp(Math.round(clamped * 10f) / 10f, min, max);
        } else if (span >= 0.8f) {
            return MathUtils.clamp(Math.round(clamped * 20f) / 20f, min, max);
        } else {
            float q = Math.round(clamped * 50f) / 50f;
            float major = Math.round(clamped * 20f) / 20f;
            if (Math.abs(clamped - major) <= 0.008f) {
                q = major;
            }
            return MathUtils.clamp(q, min, max);
        }
    }

    private void setValue(float value) {
        try {
            if (isFloat) set(value);
            else set(Math.round(value));
        } catch (IllegalAccessException ignored) {
        }
    }

    @Override
    public void keyTyped(char key, int keyCode) {
        inputField.keyTyped(key, keyCode);
    }

    @Override
    public int getHeight() {
        return 32;
    }

    @Override
    public boolean hasFocus() {
        return inputField.isToggled();
    }
}
