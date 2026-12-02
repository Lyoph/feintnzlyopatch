package dev.feintclient.core.client.compat;

import com.mojang.blaze3d.platform.Window;

import java.nio.file.Path;
import java.util.List;

/** Operating-system plumbing whose home moved between Minecraft versions (26.3 swapped GLFW for SDL). */
public final class Platform {
	private Platform() {
	}

	/** The game window's Win32 handle (HWND), or 0 where there is none. */
	public static long hwnd(Window window) {
		int properties = org.lwjgl.sdl.SDLVideo.SDL_GetWindowProperties(window.handle());
		return org.lwjgl.sdl.SDLProperties.SDL_GetPointerProperty(properties, org.lwjgl.sdl.SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0L);
	}

	/** Opens a web address in the browser. */
	public static void openUri(String uri) {
		com.mojang.blaze3d.Blaze3D.openUri(java.net.URI.create(uri));
	}

	/** Opens a folder or file in the system's file manager. */
	public static void openPath(Path path) {
		com.mojang.blaze3d.Blaze3D.openPath(path);
	}

	/**
	 * The system "Open file" dialog, blocking until it closes: the chosen path, or null. Call it off the render thread.
	 * {@code extensions} (without dots) limits the files shown; {@code label} names them. 26.3 ships no TinyFD, so this
	 * is the Windows dialog itself (null elsewhere).
	 */
	public static String openFileDialog(String title, List<String> extensions, String label) {
		return Win32FileDialog.open(title, extensions, label);
	}
}