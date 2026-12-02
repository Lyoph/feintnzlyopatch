package dev.feintclient.core.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import dev.feintclient.core.client.modules.render.HandChams;
import dev.feintclient.core.client.render.EspStateAccess;
import dev.feintclient.core.client.render.HandChamsCollector;

@Mixin(LivingEntityRenderer.class)
public abstract class SelfHandChamsMixin {
	@WrapMethod(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;"
			+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V")
	private void feint$selfHandChams(LivingEntityRenderState state, PoseStack pose, SubmitNodeCollector collector,
			CameraRenderState camera, Operation<Void> original) {
		HandChams chams = HandChams.active();
		EspStateAccess access = (EspStateAccess) state;
		if (chams != null && chams.thirdPersonOn() && access.feint$self() && !access.feint$chams() && !state.isInvisible) {
			collector = HandChamsCollector.wrapBody(collector, chams);
		}
		original.call(state, pose, collector, camera);
	}
}
