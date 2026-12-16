package de.supersettings;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import de.supersettings.logic.BigChests;
import de.supersettings.net.ServerNet;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/** Einstiegspunkt der Mod (läuft auf Server UND Client). */
public class SuperSettings implements ModInitializer {
	public static final String MOD_ID = "supersettings";
	public static final Logger LOGGER = LoggerFactory.getLogger("SuperSettings");

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	/** Übersetzbarer Text {@code supersettings.<key>}; jeder Client übersetzt in seine Spielsprache. */
	public static MutableComponent t(String key, Object... args) {
		return Component.translatable(MOD_ID + "." + key, args);
	}

	/** Version der installierten Mod, z. B. "0.1.0". */
	public static String version() {
		return FabricLoader.getInstance().getModContainer(MOD_ID)
				.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
	}

	@Override
	public void onInitialize() {
		BigChests.init();
		ServerNet.init();
		SettingsManager.init();
		SuperCommand.init();
		LOGGER.info("SuperSettings {} geladen – /supersettings oder Taste J öffnet das Menü.", version());
	}
}
