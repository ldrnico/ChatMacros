package de.melonengolemm.chatmacros;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/**
 * Parst Minecraft-Farbcodes (&5, &l, &r, §a, ...) sowie Hex-Codes (&#RRGGBB und &x&R&R&G&G&B&B)
 * in eine formatierte {@link Component} für die Vorschau.
 */
public final class ColorCodes {
	private record Segment(String text, Style style) {
	}

	private ColorCodes() {
	}

	public static MutableComponent parse(String raw, int defaultColor) {
		MutableComponent root = Component.empty();
		for (Segment seg : parseSegments(raw, defaultColor)) {
			root.append(Component.literal(seg.text).withStyle(seg.style));
		}
		return root;
	}

	/** Parst Farbcodes und kürzt den sichtbaren Text sauber auf {@code maxWidth} Pixel (inkl. „…“). */
	public static Component parseAndEllipsize(Font font, String raw, int maxWidth, int defaultColor) {
		if (raw == null || raw.isEmpty() || maxWidth <= 0) {
			return Component.empty();
		}
		List<Segment> segments = parseSegments(raw, defaultColor);
		MutableComponent full = Component.empty();
		for (Segment seg : segments) {
			full.append(Component.literal(seg.text).withStyle(seg.style));
		}
		if (font.width(full) <= maxWidth) {
			return full;
		}

		int ellipsisW = font.width("…");
		int budget = Math.max(0, maxWidth - ellipsisW);
		MutableComponent out = Component.empty();
		int used = 0;

		for (Segment seg : segments) {
			Component styled = Component.literal(seg.text).withStyle(seg.style);
			int segW = font.width(styled);
			if (used + segW <= budget) {
				out.append(styled);
				used += segW;
			} else {
				// Zeichenweise bis zum Budget abschneiden, damit Bold-Breite exakt stimmt
				StringBuilder part = new StringBuilder();
				for (int i = 0; i < seg.text.length(); i++) {
					part.append(seg.text.charAt(i));
					if (used + font.width(Component.literal(part.toString()).withStyle(seg.style)) > budget) {
						part.setLength(part.length() - 1);
						break;
					}
				}
				if (!part.isEmpty()) {
					out.append(Component.literal(part.toString()).withStyle(seg.style));
				}
				break;
			}
		}
		out.append(Component.literal("…").withStyle(Style.EMPTY.withColor(defaultColor & 0xFFFFFF)));
		return out;
	}

	private static List<Segment> parseSegments(String raw, int defaultColor) {
		List<Segment> out = new ArrayList<>();
		if (raw == null || raw.isEmpty()) {
			return out;
		}
		Style base = Style.EMPTY.withColor(defaultColor & 0xFFFFFF);
		Style style = base;
		StringBuilder buf = new StringBuilder();
		int len = raw.length();

		for (int i = 0; i < len; i++) {
			char c = raw.charAt(i);
			if ((c == '&' || c == '§') && i + 1 < len) {
				char next = raw.charAt(i + 1);

				// 1) &#RRGGBB
				if (next == '#' && i + 7 < len) {
					int rgb = parseHex6(raw, i + 2);
					if (rgb >= 0) {
						flush(out, buf, style);
						style = Style.EMPTY.withColor(rgb);
						i += 7;
						continue;
					}
				}

				// 2) &x&R&R&G&G&B&B (Spigot/Bungee-Hex)
				if ((next == 'x' || next == 'X') && i + 13 < len) {
					int rgb = parseLegacyHex(raw, i + 2);
					if (rgb >= 0) {
						flush(out, buf, style);
						style = Style.EMPTY.withColor(rgb);
						i += 13;
						continue;
					}
				}

				// 3) Normale Minecraft-Farb- und Formatcodes (&0-&f, &k-&o, &r)
				char code = Character.toLowerCase(next);
				ChatFormatting fmt = ChatFormatting.getByCode(code);
				if (fmt != null) {
					flush(out, buf, style);
					if (fmt == ChatFormatting.RESET) {
						style = base;
					} else if (code >= 'k' && code <= 'o') {
						style = style.applyFormat(fmt);
					} else {
						style = Style.EMPTY.withColor(fmt);
					}
					i++;
					continue;
				}
			}
			buf.append(c);
		}
		flush(out, buf, style);
		return out;
	}

	private static void flush(List<Segment> out, StringBuilder buf, Style style) {
		if (!buf.isEmpty()) {
			out.add(new Segment(buf.toString(), style));
			buf.setLength(0);
		}
	}

	private static int parseHex6(String s, int start) {
		int rgb = 0;
		for (int i = 0; i < 6; i++) {
			int d = Character.digit(s.charAt(start + i), 16);
			if (d < 0) {
				return -1;
			}
			rgb = (rgb << 4) | d;
		}
		return rgb;
	}

	private static int parseLegacyHex(String s, int start) {
		int rgb = 0;
		for (int i = 0; i < 6; i++) {
			char prefix = s.charAt(start + i * 2);
			if (prefix != '&' && prefix != '§') {
				return -1;
			}
			int d = Character.digit(s.charAt(start + i * 2 + 1), 16);
			if (d < 0) {
				return -1;
			}
			rgb = (rgb << 4) | d;
		}
		return rgb;
	}
}
