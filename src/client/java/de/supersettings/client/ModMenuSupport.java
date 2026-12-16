package de.supersettings.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Knopf in der Mod-Liste. Diese Klasse wird nur geladen, wenn Mod Menu installiert ist. */
public class ModMenuSupport implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return SuperSettingsClient::createMenu;
	}
}
