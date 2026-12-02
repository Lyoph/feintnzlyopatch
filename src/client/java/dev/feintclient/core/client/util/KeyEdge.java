package dev.feintclient.core.client.util;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import dev.feintclient.core.setting.KeybindSetting;

public final class KeyEdge {
	private final KeybindSetting key;
	private boolean wasDown;
	public KeyEdge(KeybindSetting key) {
		this.key = key;
	}
	public boolean pressed() {
		Minecraft mc = Minecraft.getInstance();
		boolean down = key.isBound() && dev.feintclient.core.client.input.KeyNames.isDown(mc.getWindow(), key.get());
		boolean fire = down && !wasDown && mc.screen == null && mc.player != null;
		wasDown = down;
		return fire;
	}
}
