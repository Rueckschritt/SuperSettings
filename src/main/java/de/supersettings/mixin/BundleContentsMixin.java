package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.component.BundleContents;

/** Bündel rechnen weiter mit der Vanilla-Stapelgröße, sonst würden volle Bündel beim Umstellen überfüllt. */
@Mixin(BundleContents.class)
public class BundleContentsMixin {
	@WrapOperation(method = "getWeight", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemInstance;getMaxStackSize()I"))
	private static int supersettings$vanillaWeight(ItemInstance item, Operation<Integer> original) {
		return item.getOrDefault(DataComponents.MAX_STACK_SIZE, 1);
	}
}
