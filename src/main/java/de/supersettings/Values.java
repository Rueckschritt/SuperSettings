package de.supersettings;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;

/**
 * Ein vollständiger Satz Werte: eigene Werte (nur Abweichungen vom Standard) plus
 * die Werte, die Minecraft selbst verwaltet. Wird für die laufende Welt, für
 * "Neue Welt erstellen" und für den Preset-Entwurf gleich benutzt.
 */
public final class Values {
	private final Map<String, Integer> own;
	private final VanillaBinding.Access vanilla;

	public Values(Map<String, Integer> own, VanillaBinding.Access vanilla) {
		this.own = own;
		this.vanilla = vanilla;
	}

	public int get(Setting s) {
		return s.binding != null ? s.binding.read(vanilla) : s.clamp(own.getOrDefault(s.id, s.def));
	}

	/** Setzt den Wert (auf die erlaubten Grenzen gekürzt). */
	public void set(Setting s, int value) {
		int v = s.clamp(value);
		if (s.binding != null) {
			if (v != s.binding.read(vanilla)) s.binding.write(vanilla, v);
		} else if (v == s.def) {
			own.remove(s.id);
		} else {
			own.put(s.id, v);
		}
	}

	public void reset(Collection<Setting> settings) {
		for (Setting s : settings) set(s, s.def);
	}

	/** Alle Werte, die vom Standard abweichen (so gehen sie auch übers Netzwerk). */
	public Map<String, Integer> changed() {
		Map<String, Integer> out = new TreeMap<>();
		for (Setting s : Settings.all()) {
			int v = get(s);
			if (v != s.def) out.put(s.id, v);
		}
		return out;
	}

	/** Preset anwenden: alles, was nicht im Preset steht, geht auf Standard. Experimentelles bleibt, wie es ist. */
	public void apply(Map<String, Integer> preset) {
		for (Setting s : Settings.all()) if (!s.experimental()) set(s, preset.getOrDefault(s.id, s.def));
	}
}
