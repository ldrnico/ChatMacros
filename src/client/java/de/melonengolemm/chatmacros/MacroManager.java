package de.melonengolemm.chatmacros;

import de.melonengolemm.chatmacros.MacroConfig.Macro;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Sende-Logik, Cooldowns, Autopost pro Makro und Feedback. */
public final class MacroManager {
	/** Mindestabstand zwischen zwei automatischen Nachrichten (Spam-Schutz). */
	private static final long AUTO_MIN_GAP_MS = 3000;

	private static long lastAutoSend;

	private MacroManager() {
	}

	public static int activeAutoCount() {
		int n = 0;
		for (Macro m : MacroConfig.macros()) {
			if (m.isAutoRunning()) {
				n++;
			}
		}
		return n;
	}

	public static List<Macro> activeAutoMacros() {
		List<Macro> list = new ArrayList<>();
		for (Macro m : MacroConfig.macros()) {
			if (m.isAutoRunning()) {
				list.add(m);
			}
		}
		list.sort(Comparator.comparingLong(Macro::nextAutoAt));
		return list;
	}

	public static void setMacroAuto(Macro macro, boolean active) {
		if (active && !macro.hasAuto()) {
			macro.autoActive = false;
			return;
		}
		if (macro.autoActive == active) {
			return;
		}
		macro.autoActive = active;
		notify(active
				? Component.translatable("chatmacros.notify.auto_started").withStyle(ChatFormatting.GREEN)
				.append(Component.literal(macro.displayLabel()).withStyle(ChatFormatting.WHITE))
				: Component.translatable("chatmacros.notify.auto_stopped").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(macro.displayLabel()).withStyle(ChatFormatting.WHITE)));
	}

	public static void toggleMacroAuto(Macro macro) {
		setMacroAuto(macro, !macro.autoActive);
	}

	/** Stoppt alle laufenden Autoposts beim Verlassen eines Servers/einer Welt. */
	public static void onDisconnect() {
		for (Macro m : MacroConfig.macros()) {
			m.autoActive = false;
		}
		lastAutoSend = 0;
	}

	/**
	 * Klick auf "Senden" im Menü. Bei aktivem Cooldown wird eine Bestätigung angezeigt.
	 * Das Menü bleibt nach dem Senden immer offen und aktualisiert sich direkt.
	 */
	public static void requestSend(Macro macro, Screen parent) {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (macro.isReady(now)) {
			if (send(macro)) {
				refreshParent(mc, parent);
			}
			return;
		}
		Component title = Component.translatable("chatmacros.confirm.cooldown.title").withStyle(ChatFormatting.GOLD);
		Component remaining = Component.literal(Durations.countdown(macro.cooldownRemainingMs(now)))
				.withStyle(ChatFormatting.RED);
		Component message = Component.translatable("chatmacros.confirm.cooldown.message",
				macro.displayLabel(), remaining);
		mc.gui.setScreen(new ConfirmScreen(confirmed -> {
			if (confirmed) {
				send(macro);
			}
			mc.gui.setScreen(parent);
		}, title, message,
				Component.translatable("chatmacros.confirm.cooldown.send"),
				Component.translatable("chatmacros.cancel")));
	}

	private static void refreshParent(Minecraft mc, Screen parent) {
		if (parent instanceof MacroScreen ms && mc.gui.screen() == parent) {
			ms.refresh();
		} else {
			mc.gui.setScreen(parent);
		}
	}

	/** Sendet ohne weitere Prüfung. "/" am Anfang = Command, sonst Chat. */
	public static boolean send(Macro macro) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.getConnection() == null) {
			return false;
		}
		String msg = macro.message.trim();
		if (msg.isEmpty()) {
			return false;
		}
		if (msg.startsWith("/")) {
			mc.getConnection().sendCommand(msg.substring(1));
		} else {
			mc.getConnection().sendChat(msg);
		}
		macro.lastSent = System.currentTimeMillis();
		macro.wasOnCooldown = macro.hasCooldown();
		MacroConfig.save();
		return true;
	}

	/** Jeden Client-Tick aufgerufen. */
	public static void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		MacroConfig.Settings settings = MacroConfig.settings();

		// "Wieder bereit"-Feedback
		for (Macro m : MacroConfig.macros()) {
			boolean onCooldown = !m.isReady(now);
			if (m.wasOnCooldown && !onCooldown) {
				m.wasOnCooldown = false;
				if (settings.readyNotification && mc.player != null && !m.isAutoRunning()) {
					notify(Component.literal("✔ ").withStyle(ChatFormatting.GREEN)
							.append(Component.literal(m.displayLabel()).withStyle(ChatFormatting.WHITE))
							.append(Component.translatable("chatmacros.notify.ready").withStyle(ChatFormatting.GREEN)));
					if (settings.readySound) {
						mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.6f, 0.6f));
					}
				}
			} else if (onCooldown) {
				m.wasOnCooldown = true;
			}
		}

		// Autopost pro Makro: beim Unterserver-Wechsel nur pausieren, erst im Hauptmenü/Serverliste stoppen
		if (mc.player == null || mc.getConnection() == null) {
			Screen screen = mc.gui.screen();
			if (screen instanceof TitleScreen || screen instanceof JoinMultiplayerScreen
					|| screen instanceof DisconnectedScreen) {
				onDisconnect();
			}
			return;
		}
		if (now - lastAutoSend < AUTO_MIN_GAP_MS) {
			return;
		}
		Macro due = null;
		for (Macro m : MacroConfig.macros()) {
			if (!m.isAutoRunning() || !m.isReady(now) || m.nextAutoAt() > now) {
				continue;
			}
			if (due == null || m.nextAutoAt() < due.nextAutoAt()) {
				due = m;
			}
		}
		if (due != null && send(due)) {
			lastAutoSend = now;
			if (mc.gui.screen() instanceof MacroScreen ms) {
				ms.refresh();
			}
		}
	}

	public static void notify(Component text) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			MutableComponent msg = Component.literal("[Macros] ").withStyle(ChatFormatting.DARK_GRAY).append(text);
			mc.player.sendOverlayMessage(msg);
		}
	}
}
