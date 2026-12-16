package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import de.supersettings.Live;

/** Endermen nehmen keine Blöcke mehr mit (die Klasse heißt in 26.2 noch "EnderMan"). */
@Mixin(targets = "net.minecraft.world.entity.monster.Enderman$EndermanTakeBlockGoal")
public class EndermanTakeBlockMixin {
	@ModifyReturnValue(method = "canUse", at = @At("RETURN"))
	private boolean supersettings$pickup(boolean canUse) {
		return canUse && Live.get().endermanPickup;
	}
}
