package dev.feintclient.core.client.mixin;

import net.minecraft.client.ClientBrandRetriever;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.feintclient.core.client.modules.client.Privacy;

@Mixin(ClientBrandRetriever.class)
public class ClientBrandRetrieverMixin {
	@Inject(method = "getClientModName", at = @At("HEAD"), cancellable = true)
	private static void feint$spoofBrand(CallbackInfoReturnable<String> cir) {
		if (Privacy.spoofsVanillaBrand()) {
			cir.setReturnValue(ClientBrandRetriever.VANILLA_NAME);
		}
	}
}
