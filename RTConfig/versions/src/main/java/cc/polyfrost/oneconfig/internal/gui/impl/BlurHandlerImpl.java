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

package cc.polyfrost.oneconfig.internal.gui.impl;

import cc.polyfrost.oneconfig.events.event.RenderEvent;
import cc.polyfrost.oneconfig.events.event.ScreenOpenEvent;
import cc.polyfrost.oneconfig.events.event.Stage;
import cc.polyfrost.oneconfig.internal.gui.BlurHandler;
import cc.polyfrost.oneconfig.internal.mixin.ShaderGroupAccessor;
//#if FABRIC==1
//$$ import cc.polyfrost.oneconfig.internal.mixin.GameRendererAccessor;
//#endif
import cc.polyfrost.oneconfig.libs.eventbus.Subscribe;
import cc.polyfrost.oneconfig.libs.universal.UMinecraft;
import cc.polyfrost.oneconfig.libs.universal.UScreen;
import cc.polyfrost.oneconfig.utils.gui.BlurScreen;
import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderUniform;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.List;

/**
 * An implementation of the BlurMC mod by tterrag1098.
 * <p>
 * For the original source see <a href="https://github.com/tterrag1098/Blur/blob/1.8.9/src/main/java/com/tterrag/blur/Blur.java">...</a>
 * For the public license, see <a href="https://github.com/tterrag1098/Blur/blob/1.8.9/LICENSE">...</a>
 * <p>
 * License available under <a href="https://github.com/boomboompower/ToggleChat/blob/master/src/main/resources/licenses/BlurMC-License.txt">...</a>
 *
 * @author tterrag1098, boomboompower
 * <p>
 * Taken from ToggleChat
 * <a href="https://github.com/boomboompower/ToggleChat/blob/master/LICENSE">...</a>
 */
public class BlurHandlerImpl implements BlurHandler {
    private final ResourceLocation blurShader = new ResourceLocation("shaders/post/fade_in_blur.json");
    private final Logger logger = LogManager.getLogger("OneConfig - Blur");
    private long start;
    private float progress = 0;

    @Subscribe
    private void onGuiChange(ScreenOpenEvent event) {
        reloadBlur(event.screen);
    }

    @Subscribe
    private void onRenderTick(RenderEvent event) {
        if (event.stage != Stage.END) {
            return;
        }

        // Only blur on our own menus
        if (UScreen.getCurrentScreen() == null) {
            return;
        }

        // Only update the shader if one is active
        if (!isShaderActive()) {
            return;
        }
        if (progress >= 5) return;
        progress = getBlurStrengthProgress();

        // This is hilariously bad, and could cause frame issues on low-end computers.
        // Why is this being computed every tick? Surely there is a better way?
        // This needs to be optimized.
        try {
            if (UMinecraft.getMinecraft() == null || UMinecraft.getMinecraft().entityRenderer == null) return;
            net.minecraft.client.shader.ShaderGroup group = UMinecraft.getMinecraft().entityRenderer.getShaderGroup();
            if (group == null) return;
            final List<Shader> listShaders = ((ShaderGroupAccessor) group).getListShaders();

            // Should not happen. Something bad happened.
            if (listShaders == null) {
                return;
            }

            // Iterate through the list of shaders.
            for (Shader shader : listShaders) {
                if (shader == null || shader.getShaderManager() == null) continue;
                ShaderUniform su = shader.getShaderManager().getShaderUniform("Progress");

                if (su == null) {
                    continue;
                }

                // All this for this.
                su.set(progress);
            }
        } catch (Throwable ex) {
            this.logger.error("An error occurred while updating OneConfig's blur.", ex);
        }
    }

    /**
     * Activates/deactivates the blur in the current world if
     * one of many conditions are met, such as no current other shader
     * is being used, we actually have the blur setting enabled
     */
    public void reloadBlur(Object gui) {
        // Don't do anything if no world is loaded
        if (UMinecraft.getWorld() == null || UMinecraft.getMinecraft() == null || UMinecraft.getMinecraft().entityRenderer == null) {
            return;
        }
        if (!net.minecraft.client.renderer.OpenGlHelper.shadersSupported) {
            return;
        }
        if (cc.polyfrost.oneconfig.internal.gui.RTConfigShaderCompat.isShaderActive()) {
            return;
        }

        boolean wantsBlur = (gui instanceof BlurScreen && ((BlurScreen) gui).hasBackgroundBlur());

        try {
            if (!isShaderActive() && wantsBlur) {
                //#if FABRIC==1
                //$$ ((GameRendererAccessor) UMinecraft.getMinecraft().gameRenderer).invokeLoadShader(this.blurShader);
                //#else
                UMinecraft.getMinecraft().entityRenderer.loadShader(this.blurShader);
                //#endif

                this.start = System.currentTimeMillis();
                this.progress = 0;

                // If a shader is active and the incoming UI is null or does not want blur, stop using our blur shader.
            } else if (isShaderActive() && !wantsBlur) {
                net.minecraft.client.shader.ShaderGroup group = UMinecraft.getMinecraft().entityRenderer.getShaderGroup();
                if (group == null) return;
                String name = group.getShaderGroupName();

                // Only stop our specific blur ;)
                if (name == null || !name.endsWith("fade_in_blur.json")) {
                    return;
                }

                UMinecraft.getMinecraft().entityRenderer.stopUseShader();
            }
        } catch (Throwable ex) {
            this.logger.error("Failed to reload OneConfig blur shader.", ex);
        }
    }

    /**
     * Returns the strength of the blur as determined by the duration the effect of the blur.
     * <p>
     * The strength of the blur does not go below 5.0F.
     */
    private float getBlurStrengthProgress() {
        return Math.min((System.currentTimeMillis() - this.start) / 50F, 5.0F);
    }

    private boolean isShaderActive() {
        return UMinecraft.getMinecraft() != null
                && UMinecraft.getMinecraft().entityRenderer != null
                && UMinecraft.getMinecraft().entityRenderer.getShaderGroup() != null
                //#if MC<=11202
                && net.minecraft.client.renderer.OpenGlHelper.shadersSupported
                //#endif
        ;
    }
}
