package de.supersettings;

import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;

/**
 * Beschreibung einer Einstellung. Jeder Wert ist intern eine ganze Zahl:
 * Schalter 0/1, Auswahl = Position in {@link #choices}, sonst die Zahl selbst.
 */
public final class Setting {
	public enum Type {
		BOOL, INT, CHOICE
	}

	/** Wie eine Zahl angezeigt wird. NO_LIMIT: 0 bedeutet "kein Limit". */
	public enum Unit {
		NONE, PERCENT, MINUTES, SECONDS, HEARTS, NO_LIMIT, ROWS
	}

	public final String id;
	public final Category category;
	/** Zwischenüberschrift im Menü. */
	public final String group;
	public final Type type;
	public final Unit unit;
	public final int min, max, step, def;
	public final List<String> choices;
	/** Gehört der Wert Minecraft selbst (Spielregel, Schwierigkeit)? Dann wird er dort gelesen und geschrieben. */
	public final @Nullable VanillaBinding binding;
	/** Nur bei "Spawn-Häufigkeit" eines einzelnen Mobs. */
	public final @Nullable EntityType<?> mob;

	Setting(String id, Category category, String group, Type type, Unit unit, int min, int max, int step, int def,
			List<String> choices, @Nullable VanillaBinding binding, @Nullable EntityType<?> mob) {
		this.id = id;
		this.category = category;
		this.group = group;
		this.type = type;
		this.unit = unit;
		this.min = min;
		this.max = max;
		this.step = step;
		this.def = def;
		this.choices = choices;
		this.binding = binding;
		this.mob = mob;
	}

	public int clamp(int value) {
		return Math.clamp(value, min, max);
	}

	/**
	 * Kann beim Entfernen der Mod Items kosten. Solche Werte gehören fest zur Welt: Presets enthalten und
	 * verändern sie nie, und das Einschalten muss bestätigt werden.
	 */
	public boolean experimental() {
		return group.equals(Settings.EXPERIMENTAL);
	}

	/** Schalter, ohne den diese Einstellung nichts bewirkt, oder {@code null}. */
	public @Nullable Setting requires() {
		return id.equals("big_stack_size") ? Settings.require("big_stacks") : null;
	}

	/** Muss das Verlassen des Standardwerts bestätigt werden? (Die große Stapelgröße allein bewirkt noch nichts.) */
	public boolean risky() {
		return experimental() && requires() == null;
	}

	/** Frage vor dem Einschalten. */
	public Component warning() {
		return SuperSettings.t(id.equals("big_stacks") ? "warning.big_stacks" : "warning.chests");
	}

	public Component name() {
		return mob != null ? mob.getDescription() : SuperSettings.t("setting." + id);
	}

	public Component description() {
		return mob != null ? SuperSettings.t("setting.mob.tip") : SuperSettings.t("setting." + id + ".tip");
	}

	/** Wert, wie er im Menü und im Chat steht. */
	public Component valueText(int v) {
		return switch (type) {
			case BOOL -> SuperSettings.t(v != 0 ? "value.on" : "value.off");
			case CHOICE -> SuperSettings.t("choice." + id + "." + choices.get(clamp(v)));
			case INT -> switch (unit) {
				case PERCENT -> mob != null && v == 0 ? SuperSettings.t("value.off") : Component.literal(v + " %");
				case MINUTES -> SuperSettings.t("value.minutes", v);
				case SECONDS -> v == 0 ? SuperSettings.t("value.off") : SuperSettings.t("value.seconds", v);
				case HEARTS -> Component.literal(v + " ❤");
				case ROWS -> SuperSettings.t("value.rows", v);
				case NO_LIMIT -> v == 0 ? SuperSettings.t("value.no_limit") : Component.literal(Integer.toString(v));
				case NONE -> Component.literal(Integer.toString(v));
			};
		};
	}

	/** Wert als Text für Befehle und Preset-Dateien ("true", "50", "rain"). */
	public String format(int v) {
		return switch (type) {
			case BOOL -> Boolean.toString(v != 0);
			case CHOICE -> choices.get(clamp(v));
			case INT -> Integer.toString(clamp(v));
		};
	}

	/** Gegenstück zu {@link #format}; {@code null}, wenn der Text nicht passt oder außerhalb der Grenzen liegt. */
	public @Nullable Integer parse(String text) {
		String s = text.trim().toLowerCase(Locale.ROOT);
		switch (type) {
			case BOOL -> {
				return switch (s) {
					case "true", "on", "an", "1" -> 1;
					case "false", "off", "aus", "0" -> 0;
					default -> null;
				};
			}
			case CHOICE -> {
				int i = choices.indexOf(s);
				return i < 0 ? null : (Integer) i;
			}
			default -> {
				try {
					int v = Integer.parseInt(s);
					return v < min || v > max ? null : (Integer) v;
				} catch (NumberFormatException e) {
					return null;
				}
			}
		}
	}
}
