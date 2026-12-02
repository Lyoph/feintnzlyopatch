package dev.feintclient.core.client.mixin;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import dev.feintclient.core.client.render.EspStateAccess;

@Mixin(EntityRenderState.class)
public abstract class EntityRenderStateMixin implements EspStateAccess {
	@Unique private int feint$espFill;
	@Unique private boolean feint$chams;
	@Unique private boolean feint$self;
	@Unique private boolean feint$mine;
	@Unique private int feint$friendTint;
	@Unique private int feint$entityId;

	@Override
	public int feint$entityId() {
		return feint$entityId;
	}

	@Override
	public void feint$setEntityId(int id) {
		feint$entityId = id;
	}

	@Override
	public int feint$friendTint() {
		return feint$friendTint;
	}

	@Override
	public void feint$setFriendTint(int argb) {
		feint$friendTint = argb;
	}

	@Override
	public boolean feint$self() {
		return feint$self;
	}

	@Override
	public void feint$setSelf(boolean self) {
		feint$self = self;
	}

	@Override
	public boolean feint$mine() {
		return feint$mine;
	}

	@Override
	public void feint$setMine(boolean mine) {
		feint$mine = mine;
	}

	@Override
	public boolean feint$chams() {
		return feint$chams;
	}

	@Override
	public void feint$setChams(boolean on) {
		feint$chams = on;
	}

	@Override
	public int feint$espFill() {
		return feint$espFill;
	}

	@Override
	public void feint$setEspFill(int argb) {
		feint$espFill = argb;
	}
}
