package de.supersettings.client;

import java.util.Map;

/** Wird per Mixin an {@code CreateWorldScreen} gehängt: die Vorlage gehört genau zu diesem Bildschirm. */
public interface WorldTemplateHolder {
	Map<String, Integer> supersettings$template();

	SettingsSource supersettings$source();
}
