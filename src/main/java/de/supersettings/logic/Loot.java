package de.supersettings.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import de.supersettings.Live;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Beute vervielfachen und Haltbarkeit strecken. Bruchteile werden ausgewürfelt, im Schnitt stimmt es genau. */
public final class Loot {
	private Loot() {
	}

	public static List<ItemStack> blockDrops(BlockState state, List<ItemStack> drops, RandomSource random) {
		Live live = Live.get();
		// Kisten, Shulker-Kisten, Bienenstöcke usw. nie: sonst würde ihr Inhalt verdoppelt
		if (drops.isEmpty() || state.hasBlockEntity()) return drops;
		boolean ore = state.is(ConventionalBlockTags.ORES);
		int percent = ore ? live.oreDrops : live.blockDrops;
		if (percent == 100 && live.bonusDrops == 0) return drops;
		int times = bonus(random);
		List<ItemStack> out = new ArrayList<>();
		for (ItemStack stack : drops) {
			// Mit Behutsamkeit abgebauter Erzblock: sonst ließe sich ein Erz endlos setzen und vermehren
			if (ore && stack.is(state.getBlock().asItem()) && !state.is(Blocks.ANCIENT_DEBRIS)) out.add(stack);
			else multiply(stack, percent, times, random, out::add);
		}
		return out;
	}

	public static Consumer<ItemStack> mobDrops(RandomSource random, Consumer<ItemStack> original) {
		Live live = Live.get();
		if (live.mobDrops == 100 && live.bonusDrops == 0) return original;
		int times = bonus(random); // einmal pro Mob, nicht pro Item
		return stack -> multiply(stack, live.mobDrops, times, random, original);
	}

	private static int bonus(RandomSource random) {
		return random.nextInt(100) < Live.get().bonusDrops ? 2 : 1;
	}

	private static void multiply(ItemStack stack, int percent, int times, RandomSource random, Consumer<ItemStack> out) {
		int left = scale(stack.getCount() * times, percent, random);
		while (left > 0) {
			int n = Math.min(left, Math.max(1, stack.getMaxStackSize()));
			out.accept(stack.copyWithCount(n));
			left -= n;
		}
	}

	private static int scale(int count, int percent, RandomSource random) {
		int hundredths = count * percent;
		return hundredths / 100 + (random.nextInt(100) < hundredths % 100 ? 1 : 0);
	}

	/** Wie viel Haltbarkeit ein Einsatz kostet. 200 % Haltbarkeit = halber Verschleiß. */
	public static int wear(int amount, RandomSource random) {
		Live live = Live.get();
		if (amount <= 0 || live.durability == 100 && !live.unbreakable) return amount;
		if (live.unbreakable) return 0;
		int hundreds = amount * 100;
		return hundreds / live.durability + (random.nextInt(live.durability) < hundreds % live.durability ? 1 : 0);
	}
}
