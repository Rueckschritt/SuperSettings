package de.supersettings.gametest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.KeyboardHandler;

/** Eigene Zwischenablage für den Test, damit er die echte des Computers nicht überschreibt. */
@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
	@Unique
	private String supersettings$text = "";

	@Inject(method = "getClipboard", at = @At("HEAD"), cancellable = true)
	private void supersettings$get(CallbackInfoReturnable<String> cir) {
		cir.setReturnValue(supersettings$text);
	}

	@Inject(method = "setClipboard", at = @At("HEAD"), cancellable = true)
	private void supersettings$set(String text, CallbackInfo ci) {
		supersettings$text = text;
		ci.cancel();
	}
}
