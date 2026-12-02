package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import dev.feintclient.core.client.util.SilentRotationState;
import dev.feintclient.core.client.modules.combat.AimAssist;
import dev.feintclient.core.client.modules.combat.Reach;
import dev.feintclient.core.client.modules.movement.MoveFix;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerReachMixin {
	@ModifyExpressionValue(method = "travel",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
	private Vec3 feint$swimLook(Vec3 original) {
		return (Object) this == Minecraft.getInstance().player && SilentRotationState.silentActive && MoveFix.shouldApplyRotationFix()
				? AimAssist.getRotationVector(SilentRotationState.tickServerPitch, SilentRotationState.tickServerYaw)
				: original;
	}

	@Inject(method = "blockInteractionRange", at = @At("HEAD"), cancellable = true)
	private void feint$blockReach(CallbackInfoReturnable<Double> cir) {
		if ((Object) this == Minecraft.getInstance().player) {
			float r = Reach.getBlockReach();
			if (r > 0.0F) {
				cir.setReturnValue((double) r);
			}
		}
	}

	@Inject(method = "entityInteractionRange", at = @At("HEAD"), cancellable = true)
	private void feint$entityReach(CallbackInfoReturnable<Double> cir) {
		if ((Object) this == Minecraft.getInstance().player) {
			float r = Reach.getEntityReach();
			if (r > 0.0F) {
				cir.setReturnValue((double) r);
			}
		}
	}
}
