package de.supersettings.client;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import de.supersettings.Setting;
import de.supersettings.SuperSettings;
import de.supersettings.net.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Einstellungen der laufenden Welt: anzeigen, was der Server meldet, und Änderungswünsche schicken. */
public final class ServerSource implements SettingsSource {
	@Override
	public Component title() {
		return SuperSettings.t("menu.title");
	}

	@Override
	public int version() {
		return ClientState.version;
	}

	@Override
	public int get(Setting s) {
		return changed().getOrDefault(s.id, s.def);
	}

	@Override
	public Map<String, Integer> changed() {
		return ClientState.data == null ? Map.of() : ClientState.data.changed();
	}

	@Override
	public void set(Map<String, Integer> values) {
		send(new Payloads.Change(values));
	}

	@Override
	public boolean canEdit() {
		return ClientState.data != null && ClientState.data.canEdit();
	}

	@Override
	public boolean locked(Setting s) {
		return s.id.equals("difficulty") && ClientState.data != null && ClientState.data.difficultyLocked();
	}

	@Override
	public List<String> presets() {
		return ClientState.data == null ? List.of() : ClientState.data.presets();
	}

	@Override
	public void applyPreset(String name) {
		send(new Payloads.Action(Payloads.APPLY_PRESET, name));
	}

	@Override
	public void savePreset(String name) {
		send(new Payloads.Action(Payloads.SAVE_PRESET, name));
	}

	@Override
	public void deletePreset(String name) {
		send(new Payloads.Action(Payloads.DELETE_PRESET, name));
	}

	@Override
	public void exportPreset(String name, Consumer<Map<String, Integer>> then) {
		ClientState.export = data -> {
			if (data.name().equals(name)) then.accept(data.values());
		};
		send(new Payloads.Action(Payloads.EXPORT_PRESET, name));
	}

	@Override
	public void importPreset(String name, Map<String, Integer> values) {
		send(new Payloads.PresetData(name, values));
	}

	@Override
	public boolean localPresets() {
		return Minecraft.getInstance().getSingleplayerServer() != null;
	}

	private static void send(CustomPacketPayload payload) {
		if (ClientPlayNetworking.canSend(payload.type())) ClientPlayNetworking.send(payload);
	}
}
