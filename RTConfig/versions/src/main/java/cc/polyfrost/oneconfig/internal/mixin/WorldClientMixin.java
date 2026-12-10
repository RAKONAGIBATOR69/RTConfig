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

import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.WorldLoadEvent;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigChunkAnimator;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.profiler.Profiler;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldClient.class)
public class WorldClientMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void onWorldLoad(NetHandlerPlayClient p_i45063_1_, WorldSettings p_i45063_2_, int p_i45063_3_, EnumDifficulty p_i45063_4_, Profiler p_i45063_5_, CallbackInfo ci) {
        RTConfigChunkAnimator.clear();
        cc.polyfrost.oneconfig.internal.gui.RTConfigNetworkOptimizer.onWorldTransition();
        EventManager.INSTANCE.post(new WorldLoadEvent());
    }

    @Inject(method = "doPreChunk", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$onPreChunk(int chunkX, int chunkZ, boolean loadChunk, CallbackInfo ci) {
        if (RTConfigChunkAnimator.onPreChunkPacket((WorldClient) (Object) this, chunkX, chunkZ, loadChunk)) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "setWorldTime", at = @At("HEAD"), ordinal = 0, argsOnly = true, require = 0)
    private long rtconfig$lockClientWorldTime(long time) {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (cfg.enabled && RTConfigVisualsConfig.timeChangerEnabled) {
            return RTConfigVisualsConfig.getEffectiveWorldTime();
        }
        return time;
    }
}