package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.check;
import static de.supersettings.gametest.TestUtil.get;
import static de.supersettings.gametest.TestUtil.set;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRules;

/** Tageslänge, Wetter und Spielregeln (in beide Richtungen). */
public class WorldTest {
	private long start;

	@GameTest(maxTicks = 600, environment = "supersettings:world")
	public void world(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		MinecraftServer server = level.getServer();
		TestUtil.resetAll();
		h.startSequence().thenExecute(() -> {
			set("advance_time", true);
			TestUtil.setTime(server, 1000);
			set("day_minutes", 2); // 5-faches Tempo
			set("night_minutes", 40); // ein Viertel
		}).thenIdle(2).thenExecute(() -> start = TestUtil.time(server)).thenIdle(40).thenExecute(() -> {
			long passed = TestUtil.time(server) - start;
			check(passed >= 195 && passed <= 205, "Tag 2 min: " + passed + " Ticks in 40 statt 200");
			TestUtil.setTime(server, 13000);
		}).thenIdle(2).thenExecute(() -> start = TestUtil.time(server)).thenIdle(40).thenExecute(() -> {
			long passed = TestUtil.time(server) - start;
			check(passed >= 9 && passed <= 11, "Nacht 40 min: " + passed + " Ticks in 40 statt 10");
			set("day_minutes", 10);
			set("night_minutes", 10);
		}).thenIdle(2).thenExecute(() -> start = TestUtil.time(server)).thenIdle(40).thenExecute(() -> {
			long passed = TestUtil.time(server) - start;
			check(passed >= 39 && passed <= 41, "Zurück auf Standard: " + passed + " Ticks in 40");
			// Auf Standard mischt sich die Mod nicht ein: /time rate bleibt erhalten
			server.clockManager().setRate(TestUtil.clock(server), 3);
		}).thenIdle(2).thenExecute(() -> start = TestUtil.time(server)).thenIdle(20).thenExecute(() -> {
			long passed = TestUtil.time(server) - start;
			check(passed >= 58 && passed <= 62, "/time rate wurde überschrieben: " + passed);
			server.clockManager().setRate(TestUtil.clock(server), 1);
			set("advance_time", false);
		}).thenIdle(2).thenExecute(() -> start = TestUtil.time(server)).thenIdle(20).thenExecute(() -> {
			check(TestUtil.time(server) == start, "Zeit läuft trotz \"aus\"");
			set("weather", "rain");
		}).thenIdle(3).thenExecute(() -> {
			check(server.getWeatherData().isRaining() && !server.getWeatherData().isThundering(), "Es regnet nicht");
			server.setWeatherParameters(6000, 0, false, false); // /weather clear
		}).thenIdle(3).thenExecute(() -> {
			check(server.getWeatherData().isRaining(), "\"Immer Regen\" lässt sich abschalten");
			set("weather", "thunder");
		}).thenIdle(3).thenExecute(() -> {
			check(server.getWeatherData().isThundering(), "Kein Gewitter");
			set("weather", "clear");
		}).thenIdle(3).thenExecute(() -> {
			check(!server.getWeatherData().isRaining(), "Immer klar, trotzdem Regen");

			// Spielregeln: das Menü schreibt sie ...
			GameRules rules = level.getGameRules();
			set("random_tick_speed", 50);
			set("mob_griefing", false);
			set("fire_spreads", false);
			check(rules.get(GameRules.RANDOM_TICK_SPEED) == 50 && !rules.get(GameRules.MOB_GRIEFING)
					&& rules.get(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER) == 0, "Spielregeln nicht gesetzt");
			set("fire_spreads", true);
			check(rules.get(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER) == 128, "Feuer: Vanilla-Radius nicht wiederhergestellt");
			// ... und zeigt, was per Befehl geändert wurde
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamerule random_tick_speed 7");
			check(get("random_tick_speed") == 7, "/gamerule kommt nicht an: " + get("random_tick_speed"));
			TestUtil.resetAll();
			check(rules.get(GameRules.RANDOM_TICK_SPEED) == 3, "Zurücksetzen der Spielregel");
		}).thenSucceed();
	}
}
