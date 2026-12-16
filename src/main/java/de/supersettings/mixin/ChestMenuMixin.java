package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import de.supersettings.logic.BigChests;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;

/** Kiste, Doppelkiste und Endertruhe öffnen mit so vielen Reihen, wie sie wirklich haben. */
@Mixin(ChestMenu.class)
public class ChestMenuMixin {
	@Inject(method = "threeRows(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;)Lnet/minecraft/world/inventory/ChestMenu;",
			at = @At("HEAD"), cancellable = true)
	private static void supersettings$single(int id, Inventory inventory, Container container, CallbackInfoReturnable<ChestMenu> cir) {
		if (BigChests.needsOtherMenu(container, 3)) cir.setReturnValue(BigChests.menu(id, inventory, container));
	}

	@Inject(method = "sixRows(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;)Lnet/minecraft/world/inventory/ChestMenu;",
			at = @At("HEAD"), cancellable = true)
	private static void supersettings$double(int id, Inventory inventory, Container container, CallbackInfoReturnable<ChestMenu> cir) {
		if (BigChests.needsOtherMenu(container, 6)) cir.setReturnValue(BigChests.menu(id, inventory, container));
	}
}
