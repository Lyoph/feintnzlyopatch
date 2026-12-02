package dev.feintclient.client.mixin;

import dev.feintclient.client.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.client.gui.render.state.pip.GuiSkinRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
@Mixin(net.minecraft.client.gui.render.pip.GuiSkinRenderer.class)
abstract class FeintGuiPartsMixin {
    @Inject(method="renderToTexture(Lnet/minecraft/client/gui/render/state/pip/GuiSkinRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V",at=@At("HEAD"))
    private void feint$parts(GuiSkinRenderState state,PoseStack pose,CallbackInfo ci) {
        if(net.minecraft.client.Minecraft.getInstance().screen instanceof FeintTitleScreen) Appearance.parts(state.playerModel(),true);
    }
    @Inject(method="renderToTexture(Lnet/minecraft/client/gui/render/state/pip/GuiSkinRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V",at=@At("RETURN"))
    private void feint$restore(GuiSkinRenderState state,PoseStack pose,CallbackInfo ci) {
        if(net.minecraft.client.Minecraft.getInstance().screen instanceof FeintTitleScreen) Appearance.parts(state.playerModel(),false);
    }
}
