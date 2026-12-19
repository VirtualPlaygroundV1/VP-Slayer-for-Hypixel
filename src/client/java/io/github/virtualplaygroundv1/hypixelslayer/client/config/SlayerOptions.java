package io.github.virtualplaygroundv1.hypixelslayer.client.config;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig.Option;

import java.util.List;
import java.util.Map;

/** Alle Einstellungen der Mod. Reihenfolge = Reihenfolge im Menü. Texte auf Deutsch mit englischer Übersetzung. */
public final class SlayerOptions {
	private SlayerOptions() {}

	public static final List<String> CATEGORIES = List.of("Allgemein", "HUD", "Profit", "Statistik", "Carrys", "Bosshilfen", "Meldungen", "Sounds", "Debug");

	/** Kategorie- oder Abschnittsname in der Spielsprache. */
	public static String label(String german) {
		// Aus den Sprachdateien (hypixelslayer.category.<name>), sonst der Name selbst
		String k = "hypixelslayer.category." + german.toLowerCase(java.util.Locale.ROOT).replace("ä", "ae").replace("ö", "oe")
				.replace("ü", "ue").replace("ß", "ss").replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
		return Lang.has(k) ? Lang.t(k) : german;
	}


	// ------------------------------------------------------------------ Farben

	/** Auswahl-Farben für Bildschirm-Meldungen; "Standard" = die bisherige Farbe der Meldung. */
	private static final int[] ALERT_COLOR_VALUES = {0, 0xFF4D5E, 0xFF9F43, 0xFFE15C, 0x4ADE80, 0x2DD4BF, 0x60A5FA, 0xC77DFF, 0xF472B6, 0xFFFFFF};

	/** Farbe einer Bildschirm-Meldung: eigene Farbe (Farbwähler), sonst alte Auswahl, sonst fallback ("Standard"). */
	public static int alertColor(Option colorOption, int fallback) {
		DEFAULT_COLORS.put(colorOption.key(), fallback & 0xFFFFFF);
		Integer c = chosenColor(colorOption);
		return c != null ? c : fallback;
	}

	/** Farb-Einstellungen (mit Farbwähler statt Namensliste). */
	private static final java.util.Set<String> COLOR_KEYS = new java.util.HashSet<>();
	static {
		// Allgemeine Schriftfarbe der Anzeigen bekommt ebenfalls den Farbwähler
		COLOR_KEYS.add("font_color");
	}
	/** Standardfarbe jeder Farb-Einstellung, sobald die Meldung einmal benutzt wurde (für die Anzeige im Menü). */
	private static final Map<String, Integer> DEFAULT_COLORS = new java.util.concurrent.ConcurrentHashMap<>();

	public static boolean isColor(Option o) {
		return COLOR_KEYS.contains(o.key());
	}

	/** Selbst gewählte Farbe (RGB) oder null bei "Standard". Ältere Einstellungen (Farbname) werden weiter beachtet. */
	private static Integer chosenColor(Option o) {
		if (SlayerConfig.hasNumber(o.key() + "_rgb")) return (int) SlayerConfig.getNumber(o.key() + "_rgb", 0) & 0xFFFFFF;
		int i = SlayerConfig.choice(o);
		// Schriftfarbe: Weiß (Index 0) ist der Standard, die alten Auswahl-Farben gelten weiter
		if (o.key().equals("font_color")) return i <= 0 ? null : FONT_COLOR_VALUES[Math.min(FONT_COLOR_VALUES.length - 1, i)] & 0xFFFFFF;
		return i <= 0 || i >= ALERT_COLOR_VALUES.length ? null : ALERT_COLOR_VALUES[i];
	}

	/** Farbe, die im Menü angezeigt wird: gewählte oder bekannte Standardfarbe, null = Standard noch unbekannt. */
	public static Integer displayColor(Option o) {
		Integer c = chosenColor(o);
		if (c == null && o.key().equals("font_color")) return FONT_COLOR_VALUES[0] & 0xFFFFFF;
		return c != null ? c : DEFAULT_COLORS.get(o.key());
	}

	public static boolean hasCustomColor(Option o) {
		return chosenColor(o) != null;
	}

	public static void setCustomColor(Option o, int rgb, boolean save) {
		SlayerConfig.setNumber(o.key() + "_rgb", rgb & 0xFFFFFF);
		if (save) SlayerConfig.save();
	}

	public static void resetColor(Option o) {
		SlayerConfig.removeNumber(o.key() + "_rgb");
		SlayerConfig.setInt(o, 0);
	}

	private static final int[] FONT_COLOR_VALUES = {0xFFF0F3F6, 0xFFC9D1DB, 0xFFFFE15C, 0xFFFFB547, 0xFF86EFAC, 0xFF5EEAD4, 0xFF93C5FD, 0xFFF9A8D4};

	/** Farbe des normalen (weißen) Texts in den Anzeigen, siehe {@link #FONT_COLOR}. */
	public static int textColor() {
		if (SlayerConfig.hasNumber("font_color_rgb")) return 0xFF000000 | ((int) SlayerConfig.getNumber("font_color_rgb", 0) & 0xFFFFFF);
		int i = SlayerConfig.choice(FONT_COLOR);
		return FONT_COLOR_VALUES[Math.max(0, Math.min(FONT_COLOR_VALUES.length - 1, i))];
	}

	/** Popup einer Boss-Hilfe einzeln abschaltbar; die Hilfe selbst (Markierung, Anzeige unterm Fadenkreuz) bleibt an. */
	private static Option popupToggle(Option parent, String key) {
		return new Option(parent, key, true);
	}

	private static Option colorChoice(Option parent, String key) {
		COLOR_KEYS.add(key);
		return Option.select(parent, key, 0, 10);
	}

	// ------------------------------------------------------------------ Allgemein

	public static final Option FONT_COLOR = Option.select("font_color", "Allgemein", "Darstellung", null, 0, 8);

	public static final Option LANGUAGE = Option.select("language", "Allgemein", "Sprache", null, 0, 3);

	// Profit-Tracker (nach SkyHanni, gleiche Standardwerte)
	public static final Option PROFIT_ENABLED = new Option("profit_enabled", "Profit", "Profit Tracker", true);
	public static final Option PROFIT_AFK_TIMEOUT = Option.number(PROFIT_ENABLED, "profit_afk_timeout", 60, 15, 900);
	/** 0 = aus, 1 = nur Session, 2 = nur Gesamt, 3 = beide. */
	public static final Option PROFIT_UPTIME = Option.select(PROFIT_ENABLED, "profit_uptime_mode", 1, 4);
	public static final Option PROFIT_PER_HOUR = new Option(PROFIT_ENABLED, "profit_per_hour", true);
	public static final Option PROFIT_RECENT_DROPS = new Option(PROFIT_ENABLED, "profit_recent_drops", true);
	public static final Option PROFIT_EXCLUDE_HIDDEN = new Option(PROFIT_ENABLED, "profit_exclude_hidden", false);
	/** 0 = immer, 1 = nur im Inventar, 2 = nur im Slayer-Gebiet. */
	public static final Option PROFIT_SHOW_WHERE = Option.select(PROFIT_ENABLED, "profit_show_where", 2, 3);
	/** 0 = Motes, 1 = Coins. Nur für den Riftstalker Bloodfiend (Rift). */
	public static final Option PROFIT_VAMP_UNIT = Option.select(PROFIT_ENABLED, "profit_vamp_unit", 0, 2);

	/** Profit-Kategorie des Vampire-Slayers (Rift, Kosten in Motes). */
	public static boolean isVampire(String category) {
		return category != null && category.startsWith("Riftstalker Bloodfiend");
	}

	/** Vampire-Tracker zeigt Werte in Motes. */
	public static boolean vampInMotes(String category) {
		return isVampire(category) && SlayerConfig.choice(PROFIT_VAMP_UNIT) == 0;
	}

	// Bank-Wächter fürs Auto-Slayer
	public static final Option BANK_GUARD = new Option("bank_guard", "Profit", "Bankwächter", true);
	public static final Option BANK_LIMIT_SESSION = Option.number(BANK_GUARD, "bank_limit_session", 50, 0, 10000);
	public static final Option BANK_LIMIT_DAY = Option.number(BANK_GUARD, "bank_limit_day", 200, 0, 10000);
	/** Wie eine Meldung erscheint: 0 = aus, 1 = nur Chat, 2 = nur Popup, 3 = beides. */

	public static boolean showChat(Option o) {
		int m = SlayerConfig.choice(o);
		return o.parentEnabled() && (m == 1 || m == 3);
	}

	public static boolean showPopup(Option o) {
		int m = SlayerConfig.choice(o);
		return o.parentEnabled() && (m == 2 || m == 3);
	}

	public static final Option BANK_ALERT_LIMIT = Option.select(BANK_GUARD, "bank_alert_limit", 3, 4);
	public static final Option BANK_ALERT_80 = Option.select(BANK_GUARD, "bank_alert_80", 3, 4);
	public static final Option BANK_WARN_SOUND = new Option(BANK_GUARD, "bank_warn_sound", true);
	public static final Option BANK_TRACKER_LINE = new Option(BANK_GUARD, "bank_tracker_line", true);

	// Carries
	public static final Option CARRY_HUD = new Option("carry_hud", "Carrys", "Carry HUD", true);
	public static final Option CARRY_HUD_PAID = new Option(CARRY_HUD, "carry_hud_paid", true);
	public static final Option CARRY_HUD_KILLS = new Option(CARRY_HUD, "carry_hud_kills", true);
	public static final Option CARRY_HUD_LAST_BOSS = new Option(CARRY_HUD, "carry_hud_last_boss", true);
	public static final Option CARRY_HUD_REMAINING = new Option(CARRY_HUD, "carry_hud_remaining", true);
	public static final Option CARRY_DONE_ALERT = new Option("carry_done_alert", "Carrys", "Warnungen", true);
	public static final Option CARRY_PAY_WARNING = new Option("carry_pay_warning", "Carrys", "Warnungen", true);
	public static final Option CARRY_PAYMENT_ALERT = Option.select("carry_payment_alert", "Carrys", "Warnungen", null, 1, 4);
	public static final Option CARRY_WRONG_TIER = new Option("carry_wrong_tier", "Carrys", "Warnungen", true);

	// Boss-Hilfen – alle Bosse
	private static final String BH = "Bosshilfen";
	public static final Option BH_HITBOX = new Option("bh_hitbox", BH, "Alle Bosse", true);
	public static final Option BH_HIGHLIGHT = new Option("bh_highlight", BH, "Alle Bosse", true);
	public static final Option BH_MINIBOSS = new Option("bh_miniboss", BH, "Alle Bosse", true);
	public static final Option BH_MARK_STYLE = Option.select("bh_mark_style", BH, "Alle Bosse", null, 0, 3);
	public static final Option BH_PHASE_HUD = new Option("bh_phase_hud", "HUD", "Bosshilfe", true);
	public static final Option BH_PARTY = new Option("bh_party", BH, "Alle Bosse", true);
	public static final Option BH_SOUND = new Option("bh_sound", BH, "Alle Bosse", true);

	// Boss-Hilfen – Voidgloom Seraph
	public static final Option EMAN_BEACON = new Option("eman_beacon", BH, "Voidgloom Seraph", true);
	public static final Option EMAN_LASER = new Option("eman_laser", BH, "Voidgloom Seraph", true);
	public static final Option EMAN_HITS = new Option("eman_hits", BH, "Voidgloom Seraph", true);
	public static final Option EMAN_WEAPON = new Option("eman_weapon", BH, "Voidgloom Seraph", true);
	public static final Option EMAN_HEADS = new Option("eman_heads", BH, "Voidgloom Seraph", true);

	// Boss-Hilfen – Inferno Demonlord
	public static final Option BLAZE_DAGGER = new Option("blaze_dagger", BH, "Inferno Demonlord", true);
	public static final Option BLAZE_PILLAR = new Option("blaze_pillar", BH, "Inferno Demonlord", true);
	public static final Option BLAZE_DEMONS = new Option("blaze_demons", BH, "Inferno Demonlord", true);

	// Boss-Hilfen – Revenant Horror
	public static final Option REV_THERMO = new Option("rev_thermo", BH, "Revenant Horror", true);
	public static final Option REV_TNT = new Option("rev_tnt", BH, "Revenant Horror", true);
	public static final Option REV_ENRAGE = new Option("rev_enrage", BH, "Revenant Horror", true);
	public static final Option REV_ENRAGE_WARN = new Option(REV_ENRAGE, "rev_enrage_warn", true);

	// Boss-Hilfen – Sven Packmaster
	public static final Option SVEN_PUPS = new Option("sven_pups", BH, "Sven Packmaster", true);
	public static final Option SVEN_POSSESSED = new Option("sven_possessed", BH, "Sven Packmaster", true);
	public static final Option SVEN_TRACER = new Option(SVEN_POSSESSED, "sven_tracer", true);
	public static final Option SVEN_HIDE_OTHERS = Option.select(SVEN_POSSESSED, "sven_hide_others", 0, 3);

	// Boss-Hilfen – Tarantula Broodfather
	public static final Option TARA_SPIDERS = new Option("tara_spiders", BH, "Tarantula Broodfather", true);
	public static final Option TARA_EGGS = new Option("tara_eggs", BH, "Tarantula Broodfather", true);

	// Boss-Hilfen – Riftstalker Bloodfiend
	// Beta: im Spiel noch nicht getestet (Stand Dez. 2026), Rückmeldungen von Spielern erwünscht
	private static final String VAMP_GROUP = "Riftstalker Bloodfiend (Beta)";
	public static final Option VAMP_TWINCLAWS = new Option("vamp_twinclaws", BH, VAMP_GROUP, true);
	public static final Option VAMP_STAKE = new Option("vamp_stake", BH, VAMP_GROUP, true);
	public static final Option VAMP_ICHOR = new Option("vamp_ichor", BH, VAMP_GROUP, true);
	public static final Option VAMP_ICHOR_LINE = new Option(VAMP_ICHOR, "vamp_ichor_line", true);
	public static final Option VAMP_SPRING = new Option("vamp_spring", BH, VAMP_GROUP, true);
	public static final Option VAMP_SPRING_LINE = new Option(VAMP_SPRING, "vamp_spring_line", true);
	public static final Option VAMP_STONEWRATH = new Option("vamp_stonewrath", BH, VAMP_GROUP, true);
	public static final Option VAMP_STONEWRATH_LINE = new Option(VAMP_STONEWRATH, "vamp_stonewrath_line", true);
	public static final Option VAMP_HEAL = new Option("vamp_heal", BH, VAMP_GROUP, true);
	public static final Option VAMP_HEAL_HEARTS = Option.number(VAMP_HEAL, "vamp_heal_hearts", 3, 1, 20);

	// Verkaufs-Assistent
	public static final Option SELL_TOOLTIP = new Option("sell_tooltip", "Profit", "Verkaufsassistent", true);
	public static final Option SELL_TOOLTIP_RNG = new Option("sell_tooltip_rng", "Profit", "Verkaufsassistent", true);
	public static final Option SELL_PRICE_WARNING = new Option("sell_price_warning", "Profit", "Verkaufsassistent", true);
	/** Zeitraum der Preiswarnung, siehe {@link #priceWarningHours()}. */
	public static final Option SELL_PRICE_WINDOW = Option.select(SELL_PRICE_WARNING, "sell_price_window", 3, 6);
	private static final int[] PRICE_WINDOW_HOURS = {1, 2, 3, 4, 8, 24};

	public static int priceWarningHours() {
		return PRICE_WINDOW_HOURS[Math.max(0, Math.min(PRICE_WINDOW_HOURS.length - 1, SlayerConfig.choice(SELL_PRICE_WINDOW)))];
	}

	// Seltene Drops
	public static final Option RARE_DROP_EFFECTS = new Option("rare_drop_effects", "Allgemein", "Seltene Drops", true);
	public static final Option RARE_DROP_STYLE = Option.select(RARE_DROP_EFFECTS, "rare_drop_style", 1, 5);
	public static final Option RARE_DROP_CHAT = new Option(RARE_DROP_EFFECTS, "rare_drop_chat", true);
	public static final Option RARE_DROP_SOUND = new Option(RARE_DROP_EFFECTS, "rare_drop_sound", true);

	// Gebiete: wo der Profit-Tracker zählt, nach Slayer sortiert
	private static final String AREAS = "Gebiete";
	/** Gebietsname (wie in der Seitenleiste) → Einstellung. */
	private static final Map<String, Option> AREA_OPTIONS = new java.util.LinkedHashMap<>();
	public static final List<Option> AREA_LIST = new java.util.ArrayList<>();

	private static Option area(String key, String slayer, String area, boolean def) {
		Option o = new Option(key, "Profit", AREAS + ": " + slayer, def);
		AREA_OPTIONS.put(area, o);
		AREA_LIST.add(o);
		return o;
	}

	private static void area(String slayer, String... areas) {
		for (String a : areas) {
			area("area_" + a.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]+", "_"), slayer, a, true);
		}
	}

	static {
		area("Revenant Horror", "Revenant Cave", "Crypts");
	}
	public static final Option PROFIT_REVENANT_GRAVEYARD = area("profit_revenant_graveyard", "Revenant Horror", "Graveyard", true);
	static {
		area("Tarantula Broodfather", "Spider Mound", "Arachne's Burrow", "Arachne's Sanctuary", "Burning Desert");
		area("Sven Packmaster", "Ruins", "Howling Cave", "Soul Cave", "Spirit Cave", "Restless Cave");
		area("Voidgloom Seraph", "Void Sepulture", "Zealot Bruiser Hideout");
	}
	public static final Option PROFIT_VOIDGLOOM_NEST = area("profit_voidgloom_nest", "Voidgloom Seraph", "Dragon's Nest", false);
	static {
		area("Inferno Demonlord", "Stronghold", "The Wasteland", "Smoldering Tomb");
		area("Riftstalker Bloodfiend", "Stillgore Château", "Oubliette");
	}

	/** true, wenn der Tracker in diesem Gebiet zählen soll (Gebiete ohne eigene Einstellung: true). */
	public static boolean areaEnabled(String area) {
		Option o = AREA_OPTIONS.get(area);
		return o == null || SlayerConfig.get(o);
	}

	// Allgemein
	public static final Option PACK_FONT = Option.pair("pack_font", "Allgemein", "Darstellung", null, false);

	// HUD – Slayer-HUD
	public static final Option HUD_AREA_ONLY = new Option("hud_area_only", "HUD", "Allgemein", true);
	public static final Option HUD = new Option("hud_enabled", "HUD", "Slayer HUD", true);
	public static final Option HUD_TITLE = new Option(HUD, "hud_title", true);
	public static final Option HUD_STATUS = new Option(HUD, "hud_status", true);
	public static final Option HUD_PROGRESS = new Option(HUD, "hud_progress", true);
	public static final Option HUD_BAR = new Option(HUD, "hud_bar", true);
	public static final Option HUD_ETA = Option.select(HUD, "hud_eta_mode", 1, 3);
	public static final Option HUD_MAYOR = new Option(HUD, "hud_mayor", true);
	public static final Option HUD_LAST_KILL = new Option(HUD, "hud_last_kill", true);
	public static final Option HUD_BEST_KILL = new Option(HUD, "hud_best_kill", true);
	public static final Option HUD_BACKGROUND = Option.pair("hud_background", "HUD", "Slayer HUD", HUD, true);

	// HUD – Boss-Timer
	public static final Option GOALS_HUD = new Option("goals_hud", "HUD", "Session Ziele", true);
	public static final Option BOSS_TIMER = new Option("boss_timer", "HUD", "Boss Timer", true);
	public static final Option TIMER_QUEST_TIME = new Option(BOSS_TIMER, "timer_quest_time", false);

	// HUD – RNG-Meter
	public static final Option RNG_HUD = new Option("rng_hud", "HUD", "RNG Meter", true);
	public static final Option RNG_VALUE = new Option(RNG_HUD, "rng_value", true);
	public static final Option RNG_TOOLTIP = new Option("rng_tooltip", "HUD", "RNG Meter", true);
	public static final Option RNG_ALERT = Option.select("rng_alert", "HUD", "RNG Meter", null, 1, 4);

	// Kill-Zeiten

	// Statistik – Session-Ziele
	public static final Option GOALS = new Option("goals", "Statistik", "Session Ziele", true);
	public static final Option GOAL_BOSSES = Option.number(GOALS, "goal_bosses", 0, 0, 9999);
	public static final Option GOAL_PROFIT = Option.number(GOALS, "goal_profit", 0, 0, 99999);
	public static final Option GOAL_SCOPE = Option.select(GOALS, "goal_scope", 0, 7);
	public static final Option GOAL_TIER = Option.select(GOALS, "goal_tier", 0, 6);
	public static final Option GOAL_LEVEL_SLAYER = Option.select(GOALS, "goal_level_slayer", 0, 6);
	public static final Option GOAL_LEVEL = Option.number(GOALS, "goal_level", 0, 0, 9);
	public static final Option GOAL_SUMMARY = new Option(GOALS, "goal_summary", true);
	public static final Option KILL_STATS = new Option("kill_stats", "Statistik", "Killzeiten", true);
	/** 0 = aus, 1 = Bestzeit, 2 = Durchschnitt, 3 = beides. */
	public static final Option KILL_CHAT_COMPARE = Option.select(KILL_STATS, "kill_chat_compare_mode", 3, 4);
	public static final Option KILL_PB_CHAT = Option.toggle("kill_pb_chat", "Statistik", "Neue Bestzeit", KILL_STATS, true);
	public static final Option KILL_PB_TITLE = Option.toggle("kill_pb_title", "Statistik", "Neue Bestzeit", KILL_STATS, true);
	public static final Option LUCK_ENABLED = new Option("luck_enabled", "Statistik", "Glücksmeter", true);
	public static final Option KILL_PB_SOUND = Option.toggle("kill_pb_sound", "Statistik", "Neue Bestzeit", KILL_STATS, true);

	// Statistik – Zeitanalyse
	public static final Option TA_ENABLED = new Option("ta_enabled", "Statistik", "Zeitanalyse", true);
	public static final Option TA_CHAT = new Option(TA_ENABLED, "ta_chat", true);
	public static final Option TA_CHAT_PHASES = new Option(TA_CHAT, "ta_chat_phases", true);
	public static final Option TA_CHAT_IDLE = new Option(TA_CHAT, "ta_chat_idle", true);
	public static final Option TA_CHAT_DPS = new Option(TA_CHAT, "ta_chat_dps", false);
	public static final Option TA_CHAT_COMPARE = new Option(TA_CHAT, "ta_chat_compare", true);

	// Meldungen – Chat
	public static final Option CHAT_QUEST_START = new Option("chat_quest_start", "Meldungen", "Chat", true);
	public static final Option CHAT_SPAWN_SOON = new Option("chat_spawn_soon", "Meldungen", "Chat", true);
	public static final Option CHAT_SPAWN = new Option("chat_spawn", "Meldungen", "Chat", true);
	public static final Option CHAT_KILL = new Option("chat_kill", "Meldungen", "Chat", true);
	public static final Option CHAT_COCOON = new Option("chat_cocoon", "Meldungen", "Chat", true);

	// Meldungen – Bildschirm
	/** Anzeigedauer der Popups in Sekunden, Index → {@link #alertSeconds()}. */
	private static final double[] ALERT_SECONDS = {1, 1.5, 2, 2.5, 3, 4};
	public static final Option ALERT_DURATION = Option.select("alert_duration", "Meldungen", "Bildschirm", null, 2, 6);

	public static final Option ALERT_SIZE = Option.select("alert_size", "Meldungen", "Bildschirm", null, 3, 8);
	private static final double[] ALERT_SCALES = {0.5, 0.6, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0};

	/** Größe der Bildschirm-Meldungen (1.0 = normal). */
	public static double alertScale() {
		return ALERT_SCALES[Math.max(0, Math.min(ALERT_SCALES.length - 1, SlayerConfig.choice(ALERT_SIZE)))];
	}

	/** Nächstliegende Stufe wählen (Mausrad im Overlay-Editor). */
	public static void setAlertScale(double scale) {
		int cur = SlayerConfig.choice(ALERT_SIZE);
		int best = cur;
		if (scale > ALERT_SCALES[cur] + 1e-6) best = Math.min(ALERT_SCALES.length - 1, cur + 1);
		else if (scale < ALERT_SCALES[cur] - 1e-6) best = Math.max(0, cur - 1);
		if (scale == 1.0) best = 3;
		SlayerConfig.setInt(ALERT_SIZE, best);
	}

	public static double alertSeconds() {
		int i = SlayerConfig.choice(ALERT_DURATION);
		return ALERT_SECONDS[Math.max(0, Math.min(ALERT_SECONDS.length - 1, i))];
	}

	public static final Option TITLE_SPAWN_SOON = new Option("title_spawn_soon", "Meldungen", "Bildschirm", true);
	public static final Option TITLE_SPAWN_SOON_COLOR = colorChoice(TITLE_SPAWN_SOON, "title_spawn_soon_color");
	public static final Option TITLE_SPAWN = new Option("title_spawn", "Meldungen", "Bildschirm", true);
	public static final Option TITLE_SPAWN_COLOR = colorChoice(TITLE_SPAWN, "title_spawn_color");
	public static final Option TITLE_KILL = new Option("title_kill", "Meldungen", "Bildschirm", true);
	public static final Option TITLE_KILL_COLOR = colorChoice(TITLE_KILL, "title_kill_color");
	public static final Option TITLE_COCOON = new Option("title_cocoon", "Meldungen", "Bildschirm", true);
	public static final Option TITLE_COCOON_COLOR = colorChoice(TITLE_COCOON, "title_cocoon_color");
	public static final Option TITLE_GOAL = Option.select("goal_alert", "Statistik", "Session Ziele", GOALS, 3, 4);
	public static final Option TITLE_GOAL_COLOR = colorChoice(TITLE_GOAL, "title_goal_color");

	// Meldungen – Buffs
	public static final Option BUFF_ALERT = new Option("buff_alert", "Meldungen", "Buffs", true);
	public static final Option BUFF_GOD = new Option(BUFF_ALERT, "buff_god", true);
	public static final Option BUFF_COOKIE = new Option(BUFF_ALERT, "buff_cookie", true);
	public static final Option BUFF_WISP = new Option(BUFF_ALERT, "buff_wisp", true);
	public static final Option BUFF_GUMMY = new Option(BUFF_ALERT, "buff_gummy", true);
	public static final Option BUFF_WARN_MINUTES = Option.number(BUFF_ALERT, "buff_warn_minutes", 10, 1, 120);
	public static final Option BUFF_ONLY_SLAYER = new Option(BUFF_ALERT, "buff_only_slayer", true);
	public static final Option BUFF_COLOR = colorChoice(BUFF_ALERT, "buff_color");

	// Meldungen – Mayor
	public static final Option GEAR_WARN = new Option("gear_warn", "Meldungen", "Gear Helfer", true);
	public static final Option GEAR_HUD = new Option("gear_hud", "Meldungen", "Gear Helfer", true);
	public static final Option GEAR_PET_WARN = new Option("gear_pet_warn", "Meldungen", "Gear Helfer", true);
	public static final Option GEAR_HUD_WHEN = Option.select(GEAR_HUD, "gear_hud_when", 0, 2);

	public static final Option MAYOR_ALERT = new Option("mayor_alert", "Meldungen", "Mayor", true);

	// Meldungen – Cocoon: welche Cocoons gemeldet werden (Chat, Bildschirm und Sound)
	public static final Option COCOON_BOSSES = new Option("cocoon_bosses", "Meldungen", "Cocoon", true);
	public static final Option COCOON_MINIBOSSES = new Option("cocoon_minibosses", "Meldungen", "Cocoon", true);
	public static final Option COCOON_MOBS = new Option("cocoon_mobs", "Meldungen", "Cocoon", true);

	// Sounds
	public static final Option SOUND_SPAWN_SOON = new Option("sound_spawn_soon", "Sounds", "Boss", false);
	public static final Option SOUND_SPAWN = new Option("sound_spawn", "Sounds", "Boss", true);
	public static final Option SOUND_KILL = new Option("sound_kill", "Sounds", "Boss", true);
	public static final Option SOUND_COCOON = new Option("sound_cocoon", "Sounds", "Cocoon", true);
	public static final Option SOUND_BUFF = new Option("sound_buff", "Sounds", "Buffs", true);
	public static final Option SOUND_GOAL = new Option("sound_goal", "Sounds", "Session Ziele", true);

	// Sounds – Geräusche der Bosse und Mini-Bosse stummschalten
	/** Mob-Schlüssel (SlayerMobs.Mob.key) → Einstellung "stummschalten". */
	private static final Map<String, Option> MUTE_OPTIONS = new java.util.LinkedHashMap<>();
	public static final List<Option> MUTE_LIST = new java.util.ArrayList<>();

	static {
		for (io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerMobs.Mob m
				: io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerMobs.BOSSES) {
			addMute(m, "Bossgeräusche");
		}
		for (io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerMobs.Mob m
				: io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerMobs.MINIBOSSES) {
			addMute(m, "Miniboss Geräusche");
		}
	}

	/** Texte: Sprachdateien, Schlüssel hypixelslayer.option.mute_<mob>.name/.desc. */
	private static void addMute(io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerMobs.Mob m, String section) {
		Option o = new Option("mute_" + m.key(), "Sounds", section, false);
		MUTE_OPTIONS.put(m.key(), o);
		MUTE_LIST.add(o);
	}

	/** true, wenn die Geräusche dieses Bosses/Mini-Bosses stumm sein sollen. */
	public static boolean muted(io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerMobs.Mob m) {
		Option o = MUTE_OPTIONS.get(m.key());
		return o != null && SlayerConfig.get(o);
	}

	/** true, wenn überhaupt ein Boss oder Mini-Boss stummgeschaltet ist (sonst muss nichts gesucht werden). */
	public static boolean anyMuted() {
		for (Option o : MUTE_LIST) if (SlayerConfig.get(o)) return true;
		return false;
	}

	// Debug
	public static final Option DEBUG = new Option("debug_messages", "Debug", "Entwicklung", false);

	// Boss-Hilfen: Popup jeder Hilfe einzeln abschaltbar (die Hilfe selbst bleibt an)
	public static final Option EMAN_BEACON_POPUP = popupToggle(EMAN_BEACON, "eman_beacon_popup");
	public static final Option EMAN_LASER_POPUP = popupToggle(EMAN_LASER, "eman_laser_popup");
	public static final Option EMAN_WEAPON_POPUP = popupToggle(EMAN_WEAPON, "eman_weapon_popup");
	public static final Option EMAN_HEADS_POPUP = popupToggle(EMAN_HEADS, "eman_heads_popup");
	public static final Option BLAZE_DAGGER_POPUP = popupToggle(BLAZE_DAGGER, "blaze_dagger_popup");
	public static final Option BLAZE_PILLAR_POPUP = popupToggle(BLAZE_PILLAR, "blaze_pillar_popup");
	public static final Option BLAZE_DEMONS_POPUP = popupToggle(BLAZE_DEMONS, "blaze_demons_popup");
	public static final Option REV_THERMO_POPUP = popupToggle(REV_THERMO, "rev_thermo_popup");
	public static final Option REV_TNT_POPUP = popupToggle(REV_TNT, "rev_tnt_popup");
	public static final Option REV_ENRAGE_POPUP = popupToggle(REV_ENRAGE, "rev_enrage_popup");
	public static final Option REV_ENRAGE_WARN_POPUP = popupToggle(REV_ENRAGE_WARN, "rev_enrage_warn_popup");
	public static final Option SVEN_PUPS_POPUP = popupToggle(SVEN_PUPS, "sven_pups_popup");
	public static final Option SVEN_POSSESSED_POPUP = popupToggle(SVEN_POSSESSED, "sven_possessed_popup");
	public static final Option TARA_EGGS_POPUP = popupToggle(TARA_EGGS, "tara_eggs_popup");
	public static final Option VAMP_TWINCLAWS_POPUP = popupToggle(VAMP_TWINCLAWS, "vamp_twinclaws_popup");
	public static final Option VAMP_STAKE_POPUP = popupToggle(VAMP_STAKE, "vamp_stake_popup");
	public static final Option VAMP_ICHOR_POPUP = popupToggle(VAMP_ICHOR, "vamp_ichor_popup");

	// Schriftfarben aller übrigen Popup-Meldungen ("Standard" = bisherige Farbe der jeweiligen Meldung)
	public static final Option RNG_ALERT_COLOR = colorChoice(RNG_ALERT, "rng_alert_color");
	public static final Option BANK_ALERT_LIMIT_COLOR = colorChoice(BANK_ALERT_LIMIT, "bank_alert_limit_color");
	public static final Option BANK_ALERT_80_COLOR = colorChoice(BANK_ALERT_80, "bank_alert_80_color");
	public static final Option KILL_PB_TITLE_COLOR = colorChoice(KILL_PB_TITLE, "kill_pb_title_color");
	public static final Option CARRY_DONE_COLOR = colorChoice(CARRY_DONE_ALERT, "carry_done_color");
	public static final Option CARRY_PAYMENT_COLOR = colorChoice(CARRY_PAYMENT_ALERT, "carry_payment_color");
	public static final Option CARRY_WRONG_TIER_COLOR = colorChoice(CARRY_WRONG_TIER, "carry_wrong_tier_color");
	public static final Option MAYOR_COLOR = colorChoice(MAYOR_ALERT, "mayor_color");
	public static final Option GEAR_WARN_POPUP = popupToggle(GEAR_WARN, "gear_warn_popup");
	public static final Option GEAR_WARN_COLOR = colorChoice(GEAR_WARN_POPUP, "gear_warn_color");
	public static final Option GEAR_PET_WARN_POPUP = popupToggle(GEAR_PET_WARN, "gear_pet_warn_popup");
	public static final Option GEAR_PET_WARN_COLOR = colorChoice(GEAR_PET_WARN_POPUP, "gear_pet_warn_color");
	public static final Option EMAN_BEACON_COLOR = colorChoice(EMAN_BEACON_POPUP, "eman_beacon_color");
	public static final Option EMAN_LASER_COLOR = colorChoice(EMAN_LASER_POPUP, "eman_laser_color");
	public static final Option EMAN_WEAPON_COLOR = colorChoice(EMAN_WEAPON_POPUP, "eman_weapon_color");
	public static final Option EMAN_HEADS_COLOR = colorChoice(EMAN_HEADS_POPUP, "eman_heads_color");
	public static final Option BLAZE_DAGGER_COLOR = colorChoice(BLAZE_DAGGER_POPUP, "blaze_dagger_color");
	public static final Option BLAZE_PILLAR_COLOR = colorChoice(BLAZE_PILLAR_POPUP, "blaze_pillar_color");
	public static final Option BLAZE_DEMONS_COLOR = colorChoice(BLAZE_DEMONS_POPUP, "blaze_demons_color");
	public static final Option REV_THERMO_COLOR = colorChoice(REV_THERMO_POPUP, "rev_thermo_color");
	public static final Option REV_TNT_COLOR = colorChoice(REV_TNT_POPUP, "rev_tnt_color");
	public static final Option REV_ENRAGE_COLOR = colorChoice(REV_ENRAGE_POPUP, "rev_enrage_color");
	public static final Option REV_ENRAGE_WARN_COLOR = colorChoice(REV_ENRAGE_WARN_POPUP, "rev_enrage_warn_color");
	public static final Option SVEN_PUPS_COLOR = colorChoice(SVEN_PUPS_POPUP, "sven_pups_color");
	public static final Option SVEN_POSSESSED_COLOR = colorChoice(SVEN_POSSESSED_POPUP, "sven_possessed_color");
	public static final Option TARA_EGGS_COLOR = colorChoice(TARA_EGGS_POPUP, "tara_eggs_color");
	public static final Option VAMP_TWINCLAWS_COLOR = colorChoice(VAMP_TWINCLAWS_POPUP, "vamp_twinclaws_color");
	public static final Option VAMP_STAKE_COLOR = colorChoice(VAMP_STAKE_POPUP, "vamp_stake_color");
	public static final Option VAMP_ICHOR_COLOR = colorChoice(VAMP_ICHOR_POPUP, "vamp_ichor_color");
	public static final Option VAMP_HEAL_COLOR = colorChoice(VAMP_HEAL, "vamp_heal_color");
	public static final Option VAMP_SPRING_POPUP = popupToggle(VAMP_SPRING, "vamp_spring_popup");
	public static final Option VAMP_SPRING_COLOR = colorChoice(VAMP_SPRING_POPUP, "vamp_spring_color");
	public static final Option VAMP_STONEWRATH_POPUP = popupToggle(VAMP_STONEWRATH, "vamp_stonewrath_popup");
	public static final Option VAMP_STONEWRATH_COLOR = colorChoice(VAMP_STONEWRATH_POPUP, "vamp_stonewrath_color");

	public static final List<Option> ALL = build();

	private static List<Option> build() {
		List<Option> all = new java.util.ArrayList<>(List.of(
				// Allgemein
				PACK_FONT, FONT_COLOR,
				LANGUAGE,
				RARE_DROP_EFFECTS, RARE_DROP_STYLE, RARE_DROP_CHAT, RARE_DROP_SOUND,
				// HUD
				HUD_AREA_ONLY, HUD, HUD_TITLE, HUD_STATUS, HUD_PROGRESS, HUD_BAR, HUD_ETA, HUD_MAYOR, HUD_LAST_KILL, HUD_BEST_KILL, HUD_BACKGROUND,
				GOALS_HUD,
				BOSS_TIMER, TIMER_QUEST_TIME,
				RNG_HUD, RNG_VALUE, RNG_TOOLTIP, RNG_ALERT, RNG_ALERT_COLOR,
				BH_PHASE_HUD,

				// Profit
				PROFIT_ENABLED, PROFIT_AFK_TIMEOUT, PROFIT_UPTIME, PROFIT_PER_HOUR, PROFIT_RECENT_DROPS,
				PROFIT_EXCLUDE_HIDDEN, PROFIT_SHOW_WHERE, PROFIT_VAMP_UNIT,
				SELL_TOOLTIP, SELL_TOOLTIP_RNG, SELL_PRICE_WARNING, SELL_PRICE_WINDOW,
				BANK_GUARD, BANK_LIMIT_SESSION, BANK_LIMIT_DAY, BANK_ALERT_LIMIT, BANK_ALERT_LIMIT_COLOR, BANK_ALERT_80, BANK_ALERT_80_COLOR, BANK_WARN_SOUND, BANK_TRACKER_LINE));
		all.addAll(AREA_LIST);
		all.addAll(List.of(
				// Statistik
				GOALS, GOAL_BOSSES, GOAL_PROFIT, GOAL_SCOPE, GOAL_TIER, GOAL_LEVEL_SLAYER, GOAL_LEVEL, TITLE_GOAL, TITLE_GOAL_COLOR, GOAL_SUMMARY,
				KILL_STATS, KILL_CHAT_COMPARE, KILL_PB_CHAT, KILL_PB_TITLE, KILL_PB_TITLE_COLOR, KILL_PB_SOUND,
				TA_ENABLED, TA_CHAT, TA_CHAT_PHASES, TA_CHAT_IDLE, TA_CHAT_DPS, TA_CHAT_COMPARE, LUCK_ENABLED,
				// Carrys
				CARRY_HUD, CARRY_HUD_PAID, CARRY_HUD_KILLS, CARRY_HUD_LAST_BOSS, CARRY_HUD_REMAINING,
				CARRY_DONE_ALERT, CARRY_DONE_COLOR, CARRY_PAY_WARNING, CARRY_PAYMENT_ALERT, CARRY_PAYMENT_COLOR, CARRY_WRONG_TIER, CARRY_WRONG_TIER_COLOR,
				// Boss-Hilfen
				BH_HITBOX, BH_HIGHLIGHT, BH_MINIBOSS, BH_MARK_STYLE, BH_PARTY, BH_SOUND,
				EMAN_BEACON, EMAN_BEACON_POPUP, EMAN_BEACON_COLOR, EMAN_LASER, EMAN_LASER_POPUP, EMAN_LASER_COLOR, EMAN_HITS, EMAN_WEAPON, EMAN_WEAPON_POPUP, EMAN_WEAPON_COLOR, EMAN_HEADS, EMAN_HEADS_POPUP, EMAN_HEADS_COLOR,
				BLAZE_DAGGER, BLAZE_DAGGER_POPUP, BLAZE_DAGGER_COLOR, BLAZE_PILLAR, BLAZE_PILLAR_POPUP, BLAZE_PILLAR_COLOR, BLAZE_DEMONS, BLAZE_DEMONS_POPUP, BLAZE_DEMONS_COLOR,
				REV_THERMO, REV_THERMO_POPUP, REV_THERMO_COLOR, REV_TNT, REV_TNT_POPUP, REV_TNT_COLOR, REV_ENRAGE, REV_ENRAGE_POPUP, REV_ENRAGE_COLOR, REV_ENRAGE_WARN, REV_ENRAGE_WARN_POPUP, REV_ENRAGE_WARN_COLOR,
				SVEN_PUPS, SVEN_PUPS_POPUP, SVEN_PUPS_COLOR, SVEN_POSSESSED, SVEN_POSSESSED_POPUP, SVEN_POSSESSED_COLOR, SVEN_TRACER, SVEN_HIDE_OTHERS,
				TARA_SPIDERS, TARA_EGGS, TARA_EGGS_POPUP, TARA_EGGS_COLOR,
				VAMP_TWINCLAWS, VAMP_TWINCLAWS_POPUP, VAMP_TWINCLAWS_COLOR, VAMP_STAKE, VAMP_STAKE_POPUP, VAMP_STAKE_COLOR, VAMP_ICHOR, VAMP_ICHOR_POPUP, VAMP_ICHOR_COLOR, VAMP_ICHOR_LINE,
				VAMP_SPRING, VAMP_SPRING_POPUP, VAMP_SPRING_COLOR, VAMP_SPRING_LINE,
				VAMP_STONEWRATH, VAMP_STONEWRATH_POPUP, VAMP_STONEWRATH_COLOR, VAMP_STONEWRATH_LINE,
				VAMP_HEAL, VAMP_HEAL_HEARTS, VAMP_HEAL_COLOR,
				// Meldungen
				CHAT_QUEST_START, CHAT_SPAWN_SOON, CHAT_SPAWN, CHAT_KILL, CHAT_COCOON,
				ALERT_DURATION, ALERT_SIZE, TITLE_SPAWN_SOON, TITLE_SPAWN_SOON_COLOR, TITLE_SPAWN, TITLE_SPAWN_COLOR, TITLE_KILL, TITLE_KILL_COLOR,
				TITLE_COCOON, TITLE_COCOON_COLOR,
				COCOON_BOSSES, COCOON_MINIBOSSES, COCOON_MOBS,
				BUFF_ALERT, BUFF_GOD, BUFF_COOKIE, BUFF_WISP, BUFF_GUMMY, BUFF_WARN_MINUTES, BUFF_ONLY_SLAYER, BUFF_COLOR,
				GEAR_WARN, GEAR_WARN_POPUP, GEAR_WARN_COLOR, GEAR_PET_WARN, GEAR_PET_WARN_POPUP, GEAR_PET_WARN_COLOR, GEAR_HUD, GEAR_HUD_WHEN,
				MAYOR_ALERT, MAYOR_COLOR,
				// Sounds
				SOUND_SPAWN_SOON, SOUND_SPAWN, SOUND_KILL, SOUND_COCOON, SOUND_BUFF, SOUND_GOAL));
		all.addAll(MUTE_LIST);
		all.add(DEBUG);
		return List.copyOf(all);
	}

	/** Alte Einstellungen (bis 1.0.0) in die neuen Auswahl-Einstellungen übernehmen. */
	static void migrate(Map<String, Boolean> values, Map<String, Double> numbers) {
		// 1.0.2: Item-Animation (an/aus, Totem-Effekt) → Auswahl der Animation; aus bleibt aus
		if (!numbers.containsKey(RARE_DROP_STYLE.key()) && Boolean.FALSE.equals(values.get("rare_drop_animation"))) {
			numbers.put(RARE_DROP_STYLE.key(), 0.0);
		}
		if (!numbers.containsKey(PROFIT_UPTIME.key()) && values.containsKey("profit_show_uptime")) {
			boolean show = values.get("profit_show_uptime");
			boolean onlySession = values.getOrDefault("profit_only_session_uptime", true);
			numbers.put(PROFIT_UPTIME.key(), (double) (!show ? 0 : onlySession ? 1 : 3));
		}
		if (!numbers.containsKey(PROFIT_SHOW_WHERE.key()) && values.containsKey("profit_hide_outside_inventory")) {
			numbers.put(PROFIT_SHOW_WHERE.key(), values.get("profit_hide_outside_inventory") ? 1.0 : 2.0);
		}
		if (!numbers.containsKey(KILL_CHAT_COMPARE.key()) && values.containsKey("kill_chat_compare")) {
			numbers.put(KILL_CHAT_COMPARE.key(), values.get("kill_chat_compare") ? 3.0 : 0.0);
		}
		// 1.0.1: Bank- und Ziel-Meldungen von "Popup an/aus" (Chat kam immer) auf Aus / Nur Chat / Nur Popup / Beides
		if (values.containsKey("bank_warn_title")) {
			double mode = values.get("bank_warn_title") ? 3.0 : 1.0;
			numbers.putIfAbsent(BANK_ALERT_LIMIT.key(), mode);
			numbers.putIfAbsent(BANK_ALERT_80.key(), mode);
		}
		if (values.containsKey("title_goal")) numbers.putIfAbsent(TITLE_GOAL.key(), values.get("title_goal") ? 3.0 : 1.0);
	}
}
