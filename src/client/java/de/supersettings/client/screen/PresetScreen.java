package de.supersettings.client.screen;

import java.util.List;

import de.supersettings.PresetFiles;
import de.supersettings.SuperSettings;
import de.supersettings.client.SettingsSource;
import de.supersettings.client.compat.CompatScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;

/** Eigene Presets: aktuelle Einstellungen unter einem Namen speichern, laden, löschen. */
public class PresetScreen extends CompatScreen {
	private static final int ROW_H = 22, TOP = 66;

	private final SettingsScreen parent;
	private final SettingsSource source;
	private String name = "";
	private int scroll;
	private int seenVersion = -1;
	private Button save;

	public PresetScreen(SettingsScreen parent, SettingsSource source) {
		super(SuperSettings.t("menu.own_presets.title"));
		this.parent = parent;
		this.source = source;
	}

	private int contentW() {
		return Math.min(width - 16, 320);
	}

	private int left() {
		return (width - contentW()) / 2;
	}

	private int visibleRows() {
		return Math.max(1, (height - 30 - TOP) / ROW_H);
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
			name = text;
			updateSave();
		});
		updateSave();

		List<String> presets = source.presets();
		scroll = Math.clamp(scroll, 0, Math.max(0, presets.size() - visibleRows()));
		for (int i = 0; i < visibleRows() && scroll + i < presets.size(); i++) {
			String p = presets.get(scroll + i);
			int y = TOP + i * ROW_H;
			addRenderableWidget(Button.builder(SuperSettings.t("menu.load"), b -> {
				minecraft.gui.setScreen(parent);
				parent.choosePreset(p, Component.literal(p));
			}).bounds(x + w - 124, y, 60, 20).build()).active = source.canEdit();
			addRenderableWidget(Button.builder(SuperSettings.t("menu.delete"), b -> confirm(SuperSettings.t("menu.delete.confirm", p),
					() -> source.deletePreset(p))).bounds(x + w - 60, y, 60, 20).build()).active = source.canEdit();
		}
		addRenderableWidget(Button.builder(SuperSettings.t("menu.back"), b -> onClose()).bounds(width / 2 - 75, height - 24, 150, 20).build());
	}

	private void updateSave() {
		save.active = source.canEdit() && PresetFiles.validName(name.trim());
	}

	private void save() {
		String n = name.trim();
		if (source.presets().stream().anyMatch(n::equalsIgnoreCase)) {
			confirm(SuperSettings.t("menu.overwrite.confirm", n), () -> source.savePreset(n));
		} else {
			source.savePreset(n);
		}
	}

	private void confirm(Component question, Runnable action) {
		minecraft.gui.setScreen(new ConfirmScreen(yes -> {
			if (yes) action.run();
			minecraft.gui.setScreen(this);
		}, SuperSettings.t("menu.confirm.title"), question));
	}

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
		g.centeredText(font, title, width / 2, 8, 0xFFFFD866);
		boolean bad = !name.isBlank() && !PresetFiles.validName(name.trim());
		g.text(font, SuperSettings.t(bad ? "msg.bad_preset_name" : "menu.own_presets.hint"), left(), 51, bad ? 0xFFFF7777 : 0xFFAAAAAA, true);
		List<String> presets = source.presets();
		if (presets.isEmpty()) g.centeredText(font, SuperSettings.t("menu.no_presets"), width / 2, TOP + 14, 0xFFAAAAAA);
		for (int i = 0; i < visibleRows() && scroll + i < presets.size(); i++) {
			g.text(font, font.plainSubstrByWidth(presets.get(scroll + i), contentW() - 132), left(), TOP + i * ROW_H + 6, 0xFFFFFFFF, true);
		}
		int hidden = presets.size() - visibleRows() - scroll;
		if (hidden > 0) g.centeredText(font, SuperSettings.t("menu.more_presets", hidden), width / 2, height - 36, 0xFFAAAAAA);
	}
}
