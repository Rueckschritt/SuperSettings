package de.supersettings;

import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Übergabe aus dem Bildschirm "Neue Welt erstellen" an den gleich danach startenden
 * eingebauten Server. Der Server nimmt die Werte genau einmal ab.
 */
public final class NewWorldTemplate {
	private NewWorldTemplate() {
	}

	private static @Nullable Map<String, Integer> pending;

	public static synchronized void arm(Map<String, Integer> values) {
		pending = values.isEmpty() ? null : Map.copyOf(values);
	}

	static synchronized @Nullable Map<String, Integer> take() {
		Map<String, Integer> v = pending;
		pending = null;
		return v;
	}
}
