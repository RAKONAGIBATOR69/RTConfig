package cc.polyfrost.oneconfig.internal.mixin;

import net.minecraft.network.handshake.client.C00Handshake;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(C00Handshake.class)
public interface C00HandshakeAccessor {
    //#if MC<=11202
    @Accessor("protocolVersion")
    int rtconfig$getProtocolVersion();

    @Accessor("protocolVersion")
    @Mutable
    void rtconfig$setProtocolVersion(int protocolVersion);
    //#endif
}
