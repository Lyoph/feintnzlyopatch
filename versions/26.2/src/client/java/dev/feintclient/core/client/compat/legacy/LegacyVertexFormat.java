package dev.feintclient.core.client.compat.legacy;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;

public final class LegacyVertexFormat {
	private LegacyVertexFormat() {
	}

	public static VertexFormat.Builder builder(int stepRate) {
		return VertexFormat.builder(stepRate);
	}

	/** The byte offset of attribute {@code name} within a vertex. */
	public static int offset(VertexFormat format, String name) {
		VertexFormatElement element = format.getElement(name);
		if (element == null) {
			throw new IllegalArgumentException(format + " has no attribute " + name);
		}
		return element.offset();
	}
}