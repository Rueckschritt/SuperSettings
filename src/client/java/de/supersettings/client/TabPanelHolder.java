package de.supersettings.client;

import org.jspecify.annotations.Nullable;

import de.supersettings.client.screen.NewWorldPanel;

/** Wird per Mixin an {@code GridLayoutTab} gehängt. Nur der Reiter "Spiel" bekommt ein Feld, alle anderen bleiben unberührt. */
public interface TabPanelHolder {
	void supersettings$setPanel(@Nullable NewWorldPanel panel);
}
