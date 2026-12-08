package dev.feintclient.core.client.modules.combat;

import java.util.Random;
import dev.feintclient.core.client.event.MovementInputEvents;
import dev.feintclient.core.client.event.PacketReceiveEvents;
import dev.feintclient.core.client.event.PacketReceiveEvent;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.modules.movement.MoveFix;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;

public class AutoJumpReset extends SchemaModule {
	private final Random rng = new Random();
	private volatile int delayTicks = -1;
	private volatile boolean injectJump = false;

	public AutoJumpReset() {
		super("Auto Jump Reset", "Combat");
		PacketReceiveEvents.register(this::onPacketReceive);
		MovementInputEvents.register(this::onMovementInput);
	}

	@Override
	public void onDisable() {
		delayTicks = -1;
		injectJump = false;
	}

	private void onPacketReceive(PacketReceiveEvent event) {
		if (isEnabled()) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null && mc.level != null) {
				boolean isKnockback = false;
				if (event.getPacket() instanceof ClientboundSetEntityMotionPacket velPkt && dev.feintclient.core.client.util.PacketCompat.motionEntityId(velPkt) == mc.player.getId()) {
					isKnockback = true;
				}

				if (event.getPacket() instanceof ClientboundExplodePacket) {
					isKnockback = true;
				}

				if (isKnockback) {
					LocalPlayer player = mc.player;
					if (player.onGround()) {
						if (!player.isInWater() && !player.isInLava() && !player.onClimbable()) {
							int chance = getSetting("Chance", 100);
							if (chance >= 100 || rng.nextInt(100) < chance) {
								if (delayTicks < 0) {
									delayTicks = 1 + rng.nextInt(4);
								}
							}
						}
					}
				}
			}
		}
	}

	@Override
	public void onTick() {
		if (delayTicks >= 0) {
			delayTicks--;
			if (delayTicks <= 0) {
				delayTicks = -1;
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null && mc.level != null) {
					LocalPlayer player = mc.player;
					if (player.onGround()) {
						if (!player.isInWater() && !player.isInLava() && !player.onClimbable()) {
							injectJump = true;
						}
					}
				}
			}
		}
	}

	private void onMovementInput(MoveFix.EventMovementInput event) {
		if (injectJump) {
			injectJump = false;
			event.jump = true;
		}
	}
}
