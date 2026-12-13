package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.RTConfigFavoritesManager;
import cc.polyfrost.oneconfig.internal.gui.IRtFavoriteSortableScreen;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.world.storage.SaveFormatComparator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(GuiSelectWorld.class)
public class GuiSelectWorldMixin implements IRtFavoriteSortableScreen {
    @Shadow
    private List<SaveFormatComparator> field_146639_s;

    @Shadow
    private int field_146640_r;

    @Inject(method = "initGui", at = @At("TAIL"), require = 0)
    private void rtconfig$layoutSelectWorldButtons(CallbackInfo ci) {
        GuiScreen self = (GuiScreen) (Object) this;
        if (RTConfigMenuSkinRenderer.shouldSkinScreen(self)) {
            RTConfigMenuSkinRenderer.layoutSelectWorldButtons(((GuiScreenAccessor) self).getButtonList(), self.width, self.height);
        }
    }

    @Inject(method = {"func_146627_h", "loadWorlds"}, at = @At("TAIL"), require = 0)
    private void rtconfig$sortFavoriteWorldsOnLoad(CallbackInfo ci) {
        if (this.field_146639_s != null) {
            RTConfigFavoritesManager.sortWorlds(this.field_146639_s);
        }
    }

    @Redirect(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiSelectWorld;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"
            ),
            require = 0
    )
    private void rtconfig$suppressVanillaTitle(GuiSelectWorld instance, FontRenderer fontRenderer, String text, int x, int y, int color) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            instance.drawCenteredString(fontRenderer, text, x, y, color);
        }
    }

    @Override
    public String rtconfig$getEntryFavoriteKey(int index) {
        if (this.field_146639_s == null || index < 0 || index >= this.field_146639_s.size()) {
            return null;
        }
        SaveFormatComparator sfc = this.field_146639_s.get(index);
        return sfc != null ? sfc.getFileName() : null;
    }

    @Override
    public void rtconfig$resortFavorites(String focusKey) {
        if (this.field_146639_s == null || this.field_146639_s.isEmpty()) return;
        String prevFile = null;
        if (this.field_146640_r >= 0 && this.field_146640_r < this.field_146639_s.size()) {
            SaveFormatComparator prev = this.field_146639_s.get(this.field_146640_r);
            if (prev != null) {
                prevFile = prev.getFileName();
            }
        }
        RTConfigFavoritesManager.sortWorlds(this.field_146639_s);
        if (prevFile != null) {
            int newIdx = -1;
            for (int i = 0; i < this.field_146639_s.size(); i++) {
                SaveFormatComparator sfc = this.field_146639_s.get(i);
                if (sfc != null && prevFile.equals(sfc.getFileName())) {
                    newIdx = i;
                    break;
                }
            }
            this.field_146640_r = newIdx;
        }
    }
}
//#endif
