package de.supersettings;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import de.supersettings.logic.BigChests;
import de.supersettings.logic.EntityScaling;
import de.supersettings.logic.Generation;
import de.supersettings.logic.RespawnProtection;
import de.supersettings.logic.TimeAndWeather;
import de.supersettings.net.ServerNet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.gamerules.GameRules;

/** Verwaltet die Einstellungen der laufenden Welt. Alle Änderungen laufen hier durch. */
public final class SettingsManager {
	private SettingsManager() {
	}

	private static @Nullable MinecraftServer server;
	private static @Nullable Values values;
	private static Map<String, Integer> lastKnown = Map.of();

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTING.register(SettingsManager::onStarting);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			server = null;
			values = null;
			lastKnown = Map.of();
			Live.set(null, false);
			RespawnProtection.clear();
			TimeAndWeather.forget();
			Generation.stop();
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (values == null) return;
			// Spielregeln und Schwierigkeit können sich auch per Befehl ändern: einmal pro Sekunde abgleichen.
			if (s.getTickCount() % 20 == 0 && !values.changed().equals(lastKnown)) changed(false);
			TimeAndWeather.tick(s);
		});
		EntityScaling.init();
		RespawnProtection.init();
	}

	private static void onStarting(MinecraftServer s) {
		server = s;
		Generation.start(s);
		SettingsState st = state(s);
		values = new Values(st.values, new ServerAccess(s));
		Map<String, Integer> template = NewWorldTemplate.take();
		// Nur für eine wirklich neue Welt, nie für eine vorhandene
		if (template != null && !s.getWorldData().overworldData().isInitialized()) {
			st.values.putAll(template);
			st.setDirty();
		}
		lastKnown = values.changed();
		activate(st);
	}

	private static void activate(SettingsState st) {
		Live.set(values, st.stacksChanged);
		if (Live.get().stacksChanged() && !st.stacksChanged) {
			st.stacksChanged = true;
			st.setDirty();
		}
	}

	public static SettingsState state(MinecraftServer s) {
		return s.getDataStorage().computeIfAbsent(SettingsState.TYPE);
	}

	/** Werte der laufenden Welt. */
	public static Values values() {
		if (values == null) throw new IllegalStateException("Es läuft kein Server");
		return values;
	}

	/** Host (Besitzer der Einzelspielerwelt) oder OP darf ändern, alle anderen dürfen ansehen. */
	public static boolean canEdit(ServerPlayer p) {
		return p.level().getServer().isSingleplayerOwner(p.nameAndId())
				|| p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	// ---- Änderungen ----

	/** Mehrere Werte auf einmal setzen; Unbekanntes wird übergangen, Zahlen werden begrenzt. */
	public static void set(Map<String, Integer> changes) {
		for (Map.Entry<String, Integer> e : changes.entrySet()) {
			Setting s = Settings.get(e.getKey());
			if (s != null) values().set(s, e.getValue());
		}
		changed(true);
	}

	public static void reset(Collection<Setting> settings) {
		values().reset(settings);
		changed(true);
	}

	/** Fertiges oder eigenes Preset anwenden. {@code false}, wenn es das nicht gibt. */
	public static boolean applyPreset(String name) {
		Preset p = Preset.byId(name);
		Map<String, Integer> v = p != null ? p.changes() : PresetFiles.load(name);
		if (v == null) return false;
		values().apply(v);
		changed(true);
		return true;
	}

	public static List<String> presetNames() {
		return PresetFiles.list();
	}

	/** Nach jeder Änderung: speichern, aktivieren, an alle Spieler schicken. */
	private static void changed(boolean save) {
		MinecraftServer s = server;
		if (s == null) return;
		if (save) state(s).setDirty();
		Live old = Live.get();
		lastKnown = values().changed();
		activate(state(s));
		if (old.chestRows != Live.get().chestRows || old.shulkerRows != Live.get().shulkerRows || old.enderRows != Live.get().enderRows) {
			BigChests.closeOpen(s);
		}
		EntityScaling.update(s, old, Live.get());
		ServerNet.syncAll(s);
	}

	private record ServerAccess(MinecraftServer server) implements VanillaBinding.Access {
		@Override
		public GameRules rules() {
			return server.getGameRules(); // getGlobalGameRules() braucht eine geladene Oberwelt, die es beim Start noch nicht gibt
		}

		@Override
		public Difficulty difficulty() {
			return server.getWorldData().getDifficulty();
		}

		@Override
		public void setDifficulty(Difficulty difficulty) {
			server.setDifficulty(difficulty, false);
		}
	}
}
