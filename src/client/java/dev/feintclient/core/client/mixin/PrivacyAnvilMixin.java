package dev.feintclient.core.client.mixin;

import dev.feintclient.core.client.modules.client.ServerTextGuard;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The anvil copies an item's name into its rename box, and sends that box to the server as the new name. */
@Mixin(AnvilScreen.class)
public abstract class PrivacyAnvilMixin {
	@Inject(method = "slotChanged", at = @At("HEAD"))
	private void feint$guardName(AbstractContainerMenu menu, int slot, ItemStack stack, CallbackInfo ci) {
		ServerTextGuard.enter();
	}

	@Inject(method = "slotChanged", at = @At("RETURN"))
	private void feint$endGuard(AbstractContainerMenu menu, int slot, ItemStack stack, CallbackInfo ci) {
		ServerTextGuard.exit();
	}
}
