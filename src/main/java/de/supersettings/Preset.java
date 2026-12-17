package de.supersettings;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;

/**
 * Die fertigen Schwierigkeits-Modi. Was hier nicht steht, ist Vanilla-Standard. "block_drops" fehlt absichtlich:
 * es gilt auch für selbst gesetzte Blöcke, man könnte Diamantblöcke vermehren oder beim Umbauen verlieren.
 */
public enum Preset {
	SUPER_EASY("difficulty", "easy", "cap_monster", 30, "monster_health", 50, "monster_damage", 50, "monster_speed", 80,
			"creeper_explosions", "no_block_damage", "enderman_pickup", false,
			"keep_inventory", true, "max_hearts", 20, "hunger_speed", 50, "regeneration_speed", 300, "respawn_protection", 10,
			"xp_multiplier", 200, "fall_damage", false, "night_minutes", 5,
			"ore_drops", 200, "mob_drops", 200, "item_durability", 300, "attack_cooldown", false, "player_damage", 150),
	EASY("difficulty", "easy", "cap_monster", 50, "monster_health", 80, "monster_damage", 80,
			"creeper_explosions", "no_block_damage",
			"keep_inventory", true, "max_hearts", 15, "hunger_speed", 80, "regeneration_speed", 150, "respawn_protection", 5,
			"xp_multiplier", 150, "ore_drops", 150, "mob_drops", 150, "item_durability", 150, "player_damage", 120),
	NORMAL,
	HARD("difficulty", "hard", "cap_monster", 90, "monster_health", 130, "monster_damage", 130, "monster_speed", 110,
			"hunger_speed", 120, "regeneration_speed", 80, "ore_drops", 75, "mob_drops", 75),
	SUPER_HARD("difficulty", "hard", "cap_monster", 140, "monster_health", 200, "monster_damage", 200, "monster_speed", 120,
			"max_hearts", 8, "hunger_speed", 150, "regeneration_speed", 50, "day_minutes", 8, "night_minutes", 14,
			"ore_drops", 50, "mob_drops", 50, "item_durability", 50),
	CHAOS("difficulty", "hard", "cap_monster", 200, "monsters_spawn_by_day", true, "monster_health", 150, "monster_damage", 150,
			"monster_speed", 160, "mob.creeper", 300, "mob.witch", 300, "mob.phantom", 300, "cap_creature", 30,
			"max_hearts", 15, "hunger_speed", 200, "regeneration_speed", 300, "xp_multiplier", 300,
			"day_minutes", 3, "night_minutes", 5, "weather", "thunder", "random_tick_speed", 30,
			"ore_drops", 500, "mob_drops", 1000, "bonus_drop_chance", 25, "item_durability", 20, "attack_cooldown", false, "player_damage", 300);

	public final String id = name().toLowerCase(Locale.ROOT);
	private final Object[] spec;
	private @Nullable Map<String, Integer> values;

	Preset(Object... spec) {
		this.spec = spec;
	}

	public Component text() {
		return SuperSettings.t("preset." + id);
	}

	/** Abweichungen vom Standard. */
	public synchronized Map<String, Integer> changes() {
		if (values == null) {
			Map<String, Integer> out = new TreeMap<>();
			for (int i = 0; i < spec.length; i += 2) {
				Setting s = Settings.require((String) spec[i]);
				Integer v = s.parse(spec[i + 1].toString());
				if (v == null) throw new IllegalStateException("Preset " + id + ": ungültiger Wert für " + s.id);
				out.put(s.id, v);
			}
			values = out;
		}
		return values;
	}

	public static @Nullable Preset byId(String id) {
		for (Preset p : values()) if (p.id.equalsIgnoreCase(id)) return p;
		return null;
	}

	/**
	 * Welches Preset entspricht diesen Abweichungen? {@code null} = Custom. Die Vanilla-Schwierigkeit
	 * und experimentelle Werte zählen nicht mit: eine frische Welt auf "Einfach" ist trotzdem "Normal (Vanilla)", und in
	 * Hardcore-Welten lässt sie sich gar nicht ändern.
	 */
	public static @Nullable Preset match(Map<String, Integer> changed) {
		for (Preset p : values()) {
			if (comparable(changed).equals(comparable(p.changes()))) return p;
		}
		return null;
	}

	private static Map<String, Integer> comparable(Map<String, Integer> values) {
		Map<String, Integer> out = new TreeMap<>(values);
		out.keySet().removeIf(id -> id.equals("difficulty") || Settings.get(id) instanceof Setting s && s.experimental());
		return out;
	}
}
