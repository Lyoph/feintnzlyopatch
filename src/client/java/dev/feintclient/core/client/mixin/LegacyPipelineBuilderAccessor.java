package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Optional;

@Mixin(RenderPipeline.Builder.class)
public interface LegacyPipelineBuilderAccessor {
	@Accessor("vertexFormat")
	Optional<VertexFormat> feintcore$vertexFormat();

	@Accessor("vertexFormatMode")
	Optional<VertexFormat.Mode> feintcore$vertexFormatMode();

	@Accessor("vertexFormat")
	void feintcore$setVertexFormat(Optional<VertexFormat> format);

	@Accessor("vertexFormatMode")
	void feintcore$setVertexFormatMode(Optional<VertexFormat.Mode> mode);
}
