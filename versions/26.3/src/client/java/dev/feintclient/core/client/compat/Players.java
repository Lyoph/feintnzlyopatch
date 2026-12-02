package dev.feintclient.core.client.compat;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;

/**
 * Arm swings across versions. From 26.3 a swing is local and the server learns of it from the attack itself, or from a
 * punch packet when the swing hits nothing, which is what vanilla sends.
 */
public final class Players {
	private Players() {
	}

	/** Swings {@code hand} the way a click does, with the held item's attack animation. */
	public static void swing(LivingEntity entity, InteractionHand hand) {
		entity.swing(hand, entity.getItemInHand(hand).getAttackAnimation(), false);
	}

	/** Tells the server about a swing without animating it here (a punch, as vanilla sends for a swing at nothing). */
	public static void swingPacket(LocalPlayer player, InteractionHand hand) {
		player.connection.send(net.minecraft.network.protocol.game.ServerboundPunchPacket.INSTANCE);
	}

	/** A line in your own chat, from the client (not sent to the server). */
	public static void message(net.minecraft.world.entity.player.Player player, net.minecraft.network.chat.Component text) {
		player.sendSystemMessage(text);
	}

	public static boolean isSwinging(LivingEntity entity) {
		return entity.isSwinging();
	}
}