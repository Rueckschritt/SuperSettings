package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.check;
import static de.supersettings.gametest.TestUtil.set;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;

/** Angriffspause, Schaden durch Spieler, PvP. */
public class CombatTest {
	@GameTest(maxTicks = 200, environment = "supersettings:combat")
	public void combat(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		TestUtil.resetAll();
		BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
		TestUtil.platform(level, o, 3);
		ServerPlayer a = MockPlayers.joinFresh(level, "FighterA", TestUtil.center(o));
		ServerPlayer b = MockPlayers.joinFresh(level, "FighterB", TestUtil.center(o.offset(1, 0, 0)));
		LivingEntity cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
		cow.setPos(TestUtil.center(o.offset(0, 0, 1)));
		level.addFreshEntity(cow);
		h.startSequence().thenIdle(70).thenExecute(() -> {
			MockPlayers.markLoaded(a);
			MockPlayers.markLoaded(b);

			// ---- Angriffspause: zweiter Schlag sofort danach ----
			float weak = secondHit(a, cow);
			set("attack_cooldown", false);
			float full = secondHit(a, cow);
			check(Math.abs(full - 1) < 0.01 && weak < 0.5, "Zweiter Schlag: mit Pause " + weak + ", ohne " + full);
			set("attack_cooldown", true);

			// ---- Schaden durch Spieler ----
			check(hit(level, cow, a) == 2, "Vanilla-Schaden falsch");
			set("player_damage", 250);
			check(hit(level, cow, a) == 5, "250 % Schaden wirken nicht");
			set("player_damage", 0);
			check(hit(level, cow, a) == 0, "0 % Schaden wirken nicht");
			cow.setHealth(cow.getMaxHealth());
			TestUtil.vulnerable(cow);
			cow.hurtServer(level, level.damageSources().generic(), 2);
			check(cow.getHealth() == cow.getMaxHealth() - 2, "Der Regler ändert auch anderen Schaden");
			set("player_damage", 100);

			// ---- PvP ----
			check(hit(level, b, a) > 0, "PvP ist an, wirkt aber nicht");
			set("pvp", false);
			check(hit(level, b, a) == 0, "PvP ist aus, trotzdem Schaden");
			TestUtil.resetAll();
			cow.discard();
			MockPlayers.leaveAll(level);
		}).thenSucceed();
	}

	private static float hit(ServerLevel level, LivingEntity target, ServerPlayer by) {
		target.setHealth(target.getMaxHealth());
		TestUtil.vulnerable(target);
		target.hurtServer(level, level.damageSources().playerAttack(by), 2);
		return target.getMaxHealth() - target.getHealth();
	}

	private static float secondHit(ServerPlayer p, LivingEntity target) {
		for (int i = 0; i < 2; i++) {
			target.setHealth(target.getMaxHealth());
			TestUtil.vulnerable(target);
			p.attack(target);
		}
		return target.getMaxHealth() - target.getHealth();
	}
}
