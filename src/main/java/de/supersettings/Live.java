package de.supersettings;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

import org.jspecify.annotations.Nullable;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Unveränderliche Momentaufnahme der aktiven Werte für die Mixins: schnell zu lesen und
 * auch von den Threads der Weltgenerierung aus sicher. Ohne laufenden Server gilt Vanilla.
 */
public final class Live {
	public enum Creeper {
		NORMAL, NO_BLOCK_DAMAGE, OFF
	}

	/** So große Stapel bleiben beim Speichern und Laden immer erhalten, egal was eingestellt ist. */
	public static final int STORABLE_STACK = 9999;
	private static final int VANILLA_STACK = 64, VANILLA_SMALL_STACK = 16;

	private static final Live VANILLA = new Live(null, false);
	private static volatile Live current = VANILLA;

	/** -1 = nicht verändert. */
	private final int[] caps = new int[MobCategory.values().length];
	private final int[] chunkLimits = new int[MobCategory.values().length];
	private final Reference2IntOpenHashMap<EntityType<?>> mobPercent = new Reference2IntOpenHashMap<>();
	public final int maxMobPercent;
	public final int monsterHealth, monsterDamage, monsterSpeed, maxHearts, hunger, regeneration, xp, respawnProtection;
	public final int dayMinutes, nightMinutes, weather;
	public final boolean daySpawns, endermanPickup;
	public final Creeper creeper;

	public final int blockDrops, oreDrops, mobDrops, bonusDrops, durability, playerDamage;
	public final boolean unbreakable, attackCooldown;
	public final int stack, smallStack, chestRows, shulkerRows, enderRows;
	public final int oreFrequency;
	public final boolean oresChanged, oreVeins;
	private final Map<String, Integer> ores = new HashMap<>();
	/** Namen der abgeschalteten Strukturen, siehe Generation.STRUCTURES. */
	public final Set<String> structuresOff = new HashSet<>();
	/** Es kann Stapel geben, die größer sind als gerade erlaubt: nie kürzen. */
	public final boolean keepBigStacks;

	private Live(@Nullable ToIntFunction<Setting> v, boolean keepBigStacks) {
		Arrays.fill(caps, -1);
		mobPercent.defaultReturnValue(100);
		int max = 100;
		if (v != null) {
			for (MobCategory c : Settings.MOB_CATEGORIES) {
				Setting cap = Settings.require(Settings.capId(c));
				if (v.applyAsInt(cap) != cap.def) caps[c.ordinal()] = v.applyAsInt(cap);
				chunkLimits[c.ordinal()] = v.applyAsInt(Settings.require(Settings.chunkId(c)));
			}
			for (Setting s : Settings.all()) {
				if (s.mob == null || v.applyAsInt(s) == 100) continue;
				mobPercent.put(s.mob, v.applyAsInt(s));
				max = Math.max(max, v.applyAsInt(s));
			}
			for (Setting s : Settings.all()) {
				if (s.group.equals(Settings.STRUCTURES) && v.applyAsInt(s) == 0) structuresOff.add(s.id.substring("structure_".length()));
			}
			for (String ore : Settings.ORES) {
				int percent = v.applyAsInt(Settings.require("ore_" + ore));
				if (percent != 100) ores.put(ore, percent);
			}
		}
		maxMobPercent = max;
		monsterHealth = read(v, "monster_health", 100);
		monsterDamage = read(v, "monster_damage", 100);
		monsterSpeed = read(v, "monster_speed", 100);
		maxHearts = read(v, "max_hearts", 10);
		hunger = read(v, "hunger_speed", 100);
		regeneration = read(v, "regeneration_speed", 100);
		xp = read(v, "xp_multiplier", 100);
		respawnProtection = read(v, "respawn_protection", 0);
		dayMinutes = read(v, "day_minutes", 10);
		nightMinutes = read(v, "night_minutes", 10);
		weather = read(v, "weather", 0);
		daySpawns = read(v, "monsters_spawn_by_day", 0) != 0;
		endermanPickup = read(v, "enderman_pickup", 1) != 0;
		creeper = Creeper.values()[read(v, "creeper_explosions", 0)];
		blockDrops = read(v, "block_drops", 100);
		oreDrops = read(v, "ore_drops", 100);
		mobDrops = read(v, "mob_drops", 100);
		bonusDrops = read(v, "bonus_drop_chance", 0);
		durability = read(v, "item_durability", 100);
		unbreakable = read(v, "unbreakable_items", 0) != 0;
		attackCooldown = read(v, "attack_cooldown", 1) != 0;
		playerDamage = read(v, "player_damage", 100);
		stack = read(v, "big_stacks", 0) != 0 ? read(v, "big_stack_size", 200) : read(v, "stack_size", VANILLA_STACK);
		smallStack = read(v, "stack_size_16", VANILLA_SMALL_STACK);
		chestRows = read(v, "chest_rows", 3);
		shulkerRows = read(v, "shulker_rows", 3);
		enderRows = read(v, "ender_chest_rows", 3);
		oreFrequency = read(v, "ore_frequency", 100);
		oresChanged = oreFrequency != 100 || !ores.isEmpty();
		oreVeins = read(v, "ore_veins", 1) != 0;
		this.keepBigStacks = keepBigStacks || stacksChanged();
	}

	private static int read(@Nullable ToIntFunction<Setting> v, String id, int vanilla) {
		return v == null ? vanilla : v.applyAsInt(Settings.require(id));
	}

	public static Live get() {
		return current;
	}

	static void set(@Nullable Values values, boolean keepBigStacks) {
		current = values == null ? VANILLA : new Live(values::get, keepBigStacks);
	}

	/**
	 * Client auf einem fremden Server: Stapelgröße und Angriffspause müssen auf beiden Seiten gleich sein.
	 * {@code null} = Verbindung beendet.
	 */
	public static void setRemote(@Nullable Map<String, Integer> changed) {
		current = changed == null ? VANILLA : new Live(s -> changed.getOrDefault(s.id, s.def), true);
	}

	public boolean stacksChanged() {
		return stack != VANILLA_STACK || smallStack != VANILLA_SMALL_STACK;
	}

	/** Stapelgröße zu einem Vanilla-Wert. Nur 64er- und 16er-Items ändern sich, Werkzeuge usw. bleiben einzeln. */
	public int stackSize(int vanilla) {
		return vanilla == VANILLA_STACK ? stack : vanilla == VANILLA_SMALL_STACK ? smallStack : vanilla;
	}

	/** Obergrenze eines Platzes, der in Vanilla jeden Stapel aufnimmt. */
	public int slotLimit(int vanilla) {
		return Math.max(vanilla, stack);
	}

	/** Spawn-Cap dieser Kategorie; {@code vanilla}, wenn nicht verändert. */
	public int cap(MobCategory c, int vanilla) {
		int v = caps[c.ordinal()];
		return v < 0 ? vanilla : v;
	}

	/** Höchstzahl pro Chunk, 0 = kein Limit. */
	public int chunkLimit(MobCategory c) {
		return chunkLimits[c.ordinal()];
	}

	/** Häufigkeit dieses einen Erzes in Prozent. */
	public int ore(String name) {
		return ores.getOrDefault(name, 100);
	}

	public int mobPercent(EntityType<?> type) {
		return mobPercent.getInt(type);
	}
}
