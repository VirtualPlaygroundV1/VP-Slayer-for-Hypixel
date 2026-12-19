package io.github.virtualplaygroundv1.hypixelslayer.client;

import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sprache der Mod. Alle Texte stehen in den Sprachdateien assets/hypixelslayer/lang/&lt;code&gt;.json (de_de, en_us, …),
 * im Code steht nur der Schlüssel: t("hypixelslayer.hud.boss_spawned"), mit Platzhaltern f("…", wert) für {0}, {1} ….
 * Weitere Sprachen: einfach eine Datei wie fr_fr.json dazulegen (auch per Resource Pack). Fehlt ein Text, gilt Englisch.
 * Einstellung "Sprache der Mod": Automatisch = Sprache von Minecraft, falls es eine Datei dafür gibt (Deutsch auch für
 * de_at, de_ch …), sonst Englisch; oder fest Deutsch bzw. Englisch.
 */
public final class Lang {
	private Lang() {}

	private static final String FALLBACK = "en_us";

	/** Geladene Texte pro Sprachcode; neu geladen, sobald Minecraft seine Sprachen neu lädt (Resource Packs). */
	private static final Map<String, Map<String, String>> cache = new HashMap<>();
	private static Language loadedFor;

	/** Sprachcode, in dem die Mod gerade spricht (z. B. "de_de", "en_us"). */
	public static String code() {
		switch (SlayerConfig.choice(SlayerOptions.LANGUAGE)) {
			case 1: return "de_de";
			case 2: return FALLBACK;
			default: break;
		}
		Minecraft mc = Minecraft.getInstance();
		String game = mc != null && mc.options != null && mc.options.languageCode != null ? mc.options.languageCode : FALLBACK;
		if (!texts(game).isEmpty()) return game;
		if (game.startsWith("de")) return "de_de";
		return FALLBACK;
	}

	public static boolean german() {
		return code().startsWith("de");
	}

	/** Text zum Schlüssel in der Sprache der Mod (fehlt er dort: Englisch, sonst der Schlüssel selbst). */
	public static String t(String key) {
		String s = texts(code()).get(key);
		if (s == null) s = texts(FALLBACK).get(key);
		return s != null ? s : key;
	}

	/** Text mit Platzhaltern: {0}, {1} … werden durch die Werte ersetzt. */
	public static String f(String key, Object... args) {
		String s = t(key);
		for (int i = 0; i < args.length; i++) s = s.replace("{" + i + "}", String.valueOf(args[i]));
		return s;
	}

	/** Text in einer bestimmten Sprache ("" wenn er dort fehlt), z. B. für die Suche in beiden Sprachen. */
	public static String in(String code, String key) {
		String s = texts(code).get(key);
		return s != null ? s : "";
	}

	public static boolean has(String key) {
		return texts(code()).containsKey(key) || texts(FALLBACK).containsKey(key);
	}

	/**
	 * Für Texte, die nicht in den Sprachdateien stehen (zur Laufzeit zusammengesetzte Paare): Deutsch oder Englisch.
	 * Neue Texte gehören in die Sprachdateien.
	 */
	public static String t(String de, String en) {
		return german() ? de : en;
	}

	private static synchronized Map<String, String> texts(String code) {
		Language now = Language.getInstance();
		if (now != loadedFor) {
			cache.clear();
			loadedFor = now;
		}
		return cache.computeIfAbsent(code, Lang::load);
	}

	/** Alle Dateien lang/&lt;code&gt;.json der Mod (aus der Mod und aus Resource Packs, spätere überschreiben frühere). */
	private static Map<String, String> load(String code) {
		Map<String, String> map = new HashMap<>();
		Identifier id = Identifier.fromNamespaceAndPath("hypixelslayer", "lang/" + code + ".json");
		Minecraft mc = Minecraft.getInstance();
		List<Resource> stack = mc != null && mc.getResourceManager() != null ? mc.getResourceManager().getResourceStack(id) : List.of();
		if (!stack.isEmpty()) {
			for (Resource r : stack) {
				try (InputStream in = r.open()) {
					read(in, map);
				} catch (Exception e) {
					io.github.virtualplaygroundv1.hypixelslayer.HypixelSlayer.LOGGER.warn("Sprachdatei {} nicht lesbar: {}", id, e.toString());
				}
			}
		} else {
			// Noch keine Ressourcen geladen (sehr früh beim Start): direkt aus der Mod
			try (InputStream in = Lang.class.getResourceAsStream("/assets/hypixelslayer/lang/" + code + ".json")) {
				if (in != null) read(in, map);
			} catch (Exception ignored) {}
		}
		return map;
	}

	/** Liest eine Sprachdatei. Bewusst nicht über Minecrafts Loader: der würde Formatangaben wie %.1f in %s umwandeln. */
	private static void read(InputStream in, Map<String, String> map) {
		com.google.gson.JsonObject json = com.google.gson.JsonParser.parseReader(
				new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
		for (Map.Entry<String, com.google.gson.JsonElement> e : json.entrySet()) {
			if (e.getValue().isJsonPrimitive()) map.put(e.getKey(), e.getValue().getAsString());
		}
	}
}
