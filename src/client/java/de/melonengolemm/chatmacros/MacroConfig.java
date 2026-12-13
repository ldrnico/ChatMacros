package de.melonengolemm.chatmacros;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Speichert Makros und Einstellungen als JSON in config/chatmacros.json.
 */
public final class MacroConfig {
	public static final float MIN_HUD_SCALE = 0.5f;
	public static final float MAX_HUD_SCALE = 2.0f;

	public static final class Macro {
		public String label = "";
		public String message = "";
		/** Zeitpunkt (epoch ms) des letzten Sendens, 0 = nie. */
		public long lastSent;
		/** Cooldown in Sekunden, 0 = keiner. */
		public int cooldownSeconds;
		/** Auto-Post-Intervall in Sekunden, 0 = keins. */
		public int autoIntervalSeconds;

		/** Laufzeit-Status: ob Auto-Post für dieses Makro gerade läuft (stoppt bei Disconnect). */
		public transient boolean autoActive;
		/** Laufzeit-Status für die "wieder bereit"-Meldung (nicht gespeichert). */
		public transient boolean wasOnCooldown;

		public Macro() {
		}

		public Macro(String label, String message) {
			this.label = label;
			this.message = message;
		}

		public String displayLabel() {
			return (label == null || label.isBlank()) ? message : label;
		}

		public boolean isCommand() {
			return message != null && message.trim().startsWith("/");
		}

		public boolean hasCooldown() {
			return cooldownSeconds > 0;
		}

		public long cooldownRemainingMs(long now) {
			if (!hasCooldown() || lastSent <= 0) {
				return 0;
			}
			return Math.max(0, lastSent + cooldownSeconds * 1000L - now);
		}

		public boolean isReady(long now) {
			return cooldownRemainingMs(now) <= 0;
		}

		public boolean hasAuto() {
			return autoIntervalSeconds > 0;
		}

		public boolean isAutoRunning() {
			return autoActive && hasAuto();
		}

		/** Effektives Intervall: nie kürzer als der Cooldown. */
		public long effectiveAutoIntervalMs() {
			return Math.max(autoIntervalSeconds, cooldownSeconds) * 1000L;
		}

		/** Wann der Autopost dieses Makro das nächste Mal sendet (epoch ms). */
		public long nextAutoAt() {
			return lastSent <= 0 ? 0 : lastSent + effectiveAutoIntervalMs();
		}

		public boolean matches(String filter) {
			if (filter == null || filter.isBlank()) {
				return true;
			}
			String f = filter.toLowerCase(Locale.ROOT);
			return (label != null && label.toLowerCase(Locale.ROOT).contains(f))
					|| (message != null && message.toLowerCase(Locale.ROOT).contains(f));
		}
	}

	public static final class Settings {
		public boolean showOverlay = true;
		public int hudX = 6;
		public int hudY = 6;
		public float hudScale = 1.0f;
		public boolean readyNotification = true;
		public boolean readySound = true;

		public void clampHudScale() {
			if (Float.isNaN(hudScale) || hudScale <= 0f) {
				hudScale = 1.0f;
			}
			hudScale = Math.round(Math.max(MIN_HUD_SCALE, Math.min(MAX_HUD_SCALE, hudScale)) * 10f) / 10f;
		}
	}

	private static final class Data {
		Settings settings = new Settings();
		List<Macro> macros = new ArrayList<>();
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("chatmacros.json");

	private static Data data = new Data();

	private MacroConfig() {
	}

	public static List<Macro> macros() {
		return data.macros;
	}

	public static Settings settings() {
		return data.settings;
	}

	/** Makros sortiert: zuletzt genutzt oben, nie genutzte in Erstellungsreihenfolge darunter. */
	public static List<Macro> sortedMacros(String filter) {
		List<Macro> all = data.macros;
		List<Macro> result = new ArrayList<>();
		for (Macro m : all) {
			if (m.matches(filter)) {
				result.add(m);
			}
		}
		result.sort(Comparator.comparingLong((Macro m) -> -m.lastSent)
				.thenComparingInt(all::indexOf));
		return result;
	}

	public static void load() {
		if (!Files.exists(FILE)) {
			data = new Data();
			data.macros.add(new Macro("Hallo", "Hallo zusammen!"));
			data.macros.add(new Macro("Spawn", "/spawn"));
			save();
			return;
		}
		try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
			JsonElement root = JsonParser.parseReader(reader);
			Data loaded;
			if (root.isJsonArray()) {
				loaded = new Data();
				List<Macro> list = GSON.fromJson(root, new TypeToken<List<Macro>>() { }.getType());
				if (list != null) {
					loaded.macros.addAll(list);
				}
			} else {
				loaded = GSON.fromJson(root, Data.class);
			}
			if (loaded == null) {
				loaded = new Data();
			}
			if (loaded.settings == null) {
				loaded.settings = new Settings();
			}
			loaded.settings.hudX = Math.max(0, loaded.settings.hudX);
			loaded.settings.hudY = Math.max(0, loaded.settings.hudY);
			loaded.settings.clampHudScale();
			if (loaded.macros == null) {
				loaded.macros = new ArrayList<>();
			}
			loaded.macros.removeIf(m -> m == null || m.message == null || m.message.isBlank());
			long now = System.currentTimeMillis();
			for (Macro m : loaded.macros) {
				if (m.label == null) {
					m.label = "";
				}
				m.cooldownSeconds = Math.max(0, m.cooldownSeconds);
				m.autoIntervalSeconds = Math.max(0, m.autoIntervalSeconds);
				m.wasOnCooldown = !m.isReady(now);
			}
			data = loaded;
		} catch (Exception e) {
			ChatMacrosClient.LOGGER.error("Konnte {} nicht laden", FILE, e);
			data = new Data();
		}
	}

	public static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
				GSON.toJson(data, writer);
			}
		} catch (IOException e) {
			ChatMacrosClient.LOGGER.error("Konnte {} nicht speichern", FILE, e);
		}
	}
}
