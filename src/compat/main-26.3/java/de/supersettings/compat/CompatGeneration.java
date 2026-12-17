package de.supersettings.compat;

import java.util.List;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.AbstractOreFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Weltgenerierung für Minecraft 26.3 und 26.4. */
public final class CompatGeneration {
	private CompatGeneration() {
	}

	/** Verlassene Lager gibt es seit 26.3. */
	public static final boolean ABANDONED_CAMPS = true;

	/** Blöcke, die ein Erz-Feature setzt; leer bei allen anderen Features. */
	public static List<BlockState> oreBlocks(PlacedFeature feature) {
		return feature.feature().value() instanceof AbstractOreFeature ore ? ore.targetStates().stream().map(t -> t.state()).toList() : List.of();
	}
}
