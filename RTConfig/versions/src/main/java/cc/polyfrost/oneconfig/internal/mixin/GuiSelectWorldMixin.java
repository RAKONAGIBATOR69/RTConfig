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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.List;

@Mixin(GuiSelectWorld.class)
public class GuiSelectWorldMixin implements IRtFavoriteSortableScreen {

    @SuppressWarnings("unchecked")
    private List<SaveFormatComparator> rtconfig$getWorldList() {
        try {
            for (Field f : GuiSelectWorld.class.getDeclaredFields()) {
                if (List.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    Object val = f.get(this);
                    if (val instanceof List) {
                        return (List<SaveFormatComparator>) val;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @Inject(method = "initGui", at = @At("TAIL"), require = 0)
    private void rtconfig$layoutSelectWorldButtons(CallbackInfo ci) {
        GuiScreen self = (GuiScreen) (Object) this;
        if (RTConfigMenuSkinRenderer.shouldSkinScreen(self)) {
            RTConfigMenuSkinRenderer.layoutSelectWorldButtons(((GuiScreenAccessor) self).getButtonList(), self.width, self.height);
        }
        List<SaveFormatComparator> list = rtconfig$getWorldList();
        if (list != null && !list.isEmpty()) {
            RTConfigFavoritesManager.sortWorlds(list);
        }
    }

    @Inject(method = "drawScreen", at = @At("HEAD"), require = 0)
    private void rtconfig$beginSuppressVanillaTitle(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        RTConfigMenuSkinRenderer.suppressVanillaTitleDraw = RTConfigMenuSkinRenderer.shouldSkinScreen((GuiScreen) (Object) this);
    }

    @Inject(method = "drawScreen", at = @At("RETURN"), require = 0)
    private void rtconfig$endSuppressVanillaTitle(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        RTConfigMenuSkinRenderer.suppressVanillaTitleDraw = false;
    }

    @Redirect(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Gui;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"
            ),
            require = 0
    )
    private void rtconfig$suppressVanillaTitleSuper(net.minecraft.client.gui.Gui instance, FontRenderer fontRenderer, String text, int x, int y, int color) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            instance.drawCenteredString(fontRenderer, text, x, y, color);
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
    private void rtconfig$suppressVanillaTitleSelf(GuiSelectWorld instance, FontRenderer fontRenderer, String text, int x, int y, int color) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            instance.drawCenteredString(fontRenderer, text, x, y, color);
        }
    }

    @Override
    public String rtconfig$getEntryFavoriteKey(int index) {
        List<SaveFormatComparator> list = rtconfig$getWorldList();
        if (list == null || index < 0 || index >= list.size()) {
            return null;
        }
        try {
            SaveFormatComparator sfc = list.get(index);
            return sfc != null ? sfc.getFileName() : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Override
    public void rtconfig$resortFavorites(String focusKey) {
        List<SaveFormatComparator> list = rtconfig$getWorldList();
        if (list == null || list.isEmpty()) return;
        RTConfigFavoritesManager.sortWorlds(list);
    }
}
//#endif
