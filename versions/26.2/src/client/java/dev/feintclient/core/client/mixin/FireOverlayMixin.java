package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.CleanView;

/** Clean View: the first-person fire overlay sits lower, or not at all. */
@Mixin(ScreenEffectRenderer.class)
public abstract class FireOverlayMixin {
	// 26.x submits the fire through the node collector; the pose is read when it is submitted.
	private static final String FIRE = "submitFire";

	@Unique
	private static boolean feint$lowered;

	// The target's own arguments are taken in full rather than with MixinExtras @Local: the parameter-annotation
	// attribute @Local leaves crashes ZKM's saver (see FoliageVertexMixin).
	@Inject(method = FIRE, at = @At("HEAD"), cancellable = true)
	private static void feint$lowerFire(PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector sink,
			net.minecraft.client.renderer.texture.TextureAtlasSprite sprite, CallbackInfo ci) {
		feint$lower(pose, ci);
	}

	@Inject(method = FIRE, at = @At("RETURN"))
	private static void feint$lowerFireDone(PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector sink,
			net.minecraft.client.renderer.texture.TextureAtlasSprite sprite, CallbackInfo ci) {
		feint$restore(pose);
	}

	private static void feint$lower(PoseStack pose, CallbackInfo ci) {
		float drop = CleanView.fireDrop();
		if (drop < 0) {
			ci.cancel();
			return;
		}
		feint$lowered = drop > 0;
		if (feint$lowered) {
			pose.pushPose();
			pose.translate(0, -drop, 0);
		}
	}

	private static void feint$restore(PoseStack pose) {
		if (feint$lowered) {
			feint$lowered = false;
			pose.popPose();
		}
	}
}
