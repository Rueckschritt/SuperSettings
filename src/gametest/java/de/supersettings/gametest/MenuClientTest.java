package de.supersettings.gametest;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

import com.mojang.blaze3d.platform.InputConstants;

import de.supersettings.PresetFiles;
import de.supersettings.SettingsManager;
import de.supersettings.SuperSettings;
import de.supersettings.client.ClientState;
import de.supersettings.client.SuperSettingsClient;
import de.supersettings.client.compat.CompatScreen;
import de.supersettings.client.screen.PresetScreen;
import de.supersettings.client.screen.SettingsScreen;
import de.supersettings.net.Payloads;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;

/**
 * Bedient das Menü im echten Client mit Tastatur und Maus und macht Screenshots.
 * Start: {@code gradlew runClientGameTest}; Bilder in build/run/clientGameTest/screenshots.
 */
public class MenuClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext ctx) {
		// 26.4 zeichnet mit Vulkan und kann beim Ändern der Fenstergröße abstürzen (auch ohne diese Mod)
		boolean resizable = !FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion()
				.getFriendlyString().startsWith("26.4");
		if (resizable) ctx.getInput().resizeWindow(1280, 720);
		ctx.runOnClient(mc -> PresetFiles.delete("My Preset"));

		TestWorldSave save;
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			save = world.getWorldSave();
			TestServerContext server = world.getServer();
			server.runCommand("supersettings reset"); // die Testwelt startet mit eigenen Spielregeln
			server.runCommand("time set noon");
			ctx.waitTicks(40);
			menu(ctx, server);
			presets(ctx, server);
			viewOnly(ctx, server);
			pauseMenu(ctx);
			if (resizable) {
				// 640x480 bei Maßstab 2 = 320x240, die kleinste Fläche, die Minecraft kennt
				ctx.getInput().resizeWindow(640, 480);
				openMenu(ctx);
				shot(ctx, "menu-10-small");
				checkLayout(ctx);
				ctx.getInput().resizeWindow(1280, 720);
				close(ctx);
			}
			realSpawning(ctx, server);
			german(ctx);
			server.runCommand("supersettings set max_hearts 14");
			server.runCommand("supersettings set mob.bat 0");
			server.runCommand("supersettings set weather rain");
			server.runCommand("supersettings set keep_inventory true");
			ctx.waitTicks(5);
		}
		// Welt schließen und neu laden: alles noch da?
		try (TestSingleplayerContext world = save.open()) {
			ctx.waitTicks(20);
			String now = world.getServer().computeOnServer(s -> new java.util.TreeMap<>(SettingsManager.values().changed()) + " "
					+ s.getPlayerList().getPlayers().getFirst().getMaxHealth() + " " + s.getWeatherData().isRaining());
			check(now.equals("{keep_inventory=1, max_hearts=14, mob.bat=0, weather=2} 28.0 true"), "Nach dem Neuladen: " + now);
			System.out.println("[Test] Neu geladen: " + now);
		}
		newWorld(ctx);
		draft(ctx);
	}

	// ---- Menü in der Welt ----

	private static void menu(ClientGameTestContext ctx, TestServerContext server) {
		check(ctx.computeOnClient(mc -> ClientState.server != null && SuperSettingsClient.versionMessage(ClientState.server) == null),
				"Versionsvergleich mit dem eigenen Server schlägt fehl");
		openMenu(ctx);
		shot(ctx, "menu-01-monsters");
		checkLayout(ctx);

		// Schwierigkeits-Modus per Klick
		click(ctx, t -> t.equals("Hard"));
		server.waitFor(s -> SettingsManager.values().changed().size() > 3, 40);
		ctx.waitTicks(5);
		shot(ctx, "menu-02-hard");

		// Einzelne Änderung -> "Custom"
		click(ctx, t -> t.startsWith("Player"));
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> ClientState.data.changed().containsKey("keep_inventory")) == false, "Hard ändert keep_inventory");
		dragSlider(ctx, t -> t.equals("10 ❤"), 1.0);
		server.waitFor(s -> value("max_hearts") == 100, 40);
		ctx.waitTicks(5);
		shot(ctx, "menu-03-player-custom");

		// ↺ setzt genau diese Einstellung zurück
		clickResetNextTo(ctx, "100 ❤");
		server.waitFor(s -> value("max_hearts") == 10, 40);

		click(ctx, t -> t.startsWith("World"));
		ctx.waitTicks(3);
		shot(ctx, "menu-04-world");
		checkLayout(ctx);

		// Suche über alle Reiter
		ctx.runOnClient(mc -> focusSearch(mc.gui.screen()));
		ctx.getInput().typeChars("creeper");
		ctx.waitTicks(5);
		shot(ctx, "menu-05-search");
		check(ctx.computeOnClient(mc -> texts(mc.gui.screen())).stream().anyMatch(t -> t.equals("100 %") || t.equals("100%")), "Suche findet den Creeper-Regler nicht");
		// Creeper mit dem Schalter davor ausschalten
		click(ctx, t -> t.equals("ON"));
		server.waitFor(s -> value("mob.creeper") == 0, 40);
		ctx.waitTicks(5);
		shot(ctx, "menu-06-creeper-off");
		// J beim Tippen schreibt, statt zu schließen
		ctx.runOnClient(mc -> focusSearch(mc.gui.screen()));
		ctx.getInput().pressKey(SuperSettingsClient.openMenuKey);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof SettingsScreen), "J in der Suche schließt das Menü");

		// Reiter zurücksetzen betrifft nur diesen Reiter
		click(ctx, t -> t.startsWith("Monsters"));
		ctx.waitTicks(2);
		click(ctx, t -> t.equals("Reset tab"));
		server.waitFor(s -> value("mob.creeper") == 100 && value("monster_health") == 100, 40);

		// Scrollen mit dem Mausrad bis ganz unten
		ctx.getInput().setCursorPos(center(ctx)[0], center(ctx)[1]);
		for (int i = 0; i < 60; i++) ctx.getInput().scroll(-1);
		ctx.waitTicks(3);
		shot(ctx, "menu-07-scrolled");
		checkLayout(ctx);

		// J schließt das Menü wieder
		ctx.getInput().pressKey(SuperSettingsClient.openMenuKey);
		ctx.waitFor(mc -> mc.gui.screen() == null, 40);
		server.runCommand("supersettings reset");
		ctx.waitFor(mc -> ClientState.data.changed().isEmpty(), 40);
	}

	private static void presets(ClientGameTestContext ctx, TestServerContext server) {
		server.runCommand("supersettings set xp_multiplier 500");
		server.runCommand("supersettings set mob.spider 300");
		openMenu(ctx);
		click(ctx, t -> t.equals("My presets"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof PresetScreen, 40);
		ctx.runOnClient(mc -> focusSearch(mc.gui.screen()));
		ctx.getInput().typeChars("My Preset");
		ctx.waitTicks(2);
		click(ctx, t -> t.equals("Save"));
		ctx.waitFor(mc -> ClientState.data.presets().contains("My Preset"), 40);
		ctx.waitTicks(3);
		shot(ctx, "menu-08-own-presets");
		click(ctx, t -> t.equals("Back"));
		ctx.waitTicks(3);

		// "Normal" überschreibt eigene Werte -> erst nach Rückfrage
		click(ctx, t -> t.equals("Normal"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof ConfirmScreen, 40);
		check(server.computeOnServer(s -> value("xp_multiplier")) == 500, "Preset ohne Rückfrage angewendet");
		shot(ctx, "menu-08b-confirm");
		ctx.waitTicks(25);
		click(ctx, t -> t.equals("Yes"));
		server.waitFor(s -> SettingsManager.values().changed().isEmpty(), 40);
		ctx.waitFor(mc -> mc.gui.screen() instanceof SettingsScreen, 40);

		click(ctx, t -> t.equals("My presets"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof PresetScreen, 40);
		click(ctx, t -> t.equals("Load"));
		server.waitFor(s -> value("xp_multiplier") == 500 && value("mob.spider") == 300, 40);
		ctx.waitTicks(5);
		close(ctx);
		server.runCommand("supersettings reset");
		ctx.waitFor(mc -> ClientState.data.changed().isEmpty(), 40);
	}

	/** Ohne Rechte: alles sichtbar, nichts änderbar. Und die Meldung bei falscher Version. */
	private static void viewOnly(ClientGameTestContext ctx, TestServerContext server) {
		openMenu(ctx);
		ctx.runOnClient(mc -> ClientState.update(new Payloads.Sync(Map.of("max_hearts", 15), List.of(), false, false, false)));
		ctx.waitTicks(3);
		shot(ctx, "menu-09-view-only");
		check(ctx.computeOnClient(mc -> {
			for (GuiEventListener l : mc.gui.screen().children()) {
				if (l instanceof AbstractWidget w && w.active && (w instanceof AbstractSliderButton || w.getMessage().getString().equals("Hard"))) return false;
			}
			return true;
		}), "Ohne Rechte ist trotzdem etwas bedienbar");
		close(ctx);
		String msg = ctx.computeOnClient(mc -> SuperSettingsClient.versionMessage(new Payloads.Hello(99, "9.9.9")).getString());
		check(msg.contains("9.9.9") && msg.contains(SuperSettings.version()), "Meldung bei falscher Version: " + msg);
		check(ctx.computeOnClient(mc -> SuperSettingsClient.versionMessage(new Payloads.Hello(Payloads.PROTOCOL, "0.0.1"))) != null, "Andere Version wird nicht gemeldet");
	}

	private static void pauseMenu(ClientGameTestContext ctx) {
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitFor(mc -> mc.gui.screen() instanceof PauseScreen, 40);
		ctx.waitTicks(3);
		shot(ctx, "menu-11-pause");
		click(ctx, t -> t.equals("SuperSettings"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof SettingsScreen, 40);
		click(ctx, t -> t.equals("Done"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof PauseScreen, 40);
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitFor(mc -> mc.gui.screen() == null, 40);
	}

	/** Echte Nacht im echten Spiel: nur Creeper erlaubt, Cap 20. */
	private static void realSpawning(ClientGameTestContext ctx, TestServerContext server) {
		server.runCommand("gamemode creative @a");
		server.runCommand("difficulty normal");
		server.runCommand("time set midnight");
		server.runCommand("supersettings set cap_monster 20");
		server.runOnServer(s -> {
			for (var e : de.supersettings.Settings.all()) if (e.mob != null) SettingsManager.set(Map.of(e.id, e.mob == EntityTypes.CREEPER ? 500 : 0));
		});
		// discard statt /kill: Schleime würden sich sonst teilen und das Cap füllen
		server.runOnServer(s -> {
			List<Mob> old = new java.util.ArrayList<>();
			for (var e : s.overworld().getAllEntities()) if (e instanceof Mob m) old.add(m);
			old.forEach(Mob::discard);
		});
		ctx.waitTicks(400);
		int[] n = server.computeOnServer(s -> {
			int creepers = 0, others = 0;
			for (var e : s.overworld().getAllEntities()) {
				if (!(e instanceof Mob) || !e.isAlive()) continue;
				if (e.getType() == EntityTypes.CREEPER) creepers++;
				else if (e.getType().getCategory() != MobCategory.MISC) others++;
			}
			return new int[]{creepers, others};
		});
		System.out.println("[Test] Creeper " + n[0] + ", andere " + n[1]);
		check(n[0] >= 12 && n[0] <= 26, "Cap 20 im echten Spiel: " + n[0] + " Creeper");
		check(n[1] == 0, "Abgeschaltete Mobs sind gespawnt: " + n[1]);
		server.runCommand("supersettings reset");
		server.runCommand("gamemode creative @a");
		ctx.waitTicks(5);
	}

	private static void german(ClientGameTestContext ctx) {
		language(ctx, "de_de", "Fertig");
		openMenu(ctx);
		for (String tab : new String[]{"Monster", "Spieler", "Welt"}) {
			if (!tab.equals("Monster")) click(ctx, t -> t.startsWith(tab)); // der erste Reiter ist schon offen
			ctx.waitTicks(5);
			shot(ctx, "menu-12-de-" + tab.toLowerCase(Locale.ROOT));
		}
		// Tooltip
		ctx.getInput().setCursorPos(center(ctx)[0] * 0.3, center(ctx)[1] * 0.95);
		ctx.waitTicks(5);
		shot(ctx, "menu-13-de-tooltip");
		close(ctx);
		language(ctx, "en_us", "Done");
	}

	private static void language(ClientGameTestContext ctx, String code, String done) {
		ctx.runOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> mc.gui.overlay() == null && SuperSettings.t("menu.done").getString().equals(done), 1200);
	}

	// ---- Neue Welt erstellen ----

	private static void newWorld(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> CreateWorldScreen.openFresh(mc, () -> mc.gui.setScreen(new TitleScreen())));
		ctx.waitFor(mc -> mc.gui.screen() instanceof CreateWorldScreen, 400);
		ctx.waitTicks(5);
		click(ctx, t -> t.equals("More"));
		ctx.waitTicks(5);
		shot(ctx, "menu-14-new-world");
		click(ctx, t -> t.equals("SuperSettings"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof SettingsScreen, 40);
		click(ctx, t -> t.equals("Super Easy"));
		ctx.waitTicks(3);
		click(ctx, t -> t.startsWith("Player"));
		ctx.waitTicks(3);
		shot(ctx, "menu-15-new-world-settings");
		click(ctx, t -> t.equals("Done"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof CreateWorldScreen, 40);
		click(ctx, t -> t.equals("Create New World"));
		ctx.waitFor(mc -> mc.player != null && mc.level != null && ClientState.data != null, 2400);
		ctx.waitTicks(20);
		String now = ctx.computeOnClient(mc -> {
			MinecraftServer s = mc.getSingleplayerServer();
			// Direkt lesen: die Testumgebung hält den Server-Thread in diesem Moment an
			return String.valueOf(de.supersettings.Preset.match(SettingsManager.values().changed()))
					+ " " + value("keep_inventory") + " " + s.getPlayerList().getPlayers().getFirst().getMaxHealth();
		});
		check(now.equals("SUPER_EASY 1 40.0"), "Vorlage kam nicht in der neuen Welt an: " + now);
		ctx.runOnClient(mc -> mc.gui.setScreen(null));
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.network.chat.Component.empty()));
		ctx.waitFor(mc -> mc.level == null && mc.getSingleplayerServer() == null && !(mc.gui.screen() == null), 1200);
		ctx.waitTicks(5);
	}

	/** Ohne Welt (über Mod Menu): Entwurf bearbeiten und als Preset speichern. */
	private static void draft(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> mc.gui.setScreen(new TitleScreen()));
		ctx.waitTicks(5);
		if (FabricLoader.getInstance().isModLoaded("modmenu")) { // mit -Pmodmenu
			ctx.runOnClient(mc -> mc.gui.setScreen(modMenuScreen(mc.gui.screen())));
			System.out.println("[Test] Mod Menu öffnet das Menü");
		} else {
			ctx.runOnClient(mc -> mc.gui.setScreen(SuperSettingsClient.createMenu(mc.gui.screen())));
		}
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof SettingsScreen), "Das Menü ist nicht offen");
		ctx.waitTicks(5);
		click(ctx, t -> t.equals("Chaos"));
		ctx.waitTicks(3);
		shot(ctx, "menu-16-draft");
		click(ctx, t -> t.equals("My presets"));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> focusSearch(mc.gui.screen()));
		ctx.getInput().typeChars("My Preset");
		ctx.waitTicks(2);
		click(ctx, t -> t.equals("Save")); // gibt es schon -> Rückfrage
		ctx.waitFor(mc -> mc.gui.screen() instanceof ConfirmScreen, 40);
		ctx.waitTicks(25);
		click(ctx, t -> t.equals("Yes"));
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> de.supersettings.Preset.match(PresetFiles.load("My Preset")) == de.supersettings.Preset.CHAOS), "Entwurf nicht gespeichert");
		click(ctx, t -> t.equals("Delete"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof ConfirmScreen, 40);
		ctx.waitTicks(25);
		click(ctx, t -> t.equals("Yes"));
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> !PresetFiles.list().contains("My Preset")), "Preset nicht gelöscht");
		ctx.runOnClient(mc -> mc.gui.setScreen(new TitleScreen()));
	}

	// ======================================================================

	private static void check(boolean ok, String msg) {
		if (!ok) throw new AssertionError(msg);
	}

	/** Was Mod Menu beim Klick auf das Zahnrad öffnet. */
	private static Screen modMenuScreen(Screen parent) {
		try {
			return (Screen) Class.forName("com.terraformersmc.modmenu.ModMenu").getMethod("getConfigScreen", String.class, Screen.class)
					.invoke(null, SuperSettings.MOD_ID, parent);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static int value(String id) {
		return TestUtil.get(id);
	}

	private static void openMenu(ClientGameTestContext ctx) {
		ctx.getInput().pressKey(SuperSettingsClient.openMenuKey);
		ctx.waitFor(mc -> mc.gui.screen() instanceof SettingsScreen && ClientState.data != null, 40);
		ctx.waitTicks(5);
	}

	private static void close(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> mc.gui.setScreen(null));
		ctx.waitTicks(2);
	}

	private static void focusSearch(Screen s) {
		for (GuiEventListener l : s.children()) if (l instanceof EditBox) s.setFocused(l);
	}

	/** Alle Knöpfe, auch verschachtelte (die Reiter in "Neue Welt erstellen"). */
	private static List<AbstractWidget> widgets(ContainerEventHandler parent) {
		List<AbstractWidget> out = new java.util.ArrayList<>();
		for (GuiEventListener l : parent.children()) {
			if (l instanceof AbstractWidget w) out.add(w);
			if (l instanceof ContainerEventHandler c) out.addAll(widgets(c));
		}
		return out;
	}

	private static List<String> texts(Screen s) {
		return widgets(s).stream().map(w -> w.getMessage().getString()).toList();
	}

	private static double[] center(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> new double[]{mc.getWindow().getScreenWidth() / 2.0, mc.getWindow().getScreenHeight() / 2.0});
	}

	/** Nichts ragt aus dem Fenster, und keine zwei Knöpfe überlappen sich. */
	private static void checkLayout(ClientGameTestContext ctx) {
		String problem = ctx.computeOnClient(mc -> {
			Screen s = mc.gui.screen();
			List<AbstractWidget> ws = s.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).toList();
			for (int i = 0; i < ws.size(); i++) {
				AbstractWidget a = ws.get(i);
				if (a.getX() < 0 || a.getY() < 0 || a.getRight() > s.width || a.getBottom() > s.height) return "\"" + a.getMessage().getString() + "\" ragt aus dem Fenster";
				for (int j = i + 1; j < ws.size(); j++) {
					AbstractWidget b = ws.get(j);
					if (a.getX() < b.getRight() && b.getX() < a.getRight() && a.getY() < b.getBottom() && b.getY() < a.getBottom()) {
						return "\"" + a.getMessage().getString() + "\" überlappt \"" + b.getMessage().getString() + "\"";
					}
				}
			}
			return "";
		});
		check(problem.isEmpty(), "Layout: " + problem);
	}

	private static void shot(ClientGameTestContext ctx, String name) {
		ctx.runOnClient(mc -> mc.gui.toastManager().clear());
		ctx.waitTick();
		ctx.takeScreenshot(name);
	}

	private static double[] find(ClientGameTestContext ctx, Predicate<AbstractWidget> test, double at) {
		double[] p = ctx.computeOnClient(mc -> {
			for (AbstractWidget w : widgets(mc.gui.screen())) {
				if (w.active && CompatScreen.isVisible(w) && test.test(w)) {
					double sc = mc.getWindow().getGuiScale();
					return new double[]{(w.getX() + 1 + (w.getWidth() - 2) * at) * sc, (w.getY() + w.getHeight() / 2.0) * sc};
				}
			}
			return null;
		});
		check(p != null, "Knopf nicht gefunden: " + ctx.computeOnClient(mc -> mc.gui.screen() + " " + texts(mc.gui.screen())));
		return p;
	}

	/** Klickt den ersten aktiven Knopf mit passendem Text – wie ein Spieler mit der Maus. */
	private static void click(ClientGameTestContext ctx, Predicate<String> text) {
		clickAt(ctx, find(ctx, w -> text.test(w.getMessage().getString()), 0.5));
	}

	private static void clickAt(ClientGameTestContext ctx, double[] p) {
		ctx.getInput().setCursorPos(p[0], p[1]);
		ctx.waitTick();
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
	}

	/** Regler mit gedrückter Maustaste bis zur Stelle 0..1 ziehen. */
	private static void dragSlider(ClientGameTestContext ctx, Predicate<String> text, double to) {
		double[] from = find(ctx, w -> w instanceof AbstractSliderButton && text.test(w.getMessage().getString()), 0.3);
		double[] end = find(ctx, w -> w instanceof AbstractSliderButton && text.test(w.getMessage().getString()), to);
		ctx.getInput().setCursorPos(from[0], from[1]);
		ctx.waitTick();
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		ctx.getInput().setCursorPos((from[0] + end[0]) / 2, end[1]);
		ctx.waitTicks(3);
		ctx.getInput().setCursorPos(end[0], end[1]);
		ctx.waitTicks(3);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
	}

	private static void clickResetNextTo(ClientGameTestContext ctx, String sliderText) {
		int y = ctx.computeOnClient(mc -> mc.gui.screen().children().stream().filter(AbstractSliderButton.class::isInstance)
				.map(AbstractWidget.class::cast).filter(w -> w.getMessage().getString().equals(sliderText)).findFirst().orElseThrow().getY());
		clickAt(ctx, find(ctx, w -> w.getY() == y && w.getMessage().getString().startsWith("Reset to default"), 0.5));
	}
}
