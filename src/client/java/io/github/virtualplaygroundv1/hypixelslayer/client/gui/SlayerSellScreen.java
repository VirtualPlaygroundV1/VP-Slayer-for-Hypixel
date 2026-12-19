package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.SlayerHistoryScreen.SlayerEntry;
import io.github.virtualplaygroundv1.hypixelslayer.client.hud.SlayerHud;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.Format;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SellAssistant;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SellAssistant.Held;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SellAssistant.Option;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SellAssistant.Place;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Verkaufs-Assistent (/slayer sell): alle Slayer-Drops im Inventar mit bestem Verkaufsweg und Gesamtwert. */
public class SlayerSellScreen extends SlayerPageScreen {
	private static final int ROW = 12;
	/** Inventar wird nur zweimal pro Sekunde neu gelesen. */
	private List<Held> cache = List.of();
	private long cacheAt = 0;

	public SlayerSellScreen(Screen parent) {
		super(parent);
	}

	@Override
	protected String title() {
		return Lang.t("hypixelslayer.home.selling");
	}

	@Override
	protected String hint() {
		return Lang.t("hypixelslayer.sell.slayer_drops_in_your_inventory");
	}

	@Override
	protected String settingsCategory() {
		return "Profit";
	}

	private List<Held> held() {
		if (System.currentTimeMillis() - cacheAt > 500) {
			cache = SellAssistant.inventory();
			cacheAt = System.currentTimeMillis();
		}
		return cache;
	}

	@Override
	protected String sidebarInfo(SlayerEntry e) {
		double sum = 0;
		int n = 0;
		for (Held h : held()) {
			if (!e.type().equals(h.type())) continue;
			n++;
			if (h.best() != null) sum += h.best().net();
		}
		return n == 0 ? Lang.t("hypixelslayer.sell.no_drops") : Format.fixedShort(sum) + " · " + n + (n == 1 ? " Item" : " Items");
	}

	@Override
	protected int content(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
		List<Held> all = held();
		y = overview(g, all, x, y, w) + 10;

		// ---------- Tabelle für den gewählten Slayer
		Ui.draw(g, font, Lang.t("hypixelslayer.sell.drops_of_this_slayer"), Ui.SEMIBOLD, x + 2, y, SlayerHud.bossColor(selected.type()));
		y += 13;
		int[] col = {x + 4, x + w * 52 / 100, x + w * 80 / 100, x + w - 4};
		Ui.draw(g, font, "Item", Ui.SMALL, col[0], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.csv_export.amount"), col[1], y, Ui.TEXT_MUTED);
		Ui.draw(g, font, Lang.t("hypixelslayer.sell.best_way"), Ui.SMALL, col[1] + 10, y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.csv_export.value"), col[3], y, Ui.TEXT_MUTED);
		y += 11;
		g.fill(x, y, x + w, y + 1, Ui.PANEL_BORDER);
		y += 3;
		int shown = 0;
		for (Held h : all) {
			if (!selected.type().equals(h.type())) continue;
			shown++;
			Option best = h.best();
			if (hovered(mx, my, x, y - 1, w, ROW)) {
				Ui.fillRounded(g, x, y - 2, w, ROW, 2, 0xFF161B23);
				tooltip = tooltipFor(h);
			}
			Ui.drawClipped(g, font, h.name() + (h.soulbound() ? " (Soulbound)" : ""), Ui.SMALL, col[0], y, Ui.TEXT, col[1] - col[0] - 34);
			right(g, Format.separators(h.amount()) + "x", col[1], y, Ui.TEXT_MUTED);
			Ui.drawClipped(g, font, best != null ? shortPlace(best.place()) : Lang.t("hypixelslayer.sell.no_offer"), Ui.SMALL, col[1] + 10, y,
					best != null ? Ui.TEXT : Ui.TEXT_DIM, col[3] - col[1] - 64);
			right(g, best != null ? Format.fixedShort(best.net()) : "–", col[3], y, best != null ? GOLD : Ui.TEXT_DIM);
			y += ROW;
		}
		if (shown == 0) {
			Ui.draw(g, font, Lang.t("hypixelslayer.sell.no_drops_of_this_slayer"), Ui.SMALL, x + 4, y, Ui.TEXT_DIM);
			y += ROW;
		}
		y += 6;
		for (String line : Ui.wrap(font, Lang.t("hypixelslayer.sell.values_after_taxes_bazaar_1"), Ui.SMALL, w)) {
			Ui.draw(g, font, line, Ui.SMALL, x, y, Ui.TEXT_DIM);
			y += 10;
		}
		return y;
	}

	/** Gesamtwert aller Slayer-Drops im Inventar, aufgeteilt nach bestem Verkaufsweg. */
	private int overview(GuiGraphicsExtractor g, List<Held> all, int x, int y, int w) {
		double total = 0;
		int items = 0;
		Map<Place, Double> byPlace = new EnumMap<>(Place.class);
		for (Held h : all) {
			Option best = h.best();
			if (best == null) continue;
			items++;
			total += best.net();
			byPlace.merge(best.place(), best.net(), Double::sum);
		}
		int h = 26 + STAT_H + 8;
		Ui.box(g, x, y, w, h, 5, 0xFF14223A, Ui.TILE_ACTIVE_BORDER);
		Ui.draw(g, font, Lang.t("hypixelslayer.sell.if_you_sell_everything_now"), Ui.SEMIBOLD, x + 8, y + 8, Ui.TEXT);
		int sy = y + 26, gap = 6, fw = (w - 16 - gap * 3) / 4;
		statBox(g, x + 8, sy, fw, Lang.t("hypixelslayer.sell.total_value"), Format.fixedShort(total), items + Lang.t("hypixelslayer.sell.items_all_slayers"), GOLD);
		statBox(g, x + 8 + (fw + gap), sy, fw, "Bazaar", Format.fixedShort(byPlace.getOrDefault(Place.BAZAAR_INSTANT, 0.0)
				+ byPlace.getOrDefault(Place.BAZAAR_OFFER, 0.0)), Lang.t("hypixelslayer.sell.instant_offer"), Ui.TEXT);
		statBox(g, x + 8 + (fw + gap) * 2, sy, fw, Lang.t("hypixelslayer.sell.auction_house"), Format.fixedShort(byPlace.getOrDefault(Place.AUCTION, 0.0)),
				"BIN", Ui.TEXT);
		statBox(g, x + 8 + (fw + gap) * 3, sy, fw, "NPC", Format.fixedShort(byPlace.getOrDefault(Place.NPC, 0.0)),
				Lang.t("hypixelslayer.sell.merchant"), Ui.TEXT);
		return y + h;
	}

	private String tooltipFor(Held h) {
		StringBuilder sb = new StringBuilder(h.amount() + "x " + h.name());
		if (h.options().isEmpty()) {
			sb.append("\n").append(Lang.t("hypixelslayer.sell.no_selling_option_with_a"));
		}
		for (int i = 0; i < h.options().size(); i++) {
			Option o = h.options().get(i);
			sb.append("\n").append(i == 0 ? "» " : "   ").append(o.place().displayName()).append(": ").append(Format.fixedShort(o.net()));
			if (o.gross() != o.net()) sb.append(Lang.t("hypixelslayer.sell.before_taxes")).append(Format.fixedShort(o.gross())).append(")");
		}
		if (h.soulbound()) sb.append("\n").append(Lang.t("hypixelslayer.sell.soulbound_npc_only"));
		return sb.toString();
	}

	private static String shortPlace(Place p) {
		return switch (p) {
			case BAZAAR_INSTANT -> Lang.t("hypixelslayer.sell.bazaar_instant");
			case BAZAAR_OFFER -> Lang.t("hypixelslayer.sell.bazaar_offer");
			case AUCTION -> Lang.t("hypixelslayer.sell.auction_house");
			case NPC -> "NPC";
		};
	}

	private void right(GuiGraphicsExtractor g, String s, int rightX, int y, int color) {
		Ui.draw(g, font, s, Ui.SMALL, rightX - Ui.width(font, s, Ui.SMALL), y, color);
	}
}
