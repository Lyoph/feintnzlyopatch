package dev.feintclient.aura.client.cosmetic.aura;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import dev.feintclient.aura.client.cosmetic.Anchor;
import dev.feintclient.aura.client.render.Fx;
import dev.feintclient.aura.client.render.Meshes;

public final class AuraContext {
	private static final java.util.UUID PREVIEW_ID = new java.util.UUID(0, 0);
	public final java.util.UUID id;
	public final int entityId;
	public final int hurtTime;
	public final float headYaw;
	public final float pitch;
	public final double height;
	public final boolean grounded;
	public final Fx fx;
	public final Meshes mesh;
	public final Player player;
	public final float partial;
	public final Anchor anchor;
	public final double time;
	public final double dt;
	public final double size;
	public final double speed;
	public final Vec3 feet;
	public final boolean cameraInHead;
	public final boolean detailed;
	public final boolean far;
	public final BlockPos lightPos;

	public AuraContext(Fx fx, Player player, float partial, double time, double dt, double size, double speed, boolean detailed) {
		this.id = player == null ? PREVIEW_ID : player.getUUID();
		this.entityId = player == null ? 0 : player.getId();
		this.hurtTime = player == null ? 0 : player.hurtTime;
		this.headYaw = player == null ? 0 : player.getYHeadRot();
		this.pitch = player == null ? 0 : player.getXRot();
		this.height = player == null ? 1.8 : player.getBbHeight();
		this.grounded = player == null || player.onGround();
		this.fx = fx;
		this.mesh = fx.mesh();
		this.player = player;
		this.partial = partial;
		this.anchor = player == null ? Anchor.preview() : Anchor.of(player, partial);
		this.time = time;
		this.dt = dt;
		this.size = size;
		this.speed = speed;
		this.feet = player == null ? Vec3.ZERO : player.getPosition(partial);
		this.cameraInHead = player != null && Anchor.cameraInHead(player);
		this.detailed = detailed;
		this.lightPos = player == null ? BlockPos.ZERO : BlockPos.containing(player.getEyePosition(partial));
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		this.far = player != null && mc.player != null && player != mc.player && player.distanceToSqr(mc.player) > 12 * 12;
	}

	public dev.feintclient.aura.cosmetic.Model model(String name) {
		return dev.feintclient.aura.client.render.ModelCache.get(name, far);
	}

	public double moving() {
		return player == null ? 0 : Math.min(1, Math.hypot(player.getX() - player.xo, player.getZ() - player.zo) * 4.5);
	}
}
