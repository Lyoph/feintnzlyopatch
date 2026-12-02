package dev.feintclient.client.mixin;

import dev.feintclient.client.ClientSettings;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
abstract class FeintSkyMixin {
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void feint$tintSky(ClientLevel level, float partialTick, Camera camera, SkyRenderState state,
                               CallbackInfo callback) {
        if (state.skybox == DimensionType.Skybox.NONE || state.skybox == DimensionType.Skybox.END) return;
        if (ClientSettings.enabled("custom_sky")) {
            state.skyColor = shade(state.skyColor, 0.74, 0.83, 1.05);
            state.sunriseAndSunsetColor = shade(state.sunriseAndSunsetColor, 0.81, 0.88, 1.18);
        }
        if (ClientSettings.enabled("aurora") && state.starBrightness > 0.35f) {
            double phase = (level.getGameTime() % 400 + partialTick) * Math.PI / 200;
            double strength = (0.5 + 0.5 * Math.sin(phase)) * state.starBrightness;
            int green = Math.min(255, (state.skyColor >> 8 & 255) + (int) (26 * strength));
            int blue = Math.min(255, (state.skyColor & 255) + (int) (36 * strength));
            state.skyColor = (state.skyColor & 0xFFFF0000) | (green << 8) | blue;
        }
    }

    private static int shade(int argb, double red, double green, double blue) {
        return (argb & 0xFF000000)
            | (Math.min(255, (int) ((argb >> 16 & 255) * red)) << 16)
            | (Math.min(255, (int) ((argb >> 8 & 255) * green)) << 8)
            | Math.min(255, (int) ((argb & 255) * blue));
    }
}
