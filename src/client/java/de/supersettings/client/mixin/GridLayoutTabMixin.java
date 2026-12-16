package de.supersettings.client.mixin;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import de.supersettings.client.TabPanelHolder;
import de.supersettings.client.screen.NewWorldPanel;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;

/** Erlaubt einem Reiter ein zusätzliches Feld neben oder unter seinen eigenen Knöpfen. */
@Mixin(GridLayoutTab.class)
public class GridLayoutTabMixin implements TabPanelHolder {
	@Shadow
	@Final
	protected GridLayout layout;

	@Unique
	private @Nullable NewWorldPanel supersettings$panel;

	@Override
	public void supersettings$setPanel(@Nullable NewWorldPanel panel) {
		supersettings$panel = panel;
	}

	@Inject(method = "visitChildren", at = @At("RETURN"))
	private void supersettings$addWidgets(Consumer<AbstractWidget> consumer, CallbackInfo ci) {
		if (supersettings$panel != null) supersettings$panel.widgets().forEach(consumer);
	}

	@Inject(method = "doLayout", at = @At("RETURN"))
	private void supersettings$place(ScreenRectangle area, CallbackInfo ci) {
		if (supersettings$panel != null) supersettings$panel.place(layout, area);
	}
}
