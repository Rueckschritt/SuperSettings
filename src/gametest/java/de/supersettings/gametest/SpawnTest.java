package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.check;
import static de.supersettings.gametest.TestUtil.set;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;

import de.supersettings.Setting;
import de.supersettings.Settings;
import de.supersettings.SettingsManager;
import de.supersettings.logic.SpawnControl;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.PotentialCalculator;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Spawn-Cap, Limit pro Chunk, Häufigkeit einzelner Mobs, Monster am Tag – alles über Minecrafts echten Spawn-Code. */
public class SpawnTest {
	private BlockPos room;

	@GameTest(maxTicks = 400, environment = "supersettings:spawning")
	public void spawning(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		TestUtil.resetAll();
		// Dunkler Raum, der genau einen Chunk füllt, ab etwa 40 Blöcke vom Spieler entfernt
		BlockPos o = h.absolutePos(BlockPos.ZERO);
		room = new BlockPos(((o.getX() + 64) >> 4) << 4, o.getY() + 1, (o.getZ() >> 4) << 4);
		for (int x = -1; x <= 16; x++) {
			for (int z = -1; z <= 16; z++) {
				boolean wall = x < 0 || z < 0 || x > 15 || z > 15;
				for (int y = -1; y <= 3; y++) {
					level.setBlockAndUpdate(room.offset(x, y, z), (wall || y < 0 || y == 3 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
				}
			}
		}
		level.setChunkForced(room.getX() >> 4, room.getZ() >> 4, true);
		MockPlayers.joinFresh(level, "Spawner", new Vec3(room.getX() - 40, room.getY() + 10, room.getZ()));
		set("difficulty", "normal");
		TestUtil.setTime(level.getServer(), 6000); // Mittag, für "Monster am Tag"

		h.startSequence().thenIdle(60).thenExecute(() -> {
			checkCap();
			checkPasses();

			// Nur Creeper erlaubt -> es spawnen Creeper und sonst nichts
			set("difficulty", "normal");
			for (Setting s : Settings.all()) if (s.mob != null && s.mob != EntityTypes.CREEPER) SettingsManager.set(java.util.Map.of(s.id, 0));
			List<Mob> mobs = spawn(level, 3000);
			check(!mobs.isEmpty(), "Es ist gar nichts gespawnt");
			check(mobs.stream().allMatch(m -> m.getType() == EntityTypes.CREEPER), "Abgeschaltete Mobs sind gespawnt: " + mobs);
			clear(level);

			// Auch Creeper aus -> nichts
			set("mob.creeper", 0);
			check(spawn(level, 3000).isEmpty(), "Trotz 0 % ist ein Mob gespawnt");

			// Höchstens 3 pro Chunk
			TestUtil.resetAll();
			set("difficulty", "normal");
			set("chunk_limit_monster", 3);
			int n = spawn(level, 3000).size();
			check(n == 3, "Limit 3 pro Chunk, gespawnt: " + n);
			set("chunk_limit_monster", 0);
			n = spawn(level, 3000).size();
			check(n > 3, "Ohne Limit bleibt es bei " + n);
			clear(level);

			checkDaySpawns(level, o);
			TestUtil.resetAll();
			level.setChunkForced(room.getX() >> 4, room.getZ() >> 4, false);
			MockPlayers.leaveAll(level);
		}).thenSucceed();
	}

	/** Ruft Minecrafts eigene Cap-Prüfung mit gezählten Monstern auf. */
	private static void checkCap() {
		check(globalAllows(69) && !globalAllows(70), "Vanilla-Cap ist nicht 70");
		set("cap_monster", 10);
		check(globalAllows(9) && !globalAllows(10), "Cap 10 wirkt nicht");
		set("cap_monster", 200);
		check(globalAllows(199) && !globalAllows(200), "Cap 200 wirkt nicht");
		set("cap_monster", 0);
		check(!globalAllows(0), "Cap 0 erlaubt Monster");
		TestUtil.resetAll();

		// Dieselbe Grenze noch einmal rund um einen einzelnen Spieler
		try {
			Class<?> c = Class.forName("net.minecraft.world.level.LocalMobCapCalculator$MobCounts");
			Constructor<?> ctor = c.getDeclaredConstructor();
			ctor.setAccessible(true);
			Object counts = ctor.newInstance();
			Method add = c.getDeclaredMethod("add", MobCategory.class), can = c.getDeclaredMethod("canSpawn", MobCategory.class);
			add.setAccessible(true);
			can.setAccessible(true);
			set("cap_monster", 5);
			for (int i = 0; i < 4; i++) add.invoke(counts, MobCategory.MONSTER);
			check((boolean) can.invoke(counts, MobCategory.MONSTER), "Spieler-Cap greift zu früh");
			add.invoke(counts, MobCategory.MONSTER);
			check(!(boolean) can.invoke(counts, MobCategory.MONSTER), "Spieler-Cap greift nicht");
			check((boolean) can.invoke(counts, MobCategory.CREATURE), "Monster-Cap betrifft auch Tiere");
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		TestUtil.resetAll();
	}

	private static boolean globalAllows(int monsters) {
		try {
			Constructor<?> ctor = NaturalSpawner.SpawnState.class.getDeclaredConstructor(int.class, Object2IntOpenHashMap.class,
					PotentialCalculator.class, LocalMobCapCalculator.class);
			ctor.setAccessible(true);
			Object2IntOpenHashMap<MobCategory> counts = new Object2IntOpenHashMap<>();
			counts.put(MobCategory.MONSTER, monsters);
			Object state = ctor.newInstance(17 * 17, counts, new PotentialCalculator(), null);
			Method m = NaturalSpawner.SpawnState.class.getDeclaredMethod("canSpawnForCategoryGlobal", MobCategory.class);
			m.setAccessible(true);
			return (boolean) m.invoke(state, MobCategory.MONSTER);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** 250 % heißt: zweieinhalbmal so viele angenommene Versuche, ohne andere Mobs zu verändern. */
	private static void checkPasses() {
		set("mob.creeper", 250);
		set("mob.zombie", 50);
		int[] n = new int[3];
		for (int i = 0; i < 4000; i++) {
			SpawnControl.runPasses(() -> {
				if (SpawnControl.accept(EntityTypes.CREEPER)) n[0]++;
				if (SpawnControl.accept(EntityTypes.ZOMBIE)) n[1]++;
				if (SpawnControl.accept(EntityTypes.SPIDER)) n[2]++;
			});
		}
		check(n[0] > 9700 && n[0] < 10300, "Creeper 250 %: " + n[0] + " statt 10000");
		check(n[1] > 1800 && n[1] < 2200, "Zombie 50 %: " + n[1] + " statt 2000");
		check(n[2] == 4000, "Spinne 100 %: " + n[2] + " statt 4000");
		TestUtil.resetAll();
	}

	private List<Mob> spawn(ServerLevel level, int attempts) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < attempts; i++) {
			NaturalSpawner.spawnCategoryForPosition(MobCategory.MONSTER, level, room.offset(random.nextInt(16), 0, random.nextInt(16)));
		}
		return level.getEntitiesOfClass(Mob.class, roomBox());
	}

	private AABB roomBox() {
		return new AABB(room.getX(), room.getY() - 1, room.getZ(), room.getX() + 16, room.getY() + 3, room.getZ() + 16);
	}

	private void clear(ServerLevel level) {
		for (Mob m : level.getEntitiesOfClass(Mob.class, roomBox().inflate(8))) m.discard();
	}

	private static void checkDaySpawns(ServerLevel level, BlockPos o) {
		// Freier Himmel, also volles Himmelslicht
		BlockPos sky = new BlockPos(o.getX(), level.getMaxY() - 10, o.getZ());
		check(!anyDark(level, sky), "Vanilla: bei vollem Himmelslicht dürfte nichts spawnen");
		set("monsters_spawn_by_day", true);
		check(anyDark(level, sky), "Monster am Tag: Himmelslicht zählt immer noch");
		TestUtil.resetAll();
	}

	private static boolean anyDark(ServerLevel level, BlockPos pos) {
		for (int i = 0; i < 200; i++) if (Monster.isDarkEnoughToSpawn(level, pos, level.getRandom())) return true;
		return false;
	}
}
