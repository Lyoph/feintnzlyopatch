package dev.feintclient.core.client.mixin;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import dev.feintclient.core.client.modules.cosmetic.CustomModels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class AvatarModelHideMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void feint$hideForAvatar(AvatarRenderState state, CallbackInfo ci) {
		((PlayerModel) (Object) this).root().visible = !CustomModels.replaces(state);
	}
}
