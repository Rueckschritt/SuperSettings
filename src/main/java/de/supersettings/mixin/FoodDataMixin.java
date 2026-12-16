package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import de.supersettings.Live;
import net.minecraft.world.food.FoodData;

/** Regenerations-Tempo: die Wartezeit zwischen zwei Heilungen wird kürzer oder länger (das Verhungern nicht). */
@Mixin(FoodData.class)
public class FoodDataMixin {
	@ModifyConstant(method = "tick", constant = @Constant(intValue = 10))
	private int supersettings$fastRegeneration(int ticks) {
		return supersettings$scale(ticks);
	}

	@ModifyConstant(method = "tick", constant = @Constant(intValue = 80, ordinal = 0))
	private int supersettings$slowRegeneration(int ticks) {
		return supersettings$scale(ticks);
	}

	private static int supersettings$scale(int ticks) {
		return Math.max(1, ticks * 100 / Live.get().regeneration);
	}
}
