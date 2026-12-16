package de.supersettings.logic;

import de.supersettings.Live;
import de.supersettings.SettingsManager;
import de.supersettings.SettingsState;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.saveddata.WeatherData;

/**
 * Tag- und Nachtlänge über das Tempo der Vanilla-Weltuhr, Wetter über die Vanilla-Wetterdaten.
 * Solange alles auf Standard steht, wird nichts angefasst ({@code /time rate} bleibt also nutzbar).
 */
public final class TimeAndWeather {
	private TimeAndWeather() {
	}

	/** Vanilla: Tag und Nacht dauern je 10 Minuten (12000 Ticks). */
	private static final int VANILLA_MINUTES = 10;
	private static final int HOLD = 12000;

	private static float lastRate = Float.NaN;
	private static int lastWeather;

	public static void forget() {
		lastRate = Float.NaN;
		lastWeather = 0;
	}

	public static void tick(MinecraftServer server) {
		Live live = Live.get();
		tickClock(server, live);
		tickWeather(server, live);
	}

	private static void tickClock(MinecraftServer server, Live live) {
		SettingsState st = SettingsManager.state(server);
		boolean custom = live.dayMinutes != VANILLA_MINUTES || live.nightMinutes != VANILLA_MINUTES;
		if (!custom && !st.clockControlled) return;
		boolean day = server.overworld().getOverworldClockTime() % 24000 < 12000;
		float rate = custom ? VANILLA_MINUTES / (float) (day ? live.dayMinutes : live.nightMinutes) : 1;
		if (rate != lastRate) {
			Holder<WorldClock> clock = server.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(WorldClocks.OVERWORLD);
			server.clockManager().setRate(clock, rate);
			lastRate = rate;
		}
		if (st.clockControlled != custom) {
			st.clockControlled = custom;
			st.setDirty();
			if (!custom) lastRate = Float.NaN;
		}
	}

	private static void tickWeather(MinecraftServer server, Live live) {
		SettingsState st = SettingsManager.state(server);
		if (live.weather == 0) {
			if (st.weatherControlled) {
				// Wieder normales Wetter: klar beginnen, Minecraft würfelt die nächsten Zeiten selbst aus.
				server.setWeatherParameters(0, 0, false, false);
				st.weatherControlled = false;
				st.setDirty();
			}
			lastWeather = 0;
			return;
		}
		boolean rain = live.weather >= 2, thunder = live.weather == 3;
		WeatherData now = server.getWeatherData();
		// Festhalten: bei Änderung sofort, sonst auffrischen, bevor Minecraft das Wetter wechselt.
		if (live.weather != lastWeather || now.isRaining() != rain || now.isThundering() != thunder || server.getTickCount() % 1200 == 0) {
			server.setWeatherParameters(rain ? 0 : HOLD, rain ? HOLD : 0, rain, thunder);
			lastWeather = live.weather;
		}
		if (!st.weatherControlled) {
			st.weatherControlled = true;
			st.setDirty();
		}
	}
}
