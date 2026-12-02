package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import dev.feintclient.core.client.util.SilentRotationState;
import dev.feintclient.core.client.modules.combat.AimAssist;
import dev.feintclient.core.client.modules.movement.MoveFix;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** MoveFix: sprint-jumps and elytra flight follow the silent (server) rotation instead of the camera. */
@Mixin(LivingEntity.class)
public class MoveFixLivingMixin {
	@ModifyArg(method = "jumpFromGround",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;addDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
	private Vec3 feint$sprintJump(Vec3 original) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || (Object) this != mc.player || !SilentRotationState.silentActive || !MoveFix.shouldApplyRotationFix()) {
			return original;
		}
		double magnitude = Math.sqrt(original.x * original.x + original.z * original.z);
		if (magnitude < 1.0E-6) {
			return original;
		}
		float yaw = SilentRotationState.tickServerYaw * (float) (Math.PI / 180.0);
		return new Vec3(-Mth.sin(yaw) * magnitude, original.y, Mth.cos(yaw) * magnitude);
	}

	@ModifyExpressionValue(method = "updateFallFlyingMovement",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getXRot()F"))
	private float feint$elytraPitch(float original) {
		return feint$silent() ? SilentRotationState.tickServerPitch : original;
	}

	@ModifyExpressionValue(method = "updateFallFlyingMovement",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
	private Vec3 feint$elytraLook(Vec3 original) {
		return feint$silent() ? AimAssist.getRotationVector(SilentRotationState.tickServerPitch, SilentRotationState.tickServerYaw)
				: original;
	}

	private boolean feint$silent() {
		return (Object) this == Minecraft.getInstance().player && SilentRotationState.silentActive && MoveFix.shouldApplyRotationFix();
	}
}
