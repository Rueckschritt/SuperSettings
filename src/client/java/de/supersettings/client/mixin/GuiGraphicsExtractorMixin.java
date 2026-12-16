package de.supersettings.client.mixin;

import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Drei- und vierstellige Stapelzahlen kleiner schreiben, sonst ragen sie in den Nachbarplatz. */
@Mixin(GuiGraphicsExtractor.class)
public class GuiGraphicsExtractorMixin {
	@WrapOperation(method = "itemCount", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V"))
	private void supersettings$smallCount(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color, boolean shadow, Operation<Void> original) {
		int width = font.width(text), gui = Minecraft.getInstance().getWindow().getGuiScale();
		// Nur ganze Bildschirm-Pixel pro Schriftpunkt, damit die Zahl scharf bleibt
		float scale = Math.max(1, gui * 4 / 5) / (float) gui;
		if (width <= 16 || scale == 1) {
			original.call(g, font, text, x, y, color, shadow);
			return;
		}
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x + width * (1 - scale), y + 8 * (1 - scale));
		pose.scale(scale, scale);
		original.call(g, font, text, 0, 0, color, shadow);
		pose.popMatrix();
	}
}
