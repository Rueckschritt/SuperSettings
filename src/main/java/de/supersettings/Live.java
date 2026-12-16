package de.supersettings;

import java.util.Arrays;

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

	private static final Live VANILLA = new Live(null);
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

	private Live(@Nullable Values v) {
		Arrays.fill(caps, -1);
		mobPercent.defaultReturnValue(100);
		int max = 100;
		if (v != null) {
			for (MobCategory c : Settings.MOB_CATEGORIES) {
				Setting cap = Settings.require(Settings.capId(c));
				if (v.get(cap) != cap.def) caps[c.ordinal()] = v.get(cap);
				chunkLimits[c.ordinal()] = v.get(Settings.require(Settings.chunkId(c)));
			}
			for (Setting s : Settings.all()) {
				if (s.mob == null || v.get(s) == 100) continue;
				mobPercent.put(s.mob, v.get(s));
				max = Math.max(max, v.get(s));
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
	}

	private static int read(@Nullable Values v, String id, int vanilla) {
		return v == null ? vanilla : v.get(Settings.require(id));
	}

	public static Live get() {
		return current;
	}

	static void set(@Nullable Values values) {
		current = values == null ? VANILLA : new Live(values);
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

	public int mobPercent(EntityType<?> type) {
		return mobPercent.getInt(type);
	}
}
