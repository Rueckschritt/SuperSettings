package de.supersettings.net;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import de.supersettings.SuperSettings;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Alle Netzwerk-Pakete. Der Server entscheidet alles, Clients schicken nur Wünsche.
 * <p>
 * {@link Hello} darf sich NIE ändern: damit erkennen auch sehr alte und sehr neue Versionen
 * einander. Alle anderen Pakete tragen {@link #PROTOCOL} im Namen. Passt die Nummer nicht,
 * kennt die Gegenseite das Paket gar nicht und kann es auch nicht falsch lesen.
 */
public final class Payloads {
	private Payloads() {
	}

	/** Erhöhen, sobald sich eines der Pakete (außer Hello) ändert. */
	public static final int PROTOCOL = 3;

	private static final StreamCodec<ByteBuf, Map<String, Integer>> VALUES =
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT, 4096);

	private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> versioned(String name) {
		return new CustomPacketPayload.Type<>(SuperSettings.id(name + "_v" + PROTOCOL));
	}

	/** In beide Richtungen: "Ich habe SuperSettings, Protokoll X, Version Y." */
	public record Hello(int protocol, String version) implements CustomPacketPayload {
		public static final Type<Hello> TYPE = new Type<>(SuperSettings.id("hello"));
		public static final StreamCodec<ByteBuf, Hello> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Hello::protocol, ByteBufCodecs.stringUtf8(64), Hello::version, Hello::new);

		public static Hello mine() {
			return new Hello(PROTOCOL, SuperSettings.version());
		}

		@Override
		public Type<Hello> type() {
			return TYPE;
		}
	}

	/**
	 * Wird nie verschickt. Dass der Client dieses Paket annimmt, verrät dem Server schon vor dem Beitritt,
	 * dass dort SuperSettings mit demselben Protokoll läuft, siehe {@link JoinCheck}.
	 */
	public record Present() implements CustomPacketPayload {
		public static final Type<Present> TYPE = versioned("present");
		public static final StreamCodec<ByteBuf, Present> CODEC = StreamCodec.unit(new Present());

		@Override
		public Type<Present> type() {
			return TYPE;
		}
	}

	/** Server -> Client: alle Abweichungen vom Standard, Rechte und eigene Presets. */
	public record Sync(Map<String, Integer> changed, List<String> presets, boolean canEdit, boolean difficultyLocked,
			boolean openMenu) implements CustomPacketPayload {
		public static final Type<Sync> TYPE = versioned("sync");
		public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(
				VALUES, Sync::changed, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(256)), Sync::presets,
				ByteBufCodecs.BOOL, Sync::canEdit, ByteBufCodecs.BOOL, Sync::difficultyLocked, ByteBufCodecs.BOOL, Sync::openMenu, Sync::new);

		@Override
		public Type<Sync> type() {
			return TYPE;
		}
	}

	/** Client -> Server: diese Werte ändern. */
	public record Change(Map<String, Integer> values) implements CustomPacketPayload {
		public static final Type<Change> TYPE = versioned("change");
		public static final StreamCodec<ByteBuf, Change> CODEC = StreamCodec.composite(VALUES, Change::values, Change::new);

		@Override
		public Type<Change> type() {
			return TYPE;
		}
	}

	public static final int REQUEST_SYNC = 0;
	public static final int APPLY_PRESET = 1;
	public static final int SAVE_PRESET = 2;
	public static final int DELETE_PRESET = 3;
	public static final int EXPORT_PRESET = 4;

	/** Client -> Server: ein Knopfdruck (siehe Konstanten), {@code name} ist das Preset. */
	public record Action(int kind, String name) implements CustomPacketPayload {
		public static final Type<Action> TYPE = versioned("action");
		public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Action::kind, ByteBufCodecs.stringUtf8(64), Action::name, Action::new);

		@Override
		public Type<Action> type() {
			return TYPE;
		}
	}

	/** Inhalt eines eigenen Presets. Client -> Server: unter diesem Namen speichern. Server -> Client: Antwort auf EXPORT_PRESET. */
	public record PresetData(String name, Map<String, Integer> values) implements CustomPacketPayload {
		public static final Type<PresetData> TYPE = versioned("preset_data");
		public static final StreamCodec<ByteBuf, PresetData> CODEC = StreamCodec.composite(
				ByteBufCodecs.stringUtf8(64), PresetData::name, VALUES, PresetData::values, PresetData::new);

		@Override
		public Type<PresetData> type() {
			return TYPE;
		}
	}
}
