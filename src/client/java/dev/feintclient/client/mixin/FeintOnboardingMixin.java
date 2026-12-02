package dev.feintclient.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Minecraft.class)
abstract class FeintOnboardingMixin {
    @Redirect(method = "addInitialScreens", at = @At(value = "FIELD",
        target = "Lnet/minecraft/client/Options;onboardAccessibility:Z"))
    private boolean feint$skipAccessibilityPrompt(Options options) {
        return false;
    }

    @Redirect(method = "addInitialScreens", at = @At(value = "FIELD",
        target = "Lnet/minecraft/SharedConstants;DEBUG_FORCE_ONBOARDING_SCREEN:Z"))
    private boolean feint$skipDebugAccessibilityPrompt() {
        return false;
    }
}
