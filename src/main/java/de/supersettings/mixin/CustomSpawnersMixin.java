package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import de.supersettings.logic.SpawnControl;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.village.VillageSiege;
import net.minecraft.world.entity.npc.CatSpawner;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import net.minecraft.world.level.levelgen.PhantomSpawner;

/** Mobs mit eigenem Spawn-Code: Phantome, Plünderer-Patrouillen, Zombie-Belagerungen und Dorf-Katzen. */
@Mixin({PhantomSpawner.class, PatrolSpawner.class, VillageSiege.class, CatSpawner.class})
public class CustomSpawnersMixin {
	@WrapOperation(method = "*", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
	private void supersettings$frequency(ServerLevel level, Entity entity, Operation<Void> original) {
		SpawnControl.addScaled(level, entity, EntitySpawnReason.NATURAL, e -> original.call(level, e));
	}
}
