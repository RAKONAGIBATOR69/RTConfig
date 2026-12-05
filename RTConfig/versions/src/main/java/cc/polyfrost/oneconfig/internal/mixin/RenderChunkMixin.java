package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.internal.gui.RTConfigChunkAnimator;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderChunk.class)
public class RenderChunkMixin {
    @Inject(method = "setPosition", at = @At("RETURN"), require = 0)
    private void rtconfig$onChunkSetPosition(BlockPos pos, CallbackInfo ci) {
        RTConfigChunkAnimator.onSetPosition((RenderChunk) (Object) this, pos);
    }
}
