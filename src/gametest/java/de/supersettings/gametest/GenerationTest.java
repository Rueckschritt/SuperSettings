package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.check;
import static de.supersettings.gametest.TestUtil.set;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import de.supersettings.Settings;
import de.supersettings.logic.Generation;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Weltgenerierung: Zuordnung und Rechnung. Die Testwelt ist überall flach und ohne Strukturen;
 * echte Landschaft prüft {@link GenerationClientTest}.
 */
public class GenerationTest {
	@GameTest(environment = "supersettings:generation")
	public void generation(GameTestHelper h) {
		TestUtil.resetAll();
		switches(h.getLevel());
		frequency();
		TestUtil.resetAll();
		h.succeed();
	}

	/** Jede Vanilla-Struktur dieser Version hat einen eigenen Schalter und umgekehrt. */
	private static void switches(ServerLevel level) {
		Set<String> used = new TreeSet<>(), offered = new TreeSet<>();
		level.registryAccess().lookupOrThrow(Registries.STRUCTURE).listElements().forEach(s -> used.add(Generation.switchFor(s.key().identifier())));
		for (var s : Settings.all()) if (s.group.equals(Settings.STRUCTURES)) offered.add(s.id.substring("structure_".length()));
		check(offered.remove(Generation.OTHER), "Schalter für andere Strukturen fehlt");
		check(used.equals(offered), "Strukturen " + used + ", aber Schalter " + offered);
		check(Generation.switchFor(Identifier.parse("other_mod:village")).equals(Generation.OTHER)
				&& Generation.switchFor(Identifier.parse("minecraft:villagers")).equals(Generation.OTHER), "Fremde Struktur falsch zugeordnet");
	}

	private static void frequency() {
		RandomSource random = RandomSource.create(1);
		check(average(random, Blocks.IRON_ORE) == 1, "Standard ist nicht genau einmal");
		set("ore_iron", 250);
		check(Math.abs(average(random, Blocks.DEEPSLATE_IRON_ORE) - 2.5) < 0.1 && average(random, Blocks.COAL_ORE) == 1, "250 % Eisen");
		set("ore_frequency", 50);
		check(Math.abs(average(random, Blocks.IRON_ORE) - 1.25) < 0.1 && Math.abs(average(random, Blocks.COAL_ORE) - 0.5) < 0.1, "Beide Regler zusammen");
		check(average(random, Blocks.DIRT) == 1 && average(random, Blocks.INFESTED_STONE) == 1, "Erde ist kein Erz");
		set("ore_frequency", 500);
		set("ore_iron", 500);
		check(average(random, Blocks.IRON_ORE) == 10, "Obergrenze 1000 %");
		for (String ore : Settings.ORES) {
			TestUtil.resetAll();
			set("ore_" + ore, 0);
			long none = List.of(Blocks.COAL_ORE, Blocks.COPPER_ORE, Blocks.IRON_ORE, Blocks.GOLD_ORE, Blocks.REDSTONE_ORE, Blocks.LAPIS_ORE,
					Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE, Blocks.NETHER_QUARTZ_ORE, Blocks.ANCIENT_DEBRIS).stream().filter(b -> average(random, b) == 0).count();
			check(none == 1, "ore_" + ore + " schaltet " + none + " Erze ab");
		}
		set("ore_gold", 0);
		check(average(random, Blocks.NETHER_GOLD_ORE) == 0, "Nethergold hört nicht auf den Gold-Regler");
	}

	private static double average(RandomSource random, Block block) {
		int[] n = new int[1];
		for (int i = 0; i < 4000; i++) {
			Generation.placeOres(List.of(block.defaultBlockState()), random, () -> {
				n[0]++;
				return true;
			});
		}
		return n[0] / 4000.0;
	}
}
