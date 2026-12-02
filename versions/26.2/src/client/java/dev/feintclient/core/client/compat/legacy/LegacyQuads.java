package dev.feintclient.core.client.compat.legacy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.resources.model.geometry.BakedQuad;

public final class LegacyQuads {
	private LegacyQuads() {
	}

	public static void put(VertexConsumer consumer, PoseStack.Pose pose, BakedQuad quad, QuadInstance instance) {
		consumer.putBakedQuad(pose, quad, instance);
	}
}