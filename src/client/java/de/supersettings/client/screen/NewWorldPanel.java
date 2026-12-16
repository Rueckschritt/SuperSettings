package de.supersettings.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import de.supersettings.Preset;
import de.supersettings.PresetFiles;
import de.supersettings.Setting;
import de.supersettings.Settings;
import de.supersettings.SuperSettings;
import de.supersettings.client.DraftSource;
import de.supersettings.client.compat.CompatScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Die wichtigsten Einstellungen auf der ersten Seite von "Neue Welt erstellen".
 * <ul>
 * <li>Breites Fenster: eigene Spalte rechts neben den Vanilla-Knöpfen, auf gleicher Höhe.</li>
 * <li>Schmales Fenster: drei Doppelreihen darunter; die Vanilla-Knöpfe rücken dafür etwas zusammen.</li>
 * <li>Reicht auch das nicht (z. B. weil eine andere Mod Knöpfe ergänzt), fallen Reihen weg. Modus und
 * "Mehr Einstellungen…" bleiben am längsten.</li>
 * </ul>
 */
public final class NewWorldPanel {
	private static final int BUTTON_H = 20, VANILLA_SPACING = 8, TIGHT = 4, GAP = 8, MARGIN = 8;
	/** Überschrift samt Abstand, genauso hoch wie "Weltname" über dem Textfeld. */
	private static final int HEADLINE = 13;
	private static final int MIN_COLUMN = 160, MAX_COLUMN = 210;
	private static final int GOLD = 0xFFD866, GRAY = 0xA0A0A0;
	/** Spawn-Caps hinter "weniger", "normal" und "mehr". */
	private static final int FEWER = 30, NORMAL = 70, MORE = 140;

	private final Screen screen;
	private final DraftSource draft;
	private final StringWidget headline;
	private final Button mode, keepInventory, monsters, more;
	private final Slider hearts, day;

	public NewWorldPanel(Screen screen, DraftSource draft) {
		this.screen = screen;
		this.draft = draft;
		headline = new StringWidget(MAX_COLUMN, 9, Component.empty(), Minecraft.getInstance().font);
		mode = button(this::cycleMode);
		hearts = new Slider(Settings.require("max_hearts"));
		keepInventory = button(() -> {
			Setting s = Settings.require("keep_inventory");
			draft.set(Map.of(s.id, 1 - draft.get(s)));
		});
		monsters = button(this::cycleMonsters);
		day = new Slider(Settings.require("day_minutes"));
		more = button(() -> Minecraft.getInstance().gui.setScreen(new SettingsScreen(screen, draft)));
		refresh();
	}

	private static Button button(Runnable action) {
		return Button.builder(Component.empty(), b -> action.run()).build();
	}

	public List<AbstractWidget> widgets() {
		return List.of(headline, mode, hearts, keepInventory, monsters, day, more);
	}

	// ---- Anordnung ----

	/** Nach der Vanilla-Anordnung: beide Blöcke so verteilen, dass nichts überlappt. */
	public void place(GridLayout vanilla, ScreenRectangle area) {
		refresh();
		for (AbstractWidget w : widgets()) CompatScreen.setVisible(w, false);
		vanilla.rowSpacing(VANILLA_SPACING);
		vanilla.arrangeElements();
		int column = Math.min(MAX_COLUMN, area.width() - 2 * MARGIN - GAP - vanilla.getWidth());
		if (column >= MIN_COLUMN) placeBeside(vanilla, area, column);
		else placeBelow(vanilla, area);
	}

	private void placeBeside(GridLayout vanilla, ScreenRectangle area, int column) {
		List<AbstractWidget> rows = List.of(mode, hearts, keepInventory, monsters, day, more);
		int free = area.height() - 2 * TIGHT;
		int spacing = Math.clamp((free - HEADLINE - rows.size() * BUTTON_H) / (rows.size() - 1), 1, VANILLA_SPACING);
		int height = Math.max(vanilla.getHeight(), HEADLINE + rows.size() * (BUTTON_H + spacing) - spacing);
		int x = area.left() + (area.width() - vanilla.getWidth() - GAP - column) / 2;
		int y = area.top() + Math.max(TIGHT, (area.height() - height) / 6);
		vanilla.setPosition(x, y);
		x += vanilla.getWidth() + GAP;
		headline.setMaxWidth(column);
		show(headline, x, y, Math.min(column, headline.getWidth()), 9);
		y += HEADLINE;
		for (AbstractWidget w : rows) {
			show(w, x, y, column, BUTTON_H);
			y += BUTTON_H + spacing;
		}
	}

	private void placeBelow(GridLayout vanilla, ScreenRectangle area) {
		int spacing = VANILLA_SPACING;
		if (vanilla.getHeight() + 3 * (BUTTON_H + spacing) > area.height() - 2) {
			spacing = TIGHT;
			vanilla.rowSpacing(spacing);
			vanilla.arrangeElements();
		}
		int rows = Math.clamp((area.height() - 2 - vanilla.getHeight()) / (BUTTON_H + spacing), 0, 3);
		AbstractWidget[] order = switch (rows) {
			case 0 -> new AbstractWidget[0];
			case 1 -> new AbstractWidget[]{mode, more};
			case 2 -> new AbstractWidget[]{mode, hearts, keepInventory, more};
			default -> new AbstractWidget[]{mode, hearts, keepInventory, monsters, day, more};
		};
		int column = Math.min(MAX_COLUMN, (area.width() - 2 * MARGIN - TIGHT) / 2);
		int left = area.left() + (area.width() - 2 * column - TIGHT) / 2;
		int y = area.top() + (area.height() - vanilla.getHeight() - rows * (BUTTON_H + spacing)) / 2;
		vanilla.setPosition(area.left() + (area.width() - vanilla.getWidth()) / 2, y);
		y += vanilla.getHeight() + spacing;
		for (int i = 0; i < order.length; i++) {
			show(order[i], left + (i % 2) * (column + TIGHT), y + i / 2 * (BUTTON_H + spacing), column, BUTTON_H);
		}
	}

	private static void show(AbstractWidget w, int x, int y, int width, int height) {
		w.setRectangle(width, height, x, y);
		CompatScreen.setVisible(w, true);
	}

	// ---- Inhalt ----

	/** Alles neu beschriften; läuft nach jeder Änderung auf diesem Bildschirm oder im großen Menü. */
	public void refresh() {
		int changes = draft.changeCount();
		boolean vanilla = changes == 0 && draft.isNormal();
		Component summary = SuperSettings.t("new_world.headline", draft.modeText());
		headline.setMessage(summary.copy().withColor(vanilla ? GRAY : GOLD));

		MutableComponent modeValue = draft.baseText().copy();
		if (changes > 0) modeValue.append(" (+" + changes + ")");
		label(mode, SuperSettings.t("new_world.mode"), modeValue, !vanilla);
		mode.setTooltip(Tooltip.create(draft.baseDescription().copy().append("\n").append(SuperSettings.t("new_world.cycle.tip"))));

		Setting keep = Settings.require("keep_inventory");
		label(keepInventory, keep.name(), keep.valueText(draft.get(keep)), draft.get(keep) != keep.def);
		keepInventory.setTooltip(Tooltip.create(keep.description()));

		int cap = draft.get(Settings.require("cap_monster"));
		MutableComponent amount = SuperSettings.t("new_world.monsters." + monsterLevel().key);
		if (monsterLevel() != Monsters.OFF && cap != monsterLevel().cap) amount.append(" (" + cap + ")");
		label(monsters, SuperSettings.t("new_world.monsters"), amount, monsterLevel() != Monsters.NORMAL);
		monsters.setTooltip(Tooltip.create(SuperSettings.t("new_world.monsters.tip")));

		hearts.refresh();
		day.refresh();
		more.setMessage(SuperSettings.t("new_world.more"));
		more.setTooltip(Tooltip.create(summary.copy().append("\n").append(SuperSettings.t("new_world.more.tip"))));
	}

	private static void label(AbstractWidget w, Component name, Component value, boolean changed) {
		w.setMessage(labelText(name, value, changed));
	}

	private static Component labelText(Component name, Component value, boolean changed) {
		MutableComponent v = value.copy();
		return SuperSettings.t("new_world.label", name, changed ? v.withColor(GOLD) : v);
	}

	/** Nächster Modus (mit Umschalt der vorige): die sechs fertigen, danach alle eigenen Presets. */
	private void cycleMode() {
		List<String> names = new ArrayList<>();
		for (Preset p : Preset.values()) names.add(p.id);
		names.addAll(PresetFiles.list());
		String next = step(names, draft.baseName());
		if (draft.changeCount() == 0) {
			draft.applyPreset(next);
			return;
		}
		// Eigene Änderungen gingen verloren: erst fragen, genau wie im großen Menü
		Preset p = Preset.byId(next);
		Minecraft mc = Minecraft.getInstance();
		mc.gui.setScreen(new ConfirmScreen(yes -> {
			if (yes) draft.applyPreset(next);
			mc.gui.setScreen(screen);
		}, SuperSettings.t("menu.confirm.title"), SuperSettings.t("menu.preset.confirm", p != null ? p.text() : Component.literal(next))));
	}

	private enum Monsters {
		NORMAL("normal", NewWorldPanel.NORMAL), FEWER("fewer", NewWorldPanel.FEWER), MORE("more", NewWorldPanel.MORE), OFF("off", 0);

		final String key;
		final int cap;

		Monsters(String key, int cap) {
			this.key = key;
			this.cap = cap;
		}
	}

	private Monsters monsterLevel() {
		int cap = draft.get(Settings.require("cap_monster"));
		if (cap == 0 || draft.get(Settings.require("spawn_monsters")) == 0 || draft.get(Settings.require("spawn_mobs")) == 0) return Monsters.OFF;
		return cap < NORMAL ? Monsters.FEWER : cap > NORMAL ? Monsters.MORE : Monsters.NORMAL;
	}

	private void cycleMonsters() {
		Monsters next = step(List.of(Monsters.values()), monsterLevel());
		if (next == Monsters.OFF) draft.set(Map.of("spawn_monsters", 0));
		else draft.set(Map.of("spawn_monsters", 1, "spawn_mobs", 1, "cap_monster", next.cap));
	}

	private static <T> T step(List<T> list, T current) {
		int step = Minecraft.getInstance().hasShiftDown() ? -1 : 1;
		int i = list.indexOf(current);
		return i < 0 ? list.getFirst() : list.get(Math.floorMod(i + step, list.size()));
	}

	/** Schieberegler für eine Zahl aus dem Entwurf. */
	private final class Slider extends AbstractSliderButton {
		private final Setting setting;

		Slider(Setting setting) {
			super(0, 0, MAX_COLUMN, BUTTON_H, Component.empty(), 0);
			this.setting = setting;
			setTooltip(Tooltip.create(setting.description()));
		}

		void refresh() {
			value = (draft.get(setting) - setting.min) / (double) (setting.max - setting.min);
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			int v = draft.get(setting);
			setMessage(labelText(setting.name(), setting.valueText(v), v != setting.def));
		}

		@Override
		protected void applyValue() {
			draft.set(Map.of(setting.id, setting.min + (int) Math.round(value * (setting.max - setting.min))));
		}
	}
}
