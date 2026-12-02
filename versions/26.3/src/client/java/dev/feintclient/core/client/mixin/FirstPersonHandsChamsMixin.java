package dev.feintclient.core.client.mixin;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.render.HandChamsCollector;

/** Hand Chams on 26.3: the first-person arm and item are submitted through {@link HandChamsCollector}. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsChamsMixin {
	@ModifyVariable(method = "submitHandsWithItems", at = @At("HEAD"), argsOnly = true)
	private SubmitNodeCollector feint$chamsCollector(SubmitNodeCollector collector) {
		dev.feintclient.core.client.render.Afterimages.begin(collector);
		return HandChamsCollector.wrap(collector);
	}

	@Inject(method = "submitHandsWithItems", at = @At("RETURN"))
	private void feint$afterimages(CallbackInfo ci) {
		dev.feintclient.core.client.render.Afterimages.end();
	}

	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void feint$chamsItem(net.minecraft.client.renderer.state.level.PlayerRenderState playerState,
			net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot,
			net.minecraft.world.InteractionHand hand, float attack, ItemStack stack, float inverseArmHeight,
			com.mojang.blaze3d.vertex.PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		HandChamsCollector.item(stack);
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void feint$chamsItemDone(CallbackInfo ci) {
		HandChamsCollector.item(ItemStack.EMPTY);
	}
}