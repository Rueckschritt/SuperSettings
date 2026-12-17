package de.supersettings.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import de.supersettings.SuperSettings;
import de.supersettings.client.compat.CompatContainerScreen;
import de.supersettings.client.screen.BigChestScreen;
import de.supersettings.client.screen.SettingsScreen;
import de.supersettings.logic.BigChests;
import de.supersettings.net.Payloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;

/** Client-Einstieg: Taste J, Knopf im Pausenmenü, Versionsvergleich mit dem Server. */
public class SuperSettingsClient implements ClientModInitializer {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(SuperSettings.id("main"));
	public static KeyMapping openMenuKey;

	@Override
	public void onInitializeClient() {
		openMenuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.supersettings.open_menu", InputConstants.KEY_J, CATEGORY));

		for (MenuType<ChestMenu> type : BigChests.menuTypes()) CompatContainerScreen.register(type, BigChestScreen::new);

		ClientConfigurationNetworking.registerGlobalReceiver(Payloads.Present.TYPE, (payload, ctx) -> { }); // nur das Anmelden zählt
		ClientPlayNetworking.registerGlobalReceiver(Payloads.PresetData.TYPE, (payload, ctx) -> ClientState.exported(payload));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Hello.TYPE, (hello, ctx) -> {
			ClientState.server = hello;
			ctx.responseSender().sendPacket(Payloads.Hello.mine());
			Component warning = versionMessage(hello);
			if (warning != null) ctx.player().sendSystemMessage(warning);
		});
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Sync.TYPE, (payload, ctx) -> {
			ClientState.update(payload);
			if (payload.openMenu()) ctx.client().gui.setScreen(new SettingsScreen(null, new ServerSource()));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.clear());
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (openMenuKey.consumeClick()) {
				if (mc.player != null && mc.gui.screen() == null) openMenu(mc, null);
			}
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
			if (screen instanceof PauseScreen pause && pause.showsPauseMenu()) addPauseButton(mc, pause, width, height);
		});
	}

	/** Hinweis bei unterschiedlichen Versionen, {@code null} wenn alles passt. */
	public static @Nullable Component versionMessage(Payloads.Hello server) {
		String mine = SuperSettings.version();
		if (server.protocol() != Payloads.PROTOCOL) {
			return SuperSettings.t("msg.version_mismatch", server.version(), mine).withStyle(ChatFormatting.RED);
		}
		return server.version().equals(mine) ? null
				: SuperSettings.t("msg.version_differs", server.version(), mine).withStyle(ChatFormatting.YELLOW);
	}

	private static boolean connected() {
		return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(Payloads.Action.TYPE);
	}

	/** Menü für die laufende Welt öffnen – oder im Chat sagen, warum es nicht geht. */
	public static void openMenu(Minecraft mc, @Nullable Screen parent) {
		if (connected()) {
			ClientPlayNetworking.send(new Payloads.Action(Payloads.REQUEST_SYNC, ""));
			mc.gui.setScreen(new SettingsScreen(parent, new ServerSource()));
			return;
		}
		mc.gui.setScreen(null);
		Component version = ClientState.server == null ? null : versionMessage(ClientState.server);
		mc.player.sendSystemMessage(version != null ? version : SuperSettings.t("msg.server_missing"));
	}

	/** Für Mod Menu: in einer Welt deren Einstellungen, sonst ein Entwurf zum Bauen eigener Presets. */
	public static Screen createMenu(@Nullable Screen parent) {
		if (connected()) {
			ClientPlayNetworking.send(new Payloads.Action(Payloads.REQUEST_SYNC, ""));
			return new SettingsScreen(parent, new ServerSource());
		}
		return new SettingsScreen(parent, DraftSource.scratch(SuperSettings.t("menu.title_draft")));
	}

	/** Unter den letzten Knopf; ist dort kein Platz (kleines Fenster), oben rechts in die Ecke. */
	private static void addPauseButton(Minecraft mc, PauseScreen pause, int width, int height) {
		List<AbstractWidget> widgets = Screens.getWidgets(pause);
		int bottom = 0;
		for (AbstractWidget w : widgets) if (w instanceof Button) bottom = Math.max(bottom, w.getBottom());
		Button.Builder b = Button.builder(SuperSettings.t("menu.title"), x -> openMenu(mc, pause));
		if (bottom + 24 <= height) b.bounds(width / 2 - 102, bottom + 4, 204, 20);
		else b.bounds(width - 94, 4, 90, 20);
		widgets.add(b.build());
	}
}
