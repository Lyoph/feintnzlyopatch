package dev.feintclient.core.client.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.Chams;
// <cheats>
import dev.feintclient.core.client.modules.render.Esp;
// </cheats>
import dev.feintclient.core.client.render.EspStateAccess;

@Mixin(EntityRenderer.class)
public abstract class EntityOutlineColorMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void feint$espColors(Entity entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
		int fill = 0;
		// <cheats>
		Esp esp = Esp.instance();
		if (esp != null && esp.glows(entity)) {
			int rgb = esp.outlineColor(entity);
			state.outlineColor = rgb == 0 ? 1 : rgb;
		} else if (dev.feintclient.core.client.modules.render.ItemESP.glows(entity)) {
			int rgb = dev.feintclient.core.client.modules.render.ItemESP.outlineColor(entity);
			state.outlineColor = rgb == 0 ? 1 : rgb;
		}
		if (esp != null) {
			fill = esp.fillArgb(entity);
		}
		// </cheats>
		((EspStateAccess) state).feint$setEspFill(fill);
		Chams chams = Chams.instance();
		boolean chamsOn = chams != null && chams.appliesTo(entity);
		((EspStateAccess) state).feint$setChams(chamsOn);
		((EspStateAccess) state).feint$setSelf(entity == net.minecraft.client.Minecraft.getInstance().player);
		((EspStateAccess) state).feint$setMine(dev.feintclient.core.client.util.Wearer.mine(entity));
		((EspStateAccess) state).feint$setFriendTint(dev.feintclient.core.client.util.Friends.tintFor(entity));
		((EspStateAccess) state).feint$setEntityId(entity.getId());

	}
}
