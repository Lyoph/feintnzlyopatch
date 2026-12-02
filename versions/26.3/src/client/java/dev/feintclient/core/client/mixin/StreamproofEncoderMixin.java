package dev.feintclient.core.client.mixin;

import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.feintclient.core.client.compat.Gpu;
import dev.feintclient.core.client.render.streamproof.PassRecorder;
import dev.feintclient.core.client.render.streamproof.StreamproofPass;
import dev.feintclient.core.client.render.streamproof.StreamproofRenderer;

/**
 * Streamproof: render passes onto the game's frame start recording, and clears and copies into it are repeated on
 * the clean frame. On 26.3 it also tells Gpu when a pass opens, since no other GPU command may run while one is open.
 */
// 26.3 split the encoder into an interface and its implementation; the hooks go on the implementation.
@Mixin(FrontendCommandEncoder.class)
public abstract class StreamproofEncoderMixin {
	// Every other createRenderPass overload builds a descriptor and calls this one.
	@Inject(method = "createRenderPass(Lcom/mojang/renderpearl/api/commands/RenderPassDescriptor;)Lcom/mojang/renderpearl/api/commands/RenderPass;",
			at = @At("RETURN"))
	private void feint$record(RenderPassDescriptor descriptor, CallbackInfoReturnable<RenderPass> cir) {
		Gpu.passOpened();
		PassRecorder recorder = StreamproofRenderer.onPassCreated(descriptor);
		if (recorder != null) {
			((StreamproofPass) cir.getReturnValue()).feintcore$setRecorder(recorder);
		}
	}

	@Inject(method = "clearColorTexture", at = @At("TAIL"))
	private void feint$clearColor(GpuTexture color, Vector4fc value, CallbackInfo ci) {
		CommandEncoder self = (CommandEncoder) (Object) this;
		StreamproofRenderer.mirror(color, t -> self.clearColorTexture(t.map(color), value));
	}

	@Inject(method = "clearColorAndDepthTextures(Lcom/mojang/renderpearl/api/textures/GpuTexture;Lorg/joml/Vector4fc;Lcom/mojang/renderpearl/api/textures/GpuTexture;D)V",
			at = @At("TAIL"))
	private void feint$clearBoth(GpuTexture color, Vector4fc value, GpuTexture depth, double depthValue, CallbackInfo ci) {
		CommandEncoder self = (CommandEncoder) (Object) this;
		StreamproofRenderer.mirror(color, t -> self.clearColorAndDepthTextures(t.map(color), value, t.map(depth), depthValue));
	}

	// 26.3 added a mip level after the region.
	@Inject(method = "clearColorAndDepthTextures(Lcom/mojang/renderpearl/api/textures/GpuTexture;Lorg/joml/Vector4fc;Lcom/mojang/renderpearl/api/textures/GpuTexture;DIIIII)V",
			at = @At("TAIL"))
	private void feint$clearRegion(GpuTexture color, Vector4fc value, GpuTexture depth, double depthValue, int x, int y, int width,
			int height, int mip, CallbackInfo ci) {
		CommandEncoder self = (CommandEncoder) (Object) this;
		StreamproofRenderer.mirror(color, t -> self.clearColorAndDepthTextures(t.map(color), value, t.map(depth), depthValue, x, y, width, height, mip));
	}

	@Inject(method = "clearDepthTexture", at = @At("TAIL"))
	private void feint$clearDepth(GpuTexture depth, double value, CallbackInfo ci) {
		CommandEncoder self = (CommandEncoder) (Object) this;
		StreamproofRenderer.mirror(depth, t -> self.clearDepthTexture(t.map(depth), value));
	}

	@Inject(method = "copyTextureToTexture", at = @At("TAIL"))
	private void feint$copy(GpuTexture source, GpuTexture destination, int mip, int destX, int destY, int sourceX, int sourceY, int width,
			int height, CallbackInfo ci) {
		CommandEncoder self = (CommandEncoder) (Object) this;
		StreamproofRenderer.mirror(destination,
				t -> self.copyTextureToTexture(t.map(source), t.map(destination), mip, destX, destY, sourceX, sourceY, width, height));
	}
}