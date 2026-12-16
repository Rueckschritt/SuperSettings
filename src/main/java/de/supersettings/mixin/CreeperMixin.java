package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import de.supersettings.Live;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;

/** Creeper-Explosionen: ohne Blockschaden oder ganz aus. */
@Mixin(Creeper.class)
public abstract class CreeperMixin {
	@Shadow
	private int swell;

	@Shadow
	@Final
	private static EntityDataAccessor<Boolean> DATA_IS_IGNITED;

	@Shadow
	public abstract void setSwellDir(int dir);

	@ModifyArg(method = "explodeCreeper", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)V"))
	private Level.ExplosionInteraction supersettings$noBlockDamage(Level.ExplosionInteraction vanilla) {
		return Live.get().creeper == Live.Creeper.NO_BLOCK_DAMAGE ? Level.ExplosionInteraction.NONE : vanilla;
	}

	/** Zündschnur läuft ab (z. B. mit dem Feuerzeug gezündet), aber Explosionen sind aus: einfach wieder beruhigen. */
	@Inject(method = "explodeCreeper", at = @At("HEAD"), cancellable = true)
	private void supersettings$fizzle(CallbackInfo ci) {
		Creeper self = (Creeper) (Object) this;
		if (Live.get().creeper != Live.Creeper.OFF || self.level().isClientSide()) return;
		swell = 0;
		setSwellDir(-1);
		self.getEntityData().set(DATA_IS_IGNITED, false);
		ci.cancel();
	}
}
