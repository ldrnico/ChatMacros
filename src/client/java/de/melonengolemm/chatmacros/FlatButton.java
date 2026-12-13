package de.melonengolemm.chatmacros;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Schlichter, flacher Custom-Button im dunklen Design. */
public class FlatButton extends Button {
	private int accent;

	public FlatButton(int x, int y, int width, int height, Component message, OnPress onPress) {
		this(x, y, width, height, message, onPress, 0);
	}

	public FlatButton(int x, int y, int width, int height, Component message, OnPress onPress, int accent) {
		super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
		this.accent = accent;
	}

	public FlatButton withTooltip(String text) {
		setTooltip(Tooltip.create(Component.literal(text)));
		return this;
	}

	public void setAccent(int accent) {
		this.accent = accent;
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();
		boolean hover = isHoveredOrFocused() && active;

		int bg;
		int border;
		if (!active) {
			bg = Theme.BTN_DISABLED;
			border = Theme.BTN_BORDER_DISABLED;
		} else if (accent != 0) {
			bg = hover ? Theme.BTN_HOVER : Theme.BTN_BG;
			border = Theme.withAlpha(accent, hover ? 0xE8 : 0x88);
		} else {
			bg = hover ? Theme.BTN_HOVER : Theme.BTN_BG;
			border = hover ? Theme.BTN_BORDER_HOVER : Theme.BTN_BORDER;
		}

		g.fill(x, y, x + w, y + h, bg);
		if (active && accent != 0) {
			g.fill(x + 1, y + 1, x + w - 1, y + h - 1, Theme.withAlpha(accent, hover ? 0x36 : 0x1E));
		}
		g.outline(x, y, w, h, border);

		Font font = Minecraft.getInstance().font;
		Component msg = getMessage();
		int textColor = active ? Theme.TEXT : Theme.TEXT_MUTED;
		int tx = x + (w - font.width(msg)) / 2;
		int ty = y + (h - 8) / 2;
		g.text(font, msg, tx, ty, textColor, false);
	}
}
