package de.supersettings.logic;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

import de.supersettings.Live;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;

/**
 * Spawn-Häufigkeit einzelner Mobs und Höchstzahl pro Chunk.
 * <p>
 * Häufigkeit: Ist ein Mob auf 300 %, gibt es pro Chunk zwei zusätzliche Spawn-Durchgänge, in denen nur
 * Mobs über 100 % angenommen werden; unter 100 % wird ein Teil der Versuche verworfen. So verändert ein
 * Regler nur genau diesen Mob und nicht nebenbei den Anteil aller anderen.
 */
public final class SpawnControl {
	private SpawnControl() {
	}

	/** Aktueller Durchgang; natürliches Spawnen läuft nur auf dem Server-Thread. */
	private static int pass;

	/** Den Vanilla-Durchgang ausführen und, falls nötig, weitere anhängen. */
	public static void runPasses(Runnable vanilla) {
		int passes = (Live.get().maxMobPercent + 99) / 100;
		try {
			for (pass = 0; pass < passes; pass++) vanilla.run();
		} finally {
			pass = 0;
		}
	}

	/** Darf dieser Mob im aktuellen Durchgang spawnen? */
	public static boolean accept(EntityType<?> type) {
		int percent = Live.get().mobPercent(type) - pass * 100;
		return percent >= 100 || percent > 0 && ThreadLocalRandom.current().nextInt(100) < percent;
	}

	/** Ist im Chunk dieses Mobs noch Platz? */
	public static boolean chunkHasRoom(ServerLevel level, Mob mob) {
		MobCategory category = mob.getType().getCategory();
		int limit = Live.get().chunkLimit(category);
		if (limit <= 0) return true;
		int x = SectionPos.blockToSectionCoord(mob.getBlockX()) << 4, z = SectionPos.blockToSectionCoord(mob.getBlockZ()) << 4;
		AABB chunk = new AABB(x, level.getMinY() - 64, z, x + 16, level.getMaxY() + 65, z + 16);
		return level.getEntitiesOfClass(Mob.class, chunk, m -> m.getType().getCategory() == category
				&& m.getBlockX() >> 4 == x >> 4 && m.getBlockZ() >> 4 == z >> 4).size() < limit;
	}

	/**
	 * Für Mobs mit eigenem Spawn-Code (Phantome, Patrouillen, Dorf-Katzen, Belagerungen) und für Tiere beim
	 * Erzeugen neuer Chunks: gar nicht, einmal oder mehrfach hinzufügen.
	 */
	public static void addScaled(ServerLevelAccessor level, Entity entity, EntitySpawnReason reason, Consumer<Entity> add) {
		int percent = Live.get().mobPercent(entity.getType());
		int count = percent / 100 + (ThreadLocalRandom.current().nextInt(100) < percent % 100 ? 1 : 0);
		if (count == 0) {
			entity.discard();
			return;
		}
		add.accept(entity);
		for (int i = 1; i < count; i++) {
			if (entity.getType().create(level.getLevel(), reason) instanceof Mob copy) {
				copy.snapTo(entity.getX(), entity.getY(), entity.getZ(), entity.getYRot(), 0);
				copy.finalizeSpawn(level, level.getCurrentDifficultyAt(copy.blockPosition()), reason, null);
				add.accept(copy);
			}
		}
	}
}
