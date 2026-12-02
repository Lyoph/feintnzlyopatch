package dev.feintclient.core.client.render;

public interface EspStateAccess {
	int feint$espFill();

	void feint$setEspFill(int argb);

	boolean feint$chams();

	void feint$setChams(boolean on);

	boolean feint$self();

	void feint$setSelf(boolean self);

	boolean feint$mine();

	void feint$setMine(boolean mine);

	int feint$friendTint();

	void feint$setFriendTint(int argb);
	int feint$entityId();

	void feint$setEntityId(int id);
}
