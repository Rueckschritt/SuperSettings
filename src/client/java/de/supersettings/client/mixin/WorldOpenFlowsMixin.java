package de.supersettings.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.datafixers.util.Pair;

import de.supersettings.SettingsState;
import de.supersettings.client.RecreatedWorld;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;

/** "Neu erstellen": neben den Spielregeln auch die SuperSettings der alten Welt einlesen. */
@Mixin(WorldOpenFlows.class)
public class WorldOpenFlowsMixin {
	@ModifyReturnValue(method = "recreateWorldData", at = @At("RETURN"))
	private Pair<LevelSettings, WorldCreationContext> supersettings$readOldSettings(Pair<LevelSettings, WorldCreationContext> data,
			LevelStorageSource.LevelStorageAccess access) {
		WorldCreationContext context = data.getSecond();
		RecreatedWorld.remember(context, SettingsState.readFrom(access.getLevelPath(LevelResource.DATA)));
		return data;
	}
}
