package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import dev.feintclient.core.client.modules.player.AutoEat;

@Mixin(Minecraft.class)
public abstract class AutoEatHoldMixin {
	@WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;releaseUsingItem(Lnet/minecraft/world/entity/player/Player;)V"))
	private void feint$holdBite(MultiPlayerGameMode gameMode, Player player, Operation<Void> original) {
		if (!AutoEat.holdsBite()) {
			original.call(gameMode, player);
		}
	}
}
