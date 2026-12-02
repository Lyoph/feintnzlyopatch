package dev.feintclient.aura.client.render;

import dev.feintclient.aura.cosmetic.Colours;

public final class Theme {
    private Theme() {}
    public static double time() { return net.minecraft.util.Util.getMillis() * .001; }
    public static float intensity() { return 1; }
    public static int flow(int dark, int light, double phase) {
        return Colours.lerp(dark, light, .5 - .5 * Math.cos(phase * Math.PI * 2));
    }
}
