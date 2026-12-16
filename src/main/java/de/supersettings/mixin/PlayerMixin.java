package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import de.supersettings.Live;
import net.minecraft.world.entity.player.Player;

/** Hunger-Geschwindigkeit (wie stark Laufen, Springen, Kämpfen usw. erschöpfen) und Angriffspause. */
@Mixin(Player.class)
public class PlayerMixin {
	@ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
	private float supersettings$hunger(float exhaustion) {
		return exhaustion * Live.get().hunger / 100;
	}

	/** Ohne Angriffspause ist jeder Schlag sofort voll geladen; die Anzeige am Fadenkreuz verschwindet dadurch auch. */
	@ModifyReturnValue(method = "getCurrentItemAttackStrengthDelay", at = @At("RETURN"))
	private float supersettings$noCooldown(float ticks) {
		return Live.get().attackCooldown ? ticks : Math.min(ticks, 0.05F);
	}

	@ModifyReturnValue(method = "getAttackStrengthScale", at = @At("RETURN"))
	private float supersettings$fullStrength(float scale) {
		return Live.get().attackCooldown ? scale : 1;
	}
}
