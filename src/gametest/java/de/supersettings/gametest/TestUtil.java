package de.supersettings.gametest;

import java.lang.reflect.Field;
import java.util.Map;

import de.supersettings.Setting;
import de.supersettings.Settings;
import de.supersettings.SettingsManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Kleine Helfer für die Server-Tests. Jede Testklasse hat eine eigene Umgebung, weil Einstellungen weltweit gelten. */
final class TestUtil {
	private TestUtil() {
	}

	static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}

	static void set(String id, Object value) {
		Setting s = Settings.require(id);
		Integer v = s.parse(value.toString());
		check(v != null, "Ungültiger Testwert " + value + " für " + id);
		SettingsManager.set(Map.of(id, v));
		check(SettingsManager.values().get(s) == v, id + " wurde nicht übernommen");
	}

	static int get(String id) {
		return SettingsManager.values().get(Settings.require(id));
	}

	static void resetAll() {
		SettingsManager.reset(Settings.all());
	}

	/** Boden und freier Luftraum. */
	static void platform(ServerLevel level, BlockPos o, int radius) {
		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.STONE.defaultBlockState());
				for (int y = 0; y < 4; y++) level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
			}
		}
	}

	static Vec3 center(BlockPos p) {
		return new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
	}

	/** Kurze Unverwundbarkeit nach einem Treffer aufheben (das Feld heißt ab 26.3 anders und liegt in LivingEntity). */
	static void vulnerable(LivingEntity e) {
		try {
			Field f;
			try {
				f = LivingEntity.class.getDeclaredField("damageCooldownTime");
			} catch (NoSuchFieldException older) {
				f = Entity.class.getDeclaredField("invulnerableTime");
			}
			f.setAccessible(true);
			f.setInt(e, 0);
		} catch (ReflectiveOperationException ex) {
			throw new AssertionError(ex);
		}
	}

	static Holder<WorldClock> clock(MinecraftServer s) {
		return s.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(WorldClocks.OVERWORLD);
	}

	static long time(MinecraftServer s) {
		return s.overworld().getOverworldClockTime();
	}

	static void setTime(MinecraftServer s, long t) {
		s.clockManager().setTotalTicks(clock(s), t);
	}
}
