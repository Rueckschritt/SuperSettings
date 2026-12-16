package de.supersettings;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;

/** Verbindung zu einem Wert, den Minecraft selbst verwaltet. So gibt es immer nur EINE Wahrheit. */
public interface VanillaBinding {
	/** Wo die Vanilla-Werte liegen: laufender Server, "Neue Welt erstellen" oder ein Entwurf. */
	interface Access {
		GameRules rules();

		/** Laufender Server oder {@code null} (Spielregeln werden dann nur vorgemerkt). */
		@Nullable MinecraftServer server();

		Difficulty difficulty();

		void setDifficulty(Difficulty difficulty);
	}

	int read(Access a);

	void write(Access a, int value);

	static VanillaBinding bool(GameRule<Boolean> rule) {
		return new VanillaBinding() {
			@Override
			public int read(Access a) {
				return a.rules().get(rule) ? 1 : 0;
			}

			@Override
			public void write(Access a, int value) {
				a.rules().set(rule, value != 0, a.server());
			}
		};
	}

	static VanillaBinding integer(GameRule<Integer> rule) {
		return new VanillaBinding() {
			@Override
			public int read(Access a) {
				return a.rules().get(rule);
			}

			@Override
			public void write(Access a, int value) {
				a.rules().set(rule, value, a.server());
			}
		};
	}

	/** Zahl-Spielregel als Schalter: 0 = aus, beim Einschalten kommt der Vanilla-Wert zurück. */
	static VanillaBinding nonZero(GameRule<Integer> rule) {
		return new VanillaBinding() {
			@Override
			public int read(Access a) {
				return a.rules().get(rule) != 0 ? 1 : 0;
			}

			@Override
			public void write(Access a, int value) {
				a.rules().set(rule, value != 0 ? rule.defaultValue() : 0, a.server());
			}
		};
	}

	VanillaBinding DIFFICULTY = new VanillaBinding() {
		@Override
		public int read(Access a) {
			return a.difficulty().getId();
		}

		@Override
		public void write(Access a, int value) {
			a.setDifficulty(Difficulty.values()[Math.clamp(value, 0, 3)]);
		}
	};
}
