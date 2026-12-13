package de.melonengolemm.chatmacros;

import net.minecraft.client.resources.language.I18n;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Hilfsfunktionen zum Parsen und Formatieren von Zeitangaben. */
public final class Durations {
	private static final Pattern PART = Pattern.compile("(\\d+)\\s*([hms]?)");

	private Durations() {
	}

	/**
	 * Parst Eingaben wie "30", "30m", "1h 30m", "90s", "1:30" (mm:ss) oder "1:00:00" (hh:mm:ss).
	 * Eine Zahl ohne Einheit bedeutet Minuten. Leer = 0.
	 *
	 * @return Sekunden oder -1 bei ungültiger Eingabe
	 */
	public static int parse(String input) {
		if (input == null) {
			return 0;
		}
		String s = input.trim().toLowerCase(Locale.ROOT);
		if (s.isEmpty()) {
			return 0;
		}
		try {
			if (s.contains(":")) {
				String[] p = s.split(":");
				long total = 0;
				for (String part : p) {
					total = total * 60 + Long.parseLong(part.trim());
				}
				return clampInt(total);
			}
			Matcher m = PART.matcher(s);
			long total = 0;
			int end = 0;
			boolean any = false;
			while (m.find()) {
				if (!s.substring(end, m.start()).isBlank()) {
					return -1;
				}
				long value = Long.parseLong(m.group(1));
				switch (m.group(2)) {
					case "h" -> total += value * 3600;
					case "s" -> total += value;
					default -> total += value * 60;
				}
				end = m.end();
				any = true;
			}
			if (!any || !s.substring(end).isBlank()) {
				return -1;
			}
			return clampInt(total);
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	private static int clampInt(long v) {
		return (int) Math.min(Integer.MAX_VALUE, Math.max(0, v));
	}

	/** Kompakte Eingabe-Darstellung, z.B. "1h 30m" oder "45s". */
	public static String toInput(int seconds) {
		if (seconds <= 0) {
			return "";
		}
		int h = seconds / 3600;
		int m = (seconds % 3600) / 60;
		int s = seconds % 60;
		StringBuilder sb = new StringBuilder();
		if (h > 0) {
			sb.append(h).append("h ");
		}
		if (m > 0) {
			sb.append(m).append("m ");
		}
		if (s > 0) {
			sb.append(s).append("s");
		}
		return sb.toString().trim();
	}

	/** Lesbare Beschreibung in der gewählten Minecraft-Sprache. */
	public static String describe(int seconds) {
		if (seconds <= 0) {
			return I18n.get("chatmacros.duration.off");
		}
		int h = seconds / 3600;
		int m = (seconds % 3600) / 60;
		int s = seconds % 60;
		StringBuilder sb = new StringBuilder();
		if (h > 0) {
			sb.append(I18n.get("chatmacros.duration.hours", h)).append(' ');
		}
		if (m > 0) {
			sb.append(I18n.get("chatmacros.duration.minutes", m)).append(' ');
		}
		if (s > 0) {
			sb.append(I18n.get("chatmacros.duration.seconds", s));
		}
		return sb.toString().trim();
	}

	/** Countdown-Format: "4:05" oder "1:02:03". */
	public static String countdown(long ms) {
		long total = (ms + 999) / 1000;
		long h = total / 3600;
		long m = (total % 3600) / 60;
		long s = total % 60;
		if (h > 0) {
			return String.format("%d:%02d:%02d", h, m, s);
		}
		return String.format("%d:%02d", m, s);
	}

	/** Vergangene Zeit in der gewählten Minecraft-Sprache. */
	public static String ago(long lastSent, long now) {
		if (lastSent <= 0) {
			return I18n.get("chatmacros.duration.never");
		}
		long s = Math.max(0, (now - lastSent) / 1000);
		if (s < 60) {
			return I18n.get("chatmacros.duration.ago.s", s);
		}
		long m = s / 60;
		if (m < 60) {
			return I18n.get("chatmacros.duration.ago.m", m);
		}
		long h = m / 60;
		m %= 60;
		if (h < 24) {
			return I18n.get("chatmacros.duration.ago.h", h, String.format("%02d", m));
		}
		return I18n.get("chatmacros.duration.ago.d", h / 24, h % 24);
	}
}
