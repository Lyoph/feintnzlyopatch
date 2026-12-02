package dev.feintclient.core.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import dev.feintclient.core.client.render.AmbienceFog;

/** Ambience's fog colour and distances (see AmbienceFog). */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	// 26.x works the fog (colour included) out into a FogData and returns it; the buffer is written from it afterwards.
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "setupFog", at = @At("RETURN"))
	private FogData feint$ambienceFog(FogData fog, Camera camera, int renderDistance, net.minecraft.client.DeltaTracker delta,
			float darkness, net.minecraft.client.multiplayer.ClientLevel level) {
		AmbienceFog.apply(camera, fog, fog.color);
		return fog;
	}
}