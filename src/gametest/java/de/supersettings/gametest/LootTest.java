package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.check;
import static de.supersettings.gametest.TestUtil.set;

import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Drops von Blöcken, Erzen und Mobs, Bonus-Chance, Haltbarkeit. */
public class LootTest {
	private ServerLevel level;
	private BlockPos o;

	@GameTest(maxTicks = 200, environment = "supersettings:loot")
	public void loot(GameTestHelper h) {
		level = h.getLevel();
		TestUtil.resetAll();
		o = h.absolutePos(new BlockPos(3, 1, 3));
		TestUtil.platform(level, o, 4);
		ServerPlayer p = MockPlayers.joinFresh(level, "Looter", TestUtil.center(o.offset(3, 0, 3)));
		h.startSequence().thenIdle(5).thenExecute(() -> {
			ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
			ItemStack silk = pick.copy();
			silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);

			// ---- Blöcke und Erze haben getrennte Regler ----
			check(drops(Blocks.STONE, pick, Items.COBBLESTONE) == 1, "Vanilla-Stein falsch");
			set("block_drops", 300);
			check(drops(Blocks.STONE, pick, Items.COBBLESTONE) == 3, "Block-Drops 300 % wirken nicht");
			check(drops(Blocks.DIAMOND_ORE, pick, Items.DIAMOND) == 1, "Block-Drops wirken auf Erze");
			check(drops(Blocks.CHEST, pick, Items.CHEST) == 1, "Kisten werden vervielfacht");
			check(drops(Blocks.SHULKER_BOX, pick, Items.SHULKER_BOX) == 1, "Shulker-Kisten werden vervielfacht");
			set("ore_drops", 500);
			check(drops(Blocks.DIAMOND_ORE, pick, Items.DIAMOND) == 5, "Erz-Drops 500 % wirken nicht");
			check(drops(Blocks.DEEPSLATE_DIAMOND_ORE, pick, Items.DIAMOND) == 5, "Erz-Drops wirken nicht auf Tiefenschiefer");
			check(drops(Blocks.DIAMOND_ORE, silk, Items.DIAMOND_ORE) == 1, "Erzblock mit Behutsamkeit wird vermehrt");
			set("block_drops", 0);
			check(drops(Blocks.STONE, pick, Items.COBBLESTONE) == 0, "Block-Drops 0 % wirken nicht");

			// 150 %: im Schnitt, mit Würfeln
			set("block_drops", 150);
			int sum = 0;
			for (int i = 0; i < 1000; i++) sum += drops(Blocks.STONE, pick, Items.COBBLESTONE);
			check(sum > 1400 && sum < 1600, "150 % ergeben " + sum + " statt etwa 1500");

			// Richtig abbauen, auch durch eine Explosion
			set("block_drops", 400);
			level.setBlockAndUpdate(o, Blocks.DIRT.defaultBlockState());
			level.destroyBlock(o, true, p);
			check(lying(Items.DIRT) == 4, "Abgebaut: " + lying(Items.DIRT) + " Erde statt 4");
			clear();

			// ---- Bonus ----
			set("block_drops", 100);
			set("ore_drops", 100);
			set("bonus_drop_chance", 100);
			check(drops(Blocks.STONE, pick, Items.COBBLESTONE) == 2 && drops(Blocks.DIAMOND_ORE, pick, Items.DIAMOND) == 2, "Bonus 100 % verdoppelt nicht");
			set("bonus_drop_chance", 20);
			sum = 0;
			for (int i = 0; i < 1000; i++) sum += drops(Blocks.STONE, pick, Items.COBBLESTONE);
			check(sum > 1140 && sum < 1260, "Bonus 20 % ergibt " + sum + " statt etwa 1200");
			set("bonus_drop_chance", 0);

			// ---- Mobs (ein Schwein lässt 1 bis 3 Fleisch fallen) ----
			int normal = pig();
			check(normal >= 1 && normal <= 3, "Vanilla-Schwein: " + normal);
			set("mob_drops", 1000);
			int many = pig();
			check(many >= 10 && many <= 30 && many % 10 == 0, "Mob-Drops 1000 %: " + many);
			set("mob_drops", 0);
			check(pig() == 0, "Mob-Drops 0 % wirken nicht");
			set("mob_drops", 100);

			// ---- Haltbarkeit ----
			check(wear(p, 600) == 600, "Vanilla-Haltbarkeit falsch");
			set("item_durability", 200);
			int half = wear(p, 600);
			check(half > 240 && half < 360, "200 % Haltbarkeit: " + half + " Schaden statt etwa 300");
			set("item_durability", 50);
			check(wear(p, 600) == 1200, "50 % Haltbarkeit falsch");
			set("unbreakable_items", true);
			check(wear(p, 600) == 0, "Unzerstörbar wirkt nicht");
			TestUtil.resetAll();
			MockPlayers.leaveAll(level);
		}).thenSucceed();
	}

	private int drops(Block block, ItemStack tool, Item item) {
		var entity = block instanceof net.minecraft.world.level.block.EntityBlock e ? e.newBlockEntity(o, block.defaultBlockState()) : null;
		return Block.getDrops(block.defaultBlockState(), level, o, entity, null, tool).stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	private List<ItemEntity> entities() {
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(6));
	}

	private int lying(Item item) {
		return entities().stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
	}

	private void clear() {
		entities().forEach(ItemEntity::discard);
	}

	private int pig() {
		clear();
		LivingEntity pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
		pig.setPos(TestUtil.center(o));
		level.addFreshEntity(pig);
		pig.kill(level);
		int n = lying(Items.PORKCHOP);
		clear();
		return n;
	}

	private static int wear(ServerPlayer p, int uses) {
		p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
		for (int i = 0; i < uses; i++) p.getMainHandItem().hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
		return p.getMainHandItem().getDamageValue();
	}
}
