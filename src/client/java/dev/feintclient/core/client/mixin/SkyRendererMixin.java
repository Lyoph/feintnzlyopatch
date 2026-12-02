package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.Skybox;
import dev.feintclient.core.client.render.SkyboxRenderer;

/**
 * Hands the sky to {@link Skybox}. The sky disc is where the picture goes; the sunset fan and the dark lower disc
 * would paint over it, so they are skipped while the skybox is on. From 26.3 vanilla draws the whole sky inside one
 * render pass it passes to each part, and the skybox draws into that pass.
 */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
	// 1.21.11 draws the sky straight into the game's main target.
	private RenderTarget feint$target() {
		return net.minecraft.client.Minecraft.getInstance().getMainRenderTarget();
	}

	@Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
	private void feint$sky(int skyColor, CallbackInfo ci) {
		dev.feintclient.core.client.modules.render.WetGround.sky(skyColor);
		if (Skybox.active(false) && Skybox.render(feint$target(), skyColor)) {
			ci.cancel();
		}
	}

	@Inject(method = "renderEndSky", at = @At("HEAD"), cancellable = true)
	private void feint$endSky(CallbackInfo ci) {
		if (Skybox.active(true) && Skybox.render(feint$target(), 0)) {
			ci.cancel();
		}
	}

	@Inject(method = "renderSunMoonAndStars", at = @At("HEAD"), cancellable = true)
	private void feint$celestials(com.mojang.blaze3d.vertex.PoseStack pose, float sunAngle, float moonAngle, float starAngle,
			net.minecraft.world.level.MoonPhase phase, float rain, float starBrightness, CallbackInfo ci) {
		dev.feintclient.core.client.modules.render.WetGround.sun(sunAngle);
		if (Skybox.active(false) && !Skybox.keepCelestials()) {
			ci.cancel();
		}
	}

	@Inject(method = "renderSunriseAndSunset", at = @At("HEAD"), cancellable = true)
	private void feint$sunset(CallbackInfo ci) {
		if (Skybox.active(false)) {
			ci.cancel();
		}
	}

	@Inject(method = "renderDarkDisc", at = @At("HEAD"), cancellable = true)
	private void feint$darkDisc(CallbackInfo ci) {
		if (Skybox.active(false)) {
			ci.cancel();
		}
	}
}
