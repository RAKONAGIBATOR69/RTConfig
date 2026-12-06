package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.gui.RTConfigChunkAnimator;
import net.minecraft.client.renderer.ChunkRenderContainer;
import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkRenderContainer.class)
public class ChunkRenderContainerMixin {
    @Inject(method = "preRenderChunk", at = @At("RETURN"), require = 0)
    private void rtconfig$onPreRenderChunk(RenderChunk renderChunkIn, CallbackInfo ci) {
        RTConfigChunkAnimator.preRenderChunk(renderChunkIn);
    }
}
