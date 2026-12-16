package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import de.supersettings.Live;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.dimension.DimensionType;

/** "Monster spawnen auch am Tag": das Himmelslicht zählt nicht mehr, Fackeln schützen weiterhin. */
@Mixin(Monster.class)
public class MonsterMixin {
	@Inject(method = "isDarkEnoughToSpawn", at = @At("HEAD"), cancellable = true)
	private static void supersettings$daySpawns(ServerLevelAccessor level, BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
		if (!Live.get().daySpawns) return;
		DimensionType type = level.dimensionType();
		int light = level.getBrightness(LightLayer.BLOCK, pos), limit = type.monsterSpawnBlockLightLimit();
		cir.setReturnValue((limit >= 15 || light <= limit) && light <= type.monsterSpawnLightTest().sample(random));
	}
}
