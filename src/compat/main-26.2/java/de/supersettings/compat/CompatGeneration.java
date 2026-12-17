package de.supersettings.compat;

import java.util.List;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Weltgenerierung für Minecraft 26.2. */
public final class CompatGeneration {
	private CompatGeneration() {
	}

	/** Verlassene Lager gibt es seit 26.3. */
	public static final boolean ABANDONED_CAMPS = false;

	/** Blöcke, die ein Erz-Feature setzt; leer bei allen anderen Features. */
	public static List<BlockState> oreBlocks(PlacedFeature feature) {
		return feature.feature().value().config() instanceof OreConfiguration ore ? ore.targetStates.stream().map(t -> t.state).toList() : List.of();
	}
}
