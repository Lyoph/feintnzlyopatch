package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import dev.feintclient.core.client.FeintCoreClient;
import dev.feintclient.core.client.gui.GlassTitleScreen;
import dev.feintclient.core.client.modules.client.MenuModule;

/**
 * Every time the game goes to the title screen, it goes to Feint's instead (unless Client > Menu > Menu theme is
 * Default), and Options likewise open as Feint's. Swapping at setScreen catches every route there, whatever built
 * the vanilla screen.
 */
// 1.21.11 opens screens on Minecraft itself.
@Mixin(net.minecraft.client.Minecraft.class)
public abstract class TitleScreenSwapMixin {
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen feint$swapTitle(Screen screen) {
		if (screen != null && screen.getClass() == TitleScreen.class && MenuModule.feintTitle()) {
			return new GlassTitleScreen();
		}
		// And back: menus opened from Feint's title screen return to that same screen, so switching the theme to
		// Default has to swap it here too, or it would only take effect after leaving a world.
		if (screen instanceof GlassTitleScreen && FeintCoreClient.modules() != null && !MenuModule.feintTitle()) {
			return new TitleScreen();
		}
		// Minecraft's Options, from the title screen or the pause menu, open as Feint's (Client > Menu > Themed settings).
		if (screen != null && screen.getClass() == net.minecraft.client.gui.screens.options.OptionsScreen.class && MenuModule.themedSettings()) {
			net.minecraft.client.gui.screens.options.OptionsScreen options = (net.minecraft.client.gui.screens.options.OptionsScreen) screen;
			Screen parent = ((LegacyOptionsScreenAccessor) options).feintcore$lastScreen();
			return new dev.feintclient.core.client.gui.GlassOptionsScreen(parent,
					net.minecraft.client.Minecraft.getInstance().level != null);
		}
		return screen;
	}
}
