package de.supersettings.client;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import de.supersettings.Preset;
import de.supersettings.Setting;
import de.supersettings.SuperSettings;
import net.minecraft.network.chat.Component;

/** Woher das Menü seine Werte hat: vom Server ({@link ServerSource}) oder aus einem Entwurf ({@link DraftSource}). */
public interface SettingsSource {
	Component title();

	/** Steigt bei jeder Änderung; das Menü baut sich dann neu auf. */
	int version();

	int get(Setting s);

	/** Alle Abweichungen vom Standard. */
	Map<String, Integer> changed();

	void set(Map<String, Integer> values);

	boolean canEdit();

	/** Lässt sich diese eine Einstellung gerade nicht ändern (Schwierigkeit in Hardcore-Welten)? */
	boolean locked(Setting s);

	/** Aktueller Modus für die Kopfzeile. */
	default Component modeText() {
		Preset p = Preset.match(changed());
		return p != null ? p.text() : SuperSettings.t("preset.custom");
	}

	// ---- Presets ----

	List<String> presets();

	void applyPreset(String name);

	void savePreset(String name);

	void deletePreset(String name);

	/** Holt den Inhalt eines eigenen Presets, beim Server mit kurzer Verzögerung. */
	void exportPreset(String name, Consumer<Map<String, Integer>> then);

	/** Speichert ein Preset, ohne es anzuwenden. */
	void importPreset(String name, Map<String, Integer> values);

	/** Liegen die Preset-Dateien auf diesem Computer? */
	boolean localPresets();
}
