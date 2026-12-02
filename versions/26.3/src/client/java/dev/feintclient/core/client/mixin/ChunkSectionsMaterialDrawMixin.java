package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.3: swaps in Feint's terrain pipeline where each layer's is compiled and set, then binds its extra textures. */
@Mixin({ChunkSectionsToRender.DrawIndirect.class, ChunkSectionsToRender.DrawSeparate.class})
public abstract class ChunkSectionsMaterialDrawMixin {
	@Unique
	private RenderPipeline feint$selected;

	@WrapOperation(method = "render", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/RenderSystem;getCompiledPipeline(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;"))
	private CompiledRenderPipeline feint$materialPipeline(RenderPipeline original, Operation<CompiledRenderPipeline> compile) {
		feint$selected = dev.feintclient.core.client.render.TerrainMaterials.select(original);
		return compile.call(feint$selected);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lcom/mojang/renderpearl/api/commands/RenderPass;setPipeline(Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;)V"))
	private void feint$bindMaterial(ChunkSectionLayer layer, RenderPass pass, GpuBuffer indices, IndexType indexType,
			RenderPipeline override, RenderPipeline overrideMultidraw, CallbackInfo ci) {
		if (feint$selected != null) {
			dev.feintclient.core.client.render.TerrainMaterials.bind(pass, feint$selected);
		}
	}
}