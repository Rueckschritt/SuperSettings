package de.supersettings.client.screen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import org.jspecify.annotations.Nullable;

import de.supersettings.PresetFiles;
import de.supersettings.SuperSettings;
import de.supersettings.client.SettingsSource;
import de.supersettings.client.compat.CompatScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

/**
 * Eigene Presets: speichern, laden, löschen und weitergeben. Exportieren kopiert das Preset als JSON-Text,
 * importiert wird aus der Zwischenablage oder aus Dateien, die man auf das Fenster zieht.
 */
public class PresetScreen extends CompatScreen {
	private static final int ROW_H = 22, TOP = 66, FOOTER = 30;
	private static final int LOAD_W = 46, EXPORT_W = 62, DELETE_W = 50, GAP = 3, BUTTONS_W = LOAD_W + EXPORT_W + DELETE_W + 2 * GAP;
	private static final int GOLD = 0xFFFFD866, WHITE = 0xFFFFFFFF, GRAY = 0xFFAAAAAA, GREEN = 0xFF77FF77, RED = 0xFFFF7777;

	private final SettingsScreen parent;
	private final SettingsSource source;
	private String name = "";
	private int scroll;
	private int seenVersion = -1;
	private Button save;
	/** Ergebnis der letzten Aktion; ersetzt den Hinweis unter dem Namensfeld. */
	private @Nullable Component status;
	private boolean failed;
	/** Importe, die noch auf "Überschreiben?" warten. */
	private final Deque<PresetFiles.Shared> imports = new ArrayDeque<>();

	public PresetScreen(SettingsScreen parent, SettingsSource source) {
		super(SuperSettings.t("menu.own_presets.title"));
		this.parent = parent;
		this.source = source;
	}

	private int contentW() {
		return Math.min(width - 16, 360);
	}

	private int left() {
		return (width - contentW()) / 2;
	}

	private int visibleRows() {
		return Math.max(1, (height - FOOTER - 10 - TOP) / ROW_H);
	}

	@Override
	protected void init() {
		seenVersion = source.version();
		int x = left(), w = contentW();
		EditBox box = new EditBox(font, x, 26, w - 84, 20, SuperSettings.t("menu.preset_name"));
		box.setHint(SuperSettings.t("menu.preset_name"));
		box.setMaxLength(PresetFiles.MAX_NAME);
		box.setValue(name);
		addRenderableWidget(box);
		save = addRenderableWidget(Button.builder(SuperSettings.t("menu.save"), b -> save()).bounds(x + w - 80, 26, 80, 20).build());
		box.setResponder(text -> {
			if (!text.equals(name)) status = null;
			name = text;
			updateSave();
		});
		updateSave();

		List<String> presets = source.presets();
		scroll = Math.clamp(scroll, 0, Math.max(0, presets.size() - visibleRows()));
		for (int i = 0; i < visibleRows() && scroll + i < presets.size(); i++) {
			String p = presets.get(scroll + i);
			int y = TOP + i * ROW_H, bx = x + w - BUTTONS_W;
			addRenderableWidget(Button.builder(SuperSettings.t("menu.load"), b -> {
				minecraft.gui.setScreen(parent);
				parent.choosePreset(p, Component.literal(p));
			}).bounds(bx, y, LOAD_W, 20).build()).active = source.canEdit();
			bx += LOAD_W + GAP;
			addRenderableWidget(Button.builder(SuperSettings.t("menu.export"), b -> export(p)).bounds(bx, y, EXPORT_W, 20)
					.tooltip(Tooltip.create(SuperSettings.t("menu.export.tip"))).build());
			bx += EXPORT_W + GAP;
			addRenderableWidget(Button.builder(SuperSettings.t("menu.delete"), b -> confirm(SuperSettings.t("menu.delete.confirm", p),
					() -> source.deletePreset(p))).bounds(bx, y, DELETE_W, 20).build()).active = source.canEdit();
		}

		int bw = (w - 2 * GAP) / 3, y = height - 24;
		addRenderableWidget(Button.builder(SuperSettings.t("menu.import"), b -> importText(minecraft.keyboardHandler.getClipboard())).bounds(x, y, bw, 20)
				.tooltip(Tooltip.create(SuperSettings.t("menu.import.tip"))).build()).active = source.canEdit();
		addRenderableWidget(Button.builder(SuperSettings.t("menu.open_folder"), b -> openFolder()).bounds(x + bw + GAP, y, bw, 20)
				.tooltip(Tooltip.create(SuperSettings.t(source.localPresets() ? "menu.open_folder.tip" : "menu.open_folder.server"))).build())
				.active = source.localPresets();
		addRenderableWidget(Button.builder(SuperSettings.t("menu.back"), b -> onClose()).bounds(x + 2 * (bw + GAP), y, w - 2 * (bw + GAP), 20).build());
	}

	private void updateSave() {
		save.active = source.canEdit() && PresetFiles.validName(name.trim());
	}

	private void save() {
		String n = name.trim();
		if (exists(n)) {
			confirm(SuperSettings.t("menu.overwrite.confirm", n), () -> source.savePreset(n));
		} else {
			source.savePreset(n);
		}
	}

	private boolean exists(String n) {
		return source.presets().stream().anyMatch(n::equalsIgnoreCase);
	}

	private void confirm(Component question, Runnable action) {
		minecraft.gui.setScreen(new ConfirmScreen(yes -> {
			if (yes) action.run();
			minecraft.gui.setScreen(this);
			nextImport();
		}, SuperSettings.t("menu.confirm.title"), question));
	}

	private void status(boolean failed, String key, Object... args) {
		this.failed = failed;
		status = SuperSettings.t(key, args);
	}

	// ---- Weitergeben ----

	private void export(String p) {
		source.exportPreset(p, values -> {
			minecraft.keyboardHandler.setClipboard(PresetFiles.toJson(p, values));
			status(false, "menu.exported", p);
		});
	}

	private void importText(String text) {
		PresetFiles.Shared preset = PresetFiles.read(text, "");
		if (preset == null) {
			status(true, "menu.import.clipboard_failed");
			return;
		}
		imports.add(preset);
		nextImport();
	}

	@Override
	public void onFilesDrop(List<Path> files) {
		if (!source.canEdit()) return;
		for (Path file : files) {
			PresetFiles.Shared preset = PresetFiles.read(file);
			if (preset == null) status(true, "menu.import.file_failed", file.getFileName().toString());
			else imports.add(preset);
		}
		nextImport();
	}

	/** Alles Wartende importieren; gibt es einen Namen schon, geht es erst nach der Rückfrage weiter. */
	private void nextImport() {
		while (!imports.isEmpty()) {
			PresetFiles.Shared preset = imports.poll();
			Runnable store = () -> {
				source.importPreset(preset.name(), preset.values());
				status(false, "menu.imported", preset.name());
			};
			if (exists(preset.name())) {
				confirm(SuperSettings.t("menu.overwrite.confirm", preset.name()), store);
				return;
			}
			store.run();
		}
	}

	private void openFolder() {
		try {
			Files.createDirectories(PresetFiles.dir());
			defaultHandleClickEvent(new ClickEvent.OpenFile(PresetFiles.dir()), minecraft, this);
		} catch (IOException e) {
			SuperSettings.LOGGER.error("Preset-Ordner konnte nicht angelegt werden", e);
		}
	}

	// ---- Eingabe ----

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		int max = Math.max(0, source.presets().size() - visibleRows());
		int target = Math.clamp(scroll - (int) Math.signum(dy), 0, max);
		if (target == scroll) return super.mouseScrolled(x, y, dx, dy);
		scroll = target;
		rebuildWidgets();
		return true;
	}

	@Override
	public void tick() {
		super.tick();
		if (seenVersion != source.version()) rebuildWidgets();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void drawContent(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.centeredText(font, title, width / 2, 8, GOLD);
		boolean bad = !name.isBlank() && !PresetFiles.validName(name.trim());
		Component hint = status != null ? status : SuperSettings.t(bad ? "msg.bad_preset_name" : "menu.own_presets.hint");
		g.text(font, font.plainSubstrByWidth(hint.getString(), contentW()), left(), 51, status != null ? failed ? RED : GREEN : bad ? RED : GRAY, true);
		List<String> presets = source.presets();
		if (presets.isEmpty()) g.centeredText(font, SuperSettings.t("menu.no_presets"), width / 2, TOP + 14, GRAY);
		for (int i = 0; i < visibleRows() && scroll + i < presets.size(); i++) {
			g.text(font, font.plainSubstrByWidth(presets.get(scroll + i), contentW() - BUTTONS_W - 6), left(), TOP + i * ROW_H + 6, WHITE, true);
		}
		int hidden = presets.size() - visibleRows() - scroll;
		if (hidden > 0) g.centeredText(font, SuperSettings.t("menu.more_presets", hidden), width / 2, height - FOOTER - 7, GRAY);
	}
}
