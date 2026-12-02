package dev.feintclient.core.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import dev.feintclient.core.client.event.AttackStartEvent;
import dev.feintclient.core.client.event.AttackEvents;
import dev.feintclient.core.client.util.Friends;
// <cheats>
import dev.feintclient.core.client.modules.SchemaModules;
// </cheats>
// <cheats>
import dev.feintclient.core.client.modules.combat.Piercing;
// </cheats>
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class AttackEventsMixin {
	@Shadow
	public LocalPlayer player;
	@Shadow
	public HitResult hitResult;

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void feint$startAttack(CallbackInfoReturnable<Boolean> cir) {
		if (player == null) {
			return;
		}
		Entity target = hitResult != null && hitResult.getType() == HitResult.Type.ENTITY ? ((EntityHitResult) hitResult).getEntity() : null;
		AttackStartEvent event = new AttackStartEvent(player, target);
		AttackEvents.fire(event);
		if (event.isCancelled()) {
			cir.setReturnValue(false);
		}
	}

	// <cheats>
	@Inject(method = "handleKeybinds", at = @At("HEAD"))
	private void feint$piercing(CallbackInfo ci) {
		Minecraft mc = (Minecraft) (Object) this;
		if (mc.player != null && mc.level != null && SchemaModules.get("Piercing") instanceof Piercing p && p.isEnabled()) {
			p.onHandleInput(mc);
		}
	}
	// </cheats>
}
