package de.supersettings.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.inventory.Slot;

/** Zum Scrollen: Plätze auf dem Bildschirm verschieben. */
@Mixin(Slot.class)
public interface SlotAccessor {
	@Mutable
	@Accessor("y")
	void supersettings$setY(int y);
}
