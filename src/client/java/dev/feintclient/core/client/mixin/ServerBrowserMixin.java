package dev.feintclient.core.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.feintclient.core.client.modules.client.MenuModule;
import dev.feintclient.core.client.render.ServerRow;

@Mixin(ServerSelectionList.OnlineServerEntry.class)
public abstract class ServerBrowserMixin {
	@Shadow
	@org.spongepowered.asm.mixin.Final
	private FaviconTexture icon;
	@Shadow
	private byte[] lastIconBytes;

	@Shadow
	protected abstract void drawIcon(GuiGraphics g, int x, int y, Identifier icon);

	@Shadow
	protected abstract boolean uploadServerIcon(byte[] bytes);

	@Inject(method = "renderContent",
			at = @At(value = "INVOKE", ordinal = 0,
					target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"),
			cancellable = true)
	private void feint$row(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float delta, CallbackInfo ci) {
		if (!MenuModule.glassWidgets()) {
			return;
		}
		ServerSelectionList.OnlineServerEntry entry = (ServerSelectionList.OnlineServerEntry) (Object) this;
		EntryGeometryAccessor bounds = (EntryGeometryAccessor) entry;
		int x = bounds.feint$x();
		int y = bounds.feint$y();
		int w = bounds.feint$width();
		int h = bounds.feint$height();
		if (w < 60 || h < 20) {
			return;
		}
		byte[] iconBytes = entry.getServerData().getIconBytes();
		if (!java.util.Arrays.equals(iconBytes, lastIconBytes)) {
			if (uploadServerIcon(iconBytes)) {
				lastIconBytes = iconBytes;
			} else {
				entry.getServerData().setIconBytes(null);
			}
		}
		ServerRow.draw(g, entry.getServerData(), x, y, w, h, hovered, false);
		drawIcon(g, x + 6, y + (h - 32) / 2, icon.textureLocation());
		ci.cancel();
	}
}
