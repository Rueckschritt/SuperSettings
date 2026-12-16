package de.supersettings.compat;

import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;

/** Text-Argumente und Vorschläge für Befehle: ab 26.4 nimmt Minecraft nur noch seine eigenen Klassen dafür an. */
public final class TextArguments {
	private TextArguments() {
	}

	/** Ein Wort (Buchstaben, Ziffern, _ - . +). */
	public static ArgumentType<String> word() {
		return StringArgumentType.word();
	}

	/** Der ganze Rest der Zeile. */
	public static ArgumentType<String> rest() {
		return StringArgumentType.greedyString();
	}

	/** Vorschläge, die immer der Server berechnet. */
	public static SuggestionProvider<CommandSourceStack> suggest(BiFunction<CommandContext<?>, SuggestionsBuilder, CompletableFuture<Suggestions>> f) {
		return f::apply;
	}
}
