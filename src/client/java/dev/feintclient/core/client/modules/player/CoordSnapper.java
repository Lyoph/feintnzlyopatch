package dev.feintclient.core.client.modules.player;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;

public final class CoordSnapper extends Module {
	public CoordSnapper() { super("Coord Snapper", Category.PLAYER, "Copies your block coordinates and dimension to the clipboard. Bind it "
			+ "to a key for quick use."); }
	@Override protected void onEnable() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.level != null) {
			var p = mc.player.blockPosition();
			if (dev.feintclient.core.client.modules.client.StreamerMode.hidesAlerts()) {
				dev.feintclient.core.client.compat.Players.message(mc.player, Component.literal("§8[§bFeint§8] §fCoord Snapper §7not copied: " + dev.feintclient.core.client.modules.client.StreamerMode.HIDDEN));
			} else {
				String text = p.getX() + ", " + p.getY() + ", " + p.getZ() + " (" + mc.level.dimension().identifier() + ")";
				mc.keyboardHandler.setClipboard(text);
				dev.feintclient.core.client.compat.Players.message(mc.player, Component.literal("§8[§bFeint§8] §fCopied §7" + text));
			}
		}
		setEnabled(false);
	}
}
