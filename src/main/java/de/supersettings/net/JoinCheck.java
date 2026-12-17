package de.supersettings.net;

import java.util.Locale;

import de.supersettings.SuperSettings;
import de.supersettings.mixin.ConfigurationListenerAccessor;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

/**
 * Wer ohne (oder mit unpassendem) SuperSettings beitritt, bekommt eine verständliche Meldung. Ohne diese Prüfung
 * bricht die Fabric API den Beitritt ab und zählt nur unbekannte Registry-Einträge auf (die großen Kisten).
 */
public final class JoinCheck {
	private JoinCheck() {
	}

	/** Vor allen anderen Mods, vor allem vor dem Registry-Abgleich der Fabric API. */
	private static final Identifier FIRST = SuperSettings.id("join_check");

	static void init() {
		PayloadTypeRegistry.clientboundConfiguration().register(Payloads.Present.TYPE, Payloads.Present.CODEC);
		ServerConfigurationConnectionEvents.BEFORE_CONFIGURE.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
		ServerConfigurationConnectionEvents.BEFORE_CONFIGURE.register(FIRST, (handler, server) -> {
			if (ServerConfigurationNetworking.canSend(handler, Payloads.Present.TYPE)) return;
			boolean otherVersion = ServerConfigurationNetworking.getSendable(handler).stream()
					.anyMatch(id -> id.getNamespace().equals(SuperSettings.MOD_ID));
			handler.disconnect(message(otherVersion, language(handler)));
		});
	}

	private static String language(ServerConfigurationPacketListenerImpl handler) {
		return ((ConfigurationListenerAccessor) handler).supersettings$clientInformation().language();
	}

	/** Fertiger Text statt Übersetzungsschlüssel: wer die Mod nicht hat, hat auch ihre Sprachdateien nicht. */
	public static Component message(boolean otherVersion, String language) {
		boolean german = language.toLowerCase(Locale.ROOT).startsWith("de_");
		String version = SuperSettings.version();
		String minecraft = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
		MutableComponent title = Component.literal(german ? "Dieser Server braucht die Mod SuperSettings " + version + "."
				: "This server needs the mod SuperSettings " + version + ".").withStyle(ChatFormatting.GOLD);
		String problem = otherVersion
				? german ? "Du hast eine andere Version, die nicht dazu passt." : "You have a different version that does not match."
				: german ? "Bei dir ist sie nicht installiert." : "You do not have it installed.";
		String help = german
				? "Download: GitHub, CurseForge oder Modrinth, Version für Minecraft " + minecraft + ".\nLeg sie zusammen mit der Fabric API in deinen Ordner „mods“."
				: "Download: GitHub, CurseForge or Modrinth, version for Minecraft " + minecraft + ".\nPut it into your \"mods\" folder together with Fabric API.";
		return title.append(Component.literal("\n\n" + problem + "\n" + help).withStyle(ChatFormatting.WHITE));
	}
}
