package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import java.awt.Color;
import java.lang.reflect.Method;
import java.nio.FloatBuffer;
import java.util.List;

/**
 * Shader-compatible 3D world overlay renderer for:
 * 1. BlockOverlay (Solid, Enchantment-Glint Gradient, Animated Rainbow, Inverted Contrast, Pulsing Glow, Corner Brackets)
 * 2. Faint Blinking 16x16 Drawn Pattern mapped onto the targeted block face
 * 3. Entity Reach Overlay (3D Articulated Model Silhouette Outline OR Hitbox Box within attack reach)
 */
public class RTConfigWorldOverlayRenderer {
    public static final RTConfigWorldOverlayRenderer INSTANCE = new RTConfigWorldOverlayRenderer();

    private static final int STYLE_SOLID = 0;
    private static final int STYLE_GRADIENT = 1;
    private static final int STYLE_RAINBOW = 2;
    private static final int STYLE_INVERTED = 3;
    private static final int STYLE_PULSING = 4;
    private static final int STYLE_CORNERS = 5;

    private static boolean shadersChecked = false;
    private static Method shadersDisableTex = null;
    private static Method shadersEnableTex = null;

    private static final FloatBuffer ENV_COLOR_BUF = GLAllocation.createDirectFloatBuffer(4);
    public static boolean renderingEntityOverlay = false;

    private RTConfigWorldOverlayRenderer() {
    }

    private static void initShaderHooks() {
        if (shadersChecked) return;
        shadersChecked = true;
        for (String name : new String[]{"net.optifine.shaders.Shaders", "shadersmod.client.Shaders"}) {
            try {
                Class<?> cls = Class.forName(name);
                shadersDisableTex = cls.getMethod("disableTexture2D");
                shadersEnableTex = cls.getMethod("enableTexture2D");
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    public static void beginShaderSafe3D(boolean invertedBlend) {
        initShaderHooks();
        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        GlStateManager.enableBlend();
        if (invertedBlend) {
            GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ONE_MINUS_SRC_COLOR, GL11.GL_ONE, GL11.GL_ZERO);
        } else {
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        }
        GlStateManager.disableTexture2D();
        if (shadersDisableTex != null) {
            try {
                shadersDisableTex.invoke(null);
            } catch (Throwable ignored) {
            }
        }
        GlStateManager.disableLighting();
        GlStateManager.disableAlpha();
        GlStateManager.depthMask(false);
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glPolygonOffset(-1.0f, -10.0f);
    }

    public static void endShaderSafe3D() {
        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glPolygonOffset(0.0f, 0.0f);
        GL11.glLineWidth(2.0f);
        GlStateManager.depthMask(true);
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        if (shadersEnableTex != null) {
            try {
                shadersEnableTex.invoke(null);
            } catch (Throwable ignored) {
            }
        }
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popAttrib();
        RTConfigShaderCompat.syncGlStateAfterAttribPop();
        GlStateManager.popMatrix();
    }

    @SubscribeEvent
    public void onRenderLivingSpecialsPre(RenderLivingEvent.Specials.Pre event) {
        if (renderingEntityOverlay) {
            event.setCanceled(true);
        }
    }

    /**
     * Invoked directly from RenderGlobalMixin.drawSelectionBox.
     */
    public static boolean renderBlockOverlay(World world, EntityPlayer player, MovingObjectPosition mop, float partialTicks) {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.blockOverlayEnabled) return false;
        if (world == null || player == null || mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return false;
        }
        BlockPos pos = mop.getBlockPos();
        if (pos == null) return false;
        Block block = world.getBlockState(pos).getBlock();
        if (block.getMaterial() == Material.air || !world.getWorldBorder().contains(pos)) {
            return false;
        }

        double px = player.lastTickPosX + (player.posX - player.lastTickPosX) * (double) partialTicks;
        double py = player.lastTickPosY + (player.posY - player.lastTickPosY) * (double) partialTicks;
        double pz = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * (double) partialTicks;

        block.setBlockBoundsBasedOnState(world, pos);
        AxisAlignedBB selected = block.getSelectedBoundingBox(world, pos);
        if (selected == null) return false;

        AxisAlignedBB box = selected
                .expand(0.0025D, 0.0025D, 0.0025D)
                .offset(-px, -py, -pz);

        int style = RTConfigVisualsConfig.blockOverlayStyle;
        boolean inverted = (style == STYLE_INVERTED);
        float speed = Math.max(0.2f, RTConfigVisualsConfig.blockOverlayAnimSpeed);
        double timeSec = (System.currentTimeMillis() % 1000000L) / 1000.0;

        int col1 = inverted ? 0xFFFFFFFF : (RTConfigVisualsConfig.blockOverlayColor != null ? RTConfigVisualsConfig.blockOverlayColor.getRGB() : 0xDCE02434);
        int col2 = inverted ? 0xFFFFFFFF : (RTConfigVisualsConfig.blockOverlayColor2 != null ? RTConfigVisualsConfig.blockOverlayColor2.getRGB() : 0xDCFFAE34);
        float lineWidth = Math.max(1.0f, Math.min(6.0f, RTConfigVisualsConfig.blockOverlayWidth));

        beginShaderSafe3D(inverted);
        try {
            if (RTConfigVisualsConfig.blockOverlayFill) {
                int fillArgb = RTConfigVisualsConfig.blockOverlayFillColor != null
                        ? RTConfigVisualsConfig.blockOverlayFillColor.getRGB()
                        : 0x30E02434;
                if (inverted) fillArgb = 0x55FFFFFF;
                drawStyledFill(box, style, col1, col2, fillArgb, speed, timeSec);
            }

            if (RTConfigVisualsConfig.blockOverlayPatternEnabled && mop.sideHit != null) {
                drawBlinkingFacePattern(box, mop.sideHit, timeSec);
            }

            drawStyledWireframe(box, style, col1, col2, lineWidth, speed, timeSec);
        } finally {
            endShaderSafe3D();
        }
        return true;
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.entityOverlayEnabled) return;
        if (renderingEntityOverlay) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.thePlayer == null) return;

        EntityPlayer self = mc.thePlayer;
        float pt = event.partialTicks;
        double maxRange = Math.max(1.5, Math.min(8.0, RTConfigVisualsConfig.entityOverlayRange));
        int filter = RTConfigVisualsConfig.entityOverlayFilter;
        EntityLivingBase target = findLookedAtLivingEntity(mc, self, pt, maxRange, filter);
        if (target == null) return;

        double camX = self.lastTickPosX + (self.posX - self.lastTickPosX) * (double) pt;
        double camY = self.lastTickPosY + (self.posY - self.lastTickPosY) * (double) pt;
        double camZ = self.lastTickPosZ + (self.posZ - self.lastTickPosZ) * (double) pt;

        int shapeMode = RTConfigVisualsConfig.entityOverlayShape; // 0 = 3D Model Outline, 1 = Hitbox Box
        int style = RTConfigVisualsConfig.entityOverlayStyle;
        boolean inverted = (style == STYLE_INVERTED);
        float speed = Math.max(0.2f, RTConfigVisualsConfig.blockOverlayAnimSpeed);
        double timeSec = (System.currentTimeMillis() % 1000000L) / 1000.0;

        int col1 = inverted ? 0xFFFFFFFF : (RTConfigVisualsConfig.entityOverlayColor != null ? RTConfigVisualsConfig.entityOverlayColor.getRGB() : 0xDCE11D2E);
        int col2 = inverted ? 0xFFFFFFFF : (RTConfigVisualsConfig.entityOverlayColor2 != null ? RTConfigVisualsConfig.entityOverlayColor2.getRGB() : 0xDCFFB438);
        int fillCol = RTConfigVisualsConfig.entityOverlayFillColor != null ? RTConfigVisualsConfig.entityOverlayFillColor.getRGB() : 0x26E11D2E;
        float width = Math.max(1.0f, Math.min(5.0f, RTConfigVisualsConfig.entityOverlayWidth));

        if (shapeMode == 0) {
            renderSingleEntityModelSilhouette(mc, target, pt, camX, camY, camZ,
                    style, inverted, col1, col2, fillCol, width, speed, timeSec);
            return;
        }

        double ex = target.lastTickPosX + (target.posX - target.lastTickPosX) * (double) pt;
        double ey = target.lastTickPosY + (target.posY - target.lastTickPosY) * (double) pt;
        double ez = target.lastTickPosZ + (target.posZ - target.lastTickPosZ) * (double) pt;
        AxisAlignedBB bb = target.getEntityBoundingBox().offset(ex - target.posX, ey - target.posY, ez - target.posZ);
        AxisAlignedBB relBox = bb.expand(0.03D, 0.03D, 0.03D).offset(-camX, -camY, -camZ);

        beginShaderSafe3D(inverted);
        try {
            if (RTConfigVisualsConfig.entityOverlayFill) {
                drawStyledFill(relBox, style, col1, col2, fillCol, speed, timeSec);
            }
            drawStyledWireframe(relBox, style, col1, col2, width, speed, timeSec);
        } finally {
            endShaderSafe3D();
        }
    }

    /**
     * Raycasts along the player's crosshair up to maxRange (clamped by blocking terrain)
     * and returns the exact living entity being aimed at, matching filter rules.
     */
    private static EntityLivingBase findLookedAtLivingEntity(Minecraft mc, EntityPlayer self, float pt,
                                                             double maxRange, int filter) {
        Vec3 eyes = self.getPositionEyes(pt);
        Vec3 look = self.getLook(pt);
        if (eyes == null || look == null) return null;

        Vec3 rayEnd = eyes.addVector(look.xCoord * maxRange, look.yCoord * maxRange, look.zCoord * maxRange);
        MovingObjectPosition blockHit = mc.theWorld.rayTraceBlocks(eyes, rayEnd, false, false, true);
        double limitDist = maxRange;
        if (blockHit != null && blockHit.hitVec != null) {
            limitDist = Math.min(maxRange, eyes.distanceTo(blockHit.hitVec));
        }
        Vec3 clippedEnd = eyes.addVector(look.xCoord * limitDist, look.yCoord * limitDist, look.zCoord * limitDist);

        List<Entity> entities = mc.theWorld.loadedEntityList;
        EntityLivingBase closest = null;
        double closestDist = limitDist;

        for (int i = 0; i < entities.size(); i++) {
            Entity ent = entities.get(i);
            if (!(ent instanceof EntityLivingBase) || ent == self || ent.isDead) continue;
            EntityLivingBase living = (EntityLivingBase) ent;
            if (living.getHealth() <= 0.0f) continue;

            boolean isPlayer = ent instanceof EntityPlayer;
            if (filter == 1 && !isPlayer) continue;
            if (filter == 2 && isPlayer) continue;
            if (ent.isInvisibleToPlayer(self)) continue;

            double ex = ent.lastTickPosX + (ent.posX - ent.lastTickPosX) * (double) pt;
            double ey = ent.lastTickPosY + (ent.posY - ent.lastTickPosY) * (double) pt;
            double ez = ent.lastTickPosZ + (ent.posZ - ent.lastTickPosZ) * (double) pt;
            AxisAlignedBB rawBb = ent.getEntityBoundingBox();
            if (rawBb == null) continue;

            double pad = ent.getCollisionBorderSize();
            AxisAlignedBB bb = rawBb.offset(ex - ent.posX, ey - ent.posY, ez - ent.posZ).expand(pad, pad, pad);
            if (bb.isVecInside(eyes)) {
                return living;
            }

            MovingObjectPosition intercept = bb.calculateIntercept(eyes, clippedEnd);
            if (intercept != null && intercept.hitVec != null) {
                double hitDist = eyes.distanceTo(intercept.hitVec);
                if (hitDist <= closestDist) {
                    closestDist = hitDist;
                    closest = living;
                }
            }
        }
        return closest;
    }

    /**
     * Outlines the aimed-at entity's articulated 3D model silhouette using backface wireframe hull
     * with GL_TEXTURE_ENV GL_CONSTANT color lock so entity skins don't overwrite the outline tint.
     */
    private static void renderSingleEntityModelSilhouette(Minecraft mc, EntityLivingBase target, float pt,
                                                          double camX, double camY, double camZ,
                                                          int style, boolean inverted,
                                                          int col1, int col2, int fillCol, float width,
                                                          float speed, double timeSec) {
        boolean any = false;
        boolean prevShadows = mc.getRenderManager().isRenderShadow();
        try {
            double ex = target.lastTickPosX + (target.posX - target.lastTickPosX) * (double) pt;
            double ey = target.lastTickPosY + (target.posY - target.lastTickPosY) * (double) pt;
            double ez = target.lastTickPosZ + (target.posZ - target.lastTickPosZ) * (double) pt;

            any = true;
            renderingEntityOverlay = true;
            mc.getRenderManager().setRenderShadow(false);
            beginShaderSafe3D(inverted);
            GlStateManager.enableDepth();
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GlStateManager.enableTexture2D();
            setTexEnvConstantMode();

            int dynCol = computeEntityStyleColor(style, col1, col2, speed, timeSec, target.getEntityId());
            float dynWidth = width;
            if (style == STYLE_PULSING) {
                float pulse = (float) (0.5 + 0.5 * Math.sin(timeSec * speed * 3.2));
                dynWidth = width * (0.9f + 0.45f * pulse);
            }

            float yaw = target.prevRotationYaw + (target.rotationYaw - target.prevRotationYaw) * pt;
            double rx = ex - camX;
            double ry = ey - camY;
            double rz = ez - camZ;

            // Optional soft translucent 3D model fill pass
            if (RTConfigVisualsConfig.entityOverlayFill) {
                int aFill = (fillCol >>> 24) & 0xFF;
                if (aFill > 2) {
                    int fillArgb = (style == STYLE_GRADIENT || style == STYLE_RAINBOW)
                            ? withAlpha(dynCol, aFill)
                            : (inverted ? 0x55FFFFFF : fillCol);
                    setTexEnvColor(fillArgb);
                    GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_FILL);
                    GlStateManager.enableCull();
                    GlStateManager.cullFace(GL11.GL_BACK);
                    mc.getRenderManager().doRenderEntity(target, rx, ry, rz, yaw, pt, true);
                }
            }

            // Back-face wireframe silhouette contour pass
            setTexEnvColor(dynCol);
            GlStateManager.enableCull();
            GlStateManager.cullFace(GL11.GL_FRONT);
            GL11.glPolygonMode(GL11.GL_BACK, GL11.GL_LINE);
            GL11.glLineWidth(Math.max(1.5f, dynWidth * 1.85f));
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_LINE);
            GL11.glPolygonOffset(-1.0f, -2.0f);
            mc.getRenderManager().doRenderEntity(target, rx, ry, rz, yaw, pt, true);
            GL11.glDisable(GL11.GL_POLYGON_OFFSET_LINE);
            GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_FILL);
        } catch (Throwable ignored) {
        } finally {
            if (any) {
                GL11.glDisable(GL11.GL_POLYGON_OFFSET_LINE);
                GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_FILL);
                GlStateManager.cullFace(GL11.GL_BACK);
                GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
                mc.getRenderManager().setRenderShadow(prevShadows);
                endShaderSafe3D();
                renderingEntityOverlay = false;
            }
        }
    }

    private static void setTexEnvConstantMode() {
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL13.GL_COMBINE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB, GL11.GL_REPLACE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB, GL13.GL_CONSTANT);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_RGB, GL11.GL_SRC_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_ALPHA, GL11.GL_REPLACE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_ALPHA, GL13.GL_CONSTANT);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_ALPHA, GL11.GL_SRC_ALPHA);
    }

    private static void setTexEnvColor(int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255.0f;
        float r = ((argb >>> 16) & 0xFF) / 255.0f;
        float g = ((argb >>> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;
        ENV_COLOR_BUF.clear();
        ENV_COLOR_BUF.put(r).put(g).put(b).put(a);
        ENV_COLOR_BUF.flip();
        GL11.glTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, ENV_COLOR_BUF);
    }

    private static int computeEntityStyleColor(int style, int col1, int col2, float speed, double timeSec, int seed) {
        if (style == STYLE_GRADIENT) {
            return enchantGlintColor(seed * 0.4, 1.0, seed * 0.25, col1, col2, (col1 >>> 24) & 0xFF, speed, timeSec);
        }
        if (style == STYLE_RAINBOW) {
            return withAlpha(rainbowColor(timeSec * speed * 0.35), (col1 >>> 24) & 0xFF);
        }
        if (style == STYLE_PULSING) {
            float pulse = (float) (0.5 + 0.5 * Math.sin(timeSec * speed * 3.2));
            int mixed = lerpRgb(col1, col2, pulse);
            int alpha = Math.max(85, Math.round(((col1 >>> 24) & 0xFF) * (0.5f + 0.5f * pulse)));
            return withAlpha(mixed, alpha);
        }
        if (style == STYLE_INVERTED) {
            return 0xFFFFFFFF;
        }
        return col1;
    }

    private static double distanceToAABB(Vec3 p, AxisAlignedBB b) {
        double cx = Math.max(b.minX, Math.min(p.xCoord, b.maxX));
        double cy = Math.max(b.minY, Math.min(p.yCoord, b.maxY));
        double cz = Math.max(b.minZ, Math.min(p.zCoord, b.maxZ));
        double dx = p.xCoord - cx;
        double dy = p.yCoord - cy;
        double dz = p.zCoord - cz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Enchantment-glint-style smooth diagonal dual-wave color gradient across 3D coordinates.
     */
    private static int enchantGlintColor(double x, double y, double z, int col1, int col2, int alphaOverride, float speed, double timeSec) {
        double phase1 = (x * 2.2 + y * 2.5 + z * 2.0) - timeSec * speed * 3.2;
        double phase2 = (x * 1.6 - y * 2.1 + z * 2.4) + timeSec * speed * 2.1;
        double wave1 = 0.5 + 0.5 * Math.sin(phase1);
        double wave2 = 0.5 + 0.5 * Math.sin(phase2);
        float blendRatio = (float) (0.55 * wave1 + 0.45 * wave2);
        int base = lerpRgb(col1, col2, blendRatio);

        // Luminous enchantment shimmer crest
        float crest = (float) Math.pow(Math.max(0.0, Math.sin((phase1 - phase2) * 0.65)), 4.0);
        int highlight = lerpRgb(col2, 0xFFFFFFFF, 0.55f);
        int result = lerpRgb(base, highlight, crest * 0.52f);
        return alphaOverride >= 0 ? withAlpha(result, alphaOverride) : result;
    }

    private static void drawStyledFill(AxisAlignedBB b, int style, int col1, int col2, int fillArgb, float speed, double timeSec) {
        int aByte = (fillArgb >>> 24) & 0xFF;
        if (aByte < 2) return;

        GlStateManager.disableCull();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);

        if (style == STYLE_GRADIENT) {
            emitGlintSubdividedFace(wr, b.minX, b.minY, b.minZ, b.maxX - b.minX, 0, 0, 0, 0, b.maxZ - b.minZ, col1, col2, aByte, speed, timeSec);
            emitGlintSubdividedFace(wr, b.minX, b.maxY, b.minZ, b.maxX - b.minX, 0, 0, 0, 0, b.maxZ - b.minZ, col1, col2, aByte, speed, timeSec);
            emitGlintSubdividedFace(wr, b.minX, b.minY, b.minZ, b.maxX - b.minX, 0, 0, 0, b.maxY - b.minY, 0, col1, col2, aByte, speed, timeSec);
            emitGlintSubdividedFace(wr, b.minX, b.minY, b.maxZ, b.maxX - b.minX, 0, 0, 0, b.maxY - b.minY, 0, col1, col2, aByte, speed, timeSec);
            emitGlintSubdividedFace(wr, b.minX, b.minY, b.minZ, 0, 0, b.maxZ - b.minZ, 0, b.maxY - b.minY, 0, col1, col2, aByte, speed, timeSec);
            emitGlintSubdividedFace(wr, b.maxX, b.minY, b.minZ, 0, 0, b.maxZ - b.minZ, 0, b.maxY - b.minY, 0, col1, col2, aByte, speed, timeSec);
        } else {
            int topCol = fillArgb;
            int botCol = fillArgb;
            if (style == STYLE_RAINBOW) {
                int cTop = rainbowColor(timeSec * speed * 0.35);
                int cBot = rainbowColor(timeSec * speed * 0.35 + 0.25);
                topCol = withAlpha(cTop, aByte);
                botCol = withAlpha(cBot, aByte);
            } else if (style == STYLE_PULSING) {
                float pulse = (float) (0.35 + 0.65 * (0.5 + 0.5 * Math.sin(timeSec * speed * 3.2)));
                topCol = withAlpha(col1, Math.round(aByte * pulse));
                botCol = withAlpha(col2, Math.round(aByte * pulse));
            }
            emitQuad(wr, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ, botCol, botCol);
            emitQuad(wr, b.minX, b.maxY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.maxY, b.minZ, b.minX, b.maxY, b.minZ, topCol, topCol);
            emitQuad(wr, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.minY, b.minZ, botCol, topCol);
            emitQuad(wr, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, b.minX, b.minY, b.maxZ, botCol, topCol);
            emitQuad(wr, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ, b.minX, b.minY, b.minZ, botCol, topCol);
            emitQuad(wr, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.minY, b.maxZ, botCol, topCol);
        }

        tess.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableCull();
    }

    private static void emitGlintSubdividedFace(WorldRenderer wr,
                                                double ox, double oy, double oz,
                                                double ux, double uy, double uz,
                                                double vx, double vy, double vz,
                                                int col1, int col2, int aByte, float speed, double timeSec) {
        final int grid = 4;
        for (int iu = 0; iu < grid; iu++) {
            double u0 = iu / (double) grid;
            double u1 = (iu + 1) / (double) grid;
            for (int iv = 0; iv < grid; iv++) {
                double v0 = iv / (double) grid;
                double v1 = (iv + 1) / (double) grid;

                double x0 = ox + ux * u0 + vx * v0, y0 = oy + uy * u0 + vy * v0, z0 = oz + uz * u0 + vz * v0;
                double x1 = ox + ux * u1 + vx * v0, y1 = oy + uy * u1 + vy * v0, z1 = oz + uz * u1 + vz * v0;
                double x2 = ox + ux * u1 + vx * v1, y2 = oy + uy * u1 + vy * v1, z2 = oz + uz * u1 + vz * v1;
                double x3 = ox + ux * u0 + vx * v1, y3 = oy + uy * u0 + vy * v1, z3 = oz + uz * u0 + vz * v1;

                putPosCol(wr, x0, y0, z0, enchantGlintColor(x0, y0, z0, col1, col2, aByte, speed, timeSec));
                putPosCol(wr, x1, y1, z1, enchantGlintColor(x1, y1, z1, col1, col2, aByte, speed, timeSec));
                putPosCol(wr, x2, y2, z2, enchantGlintColor(x2, y2, z2, col1, col2, aByte, speed, timeSec));
                putPosCol(wr, x3, y3, z3, enchantGlintColor(x3, y3, z3, col1, col2, aByte, speed, timeSec));
            }
        }
    }

    private static void drawStyledWireframe(AxisAlignedBB b, int style, int col1, int col2, float width, float speed, double timeSec) {
        if (style == STYLE_CORNERS) {
            GL11.glLineWidth(width);
            drawCornerBrackets(b, col1);
            return;
        }

        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();

        if (style == STYLE_GRADIENT) {
            GL11.glLineWidth(width);
            int lineAlpha = (col1 >>> 24) & 0xFF;
            wr.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
            emitGlintEdge(wr, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, col1, col2, lineAlpha, speed, timeSec);
            emitGlintEdge(wr, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, col1, col2, lineAlpha, speed, timeSec);
            emitGlintEdge(wr, b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ, col1, col2, lineAlpha, speed, timeSec);
            emitGlintEdge(wr, b.minX, b.minY, b.maxZ, b.minX, b.minY, b.minZ, col1, col2, lineAlpha, speed, timeSec);

            emitGlintEdge(wr, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, col1, col2, lineAlpha, speed, timeSec);
            emitGlintEdge(wr, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, col1, col2, lineAlpha, speed, timeSec);
            emitGlintEdge(wr, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, col1, col2, lineAlpha, speed, timeSec);
            emitGlintEdge(wr, b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ, col1, col2, lineAlpha, speed, timeSec);

            emitGlintEdge(wr, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, col1, col2, lineAlpha, speed, timeSec);
            emitGlintEdge(wr, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, col1, col2, lineAlpha, speed, timeSec);
            emitGlintEdge(wr, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, col1, col2, lineAlpha, speed, timeSec);
            emitGlintEdge(wr, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, col1, col2, lineAlpha, speed, timeSec);
            tess.draw();
            GlStateManager.shadeModel(GL11.GL_FLAT);
            return;
        }

        int botCol = col1;
        int topCol = col1;
        float finalWidth = width;

        if (style == STYLE_RAINBOW) {
            botCol = withAlpha(rainbowColor(timeSec * speed * 0.35), (col1 >>> 24) & 0xFF);
            topCol = withAlpha(rainbowColor(timeSec * speed * 0.35 + 0.35), (col1 >>> 24) & 0xFF);
        } else if (style == STYLE_PULSING) {
            float pulse = (float) (0.5 + 0.5 * Math.sin(timeSec * speed * 3.2));
            int mixed = lerpRgb(col1, col2, pulse);
            int alpha = Math.max(70, Math.round(((col1 >>> 24) & 0xFF) * (0.45f + 0.55f * pulse)));
            botCol = withAlpha(mixed, alpha);
            topCol = withAlpha(mixed, alpha);
            finalWidth = width * (0.85f + 0.45f * pulse);
        }

        GL11.glLineWidth(finalWidth);
        wr.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);

        emitEdge(wr, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, botCol, botCol);
        emitEdge(wr, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, botCol, botCol);
        emitEdge(wr, b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ, botCol, botCol);
        emitEdge(wr, b.minX, b.minY, b.maxZ, b.minX, b.minY, b.minZ, botCol, botCol);

        emitEdge(wr, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, topCol, topCol);
        emitEdge(wr, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, topCol, topCol);
        emitEdge(wr, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, topCol, topCol);
        emitEdge(wr, b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ, topCol, topCol);

        emitEdge(wr, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, botCol, topCol);
        emitEdge(wr, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, botCol, topCol);
        emitEdge(wr, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, botCol, topCol);
        emitEdge(wr, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, botCol, topCol);

        tess.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
    }

    private static void emitGlintEdge(WorldRenderer wr,
                                      double x1, double y1, double z1,
                                      double x2, double y2, double z2,
                                      int col1, int col2, int alphaByte, float speed, double timeSec) {
        final int segs = 6;
        for (int s = 0; s < segs; s++) {
            double t0 = s / (double) segs;
            double t1 = (s + 1) / (double) segs;
            double sx0 = x1 + (x2 - x1) * t0;
            double sy0 = y1 + (y2 - y1) * t0;
            double sz0 = z1 + (z2 - z1) * t0;
            double sx1 = x1 + (x2 - x1) * t1;
            double sy1 = y1 + (y2 - y1) * t1;
            double sz1 = z1 + (z2 - z1) * t1;
            int c0 = enchantGlintColor(sx0, sy0, sz0, col1, col2, alphaByte, speed, timeSec);
            int c1 = enchantGlintColor(sx1, sy1, sz1, col1, col2, alphaByte, speed, timeSec);
            emitEdge(wr, sx0, sy0, sz0, sx1, sy1, sz1, c0, c1);
        }
    }

    private static void drawCornerBrackets(AxisAlignedBB b, int col) {
        double lx = (b.maxX - b.minX) * 0.24;
        double ly = (b.maxY - b.minY) * 0.24;
        double lz = (b.maxZ - b.minZ) * 0.24;

        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);

        double[] xs = {b.minX, b.maxX};
        double[] ys = {b.minY, b.maxY};
        double[] zs = {b.minZ, b.maxZ};
        for (int xi = 0; xi < 2; xi++) {
            double x = xs[xi];
            double sx = xi == 0 ? lx : -lx;
            for (int yi = 0; yi < 2; yi++) {
                double y = ys[yi];
                double sy = yi == 0 ? ly : -ly;
                for (int zi = 0; zi < 2; zi++) {
                    double z = zs[zi];
                    double sz = zi == 0 ? lz : -lz;
                    emitEdge(wr, x, y, z, x + sx, y, z, col, col);
                    emitEdge(wr, x, y, z, x, y + sy, z, col, col);
                    emitEdge(wr, x, y, z, x, y, z + sz, col, col);
                }
            }
        }
        tess.draw();
    }

    /**
     * Renders the user's faint, smoothly blinking 16x16 drawn emblem onto the aimed block face.
     */
    private static void drawBlinkingFacePattern(AxisAlignedBB b, EnumFacing face, double timeSec) {
        String grid = RTConfigVisualsConfig.getSanitizedBlockPatternGrid();
        int n = RTConfigVisualsConfig.BLOCK_PATTERN_GRID_SIZE;
        double blinkSpeed = Math.max(0.2f, RTConfigVisualsConfig.blockOverlayPatternBlinkSpeed);
        double blinkWave = 0.14 + 0.86 * (0.5 + 0.5 * Math.sin(timeSec * blinkSpeed * Math.PI * 1.4));
        float maxAlpha = Math.max(0.03f, Math.min(0.55f, RTConfigVisualsConfig.blockOverlayPatternAlpha));
        float alpha = (float) (maxAlpha * blinkWave);
        if (alpha <= 0.005f) return;

        OneColor pc = RTConfigVisualsConfig.blockOverlayPatternColor;
        int rgb = pc != null ? pc.getRGB() : 0xFFFFFFFF;
        float r = ((rgb >>> 16) & 0xFF) / 255.0f;
        float g = ((rgb >>> 8) & 0xFF) / 255.0f;
        float bl = (rgb & 0xFF) / 255.0f;

        double ox;
        double oy;
        double oz;
        double ux = 0, uy = 0, uz = 0;
        double vx = 0, vy = 0, vz = 0;
        double eps = 0.0035D;
        double dx = b.maxX - b.minX;
        double dy = b.maxY - b.minY;
        double dz = b.maxZ - b.minZ;

        switch (face) {
            case UP:
                ox = b.minX; oy = b.maxY + eps; oz = b.minZ;
                ux = dx / n; vz = dz / n;
                break;
            case DOWN:
                ox = b.minX; oy = b.minY - eps; oz = b.minZ;
                ux = dx / n; vz = dz / n;
                break;
            case NORTH:
                ox = b.maxX; oy = b.maxY; oz = b.minZ - eps;
                ux = -dx / n; vy = -dy / n;
                break;
            case SOUTH:
                ox = b.minX; oy = b.maxY; oz = b.maxZ + eps;
                ux = dx / n; vy = -dy / n;
                break;
            case WEST:
                ox = b.minX - eps; oy = b.maxY; oz = b.minZ;
                uz = dz / n; vy = -dy / n;
                break;
            case EAST:
            default:
                ox = b.maxX + eps; oy = b.maxY; oz = b.maxZ;
                uz = -dz / n; vy = -dy / n;
                break;
        }

        GlStateManager.disableCull();
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        boolean started = false;

        for (int py = 0; py < n; py++) {
            for (int px = 0; px < n; px++) {
                if (grid.charAt(py * n + px) != '1') continue;
                if (!started) {
                    wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
                    started = true;
                }
                double x0 = ox + px * ux + py * vx;
                double y0 = oy + px * uy + py * vy;
                double z0 = oz + px * uz + py * vz;

                double x1 = x0 + ux;
                double y1 = y0 + uy;
                double z1 = z0 + uz;

                double x2 = x1 + vx;
                double y2 = y1 + vy;
                double z2 = z1 + vz;

                double x3 = x0 + vx;
                double y3 = y0 + vy;
                double z3 = z0 + vz;

                wr.pos(x0, y0, z0).color(r, g, bl, alpha).endVertex();
                wr.pos(x1, y1, z1).color(r, g, bl, alpha).endVertex();
                wr.pos(x2, y2, z2).color(r, g, bl, alpha).endVertex();
                wr.pos(x3, y3, z3).color(r, g, bl, alpha).endVertex();
            }
        }
        if (started) {
            tess.draw();
        }
        GlStateManager.enableCull();
    }

    private static void emitQuad(WorldRenderer wr,
                                 double x1, double y1, double z1,
                                 double x2, double y2, double z2,
                                 double x3, double y3, double z3,
                                 double x4, double y4, double z4,
                                 int cBottom, int cTop) {
        putPosCol(wr, x1, y1, z1, cBottom);
        putPosCol(wr, x2, y2, z2, cTop);
        putPosCol(wr, x3, y3, z3, cTop);
        putPosCol(wr, x4, y4, z4, cBottom);
    }

    private static void emitEdge(WorldRenderer wr,
                                 double x1, double y1, double z1,
                                 double x2, double y2, double z2,
                                 int c1, int c2) {
        putPosCol(wr, x1, y1, z1, c1);
        putPosCol(wr, x2, y2, z2, c2);
    }

    private static void putPosCol(WorldRenderer wr, double x, double y, double z, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255.0f;
        float r = ((argb >>> 16) & 0xFF) / 255.0f;
        float g = ((argb >>> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;
        wr.pos(x, y, z).color(r, g, b, a).endVertex();
    }

    private static int withAlpha(int rgb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0x00FFFFFF);
    }

    private static int rainbowColor(double phase) {
        float hue = (float) (phase - Math.floor(phase));
        return Color.HSBtoRGB(hue, 0.88f, 1.0f);
    }

    private static int lerpRgb(int a, int b, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF;
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int ra = Math.round(aa + (ba - aa) * k);
        int rr = Math.round(ar + (br - ar) * k);
        int rg = Math.round(ag + (bg - ag) * k);
        int rb = Math.round(ab + (bb - ab) * k);
        return (ra << 24) | (rr << 16) | (rg << 8) | rb;
    }
}
