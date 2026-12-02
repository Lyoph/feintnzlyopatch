package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import dev.feintclient.core.client.modules.render.RealisticGrass;
import dev.feintclient.core.client.modules.render.WavingFoliage;

/**
 * Tells Waving Foliage which block a chunk-building thread is on. Wraps the tesselate call rather than hooking the
 * vanilla block renderer, because Fabric's renderer API redirects that call to its own renderer; wrapping works on
 * top of that redirect, and the vertices are tagged where they reach the buffer (see FoliageVertexMixin).
 */
@Mixin(SectionCompiler.class)
public abstract class FoliageSectionMixin {
	// 26.x builds each block through ModelBlockRenderer.tesselateBlock, with the section-relative position as floats.
	@WrapOperation(method = "compile", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;J)V"))
	private void feint$foliageBlock(net.minecraft.client.renderer.block.ModelBlockRenderer renderer, net.minecraft.client.renderer.block.BlockQuadOutput output,
			float x, float y, float z, BlockAndTintGetter level, BlockPos pos, BlockState state,
			net.minecraft.client.renderer.block.dispatch.BlockStateModel model, long seed, Operation<Void> original) {
		feint$block(level, pos, state, y, () -> original.call(renderer, output, x, y, z, level, pos, state, model, seed));
	}

	private static void feint$block(BlockAndTintGetter level, BlockPos pos, BlockState state, float y, Runnable original) {
		if (RealisticGrass.hides(level, pos, state)) {
			// Realistic Grass draws blades where this plant stands.
			return;
		}
		boolean tagged = WavingFoliage.beginBlock(state, y, level, pos);
		try {
			original.run();
		} finally {
			if (tagged) {
				WavingFoliage.endBlock();
			}
		}
	}
}
