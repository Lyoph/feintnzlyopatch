package dev.feintclient.core.client.modules.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.resources.Identifier;
import dev.feintclient.core.event.TickEvent;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;
import dev.feintclient.core.client.util.Motion;
import dev.feintclient.core.setting.ModeSetting;
import dev.feintclient.core.setting.NumberSetting;

import java.util.List;

public final class Step extends Module {
	private final dev.feintclient.core.setting.BoolSetting legit;
	private static final Identifier MODIFIER = Identifier.fromNamespaceAndPath("feintcore", "step");
	private final ModeSetting mode;
	private final NumberSetting height;

	public Step() {
		super("Step", Category.MOVEMENT, "Walk up blocks without jumping, up to the set height.");
		legit = add(new dev.feintclient.core.setting.BoolSetting("Legit", false)
				.describe("Presses your jump key when you walk into a one-block step. Does not change step height."));
		mode = add(new ModeSetting("Mode", List.of("Instant", "Jump"), "Instant")
				.describe("Instant raises your step height so you walk up ledges. Jump hops automatically at one-block ledges, which works "
						+ "on servers that reject step height changes."));
		height = add(new NumberSetting("Height", 1.0, 0.6, 3, 0.1, " b")
				.describe("Maximum ledge height you can walk up.")
				.visibleWhen(() -> mode.is("Instant")));
		height.addListener(this::apply);
		mode.addListener(this::apply);
		legit.addListener(this::apply);
		hideWhenLegit(legit, mode, height);
		on(TickEvent.class, e -> {
			apply();
			hop();
		});
	}

	private void hop() {
		LocalPlayer player = Minecraft.getInstance().player;
		if ((mode.is("Jump") || legit.get()) && player != null && player.onGround() && player.horizontalCollision
				&& !player.isShiftKeyDown() && Motion.wishDirection(player).lengthSqr() > 1e-6) {
			if (legit.get()) {
				dev.feintclient.core.client.util.Keys.press(Minecraft.getInstance().options.keyJump, 1);
			} else {
				player.jumpFromGround();
			}
		}
	}

	private void apply() {
		AttributeInstance attr = attribute();
		if (attr != null && isEnabled() && (mode.is("Jump") || legit.get())) {
			attr.removeModifier(MODIFIER);
			return;
		}
		if (attr != null && isEnabled()) {
			attr.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER,
					Math.max(0, height.get() - attr.getBaseValue()), AttributeModifier.Operation.ADD_VALUE));
		}
	}

	@Override
	protected void onDisable() {
		AttributeInstance attr = attribute();
		if (attr != null) {
			attr.removeModifier(MODIFIER);
		}
	}

	private static AttributeInstance attribute() {
		LocalPlayer player = Minecraft.getInstance().player;
		return player == null ? null : player.getAttribute(Attributes.STEP_HEIGHT);
	}
}
