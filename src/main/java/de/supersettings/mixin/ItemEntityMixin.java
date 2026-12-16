package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import de.supersettings.Live;

import net.minecraft.world.entity.item.ItemEntity;

/** Liegende Items verbinden sich in Vanilla fest bis 64. */
@Mixin(ItemEntity.class)
public class ItemEntityMixin {
	@ModifyConstant(method = "merge(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V",
			constant = @Constant(intValue = 64))
	private static int supersettings$merge(int vanilla) {
		return Live.get().slotLimit(vanilla);
	}
}
