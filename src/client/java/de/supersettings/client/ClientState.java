package de.supersettings.client;

import org.jspecify.annotations.Nullable;

import de.supersettings.net.Payloads;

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

	public static void update(Payloads.Sync sync) {
		data = sync;
		version++;
	}

	public static void clear() {
		data = null;
		server = null;
		version++;
	}
}
