package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.center;
import static de.supersettings.gametest.TestUtil.check;
import static de.supersettings.gametest.TestUtil.set;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Inventar behalten, Herzen, Respawn-Schutz, Hunger, Regeneration, XP, Schadensarten. */
public class PlayerTest {
	private ServerPlayer p;
	private float healthBefore;

	@GameTest(maxTicks = 900, environment = "supersettings:player")
	public void player(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		TestUtil.resetAll();
		BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
		TestUtil.platform(level, o, 4);
		p = MockPlayers.joinFresh(level, "Player", center(o));
		h.startSequence().thenIdle(70).thenExecute(() -> {
			MockPlayers.markLoaded(p);
			set("difficulty", "normal");

			// ---- Ohne "Inventar behalten" ist alles weg ----
			p.getInventory().add(new ItemStack(Items.DIAMOND, 5));
			dieAndRespawn(level);
			check(p.getInventory().countItem(Items.DIAMOND) == 0, "Vanilla: Inventar wurde behalten");

			// ---- Inventar behalten + 20 Herzen + Schutz ----
			set("keep_inventory", true);
			set("max_hearts", 20);
			set("respawn_protection", 5);
			check(p.getMaxHealth() == 40, "20 Herzen: max. Leben " + p.getMaxHealth());
			p.getInventory().add(new ItemStack(Items.DIAMOND, 7));
			p.giveExperienceLevels(12);
			dieAndRespawn(level);
			check(p.getInventory().countItem(Items.DIAMOND) == 7, "Inventar nicht behalten: " + p.getInventory().countItem(Items.DIAMOND));
			check(p.experienceLevel == 12, "XP nicht behalten: " + p.experienceLevel);
			check(p.getMaxHealth() == 40 && p.getHealth() == 40, "Nach dem Respawn: " + p.getHealth() + "/" + p.getMaxHealth());
			hurt(level);
			check(p.getHealth() == 40, "Respawn-Schutz wirkt nicht");
			p.hurtServer(level, p.damageSources().fellOutOfWorld(), 2);
			check(p.getHealth() == 38, "Respawn-Schutz hält auch die Leere ab");
		}).thenIdle(110).thenExecute(() -> {
			p.setHealth(40);
			hurt(level);
			check(p.getHealth() < 40, "Respawn-Schutz endet nie");
			// Weniger Herzen: der Anteil bleibt, nie mehr als das Maximum
			p.setHealth(20);
			set("max_hearts", 5);
			check(p.getMaxHealth() == 10 && p.getHealth() == 5, "5 Herzen: " + p.getHealth() + "/" + p.getMaxHealth());
			set("max_hearts", 10);
			set("respawn_protection", 0);
			check(p.getMaxHealth() == 20 && p.getHealth() == 10, "10 Herzen: " + p.getHealth() + "/" + p.getMaxHealth());

			// ---- Hunger ----
			float normal = exhaustion();
			set("hunger_speed", 300);
			float fast = exhaustion();
			set("hunger_speed", 0);
			float none = exhaustion();
			set("hunger_speed", 100);
			check(normal == 1 && fast == 3 && none == 0, "Hunger: " + normal + " / " + fast + " / " + none);

			// ---- XP ----
			check(collect(level, 10) == 10, "Vanilla-XP falsch");
			set("xp_multiplier", 350);
			check(collect(level, 10) == 35, "XP 350 % wirkt nicht");
			set("xp_multiplier", 0);
			check(collect(level, 10) == 0, "XP 0 % wirkt nicht");
			set("xp_multiplier", 100);

			// ---- Schadensarten ----
			p.setHealth(20);
			set("fall_damage", false);
			set("fire_damage", false);
			set("drowning_damage", false);
			p.hurtServer(level, p.damageSources().fall(), 5);
			p.hurtServer(level, p.damageSources().lava(), 5);
			p.hurtServer(level, p.damageSources().drown(), 5);
			check(p.getHealth() == 20, "Fall/Feuer/Ertrinken aus, trotzdem Schaden: " + p.getHealth());
			set("fall_damage", true);
			TestUtil.vulnerable(p);
			p.hurtServer(level, p.damageSources().fall(), 5);
			check(p.getHealth() < 20, "Fallschaden ist an, wirkt aber nicht");

			// ---- Regeneration: 500 % ----
			set("regeneration_speed", 500);
			p.setHealth(5);
			p.getFoodData().setFoodLevel(19);
			p.getFoodData().setSaturation(15); // Heilen kostet Sättigung
			healthBefore = p.getHealth();
		}).thenIdle(85).thenExecute(() -> {
			// Vanilla: 1 Punkt in 80 Ticks. Bei 500 %: alle 16 Ticks, also etwa 5.
			float healed = p.getHealth() - healthBefore;
			check(healed >= 4 && healed <= 6, "Regeneration 500 %: " + healed + " Punkte statt etwa 5");
			TestUtil.resetAll();
			MockPlayers.leaveAll(level);
		}).thenSucceed();
	}

	private void hurt(ServerLevel level) {
		TestUtil.vulnerable(p);
		p.hurtServer(level, p.damageSources().generic(), 3);
	}

	/** Wie viel Erschöpfung bleibt von 1 übrig? */
	private float exhaustion() {
		try {
			var f = FoodData.class.getDeclaredField("exhaustionLevel");
			f.setAccessible(true);
			f.setFloat(p.getFoodData(), 0);
			p.causeFoodExhaustion(1);
			float v = f.getFloat(p.getFoodData());
			f.setFloat(p.getFoodData(), 0);
			return v;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private int collect(ServerLevel level, int value) {
		int before = p.totalExperience;
		p.takeXpDelay = 0;
		new ExperienceOrb(level, p.getX(), p.getY(), p.getZ(), value).playerTouch(p);
		return p.totalExperience - before;
	}

	private void dieAndRespawn(ServerLevel level) {
		p.kill(level);
		check(p.isDeadOrDying(), "Spieler lebt noch");
		ServerPlayer neu = level.getServer().getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
		MockPlayers.replace(p, neu);
		p = neu;
		MockPlayers.markLoaded(p);
	}
}
