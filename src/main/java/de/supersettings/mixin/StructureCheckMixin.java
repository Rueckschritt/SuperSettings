package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import de.supersettings.logic.Generation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;

/**
 * Suche mit /locate, Enderaugen und Schatzkarten: in neuen Chunks steht keine abgeschaltete Struktur, also gar nicht erst
 * welche erzeugen. Gespeicherte Chunks hat Minecraft an dieser Stelle schon geprüft, vorhandene Strukturen bleiben auffindbar.
 */
@Mixin(StructureCheck.class)
public class StructureCheckMixin {
	@ModifyExpressionValue(method = "checkStart", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/placement/StructurePlacement;applyAdditionalChunkRestrictions(IIJ)Z"))
	private boolean supersettings$off(boolean original, @Local(argsOnly = true) Structure structure) {
		return original && !Generation.blocked(structure);
	}
}
