package de.supersettings.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Bildschirm-Grundlage für Minecraft 26.4: hier heißt die Zeichen-Methode je nach Version anders. */
public abstract class CompatScreen extends Screen {
	protected CompatScreen(Component title) {
		super(title);
	}

	/** Zeichnet alles, was über den Knöpfen liegt. */
	protected abstract void drawContent(GuiGraphicsExtractor g, int mouseX, int mouseY);

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		drawContent(g, g.mouseX(), g.mouseY());
	}

	public static boolean isVisible(AbstractWidget w) {
		return w.isVisible();
	}

	public static void setVisible(AbstractWidget w, boolean visible) {
		w.setVisible(visible);
	}
}
