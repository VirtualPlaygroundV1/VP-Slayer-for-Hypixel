package io.github.virtualplaygroundv1.hypixelslayer.client.export;

import io.github.virtualplaygroundv1.hypixelslayer.HypixelSlayer;
import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.ItemPriceSource;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SkyblockItems;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SlayerProfitTracker;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SlayerProfitTracker.Data;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SlayerProfitTracker.HistorySession;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SlayerProfitTracker.TrackedItem;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.UsedItemTracker;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.CocoonStats;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.KillStats;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.LuckStats;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerLevels;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerTracker;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * CSV-Export (/slayer export): Profit-Historie, Drops, Kill-Zeiten, Glücks-Meter und Cocoon-Bilanz als Tabellen für
 * Excel, LibreOffice oder Google Sheets. Deutsch: Semikolon und Dezimalkomma (öffnet in einem deutschen Excel direkt richtig),
 * Englisch: Komma und Dezimalpunkt. UTF-8 mit BOM, damit Excel Umlaute richtig anzeigt.
 * Jeder Export landet in einem eigenen Unterordner von config/hypixelslayer_export/.
 */
public final class CsvExport {
	private CsvExport() {}

	public static final Path ROOT = FabricLoader.getInstance().getConfigDir().resolve("hypixelslayer_export");

	/** Eine Tabelle: Kopfzeile und Zeilen. */
	private static final class Table {
		final List<String> header;
		final List<List<String>> rows = new ArrayList<>();

		Table(String... header) {
			this.header = List.of(header);
		}

		void add(Object... cells) {
			List<String> row = new ArrayList<>();
			for (Object c : cells) row.add(c == null ? "" : c.toString());
			rows.add(row);
		}
	}

	/** Exportiert alles und meldet das Ergebnis im Chat. @return der Ordner oder null bei einem Fehler */
	public static Path exportAll() {
		String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
		Path dir = ROOT.resolve(stamp);
		try {
			Files.createDirectories(dir);
			int rows = 0;
			rows += write(dir, Lang.t("hypixelslayer.csv_export.sessions_csv"), sessions());
			rows += write(dir, Lang.t("hypixelslayer.csv_export.drops_csv"), drops());
			rows += write(dir, Lang.t("hypixelslayer.csv_export.kill_times_csv"), killSummary());
			rows += write(dir, Lang.t("hypixelslayer.csv_export.kill_times_single_csv"), killSingle());
			rows += write(dir, Lang.t("hypixelslayer.csv_export.time_analysis_csv"), timeAnalysis());
			rows += write(dir, Lang.t("hypixelslayer.csv_export.luck_meter_csv"), luck());
			rows += write(dir, Lang.t("hypixelslayer.csv_export.cocoon_balance_csv"), cocoons());
			rows += write(dir, Lang.t("hypixelslayer.csv_export.slayer_levels_csv"), levels());
			rows += write(dir, Lang.t("hypixelslayer.csv_export.carries_csv"), carries());
			rows += write(dir, Lang.t("hypixelslayer.csv_export.carry_payments_csv"), carryPayments());
			HypixelSlayer.LOGGER.info("CSV Export: {} Zeilen nach {}", rows, dir);

			final int total = rows;
			SlayerTracker.chat(Component.literal(Lang.f("hypixelslayer.csv_export.csv_export_done_10_files", total))
					.withStyle(ChatFormatting.GREEN)
					.append(Component.literal(Lang.t("hypixelslayer.csv_export.open_folder"))
							.withStyle(s -> s.withColor(ChatFormatting.AQUA).withBold(true)
									.withClickEvent(new ClickEvent.OpenFile(dir.toAbsolutePath()))
									.withHoverEvent(new HoverEvent.ShowText(Component.literal(dir.toAbsolutePath().toString()))))));
			return dir;
		} catch (IOException e) {
			HypixelSlayer.LOGGER.warn("CSV Export fehlgeschlagen", e);
			SlayerTracker.chat(Component.literal(Lang.t("hypixelslayer.csv_export.csv_export_failed") + e.getMessage())
					.withStyle(ChatFormatting.RED));
			return null;
		}
	}

	// ------------------------------------------------------------------ Tabellen

	private static List<String> types() {
		List<String> out = new ArrayList<>();
		for (SlayerLevels.Slayer s : SlayerLevels.SLAYERS) out.add(s.type());
		return out;
	}

	private static Table sessions() {
		ItemPriceSource src = SlayerProfitTracker.priceSource();
		Table t = new Table("Slayer", "Session", Lang.t("hypixelslayer.csv_export.category"), "Start", Lang.t("hypixelslayer.csv_export.end"),
				Lang.t("hypixelslayer.csv_export.uptime_h"), Lang.t("hypixelslayer.csv_export.bosses"), Lang.t("hypixelslayer.csv_export.drop_value"),
				Lang.t("hypixelslayer.csv_export.spawn_costs"), Lang.t("hypixelslayer.csv_export.used_items"), "Profit",
				Lang.t("hypixelslayer.csv_export.profit_per_hour"), Lang.t("hypixelslayer.csv_export.price_source"));
		for (String type : types()) {
			for (HistorySession h : SlayerProfitTracker.history(type)) {
				Data d = h.data;
				double drops = 0, used = 0;
				for (Map.Entry<String, TrackedItem> e : d.items.entrySet()) drops += SlayerProfitTracker.itemValue(e.getKey(), e.getValue().totalAmount, src);
				for (Map.Entry<String, Long> e : d.usedItems.entrySet()) used += SlayerProfitTracker.itemValue(e.getKey(), e.getValue(), src);
				// In Coins; beim Vampire stehen die Spawn-Kosten in Motes in ihrer Spalte und zählen nicht zum Profit
				double profit = SlayerProfitTracker.coinProfit(d, src, h.category);
				double hours = d.getTotalUptime() / 3_600_000.0;
				t.add(h.type, h.number, h.category, date(h.start), date(h.end), dec(hours, 2), d.slayerCompletedCount,
						num(drops), num(-d.slayerSpawnCost), num(used), num(profit), hours > 0 ? num(profit / hours) : "", src.sellName());
			}
		}
		return t;
	}

	private static Table drops() {
		ItemPriceSource src = SlayerProfitTracker.priceSource();
		Table t = new Table("Slayer", "Session", Lang.t("hypixelslayer.csv_export.category"), "Start", "Item", "ID",
				Lang.t("hypixelslayer.csv_export.amount"), Lang.t("hypixelslayer.csv_export.value"), Lang.t("hypixelslayer.csv_export.type"));
		for (String type : types()) {
			for (HistorySession h : SlayerProfitTracker.history(type)) {
				for (Map.Entry<String, TrackedItem> e : h.data.items.entrySet()) {
					String name = SkyblockItems.COIN.equals(e.getKey()) ? Lang.t("hypixelslayer.csv_export.mob_kill_coins") : SkyblockItems.displayName(e.getKey());
					t.add(h.type, h.number, h.category, date(h.start), name, e.getKey(), e.getValue().totalAmount,
							num(SlayerProfitTracker.itemValue(e.getKey(), e.getValue().totalAmount, src)), "Drop");
				}
				for (Map.Entry<String, Long> e : h.data.usedItems.entrySet()) {
					String name = UsedItemTracker.ITEMS.getOrDefault(e.getKey(), SkyblockItems.displayName(e.getKey()));
					t.add(h.type, h.number, h.category, date(h.start), name, e.getKey(), e.getValue(),
							num(-SlayerProfitTracker.itemValue(e.getKey(), e.getValue(), src)), Lang.t("hypixelslayer.csv_export.used"));
				}
			}
		}
		return t;
	}

	private static Table killSummary() {
		Table t = new Table(Lang.t("hypixelslayer.csv_export.category"), "Kills", Lang.t("hypixelslayer.csv_export.best_s"), Lang.t("hypixelslayer.csv_export.best_on"),
				Lang.t("hypixelslayer.csv_export.avg_all_s"), Lang.t("hypixelslayer.csv_export.avg_recent_s"), Lang.t("hypixelslayer.csv_export.median_recent_s"),
				Lang.t("hypixelslayer.csv_export.recent_count"));
		for (String type : types()) {
			for (Map.Entry<String, KillStats.Stats> e : KillStats.forType(type)) {
				KillStats.Stats s = e.getValue();
				t.add(e.getKey(), s.count, dec(s.best, 2), date(s.bestAt), dec(s.average(), 2), dec(s.recentAverage(), 2),
						dec(s.recentMedian(), 2), s.recent.size());
			}
		}
		return t;
	}

	/** Zeitanalyse: pro analysiertem Kill die Sekunden je Phase. */
	private static Table timeAnalysis() {
		var phases = io.github.virtualplaygroundv1.hypixelslayer.client.slayer.TimeAnalysis.Phase.values();
		List<String> header = new ArrayList<>(List.of(Lang.t("hypixelslayer.csv_export.category"), Lang.t("hypixelslayer.csv_export.no_1_oldest"),
				Lang.t("hypixelslayer.csv_export.kill_time_s")));
		for (var p : phases) header.add(p.label() + " (s)");
		header.add(Lang.t("hypixelslayer.csv_export.damage_s"));
		Table t = new Table(header.toArray(new String[0]));
		for (Map.Entry<String, io.github.virtualplaygroundv1.hypixelslayer.client.slayer.TimeAnalysis.Stats> e
				: io.github.virtualplaygroundv1.hypixelslayer.client.slayer.TimeAnalysis.all().entrySet()) {
			var recent = e.getValue().recent;
			for (int i = 0; i < recent.size(); i++) {
				var f = recent.get(i);
				List<Object> row = new ArrayList<>(List.of(e.getKey(), i + 1, dec(f.total, 2)));
				for (var p : phases) row.add(dec(f.get(p), 2));
				row.add(f.dps() > 0 ? Math.round(f.dps()) : "");
				t.add(row.toArray());
			}
		}
		return t;
	}

	private static Table killSingle() {
		Table t = new Table(Lang.t("hypixelslayer.csv_export.category"), Lang.t("hypixelslayer.csv_export.no_1_oldest"), Lang.t("hypixelslayer.csv_export.kill_time_s"));
		for (String type : types()) {
			for (Map.Entry<String, KillStats.Stats> e : KillStats.forType(type)) {
				List<Double> recent = e.getValue().recent;
				for (int i = 0; i < recent.size(); i++) t.add(e.getKey(), i + 1, dec(recent.get(i), 2));
			}
		}
		return t;
	}

	private static Table luck() {
		Table t = new Table("Slayer", "Item", Lang.t("hypixelslayer.csv_export.chance"), Lang.t("hypixelslayer.csv_export.from_tier"),
				Lang.t("hypixelslayer.csv_export.eligible_bosses"), "Drops", Lang.t("hypixelslayer.csv_export.rng_meter_drops"),
				Lang.t("hypixelslayer.csv_export.expected"), Lang.t("hypixelslayer.csv_export.luck"), Lang.t("hypixelslayer.csv_export.since_drop_bosses"),
				Lang.t("hypixelslayer.csv_export.chance_to_stay_dry_this"));
		for (String type : types()) {
			for (LuckStats.Result r : LuckStats.results(type)) {
				double luck = r.luckPercent();
				t.add(type, r.name(), dec(r.chance(), 4), r.minTier(), r.eligible(), r.drops(), r.meterDrops(), dec(r.expected(), 3),
						// wie im Menü: unter 0,05 erwarteten Drops noch keine Aussage
						Double.isNaN(luck) || r.expected() < 0.05 ? "" : dec(luck, 1), r.sinceLast(), dec(r.dryChance() * 100, 2));
			}
		}
		return t;
	}

	private static Table cocoons() {
		Table t = new Table(Lang.t("hypixelslayer.csv_export.category"), Lang.t("hypixelslayer.csv_export.bosses"), "Cocoons", Lang.t("hypixelslayer.csv_export.cocoon_rate"),
				Lang.t("hypixelslayer.csv_export.saved_coins"), Lang.t("hypixelslayer.csv_export.saved_time_h"), Lang.t("hypixelslayer.csv_export.avg_mob_phase_s"));
		for (String type : types()) {
			for (Map.Entry<String, CocoonStats.Stats> e : CocoonStats.forType(type)) {
				CocoonStats.Stats s = e.getValue();
				double sec = s.savedSeconds();
				t.add(e.getKey(), s.bosses, s.cocoons, dec(s.rate() * 100, 2), num(s.savedCoins), sec > 0 ? dec(sec / 3600, 2) : "",
						s.averageMobPhase() > 0 ? dec(s.averageMobPhase(), 1) : "");
			}
		}
		return t;
	}

	private static Table levels() {
		Table t = new Table("Slayer", "Level", Lang.t("hypixelslayer.csv_export.max_level"), Lang.t("hypixelslayer.csv_export.total_xp"),
				Lang.t("hypixelslayer.csv_export.xp_to_next_level"));
		for (SlayerLevels.Slayer s : SlayerLevels.SLAYERS) {
			SlayerLevels.State st = SlayerLevels.state(s.type());
			if (st.level < 0) continue;
			long total = st.totalXp(s);
			t.add(s.type(), st.level, s.maxLevel(), total >= 0 ? total : "", st.maxed(s) ? "MAX" : st.xpToNext >= 0 ? st.xpToNext : "");
		}
		return t;
	}

	private static Table carries() {
		Table t = new Table(Lang.t("hypixelslayer.csv_export.customer"), Lang.t("hypixelslayer.csv_export.category"), Lang.t("hypixelslayer.csv_export.ordered"), Lang.t("hypixelslayer.csv_export.done"),
				Lang.t("hypixelslayer.csv_export.amount_2"), "Start", Lang.t("hypixelslayer.csv_export.end"), Lang.t("hypixelslayer.csv_export.avg_kill_time_s"), Lang.t("hypixelslayer.csv_export.status"));
		for (io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager.Record r : io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager.history()) {
			t.add(r.customer, r.category, r.amount, r.done, num(r.total), date(r.start), date(r.end), dec(r.avgKill, 2), Lang.t("hypixelslayer.csv_export.finished"));
		}
		for (io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager.Customer c : io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager.customers()) {
			for (io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager.Order o : c.orders) {
				t.add(c.name, o.category, o.requested, o.done, num(o.total()), date(o.createdAt), "", dec(c.avgKill(), 2), Lang.t("hypixelslayer.csv_export.running"));
			}
		}
		return t;
	}

	private static Table carryPayments() {
		Table t = new Table(Lang.t("hypixelslayer.csv_export.date"), Lang.t("hypixelslayer.csv_export.customer"), Lang.t("hypixelslayer.csv_export.amount_2"), Lang.t("hypixelslayer.csv_export.type"));
		for (io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager.Payment p : io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager.payments()) {
			t.add(date(p.at), p.customer, num(p.amount), p.trade ? Lang.t("hypixelslayer.csv_export.trade") : Lang.t("hypixelslayer.csv_export.manual"));
		}
		return t;
	}

	// ------------------------------------------------------------------ Schreiben und Formate

	private static boolean german() {
		return Lang.german();
	}

	private static char separator() {
		return german() ? ';' : ',';
	}

	/** @return Anzahl Datenzeilen */
	private static int write(Path dir, String name, Table table) throws IOException {
		try (Writer w = Files.newBufferedWriter(dir.resolve(name), StandardCharsets.UTF_8)) {
			w.write('﻿'); // BOM: Excel erkennt UTF-8 (Umlaute)
			writeRow(w, table.header);
			for (List<String> row : table.rows) writeRow(w, row);
		}
		return table.rows.size();
	}

	private static void writeRow(Writer w, List<String> cells) throws IOException {
		char sep = separator();
		for (int i = 0; i < cells.size(); i++) {
			if (i > 0) w.write(sep);
			w.write(escape(cells.get(i), sep));
		}
		w.write("\r\n");
	}

	private static String escape(String s, char sep) {
		if (s.indexOf(sep) >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0) return '"' + s.replace("\"", "\"\"") + '"';
		return s;
	}

	/** Ganze Zahl ohne Tausendertrennzeichen (damit Tabellenprogramme sie als Zahl erkennen). */
	private static String num(double v) {
		return String.valueOf(Math.round(v));
	}

	/** Kommazahl im Format der Spielsprache (ohne Tausendertrennzeichen); leer bei unbekannten Werten (NaN oder -1). */
	private static String dec(double v, int digits) {
		if (Double.isNaN(v) || v == -1) return "";
		return String.format(german() ? Locale.GERMAN : Locale.US, "%." + digits + "f", v);
	}

	private static String date(long millis) {
		if (millis <= 0) return "";
		DateTimeFormatter f = DateTimeFormatter.ofPattern(german() ? "dd.MM.yyyy HH:mm" : "yyyy-MM-dd HH:mm");
		return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(f);
	}
}
