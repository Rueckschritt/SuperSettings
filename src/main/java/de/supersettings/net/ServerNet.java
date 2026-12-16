package de.supersettings.net;

import de.supersettings.PresetFiles;
import de.supersettings.SettingsManager;
import de.supersettings.SuperSettings;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Pakete anmelden, Versionen vergleichen, Wünsche der Clients prüfen. */
public final class ServerNet {
	private ServerNet() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Payloads.Hello.TYPE, Payloads.Hello.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Payloads.Hello.TYPE, Payloads.Hello.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Payloads.Sync.TYPE, Payloads.Sync.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Payloads.Change.TYPE, Payloads.Change.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Payloads.Action.TYPE, Payloads.Action.CODEC);

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (ServerPlayNetworking.canSend(handler, Payloads.Hello.TYPE)) sender.sendPacket(Payloads.Hello.mine());
			sync(handler.player, false);
		});
		// Antwort des Clients: nur fürs Protokoll (die Meldung für den Spieler zeigt sein eigener Client)
		ServerPlayNetworking.registerGlobalReceiver(Payloads.Hello.TYPE, (hello, ctx) -> {
			if (!hello.equals(Payloads.Hello.mine())) {
				SuperSettings.LOGGER.warn("{} benutzt SuperSettings {}, dieser Server {}.", ctx.player().getGameProfile().name(),
						hello.version(), SuperSettings.version());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Payloads.Change.TYPE, (payload, ctx) -> {
			if (checkEdit(ctx.player())) SettingsManager.set(payload.values());
		});
		ServerPlayNetworking.registerGlobalReceiver(Payloads.Action.TYPE, (payload, ctx) -> action(ctx.player(), payload));
	}

	private static void action(ServerPlayer p, Payloads.Action a) {
		if (a.kind() == Payloads.REQUEST_SYNC) {
			sync(p, false);
			return;
		}
		if (!checkEdit(p)) return;
		switch (a.kind()) {
			case Payloads.APPLY_PRESET -> {
				if (!SettingsManager.applyPreset(a.name())) p.sendSystemMessage(SuperSettings.t("msg.unknown_preset", a.name()));
			}
			case Payloads.SAVE_PRESET -> {
				if (!PresetFiles.validName(a.name())) {
					p.sendSystemMessage(SuperSettings.t("msg.bad_preset_name"));
				} else if (!PresetFiles.save(a.name(), SettingsManager.values().changed())) {
					p.sendSystemMessage(SuperSettings.t("msg.save_failed"));
				}
				syncAll(p.level().getServer());
			}
			case Payloads.DELETE_PRESET -> {
				PresetFiles.delete(a.name());
				syncAll(p.level().getServer());
			}
			default -> { }
		}
	}

	private static boolean checkEdit(ServerPlayer p) {
		if (SettingsManager.canEdit(p)) return true;
		p.sendSystemMessage(SuperSettings.t("msg.no_permission"));
		sync(p, false); // Menü des Spielers wieder auf den echten Stand bringen
		return false;
	}

	/** {@code false}, wenn der Client die Mod nicht (oder in unpassender Version) hat. */
	public static boolean openMenu(ServerPlayer p) {
		return sync(p, true);
	}

	public static void syncAll(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(p, false);
	}

	private static boolean sync(ServerPlayer p, boolean open) {
		if (!ServerPlayNetworking.canSend(p, Payloads.Sync.TYPE)) return false;
		MinecraftServer server = p.level().getServer();
		ServerPlayNetworking.send(p, new Payloads.Sync(SettingsManager.values().changed(), SettingsManager.presetNames(),
				SettingsManager.canEdit(p), server.getWorldData().isHardcore() || server.getWorldData().isDifficultyLocked(), open));
		return true;
	}
}
