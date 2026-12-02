package dev.feintclient.core.client.compat.legacy;

import com.mojang.blaze3d.GpuFormat;

import java.util.function.Supplier;

/** On 26.x textures take their format directly, so there is nothing to carry across. */
public final class LegacyTextures {
	private LegacyTextures() {
	}

	public static <T> T withFormat(GpuFormat format, Supplier<T> create) {
		return create.get();
	}
}