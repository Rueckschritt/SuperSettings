package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.check;
import static de.supersettings.gametest.TestUtil.set;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.datafixers.util.Pair;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Weltgenerierung in einer echten Welt mit festem Seed. Jeder Schritt nimmt Chunks, die es noch nicht gibt. */
public class GenerationClientTest implements FabricClientGameTest {
	private static final BlockPos ORIGIN = new BlockPos(2000 * 16, 64, 2000 * 16);

	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestSingleplayerContext world = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(ui -> ui.setSeed("SuperSettings")).create()) {
			TestServerContext server = world.getServer();
			server.runOnServer(s -> TestUtil.resetAll());
			server.runOnServer(s -> ores(s.getLevel(Level.NETHER)));
			// Eine Festung, die entsteht, solange der Schalter an ist. Minecraft merkt sie sich erst einen Tick später.
			BlockPos existing = server.computeOnServer(s -> locate(s.getLevel(Level.NETHER), fortress(s.getLevel(Level.NETHER)), ORIGIN, 100));
			check(existing != null, "Keine Festung gefunden");
			ctx.waitTicks(3);
			server.runOnServer(s -> structures(s.getLevel(Level.NETHER), existing));
			server.runOnServer(s -> overworld(s.overworld()));
			server.runOnServer(s -> TestUtil.resetAll());
		}
	}

	private static int ores(Map<BlockState, Integer> blocks) {
		return blocks.entrySet().stream().filter(e -> e.getKey().is(ConventionalBlockTags.ORES)).mapToInt(Map.Entry::getValue).sum();
	}

	private static void overworld(ServerLevel level) {
		int normal = ores(blocks(level, 1000));
		set("ore_frequency", 300);
		int more = ores(blocks(level, 1010));
		check(normal > 500 && more > normal * 1.8, "Oberwelt: normal " + normal + " Erze, 300 % " + more);

		// 0 %: übrig bleiben nur die großen Adern, und ohne sie fast nichts
		set("ore_frequency", 0);
		int[] veins = new int[2];
		for (int i = 0; i < 2; i++) {
			set("ore_veins", i == 0);
			for (int c = 0; c < 8; c++) {
				Map<BlockState, Integer> blocks = blocks(level, 1100 + i * 100 + c * 10);
				// In Fossilien stecken ein paar Kohle- und Diamanterze, die gehören zum Bauwerk
				blocks.keySet().removeIf(b -> b.is(ConventionalBlockTags.COAL_ORES) || b.is(ConventionalBlockTags.DIAMOND_ORES));
				veins[i] += ores(blocks);
			}
		}
		check(veins[0] > 0 && veins[1] == 0, "Große Adern an: " + veins[0] + " Erze, aus: " + veins[1]);

		HolderSet<Structure> villages = HolderSet.direct(level.registryAccess().lookupOrThrow(Registries.STRUCTURE).listElements()
				.filter(s -> s.key().identifier().getPath().startsWith("village_")).map(s -> (Holder<Structure>) s).toList());
		BlockPos from = new BlockPos(3000 * 16, 64, 3000 * 16);
		set("structure_village", false);
		check(locate(level, villages, from, 20) == null, "Dorf trotz AUS");
		set("structure_village", true);
		check(locate(level, villages, from, 20) != null, "Kein Dorf trotz AN");
		TestUtil.resetAll();
		System.out.println("[Test] Oberwelt, Erze in 16 Chunks: 100 % " + normal + ", 300 % " + more + ". Adern an/aus: " + veins[0] + "/" + veins[1]);
	}

	private static void ores(ServerLevel nether) {
		int normal = count(nether, 1000, Blocks.NETHER_QUARTZ_ORE);
		set("ore_quartz", 0);
		Map<BlockState, Integer> none = blocks(nether, 1100);
		check(none.getOrDefault(Blocks.NETHER_QUARTZ_ORE.defaultBlockState(), 0) == 0, "Quarz trotz 0 %");
		check(none.getOrDefault(Blocks.NETHER_GOLD_ORE.defaultBlockState(), 0) > 0, "Gold fehlt, obwohl nur Quarz aus ist");
		set("ore_quartz", 300);
		int more = count(nether, 1200, Blocks.NETHER_QUARTZ_ORE);
		check(normal > 100 && more > normal * 1.8, "Quarz: normal " + normal + ", 300 % " + more);
		// Regler multiplizieren sich: 50 % von 0 bleibt 0, und 0 % für alles schaltet jedes Erz ab
		set("ore_frequency", 0);
		none = blocks(nether, 1300);
		for (var ore : List.of(Blocks.NETHER_QUARTZ_ORE, Blocks.NETHER_GOLD_ORE, Blocks.ANCIENT_DEBRIS)) {
			check(none.getOrDefault(ore.defaultBlockState(), 0) == 0, ore + " trotz 0 %");
		}
		// Kies und Seelensand sind technisch auch "Erze", bleiben aber
		check(none.getOrDefault(Blocks.GRAVEL.defaultBlockState(), 0) + none.getOrDefault(Blocks.SOUL_SAND.defaultBlockState(), 0)
				+ none.getOrDefault(Blocks.BLACKSTONE.defaultBlockState(), 0) > 0, "Auch Nicht-Erze fehlen");
		TestUtil.resetAll();
		System.out.println("[Test] Quarz in 16 Chunks: 100 % " + normal + ", 300 % " + more);
	}

	private static int count(ServerLevel level, int chunk, Block block) {
		return blocks(level, chunk).getOrDefault(block.defaultBlockState(), 0);
	}

	/** Alle Blöcke in 4x4 frisch erzeugten Chunks. */
	static Map<BlockState, Integer> blocks(ServerLevel level, int chunk) {
		Map<BlockState, Integer> out = new HashMap<>();
		for (int x = chunk; x < chunk + 4; x++) {
			for (int z = chunk; z < chunk + 4; z++) {
				for (var section : level.getChunk(x, z).getSections()) section.getStates().count((s, n) -> out.merge(s, n, Integer::sum));
			}
		}
		return out;
	}

	private static HolderSet<Structure> fortress(ServerLevel nether) {
		return HolderSet.direct(holder(nether, "fortress"));
	}

	private static void structures(ServerLevel nether, BlockPos existing) {
		HolderSet<Structure> fortress = fortress(nether), bastion = HolderSet.direct(holder(nether, "bastion_remnant"));
		set("structure_fortress", false);
		int[] off = starts(nether, 3000, fortress.get(0).value(), bastion.get(0).value());
		check(off[0] == 0, off[0] + " Festungen trotz AUS");
		check(off[1] > 0, "Bastionen fehlen, obwohl nur Festungen aus sind");
		set("structure_fortress", true);
		int[] on = starts(nether, 4000, fortress.get(0).value(), bastion.get(0).value());
		check(on[0] > 0, "Keine Festungen trotz AN");
		// Ohne Festungen rücken keine Bastionen nach: 60 % statt 100 % der Plätze
		int places = on[0] + on[1];
		check(off[1] < places * 0.85, "Bastionen ersetzen die Festungen: " + off[1] + " von " + places);

		set("structure_fortress", false);
		check(locate(nether, fortress, new BlockPos(6000 * 16, 64, 6000 * 16), 10) == null, "Suche findet eine abgeschaltete Festung");
		BlockPos again = locate(nether, fortress, ORIGIN, 100);
		check(existing.equals(again), "Vorhandene Festung nicht mehr auffindbar: " + again + " statt " + existing);
		System.out.println("[Test] Festungen/Bastionen aus: " + off[0] + "/" + off[1] + ", an: " + on[0] + "/" + on[1]);
	}

	private static Holder<Structure> holder(ServerLevel level, String name) {
		return level.registryAccess().lookupOrThrow(Registries.STRUCTURE).listElements()
				.filter(s -> s.key().identifier().getPath().equals(name)).findFirst().orElseThrow();
	}

	static BlockPos locate(ServerLevel level, HolderSet<Structure> what, BlockPos from, int radius) {
		Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator().findNearestMapStructure(level, what, from, radius, false);
		return found == null ? null : found.getFirst();
	}

	/** Wie oft die beiden Strukturen in 135x135 Chunks beginnen (25 mögliche Plätze). */
	private static int[] starts(ServerLevel level, int chunk, Structure a, Structure b) {
		int[] n = new int[2];
		var state = level.getChunkSource().getGeneratorState();
		var sets = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).listElements()
				.filter(s -> s.value().structures().stream().anyMatch(e -> e.structure().value() == a)).toList();
		for (int x = chunk; x < chunk + 135; x++) {
			for (int z = chunk; z < chunk + 135; z++) {
				int cx = x, cz = z;
				if (sets.stream().noneMatch(s -> s.value().placement().isStructureChunk(state, cx, cz))) continue;
				var all = level.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS).getAllStarts();
				if (all.containsKey(a) && !all.get(a).getPieces().isEmpty()) n[0]++;
				if (all.containsKey(b) && !all.get(b).getPieces().isEmpty()) n[1]++;
			}
		}
		return n;
	}
}
