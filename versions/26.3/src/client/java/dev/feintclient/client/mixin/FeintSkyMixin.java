package dev.feintclient.client.mixin;

import dev.feintclient.client.ClientSettings;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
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
        // 26.3 keeps the sky colours as vectors (0..1).
        if (ClientSettings.enabled("custom_sky")) {
            state.skyColor = new org.joml.Vector3f(state.skyColor.x() * 0.74f, state.skyColor.y() * 0.83f, Math.min(1, state.skyColor.z() * 1.05f));
            var s = state.sunriseAndSunsetColor;
            state.sunriseAndSunsetColor = new org.joml.Vector4f(Math.min(1, s.x() * 0.81f), Math.min(1, s.y() * 0.88f), Math.min(1, s.z() * 1.18f), s.w());
        }
        if (ClientSettings.enabled("aurora") && state.starBrightness > 0.35f) {
            double phase = (level.getGameTime() % 400 + partialTick) * Math.PI / 200;
            double strength = (0.5 + 0.5 * Math.sin(phase)) * state.starBrightness;
            state.skyColor = new org.joml.Vector3f(state.skyColor.x(), (float) Math.min(1, state.skyColor.y() + 26 * strength / 255),
                (float) Math.min(1, state.skyColor.z() + 36 * strength / 255));
        }
    }
}