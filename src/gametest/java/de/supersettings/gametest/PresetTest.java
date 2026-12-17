package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.check;
import static de.supersettings.gametest.TestUtil.get;
import static de.supersettings.gametest.TestUtil.set;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.supersettings.Category;
import de.supersettings.Preset;
import de.supersettings.PresetFiles;
import de.supersettings.Setting;
import de.supersettings.Settings;
import de.supersettings.SettingsManager;
import de.supersettings.SettingsState;
import de.supersettings.SuperSettings;
import de.supersettings.net.JoinCheck;
import de.supersettings.net.Payloads;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.permissions.LevelBasedPermissionSet;

/** Presets, Speichern in der Welt, Befehle und Rechte, Netzwerk-Format, Vollständigkeit von Texten und Mob-Liste. */
public class PresetTest {
	private static final String NAME = "GameTest Preset_1";

	@GameTest(maxTicks = 200, environment = "supersettings:presets")
	public void presets(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		MinecraftServer server = level.getServer();
		TestUtil.resetAll();
		ServerPlayer p = MockPlayers.joinFresh(level, "Guest", TestUtil.center(h.absolutePos(new BlockPos(1, 2, 1))));
		h.startSequence().thenIdle(5).thenExecute(() -> {
			builtIn();
			files();
			worldSave();
			commands(server, p);
			network();
			joinMessage();
			texts();
			naturalMobs(server);
			TestUtil.resetAll();
			MockPlayers.leaveAll(level);
		}).thenSucceed();
	}

	private static void builtIn() {
		for (Preset preset : Preset.values()) {
			check(SettingsManager.applyPreset(preset.id), preset.id + " nicht gefunden");
			check(Preset.match(SettingsManager.values().changed()) == preset, preset.id + " wird nicht erkannt");
		}
		// Die Modi nutzen Loot und Kampf, aber nie etwas Experimentelles oder die Weltgenerierung
		SettingsManager.applyPreset("super_easy");
		check(get("ore_drops") == 200 && get("mob_drops") == 200 && get("item_durability") == 300 && get("attack_cooldown") == 0, "Super Easy");
		SettingsManager.applyPreset("super_hard");
		check(get("ore_drops") == 50 && get("mob_drops") == 50 && get("item_durability") == 50 && get("attack_cooldown") == 1, "Super Hard");
		for (Preset preset : Preset.values()) for (String id : preset.changes().keySet()) {
			check(!Settings.require(id).experimental() && Settings.require(id).category != Category.GENERATION, preset.id + " ändert " + id);
		}
		// Eine Änderung -> Custom, zurück -> wieder das Preset
		SettingsManager.applyPreset("hard");
		int before = get("max_hearts");
		set("max_hearts", 17);
		check(Preset.match(SettingsManager.values().changed()) == null, "Geändertes Preset ist nicht \"Custom\"");
		set("max_hearts", before);
		check(Preset.match(SettingsManager.values().changed()) == Preset.HARD, "Zurückgestellt ist nicht wieder \"Hard\"");
		// "Normal" räumt alles auf, auch einzelne Mobs
		set("mob.bat", 0);
		SettingsManager.applyPreset("normal");
		check(Preset.match(SettingsManager.values().changed()) == Preset.NORMAL, "Normal lässt übrig: " + SettingsManager.values().changed());
		// Experimentelles gehört zur Welt: kein Preset ändert oder speichert es
		set("chest_rows", 5);
		SettingsManager.applyPreset("hard");
		check(get("chest_rows") == 5 && Preset.match(SettingsManager.values().changed()) == Preset.HARD, "Preset hat die Kistengröße geändert");
		check(!PresetFiles.toJson("x", SettingsManager.values().changed()).contains("chest_rows"), "Kistengröße steht im Preset");
		TestUtil.resetAll();
		check(get("chest_rows") == 3, "Alles zurücksetzen lässt Experimentelles stehen");
		check(!SettingsManager.applyPreset("gibt-es-nicht"), "Unbekanntes Preset wurde angewendet");
	}

	private static void files() {
		SettingsManager.applyPreset("chaos");
		set("mob.zombie", 50);
		set("keep_inventory", true);
		Map<String, Integer> saved = Map.copyOf(SettingsManager.values().changed());
		check(PresetFiles.save(NAME, saved), "Speichern ging nicht");
		check(PresetFiles.list().contains(NAME), "Preset fehlt in der Liste");
		TestUtil.resetAll();
		check(SettingsManager.applyPreset(NAME), "Laden ging nicht");
		check(SettingsManager.values().changed().equals(saved), "Geladen ist nicht gleich gespeichert:\n" + SettingsManager.values().changed() + "\n" + saved);
		check(PresetFiles.delete(NAME) && !PresetFiles.list().contains(NAME), "Löschen ging nicht");

		for (String bad : new String[]{"", " a", "a ", "../x", "a/b", "a.b", "CON", "hard", "Super Hard", "x".repeat(33)}) {
			check(!PresetFiles.validName(bad), "Name \"" + bad + "\" dürfte nicht erlaubt sein");
		}
		// Weitergeben: was exportiert wurde, kommt genauso wieder an; der Name ist immer brauchbar
		PresetFiles.Shared shared = PresetFiles.read(PresetFiles.toJson(NAME, saved), "");
		check(shared != null && shared.name().equals(NAME) && shared.values().equals(saved), "Export/Import verändert das Preset: " + shared);
		String rest = "\",\"settings\":{\"max_hearts\":20}}";
		check(PresetFiles.read("{\"format\":1,\"name\":\"../../evil/Name!" + rest, "").name().equals("evilName"), "Name wird nicht bereinigt");
		check(PresetFiles.read("{\"format\":1,\"name\":\"hard" + rest, "").name().equals("My hard"), "Name eines Modus");
		check(PresetFiles.read("{\"format\":1,\"name\":\"" + "a".repeat(80) + rest, "").name().length() == PresetFiles.MAX_NAME, "Zu langer Name");
		check(PresetFiles.read("{\"format\":1,\"name\":\"///" + rest, "my file").name().equals("my file"), "Dateiname als Ersatz");
		check(PresetFiles.read("{\"format\":1,\"settings\":{}}", "").name().equals("Import"), "Preset ohne Namen");
		for (String no : new String[]{"", "hallo", "{}", "[1]", "{\"format\":1,\"settings\":3}", "{\"format\":99,\"settings\":{}}", "{\"format\":\"x\",\"settings\":{}}"}) {
			check(PresetFiles.read(no, "x") == null, "Kein Preset, aber angenommen: " + no);
		}

		// Fremde oder kaputte Inhalte schaden nicht
		Map<String, Integer> v = PresetFiles.fromJson("{\"format\":1,\"settings\":{\"max_hearts\":20,\"unknown\":3,\"weather\":\"frogs\",\"xp_multiplier\":[1]}}");
		check(Map.of("max_hearts", 20).equals(v), "Ungültige Werte wurden übernommen: " + v);
		try {
			Files.createDirectories(PresetFiles.dir());
			Files.writeString(PresetFiles.dir().resolve("broken.json"), "{ das ist kein json");
			check(PresetFiles.load("broken") == null, "Kaputte Datei wurde geladen");
			Files.delete(PresetFiles.dir().resolve("broken.json"));
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	/** So, wie Minecraft die Welt speichert und lädt. */
	private static void worldSave() {
		SettingsState a = new SettingsState();
		a.values.put("max_hearts", 17);
		a.values.put("mob.andere_mod.drache", 300); // Mod fehlt gerade: muss trotzdem erhalten bleiben
		a.clockControlled = true;
		Tag tag = SettingsState.CODEC.encodeStart(NbtOps.INSTANCE, a).getOrThrow();
		SettingsState b = SettingsState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
		check(b.values.equals(a.values) && b.clockControlled && !b.weatherControlled, "Speichern/Laden: " + b.values);
	}

	private static void commands(MinecraftServer server, ServerPlayer guest) {
		TestUtil.resetAll();
		var console = server.createCommandSourceStack();
		server.getCommands().performPrefixedCommand(console, "supersettings set max_hearts 12");
		check(get("max_hearts") == 12, "Befehl set");
		server.getCommands().performPrefixedCommand(console, "supersettings set max_hearts 5000");
		check(get("max_hearts") == 12, "Zu großer Wert wurde angenommen");
		server.getCommands().performPrefixedCommand(console, "supersettings set weather rain");
		check(get("weather") == 2, "Befehl set mit Auswahl");
		server.getCommands().performPrefixedCommand(console, "supersettings set mob.creeper 0");
		check(get("mob.creeper") == 0, "Befehl set für einen Mob");
		// Experimentelles nur mit Bestätigung; danach frei verstellbar und jederzeit wieder ausschaltbar
		server.getCommands().performPrefixedCommand(console, "supersettings set chest_rows 6");
		check(get("chest_rows") == 3, "Experimentelles ohne Bestätigung eingeschaltet");
		server.getCommands().performPrefixedCommand(console, "supersettings set chest_rows 6 confirm");
		check(get("chest_rows") == 6, "Bestätigung wirkt nicht");
		server.getCommands().performPrefixedCommand(console, "supersettings set chest_rows 3");
		check(get("chest_rows") == 3, "Zurück auf Standard braucht eine Bestätigung");
		server.getCommands().performPrefixedCommand(console, "supersettings preset super_easy");
		check(Preset.match(SettingsManager.values().changed()) == Preset.SUPER_EASY, "Befehl preset");

		// Gäste dürfen nicht ändern, OPs schon
		check(!SettingsManager.canEdit(guest), "Gast darf ändern");
		server.getCommands().performPrefixedCommand(guest.createCommandSourceStack(), "supersettings reset");
		check(Preset.match(SettingsManager.values().changed()) == Preset.SUPER_EASY, "Gast konnte zurücksetzen");
		server.getPlayerList().op(guest.nameAndId(), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		check(SettingsManager.canEdit(guest), "OP darf nicht ändern");
		server.getCommands().performPrefixedCommand(guest.createCommandSourceStack(), "supersettings reset");
		check(get("max_hearts") == 10, "OP konnte nicht zurücksetzen");
		server.getPlayerList().deop(guest.nameAndId());
	}

	/** Die Begrüßung muss für immer gleich aufgebaut bleiben, sonst erkennen sich verschiedene Versionen nicht. */
	private static void network() {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		Payloads.Hello.CODEC.encode(buf, new Payloads.Hello(7, "1.2"));
		byte[] bytes = new byte[buf.readableBytes()];
		buf.readBytes(bytes);
		check(Arrays.equals(bytes, new byte[]{7, 3, '1', '.', '2'}), "Das Hello-Paket hat sich geändert: " + Arrays.toString(bytes));
		check(Payloads.Hello.TYPE.id().toString().equals("supersettings:hello"), "Name des Hello-Pakets hat sich geändert!");
		check(Payloads.Sync.TYPE.id().getPath().endsWith("_v" + Payloads.PROTOCOL), "Sync trägt keine Protokollnummer");
	}

	/** Die Meldung beim Beitritt muss ohne Sprachdateien der Mod lesbar sein und sagen, was zu tun ist. */
	private static void joinMessage() {
		for (boolean other : new boolean[]{false, true}) {
			for (String lang : new String[]{"de_de", "en_us", ""}) {
				Component c = JoinCheck.message(other, lang);
				String text = c.getString();
				check(text.contains("SuperSettings " + SuperSettings.version()) && text.contains("Download: GitHub, CurseForge o") && text.contains(" Modrinth"), "Beitritts-Meldung: " + text);
				check(text.contains("Dieser Server") == lang.equals("de_de"), "Falsche Sprache für " + lang + ": " + text);
				check(literal(c), "Meldung braucht Sprachdateien");
			}
		}
	}

	private static boolean literal(Component c) {
		return !(c.getContents() instanceof TranslatableContents) && c.getSiblings().stream().allMatch(PresetTest::literal);
	}

	/** Jede Einstellung hat Name und Erklärung auf Englisch und Deutsch. */
	private static void texts() {
		for (String lang : new String[]{"en_us", "de_de"}) {
			JsonObject json;
			try (var in = new InputStreamReader(PresetTest.class.getResourceAsStream("/assets/supersettings/lang/" + lang + ".json"), StandardCharsets.UTF_8)) {
				json = JsonParser.parseReader(in).getAsJsonObject();
			} catch (IOException e) {
				throw new AssertionError(e);
			}
			Set<String> missing = new TreeSet<>();
			for (Setting s : Settings.all()) {
				if (s.mob == null) need(json, s.name(), missing);
				need(json, s.description(), missing);
				if (s.type != Setting.Type.INT) for (int v = s.min; v <= s.max; v++) need(json, s.valueText(v), missing);
				if (!json.has("supersettings.group." + s.group)) missing.add("group." + s.group);
			}
			for (Category c : Category.values()) need(json, c.text(), missing);
			for (Preset p : Preset.values()) {
				need(json, p.text(), missing);
				if (!json.has("supersettings.preset." + p.id + ".tip")) missing.add("preset." + p.id + ".tip");
			}
			check(missing.isEmpty(), lang + ": es fehlen " + missing);
		}
	}

	private static void need(JsonObject json, Component c, Set<String> missing) {
		if (c.getContents() instanceof TranslatableContents t && !json.has(t.getKey())) missing.add(t.getKey());
	}

	/** Alle Mobs aus den Biom- und Struktur-Daten dieser Minecraft-Version müssen einen Regler haben – und umgekehrt. */
	private static void naturalMobs(MinecraftServer server) {
		Set<String> inData = new TreeSet<>();
		for (String folder : new String[]{"worldgen/biome", "worldgen/structure"}) {
			for (Map.Entry<Identifier, Resource> e : server.getResourceManager().listResources(folder, id -> id.getNamespace().equals("minecraft")).entrySet()) {
				try (var in = e.getValue().open()) {
					collect(JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)), inData);
				} catch (IOException ex) {
					throw new AssertionError(ex);
				}
			}
		}
		check(inData.size() > 40, "Biom-Daten nicht gelesen: " + inData);
		inData.add("phantom"); // eigener Spawn-Code
		Set<String> configured = new TreeSet<>();
		for (Setting s : Settings.all()) if (s.mob != null) configured.add(BuiltInRegistries.ENTITY_TYPE.getKey(s.mob).getPath());
		Set<String> missing = new TreeSet<>(inData), extra = new TreeSet<>(configured);
		missing.removeAll(configured);
		extra.removeAll(inData);
		check(missing.isEmpty() && extra.isEmpty(), "Mob-Liste passt nicht. Ohne Regler: " + missing + ", Regler ohne Biom-Daten: " + extra);
	}

	/** Einträge wie {"type": "minecraft:cow", "weight": 8, ...}. */
	private static void collect(JsonElement e, Set<String> out) {
		if (e.isJsonArray()) {
			e.getAsJsonArray().forEach(x -> collect(x, out));
		} else if (e.isJsonObject()) {
			JsonObject o = e.getAsJsonObject();
			if (o.has("weight") && o.has("type") && o.get("type").isJsonPrimitive()) {
				Identifier id = Identifier.parse(o.get("type").getAsString());
				if (BuiltInRegistries.ENTITY_TYPE.containsKey(id)) out.add(id.getPath());
			}
			o.entrySet().forEach(x -> collect(x.getValue(), out));
		}
	}
}
