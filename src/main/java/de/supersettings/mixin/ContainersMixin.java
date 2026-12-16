package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;

/** Kaputte Kisten lassen Stapel in Häppchen von 10 bis 30 fallen. Bei riesigen Stapeln wären das Tausende Items auf einmal. */
@Mixin(Containers.class)
public class ContainersMixin {
	@ModifyArg(method = "dropItemStack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;split(I)Lnet/minecraft/world/item/ItemStack;"))
	private static int supersettings$biggerPieces(int vanilla, @Local(argsOnly = true) ItemStack stack) {
		return stack.getCount() > 99 ? Math.max(vanilla, stack.getCount() / 3) : vanilla;
	}
}
