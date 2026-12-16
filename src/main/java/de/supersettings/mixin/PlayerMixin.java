package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import de.supersettings.Live;
import net.minecraft.world.entity.player.Player;

/** Hunger-Geschwindigkeit: wie stark Laufen, Springen, Kämpfen usw. erschöpfen. */
@Mixin(Player.class)
public class PlayerMixin {
	@ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
	private float supersettings$hunger(float exhaustion) {
		return exhaustion * Live.get().hunger / 100;
	}
}
