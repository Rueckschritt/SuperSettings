package de.supersettings.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Simulierte Mitspieler für die Tests: echte {@link ServerPlayer} in der
 * Spielerliste, aber mit einer Verbindung ins Leere (wie Minecrafts eigene
 * {@code makeMockServerPlayerInLevel}). Weil keine echte Verbindung sie tickt,
 * übernimmt das ein Server-Tick-Hook.
 */
public final class MockPlayers {
	private MockPlayers() {
	}

	private static final List<ServerPlayer> MOCKS = new ArrayList<>();
	private static boolean hookRegistered;

	/** Feste UUID je Name, damit ein Spieler nach dem Neuladen derselbe ist. */
	public static UUID uuid(String name) {
		return UUID.nameUUIDFromBytes(("supersettings-test-" + name).getBytes());
	}

	/** Spieler mit fester UUID (wird nach dem Neuladen der Welt wiedererkannt). */
	public static ServerPlayer join(ServerLevel level, String name, Vec3 pos) {
		return join(level, name, uuid(name), pos);
	}

	/** Spieler mit zufälliger UUID (frisch, ohne alten Spielstand). */
	public static ServerPlayer joinFresh(ServerLevel level, String name, Vec3 pos) {
		return join(level, name, UUID.randomUUID(), pos);
	}

	public static ServerPlayer join(ServerLevel level, String name, UUID id, Vec3 pos) {
		registerHook();
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(id, name), false);
		ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
		p.setGameMode(GameType.SURVIVAL);
		p.teleportTo(level, pos.x, pos.y, pos.z, Set.of(), 0, 0, false);
		MOCKS.add(p);
		return p;
	}

	/** Aktueller Spieler zu dieser UUID (nach Respawn ist es ein neues Objekt). */
	public static ServerPlayer get(ServerLevel level, String name) {
		return level.getServer().getPlayerList().getPlayer(uuid(name));
	}

	/** Nach Respawn/Neu-Einloggen: das neue Spieler-Objekt statt des alten ticken. */
	public static void replace(ServerPlayer old, ServerPlayer neu) {
		MOCKS.remove(old);
		// Macht sonst der Paket-Empfänger beim Klick auf "Respawn"
		neu.connection.player = neu;
		setField(neu, "waitingForRespawn", false);
		if (!MOCKS.contains(neu)) MOCKS.add(neu);
	}

	/**
	 * Ein echter Client bestätigt jeden Teleport. Bis dahin ignoriert der Server
	 * z. B. "Block setzen"-Pakete. Die simulierten Spieler bestätigen hier sofort.
	 */
	public static void ackTeleport(ServerPlayer p) {
		setField(p, "awaitingPositionFromClient", null);
	}

	private static void setField(ServerPlayer p, String name, Object value) {
		try {
			java.lang.reflect.Field f = p.connection.getClass().getDeclaredField(name);
			f.setAccessible(true);
			f.set(p.connection, value);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * Alles, was ein echter Client nach dem Laden/Respawn/Teleport bestätigt:
	 * "Welt geladen", Dimensionswechsel und Teleport.
	 */
	public static void markLoaded(ServerPlayer p) {
		p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		p.hasChangedDimension();
		ackTeleport(p);
	}

	public static void leaveAll(ServerLevel level) {
		for (ServerPlayer p : List.copyOf(MOCKS)) {
			if (!p.hasDisconnected()) level.getServer().getPlayerList().remove(p);
		}
		MOCKS.clear();
	}

	private static void registerHook() {
		if (hookRegistered) return;
		hookRegistered = true;
		ServerTickEvents.START_SERVER_TICK.register(server -> {
			for (ServerPlayer p : List.copyOf(MOCKS)) {
				if (!p.isRemoved() && !p.hasDisconnected()) p.doTick();
			}
		});
	}
}
