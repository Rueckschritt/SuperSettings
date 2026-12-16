package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import de.supersettings.Live;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;

/** XP-Multiplikator beim Aufsammeln von Kugeln (auch für "Reparatur"). Befehle bleiben unverändert. */
@Mixin(ExperienceOrb.class)
public class ExperienceOrbMixin {
	@ModifyExpressionValue(method = "playerTouch", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ExperienceOrb;getValue()I"))
	private int supersettings$multiply(int value, Player player) {
		int percent = Live.get().xp;
		if (percent == 100) return value;
		long hundredths = (long) value * percent;
		// Reste auswürfeln, damit auch 1er-Kugeln bei 50 % im Schnitt stimmen
		long whole = hundredths / 100 + (player.getRandom().nextInt(100) < hundredths % 100 ? 1 : 0);
		return (int) Math.min(whole, Integer.MAX_VALUE);
	}
}
