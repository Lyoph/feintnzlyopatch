package dev.feintclient.core.client.mixin;

import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.render.FirstPersonAnimations;

/** The Animations module's equip motion on 26.3, where FirstPersonHandsAndItems ticks the hands. */
@Mixin(FirstPersonHandsAndItems.class)
public abstract class FirstPersonHandsEquipMixin {
	@Shadow
	private float mainHandHeight;
	@Shadow
	private float offHandHeight;
	@Shadow
	private float oOffHandHeight;
	@Shadow
	private ItemStack mainHandItem;
	@Shadow
	private ItemStack offHandItem;
	@Unique
	private float feint$mainBefore;
	@Unique
	private float feint$offBefore;

	@Inject(method = "tick", at = @At("HEAD"))
	private void feint$equipBefore(CallbackInfo ci) {
		feint$mainBefore = mainHandHeight;
		feint$offBefore = offHandHeight;
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void feint$equip(CallbackInfo ci) {
		FirstPersonAnimations.Equip e = new FirstPersonAnimations.Equip();
		e.mainHeight = mainHandHeight;
		e.offHeight = offHandHeight;
		e.oOffHeight = oOffHandHeight;
		e.mainItem = mainHandItem;
		e.offItem = offHandItem;
		FirstPersonAnimations.equip(e, feint$mainBefore, feint$offBefore);
		mainHandHeight = e.mainHeight;
		offHandHeight = e.offHeight;
		oOffHandHeight = e.oOffHeight;
		mainHandItem = e.mainItem;
		offHandItem = e.offItem;
	}
}