package dev.feintclient.core.client.compat;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Block-state queries that were removed or renamed between versions. */
public final class States {
	private States() {
	}

	/** Whether the block stops movement through it (solid, except cobwebs and bamboo shoots), as vanilla had it up to 26.2. */
	public static boolean blocksMotion(BlockState state) {
		return state.blocksMotion();
	}

	/** The colour {@code state}'s first tint layer takes at {@code pos} (grass, leaves, water), opaque; white when untinted. */
	public static int tint(BlockState state, net.minecraft.world.level.BlockAndTintGetter level, net.minecraft.core.BlockPos pos) {
		int colour = net.minecraft.client.Minecraft.getInstance().getBlockColors().getColor(state, level, pos, 0);
		return colour == -1 ? 0xFFFFFFFF : 0xFF000000 | colour;
	}
}
