package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import de.supersettings.Live;

import net.minecraft.world.Container;

/** Ein normaler Platz fasst in Vanilla höchstens 99. */
@Mixin(Container.class)
public interface ContainerMixin {
	@ModifyReturnValue(method = "getMaxStackSize()I", at = @At("RETURN"))
	private int supersettings$slotLimit(int vanilla) {
		return Live.get().slotLimit(vanilla);
	}
}
