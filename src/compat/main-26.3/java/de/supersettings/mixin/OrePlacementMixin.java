package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import de.supersettings.compat.CompatGeneration;
import de.supersettings.logic.Generation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Häufigkeit der Erze (Minecraft 26.3 und 26.4). */
@Mixin(ChunkGenerator.class)
public class OrePlacementMixin {
	@WrapOperation(method = "applyBiomeDecoration", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/placement/FeaturePlacer;placeWithBiomeCheck(Lnet/minecraft/world/level/levelgen/placement/PlacedFeature;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean supersettings$ores(FeaturePlacer placer, PlacedFeature feature, RandomSource random, BlockPos origin, Operation<Boolean> original) {
		return Generation.placeOres(CompatGeneration.oreBlocks(feature), random, () -> original.call(placer, feature, random, origin));
	}
}
