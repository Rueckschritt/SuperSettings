package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.sugar.Local;

import de.supersettings.logic.Generation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/**
 * Strukturen an/aus (Minecraft 26.2 und 26.3). "Erledigt" statt "ging nicht": sonst nähme Minecraft die nächste
 * Struktur aus derselben Gruppe, und ohne Festungen gäbe es doppelt so viele Bastionen.
 */
@Mixin(ChunkGenerator.class)
public class StructureGenerationMixin {
	@Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
	private void supersettings$off(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) StructureSet.StructureSelectionEntry selected) {
		if (Generation.blocked(selected.structure().value())) cir.setReturnValue(true);
	}
}
