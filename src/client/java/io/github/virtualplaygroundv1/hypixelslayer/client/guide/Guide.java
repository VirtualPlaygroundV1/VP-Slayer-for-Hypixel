package io.github.virtualplaygroundv1.hypixelslayer.client.guide;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import io.github.virtualplaygroundv1.hypixelslayer.HypixelSlayer;
import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Slayer-Guide: Inhalte aus assets/hypixelslayer/guide/guide_de.json bzw. guide_en.json (in der Mod), Coach-Häkchen des Spielers in
 * config/hypixelslayer_guide.json.
 */
public final class Guide {
	private Guide() {}

	public static final class Data {
		public String updated = "";
		public String sources = "";
		public List<Slayer> slayers = new ArrayList<>();
	}

	public static final class Slayer {
		public String type, about;
		/** Kurzname für Knöpfe ("Revenant"); im JSON "short". */
		@com.google.gson.annotations.SerializedName("short")
		public String shortName;
		/** Farbe als Hex ohne #. */
		public String color;
		public List<String> general = new ArrayList<>();
		public List<Ability> abilities = new ArrayList<>();
		public List<Tier> tiers = new ArrayList<>();
		/** Video-Guide, aus dem Ausrüstung und Ablauf stammen (mit Erlaubnis des Erstellers); null = keiner. */
		public Source source;

		public int argb() {
			try {
				return 0xFF000000 | Integer.parseInt(color, 16);
			} catch (Exception e) {
				return 0xFFF0F3F6;
			}
		}

		public Tier tier(int t) {
			for (Tier x : tiers) if (x.tier == t) return x;
			return tiers.isEmpty() ? null : tiers.getLast();
		}

		public int maxTier() {
			return tiers.isEmpty() ? 1 : tiers.getLast().tier;
		}
	}

	public static final class Source {
		public String author, title, url, date, note;
		public List<Chapter> chapters = new ArrayList<>();

		/** Link, der bei der angegebenen Sekunde startet (0 = Anfang). */
		public String at(int seconds) {
			return at(url, seconds);
		}

		/** Link zu einem Kapitel – aus dem eigenen Video des Kapitels, falls es eins hat. */
		public String link(Chapter c) {
			return at(c.url != null ? c.url : url, c.t);
		}

		private static String at(String base, int seconds) {
			if (base == null || seconds <= 0) return base;
			return base + (base.contains("?") ? "&" : "?") + "t=" + seconds + "s";
		}

		/** Kapitel zu einem Tier, null = keins. */
		public Chapter chapter(int tier) {
			for (Chapter c : chapters) if (c.tier == tier) return c;
			return null;
		}
	}

	public static final class Chapter {
		public String label;
		/** Startzeit in Sekunden. */
		public int t;
		/** Tier, zu dem das Kapitel gehört; 0 = allgemein. */
		public int tier;
		/** Optional: anderes Video als das Haupt-Video der Quelle, und dessen Ersteller. */
		public String url, by;

		public String time() {
			return t / 60 + ":" + String.format("%02d", t % 60);
		}
	}

	public static final class Ability {
		public String name, what, counter, mod, ta;
		public int from = 1;
	}

	public static final class Tier {
		public int tier;
		public String hp, cost, xp, unlock;
		public List<String> steps = new ArrayList<>();
		public Gear gear = new Gear();
		public List<Phase> phases = new ArrayList<>();
		public List<String> drops = new ArrayList<>();
	}

	public static final class Gear {
		public List<String> weapons = new ArrayList<>(), armor = new ArrayList<>(), extra = new ArrayList<>(),
				equipment = new ArrayList<>(), pets = new ArrayList<>(), buffs = new ArrayList<>();
	}

	public static final class Phase {
		/** kind: damage | shield | immune | danger */
		public String name, kind, what, todo, mistake, mod, ta;
		public int weight = 1;
		@com.google.gson.annotations.SerializedName("short")
		private String shortJson;

		public String label() {
			return shortJson != null ? shortJson : name;
		}
	}

	/** Geladene Guides pro Sprachcode. */
	private static final Map<String, Data> loaded = new java.util.HashMap<>();

	/**
	 * Guide in der Sprache der Mod: guide_de.json, guide_en.json oder für weitere Sprachen guide_&lt;code&gt;.json
	 * (z. B. guide_fr_fr.json). Fehlt die Datei, gilt der englische Guide, notfalls der deutsche.
	 */
	public static Data data() {
		String code = io.github.virtualplaygroundv1.hypixelslayer.client.Lang.code();
		String file = code.startsWith("de") ? "guide_de.json" : code.equals("en_us") ? "guide_en.json" : "guide_" + code + ".json";
		Data d = loaded.computeIfAbsent(file, Guide::load);
		if (d.slayers.isEmpty()) d = loaded.computeIfAbsent("guide_en.json", Guide::load);
		if (d.slayers.isEmpty()) d = loaded.computeIfAbsent("guide_de.json", Guide::load);
		return d;
	}

	public static Slayer slayer(String type) {
		for (Slayer s : data().slayers) if (s.type.equals(type)) return s;
		return data().slayers.isEmpty() ? null : data().slayers.getFirst();
	}

	private static Data load(String file) {
		try (InputStream in = Guide.class.getResourceAsStream("/assets/hypixelslayer/guide/" + file)) {
			if (in == null) return new Data();
			try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				Data d = new Gson().fromJson(r, Data.class);
				if (d != null && d.slayers != null) return d;
			}
		} catch (Exception e) {
			HypixelSlayer.LOGGER.warn("Slayer Guide {} konnte nicht geladen werden: {}", file, e.toString());
		}
		return new Data();
	}

	/** Text ist eine offene Lücke, die Spieler noch füllen sollen (wird gelb dargestellt). */
	public static boolean isOpen(String text) {
		return text != null && (text.contains("[von euch]") || text.contains("[help wanted]"));
	}

	// ------------------------------------------------------------------ Coach: Häkchen des Spielers

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hypixelslayer_guide.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	/** "Voidgloom Seraph 4" → abgehakte Punkte. */
	private static Map<String, Set<String>> checks;

	private static Map<String, Set<String>> checks() {
		if (checks == null) {
			checks = new LinkedHashMap<>();
			if (Files.exists(FILE)) {
				try (Reader r = Files.newBufferedReader(FILE)) {
					Map<String, Set<String>> m = GSON.fromJson(r, new TypeToken<Map<String, Set<String>>>() {}.getType());
					if (m != null) checks = new LinkedHashMap<>(m);
				} catch (Exception e) {
					HypixelSlayer.LOGGER.warn("Guide Häkchen konnten nicht geladen werden: {}", e.toString());
				}
			}
		}
		return checks;
	}

	public static boolean checked(String type, int tier, String key) {
		Set<String> s = checks().get(type + " " + tier);
		return s != null && s.contains(key);
	}

	public static void toggle(String type, int tier, String key) {
		Set<String> s = checks().computeIfAbsent(type + " " + tier, k -> new HashSet<>());
		if (!s.remove(key)) s.add(key);
		try (Writer w = Files.newBufferedWriter(FILE)) {
			GSON.toJson(checks, w);
		} catch (Exception e) {
			HypixelSlayer.LOGGER.warn("Guide Häkchen konnten nicht gespeichert werden: {}", e.toString());
		}
	}
}
