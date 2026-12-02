package dev.feintclient.core.client.mixin;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.RealisticWater;

/**
 * Marks water vertices for Realistic Water as chunks are built: the kind of water (still, flowing and which way,
 * falling) goes into the alpha of each vertex's colour, which vanilla always writes as 255 for fluids.
 */
@Mixin(net.minecraft.client.renderer.block.FluidRenderer.class)
public abstract class WaterTagMixin {
	@Inject(method = "tesselate", at = @At("HEAD"))
	private void feint$waterKind(BlockAndTintGetter level, BlockPos pos, net.minecraft.client.renderer.block.FluidRenderer.Output output,
			BlockState blockState, FluidState fluidState, CallbackInfo ci) {
		RealisticWater.beginFluid(level, pos, fluidState);
	}

	// 26.x passes the colour as one packed ARGB int.
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "vertex", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;addVertex(FFFIFFIIFFF)V"), index = 3)
	private int feint$waterTag(int color) {
		return RealisticWater.tagVertex(color);
	}
}