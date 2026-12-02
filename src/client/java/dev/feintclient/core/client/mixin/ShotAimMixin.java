package dev.feintclient.core.client.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.feintclient.core.client.util.Rotations;
import dev.feintclient.core.client.util.SilentShot;

@Mixin(MultiPlayerGameMode.class)
public abstract class ShotAimMixin {
	@Unique private float feint$realYaw;
	@Unique private float feint$realPitch;
	@Unique private boolean feint$turned;
	@Inject(method = "releaseUsingItem", at = @At("HEAD"))
	private void feint$aimRelease(Player player, CallbackInfo ci) {
		if (player instanceof LocalPlayer local) {
			float[] aim = SilentShot.aim(local);
			if (aim != null) {
				local.connection.send(new ServerboundMovePlayerPacket.Rot(aim[0], aim[1], local.onGround(), local.horizontalCollision));
				Rotations.sent(aim[0], aim[1]);
			}
		}
	}
	@Inject(method = "useItem", at = @At("HEAD"))
	private void feint$aimUse(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		feint$turned = false;
		if (player instanceof LocalPlayer local && local.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.CrossbowItem
				&& net.minecraft.world.item.CrossbowItem.isCharged(local.getItemInHand(hand))) {
			float[] aim = SilentShot.aim(local);
			if (aim != null) {
				feint$realYaw = local.getYRot();
				feint$realPitch = local.getXRot();
				local.setYRot(aim[0]);
				local.setXRot(aim[1]);
				feint$turned = true;
			}
		}
	}
	@Inject(method = "useItem", at = @At("RETURN"))
	private void feint$restoreUse(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if (feint$turned) {
			player.setYRot(feint$realYaw);
			player.setXRot(feint$realPitch);
			feint$turned = false;
		}
	}
}
