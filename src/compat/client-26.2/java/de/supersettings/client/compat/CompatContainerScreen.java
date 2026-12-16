package de.supersettings.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;

/** Grundlage für eigene Behälter-Fenster in Minecraft 26.2 und 26.3: Zeichnen und Plätze gehen je nach Version anders. */
public abstract class CompatContainerScreen extends AbstractContainerScreen<ChestMenu> {
	protected CompatContainerScreen(ChestMenu menu, Inventory inventory, Component title, int width, int height) {
		super(menu, inventory, title, width, height);
	}

	protected abstract void drawBackground(GuiGraphicsExtractor g);

	/** Liegt der Platz gerade im sichtbaren Teil? */
	protected abstract boolean isShown(Slot slot);

	/** Nach dem Verschieben der Plätze aufrufen. Hier zeichnet Minecraft sie immer dort, wo sie gerade sind. */
	protected void slotsMoved() {
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		drawBackground(g);
	}

	@Override
	protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
		if (isShown(slot)) super.extractSlot(g, slot, mouseX, mouseY);
	}

	/** Wird gerade ein Stapel mit gedrückter Maustaste über mehrere Plätze verteilt? */
	protected boolean isSpreading() {
		return isQuickCrafting && !quickCraftSlots.isEmpty();
	}

	protected static void texture(GuiGraphicsExtractor g, Identifier texture, int x, int y, int u, int v, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, w, h, 256, 256);
	}

	protected static void sprite(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h) {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h);
	}

	public static void register(MenuType<ChestMenu> type, MenuScreens.ScreenConstructor<ChestMenu, CompatContainerScreen> factory) {
		MenuScreens.register(type, factory);
	}
}
