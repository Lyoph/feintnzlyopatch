package dev.feintclient.client.mixin;

import dev.feintclient.client.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.pip.GuiSkinRenderState;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * The title screen's skin preview hides the parts the cosmetics replace. On 26.x the preview model is submitted and
 * drawn later, so the parts are set each time it is submitted (shown again everywhere else) rather than restored after.
 */
@Mixin(net.minecraft.client.gui.render.pip.GuiSkinRenderer.class)
abstract class FeintGuiPartsMixin {
    @Inject(method="renderToTexture(Lnet/minecraft/client/renderer/state/gui/pip/GuiSkinRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V",at=@At("HEAD"))
    private void feint$parts(GuiSkinRenderState state,PoseStack pose,SubmitNodeCollector out,CallbackInfo ci) {
        boolean own = net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof FeintTitleScreen;
        ModelPart root = state.playerModel().root();
        try {
            ModelPart head = root.getChild("head"), body = root.getChild("body");
            ModelPart leftArm = root.getChild("left_arm"), rightArm = root.getChild("right_arm");
            ModelPart leftLeg = root.getChild("left_leg"), rightLeg = root.getChild("right_leg");
            head.skipDraw = head.getChild("hat").skipDraw = own && BlockOutfit.headless();
            body.skipDraw = body.getChild("jacket").skipDraw = false;
            leftArm.skipDraw = leftArm.getChild("left_sleeve").skipDraw = false;
            rightArm.skipDraw = rightArm.getChild("right_sleeve").skipDraw = false;
            rightLeg.skipDraw = rightLeg.getChild("right_pants").skipDraw = own && BlockOutfit.spike(2);
            leftLeg.skipDraw = leftLeg.getChild("left_pants").skipDraw = own && BlockOutfit.spike(3);
        } catch (java.util.NoSuchElementException ignored) {
            // Not a player model.
        }
    }
}