package de.supersettings.client.screen;

import com.mojang.blaze3d.platform.InputConstants;

import de.supersettings.client.compat.CompatContainerScreen;
import de.supersettings.client.mixin.ContainerScreenAccessor;
import de.supersettings.client.mixin.SlotAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;

/**
 * Kiste mit bis zu zwölf Reihen. Sie zeigt so viele Reihen, wie ins Fenster passen; der Rest wird mit Mausrad
 * oder Scrollbalken erreicht. Gezeichnet aus dem Vanilla-Kistenbild, also passend zu jedem Texturenpaket.
 */
public class BigChestScreen extends CompatContainerScreen {
	private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
	private static final Identifier SCROLLER = Identifier.withDefaultNamespace("container/creative_inventory/scroller");
	private static final int WIDTH = 176, EDGE = 7, BAR_SPACE = 18, SCROLLER_H = 15, HIDDEN = -10000;

	private int visibleRows;
	private int scroll;
	private boolean draggingBar;

	public BigChestScreen(ChestMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, 114 + menu.getRowCount() * 18);
	}

	private int maxScroll() {
		return menu.getRowCount() - visibleRows;
	}

	@Override
	protected void init() {
		visibleRows = Math.clamp((height - 118) / 18, 3, menu.getRowCount());
		scroll = Math.min(scroll, maxScroll());
		ContainerScreenAccessor size = (ContainerScreenAccessor) this;
		size.supersettings$setWidth(WIDTH + (maxScroll() > 0 ? BAR_SPACE : 0));
		size.supersettings$setHeight(114 + visibleRows * 18);
		inventoryLabelY = imageHeight - 94;
		placeSlots();
		super.init();
	}

	/** Nur die sichtbaren Reihen liegen im Fenster, darunter das Inventar. */
	private void placeSlots() {
		int chest = menu.getRowCount() * 9, inventoryTop = 18 + visibleRows * 18 + 13;
		for (int i = 0; i < menu.slots.size(); i++) {
			int y;
			if (i < chest) {
				int row = i / 9 - scroll;
				y = row >= 0 && row < visibleRows ? 18 + row * 18 : HIDDEN;
			} else {
				int row = (i - chest) / 9;
				y = inventoryTop + (row < 3 ? row * 18 : 58);
			}
			((SlotAccessor) menu.slots.get(i)).supersettings$setY(y);
		}
	}

	@Override
	protected boolean isShown(Slot slot) {
		return slot.y != HIDDEN;
	}

	private void scrollTo(int row) {
		int target = Math.clamp(row, 0, maxScroll());
		// Nicht, während ein Stapel über mehrere Plätze verteilt wird
		if (target == scroll || isSpreading()) return;
		scroll = target;
		placeSlots();
		slotsMoved();
	}

	// ---- Eingabe ----

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		if (super.mouseScrolled(x, y, dx, dy)) return true; // z. B. Auswahl in einem Bündel
		if (maxScroll() == 0 || dy == 0) return false;
		scrollTo(scroll - (int) Math.signum(dy));
		return true;
	}

	private int barX() {
		return leftPos + WIDTH - EDGE + 3;
	}

	private int barTop() {
		return topPos + 18;
	}

	private int barHeight() {
		return visibleRows * 18 - 2;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (maxScroll() > 0 && event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.x() >= barX() && event.x() < barX() + 12
				&& event.y() >= barTop() && event.y() < barTop() + barHeight()) {
			draggingBar = true;
			dragBar(event.y());
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!draggingBar) return super.mouseDragged(event, dx, dy);
		dragBar(event.y());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (!draggingBar) return super.mouseReleased(event);
		draggingBar = false;
		return true;
	}

	private void dragBar(double mouseY) {
		scrollTo((int) Math.round((mouseY - barTop() - SCROLLER_H / 2.0) / (barHeight() - SCROLLER_H) * maxScroll()));
	}

	// ---- Zeichnen ----

	@Override
	protected void drawBackground(GuiGraphicsExtractor g) {
		if (maxScroll() == 0) {
			drawPart(g, leftPos, 0, WIDTH);
			return;
		}
		drawPart(g, leftPos, 0, WIDTH - EDGE);
		// Platz für den Balken: ein Streifen leerer Rand, mehrmals nebeneinander
		for (int x = 0; x < BAR_SPACE; x += 3) drawPart(g, leftPos + WIDTH - EDGE + x, 4, 3);
		drawPart(g, leftPos + WIDTH - EDGE + BAR_SPACE, WIDTH - EDGE, EDGE);

		int x = barX(), y = barTop(), h = barHeight();
		g.fill(x - 1, y - 1, x + 12, y + h, 0xFF373737);
		g.fill(x, y, x + 13, y + h + 1, 0xFFFFFFFF);
		g.fill(x, y, x + 12, y + h, 0xFF8B8B8B);
		sprite(g, SCROLLER, x, y + (h - SCROLLER_H) * scroll / maxScroll(), 12, SCROLLER_H);
	}

	/** Senkrechter Ausschnitt des Kistenbilds: oberer Rand, Reihen (im Bild sind es sechs), Inventar. */
	private void drawPart(GuiGraphicsExtractor g, int x, int u, int w) {
		texture(g, TEXTURE, x, topPos, u, 0, w, 17);
		for (int row = 0; row < visibleRows; row += 6) {
			texture(g, TEXTURE, x, topPos + 17 + row * 18, u, 17, w, Math.min(6, visibleRows - row) * 18);
		}
		texture(g, TEXTURE, x, topPos + 17 + visibleRows * 18, u, 126, w, 96);
	}
}
