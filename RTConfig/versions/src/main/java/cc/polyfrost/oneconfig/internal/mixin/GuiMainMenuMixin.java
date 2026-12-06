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

import cc.polyfrost.oneconfig.internal.config.RTConfigMainMenuConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMainMenuRenderer;
import cc.polyfrost.oneconfig.internal.hacks.ByeSkyClientHack;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMainMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiMainMenu.class)
public class GuiMainMenuMixin {

    @Inject(method = "initGui", at = @At("TAIL"), require = 0)
    private void rtconfig$clearVanillaMainMenuButtons(CallbackInfo ci) {
        if (!ByeSkyClientHack.INSTANCE.isSkyClient() && RTConfigMainMenuConfig.isActive()) {
            ((GuiScreenAccessor) this).getButtonList().clear();
        }
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$cancelVanillaActionPerformed(GuiButton button, CallbackInfo ci) {
        if (!ByeSkyClientHack.INSTANCE.isSkyClient() && RTConfigMainMenuConfig.isActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "drawScreen", at = @At("HEAD"), cancellable = true)
    private void onDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (ByeSkyClientHack.INSTANCE.isSkyClient()) {
            ci.cancel();
            ByeSkyClientHack.INSTANCE.overwriteGui(mouseX, mouseY, partialTicks);
            return;
        }
        if (RTConfigMainMenuConfig.isActive()) {
            ci.cancel();
            RTConfigMainMenuRenderer.INSTANCE.renderCustomMainMenu((GuiMainMenu) (Object) this, mouseX, mouseY);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (!ByeSkyClientHack.INSTANCE.isSkyClient() && RTConfigMainMenuConfig.isActive()) {
            if (RTConfigMainMenuRenderer.INSTANCE.handleMainMenuClick((GuiMainMenu) (Object) this, mouseX, mouseY, mouseButton)) {
                ci.cancel();
            }
        }
    }
}
