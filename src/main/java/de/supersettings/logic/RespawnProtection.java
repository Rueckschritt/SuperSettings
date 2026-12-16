package de.supersettings.logic;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import de.supersettings.Live;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;

/** Einige Sekunden unverwundbar nach dem Tod. Wer selbst zuschlägt, verliert den Schutz. */
public final class RespawnProtection {
	private RespawnProtection() {
	}

	/** Spieler -> Server-Tick, an dem der Schutz endet. */
	private static final Map<UUID, Integer> UNTIL = new HashMap<>();

	public static void init() {
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			int seconds = Live.get().respawnProtection;
			if (!alive && seconds > 0) UNTIL.put(newPlayer.getUUID(), now(newPlayer) + seconds * 20);
		});
		AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
			if (!level.isClientSide()) UNTIL.remove(player.getUUID());
			return InteractionResult.PASS;
		});
	}

	public static boolean protects(ServerPlayer p, DamageSource source) {
		if (UNTIL.isEmpty() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false; // Leere, /kill
		Integer until = UNTIL.get(p.getUUID());
		if (until == null) return false;
		if (now(p) < until) return true;
		UNTIL.remove(p.getUUID());
		return false;
	}

	public static void clear() {
		UNTIL.clear();
	}

	private static int now(ServerPlayer p) {
		return p.level().getServer().getTickCount();
	}
}
