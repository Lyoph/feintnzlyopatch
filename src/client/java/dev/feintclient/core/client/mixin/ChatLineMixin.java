package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.ChatAnimations;

@Mixin(ChatComponent.class)
public abstract class ChatLineMixin {
	@Inject(method = "addMessageToDisplayQueue", at = @At("TAIL"))
	private void feint$lineAdded(CallbackInfo ci) {
		ChatAnimations.line();
	}
}
