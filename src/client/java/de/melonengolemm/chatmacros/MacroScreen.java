package de.melonengolemm.chatmacros;

import de.melonengolemm.chatmacros.MacroConfig.Macro;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Hauptmenü: Liste aller Makros (zuletzt genutzt oben). */
public class MacroScreen extends Screen {
	private static final int ROW_HEIGHT = 32;
	private static final int ROW_GAP = 3;
	private static final int ROW_STEP = ROW_HEIGHT + ROW_GAP;

	/** Suchtext bleibt erhalten, solange das Spiel läuft. */
	private static String search = "";

	private int scroll;
	private List<Macro> visible = List.of();
	private EditBox searchBox;

	// Layout
	private int left;
	private int right;
	private int panelWidth;
	private int listTop;
	private int listBottom;
	private int visibleRows;
	private int statusRight;

	public MacroScreen() {
		super(Component.translatable("chatmacros.title"));
	}

	/** Aktualisiert Sortierung und Widgets (z.B. direkt nach dem Senden). */
	public void refresh() {
		rebuildWidgets();
	}

	@Override
	protected void init() {
		panelWidth = Math.min(480, this.width - 16);
		left = (this.width - panelWidth) / 2;
		right = left + panelWidth;
		listTop = 58;
		listBottom = this.height - 34;
		visibleRows = Math.max(1, (listBottom - listTop + ROW_GAP) / ROW_STEP);

		visible = MacroConfig.sortedMacros(search);
		scroll = clamp(scroll, 0, Math.max(0, visible.size() - visibleRows));

		// --- Kopfzeile ---
		addRenderableWidget(new FlatButton(
				right - 6 - 96, 8, 96, 20,
				Component.translatable("chatmacros.new_macro").withStyle(ChatFormatting.GREEN),
				b -> this.minecraft.gui.setScreen(new MacroEditScreen(this, null)),
				Theme.GREEN)
				.withTooltip(I18n.get("chatmacros.new_macro.tooltip")));

		searchBox = new EditBox(this.font, left + 6, 34, 160, 18, Component.translatable("chatmacros.search"));
		searchBox.setHint(Component.translatable("chatmacros.search.hint"));
		searchBox.setMaxLength(64);
		searchBox.setValue(search);
		searchBox.setResponder(s -> {
			search = s;
			scroll = 0;
			rebuildWidgets();
			setFocused(searchBox);
			searchBox.setFocused(true);
		});
		addRenderableWidget(searchBox);

		// --- Zeilen (Senden, Auto-Post pro Makro, Bearbeiten) ---
		int rowRight = right - 8;
		int editX = rowRight - 20;
		int autoW = 46;
		int autoX = editX - autoW - 3;
		int sendX = autoX - 57;
		statusRight = sendX - 8;
		long now = System.currentTimeMillis();

		for (int row = 0; row < visibleRows; row++) {
			int index = scroll + row;
			if (index >= visible.size()) {
				break;
			}
			Macro macro = visible.get(index);
			int y = rowY(row) + 6;
			boolean ready = macro.isReady(now);

			String sendTip = I18n.get(macro.isCommand()
					? "chatmacros.send.tooltip.command" : "chatmacros.send.tooltip.chat", macro.message);
			if (macro.hasCooldown()) {
				sendTip += I18n.get("chatmacros.send.tooltip.cooldown", Durations.describe(macro.cooldownSeconds));
			}
			if (!ready) {
				sendTip += I18n.get("chatmacros.send.tooltip.cooldown_active");
			}

			addRenderableWidget(new FlatButton(
					sendX, y, 54, 20,
					ready ? Component.translatable("chatmacros.send")
							: Component.translatable("chatmacros.send").withStyle(ChatFormatting.GRAY),
					b -> MacroManager.requestSend(macro, this))
					.withTooltip(sendTip));

			boolean running = macro.isAutoRunning();
			Component autoLabel = running
					? Component.translatable("chatmacros.auto.on").withStyle(ChatFormatting.GREEN)
					: macro.hasAuto()
					? Component.translatable("chatmacros.auto.off").withStyle(ChatFormatting.WHITE)
					: Component.translatable("chatmacros.auto.off").withStyle(ChatFormatting.DARK_GRAY);
			String autoTip = !macro.hasAuto()
					? I18n.get("chatmacros.auto.tooltip.none")
					: I18n.get(running ? "chatmacros.auto.tooltip.running" : "chatmacros.auto.tooltip.stopped",
					Durations.describe(macro.autoIntervalSeconds));
			addRenderableWidget(new FlatButton(
					autoX, y, autoW, 20, autoLabel,
					b -> toggleAuto(macro),
					running ? Theme.GREEN : 0)
					.withTooltip(autoTip));

			addRenderableWidget(new FlatButton(
					editX, y, 20, 20,
					Component.literal("✎"),
					b -> this.minecraft.gui.setScreen(new MacroEditScreen(this, macro)))
					.withTooltip(I18n.get("chatmacros.edit.tooltip")));
		}

		// --- Fußzeile (3 Buttons: HUD anpassen, Hinweis, Fertig) ---
		MacroConfig.Settings s = MacroConfig.settings();
		int footerY = this.height - 28;
		int gap = 4;
		int bw = (panelWidth - 12 - 2 * gap) / 3;
		int bx = left + 6;

		addRenderableWidget(new FlatButton(
				bx, footerY, bw, 20,
				Component.translatable(s.showOverlay ? "chatmacros.footer.hud" : "chatmacros.footer.hud_off"),
				b -> this.minecraft.gui.setScreen(new HudConfigScreen(this)))
				.withTooltip(I18n.get("chatmacros.footer.hud.tooltip")));
		bx += bw + gap;

		String notifyKey = !s.readyNotification
				? "chatmacros.footer.notify.off"
				: s.readySound ? "chatmacros.footer.notify.text_sound" : "chatmacros.footer.notify.text";
		addRenderableWidget(new FlatButton(
				bx, footerY, bw, 20,
				Component.translatable(notifyKey),
				b -> {
					if (!s.readyNotification) {
						s.readyNotification = true;
						s.readySound = true;
					} else if (s.readySound) {
						s.readySound = false;
					} else {
						s.readyNotification = false;
					}
					MacroConfig.save();
					rebuildWidgets();
				})
				.withTooltip(I18n.get("chatmacros.footer.notify.tooltip")));
		bx += bw + gap;

		addRenderableWidget(new FlatButton(
				bx, footerY, right - 6 - bx, 20,
				Component.translatable("chatmacros.done"),
				b -> this.onClose()));
	}

	private int rowY(int row) {
		return listTop + row * ROW_STEP;
	}

	private void toggleAuto(Macro macro) {
		if (!macro.hasAuto()) {
			this.minecraft.gui.setScreen(new MacroEditScreen(this, macro));
			return;
		}
		MacroManager.toggleMacroAuto(macro);
		rebuildWidgets();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!searchBox.isFocused() && ChatMacrosClient.openKey().matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		int max = Math.max(0, visible.size() - visibleRows);
		int newScroll = clamp(scroll - (int) Math.signum(scrollY), 0, max);
		if (newScroll != scroll) {
			scroll = newScroll;
			rebuildWidgets();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);

		// Panel + Kopfzeile + Rahmen
		g.fill(left, 4, right, this.height - 4, Theme.PANEL_BG);
		g.outline(left, 4, panelWidth, this.height - 8, Theme.BORDER);
		g.fill(left + 1, 5, right - 1, 31, Theme.HEADER_BG);
		g.fill(left + 1, 31, right - 1, 32, Theme.BORDER);
		g.fill(left + 1, this.height - 33, right - 1, this.height - 32, Theme.BORDER);

		// Zeilen-Hintergründe
		for (int row = 0; row < visibleRows; row++) {
			int index = scroll + row;
			if (index >= visible.size()) {
				break;
			}
			int y = rowY(row);
			boolean hover = mouseX >= left + 6 && mouseX < right - 6 && mouseY >= y && mouseY < y + ROW_HEIGHT;
			g.fill(left + 6, y, right - 6, y + ROW_HEIGHT, hover ? Theme.ROW_BG_HOVER : Theme.ROW_BG);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);

		long now = System.currentTimeMillis();
		Font font = this.font;

		// Titel
		g.text(font, this.title.copy().withStyle(ChatFormatting.BOLD), left + 8, 14, Theme.TEXT, true);

		// Info neben der Suche
		int total = MacroConfig.macros().size();
		int activeAuto = MacroManager.activeAutoCount();
		String info = activeAuto > 0
				? I18n.get("chatmacros.count.active", total, activeAuto)
				: I18n.get("chatmacros.count", total);
		g.text(font, info, right - 8 - font.width(info), 39,
				activeAuto > 0 ? Theme.GREEN : Theme.TEXT_MUTED, false);

		// Leerzustand
		if (visible.isEmpty()) {
			String a = total == 0 ? I18n.get("chatmacros.empty.title") : I18n.get("chatmacros.empty.search", search);
			String b = total == 0 ? I18n.get("chatmacros.empty.hint") : "";
			g.centeredText(font, a, this.width / 2, listTop + 20, Theme.TEXT_DIM);
			if (!b.isEmpty()) {
				g.centeredText(font, b, this.width / 2, listTop + 32, Theme.TEXT_MUTED);
			}
		}

		int rowLeft = left + 6;
		int rowRight = right - 6;
		for (int row = 0; row < visibleRows; row++) {
			int index = scroll + row;
			if (index >= visible.size()) {
				break;
			}
			Macro m = visible.get(index);
			int y = rowY(row);
			boolean cmd = m.isCommand();
			int typeColor = Theme.typeColor(cmd);

			// Farbstreifen + Typ-Badge
			g.fill(rowLeft, y, rowLeft + 2, y + ROW_HEIGHT, typeColor);
			String badge = cmd ? "CMD" : "CHAT";
			int bx = rowLeft + 8;
			int by = y + 5;
			int bw = font.width(badge) + 6;
			g.fill(bx, by, bx + bw, by + 11, Theme.withAlpha(typeColor, 0x38));
			g.outline(bx, by, bw, 11, Theme.withAlpha(typeColor, 0x98));
			g.text(font, badge, bx + 3, by + 2, typeColor, false);

			// Status rechts
			String status;
			int statusColor;
			long remaining = m.cooldownRemainingMs(now);
			if (!m.hasCooldown()) {
				status = I18n.get("chatmacros.status.no_cooldown");
				statusColor = Theme.TEXT_MUTED;
			} else if (remaining <= 0) {
				status = I18n.get("chatmacros.status.ready");
				statusColor = Theme.GREEN;
			} else {
				status = "⏳ " + Durations.countdown(remaining);
				statusColor = Theme.RED;
			}
			String sub = Durations.ago(m.lastSent, now);
			if (m.isAutoRunning()) {
				long at = Math.max(m.nextAutoAt(), now + remaining);
				String in = at <= now ? I18n.get("chatmacros.status.now") : Durations.countdown(at - now);
				sub = "⟳ " + in + "  ·  " + sub;
			} else if (m.hasAuto()) {
				sub = "⟳ " + Durations.toInput(m.autoIntervalSeconds) + "  ·  " + sub;
			}
			int statusW = Math.max(font.width(status), font.width(sub));
			g.text(font, status, statusRight - font.width(status), y + 6, statusColor, false);
			g.text(font, sub, statusRight - font.width(sub), y + 19,
					m.isAutoRunning() ? Theme.GREEN : Theme.TEXT_MUTED, false);

			// Name + Nachricht (mit aufgelösten Farbcodes in der Vorschau)
			int textLeft = bx + bw + 6;
			int maxLabel = statusRight - statusW - 8 - textLeft;
			g.text(font, ColorCodes.parseAndEllipsize(font, m.displayLabel(), maxLabel, Theme.TEXT),
					textLeft, y + 7, Theme.TEXT, false);
			int maxMsg = statusRight - statusW - 8 - bx;
			g.text(font, ColorCodes.parseAndEllipsize(font, m.message, maxMsg, Theme.TEXT_MUTED),
					bx, y + 20, Theme.TEXT_MUTED, false);

			// Cooldown-Fortschritt
			if (m.hasCooldown() && remaining > 0) {
				float progress = 1f - remaining / (m.cooldownSeconds * 1000f);
				int barLeft = rowLeft + 2;
				int barRight = rowRight;
				g.fill(barLeft, y + ROW_HEIGHT - 2, barRight, y + ROW_HEIGHT, 0x35FFFFFF);
				g.fill(barLeft, y + ROW_HEIGHT - 2, barLeft + (int) ((barRight - barLeft) * progress), y + ROW_HEIGHT,
						Theme.withAlpha(Theme.RED, 0xC0));
			}
		}

		// Scrollbar
		if (visible.size() > visibleRows) {
			int trackTop = listTop;
			int trackBottom = listTop + visibleRows * ROW_STEP - ROW_GAP;
			int trackH = trackBottom - trackTop;
			int thumbH = Math.max(12, trackH * visibleRows / visible.size());
			int maxScroll = visible.size() - visibleRows;
			int thumbY = trackTop + (trackH - thumbH) * scroll / Math.max(1, maxScroll);
			g.fill(right - 4, trackTop, right - 2, trackBottom, 0x30FFFFFF);
			g.fill(right - 4, thumbY, right - 2, thumbY + thumbH, 0xA0FFFFFF);
		}
	}

	static String ellipsize(Font font, String s, int maxWidth) {
		if (s == null || maxWidth <= 0) {
			return "";
		}
		if (font.width(s) <= maxWidth) {
			return s;
		}
		return font.plainSubstrByWidth(s, Math.max(0, maxWidth - font.width("…"))) + "…";
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
	}
}
