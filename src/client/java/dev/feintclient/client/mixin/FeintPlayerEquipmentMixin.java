package dev.feintclient.client.mixin;

import dev.feintclient.client.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;
@Mixin(net.minecraft.client.renderer.entity.player.AvatarRenderer.class)
abstract class FeintPlayerEquipmentMixin {
    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",at=@At("RETURN"))
    private void feint$equipment(Avatar avatar,AvatarRenderState s,float dt,CallbackInfo ci) {
        boolean own=avatar==net.minecraft.client.Minecraft.getInstance().player;
        if (own && BlockOutfit.headless()) {
            s.showHat=false; s.headEquipment=ItemStack.EMPTY; s.wornHeadType=null; s.headItem.clear();
        }
        if (ClientSettings.enabled("hide_armour") && (own || VisualOptions.get("hide_armour").equals("Everyone"))) {
            s.headEquipment=s.chestEquipment=s.legsEquipment=s.feetEquipment=ItemStack.EMPTY;
        }
    }
}
