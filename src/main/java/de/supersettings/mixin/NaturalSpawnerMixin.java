package de.supersettings.mixin;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import de.supersettings.logic.SpawnControl;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.LevelChunk;

/** Natürliches Spawnen: Häufigkeit je Mob und Höchstzahl pro Chunk. */
@Mixin(NaturalSpawner.class)
public class NaturalSpawnerMixin {
	@WrapOperation(method = "spawnForChunk", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/NaturalSpawner;spawnCategoryForChunk(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V"))
	private static void supersettings$extraPasses(MobCategory category, ServerLevel level, LevelChunk chunk,
			NaturalSpawner.SpawnPredicate test, NaturalSpawner.AfterSpawnCallback after, Operation<Void> original) {
		SpawnControl.runPasses(() -> original.call(category, level, chunk, test, after));
	}

	@ModifyReturnValue(method = "getRandomSpawnMobAt", at = @At("RETURN"))
	private static Optional<MobSpawnSettings.SpawnerData> supersettings$mobFrequency(Optional<MobSpawnSettings.SpawnerData> chosen) {
		return chosen.isPresent() && !SpawnControl.accept(chosen.get().type()) ? Optional.empty() : chosen;
	}

	@WrapOperation(method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/NaturalSpawner;isValidPositionForMob(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Mob;D)Z"))
	private static boolean supersettings$chunkLimit(ServerLevel level, Mob mob, double distance, Operation<Boolean> original) {
		return SpawnControl.chunkHasRoom(level, mob) && original.call(level, mob, distance);
	}

	@WrapOperation(method = "spawnMobsForChunkGeneration", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/ServerLevelAccessor;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
	private static void supersettings$newChunks(ServerLevelAccessor level, Entity entity, Operation<Void> original) {
		SpawnControl.addScaled(level, entity, EntitySpawnReason.CHUNK_GENERATION, e -> original.call(level, e));
	}
}
