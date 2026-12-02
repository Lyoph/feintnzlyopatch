package dev.feintclient.core.client.mixin;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.ToggleKeyMapping;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import dev.feintclient.core.client.event.MovementInputEvents;
import dev.feintclient.core.client.modules.movement.MoveFix;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fires the movement-input event (MoveFix, Sprint Reset, Target Strafe, Speed...) and applies what listeners changed. */
@Mixin(KeyboardInput.class)
public class MovementInputMixin {
	@Shadow
	@Final
	private Options options;
	@Unique
	private boolean feint$forward;
	@Unique
	private boolean feint$back;
	@Unique
	private boolean feint$left;
	@Unique
	private boolean feint$right;
	@Unique
	private boolean feint$jump;
	@Unique
	private boolean feint$sneak;
	@Unique
	private boolean feint$sprint;

	@Inject(method = "tick", at = @At("HEAD"))
	private void feint$tickHead(CallbackInfo ci) {
		feint$forward = options.keyUp.isDown();
		feint$back = options.keyDown.isDown();
		feint$left = options.keyLeft.isDown();
		feint$right = options.keyRight.isDown();
		feint$jump = options.keyJump.isDown();
		feint$sneak = options.keyShift.isDown();
		feint$sprint = options.keySprint.isDown();
		MoveFix.EventMovementInput event = new MoveFix.EventMovementInput(feint$forward, feint$back, feint$left, feint$right,
				feint$jump, feint$sneak, feint$sprint);
		MoveFix.onMovementInput(event);
		MovementInputEvents.fire(event);
		if (MoveFix.isMovementFrozen()) {
			event.forward = false;
			event.back = false;
			event.left = false;
			event.right = false;
			event.jump = false;
			event.sneak = false;
			event.sprint = false;
		}
		options.keyUp.setDown(event.forward);
		options.keyDown.setDown(event.back);
		options.keyLeft.setDown(event.left);
		options.keyRight.setDown(event.right);
		options.keyJump.setDown(event.jump);
		feint$setKey(options.keyShift, event.sneak, options.toggleCrouch().get());
		feint$setKey(options.keySprint, event.sprint, options.toggleSprint().get());
	}

	@Inject(method = "tick", at = @At("RETURN"))
	private void feint$tickReturn(CallbackInfo ci) {
		options.keyUp.setDown(feint$forward);
		options.keyDown.setDown(feint$back);
		options.keyLeft.setDown(feint$left);
		options.keyRight.setDown(feint$right);
		options.keyJump.setDown(feint$jump);
		feint$setKey(options.keyShift, feint$sneak, options.toggleCrouch().get());
		feint$setKey(options.keySprint, feint$sprint, options.toggleSprint().get());
		if (MoveFix.isMovementFrozen()) {
			((ClientInput) (Object) this).keyPresses = Input.EMPTY;
		}
	}

	@Unique
	private static void feint$setKey(KeyMapping key, boolean desired, boolean toggleEnabled) {
		if (key instanceof ToggleKeyMapping && toggleEnabled) {
			if (key.isDown() != desired) {
				key.setDown(true);
			}
		} else {
			key.setDown(desired);
		}
	}
}
