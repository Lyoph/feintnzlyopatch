package dev.feintclient.core.client.mixin;

import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.lwjgl.PointerBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.render.streamproof.PassRecorder;
import dev.feintclient.core.client.render.streamproof.StreamproofPass;
import dev.feintclient.core.client.render.streamproof.StreamproofRenderer;

import java.nio.IntBuffer;
import java.util.Collection;

/** Streamproof: a pass onto the game's frame writes down everything it does, and is played back when it closes. */
// From 26.3 RenderPass is an interface; the hooks go on its one implementation.
@Mixin(com.mojang.renderpearl.frontend.FrontendRenderPass.class)
public abstract class StreamproofRenderPassMixin implements StreamproofPass {
	@Unique
	private PassRecorder feint$recorder;

	@Override
	public void feintcore$setRecorder(PassRecorder recorder) {
		feint$recorder = recorder;
	}

	@Inject(method = "setPipeline", at = @At("HEAD"))
	private void feint$pipeline(com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline pipeline, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.pipeline(pipeline);
		}
	}

	// 26.3 binds textures through a setUniform overload.
	@Inject(method = "setUniform(Ljava/lang/String;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lcom/mojang/renderpearl/api/textures/GpuSampler;)V", at = @At("HEAD"))
	private void feint$texture(String name, GpuTextureView view, GpuSampler sampler, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.setUniform(name, view, sampler);
		}
	}

	@Inject(method = "pushConstants", at = @At("HEAD"))
	private void feint$pushConstants(java.nio.ByteBuffer value, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.pushConstants(value);
		}
	}

	@Inject(method = "setUniform(Ljava/lang/String;Lcom/mojang/renderpearl/api/buffers/GpuBuffer;)V", at = @At("HEAD"))
	private void feint$uniform(String name, GpuBuffer value, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.setUniform(name, value);
		}
	}

	@Inject(method = "setUniform(Ljava/lang/String;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;)V", at = @At("HEAD"))
	private void feint$uniformSlice(String name, GpuBufferSlice value, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.setUniform(name, value);
		}
	}

	@Inject(method = "enableScissor", at = @At("HEAD"))
	private void feint$scissor(int x, int y, int width, int height, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.enableScissor(x, y, width, height);
		}
	}

	@Inject(method = "disableScissor", at = @At("HEAD"))
	private void feint$noScissor(CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.disableScissor();
		}
	}

	@Inject(method = "setIndexBuffer", at = @At("HEAD"))
	private void feint$indices(GpuBuffer buffer, IndexType type, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.setIndexBuffer(buffer, type);
		}
	}

	@Inject(method = "drawMultipleIndexed", at = @At("HEAD"))
	private <T> void feint$drawMultipleIndexed(Collection<RenderPass.Draw<T>> draws, GpuBuffer indexBuffer, IndexType indexType,
			Collection<String> uniforms, T argument, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.drawMultipleIndexed(draws, indexBuffer, indexType, uniforms, argument);
		}
	}

	@Inject(method = "setVertexBuffer", at = @At("HEAD"))
	private void feint$vertices(int slot, GpuBufferSlice buffer, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.setVertexBuffer(slot, buffer);
		}
	}

	@Inject(method = "drawIndexed", at = @At("HEAD"))
	private void feint$drawIndexed(int indexCount, int instanceCount, int firstIndex, int vertexOffset, int firstInstance, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.drawIndexed(indexCount, instanceCount, firstIndex, vertexOffset, firstInstance);
		}
	}

	@Inject(method = "draw", at = @At("HEAD"))
	private void feint$draw(int vertexCount, int instanceCount, int firstVertex, int firstInstance, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.draw(vertexCount, instanceCount, firstVertex, firstInstance);
		}
	}

	@Inject(method = "multiDrawIndexed(Ljava/nio/IntBuffer;III)V", at = @At("HEAD"))
	private void feint$multiDrawIndexed(IntBuffer parameters, int instanceCount, int firstInstance, int drawCount, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.multiDrawIndexed(parameters, instanceCount, firstInstance, drawCount);
		}
	}

	@Inject(method = "multiDrawIndexed(Lorg/lwjgl/PointerBuffer;Ljava/nio/IntBuffer;Ljava/nio/IntBuffer;I)V", at = @At("HEAD"))
	private void feint$multiDrawIndexedOffsets(PointerBuffer offsets, IntBuffer counts, IntBuffer vertexOffsets, int drawCount, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.multiDrawIndexed(offsets, counts, vertexOffsets, drawCount);
		}
	}

	@Inject(method = "multiDraw(Ljava/nio/IntBuffer;III)V", at = @At("HEAD"))
	private void feint$multiDraw(IntBuffer parameters, int instanceCount, int firstInstance, int drawCount, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.multiDraw(parameters, instanceCount, firstInstance, drawCount);
		}
	}

	@Inject(method = "multiDraw(Ljava/nio/IntBuffer;Ljava/nio/IntBuffer;I)V", at = @At("HEAD"))
	private void feint$multiDrawCounts(IntBuffer firstVertices, IntBuffer vertexCounts, int drawCount, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.multiDraw(firstVertices, vertexCounts, drawCount);
		}
	}

	@Inject(method = "drawIndexedIndirect", at = @At("HEAD"))
	private void feint$drawIndexedIndirect(GpuBufferSlice commands, int drawCount, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.drawIndexedIndirect(commands, drawCount);
		}
	}

	@Inject(method = "drawIndirect", at = @At("HEAD"))
	private void feint$drawIndirect(GpuBufferSlice commands, int drawCount, CallbackInfo ci) {
		if (feint$recorder != null) {
			feint$recorder.drawIndirect(commands, drawCount);
		}
	}
	@Inject(method = "close", at = @At("TAIL"))
	private void feint$replay(CallbackInfo ci) {
		PassRecorder recorder = feint$recorder;
		if (recorder != null) {
			feint$recorder = null;
			StreamproofRenderer.onPassClosed(recorder);
		}
		dev.feintclient.core.client.compat.Gpu.passClosed();
	}
}
