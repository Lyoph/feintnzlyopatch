package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shrinks or hides the totem that flies at the screen when your own totem pops. Up to 26.2 the renderer keeps the
 * popped item itself; from 26.3 it arrives with the player's render state.
 */
@Mixin(ScreenEffectRenderer.class)
public abstract class TotemScreenMixin {
	@org.spongepowered.asm.mixin.Unique
	private @Nullable ItemStack feint$item;

	@Inject(method = "renderItemActivationAnimation", at = @At("HEAD"), cancellable = true)
	private void feint$hideTotem(net.minecraft.client.renderer.state.level.PlayerRenderState player, PoseStack poseStack, float partialTicks,
			net.minecraft.client.renderer.SubmitNodeCollector collector, CallbackInfo ci) {
		feint$item = player.itemActivation != null ? player.itemActivation.item : null;
		if (feint$scale(feint$item) <= 0) {
			ci.cancel();
		}
	}

	@WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
	private void feint$sizeTotem(PoseStack poseStack, float x, float y, float z, Operation<Void> original) {
		float k = feint$scale(feint$item);
		original.call(poseStack, x * k, y * k, z * k);
	}

	/** How big the popped item is drawn: Totem Scale for a totem, otherwise as vanilla has it. */
	private static float feint$scale(@Nullable ItemStack item) {
		return item != null && item.is(Items.TOTEM_OF_UNDYING) ? dev.feintclient.core.client.util.VanillaFx.screenTotemScale() : 1;
	}
}
