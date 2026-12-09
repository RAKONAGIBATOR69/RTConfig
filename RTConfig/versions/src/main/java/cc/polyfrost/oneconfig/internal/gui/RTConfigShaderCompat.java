package cc.polyfrost.oneconfig.internal.gui;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GLContext;

import java.lang.reflect.Method;

/**
 * Ensures robust compatibility with OptiFine Shaders, vanilla GL state tracking,
 * translucent glass passes, and custom NanoVG/3D overlay rendering.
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
                if (isShaderActive()) {
                    shadersBeginGuiMethod.invoke(null);
                }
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
                if (isShaderActive()) {
                    shadersEndGuiMethod.invoke(null);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Resynchronizes Minecraft's GlStateManager shadow cache with raw OpenGL state after glPopAttrib().
     * Prevents stained/translucent glass and particles rendered over translucent blocks from inheriting
     * stale depthMask, blend, alpha-test, cull, or texture-unit state.
     */
    public static void syncGlStateAfterAttribPop() {
        try {
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.disableTexture2D();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.disableTexture2D();
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(0);

            GlStateManager.disableBlend();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

            GlStateManager.disableAlpha();
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);

            GlStateManager.disableDepth();
            GlStateManager.enableDepth();
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(false);
            GlStateManager.depthMask(true);

            GlStateManager.disableCull();
            GlStateManager.enableCull();
            GlStateManager.cullFace(GL11.GL_BACK);

            GlStateManager.enableLighting();
            GlStateManager.disableLighting();
            GlStateManager.colorMask(true, true, true, true);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Unbinds any active GL_PIXEL_UNPACK_BUFFER before pixel uploads (returns previous PBO id or 0).
     */
    public static int unbindPixelUnpackBufferSafe() {
        try {
            if (GLContext.getCapabilities().OpenGL21) {
                int prev = GL11.glGetInteger(0x88EF); // GL_PIXEL_UNPACK_BUFFER_BINDING
                if (prev != 0) {
                    GL15.glBindBuffer(0x88EC, 0); // GL_PIXEL_UNPACK_BUFFER
                }
                return prev;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    public static void restorePixelUnpackBufferSafe(int prevPbo) {
        if (prevPbo == 0) return;
        try {
            if (GLContext.getCapabilities().OpenGL21) {
                GL15.glBindBuffer(0x88EC, prevPbo);
            }
        } catch (Throwable ignored) {
        }
    }
}
