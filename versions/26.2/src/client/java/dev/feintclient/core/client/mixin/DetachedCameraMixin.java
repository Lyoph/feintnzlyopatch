package dev.feintclient.core.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.util.DetachedCamera;

@Mixin(Camera.class)
public abstract class DetachedCameraMixin {
	@Shadow private boolean detached;
	@Shadow protected abstract void setPosition(Vec3 pos);
	@Shadow protected abstract void setRotation(float yaw, float pitch);
	@Shadow protected abstract void move(float forward, float up, float left);
	@Shadow private float getMaxZoom(float distance) { throw new AssertionError(); }

	// 26.x places the camera in alignWithEntity, called from update each frame: let that run, then move it.
	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void feint$camera(float delta, CallbackInfo ci) {
		feint$place(delta);
	}

	/**
	 * Chunk sections are normally picked by walking the visibility graph outward from the section the camera is in.
	 * Once the freecam is underground or outside the world that walk reaches almost nothing, so terrain stops rendering.
	 * Turning smart culling off falls back to plain frustum culling, which draws everything in view.
	 */
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "extractRenderState", at = @At(value = "FIELD",
			target = "Lnet/minecraft/client/Minecraft;smartCull:Z"))
	private boolean feint$smartCull(boolean smartCull) {
		return smartCull && !DetachedCamera.freecam();
	}
	/** Puts the camera where the detached camera wants it; false (and nothing changed) when that is off. */
	private boolean feint$place(float delta) {
		dev.feintclient.core.client.modules.render.CinematicCamera.frame(delta);
		if (DetachedCamera.directed()) {
			var shot = dev.feintclient.core.client.modules.render.CinematicCamera.pose(delta);
			detached = true;
			setRotation(shot.yaw(), shot.pitch());
			setPosition(shot.pos());
			return true;
		}
		if (!DetachedCamera.ownerActive()) return false;
		detached = true;
		setRotation(DetachedCamera.yaw(), DetachedCamera.pitch());
		if (DetachedCamera.freecam()) {
			setPosition(DetachedCamera.position(delta));
		} else {
			setPosition(Minecraft.getInstance().player.getEyePosition(delta));
			float distance = DetachedCamera.distance();
			// Noclip skips the wall raycast, so the camera passes through blocks instead of being pulled in.
			move(-(DetachedCamera.cameraNoclip() ? distance : getMaxZoom(distance)), 0, 0);
		}
		return true;
	}

}
