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

package cc.polyfrost.oneconfig.internal.mixin;
//#if MC<=11202
import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.RawKeyEvent;
import cc.polyfrost.oneconfig.events.event.RawMouseEvent;
import cc.polyfrost.oneconfig.internal.RTConfigInventoryTweaks;
import cc.polyfrost.oneconfig.internal.gui.RTConfigInventoryRenderer;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiScreen.class)
public class GuiScreenMixin {
    @Inject(method = "handleInput", at = @At(value = "INVOKE",
            //#if FORGE
            target = "Lnet/minecraftforge/fml/common/eventhandler/EventBus;post(Lnet/minecraftforge/fml/common/eventhandler/Event;)Z", ordinal = 0, remap = false
            //#else
            //$$ target = "Lnet/minecraft/client/gui/screen/Screen;handleMouse()V"
            //#endif
    ))
    private void onMouseInput(CallbackInfo ci) {
        EventManager.INSTANCE.post(new RawMouseEvent(Mouse.getEventButton(), Mouse.getEventButtonState() ? 1 : 0));
    }

    @Inject(method = "handleInput", at = @At(value = "INVOKE",
            //#if FORGE
            target = "Lnet/minecraftforge/fml/common/eventhandler/EventBus;post(Lnet/minecraftforge/fml/common/eventhandler/Event;)Z", ordinal = 2, remap = false
            //#else
            //$$ target = "Lnet/minecraft/client/gui/screen/Screen;handleKeyboard()V"
            //#endif
    ))
    private void onKeyInput(CallbackInfo ci) {
        int state = 0;
        if (Keyboard.getEventKeyState()) {
            if (Keyboard.isRepeatEvent()) {
                state = 2;
            } else {
                state = 1;
            }
        }
        EventManager.INSTANCE.post(new RawKeyEvent(Keyboard.getEventKey(), state));
    }

    @Inject(method = "initGui", at = @At("HEAD"), require = 0)
    private void rtconfig$onInitGui(CallbackInfo ci) {
        RTConfigMenuSkinRenderer.onScreenInit((GuiScreen) (Object) this);
    }

    @Inject(method = "drawDefaultBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$replaceContainerBackdrop(CallbackInfo ci) {
        if ((Object) this instanceof GuiContainer) {
            if (RTConfigInventoryRenderer.renderScreenBackdrop((GuiContainer) (Object) this)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "drawWorldBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$replaceWorldBackground(int tint, CallbackInfo ci) {
        GuiScreen self = (GuiScreen) (Object) this;
        if (!(self instanceof GuiContainer) && RTConfigMenuSkinRenderer.renderWorldBackground(self)) {
            ci.cancel();
        }
    }

    @Inject(method = "drawBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$replaceDirtBackground(int tint, CallbackInfo ci) {
        GuiScreen self = (GuiScreen) (Object) this;
        if (!(self instanceof GuiContainer) && RTConfigMenuSkinRenderer.renderDirtBackground(self)) {
            ci.cancel();
        }
    }
    @Inject(method = "handleMouseInput", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$onHandleContainerMouseInput(CallbackInfo ci) {
        if ((Object) this instanceof GuiContainer) {
            if (RTConfigInventoryTweaks.onHandleMouseInput((GuiContainer) (Object) this)) {
                ci.cancel();
            }
        }
    }
}
//#endif