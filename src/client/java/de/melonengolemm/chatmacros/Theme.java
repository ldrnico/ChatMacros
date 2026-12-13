package de.melonengolemm.chatmacros;

/** Gemeinsame Farben (ARGB) für ein einheitliches, schlichtes Design. */
public final class Theme {
	public static final int PANEL_BG = 0xB8101218;
	public static final int ROW_BG = 0x780A0C10;
	public static final int ROW_BG_HOVER = 0x981A1E28;
	public static final int HEADER_BG = 0xCC0A0C10;
	public static final int HUD_BG = 0x880A0C10;
	public static final int BORDER = 0x38FFFFFF;

	public static final int BTN_BG = 0xA8161922;
	public static final int BTN_HOVER = 0xCC242938;
	public static final int BTN_DISABLED = 0x60101218;
	public static final int BTN_BORDER = 0x38FFFFFF;
	public static final int BTN_BORDER_HOVER = 0x80FFFFFF;
	public static final int BTN_BORDER_DISABLED = 0x20FFFFFF;

	public static final int TEXT = 0xFFFFFFFF;
	public static final int TEXT_DIM = 0xFFC8C8C8;
	public static final int TEXT_MUTED = 0xFF808080;

	public static final int ACCENT = 0xFF5AA9FF;
	public static final int GREEN = 0xFF55DD77;
	public static final int RED = 0xFFFF6B6B;
	public static final int YELLOW = 0xFFFFD45A;

	/** Farbe für Commands. */
	public static final int CMD = 0xFFFFB347;
	/** Farbe für normale Chat-Nachrichten. */
	public static final int CHAT = 0xFF6EC8FF;

	private Theme() {
	}

	public static int typeColor(boolean command) {
		return command ? CMD : CHAT;
	}

	/** Farbe mit anderem Alpha-Wert. */
	public static int withAlpha(int color, int alpha) {
		return (alpha << 24) | (color & 0x00FFFFFF);
	}
}
