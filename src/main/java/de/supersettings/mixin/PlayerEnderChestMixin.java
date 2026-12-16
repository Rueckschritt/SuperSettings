package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import de.supersettings.Live;
import de.supersettings.logic.BigChests;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.PlayerEnderChestContainer;

@Mixin(PlayerEnderChestContainer.class)
public abstract class PlayerEnderChestMixin extends SimpleContainer {
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/SimpleContainer;<init>(I)V"))
	private static int supersettings$moreSpace(int vanilla) {
		return BigChests.SLOTS;
	}

	@Override
	public int getContainerSize() {
		return BigChests.size(items, Live.get().enderRows);
	}

	/** Speichern und Laden immer mit allen Plätzen. */
	@ModifyExpressionValue(method = {"fromSlots", "storeAsSlots"}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/PlayerEnderChestContainer;getContainerSize()I"))
	private int supersettings$all(int visible) {
		return BigChests.SLOTS;
	}
}
