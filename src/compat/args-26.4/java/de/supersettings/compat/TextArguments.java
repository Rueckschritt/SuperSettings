package de.supersettings.compat;

import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionProviders;

/** Text-Argumente und Vorschläge für Befehle: ab 26.4 nimmt Minecraft nur noch seine eigenen Klassen dafür an. */
public final class TextArguments {
	private TextArguments() {
	}

	/** Ein Wort (Buchstaben, Ziffern, _ - . +). */
	public static ArgumentType<String> word() {
		return StringArgument.word();
	}

	/** Der ganze Rest der Zeile. */
	public static ArgumentType<String> rest() {
		return StringArgument.greedyString();
	}

	/** Vorschläge, die immer der Server berechnet. */
	public static SuggestionProvider<CommandSourceStack> suggest(BiFunction<CommandContext<?>, SuggestionsBuilder, CompletableFuture<Suggestions>> f) {
		return SuggestionProviders.serverOnly((server, ctx, builder) -> f.apply(ctx, builder));
	}
}
