package de.supersettings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Wird in der Welt gespeichert. Unbekannte Einstellungen bleiben erhalten, falls eine
 * andere Mod nur vorübergehend fehlt.
 */
public final class SettingsState extends SavedData {
	public static final Codec<SettingsState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("values", Map.of()).forGetter(s -> s.values),
			Codec.BOOL.optionalFieldOf("clock_controlled", false).forGetter(s -> s.clockControlled),
			Codec.BOOL.optionalFieldOf("weather_controlled", false).forGetter(s -> s.weatherControlled),
			Codec.BOOL.optionalFieldOf("stacks_changed", false).forGetter(s -> s.stacksChanged)
	).apply(i, SettingsState::new));

	public static final SavedDataType<SettingsState> TYPE = new SavedDataType<>(
			SuperSettings.id("settings"), SettingsState::new, CODEC, null);

	/** Eigene Werte, nur Abweichungen vom Standard. */
	public final Map<String, Integer> values = new TreeMap<>();
	/** Läuft die Weltuhr gerade mit einem Tempo, das wir gesetzt haben? Dann müssen wir es auch zurücksetzen. */
	public boolean clockControlled;
	/** Halten wir gerade das Wetter fest? */
	public boolean weatherControlled;
	/** War die Stapelgröße je verändert? Dann kann es übergroße Stapel geben, die nie gekürzt werden dürfen. */
	public boolean stacksChanged;

	public SettingsState() {
	}

	private SettingsState(Map<String, Integer> values, boolean clockControlled, boolean weatherControlled, boolean stacksChanged) {
		this.values.putAll(values);
		this.clockControlled = clockControlled;
		this.weatherControlled = weatherControlled;
		this.stacksChanged = stacksChanged;
	}

	/**
	 * Werte einer Welt lesen, die gerade nicht läuft; leer, wenn sie keine hat. Liest selbst statt über
	 * {@code LevelStorageSource.readExistingSavedData}: das verlangt ab 26.4 einen DataFixer-Typ, den Mods nicht haben.
	 */
	public static Map<String, Integer> readFrom(Path dataFolder) {
		Path file = TYPE.id().withSuffix(".dat").resolveAgainst(dataFolder);
		if (!Files.exists(file)) return Map.of();
		try {
			CompoundTag data = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("data");
			return CODEC.parse(NbtOps.INSTANCE, data).getOrThrow().values;
		} catch (IOException | RuntimeException e) {
			SuperSettings.LOGGER.warn("Einstellungen der alten Welt sind nicht lesbar: {}", file, e);
			return Map.of();
		}
	}
}
