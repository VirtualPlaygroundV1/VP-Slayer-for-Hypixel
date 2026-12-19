package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.guide.Guide;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.TimeAnalysis;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;
import java.util.Locale;

/**
 * Slayer-Guide, Unterseite B "Kampfzeitleiste": der ganze Kampf als Balken von 100 % bis 0 % Leben, farbig nach Phase.
 * Klick auf eine Phase zeigt Erklärung, Tipps und deine eigene Zeit in dieser Phase (Zeitanalyse).
 */
public class GuideTimelineScreen extends GuideBase {
	private int selected;

	public GuideTimelineScreen(Screen parent, String type, int tier, int selected) {
		super(parent, type, tier);
		this.selected = Math.max(0, selected);
	}

	@Override
	String title() {
		Guide.Slayer s = slayer();
		return Lang.t("hypixelslayer.fight_preview.fight_timeline") + (s != null ? " · " + s.shortName : "");
	}

	@Override
	void topButtons(GuiGraphicsExtractor g, int rightX, int py, int mx, int my) {
		int x = SlayerPageScreen.drawTopButton(g, font, hotspots, "Coach", rightX, py, mx, my,
				() -> minecraft.gui.setScreen(new GuideCoachScreen(parent, type, tier)));
		// PROTOTYP: animierte Kampfvorschau
		SlayerPageScreen.drawTopButton(g, font, hotspots, Lang.t("hypixelslayer.fight_preview.fight_preview"), x - 4, py, mx, my,
				() -> minecraft.gui.setScreen(new FightPreviewScreen(parent, type, tier)));
	}

	@Override
	void onSlayerChanged() {
		selected = 0;
	}

	@Override
	void body(GuiGraphicsExtractor g, int px, int top, int pw, int ph, int mx, int my) {
		Guide.Tier t = tierData();
		int x = px + 12, w = pw - 24, y = top + 8;
		slayerChips(g, x, y, w, mx, my);
		y += 22;
		Ui.draw(g, font, Lang.t("hypixelslayer.fight_preview.tier"), Ui.SMALL, x, y + 3, Ui.TEXT_MUTED);
		tierPills(g, x + 32, y, mx, my);
		y += 22;
		if (t == null || t.phases.isEmpty()) {
			Ui.draw(g, font, Lang.t("hypixelslayer.guide_timeline.no_phases_for_this_tier"), Ui.REGULAR, x, y, Ui.TEXT_MUTED);
			return;
		}
		if (selected >= t.phases.size()) selected = 0;
		Ui.draw(g, font, Lang.t("hypixelslayer.guide_timeline.100_health"), Ui.SMALL, x, y, Ui.TEXT_DIM);
		String end = "0 %";
		Ui.draw(g, font, end, Ui.SMALL, x + w - Ui.width(font, end, Ui.SMALL), y, Ui.TEXT_DIM);
		y += 11;
		phaseBar(g, t.phases, x, y, w, 26, selected, mx, my, i -> selected = i);
		y += 32;
		// Legende
		int lx = x;
		String[][] legend = {{"damage", Lang.t("hypixelslayer.boss_helper.damage")}, {"shield", Lang.t("hypixelslayer.guide_base.shield_mechanic")},
				{"immune", Lang.t("hypixelslayer.guide_timeline.invulnerable")}, {"danger", Lang.t("hypixelslayer.guide_base.danger")}};
		for (String[] l : legend) {
			Ui.fillRounded(g, lx, y + 1, 7, 7, 2, kindColor(l[0]));
			Ui.draw(g, font, l[1], Ui.SMALL, lx + 10, y, Ui.TEXT_MUTED);
			lx += 10 + Ui.width(font, l[1], Ui.SMALL) + 12;
		}
		y += 16;

		// Links: ausgewählte Phase, rechts: deine Zeit
		Guide.Phase p = t.phases.get(selected);
		int leftW = (w - 10) * 3 / 5, rightX = x + leftW + 10, rightW = w - leftW - 10;
		int boxH = top + ph - 8 - y;
		int c = kindColor(p.kind);
		Ui.box(g, x, y, leftW, boxH, 4, (c & 0x00FFFFFF) | 0x14000000, (c & 0x00FFFFFF) | 0x70000000);
		int cy = y + 7;
		Ui.draw(g, font, p.name, Ui.SEMIBOLD, x + 8, cy, c);
		Ui.draw(g, font, kindLabel(p.kind), Ui.SMALL, x + 14 + Ui.width(font, p.name, Ui.SEMIBOLD), cy + 1, Ui.TEXT_MUTED);
		cy += 15;
		cy = labeled(g, Lang.t("hypixelslayer.guide_timeline.what_happens"), p.what, x + 8, cy, leftW - 16, Ui.TEXT_MUTED, Ui.TEXT) + 3;
		cy = labeled(g, Lang.t("hypixelslayer.fight_preview.what_to_do"), p.todo, x + 8, cy, leftW - 16, GREEN, Ui.TEXT) + 3;
		cy = labeled(g, Lang.t("hypixelslayer.fight_preview.common_mistake"), p.mistake, x + 8, cy, leftW - 16, RED, Ui.TEXT) + 3;
		labeled(g, Lang.t("hypixelslayer.fight_preview.mod_helps"), p.mod, x + 8, cy, leftW - 16, Ui.CYAN, Ui.TEXT);

		int ry = y;
		Ui.box(g, rightX, ry, rightW, boxH, 4, 0xFF0F1319, Ui.TILE_BORDER);
		Ui.draw(g, font, Lang.t("hypixelslayer.guide_timeline.your_time_in_this_phase"), Ui.SEMIBOLD, rightX + 7, ry + 6, Ui.CYAN);
		para(g, myTime(p), Ui.SMALL, rightX + 7, ry + 20, rightW - 14, Ui.TEXT);
	}

	/** Deine durchschnittliche Zeit in der Phase gegen deine 3 schnellsten Kills (aus der Zeitanalyse). */
	private String myTime(Guide.Phase p) {
		if (p.ta == null) return Lang.t("hypixelslayer.guide_timeline.the_time_analysis_doesn_t");
		TimeAnalysis.Phase phase;
		try {
			phase = TimeAnalysis.Phase.valueOf(p.ta.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return "–";
		}
		TimeAnalysis.Stats st = TimeAnalysis.get(category());
		if (st == null || st.recent.size() < 3) {
			return Lang.f("hypixelslayer.guide_timeline.not_enough_kills_in_yet", category());
		}
		List<TimeAnalysis.Fight> fights = st.recent;
		TimeAnalysis.Fight avg = TimeAnalysis.averageOf(fights), best = TimeAnalysis.averageOf(TimeAnalysis.fastest(fights, 3));
		double a = avg.get(phase), b = best.get(phase), diff = a - b;
		Locale loc = io.github.virtualplaygroundv1.hypixelslayer.client.profit.Format.locale();
		String s = String.format(loc, Lang.t("hypixelslayer.guide_timeline.avg_fastest"), a, b);
		if (diff > 0.5) s += String.format(loc, Lang.t("hypixelslayer.guide_timeline.lose_here"), diff);
		return s;
	}
}
