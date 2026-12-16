package de.supersettings.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import de.supersettings.SuperSettings;
import de.supersettings.client.WorldTemplateHolder;
import de.supersettings.client.screen.SettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

/** Knopf "SuperSettings" unter "Spielregeln", "Experimente" und "Datenpakete" im Reiter "Mehr". */
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$MoreTab")
public class CreateWorldMoreTabMixin {
	@Inject(method = "<init>", at = @At("RETURN"))
	private void supersettings$addButton(CreateWorldScreen screen, CallbackInfo ci) {
		GridLayout layout = (GridLayout) ((GridLayoutTab) (Object) this).getLayout();
		layout.addChild(Button.builder(SuperSettings.t("menu.title"), b -> Minecraft.getInstance().gui.setScreen(
				new SettingsScreen(screen, ((WorldTemplateHolder) screen).supersettings$source())))
				.width(210).tooltip(Tooltip.create(SuperSettings.t("menu.new_world.tip"))).build(), 3, 0);
	}
}
