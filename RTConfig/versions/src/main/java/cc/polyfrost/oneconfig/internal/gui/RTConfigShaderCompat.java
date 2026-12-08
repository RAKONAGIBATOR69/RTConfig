package cc.polyfrost.oneconfig.internal.gui;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;

import java.lang.reflect.Method;

/**
 * Ensures robust compatibility with OptiFine Shaders and custom GL programs
 * during NanoVG GUI rendering and custom inventory/overlay rendering.
 */
public final class RTConfigShaderCompat {
    private static boolean checkedOptifine = false;
    private static Method isShaderActiveMethod = null;
    private static Method shadersBeginGuiMethod = null;
    private static Method shadersEndGuiMethod = null;

    private RTConfigShaderCompat() {
    }

    private static void initOptifine() {
        if (checkedOptifine) return;
        checkedOptifine = true;
        for (String name : new String[]{"net.optifine.shaders.Shaders", "shadersmod.client.Shaders"}) {
            try {
                Class<?> cls = Class.forName(name);
                isShaderActiveMethod = cls.getMethod("isShaderActive");
                shadersBeginGuiMethod = cls.getMethod("beginGui");
                shadersEndGuiMethod = cls.getMethod("endGui");
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    public static boolean isShaderActive() {
        initOptifine();
        if (isShaderActiveMethod != null) {
            try {
                Object res = isShaderActiveMethod.invoke(null);
                if (res instanceof Boolean) {
                    return (Boolean) res;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    public static void beginShaderSafeGui() {
        initOptifine();
        if (shadersBeginGuiMethod != null) {
            try {
                shadersBeginGuiMethod.invoke(null);
                return;
            } catch (Throwable ignored) {
            }
        }
        try {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.enableTexture2D();
            if (OpenGlHelper.shadersSupported) {
                OpenGlHelper.glUseProgram(0);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void endShaderSafeGui() {
        initOptifine();
        if (shadersEndGuiMethod != null) {
            try {
                shadersEndGuiMethod.invoke(null);
                return;
            } catch (Throwable ignored) {
            }
        }
    }
}
