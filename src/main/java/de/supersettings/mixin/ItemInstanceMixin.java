package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import de.supersettings.Live;

import net.minecraft.world.item.ItemInstance;

/** Die eine Stelle, an der jedes Item seine Stapelgröße nennt. */
@Mixin(ItemInstance.class)
public interface ItemInstanceMixin {
	@ModifyReturnValue(method = "getMaxStackSize", at = @At("RETURN"))
	private int supersettings$stackSize(int vanilla) {
		return Live.get().stackSize(vanilla);
	}
}
