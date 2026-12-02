package dev.feintclient.core.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Gui;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.render.ChatAnimations;
import dev.feintclient.core.client.modules.render.CleanView;
import dev.feintclient.core.client.modules.render.Crosshair;
import dev.feintclient.core.client.modules.render.SmoothHotbar;

/** Smooth Hotbar, Chat Animations, Crosshair and Clean View: small changes to how the vanilla HUD draws. */
@Mixin(Gui.class)
public abstract class HudPolishMixin {
	private static final String CHAT = "Lnet/minecraft/client/gui/components/ChatComponent;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;IIIZZ)V";
	private static final String BLIT_SPRITE =
			"Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V";

	/**
	 * The hotbar's sprites. With the glass hotbar on, vanilla's bar, selection box and offhand slot are not drawn (the glass
	 * hotbar draws its own). Otherwise the selection box glides between slots, at sub-pixel positions, with Smooth Hotbar.
	 */
	@Redirect(method = "renderItemHotbar", at = @At(value = "INVOKE", target = BLIT_SPRITE))
	private void feint$glideSelection(GuiGraphics g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		String path = sprite.getPath();
		SmoothHotbar hotbar = SmoothHotbar.active();
		if (hotbar == null || !path.equals("hud/hotbar_selection")) {
			g.blitSprite(pipeline, sprite, x, y, w, h);
			return;
		}
		float shown = hotbar.x(x);
		int whole = (int) Math.floor(shown);
		g.pose().pushMatrix();
		g.pose().translate(shown - whole, 0);
		g.blitSprite(pipeline, sprite, whole, y, w, h);
		g.pose().popMatrix();
	}

	/**
	 * No crosshair, vanilla or custom, while any screen is open: the HUD is still drawn under menus (the click GUI does not
	 * blur the world), and a crosshair floating over a menu is just in the way.
	 */
	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void feint$noCrosshairInScreens(CallbackInfo ci) {
		if (net.minecraft.client.Minecraft.getInstance().screen != null) {
			ci.cancel();
		}
	}

	/** Crosshair: vanilla's sprite or a picture, recoloured and reacting to hits (the attack indicator below it stays). */
	@Redirect(method = "renderCrosshair", at = @At(value = "INVOKE", target = BLIT_SPRITE, ordinal = 0))
	private void feint$crosshair(GuiGraphics g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		Crosshair crosshair = Crosshair.active();
		if (crosshair == null) {
			g.blitSprite(pipeline, sprite, x, y, w, h);
			return;
		}
		crosshair.draw(g, pipeline, sprite, x, y, w, h);
	}

	@Inject(method = "renderChat", at = @At(value = "INVOKE",
			target = CHAT))
	private void feint$chatSlideIn(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
		ChatAnimations chat = ChatAnimations.active();
		g.pose().pushMatrix();
		if (chat != null) {
			g.pose().translate(0, chat.offset());
		}
	}

	@Inject(method = "renderChat", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = CHAT))
	private void feint$chatSlideInDone(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
		g.pose().popMatrix();
	}

	@Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
	private void feint$noVignette(CallbackInfo ci) {
		if (CleanView.noVignette()) {
			ci.cancel();
		}
	}

	/** The first texture overlay in the camera overlays is the one a worn item (a carved pumpkin) puts over the screen. */
	@Redirect(method = "renderCameraOverlays", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/client/gui/Gui;renderTextureOverlay(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/resources/Identifier;F)V"))
	private void feint$noPumpkin(Gui hud, GuiGraphics g, Identifier texture, float alpha) {
		if (!CleanView.noPumpkin()) {
			((HudOverlayInvoker) hud).feintcore$renderTextureOverlay(g, texture, alpha);
		}
	}

	@Inject(method = {"renderPortalOverlay", "renderConfusionOverlay"}, at = @At("HEAD"), cancellable = true)
	private void feint$noPortal(CallbackInfo ci) {
		if (CleanView.noPortal()) {
			ci.cancel();
		}
	}
}
