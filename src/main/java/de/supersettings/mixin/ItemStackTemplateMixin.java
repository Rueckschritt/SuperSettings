package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import de.supersettings.Live;

import net.minecraft.world.item.ItemStackTemplate;

/** Items in Shulker-Kisten und Bündeln werden so gespeichert; gleiche Grenze wie bei {@link ItemStackMixin}. */
@Mixin(ItemStackTemplate.class)
public class ItemStackTemplateMixin {
	@ModifyConstant(method = "*", constant = @Constant(intValue = 99))
	private static int supersettings$storable(int vanilla) {
		return Live.STORABLE_STACK;
	}
}
