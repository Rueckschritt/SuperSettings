package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.check;
import static de.supersettings.gametest.TestUtil.set;

import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

/** Stapelgröße: wirkt überall, übersteht Speichern und Laden, und beim Verkleinern geht nichts verloren. */
public class StackTest {
	private ServerPlayer p;

	@GameTest(maxTicks = 300, environment = "supersettings:stacks")
	public void stacks(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		TestUtil.resetAll();
		BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
		TestUtil.platform(level, o, 4);
		p = MockPlayers.joinFresh(level, "Stacker", TestUtil.center(o));
		h.startSequence().thenIdle(5).thenExecute(() -> {
			check(max(new ItemStack(Items.DIRT)) == 64 && max(new ItemStack(Items.ENDER_PEARL)) == 16, "Vanilla-Größen falsch");
			ItemStack bundled = new ItemStack(Items.DIRT, 64);
			var weight = new BundleContents(List.of(ItemStackTemplate.fromNonEmptyStack(bundled))).weight().getOrThrow();

			// ---- Normaler Regler ----
			set("stack_size", 99);
			set("stack_size_16", 50);
			check(max(new ItemStack(Items.DIRT)) == 99 && max(new ItemStack(Items.ENDER_PEARL)) == 50
					&& max(new ItemStack(Items.DIAMOND_SWORD)) == 1, "Regler 99/50 wirkt falsch");
			p.getInventory().clearContent();
			p.getInventory().add(new ItemStack(Items.DIRT, 99));
			check(p.getInventory().getItem(0).getCount() == 99, "Inventar stapelt nur bis " + p.getInventory().getItem(0).getCount());
			check(new BundleContents(List.of(ItemStackTemplate.fromNonEmptyStack(bundled))).weight().getOrThrow().equals(weight), "Bündel rechnen anders");

			// ---- Schalter: ohne ihn wirkt der große Regler nicht ----
			set("big_stack_size", 999);
			check(max(new ItemStack(Items.DIRT)) == 99, "Große Stapel ohne Schalter");
			set("big_stacks", true);
			check(max(new ItemStack(Items.DIRT)) == 999, "Schalter wirkt nicht");
			p.getInventory().clearContent();
			for (int i = 0; i < 10; i++) p.getInventory().add(new ItemStack(Items.DIRT, 99));
			check(p.getInventory().getItem(0).getCount() == 990 && p.getInventory().getItem(1).isEmpty(), "Inventar stapelt nicht bis 999");

			// Kiste: mit Umschalt-Klick hinein, speichern, laden
			level.setBlockAndUpdate(o, Blocks.CHEST.defaultBlockState());
			ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(o);
			p.openMenu(chest);
			p.containerMenu.clicked(hotbar(0), 0, ContainerInput.QUICK_MOVE, p);
			check(chest.getItem(0).getCount() == 990, "Umschalt-Klick: " + chest.getItem(0).getCount());
			p.closeContainer();
			chest = reload(level, chest);
			check(chest.getItem(0).getCount() == 990, "Nach dem Laden: " + chest.getItem(0).getCount());
			var ops = RegistryOps.create(NbtOps.INSTANCE, level.registryAccess());
			ItemStack big = new ItemStack(Items.DIRT, 999);
			check(ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, big).getOrThrow()).getOrThrow().getCount() == 999, "999 nicht speicherbar");
			ItemStack box = new ItemStack(Items.SHULKER_BOX);
			box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(big)));
			box = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, box).getOrThrow()).getOrThrow();

			// ---- Alles zurück auf Vanilla: kein Item verschwindet ----
			TestUtil.resetAll();
			check(max(new ItemStack(Items.DIRT)) == 64, "Nicht zurückgesetzt");
			chest = reload(level, chest);
			check(chest.getItem(0).getCount() == 990, "Verkleinert und geladen: " + chest.getItem(0).getCount());
			SimpleContainer other = new SimpleContainer(1);
			other.setItem(0, chest.getItem(0).copy());
			check(other.getItem(0).getCount() == 990, "Umsetzen kürzt auf " + other.getItem(0).getCount());
			check(box.get(DataComponents.CONTAINER).copyOne().getCount() == 999, "Shulker-Inhalt verloren: " + box.get(DataComponents.CONTAINER).copyOne());

			// Herausnehmen: alles kommt an, in normalen Stapeln
			p.getInventory().clearContent();
			p.openMenu(chest);
			p.containerMenu.clicked(0, 0, ContainerInput.QUICK_MOVE, p);
			int got = p.getInventory().countItem(Items.DIRT);
			check(got + chest.getItem(0).getCount() == 990 && got == 990, "Herausgenommen: " + got + " + " + chest.getItem(0).getCount());
			for (int i = 0; i < 36; i++) check(p.getInventory().getItem(i).getCount() <= 64, "Übergroßer Stapel im Inventar");
			p.closeContainer();
			// Mit der Maus nehmen, ablegen, Rest an der Maus
			chest.setItem(0, new ItemStack(Items.DIRT, 500));
			p.getInventory().clearContent();
			p.openMenu(chest);
			p.containerMenu.clicked(0, 0, ContainerInput.PICKUP, p);
			p.containerMenu.clicked(1, 0, ContainerInput.PICKUP, p);
			int total = chest.getItem(0).getCount() + chest.getItem(1).getCount() + p.containerMenu.getCarried().getCount();
			check(total == 500, "Nehmen und Ablegen: " + total + " statt 500");
			p.closeContainer();
			total = chest.getItem(0).getCount() + chest.getItem(1).getCount() + p.getInventory().countItem(Items.DIRT);
			check(total == 500, "Nach dem Schließen: " + total + " statt 500");
			chest.clearContent();
			p.getInventory().clearContent();

			// ---- Liegende Items verbinden sich ----
			set("big_stacks", true);
			set("big_stack_size", 999);
			for (int i = 0; i < 2; i++) {
				ItemEntity e = new ItemEntity(level, o.getX() + 2.5, o.getY(), o.getZ() + 2.5, new ItemStack(Items.SAND, 300), 0, 0, 0);
				e.setPickUpDelay(200);
				level.addFreshEntity(e);
			}
		}).thenIdle(60).thenExecute(() -> {
			List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(5), e -> e.getItem().is(Items.SAND));
			check(items.size() == 1 && items.getFirst().getItem().getCount() == 600, "Verbinden: " + items.stream().map(e -> e.getItem().getCount()).toList());
			items.forEach(ItemEntity::discard);

			// Volle Kiste zerstören: alles fällt heraus, aber nicht in Tausenden Häppchen
			ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(o);
			for (int i = 0; i < 27; i++) chest.setItem(i, new ItemStack(Items.SAND, 999));
			level.destroyBlock(o, false);
			items = level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(5), e -> e.getItem().is(Items.SAND));
			int total = items.stream().mapToInt(e -> e.getItem().getCount()).sum();
			check(total == 27 * 999, "Zerstört: " + total + " statt " + 27 * 999);
			check(items.size() < 400, items.size() + " einzelne Items");
			items.forEach(ItemEntity::discard);
			TestUtil.resetAll();
			MockPlayers.leaveAll(level);
		}).thenSucceed();
	}

	private static int max(ItemStack s) {
		return s.getMaxStackSize();
	}

	/** Platz im offenen Kisten-Menü: erst Kiste, dann drei Reihen Inventar, dann die Leiste. */
	private int hotbar(int i) {
		return ((ChestMenu) p.containerMenu).getRowCount() * 9 + 27 + i;
	}

	/** Speichern und neu laden, wie beim Beenden und Starten der Welt. */
	static ChestBlockEntity reload(ServerLevel level, ChestBlockEntity chest) {
		CompoundTag tag = chest.saveWithFullMetadata(level.registryAccess());
		BlockEntity loaded = BlockEntity.loadStatic(chest.getBlockPos(), chest.getBlockState(), tag, level.registryAccess());
		level.setBlockEntity(loaded);
		return (ChestBlockEntity) loaded;
	}
}
