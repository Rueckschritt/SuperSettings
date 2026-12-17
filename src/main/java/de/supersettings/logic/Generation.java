package de.supersettings.logic;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import de.supersettings.Live;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Weltgenerierung: Häufigkeit der Erze, Strukturen an/aus. Läuft auf mehreren Threads gleichzeitig und wirkt
 * nur, wenn ein Chunk entsteht. Steht alles auf Standard, ist die Welt Block für Block dieselbe wie ohne Mod.
 */
public final class Generation {
	private Generation() {
	}

	/** Sammel-Schalter für Strukturen aus Datenpaketen und anderen Mods. */
	public static final String OTHER = "other";

	/**
	 * Schalter im Menü. Jeder gilt für die Struktur mit genau diesem Namen und für alle Varianten
	 * ("village" für "village_plains", "village_taiga" …).
	 */
	public static final List<String> STRUCTURES = List.of("village", "pillager_outpost", "mineshaft", "stronghold", "trial_chambers",
			"ancient_city", "trail_ruins", "desert_pyramid", "jungle_pyramid", "swamp_hut", "igloo", "mansion", "monument", "ocean_ruin",
			"shipwreck", "buried_treasure", "ruined_portal", "abandoned_camp", "fortress", "bastion_remnant", "nether_fossil", "end_city", OTHER);

	/** Mehr Durchgänge pro Chunk würden das Erzeugen der Welt spürbar bremsen. */
	private static final int MAX_PERCENT = 1000;

	/** Struktur der laufenden Welt -> Schalter. */
	private static volatile Map<Structure, String> switches = Map.of();

	public static void start(MinecraftServer server) {
		Map<Structure, String> map = new IdentityHashMap<>();
		server.registryAccess().lookupOrThrow(Registries.STRUCTURE).listElements()
				.forEach(h -> map.put(h.value(), switchFor(h.key().identifier())));
		switches = map;
	}

	public static void stop() {
		switches = Map.of();
	}

	public static String switchFor(Identifier structure) {
		if (structure.getNamespace().equals("minecraft")) {
			for (String s : STRUCTURES) {
				if (structure.getPath().equals(s) || structure.getPath().startsWith(s + "_")) return s;
			}
		}
		return OTHER;
	}

	/** Soll diese Struktur nicht neu entstehen? Schon vorhandene bleiben und lassen sich weiter finden. */
	public static boolean blocked(Structure structure) {
		Live live = Live.get();
		return !live.structuresOff.isEmpty() && live.structuresOff.contains(switches.getOrDefault(structure, OTHER));
	}

	/** Ein Erz-Feature setzen: 250 % = zweimal und mit 50 % Chance ein drittes Mal, jedes Mal an neuen Stellen. */
	public static boolean placeOres(List<BlockState> blocks, RandomSource random, Placer original) {
		int percent = percent(blocks);
		if (percent == 100) return original.place();
		boolean placed = false;
		for (int i = percent / 100; i > 0; i--) placed |= original.place();
		if (percent % 100 != 0 && random.nextInt(100) < percent % 100) placed |= original.place();
		return placed;
	}

	@FunctionalInterface
	public interface Placer {
		boolean place();
	}

	private static int percent(List<BlockState> blocks) {
		Live live = Live.get();
		if (!live.oresChanged) return 100;
		for (BlockState b : blocks) {
			// Erde, Kies, Granit … sind für Minecraft auch "Erz-Features", haben hier aber keinen Regler
			if (b.is(ConventionalBlockTags.ORES)) return Math.min(MAX_PERCENT, live.oreFrequency * single(live, b) / 100);
		}
		return 100;
	}

	private static int single(Live live, BlockState b) {
		if (b.is(ConventionalBlockTags.COAL_ORES)) return live.ore("coal");
		if (b.is(ConventionalBlockTags.COPPER_ORES)) return live.ore("copper");
		if (b.is(ConventionalBlockTags.IRON_ORES)) return live.ore("iron");
		if (b.is(ConventionalBlockTags.GOLD_ORES)) return live.ore("gold");
		if (b.is(ConventionalBlockTags.REDSTONE_ORES)) return live.ore("redstone");
		if (b.is(ConventionalBlockTags.LAPIS_ORES)) return live.ore("lapis");
		if (b.is(ConventionalBlockTags.DIAMOND_ORES)) return live.ore("diamond");
		if (b.is(ConventionalBlockTags.EMERALD_ORES)) return live.ore("emerald");
		if (b.is(ConventionalBlockTags.QUARTZ_ORES)) return live.ore("quartz");
		if (b.is(ConventionalBlockTags.NETHERITE_SCRAP_ORES)) return live.ore("ancient_debris");
		return 100; // neue Erzarten aus anderen Mods: nur der gemeinsame Regler
	}
}
