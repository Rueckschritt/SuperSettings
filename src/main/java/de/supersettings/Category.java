package de.supersettings;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/** Ein Reiter im Menü. */
public enum Category {
	MONSTERS, PLAYER, WORLD, LOOT, COMBAT, INVENTORY, GENERATION;

	public final String id = name().toLowerCase(Locale.ROOT);

	public Component text() {
		return SuperSettings.t("category." + id);
	}
}
