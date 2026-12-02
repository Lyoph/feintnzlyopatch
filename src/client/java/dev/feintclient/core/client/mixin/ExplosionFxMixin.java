package dev.feintclient.core.client.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ExplosionFxMixin {
	@Inject(method = "handleExplosion", at = @At("TAIL"))
	private void feint$explosionFx(ClientboundExplodePacket packet, CallbackInfo ci) {
		dev.feintclient.core.client.util.VanillaFx.onExplosion(packet.center());
		dev.feintclient.core.client.modules.player.FakePlayer fake = dev.feintclient.core.client.modules.player.FakePlayer.active();
		if (fake != null) {
			fake.explosion(packet.center(), packet.radius());
		}
	}
}
