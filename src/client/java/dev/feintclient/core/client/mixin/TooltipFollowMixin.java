package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import dev.feintclient.core.client.modules.client.MenuModule;

import java.util.List;

@Mixin(GuiGraphics.class)
public abstract class TooltipFollowMixin {
	private static final String INTERNAL =
			"setTooltipForNextFrameInternal(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;Z)V";
	private static float feint$lagX;
	private static float feint$lagY;
	private static long feint$last;
	private static boolean feint$seeded;

	private static void feint$advance(int x, int y) {
		long now = System.nanoTime();
		float dt = feint$last == 0 ? 0 : Math.min(0.1f, (now - feint$last) / 1e9f);
		boolean fresh = feint$last == 0 || now - feint$last > 150_000_000L;
		feint$last = now;
		if (!feint$seeded || fresh || Math.abs(x - feint$lagX) > 220 || Math.abs(y - feint$lagY) > 160) {
			feint$lagX = x;
			feint$lagY = y;
			feint$seeded = true;
			return;
		}
		float follow = 1 - (float) Math.exp(-6.5f * dt);
		feint$lagX += (x - feint$lagX) * follow;
		feint$lagY += (y - feint$lagY) * follow;
	}
	@ModifyVariable(method = INTERNAL, at = @At("HEAD"), ordinal = 0, argsOnly = true)
	private int feint$lagX(int x, Font font, List<ClientTooltipComponent> lines, int px, int py,
			ClientTooltipPositioner positioner, Identifier sprite, boolean focused) {
		if (!MenuModule.styledTooltips()) {
			return x;
		}
		feint$advance(px, py);
		return Math.round(feint$lagX);
	}
	@ModifyVariable(method = INTERNAL, at = @At("HEAD"), ordinal = 1, argsOnly = true)
	private int feint$lagY(int y, Font font, List<ClientTooltipComponent> lines, int px, int py,
			ClientTooltipPositioner positioner, Identifier sprite, boolean focused) {
		return MenuModule.styledTooltips() ? Math.round(feint$lagY) : y;
	}
}
