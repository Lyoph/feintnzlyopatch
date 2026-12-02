package dev.feintclient.core.client.compat;

/** Names of vanilla methods that mixins target and that changed between versions. */
public final class MixinNames {
	/** ItemInHandRenderer's one-arm draw: submitted on 26.x. */
	public static final String ARM_WITH_ITEM = "submitArmWithItem";

	private MixinNames() {
	}
}