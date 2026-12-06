package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.gui.IRtSliderAccess;
import net.minecraft.client.gui.GuiOptionSlider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(GuiOptionSlider.class)
public class GuiOptionSliderMixin implements IRtSliderAccess {
    @Shadow
    private float sliderValue;

    @Override
    public float rtconfig$getSliderValue() {
        return this.sliderValue;
    }
}
//#endif
