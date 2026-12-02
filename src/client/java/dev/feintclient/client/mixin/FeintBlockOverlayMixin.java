package dev.feintclient.client.mixin;

import dev.feintclient.client.ClientSettings;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(LevelRenderer.class)
abstract class FeintBlockOverlayMixin {
    @ModifyArg(method = "renderBlockOutline", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/client/renderer/LevelRenderer;renderHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;DDDLnet/minecraft/client/renderer/state/BlockOutlineRenderState;IF)V"), index = 6)
    private int feint$silverOutline(int original) {
        return ClientSettings.enabled("block_overlay") ? (original & 0xFF000000) | 0xE1E1E6 : original;
    }
}
