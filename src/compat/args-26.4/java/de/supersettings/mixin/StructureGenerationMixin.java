package de.supersettings.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import de.supersettings.logic.Generation;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Strukturen an/aus (Minecraft 26.4). Ein Platzhalter beendet die Suche: sonst nähme Minecraft die nächste
 * Struktur aus derselben Gruppe, und ohne Festungen gäbe es doppelt so viele Bastionen.
 */
@Mixin(StructureSet.class)
public class StructureGenerationMixin {
	@Unique
	private static final StructureStart supersettings$NOTHING = new StructureStart(null, new ChunkPos(0, 0), 0, null);

	@Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
	private static void supersettings$off(CallbackInfoReturnable<StructureStart> cir, @Local(argsOnly = true) Holder<Structure> structure) {
		if (Generation.blocked(structure.value())) cir.setReturnValue(supersettings$NOTHING);
	}

	@ModifyReturnValue(method = "tryGenerateStartInChunk", at = @At("RETURN"))
	private @Nullable StructureStart supersettings$nothing(@Nullable StructureStart start) {
		return start == supersettings$NOTHING ? null : start;
	}
}
