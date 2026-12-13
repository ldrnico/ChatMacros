package de.melonengolemm.chatmacros;

import de.melonengolemm.chatmacros.MacroConfig.Macro;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/** Eigenes Fenster zum Anlegen, Bearbeiten und Löschen eines Makros. */
public class MacroEditScreen extends Screen {
	private static final int PANEL_W = 340;
	private static final int PANEL_H = 198;
	private static final int LABEL_W = 78;
	private static final int MIN_AUTO_SECONDS = 10;

	private final Screen parent;
	/** null = neues Makro. */
	private final Macro editing;

	private String name;
	private String message;
	private String cooldown;
	private String interval;
	private boolean autoActive;

	private FlatButton autoButton;
	private FlatButton saveButton;

	private int left;
	private int top;
	private int fieldX;
	private int fieldW;

	private int yName;
	private int yMessage;
	private int yType;
	private int yCooldown;
	private int yAuto;
	private int yHelp;

	public MacroEditScreen(Screen parent, Macro editing) {
		super(Component.translatable(editing == null ? "chatmacros.edit.title.new" : "chatmacros.edit.title.edit"));
		this.parent = parent;
		this.editing = editing;
		if (editing != null) {
			name = editing.label == null ? "" : editing.label;
			message = editing.message;
			cooldown = Durations.toInput(editing.cooldownSeconds);
			interval = Durations.toInput(editing.autoIntervalSeconds);
			autoActive = editing.autoActive;
		} else {
			name = "";
			message = "";
			cooldown = "";
			interval = "";
			autoActive = false;
		}
	}

	@Override
	protected void init() {
		left = (this.width - PANEL_W) / 2;
		top = Math.max(6, (this.height - PANEL_H) / 2);
		fieldX = left + 12 + LABEL_W;
		fieldW = PANEL_W - 24 - LABEL_W;

		int y = top + 32;
		yName = y;
		y += 24;
		yMessage = y;
		y += 24;
		yType = y;
		y += 18;
		yCooldown = y;
		y += 24;
		yAuto = y;
		y += 25;
		yHelp = y;

		// Name
		EditBox nameBox = new EditBox(this.font, fieldX, yName, fieldW, 20, Component.translatable("chatmacros.edit.label.name"));
		nameBox.setMaxLength(64);
		nameBox.setHint(Component.translatable("chatmacros.edit.hint.name"));
		nameBox.setValue(name);
		nameBox.setResponder(s -> name = s);
		addRenderableWidget(nameBox);

		// Nachricht (Typ wird automatisch anhand "/" am Anfang erkannt)
		EditBox messageBox = new EditBox(this.font, fieldX, yMessage, fieldW, 20, Component.translatable("chatmacros.edit.label.message"));
		messageBox.setMaxLength(256);
		messageBox.setHint(Component.translatable("chatmacros.edit.hint.message"));
		messageBox.setValue(message);
		messageBox.setResponder(s -> {
			message = s;
			updateState();
		});
		addRenderableWidget(messageBox);

		// Cooldown
		EditBox cooldownBox = new EditBox(this.font, fieldX, yCooldown, 80, 20, Component.translatable("chatmacros.edit.label.cooldown"));
		cooldownBox.setMaxLength(16);
		cooldownBox.setHint(Component.translatable("chatmacros.edit.hint.duration"));
		cooldownBox.setValue(cooldown);
		cooldownBox.setResponder(s -> {
			cooldown = s;
			updateState();
		});
		cooldownBox.setTooltip(Tooltip.create(Component.translatable("chatmacros.edit.tooltip.cooldown")));
		addRenderableWidget(cooldownBox);

		// Auto-Post (pro Makro)
		EditBox intervalBox = new EditBox(this.font, fieldX, yAuto, 80, 20, Component.translatable("chatmacros.edit.label.auto"));
		intervalBox.setMaxLength(16);
		intervalBox.setHint(Component.translatable("chatmacros.edit.hint.duration"));
		intervalBox.setValue(interval);
		intervalBox.setResponder(s -> {
			interval = s;
			updateState();
		});
		intervalBox.setTooltip(Tooltip.create(Component.translatable("chatmacros.edit.tooltip.auto_interval")));
		addRenderableWidget(intervalBox);

		autoButton = addRenderableWidget(new FlatButton(fieldX + 84, yAuto, 62, 20, Component.empty(), b -> {
					autoActive = !autoActive;
					updateState();
				})
				.withTooltip(I18n.get("chatmacros.edit.tooltip.auto_toggle")));

		// Buttons unten (Speichern, Abbrechen, Löschen beim Bearbeiten)
		int by = top + PANEL_H - 26;
		int bw = editing != null ? (PANEL_W - 24 - 8) / 3 : (PANEL_W - 24 - 4) / 2;
		int bx = left + 12;
		saveButton = addRenderableWidget(new FlatButton(bx, by, bw, 20,
				Component.translatable("chatmacros.save").withStyle(ChatFormatting.GREEN), b -> save(), Theme.GREEN));
		bx += bw + 4;
		addRenderableWidget(new FlatButton(bx, by, bw, 20, Component.translatable("chatmacros.cancel"), b -> onClose()));
		if (editing != null) {
			bx += bw + 4;
			addRenderableWidget(new FlatButton(bx, by, left + PANEL_W - 12 - bx, 20,
					Component.translatable("chatmacros.delete").withStyle(ChatFormatting.RED), b -> confirmDelete(), Theme.RED));
		}

		updateState();
		setInitialFocus(editing == null ? nameBox : messageBox);
	}

	private boolean isCommand() {
		return message.trim().startsWith("/");
	}

	private void updateState() {
		autoButton.setMessage(autoActive
				? Component.translatable("chatmacros.edit.auto.active").withStyle(ChatFormatting.GREEN)
				: Component.translatable("chatmacros.edit.auto.off").withStyle(ChatFormatting.GRAY));
		autoButton.setAccent(autoActive ? Theme.GREEN : 0);

		saveButton.active = validationError() == null;
	}

	private String validationError() {
		String msg = message.trim();
		if (msg.isEmpty() || msg.equals("/")) {
			return I18n.get("chatmacros.edit.error.empty");
		}
		int cd = Durations.parse(cooldown);
		if (cd < 0) {
			return I18n.get("chatmacros.edit.error.cooldown");
		}
		int iv = Durations.parse(interval);
		if (iv < 0) {
			return I18n.get("chatmacros.edit.error.interval");
		}
		if (iv > 0 && iv < MIN_AUTO_SECONDS) {
			return I18n.get("chatmacros.edit.error.interval_min", MIN_AUTO_SECONDS);
		}
		if (autoActive && iv == 0) {
			return I18n.get("chatmacros.edit.error.auto_no_interval");
		}
		return null;
	}

	private void save() {
		if (validationError() != null) {
			return;
		}
		Macro m = editing != null ? editing : new Macro();
		String msg = message.trim();
		if (editing != null && !msg.equals(editing.message)) {
			m.lastSent = 0;
		}
		m.label = name.trim();
		m.message = msg;
		m.cooldownSeconds = Durations.parse(cooldown);
		m.autoIntervalSeconds = Durations.parse(interval);
		m.autoActive = autoActive && m.autoIntervalSeconds > 0;
		m.wasOnCooldown = !m.isReady(System.currentTimeMillis());
		if (editing == null) {
			MacroConfig.macros().add(m);
		}
		MacroConfig.save();
		onClose();
	}

	private void confirmDelete() {
		this.minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
			if (confirmed) {
				MacroConfig.macros().remove(editing);
				MacroConfig.save();
				this.minecraft.gui.setScreen(parent);
			} else {
				this.minecraft.gui.setScreen(this);
			}
		}, Component.translatable("chatmacros.confirm.delete.title"),
				Component.translatable("chatmacros.confirm.delete.message", editing.displayLabel()),
				Component.translatable("chatmacros.delete").withStyle(ChatFormatting.RED),
				Component.translatable("chatmacros.cancel")));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isConfirmation() && saveButton.active && getFocused() instanceof EditBox) {
			save();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int right = left + PANEL_W;
		int bottom = top + PANEL_H;
		g.fill(left, top, right, bottom, Theme.PANEL_BG);
		g.outline(left, top, PANEL_W, PANEL_H, Theme.BORDER);
		g.fill(left + 1, top + 1, right - 1, top + 24, Theme.HEADER_BG);
		g.fill(left + 1, top + 24, right - 1, top + 25, Theme.BORDER);
		g.fill(left + 1, top + 1, left + 3, top + 24, Theme.typeColor(isCommand()));
		g.fill(left + 1, bottom - 32, right - 1, bottom - 31, Theme.BORDER);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);

		g.text(this.font, this.title.copy().withStyle(ChatFormatting.BOLD), left + 10, top + 8, Theme.TEXT, true);

		int lx = left + 12;
		label(g, I18n.get("chatmacros.edit.label.name"), lx, yName);
		label(g, I18n.get("chatmacros.edit.label.message"), lx, yMessage);
		g.text(this.font, I18n.get("chatmacros.edit.label.type"), lx, yType + 2, Theme.TEXT_DIM, false);
		label(g, I18n.get("chatmacros.edit.label.cooldown"), lx, yCooldown);
		label(g, I18n.get("chatmacros.edit.label.auto"), lx, yAuto);

		// Automatische Typ-Anzeige
		boolean cmd = isCommand();
		int typeColor = Theme.typeColor(cmd);
		String badge = cmd ? "CMD" : "CHAT";
		int bw = this.font.width(badge) + 6;
		g.fill(fieldX, yType, fieldX + bw, yType + 11, Theme.withAlpha(typeColor, 0x38));
		g.outline(fieldX, yType, bw, 11, Theme.withAlpha(typeColor, 0x98));
		g.text(this.font, badge, fieldX + 3, yType + 2, typeColor, false);
		g.text(this.font, I18n.get(cmd ? "chatmacros.edit.type.command" : "chatmacros.edit.type.chat"),
				fieldX + bw + 6, yType + 2, Theme.TEXT_MUTED, false);

		// Zeit-Beschreibungen
		int cd = Durations.parse(cooldown);
		String cdText = cd < 0 ? I18n.get("chatmacros.edit.invalid")
				: cd == 0 ? I18n.get("chatmacros.edit.no_cooldown")
				: "= " + Durations.describe(cd);
		g.text(this.font, cdText, fieldX + 86, yCooldown + 6,
				cd < 0 ? Theme.RED : cd == 0 ? Theme.TEXT_MUTED : Theme.TEXT_DIM, false);

		int iv = Durations.parse(interval);
		String ivText = iv < 0 ? I18n.get("chatmacros.edit.invalid")
				: iv == 0 ? I18n.get("chatmacros.edit.no_interval")
				: I18n.get("chatmacros.edit.every", Durations.describe(iv));
		g.text(this.font, MacroScreen.ellipsize(this.font, ivText, fieldX + fieldW - (fieldX + 152)),
				fieldX + 152, yAuto + 6, iv < 0 ? Theme.RED : iv == 0 ? Theme.TEXT_MUTED : Theme.TEXT_DIM, false);

		// Hinweise / Fehler (nur bei Bedarf anzeigen)
		String error = validationError();
		if (error != null && !(message.trim().isEmpty() && editing == null)) {
			g.text(this.font, "⚠ " + error, lx, yHelp, Theme.RED, false);
		} else if (iv > 0 && cd > iv) {
			g.text(this.font, I18n.get("chatmacros.edit.warn.interval_lt_cooldown", Durations.describe(cd)),
					lx, yHelp, Theme.YELLOW, false);
		}
	}

	private void label(GuiGraphicsExtractor g, String text, int x, int y) {
		g.text(this.font, text, x, y + 6, Theme.TEXT_DIM, false);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
