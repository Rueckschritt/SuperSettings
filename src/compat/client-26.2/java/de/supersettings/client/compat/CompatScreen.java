package de.supersettings.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Bildschirm-Grundlage für Minecraft 26.2 und 26.3: hier heißt die Zeichen-Methode je nach Version anders. */
public abstract class CompatScreen extends Screen {
	protected CompatScreen(Component title) {
		super(title);
	}

	/** Zeichnet alles, was über den Knöpfen liegt. */
	protected abstract void drawContent(GuiGraphicsExtractor g, int mouseX, int mouseY);

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		drawContent(g, mouseX, mouseY);
	}

	public static boolean isVisible(AbstractWidget w) {
		return w.visible;
	}

	public static void setVisible(AbstractWidget w, boolean visible) {
		w.visible = visible;
	}
}
