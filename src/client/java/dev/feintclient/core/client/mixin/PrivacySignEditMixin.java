package dev.feintclient.core.client.mixin;

import dev.feintclient.core.client.modules.client.ServerTextGuard;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The sign editor turns the sign's text into the strings it sends back when closed. That happens after it looks up the wood
 * type, in every supported version, so the guard is on from there to the end of the constructor.
 */
@Mixin(AbstractSignEditScreen.class)
public abstract class PrivacySignEditMixin {
	@Inject(method = "<init>*", require = 1, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/SignBlock;getWoodType(Lnet/minecraft/world/level/block/Block;)Lnet/minecraft/world/level/block/state/properties/WoodType;"))
	private void feint$guardText(CallbackInfo ci) {
		ServerTextGuard.enter();
	}

	@Inject(method = "<init>*", at = @At("RETURN"))
	private void feint$endGuard(CallbackInfo ci) {
		ServerTextGuard.exit();
	}
}
