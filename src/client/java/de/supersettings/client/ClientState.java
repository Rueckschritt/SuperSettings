package de.supersettings.client;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import de.supersettings.Live;
import de.supersettings.net.Payloads;
import net.minecraft.client.Minecraft;

/** Was der Client über die Einstellungen des Servers weiß. */
public final class ClientState {
	private ClientState() {
	}

	/** Letzter Stand vom Server, {@code null} solange nichts angekommen ist. */
	public static Payloads.@Nullable Sync data;
	/** Begrüßung des Servers, {@code null} = Server ohne SuperSettings. */
	public static Payloads.@Nullable Hello server;
	/** Zählt jede Aktualisierung; das Menü erkennt daran neue Daten. */
	public static int version;
	/** Wartet auf ein Preset, das gerade exportiert wird. */
	static @Nullable Consumer<Payloads.PresetData> export;

	static void exported(Payloads.PresetData preset) {
		Consumer<Payloads.PresetData> waiting = export;
		export = null;
		if (waiting != null) waiting.accept(preset);
	}

	public static void update(Payloads.Sync sync) {
		data = sync;
		if (remote()) Live.setRemote(sync.changed());
		version++;
	}

	/** Im Einzelspieler und als Gastgeber gelten die Werte des eingebauten Servers, er setzt sie selbst. */
	private static boolean remote() {
		return Minecraft.getInstance().getSingleplayerServer() == null;
	}

	public static void clear() {
		data = null;
		if (remote()) Live.setRemote(null);
		server = null;
		export = null;
		version++;
	}
}
