package de.supersettings.client;

import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Trägt die Einstellungen der alten Welt von "Welt einlesen" zum neuen Bildschirm. Dazwischen kann eine
 * Rückfrage liegen; der Schlüssel (das eingelesene Objekt) verhindert, dass sie bei einer anderen Welt landen.
 */
public final class RecreatedWorld {
	private RecreatedWorld() {
	}

	private static @Nullable Object key;
	private static Map<String, Integer> values = Map.of();

	public static void remember(Object context, Map<String, Integer> settings) {
		key = context;
		values = Map.copyOf(settings);
	}

	public static Map<String, Integer> take(Object context) {
		Map<String, Integer> out = key == context ? values : Map.of();
		key = null;
		values = Map.of();
		return out;
	}
}
