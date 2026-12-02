package dev.feintclient.core.client.mixin;

import dev.feintclient.core.client.modules.client.ServerTextGuard;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.KeybindContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A keybind from a mod (key.feintclient.menu) would show its bound key in server text, which a vanilla client can't do. It
 * shows the name itself instead, as on vanilla.
 */
@Mixin(KeybindContents.class)
public abstract class PrivacyKeybindMixin {
	@Shadow
	@Final
	private String name;

	@Inject(method = "getNestedComponent", at = @At("HEAD"), cancellable = true)
	private void feint$hideModKeybinds(CallbackInfoReturnable<Component> cir) {
		if (ServerTextGuard.active() && !ServerTextGuard.vanilla(name)) {
			cir.setReturnValue(Component.literal(name));
		}
	}
}
