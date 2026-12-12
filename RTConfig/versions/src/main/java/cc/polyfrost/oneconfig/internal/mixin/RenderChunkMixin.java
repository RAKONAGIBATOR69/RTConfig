package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.gui.RTConfigChunkAnimator;
import cc.polyfrost.oneconfig.internal.gui.RTConfigPerformanceEngine;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderChunk.class)
public class RenderChunkMixin {
    @Unique
    private long rtconfig$rebuildStartNs = 0L;

    @Inject(method = "setPosition", at = @At("RETURN"), require = 0)
    private void rtconfig$onChunkSetPosition(BlockPos pos, CallbackInfo ci) {
        RTConfigChunkAnimator.onSetPosition((RenderChunk) (Object) this, pos);
    }

    @Inject(method = "rebuildChunk", at = @At("HEAD"), require = 0)
    private void rtconfig$onRebuildChunkHead(float x, float y, float z, ChunkCompileTaskGenerator generator, CallbackInfo ci) {
        this.rtconfig$rebuildStartNs = System.nanoTime();
    }

    @Inject(method = "rebuildChunk", at = @At("RETURN"), require = 0)
    private void rtconfig$onRebuildChunkReturn(float x, float y, float z, ChunkCompileTaskGenerator generator, CallbackInfo ci) {
        if (this.rtconfig$rebuildStartNs != 0L) {
            RTConfigPerformanceEngine.recordChunkRebuildNs(System.nanoTime() - this.rtconfig$rebuildStartNs);
            this.rtconfig$rebuildStartNs = 0L;
        }
    }
}
