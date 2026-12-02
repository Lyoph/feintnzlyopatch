package dev.feintclient.core.client.mixin;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import dev.feintclient.core.client.util.SilentRotationState;
import dev.feintclient.core.client.event.PlayerTickEvents;
import dev.feintclient.core.client.modules.combat.AimAssist;
import dev.feintclient.core.client.util.RotationGcd;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Silent rotations: for the length of the player tick the player faces the server-side aim (GCD-snapped like real
 * mouse movement), so movement and the rotation packet use it; the camera rotation is restored afterwards.
 */
@Mixin(LocalPlayer.class)
public abstract class SilentRotationMixin {
	@Shadow
	public float yBob;
	@Shadow
	public float yBobO;
	@Shadow
	public float xBob;
	@Shadow
	public float xBobO;
	@Unique
	private boolean feint$applied;
	@Unique
	private float feint$serverYaw;
	@Unique
	private float feint$serverPitch;
	@Unique
	private float feint$yaw;
	@Unique
	private float feint$pitch;
	@Unique
	private float feint$renderYaw;
	@Unique
	private float feint$renderPitch;
	@Unique
	private float feint$headYaw;
	@Unique
	private float feint$bodyYaw;
	@Unique
	private boolean feint$haveLast;
	@Unique
	private float feint$lastYaw;
	@Unique
	private float feint$lastPitch;

	@Inject(method = "tick", at = @At("HEAD"))
	private void feint$silentRotationHead(CallbackInfo ci) {
		feint$applied = false;
		SilentRotationState.silentActive = false;
		LocalPlayer self = (LocalPlayer) (Object) this;
		if (!AimAssist.hasSilentRotation()) {
			feint$haveLast = true;
			feint$lastYaw = self.getYRot();
			feint$lastPitch = self.getXRot();
			return;
		}
		if (!feint$haveLast) {
			feint$lastYaw = self.getYRot();
			feint$lastPitch = self.getXRot();
			feint$haveLast = true;
		}
		float wantYaw = AimAssist.getSilentServerYaw();
		float wantPitch = Mth.clamp(AimAssist.getSilentServerPitch(), -90.0F, 90.0F);
		if (!Float.isFinite(wantYaw) || !Float.isFinite(wantPitch)) {
			feint$lastYaw = self.getYRot();
			feint$lastPitch = self.getXRot();
			return;
		}
		feint$serverYaw = RotationGcd.snapYaw(feint$lastYaw, wantYaw);
		feint$serverPitch = RotationGcd.snapPitch(feint$lastPitch, wantPitch);
		feint$lastYaw = feint$serverYaw;
		feint$lastPitch = feint$serverPitch;
		AimAssist.commitSnappedRotation(feint$serverYaw, feint$serverPitch);
		feint$yaw = self.getYRot();
		feint$pitch = self.getXRot();
		feint$renderYaw = yBob;
		feint$renderPitch = xBob;
		feint$headYaw = self.yHeadRot;
		feint$bodyYaw = self.yBodyRot;
		SilentRotationState.tickServerYaw = feint$serverYaw;
		SilentRotationState.tickServerPitch = feint$serverPitch;
		SilentRotationState.realYaw = feint$yaw;
		SilentRotationState.silentActive = true;
		self.setYRot(feint$serverYaw);
		SilentRotationState.lastModelPitch = SilentRotationState.modelPitch(1.0F);
		self.setXRot(feint$serverPitch);
		SilentRotationState.modelPitch = feint$serverPitch;
		feint$applied = true;
	}

	@Inject(method = "tick", at = @At("RETURN"))
	private void feint$silentRotationReturn(CallbackInfo ci) {
		PlayerTickEvents.fire();
		SilentRotationState.silentActive = false;
		if (!feint$applied) {
			return;
		}
		feint$applied = false;
		LocalPlayer self = (LocalPlayer) (Object) this;
		float realYaw = RotationGcd.unwrap(feint$serverYaw, feint$yaw);
		float shift = realYaw - feint$yaw;
		self.setYRot(realYaw);
		self.setXRot(feint$pitch);
		self.yRotO = realYaw;
		self.xRotO = feint$pitch;
		float modelYaw = feint$serverYaw;
		self.yHeadRotO = feint$headYaw;
		self.yHeadRot = modelYaw;
		float body = feint$bodyYaw + Mth.wrapDegrees(modelYaw - feint$bodyYaw) * 0.22F;
		float d = Mth.wrapDegrees(modelYaw - body);
		if (d > 50.0F) {
			body = modelYaw - 50.0F;
		} else if (d < -50.0F) {
			body = modelYaw + 50.0F;
		}
		self.yBodyRotO = feint$bodyYaw;
		self.yBodyRot = body;
		yBobO = feint$renderYaw + shift;
		xBobO = feint$renderPitch;
		yBob = feint$renderYaw + (feint$yaw - feint$renderYaw) * 0.5F + shift;
		xBob = feint$renderPitch + (feint$pitch - feint$renderPitch) * 0.5F;
	}
}
