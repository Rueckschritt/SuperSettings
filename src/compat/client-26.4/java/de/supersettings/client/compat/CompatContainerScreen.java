package de.supersettings.client.compat;

import java.util.List;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;

/** Grundlage für eigene Behälter-Fenster in Minecraft 26.4: Zeichnen und Plätze gehen je nach Version anders. */
public abstract class CompatContainerScreen extends AbstractContainerScreen<ChestMenu> {
	protected CompatContainerScreen(ChestMenu menu, Inventory inventory, Component title, int width, int height) {
		super(menu, inventory, title, width, height);
	}

	protected abstract void drawBackground(GuiGraphicsExtractor g);

	/** Liegt der Platz gerade im sichtbaren Teil? */
	protected abstract boolean isShown(Slot slot);

	/** Nach dem Verschieben der Plätze aufrufen. Hier ist jeder Platz ein eigenes Bedienelement mit fester Lage. */
	protected void slotsMoved() {
		updateSlotWidgets();
	}

	@Override
	protected void updateSlotWidgets() {
		List<SlotWidget> widgets = menu.slots.stream().filter(this::isShown)
				.map(s -> new SlotWidget(s, minecraft, imageWidth, leftPos, topPos, SlotWidget.defaultTooltip(minecraft))).toList();
		setSlotWidgets(widgets);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		drawBackground(g);
	}

	/** Wird gerade ein Stapel mit gedrückter Maustaste über mehrere Plätze verteilt? */
	protected boolean isSpreading() {
		return !quickCraftSlots.isEmpty();
	}

	protected static void texture(GuiGraphicsExtractor g, Identifier texture, int x, int y, int u, int v, int w, int h) {
		g.blit(GuiPipeline.TEXTURED, texture, x, y, u, v, w, h, 256, 256);
	}

	protected static void sprite(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h) {
		g.blitSprite(GuiPipeline.TEXTURED, sprite, x, y, w, h);
	}

	public static void register(MenuType<ChestMenu> type, MenuScreens.ScreenConstructor<ChestMenu, CompatContainerScreen> factory) {
		Registry.register(BuiltInClientRegistries.MENU_SCREEN,
				ResourceKey.create(ClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(type)),
				// Jeder Eintrag braucht hier ein eigenes Objekt, dasselbe zweimal lehnt Minecraft ab
				new MenuScreens.ScreenConstructor<ChestMenu, CompatContainerScreen>() {
					@Override
					public CompatContainerScreen create(ChestMenu menu, Inventory inventory, Component title) {
						return factory.create(menu, inventory, title);
					}
				});
	}
}
