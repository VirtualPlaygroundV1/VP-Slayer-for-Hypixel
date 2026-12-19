package io.github.virtualplaygroundv1.hypixelslayer.client.config;

import io.github.virtualplaygroundv1.hypixelslayer.HypixelSlayer;
import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Alle Einstellungen der Mod. Gespeichert in .minecraft/config/hypixelslayer.json.
 */
public final class SlayerConfig {
	private SlayerConfig() {}

	/**
	 * Eine Einstellung. Normal ein Ein/Aus-Schalter, mit pair eine Auswahl zwischen zwei benannten Möglichkeiten
	 * (false = .off, true = .on). Texte: Sprachdateien, Schlüssel hypixelslayer.option.<key>.…
	 * Mit parent ist sie eine Unter-Einstellung: eingerückt und ausgegraut, solange parent aus ist.
	 */
	public record Option(String key, String category, String section, boolean defaultValue, boolean pair, Option parent,
						 int min, int max, int defaultNumber, int choiceCount) {
		// Alle Texte stehen in den Sprachdateien: hypixelslayer.option.<key>.name / .desc / .off / .on / .choice.<i>

		/** Ein/Aus-Schalter. */
		public Option(String key, String category, String section, boolean defaultValue) {
			this(key, category, section, defaultValue, false, null, 0, 0, 0, 0);
		}

		/** Unter-Einstellung von parent (Ein/Aus-Schalter). */
		public Option(Option parent, String key, boolean defaultValue) {
			this(key, parent.category(), parent.section(), defaultValue, false, parent, 0, 0, 0, 0);
		}

		/** Ein/Aus-Schalter mit eigenem Abschnitt unter einer übergeordneten Einstellung. */
		public static Option toggle(String key, String category, String section, Option parent, boolean defaultValue) {
			return new Option(key, category, section, defaultValue, false, parent, 0, 0, 0, 0);
		}

		/** Auswahl zwischen zwei benannten Möglichkeiten (false = .off, true = .on). parent darf null sein. */
		public static Option pair(String key, String category, String section, Option parent, boolean defaultValue) {
			return new Option(key, category, section, defaultValue, true, parent, 0, 0, 0, 0);
		}

		/** Zahl mit − / + (z. B. AFK-Timer). */
		public static Option number(Option parent, String key, int defaultNumber, int min, int max) {
			return new Option(key, parent.category(), parent.section(), false, false, parent, min, max, defaultNumber, 0);
		}

		/** Auswahl aus count Möglichkeiten (Wert = Index, gespeichert wie eine Zahl). parent darf null sein. */
		public static Option select(String key, String category, String section, Option parent, int defaultIndex, int count) {
			return new Option(key, category, section, false, false, parent, 0, count - 1, defaultIndex, count);
		}

		/** Auswahl als Unter-Einstellung von parent. */
		public static Option select(Option parent, String key, int defaultIndex, int count) {
			return select(key, parent.category(), parent.section(), parent, defaultIndex, count);
		}

		/** Schlüssel eines Textes dieser Einstellung in den Sprachdateien. */
		public String textKey(String part) {
			return "hypixelslayer.option." + key + "." + part;
		}

		public String displayName() {
			return Lang.t(textKey("name"));
		}

		public String displayDescription() {
			return Lang.t(textKey("desc"));
		}

		public String displayOff() {
			return Lang.t(textKey("off"));
		}

		public String displayOn() {
			return Lang.t(textKey("on"));
		}

		public boolean isNumber() {
			return max > min && choiceCount == 0;
		}

		public boolean isSelect() {
			return choiceCount > 0;
		}

		/** Beschriftung der Möglichkeit i in der Sprache der Mod. */
		public String displayChoice(int i) {
			return Lang.t(textKey("choice." + Math.max(0, Math.min(choiceCount - 1, i))));
		}

		public boolean isChoice() {
			return pair;
		}

		/** false, wenn die übergeordnete Einstellung ausgeschaltet ist. */
		public boolean parentEnabled() {
			// Auswahl als übergeordnete Einstellung (z. B. "Aus / Nur Chat / …"): an, sobald nicht "Aus" gewählt ist
			boolean on = parent != null && (parent.isSelect() ? SlayerConfig.choice(parent) > 0 : SlayerConfig.get(parent));
			return parent == null || (on && parent.parentEnabled());
		}
	}

	/** An und (falls Unter-Einstellung) die übergeordnete Einstellung ebenfalls an. */
	public static boolean active(Option option) {
		return get(option) && option.parentEnabled();
	}

	/** Gewählter Index einer Auswahl-Einstellung. */
	public static int choice(Option option) {
		return getInt(option);
	}

	public static final List<String> CATEGORIES = SlayerOptions.CATEGORIES;
	public static final List<Option> OPTIONS = SlayerOptions.ALL;

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hypixelslayer.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Map<String, Boolean> VALUES = new LinkedHashMap<>();
	/** Zahlenwerte, z. B. Position und Größe der Overlays (Schlüssel wie "hud_x"). */
	private static final Map<String, Double> NUMBERS = new LinkedHashMap<>();

	public static boolean get(Option option) {
		return VALUES.getOrDefault(option.key(), option.defaultValue());
	}

	public static void set(Option option, boolean value) {
		VALUES.put(option.key(), value);
		save();
	}

	/** Wert einer Zahl-Einstellung (innerhalb von min…max). */
	public static int getInt(Option option) {
		int v = (int) Math.round(getNumber(option.key(), option.defaultNumber()));
		return Math.max(option.min(), Math.min(option.max(), v));
	}

	public static void setInt(Option option, int value) {
		NUMBERS.put(option.key(), (double) Math.max(option.min(), Math.min(option.max(), value)));
		save();
	}

	public static double getNumber(String key, double fallback) {
		return NUMBERS.getOrDefault(key, fallback);
	}

	public static boolean hasNumber(String key) {
		return NUMBERS.containsKey(key);
	}

	/** Setzt einen Zahlenwert, ohne zu speichern (z. B. während des Ziehens); danach {@link #save()} aufrufen. */
	public static void setNumber(String key, double value) {
		NUMBERS.put(key, value);
	}

	public static void removeNumber(String key) {
		NUMBERS.remove(key);
	}

	public static void load() {
		if (!Files.exists(FILE)) return;
		try (Reader reader = Files.newBufferedReader(FILE)) {
			JsonObject json = GSON.fromJson(reader, JsonObject.class);
			if (json == null) return;
			for (Map.Entry<String, JsonElement> e : json.entrySet()) {
				if (!e.getValue().isJsonPrimitive()) continue;
				JsonPrimitive p = e.getValue().getAsJsonPrimitive();
				if (p.isBoolean()) VALUES.put(e.getKey(), p.getAsBoolean());
				else if (p.isNumber()) NUMBERS.put(e.getKey(), p.getAsDouble());
			}
			SlayerOptions.migrate(VALUES, NUMBERS);
		} catch (Exception e) {
			HypixelSlayer.LOGGER.warn("Konnte {} nicht lesen, verwende Standardwerte.", FILE, e);
		}
	}

	public static void save() {
		Map<String, Object> out = new LinkedHashMap<>();
		for (Option o : OPTIONS) {
			if (o.isNumber() || o.isSelect()) continue; // stehen in NUMBERS
			out.put(o.key(), get(o));
		}
		out.putAll(NUMBERS);
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE)) {
				GSON.toJson(out, writer);
			}
		} catch (IOException e) {
			HypixelSlayer.LOGGER.warn("Konnte {} nicht speichern.", FILE, e);
		}
	}
}
