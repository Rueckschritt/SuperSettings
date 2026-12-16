package de.supersettings.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Die Fenstergröße steht in Vanilla von Anfang an fest; unsere hängt davon ab, wie viele Reihen passen. */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Mutable
	@Accessor("imageWidth")
	void supersettings$setWidth(int width);

	@Mutable
	@Accessor("imageHeight")
	void supersettings$setHeight(int height);
}
