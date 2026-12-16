package de.supersettings.mixin;

import java.util.stream.IntStream;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import de.supersettings.Live;
import de.supersettings.logic.BigChests;

import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

@Mixin(ShulkerBoxBlockEntity.class)
public class ShulkerBoxBlockEntityMixin {
	@Shadow
	private NonNullList<ItemStack> itemStacks;

	@Inject(method = "<init>*", at = @At("RETURN"))
	private void supersettings$moreSpace(CallbackInfo ci) {
		itemStacks = NonNullList.withSize(BigChests.SLOTS, ItemStack.EMPTY);
	}

	@ModifyArg(method = "loadFromTag", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/core/NonNullList;withSize(ILjava/lang/Object;)Lnet/minecraft/core/NonNullList;"))
	private int supersettings$loadAll(int vanilla) {
		return BigChests.SLOTS;
	}

	@ModifyReturnValue(method = "getContainerSize", at = @At("RETURN"))
	private int supersettings$size(int vanilla) {
		return BigChests.size(itemStacks, Live.get().shulkerRows);
	}

	/** Für Trichter. */
	@ModifyReturnValue(method = "getSlotsForFace", at = @At("RETURN"))
	private int[] supersettings$slots(int[] vanilla) {
		int size = ((ShulkerBoxBlockEntity) (Object) this).getContainerSize();
		return size == vanilla.length ? vanilla : IntStream.range(0, size).toArray();
	}

	@Inject(method = "createMenu", at = @At("HEAD"), cancellable = true)
	private void supersettings$menu(int id, Inventory inventory, CallbackInfoReturnable<AbstractContainerMenu> cir) {
		ShulkerBoxBlockEntity self = (ShulkerBoxBlockEntity) (Object) this;
		if (self.getContainerSize() > 27) cir.setReturnValue(BigChests.shulkerMenu(id, inventory, self));
	}
}
