package dev.feintclient.core.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.LevelRenderState;
import dev.feintclient.core.client.modules.SchemaModules;
import dev.feintclient.core.client.modules.combat.TimeFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Time Freeze: adds ghost copies of frozen entities, drawn where they really are on the server. */
@Mixin(LevelRenderer.class)
public class GhostEntitiesMixin {
	@Inject(method = "extractVisibleEntities", at = @At("TAIL"))
	private void feint$timeFreezeGhosts(Camera camera, Frustum frustum, DeltaTracker delta, LevelRenderState state, CallbackInfo ci) {
		if (SchemaModules.get("Time Freeze") instanceof TimeFreeze timeFreeze && timeFreeze.isEnabled()) {
			try {
				timeFreeze.addGhostRenderStates(state, delta.getGameTimeDeltaPartialTick(false));
			} catch (RuntimeException ignored) {
			}
		}
	}
}
