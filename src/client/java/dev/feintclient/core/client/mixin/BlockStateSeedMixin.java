package dev.feintclient.core.client.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.feintclient.core.client.modules.render.NoBlockRotation;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateSeedMixin {
	@Inject(method = "getSeed(Lnet/minecraft/core/BlockPos;)J", at = @At("HEAD"), cancellable = true)
	private void feint$uniformModelSeed(BlockPos pos, CallbackInfoReturnable<Long> cir) {
		if (NoBlockRotation.active()) {
			cir.setReturnValue(42L);
		}
	}
}
