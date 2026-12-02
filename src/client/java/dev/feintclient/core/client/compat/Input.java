package dev.feintclient.core.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

/**
 * Keyboard and mouse state across versions. Key and button numbers are the running version's own (GLFW key codes
 * before 26.3, SDL scancodes from it); Feint stores them as they are, and each version keeps its own config folder.
 */
public final class Input {
	/** The keyboard key type, for building a key from its number. */
	public static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYSYM;

	/** The numpad minus key, which the game has no constant for. */
	public static final int KEY_NUMPAD_SUBTRACT = org.lwjgl.glfw.GLFW.GLFW_KEY_KP_SUBTRACT;

	/** The highest mouse button number the game reports. */
	public static final int LAST_MOUSE_BUTTON = org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LAST;

	private Input() {
	}

	public static boolean isKeyDown(Window window, int key) {
		return InputConstants.isKeyDown(window, key);
	}

	/**
	 * Lets {@code owner} receive typed characters. From 26.3 SDL sends them only while text input is on, which vanilla
	 * turns on just for a focused text box; Feint's screens draw their own fields, so they ask for it when shown.
	 * Changing screens turns it off again. Before 26.3 characters always arrive and this does nothing.
	 */
	public static void startTyping(Object owner) {
	}

	public static boolean isMouseDown(Window window, int button) {
		if (button < 0 || button > LAST_MOUSE_BUTTON) {
			return false;
		}
		return org.lwjgl.glfw.GLFW.glfwGetMouseButton(window.handle(), button) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
	}
}
