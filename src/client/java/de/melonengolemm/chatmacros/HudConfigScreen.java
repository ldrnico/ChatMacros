package de.melonengolemm.chatmacros;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/** Schlichter HUD-Editor: Overlay frei per Drag & Drop verschieben und Größe einstellen. */
public class HudConfigScreen extends Screen {
	private final Screen parent;

	private MacroOverlay.Bounds lastBounds = new MacroOverlay.Bounds(6, 6, 100, 40);
	private boolean dragging;
	private double dragOffsetX;
	private double dragOffsetY;

	private FlatButton toggleButton;
	private FlatButton minusButton;
	private FlatButton scaleButton;
	private FlatButton plusButton;

	private int barLeft;
	private int barWidth;

	public HudConfigScreen(Screen parent) {
		super(Component.translatable("chatmacros.hud.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		barWidth = Math.min(340, this.width - 16);
		barLeft = (this.width - barWidth) / 2;
		int y = this.height - 28;
		int x = barLeft + 6;

		toggleButton = addRenderableWidget(new FlatButton(x, y, 70, 20, Component.empty(), b -> {
			MacroConfig.settings().showOverlay = !MacroConfig.settings().showOverlay;
			MacroConfig.save();
			updateButtons();
		}).withTooltip(I18n.get("chatmacros.hud.tooltip.toggle")));
		x += 74;

		minusButton = addRenderableWidget(new FlatButton(x, y, 20, 20, Component.literal("−"), b -> changeScale(-0.1f))
				.withTooltip(I18n.get("chatmacros.hud.tooltip.smaller")));
		x += 22;

		scaleButton = addRenderableWidget(new FlatButton(x, y, 48, 20, Component.empty(), b -> {
			MacroConfig.settings().hudScale = 1.0f;
			MacroConfig.save();
			updateButtons();
		}).withTooltip(I18n.get("chatmacros.hud.tooltip.scale")));
		x += 50;

		plusButton = addRenderableWidget(new FlatButton(x, y, 20, 20, Component.literal("+"), b -> changeScale(0.1f))
				.withTooltip(I18n.get("chatmacros.hud.tooltip.larger")));
		x += 24;

		addRenderableWidget(new FlatButton(x, y, 54, 20, Component.translatable("chatmacros.hud.reset"), b -> {
			MacroConfig.Settings s = MacroConfig.settings();
			s.hudX = 6;
			s.hudY = 6;
			s.hudScale = 1.0f;
			s.showOverlay = true;
			MacroConfig.save();
			updateButtons();
		}).withTooltip(I18n.get("chatmacros.hud.tooltip.reset")));
		x += 58;

		addRenderableWidget(new FlatButton(x, y, barLeft + barWidth - 6 - x, 20,
				Component.translatable("chatmacros.done"), b -> onClose(), Theme.ACCENT));

		updateButtons();
	}

	private void changeScale(float delta) {
		MacroConfig.Settings s = MacroConfig.settings();
		s.hudScale += delta;
		s.clampHudScale();
		MacroConfig.save();
		updateButtons();
	}

	private void updateButtons() {
		MacroConfig.Settings s = MacroConfig.settings();
		s.clampHudScale();
		toggleButton.setMessage(s.showOverlay
				? Component.translatable("chatmacros.hud.on").withStyle(ChatFormatting.GREEN)
				: Component.translatable("chatmacros.hud.off").withStyle(ChatFormatting.GRAY));
		toggleButton.setAccent(s.showOverlay ? Theme.GREEN : 0);

		int pct = Math.round(s.hudScale * 100);
		scaleButton.setMessage(Component.literal(pct + "%"));
		minusButton.active = s.hudScale > MacroConfig.MIN_HUD_SCALE + 0.01f;
		plusButton.active = s.hudScale < MacroConfig.MAX_HUD_SCALE - 0.01f;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
		if (super.mouseClicked(event, isDoubleClick)) {
			return true;
		}
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && MacroConfig.settings().showOverlay
				&& lastBounds.contains(event.x(), event.y())) {
			dragging = true;
			dragOffsetX = event.x() - lastBounds.x();
			dragOffsetY = event.y() - lastBounds.y();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (dragging && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			MacroConfig.Settings s = MacroConfig.settings();
			int maxX = Math.max(0, this.width - lastBounds.width());
			int maxY = Math.max(0, this.height - lastBounds.height());
			s.hudX = Math.max(0, Math.min(maxX, (int) Math.round(event.x() - dragOffsetX)));
			s.hudY = Math.max(0, Math.min(maxY, (int) Math.round(event.y() - dragOffsetY)));
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			dragging = false;
			MacroConfig.save();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY != 0) {
			changeScale(scrollY > 0 ? 0.1f : -0.1f);
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void onClose() {
		MacroConfig.save();
		this.minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, this.width, this.height, 0x55000000);

		int barTop = this.height - 46;
		g.fill(barLeft, barTop, barLeft + barWidth, this.height - 4, Theme.PANEL_BG);
		g.outline(barLeft, barTop, barWidth, this.height - 4 - barTop, Theme.BORDER);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		MacroConfig.Settings s = MacroConfig.settings();
		if (s.showOverlay) {
			boolean hovered = lastBounds.contains(mouseX, mouseY);
			lastBounds = MacroOverlay.renderPreview(g, hovered, dragging);
		} else {
			g.centeredText(this.font, I18n.get("chatmacros.hud.hidden_hint"),
					this.width / 2, this.height / 2 - 4, Theme.TEXT_DIM);
		}

		super.extractRenderState(g, mouseX, mouseY, delta);

		String hint = dragging
				? I18n.get("chatmacros.hud.dragging", s.hudX, s.hudY, Math.round(s.hudScale * 100))
				: I18n.get("chatmacros.hud.hint");
		g.centeredText(this.font, hint, this.width / 2, this.height - 40, Theme.TEXT_DIM);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
