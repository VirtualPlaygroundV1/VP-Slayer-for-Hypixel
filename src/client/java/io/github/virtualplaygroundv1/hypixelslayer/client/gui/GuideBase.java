package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.guide.Guide;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerLevels;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Gemeinsame Basis der Slayer-Guide-Seiten: Rahmen, Kopfzeile, Klickflächen, Scrollen und Text-Bausteine. */
abstract class GuideBase extends Screen {
	static final int TOP = 26;
	static final int GREEN = 0xFF4ADE80, GOLD = 0xFFFFB547, PURPLE = 0xFFC77DFF, RED = 0xFFFF7A86;

	final Screen parent;
	final List<Ui.Hotspot> hotspots = new ArrayList<>();
	String type;
	int tier;
	double scroll = 0, maxScroll = 0;
	String hoverText;

	GuideBase(Screen parent, String type, int tier) {
		super(Component.literal("Slayer Guide"));
		this.parent = parent;
		this.type = type != null ? type : Guide.data().slayers.isEmpty() ? "Revenant Horror" : Guide.data().slayers.getFirst().type;
		Guide.Slayer s = slayer();
		this.tier = tier > 0 ? tier : s != null ? s.maxTier() : 1;
	}

	Guide.Slayer slayer() {
		return Guide.slayer(type);
	}

	Guide.Tier tierData() {
		Guide.Slayer s = slayer();
		return s == null ? null : s.tier(tier);
	}

	/** Kategorie wie in Kill-Zeiten und Zeitanalyse ("Voidgloom Seraph IV"). */
	String category() {
		SlayerLevels.Slayer s = SlayerLevels.byType(type);
		return s == null ? type : SlayerLevels.category(s, tier);
	}

	static int kindColor(String kind) {
		if (kind == null) return Ui.TEXT_MUTED;
		return switch (kind) {
			case "damage" -> GREEN;
			case "shield" -> GOLD;
			case "immune" -> PURPLE;
			case "danger" -> RED;
			default -> Ui.TEXT_MUTED;
		};
	}

	static String kindLabel(String kind) {
		if (kind == null) return "";
		return switch (kind) {
			case "damage" -> Lang.t("hypixelslayer.guide_base.damage_phase");
			case "shield" -> Lang.t("hypixelslayer.guide_base.shield_mechanic");
			case "immune" -> Lang.t("hypixelslayer.guide_base.boss_invulnerable");
			case "danger" -> Lang.t("hypixelslayer.guide_base.danger");
			default -> "";
		};
	}

	static String roman(int t) {
		return switch (t) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			default -> String.valueOf(t);
		};
	}

	// ------------------------------------------------------------------ Rahmen

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hotspots.clear();
		hoverText = null;
		int pw = Math.min(width - 16, 580), ph = Math.min(height - 12, 340);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		Ui.box(g, px, py, pw, ph, 6, Ui.PANEL, Ui.PANEL_BORDER);
		Ui.fillRoundedTop(g, px + 1, py + 1, pw - 2, TOP - 1, 5, Ui.HEADER_TOP);
		g.fill(px + 1, py + TOP, px + pw - 1, py + TOP + 1, Ui.PANEL_BORDER);
		boolean backHover = Ui.inside(mx, my, px + 6, py + 5, 16, 16);
		Ui.draw(g, font, "<", Ui.SEMIBOLD, px + 11, py + 9, backHover ? Ui.TEXT : Ui.TEXT_MUTED);
		hotspots.add(new Ui.Hotspot(px + 6, py + 5, 16, 16, this::onClose));
		Ui.draw(g, font, title(), Ui.SEMIBOLD, px + 28, py + 9, Ui.CYAN);
		boolean closeHover = Ui.inside(mx, my, px + pw - 20, py + 5, 14, 16);
		Ui.draw(g, font, "x", Ui.SEMIBOLD, px + pw - 16, py + 9, closeHover ? Ui.TEXT : Ui.TEXT_MUTED);
		hotspots.add(new Ui.Hotspot(px + pw - 20, py + 5, 14, 16, () -> minecraft.gui.setScreen(null)));
		topButtons(g, px + pw - 26, py, mx, my);
		body(g, px, py + TOP + 1, pw, ph - TOP - 1, mx, my);
		if (hoverText != null) {
			List<Component> lines = new ArrayList<>();
			for (String l : hoverText.split("\n")) lines.add(Component.literal(l));
			g.setComponentTooltipForNextFrame(font, lines, mx, my);
		}
	}

	abstract String title();

	/** Knöpfe rechts in der Kopfzeile, von rechts nach links ab rightX. */
	void topButtons(GuiGraphicsExtractor g, int rightX, int py, int mx, int my) {}

	abstract void body(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my);

	// ------------------------------------------------------------------ Bausteine

	/** Tier-Knöpfe "T1 … T5". @return Breite */
	int tierPills(GuiGraphicsExtractor g, int x, int y, int mx, int my) {
		Guide.Slayer s = slayer();
		if (s == null) return 0;
		int cx = x;
		for (Guide.Tier t : s.tiers) {
			String l = "T" + t.tier;
			int bw = Ui.width(font, l, Ui.SMALL) + 12;
			boolean sel = t.tier == tier, hover = Ui.inside(mx, my, cx, y, bw, 14);
			Ui.box(g, cx, y, bw, 14, 3, sel ? Ui.TILE_ACTIVE : hover ? Ui.TILE_HOVER : 0xFF0B0E13, sel ? Ui.BLUE_BORDER : Ui.TILE_BORDER);
			Ui.drawCentered(g, font, l, Ui.SMALL, cx + bw / 2, y + 3, sel ? Ui.TEXT : Ui.TEXT_MUTED, false);
			int tt = t.tier;
			hotspots.add(new Ui.Hotspot(cx, y, bw, 14, () -> {
				tier = tt;
				scroll = 0;
			}));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			cx += bw + 3;
		}
		return cx - x;
	}

	/** Slayer als Knöpfe in einer Reihe. */
	void slayerChips(GuiGraphicsExtractor g, int x, int y, int maxW, int mx, int my) {
		int cx = x;
		for (Guide.Slayer s : Guide.data().slayers) {
			int bw = Ui.width(font, s.shortName, Ui.SMALL) + 20;
			if (cx + bw > x + maxW) break;
			boolean sel = s.type.equals(type), hover = Ui.inside(mx, my, cx, y, bw, 15);
			Ui.box(g, cx, y, bw, 15, 4, sel ? Ui.TILE_ACTIVE : hover ? Ui.TILE_HOVER : Ui.TILE, sel ? Ui.TILE_ACTIVE_BORDER : Ui.TILE_BORDER);
			Ui.fillRounded(g, cx + 6, cy(y), 5, 5, 2, s.argb());
			Ui.draw(g, font, s.shortName, Ui.SMALL, cx + 14, y + 4, sel ? Ui.TEXT : Ui.TEXT_MUTED);
			String t = s.type;
			int max = s.maxTier();
			hotspots.add(new Ui.Hotspot(cx, y, bw, 15, () -> {
				type = t;
				tier = Math.min(tier, max);
				scroll = 0;
				onSlayerChanged();
			}));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			cx += bw + 4;
		}
	}

	private static int cy(int y) {
		return y + 5;
	}

	void onSlayerChanged() {}

	/** Umbrochener Text. @return y darunter */
	int para(GuiGraphicsExtractor g, String text, Ui.TextStyle style, int x, int y, int w, int color) {
		if (text == null || text.isEmpty()) return y;
		int lh = style == Ui.SMALL ? 10 : 11;
		for (String part : text.split("\n")) {
			for (String l : Ui.wrap(font, part, style, w)) {
				Ui.draw(g, font, l, style, x, y, color);
				y += lh;
			}
		}
		return y;
	}

	/** Text mit fettem Vorspann ("Was tun: …"). @return y darunter */
	int labeled(GuiGraphicsExtractor g, String label, String text, int x, int y, int w, int labelColor, int color) {
		if (text == null || text.isEmpty()) return y;
		int lw = Ui.width(font, label + " ", Ui.SEMIBOLD);
		List<String> lines = Ui.wrap(font, text, Ui.SMALL, w - lw);
		Ui.draw(g, font, label, Ui.SEMIBOLD, x, y, labelColor);
		for (String l : lines) {
			Ui.draw(g, font, l, Ui.SMALL, x + lw, y + 1, color);
			y += 10;
		}
		return y + 1;
	}

	/** Aufzählungspunkt. @return y darunter */
	int bullet(GuiGraphicsExtractor g, String text, int x, int y, int w, int color) {
		Ui.draw(g, font, "•", Ui.SMALL, x, y, Ui.TEXT_DIM);
		boolean missing = Guide.isOpen(text);
		return para(g, text, Ui.SMALL, x + 8, y, w - 8, missing ? 0xFFE0A85A : color);
	}

	/** Überschrift eines Abschnitts. @return y darunter */
	int heading(GuiGraphicsExtractor g, String text, int x, int y) {
		Ui.draw(g, font, text, Ui.SEMIBOLD, x, y, Ui.CYAN);
		return y + 13;
	}

	/** Phasen als farbiger Balken (Breite nach Gewicht). @return Index der Phase unter der Maus, -1 = keine */
	int phaseBar(GuiGraphicsExtractor g, List<Guide.Phase> phases, int x, int y, int w, int h, int selected, int mx, int my,
				 java.util.function.IntConsumer onClick) {
		int total = 0;
		for (Guide.Phase p : phases) total += Math.max(1, p.weight);
		if (total == 0) return -1;
		int cx = x, hovered = -1;
		for (int i = 0; i < phases.size(); i++) {
			Guide.Phase p = phases.get(i);
			int pw = i == phases.size() - 1 ? x + w - cx : Math.round(w * Math.max(1, p.weight) / (float) total) - 2;
			int c = kindColor(p.kind);
			boolean sel = i == selected, hover = Ui.inside(mx, my, cx, y, pw, h);
			g.fill(cx, y, cx + pw, y + h, (c & 0x00FFFFFF) | (sel ? 0x55000000 : hover ? 0x40000000 : 0x26000000));
			GearUi.outline(g, cx, y, pw, h, sel ? c : (c & 0x00FFFFFF) | 0x90000000);
			Ui.drawClipped(g, font, p.label().toUpperCase(java.util.Locale.ROOT), Ui.SMALL, cx + 4, y + (h - 8) / 2, c, pw - 6);
			if (onClick != null) {
				int idx = i;
				hotspots.add(new Ui.Hotspot(cx, y, pw, h, () -> onClick.accept(idx)));
				if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			}
			if (hover) hovered = i;
			cx += pw + 2;
		}
		return hovered;
	}

	/** Nach dem Zeichnen des scrollbaren Inhalts: maximale Scrollweite setzen und Scrollbalken zeichnen. */
	void endScroll(GuiGraphicsExtractor g, int contentBottom, int top, int bottom, int barX) {
		int contentHeight = (contentBottom + (int) scroll) - top;
		maxScroll = Math.max(0, contentHeight - (bottom - top) + 6);
		if (scroll > maxScroll) scroll = maxScroll;
		if (maxScroll > 0) {
			int trackH = bottom - top - 8;
			int barH = Math.max(20, trackH * (bottom - top) / Math.max(1, contentHeight));
			int barY = top + 4 + (int) ((trackH - barH) * (scroll / maxScroll));
			Ui.fillRounded(g, barX, barY, 3, barH, 1, 0xFF3A4250);
		}
	}


	// ------------------------------------------------------------------ Eingabe

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
			for (Ui.Hotspot h : List.copyOf(hotspots)) {
				if (h.contains(event.x(), event.y())) {
					h.action().run();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		scroll = Math.max(0, Math.min(maxScroll, scroll - scrollY * 18));
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

}
