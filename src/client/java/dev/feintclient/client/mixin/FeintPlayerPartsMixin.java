package dev.feintclient.client.mixin;

import dev.feintclient.client.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraft.client.model.player.PlayerModel.class)
abstract class FeintPlayerPartsMixin {
    @Inject(method="setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",at=@At("RETURN"))
    private void feint$parts(net.minecraft.client.renderer.entity.state.AvatarRenderState state, CallbackInfo ci) {
        var mc=net.minecraft.client.Minecraft.getInstance();
        boolean own=mc.player!=null && state.id==mc.player.getId();
        Appearance.parts((net.minecraft.client.model.player.PlayerModel)(Object)this, own);
    }
}
