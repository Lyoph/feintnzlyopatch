package dev.feintclient.core.client.render;

public interface ItemPhysicsState {
	int feint$id();

	boolean feint$grounded();

	boolean feint$inWater();

	float feint$speed();

	void feint$setPhysics(int id, boolean grounded, boolean inWater, float speed);
}
