package de.supersettings.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import de.supersettings.client.TabPanelHolder;
import de.supersettings.client.WorldTemplateHolder;
import de.supersettings.client.screen.NewWorldPanel;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

/** SuperSettings auf der ersten Seite von "Neue Welt erstellen" (Reiter "Spiel"). */
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$GameTab")
public class CreateWorldGameTabMixin {
	@Inject(method = "<init>", at = @At("RETURN"))
	private void supersettings$addPanel(CreateWorldScreen screen, CallbackInfo ci) {
		NewWorldPanel panel = new NewWorldPanel(screen, ((WorldTemplateHolder) screen).supersettings$draft());
		((TabPanelHolder) this).supersettings$setPanel(panel);
		screen.getUiState().addListener(state -> panel.refresh());
	}
}
