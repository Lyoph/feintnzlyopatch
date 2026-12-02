package dev.feintclient.core;

/**
 * Which build of Feint this is. The full client is built from the source as it is. The Legit build ({@code -Pedition=legit})
 * is built from a filtered copy: every file in {@code gradle/legit-removed.txt} is left out, every block between the
 * {@code // <cheats>} and {@code // </cheats>} marker lines is cut, and {@link #LEGIT} is flipped to true. So no cheat code
 * is ever compiled into the Legit jar, and code shared by both builds can branch on {@link #LEGIT} (a compile-time
 * constant, so the branch for the other build is dropped by the compiler).
 */
public final class Edition {
	public static final boolean LEGIT = false;
	public static final String NAME = LEGIT ? "Legit" : "Full";

	private Edition() {
	}
}
