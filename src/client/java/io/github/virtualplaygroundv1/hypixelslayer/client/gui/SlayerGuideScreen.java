package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.guide.Guide;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerLevels;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Slayer-Guide, Hauptseite (Layout A "Nachschlagewerk"): links die Slayer, oben die Tiers und Reiter (Überblick,
 * Ausrüstung, Phasen, Tipps & Skips, Drops). Von hier geht es zur Kampf-Zeitleiste und zum Coach.
 */
public class SlayerGuideScreen extends GuideBase {
	private static final int SIDEBAR = 112;
	private static final String[] TABS_DE = {"Überblick", "Ausrüstung", "Phasen", "Tipps & Skips", "Drops"};
	private static final String[] TABS_EN = {"Overview", "Gear", "Phases", "Tips & Skips", "Drops"};
	private int tab = 0;

	public SlayerGuideScreen(Screen parent) {
		this(parent, null, 0);
	}

	public SlayerGuideScreen(Screen parent, String type, int tier) {
		super(parent, type, tier);
	}

	@Override
	String title() {
		return "Slayer Guide";
	}

	@Override
	void topButtons(GuiGraphicsExtractor g, int rightX, int py, int mx, int my) {
		int x = SlayerPageScreen.drawTopButton(g, font, hotspots, "Coach", rightX, py, mx, my,
				() -> minecraft.gui.setScreen(new GuideCoachScreen(this, type, tier)));
		SlayerPageScreen.drawTopButton(g, font, hotspots, Lang.t("Kampfzeitleiste", "Fight Timeline"), x - 4, py, mx, my,
				() -> minecraft.gui.setScreen(new GuideTimelineScreen(this, type, tier, -1)));
	}

	@Override
	void body(GuiGraphicsExtractor g, int px, int top, int pw, int ph, int mx, int my) {
		Guide.Slayer s = slayer();
		if (s == null) {
			Ui.draw(g, font, Lang.t("Guide konnte nicht geladen werden.", "Guide could not be loaded."), Ui.REGULAR, px + 12, top + 12, Ui.TEXT_MUTED);
			return;
		}
		// Links: Slayer
		g.fill(px + SIDEBAR, top, px + SIDEBAR + 1, top + ph - 1, Ui.PANEL_BORDER);
		int sy = top + 8;
		Ui.draw(g, font, "SLAYER", Ui.SMALL, px + 10, sy, Ui.TEXT_DIM);
		sy += 12;
		for (Guide.Slayer o : Guide.data().slayers) {
			boolean sel = o.type.equals(type), hover = Ui.inside(mx, my, px + 5, sy, SIDEBAR - 10, 20);
			if (sel) Ui.box(g, px + 5, sy, SIDEBAR - 10, 20, 3, 0xFF16243A, Ui.TILE_ACTIVE_BORDER);
			else if (hover) Ui.fillRounded(g, px + 5, sy, SIDEBAR - 10, 20, 3, 0xFF161B23);
			for (SlayerHistoryScreen.SlayerEntry e : SlayerHistoryScreen.SLAYERS) {
				if (e.type().equals(o.type)) g.item(new ItemStack(e.icon()), px + 8, sy + 2);
			}
			Ui.draw(g, font, o.shortName, Ui.REGULAR, px + 28, sy + 6, sel || hover ? Ui.TEXT : Ui.TEXT_MUTED);
			Ui.fillRounded(g, px + SIDEBAR - 14, sy + 8, 4, 4, 2, o.argb());
			String t = o.type;
			int max = o.maxTier();
			hotspots.add(new Ui.Hotspot(px + 5, sy, SIDEBAR - 10, 20, () -> {
				type = t;
				tier = Math.min(Math.max(tier, 1), max);
				scroll = 0;
			}));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			sy += 22;
		}
		String upd = Lang.t("Stand ", "As of ") + Guide.data().updated;
		Ui.draw(g, font, upd, Ui.SMALL, px + 10, top + ph - 14, Ui.TEXT_DIM);

		// Kopf: Name, Tiers, Level
		int cx = px + SIDEBAR + 12, cw = pw - SIDEBAR - 24;
		int y = top + 8;
		Ui.draw(g, font, s.type, Ui.SEMIBOLD, cx, y + 3, s.argb());
		int tx = cx + Ui.width(font, s.type, Ui.SEMIBOLD) + 10;
		tierPills(g, tx, y + 1, mx, my);
		SlayerLevels.State st = SlayerLevels.state(type);
		String lvl = st.level >= 0 ? Lang.t("Dein Level ", "Your level ") + st.level : Lang.t("Level unbekannt", "Level unknown");
		int lw = Ui.width(font, lvl, Ui.SMALL) + 12;
		Ui.pill(g, font, lvl, cx + cw - lw, y + 2, st.level >= 0 ? 0x1A4ADE80 : 0x1A9AA4B2, st.level >= 0 ? 0x904ADE80 : 0x609AA4B2,
				st.level >= 0 ? GREEN : Ui.TEXT_MUTED);
		y += 22;
		// Reiter
		int rx = cx;
		for (int i = 0; i < TABS_DE.length; i++) {
			String l = Lang.t(TABS_DE[i], TABS_EN[i]);
			int bw = Ui.width(font, l, Ui.SMALL);
			boolean sel = i == tab, hover = Ui.inside(mx, my, rx - 2, y - 2, bw + 4, 14);
			Ui.draw(g, font, l, Ui.SMALL, rx, y, sel ? Ui.TEXT : hover ? Ui.TEXT : Ui.TEXT_MUTED);
			if (sel) g.fill(rx, y + 11, rx + bw, y + 12, Ui.CYAN);
			int idx = i;
			hotspots.add(new Ui.Hotspot(rx - 2, y - 2, bw + 4, 14, () -> {
				tab = idx;
				scroll = 0;
			}));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			rx += bw + 14;
		}
		y += 14;
		g.fill(cx, y, cx + cw, y + 1, Ui.PANEL_BORDER);
		int areaTop = y + 1, areaBottom = top + ph - 4;

		// Inhalt (scrollbar)
		g.enableScissor(cx - 2, areaTop, cx + cw + 8, areaBottom);
		int before = hotspots.size();
		int cy = areaTop + 8 - (int) scroll;
		Guide.Tier t = tierData();
		if (t != null) {
			cy = switch (tab) {
				case 0 -> overview(g, s, t, cx, cy, cw);
				case 1 -> gear(g, s, t, cx, cy, cw);
				case 2 -> phases(g, t, cx, cy, cw, mx, my);
				case 3 -> tips(g, s, cx, cy, cw);
				default -> drops(g, t, cx, cy, cw);
			};
		}
		g.disableScissor();
		// Klickflächen außerhalb des sichtbaren Bereichs entfernen
		hotspots.subList(before, hotspots.size()).removeIf(h -> h.y() + h.h() < areaTop || h.y() > areaBottom);
		endScroll(g, cy, areaTop, areaBottom, cx + cw + 4);
	}

	// ------------------------------------------------------------------ Video-Quelle

	/** Knopf mit Play-Dreieck, öffnet den Link über Minecrafts Link-Abfrage. @return Breite */
	private int videoButton(GuiGraphicsExtractor g, String label, String url, int x, int y, int accent) {
		int bw = Ui.width(font, label, Ui.SMALL) + 20;
		boolean hover = Ui.inside(lastMx, lastMy, x, y, bw, 15);
		Ui.box(g, x, y, bw, 15, 3, hover ? Ui.TILE_HOVER : 0xFF0F1319, hover ? Ui.BLUE_BORDER : Ui.TILE_BORDER);
		for (int i = 0; i < 4; i++) g.fill(x + 6 + i, y + 4 + i, x + 7 + i, y + 11 - i, accent);
		Ui.draw(g, font, label, Ui.SMALL, x + 14, y + 4, hover ? Ui.TEXT : Ui.TEXT_MUTED);
		if (url != null) {
			hotspots.add(new Ui.Hotspot(x, y, bw, 15, () -> net.minecraft.client.gui.screens.ConfirmLinkScreen.confirmLinkNow(this, java.net.URI.create(url))));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
		}
		return bw;
	}

	/** Hervorgehobene Karte: aus welchem Video der Guide stammt, mit Knöpfen zum ganzen Video und zum Kapitel des Tiers. */
	private int sourceCard(GuiGraphicsExtractor g, Guide.Slayer s, Guide.Tier t, int x, int y, int w) {
		Guide.Source src = s.source;
		if (src == null || src.url == null) return y;
		int accent = s.argb();
		List<String> note = src.note == null ? List.of() : Ui.wrap(font, src.note, Ui.SMALL, w - 16);
		int h = 8 + 10 + 12 + 10 + note.size() * 10 + 4 + 15 + 8;
		Ui.box(g, x, y, w, h, 4, 0xFF0F1319, Ui.TILE_BORDER);
		g.fill(x + 1, y + 3, x + 3, y + h - 3, accent);
		int cy = y + 8;
		Ui.draw(g, font, Lang.t("VIDEO GUIDE · QUELLE", "VIDEO GUIDE · SOURCE"), Ui.SMALL, x + 10, cy, Ui.CYAN);
		cy += 10;
		Ui.drawClipped(g, font, src.title, Ui.SEMIBOLD, x + 10, cy, Ui.TEXT, w - 18);
		cy += 12;
		String by = Lang.t("von ", "by ") + src.author + (src.date == null ? "" : " · " + src.date);
		Ui.draw(g, font, by, Ui.SMALL, x + 10, cy, Ui.TEXT_MUTED);
		cy += 10;
		for (String l : note) {
			Ui.draw(g, font, l, Ui.SMALL, x + 10, cy, Ui.TEXT_DIM);
			cy += 10;
		}
		cy += 4;
		int bx = x + 10;
		bx += videoButton(g, Lang.t("Ganzes Video ansehen", "Watch full video"), src.url, bx, cy, accent) + 6;
		Guide.Chapter c = src.chapter(t.tier);
		if (c != null) videoButton(g, "T" + t.tier + Lang.t(" im Video · ", " in the video · ") + c.time(), src.link(c), bx, cy, accent);
		return y + h + 8;
	}

	private int overview(GuiGraphicsExtractor g, Guide.Slayer s, Guide.Tier t, int x, int y, int w) {
		y = sourceCard(g, s, t, x, y, w);
		y = para(g, s.about, Ui.SMALL, x, y, w, Ui.TEXT_MUTED) + 6;
		// Werte
		String[][] kv = {
				{Lang.t("Leben", "Health"), t.hp},
				{Lang.t("Spawnkosten", "Spawn cost"), t.cost},
				{"Slayer XP", t.xp},
				{Lang.t("Freischaltung", "Unlock"), t.unlock}};
		int colW = (w - 12) / 4;
		for (int i = 0; i < kv.length; i++) {
			int bx = x + i * (colW + 4);
			Ui.box(g, bx, y, colW, 26, 3, 0xFF0F1319, Ui.TILE_BORDER);
			Ui.draw(g, font, kv[i][0], Ui.SMALL, bx + 5, y + 4, Ui.TEXT_DIM);
			Ui.drawClipped(g, font, kv[i][1] == null ? "–" : kv[i][1], Ui.SMALL, bx + 5, y + 15, Ui.TEXT, colW - 10);
			if (kv[i][1] != null && Ui.width(font, kv[i][1], Ui.SMALL) > colW - 10 && Ui.inside(lastMx, lastMy, bx, y, colW, 26)) hoverText = kv[i][1];
		}
		y += 34;
		y = heading(g, Lang.t("Kampfablauf", "How the fight goes"), x, y);
		int n = 1;
		for (String step : t.steps) {
			Ui.fillRounded(g, x, y - 1, 11, 11, 5, 0xFF1F2733);
			Ui.drawCentered(g, font, String.valueOf(n++), Ui.SMALL, x + 6, y + 1, Ui.TEXT, false);
			y = para(g, step, Ui.SMALL, x + 16, y, w - 16, Ui.TEXT) + 3;
		}
		y += 4;
		y = heading(g, Lang.t("Fähigkeiten bis T", "Abilities up to T") + t.tier, x, y);
		for (Guide.Ability a : s.abilities) {
			if (a.from > t.tier) continue;
			Ui.draw(g, font, a.name, Ui.SEMIBOLD, x, y, s.argb());
			Ui.draw(g, font, Lang.t("ab T", "from T") + a.from, Ui.SMALL, x + Ui.width(font, a.name, Ui.SEMIBOLD) + 6, y + 1, Ui.TEXT_DIM);
			y += 12;
			y = para(g, a.what, Ui.SMALL, x + 8, y, w - 8, Ui.TEXT_MUTED);
			y = labeled(g, Lang.t("Tun:", "Do:"), a.counter, x + 8, y + 1, w - 8, GREEN, Ui.TEXT);
			y = labeled(g, Lang.t("Mod hilft:", "Mod helps:"), a.mod, x + 8, y, w - 8, Ui.CYAN, Ui.TEXT);
			y += 5;
		}
		return y;
	}

	private int gear(GuiGraphicsExtractor g, Guide.Slayer s, Guide.Tier t, int x, int y, int w) {
		if (s.source != null && s.source.url != null) {
			int accent = s.argb();
			String lbl = Lang.t("Empfehlungen aus dem Video von ", "Recommendations from the video by ") + s.source.author;
			Ui.draw(g, font, lbl, Ui.SMALL, x, y + 4, Ui.TEXT_MUTED);
			Guide.Chapter c = s.source.chapter(t.tier);
			int bx = x + Ui.width(font, lbl, Ui.SMALL) + 8;
			videoButton(g, c != null ? "T" + t.tier + Lang.t(" im Video · ", " in the video · ") + c.time() : Lang.t("Video ansehen", "Watch video"),
					c != null ? s.source.link(c) : s.source.url, bx, y, accent);
			y += 22;
		}
		Guide.Gear gr = t.gear;
		Object[][] groups = {
				{Lang.t("Waffen", "Weapons"), gr.weapons}, {Lang.t("Rüstung", "Armor"), gr.armor},
				{Lang.t("Extra Items", "Extra items"), gr.extra}, {Lang.t("Ausrüstung", "Equipment"), gr.equipment},
				{"Pets", gr.pets}, {"Buffs", gr.buffs}};
		int colW = (w - 10) / 2;
		int leftY = y, rightY = y;
		for (int i = 0; i < groups.length; i++) {
			@SuppressWarnings("unchecked") List<String> items = (List<String>) groups[i][1];
			if (items == null) continue; // "null" in der JSON = Feld bei diesem Tier ganz ausblenden
			boolean left = leftY <= rightY;
			int gx = left ? x : x + colW + 10;
			int gy = left ? leftY : rightY;
			gy = heading(g, (String) groups[i][0], gx, gy);
			if (items == null || items.isEmpty()) gy = para(g, Lang.t("nichts Besonderes", "nothing special"), Ui.SMALL, gx, gy, colW, Ui.TEXT_DIM);
			else for (String it : items) gy = bullet(g, it, gx, gy, colW, Ui.TEXT) + 1;
			gy += 8;
			if (left) leftY = gy;
			else rightY = gy;
		}
		y = Math.max(leftY, rightY);
		y = para(g, Lang.t("Gelb = noch offen, wird von Spielern ergänzt. Den Stand für dich hakst du im Coach ab.",
				"Yellow = still open, to be filled in by players. Tick off your own progress in the coach."), Ui.SMALL, x, y, w, Ui.TEXT_DIM);
		return y;
	}

	private int phases(GuiGraphicsExtractor g, Guide.Tier t, int x, int y, int w, int mx, int my) {
		phaseBar(g, t.phases, x, y, w, 20, -1, mx, my,
				i -> minecraft.gui.setScreen(new GuideTimelineScreen(this, type, tier, i)));
		y += 26;
		y = para(g, Lang.t("Klick auf eine Phase öffnet sie in der Kampfzeitleiste.", "Click a phase to open it in the fight timeline."),
				Ui.SMALL, x, y, w, Ui.TEXT_DIM) + 6;
		for (Guide.Phase p : t.phases) {
			int c = kindColor(p.kind);
			Ui.fillRounded(g, x, y + 2, 6, 6, 3, c);
			Ui.draw(g, font, p.name, Ui.SEMIBOLD, x + 10, y, Ui.TEXT);
			Ui.draw(g, font, kindLabel(p.kind), Ui.SMALL, x + 14 + Ui.width(font, p.name, Ui.SEMIBOLD), y + 1, c);
			y += 12;
			y = labeled(g, Lang.t("Was passiert:", "What happens:"), p.what, x + 10, y, w - 10, Ui.TEXT_MUTED, Ui.TEXT);
			y = labeled(g, Lang.t("Was tun:", "What to do:"), p.todo, x + 10, y, w - 10, GREEN, Ui.TEXT);
			y = labeled(g, Lang.t("Fehler:", "Mistake:"), p.mistake, x + 10, y, w - 10, RED, Ui.TEXT);
			y = labeled(g, Lang.t("Mod hilft:", "Mod helps:"), p.mod, x + 10, y, w - 10, Ui.CYAN, Ui.TEXT);
			y += 5;
		}
		return y;
	}

	private int tips(GuiGraphicsExtractor g, Guide.Slayer s, int x, int y, int w) {
		y = heading(g, Lang.t("Allgemeine Tipps", "General tips"), x, y);
		for (String tip : s.general) y = bullet(g, tip, x, y, w, Ui.TEXT) + 2;
		y += 6;
		if (s.source != null && s.source.url != null && !s.source.chapters.isEmpty()) {
			boolean several = s.source.chapters.stream().anyMatch(c -> c.by != null);
			y = heading(g, several ? Lang.t("Kapitel in den Videos", "Chapters in the videos")
					: Lang.t("Kapitel im Video von ", "Chapters in the video by ") + s.source.author, x, y);
			int colW = (w - 6) / 2;
			java.util.List<String> labels = new java.util.ArrayList<>();
			int widest = 0;
			for (Guide.Chapter c : s.source.chapters) {
				String l = c.time() + "  " + c.label + (c.by != null ? "  · " + c.by : "");
				labels.add(l);
				widest = Math.max(widest, Ui.width(font, l, Ui.SMALL) + 20);
			}
			int cols = widest > colW ? 1 : 2;
			for (int i = 0; i < labels.size(); i++) {
				int bx = x + (i % cols) * (colW + 6);
				int by = y + (i / cols) * 18;
				videoButton(g, labels.get(i), s.source.link(s.source.chapters.get(i)), bx, by, s.argb());
			}
			y += (labels.size() + cols - 1) / cols * 18 + 6;
		}
		y = heading(g, Lang.t("Phasen Skips", "Phase skips"), x, y);
		y = para(g, Lang.t("Noch keine Skips eingetragen. Sie kommen von erfahrenen Spielern und werden mit der Zeitanalyse der Mod nachgemessen.",
				"No skips yet. They come from experienced players and are measured with the mod's time analysis."), Ui.SMALL, x, y, w, 0xFFE0A85A);
		return y;
	}

	private int drops(GuiGraphicsExtractor g, Guide.Tier t, int x, int y, int w) {
		y = heading(g, Lang.t("Besondere Drops in T", "Notable drops in T") + t.tier, x, y);
		for (String d : t.drops) y = bullet(g, d, x, y, w, Ui.TEXT) + 1;
		y += 6;
		return para(g, Lang.t("Genaue Chancen und deinen Fortschritt zeigen der Profit Tracker und das Glücksmeter.",
				"Exact chances and your progress are in the profit tracker and the luck meter."), Ui.SMALL, x, y, w, Ui.TEXT_DIM);
	}

	private int lastMx, lastMy;

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		lastMx = mx;
		lastMy = my;
		super.extractRenderState(g, mx, my, partialTick);
	}
}
