package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.center;
import static de.supersettings.gametest.TestUtil.check;
import static de.supersettings.gametest.TestUtil.set;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Leben, Schaden, Tempo, Creeper und Endermen. */
public class MonsterTest {
	private Creeper creeper;
	private ServerPlayer player;
	private BlockPos o;

	@GameTest(maxTicks = 900, environment = "supersettings:monsters")
	public void monsters(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		TestUtil.resetAll();
		o = h.absolutePos(new BlockPos(2, 1, 2));
		TestUtil.platform(level, o, 12);
		player = MockPlayers.joinFresh(level, "Target", center(o.offset(3, 0, 0)));
		h.startSequence().thenIdle(70).thenExecute(() -> {
			MockPlayers.markLoaded(player);
			set("difficulty", "normal");
			Mob zombie = spawn(level, EntityTypes.ZOMBIE, o.offset(-8, 0, -8));
			Mob cow = spawn(level, EntityTypes.COW, o.offset(-8, 0, 8));
			zombie.setHealth(10);
			double speed = zombie.getAttributeValue(Attributes.MOVEMENT_SPEED);

			// Wirkt auf vorhandene Monster, der Anteil am Leben bleibt gleich
			set("monster_health", 300);
			set("monster_speed", 200);
			check(zombie.getMaxHealth() == 60 && zombie.getHealth() == 30, "Zombie: " + zombie.getHealth() + "/" + zombie.getMaxHealth() + " statt 30/60");
			check(Math.abs(zombie.getAttributeValue(Attributes.MOVEMENT_SPEED) - 2 * speed) < 1e-4, "Tempo nicht verdoppelt");
			check(cow.getMaxHealth() == 10, "Kuh wurde verändert: " + cow.getMaxHealth());
			// Wirkt auf neue Monster
			Mob fresh = spawn(level, EntityTypes.ZOMBIE, o.offset(-8, 0, 0));
			check(fresh.getHealth() == 60, "Neuer Zombie hat " + fresh.getHealth() + " statt 60 Leben");
			fresh.discard();
			set("monster_health", 100);
			set("monster_speed", 100);
			check(zombie.getMaxHealth() == 20 && zombie.getHealth() == 10, "Zurück auf Standard: " + zombie.getHealth() + "/" + zombie.getMaxHealth());

			// Schaden: nur der von Monstern
			check(hit(level, zombie) == 4, "Vanilla-Schaden falsch");
			set("monster_damage", 250);
			check(hit(level, zombie) == 10, "Schaden 250 % wirkt nicht");
			check(hit(level, cow) == 4, "Schaden gilt auch für Nicht-Monster");
			set("monster_damage", 0);
			check(hit(level, zombie) == 0, "Schaden 0 % wirkt nicht");
			set("monster_damage", 100);
			zombie.discard();
			cow.discard();

			// Endermen
			Mob enderman = spawn(level, EntityTypes.ENDERMAN, o.offset(-8, 0, -8));
			check(wantsBlock(enderman), "Vanilla: Enderman nimmt nie Blöcke");
			set("enderman_pickup", false);
			check(!wantsBlock(enderman), "Enderman nimmt trotzdem Blöcke");
			enderman.discard();

			// Creeper fangen neben einem Spieler an zu zischen – bei "aus" nicht
			Creeper hunter = spawn(level, EntityTypes.CREEPER, o.offset(1, 0, 0));
			player.snapTo(center(o.offset(3, 0, 0)));
			hunter.setTarget(player);
			check(new SwellGoal(hunter).canUse(), "Vanilla: Creeper zischt nicht");
			set("creeper_explosions", "off");
			check(!new SwellGoal(hunter).canUse(), "Creeper zischt trotz \"aus\"");
			hunter.discard();

			// Creeper ohne Blockschaden
			set("creeper_explosions", "no_block_damage");
			igniteCreeper(level);
		}).thenIdle(45).thenExecute(() -> {
			check(creeper.isRemoved() || creeper.isDeadOrDying(), "Creeper ist nicht explodiert");
			check(level.getBlockState(o.offset(0, -1, 0)).is(Blocks.STONE), "Trotz Einstellung wurde ein Block zerstört");
			check(player.getHealth() < 20, "Explosion ohne Blockschaden verletzt den Spieler nicht: " + player.getHealth());
			// Creeper-Explosionen ganz aus
			set("creeper_explosions", "off");
			igniteCreeper(level);
		}).thenIdle(80).thenExecute(() -> {
			check(creeper.isAlive() && !creeper.isIgnited(), "Creeper ist trotz \"aus\" explodiert oder zischt weiter");
			check(player.getHealth() == 20, "Spieler wurde verletzt");
			creeper.discard();
			set("creeper_explosions", "normal");
			igniteCreeper(level);
		}).thenIdle(45).thenExecute(() -> {
			check(!level.getBlockState(o.offset(0, -1, 0)).is(Blocks.STONE), "Vanilla-Explosion macht keinen Blockschaden");
			TestUtil.resetAll();
			MockPlayers.leaveAll(level);
		}).thenSucceed();
	}

	private static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, BlockPos pos) {
		T mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(center(pos));
		mob.setNoAi(true);
		level.addFreshEntity(mob);
		return mob;
	}

	private void igniteCreeper(ServerLevel level) {
		player.setHealth(20);
		player.snapTo(center(o.offset(3, 0, 0)));
		player.setDeltaMovement(Vec3.ZERO); // sonst rutscht er vom letzten Treffer noch weiter
		creeper = spawn(level, EntityTypes.CREEPER, o);
		creeper.ignite();
	}

	/** 4 Schaden durch diesen Mob: wie viel kommt an? */
	private float hit(ServerLevel level, Mob attacker) {
		player.setHealth(20);
		TestUtil.vulnerable(player);
		player.hurtServer(level, player.damageSources().mobAttack(attacker), 4);
		float lost = 20 - player.getHealth();
		player.setHealth(20);
		return lost;
	}

	private static boolean wantsBlock(Mob enderman) {
		try {
			var field = Mob.class.getDeclaredField("goalSelector");
			field.setAccessible(true);
			for (WrappedGoal g : ((GoalSelector) field.get(enderman)).getAvailableGoals()) {
				if (!g.getGoal().getClass().getSimpleName().equals("EndermanTakeBlockGoal")) continue;
				for (int i = 0; i < 1000; i++) if (g.getGoal().canUse()) return true;
				return false;
			}
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		throw new AssertionError("EndermanTakeBlockGoal nicht gefunden");
	}
}
