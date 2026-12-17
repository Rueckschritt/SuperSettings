package de.supersettings.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import de.supersettings.Preset;
import de.supersettings.PresetFiles;
import de.supersettings.Setting;
import de.supersettings.Settings;
import de.supersettings.SuperSettings;
import de.supersettings.Values;
import de.supersettings.VanillaBinding;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.gamerules.GameRules;

/** Einstellungen ohne laufende Welt: Vorlage für "Neue Welt erstellen" oder nur zum Bauen eines Presets. */
public final class DraftSource implements SettingsSource {
	private final Component title;
	private final Values values;
	private final BooleanSupplier hardcore;
	/** Wird nach jeder Änderung aufgerufen, damit auch der Vanilla-Bildschirm neu beschriftet wird. */
	private final Runnable onChange;
	private int version;
	/** Worauf der Entwurf aufbaut: zuletzt gewählter Modus oder eigenes Preset. {@code null} = noch nicht bestimmt. */
	private @Nullable Base base;

	private record Base(String name, Component text, Map<String, Integer> values) {
		static Base of(Preset p) {
			return new Base(p.id, p.text(), p.changes());
		}
	}

	public DraftSource(Component title, Map<String, Integer> own, VanillaBinding.Access vanilla, BooleanSupplier hardcore, Runnable onChange) {
		this.title = title;
		this.values = new Values(own, vanilla);
		this.hardcore = hardcore;
		this.onChange = onChange;
	}

	/** Freier Entwurf ohne Welt (über Mod Menu): nur zum Speichern als Preset. */
	public static DraftSource scratch(Component title) {
		return new DraftSource(title, new HashMap<>(), new VanillaBinding.Access() {
			private final GameRules rules = new GameRules(FeatureFlags.VANILLA_SET);
			private Difficulty difficulty = Difficulty.NORMAL;

			@Override
			public GameRules rules() {
				return rules;
			}

			@Override
			public @Nullable MinecraftServer server() {
				return null;
			}

			@Override
			public Difficulty difficulty() {
				return difficulty;
			}

			@Override
			public void setDifficulty(Difficulty d) {
				difficulty = d;
			}
		}, () -> false, () -> { });
	}

	@Override
	public Component title() {
		return title;
	}

	@Override
	public int version() {
		return version;
	}

	@Override
	public int get(Setting s) {
		return values.get(s);
	}

	@Override
	public Map<String, Integer> changed() {
		return values.changed();
	}

	@Override
	public void set(Map<String, Integer> changes) {
		changes.forEach((id, v) -> {
			Setting s = Settings.get(id);
			if (s != null && !locked(s)) values.set(s, v);
		});
		changedNow();
	}

	private void changedNow() {
		version++;
		onChange.run();
	}

	// ---- "Hard + 3 Änderungen" ----

	private Base base() {
		Map<String, Integer> now = changed();
		Preset exact = Preset.match(now);
		if (exact != null && (base == null || changeCount(base, now) > 0)) base = Base.of(exact);
		if (base == null) base = closest(now);
		return base;
	}

	/** Neu erstellte Welt: passt ein eigenes Preset genau? Sonst der Modus mit den wenigsten Unterschieden. */
	private static Base closest(Map<String, Integer> now) {
		for (String name : PresetFiles.list()) {
			Map<String, Integer> v = PresetFiles.load(name);
			if (v == null) continue;
			Base b = new Base(name, Component.literal(name), v);
			if (changeCount(b, now) == 0) return b;
		}
		Base best = Base.of(Preset.NORMAL);
		for (Preset p : Preset.values()) {
			if (changeCount(Base.of(p), now) < changeCount(best, now)) best = Base.of(p);
		}
		return best;
	}

	/** Die Vanilla-Schwierigkeit zählt nicht mit, siehe {@link Preset#match}. */
	private static int changeCount(Base base, Map<String, Integer> now) {
		int n = 0;
		for (Setting s : Settings.all()) {
			if (!s.id.equals("difficulty") && !base.values.getOrDefault(s.id, s.def).equals(now.getOrDefault(s.id, s.def))) n++;
		}
		return n;
	}

	/** ID des Modus oder Name des eigenen Presets, auf dem der Entwurf aufbaut. */
	public String baseName() {
		return base().name;
	}

	public Component baseText() {
		return base().text;
	}

	public Component baseDescription() {
		Preset p = Preset.byId(base().name);
		return SuperSettings.t(p != null ? "preset." + p.id + ".tip" : "new_world.own_preset.tip");
	}

	public boolean isNormal() {
		return base().name.equals(Preset.NORMAL.id);
	}

	public int changeCount() {
		return changeCount(base(), changed());
	}

	@Override
	public Component modeText() {
		int n = changeCount();
		return n == 0 ? baseText() : SuperSettings.t(n == 1 ? "menu.mode.one_change" : "menu.mode.changes", baseText(), n);
	}

	@Override
	public boolean canEdit() {
		return true;
	}

	@Override
	public boolean locked(Setting s) {
		return s.id.equals("difficulty") && hardcore.getAsBoolean();
	}

	@Override
	public List<String> presets() {
		return PresetFiles.list();
	}

	@Override
	public void applyPreset(String name) {
		Preset p = Preset.byId(name);
		Map<String, Integer> v = p != null ? p.changes() : PresetFiles.load(name);
		if (v == null) return;
		values.apply(v);
		base = p != null ? Base.of(p) : new Base(name, Component.literal(name), v);
		changedNow();
	}

	@Override
	public void savePreset(String name) {
		PresetFiles.save(name, values.changed());
		version++;
	}

	@Override
	public void deletePreset(String name) {
		PresetFiles.delete(name);
		version++;
	}

	@Override
	public void exportPreset(String name, Consumer<Map<String, Integer>> then) {
		Map<String, Integer> v = PresetFiles.load(name);
		if (v != null) then.accept(v);
	}

	@Override
	public void importPreset(String name, Map<String, Integer> values) {
		PresetFiles.save(name, values);
		version++;
	}

	@Override
	public boolean localPresets() {
		return true;
	}
}
