package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.SlayerHistoryScreen.SlayerEntry;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.Format;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.RngMeter;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerLevels;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerLevels.Plan;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerLevels.Slayer;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerLevels.State;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/**
 * Slayer-Level-Prognose (/slayer level): links Level bzw. fehlende XP pro Slayer, rechts oben die Übersicht bis zum
 * nächsten Level, darunter die Werte pro Tier und ein Level-Guide (XP und Bosse pro Level und Tier).
 */
public class SlayerLevelScreen extends SlayerPageScreen {
	private static final int ROW = 12;
	private static final int BAR_TRACK = 0xC01A202A;

	public SlayerLevelScreen(Screen parent) {
		super(parent);
	}

	@Override
	protected String title() {
		return Lang.t("hypixelslayer.home.level_forecast");
	}

	@Override
	protected String hint() {
		return Lang.t("hypixelslayer.level.bosses_costs_and_time_until");
	}

	@Override
	protected String sidebarInfo(SlayerEntry e) {
		Slayer s = SlayerLevels.byType(e.type());
		if (s == null) return "";
		State st = SlayerLevels.state(s.type());
		if (st.level < 0) return Lang.t("hypixelslayer.guide.level_unknown");
		if (st.maxed(s)) return "LVL " + st.level + " · MAX";
		if (st.xpToNext > 0) return "LVL " + st.level + " · " + Format.fixedShort(st.xpToNext) + Lang.t("hypixelslayer.level.left");
		return "LVL " + st.level;
	}

	@Override
	protected int content(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
		Slayer s = SlayerLevels.byType(selected.type());
		if (s == null) return y;
		State st = SlayerLevels.state(s.type());
		int tier = SlayerLevels.overviewTier(s);
		y = overview(g, s, st, tier, x, y, w) + 8;
		y = tierTable(g, s, x, y, w, mx, my) + 10;
		y = levelGuide(g, s, st, x, y, w, mx, my);
		return y + 4;
	}

	// ------------------------------------------------------------------ Übersicht

	private int overview(GuiGraphicsExtractor g, Slayer s, State st, int tier, int x, int y, int w) {
		boolean known = st.level >= 0;
		boolean maxed = known && st.maxed(s);
		int h = 26 + 10 + STAT_H + (maxed || !known ? 8 : 24);
		Ui.box(g, x, y, w, h, 5, 0xFF14223A, Ui.TILE_ACTIVE_BORDER);

		String title = !known ? Lang.t("hypixelslayer.level.slayer_level_unknown")
				: maxed ? "Slayer Level " + st.level + " (MAX)" : "Slayer Level " + st.level + " → " + (st.level + 1);
		Ui.draw(g, font, title, Ui.SEMIBOLD, x + 8, y + 8, Ui.TEXT);
		String tierLabel = Lang.t("hypixelslayer.level.calculated_with_tier") + SlayerLevels.roman(tier);
		Ui.draw(g, font, tierLabel, Ui.SMALL, x + w - 8 - Ui.width(font, tierLabel, Ui.SMALL), y + 9, Ui.TEXT_MUTED);

		// Fortschrittsbalken zum nächsten Level
		int barY = y + 22;
		Ui.fillRounded(g, x + 8, barY, w - 16, 4, 2, BAR_TRACK);
		if (known) {
			double frac = 1;
			if (!maxed) {
				long from = s.xpFor(st.level), to = s.xpFor(st.level + 1);
				long total = st.totalXp(s);
				frac = st.xpToNext >= 0 && to > from ? Math.max(0, Math.min(1, (total - from) / (double) (to - from))) : 0;
			}
			int filled = (int) Math.round((w - 16) * frac);
			if (filled > 0) Ui.fillRounded(g, x + 8, barY, filled, 4, 2, maxed ? GREEN : Ui.CYAN);
		}

		int sy = y + 36, gap = 6, fw = (w - 16 - gap * 3) / 4;
		String category = SlayerLevels.category(s, tier);
		if (!known) {
			Ui.draw(g, font, Lang.t("hypixelslayer.level.open_the_slayer_menu_at"), Ui.SMALL, x + 8, sy + 2, Ui.TEXT_MUTED);
			Ui.draw(g, font, Lang.t("hypixelslayer.level.so_the_mod_knows_your"), Ui.SMALL, x + 8, sy + 13, Ui.TEXT_MUTED);
			Ui.draw(g, font, Lang.t("hypixelslayer.level.the_level_guide_below_works"), Ui.SMALL, x + 8, sy + 24, Ui.TEXT_DIM);
		} else if (maxed) {
			boolean[] measured = {false};
			long per = SlayerLevels.xpPerBoss(s, category, measured);
			double sec = SlayerLevels.secondsPerBoss(category);
			statBox(g, x + 8, sy, fw, "Level", st.level + " (MAX)", Lang.t("hypixelslayer.level.reached"), GREEN);
			statBox(g, x + 8 + (fw + gap), sy, fw, Lang.t("hypixelslayer.csv_export.total_xp"), Format.fixedShort(s.xpFor(s.maxLevel())) + "+",
					Lang.t("hypixelslayer.level.for_max_level"), Ui.TEXT);
			statBox(g, x + 8 + (fw + gap) * 2, sy, fw, Lang.t("hypixelslayer.level.xp_per_boss"), per > 0 ? Format.separators(per) : "–",
					"Tier " + SlayerLevels.roman(tier) + (measured[0] ? Lang.t("hypixelslayer.level.measured") : Lang.t("hypixelslayer.level.base")), Ui.TEXT);
			statBox(g, x + 8 + (fw + gap) * 3, sy, fw, Lang.t("hypixelslayer.level.xp_per_hour"),
					per > 0 && sec > 0 ? Format.fixedShort(per * 3600 / sec) : "–", Lang.t("hypixelslayer.level.from_profit_tracker"), GOLD);
		} else {
			long xp = st.xpToNext >= 0 ? st.xpToNext : s.xpFor(st.level + 1) - s.xpFor(st.level);
			Plan p = SlayerLevels.plan(s, category, xp);
			statBox(g, x + 8, sy, fw, Lang.t("hypixelslayer.level.xp_left"), Format.separators(xp),
					st.xpToNext >= 0 ? Lang.t("hypixelslayer.level.until_lvl") + (st.level + 1) : Lang.t("hypixelslayer.level.full_level_rest_unknown"), Ui.TEXT);
			statBox(g, x + 8 + (fw + gap), sy, fw, Lang.t("hypixelslayer.level.bosses_to_level_up"),
					p.bosses() >= 0 ? Format.separators(p.bosses()) : "–",
					p.xpPerBoss() > 0 ? Format.separators(p.xpPerBoss()) + Lang.t("hypixelslayer.level.xp_boss") + (p.measured() ? "" : io.github.virtualplaygroundv1.hypixelslayer.client.slayer.MayorInfo.slayerXpBuff() && !s.type().startsWith("Riftstalker") ? Lang.t("hypixelslayer.level.base_aatrox") : Lang.t("hypixelslayer.level.base_2")) : "", Ui.CYAN);
			long cost = SlayerLevels.spawnCost(s, tier);
			statBox(g, x + 8 + (fw + gap) * 2, sy, fw, Lang.t("hypixelslayer.csv_export.spawn_costs"), p.cost() >= 0 ? Format.fixedShort(p.cost()) : "–",
					cost > 0 ? Format.fixedShort(cost) + currency(s) + Lang.t("hypixelslayer.carry.per_boss") : Lang.t("hypixelslayer.level.start_tier_once"), GOLD);
			double sec = SlayerLevels.secondsPerBoss(category);
			statBox(g, x + 8 + (fw + gap) * 3, sy, fw, Lang.t("hypixelslayer.level.time_to_level_up"),
					p.seconds() > 0 ? RngMeter.hoursMinutes(p.seconds()) : "–",
					sec > 0 ? "Ø " + SlayerTracker.seconds(sec) + Lang.t("hypixelslayer.carry.per_boss") : Lang.t("hypixelslayer.level.no_data_yet"), GREEN);

			// Bis zum Max-Level
			long toMax = s.xpFor(s.maxLevel()) - st.totalXp(s);
			Plan pm = SlayerLevels.plan(s, category, toMax);
			String line = Lang.t("hypixelslayer.level.until_max_level_lvl") + s.maxLevel() + "): " + Format.separators(toMax) + " XP"
					+ (pm.bosses() > 0 ? " · " + Format.separators(pm.bosses()) + Lang.t("hypixelslayer.cocoon.bosses_2") : "")
					+ (pm.seconds() > 0 ? " · ≈ " + RngMeter.hoursMinutes(pm.seconds()) : "")
					+ (pm.cost() > 0 ? " · " + Format.fixedShort(pm.cost()) + currency(s) : "");
			Ui.drawClipped(g, font, line, Ui.SMALL, x + 8, y + h - 16, Ui.TEXT_MUTED, w - 16);
		}
		return y + h;
	}

	// ------------------------------------------------------------------ Werte pro Tier

	private int tierTable(GuiGraphicsExtractor g, Slayer s, int x, int y, int w, int mx, int my) {
		Ui.draw(g, font, Lang.t("hypixelslayer.level.per_boss_by_tier"), Ui.SEMIBOLD, x + 2, y, Ui.CYAN);
		y += 13;
		int[] col = {x + 4, x + w * 30 / 100, x + w * 48 / 100, x + w * 66 / 100, x + w * 83 / 100, x + w - 4};
		Ui.draw(g, font, "Tier", Ui.SMALL, col[0], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.level.base_xp"), col[1], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.level.your_xp"), col[2], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.level.cost"), col[3], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.level.time_boss"), col[4], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.level.xp_hour"), col[5], y, Ui.TEXT_MUTED);
		y += 11;
		g.fill(x, y, x + w, y + 1, Ui.PANEL_BORDER);
		y += 3;
		for (int t = 1; t <= s.maxTier(); t++) {
			String category = SlayerLevels.category(s, t);
			boolean[] measured = {false};
			long per = SlayerLevels.xpPerBoss(s, category, measured);
			long cost = SlayerLevels.spawnCost(s, t);
			double sec = SlayerLevels.secondsPerBoss(category);
			if (hovered(mx, my, x, y - 1, w, ROW)) {
				Ui.fillRounded(g, x, y - 2, w, ROW, 2, 0xFF161B23);
				tooltip = category + "\n" + Lang.t("hypixelslayer.level.base_xp_2") + s.bossXp()[t - 1]
						+ (measured[0] ? "\n" + Lang.t("hypixelslayer.level.your_measured_xp") + Format.separators(per) : "")
						+ (cost > 0 ? "\n" + Lang.t("hypixelslayer.level.cost_per_xp") + String.format(Format.locale(), "%.1f", cost / (double) per) + currency(s) : "");
			}
			Ui.draw(g, font, "Tier " + SlayerLevels.roman(t), Ui.SMALL, col[0], y, Ui.TEXT);
			right(g, Format.separators(s.bossXp()[t - 1]), col[1], y, Ui.TEXT_MUTED);
			right(g, measured[0] ? Format.separators(per) : "–", col[2], y, measured[0] ? Ui.TEXT : Ui.TEXT_DIM);
			right(g, cost > 0 ? Format.fixedShort(cost) : "–", col[3], y, cost > 0 ? GOLD : Ui.TEXT_DIM);
			right(g, sec > 0 ? SlayerTracker.seconds(sec) : "–", col[4], y, sec > 0 ? Ui.TEXT : Ui.TEXT_DIM);
			right(g, sec > 0 && per > 0 ? Format.fixedShort(per * 3600 / sec) : "–", col[5], y, sec > 0 ? GREEN : Ui.TEXT_DIM);
			y += ROW;
		}
		return y;
	}

	// ------------------------------------------------------------------ Level-Guide

	private int levelGuide(GuiGraphicsExtractor g, Slayer s, State st, int x, int y, int w, int mx, int my) {
		Ui.draw(g, font, Lang.t("hypixelslayer.level.level_guide_bosses_per_level"), Ui.SEMIBOLD, x + 2, y, Ui.CYAN);
		y += 13;
		int tiers = s.maxTier();
		int[] col = new int[3 + tiers];
		col[0] = x + 4;
		col[1] = x + w * 30 / 100;
		col[2] = x + w * 47 / 100;
		int tierStart = x + w * 47 / 100, tierW = (x + w - 4 - tierStart) / tiers;
		for (int t = 1; t <= tiers; t++) col[2 + t] = tierStart + tierW * t;

		Ui.draw(g, font, "Level", Ui.SMALL, col[0], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.level.total_xp"), col[1], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.level.level_xp"), col[2], y, Ui.TEXT_MUTED);
		for (int t = 1; t <= tiers; t++) right(g, "T" + SlayerLevels.roman(t), col[2 + t], y, Ui.TEXT_MUTED);
		y += 11;
		g.fill(x, y, x + w, y + 1, Ui.PANEL_BORDER);
		y += 3;

		for (int lvl = 1; lvl <= s.maxLevel(); lvl++) {
			long total = s.xpFor(lvl);
			long step = total - s.xpFor(lvl - 1);
			boolean reached = st.level >= lvl;
			boolean next = st.level >= 0 && lvl == st.level + 1;
			if (next) Ui.fillRounded(g, x, y - 2, w, ROW, 2, 0xFF14223A);
			if (hovered(mx, my, x, y - 1, w, ROW)) {
				if (!next) Ui.fillRounded(g, x, y - 2, w, ROW, 2, 0xFF161B23);
				tooltip = guideTooltip(s, lvl, step, total);
			}
			int color = next ? Ui.TEXT : reached ? Ui.TEXT_DIM : Ui.TEXT_MUTED;
			Ui.draw(g, font, "LVL " + lvl + (reached ? Lang.t("hypixelslayer.level.reached_2") : next ? Lang.t("hypixelslayer.level.next") : ""),
					Ui.SMALL, col[0], y, next ? Ui.CYAN : reached ? GREEN : Ui.TEXT_MUTED);
			right(g, Format.separators(total), col[1], y, color);
			right(g, Format.separators(step), col[2], y, color);
			for (int t = 1; t <= tiers; t++) {
				long per = s.bossXp()[t - 1];
				right(g, Format.separators((long) Math.ceil(step / (double) per)), col[2 + t], y, color);
			}
			y += ROW;
		}
		y += 4;
		for (String line : Ui.wrap(font, Lang.t("hypixelslayer.level.bosses_with_base_xp_without"), Ui.SMALL, w)) {
			Ui.draw(g, font, line, Ui.SMALL, x, y, Ui.TEXT_DIM);
			y += 10;
		}
		return y;
	}

	/** Vampire (Rift) kostet Motes, alle anderen Slayer Coins. */
	private static String currency(Slayer s) {
		return io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions.isVampire(SlayerLevels.category(s, 1)) ? " Motes" : " Coins";
	}

	private String guideTooltip(Slayer s, int lvl, long step, long total) {
		StringBuilder sb = new StringBuilder("LVL " + lvl + ": " + Format.separators(step) + " XP ("
				+ Format.separators(total) + Lang.t("hypixelslayer.level.total"));
		for (int t = 1; t <= s.maxTier(); t++) {
			String category = SlayerLevels.category(s, t);
			long base = s.bossXp()[t - 1];
			long bosses = (long) Math.ceil(step / (double) base);
			long fromZero = (long) Math.ceil(total / (double) base);
			long cost = SlayerLevels.spawnCost(s, t);
			double sec = SlayerLevels.secondsPerBoss(category);
			sb.append("\nTier ").append(SlayerLevels.roman(t)).append(": ").append(Format.separators(bosses)).append(Lang.t("hypixelslayer.cocoon.bosses_2"));
			if (sec > 0) sb.append(" · ≈ ").append(RngMeter.hoursMinutes(sec * bosses));
			if (cost > 0) sb.append(" · ").append(Format.fixedShort(cost * (double) bosses)).append(currency(s));
			sb.append(Lang.t("hypixelslayer.level.from_lvl_0")).append(Format.separators(fromZero)).append(")");
		}
		return sb.toString();
	}

	private void right(GuiGraphicsExtractor g, String s, int rightX, int y, int color) {
		Ui.draw(g, font, s, Ui.SMALL, rightX - Ui.width(font, s, Ui.SMALL), y, color);
	}
}
