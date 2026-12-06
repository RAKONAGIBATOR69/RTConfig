package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime state controller for Chunk Animator (1.8.9 Forge).
 * Tracks newly positioned RenderChunks for smooth entry easing AND unloading chunk columns
 * for exact time-reversed exit easing in preRenderChunk before client-side chunk removal.
 */
public final class RTConfigChunkAnimator {
    private static final class ChunkAnimState {
        final int x;
        final int y;
        final int z;
        final long startMs;

        ChunkAnimState(int x, int y, int z, long startMs) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.startMs = startMs;
        }
    }

    private static final class UnloadingChunkState {
        final int chunkX;
        final int chunkZ;
        final long startMs;

        UnloadingChunkState(int chunkX, int chunkZ, long startMs) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.startMs = startMs;
        }
    }

    private static final Map<RenderChunk, ChunkAnimState> CHUNK_STATES =
            Collections.synchronizedMap(new WeakHashMap<RenderChunk, ChunkAnimState>());
    private static final Map<Long, UnloadingChunkState> UNLOADING_CHUNKS = new ConcurrentHashMap<>();

    private static volatile WorldClient trackedWorld = null;
    private static volatile boolean flushingUnload = false;

    private RTConfigChunkAnimator() {
    }

    private static long packChunkKey(int chunkX, int chunkZ) {
        return (((long) chunkX) << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    public static void clear() {
        CHUNK_STATES.clear();
        UNLOADING_CHUNKS.clear();
        trackedWorld = null;
        flushingUnload = false;
    }

    public static void onSetPosition(RenderChunk chunk, BlockPos pos) {
        if (chunk == null || pos == null) return;
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.chunkAnimatorEnabled) return;

        int px = pos.getX();
        int py = pos.getY();
        int pz = pos.getZ();
        long key = packChunkKey(px >> 4, pz >> 4);
        if (UNLOADING_CHUNKS.containsKey(key)) {
            return;
        }

        long now = System.currentTimeMillis();
        ChunkAnimState existing = CHUNK_STATES.get(chunk);
        if (existing == null || existing.x != px || existing.y != py || existing.z != pz) {
            CHUNK_STATES.put(chunk, new ChunkAnimState(px, py, pz, now));
        }
    }

    /**
     * Intercepts WorldClient.doPreChunk(chunkX, chunkZ, loadChunk).
     * Returns true when an unload packet should be deferred briefly so the chunk plays the
     * mirrored reverse exit animation smoothly before being removed from the client world.
     */
    public static boolean onPreChunkPacket(WorldClient world, int chunkX, int chunkZ, boolean loadChunk) {
        if (world == null) return false;
        if (trackedWorld != world) {
            UNLOADING_CHUNKS.clear();
            CHUNK_STATES.clear();
            trackedWorld = world;
        }

        long key = packChunkKey(chunkX, chunkZ);
        if (loadChunk) {
            UNLOADING_CHUNKS.remove(key);
            return false;
        }

        if (flushingUnload) {
            UNLOADING_CHUNKS.remove(key);
            return false;
        }

        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        Minecraft mc = Minecraft.getMinecraft();
        if (!cfg.enabled || !RTConfigVisualsConfig.chunkAnimatorEnabled || mc == null || mc.thePlayer == null) {
            UNLOADING_CHUNKS.remove(key);
            return false;
        }

        // Skip reverse delay if chunk isn't currently loaded or if mass-unloading (e.g. dimension change/tp)
        if (!world.getChunkProvider().chunkExists(chunkX, chunkZ) || UNLOADING_CHUNKS.size() >= 220) {
            return false;
        }

        if (!UNLOADING_CHUNKS.containsKey(key)) {
            UNLOADING_CHUNKS.put(key, new UnloadingChunkState(chunkX, chunkZ, System.currentTimeMillis()));
        }
        return true;
    }

    /**
     * Flushes expired unloading chunks back through WorldClient.doPreChunk(x, z, false).
     */
    public static void tick(WorldClient world) {
        if (UNLOADING_CHUNKS.isEmpty()) {
            trackedWorld = world;
            return;
        }

        if (world == null || world != trackedWorld) {
            UNLOADING_CHUNKS.clear();
            trackedWorld = world;
            return;
        }

        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        long duration = Math.min(2500L, Math.max(120L, RTConfigVisualsConfig.chunkAnimDurationMs));
        boolean enabled = cfg.enabled && RTConfigVisualsConfig.chunkAnimatorEnabled;
        long now = System.currentTimeMillis();

        List<UnloadingChunkState> ready = null;
        Iterator<Map.Entry<Long, UnloadingChunkState>> it = UNLOADING_CHUNKS.entrySet().iterator();
        while (it.hasNext()) {
            UnloadingChunkState st = it.next().getValue();
            if (!enabled || (now - st.startMs) >= duration) {
                it.remove();
                if (ready == null) ready = new ArrayList<>();
                ready.add(st);
            }
        }

        if (ready != null && !ready.isEmpty()) {
            flushingUnload = true;
            try {
                for (UnloadingChunkState st : ready) {
                    world.doPreChunk(st.chunkX, st.chunkZ, false);
                }
            } finally {
                flushingUnload = false;
            }
        }
    }

    public static void preRenderChunk(RenderChunk chunk) {
        if (chunk == null) return;
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.chunkAnimatorEnabled) return;

        long duration = Math.min(2500L, Math.max(120L, RTConfigVisualsConfig.chunkAnimDurationMs));
        long now = System.currentTimeMillis();

        BlockPos pos = chunk.getPosition();
        if (pos != null && !UNLOADING_CHUNKS.isEmpty()) {
            long unloadKey = packChunkKey(pos.getX() >> 4, pos.getZ() >> 4);
            UnloadingChunkState unloading = UNLOADING_CHUNKS.get(unloadKey);
            if (unloading != null) {
                float t = Math.max(0f, Math.min(1f, (float) (now - unloading.startMs) / (float) duration));
                // Time-reversed mirror of the entry easing curve (0.0 settled -> 1.0 fully exited)
                float mirroredProgress = 1.0f - RTConfigOverlayRenderer.applyEasing(1.0f - t, RTConfigVisualsConfig.chunkAnimEasing);
                float exitDist = Math.max(4f, RTConfigVisualsConfig.chunkAnimOffsetBlocks)
                        * Math.max(0f, Math.min(1f, mirroredProgress));
                applyModeTranslation(exitDist, pos.getX(), pos.getZ());
                return;
            }
        }

        ChunkAnimState st = CHUNK_STATES.get(chunk);
        if (st == null) return;

        long elapsed = now - st.startMs;
        if (elapsed >= duration) {
            CHUNK_STATES.remove(chunk);
            return;
        }

        float t = Math.max(0f, Math.min(1f, (float) elapsed / (float) duration));
        float eased = RTConfigOverlayRenderer.applyEasing(t, RTConfigVisualsConfig.chunkAnimEasing);
        float remaining = 1.0f - eased;
        float dist = Math.max(4f, RTConfigVisualsConfig.chunkAnimOffsetBlocks) * remaining;

        applyModeTranslation(dist, st.x, st.z);
    }

    private static void applyModeTranslation(float dist, int posX, int posZ) {
        if (dist <= 0.0005f) return;
        switch (RTConfigVisualsConfig.chunkAnimMode) {
            case 1: // From Above (load: +dist -> 0, unload: 0 -> +dist)
                GlStateManager.translate(0.0F, dist, 0.0F);
                break;
            case 2: // From Player (load: player-ward offset -> 0, unload: 0 -> player-ward offset)
            {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.thePlayer != null) {
                    double dx = mc.thePlayer.posX - (posX + 8.0);
                    double dz = mc.thePlayer.posZ - (posZ + 8.0);
                    double len = Math.sqrt(dx * dx + dz * dz);
                    if (len > 0.001) {
                        GlStateManager.translate((float) ((dx / len) * dist * 0.55f), -dist * 0.25f, (float) ((dz / len) * dist * 0.55f));
                        return;
                    }
                }
                GlStateManager.translate(0.0F, -dist, 0.0F);
                break;
            }
            case 3: // Horizontal Slide
            {
                float signX = ((posX >> 4) & 1) == 0 ? 1f : -1f;
                float signZ = ((posZ >> 4) & 1) == 0 ? -1f : 1f;
                GlStateManager.translate(signX * dist * 0.65f, 0.0F, signZ * dist * 0.65f);
                break;
            }
            case 0: // From Below (load: -dist -> 0, unload: 0 -> -dist)
            default:
                GlStateManager.translate(0.0F, -dist, 0.0F);
                break;
        }
    }
}
