package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.config.RTConfigVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockPos;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Runtime state controller for Chunk Animator (1.8.9 Forge).
 * Tracks newly positioned RenderChunks and applies smooth easing translation offsets in preRenderChunk.
 */
public final class RTConfigChunkAnimator {
    private static final class ChunkAnimState {
        int x;
        int y;
        int z;
        long startMs;

        ChunkAnimState(int x, int y, int z, long startMs) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.startMs = startMs;
        }
    }

    private static final Map<RenderChunk, ChunkAnimState> CHUNK_STATES =
            Collections.synchronizedMap(new WeakHashMap<RenderChunk, ChunkAnimState>());

    private RTConfigChunkAnimator() {
    }

    public static void clear() {
        CHUNK_STATES.clear();
    }

    public static void onSetPosition(RenderChunk chunk, BlockPos pos) {
        if (chunk == null || pos == null) return;
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.chunkAnimatorEnabled) return;

        int px = pos.getX();
        int py = pos.getY();
        int pz = pos.getZ();
        long now = System.currentTimeMillis();

        ChunkAnimState existing = CHUNK_STATES.get(chunk);
        if (existing == null || existing.x != px || existing.y != py || existing.z != pz) {
            CHUNK_STATES.put(chunk, new ChunkAnimState(px, py, pz, now));
        }
    }

    public static void preRenderChunk(RenderChunk chunk) {
        if (chunk == null) return;
        RTConfigVisualsConfig cfg = RTConfigVisualsConfig.getInstance();
        if (!cfg.enabled || !RTConfigVisualsConfig.chunkAnimatorEnabled) return;

        ChunkAnimState st = CHUNK_STATES.get(chunk);
        if (st == null) return;

        long duration = Math.max(120L, RTConfigVisualsConfig.chunkAnimDurationMs);
        long elapsed = System.currentTimeMillis() - st.startMs;
        if (elapsed >= duration) {
            CHUNK_STATES.remove(chunk);
            return;
        }

        float t = Math.max(0f, Math.min(1f, (float) elapsed / (float) duration));
        float eased = RTConfigOverlayRenderer.applyEasing(t, RTConfigVisualsConfig.chunkAnimEasing);
        float remaining = 1.0f - eased;
        float dist = Math.max(4f, RTConfigVisualsConfig.chunkAnimOffsetBlocks) * remaining;

        switch (RTConfigVisualsConfig.chunkAnimMode) {
            case 1: // From Above
                GlStateManager.translate(0.0F, dist, 0.0F);
                break;
            case 2: // From Player (push outward in chunk->player direction)
            {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.thePlayer != null) {
                    double dx = mc.thePlayer.posX - (st.x + 8.0);
                    double dz = mc.thePlayer.posZ - (st.z + 8.0);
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
                float signX = ((st.x >> 4) & 1) == 0 ? 1f : -1f;
                float signZ = ((st.z >> 4) & 1) == 0 ? -1f : 1f;
                GlStateManager.translate(signX * dist * 0.65f, 0.0F, signZ * dist * 0.65f);
                break;
            }
            case 0: // From Below
            default:
                GlStateManager.translate(0.0F, -dist, 0.0F);
                break;
        }
    }
}
