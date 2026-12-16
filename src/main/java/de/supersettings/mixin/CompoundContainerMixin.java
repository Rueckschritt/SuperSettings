package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;

/**
 * Doppelkiste: die Grenze zwischen den Hälften bleibt fest, solange sie offen ist. Eine Hälfte kann kleiner
 * werden, wenn jemand ihre Zusatzreihen ausräumt, und dann würden alle Plätze dahinter verrutschen.
 */
@Mixin(CompoundContainer.class)
public class CompoundContainerMixin {
	@Unique
	private int supersettings$first, supersettings$total;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void supersettings$remember(Container a, Container b, CallbackInfo ci) {
		supersettings$first = a.getContainerSize();
		supersettings$total = supersettings$first + b.getContainerSize();
	}

	@ModifyReturnValue(method = "getContainerSize", at = @At("RETURN"))
	private int supersettings$fixedTotal(int now) {
		return supersettings$total;
	}

	@ModifyExpressionValue(method = {"getItem", "removeItem", "removeItemNoUpdate", "setItem", "canPlaceItem"},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/Container;getContainerSize()I"))
	private int supersettings$fixedFirst(int now) {
		return supersettings$first;
	}
}
