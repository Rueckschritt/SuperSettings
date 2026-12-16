package de.supersettings.logic;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;

/** Shulker-Kiste mit mehr als drei Reihen: wie eine Kiste, nimmt aber keine Shulker-Kisten an. */
public class BigShulkerMenu extends ChestMenu {
	public BigShulkerMenu(MenuType<?> type, int id, Inventory inventory, Container container, int rows) {
		super(type, id, inventory, container, rows);
	}

	@Override
	protected Slot addSlot(Slot slot) {
		return super.addSlot(slot.container instanceof Inventory ? slot : new ShulkerBoxSlot(slot.container, slot.getContainerSlot(), slot.x, slot.y));
	}
}
