package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Shader-safe 3D Kill Effects for Minecraft 1.8.9:
 * - Cube Shatter: glowing cubes bursting outward with gravity
 * - Lightning & Shockwave: sky lightning strike + expanding ground ring
 * - Soul Vortex: rising spiral energy helix into the sky
 */
public class RTConfigKillEffects {
    public static final RTConfigKillEffects INSTANCE = new RTConfigKillEffects();

    private static final int TYPE_CUBES = 0;
    private static final int TYPE_LIGHTNING = 1;
    private static final int TYPE_SOUL_VORTEX = 2;

    private static final class AttackRecord {
        double lastX;
        double lastY;
        double lastZ;
        float height;
        long expireMs;
        boolean triggered;
    }

    private static final class CubeParticle {
        double vx, vy, vz;
        float size;
    }

    private static final class ActiveEffect {
        final int type;
        final double x, y, z;
        final float height;
        final int colorArgb;
        final long startMs;
        final long durationMs;
        final List<CubeParticle> cubes = new ArrayList<>();
        final double[] boltOffsets = new double[16];

        ActiveEffect(int type, double x, double y, double z, float height, int colorArgb, long durationMs, Random rng) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.z = z;
            this.height = height;
            this.colorArgb = colorArgb;
            this.startMs = System.currentTimeMillis();
            this.durationMs = Math.max(400L, durationMs);

            if (type == TYPE_CUBES) {
                for (int i = 0; i < 24; i++) {
                    CubeParticle c = new CubeParticle();
                    double angle = rng.nextDouble() * Math.PI * 2.0;
                    double speed = 0.9 + rng.nextDouble() * 2.4;
                    c.vx = Math.cos(angle) * speed;
                    c.vy = 1.4 + rng.nextDouble() * 2.6;
                    c.vz = Math.sin(angle) * speed;
                    c.size = 0.08f + rng.nextFloat() * 0.11f;
                    cubes.add(c);
                }
            } else if (type == TYPE_LIGHTNING) {
                for (int i = 0; i < boltOffsets.length; i++) {
                    boltOffsets[i] = (rng.nextDouble() - 0.5) * 0.85;
                }
            }
        }
    }

    private final Map<Integer, AttackRecord> recentTargets = new HashMap<>();
    private final List<ActiveEffect> activeEffects = new ArrayList<>();
    private final Random random = new Random();

    public static int sessionKills = 0;
    private static long lastKillTimestampMs = 0L;

    private RTConfigKillEffects() {
    }

    public static long getLastKillTimestampMs() {
        return lastKillTimestampMs;
    }

    @SubscribeEvent
    public void onAttackEntity(AttackEntityEvent event) {
        if (event == null || event.entityPlayer == null || event.target == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || event.entityPlayer != mc.thePlayer) return;
        if (!(event.target instanceof EntityLivingBase)) return;

        AttackRecord rec = new AttackRecord();
        rec.lastX = event.target.posX;
        rec.lastY = event.target.posY;
        rec.lastZ = event.target.posZ;
        rec.height = Math.max(1.2f, event.target.height);
        rec.expireMs = System.currentTimeMillis() + 3000L;
        rec.triggered = false;
        recentTargets.put(event.target.getEntityId(), rec);
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event == null || event.entityLiving == null) return;
        EntityLivingBase dead = event.entityLiving;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || dead == mc.thePlayer) return;

        AttackRecord rec = recentTargets.get(dead.getEntityId());
        if (rec != null && !rec.triggered && System.currentTimeMillis() <= rec.expireMs) {
            rec.triggered = true;
            triggerKill(dead.posX, dead.posY, dead.posZ, dead.height);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null) return;

        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Integer, AttackRecord>> it = recentTargets.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, AttackRecord> entry = it.next();
            AttackRecord rec = entry.getValue();
            if (now > rec.expireMs) {
                it.remove();
                continue;
            }
            Entity ent = mc.theWorld.getEntityByID(entry.getKey());
            if (ent == null) {
                if (!rec.triggered) {
                    rec.triggered = true;
                    triggerKill(rec.lastX, rec.lastY, rec.lastZ, rec.height);
                }
                it.remove();
            } else {
                rec.lastX = ent.posX;
                rec.lastY = ent.posY;
                rec.lastZ = ent.posZ;
                if (!rec.triggered && ent instanceof EntityLivingBase) {
                    EntityLivingBase living = (EntityLivingBase) ent;
                    if (living.deathTime == 1 || living.isDead || living.getHealth() <= 0.0f) {
                        rec.triggered = true;
                        triggerKill(ent.posX, ent.posY, ent.posZ, ent.height);
                    }
                }
            }
        }
    }

    public void triggerKill(double x, double y, double z, float height) {
        sessionKills++;
        lastKillTimestampMs = System.currentTimeMillis();

        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.killEffectsEnabled) return;

        int argb = RTConfigVisualsConfig.killEffectColor != null
                ? RTConfigVisualsConfig.killEffectColor.getRGB()
                : 0xF0E11D2E;
        long dur = Math.round(Math.max(0.5f, RTConfigVisualsConfig.killEffectDuration) * 1000.0f);
        activeEffects.add(new ActiveEffect(RTConfigVisualsConfig.killEffectType, x, y, z, Math.max(1.2f, height), argb, dur, random));
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        if (activeEffects.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return;

        EntityPlayer self = mc.thePlayer;
        float pt = event.partialTicks;
        double camX = self.lastTickPosX + (self.posX - self.lastTickPosX) * (double) pt;
        double camY = self.lastTickPosY + (self.posY - self.lastTickPosY) * (double) pt;
        double camZ = self.lastTickPosZ + (self.posZ - self.lastTickPosZ) * (double) pt;

        long now = System.currentTimeMillis();
        RTConfigWorldOverlayRenderer.beginShaderSafe3D(false);
        try {
            Iterator<ActiveEffect> it = activeEffects.iterator();
            while (it.hasNext()) {
                ActiveEffect fx = it.next();
                long elapsed = now - fx.startMs;
                if (elapsed >= fx.durationMs) {
                    it.remove();
                    continue;
                }
                float t = (float) elapsed / (float) fx.durationMs;
                double rx = fx.x - camX;
                double ry = fx.y - camY;
                double rz = fx.z - camZ;

                if (fx.type == TYPE_CUBES) {
                    renderCubes(fx, rx, ry, rz, t);
                } else if (fx.type == TYPE_LIGHTNING) {
                    renderLightning(fx, rx, ry, rz, t);
                } else {
                    renderSoulVortex(fx, rx, ry, rz, t);
                }
            }
        } finally {
            RTConfigWorldOverlayRenderer.endShaderSafe3D();
        }
    }

    private void renderCubes(ActiveEffect fx, double rx, double ry, double rz, float t) {
        float fade = 1.0f - t;
        float r = ((fx.colorArgb >>> 16) & 0xFF) / 255.0f;
        float g = ((fx.colorArgb >>> 8) & 0xFF) / 255.0f;
        float b = (fx.colorArgb & 0xFF) / 255.0f;
        float a = Math.max(0.05f, (((fx.colorArgb >>> 24) & 0xFF) / 255.0f) * fade);

        GlStateManager.disableCull();
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);

        double sec = t * (fx.durationMs / 1000.0);
        for (int i = 0; i < fx.cubes.size(); i++) {
            CubeParticle cp = fx.cubes.get(i);
            double px = rx + cp.vx * sec;
            double py = ry + fx.height * 0.5 + cp.vy * sec - 4.2 * sec * sec;
            double pz = rz + cp.vz * sec;
            float s = cp.size * (0.35f + 0.65f * fade);
            emitCube(wr, px, py, pz, s, r, g, b, a);
        }

        tess.draw();
        GlStateManager.enableCull();
    }

    private void renderLightning(ActiveEffect fx, double rx, double ry, double rz, float t) {
        float fade = 1.0f - t;
        float r = ((fx.colorArgb >>> 16) & 0xFF) / 255.0f;
        float g = ((fx.colorArgb >>> 8) & 0xFF) / 255.0f;
        float b = (fx.colorArgb & 0xFF) / 255.0f;
        float a = Math.max(0.05f, fade);

        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();

        // Jagged sky bolt
        GL11.glLineWidth(3.6f * (1.0f - 0.5f * t));
        wr.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        int segs = 8;
        for (int i = 0; i <= segs; i++) {
            double frac = (double) i / (double) segs;
            double by = ry + frac * 14.0;
            double bx = rx + (i == 0 ? 0.0 : fx.boltOffsets[(i * 2) % fx.boltOffsets.length] * frac);
            double bz = rz + (i == 0 ? 0.0 : fx.boltOffsets[(i * 2 + 1) % fx.boltOffsets.length] * frac);
            wr.pos(bx, by, bz).color(r, g, b, a).endVertex();
        }
        tess.draw();

        // Expanding ground shockwave ring
        GL11.glLineWidth(2.6f);
        wr.begin(GL11.GL_LINE_LOOP, DefaultVertexFormats.POSITION_COLOR);
        double radius = 0.3 + t * 3.1;
        int ringSegs = 28;
        for (int i = 0; i < ringSegs; i++) {
            double ang = (Math.PI * 2.0 * i) / ringSegs;
            wr.pos(rx + Math.cos(ang) * radius, ry + 0.08, rz + Math.sin(ang) * radius).color(1f, 1f, 1f, a).endVertex();
        }
        tess.draw();
    }

    private void renderSoulVortex(ActiveEffect fx, double rx, double ry, double rz, float t) {
        float fade = 1.0f - t;
        float r = ((fx.colorArgb >>> 16) & 0xFF) / 255.0f;
        float g = ((fx.colorArgb >>> 8) & 0xFF) / 255.0f;
        float b = (fx.colorArgb & 0xFF) / 255.0f;
        float a = Math.max(0.06f, fade);

        GlStateManager.disableCull();
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);

        for (int i = 0; i < 18; i++) {
            double offset = i * 0.045;
            double pt = t + offset * 0.5;
            double angle = pt * 12.0 + i * 0.7;
            double rad = (1.15 - t * 0.75) * (0.5 + 0.5 * ((i % 3) / 2.0));
            double px = rx + Math.cos(angle) * rad;
            double py = ry + t * 4.2 + (i * 0.14);
            double pz = rz + Math.sin(angle) * rad;
            emitCube(wr, px, py, pz, 0.075f * fade, r, g, b, a);
        }

        tess.draw();
        GlStateManager.enableCull();
    }

    private static void emitCube(WorldRenderer wr, double cx, double cy, double cz, float s, float r, float g, float b, float a) {
        double x0 = cx - s, x1 = cx + s;
        double y0 = cy - s, y1 = cy + s;
        double z0 = cz - s, z1 = cz + s;

        wr.pos(x0, y0, z0).color(r, g, b, a).endVertex();
        wr.pos(x1, y0, z0).color(r, g, b, a).endVertex();
        wr.pos(x1, y0, z1).color(r, g, b, a).endVertex();
        wr.pos(x0, y0, z1).color(r, g, b, a).endVertex();

        wr.pos(x0, y1, z1).color(r, g, b, a).endVertex();
        wr.pos(x1, y1, z1).color(r, g, b, a).endVertex();
        wr.pos(x1, y1, z0).color(r, g, b, a).endVertex();
        wr.pos(x0, y1, z0).color(r, g, b, a).endVertex();

        wr.pos(x0, y0, z0).color(r, g, b, a).endVertex();
        wr.pos(x0, y1, z0).color(r, g, b, a).endVertex();
        wr.pos(x1, y1, z0).color(r, g, b, a).endVertex();
        wr.pos(x1, y0, z0).color(r, g, b, a).endVertex();

        wr.pos(x1, y0, z1).color(r, g, b, a).endVertex();
        wr.pos(x1, y1, z1).color(r, g, b, a).endVertex();
        wr.pos(x0, y1, z1).color(r, g, b, a).endVertex();
        wr.pos(x0, y0, z1).color(r, g, b, a).endVertex();

        wr.pos(x0, y0, z1).color(r, g, b, a).endVertex();
        wr.pos(x0, y1, z1).color(r, g, b, a).endVertex();
        wr.pos(x0, y1, z0).color(r, g, b, a).endVertex();
        wr.pos(x0, y0, z0).color(r, g, b, a).endVertex();

        wr.pos(x1, y0, z0).color(r, g, b, a).endVertex();
        wr.pos(x1, y1, z0).color(r, g, b, a).endVertex();
        wr.pos(x1, y1, z1).color(r, g, b, a).endVertex();
        wr.pos(x1, y0, z1).color(r, g, b, a).endVertex();
    }
}
