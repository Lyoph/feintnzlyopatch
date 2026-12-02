package dev.feintclient.core.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.feintclient.core.client.FeintCoreClient;
import dev.feintclient.core.client.modules.client.MenuModule;
import dev.feintclient.core.client.render.MenuScene;

@Mixin(Screen.class)
public abstract class MenuSceneMixin {
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void feint$openMenu(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof TitleScreen && FeintCoreClient.isMenuKey(event)
				&& FeintCoreClient.openMenu((Screen) (Object) this)) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
	private void feint$backdrop(GuiGraphics g, float alpha, CallbackInfo ci) {
		String theme = MenuModule.theme();
		boolean song = dev.feintclient.core.client.render.title.SongBackdrop.active();
		if (((Object) this).getClass() == TitleScreen.class || !song && (theme == null || "Default".equals(theme))) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		double scale = mc.getWindow().getGuiScale();
		MenuScene.pointer((float) (mc.mouseHandler.xpos() / scale), (float) (mc.mouseHandler.ypos() / scale));
		MenuScene.draw(g, theme, g.guiWidth(), g.guiHeight());
		ci.cancel();
	}
}
