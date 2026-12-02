package dev.feintclient.core.client.modules.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import dev.feintclient.core.client.util.Motion;
import dev.feintclient.core.event.TickEvent;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;
import dev.feintclient.core.setting.NumberSetting;

public final class EntitySpeed extends Module {
	private final NumberSetting speed;

	public EntitySpeed() {
		super("Entity Speed", Category.MOVEMENT, "Makes the mount you are riding move faster.");
		speed = add(new NumberSetting("Speed", 0.45, 0.1, 2, 0.05, " b/t")
				.describe("Mount speed. Lower values rubber-band less."));
		on(TickEvent.class, e -> tick());
	}

	private void tick() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) {
			return;
		}
		Entity vehicle = player.getVehicle();
		Vec3 direction = Motion.wishDirection(player);
		if (vehicle != null && direction.lengthSqr() > 1e-6) {
			Vec3 velocity = vehicle.getDeltaMovement();
			vehicle.setDeltaMovement(direction.x * speed.get(), velocity.y, direction.z * speed.get());
		}
	}
}
