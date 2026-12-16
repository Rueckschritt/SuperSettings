package de.supersettings.client;

import java.util.Map;

/** Wird per Mixin an {@code CreateWorldScreen} gehängt: die Vorlage gehört genau zu diesem Bildschirm. */
public interface WorldTemplateHolder {
	/** Immer dasselbe Objekt: erste Seite und großes Menü arbeiten auf denselben Werten. */
	DraftSource supersettings$draft();

	/** "Neu erstellen": eigene Werte der alten Welt übernehmen (Spielregeln übernimmt Minecraft selbst). */
	void supersettings$adopt(Map<String, Integer> oldWorld);
}
