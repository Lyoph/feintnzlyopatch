package dev.feintclient.core.client.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.player.InventoryTweaks;

/** Inventory Tweaks drop protection for the drop key outside screens. */
// 26.3 moved dropping from the player to the game mode.
@Mixin(MultiPlayerGameMode.class)
public abstract class LocalPlayerDropMixin {
	@Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
	private void feint$protectDrop(LocalPlayer player, boolean all, CallbackInfo ci) {
		InventoryTweaks tweaks = InventoryTweaks.active();
		if (tweaks != null && tweaks.protect() && InventoryTweaks.valuable(player.getMainHandItem())) {
			ci.cancel();
		}
	}
}