package dev.feintclient.core.client.modules.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import dev.feintclient.core.event.TickEvent;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;
import dev.feintclient.core.setting.BoolSetting;

public final class SafeWalk extends Module {
	private final dev.feintclient.core.setting.BoolSetting legit;
	private final BoolSetting onlySneak;

	public SafeWalk() {
		super("Safe Walk", Category.MOVEMENT, "Stops you at block edges so you do not walk off.");
		legit = add(new dev.feintclient.core.setting.BoolSetting("Legit", false)
				.describe("Holds sneak while you are at the edge of a block, as you would when bridging manually."));
		onlySneak = add(new BoolSetting("Only while sneaking", false)
				.describe("Only stops at edges while you hold sneak."));
		on(TickEvent.class, e -> tick());
	}

	private void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || !player.onGround()) {
			return;
		}
		if (onlySneak.get() && !player.isShiftKeyDown()) {
			return;
		}
		Vec3 v = player.getDeltaMovement();
		if (v.horizontalDistanceSqr() < 1e-6) {
			return;
		}
		double nextX = player.getX() + v.x;
		double nextZ = player.getZ() + v.z;
		BlockPos feet = BlockPos.containing(nextX, player.getY() - 0.6, nextZ);
		if (mc.level.isEmptyBlock(feet)) {
			if (legit.get()) {
				dev.feintclient.core.client.util.Keys.press(mc.options.keyShift, 3);
				return;
			}
			player.setDeltaMovement(0, v.y, 0);
		}
	}
}
