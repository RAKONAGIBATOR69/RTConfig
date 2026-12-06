package cc.polyfrost.oneconfig.internal.hacks;

/**
 * Neutralized no-op stub for RTConfig (Discord / OneClient promo removed).
 */
public class ByeSkyClientHack {
    public static final ByeSkyClientHack INSTANCE = new ByeSkyClientHack();

    public void initialize() {
    }

    public void overwriteGui(int mouseX, int mouseY, float partialTicks) {
    }

    public boolean isSkyClient() {
        return false;
    }
}
