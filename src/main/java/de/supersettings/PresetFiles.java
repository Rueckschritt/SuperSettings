package de.supersettings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Eigene Presets als JSON-Dateien in {@code config/supersettings/presets}. Im Einzelspieler
 * sind sie dadurch in allen Welten da, auf einem Server liegen sie beim Server.
 */
public final class PresetFiles {
	private PresetFiles() {
	}

	public static final int MAX_NAME = 32;
	private static final int FORMAT = 1;
	private static final long MAX_FILE = 256 * 1024;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	/** Nur Zeichen, die auf jedem System als Dateiname gehen; kein Leerzeichen am Rand. */
	private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N}_-](?:[\\p{L}\\p{N} _-]{0,30}[\\p{L}\\p{N}_-])?");
	private static final Pattern WINDOWS_RESERVED = Pattern.compile("(?i)con|prn|aux|nul|com\\d|lpt\\d");

	public static Path dir() {
		return FabricLoader.getInstance().getConfigDir().resolve(SuperSettings.MOD_ID).resolve("presets");
	}

	/** Gültiger Dateiname und nicht der Name eines fertigen Presets. */
	public static boolean validName(String name) {
		return NAME.matcher(name).matches() && !WINDOWS_RESERVED.matcher(name).matches()
				&& Preset.byId(name.replace(' ', '_')) == null && !name.equalsIgnoreCase("custom");
	}

	public static List<String> list() {
		if (!Files.isDirectory(dir())) return List.of();
		try (Stream<Path> files = Files.list(dir())) {
			return files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
					.map(n -> n.substring(0, n.length() - 5)).filter(PresetFiles::validName)
					.sorted(String.CASE_INSENSITIVE_ORDER).limit(200).toList();
		} catch (IOException e) {
			SuperSettings.LOGGER.error("Presets konnten nicht gelesen werden", e);
			return List.of();
		}
	}

	public static boolean save(String name, Map<String, Integer> changed) {
		if (!validName(name)) return false;
		try {
			Files.createDirectories(dir());
			// Erst daneben schreiben, dann umbenennen: ein Absturz hinterlässt nie eine halbe Datei.
			Path tmp = dir().resolve(name + ".tmp");
			Files.writeString(tmp, toJson(name, changed));
			Files.move(tmp, dir().resolve(name + ".json"), StandardCopyOption.REPLACE_EXISTING);
			return true;
		} catch (IOException e) {
			SuperSettings.LOGGER.error("Preset \"{}\" konnte nicht gespeichert werden", name, e);
			return false;
		}
	}

	/** Ein Preset, das jemand weitergegeben hat. Der Name ist immer gültig. */
	public record Shared(String name, Map<String, Integer> values) {
	}

	/**
	 * Importieren aus der Zwischenablage oder aus einer Datei; {@code null}, wenn der Text kein Preset ist.
	 *
	 * @param fallback Name, falls im Text kein brauchbarer steht
	 */
	public static @Nullable Shared read(String json, String fallback) {
		if (json.length() > MAX_FILE) return null;
		try {
			Map<String, Integer> values = fromJson(json);
			JsonElement name = JsonParser.parseString(json).getAsJsonObject().get("name");
			String wanted = name != null && name.isJsonPrimitive() ? toName(name.getAsString()) : "";
			if (wanted.isEmpty()) wanted = toName(fallback);
			return new Shared(wanted.isEmpty() ? "Import" : wanted, values);
		} catch (RuntimeException e) {
			SuperSettings.LOGGER.info("Kein importierbares Preset: {}", e.toString());
			return null;
		}
	}

	/** @see #read */
	public static @Nullable Shared read(Path file) {
		try {
			if (!Files.isRegularFile(file) || Files.size(file) > MAX_FILE) return null;
			return read(Files.readString(file), file.getFileName().toString().replaceFirst("\\.json$", ""));
		} catch (IOException e) {
			SuperSettings.LOGGER.info("Datei nicht lesbar: {}", e.toString());
			return null;
		}
	}

	/** Macht aus einem beliebigen Text einen gültigen Namen, notfalls einen leeren. */
	private static String toName(String text) {
		String s = text.replaceAll("[^\\p{L}\\p{N} _-]", "").strip();
		if (s.length() > MAX_NAME) s = s.substring(0, MAX_NAME).strip();
		return validName(s) ? s : validName("My " + s) ? "My " + s : "";
	}

	/** Abweichungen vom Standard oder {@code null}, wenn es das Preset nicht gibt oder die Datei kaputt ist. */
	public static @Nullable Map<String, Integer> load(String name) {
		if (!validName(name)) return null;
		Path file = dir().resolve(name + ".json");
		try {
			if (!Files.isRegularFile(file) || Files.size(file) > MAX_FILE) return null;
			return fromJson(Files.readString(file));
		} catch (IOException | RuntimeException e) {
			SuperSettings.LOGGER.warn("Preset \"{}\" ist nicht lesbar: {}", name, e.toString());
			return null;
		}
	}

	public static boolean delete(String name) {
		if (!validName(name)) return false;
		try {
			return Files.deleteIfExists(dir().resolve(name + ".json"));
		} catch (IOException e) {
			SuperSettings.LOGGER.error("Preset \"{}\" konnte nicht gelöscht werden", name, e);
			return false;
		}
	}

	public static String toJson(String name, Map<String, Integer> changed) {
		JsonObject settings = new JsonObject();
		for (Map.Entry<String, Integer> e : new TreeMap<>(changed).entrySet()) {
			Setting s = Settings.get(e.getKey());
			if (s == null || s.experimental()) continue;
			switch (s.type) {
				case BOOL -> settings.addProperty(s.id, e.getValue() != 0);
				case INT -> settings.addProperty(s.id, s.clamp(e.getValue()));
				case CHOICE -> settings.addProperty(s.id, s.format(e.getValue()));
			}
		}
		JsonObject root = new JsonObject();
		root.addProperty("format", FORMAT);
		root.addProperty("name", name);
		root.add("settings", settings);
		return GSON.toJson(root);
	}

	/** Unbekannte Einstellungen (andere Mod-Version, fehlende Mods) und ungültige Werte werden übergangen. */
	public static Map<String, Integer> fromJson(String json) {
		JsonElement root = JsonParser.parseString(json);
		if (!root.isJsonObject() || !root.getAsJsonObject().has("format") || !root.getAsJsonObject().has("settings")) {
			throw new JsonParseException("Datei ist kein SuperSettings-Preset");
		}
		if (root.getAsJsonObject().get("format").getAsInt() > FORMAT) {
			throw new JsonParseException("Preset stammt aus einer neueren Version");
		}
		Map<String, Integer> out = new TreeMap<>();
		for (Map.Entry<String, JsonElement> e : root.getAsJsonObject().getAsJsonObject("settings").entrySet()) {
			Setting s = Settings.get(e.getKey());
			if (s == null || s.experimental() || !e.getValue().isJsonPrimitive()) continue;
			Integer v = s.parse(e.getValue().getAsString());
			if (v != null && v != s.def) out.put(s.id, v);
		}
		return out;
	}
}
