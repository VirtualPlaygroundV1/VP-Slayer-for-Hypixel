package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.SlayerHistoryScreen.SlayerEntry;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.Format;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.LuckStats;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.RngMeter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

import java.math.BigDecimal;
import java.util.List;

/** Glücks-Meter (/slayer luck): erwartete gegen tatsächliche Drops und Pechsträhnen pro Item. */
public class SlayerLuckScreen extends SlayerPageScreen {
	private static final int ROW = 12;
	private boolean confirmReset = false;
	private long confirmUntil = 0;

	public SlayerLuckScreen(Screen parent) {
		super(parent);
	}

	@Override
	protected String title() {
		return Lang.t("hypixelslayer.home.luck_meter");
	}

	@Override
	protected String hint() {
		return Lang.t("hypixelslayer.home.expected_vs_actual_drops");
	}

	@Override
	protected String sidebarInfo(SlayerEntry e) {
		LuckStats.TypeLuck t = LuckStats.get(e.type());
		return Format.separators(t != null ? t.totalBosses() : 0) + Lang.t("hypixelslayer.cocoon.bosses_2");
	}

	@Override
	protected int content(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
		if (confirmReset && System.currentTimeMillis() > confirmUntil) confirmReset = false;
		String type = selected.type();
		RngMeter.Meter meter = RngMeter.meter(type);
		if (meter == null || meter.drops.isEmpty()) {
			Ui.draw(g, font, Lang.t("hypixelslayer.luck.drop_chances_not_known_yet"), Ui.REGULAR, x + 2, y, Ui.TEXT_MUTED);
			Ui.draw(g, font, Lang.t("hypixelslayer.luck.open_this_slayer_s_rng"), Ui.SMALL, x + 2, y + 13, Ui.TEXT_DIM);
			return y + 30;
		}
		LuckStats.TypeLuck t = LuckStats.get(type);
		List<LuckStats.Result> results = LuckStats.results(type);

		// ---------- Übersicht
		double sumExpected = 0;
		long sumDrops = 0, sumMeter = 0;
		for (LuckStats.Result r : results) {
			sumExpected += r.expected();
			sumDrops += r.drops();
			sumMeter += r.meterDrops();
		}
		int h = 26 + STAT_H + 8;
		Ui.box(g, x, y, w, h, 5, Ui.TILE, Ui.TILE_BORDER);
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.overview"), Ui.SEMIBOLD, x + 8, y + 8, Ui.TEXT);
		String since = t != null ? Lang.t("hypixelslayer.luck.since") + java.time.Instant.ofEpochMilli(t.since).atZone(java.time.ZoneId.systemDefault())
				.format(java.time.format.DateTimeFormatter.ofPattern(Lang.german() ? "dd.MM.yyyy" : "MM/dd/yyyy")) : "";
		Ui.draw(g, font, since, Ui.SMALL, x + 14 + Ui.width(font, Lang.t("hypixelslayer.carry.overview"), Ui.SEMIBOLD), y + 9, Ui.TEXT_MUTED);
		resetButton(g, type, x + w - 8, y + 6, mx, my);

		int sy = y + 26, gap = 6, fw = (w - 16 - gap * 3) / 4;
		statBox(g, x + 8, sy, fw, Lang.t("hypixelslayer.csv_export.bosses"), Format.separators(t != null ? t.totalBosses() : 0),
				Lang.t("hypixelslayer.luck.counted"), Ui.TEXT);
		statBox(g, x + 8 + (fw + gap), sy, fw, Lang.t("hypixelslayer.luck.rare_drops"), Format.separators(sumDrops),
				sumMeter > 0 ? "+" + sumMeter + Lang.t("hypixelslayer.luck.from_rng_meter") : Lang.t("hypixelslayer.luck.by_luck"), GOLD);
		statBox(g, x + 8 + (fw + gap) * 2, sy, fw, Lang.t("hypixelslayer.csv_export.expected"), decimal(sumExpected),
				t != null && t.magicFind > 0 ? Lang.t("hypixelslayer.luck.incl_magic_find") : Lang.t("hypixelslayer.luck.no_magic_find"), Ui.TEXT);
		double luck = sumExpected > 0 ? (sumDrops / sumExpected - 1) * 100 : Double.NaN;
		statBox(g, x + 8 + (fw + gap) * 3, sy, fw, Lang.t("hypixelslayer.luck.luck"), percent(luck),
				Double.isNaN(luck) ? "–" : luck >= 0 ? Lang.t("hypixelslayer.luck.above_average") : Lang.t("hypixelslayer.luck.below_average"),
				luckColor(luck));
		y += h + 8;

		// ---------- Tabelle pro Item
		int[] col = columns(x, w);
		y = infoCard(g, results, x, y, w, mx, my) + 8;

		Ui.draw(g, font, "Item", Ui.SMALL, col[0], y, Ui.TEXT_MUTED);
		header(g, Lang.t("hypixelslayer.luck.chance"), col[1], y, mx, my, Lang.t("hypixelslayer.luck.base_chance_per_boss_from"));
		header(g, "Drops", col[2], y, mx, my, Lang.t("hypixelslayer.luck.your_drops_by_luck_1"));
		header(g, Lang.t("hypixelslayer.csv_export.expected"), col[3], y, mx, my, Lang.t("hypixelslayer.luck.this_many_drops_would_be"));
		header(g, Lang.t("hypixelslayer.luck.luck"), col[4], y, mx, my, Lang.t("hypixelslayer.luck.drops_expected_1_100_twice"));
		header(g, Lang.t("hypixelslayer.luck.since_drop"), col[5], y, mx, my, Lang.t("hypixelslayer.luck.bosses_since_the_last_drop"));
		y += 11;
		g.fill(x, y, x + w, y + 1, Ui.PANEL_BORDER);
		y += 3;
		for (LuckStats.Result r : results) {
			boolean hover = hovered(mx, my, x, y - 1, w, ROW);
			if (hover) {
				Ui.fillRounded(g, x, y - 2, w, ROW, 2, 0xFF161B23);
				double per = r.bossesPerDrop(r.mfFactor());
				tooltip = r.name() + "\n"
						+ Lang.t("hypixelslayer.luck.from_tier") + r.minTier() + " · " + Format.separators(r.eligible()) + Lang.t("hypixelslayer.luck.eligible_bosses") + "\n"
						+ (per > 0 ? Lang.t("hypixelslayer.luck.on_average_every") + Format.separators(Math.round(per)) + Lang.t("hypixelslayer.cocoon.bosses_2") + "\n" : "")
						+ Lang.t("hypixelslayer.luck.chance_to_stay_dry_this")
						+ String.format(Format.locale(), "%.1f %%", r.dryChance() * 100)
						+ (r.meterDrops() > 0 ? "\n" + r.meterDrops() + Lang.t("hypixelslayer.luck.x_from_rng_meter_not") : "");
			}
			Ui.drawClipped(g, font, r.name(), Ui.SMALL, col[0], y, Ui.TEXT, col[1] - col[0] - 46);
			right(g, chance(r.chance()), col[1], y, Ui.TEXT_MUTED);
			right(g, r.drops() + (r.meterDrops() > 0 ? " +" + r.meterDrops() : ""), col[2], y, r.drops() > 0 ? GOLD : Ui.TEXT_MUTED);
			right(g, decimal(r.expected()), col[3], y, Ui.TEXT_MUTED);
			double l = r.luckPercent();
			right(g, r.expected() >= 0.05 ? percent(l) : "–", col[4], y, r.expected() >= 0.05 ? luckColor(l) : Ui.TEXT_DIM);
			// Pechsträhne rot, wenn nur noch wenige so lange gewartet hätten
			int dryColor = r.dryChance() < 0.1 ? RED : r.dryChance() < 0.3 ? GOLD : Ui.TEXT_MUTED;
			right(g, Format.separators(r.sinceLast()), col[5], y, dryColor);
			y += ROW;
		}
		return y + 6;
	}

	/** Spaltenüberschrift mit Erklärung beim Drüberfahren. */
	private void header(GuiGraphicsExtractor g, String s, int rightX, int y, int mx, int my, String help) {
		int w = Ui.width(font, s, Ui.SMALL);
		boolean hover = hovered(mx, my, rightX - w - 2, y - 2, w + 4, 11);
		Ui.draw(g, font, s, Ui.SMALL, rightX - w, y, hover ? Ui.TEXT : Ui.TEXT_MUTED);
		g.fill(rightX - w, y + 9, rightX, y + 10, hover ? Ui.CYAN : 0xFF3A4250);
		if (hover) tooltip = help;
	}

	// ------------------------------------------------------------------ Info-Kasten

	private static final String INFO_KEY = "luck_info_open";

	/** Aufklappbare Erklärung: was "Glück" bedeutet, wie gerechnet wird (mit echtem Beispiel) und worauf man achten sollte. */
	private int infoCard(GuiGraphicsExtractor g, List<LuckStats.Result> results, int x, int y, int w, int mx, int my) {
		boolean open = io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig.getNumber(INFO_KEY, 1) > 0;
		int tw = w - 20;

		// Inhalt als Zeilen: {Text, Stil-Kennung}; "h" = Zwischenüberschrift, "f" = Formel, "t" = Text
		List<String[]> blocks = new java.util.ArrayList<>();
		if (open) {
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.what_does_luck_show"), "h"});
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.how_much_more_or_less"), "t"});
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.how_it_is_calculated"), "h"});
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.1_chance_per_boss_chance"), "f"});
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.2_expected_eligible_bosses_chance"), "f"});
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.3_luck_drops_expected_1"), "f"});
			String example = example(results);
			if (example != null) {
				blocks.add(new String[] {Lang.t("hypixelslayer.luck.example_with_your_numbers"), "h"});
				blocks.add(new String[] {example, "t"});
			}
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.good_to_know"), "h"});
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.a_drop_counts_once_no"), "t"});
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.only_bosses_from_the_item"), "t"});
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.rng_meter_drops_are_not"), "t"});
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.the_value_fluctuates_a_lot"), "t"});
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.the_rng_meter_s_bonus"), "t"});
			blocks.add(new String[] {Lang.t("hypixelslayer.luck.hover_a_column_header_or"), "t"});
		}

		// Höhe berechnen
		List<Object[]> lines = new java.util.ArrayList<>();
		for (String[] b : blocks) {
			Ui.TextStyle style = b[1].equals("h") ? Ui.SEMIBOLD : Ui.SMALL;
			int color = b[1].equals("h") ? Ui.CYAN : b[1].equals("f") ? Ui.TEXT : Ui.TEXT_MUTED;
			if (b[1].equals("h") && !lines.isEmpty()) lines.add(null); // Abstand vor Überschriften
			for (String l : Ui.wrap(font, b[0], style, tw - (b[1].equals("f") ? 8 : 0))) {
				lines.add(new Object[] {l, style, color, b[1].equals("f") ? 8 : 0});
			}
		}
		int contentH = 0;
		for (Object[] l : lines) contentH += l == null ? 4 : 10;
		int h = 20 + (open ? contentH + 6 : 0);
		boolean headHover = hovered(mx, my, x, y, w, 20);
		Ui.box(g, x, y, w, h, 5, 0xFF101722, headHover ? Ui.TILE_BORDER_HOVER : 0xFF24344C);
		Ui.draw(g, font, Lang.t("hypixelslayer.luck.how_the_luck_meter_works"), Ui.SEMIBOLD, x + 8, y + 6, Ui.CYAN);
		String toggle = open ? Lang.t("hypixelslayer.luck.collapse") : Lang.t("hypixelslayer.luck.expand");
		Ui.draw(g, font, toggle, Ui.SMALL, x + w - 8 - Ui.width(font, toggle, Ui.SMALL), y + 7, headHover ? Ui.TEXT : Ui.TEXT_MUTED);
		if (headHover) addHotspot(g, x, y, w, 20, mx, my, () -> {
			io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig.setNumber(INFO_KEY, open ? 0 : 1);
			io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig.save();
		});

		int ly = y + 22;
		for (Object[] l : lines) {
			if (l == null) {
				ly += 4;
				continue;
			}
			Ui.draw(g, font, (String) l[0], (Ui.TextStyle) l[1], x + 10 + (int) l[3], ly, (int) l[2]);
			ly += 10;
		}
		return y + h;
	}

	/** Rechenbeispiel mit einem Item, das schon gedroppt ist (sonst mit dem häufigsten Item). */
	private String example(List<LuckStats.Result> results) {
		LuckStats.Result pick = null;
		for (LuckStats.Result r : results) {
			if (r.drops() > 0 && r.expected() >= 0.05 && (pick == null || r.expected() > pick.expected())) pick = r;
		}
		if (pick == null) {
			for (LuckStats.Result r : results) if (r.eligible() > 0 && (pick == null || r.chance() > pick.chance())) pick = r;
		}
		if (pick == null) return null;
		double perBoss = Math.min(1, pick.chance() / 100 * pick.mfFactor());
		int mf = (int) Math.round((pick.mfFactor() - 1) * 100);
		String luck = pick.expected() > 0 ? percent(pick.luckPercent()) : "–";
		return pick.name() + ": " + chance(pick.chance()) + " × " + decimal(pick.mfFactor())
				+ (mf > 0 ? " (" + mf + " Magic Find)" : "") + " = " + String.format(Format.locale(), "%.2f %%", perBoss * 100)
				+ Lang.t("hypixelslayer.luck.per_boss")
				+ Format.separators(pick.eligible()) + Lang.t("hypixelslayer.luck.bosses") + String.format(Format.locale(), "%.2f %%", perBoss * 100)
				+ " = " + decimal(pick.expected()) + Lang.t("hypixelslayer.luck.expected")
				+ pick.drops() + " Drops ÷ " + decimal(pick.expected()) + " − 1 = " + luck + ".";
	}

	/** Rechte Kanten der Spalten (Spalte 0 = linke Kante des Namens). */
	private static int[] columns(int x, int w) {
		int end = x + w - 4;
		return new int[] {x + 4, end - 250, end - 200, end - 145, end - 90, end};
	}

	private void right(GuiGraphicsExtractor g, String s, int rightX, int y, int color) {
		Ui.draw(g, font, s, Ui.SMALL, rightX - Ui.width(font, s, Ui.SMALL), y, color);
	}

	private static int luckColor(double luck) {
		if (Double.isNaN(luck)) return Ui.TEXT_MUTED;
		return luck >= 0 ? GREEN : RED;
	}

	private static String percent(double p) {
		if (Double.isNaN(p)) return "–";
		return (p >= 0 ? "+" : "") + String.format(Format.locale(), "%.0f %%", p);
	}

	private static String decimal(double d) {
		return String.format(Format.locale(), d >= 10 ? "%.0f" : "%.2f", d);
	}

	/** 0.001 → "0,001 %", 10 → "10 %". */
	private static String chance(double c) {
		String s = BigDecimal.valueOf(c).stripTrailingZeros().toPlainString();
		if (Lang.german()) s = s.replace('.', ',');
		return s + " %";
	}

	private void resetButton(GuiGraphicsExtractor g, String type, int right, int y, int mx, int my) {
		String label = confirmReset ? Lang.t("hypixelslayer.carry.really_delete") : Lang.t("hypixelslayer.cocoon.reset");
		int rw = Ui.width(font, label, Ui.SMALL) + 12;
		int rx = right - rw;
		boolean hover = hovered(mx, my, rx, y, rw, 15);
		Ui.box(g, rx, y, rw, 15, 4, confirmReset ? 0xFF3A1418 : (hover ? Ui.TILE_HOVER : 0xFF151A22),
				confirmReset ? 0xFFB33A48 : (hover ? Ui.TILE_BORDER_HOVER : Ui.TILE_BORDER));
		Ui.drawCentered(g, font, label, Ui.SMALL, rx + rw / 2, y + 4, confirmReset ? 0xFFFF8A96 : Ui.TEXT_MUTED, false);
		if (hover) addHotspot(g, rx, y, rw, 15, mx, my, () -> {
			if (confirmReset && System.currentTimeMillis() > confirmUntil - 3500) {
				LuckStats.reset(type);
				confirmReset = false;
			} else {
				confirmReset = true;
				confirmUntil = System.currentTimeMillis() + 4000;
			}
		});
	}
}
