package de.supersettings;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import de.supersettings.compat.TextArguments;
import de.supersettings.net.ServerNet;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

/**
 * {@code /supersettings} öffnet das Menü. Dazu {@code get}, {@code set}, {@code preset},
 * {@code savepreset}, {@code deletepreset} und {@code reset}. Ansehen darf jeder, ändern nur Host/OP.
 */
public final class SuperCommand {
	private SuperCommand() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("supersettings")
						.executes(SuperCommand::open)
						.then(Commands.literal("get")
								.then(Commands.argument("name", TextArguments.word()).suggests(TextArguments.suggest(SuperCommand::suggestNames))
										.executes(SuperCommand::get)))
						.then(Commands.literal("set")
								.then(Commands.argument("name", TextArguments.word()).suggests(TextArguments.suggest(SuperCommand::suggestNames))
										.then(Commands.argument("value", TextArguments.word()).suggests(TextArguments.suggest(SuperCommand::suggestValues))
												.executes(editing(ctx -> set(ctx, false)))
												.then(Commands.literal("confirm").executes(editing(ctx -> set(ctx, true)))))))
						.then(Commands.literal("preset")
								.then(Commands.argument("preset", TextArguments.rest()).suggests(TextArguments.suggest((c, b) -> suggestPresets(b, true)))
										.executes(editing(SuperCommand::preset))))
						.then(Commands.literal("savepreset")
								.then(Commands.argument("preset", TextArguments.rest()).executes(editing(SuperCommand::savePreset))))
						.then(Commands.literal("deletepreset")
								.then(Commands.argument("preset", TextArguments.rest()).suggests(TextArguments.suggest((c, b) -> suggestPresets(b, false)))
										.executes(editing(SuperCommand::deletePreset))))
						.then(Commands.literal("reset")
								.executes(editing(SuperCommand::resetAll))
								.then(Commands.argument("name", TextArguments.word()).suggests(TextArguments.suggest(SuperCommand::suggestNames))
										.executes(editing(SuperCommand::resetOne))))));
	}

	/**
	 * Erst beim Ausführen prüfen statt mit {@code requires}: So bekommt man eine verständliche Meldung statt
	 * "unbekannter Befehl", und 26.4 erlaubt dort ohnehin nur noch reine OP-Stufen (kein "ist Host").
	 */
	private static Command<CommandSourceStack> editing(Command<CommandSourceStack> command) {
		return ctx -> mayEdit(ctx.getSource()) ? command.run(ctx) : fail(ctx, SuperSettings.t("msg.no_permission"));
	}

	private static boolean mayEdit(CommandSourceStack src) {
		ServerPlayer p = src.getPlayer();
		return src.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) || p != null && SettingsManager.canEdit(p);
	}

	private static int open(CommandContext<CommandSourceStack> ctx) {
		ServerPlayer p = ctx.getSource().getPlayer();
		if (p == null) return fail(ctx, SuperSettings.t("msg.players_only"));
		if (!ServerNet.openMenu(p)) {
			// Dieser Client kann unsere Texte nicht übersetzen, deshalb fester englischer Text
			return fail(ctx, Component.literal("The menu needs a matching version of SuperSettings on your client (server: "
					+ SuperSettings.version() + ")."));
		}
		return 1;
	}

	private static @Nullable Setting setting(CommandContext<CommandSourceStack> ctx) {
		String id = StringArgumentType.getString(ctx, "name");
		Setting s = Settings.get(id);
		if (s == null) fail(ctx, SuperSettings.t("msg.unknown_setting", id));
		return s;
	}

	private static int get(CommandContext<CommandSourceStack> ctx) {
		Setting s = setting(ctx);
		if (s == null) return 0;
		int v = SettingsManager.values().get(s);
		ctx.getSource().sendSuccess(() -> SuperSettings.t("msg.value", s.name(), s.valueText(v), s.valueText(s.def)), false);
		return 1;
	}

	private static int set(CommandContext<CommandSourceStack> ctx, boolean confirmed) {
		Setting s = setting(ctx);
		if (s == null) return 0;
		String text = StringArgumentType.getString(ctx, "value");
		Integer v = s.parse(text);
		if (v == null) {
			return fail(ctx, SuperSettings.t("msg.bad_value", text, switch (s.type) {
				case BOOL -> "true, false";
				case CHOICE -> String.join(", ", s.choices);
				case INT -> s.min + " – " + s.max;
			}));
		}
		// Wie im Menü: vor dem Einschalten von Experimentellem warnen
		if (s.risky() && !confirmed && v != s.def && SettingsManager.values().get(s) == s.def) {
			return fail(ctx, SuperSettings.t("msg.confirm", s.warning(), "/supersettings set " + s.id + " " + text + " confirm"));
		}
		SettingsManager.set(Map.of(s.id, v));
		// Tatsächlichen Wert melden (in Hardcore-Welten lässt sich z. B. die Schwierigkeit nicht ändern)
		int now = SettingsManager.values().get(s);
		if (now != v) return fail(ctx, SuperSettings.t("msg.locked", s.name()));
		ctx.getSource().sendSuccess(() -> SuperSettings.t("msg.set", s.name(), s.valueText(now)), true);
		return 1;
	}

	private static int preset(CommandContext<CommandSourceStack> ctx) {
		String name = StringArgumentType.getString(ctx, "preset").trim();
		if (!SettingsManager.applyPreset(name)) return fail(ctx, SuperSettings.t("msg.unknown_preset", name));
		Preset p = Preset.byId(name);
		ctx.getSource().sendSuccess(() -> SuperSettings.t("msg.preset", p != null ? p.text() : Component.literal(name)), true);
		return 1;
	}

	private static int savePreset(CommandContext<CommandSourceStack> ctx) {
		String name = StringArgumentType.getString(ctx, "preset").trim();
		if (!PresetFiles.validName(name)) return fail(ctx, SuperSettings.t("msg.bad_preset_name"));
		if (!PresetFiles.save(name, SettingsManager.values().changed())) return fail(ctx, SuperSettings.t("msg.save_failed"));
		ServerNet.syncAll(ctx.getSource().getServer());
		ctx.getSource().sendSuccess(() -> SuperSettings.t("msg.preset_saved", name), true);
		return 1;
	}

	private static int deletePreset(CommandContext<CommandSourceStack> ctx) {
		String name = StringArgumentType.getString(ctx, "preset").trim();
		if (!PresetFiles.delete(name)) return fail(ctx, SuperSettings.t("msg.unknown_preset", name));
		ServerNet.syncAll(ctx.getSource().getServer());
		ctx.getSource().sendSuccess(() -> SuperSettings.t("msg.preset_deleted", name), true);
		return 1;
	}

	private static int resetAll(CommandContext<CommandSourceStack> ctx) {
		SettingsManager.reset(Settings.all());
		ctx.getSource().sendSuccess(() -> SuperSettings.t("msg.reset_all"), true);
		return 1;
	}

	private static int resetOne(CommandContext<CommandSourceStack> ctx) {
		Setting s = setting(ctx);
		if (s == null) return 0;
		SettingsManager.reset(List.of(s));
		ctx.getSource().sendSuccess(() -> SuperSettings.t("msg.set", s.name(), s.valueText(SettingsManager.values().get(s))), true);
		return 1;
	}

	private static int fail(CommandContext<CommandSourceStack> ctx, Component text) {
		ctx.getSource().sendFailure(text);
		return 0;
	}

	// ---- Vorschläge (Tab-Taste) ----

	private static CompletableFuture<Suggestions> suggestNames(CommandContext<?> ctx, SuggestionsBuilder b) {
		return suggest(Settings.map().keySet(), b);
	}

	private static CompletableFuture<Suggestions> suggestValues(CommandContext<?> ctx, SuggestionsBuilder b) {
		Setting s = Settings.get(StringArgumentType.getString(ctx, "name"));
		if (s == null) return b.buildFuture();
		return suggest(switch (s.type) {
			case BOOL -> List.of("true", "false");
			case CHOICE -> s.choices;
			case INT -> List.of(Integer.toString(s.def));
		}, b);
	}

	private static CompletableFuture<Suggestions> suggestPresets(SuggestionsBuilder b, boolean builtIn) {
		if (builtIn) suggest(Stream.of(Preset.values()).map(p -> p.id).toList(), b);
		return suggest(PresetFiles.list(), b);
	}

	/** Findet auch Treffer mitten im Namen: "creeper" schlägt mob.creeper und creeper_explosions vor. */
	private static CompletableFuture<Suggestions> suggest(Collection<String> options, SuggestionsBuilder b) {
		for (String o : options) if (o.toLowerCase(Locale.ROOT).contains(b.getRemainingLowerCase())) b.suggest(o);
		return b.buildFuture();
	}
}
