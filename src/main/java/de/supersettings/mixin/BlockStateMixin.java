package de.supersettings.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import de.supersettings.logic.Loot;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

/** Hier kommt jede Block-Beute vorbei: Abbauen, Explosionen, Kolben, Wasser. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public class BlockStateMixin {
	@ModifyReturnValue(method = "getDrops", at = @At("RETURN"))
	private List<ItemStack> supersettings$multiply(List<ItemStack> drops, LootParams.Builder params) {
		return Loot.blockDrops((BlockState) (Object) this, drops, params.getLevel().getRandom());
	}
}
