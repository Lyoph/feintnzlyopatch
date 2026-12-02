package dev.feintclient.client.mixin;

import dev.feintclient.client.ClientSettings;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
abstract class FeintFogMixin {
    @Inject(method = "computeFogColor", at = @At("RETURN"))
    private void feint$tintAir(Camera camera, float partialTick, ClientLevel level, int distance, float darken,
                              CallbackInfoReturnable<Vector4f> callback) {
        if (!ClientSettings.enabled("ambience") || camera.getFluidInCamera() != FogType.NONE) return;
        Vector4f color = callback.getReturnValue();
        color.x *= 0.81f;
        color.y *= 0.89f;
        color.z = Math.min(1, color.z * 1.08f);
    }
}
