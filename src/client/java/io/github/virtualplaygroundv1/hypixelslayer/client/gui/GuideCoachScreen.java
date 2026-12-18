package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.gear.GearList;
import io.github.virtualplaygroundv1.hypixelslayer.client.guide.Guide;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.KillStats;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerLevels;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.TimeAnalysis;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Slayer-Guide, Unterseite C "Coach": dein Weg durch die Tiers mit deinen Bestzeiten, eine Checkliste "Bereit für Tier X?"
 * zum selbst Abhaken (der Prozentwert = abgehakt / alle) und Tipps aus deiner eigenen Zeitanalyse.
 */
public class GuideCoachScreen extends GuideBase {
	public GuideCoachScreen(Screen parent, String type, int tier) {
		super(parent, type, tier);
	}

	@Override
	String title() {
		return Lang.t("Slayer Coach", "Slayer Coach");
	}

	@Override
	void topButtons(GuiGraphicsExtractor g, int rightX, int py, int mx, int my) {
		SlayerPageScreen.drawTopButton(g, font, hotspots, Lang.t("Kampfzeitleiste", "Fight Timeline"), rightX, py, mx, my,
				() -> minecraft.gui.setScreen(new GuideTimelineScreen(parent, type, tier, -1)));
	}

	/** Ein Punkt der Checkliste: key (gespeichert), Text, Details (empfohlene Items), Hinweis der Mod. */
	private record Item(String key, String label, String detail, String hint) {}

	private List<Item> items(Guide.Slayer s, Guide.Tier t) {
		List<Item> out = new ArrayList<>();
		SlayerLevels.State st = SlayerLevels.state(type);
		out.add(new Item("unlock", Lang.t("Freischaltung erfüllt", "Unlock met"), t.unlock,
				st.level >= 0 ? Lang.t("Level ", "Level ") + st.level : null));
		if (t.tier > 1) {
			KillStats.Stats prev = KillStats.get(category(t.tier - 1));
			out.add(new Item("prev", Lang.t("Tier ", "Tier ") + (t.tier - 1) + Lang.t(" sicher geschafft", " done safely"), null,
					prev != null && prev.count > 0 ? prev.count + " Kills" : null));
		}
		addGear(out, "weapons", Lang.t("Waffen", "Weapons"), t.gear.weapons);
		addGear(out, "armor", Lang.t("Rüstung", "Armor"), t.gear.armor);
		addGear(out, "extra", Lang.t("Extra Items", "Extra items"), t.gear.extra);
		addGear(out, "equipment", Lang.t("Ausrüstung", "Equipment"), t.gear.equipment);
		addGear(out, "pets", "Pets", t.gear.pets);
		if (GearList.PET_TYPES.contains(type)) {
			GearList.PetSlots p = GearList.pets(type);
			boolean set = p.quest != null && p.boss != null;
			out.add(new Item("petrule", Lang.t("Pet Regel eingestellt (Quest + Boss)", "Pet rule set (quest + boss)"), null,
					set ? Lang.t("Gear Helfer: gesetzt", "Gear helper: set") : null));
		}
		// null = im Guide bewusst ausgeblendet (z. B. Vampire T1 bis T4), dann auch im Coach keine Buffs
		addGear(out, "buffs", "Buffs", t.gear.buffs == null ? null : t.gear.buffs.isEmpty() ? List.of(Lang.t("God Potion, Booster Cookie", "God Potion, Booster Cookie")) : t.gear.buffs);
		return out;
	}

	private static void addGear(List<Item> out, String key, String label, List<String> items) {
		if (items == null || items.isEmpty()) return;
		out.add(new Item(key, label, String.join(", ", items), null));
	}

	private String category(int t) {
		SlayerLevels.Slayer s = SlayerLevels.byType(type);
		return s == null ? type : SlayerLevels.category(s, t);
	}

	@Override
	void body(GuiGraphicsExtractor g, int px, int top, int pw, int ph, int mx, int my) {
		Guide.Slayer s = slayer();
		Guide.Tier t = tierData();
		int x = px + 12, w = pw - 24, y = top + 8;
		slayerChips(g, x, y, w, mx, my);
		y += 24;
		if (s == null || t == null) return;
		int leftW = 118, rightW = 150, midX = x + leftW + 10, midW = w - leftW - rightW - 20, rightX = x + w - rightW;
		int bottom = top + ph - 8;

		// Links: dein Weg
		Ui.draw(g, font, Lang.t("Dein Weg", "Your path"), Ui.SEMIBOLD, x, y, Ui.CYAN);
		int ly = y + 14;
		for (Guide.Tier ti : s.tiers) {
			KillStats.Stats ks = KillStats.get(category(ti.tier));
			boolean done = ks != null && ks.count > 0, sel = ti.tier == tier;
			boolean hover = Ui.inside(mx, my, x, ly, leftW, 26);
			Ui.box(g, x, ly, leftW, 26, 4, sel ? Ui.TILE_ACTIVE : hover ? Ui.TILE_HOVER : 0xFF0F1319, sel ? Ui.BLUE_BORDER : Ui.TILE_BORDER);
			int dot = done ? GREEN : sel ? Ui.BLUE_BORDER : Ui.TEXT_DIM;
			Ui.fillRounded(g, x + 6, ly + 8, 10, 10, 5, (dot & 0x00FFFFFF) | 0x40000000);
			Ui.drawCentered(g, font, done ? "✔" : String.valueOf(ti.tier), Ui.SMALL, x + 11, ly + 9, dot, false);
			Ui.draw(g, font, "Tier " + ti.tier, Ui.SEMIBOLD, x + 22, ly + 4, Ui.TEXT);
			String sub = done ? (ks.best > 0 ? Lang.t("Bestzeit ", "Best ") + String.format(Locale.GERMAN, "%.1f s", ks.best) : ks.count + " Kills")
					: Lang.t("noch nicht geschafft", "not done yet");
			Ui.drawClipped(g, font, sub, Ui.SMALL, x + 22, ly + 15, done ? Ui.TEXT_MUTED : Ui.TEXT_DIM, leftW - 26);
			int tt = ti.tier;
			hotspots.add(new Ui.Hotspot(x, ly, leftW, 26, () -> tier = tt));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			ly += 29;
		}

		// Mitte: Bereit-Check
		List<Item> list = items(s, t);
		int done = 0;
		for (Item it : list) if (Guide.checked(type, tier, it.key())) done++;
		int pct = list.isEmpty() ? 0 : Math.round(done * 100f / list.size());
		int pc = pct >= 100 ? GREEN : pct >= 50 ? GOLD : RED;
		Ui.box(g, midX, y, midW, 34, 4, 0xFF0F1319, Ui.TILE_BORDER);
		String big = pct + " %";
		Ui.draw(g, font, big, Ui.HEADING, midX + 8, y + 9, pc);
		int bx = midX + 14 + Ui.width(font, big, Ui.HEADING);
		Ui.draw(g, font, Lang.t("Bereit für ", "Ready for ") + s.shortName + " T" + tier + "?", Ui.SEMIBOLD, bx, y + 6, Ui.TEXT);
		Ui.drawClipped(g, font, done + " / " + list.size() + Lang.t(" abgehakt, klick zum Abhaken", " ticked, click to tick"), Ui.SMALL, bx, y + 19, Ui.TEXT_MUTED, midX + midW - bx - 6);
		g.fill(midX + 1, y + 32, midX + 1 + Math.round((midW - 2) * pct / 100f), y + 33, pc);
		int cy = y + 40;
		for (Item it : list) {
			if (cy + 22 > bottom) break;
			boolean on = Guide.checked(type, tier, it.key());
			boolean hover = Ui.inside(mx, my, midX, cy, midW, 22);
			Ui.box(g, midX, cy, midW, 22, 3, hover ? Ui.TILE_HOVER : 0xFF0F1319, on ? 0x902F7A4A : Ui.TILE_BORDER);
			Ui.box(g, midX + 5, cy + 6, 10, 10, 2, on ? 0xFF1E5D38 : 0xFF0B0E13, on ? GREEN : 0xFF3A4250);
			if (on) Ui.drawCentered(g, font, "✔", Ui.SMALL, midX + 10, cy + 7, GREEN, false);
			int hintW = it.hint() != null ? Ui.width(font, it.hint(), Ui.SMALL) + 6 : 0;
			Ui.drawClipped(g, font, it.label(), Ui.SMALL, midX + 20, cy + 3, on ? Ui.TEXT_MUTED : Ui.TEXT, midW - 26 - hintW);
			if (it.detail() != null) {
				Ui.drawClipped(g, font, it.detail(), Ui.SMALL, midX + 20, cy + 12, Guide.isOpen(it.detail()) ?0xFFE0A85A : Ui.TEXT_DIM, midW - 26 - hintW);
				if (hover && Ui.width(font, it.detail(), Ui.SMALL) > midW - 26 - hintW) hoverText = it.detail();
			}
			if (it.hint() != null) Ui.draw(g, font, it.hint(), Ui.SMALL, midX + midW - hintW, cy + 7, Ui.CYAN);
			String key = it.key();
			hotspots.add(new Ui.Hotspot(midX, cy, midW, 22, () -> Guide.toggle(type, tier, key)));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			cy += 24;
		}

		// Rechts: Tipps aus deiner Zeitanalyse
		Ui.draw(g, font, Lang.t("Tipps für dich", "Tips for you"), Ui.SEMIBOLD, rightX, y, Ui.CYAN);
		int ry = y + 14;
		List<String[]> tips = tips(t);
		if (tips.isEmpty()) {
			para(g, Lang.t("Noch zu wenige Kills in " + category(tier) + ". Nach ein paar Kills zeigt der Coach, wo du am meisten Zeit verlierst.",
					"Not enough kills in " + category(tier) + " yet. After a few kills the coach shows where you lose the most time."),
					Ui.SMALL, rightX, ry, rightW, Ui.TEXT_MUTED);
		}
		for (int i = 0; i < tips.size() && ry < bottom - 40; i++) {
			String[] tip = tips.get(i);
			int c = i == 0 ? PURPLE : GOLD;
			List<String> lines = Ui.wrap(font, tip[1], Ui.SMALL, rightW - 12);
			int bh = 28 + lines.size() * 10;
			Ui.box(g, rightX, ry, rightW, bh, 4, (c & 0x00FFFFFF) | 0x14000000, (c & 0x00FFFFFF) | 0x70000000);
			Ui.draw(g, font, i == 0 ? Lang.t("HIER VERLIERST DU AM MEISTEN", "WHERE YOU LOSE MOST") : Lang.t("ZWEITER PUNKT", "SECOND POINT"),
					Ui.SMALL, rightX + 6, ry + 5, c);
			Ui.draw(g, font, tip[0], Ui.SEMIBOLD, rightX + 6, ry + 15, Ui.TEXT);
			int ty = ry + 27;
			for (String l : lines) {
				Ui.draw(g, font, l, Ui.SMALL, rightX + 6, ty, Ui.TEXT_MUTED);
				ty += 10;
			}
			ry += bh + 6;
		}
		GearUi.button(g, font, hotspots, Lang.t("Guide für T", "Guide for T") + tier, rightX, bottom - 15, true, mx, my,
				() -> minecraft.gui.setScreen(new SlayerGuideScreen(parent, type, tier)));
	}

	/** Die zwei Phasen, in denen du gegenüber deinen 3 schnellsten Kills am meisten Zeit verlierst: {Titel, Tipp}. */
	private List<String[]> tips(Guide.Tier t) {
		List<String[]> out = new ArrayList<>();
		TimeAnalysis.Stats st = TimeAnalysis.get(category(tier));
		if (st == null || st.recent.size() < 3) return out;
		TimeAnalysis.Fight avg = TimeAnalysis.averageOf(st.recent), best = TimeAnalysis.averageOf(TimeAnalysis.fastest(st.recent, 3));
		List<Object[]> diffs = new ArrayList<>();
		for (TimeAnalysis.Phase p : TimeAnalysis.Phase.values()) {
			if (p == TimeAnalysis.Phase.GONE || p == TimeAnalysis.Phase.OTHER) continue;
			double d = avg.get(p) - best.get(p);
			if (d > 0.5) diffs.add(new Object[] {p, d});
		}
		diffs.sort((a, b) -> Double.compare((double) b[1], (double) a[1]));
		for (int i = 0; i < Math.min(2, diffs.size()); i++) {
			TimeAnalysis.Phase p = (TimeAnalysis.Phase) diffs.get(i)[0];
			double d = (double) diffs.get(i)[1];
			String tip = null;
			for (Guide.Phase gp : t.phases) {
				if (gp.ta != null && gp.ta.equalsIgnoreCase(p.name()) && gp.todo != null) {
					tip = gp.todo;
					break;
				}
			}
			if (tip == null) tip = p == TimeAnalysis.Phase.IDLE
					? Lang.t("Der Boss war schlagbar, aber sein Leben fiel nicht. Dranbleiben, Waffe/Abstand prüfen.",
					"The boss was hittable but its health didn't drop. Stay on it, check weapon/range.")
					: Lang.t("Gegenüber deinen schnellsten Kills.", "Compared to your fastest kills.");
			out.add(new String[] {p.label() + String.format(Locale.GERMAN, ": +%.1f s", d), tip});
		}
		return out;
	}
}
