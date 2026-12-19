package io.github.virtualplaygroundv1.hypixelslayer.client.config;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig.Option;

import java.util.List;
import java.util.Map;

/** Alle Einstellungen der Mod. Reihenfolge = Reihenfolge im Menü. Texte auf Deutsch mit englischer Übersetzung. */
public final class SlayerOptions {
	private SlayerOptions() {}

	public static final List<String> CATEGORIES = List.of("Allgemein", "HUD", "Profit", "Statistik", "Carrys", "Bosshilfen", "Meldungen", "Sounds", "Debug");

	/** Englische Namen für Kategorien und Abschnitte (Schlüssel = deutscher Name). */
	private static final Map<String, String> EN = Map.ofEntries(
			Map.entry("Allgemein", "General"),
			Map.entry("Carrys", "Carries"),
			Map.entry("Sprache", "Language"),
			Map.entry("Bosshilfe", "Boss Helper"),
			Map.entry("Carry HUD", "Carry HUD"),
			Map.entry("Bossgeräusche", "Boss Sounds"),
			Map.entry("Miniboss Geräusche", "Miniboss Sounds"),
			Map.entry("Meldungen", "Alerts"),
			Map.entry("Darstellung", "Appearance"),
			Map.entry("Gebiete", "Areas"),
			Map.entry("Seltene Drops", "Rare Drops"),
			Map.entry("Bankwächter", "Bank Guard"),
			Map.entry("Verkaufsassistent", "Sell Assistant"),
			Map.entry("Anzeige", "Display"),
			Map.entry("Warnungen", "Warnings"),
			Map.entry("Bildschirm", "Screen"),
			Map.entry("RNG Meter", "RNG Meter"),
			Map.entry("Killzeiten", "Kill Times"),
			Map.entry("Statistik", "Statistics"),
			Map.entry("Neue Bestzeit", "New Personal Best"),
			Map.entry("Zeitanalyse", "Time Analysis"),
			Map.entry("Glücksmeter", "Luck Meter"),
			Map.entry("Level Prognose", "Level Forecast"),
			Map.entry("Entwicklung", "Development"),
			Map.entry("Bosshilfen", "Boss Helpers"),
			Map.entry("Session Ziele", "Session Goals"),
			Map.entry("Gear Helfer", "Gear Helper"),
			Map.entry("Alle Bosse", "All Bosses"));

	/** Kategorie- oder Abschnittsname in der Spielsprache. */
	public static String label(String german) {
		if (Lang.german()) return german;
		if (german.startsWith(AREAS + ": ")) return "Areas: " + german.substring(AREAS.length() + 2);
		return EN.getOrDefault(german, german);
	}


	// ------------------------------------------------------------------ Farben

	/** Auswahl-Farben für Bildschirm-Meldungen; "Standard" = die bisherige Farbe der Meldung. */
	private static final String[] ALERT_COLORS_DE = {"Standard", "Rot", "Orange", "Gelb", "Grün", "Türkis", "Blau", "Violett", "Pink", "Weiß"};
	private static final String[] ALERT_COLORS_EN = {"Default", "Red", "Orange", "Yellow", "Green", "Turquoise", "Blue", "Purple", "Pink", "White"};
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
		return new Option(parent, key, "Bildschirmmeldung",
				"Große Meldung in der Bildschirmmitte. Aus: nur die Hilfe selbst (Markierung, Anzeige unter dem Fadenkreuz), ohne Popup.", true)
				.en("Screen Alert", "Big alert in the middle of the screen. Off: only the helper itself (marking, text below the crosshair), no popup.");
	}

	private static Option colorChoice(Option parent, String key) {
		COLOR_KEYS.add(key);
		return Option.select(parent, key, "Schriftfarbe", "Farbe der großen Schrift dieser Meldung. Klick auf das Farbfeld öffnet den Farbwähler.", 0, ALERT_COLORS_DE)
				.en("Text Color", "Color of the big text of this alert. Click the color field to open the color picker.")
				.choicesEn(ALERT_COLORS_EN);
	}

	// ------------------------------------------------------------------ Allgemein

	public static final Option FONT_COLOR = Option.select("font_color", "Allgemein", "Darstellung", null, "Schriftfarbe",
					"Farbe der normalen weißen Schrift in den Anzeigen (Slayer HUD, Boss Timer, RNG Meter, Carry HUD, Profit Tracker, "
							+ "Phasenanzeige). Farbige Werte und Meldungen behalten ihre eigene Farbe. Klick auf das Farbfeld öffnet den Farbwähler.",
					0, "Weiß", "Hellgrau", "Gelb", "Gold", "Hellgrün", "Türkis", "Hellblau", "Rosa")
			.en("Text Color", "Color of the normal white text in the overlays (slayer HUD, boss timer, RNG meter, carry HUD, profit tracker, "
					+ "phase display). Colored values and alerts keep their own color. Click the color field to open the color picker.")
			.choicesEn("White", "Light gray", "Yellow", "Gold", "Light green", "Turquoise", "Light blue", "Pink");

	public static final Option LANGUAGE = Option.select("language", "Allgemein", "Sprache", null, "Sprache der Mod",
					"Automatisch: wie in Minecraft eingestellt (Deutsch, sonst Englisch). Oder fest Deutsch bzw. Englisch, "
							+ "egal welche Sprache Minecraft hat.",
					0, "Automatisch", "Deutsch", "English")
			.en("Mod Language", "Automatic: same as Minecraft (German, otherwise English). Or always German or English, "
					+ "no matter which language Minecraft uses.")
			.choicesEn("Automatic", "Deutsch", "English");

	// Profit-Tracker (nach SkyHanni, gleiche Standardwerte)
	public static final Option PROFIT_ENABLED = new Option("profit_enabled", "Profit", "Profit Tracker", "Profit Tracker anzeigen",
			"Zählt alle Items, die du beim Slayer aufhebst, merkt sich, was die Quest Starts kosten, und berechnet den Gesamtprofit. "
					+ "Bedienen: Inventar öffnen und mit der Maus über den Tracker.", true)
			.en("Show Profit Tracker", "Counts all items you pick up while doing slayer, keeps track of how much you pay for starting "
					+ "slayer quests and calculates the overall profit. Use it by opening your inventory and hovering the tracker.");
	public static final Option PROFIT_AFK_TIMEOUT = Option.number(PROFIT_ENABLED, "profit_afk_timeout", "AFK Timer",
			"Pausiert den Tracker, wenn er so viele Sekunden lang nicht verändert wurde. Minimum 15, maximal 900 Sekunden.", 60, 15, 900)
			.en("AFK Timeout", "Pause the trackers if it is not modified for this amount of seconds. Minimum 15, maximum 900 seconds is allowed.");
	/** 0 = aus, 1 = nur Session, 2 = nur Gesamt, 3 = beide. */
	public static final Option PROFIT_UPTIME = Option.select(PROFIT_ENABLED, "profit_uptime_mode", "Uptime Anzeige",
					"In welcher Ansicht des Trackers angezeigt wird, wie lange er aktiv war.", 1,
					"Aus", "Nur Session", "Nur Gesamt", "Beide")
			.en("Uptime Display", "In which tracker view to show how long the tracker has been active.")
			.choicesEn("Off", "Session only", "Total only", "Both");
	public static final Option PROFIT_PER_HOUR = new Option(PROFIT_ENABLED, "profit_per_hour", "Profit pro Stunde",
			"Zeigt den Profit pro Stunde an (in denselben Ansichten wie die Uptime).", true)
			.en("Show Profit Per Hour", "Show the profit per hour (in the same views as the uptime).");
	public static final Option PROFIT_RECENT_DROPS = new Option(PROFIT_ENABLED, "profit_recent_drops", "Neue Drops hervorheben",
			"Färbt die Anzahl frisch erhaltener Items 10 Sekunden lang grün.", true)
			.en("Recent Drops", "Highlight the amount in green on recently gained items for 10 seconds.");
	public static final Option PROFIT_EXCLUDE_HIDDEN = new Option(PROFIT_ENABLED, "profit_exclude_hidden", "Ausgeblendete Items nicht mitrechnen",
			"Ausgeblendete Items zählen nicht zum Gesamtprofit. Ausblenden: Inventar öffnen und im Profit Tracker auf das Item klicken "
					+ "(nochmal klicken blendet es wieder ein).", false)
			.en("Exclude Hidden Items", "Hidden items don't count towards the total profit. To hide an item: open your inventory and "
					+ "click the item in the profit tracker (click again to show it).");
	/** 0 = immer, 1 = nur im Inventar, 2 = nur im Slayer-Gebiet. */
	public static final Option PROFIT_SHOW_WHERE = Option.select(PROFIT_ENABLED, "profit_show_where", "Tracker anzeigen",
					"Wann der Profit Tracker auf dem Bildschirm ist. Immer: sobald ein Slayer getrackt wird. Nur im Inventar: nur bei "
							+ "offenem Inventar. Nur im Slayer Gebiet: in den Gebieten, die unten unter \"Gebiete\" eingeschaltet sind.", 2,
					"Immer", "Nur im Inventar", "Nur im Slayer Gebiet")
			.en("Show Tracker", "When the profit tracker is on screen. Always: as soon as a slayer is tracked. Inventory only: only "
					+ "while your inventory is open. Slayer area only: in the areas turned on below under \"Areas\".")
			.choicesEn("Always", "Inventory only", "Slayer area only");
	/** 0 = Motes, 1 = Coins. Nur für den Riftstalker Bloodfiend (Rift). */
	public static final Option PROFIT_VAMP_UNIT = Option.select(PROFIT_ENABLED, "profit_vamp_unit", "Vampire: Werte in",
					"Nur für den Riftstalker Bloodfiend: Motes zeigt die Items mit ihrem Mote Verkaufswert und zieht die Spawnkosten "
							+ "(Motes) ab. Coins zeigt die Items mit dem normalen Preis (Bazaar/AH); die Spawnkosten in Motes stehen dann "
							+ "extra da und werden nicht abgezogen.", 0,
					"Motes", "Coins")
			.en("Vampire: Values in", "Riftstalker Bloodfiend only: Motes shows the items at their mote sell value and subtracts the "
					+ "spawn costs (motes). Coins shows the items at their normal price (bazaar/AH); the spawn costs in motes are then "
					+ "shown separately and not subtracted.")
			.choicesEn("Motes", "Coins");

	/** Profit-Kategorie des Vampire-Slayers (Rift, Kosten in Motes). */
	public static boolean isVampire(String category) {
		return category != null && category.startsWith("Riftstalker Bloodfiend");
	}

	/** Vampire-Tracker zeigt Werte in Motes. */
	public static boolean vampInMotes(String category) {
		return isVampire(category) && SlayerConfig.choice(PROFIT_VAMP_UNIT) == 0;
	}

	// Bank-Wächter fürs Auto-Slayer
	public static final Option BANK_GUARD = new Option("bank_guard", "Profit", "Bankwächter", "Bankwächter",
			"Zählt, was Auto Slayer von deiner Bank abbucht, und warnt vor deinem Limit. Auto Slayer abschalten musst du selbst "
					+ "bei Maddox, die Mod warnt nur.", true)
			.en("Bank Guard", "Counts what auto slayer withdraws from your bank and warns you before your limit. You have to turn off "
					+ "auto slayer yourself at Maddox, the mod only warns.");
	public static final Option BANK_LIMIT_SESSION = Option.number(BANK_GUARD, "bank_limit_session", "Limit pro Session (Mio.)",
			"Warnung, wenn Auto Slayer seit dem Betreten des Servers so viele Millionen Coins von der Bank genommen hat. 0 = aus.", 50, 0, 10000)
			.en("Limit per Session (M)", "Warn when auto slayer has taken this many million coins from the bank since you joined the server. 0 = off.");
	public static final Option BANK_LIMIT_DAY = Option.number(BANK_GUARD, "bank_limit_day", "Limit pro Tag (Mio.)",
			"Warnung, wenn Auto Slayer heute so viele Millionen Coins von der Bank genommen hat. 0 = aus.", 200, 0, 10000)
			.en("Limit per Day (M)", "Warn when auto slayer has taken this many million coins from the bank today. 0 = off.");
	/** Wie eine Meldung erscheint: 0 = aus, 1 = nur Chat, 2 = nur Popup, 3 = beides. */
	private static final String[] SHOW_MODES_DE = {"Aus", "Nur Chat", "Nur Popup", "Beides"};
	private static final String[] SHOW_MODES_EN = {"Off", "Chat only", "Popup only", "Both"};

	public static boolean showChat(Option o) {
		int m = SlayerConfig.choice(o);
		return o.parentEnabled() && (m == 1 || m == 3);
	}

	public static boolean showPopup(Option o) {
		int m = SlayerConfig.choice(o);
		return o.parentEnabled() && (m == 2 || m == 3);
	}

	public static final Option BANK_ALERT_LIMIT = Option.select(BANK_GUARD, "bank_alert_limit", "Meldung: Limit erreicht",
			"Wie die Warnung erscheint, wenn das Limit erreicht ist (und bei jeder weiteren Abbuchung darüber): "
					+ "im Chat, als Popup in der Bildschirmmitte, beides oder gar nicht.", 3, SHOW_MODES_DE)
			.en("Alert: Limit Reached", "How the warning appears when the limit is reached (and on every further withdrawal above it): "
					+ "in chat, as a popup in the middle of the screen, both or not at all.")
			.choicesEn(SHOW_MODES_EN);
	public static final Option BANK_ALERT_80 = Option.select(BANK_GUARD, "bank_alert_80", "Meldung: 80 % erreicht",
			"Wie die Vorwarnung bei 80 % des Limits erscheint: im Chat, als Popup in der Bildschirmmitte, beides oder gar nicht.",
			3, SHOW_MODES_DE)
			.en("Alert: 80 % Reached", "How the early warning at 80 % of the limit appears: in chat, as a popup in the middle "
					+ "of the screen, both or not at all.")
			.choicesEn(SHOW_MODES_EN);
	public static final Option BANK_WARN_SOUND = new Option(BANK_GUARD, "bank_warn_sound", "Warnton",
			"Spielt bei 80 % und bei jeder Abbuchung über dem Limit einen Ton.", true)
			.en("Warning Sound", "Plays a sound at 80 % and on every withdrawal above the limit.");
	public static final Option BANK_TRACKER_LINE = new Option(BANK_GUARD, "bank_tracker_line", "Zeile im Profit Tracker",
			"Zeigt im Profit Tracker \"Von der Bank: … / Limit\".", true)
			.en("Line in Profit Tracker", "Shows \"From bank: … / limit\" in the profit tracker.");

	// Carries
	public static final Option CARRY_HUD = new Option("carry_hud", "Carrys", "Carry HUD", "Carry HUD anzeigen",
			"Zeigt deine laufenden Carrys auf dem Bildschirm. Fortschritt und ob der Kunde online ist (Farbe des Namens) "
					+ "werden immer angezeigt, den Rest kannst du unten auswählen. Verschieben unter \"Overlays verschieben\".", true)
			.en("Show Carry HUD", "Shows your running carries on screen. Progress and whether the customer is online (color of the name) "
					+ "are always shown, the rest can be chosen below. Move it with \"Move Overlays\".");
	public static final Option CARRY_HUD_PAID = new Option(CARRY_HUD, "carry_hud_paid", "Bezahlt / offen",
			"Zeile mit bezahlt und Gesamtpreis, z. B. \"Bezahlt: 10,5M / 15,0M\".", true)
			.en("Paid / Open", "Line with paid amount and total price, e.g. \"Paid: 10.5M / 15.0M\".");
	public static final Option CARRY_HUD_KILLS = new Option(CARRY_HUD, "carry_hud_kills", "Killzeiten",
			"Durchschnittliche Killzeit der Bosse dieses Kunden.", true)
			.en("Kill Times", "Average kill time of this customer's bosses.");
	public static final Option CARRY_HUD_LAST_BOSS = new Option(CARRY_HUD, "carry_hud_last_boss", "Zeit seit dem letzten Boss",
			"Wie lange der letzte Boss dieses Kunden her ist.", true)
			.en("Time Since Last Boss", "How long ago this customer's last boss was.");
	public static final Option CARRY_HUD_REMAINING = new Option(CARRY_HUD, "carry_hud_remaining", "Restzeit des Carry Jobs",
			"Geschätzte Zeit, bis alle bestellten Bosse erledigt sind.", true)
			.en("Remaining Time", "Estimated time until all ordered bosses are done.");
	public static final Option CARRY_DONE_ALERT = new Option("carry_done_alert", "Carrys", "Warnungen", "Meldung bei fertigem Carry",
			"Meldung im Chat und auf dem Bildschirm mit Ton, wenn ein Auftrag erledigt ist.", true)
			.en("Alert When Carry Is Done", "Chat and screen message with sound when an order is finished.");
	public static final Option CARRY_PAY_WARNING = new Option("carry_pay_warning", "Carrys", "Warnungen", "Zahlungswächter",
			"Warnt, wenn ein Kunde mehr erledigte Bosse hat, als er bezahlt hat.", true)
			.en("Payment Guard", "Warns when a customer has more finished bosses than they paid for.");
	public static final Option CARRY_PAYMENT_ALERT = Option.select("carry_payment_alert", "Carrys", "Warnungen", null,
			"Meldung: Zahlung erhalten",
			"Wie die Meldung erscheint, wenn ein Kunde dir per Handel Coins gibt (mit dem noch offenen Betrag): "
					+ "im Chat, als Popup in der Bildschirmmitte, beides oder gar nicht.", 1, SHOW_MODES_DE)
			.en("Alert: Payment Received", "How the alert appears when a customer gives you coins via trade (with the amount "
					+ "still open): in chat, as a popup in the middle of the screen, both or not at all.")
			.choicesEn(SHOW_MODES_EN);
	public static final Option CARRY_WRONG_TIER = new Option("carry_wrong_tier", "Carrys", "Warnungen", "Falsches Tier erkennen",
			"Warnt, wenn ein Kunde ein anderes Tier spawnt als bestellt. Der Boss zählt dann nicht.", true)
			.en("Detect Wrong Tier", "Warns when a customer spawns a different tier than ordered. The boss is not counted then.");

	// Boss-Hilfen – alle Bosse
	private static final String BH = "Bosshilfen";
	public static final Option BH_HITBOX = new Option("bh_hitbox", BH, "Alle Bosse", "Hitbox des Bosses",
			"Zeichnet einen Rahmen genau um die Trefferfläche deines Slayer Bosses (und seiner Dämonen und Welpen). "
					+ "So siehst du genau, wohin du zielen musst.", true)
			.en("Boss Hitbox", "Draws a frame exactly around the hitbox of your slayer boss (and its demons and pups), "
					+ "so you see exactly where to aim.");
	public static final Option BH_HIGHLIGHT = new Option("bh_highlight", BH, "Alle Bosse", "Eigenen Boss markieren",
			"Umrandet deinen Boss grün. So verwechselst du ihn in vollen Lobbys nicht mit fremden Bossen. "
					+ "Aussehen unter \"Markierung\".", true)
			.en("Highlight Own Boss", "Outlines your boss in green so you don't mix it up with other bosses "
					+ "in full lobbies. Look under \"Marking\".");
	public static final Option BH_MINIBOSS = new Option("bh_miniboss", BH, "Alle Bosse", "Minibosse markieren",
			"Umrandet Slayer Minibosse (z. B. Atoned Champion, Primordial Jockey) grün, damit du sie zwischen den normalen Mobs sofort siehst. "
					+ "Aussehen unter \"Markierung\".", true)
			.en("Highlight Minibosses", "Outlines slayer minibosses (e.g. Atoned Champion, Primordial Jockey) in green so you spot them "
					+ "among normal mobs right away. Look under \"Marking\".");
	public static final Option BH_MARK_STYLE = Option.select("bh_mark_style", BH, "Alle Bosse", null, "Markierung",
					"Wie markierte Mobs aussehen (eigener Boss, Minibosse, besetzter Chief beim Sven T5). "
					+ "Umrandung: farbiger Umriss, sobald kein Block zwischen dir und dem Mob ist. Gefüllt: der Mob wird eingefärbt. Beides: beides zusammen. "
					+ "Die Einstellungen mit \"Hitbox\" im Namen zeichnen weiterhin die normale Hitbox.", 0,
					"Umrandung", "Gefüllt", "Beides")
			.en("Marking", "How marked mobs look (own boss, minibosses, possessed chief on Sven T5). "
					+ "Outline: coloured outline while no block is between you and the mob. Filled: the mob is tinted. Both: both together. "
					+ "Settings with \"Hitbox\" in their name still draw the normal hitbox.")
			.choicesEn("Outline", "Filled", "Both");
	public static final Option BH_PHASE_HUD = new Option("bh_phase_hud", "HUD", "Bosshilfe", "Phasenanzeige",
			"Kleiner Kasten mit Boss, Leben, aktueller Phase und Timer. Verschieben unter \"Overlays verschieben\".", true)
			.en("Phase Display", "Small box with boss, health, current phase and timer. Move it with \"Move Overlays\".");
	public static final Option BH_PARTY = new Option("bh_party", BH, "Alle Bosse", "Auch Bosse deiner Party",
			"Die Hilfen gelten auch für Bosse von Partymitgliedern und Carry Kunden, nicht nur für deinen eigenen. "
					+ "Fremde Bosse bekommen nie Hilfen.", true)
			.en("Party Bosses Too", "The helpers also apply to bosses of party members and carry customers, not only your own. "
					+ "Strangers' bosses never get helpers.");
	public static final Option BH_SOUND = new Option("bh_sound", BH, "Alle Bosse", "Warnton",
			"Spielt bei jeder Bosswarnung (Beacon, Laser, Dagger, TNT …) einen kurzen Ton.", true)
			.en("Warning Sound", "Plays a short sound on every boss warning (beacon, laser, dagger, TNT …).");

	// Boss-Hilfen – Voidgloom Seraph
	public static final Option EMAN_BEACON = new Option("eman_beacon", BH, "Voidgloom Seraph", "Beacon (Yang Glyph)",
			"Meldung \"BEACON!\", Countdown bis zur Explosion und ein roter Rahmen um den Beacon. "
					+ "Sobald du den Beacon sehen kannst, kommen ein Lichtstrahl und der Countdown direkt am Beacon dazu. So findest du ihn sofort.", true)
			.en("Beacon (Yang Glyph)", "\"BEACON!\" alert, countdown until it explodes and a red frame around the beacon. "
					+ "As soon as you can see the beacon, a light beam and the countdown right at the beacon are added, so you find it instantly.");
	public static final Option EMAN_LASER = new Option("eman_laser", BH, "Voidgloom Seraph", "Laserphase",
			"Meldung, wenn der Boss unverwundbar wird und Laser schießt, mit Restzeit (zählt von ca. 8 s runter). Und eine Meldung, sobald du wieder Schaden machen kannst. "
					+ "Hinweis: Die Restzeit ist eine Schätzung. Bei Serverlags dauert die Laserphase länger, der Mod passt sich an "
					+ "(er merkt sich die letzten Phasen), kann aber kurz danebenliegen. Ist die Schätzung abgelaufen, steht dort \"gleich vorbei\".", true)
			.en("Laser Phase", "Alert when the boss becomes invulnerable and shoots lasers, with the time left (counts down from about 8 s), and an alert as soon as you can deal damage again. "
					+ "Note: the time left is an estimate. With server lag the laser phase takes longer, the mod adapts (it remembers the last "
					+ "phases) but can be off for a moment. Once the estimate has run out it shows \"ending\".");
	public static final Option EMAN_HITS = new Option("eman_hits", BH, "Voidgloom Seraph", "Hitshield Treffer",
			"Zeigt unter dem Fadenkreuz groß an, wie viele Treffer bis zum Brechen des Schilds noch fehlen.", true)
			.en("Hit Shield Hits", "Shows big below the crosshair how many hits are left until the shield breaks.");
	public static final Option EMAN_WEAPON = new Option("eman_weapon", BH, "Voidgloom Seraph", "Schild / DPS Hinweis",
			"Meldung \"SCHILD ZERSTÖREN!\", sobald ein neues Hitshield kommt (bzw. direkt nach der Laserphase), und "
					+ "\"NAHKAMPF / DPS!\", sobald es weg ist. Unter dem Fadenkreuz steht dazu immer die aktuelle Phase: "
					+ "Schild mit den restlichen Hits, Nahkampf / DPS oder Laser mit der Restzeit. So wechselst du schneller die Waffe.", true)
			.en("Shield / DPS Hint", "\"SHIELD BREAK!\" alert as soon as a new hit shield appears (or right after the laser phase) and "
					+ "\"MELEE / DPS!\" as soon as it is gone. Below the crosshair you always see the current phase: shield with the hits "
					+ "left, melee / DPS, or laser with the time left. So you switch weapons faster.");
	public static final Option EMAN_HEADS = new Option("eman_heads", BH, "Voidgloom Seraph", "Totenköpfe (Nukekubi)",
			"Hebt die schwebenden Köpfe hervor, die du wegschlagen musst, und zählt sie.", true)
			.en("Skulls (Nukekubi)", "Highlights the floating heads you have to hit away and counts them.");

	// Boss-Hilfen – Inferno Demonlord
	public static final Option BLAZE_DAGGER = new Option("blaze_dagger", BH, "Inferno Demonlord", "Dagger Wechsel",
			"Große Meldung, wenn der Boss die Attunement wechselt (Ashen, Spirit, Auric, Crystal), mit passendem Dagger und Modus. "
					+ "Unter dem Fadenkreuz steht dauerhaft z. B. \"SPIRIT · Deathripper Dagger · 4 Hits\" (Hits bis zum nächsten Wechsel), "
					+ "auch für die Dämonen Quazii und Typhoeus (\"IMMUN\", solange man ihn nicht treffen kann). Steht dein Dagger im "
					+ "falschen Modus, kommt \"(Modus wechseln)\" dazu.", true)
			.en("Dagger Switch", "Big alert when the boss changes its attunement (Ashen, Spirit, Auric, Crystal), with the matching dagger "
					+ "and mode. Below the crosshair you always see e.g. \"SPIRIT · Deathripper Dagger · 4 hits\" (hits until the next switch), "
					+ "also for the demons Quazii and Typhoeus (\"IMMUNE\" while you can't hit it). If your dagger is in the wrong mode, "
					+ "\"(switch mode)\" is added.");
	public static final Option BLAZE_PILLAR = new Option("blaze_pillar", BH, "Inferno Demonlord", "Feuersäule",
			"Meldung, wenn eine Feuersäule erscheint, und Countdown bis zur Explosion.", true)
			.en("Fire Pillar", "Alert when a fire pillar appears and a countdown until it explodes.");
	public static final Option BLAZE_DEMONS = new Option("blaze_demons", BH, "Inferno Demonlord", "Dämonenphase",
			"Meldung, wenn Quazii oder Typhoeus erscheinen, mit ihrer Attunement.", true)
			.en("Demon Phase", "Alert when Quazii or Typhoeus appear, with their attunement.");

	// Boss-Hilfen – Revenant Horror
	public static final Option REV_THERMO = new Option("rev_thermo", BH, "Revenant Horror", "Thermonuclear (T5)",
			"Warnung, wenn der Atoned Horror seine große Explosion auflädt.", true)
			.en("Thermonuclear (T5)", "Warning when the Atoned Horror charges up its big explosion.");
	public static final Option REV_TNT = new Option("rev_tnt", BH, "Revenant Horror", "TNT Warnung",
			"Meldung und roter Rahmen um geworfenes TNT, mit Zeit bis zur Explosion.", true)
			.en("TNT Warning", "Alert and red frame around thrown TNT, with the time until it explodes.");
	public static final Option REV_ENRAGE = new Option("rev_enrage", BH, "Revenant Horror", "Enrage",
			"Meldung, wenn der Boss in Enrage geht und mehr Schaden macht (ab T3).", true)
			.en("Enrage", "Alert when the boss enrages (T3 and up).");
	public static final Option REV_ENRAGE_WARN = new Option(REV_ENRAGE, "rev_enrage_warn", "Vorwarnung (Mad)",
			"Hypixel schreibt einige Sekunden vor dem Enrage \"Mad\" auf das Schild des Bosses. Dann kommt die Meldung "
					+ "\"ENRAGE GLEICH!\" und unter dem Fadenkreuz steht \"ENRAGE KOMMT GLEICH\", bis er wirklich in Enrage geht.", true)
			.en("Early Warning (Mad)", "A few seconds before the enrage, Hypixel writes \"Mad\" on the boss's name tag. Then the "
					+ "alert \"ENRAGE SOON!\" appears and \"ENRAGE INCOMING\" stays below the crosshair until it actually enrages.");

	// Boss-Hilfen – Sven Packmaster
	public static final Option SVEN_PUPS = new Option("sven_pups", BH, "Sven Packmaster", "Welpenphase",
			"Meldung, wenn der Boss unverwundbar wird und Welpen ruft. Die Welpen werden hervorgehoben und gezählt.", true)
			.en("Pup Phase", "Alert when the boss becomes invulnerable and calls its pups. The pups are highlighted and counted.");
	public static final Option SVEN_POSSESSED = new Option("sven_possessed", BH, "Sven Packmaster", "Besetzter Chief (T5)",
			"Zeigt beim Packmaster Soul, in welchem Alpha Chief der Boss steckt: grün markiert mit \"TÖTEN\" am richtigen Wolf, "
					+ "rot markiert die anderen (Aussehen unter \"Markierung\"). Meldung bei richtigem Kill (Boss verwundbar) und bei falschem Kill (Spectrerush).", true)
			.en("Possessed Chief (T5)", "Shows which Alpha Chief the Packmaster Soul is inside: marked green with \"KILL\" on the right wolf, "
					+ "the others marked red (look under \"Marking\"). Alert on a correct kill (boss vulnerable) and on a wrong kill (Spectrerush).");
	public static final Option SVEN_TRACER = new Option(SVEN_POSSESSED, "sven_tracer", "Linie zum richtigen Chief",
			"Zieht eine grüne Linie von dir zum Alpha Chief, in dem der Boss gerade steckt. So siehst du sofort, wohin er wechselt, "
					+ "auch ohne Hitbox oder Markierung. Die Linie erscheint, solange kein Block zwischen dir und dem Chief ist, auch wenn er hinter dir steht.", true)
			.en("Line to the Right Chief", "Draws a green line from you to the Alpha Chief the boss is currently inside, "
					+ "so you instantly see where it moves, even without hitbox or marking. The line shows while no block is between you "
					+ "and the chief, even if it is behind you.");
	public static final Option SVEN_HIDE_OTHERS = Option.select(SVEN_POSSESSED, "sven_hide_others", "Andere Chiefs ausblenden",
					"Blendet während deines ganzen Packmaster Soul Kampfs alle Alpha Chiefs aus, außer dem, in dem der Boss gerade steckt. "
					+ "Durchsichtig: halb zu sehen. Unsichtbar: gar nicht zu sehen. Die Chiefs sind trotzdem da und können getroffen werden.", 0,
					"Aus", "Durchsichtig", "Unsichtbar")
			.en("Hide Other Chiefs", "During your whole Packmaster Soul fight, hides all Alpha Chiefs except the one the boss is currently inside. "
					+ "See through: half visible. Invisible: not visible at all. The chiefs are still there and can still be hit.")
			.choicesEn("Off", "See through", "Invisible");

	// Boss-Hilfen – Tarantula Broodfather
	public static final Option TARA_SPIDERS = new Option("tara_spiders", BH, "Tarantula Broodfather", "Kleine Spinnen hervorheben",
			"Rahmen um die kleinen Spinnen, die der Boss spawnt.", true)
			.en("Highlight Small Spiders", "Frame around the small spiders the boss spawns.");
	public static final Option TARA_EGGS = new Option("tara_eggs", BH, "Tarantula Broodfather", "Eier hervorheben",
			"Auffälliger oranger Rahmen um die Eier, die der Boss legt, und eine Meldung mit der Anzahl, wenn neue erscheinen.", true)
			.en("Highlight Eggs", "Bright orange frame around the eggs the boss lays, and an alert with the count when new ones appear.");

	// Boss-Hilfen – Riftstalker Bloodfiend
	// Beta: im Spiel noch nicht getestet (Stand Dez. 2026), Rückmeldungen von Spielern erwünscht
	private static final String VAMP_GROUP = "Riftstalker Bloodfiend (Beta)";
	private static final String BETA_DE = " Beta: noch nicht im Spiel getestet, Hinweise können fehlen oder falsch sein.";
	private static final String BETA_EN = " Beta: not tested in game yet, alerts may be missing or wrong.";
	public static final Option VAMP_TWINCLAWS = new Option("vamp_twinclaws", BH, VAMP_GROUP, "Twinclaws",
			"Meldung, wann du Holy Ice benutzen musst." + BETA_DE, true)
			.en("Twinclaws", "Alert when you have to use Holy Ice." + BETA_EN);
	public static final Option VAMP_STAKE = new Option("vamp_stake", BH, VAMP_GROUP, "Steak Stake",
			"Meldung \"STAKE!\", sobald der Boss tief genug ist, dass du ihn mit dem Pflock erledigen kannst." + BETA_DE, true)
			.en("Steak Stake", "\"STAKE!\" alert as soon as the boss is low enough to finish it with the stake." + BETA_EN);
	public static final Option VAMP_ICHOR = new Option("vamp_ichor", BH, VAMP_GROUP, "Ichor und Mania",
			"Meldung, wenn ein Blood Ichor erscheint (mit rotem Rahmen markiert) oder Mania aktiv wird." + BETA_DE, true)
			.en("Ichor and Mania", "Alert when a Blood Ichor appears (marked with a red frame) or Mania becomes active." + BETA_EN);
	public static final Option VAMP_ICHOR_LINE = new Option(VAMP_ICHOR, "vamp_ichor_line", "Linie zum Ichor",
			"Zieht eine rote Linie von dir zum Blood Ichor deines Bosses, solange er steht und kein Block dazwischen ist (wie die Linie beim Sven T5).", true)
			.en("Line to the Ichor", "Draws a red line from you to your boss's Blood Ichor while it is there and no block is in between (like the line for Sven T5).");
	public static final Option VAMP_SPRING = new Option("vamp_spring", BH, VAMP_GROUP, "Killer Spring",
			"Meldung, wenn eine Killer Spring erscheint, und oranger Rahmen um sie." + BETA_DE, true)
			.en("Killer Spring", "Alert when a Killer Spring appears, and an orange frame around it." + BETA_EN);
	public static final Option VAMP_SPRING_LINE = new Option(VAMP_SPRING, "vamp_spring_line", "Linie zur Killer Spring",
			"Zieht eine orange Linie von dir zur Killer Spring deines Bosses, solange sie steht und kein Block dazwischen ist.", true)
			.en("Line to the Killer Spring", "Draws an orange line from you to your boss's Killer Spring while it is there and no block is in between.");
	public static final Option VAMP_STONEWRATH = new Option("vamp_stonewrath", BH, VAMP_GROUP, "Stonewrath",
			"Lila Rahmen um die Clotgoyles, grauer um ihre Kadaver. Meldungen: \"CLOTGOYLES!\", \"STONEWRATH!\" (zu den Kadavern) und \"RAUS!\", sobald das Ziel feststeht." + BETA_DE, true)
			.en("Stonewrath", "Purple frame around the Clotgoyles, grey frame around their cadavers. Alerts: \"CLOTGOYLES!\", \"STONEWRATH!\" (go to the cadavers) and \"MOVE!\" once the target is locked." + BETA_EN);
	public static final Option VAMP_STONEWRATH_LINE = new Option(VAMP_STONEWRATH, "vamp_stonewrath_line", "Linien zu Clotgoyles und Kadavern",
			"Zieht Linien von dir zu den Clotgoyles und Kadavern, solange kein Block dazwischen ist.", true)
			.en("Lines to Clotgoyles and cadavers", "Draws lines from you to the Clotgoyles and cadavers while no block is in between.");
	public static final Option VAMP_HEAL = new Option("vamp_heal", BH, VAMP_GROUP, "Heilwarnung",
			"Meldung \"HEILEN!\", wenn du in deinem Vampire Kampf nur noch wenige Herzen hast." + BETA_DE, true)
			.en("Heal Warning", "\"HEAL!\" alert when you have only a few hearts left in your vampire fight." + BETA_EN);
	public static final Option VAMP_HEAL_HEARTS = Option.number(VAMP_HEAL, "vamp_heal_hearts", "Ab wie vielen Herzen",
			"Die Meldung kommt, sobald du so viele Herzen (❤) oder weniger hast.", 3, 1, 20)
			.en("At How Many Hearts", "The alert appears as soon as you have this many hearts (❤) or fewer.");

	// Verkaufs-Assistent
	public static final Option SELL_TOOLTIP = new Option("sell_tooltip", "Profit", "Verkaufsassistent", "Verkaufswege im Tooltip",
			"Zeigt im Tooltip von Slayer Drops im Inventar, in Kisten, im Backpack und in der Enderchest, wo du sie verkaufen kannst "
					+ "(Bazaar, Auktionshaus, NPC) und was nach Steuern übrig bleibt. Ausschalten, wenn du Mods wie SkyHanni oder "
					+ "Skyblocker nutzt, die selbst Preise im Tooltip anzeigen.", true)
			.en("Selling Options in Tooltip", "Shows in the tooltip of slayer drops in your inventory, chests, backpacks and ender chest "
					+ "where you can sell them (bazaar, auction house, NPC) and what is left after taxes. Turn off if you use mods like "
					+ "SkyHanni or Skyblocker that show prices in tooltips themselves.");
	public static final Option SELL_TOOLTIP_RNG = new Option("sell_tooltip_rng", "Profit", "Verkaufsassistent", "Verkaufswege im RNG Meter",
			"Zeigt die Verkaufswege auch im Tooltip der Items im RNG Meter Menü bei Maddox.", true)
			.en("Selling Options in RNG Meter", "Also shows the selling options in the tooltip of the items in Maddox's RNG meter menu.");
	public static final Option SELL_PRICE_WARNING = new Option("sell_price_warning", "Profit", "Verkaufsassistent", "Warnung bei Preisabfall",
			"Warnt im Chat, wenn der Preis eines Slayer Drops in deinem Inventar innerhalb des gewählten Zeitraums um mehr als 15 % fällt. "
					+ "Die Preise merkt sich die Mod, solange das Spiel läuft.", true)
			.en("Price Drop Warning", "Warns in chat when the price of a slayer drop in your inventory falls by more than 15 % within the "
					+ "chosen time. The mod remembers prices while the game is running.");
	/** Zeitraum der Preiswarnung, siehe {@link #priceWarningHours()}. */
	public static final Option SELL_PRICE_WINDOW = Option.select(SELL_PRICE_WARNING, "sell_price_window", "Zeitraum",
					"Innerhalb wie vieler Stunden der Preis gefallen sein muss.", 3, "1 h", "2 h", "3 h", "4 h", "8 h", "24 h")
			.en("Time Window", "Within how many hours the price must have dropped.");
	private static final int[] PRICE_WINDOW_HOURS = {1, 2, 3, 4, 8, 24};

	public static int priceWarningHours() {
		return PRICE_WINDOW_HOURS[Math.max(0, Math.min(PRICE_WINDOW_HOURS.length - 1, SlayerConfig.choice(SELL_PRICE_WINDOW)))];
	}

	// Seltene Drops
	public static final Option RARE_DROP_EFFECTS = new Option("rare_drop_effects", "Allgemein", "Seltene Drops", "Effekte bei seltenen Drops",
			"Bei seltenen Drops (Scythe Blade, Shredded Sinew, Severed Hand, Warden Heart, Overflux Capacitor, Judgement Core, "
					+ "Archfiend Dice …) erscheint das Item groß auf dem Bildschirm, mit Name, Seltenheit und Wert.", true)
			.en("Rare Drop Effects", "On rare drops (Scythe Blade, Shredded Sinew, Severed Hand, Warden Heart, Overflux Capacitor, "
					+ "Judgement Core, Archfiend Dice …) the item appears big on your screen, with name, rarity and value.");
	public static final Option RARE_DROP_STYLE = Option.select(RARE_DROP_EFFECTS, "rare_drop_style", "Animation",
			"Wie der Drop auf dem Bildschirm erscheint (Item, Name, Seltenheit und Wert). Mit den Knöpfen darunter kannst du "
					+ "dir jede Variante ansehen. A: Item ploppt mit Strahlen auf. B: Lichtsäule von oben. C: Einschlag mit Druckwelle. "
					+ "D: Banner oben rechts, die Bildschirmmitte bleibt frei.", 1,
			"Aus", "A · Strahlen", "B · Lichtsäule", "C · Einschlag", "D · Banner")
			.en("Animation", "How the drop appears on screen (item, name, rarity and value). Use the buttons below to watch each "
					+ "variant. A: item pops up with rays. B: light pillar from above. C: impact with shockwave. "
					+ "D: banner at the top right, the middle of the screen stays free.")
			.choicesEn("Off", "A · Rays", "B · Light Pillar", "C · Impact", "D · Banner");
	public static final Option RARE_DROP_CHAT = new Option(RARE_DROP_EFFECTS, "rare_drop_chat", "Im Chat",
			"Chatnachricht mit Name und Preis des Items.", true)
			.en("In Chat", "Chat message with the item's name and price.");
	public static final Option RARE_DROP_SOUND = new Option(RARE_DROP_EFFECTS, "rare_drop_sound", "Sound",
			"Spielt den \"Challenge geschafft\"-Ton.", true)
			.en("Sound", "Plays the \"challenge complete\" sound.");

	// Gebiete: wo der Profit-Tracker zählt, nach Slayer sortiert
	private static final String AREAS = "Gebiete";
	/** Gebietsname (wie in der Seitenleiste) → Einstellung. */
	private static final Map<String, Option> AREA_OPTIONS = new java.util.LinkedHashMap<>();
	public static final List<Option> AREA_LIST = new java.util.ArrayList<>();

	private static Option area(String key, String slayer, String area, boolean def) {
		Option o = new Option(key, "Profit", AREAS + ": " + slayer, area,
				"Der " + slayer + "-Tracker zählt im Gebiet \"" + area + "\". Aus: Profit Tracker zählt dort nicht, "
						+ "HUDs sind dort ausgeblendet (bei HUD → \"Nur in Slayer Gebieten\").", def)
				.en(area, "The " + slayer + " tracker counts inside \"" + area + "\". Off: the profit tracker doesn't count there, "
						+ "HUDs are hidden there (with HUD → \"Only in Slayer Areas\").");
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
	public static final Option PACK_FONT = new Option("pack_font", "Allgemein", "Darstellung", "Schrift",
			"Mod Schrift (Inter) oder die Schrift aus deinem Texturepaket. Gilt für das Menü, die Meldungen und das HUD.",
			false, "Mod Schrift", "Texturepaket")
			.en("Font", "Mod font (Inter) or the font of your resource pack. Applies to the menu, alerts and the HUD.", "Mod font", "Resource pack");

	// HUD – Slayer-HUD
	public static final Option HUD_AREA_ONLY = new Option("hud_area_only", "HUD", "Allgemein", "Nur in Slayer Gebieten",
			"Slayer HUD, Boss Timer, RNG Meter, Carrys, Bosshilfe und Session Ziele nur in Slayer Gebieten anzeigen "
					+ "(z. B. Graveyard, Spider's Den, Howling Cave, End, Crimson Isle, Rift). Welche Gebiete zählen, stellst du unter Profit → Gebiete ein. Der Profit Tracker hat seine eigene Einstellung.", true)
			.en("Only in Slayer Areas", "Show slayer HUD, boss timer, RNG meter, carries, boss help and session goals only in slayer areas "
					+ "(e.g. Graveyard, Spider's Den, Howling Cave, End, Crimson Isle, Rift). Which areas count is set under Profit → Areas. The profit tracker has its own setting.");
	public static final Option HUD = new Option("hud_enabled", "HUD", "Slayer HUD", "Slayer HUD anzeigen",
			"Zeigt deine aktuelle Slayer Quest dauerhaft auf dem Bildschirm an.", true)
			.en("Show Slayer HUD", "Permanently shows your current slayer quest on screen.");
	public static final Option HUD_TITLE = new Option(HUD, "hud_title", "Slayer Typ und Tier",
			"Überschrift, z. B. \"Revenant Horror IV\".", true)
			.en("Slayer Type and Tier", "Heading, e.g. \"Revenant Horror IV\".");
	public static final Option HUD_STATUS = new Option(HUD, "hud_status", "Status",
			"Mobs töten, Boss bald!, Boss lebt oder Quest abholen.", true)
			.en("Status", "Kill mobs, Boss soon!, Boss alive or Claim quest.");
	public static final Option HUD_PROGRESS = new Option(HUD, "hud_progress", "Fortschritt",
			"Quest Fortschritt als Zahl mit Prozent, z. B. \"1.840 / 2.400 XP (77 %)\".", true)
			.en("Progress", "Quest progress as a number with percentage, e.g. \"1,840 / 2,400 XP (77 %)\".");
	public static final Option HUD_BAR = new Option(HUD, "hud_bar", "Fortschrittsbalken",
			"Balken unter dem Fortschritt, wird ab der \"Boss spawnt gleich\"-Grenze gelb.", true)
			.en("Progress Bar", "Bar below the progress, turns yellow once the boss is about to spawn.");
	public static final Option HUD_ETA = Option.select(HUD, "hud_eta_mode", "Boss ETA",
					"Geschätzte Zeit, bis dein Boss spawnt. Der Mod merkt sich, wie lange deine letzten 10 Quests pro Bossstufe "
					+ "gedauert haben, und rechnet deinen aktuellen Fortschritt mit ein. "
					+ "Bei der allerersten Quest einer Stufe erscheint die Zeit erst ab etwa 5 % Fortschritt und ist noch grob, "
					+ "ab der zweiten Quest sofort und deutlich genauer. "
					+ "Keine Zeit gibt es bei Cocoon Quests (der Boss ist sofort da) und bei Quests, "
					+ "die schon vor dem Einloggen liefen. Ohne Zeit steht dort die Prozentzahl bzw. \"–\". "
					+ "\"Statt Prozent\": steht in der Fortschrittszeile anstelle der Prozentzahl.", 1,
					"Aus", "Statt Prozent", "Eigene Zeile")
			.en("Boss ETA", "Estimated time until your boss spawns. The mod remembers how long your last 10 quests per boss tier "
					+ "took and also factors in your current progress. "
					+ "On your very first quest of a tier the time only appears from about 5 % progress and is still rough; "
					+ "from the second quest on it shows right away and is much more accurate. "
					+ "There is no time for cocoon quests (the boss is there right away) or for quests that were already running "
					+ "before you logged in. Without a time, the percentage or \"–\" is shown. "
					+ "\"Instead of percent\": shown in the progress line in place of the percentage.")
			.choicesEn("Off", "Instead of percent", "Own line");
	public static final Option HUD_MAYOR = new Option(HUD, "hud_mayor", "Mayor",
			"Zeigt Slayer Perks des aktuellen Mayors oder Ministers, z. B. \"Aatrox · +25 % XP · Quests ½ Preis\". "
					+ "Ohne Slayer Perks und im Rift (dort gelten keine Mayor Perks) bleibt die Zeile weg.", true)
			.en("Mayor", "Shows slayer perks of the current mayor or minister, e.g. \"Aatrox · +25 % XP · quests ½ price\". "
					+ "Hidden when there are no slayer perks and in the Rift (mayor perks don't apply there).");
	public static final Option HUD_LAST_KILL = new Option(HUD, "hud_last_kill", "Letzter Kill",
			"Killzeit deines letzten Slayer Bosses.", true)
			.en("Last Kill", "Kill time of your last slayer boss.");
	public static final Option HUD_BEST_KILL = new Option(HUD, "hud_best_kill", "Bestzeit",
			"Deine schnellste Killzeit für das aktuelle Tier (braucht \"Killzeiten speichern\").", true)
			.en("Personal Best", "Your fastest kill time for the current tier (needs \"Save Kill Times\").");
	public static final Option HUD_BACKGROUND =new Option("hud_background", "HUD", "Slayer HUD", "Aussehen",
			"Halbtransparenter dunkler Kasten oder nur Text mit Schatten. Gilt auch für den Boss Timer.",
			true, "Nur Text", "Hintergrund", HUD)
			.en("Appearance", "Semitransparent dark box or text with shadow only. Also applies to the boss timer.", "Text only", "Background");

	// HUD – Boss-Timer
	public static final Option GOALS_HUD = new Option("goals_hud", "HUD", "Session Ziele", "Session Ziele anzeigen",
			"Kasten mit deinen Session Zielen: Fortschritt, Balken und Restzeit. Erscheint nur, wenn ein Ziel gesetzt ist "
					+ "(Statistik → Session Ziele). Verschieben unter \"Overlays verschieben\".", true)
			.en("Show Session Goals", "Box with your session goals: progress, bar and time left. Only shown when a goal is set "
					+ "(Statistics → Session Goals). Move it with \"Move Overlays\".");
	public static final Option BOSS_TIMER = new Option("boss_timer", "HUD", "Boss Timer", "Boss Timer anzeigen",
			"Läuft, solange dein Slayer Boss lebt, und zeigt danach kurz die Killzeit.", true)
			.en("Show Boss Timer", "Runs while your slayer boss is alive and briefly shows the kill time afterwards.");
	public static final Option TIMER_QUEST_TIME = new Option(BOSS_TIMER, "timer_quest_time", "Quest Gesamtzeit",
			"Zeigt im Boss Timer zusätzlich die Zeit seit dem Quest Start (Mobs + Boss).", false)
			.en("Total Quest Time", "Also shows the time since the quest started (mobs + boss) in the boss timer.");

	// HUD – RNG-Meter
	public static final Option RNG_HUD = new Option("rng_hud", "HUD", "RNG Meter", "RNG Meter anzeigen",
			"Zeigt das gewählte RNG Meter Item mit Fortschritt und wie viele Bosse, wie viel Zeit und welche Spawnkosten "
					+ "es noch bis zum Drop sind. Einmal das RNG Meter bei Maddox öffnen, damit die Mod das Item kennt.", true)
			.en("Show RNG Meter", "Shows the selected RNG meter item with progress and how many bosses, how much time and which "
					+ "spawn costs are left until the drop. Open the RNG meter at Maddox once so the mod knows the item.");
	public static final Option RNG_VALUE = new Option(RNG_HUD, "rng_value", "Wert des Items",
			"Zeigt den aktuellen Preis des gewählten Items (Preisquelle wie im Profit Tracker).", true)
			.en("Item Value", "Shows the current price of the selected item (same price source as the profit tracker).");
	public static final Option RNG_TOOLTIP = new Option("rng_tooltip", "HUD", "RNG Meter", "Planer im RNG Meter Menü",
			"Ergänzt im RNG Meter Menü bei Maddox jedes Item um Bosse, Zeit und Spawnkosten bis zum Drop, "
					+ "damit du die Items vergleichen kannst.", true)
			.en("Planner in RNG Meter Menu", "Adds bosses, time and spawn costs until the drop to every item in Maddox's "
					+ "RNG meter menu, so you can compare the items.");
	public static final Option RNG_ALERT = Option.select("rng_alert", "HUD", "RNG Meter", null, "Meldung: Item erhalten",
			"Wie die Meldung erscheint, wenn dein RNG Meter Item gedroppt ist (mit verbrauchter und übriger XP): "
					+ "im Chat, als Popup in der Bildschirmmitte, beides oder gar nicht.", 1, SHOW_MODES_DE)
			.en("Alert: Item Obtained", "How the alert appears when your RNG meter item has dropped (with used and remaining XP): "
					+ "in chat, as a popup in the middle of the screen, both or not at all.")
			.choicesEn(SHOW_MODES_EN);

	// Kill-Zeiten

	// Statistik – Session-Ziele
	private static final String[] GOAL_SLAYERS = {"Revenant Horror", "Tarantula Broodfather", "Sven Packmaster",
			"Voidgloom Seraph", "Inferno Demonlord", "Riftstalker Bloodfiend"};
	public static final Option GOALS = new Option("goals", "Statistik", "Session Ziele", "Session Ziele",
			"Setz dir Ziele für diese Session. Eine Session beginnt mit jedem Spielstart oder mit \"Ziele zurücksetzen\". "
					+ "Ein kleines HUD zeigt Fortschritt und Restzeit bei deinem Tempo, beim Erreichen kommt eine Meldung.", true)
			.en("Session Goals", "Set goals for this session. A session starts with every game start or with \"Reset Goals\". "
					+ "A small HUD shows progress and time left at your pace, and you get an alert when you reach a goal.");
	public static final Option GOAL_BOSSES = Option.number(GOALS, "goal_bosses", "Ziel: Bosse",
			"So viele Bosse willst du in dieser Session schaffen. 0 = kein Ziel.", 0, 0, 9999)
			.en("Goal: Bosses", "How many bosses you want to do this session. 0 = no goal.");
	public static final Option GOAL_PROFIT = Option.number(GOALS, "goal_profit", "Ziel: Profit (Mio.)",
			"So viel Profit (in Millionen Coins, wie im Profit Tracker berechnet) willst du in dieser Session machen. 0 = kein Ziel.",
			0, 0, 99999)
			.en("Goal: Profit (millions)", "How much profit (in millions of coins, calculated like the profit tracker) you want "
					+ "to make this session. 0 = no goal.");
	public static final Option GOAL_SCOPE = Option.select(GOALS, "goal_scope", "Bosse und Profit zählen für",
			"Für welche Slayer die Bosse und der Profit zählen: alle zusammen oder nur ein bestimmter.", 0,
			"Alle Slayer", GOAL_SLAYERS[0], GOAL_SLAYERS[1], GOAL_SLAYERS[2], GOAL_SLAYERS[3], GOAL_SLAYERS[4], GOAL_SLAYERS[5])
			.en("Bosses and Profit Count For", "Which slayers the bosses and profit count for: all together or only one.")
			.choicesEn("All slayers", GOAL_SLAYERS[0], GOAL_SLAYERS[1], GOAL_SLAYERS[2], GOAL_SLAYERS[3], GOAL_SLAYERS[4], GOAL_SLAYERS[5]);
	public static final Option GOAL_TIER = Option.select(GOALS, "goal_tier", "Tier",
			"Nur wenn oben ein bestimmter Slayer gewählt ist: alle Tiers oder nur eines.", 0,
			"Alle Tiers", "I", "II", "III", "IV", "V")
			.en("Tier", "Only when a specific slayer is chosen above: all tiers or just one.")
			.choicesEn("All tiers", "I", "II", "III", "IV", "V");
	public static final Option GOAL_LEVEL_SLAYER = Option.select(GOALS, "goal_level_slayer", "Ziellevel: Slayer",
			"Für welchen Slayer das Ziellevel gilt.", 0,
			GOAL_SLAYERS[0], GOAL_SLAYERS[1], GOAL_SLAYERS[2], GOAL_SLAYERS[3], GOAL_SLAYERS[4], GOAL_SLAYERS[5])
			.en("Goal Level: Slayer", "Which slayer the goal level is for.")
			.choicesEn(GOAL_SLAYERS[0], GOAL_SLAYERS[1], GOAL_SLAYERS[2], GOAL_SLAYERS[3], GOAL_SLAYERS[4], GOAL_SLAYERS[5]);
	public static final Option GOAL_LEVEL = Option.number(GOALS, "goal_level", "Ziellevel",
			"Dieses Slayer Level willst du erreichen. Dein aktuelles Level kennt der Mod aus der Level Prognose. 0 = kein Ziel.",
			0, 0, 9)
			.en("Goal Level", "The slayer level you want to reach. The mod knows your current level from the level forecast. 0 = no goal.");
	public static final Option GOAL_SUMMARY = new Option(GOALS, "goal_summary", "Zusammenfassung",
			"Schreibt eine kurze Zusammenfassung in den Chat, wenn alle Ziele erreicht sind.", true)
			.en("Summary", "Posts a short summary in chat when all goals are reached.");
	public static final Option KILL_STATS = new Option("kill_stats", "Statistik", "Killzeiten", "Killzeiten speichern",
			"Speichert jede Killzeit pro Slayer und Tier: Bestzeit, Durchschnitt, Median und die letzten 50 Kills.", true)
			.en("Save Kill Times", "Saves every kill time per slayer and tier: personal best, average, median and the last 50 kills.");
	/** 0 = aus, 1 = Bestzeit, 2 = Durchschnitt, 3 = beides. */
	public static final Option KILL_CHAT_COMPARE = Option.select(KILL_STATS, "kill_chat_compare_mode", "Vergleich in der Kill Nachricht",
					"Was an die Chatnachricht \"Boss besiegt\" angehängt wird: deine Bestzeit, dein Durchschnitt (letzte 50) oder beides.", 3,
					"Aus", "Bestzeit", "Durchschnitt", "Beides")
			.en("Compare in Kill Message", "What is added to the \"Boss killed\" chat message: your personal best, your average (last 50) or both.")
			.choicesEn("Off", "Personal best", "Average", "Both");
	public static final Option KILL_PB_CHAT = new Option("kill_pb_chat", "Statistik", "Neue Bestzeit", "Im Chat",
			"Schreibt eine Nachricht, wenn du eine neue Bestzeit aufstellst.", true, null, null, KILL_STATS)
			.en("In Chat", "Sends a message when you set a new personal best.");
	public static final Option KILL_PB_TITLE = new Option("kill_pb_title", "Statistik", "Neue Bestzeit", "Auf dem Bildschirm",
			"Zeigt \"Neue Bestzeit!\" in der Bildschirmmitte an.", true, null, null, KILL_STATS)
			.en("On Screen", "Shows \"New personal best!\" in the middle of the screen.");
	public static final Option LUCK_ENABLED =new Option("luck_enabled", "Statistik", "Glücksmeter", "Glücksmeter",
			"Zählt Bosse und seltene Drops und vergleicht sie mit den erwarteten Drops (Chancen aus dem RNG Meter Menü, "
					+ "einmal pro Slayer öffnen). Ansehen auf der Startseite unter „Glücksmeter“.", true)
			.en("Luck Meter", "Counts bosses and rare drops and compares them with the expected drops (chances from the RNG meter "
					+ "menu, open it once per slayer). View it on the home screen under \"Luck Meter\".");
	public static final Option KILL_PB_SOUND =new Option("kill_pb_sound", "Statistik", "Neue Bestzeit", "Sound",
			"Spielt einen Ton bei einer neuen Bestzeit.", true, null, null, KILL_STATS)
			.en("Sound", "Plays a sound on a new personal best.");

	// Statistik – Zeitanalyse
	public static final Option TA_ENABLED = new Option("ta_enabled", "Statistik", "Zeitanalyse", "Zeitanalyse",
			"Teilt jeden deiner Bosskämpfe in Phasen auf: Schaden, kein Schaden (Boss angreifbar, aber sein Leben sinkt seit "
					+ "über 1,5 s nicht), und die Phasen, in denen der Boss geschützt ist (Hitshield, Laser, Welpen, Chiefs, Eier, "
					+ "Dämonen, Thermonuclear). Unter Killzeiten → \"Zeitanalyse\" siehst du, wo du im Vergleich zu deinen 10 "
					+ "schnellsten Kills Zeit verlierst. Gespeichert werden die letzten 50 Kills pro Tier.", true)
			.en("Time Analysis", "Splits each of your boss fights into phases: damage, no damage (boss can be hit, but its health "
					+ "has not dropped for over 1.5 s) and the phases in which the boss is protected (hit shield, laser, pups, chiefs, "
					+ "eggs, demons, thermonuclear). Under Kill Times → \"Time Analysis\" you see where you lose time compared to "
					+ "your 10 fastest kills. The last 50 kills per tier are saved.");
	public static final Option TA_CHAT = new Option(TA_ENABLED, "ta_chat", "Im Chat nach jedem Kill",
			"Schreibt nach jedem Kill eine Zeile mit der Aufteilung in den Chat. Was in der Zeile steht, stellst du darunter ein.", true)
			.en("In Chat After Every Kill", "Writes a line with the breakdown to chat after every kill. Choose below what the line contains.");
	public static final Option TA_CHAT_PHASES = new Option(TA_CHAT, "ta_chat_phases", "Phasen",
			"Wie lange jede Phase gedauert hat, z. B. \"Schaden 14,2 s · Hitshield 6,0 s · Laser 16,4 s\".", true)
			.en("Phases", "How long each phase took, e.g. \"Damage 14.2 s · Hit shield 6.0 s · Laser 16.4 s\".");
	public static final Option TA_CHAT_IDLE = new Option(TA_CHAT, "ta_chat_idle", "Kein Schaden",
			"Wie lange der Boss angreifbar war, du aber keinen Schaden gemacht hast (z. B. beim Laufen oder Waffe wechseln).", true)
			.en("No Damage", "How long the boss could be hit but you dealt no damage (e.g. while walking or switching weapons).");
	public static final Option TA_CHAT_DPS = new Option(TA_CHAT, "ta_chat_dps", "Schaden pro Sekunde",
			"Wie viel Leben du dem Boss pro Sekunde abgezogen hast, während du Schaden gemacht hast.", false)
			.en("Damage per Second", "How much health you took from the boss per second while dealing damage.");
	public static final Option TA_CHAT_COMPARE = new Option(TA_CHAT, "ta_chat_compare", "Vergleich mit deinen schnellsten",
			"Wie viel langsamer oder schneller der Kill war als der Durchschnitt deiner 10 schnellsten Kills dieses Tiers, "
					+ "und in welcher Phase du die meiste Zeit verloren hast.", true)
			.en("Compare With Your Fastest", "How much slower or faster the kill was than the average of your 10 fastest kills "
					+ "of this tier, and in which phase you lost the most time.");

	// Meldungen – Chat
	public static final Option CHAT_QUEST_START = new Option("chat_quest_start", "Meldungen", "Chat", "Quest gestartet",
			"Schreibt eine Nachricht in den Chat, wenn du eine Slayer Quest startest.", true)
			.en("Quest Started", "Sends a chat message when you start a slayer quest.");
	public static final Option CHAT_SPAWN_SOON = new Option("chat_spawn_soon", "Meldungen", "Chat", "Boss spawnt gleich",
			"Schreibt eine Nachricht, sobald der Quest Fortschritt bei 85 % liegt.", true)
			.en("Boss Spawning Soon", "Sends a message once the quest progress reaches 85 %.");
	public static final Option CHAT_SPAWN = new Option("chat_spawn", "Meldungen", "Chat", "Boss gespawnt",
			"Schreibt eine Nachricht, wenn dein Slayer Boss erscheint.", true)
			.en("Boss Spawned", "Sends a message when your slayer boss spawns.");
	public static final Option CHAT_KILL = new Option("chat_kill", "Meldungen", "Chat", "Boss besiegt",
			"Schreibt eine Nachricht mit der Killzeit, wenn dein Slayer Boss besiegt wurde.", true)
			.en("Boss Killed", "Sends a message with the kill time when your slayer boss was killed.");
	public static final Option CHAT_COCOON = new Option("chat_cocoon", "Meldungen", "Chat", "Cocoon",
			"Schreibt eine Nachricht, wenn ein Boss oder Mob cocooned wurde (Primordial Belt / Bloodshot).", true)
			.en("Cocoon", "Sends a message when a boss or mob was cocooned (Primordial Belt / Bloodshot).");

	// Meldungen – Bildschirm
	/** Anzeigedauer der Popups in Sekunden, Index → {@link #alertSeconds()}. */
	private static final double[] ALERT_SECONDS = {1, 1.5, 2, 2.5, 3, 4};
	public static final Option ALERT_DURATION = Option.select("alert_duration", "Meldungen", "Bildschirm", null, "Anzeigedauer",
					"Wie lange eine Meldung in der Bildschirmmitte stehen bleibt. Kürzer hilft bei schnellen Bossphasen. "
							+ "Bis zu 3 Meldungen werden gleichzeitig untereinander angezeigt. Teure Drops und neue Bestzeiten bleiben etwas länger.",
					2, "1 s", "1,5 s", "2 s", "2,5 s", "3 s", "4 s")
			.en("Display Time", "How long an alert stays in the middle of the screen. Shorter helps with fast boss phases. "
					+ "Up to 3 alerts are shown at the same time, one below the other. Expensive drops and new personal bests stay a bit longer.")
			.choicesEn("1 s", "1.5 s", "2 s", "2.5 s", "3 s", "4 s");

	public static final Option ALERT_SIZE = Option.select("alert_size", "Meldungen", "Bildschirm", null, "Größe",
					"Wie groß die Meldungen auf dem Bildschirm sind. Verschieben kannst du sie oben mit \"Meldungen verschieben\" "
							+ "(dort ändert auch das Mausrad die Größe).",
					3, "50 %", "60 %", "75 %", "100 %", "125 %", "150 %", "175 %", "200 %")
			.en("Size", "How big the alerts are on screen. Move them with \"Move Alerts\" above "
					+ "(the mouse wheel there also changes the size).")
			.choicesEn("50 %", "60 %", "75 %", "100 %", "125 %", "150 %", "175 %", "200 %");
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

	public static final Option TITLE_SPAWN_SOON = new Option("title_spawn_soon", "Meldungen", "Bildschirm", "Boss spawnt gleich",
			"Zeigt \"Boss spawnt gleich!\" in der Bildschirmmitte an.", true)
			.en("Boss Spawning Soon", "Shows \"Boss spawning soon!\" in the middle of the screen.");
	public static final Option TITLE_SPAWN_SOON_COLOR = colorChoice(TITLE_SPAWN_SOON, "title_spawn_soon_color");
	public static final Option TITLE_SPAWN = new Option("title_spawn", "Meldungen", "Bildschirm", "Boss gespawnt",
			"Zeigt \"Boss gespawnt!\" in der Bildschirmmitte an.", true)
			.en("Boss Spawned", "Shows \"Boss spawned!\" in the middle of the screen.");
	public static final Option TITLE_SPAWN_COLOR = colorChoice(TITLE_SPAWN, "title_spawn_color");
	public static final Option TITLE_KILL = new Option("title_kill", "Meldungen", "Bildschirm", "Boss besiegt",
			"Zeigt \"Boss besiegt!\" mit der Killzeit in der Bildschirmmitte an.", true)
			.en("Boss Killed", "Shows \"Boss killed!\" with the kill time in the middle of the screen.");
	public static final Option TITLE_KILL_COLOR = colorChoice(TITLE_KILL, "title_kill_color");
	public static final Option TITLE_COCOON = new Option("title_cocoon", "Meldungen", "Bildschirm", "Cocoon",
			"Zeigt \"Boss cocooned!\" in der Bildschirmmitte an.", true)
			.en("Cocoon", "Shows \"Boss cocooned!\" in the middle of the screen.");
	public static final Option TITLE_COCOON_COLOR = colorChoice(TITLE_COCOON, "title_cocoon_color");
	public static final Option TITLE_GOAL = Option.select("goal_alert", "Statistik", "Session Ziele", GOALS, "Meldung: Ziel erreicht",
			"Wie \"Ziel erreicht!\" erscheint, wenn du ein Session Ziel schaffst: im Chat, als Popup in der Bildschirmmitte, "
					+ "beides oder gar nicht. (Die Zusammenfassung, wenn alle Ziele geschafft sind, ist eine eigene Einstellung.)",
			3, SHOW_MODES_DE)
			.en("Alert: Goal Reached", "How \"Goal reached!\" appears when you reach a session goal: in chat, as a popup in the middle "
					+ "of the screen, both or not at all. (The summary once all goals are reached is a separate setting.)")
			.choicesEn(SHOW_MODES_EN);
	public static final Option TITLE_GOAL_COLOR = colorChoice(TITLE_GOAL, "title_goal_color");

	// Meldungen – Buffs
	public static final Option BUFF_ALERT = new Option("buff_alert", "Meldungen", "Buffs", "Buff Erinnerung",
			"Warnt kurz bevor ein Buff ausläuft und wenn er abgelaufen ist. God Potion und Booster Cookie liest der Mod "
					+ "automatisch aus der Tab Liste.", true)
			.en("Buff Reminder", "Warns shortly before a buff runs out and when it has expired. God Potion and Booster Cookie "
					+ "are read automatically from the tab list.");
	public static final Option BUFF_GOD = new Option(BUFF_ALERT, "buff_god", "God Potion",
			"Erinnerung für die God Potion.", true)
			.en("God Potion", "Reminder for the God Potion.");
	public static final Option BUFF_COOKIE = new Option(BUFF_ALERT, "buff_cookie", "Booster Cookie",
			"Erinnerung für den Booster Cookie.", true)
			.en("Booster Cookie", "Reminder for the Booster Cookie.");
	public static final Option BUFF_WISP = new Option(BUFF_ALERT, "buff_wisp", "Wisp's Ice-Flavored Water",
			"Erinnerung für Wisp's Ice-Flavored Water (Blaze Slayer). Hypixel zeigt diesen Trank nicht in der Tab Liste. "
					+ "Der Mod merkt im Chat, wenn du ihn wirfst. Öffne beim ersten Mal kurz danach einmal \"/effects\", "
					+ "dann lernt der Mod, wie lange er hält. Ab dann reicht das Werfen. "
					+ "Öffnest du \"/effects\" später wieder, wird die Restzeit dort korrigiert.", true)
			.en("Wisp's Ice-Flavored Water", "Reminder for Wisp's Ice-Flavored Water (Blaze slayer). Hypixel doesn't show this potion "
					+ "in the tab list. The mod notices in chat when you splash it. The first time, open \"/effects\" once shortly "
					+ "afterwards so the mod learns how long it lasts. From then on, splashing it is enough. "
					+ "If you open \"/effects\" again later, the time left is corrected there.");
	public static final Option BUFF_GUMMY = new Option(BUFF_ALERT, "buff_gummy", "Gummy Polar Bear",
			"Erinnerung für den Gummy Polar Bear, im Spiel als Effekt \"Smoldering Polarization\" (Blaze Slayer, wirkt mit Habanero Tactics "
					+ "und der Slayer Waffe zusammen). "
					+ "Der Mod merkt im Chat, wenn du ihn isst. Öffne beim ersten Mal kurz danach einmal \"/effects\", "
					+ "dann lernt der Mod, wie lange er hält. Ab dann reicht das Essen.", true)
			.en("Gummy Polar Bear", "Reminder for the Gummy Polar Bear, shown in game as the effect \"Smoldering Polarization\" (Blaze slayer, "
					+ "works together with Habanero Tactics and the slayer weapon). "
					+ "The mod notices in chat when you eat it. The first time, open \"/effects\" once shortly afterwards "
					+ "so the mod learns how long it lasts. From then on, eating it is enough.");
	public static final Option BUFF_WARN_MINUTES = Option.number(BUFF_ALERT, "buff_warn_minutes", "Vorwarnung (Minuten)",
			"So viele Minuten vor dem Ablauf kommt die erste Erinnerung.", 10, 1, 120)
			.en("Early Warning (minutes)", "How many minutes before it runs out the first reminder comes.");
	public static final Option BUFF_ONLY_SLAYER = new Option(BUFF_ALERT, "buff_only_slayer", "Nur während Slayer",
			"Erinnert nur, wenn gerade eine Slayer Quest läuft. Verpasste Erinnerungen kommen beim nächsten Quest Start.", true)
			.en("Only During Slayer", "Only reminds you while a slayer quest is running. Missed reminders come at the next quest start.");
	public static final Option BUFF_COLOR = colorChoice(BUFF_ALERT, "buff_color");

	// Meldungen – Mayor
	public static final Option GEAR_WARN = new Option("gear_warn", "Meldungen", "Gear Helfer", "Warnung beim Quest Start",
			"Fehlt beim Quest Start ein Pflichtitem aus deiner Gear Liste, kommt \"AUSRÜSTUNG FEHLT!\" und eine Chatzeile mit allem, was fehlt.", true)
			.en("Warning at Quest Start", "If a required item from your gear list is missing when a quest starts, you get \"GEAR MISSING!\" and a chat line listing everything missing.");
	public static final Option GEAR_HUD = new Option("gear_hud", "Meldungen", "Gear Helfer", "Gear Kästchen beim Quest Start",
			"Zeigt beim Quest Start 10 Sekunden lang ein kleines Kästchen mit deiner Gear Liste (grün = dabei, rot = fehlt, grau = Optional fehlt). Verschieben im Overlay Editor.", true)
			.en("Gear Box at Quest Start", "Shows a small box with your gear list for 10 seconds when a quest starts (green = there, red = missing, grey = optional missing). Move it in the overlay editor.");
	public static final Option GEAR_PET_WARN = new Option("gear_pet_warn", "Meldungen", "Gear Helfer", "Pet Warnung",
			"Prüft kurz nach Quest Start und Boss Spawn, ob das Pet aus deiner Gear Liste draußen ist (Quest Pet bzw. Boss Pet). "
					+ "Setzt deine Pet Regel (Autopet) ein falsches Pet ein, kommt \"FALSCHES PET!\" und eine Chatzeile.", true)
			.en("Pet Warning", "Checks shortly after quest start and boss spawn whether the pet from your gear list is out (quest pet or boss pet). "
					+ "If your pet rule (Autopet) equips a wrong pet, you get \"WRONG PET!\" and a chat line.");
	public static final Option GEAR_HUD_WHEN =Option.select(GEAR_HUD, "gear_hud_when", "Wann anzeigen",
					"Bei jeder Slayer Quest oder nur bei der ersten Quest einer neuen Session dieses Slayers "
							+ "(nach Spielstart oder nachdem die Session im Profit Tracker beendet wurde).",
					0, "Bei jeder Quest", "Bei Session Start")
			.en("When to Show", "At every slayer quest or only at the first quest of a new session of this slayer "
					+ "(after starting the game or after the session was ended in the profit tracker).")
			.choicesEn("Every quest", "Session start");

	public static final Option MAYOR_ALERT = new Option("mayor_alert", "Meldungen", "Mayor", "Aatrox Meldung",
			"Meldet, wenn Aatrox (als Mayor oder Minister) mit Slayer Perks ins Amt kommt und wenn seine Perks enden.", true)
			.en("Aatrox Alert", "Alerts when Aatrox (as mayor or minister) takes office with slayer perks and when his perks end.");

	// Meldungen – Cocoon: welche Cocoons gemeldet werden (Chat, Bildschirm und Sound)
	public static final Option COCOON_BOSSES = new Option("cocoon_bosses", "Meldungen", "Cocoon", "Slayer Bosse",
			"Meldet, wenn dein Slayer Boss cocooned wurde (Primordial Belt).", true)
			.en("Slayer Bosses", "Reports when your slayer boss was cocooned (Primordial Belt).");
	public static final Option COCOON_MINIBOSSES = new Option("cocoon_minibosses", "Meldungen", "Cocoon", "Slayer Minibosse",
			"Meldet, wenn ein Slayer Miniboss cocooned wurde (z. B. Revenant Champion, Voidling Radical).", true)
			.en("Slayer Minibosses", "Reports when a slayer miniboss was cocooned (e.g. Revenant Champion, Voidling Radical).");
	public static final Option COCOON_MOBS = new Option("cocoon_mobs", "Meldungen", "Cocoon", "Auch normale Mobs",
			"Meldet auch normale Mobs, die cocooned wurden (Bloodshot Reforge).", true)
			.en("Normal Mobs Too", "Also reports normal mobs that were cocooned (Bloodshot reforge).");

	// Sounds
	public static final Option SOUND_SPAWN_SOON = new Option("sound_spawn_soon", "Sounds", "Boss", "Sound: Boss spawnt gleich",
			"Spielt einen leisen Ton, kurz bevor dein Slayer Boss erscheint.", false)
			.en("Sound: Boss Spawning Soon", "Plays a quiet sound shortly before your slayer boss spawns.");
	public static final Option SOUND_SPAWN = new Option("sound_spawn", "Sounds", "Boss", "Sound: Boss gespawnt",
			"Spielt einen Ton, wenn dein Slayer Boss erscheint.", true)
			.en("Sound: Boss Spawned", "Plays a sound when your slayer boss spawns.");
	public static final Option SOUND_KILL = new Option("sound_kill", "Sounds", "Boss", "Sound: Boss besiegt",
			"Spielt einen Ton, wenn dein Slayer Boss besiegt wurde.", true)
			.en("Sound: Boss Killed", "Plays a sound when your slayer boss was killed.");
	public static final Option SOUND_COCOON = new Option("sound_cocoon", "Sounds", "Cocoon", "Sound: Cocoon",
			"Spielt einen Ton, wenn ein Boss oder Mob cocooned wurde.", true)
			.en("Sound: Cocoon", "Plays a sound when a boss or mob was cocooned.");
	public static final Option SOUND_BUFF = new Option("sound_buff", "Sounds", "Buffs", "Sound: Buff läuft ab",
			"Spielt einen Ton bei der Buff Erinnerung.", true)
			.en("Sound: Buff Running Out", "Plays a sound with the buff reminder.");
	public static final Option SOUND_GOAL = new Option("sound_goal", "Sounds", "Session Ziele", "Sound: Ziel erreicht",
			"Spielt einen Ton, wenn du ein Session Ziel erreichst.", true)
			.en("Sound: Goal Reached", "Plays a sound when you reach a session goal.");

	// Sounds – Geräusche der Bosse und Mini-Bosse stummschalten
	/** Mob-Schlüssel (SlayerMobs.Mob.key) → Einstellung "stummschalten". */
	private static final Map<String, Option> MUTE_OPTIONS = new java.util.LinkedHashMap<>();
	public static final List<Option> MUTE_LIST = new java.util.ArrayList<>();

	static {
		for (io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerMobs.Mob m
				: io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerMobs.BOSSES) {
			addMute(m, "Bossgeräusche", "Alle Geräusche, die von " + m.display() + " kommen (auch fremde Bosse), sind stumm."
						+ summonsDe(m.key()),
					"All sounds coming from " + m.display() + " (other players' bosses too) are muted."
						+ summonsEn(m.key()));
		}
		for (io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerMobs.Mob m
				: io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerMobs.MINIBOSSES) {
			addMute(m, "Miniboss Geräusche", "Miniboss vom " + m.slayer() + ". Alle Geräusche, die von ihm kommen, sind stumm.",
					"Miniboss of the " + m.slayer() + ". All sounds coming from it are muted.");
		}
	}

	/** Helfer, die mit dem Boss zusammen stumm sind. */
	private static String summonsDe(String key) {
		return switch (key) {
			case "sven" -> " Seine Welpen bzw. Alpha Chiefs auch.";
			case "inferno" -> " Seine Dämonen Quazii und Typhoeus auch.";
			case "tarantula" -> " Die kleinen Spinnen in seiner Nähe auch.";
			default -> "";
		};
	}

	private static String summonsEn(String key) {
		return switch (key) {
			case "sven" -> " Its pups or Alpha Chiefs too.";
			case "inferno" -> " Its demons Quazii and Typhoeus too.";
			case "tarantula" -> " The small spiders near it too.";
			default -> "";
		};
	}

	private static void addMute(io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerMobs.Mob m, String section, String de, String en) {
		Option o = new Option("mute_" + m.key(), "Sounds", section, m.display(), de, false).en(m.display(), en);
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
	public static final Option DEBUG = new Option("debug_messages", "Debug", "Entwicklung", "Debug Log",
			"Schreibt alle Chatnachrichten bereinigt ins Log (latest.log). Hilft beim Anpassen der Erkennung.", false)
			.en("Debug Log", "Writes all chat messages (cleaned) to the log (latest.log). Helps with tuning the detection.");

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

	/** VORÜBERGEHEND (Test Modrinth Umbau 2026-12-19, Markierungen nur bei freier Sicht): gelber Rahmen bis zum Test. Danach entfernen. */
	public static final java.util.Set<Option> TEST_MARKED = java.util.Set.of(
			BH_HITBOX, BH_HIGHLIGHT, BH_MINIBOSS, BH_MARK_STYLE,
			EMAN_BEACON, EMAN_HEADS, REV_TNT, SVEN_PUPS, SVEN_POSSESSED, SVEN_TRACER, TARA_SPIDERS, TARA_EGGS,
			VAMP_ICHOR, VAMP_ICHOR_LINE, VAMP_SPRING, VAMP_SPRING_LINE, VAMP_STONEWRATH, VAMP_STONEWRATH_LINE);

	/** VORÜBERGEHEND: gelb umrandet = TEST_MARKED. */
	public static boolean testMarked(Option o) {
		return TEST_MARKED.contains(o);
	}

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
