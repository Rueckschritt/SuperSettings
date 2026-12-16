package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import de.supersettings.Live;
import de.supersettings.logic.BigChests;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Normale Kisten, Redstone- und Kupferkisten, siehe {@link BigChests}. */
@Mixin(ChestBlockEntity.class)
public class ChestBlockEntityMixin {
	@Shadow
	private NonNullList<ItemStack> items;

	@Inject(method = "<init>(Lnet/minecraft/world/level/block/entity/BlockEntityType;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V", at = @At("RETURN"))
	private void supersettings$moreSpace(CallbackInfo ci) {
		items = NonNullList.withSize(BigChests.SLOTS, ItemStack.EMPTY);
	}

	/** Auch beim Laden ist immer Platz für alles, was je in der Kiste lag. */
	@ModifyArg(method = "loadAdditional", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/core/NonNullList;withSize(ILjava/lang/Object;)Lnet/minecraft/core/NonNullList;"))
	private int supersettings$loadAll(int vanilla) {
		return BigChests.SLOTS;
	}

	@ModifyReturnValue(method = "getContainerSize", at = @At("RETURN"))
	private int supersettings$size(int vanilla) {
		return BigChests.size(items, Live.get().chestRows);
	}
}
