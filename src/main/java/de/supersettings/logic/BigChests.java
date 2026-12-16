package de.supersettings.logic;

import java.util.List;

import de.supersettings.SuperSettings;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * Größere Kisten. Jede Kiste hat intern immer Platz für {@link #SLOTS} Stapel; sichtbar sind die eingestellten
 * Reihen UND alle, in denen noch etwas liegt. Verkleinern kann deshalb nie etwas löschen: volle Reihen
 * verschwinden erst, wenn man sie ausgeräumt hat.
 */
public final class BigChests {
	private BigChests() {
	}

	public static final int MAX_ROWS = 6, SLOTS = MAX_ROWS * 9, MAX_DOUBLE_ROWS = 2 * MAX_ROWS;

	private static final List<MenuType<ChestMenu>> VANILLA = List.of(MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3,
			MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6);
	/** Doppelkisten mit 7 bis 12 Reihen (ungerade, wenn nur eine Hälfte noch volle Zusatzreihen hat). */
	@SuppressWarnings("unchecked")
	private static final MenuType<ChestMenu>[] DOUBLE = new MenuType[MAX_DOUBLE_ROWS + 1];
	/** Shulker-Kisten mit 4 bis 6 Reihen. */
	@SuppressWarnings("unchecked")
	private static final MenuType<ChestMenu>[] SHULKER = new MenuType[MAX_ROWS + 1];

	public static void init() {
		for (int rows = MAX_ROWS + 1; rows <= MAX_DOUBLE_ROWS; rows++) {
			int r = rows;
			DOUBLE[r] = register("chest_9x" + r, (id, inv) -> new ChestMenu(DOUBLE[r], id, inv, new SimpleContainer(9 * r), r));
		}
		for (int rows = 4; rows <= MAX_ROWS; rows++) {
			int r = rows;
			SHULKER[r] = register("shulker_box_9x" + r, (id, inv) -> new BigShulkerMenu(SHULKER[r], id, inv, new SimpleContainer(9 * r), r));
		}
	}

	private static MenuType<ChestMenu> register(String name, MenuType.MenuSupplier<ChestMenu> supplier) {
		return Registry.register(BuiltInRegistries.MENU, SuperSettings.id(name), new MenuType<>(supplier, FeatureFlags.VANILLA_SET));
	}

	/** Alle eigenen Menüs, für die der Client einen Bildschirm braucht. */
	public static List<MenuType<ChestMenu>> menuTypes() {
		return java.util.stream.Stream.of(DOUBLE, SHULKER).flatMap(java.util.Arrays::stream).filter(java.util.Objects::nonNull).toList();
	}

	/** Sichtbare Plätze: eingestellte Reihen, aber mindestens bis zur letzten belegten. */
	public static int size(List<ItemStack> items, int rows) {
		int size = rows * 9;
		for (int i = Math.min(items.size(), SLOTS) - 1; i >= size; i--) {
			if (!items.get(i).isEmpty()) return (i / 9 + 1) * 9;
		}
		return size;
	}

	/** Passt die Vanilla-Größe nicht zu dieser Kiste? Andere Behälter (Fass, Güterlore, fremde Mods) bleiben, wie sie sind. */
	public static boolean needsOtherMenu(Container c, int vanillaRows) {
		int size = c.getContainerSize();
		return (c instanceof ChestBlockEntity || c instanceof PlayerEnderChestContainer || c instanceof CompoundContainer)
				&& size > vanillaRows * 9 && size % 9 == 0 && size <= MAX_DOUBLE_ROWS * 9;
	}

	public static ChestMenu menu(int id, Inventory inventory, Container c) {
		int rows = c.getContainerSize() / 9;
		return new ChestMenu(rows <= MAX_ROWS ? VANILLA.get(rows - 1) : DOUBLE[rows], id, inventory, c, rows);
	}

	public static ChestMenu shulkerMenu(int id, Inventory inventory, Container c) {
		int rows = c.getContainerSize() / 9;
		return new BigShulkerMenu(SHULKER[rows], id, inventory, c, rows);
	}

	/** Geänderte Größe: offene Kisten schließen, denn ihr Fenster hat noch die alte Zahl an Plätzen. */
	public static void closeOpen(MinecraftServer server) {
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (p.containerMenu instanceof ChestMenu || p.containerMenu instanceof ShulkerBoxMenu) p.closeContainer();
		}
	}
}
