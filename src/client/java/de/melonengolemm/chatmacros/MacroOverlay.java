package de.melonengolemm.chatmacros;

import de.melonengolemm.chatmacros.MacroConfig.Macro;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Kleines, schlichtes HUD-Overlay: aktive Auto-Posts und laufende Cooldowns (verschiebbar & skalierbar). */
public final class MacroOverlay {
	private static final int MAX_AUTO_LINES = 4;
	private static final int MAX_COOLDOWN_LINES = 6;
	private static final int NAME_WIDTH = 110;
	private static final int PAD = 4;
	private static final int LINE_H = 10;

	public record Bounds(int x, int y, int width, int height) {
		public boolean contains(double mx, double my) {
			return mx >= x && mx < x + width && my >= y && my < y + height;
		}
	}

	private record Line(String left, int leftColor, String right, int rightColor) {
	}

	private MacroOverlay() {
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		MacroConfig.Settings settings = MacroConfig.settings();
		if (!settings.showOverlay || mc.player == null || mc.gui.screen() instanceof HudConfigScreen) {
			return;
		}
		List<Line> lines = buildLines(mc.font, false);
		if (lines.isEmpty()) {
			return;
		}
		boolean hasAuto = !MacroManager.activeAutoMacros().isEmpty();
		drawBox(g, mc.font, lines, hasAuto, 0);
	}

	/** Rendert das HUD im Einstellungs-Editor (mit Beispiel-Daten, falls gerade nichts aktiv ist). */
	public static Bounds renderPreview(GuiGraphicsExtractor g, boolean hovered, boolean dragging) {
		Minecraft mc = Minecraft.getInstance();
		List<Line> lines = buildLines(mc.font, true);
		boolean hasAuto = !MacroManager.activeAutoMacros().isEmpty() || lines.getFirst().leftColor == Theme.GREEN;
		int outline = dragging ? Theme.GREEN : hovered ? Theme.ACCENT : Theme.BORDER;
		return drawBox(g, mc.font, lines, hasAuto, outline);
	}

	private static List<Line> buildLines(Font font, boolean previewFallback) {
		long now = System.currentTimeMillis();
		List<Line> lines = new ArrayList<>();

		List<Macro> activeAuto = MacroManager.activeAutoMacros();
		if (!activeAuto.isEmpty()) {
			lines.add(new Line(I18n.get("chatmacros.hud.section.auto"), Theme.GREEN,
					I18n.get("chatmacros.hud.section.auto_active", activeAuto.size()), Theme.GREEN));
			for (int i = 0; i < Math.min(MAX_AUTO_LINES, activeAuto.size()); i++) {
				Macro m = activeAuto.get(i);
				long at = Math.max(m.nextAutoAt(), now + m.cooldownRemainingMs(now));
				long in = Math.max(0, at - now);
				lines.add(new Line("  " + trim(font, m.displayLabel()), Theme.TEXT_DIM,
						in <= 0 ? I18n.get("chatmacros.status.now") : Durations.countdown(in), Theme.TEXT));
			}
			if (activeAuto.size() > MAX_AUTO_LINES) {
				lines.add(new Line(I18n.get("chatmacros.hud.more", activeAuto.size() - MAX_AUTO_LINES),
						Theme.TEXT_MUTED, "", 0));
			}
		}

		List<Macro> cooling = new ArrayList<>();
		for (Macro m : MacroConfig.macros()) {
			if (!m.isReady(now)) {
				cooling.add(m);
			}
		}
		cooling.sort(Comparator.comparingLong(m -> m.cooldownRemainingMs(now)));
		if (!cooling.isEmpty()) {
			lines.add(new Line(I18n.get("chatmacros.hud.section.cooldowns"), Theme.ACCENT, "", 0));
			for (int i = 0; i < Math.min(MAX_COOLDOWN_LINES, cooling.size()); i++) {
				Macro m = cooling.get(i);
				lines.add(new Line("  " + trim(font, m.displayLabel()), Theme.TEXT_DIM,
						Durations.countdown(m.cooldownRemainingMs(now)), Theme.RED));
			}
			if (cooling.size() > MAX_COOLDOWN_LINES) {
				lines.add(new Line(I18n.get("chatmacros.hud.more", cooling.size() - MAX_COOLDOWN_LINES),
						Theme.TEXT_MUTED, "", 0));
			}
		}

		if (lines.isEmpty() && previewFallback) {
			lines.add(new Line(I18n.get("chatmacros.hud.section.auto"), Theme.GREEN,
					I18n.get("chatmacros.hud.section.auto_active", 1), Theme.GREEN));
			lines.add(new Line("  " + I18n.get("chatmacros.hud.sample.ad"), Theme.TEXT_DIM, "18:00", Theme.TEXT));
			lines.add(new Line(I18n.get("chatmacros.hud.section.cooldowns"), Theme.ACCENT, "", 0));
			lines.add(new Line("  " + I18n.get("chatmacros.hud.sample.cmd"), Theme.TEXT_DIM, "0:45", Theme.RED));
		}
		return lines;
	}

	private static Bounds drawBox(GuiGraphicsExtractor g, Font font, List<Line> lines, boolean hasAuto, int outlineColor) {
		MacroConfig.Settings s = MacroConfig.settings();
		s.clampHudScale();
		float scale = s.hudScale;

		int width = 0;
		for (Line l : lines) {
			width = Math.max(width, font.width(l.left) + 12 + font.width(l.right));
		}
		int boxW = width + PAD * 2 + 2;
		int boxH = lines.size() * LINE_H + PAD * 2 - 1;

		int scaledW = Math.round(boxW * scale);
		int scaledH = Math.round(boxH * scale);
		int x = clamp(s.hudX, 0, Math.max(0, g.guiWidth() - scaledW));
		int y = clamp(s.hudY, 0, Math.max(0, g.guiHeight() - scaledH));

		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);

		g.fill(0, 0, boxW, boxH, Theme.HUD_BG);
		g.fill(0, 0, 2, boxH, hasAuto ? Theme.GREEN : Theme.ACCENT);
		int ty = PAD;
		for (Line l : lines) {
			g.text(font, l.left, PAD + 2, ty, l.leftColor, false);
			if (!l.right.isEmpty()) {
				g.text(font, l.right, boxW - PAD - font.width(l.right), ty, l.rightColor, false);
			}
			ty += LINE_H;
		}
		g.pose().popMatrix();

		if (outlineColor != 0) {
			g.outline(x - 1, y - 1, scaledW + 2, scaledH + 2, outlineColor);
		}
		return new Bounds(x, y, scaledW, scaledH);
	}

	private static String trim(Font font, String s) {
		if (font.width(s) <= NAME_WIDTH) {
			return s;
		}
		return font.plainSubstrByWidth(s, NAME_WIDTH - font.width("…")) + "…";
	}

	private static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
	}
}
