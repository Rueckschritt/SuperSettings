package de.supersettings.client.screen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import de.supersettings.Category;
import de.supersettings.Preset;
import de.supersettings.Setting;
import de.supersettings.Settings;
import de.supersettings.SuperSettings;
import de.supersettings.client.SettingsSource;
import de.supersettings.client.SuperSettingsClient;
import de.supersettings.client.compat.CompatScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Das Einstellungsmenü. Von oben nach unten: Titel und Suche, Schwierigkeits-Modi, Reiter,
 * scrollbare Liste, untere Knopfleiste. Die Liste scrollt zeilenweise, dadurch wird nie ein
 * Knopf angeschnitten. Wer nicht ändern darf, sieht alles mit ausgegrauten Reglern.
 */
public class SettingsScreen extends CompatScreen {
	private static final int ROW_H = 22;
	private static final int FOOTER = 30;
	private static final Identifier RESET_ICON = SuperSettings.id("reset");
	private static final int GOLD = 0xFFFFD866, WHITE = 0xFFFFFFFF, GRAY = 0xFFAAAAAA, BLUE = 0xFF7FD4FF, ORANGE = 0xFFFFA040, RED = 0xFFFF7777;

	/** Eine Zeile der Liste: Überschrift, Hinweis (höchstens zwei Textzeilen) oder Einstellung. */
	private record Row(@Nullable Component text, int color, boolean line, @Nullable Setting setting) {
	}

	/** Bleibt gemerkt, bis das Spiel beendet wird. */
	private static Category tab = Category.MONSTERS;

	private final @Nullable Screen parent;
	private final SettingsSource source;
	private String search = "";
	/** Oberkante der Liste; rückt tiefer, wenn Modi oder Reiter zwei Zeilen brauchen. */
	private int listTop = 72, tabsTop;
	private int scroll;
	private boolean draggingBar;
	private int seenVersion = -1;
	private List<Row> rows = List.of();
	private final List<AbstractWidget> rowWidgets = new ArrayList<>();
	/** Änderungen, die der Server noch nicht bestätigt hat. */
	private final Map<String, Integer> local = new HashMap<>();
	/** Davon noch nicht abgeschickt (Regler wird gerade gezogen). */
	private final Map<String, Integer> unsent = new HashMap<>();

	public SettingsScreen(@Nullable Screen parent, SettingsSource source) {
		super(source.title());
		this.parent = parent;
		this.source = source;
	}

	// ---- Maße ----

	private int contentW() {
		return Math.min(width - 16, 480);
	}

	private int left() {
		return (width - contentW()) / 2;
	}

	private int visibleRows() {
		return Math.max(1, (height - FOOTER - listTop) / ROW_H);
	}

	private int maxScroll() {
		return Math.max(0, rows.size() - visibleRows());
	}

	private int controlW() {
		return Math.clamp(contentW() * 2L / 5, 112, 170);
	}

	// ---- Werte ----

	private int value(Setting s) {
		Integer v = local.get(s.id);
		return v != null ? v : source.get(s);
	}

	private Map<String, Integer> changed() {
		Map<String, Integer> out = new HashMap<>(source.changed());
		local.forEach((id, v) -> {
			if (v == Settings.require(id).def) out.remove(id);
			else out.put(id, v);
		});
		return out;
	}

	private void change(Setting s, int v) {
		local.put(s.id, v);
		unsent.put(s.id, v);
	}

	/**
	 * Änderungen abschicken. Vor dem Einschalten von etwas Experimentellem wird erst gefragt; dann ist das Ergebnis
	 * {@code true} und der Aufrufer darf keinen anderen Bildschirm öffnen.
	 */
	private boolean flush() {
		if (unsent.isEmpty()) return false;
		Map<String, Integer> send = new HashMap<>(unsent), risky = new HashMap<>();
		unsent.clear();
		for (String id : List.copyOf(send.keySet())) {
			Setting s = Settings.require(id);
			if (s.risky() && source.get(s) == s.def && send.get(id) != s.def) risky.put(id, send.remove(id));
		}
		if (!send.isEmpty()) source.set(send);
		if (risky.isEmpty()) return false;
		Component warning = Settings.require(risky.keySet().iterator().next()).warning();
		minecraft.gui.setScreen(new ConfirmScreen(yes -> {
			if (yes) source.set(risky);
			minecraft.gui.setScreen(this); // baut sich neu auf; ohne "Ja" steht wieder der alte Wert da
		}, SuperSettings.t("warning.title").withStyle(ChatFormatting.GOLD), warning));
		return true;
	}

	/** Einstellung ohne Wirkung, weil ihr Schalter aus ist? */
	private boolean waiting(Setting s) {
		Setting needed = s.requires();
		return needed != null && value(needed) == 0;
	}

	// ---- Aufbau ----

	@Override
	protected void init() {
		seenVersion = source.version();
		local.keySet().retainAll(unsent.keySet());
		rowWidgets.clear();
		int x = left(), w = contentW();

		int sw = Math.clamp(w / 3, 90, 150);
		EditBox box = new EditBox(font, x + w - sw, 5, sw, 16, SuperSettings.t("menu.search"));
		box.setHint(SuperSettings.t("menu.search").withStyle(ChatFormatting.DARK_GRAY));
		box.setMaxLength(40);
		box.setValue(search);
		box.setResponder(text -> {
			if (text.equals(search)) return;
			search = text;
			scroll = 0;
			rebuildRows();
		});
		addRenderableWidget(box);

		initPresets(x, w);
		initTabs(x, w);
		initFooter(x, w);
		rebuildRows();
	}

	private void initPresets(int x, int w) {
		Preset current = Preset.match(changed());
		List<Button> buttons = new ArrayList<>();
		for (Preset p : Preset.values()) {
			MutableComponent label = p.text().copy();
			if (p == current) label = label.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
			Button b = Button.builder(label, btn -> choosePreset(p.id, p.text()))
					.tooltip(Tooltip.create(SuperSettings.t("preset." + p.id + ".tip"))).build();
			b.active = source.canEdit();
			buttons.add(b);
		}
		buttons.add(Button.builder(SuperSettings.t("menu.own_presets"), b -> {
			if (!flush()) minecraft.gui.setScreen(new PresetScreen(this, source));
		}).tooltip(Tooltip.create(SuperSettings.t("menu.own_presets.tip"))).build());
		// In schmalen Fenstern auf zwei Zeilen verteilen, damit kein Name abgeschnitten wird
		boolean twoRows = buttons.stream().mapToInt(b -> font.width(b.getMessage()) + 10).sum() > w;
		if (twoRows) {
			placeRow(buttons.subList(0, 4), x, 26, w);
			placeRow(buttons.subList(4, buttons.size()), x, 46, w);
		} else {
			placeRow(buttons, x, 26, w);
		}
		tabsTop = twoRows ? 68 : 48;
	}

	/** Knöpfe nebeneinander: so breit wie ihr Text, der restliche Platz gleichmäßig verteilt. */
	private void placeRow(List<Button> buttons, int x, int y, int w) {
		int gap = 2, end = x + w, text = buttons.stream().mapToInt(b -> font.width(b.getMessage())).sum();
		int extra = (w - text - gap * (buttons.size() - 1)) / buttons.size();
		for (int i = 0; i < buttons.size(); i++) {
			Button b = buttons.get(i);
			int bw = i == buttons.size() - 1 ? end - x : font.width(b.getMessage()) + extra;
			b.setRectangle(bw, 18, x, y);
			addRenderableWidget(b);
			x += bw + gap;
		}
	}

	private void initTabs(int x, int w) {
		Map<String, Integer> now = changed();
		List<Button> tabs = new ArrayList<>();
		int needed = 0;
		for (Category c : Category.values()) {
			long count = now.keySet().stream().map(Settings::get).filter(s -> s != null && s.category == c).count();
			MutableComponent label = c.text().copy();
			needed += font.width(label) + 32; // mit Platz für " (99)", damit die Liste beim Ändern nicht springt
			if (count > 0) label.append(Component.literal(" (" + count + ")").withColor(GOLD));
			Button b = Button.builder(label, btn -> {
				tab = c;
				search = "";
				scroll = 0;
				rebuildWidgets();
			}).build();
			b.active = c != tab || !search.isBlank();
			tabs.add(b);
		}
		boolean twoRows = needed > w;
		if (twoRows) {
			placeRow(tabs.subList(0, 4), x, tabsTop, w);
			placeRow(tabs.subList(4, tabs.size()), x, tabsTop + 20, w);
		} else {
			placeRow(tabs, x, tabsTop, w);
		}
		listTop = tabsTop + (twoRows ? 44 : 24);
	}

	private void initFooter(int x, int w) {
		int gap = 4, bw = (w - gap * 2) / 3, y = height - 24;
		boolean edit = source.canEdit();
		addRenderableWidget(Button.builder(SuperSettings.t("menu.reset_tab"), b -> {
			for (Setting s : Settings.all()) if (s.category == tab && !source.locked(s) && value(s) != s.def) change(s, s.def);
			flush();
			rebuildWidgets();
		}).bounds(x, y, bw, 20).tooltip(Tooltip.create(SuperSettings.t("menu.reset_tab.tip", tab.text()))).build()).active = edit;
		addRenderableWidget(Button.builder(SuperSettings.t("menu.reset_all"), b -> confirm(SuperSettings.t("menu.reset_all.confirm"),
				this::resetAll)).bounds(x + bw + gap, y, bw, 20).build()).active = edit;
		addRenderableWidget(Button.builder(SuperSettings.t("menu.done"), b -> onClose()).bounds(x + (bw + gap) * 2, y, w - (bw + gap) * 2, 20).build());
	}

	private void resetAll() {
		source.applyPreset(Preset.NORMAL.id);
		// Presets fassen Experimentelles nicht an
		Map<String, Integer> rest = new HashMap<>();
		for (String id : source.changed().keySet()) {
			Setting s = Settings.get(id);
			if (s != null && s.experimental()) rest.put(id, s.def);
		}
		if (!rest.isEmpty()) source.set(rest);
	}

	/** Ein Preset überschreibt alles. Eigene Änderungen gehen dabei verloren, also vorher fragen. */
	void choosePreset(String name, Component label) {
		if (flush()) return;
		Map<String, Integer> now = changed();
		if (!now.isEmpty() && Preset.match(now) == null) {
			confirm(SuperSettings.t("menu.preset.confirm", label), () -> source.applyPreset(name));
		} else {
			source.applyPreset(name);
		}
	}

	private void confirm(Component question, Runnable action) {
		minecraft.gui.setScreen(new ConfirmScreen(yes -> {
			if (yes) action.run();
			minecraft.gui.setScreen(this);
		}, SuperSettings.t("menu.confirm.title"), question));
	}

	// ---- Liste ----

	private void rebuildRows() {
		rows = collectRows();
		scroll = Math.clamp(scroll, 0, maxScroll());
		placeRowWidgets();
	}

	private List<Row> collectRows() {
		List<Row> out = new ArrayList<>();
		String[] words = search.toLowerCase(Locale.ROOT).trim().split("\\s+");
		String group = null;
		for (Setting s : Settings.all()) {
			if (search.isBlank() ? s.category != tab : !matches(s, words)) continue;
			String g = s.category.id + "." + s.group;
			if (!g.equals(group)) {
				Component header = SuperSettings.t("group." + s.group);
				if (!search.isBlank()) header = s.category.text().copy().append(" › ").append(header);
				boolean experimental = s.experimental();
				out.add(new Row(header, experimental ? ORANGE : BLUE, true, null));
				if (experimental) out.add(new Row(SuperSettings.t("warning.short"), RED, false, null));
				if (s.category == Category.GENERATION) out.add(new Row(SuperSettings.t("warning.new_chunks"), ORANGE, false, null));
				group = g;
			}
			out.add(new Row(null, 0, false, s));
			// Was über die Vanilla-Grenze geht, kann Minecraft ohne die Mod in Shulker-Kisten und Endertruhen nicht laden
			if ((s.id.equals("stack_size") || s.id.equals("stack_size_16")) && value(s) > s.def) {
				out.add(new Row(SuperSettings.t("warning.stacks", s.def), ORANGE, false, null));
			}
		}
		return out;
	}

	private static boolean matches(Setting s, String[] words) {
		String text = (s.name().getString() + " " + s.id.replace('_', ' ') + " " + s.id + " " + SuperSettings.t("group." + s.group).getString()
				+ (s.mob == null ? " " + s.description().getString() : "")).toLowerCase(Locale.ROOT);
		for (String w : words) if (!text.contains(w)) return false;
		return true;
	}

	/** Knöpfe und Regler nur für die sichtbaren Zeilen anlegen. */
	private void placeRowWidgets() {
		for (AbstractWidget w : rowWidgets) removeWidget(w);
		rowWidgets.clear();
		for (int i = 0; i < visibleRows() && scroll + i < rows.size(); i++) {
			Setting s = rows.get(scroll + i).setting();
			if (s != null) addControls(s, listTop + i * ROW_H);
		}
	}

	private void addControls(Setting s, int y) {
		boolean edit = source.canEdit() && !source.locked(s) && !waiting(s);
		int cw = controlW(), right = left() + contentW() - (maxScroll() > 0 ? 10 : 0);
		SpriteIconButton reset = SpriteIconButton.builder(SuperSettings.t("menu.reset_one", s.valueText(s.def)), b -> {
			change(s, s.def);
			flush();
			placeRowWidgets();
		}, true).size(20, 20).sprite(RESET_ICON, 16, 16).build();
		reset.setPosition(right - 20, y + 1);
		reset.setTooltip(Tooltip.create(reset.getMessage()));
		setVisible(reset, edit && value(s) != s.def);

		int x = right - 24 - cw;
		AbstractWidget control;
		if (s.type == Setting.Type.INT) {
			if (s.mob != null) {
				// Einzelne Mobs: Schalter "Spawnen an/aus" vor dem Häufigkeits-Regler
				boolean on = value(s) != 0;
				Button toggle = Button.builder(onOff(on), b -> {
					change(s, value(s) != 0 ? 0 : s.def);
					flush();
					placeRowWidgets();
				}).bounds(x, y + 1, 30, 20).build();
				toggle.active = edit;
				addRow(toggle);
				x += 32;
				cw -= 32;
			}
			control = new NumberSlider(s, x, y + 1, cw, reset, edit);
		} else {
			control = Button.builder(s.type == Setting.Type.BOOL ? onOff(value(s) != 0) : s.valueText(value(s)), b -> {
				change(s, value(s) >= s.max ? s.min : value(s) + 1);
				flush();
				placeRowWidgets();
			}).bounds(x, y + 1, cw, 20).build();
		}
		control.active = edit;
		addRow(control);
		addRow(reset);
	}

	private void addRow(AbstractWidget w) {
		rowWidgets.add(addRenderableWidget(w));
	}

	private static Component onOff(boolean on) {
		return SuperSettings.t(on ? "value.on" : "value.off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
	}

	private void scrollTo(int row) {
		int target = Math.clamp(row, 0, maxScroll());
		if (target == scroll || flush()) return;
		scroll = target;
		placeRowWidgets();
	}

	// ---- Eingabe ----

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		if (y >= listTop && y < height - FOOTER && maxScroll() > 0) {
			scrollTo(scroll - (int) Math.signum(dy) * 2);
			return true;
		}
		return super.mouseScrolled(x, y, dx, dy);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int bar = left() + contentW() - 6;
		if (maxScroll() > 0 && event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.x() >= bar && event.x() < bar + 8 && event.y() >= listTop && event.y() < height - FOOTER) {
			draggingBar = true;
			dragBar(event.y());
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (draggingBar) {
			dragBar(event.y());
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		draggingBar = false;
		return super.mouseReleased(event);
	}

	private int barHeight() {
		int h = visibleRows() * ROW_H;
		return Math.max(16, h * visibleRows() / Math.max(1, rows.size()));
	}

	private void dragBar(double mouseY) {
		int space = visibleRows() * ROW_H - barHeight();
		scrollTo((int) Math.round((mouseY - listTop - barHeight() / 2.0) / Math.max(1, space) * maxScroll()));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// Dieselbe Taste schließt das Menü wieder – außer man tippt gerade in der Suche.
		if (!(getFocused() instanceof EditBox) && SuperSettingsClient.openMenuKey.matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void tick() {
		super.tick();
		if (isDragging() || draggingBar) return; // Regler wird noch gezogen
		if (!flush() && seenVersion != source.version()) refresh();
	}

	/** Neue Daten: alles neu aufbauen, aber Suche und Cursor behalten. */
	private void refresh() {
		boolean typing = getFocused() instanceof EditBox;
		rebuildWidgets();
		if (typing) children().stream().filter(EditBox.class::isInstance).findFirst().ifPresent(this::setFocused);
	}

	@Override
	public void onClose() {
		if (!flush()) minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ---- Zeichnen ----

	@Override
	protected void drawContent(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int x = left(), w = contentW();
		int space = w - Math.clamp(w / 3, 90, 150) - 8;
		g.text(font, fit(title, space), x, 4, GOLD, true);
		Component mode = SuperSettings.t("menu.mode", source.modeText());
		if (!source.canEdit()) mode = mode.copy().append(" – ").append(SuperSettings.t("menu.view_only"));
		g.text(font, fit(mode, space), x, 15, GRAY, true);

		if (rows.isEmpty()) {
			g.centeredText(font, SuperSettings.t("menu.nothing_found"), width / 2, listTop + 20, GRAY);
			return;
		}
		Setting hovered = null;
		int listRight = x + w - (maxScroll() > 0 ? 10 : 0);
		for (int i = 0; i < visibleRows() && scroll + i < rows.size(); i++) {
			Row row = rows.get(scroll + i);
			int y = listTop + i * ROW_H;
			if (row.text() != null) {
				if (row.line()) {
					g.text(font, fit(row.text(), listRight - x - 4), x + 2, y + 10, row.color(), true);
					g.fill(x, y + 20, listRight, y + 21, row.color() & 0x60FFFFFF);
				} else {
					List<FormattedCharSequence> lines = font.split(row.text(), listRight - x - 4);
					for (int l = 0; l < Math.min(2, lines.size()); l++) g.text(font, lines.get(l), x + 2, y + (lines.size() == 1 ? 6 : 2 + l * 10), row.color(), true);
				}
				continue;
			}
			Setting s = row.setting();
			boolean inside = mouseX >= x && mouseX < listRight && mouseY >= y && mouseY < y + ROW_H;
			if (inside) {
				g.fill(x, y, listRight - 24 - controlW() - 2, y + ROW_H, 0x30FFFFFF);
				if (mouseX < listRight - 24 - controlW() - 2) hovered = s; // nur über dem Namen, sonst verdeckt der Text den Regler
			}
			boolean modified = value(s) != s.def;
			if (modified) g.fill(x, y + 4, x + 2, y + 18, GOLD);
			g.text(font, fit(s.name(), listRight - 24 - controlW() - x - 10), x + 6, y + 7, waiting(s) ? GRAY : modified ? GOLD : WHITE, true);
		}
		if (maxScroll() > 0) {
			int h = visibleRows() * ROW_H, bar = x + w - 6, by = listTop + (h - barHeight()) * scroll / maxScroll();
			g.fill(bar, listTop, bar + 6, listTop + h, 0x80000000);
			g.fill(bar, by, bar + 6, by + barHeight(), draggingBar ? WHITE : 0xFFBBBBBB);
		}
		if (hovered != null && !isDragging() && !draggingBar) drawTooltip(g, hovered, mouseX, mouseY);
	}

	private void drawTooltip(GuiGraphicsExtractor g, Setting s, int mouseX, int mouseY) {
		List<FormattedCharSequence> lines = new ArrayList<>();
		int w = Math.min(220, width - 30);
		lines.addAll(font.split(s.name().copy().withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD), w));
		lines.addAll(font.split(s.description().copy().withStyle(ChatFormatting.GRAY), w));
		lines.addAll(font.split(SuperSettings.t("menu.default", s.valueText(s.def)).withStyle(ChatFormatting.GREEN), w));
		if (source.locked(s)) lines.addAll(font.split(SuperSettings.t("msg.locked", s.name()).withStyle(ChatFormatting.RED), w));
		if (waiting(s)) lines.addAll(font.split(SuperSettings.t("menu.requires", s.requires().name()).withStyle(ChatFormatting.RED), w));
		lines.addAll(font.split(Component.literal(s.id).withStyle(ChatFormatting.DARK_GRAY), w));
		g.setTooltipForNextFrame(font, lines, mouseX, mouseY);
	}

	private FormattedCharSequence fit(Component text, int space) {
		if (font.width(text) <= space) return text.getVisualOrderText();
		return Component.literal(font.plainSubstrByWidth(text.getString(), Math.max(0, space - font.width("…"))) + "…").getVisualOrderText();
	}

	/** Schieberegler für ganze Zahlen mit Schrittweite; abgeschickt wird erst nach dem Loslassen. */
	private class NumberSlider extends AbstractSliderButton {
		private final Setting setting;
		private final Button reset;
		private final boolean editable;

		NumberSlider(Setting s, int x, int y, int w, Button reset, boolean editable) {
			super(x, y, w, 20, Component.empty(), (s.clamp(value(s)) - s.min) / (double) (s.max - s.min));
			this.setting = s;
			this.reset = reset;
			this.editable = editable;
			// Den echten Wert zeigen, auch wenn er per Befehl zwischen zwei Schritten oder außerhalb des Reglers liegt
			setMessage(s.valueText(value(s)));
		}

		private int current() {
			return setting.clamp(setting.min + (int) Math.round(value * (setting.max - setting.min) / setting.step) * setting.step);
		}

		@Override
		protected void updateMessage() {
			setMessage(setting.valueText(current()));
		}

		@Override
		protected void applyValue() {
			change(setting, current());
			CompatScreen.setVisible(reset, editable && current() != setting.def);
		}
	}
}
