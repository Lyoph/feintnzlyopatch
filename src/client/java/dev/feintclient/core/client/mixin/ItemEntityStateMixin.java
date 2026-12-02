package dev.feintclient.core.client.mixin;

import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import dev.feintclient.core.client.render.ItemPhysicsState;

@Mixin(ItemEntityRenderState.class)
public abstract class ItemEntityStateMixin implements ItemPhysicsState {
	@Unique
	private int feint$id;
	@Unique
	private boolean feint$grounded;
	@Unique
	private boolean feint$inWater;
	@Unique
	private float feint$speed;

	@Override
	public int feint$id() {
		return feint$id;
	}

	@Override
	public boolean feint$grounded() {
		return feint$grounded;
	}

	@Override
	public boolean feint$inWater() {
		return feint$inWater;
	}

	@Override
	public float feint$speed() {
		return feint$speed;
	}

	@Override
	public void feint$setPhysics(int id, boolean grounded, boolean inWater, float speed) {
		feint$id = id;
		feint$grounded = grounded;
		feint$inWater = inWater;
		feint$speed = speed;
	}
}
