package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.guide.Guide;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.TimeAnalysis;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;
import java.util.Locale;

/**
 * Slayer-Guide, Unterseite B "Kampf-Zeitleiste": der ganze Kampf als Balken von 100 % bis 0 % Leben, farbig nach Phase.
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
		return Lang.t("Kampf-Zeitleiste", "Fight Timeline") + (s != null ? " · " + s.shortName : "");
	}

	@Override
	void topButtons(GuiGraphicsExtractor g, int rightX, int py, int mx, int my) {
		SlayerPageScreen.drawTopButton(g, font, hotspots, "Coach", rightX, py, mx, my,
				() -> minecraft.gui.setScreen(new GuideCoachScreen(parent, type, tier)));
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
		Ui.draw(g, font, Lang.t("Stufe", "Tier"), Ui.SMALL, x, y + 3, Ui.TEXT_MUTED);
		tierPills(g, x + 32, y, mx, my);
		y += 22;
		if (t == null || t.phases.isEmpty()) {
			Ui.draw(g, font, Lang.t("Für diese Stufe sind noch keine Phasen eingetragen.", "No phases for this tier yet."), Ui.REGULAR, x, y, Ui.TEXT_MUTED);
			return;
		}
		if (selected >= t.phases.size()) selected = 0;
		Ui.draw(g, font, Lang.t("100 % Leben", "100 % health"), Ui.SMALL, x, y, Ui.TEXT_DIM);
		String end = "0 %";
		Ui.draw(g, font, end, Ui.SMALL, x + w - Ui.width(font, end, Ui.SMALL), y, Ui.TEXT_DIM);
		y += 11;
		phaseBar(g, t.phases, x, y, w, 26, selected, mx, my, i -> selected = i);
		y += 32;
		// Legende
		int lx = x;
		String[][] legend = {{"damage", Lang.t("Schaden", "Damage")}, {"shield", Lang.t("Schild / Mechanik", "Shield / mechanic")},
				{"immune", Lang.t("unverwundbar", "invulnerable")}, {"danger", Lang.t("Gefahr", "Danger")}};
		for (String[] l : legend) {
			Ui.fillRounded(g, lx, y + 1, 7, 7, 2, kindColor(l[0]));
			Ui.draw(g, font, l[1], Ui.SMALL, lx + 10, y, Ui.TEXT_MUTED);
			lx += 10 + Ui.width(font, l[1], Ui.SMALL) + 12;
		}
		y += 16;

		// Links: ausgewählte Phase, rechts: deine Zeit + Skips
		Guide.Phase p = t.phases.get(selected);
		int leftW = (w - 10) * 3 / 5, rightX = x + leftW + 10, rightW = w - leftW - 10;
		int boxH = top + ph - 8 - y;
		int c = kindColor(p.kind);
		Ui.box(g, x, y, leftW, boxH, 4, (c & 0x00FFFFFF) | 0x14000000, (c & 0x00FFFFFF) | 0x70000000);
		int cy = y + 7;
		Ui.draw(g, font, p.name, Ui.SEMIBOLD, x + 8, cy, c);
		Ui.draw(g, font, kindLabel(p.kind), Ui.SMALL, x + 14 + Ui.width(font, p.name, Ui.SEMIBOLD), cy + 1, Ui.TEXT_MUTED);
		cy += 15;
		cy = labeled(g, Lang.t("Was passiert:", "What happens:"), p.what, x + 8, cy, leftW - 16, Ui.TEXT_MUTED, Ui.TEXT) + 3;
		cy = labeled(g, Lang.t("Was tun:", "What to do:"), p.todo, x + 8, cy, leftW - 16, GREEN, Ui.TEXT) + 3;
		cy = labeled(g, Lang.t("Häufiger Fehler:", "Common mistake:"), p.mistake, x + 8, cy, leftW - 16, RED, Ui.TEXT) + 3;
		labeled(g, Lang.t("Mod hilft:", "Mod helps:"), p.mod, x + 8, cy, leftW - 16, Ui.CYAN, Ui.TEXT);

		int ry = y;
		Ui.box(g, rightX, ry, rightW, 62, 4, 0xFF0F1319, Ui.TILE_BORDER);
		Ui.draw(g, font, Lang.t("Deine Zeit in dieser Phase", "Your time in this phase"), Ui.SEMIBOLD, rightX + 7, ry + 6, Ui.CYAN);
		para(g, myTime(p), Ui.SMALL, rightX + 7, ry + 20, rightW - 14, Ui.TEXT);
		ry += 68;
		Ui.box(g, rightX, ry, rightW, top + ph - 8 - ry, 4, 0x1AFFB547, 0x706B4F1E);
		Ui.draw(g, font, Lang.t("Skips & Tricks", "Skips & tricks"), Ui.SEMIBOLD, rightX + 7, ry + 6, GOLD);
		para(g, Lang.t("Noch keine eingetragen – sie kommen von erfahrenen Spielern.", "None yet – they come from experienced players."),
				Ui.SMALL, rightX + 7, ry + 20, rightW - 14, 0xFFE9D7B5);
	}

	/** Deine durchschnittliche Zeit in der Phase gegen deine 3 schnellsten Kills (aus der Zeitanalyse). */
	private String myTime(Guide.Phase p) {
		if (p.ta == null) return Lang.t("Diese Phase misst die Zeitanalyse nicht einzeln.", "The time analysis doesn't measure this phase on its own.");
		TimeAnalysis.Phase phase;
		try {
			phase = TimeAnalysis.Phase.valueOf(p.ta.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return "–";
		}
		TimeAnalysis.Stats st = TimeAnalysis.get(category());
		if (st == null || st.recent.size() < 3) {
			return Lang.t("Noch zu wenige Kills in " + category() + ". Nach ein paar Kills steht hier deine Zeit.",
					"Not enough kills in " + category() + " yet. After a few kills your time shows up here.");
		}
		List<TimeAnalysis.Fight> fights = st.recent;
		TimeAnalysis.Fight avg = TimeAnalysis.averageOf(fights), best = TimeAnalysis.averageOf(TimeAnalysis.fastest(fights, 3));
		double a = avg.get(phase), b = best.get(phase), diff = a - b;
		String s = Lang.t(String.format(Locale.GERMAN, "Ø %.1f s · schnellste 3: %.1f s", a, b),
				String.format(Locale.ENGLISH, "avg %.1f s · fastest 3: %.1f s", a, b));
		if (diff > 0.5) s += Lang.t(String.format(Locale.GERMAN, "\nHier verlierst du +%.1f s.", diff), String.format(Locale.ENGLISH, "\nYou lose +%.1f s here.", diff));
		return s;
	}
}
