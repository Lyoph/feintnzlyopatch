package dev.feintclient.core.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

/**
 * Keyboard and mouse state across versions. From 26.3 input comes from SDL: keys are SDL scancodes and mouse buttons
 * count from 1 (left 1, middle 2, right 3); Feint stores them as they are, and each version keeps its own config folder.
 */
public final class Input {
	/** The keyboard key type, for building a key from its number. */
	public static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYBOARD;

	/** The numpad minus key (SDL_SCANCODE_KP_MINUS), which the game has no constant for. */
	public static final int KEY_NUMPAD_SUBTRACT = 86;

	/** The highest mouse button number the game reports. */
	public static final int LAST_MOUSE_BUTTON = InputConstants.MOUSE_BUTTON_8;

	private Input() {
	}

	public static boolean isKeyDown(Window window, int key) {
		return InputConstants.isKeyDown(key);
	}

	/**
	 * Lets {@code owner} receive typed characters. SDL sends them only while text input is on, which vanilla turns on
	 * just for a focused text box; Feint's screens draw their own fields, so they ask for it when shown. Changing
	 * screens turns it off again.
	 */
	public static void startTyping(Object owner) {
		net.minecraft.client.Minecraft.getInstance().textInputManager().startTextInput(owner);
	}

	public static boolean isMouseDown(Window window, int button) {
		if (button < 1 || button > LAST_MOUSE_BUTTON) {
			return false;
		}
		int buttons = org.lwjgl.sdl.SDLMouse.SDL_GetMouseState((java.nio.FloatBuffer) null, (java.nio.FloatBuffer) null);
		return (buttons & (1 << (button - 1))) != 0;
	}
}