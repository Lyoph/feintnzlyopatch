package dev.feintclient.core.client.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
// <cheats>
import dev.feintclient.core.client.modules.world.NoBlockInteract;
// </cheats>
import dev.feintclient.core.client.util.DetachedCamera;

@Mixin(MultiPlayerGameMode.class)
public class BlockInteractionMixin {
	@org.spongepowered.asm.mixin.Unique private net.minecraft.world.item.Item feint$usedItem;

	@Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
	private void feint$blockUse(LocalPlayer p, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		feint$usedItem = p.getItemInHand(hand).getItem();
		if (DetachedCamera.freecam()) { cir.setReturnValue(InteractionResult.FAIL); return; }
		// <cheats>
		if (NoBlockInteract.blocks(hit)) {
			cir.setReturnValue(InteractionResult.PASS);
		}
		// </cheats>
	}
	// <cheats>
	@Inject(method = "useItemOn", at = @At("RETURN"))
	private void feint$blockUsed(LocalPlayer p, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		dev.feintclient.core.client.modules.combat.Macro macro = dev.feintclient.core.client.modules.combat.Macro.instance();
		if (macro != null && feint$usedItem != null && cir.getReturnValue().consumesAction()) {
			macro.placed(p, feint$usedItem, hit);
		}
	}
	// </cheats>
	@Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
	private void feint$itemUse(Player p, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if (DetachedCamera.freecam()) cir.setReturnValue(InteractionResult.FAIL);
	}
	@Inject(method = {"startDestroyBlock", "continueDestroyBlock"}, at = @At("HEAD"), cancellable = true)
	private void feint$mining(BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
		if (DetachedCamera.blocksMining()) cir.setReturnValue(false);
	}
}
