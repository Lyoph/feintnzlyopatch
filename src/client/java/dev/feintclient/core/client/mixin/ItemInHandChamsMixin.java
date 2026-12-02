// 26.3 split this renderer; see FirstPersonHandsChamsMixin, which replaces this one there (mixins_excluded).
package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.render.HandChamsCollector;

/** Hand Chams: the first-person arm and item are submitted through {@link HandChamsCollector}. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandChamsMixin {
	@ModifyVariable(method = "renderHandsWithItems", at = @At("HEAD"), argsOnly = true)
	private SubmitNodeCollector feint$chamsCollector(SubmitNodeCollector collector) {
		dev.feintclient.core.client.render.Afterimages.begin(collector);
		return HandChamsCollector.wrap(collector);
	}

	@Inject(method = "renderHandsWithItems", at = @At("RETURN"))
	private void feint$afterimages(CallbackInfo ci) {
		dev.feintclient.core.client.render.Afterimages.end();
	}

	@Inject(method = "renderItem", at = @At("HEAD"))
	private void feint$chamsItem(LivingEntity owner, ItemStack stack, ItemDisplayContext context, PoseStack pose,
			SubmitNodeCollector collector, int light, CallbackInfo ci) {
		HandChamsCollector.item(stack);
	}

	@Inject(method = "renderItem", at = @At("TAIL"))
	private void feint$chamsItemDone(LivingEntity owner, ItemStack stack, ItemDisplayContext context, PoseStack pose,
			SubmitNodeCollector collector, int light, CallbackInfo ci) {
		HandChamsCollector.item(ItemStack.EMPTY);
	}
}
