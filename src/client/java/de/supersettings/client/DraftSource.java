package de.supersettings.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import org.jspecify.annotations.Nullable;

import de.supersettings.Preset;
import de.supersettings.PresetFiles;
import de.supersettings.Setting;
import de.supersettings.Settings;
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
	private int version;

	public DraftSource(Component title, Map<String, Integer> own, VanillaBinding.Access vanilla, BooleanSupplier hardcore) {
		this.title = title;
		this.values = new Values(own, vanilla);
		this.hardcore = hardcore;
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
		}, () -> false);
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
		version++;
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
		if (v != null) values.apply(v);
		version++;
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
}
