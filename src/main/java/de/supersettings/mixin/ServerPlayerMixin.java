package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import de.supersettings.logic.RespawnProtection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/** Schutz nach dem Respawn. */
@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {
	@ModifyReturnValue(method = "isInvulnerableTo", at = @At("RETURN"))
	private boolean supersettings$respawnProtection(boolean invulnerable, ServerLevel level, DamageSource source) {
		return invulnerable || RespawnProtection.protects((ServerPlayer) (Object) this, source);
	}
}
