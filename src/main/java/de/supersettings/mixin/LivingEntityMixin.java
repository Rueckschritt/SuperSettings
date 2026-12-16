package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import de.supersettings.Live;
import de.supersettings.logic.EntityScaling;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Schaden durch Monster (Nahkampf, Pfeile, Zauber, Explosionen) – vor Rüstung und Schild. */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float supersettings$monsterDamage(float damage, ServerLevel level, DamageSource source) {
		int percent = Live.get().monsterDamage;
		return percent != 100 && EntityScaling.isMonster(source.getEntity()) ? damage * percent / 100 : damage;
	}
}
