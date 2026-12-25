package cc.polyfrost.oneconfig.internal.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.shader.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftFramebufferAccessor {
    //#if MC<=11202
    @Accessor("framebufferMc")
    Framebuffer rtconfig$getFramebuffer();

    @Accessor("framebufferMc")
    void rtconfig$setFramebuffer(Framebuffer framebuffer);
    //#endif
}
