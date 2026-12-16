package de.supersettings.mixin;

import java.util.function.Consumer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import de.supersettings.Live;
import de.supersettings.logic.EntityScaling;
import de.supersettings.logic.Loot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Schaden durch Monster und Spieler (Nahkampf, Pfeile, Zauber, Explosionen) – vor Rüstung und Schild. Dazu Mob-Drops. */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float supersettings$monsterDamage(float damage, ServerLevel level, DamageSource source) {
		int percent = Live.get().monsterDamage;
		return percent != 100 && EntityScaling.isMonster(source.getEntity()) ? damage * percent / 100 : damage;
	}

	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float supersettings$playerDamage(float damage, ServerLevel level, DamageSource source) {
		int percent = Live.get().playerDamage;
		// Auch Pfeile und Dreizack; aber nicht, wenn man sich selbst trifft
		return percent != 100 && source.getEntity() instanceof Player p && p != (Object) this ? damage * percent / 100 : damage;
	}

	@ModifyVariable(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;ZLnet/minecraft/resources/ResourceKey;Ljava/util/function/Consumer;)V",
			at = @At("HEAD"), argsOnly = true)
	private Consumer<ItemStack> supersettings$mobDrops(Consumer<ItemStack> out, ServerLevel level) {
		return Loot.mobDrops(level.getRandom(), out);
	}
}
