package dev.feintclient.client.mixin;

import dev.feintclient.client.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.client.renderer.entity.state.*;
@Mixin(net.minecraft.client.renderer.entity.LivingEntityRenderer.class)
abstract class FeintMaterialMixin {
    @Inject(method="getModelTint",at=@At("RETURN"),cancellable=true)
    private void feint$material(LivingEntityRenderState state,CallbackInfoReturnable<Integer> result) {
        if (!(state instanceof AvatarRenderState s) || s.isInvisible) return;
        var player=net.minecraft.client.Minecraft.getInstance().player;
        boolean own=player!=null && player.getId()==s.id;
        boolean self=own && ClientSettings.enabled("self_visuals") && !VisualOptions.get("self_visuals").equals("Comets");
        if (!self && !ClientSettings.enabled("chams")) return;
        String style=self?"Prism":VisualOptions.get("chams");
        float hue=style.equals("Ruby")?.98f:style.equals("Ice")?.53f:(s.ageInTicks*.009f)%1f;
        float brightness=.85f+.15f*(float)Math.sin(s.ageInTicks*.08);
        result.setReturnValue(java.awt.Color.HSBtoRGB(hue,.55f,brightness));
    }
}
