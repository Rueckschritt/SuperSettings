package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import de.supersettings.Live;
import de.supersettings.logic.Loot;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

@Mixin(ItemStack.class)
public class ItemStackMixin {
	/** Grenze beim Speichern und Laden (Vanilla: 99). Immer offen, sonst gingen große Stapel nach dem Abschalten verloren. */
	@ModifyConstant(method = "*", constant = @Constant(intValue = 99))
	private static int supersettings$storable(int vanilla) {
		return Live.STORABLE_STACK;
	}

	/** Vanilla verwirft z. B. beim Aufstellen einer Shulker-Kiste ganze Stapel, die über dem Limit liegen. */
	@ModifyExpressionValue(method = "validateStrict", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
	private static int supersettings$keepStack(int max) {
		return Live.get().keepBigStacks ? Live.STORABLE_STACK : max;
	}

	@ModifyExpressionValue(method = "validateContainedItemSizes", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemInstance;getMaxStackSize()I"))
	private static int supersettings$keepContained(int max) {
		return Live.get().keepBigStacks ? Live.STORABLE_STACK : max;
	}

	/** Behälter kürzen beim Einsetzen auf die Stapelgröße. Wurde sie verkleinert, wäre der Rest gelöscht. */
	@Inject(method = "limitSize", at = @At("HEAD"), cancellable = true)
	private void supersettings$neverCut(int max, CallbackInfo ci) {
		if (Live.get().keepBigStacks && max == ((ItemStack) (Object) this).getMaxStackSize()) ci.cancel();
	}

	@ModifyReturnValue(method = "processDurabilityChange", at = @At("RETURN"))
	private int supersettings$durability(int amount, int original, ServerLevel level, ServerPlayer player) {
		return Loot.wear(amount, level.getRandom());
	}
}
