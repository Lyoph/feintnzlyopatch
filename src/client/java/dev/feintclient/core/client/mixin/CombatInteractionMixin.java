package dev.feintclient.core.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.util.DetachedCamera;

@Mixin(MultiPlayerGameMode.class)
public class CombatInteractionMixin {
	@Unique private int feint$restoreSlot = -1;
	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void feint$attack(Player player, Entity target, CallbackInfo ci) {
		feint$restoreSlot = -1;
		if (DetachedCamera.freecam()) { ci.cancel(); return; }
		if (player != Minecraft.getInstance().player || !(player instanceof LocalPlayer local)) return;
		// <cheats>
		dev.feintclient.core.client.modules.combat.AttributeSwap swap = dev.feintclient.core.client.modules.combat.AttributeSwap.instance();
		if (feint$restoreSlot < 0 && swap != null) feint$restoreSlot = swap.select(local, target);
		// </cheats>
	}
	@Inject(method = "attack", at = @At("TAIL"))
	private void feint$afterAttack(Player player, Entity target, CallbackInfo ci) {
		if (feint$restoreSlot >= 0 && player instanceof LocalPlayer local) {
			local.getInventory().setSelectedSlot(feint$restoreSlot);
			local.connection.send(new ServerboundSetCarriedItemPacket(feint$restoreSlot));
			feint$restoreSlot = -1;
		}
		if (player == Minecraft.getInstance().player && player instanceof LocalPlayer local) {
			dev.feintclient.core.client.util.CombatTracker.attacked(target);
		}
		if (player == Minecraft.getInstance().player) {
			dev.feintclient.core.client.util.VanillaFx.attacked(target);
		}
	}
}
