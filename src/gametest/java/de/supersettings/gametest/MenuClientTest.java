package de.supersettings.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
import de.supersettings.client.WorldTemplateHolder;
import de.supersettings.client.compat.CompatScreen;
import de.supersettings.client.screen.BigChestScreen;
import de.supersettings.client.screen.PresetScreen;
import de.supersettings.client.screen.SettingsScreen;
import de.supersettings.net.Payloads;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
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
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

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
		ctx.runOnClient(mc -> {
			PresetFiles.delete("My Preset");
			PresetFiles.delete("Dropped one");
		});

		TestWorldSave save;
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			save = world.getWorldSave();
			TestServerContext server = world.getServer();
			server.runCommand("supersettings reset"); // die Testwelt startet mit eigenen Spielregeln
			server.runCommand("time set noon");
			ctx.waitTicks(40);
			menu(ctx, server);
			presets(ctx, server);
			experimental(ctx, server);
			chests(ctx, server, resizable);
			viewOnly(ctx, server);
			pauseMenu(ctx);
			if (resizable) {
				// 640x480 bei Maßstab 2 = 320x240, die kleinste Fläche, die Minecraft kennt
				ctx.getInput().resizeWindow(640, 480);
				openMenu(ctx);
				shot(ctx, "menu-10-small"); // noch im Reiter Inventar
				checkLayout(ctx);
				click(ctx, t -> t.startsWith("Monsters"));
				ctx.waitTicks(2);
				shot(ctx, "menu-10b-small-monsters");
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
		newWorld(ctx, resizable);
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

		// Scrollbalken des Menüs ganz nach oben ziehen: die erste Zeile ist wieder da
		List<String> below = ctx.computeOnClient(mc -> texts(mc.gui.screen()));
		double[] bar = ctx.computeOnClient(mc -> {
			double g = mc.getWindow().getGuiScale();
			Screen s = mc.gui.screen();
			int right = (s.width + Math.min(s.width - 16, 480)) / 2;
			return new double[]{(right - 3) * g, (s.height - 45) * g, 100 * g};
		});
		drag(ctx, bar[0], bar[1], bar[2]);
		check(!ctx.computeOnClient(mc -> texts(mc.gui.screen())).equals(below), "Scrollbalken des Menüs wirkt nicht");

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
		checkLayout(ctx);
		share(ctx);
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

	/** Export in die Zwischenablage, Import von dort und per Datei, Rückfrage bei gleichem Namen. */
	private static void share(ClientGameTestContext ctx) {
		click(ctx, t -> t.equals("Export"));
		ctx.waitFor(mc -> mc.keyboardHandler.getClipboard().contains("\"xp_multiplier\": 500"), 40);
		ctx.waitTicks(2);
		shot(ctx, "share-01-exported");
		click(ctx, t -> t.equals("Delete"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof ConfirmScreen, 40);
		ctx.waitTicks(25);
		click(ctx, t -> t.equals("Yes"));
		ctx.waitFor(mc -> !ClientState.data.presets().contains("My Preset"), 40);
		ctx.waitTicks(3);
		click(ctx, t -> t.equals("Import"));
		ctx.waitFor(mc -> ClientState.data.presets().contains("My Preset"), 40);
		ctx.waitTicks(3);
		shot(ctx, "share-02-imported");
		// Gibt es den Namen schon, wird gefragt
		click(ctx, t -> t.equals("Import"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof ConfirmScreen, 40);
		ctx.waitTicks(25);
		click(ctx, t -> t.equals("No"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof PresetScreen, 40);
		ctx.runOnClient(mc -> mc.keyboardHandler.setClipboard("hallo"));
		click(ctx, t -> t.equals("Import"));
		ctx.waitTicks(2);
		shot(ctx, "share-03-failed");
		check(ctx.computeOnClient(mc -> ClientState.data.presets()).equals(List.of("My Preset")), "Unsinn wurde importiert");
		// Zwei Dateien auf das Fenster ziehen, eine davon ist kein Preset
		ctx.runOnClient(mc -> {
			try {
				Path dir = Files.createTempDirectory("supersettings-test");
				Path good = Files.writeString(dir.resolve("Dropped one.json"), "{\"format\":1,\"settings\":{\"max_hearts\":20}}");
				Path bad = Files.writeString(dir.resolve("other.json"), "[]");
				mc.gui.screen().onFilesDrop(List.of(bad, good));
				Files.delete(good);
				Files.delete(bad);
				Files.delete(dir);
			} catch (IOException e) {
				throw new AssertionError(e);
			}
		});
		ctx.waitFor(mc -> ClientState.data.presets().contains("Dropped one"), 40);
		check(ctx.computeOnClient(mc -> PresetFiles.load("Dropped one")).equals(Map.of("max_hearts", 20)), "Datei falsch importiert");
		ctx.runOnClient(mc -> PresetFiles.delete("Dropped one"));
	}

	/** Reiter Inventar: Warnung und Rückfrage vor allem Experimentellen. */
	private static void experimental(ClientGameTestContext ctx, TestServerContext server) {
		openMenu(ctx);
		click(ctx, t -> t.startsWith("Loot"));
		ctx.waitTicks(3);
		shot(ctx, "exp-01-loot");
		click(ctx, t -> t.startsWith("Combat"));
		ctx.waitTicks(3);
		shot(ctx, "exp-02-combat");
		click(ctx, t -> t.startsWith("Inventory"));
		ctx.waitTicks(3);
		shot(ctx, "exp-03-inventory");
		checkLayout(ctx);
		// Über 64 kommt schon beim normalen Regler ein Hinweis
		dragSlider(ctx, t -> t.equals("64"), 1.0);
		server.waitFor(s -> value("stack_size") == 99, 40);
		ctx.waitTicks(5);
		shot(ctx, "exp-03b-stack-hint");
		server.runCommand("supersettings reset");
		ctx.waitTicks(5);

		ctx.getInput().setCursorPos(center(ctx)[0], center(ctx)[1]);
		for (int i = 0; i < 10; i++) ctx.getInput().scroll(-1);
		ctx.waitTicks(3);

		// "Nein" lässt alles, wie es war
		dragSlider(ctx, t -> t.equals("3 rows"), 1.0);
		ctx.waitFor(mc -> mc.gui.screen() instanceof ConfirmScreen, 40);
		shot(ctx, "exp-04-confirm");
		ctx.waitTicks(25);
		click(ctx, t -> t.equals("No"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof SettingsScreen, 40);
		ctx.waitTicks(5);
		check(server.computeOnServer(s -> value("chest_rows")) == 3 && !has(ctx, "6 rows"), "Nein hat trotzdem geändert");
		dragSlider(ctx, t -> t.equals("3 rows"), 1.0);
		yes(ctx);
		server.waitFor(s -> value("chest_rows") == 6, 40);

		// Großer Regler erst nach dem Schalter
		ctx.getInput().setCursorPos(center(ctx)[0], center(ctx)[1]);
		check(ctx.computeOnClient(mc -> widgets(mc.gui.screen()).stream().noneMatch(w -> w.active && w.getMessage().getString().equals("200"))), "Großer Regler ist ohne Schalter bedienbar");
		click(ctx, t -> t.equals("OFF"));
		yes(ctx);
		server.waitFor(s -> value("big_stacks") == 1, 40);
		ctx.waitTicks(5);
		dragSlider(ctx, t -> t.equals("200"), 1.0);
		server.waitFor(s -> value("big_stack_size") == 999, 40);
		ctx.waitTicks(5);
		shot(ctx, "exp-05-on");
		click(ctx, t -> t.startsWith("Generation"));
		ctx.waitTicks(3);
		shot(ctx, "gen-01");
		checkLayout(ctx);
		// Ein Modus lässt Experimentelles stehen, "Alles zurücksetzen" nicht
		click(ctx, t -> t.equals("Hard"));
		server.waitFor(s -> SettingsManager.values().changed().size() > 5, 40);
		check(server.computeOnServer(s -> value("chest_rows")) == 6, "Hard hat die Kistengröße geändert");
		ctx.waitTicks(3);
		click(ctx, t -> t.equals("Reset all"));
		yes(ctx);
		server.waitFor(s -> SettingsManager.values().changed().isEmpty(), 40);
		ctx.waitTicks(3);
		close(ctx);
	}

	private static void yes(ClientGameTestContext ctx) {
		ctx.waitFor(mc -> mc.gui.screen() instanceof ConfirmScreen, 40);
		ctx.waitTicks(25);
		click(ctx, t -> t.equals("Yes"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof SettingsScreen, 40);
		ctx.waitTicks(3);
	}

	/** Doppelkiste mit 12 Reihen: scrollen, Items ganz unten mit der Maus bewegen. Dazu Shulker-Kiste und große Zahlen. */
	private static void chests(ClientGameTestContext ctx, TestServerContext server, boolean resizable) {
		server.runCommand("supersettings set chest_rows 6 confirm");
		server.runCommand("supersettings set shulker_rows 5 confirm");
		server.runCommand("supersettings set big_stacks true confirm");
		server.runCommand("supersettings set big_stack_size 999");
		server.runCommand("clear @a");
		server.runOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			p.getInventory().setItem(0, new ItemStack(Items.DIRT, 999));
			p.getInventory().setItem(1, new ItemStack(Items.TORCH, 128));
			p.getInventory().setItem(2, new ItemStack(Items.IRON_INGOT, 64));
			p.getInventory().setItem(3, new ItemStack(Items.BREAD, 5));
			BlockState half = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
			BlockPos a = p.blockPosition().offset(2, 0, 0), b = a.relative(ChestBlock.getConnectedDirection(half.setValue(ChestBlock.TYPE, ChestType.LEFT)));
			int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
			s.overworld().setBlock(a, half.setValue(ChestBlock.TYPE, ChestType.LEFT), flags);
			s.overworld().setBlock(b, half.setValue(ChestBlock.TYPE, ChestType.RIGHT), flags);
			p.openMenu(s.overworld().getBlockState(a).getMenuProvider(s.overworld(), a));
			Container c = ((ChestMenu) p.containerMenu).getContainer();
			for (int i = 0; i < 100; i++) c.setItem(i, new ItemStack(i % 3 == 0 ? Items.COBBLESTONE : i % 3 == 1 ? Items.OAK_LOG : Items.ARROW, i * 10 + 1));
			c.setItem(107, new ItemStack(Items.DIAMOND, 777));
		});
		ctx.waitFor(mc -> mc.gui.screen() instanceof BigChestScreen, 40);
		ctx.waitTicks(5);
		shot(ctx, "chest-01-double-top");
		ctx.getInput().setCursorPos(center(ctx)[0], center(ctx)[1] * 0.6);
		for (int i = 0; i < 12; i++) ctx.getInput().scroll(-1);
		ctx.waitTicks(3);
		shot(ctx, "chest-02-double-bottom");
		// Den letzten Platz nehmen und in das Inventar legen (Leiste, Platz 5)
		clickAt(ctx, slotAt(ctx, 107));
		ctx.waitTicks(3);
		check(server.computeOnServer(s -> carried(s)).equals("777 diamond"), "Letzter Platz nicht erreichbar: " + server.computeOnServer(s -> carried(s)));
		shot(ctx, "chest-03-carried");
		clickAt(ctx, slotAt(ctx, 108 + 27 + 4));
		ctx.waitTicks(3);
		check(server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().getItem(4).getCount()) == 777, "Diamanten nicht im Inventar");

		if (ctx.computeOnClient(mc -> !shown(mc.gui.screen(), 0))) {
			// Scrollbalken nach oben ziehen
			double[] bar = ctx.computeOnClient(mc -> {
				double g = mc.getWindow().getGuiScale();
				int left = (mc.gui.screen().width - 194) / 2, rows = Math.clamp((mc.gui.screen().height - 118) / 18, 3, 12), top = (mc.gui.screen().height - 114 - rows * 18) / 2;
				return new double[]{(left + 178) * g, (top + 18 + rows * 18 - 10) * g, (top + 20) * g};
			});
			drag(ctx, bar[0], bar[1], bar[2]);
			check(ctx.computeOnClient(mc -> shown(mc.gui.screen(), 0) && !shown(mc.gui.screen(), 107)), "Scrollbalken wirkt nicht");
			System.out.println("[Test] Scrollbalken geprüft");
		}
		if (resizable) {
			ctx.getInput().resizeWindow(640, 480);
			ctx.waitTicks(5);
			shot(ctx, "chest-04-small");
			// Viel Platz: alle zwölf Reihen ohne Scrollen
			ctx.getInput().resizeWindow(1280, 1000);
			ctx.runOnClient(mc -> mc.options.guiScale().set(2));
			ctx.waitTicks(10);
			shot(ctx, "chest-05-large");
			check(ctx.computeOnClient(mc -> shown(mc.gui.screen(), 0) && shown(mc.gui.screen(), 107)), "Großes Fenster zeigt nicht alle Reihen");
			ctx.runOnClient(mc -> mc.options.guiScale().set(0));
			ctx.getInput().resizeWindow(1280, 720);
			ctx.waitTicks(5);
		}
		// Eine Änderung der Größe schließt die offene Kiste
		server.runCommand("supersettings set chest_rows 3");
		ctx.waitFor(mc -> mc.gui.screen() == null, 40);

		server.runOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			BlockPos a = p.blockPosition().offset(0, 0, 2);
			s.overworld().setBlockAndUpdate(a, Blocks.SHULKER_BOX.defaultBlockState());
			ShulkerBoxBlockEntity box = (ShulkerBoxBlockEntity) s.overworld().getBlockEntity(a);
			for (int i = 0; i < 45; i++) box.setItem(i, new ItemStack(Items.GOLD_INGOT, 100 + i));
			p.openMenu(box);
		});
		ctx.waitFor(mc -> mc.gui.screen() instanceof BigChestScreen, 40);
		ctx.waitTicks(5);
		shot(ctx, "chest-06-shulker");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitFor(mc -> mc.gui.screen() == null, 40);

		// Angriffspause aus: auf dem Client ist der Schlag immer voll geladen
		server.runCommand("supersettings set attack_cooldown false");
		ctx.waitTicks(5);
		check(ctx.computeOnClient(mc -> {
			mc.player.resetAttackStrengthTicker();
			return mc.player.getAttackStrengthScale(0);
		}) == 1, "Angriffspause gilt auf dem Client noch");
		shot(ctx, "chest-07-hotbar");
		server.runCommand("clear @a");
		server.runCommand("supersettings reset");
		ctx.waitFor(mc -> ClientState.data.changed().isEmpty(), 40);
	}

	private static String carried(MinecraftServer s) {
		ItemStack i = s.getPlayerList().getPlayers().getFirst().containerMenu.getCarried();
		return i.getCount() + " " + BuiltInRegistries.ITEM.getKey(i.getItem()).getPath();
	}

	private static boolean shown(Screen s, int slot) {
		return ((BigChestScreen) s).getMenu().slots.get(slot).y >= 0;
	}

	/** Fensterkoordinaten eines Platzes; die Maße sind hier absichtlich noch einmal von Hand gerechnet. */
	private static double[] slotAt(ClientGameTestContext ctx, int slot) {
		return ctx.computeOnClient(mc -> {
			Screen s = mc.gui.screen();
			int rows = Math.clamp((s.height - 118) / 18, 3, 12), w = rows < 12 ? 194 : 176;
			Slot sl = ((BigChestScreen) s).getMenu().slots.get(slot);
			double g = mc.getWindow().getGuiScale();
			return new double[]{((s.width - w) / 2 + sl.x + 8) * g, ((s.height - 114 - rows * 18) / 2 + sl.y + 8) * g};
		});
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
		if (has(ctx, "Monster") && !ctx.computeOnClient(mc -> widgets(mc.gui.screen()).stream().anyMatch(w -> !w.active && w.getMessage().getString().equals("Monster")))) {
			click(ctx, t -> t.equals("Monster"));
		}
		for (String tab : new String[]{"Monster", "Spieler", "Welt", "Loot", "Kampf", "Inventar", "Generierung"}) {
			if (!tab.equals("Monster")) click(ctx, t -> t.startsWith(tab)); // der erste Reiter ist schon offen
			ctx.waitTicks(5);
			shot(ctx, "menu-12-de-" + tab.toLowerCase(Locale.ROOT));
			checkLayout(ctx);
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

	/** Werte in dem Moment, in dem die erste Welt lädt, also vor dem ersten Chunk. */
	private static volatile String atGeneration = "";

	private static void newWorld(ClientGameTestContext ctx, boolean resizable) {
		ServerLevelEvents.LOAD.register((server, level) -> {
			if (level.dimension() == Level.OVERWORLD) atGeneration = value("max_hearts") + " " + value("spawn_monsters") + " " + value("monster_health");
		});
		openFresh(ctx);
		check(has(ctx, "SuperSettings: Normal") && draftValues(ctx).keySet().stream().allMatch("difficulty"::equals), "Frischer Bildschirm ist nicht Vanilla: " + draftValues(ctx));
		checkAllVisible(ctx);
		shot(ctx, "new-01-game-tab");

		// Unter "Mehr" gibt es keinen zweiten Eintrag
		click(ctx, t -> t.equals("More"));
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> texts(mc.gui.screen())).stream().noneMatch(t -> t.contains("SuperSettings")), "Doppelter Eintrag unter \"Mehr\"");
		shot(ctx, "new-02-more-tab");
		click(ctx, t -> t.equals("Game"));
		ctx.waitTicks(3);

		// Erste Seite bedienen
		click(ctx, t -> t.equals("Mode: Normal"));
		check(has(ctx, "SuperSettings: Hard"), "Modus schaltet nicht auf Hard");
		click(ctx, t -> t.equals("Monsters: More (90)"));
		click(ctx, t -> t.startsWith("Keep inventory"));
		dragSlider(ctx, t -> t.startsWith("Max"), 1.0);
		check(draftValues(ctx).get("max_hearts") == 100 && draftValues(ctx).get("spawn_monsters") == 0 && draftValues(ctx).get("keep_inventory") == 1,
				"Erste Seite schreibt falsch: " + draftValues(ctx));
		check(has(ctx, "SuperSettings: Hard + 3 changes") && has(ctx, "Monsters: Off"), "Hinweis fehlt: " + ctx.computeOnClient(mc -> texts(mc.gui.screen())));
		ctx.waitTicks(3);
		shot(ctx, "new-03-changed");

		// Moduswechsel fragt erst, "Nein" behält alles
		click(ctx, t -> t.equals("Mode: Hard (+3)"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof ConfirmScreen, 40);
		ctx.waitTicks(25);
		click(ctx, t -> t.equals("No"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof CreateWorldScreen, 40);
		check(has(ctx, "SuperSettings: Hard + 3 changes"), "Nein hat trotzdem geändert");

		// Großes Menü zeigt dieselben Werte, Änderungen dort landen auf der ersten Seite
		click(ctx, t -> t.equals("More settings…"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof SettingsScreen, 40);
		click(ctx, t -> t.startsWith("Player"));
		ctx.waitTicks(3);
		shot(ctx, "new-04-full-menu");
		checkLayout(ctx);
		dragSlider(ctx, t -> t.equals("100 ❤"), 0.0);
		click(ctx, t -> t.startsWith("World"));
		ctx.waitTicks(2);
		dragSlider(ctx, t -> t.equals("10 min"), 1.0);
		click(ctx, t -> t.equals("Done"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof CreateWorldScreen, 40);
		ctx.waitTicks(3);
		check(has(ctx, "SuperSettings: Hard + 4 changes") && ctx.computeOnClient(mc -> texts(mc.gui.screen())).stream().anyMatch(t -> t.endsWith(": 1 ❤"))
				&& ctx.computeOnClient(mc -> texts(mc.gui.screen())).stream().anyMatch(t -> t.endsWith(": 120 min")),
				"Menü und erste Seite sind nicht gleich: " + ctx.computeOnClient(mc -> texts(mc.gui.screen())));
		shot(ctx, "new-05-synced");
		small(ctx, resizable, "new-06-small");

		Map<String, Integer> chosen = draftValues(ctx);
		createAndLeave(ctx, chosen);
		check(atGeneration.equals("1 0 130"), "Beim Erzeugen galten noch andere Werte: " + atGeneration);

		// Neu erstellen: Auswahl wie ein Spieler in der Weltliste
		ctx.runOnClient(mc -> mc.gui.setScreen(new SelectWorldScreen(new TitleScreen())));
		ctx.waitFor(mc -> worldEntry(mc.gui.screen()) != null, 400);
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> {
			for (GuiEventListener l : mc.gui.screen().children()) if (l instanceof WorldSelectionList list) list.setSelected(worldEntry(mc.gui.screen()));
		});
		click(ctx, t -> t.equals("Re-Create"));
		ctx.waitFor(mc -> mc.gui.screen() instanceof CreateWorldScreen, 1200);
		ctx.waitTicks(5);
		check(draftValues(ctx).equals(chosen), "Neu erstellen: " + draftValues(ctx) + " statt " + chosen);
		check(has(ctx, "SuperSettings: Hard + 4 changes"), "Neu erstellen: Hinweis falsch");
		shot(ctx, "new-07-recreate");
		atGeneration = "";
		createAndLeave(ctx, chosen);
		check(atGeneration.equals("1 0 130"), "Neu erstellte Welt: " + atGeneration);

		// Danach ist eine ganz neue Welt wieder Vanilla
		openFresh(ctx);
		check(has(ctx, "SuperSettings: Normal"), "Werte der alten Welt sind in eine neue gerutscht");
		// Nach Chaos kommen die eigenen Presets (hier das aus presets())
		for (int i = 0; i < 4; i++) click(ctx, t -> t.startsWith("Mode: "));
		check(has(ctx, "Mode: My Preset") && draftValues(ctx).equals(ctx.computeOnClient(mc -> new java.util.TreeMap<>(PresetFiles.load("My Preset")))),
				"Eigenes Preset auf der ersten Seite: " + draftValues(ctx));
		language(ctx, "de_de", "Fertig");
		openFresh(ctx);
		click(ctx, t -> t.equals("Modus: Normal"));
		click(ctx, t -> t.startsWith("Inventar behalten"));
		check(has(ctx, "SuperSettings: Hard + 1 Änderung"), "Deutscher Hinweis fehlt");
		checkAllVisible(ctx);
		shot(ctx, "new-08-de");
		small(ctx, resizable, "new-09-de-small");
		language(ctx, "en_us", "Done");
		System.out.println("[Test] Neue Welt und Neu erstellen: " + chosen);
	}

	private static void openFresh(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> CreateWorldScreen.openFresh(mc, () -> mc.gui.setScreen(new TitleScreen())));
		ctx.waitFor(mc -> mc.gui.screen() instanceof CreateWorldScreen, 400);
		ctx.waitTicks(5);
	}

	/** 320x240. Wo das Fenster nicht verkleinert werden kann (26.4), bekommt nur der Bildschirm die kleine Fläche. */
	private static void small(ClientGameTestContext ctx, boolean resizable, String name) {
		if (resizable) ctx.getInput().resizeWindow(640, 480);
		else ctx.runOnClient(mc -> mc.gui.screen().resize(320, 240));
		ctx.waitTicks(5);
		checkAllVisible(ctx);
		shot(ctx, name);
		if (resizable) ctx.getInput().resizeWindow(1280, 720);
		else ctx.runOnClient(mc -> mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
		ctx.waitTicks(5);
		checkAllVisible(ctx);
	}

	/** Alle sechs Bedienelemente sind da, nichts überlappt, nichts ragt heraus. */
	private static void checkAllVisible(ClientGameTestContext ctx) {
		checkLayout(ctx);
		long n = ctx.computeOnClient(mc -> mc.gui.screen().children().stream()
				.filter(l -> l instanceof AbstractWidget w && CompatScreen.isVisible(w) && w.getHeight() == 20).count());
		check(n >= 12, "Es fehlen Bedienelemente, nur " + n + " sichtbar"); // 4 Vanilla + 6 eigene + 2 unten
	}

	private static boolean has(ClientGameTestContext ctx, String text) {
		return ctx.computeOnClient(mc -> texts(mc.gui.screen())).contains(text);
	}

	private static Map<String, Integer> draftValues(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> new java.util.TreeMap<>(((WorldTemplateHolder) mc.gui.screen()).supersettings$draft().changed()));
	}

	private static WorldSelectionList.WorldListEntry worldEntry(Screen s) {
		for (GuiEventListener l : s.children()) {
			if (l instanceof WorldSelectionList list) {
				for (var e : list.children()) if (e instanceof WorldSelectionList.WorldListEntry w) return w; // zuletzt gespielte zuerst
			}
		}
		return null;
	}

	private static void createAndLeave(ClientGameTestContext ctx, Map<String, Integer> expected) {
		click(ctx, t -> t.equals("Create New World"));
		ctx.waitFor(mc -> mc.player != null && mc.level != null && ClientState.data != null, 2400);
		ctx.waitTicks(20);
		// Direkt lesen: die Testumgebung hält den Server-Thread in diesem Moment an
		Map<String, Integer> now = ctx.computeOnClient(mc -> new java.util.TreeMap<>(SettingsManager.values().changed()));
		check(now.equals(expected), "In der neuen Welt: " + now + " statt " + expected);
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
			List<AbstractWidget> ws = s.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
					.filter(CompatScreen::isVisible).toList();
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

	/** Senkrecht ziehen (Scrollbalken). */
	private static void drag(ClientGameTestContext ctx, double x, double from, double to) {
		ctx.getInput().setCursorPos(x, from);
		ctx.waitTick();
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		ctx.getInput().setCursorPos(x, to);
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
