package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.RTConfigFavoritesManager;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerList.class)
public class ServerListMixin {
    @Inject(method = "loadServerList()V", at = @At("TAIL"), require = 0)
    private void rtconfig$sortFavoriteServersOnLoad(CallbackInfo ci) {
        RTConfigFavoritesManager.sortServers(((ServerListAccessor) this).getServers());
    }
}
//#endif
