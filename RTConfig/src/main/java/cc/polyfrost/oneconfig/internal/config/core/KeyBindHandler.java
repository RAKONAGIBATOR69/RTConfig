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

package cc.polyfrost.oneconfig.internal.config.core;

import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.events.event.KeyInputEvent;
import cc.polyfrost.oneconfig.events.event.MouseInputEvent;
import cc.polyfrost.oneconfig.events.event.Stage;
import cc.polyfrost.oneconfig.events.event.TickEvent;
import cc.polyfrost.oneconfig.libs.eventbus.Subscribe;

import java.lang.reflect.Field;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public class KeyBindHandler {
    public static final KeyBindHandler INSTANCE = new KeyBindHandler();
    private final ConcurrentHashMap<KeyBindRef, OneKeyBind> keyBinds = new ConcurrentHashMap<>();

    private static final class KeyBindRef {
        final Field field;
        final Object instance;

        KeyBindRef(Field field, Object instance) {
            this.field = field;
            this.instance = instance;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof KeyBindRef)) return false;
            KeyBindRef that = (KeyBindRef) o;
            return Objects.equals(field, that.field) && instance == that.instance;
        }

        @Override
        public int hashCode() {
            return Objects.hash(field, System.identityHashCode(instance));
        }
    }

    private void triggerActiveKeyBinds() {
        for (OneKeyBind keyBind : keyBinds.values()) {
            if (keyBind != null && keyBind.isActive()) {
                keyBind.run();
            }
        }
    }

    @Subscribe
    private void onKeyPressed(KeyInputEvent event) {
        triggerActiveKeyBinds();
    }

    @Subscribe
    private void onMousePressed(MouseInputEvent event) {
        triggerActiveKeyBinds();
    }

    @Subscribe
    private void onTick(TickEvent event) {
        if (event.stage != Stage.END) return;
        for (OneKeyBind keyBind : keyBinds.values()) {
            if (keyBind != null && !keyBind.isActive()) {
                keyBind.resetState();
            }
        }
    }

    public void addKeyBind(Field field, Object instance, OneKeyBind keyBind) {
        if (keyBind == null) return;
        keyBinds.put(new KeyBindRef(field, instance), keyBind);
    }

    public void reInitKeyBinds() {
        for (KeyBindRef ref : keyBinds.keySet()) {
            if (ref.field == null || ref.instance == null) continue;
            try {
                OneKeyBind oldBind = keyBinds.get(ref);
                Runnable prevRunnable = oldBind != null ? oldBind.getRunnable() : null;
                ref.field.setAccessible(true);
                Object updatedObj = ref.field.get(ref.instance);
                if (updatedObj instanceof OneKeyBind) {
                    OneKeyBind updated = (OneKeyBind) updatedObj;
                    if (updated.getRunnable() == null && prevRunnable != null) {
                        updated.setRunnable(prevRunnable);
                    }
                    keyBinds.put(ref, updated);
                }
            } catch (IllegalAccessException ignored) {
            }
        }
    }

    public void clearKeyBinds() {
        keyBinds.clear();
    }
}
