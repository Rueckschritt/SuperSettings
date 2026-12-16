package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import de.supersettings.Live;
import net.minecraft.world.entity.MobCategory;

/** Spawn-Cap rund um jeden einzelnen Spieler. */
@Mixin(targets = "net.minecraft.world.level.LocalMobCapCalculator$MobCounts")
public class MobCountsMixin {
	@ModifyExpressionValue(method = "canSpawn", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/MobCategory;getMaxInstancesPerChunk()I"))
	private int supersettings$cap(int vanilla, MobCategory category) {
		return Live.get().cap(category, vanilla);
	}
}
