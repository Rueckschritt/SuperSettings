package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import de.supersettings.Live;
import net.minecraft.world.level.levelgen.NoiseChunk;

/** Große Eisen- und Kupferadern an/aus (Minecraft 26.2). */
@Mixin(NoiseChunk.class)
public class OreVeinMixin {
	@ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;oreVeinsEnabled()Z"))
	private boolean supersettings$veins(boolean original) {
		return original && Live.get().oreVeins;
	}
}
