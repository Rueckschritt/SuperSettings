package de.supersettings.logic;

import org.jspecify.annotations.Nullable;

import de.supersettings.Live;
import de.supersettings.SuperSettings;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

/**
 * Leben und Tempo von Monstern sowie die Herzen der Spieler, jeweils über Attribut-Modifikatoren
 * mit eigener ID. Die vertragen sich mit Rüstung, Effekten und anderen Mods.
 */
public final class EntityScaling {
	private EntityScaling() {
	}

	private static final Identifier MONSTER_HEALTH = SuperSettings.id("monster_health");
	private static final Identifier MONSTER_SPEED = SuperSettings.id("monster_speed");
	private static final Identifier PLAYER_HEALTH = SuperSettings.id("max_hearts");

	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> apply(entity, Live.get()));
		// Nach dem Tod hat der Server schon "volle" 20 Punkte gesetzt, bevor unser Modifikator da war.
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			apply(newPlayer, Live.get());
			if (!alive) newPlayer.setHealth(newPlayer.getMaxHealth());
		});
	}

	/** Nach einer Änderung: alles, was schon geladen ist, sofort anpassen. */
	public static void update(MinecraftServer server, Live old, Live now) {
		if (old.monsterHealth == now.monsterHealth && old.monsterSpeed == now.monsterSpeed && old.maxHearts == now.maxHearts) return;
		for (ServerLevel level : server.getAllLevels()) {
			for (Entity e : level.getAllEntities()) apply(e, now);
		}
	}

	/** Monster im Sinne der Einstellungen. Zombie-Pferde sind Reittiere und bleiben normal. */
	public static boolean isMonster(@Nullable Entity e) {
		return e instanceof Mob && e.getType().getCategory() == MobCategory.MONSTER && !(e instanceof AbstractHorse);
	}

	private static void apply(Entity e, Live live) {
		if (e instanceof ServerPlayer p) {
			health(p, PLAYER_HEALTH, (live.maxHearts - 10) * 2, AttributeModifier.Operation.ADD_VALUE);
		} else if (isMonster(e)) {
			LivingEntity mob = (LivingEntity) e;
			health(mob, MONSTER_HEALTH, live.monsterHealth / 100.0 - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			modify(mob, Attributes.MOVEMENT_SPEED, MONSTER_SPEED, live.monsterSpeed / 100.0 - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		}
	}

	/** Höchstleben ändern und dabei den Anteil behalten: halb voll bleibt halb voll. */
	private static void health(LivingEntity e, Identifier id, double amount, AttributeModifier.Operation op) {
		float before = e.getMaxHealth();
		if (modify(e, Attributes.MAX_HEALTH, id, amount, op) && e.isAlive() && before > 0) {
			e.setHealth(Math.max(0.5F, e.getHealth() * e.getMaxHealth() / before));
		}
	}

	private static boolean modify(LivingEntity e, Holder<Attribute> attribute, Identifier id, double amount, AttributeModifier.Operation op) {
		AttributeInstance a = e.getAttribute(attribute);
		if (a == null) return false;
		AttributeModifier old = a.getModifier(id);
		if (amount == 0) return a.removeModifier(id);
		if (old != null && old.amount() == amount) return false;
		// "Permanent" heißt: wird mitgespeichert. Sonst ginge beim Laden das Leben über dem Vanilla-Wert verloren.
		a.addOrReplacePermanentModifier(new AttributeModifier(id, amount, op));
		return true;
	}
}
