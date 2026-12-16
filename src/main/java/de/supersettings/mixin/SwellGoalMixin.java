package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import de.supersettings.Live;
import net.minecraft.world.entity.ai.goal.SwellGoal;

/** Creeper-Explosionen aus: Creeper fangen gar nicht erst an zu zischen. */
@Mixin(SwellGoal.class)
public class SwellGoalMixin {
	@ModifyReturnValue(method = "canUse", at = @At("RETURN"))
	private boolean supersettings$noSwelling(boolean canUse) {
		return canUse && Live.get().creeper != Live.Creeper.OFF;
	}
}
