package dev.feintclient.core.client.mixin;

import dev.feintclient.core.client.modules.client.ServerTextGuard;
import net.minecraft.locale.Language;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While a server's sign or item text is being read, translations come only from vanilla's keys (see ServerTextGuard). */
@Mixin(Language.class)
public abstract class PrivacyLanguageMixin {
	@Shadow
	private static volatile Language instance;

	@Inject(method = "getInstance", at = @At("HEAD"), cancellable = true)
	private static void feint$vanillaKeysOnly(CallbackInfoReturnable<Language> cir) {
		if (ServerTextGuard.active()) {
			cir.setReturnValue(ServerTextGuard.language(instance));
		}
	}
}
