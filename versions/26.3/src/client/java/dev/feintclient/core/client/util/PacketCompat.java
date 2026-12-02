package dev.feintclient.core.client.util;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.VecDeltaCodec;
import net.minecraft.world.phys.Vec3;

/** Packet fields the ported modules read, across Minecraft versions (26.3 sends movement as position paths). */
public final class PacketCompat {
	private PacketCompat() {
	}

	/** The position a relative move packet moves to, from {@code codec}'s base. */
	public static Vec3 decodeMove(VecDeltaCodec codec, ClientboundMoveEntityPacket p) {
		return end(p.getPositionDelta().decode(codec));
	}

	/** How far a relative move packet moves the entity, in blocks. */
	public static Vec3 moveDelta(ClientboundMoveEntityPacket p) {
		return decodeMove(new VecDeltaCodec(), p);
	}

	public static Vec3 syncPosition(ClientboundEntityPositionSyncPacket p) {
		return end(p.position());
	}

	public static float syncYRot(ClientboundEntityPositionSyncPacket p) {
		return p.yRot();
	}

	public static float syncXRot(ClientboundEntityPositionSyncPacket p) {
		return p.xRot();
	}

	public static IntList removedIds(ClientboundRemoveEntitiesPacket p) {
		return p.entityIds();
	}

	private static Vec3 end(net.minecraft.world.entity.PositionPath path) {
		return path instanceof net.minecraft.world.entity.PositionPath.Stepped stepped ? stepped.endPosition()
				: ((net.minecraft.world.entity.PositionPath.Linear) path).endPosition();
	}

	public static int motionEntityId(ClientboundSetEntityMotionPacket p) {
		return p.id();
	}
}
