package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.render.FirstPersonAnimations;

/**
 * The first-person half of the Animations module on 26.3, where the hands are drawn by FirstPersonHandsAndItemsRenderer
 * (the equip motion is FirstPersonHandsEquipMixin's).
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsAnimationMixin {
	@Inject(method = "applyItemArmAttackTransform", at = @At("HEAD"), cancellable = true)
	private void feint$swingStyle(PoseStack pose, HumanoidArm arm, float swing, CallbackInfo ci) {
		if (FirstPersonAnimations.swingStyle(pose, arm, swing)) {
			ci.cancel();
		}
	}

	@Inject(method = "applyEatTransform", at = @At("HEAD"), cancellable = true)
	private void feint$noEat(PoseStack pose, float partialTick, HumanoidArm arm, float remaining, int duration, CallbackInfo ci) {
		if (FirstPersonAnimations.beforeEat(pose)) {
			ci.cancel();
		}
	}

	@Inject(method = "applyEatTransform", at = @At("RETURN"))
	private void feint$partialEat(PoseStack pose, float partialTick, HumanoidArm arm, float remaining, int duration, CallbackInfo ci) {
		FirstPersonAnimations.afterEat(pose);
	}

	/** The held item is submitted from its render state here; the item transform goes around that. */
	@WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void feint$itemTransform(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector out, int light, int overlay, int outline,
			Operation<Void> original, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks,
			float xRot, InteractionHand hand) {
		boolean mainHand = hand == InteractionHand.MAIN_HAND;
		HumanoidArm mainArm = playerState.avatarRenderState != null ? playerState.avatarRenderState.mainArm : HumanoidArm.RIGHT;
		boolean right = (mainHand ? mainArm : mainArm.getOpposite()) == HumanoidArm.RIGHT;
		boolean pushed = FirstPersonAnimations.beforeItem(pose, right, mainHand);
		try {
			original.call(item, pose, out, light, overlay, outline);
		} finally {
			FirstPersonAnimations.afterItem(pose, pushed);
		}
	}

	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void feint$placeHand(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot,
			InteractionHand hand, float attack, ItemStack stack, float inverseArmHeight, PoseStack pose, SubmitNodeCollector collector,
			int light, CallbackInfo ci) {
		if (dev.feintclient.core.client.modules.cosmetic.Knives.firstPerson(pose, collector, light, hand)) {
			ci.cancel();
			return;
		}
		if (FirstPersonAnimations.placeHand(pose, hand)) {
			ci.cancel();
		}
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void feint$restoreHand(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot,
			InteractionHand hand, float attack, ItemStack stack, float inverseArmHeight, PoseStack pose, SubmitNodeCollector collector,
			int light, CallbackInfo ci) {
		FirstPersonAnimations.restoreHand(pose, hand);
	}
}