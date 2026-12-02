package dev.feintclient.core.client.compat;

import net.minecraft.world.level.block.state.BlockState;

/** Block-state queries that were removed or renamed between versions. */
public final class States {
	private States() {
	}

	/** Whether the block stops movement through it (solid, except cobwebs and bamboo shoots), as vanilla had it up to 26.2. */
	public static boolean blocksMotion(BlockState state) {
		var block = state.getBlock();
		return block != net.minecraft.world.level.block.Blocks.COBWEB && block != net.minecraft.world.level.block.Blocks.BAMBOO_SAPLING
				&& state.isSolid();
	}

	/** The colour {@code state}'s first tint layer takes at {@code pos} (grass, leaves, water), opaque; white when untinted. */
	public static int tint(BlockState state, net.minecraft.client.renderer.block.BlockAndTintGetter level, net.minecraft.core.BlockPos pos) {
		var source = net.minecraft.client.Minecraft.getInstance().getBlockColors().getTintSource(state, 0);
		if (source == null) {
			return 0xFFFFFFFF;
		}
		return 0xFF000000 | source.colorInWorld(state, level, pos);
	}
}