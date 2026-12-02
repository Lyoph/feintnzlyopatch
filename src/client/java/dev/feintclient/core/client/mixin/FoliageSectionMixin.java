package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.BlockAndTintGetter;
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
	// 1.21.11 builds each block through the block render dispatcher, the pose stack already moved to it.
	@WrapOperation(method = "compile", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLjava/util/List;)V"))
	private void feint$foliageBlock(net.minecraft.client.renderer.block.BlockRenderDispatcher dispatcher, BlockState state, BlockPos pos,
			BlockAndTintGetter level, com.mojang.blaze3d.vertex.PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer consumer, boolean cull,
			java.util.List<net.minecraft.client.renderer.block.model.BlockModelPart> parts, Operation<Void> original) {
		feint$block(level, pos, state, pos.getY() & 15, () -> original.call(dispatcher, state, pos, level, pose, consumer, cull, parts));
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
