package de.supersettings.client.mixin;

import java.util.Map;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import de.supersettings.NewWorldTemplate;
import de.supersettings.SuperSettings;
import de.supersettings.VanillaBinding;
import de.supersettings.client.DraftSource;
import de.supersettings.client.RecreatedWorld;
import de.supersettings.client.WorldTemplateHolder;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Vorlage für neue Welten. Spielregeln und Schwierigkeit schreibt sie direkt in die Vanilla-Auswahl
 * dieses Bildschirms, die eigenen Werte nimmt der neue Server beim Start ab (noch vor dem ersten Chunk).
 */
@Mixin(CreateWorldScreen.class)
public class CreateWorldScreenMixin implements WorldTemplateHolder {
	@Shadow
	@Final
	private WorldCreationUiState uiState;

	@Unique
	private final Map<String, Integer> supersettings$values = new TreeMap<>();
	@Unique
	private @Nullable DraftSource supersettings$draft;

	@Override
	public DraftSource supersettings$draft() {
		if (supersettings$draft == null) {
			supersettings$draft = new DraftSource(SuperSettings.t("menu.title_new_world"), supersettings$values, new VanillaBinding.Access() {
				@Override
				public GameRules rules() {
					return uiState.getGameRules();
				}

				@Override
				public @Nullable MinecraftServer server() {
					return null;
				}

				@Override
				public Difficulty difficulty() {
					return uiState.getDifficulty();
				}

				@Override
				public void setDifficulty(Difficulty difficulty) {
					uiState.setDifficulty(difficulty);
				}
			}, uiState::isHardcore, uiState::onChanged);
		}
		return supersettings$draft;
	}

	@Override
	public void supersettings$adopt(Map<String, Integer> oldWorld) {
		supersettings$values.putAll(oldWorld);
	}

	@ModifyReturnValue(method = "createFromExisting", at = @At("RETURN"))
	private static CreateWorldScreen supersettings$recreate(CreateWorldScreen screen, @Local(argsOnly = true) WorldCreationContext context) {
		((WorldTemplateHolder) screen).supersettings$adopt(RecreatedWorld.take(context));
		return screen;
	}

	@Inject(method = "createNewWorld", at = @At("HEAD"))
	private void supersettings$handOver(CallbackInfoReturnable<Boolean> cir) {
		NewWorldTemplate.arm(supersettings$values);
	}
}
