package de.supersettings;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import de.supersettings.Setting.Type;
import de.supersettings.Setting.Unit;
import de.supersettings.compat.CompatGeneration;
import de.supersettings.logic.Generation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Liste aller Einstellungen. Sie entsteht beim ersten Zugriff (nicht schon beim
 * Laden der Mod), damit auch Mobs aus anderen Mods dabei sind.
 */
public final class Settings {
	private Settings() {
	}

	/** Kategorien mit Spawn-Cap (alle außer MISC). */
	public static final List<MobCategory> MOB_CATEGORIES = Stream.of(MobCategory.values())
			.filter(c -> c != MobCategory.MISC).toList();

	/**
	 * Vanilla-Mobs, die von selbst spawnen. Andere (Wither, Silberfischchen, Schwebekern …) entstehen nur
	 * durch Spawner, Strukturen oder Rituale; ein Regler hätte dort keine Wirkung und fehlt deshalb.
	 * Ein GameTest vergleicht die Liste mit den Biom-Daten der jeweiligen Minecraft-Version.
	 */
	public static final Set<String> NATURAL = Set.of("bat",
			"armadillo", "camel", "cat", "chicken", "cow", "donkey", "fox", "frog", "goat", "horse", "llama", "mooshroom", "ocelot",
			"panda", "parrot", "pig", "polar_bear", "rabbit", "sheep", "strider", "turtle", "wolf",
			"blaze", "bogged", "cave_spider", "creeper", "drowned", "enderman", "frostbite", "ghast", "guardian", "hoglin", "husk",
			"magma_cube", "parched", "phantom", "piglin", "pillager", "skeleton", "slime", "spider", "stray", "sulfur_cube", "witch",
			"wither_skeleton", "zombie", "zombie_horse", "zombie_villager", "zombified_piglin",
			"glow_squid", "cod", "pufferfish", "salmon", "tropical_fish", "dolphin", "nautilus", "squid", "axolotl");

	/** Gruppe mit den Einstellungen, vor denen gewarnt wird, siehe {@link Setting#experimental}. */
	public static final String EXPERIMENTAL = "experimental";

	/** Gruppe mit den Schaltern "structure_<name>". */
	public static final String STRUCTURES = "structures";

	/** Größte Stapelgröße, die sich einstellen lässt. */
	public static final int MAX_STACK = 999;

	/** Erze mit eigenem Regler "ore_<name>". */
	public static final List<String> ORES = List.of("coal", "copper", "iron", "gold", "redstone", "lapis", "diamond", "emerald", "quartz", "ancient_debris");

	private static @Nullable Map<String, Setting> all;

	public static synchronized Map<String, Setting> map() {
		if (all == null) all = Collections.unmodifiableMap(build());
		return all;
	}

	public static Collection<Setting> all() {
		return map().values();
	}

	public static @Nullable Setting get(String id) {
		return map().get(id);
	}

	/** Für feste IDs aus dem eigenen Code. */
	public static Setting require(String id) {
		Setting s = get(id);
		if (s == null) throw new IllegalArgumentException("Unbekannte Einstellung: " + id);
		return s;
	}

	public static String capId(MobCategory c) {
		return "cap_" + c.getName();
	}

	public static String chunkId(MobCategory c) {
		return "chunk_limit_" + c.getName();
	}

	public static String mobId(EntityType<?> type) {
		Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
		String path = id.getPath().replace('/', '.');
		return id.getNamespace().equals("minecraft") ? "mob." + path : "mob." + id.getNamespace() + "." + path;
	}

	// ---- Aufbau der Liste ----

	private static Map<String, Setting> build() {
		Builder b = new Builder();

		b.at(Category.MONSTERS, "general");
		b.choice("difficulty", 2, VanillaBinding.DIFFICULTY, "peaceful", "easy", "normal", "hard");
		b.bool("spawn_mobs", true, VanillaBinding.bool(GameRules.SPAWN_MOBS));
		b.bool("spawn_monsters", true, VanillaBinding.bool(GameRules.SPAWN_MONSTERS));
		b.bool("monsters_spawn_by_day", false, null);
		b.number("monster_health", Unit.PERCENT, 10, 500, 10, 100, null);
		b.number("monster_damage", Unit.PERCENT, 0, 1000, 10, 100, null);
		b.number("monster_speed", Unit.PERCENT, 50, 300, 10, 100, null);
		b.choice("creeper_explosions", 0, null, "normal", "no_block_damage", "off");
		b.bool("enderman_pickup", true, null);

		b.at(Category.MONSTERS, "caps");
		for (MobCategory c : MOB_CATEGORIES) {
			b.number(capId(c), Unit.NONE, 0, c == MobCategory.MONSTER ? 500 : 200, 1,
					Math.clamp(c.getMaxInstancesPerChunk(), 0, 200), null);
		}
		b.at(Category.MONSTERS, "chunk_limits");
		for (MobCategory c : MOB_CATEGORIES) b.number(chunkId(c), Unit.NO_LIMIT, 0, 50, 1, 0, null);

		// Einzelne Mobs, nach Art sortiert: erst Monster, dann Tiere, dann alles im Wasser
		List<EntityType<?>> mobs = new ArrayList<>();
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			if (type.getCategory() == MobCategory.MISC) continue;
			Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
			if (!id.getNamespace().equals("minecraft") || NATURAL.contains(id.getPath())) mobs.add(type);
		}
		mobs.sort(Comparator.comparingInt((EntityType<?> t) -> mobGroup(t).ordinal()).thenComparing(Settings::mobId));
		for (EntityType<?> type : mobs) {
			b.at(Category.MONSTERS, mobGroup(type).id);
			b.mob(type);
		}

		b.at(Category.PLAYER, "survival");
		b.bool("keep_inventory", false, VanillaBinding.bool(GameRules.KEEP_INVENTORY));
		b.number("max_hearts", Unit.HEARTS, 1, 100, 1, 10, null);
		b.number("hunger_speed", Unit.PERCENT, 0, 1000, 10, 100, null);
		b.bool("natural_regeneration", true, VanillaBinding.bool(GameRules.NATURAL_HEALTH_REGENERATION));
		b.number("regeneration_speed", Unit.PERCENT, 10, 1000, 10, 100, null);
		b.number("respawn_protection", Unit.SECONDS, 0, 60, 1, 0, null);
		b.number("xp_multiplier", Unit.PERCENT, 0, 1000, 10, 100, null);
		b.at(Category.PLAYER, "damage");
		b.bool("fall_damage", true, VanillaBinding.bool(GameRules.FALL_DAMAGE));
		b.bool("fire_damage", true, VanillaBinding.bool(GameRules.FIRE_DAMAGE));
		b.bool("drowning_damage", true, VanillaBinding.bool(GameRules.DROWNING_DAMAGE));
		b.bool("freeze_damage", true, VanillaBinding.bool(GameRules.FREEZE_DAMAGE));

		b.at(Category.WORLD, "time");
		b.bool("advance_time", true, VanillaBinding.bool(GameRules.ADVANCE_TIME));
		b.number("day_minutes", Unit.MINUTES, 1, 120, 1, 10, null);
		b.number("night_minutes", Unit.MINUTES, 1, 120, 1, 10, null);
		b.at(Category.WORLD, "weather");
		b.choice("weather", 0, null, "normal", "clear", "rain", "thunder");
		b.bool("advance_weather", true, VanillaBinding.bool(GameRules.ADVANCE_WEATHER));
		b.at(Category.WORLD, "blocks");
		b.number("random_tick_speed", Unit.NONE, 0, 500, 1, 3, VanillaBinding.integer(GameRules.RANDOM_TICK_SPEED));
		b.bool("fire_spreads", true, VanillaBinding.nonZero(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER));
		b.bool("mob_griefing", true, VanillaBinding.bool(GameRules.MOB_GRIEFING));

		b.at(Category.LOOT, "drops");
		b.number("block_drops", Unit.PERCENT, 0, 1000, 10, 100, null);
		b.number("ore_drops", Unit.PERCENT, 0, 1000, 10, 100, null);
		b.number("mob_drops", Unit.PERCENT, 0, 1000, 10, 100, null);
		b.number("bonus_drop_chance", Unit.PERCENT, 0, 100, 1, 0, null);
		b.at(Category.LOOT, "durability");
		b.number("item_durability", Unit.PERCENT, 10, 1000, 10, 100, null);
		b.bool("unbreakable_items", false, null);

		b.at(Category.COMBAT, "fighting");
		b.bool("attack_cooldown", true, null);
		b.number("player_damage", Unit.PERCENT, 0, 1000, 10, 100, null);
		b.bool("pvp", true, VanillaBinding.bool(GameRules.PVP));

		b.at(Category.INVENTORY, "stacks");
		b.number("stack_size", Unit.NONE, 8, 99, 1, 64, null);
		b.number("stack_size_16", Unit.NONE, 1, 99, 1, 16, null);
		b.at(Category.INVENTORY, EXPERIMENTAL);
		b.bool("big_stacks", false, null);
		b.number("big_stack_size", Unit.NONE, 100, MAX_STACK, 10, 200, null);
		b.number("chest_rows", Unit.ROWS, 3, 6, 1, 3, null);
		b.number("shulker_rows", Unit.ROWS, 3, 6, 1, 3, null);
		b.number("ender_chest_rows", Unit.ROWS, 3, 6, 1, 3, null);

		b.at(Category.GENERATION, "ores");
		b.number("ore_frequency", Unit.PERCENT, 0, 500, 10, 100, null);
		for (String ore : ORES) b.number("ore_" + ore, Unit.PERCENT, 0, 500, 10, 100, null);
		b.bool("ore_veins", true, null);
		b.at(Category.GENERATION, STRUCTURES);
		for (String structure : Generation.STRUCTURES) {
			if (!structure.equals("abandoned_camp") || CompatGeneration.ABANDONED_CAMPS) b.bool("structure_" + structure, true, null);
		}
		return b.out;
	}

	private enum MobGroup {
		MONSTER("mobs_monster"), ANIMAL("mobs_animal"), WATER("mobs_water");

		final String id;

		MobGroup(String id) {
			this.id = id;
		}
	}

	private static MobGroup mobGroup(EntityType<?> type) {
		return switch (type.getCategory()) {
			case MONSTER -> MobGroup.MONSTER;
			case WATER_CREATURE, WATER_AMBIENT, UNDERGROUND_WATER_CREATURE, AXOLOTLS -> MobGroup.WATER;
			default -> MobGroup.ANIMAL;
		};
	}

	private static final class Builder {
		final Map<String, Setting> out = new LinkedHashMap<>();
		private Category category;
		private String group;

		void at(Category category, String group) {
			this.category = category;
			this.group = group;
		}

		void bool(String id, boolean def, @Nullable VanillaBinding binding) {
			add(new Setting(id, category, group, Type.BOOL, Unit.NONE, 0, 1, 1, def ? 1 : 0, List.of(), binding, null));
		}

		void choice(String id, int def, @Nullable VanillaBinding binding, String... choices) {
			add(new Setting(id, category, group, Type.CHOICE, Unit.NONE, 0, choices.length - 1, 1, def, List.of(choices), binding, null));
		}

		void number(String id, Unit unit, int min, int max, int step, int def, @Nullable VanillaBinding binding) {
			add(new Setting(id, category, group, Type.INT, unit, min, max, step, def, List.of(), binding, null));
		}

		void mob(EntityType<?> type) {
			add(new Setting(mobId(type), category, group, Type.INT, Unit.PERCENT, 0, 500, 10, 100, List.of(), null, type));
		}

		private void add(Setting s) {
			out.putIfAbsent(s.id, s);
		}
	}
}
