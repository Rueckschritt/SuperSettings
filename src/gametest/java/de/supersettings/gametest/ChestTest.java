package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.check;
import static de.supersettings.gametest.TestUtil.set;

import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;

/** Größere Kisten: alle Plätze nutzbar, gespeichert, und beim Verkleinern bleibt jedes Item erhalten. */
public class ChestTest {
	private ServerLevel level;
	private ServerPlayer p;
	private BlockPos o;

	@GameTest(maxTicks = 400, environment = "supersettings:chests")
	public void chests(GameTestHelper h) {
		level = h.getLevel();
		TestUtil.resetAll();
		o = h.absolutePos(new BlockPos(3, 1, 3));
		TestUtil.platform(level, o, 5);
		p = MockPlayers.join(level, "Keeper", TestUtil.center(o.offset(0, 0, 2)));
		h.startSequence().thenIdle(5).thenExecute(() -> {
			single();
			doubled();
			shulker();
			// Trichter über einer Kiste, in der nur der allerletzte Platz frei ist
			set("chest_rows", 6);
			level.setBlockAndUpdate(o, Blocks.CHEST.defaultBlockState());
			ChestBlockEntity chest = chest(o);
			for (int i = 0; i < 53; i++) chest.setItem(i, new ItemStack(Items.STONE, 64));
			level.setBlockAndUpdate(o.above(), Blocks.HOPPER.defaultBlockState());
			((HopperBlockEntity) level.getBlockEntity(o.above())).setItem(0, new ItemStack(Items.GOLD_INGOT, 3));
		}).thenIdle(60).thenExecute(() -> {
			ChestBlockEntity chest = chest(o);
			check(chest.getItem(53).is(Items.GOLD_INGOT) && chest.getItem(53).getCount() == 3, "Trichter füllt den letzten Platz nicht: " + chest.getItem(53));
			level.setBlockAndUpdate(o.above(), Blocks.AIR.defaultBlockState());

			// Kiste mit 54 vollen Plätzen zerstören, obwohl inzwischen 3 Reihen eingestellt sind
			set("chest_rows", 3);
			level.destroyBlock(o, false);
			check(lying() == 53 * 64 + 3, "Zerstörte Kiste: " + lying() + " Items statt " + (53 * 64 + 3));
			clear();
			ender();
			TestUtil.resetAll();
			MockPlayers.leaveAll(level);
		}).thenSucceed();
	}

	private void single() {
		level.setBlockAndUpdate(o, Blocks.CHEST.defaultBlockState());
		ChestBlockEntity chest = chest(o);
		check(chest.getContainerSize() == 27, "Vanilla-Kiste hat " + chest.getContainerSize() + " Plätze");
		check(open(o).getType() == MenuType.GENERIC_9x3, "Vanilla-Kiste öffnet falsch");
		p.closeContainer();
		level.setBlockAndUpdate(o.offset(2, 0, 0), Blocks.BARREL.defaultBlockState());

		set("chest_rows", 5);
		check(chest.getContainerSize() == 45 && open(o).getRowCount() == 5, "5 Reihen: " + chest.getContainerSize());
		check(open(o.offset(2, 0, 0)).getRowCount() == 3, "Fässer haben sich auch geändert");
		p.closeContainer();

		// Alle 54 Plätze füllen, dann bei offenem Fenster auf 3 Reihen zurück
		set("chest_rows", 6);
		fill(chest);
		open(o);
		set("chest_rows", 3);
		check(p.containerMenu == p.inventoryMenu, "Offene Kiste bleibt mit alter Größe offen");
		check(chest.getContainerSize() == 54, "Volle Reihen verschwunden: " + chest.getContainerSize());
		chest = StackTest.reload(level, chest);
		complete(chest, "Kiste nach dem Laden");
		check(open(o).getRowCount() == 6, "Volle Kiste zeigt nicht alle Reihen");

		// Ausräumen: erst danach schrumpft sie
		for (int i = 27; i < 53; i++) p.containerMenu.clicked(i, 0, ContainerInput.THROW, p);
		for (int i = 27; i < 53; i++) chest.setItem(i, ItemStack.EMPTY);
		check(chest.getContainerSize() == 54, "Schrumpft, obwohl Platz 54 belegt ist");
		p.closeContainer();
		chest.setItem(53, ItemStack.EMPTY);
		check(chest.getContainerSize() == 27 && open(o).getRowCount() == 3, "Leere Reihen bleiben: " + chest.getContainerSize());
		p.closeContainer();
		chest.clearContent();
		level.setBlockAndUpdate(o, Blocks.AIR.defaultBlockState());
		level.setBlockAndUpdate(o.offset(2, 0, 0), Blocks.AIR.defaultBlockState());
		clear();
	}

	private void doubled() {
		BlockState half = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
		BlockPos a = o, b = o.relative(ChestBlock.getConnectedDirection(half.setValue(ChestBlock.TYPE, ChestType.LEFT)));
		level.setBlock(a, half.setValue(ChestBlock.TYPE, ChestType.LEFT), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		level.setBlock(b, half.setValue(ChestBlock.TYPE, ChestType.RIGHT), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		check(open(a).getRowCount() == 6 && p.containerMenu.getType() == MenuType.GENERIC_9x6, "Vanilla-Doppelkiste öffnet falsch");
		p.closeContainer();

		set("chest_rows", 6);
		ChestMenu menu = open(a);
		check(menu.getRowCount() == 12 && menu.slots.size() == 108 + 36, "Doppelkiste: " + menu.getRowCount() + " Reihen");
		Container both = menu.getContainer();
		for (int i = 0; i < 107; i++) both.setItem(i, new ItemStack(Items.STONE, i % 60 + 1));
		// Umschalt-Klick aus dem Inventar landet auf dem letzten freien Platz ganz unten
		p.getInventory().clearContent();
		p.getInventory().setItem(0, new ItemStack(Items.EMERALD, 7));
		menu.clicked(108 + 27, 0, ContainerInput.QUICK_MOVE, p);
		check(both.getItem(107).is(Items.EMERALD) && p.getInventory().getItem(0).isEmpty(), "Letzter Platz der Doppelkiste nicht nutzbar");
		p.closeContainer();
		check(chest(a).getItem(0).getCount() + chest(b).getItem(0).getCount() > 0 && !chest(a).getItem(53).isEmpty() && !chest(b).getItem(53).isEmpty(),
				"Hälften falsch verteilt");

		// Verkleinern: alles noch da. Eine Hälfte ausräumen, während die Kiste offen ist: nichts verrutscht
		set("chest_rows", 3);
		menu = open(a);
		check(menu.getRowCount() == 12, "Volle Doppelkiste: " + menu.getRowCount() + " Reihen");
		both = menu.getContainer();
		check(both instanceof CompoundContainer && both.getContainerSize() == 108, "Größe " + both.getContainerSize());
		for (int i = 27; i < 54; i++) both.setItem(i, ItemStack.EMPTY);
		for (int i = 54; i < 107; i++) check(both.getItem(i).getCount() == i % 60 + 1, "Platz " + i + " ist verrutscht: " + both.getItem(i));
		check(both.getItem(107).is(Items.EMERALD), "Letzter Platz ist verrutscht");
		p.closeContainer();
		// Jetzt 3 + 6 Reihen
		check(open(a).getRowCount() == 9, "Halb ausgeräumt: " + open(a).getRowCount() + " Reihen");
		p.closeContainer();
		chest(a).clearContent();
		chest(b).clearContent();
		check(open(a).getRowCount() == 6, "Leere Doppelkiste bleibt groß");
		p.closeContainer();
		level.setBlockAndUpdate(a, Blocks.AIR.defaultBlockState());
		level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
		clear();
	}

	private void shulker() {
		level.setBlockAndUpdate(o, Blocks.SHULKER_BOX.defaultBlockState());
		ShulkerBoxBlockEntity box = (ShulkerBoxBlockEntity) level.getBlockEntity(o);
		check(box.getContainerSize() == 27 && box.getSlotsForFace(Direction.UP).length == 27, "Vanilla-Shulker-Kiste falsch");
		p.openMenu(box);
		check(p.containerMenu.getType() == MenuType.SHULKER_BOX, "Vanilla-Shulker-Kiste öffnet falsch");
		p.closeContainer();

		set("shulker_rows", 6);
		check(box.getContainerSize() == 54 && box.getSlotsForFace(Direction.UP).length == 54, "Shulker-Kiste: " + box.getContainerSize());
		p.getInventory().clearContent();
		p.getInventory().setItem(0, new ItemStack(Items.SHULKER_BOX));
		p.openMenu(box);
		p.containerMenu.clicked(54 + 27, 0, ContainerInput.QUICK_MOVE, p);
		check(box.isEmpty() && p.getInventory().getItem(0).is(Items.SHULKER_BOX), "Shulker-Kiste in Shulker-Kiste gelegt");
		p.closeContainer();
		p.getInventory().clearContent();
		fill(box);

		// Abbauen, verkleinern, wieder aufstellen
		List<ItemStack> drops = Block.getDrops(box.getBlockState(), level, o, box, null, ItemStack.EMPTY);
		check(drops.size() == 1, "Shulker-Drops: " + drops);
		ItemStack item = drops.getFirst();
		check(item.get(DataComponents.CONTAINER).nonEmptyItemCopyStream().count() == 54, "Im Item fehlen Stapel");
		set("shulker_rows", 3);
		level.setBlockAndUpdate(o, Blocks.AIR.defaultBlockState());
		level.setBlockAndUpdate(o, Blocks.SHULKER_BOX.defaultBlockState());
		box = (ShulkerBoxBlockEntity) level.getBlockEntity(o);
		box.applyComponentsFromItemStack(item);
		complete(box, "Shulker-Kiste nach dem Aufstellen");
		box.clearContent();
		check(box.getContainerSize() == 27, "Leere Shulker-Kiste bleibt groß");
		level.setBlockAndUpdate(o, Blocks.AIR.defaultBlockState());
		clear();
	}

	/** Füllen, verkleinern, speichern, laden. */
	private void ender() {
		check(p.getEnderChestInventory().getContainerSize() == 27, "Vanilla-Endertruhe falsch");
		set("ender_chest_rows", 6);
		fill(p.getEnderChestInventory());
		set("ender_chest_rows", 3);
		// So speichert und lädt Minecraft einen Spieler beim Aus- und Einloggen
		TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
		p.saveWithoutId(saved);
		p = MockPlayers.joinFresh(level, "Keeper2", TestUtil.center(o.offset(0, 0, 2)));
		p.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
		complete(p.getEnderChestInventory(), "Endertruhe nach dem Einloggen");
		p.getEnderChestInventory().clearContent();
		check(p.getEnderChestInventory().getContainerSize() == 27, "Leere Endertruhe bleibt groß");
	}

	// ----

	private ChestBlockEntity chest(BlockPos pos) {
		return (ChestBlockEntity) level.getBlockEntity(pos);
	}

	private ChestMenu open(BlockPos pos) {
		p.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
		return (ChestMenu) p.containerMenu;
	}

	private static void fill(Container c) {
		check(c.getContainerSize() == 54, "Nur " + c.getContainerSize() + " Plätze");
		for (int i = 0; i < 54; i++) c.setItem(i, new ItemStack(Items.STONE, i + 1));
	}

	private static void complete(Container c, String what) {
		check(c.getContainerSize() == 54, what + ": " + c.getContainerSize() + " Plätze");
		for (int i = 0; i < 54; i++) check(c.getItem(i).getCount() == i + 1, what + ": Platz " + i + " enthält " + c.getItem(i));
	}

	private List<ItemEntity> entities() {
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(8));
	}

	private int lying() {
		return entities().stream().mapToInt(e -> e.getItem().getCount()).sum();
	}

	private void clear() {
		entities().forEach(ItemEntity::discard);
	}
}
