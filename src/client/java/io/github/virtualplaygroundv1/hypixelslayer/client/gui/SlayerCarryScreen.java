package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager;
import io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager.Customer;
import io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager.Order;
import io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager.Presence;
import io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager.Record;
import io.github.virtualplaygroundv1.hypixelslayer.client.hud.SlayerHud;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.Format;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.PurseApi;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.RngMeter;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerLevels;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerTracker;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.platform.InputConstants;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Carry-Tracker (/slayer carry): komplett über diese Seite bedienbar.
 * Links: Übersicht, neuer Kunde, laufende Kunden, Preisliste, Historie. Rechts: die gewählte Seite.
 */
public class SlayerCarryScreen extends Screen {
	private static final int TOP_BAR = 26;
	private static final int SIDEBAR = 120;
	private static final int ROW = 13;
	private static final int GREEN = 0xFF4ADE80, RED = 0xFFFF4D5E, GOLD = 0xFFFFB547, PINK = 0xFFE879F9;

	private enum Page { OVERVIEW, NEW, CUSTOMER, PRICES, HISTORY }

	private final Screen parent;
	private final List<Ui.Hotspot> hotspots = new ArrayList<>();
	private Page page = Page.OVERVIEW;
	private String customerName = null;
	private double scroll = 0;
	private int maxScroll = 0;
	private String tooltip;
	private int top, bottom;

	// Eingabefelder: Inhalt beim Tippen, Übernahme beim Verlassen oder Enter
	private String focused = null;
	private String buffer = "";
	private final Map<String, Consumer<String>> commits = new HashMap<>();
	private final Map<String, String> filters = new HashMap<>();
	/** Index des Hotspots eines Eingabefelds (Klick ins aktive Feld übernimmt die Eingabe nicht vorzeitig). */
	private final Map<String, Integer> fieldHotspots = new HashMap<>();

	// Auftrag zusammenstellen (Neuer Kunde / Auftrag hinzufügen)
	private int typeIndex = 0;
	private int tier = 5;
	private int amount = 10;
	private String newName = "";
	private String payInput = "";

	// Sicherheitsabfrage für Abschließen/Löschen
	private String confirm = null;
	private long confirmUntil = 0;

	public SlayerCarryScreen(Screen parent) {
		super(Component.literal("VP Slayer for Hypixel"));
		this.parent = parent;
	}

	// ------------------------------------------------------------------ Rahmen

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		syncTextInput(focused != null);
		hotspots.clear();
		commits.clear();
		fieldHotspots.clear();
		tooltip = null;
		if (confirm != null && System.currentTimeMillis() > confirmUntil) confirm = null;
		if (page == Page.CUSTOMER && (customerName == null || CarryManager.customer(customerName) == null)) page = Page.OVERVIEW;

		int pw = Math.min(width - 20, 520);
		int ph = Math.min(height - 16, 320);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Ui.box(g, px, py, pw, ph, 6, Ui.PANEL, Ui.PANEL_BORDER);

		// Obere Leiste
		boolean backHover = Ui.inside(mx, my, px + 6, py + 5, 16, 16);
		Ui.draw(g, font, "<", Ui.SEMIBOLD, px + 11, py + 9, backHover ? Ui.TEXT : Ui.TEXT_MUTED);
		hot(g, px + 6, py + 5, 16, 16, mx, my, this::onClose);
		String title = Lang.t("hypixelslayer.carry.carries");
		Ui.draw(g, font, title, Ui.SEMIBOLD, px + 28, py + 9, Ui.CYAN);
		int bx = SlayerPageScreen.drawTopButton(g, font, hotspots, Lang.t("hypixelslayer.gear_profile.settings"), px + pw - 28, py, mx, my,
				() -> minecraft.gui.setScreen(new SlayerSettingsScreen(this, "Carrys")));
		bx = SlayerPageScreen.drawTopButton(g, font, hotspots, Lang.t("hypixelslayer.carry.export_as_csv"), bx - 5, py, mx, my,
				io.github.virtualplaygroundv1.hypixelslayer.client.export.CsvExport::exportAll);
		int hintX = px + 28 + Ui.width(font, title, Ui.SEMIBOLD) + 10;
		Ui.drawClipped(g, font, Lang.t("hypixelslayer.carry.customers_orders_payments_and_earnings"),
				Ui.SMALL, hintX, py + 10, Ui.TEXT_DIM, bx - 8 - hintX);
		boolean closeHover = Ui.inside(mx, my, px + pw - 20, py + 5, 14, 16);
		Ui.draw(g, font, "x", Ui.SEMIBOLD, px + pw - 16, py + 9, closeHover ? Ui.TEXT : Ui.TEXT_MUTED);
		hot(g, px + pw - 20, py + 5, 14, 16, mx, my, () -> minecraft.gui.setScreen(null));
		g.fill(px + 1, py + TOP_BAR, px + pw - 1, py + TOP_BAR + 1, Ui.PANEL_BORDER);

		sidebar(g, px, py, ph, mx, my);

		// Inhalt
		int cx = px + SIDEBAR + 10;
		int cw = pw - SIDEBAR - 22;
		top = py + TOP_BAR + 1;
		bottom = py + ph - 2;
		g.enableScissor(px + SIDEBAR + 1, top, px + pw - 1, bottom);
		int y = top + 8 - (int) scroll;
		y = switch (page) {
			case OVERVIEW -> overview(g, cx, y, cw, mx, my);
			case NEW -> newCustomer(g, cx, y, cw, mx, my);
			case CUSTOMER -> customerPage(g, CarryManager.customer(customerName), cx, y, cw, mx, my);
			case PRICES -> prices(g, cx, y, cw, mx, my);
			case HISTORY -> historyPage(g, cx, y, cw, mx, my);
		};
		g.disableScissor();

		int contentHeight = (y + (int) scroll) - top;
		maxScroll = Math.max(0, contentHeight - (bottom - top));
		if (scroll > maxScroll) scroll = maxScroll;
		if (maxScroll > 0) {
			int trackH = bottom - top - 8;
			int barH = Math.max(20, trackH * (bottom - top) / contentHeight);
			int barY = top + 4 + (int) ((trackH - barH) * (scroll / maxScroll));
			Ui.fillRounded(g, px + pw - 6, barY, 3, barH, 1, 0xFF3A4250);
		}
		if (tooltip != null) {
			List<Component> lines = new ArrayList<>();
			for (String l : tooltip.split("\n")) lines.add(Component.literal(l));
			g.setComponentTooltipForNextFrame(font, lines, mx, my);
		}
	}

	private void sidebar(GuiGraphicsExtractor g, int px, int py, int ph, int mx, int my) {
		g.fill(px + 1, py + TOP_BAR + 1, px + SIDEBAR, py + ph - 3, Ui.SIDEBAR);
		g.fill(px + SIDEBAR, py + TOP_BAR + 1, px + SIDEBAR + 1, py + ph - 1, Ui.PANEL_BORDER);
		int sy = py + TOP_BAR + 6;
		sy = navEntry(g, px, sy, mx, my, Items.COMPASS, Lang.t("hypixelslayer.carry.overview"), openSummary(), page == Page.OVERVIEW, () -> go(Page.OVERVIEW, null));
		sy = navEntry(g, px, sy, mx, my, Items.WRITABLE_BOOK, Lang.t("hypixelslayer.carry.new_customer"), Lang.t("hypixelslayer.carry.create_order"),
				page == Page.NEW, () -> go(Page.NEW, null));
		g.fill(px + 8, sy, px + SIDEBAR - 8, sy + 1, Ui.PANEL_BORDER);
		sy += 5;
		int customersBottom = py + ph - 62;
		List<Customer> list = CarryManager.customers();
		for (int i = 0; i < list.size(); i++) {
			Customer c = list.get(i);
			if (sy + 22 > customersBottom) {
				Ui.draw(g, font, "+" + (list.size() - i) + Lang.t("hypixelslayer.carry.more_overview"), Ui.SMALL, px + 10, sy + 4, Ui.TEXT_DIM);
				sy += 14;
				break;
			}
			boolean sel = page == Page.CUSTOMER && c.name.equals(customerName);
			boolean hover = Ui.inside(mx, my, px + 5, sy, SIDEBAR - 10, 22);
			if (sel) Ui.box(g, px + 5, sy, SIDEBAR - 10, 22, 3, 0xFF16243A, Ui.TILE_ACTIVE_BORDER);
			else if (hover) Ui.fillRounded(g, px + 5, sy, SIDEBAR - 10, 22, 3, 0xFF161B23);
			Ui.fillRounded(g, px + 10, sy + 8, 6, 6, 3, presenceColor(CarryManager.presence(c.name)));
			Ui.drawClipped(g, font, c.name, Ui.REGULAR, px + 21, sy + 3, sel || hover ? Ui.TEXT : Ui.TEXT_MUTED, SIDEBAR - 30);
			String info = c.done() + "/" + c.requested() + (c.open() > 0 ? Lang.t("hypixelslayer.carry.open") + Format.fixedShort(c.open()) : Lang.t("hypixelslayer.carry_manager.paid"));
			Ui.drawClipped(g, font, info, Ui.SMALL, px + 21, sy + 13, c.open() > 0 && c.doneValue() > c.paid ? RED : Ui.TEXT_DIM, SIDEBAR - 30);
			final String name = c.name;
			hot(g, px + 5, sy, SIDEBAR - 10, 22, mx, my, () -> go(Page.CUSTOMER, name));
			sy += 24;
		}
		if (list.isEmpty()) {
			Ui.draw(g, font, Lang.t("hypixelslayer.carry.no_running_carries"), Ui.SMALL, px + 10, sy + 2, Ui.TEXT_DIM);
		}
		int by = py + ph - 56;
		g.fill(px + 8, by - 4, px + SIDEBAR - 8, by - 3, Ui.PANEL_BORDER);
		by = navEntry(g, px, by, mx, my, Items.GOLD_INGOT, Lang.t("hypixelslayer.carry.price_list"), Lang.t("hypixelslayer.carry.prices_and_discount"),
				page == Page.PRICES, () -> go(Page.PRICES, null));
		navEntry(g, px, by, mx, my, Items.CLOCK, Lang.t("hypixelslayer.gear_profile.history"), Lang.t("hypixelslayer.carry.earnings_regulars"),
				page == Page.HISTORY, () -> go(Page.HISTORY, null));
	}

	private int navEntry(GuiGraphicsExtractor g, int px, int sy, int mx, int my, net.minecraft.world.item.Item icon, String label, String sub,
						 boolean sel, Runnable action) {
		boolean hover = Ui.inside(mx, my, px + 5, sy, SIDEBAR - 10, 22);
		if (sel) Ui.box(g, px + 5, sy, SIDEBAR - 10, 22, 3, 0xFF16243A, Ui.TILE_ACTIVE_BORDER);
		else if (hover) Ui.fillRounded(g, px + 5, sy, SIDEBAR - 10, 22, 3, 0xFF161B23);
		g.item(new ItemStack(icon), px + 9, sy + 3);
		Ui.drawClipped(g, font, label, Ui.REGULAR, px + 29, sy + 3, sel || hover ? Ui.TEXT : Ui.TEXT_MUTED, SIDEBAR - 36);
		Ui.drawClipped(g, font, sub, Ui.SMALL, px + 29, sy + 13, Ui.TEXT_DIM, SIDEBAR - 36);
		hot(g, px + 5, sy, SIDEBAR - 10, 22, mx, my, action);
		return sy + 24;
	}

	private String openSummary() {
		int n = CarryManager.customers().size();
		return n == 0 ? Lang.t("hypixelslayer.carry.nothing_open") : n + Lang.t("hypixelslayer.carry.running");
	}

	private void go(Page p, String customer) {
		commitFocused();
		page = p;
		customerName = customer;
		scroll = 0;
		confirm = null;
		payInput = "";
	}

	// ------------------------------------------------------------------ Übersicht

	private int overview(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
		heading(g, Lang.t("hypixelslayer.carry.overview"), x, y);
		y += 22;
		long open = 0;
		int bossesLeft = 0;
		for (Customer c : CarryManager.customers()) {
			open += Math.max(0, c.open());
			bossesLeft += c.requested() - c.done();
		}
		long dayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
		long week = CarryManager.earnedSince(LocalDate.now().minusDays(6).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
		long weekMillis = CarryManager.carryMillisSince(LocalDate.now().minusDays(6));
		int gap = 6, fw = (w - gap * 3) / 4;
		SlayerPageScreen.drawStatBox(g, font, x, y, fw, Lang.t("hypixelslayer.carry.running_carries"), String.valueOf(CarryManager.customers().size()),
				bossesLeft + Lang.t("hypixelslayer.carry.bosses_left"), Ui.TEXT);
		SlayerPageScreen.drawStatBox(g, font, x + fw + gap, y, fw, Lang.t("hypixelslayer.carry.still_open"), Format.fixedShort(open), "Coins", open > 0 ? GOLD : GREEN);
		SlayerPageScreen.drawStatBox(g, font, x + (fw + gap) * 2, y, fw, Lang.t("hypixelslayer.carry.earned_today"),
				Format.fixedShort(CarryManager.earnedSince(dayStart)), Lang.t("hypixelslayer.carry.paid"), GREEN);
		SlayerPageScreen.drawStatBox(g, font, x + (fw + gap) * 3, y, fw, Lang.t("hypixelslayer.carry.coins_per_hour"),
				weekMillis > 60_000 ? Format.fixedShort(week / (weekMillis / 3_600_000.0)) : "–", Lang.t("hypixelslayer.carry.while_carrying_7_days"), GOLD);
		y += SlayerPageScreen.STAT_H + 10;

		if (CarryManager.customers().isEmpty()) {
			Ui.draw(g, font, Lang.t("hypixelslayer.carry.no_running_carries_yet"), Ui.REGULAR, x, y, Ui.TEXT_MUTED);
			y += 16;
			button(g, Lang.t("hypixelslayer.carry.create_first_customer"), x, y, 0, true, false, mx, my, () -> go(Page.NEW, null));
			y += 24;
		} else {
			Ui.draw(g, font, Lang.t("hypixelslayer.carry.running_carries"), Ui.SEMIBOLD, x, y, Ui.CYAN);
			y += 13;
			for (Customer c : CarryManager.customers()) {
				boolean hover = hovered(mx, my, x, y, w, 24);
				Ui.box(g, x, y, w, 24, 4, hover ? Ui.TILE_HOVER : Ui.TILE, hover ? Ui.TILE_BORDER_HOVER : Ui.TILE_BORDER);
				Presence pr = CarryManager.presence(c.name);
				Ui.fillRounded(g, x + 7, y + 9, 6, 6, 3, presenceColor(pr));
				Ui.draw(g, font, c.name, Ui.SEMIBOLD, x + 18, y + 4, Ui.TEXT);
				StringBuilder orders = new StringBuilder();
				for (Order o : c.orders) {
					if (!orders.isEmpty()) orders.append(", ");
					orders.append(o.done).append("/").append(o.requested).append(" ").append(CarryManager.shortCategory(o.category));
				}
				Ui.drawClipped(g, font, orders.toString(), Ui.SMALL, x + 18, y + 14, Ui.TEXT_MUTED, w / 2);
				String money = c.open() > 0 ? Lang.t("hypixelslayer.carry.open_2") + Format.fixedShort(c.open()) : Lang.t("hypixelslayer.carry.paid");
				int moneyColor = c.doneValue() > c.paid ? RED : c.open() > 0 ? GOLD : GREEN;
				Ui.draw(g, font, money, Ui.SEMIBOLD, x + w - 8 - Ui.width(font, money, Ui.SEMIBOLD), y + 4, moneyColor);
				String since = c.lastBossAt > 0 ? Lang.t("hypixelslayer.carry.last_boss") + ago(c.lastBossAt) + Lang.t("hypixelslayer.carry.ago") : Lang.t("hypixelslayer.carry.no_boss_yet");
				Ui.draw(g, font, since, Ui.SMALL, x + w - 8 - Ui.width(font, since, Ui.SMALL), y + 14, Ui.TEXT_DIM);
				final String name = c.name;
				if (hover) hot(g, x, y, w, 24, mx, my, () -> go(Page.CUSTOMER, name));
				y += 27;
			}
		}
		y += 6;
		return paragraph(g, Lang.t("hypixelslayer.carry.how_it_works_create_a"), x, y, w);
	}

	// ------------------------------------------------------------------ Neuer Kunde

	private int newCustomer(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
		heading(g, Lang.t("hypixelslayer.carry.new_customer_2"), x, y);
		y += 24;
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.player_name"), Ui.SEMIBOLD, x, y, Ui.TEXT);
		y += 12;
		field(g, "newName", x, y, 150, newName, Lang.t("hypixelslayer.carry.type_name"), "name", v -> newName = v, mx, my);
		y += 22;

		Ui.draw(g, font, Lang.t("hypixelslayer.carry.or_pick_from_your_lobby"), Ui.SMALL, x, y, Ui.TEXT_MUTED);
		y += 12;
		List<String> players = CarryManager.lobbyPlayers();
		if (players.isEmpty()) {
			Ui.draw(g, font, Lang.t("hypixelslayer.carry.no_other_players_found"), Ui.SMALL, x, y, Ui.TEXT_DIM);
			y += 14;
		} else {
			int cx = x;
			int shown = 0;
			for (String p : players) {
				if (shown++ >= 30) break;
				Presence pr = CarryManager.presence(p);
				int cwid = Ui.width(font, p, Ui.SMALL) + 18;
				if (cx + cwid > x + w) {
					cx = x;
					y += 17;
				}
				boolean sel = p.equalsIgnoreCase(newName);
				boolean hover = hovered(mx, my, cx, y, cwid, 14);
				Ui.box(g, cx, y, cwid, 14, 4, sel ? 0xFF16243A : hover ? Ui.TILE_HOVER : Ui.TILE, sel ? Ui.TILE_ACTIVE_BORDER : hover ? Ui.TILE_BORDER_HOVER : Ui.TILE_BORDER);
				Ui.fillRounded(g, cx + 5, y + 5, 4, 4, 2, presenceColor(pr));
				Ui.draw(g, font, p, Ui.SMALL, cx + 12, y + 4, sel ? Ui.TEXT : Ui.TEXT_MUTED);
				final String name = p;
				if (hover) hot(g, cx, y, cwid, 14, mx, my, () -> {
					focused = null;
					newName = name;
				});
				cx += cwid + 4;
			}
			y += 20;
		}

		y += 6;
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.order"), Ui.SEMIBOLD, x, y, Ui.TEXT);
		y += 13;
		y = orderBuilder(g, x, y, w, mx, my);
		y += 8;
		// Auch einen noch nicht bestätigten Namen im Eingabefeld berücksichtigen
		boolean valid = current("newName", newName).matches("[A-Za-z0-9_]{3,16}");
		button(g, Lang.t("hypixelslayer.carry.create_customer"), x, y, 0, valid, false, mx, my, () -> {
			if (!newName.matches("[A-Za-z0-9_]{3,16}")) return;
			Customer c = CarryManager.addCustomer(newName);
			CarryManager.addOrder(c, category(), amount);
			String name = c.name;
			newName = "";
			go(Page.CUSTOMER, name);
		});
		if (!valid) {
			Ui.draw(g, font, Lang.t("hypixelslayer.carry.enter_a_valid_player_name"),
					Ui.SMALL, x + 110, y + 5, Ui.TEXT_DIM);
		}
		return y + 26;
	}

	/** Slayer, Tier und Anzahl wählen, mit Preisvorschau. @return y darunter */
	private int orderBuilder(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
		SlayerLevels.Slayer s = SlayerLevels.SLAYERS.get(typeIndex);
		if (tier > s.maxTier()) tier = s.maxTier();
		int sw = 150;
		selector(g, s.type(), x, y, sw, SlayerHud.bossColor(s.type()), mx, my,
				() -> typeIndex = (typeIndex + SlayerLevels.SLAYERS.size() - 1) % SlayerLevels.SLAYERS.size(),
				() -> typeIndex = (typeIndex + 1) % SlayerLevels.SLAYERS.size());
		selector(g, "Tier " + SlayerLevels.roman(tier), x + sw + 6, y, 70, Ui.TEXT, mx, my,
				() -> tier = tier <= 1 ? s.maxTier() : tier - 1,
				() -> tier = tier >= s.maxTier() ? 1 : tier + 1);
		int ax = x + sw + 82;
		smallButton(g, "-", ax, y, 14, mx, my, () -> amount = Math.max(1, amount - (shift() ? 10 : 1)));
		field(g, "amount", ax + 16, y, 34, String.valueOf(amount), "", "digits", v -> {
			try {
				amount = Math.max(1, Math.min(999, Integer.parseInt(v.trim())));
			} catch (NumberFormatException ignored) {}
		}, mx, my);
		smallButton(g, "+", ax + 52, y, 14, mx, my, () -> amount = Math.min(999, amount + (shift() ? 10 : 1)));
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.bosses"), Ui.SMALL, ax + 70, y + 4, Ui.TEXT_MUTED);
		y += 19;

		String cat = category();
		long base = CarryManager.price(cat);
		long per = CarryManager.priceFor(cat, amount);
		String preview;
		int color = Ui.TEXT_MUTED;
		if (base <= 0) {
			preview = Lang.f("hypixelslayer.carry.no_price_set_for_yet", cat);
			color = Ui.TEXT_DIM;
		} else {
			preview = amount + " × " + Format.fixedShort(per) + " = " + Format.fixedShort(per * (double) amount) + " Coins"
					+ (per < base ? Lang.f("hypixelslayer.carry.bulk_discount", CarryManager.bulkPercent()) : "");
			color = GOLD;
		}
		Ui.drawClipped(g, font, preview, Ui.SMALL, x, y, color, w);
		return y + 12;
	}

	private String category() {
		return SlayerLevels.category(SlayerLevels.SLAYERS.get(typeIndex), tier);
	}

	// ------------------------------------------------------------------ Kunde

	private int customerPage(GuiGraphicsExtractor g, Customer c, int x, int y, int w, int mx, int my) {
		if (c == null) return y;
		Presence pr = CarryManager.presence(c.name);
		Ui.draw(g, font, c.name, Ui.HEADING, x, y + 3, Ui.TEXT);
		int nx = x + Ui.width(font, c.name, Ui.HEADING) + 8;
		String chip = switch (pr) {
			case NEARBY -> Lang.t("hypixelslayer.carry.near_you");
			case LOBBY -> Lang.t("hypixelslayer.carry.in_the_lobby");
			case OFFLINE -> Lang.t("hypixelslayer.carry.not_here");
		};
		int chipW = Ui.width(font, chip, Ui.SMALL) + 16;
		Ui.box(g, nx, y + 1, chipW, 13, 4, 0xFF151A22, Ui.TILE_BORDER);
		Ui.fillRounded(g, nx + 5, y + 5, 5, 5, 2, presenceColor(pr));
		Ui.draw(g, font, chip, Ui.SMALL, nx + 13, y + 4, Ui.TEXT_MUTED);
		String since = c.lastBossAt > 0 ? Lang.t("hypixelslayer.carry.last_boss") + ago(c.lastBossAt) + Lang.t("hypixelslayer.carry.ago") : Lang.t("hypixelslayer.carry.no_boss_yet");
		Ui.draw(g, font, since, Ui.SMALL, x + w - Ui.width(font, since, Ui.SMALL), y + 4, Ui.TEXT_DIM);
		y += 24;

		int gap = 6, fw = (w - gap * 3) / 4;
		SlayerPageScreen.drawStatBox(g, font, x, y, fw, Lang.t("hypixelslayer.carry.progress"), c.done() + " / " + c.requested(),
				Lang.t("hypixelslayer.carry.bosses_done"), c.allDone() ? GREEN : Ui.TEXT);
		int payColor = c.paid >= c.totalCost() ? GREEN : c.paid >= c.doneValue() ? GOLD : RED;
		SlayerPageScreen.drawStatBox(g, font, x + fw + gap, y, fw, Lang.t("hypixelslayer.carry.paid_2"), Format.fixedShort(c.paid) + " / " + Format.fixedShort(c.totalCost()),
				c.open() > 0 ? Lang.t("hypixelslayer.carry.open_2") + Format.fixedShort(c.open()) : Lang.t("hypixelslayer.carry.fully_paid"), payColor);
		double avg = c.avgKill();
		SlayerPageScreen.drawStatBox(g, font, x + (fw + gap) * 2, y, fw, Lang.t("hypixelslayer.carry.kill_time"), avg > 0 ? SlayerTracker.seconds(avg) : "–",
				c.killTimes.isEmpty() ? Lang.t("hypixelslayer.carry.no_boss_yet") : Lang.t("hypixelslayer.carry.last") + SlayerTracker.seconds(c.killTimes.getLast()), Ui.TEXT);
		double rest = c.remainingSeconds();
		double interval = c.avgInterval();
		SlayerPageScreen.drawStatBox(g, font, x + (fw + gap) * 3, y, fw, Lang.t("hypixelslayer.carry.time_left"),
				rest == 0 ? Lang.t("hypixelslayer.carry.done") : rest > 0 ? "≈ " + RngMeter.hoursMinutes(rest) : "–",
				interval > 0 ? "Ø " + SlayerTracker.seconds(interval) + Lang.t("hypixelslayer.carry.per_boss") : Lang.t("hypixelslayer.carry.after_2_bosses"), GREEN);
		y += SlayerPageScreen.STAT_H + 6;
		if (c.wrongTier > 0) {
			Ui.draw(g, font, c.wrongTier + Lang.t("hypixelslayer.carry.boss_es_spawned_with_the"),
					Ui.SMALL, x, y, RED);
			y += 12;
		}
		long unpaid = c.doneValue() - c.paid;
		if (unpaid > 0) {
			Ui.draw(g, font, Lang.f("hypixelslayer.carry.finished_bosses_worth_are_not", Format.fixedShort(unpaid)), Ui.SMALL, x, y, GOLD);
			y += 12;
		}
		y += 4;

		// ---------- Aufträge
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.orders"), Ui.SEMIBOLD, x, y, Ui.CYAN);
		y += 13;
		for (Order o : new ArrayList<>(c.orders)) {
			Ui.box(g, x, y, w, 20, 4, Ui.TILE, Ui.TILE_BORDER);
			Ui.drawClipped(g, font, o.category, Ui.REGULAR, x + 7, y + 6, o.finished() ? GREEN : SlayerHud.bossColor(o.category), 120);
			int bx = x + 132;
			Ui.draw(g, font, Lang.t("hypixelslayer.carry.done_2"), Ui.SMALL, bx, y + 7, Ui.TEXT_DIM);
			bx += Ui.width(font, Lang.t("hypixelslayer.carry.done_2"), Ui.SMALL) + 4;
			smallButton(g, "-", bx, y + 3, 12, mx, my, () -> CarryManager.changeDone(c, o, -1));
			String done = String.valueOf(o.done);
			Ui.drawCentered(g, font, done, Ui.SEMIBOLD, bx + 24, y + 6, Ui.TEXT, false);
			smallButton(g, "+", bx + 36, y + 3, 12, mx, my, () -> CarryManager.changeDone(c, o, 1));
			bx += 54;
			Ui.draw(g, font, Lang.t("hypixelslayer.carry.of"), Ui.SMALL, bx, y + 7, Ui.TEXT_DIM);
			bx += Ui.width(font, Lang.t("hypixelslayer.carry.of"), Ui.SMALL) + 4;
			smallButton(g, "-", bx, y + 3, 12, mx, my, () -> CarryManager.changeRequested(c, o, -1));
			Ui.drawCentered(g, font, String.valueOf(o.requested), Ui.SEMIBOLD, bx + 24, y + 6, Ui.TEXT, false);
			smallButton(g, "+", bx + 36, y + 3, 12, mx, my, () -> CarryManager.changeRequested(c, o, 1));
			String total = Format.fixedShort(o.total());
			int rx = x + w - 20;
			Ui.draw(g, font, total, Ui.SMALL, rx - 6 - Ui.width(font, total, Ui.SMALL), y + 7, GOLD);
			boolean xHover = hovered(mx, my, rx, y + 3, 14, 14);
			Ui.draw(g, font, "x", Ui.SEMIBOLD, rx + 4, y + 5, xHover ? RED : Ui.TEXT_DIM);
			if (xHover) {
				tooltip = Lang.t("hypixelslayer.carry.remove_order");
				hot(g, rx, y + 3, 14, 14, mx, my, () -> CarryManager.removeOrder(c, o));
			}
			if (hovered(mx, my, x, y, 128, 20)) {
				tooltip = o.category + "\n" + Lang.t("hypixelslayer.carry.price_per_boss") + Format.fixedShort(o.pricePer)
						+ "\n" + Lang.t("hypixelslayer.carry.created") + dateTime(o.createdAt);
			}
			y += 23;
		}
		if (c.orders.isEmpty()) {
			Ui.draw(g, font, Lang.t("hypixelslayer.carry.no_orders_add_one_below"), Ui.SMALL, x, y, Ui.TEXT_DIM);
			y += 13;
		}
		y += 4;
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.add_order"), Ui.SMALL, x, y, Ui.TEXT_MUTED);
		y += 11;
		y = orderBuilder(g, x, y, w - 90, mx, my);
		button(g, Lang.t("hypixelslayer.gear_pick.add"), x + w - 80, y - 31, 80, true, false, mx, my, () -> CarryManager.addOrder(c, category(), amount));
		y += 10;

		// ---------- Zahlung
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.payment"), Ui.SEMIBOLD, x, y, Ui.CYAN);
		y += 13;
		field(g, "pay", x, y, 90, payInput, Lang.t("hypixelslayer.carry.e_g_1_5m"), "number", v -> payInput = v, mx, my);
		int bx = x + 96;
		bx += button(g, Lang.t("hypixelslayer.carry.add"), bx, y - 1, 0, !current("pay", payInput).isBlank(), false, mx, my, () -> {
			long v = parseCoins(payInput);
			if (v > 0) CarryManager.addPayment(c, v, false);
			payInput = "";
		}) + 6;
		if (c.open() > 0) {
			bx += button(g, Lang.t("hypixelslayer.carry.rest_paid") + Format.fixedShort(c.open()) + ")", bx, y - 1, 0, true, false, mx, my,
					() -> CarryManager.addPayment(c, c.open(), false)) + 6;
		}
		y += 20;
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.payments_by_trade_are_detected"), Ui.SMALL, x, y, Ui.TEXT_DIM);
		y += 16;

		// ---------- Party-Chat
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.send_to_party_chat"), Ui.SEMIBOLD, x, y, Ui.CYAN);
		y += 13;
		bx = x;
		bx += partyButton(g, Lang.t("hypixelslayer.carry.progress"), CarryManager.progressMessage(c), bx, y, mx, my) + 6;
		bx += partyButton(g, Lang.t("hypixelslayer.carry.still_open"), CarryManager.openMessage(c), bx, y, mx, my) + 6;
		partyButton(g, Lang.t("hypixelslayer.carry.done_thanks"), CarryManager.doneMessage(c), bx, y, mx, my);
		y += 26;

		// ---------- Abschließen / Löschen
		g.fill(x, y, x + w, y + 1, Ui.PANEL_BORDER);
		y += 8;
		String finishKey = "finish:" + c.name, deleteKey = "delete:" + c.name;
		bx = x;
		bx += button(g, finishKey.equals(confirm) ? Lang.t("hypixelslayer.carry.really_finish") : Lang.t("hypixelslayer.carry.finish_to_history"),
				bx, y, 0, true, false, mx, my, () -> {
					if (confirmed(finishKey)) {
						CarryManager.finishCustomer(c);
						go(Page.OVERVIEW, null);
					}
				}) + 6;
		button(g, deleteKey.equals(confirm) ? Lang.t("hypixelslayer.carry.really_delete") : Lang.t("hypixelslayer.carry.delete_customer"),
				bx, y, 0, true, true, mx, my, () -> {
					if (confirmed(deleteKey)) {
						CarryManager.deleteCustomer(c);
						go(Page.OVERVIEW, null);
					}
				});
		y += 22;
		return paragraph(g, Lang.t("hypixelslayer.carry.finishing_saves_the_orders_to"), x, y, w);
	}

	private int partyButton(GuiGraphicsExtractor g, String label, String message, int x, int y, int mx, int my) {
		int w = button(g, label, x, y, 0, true, false, mx, my, () -> CarryManager.sendParty(message));
		if (hovered(mx, my, x, y, w, 16)) tooltip = Lang.t("hypixelslayer.carry.sends_to_party_chat") + message;
		return w;
	}

	// ------------------------------------------------------------------ Preisliste

	private int prices(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
		heading(g, Lang.t("hypixelslayer.carry.price_list"), x, y);
		y += 22;
		y = paragraph(g, Lang.t("hypixelslayer.carry.price_per_boss_for_each"), x, y, w) + 6;
		int labelW = 112;
		int fieldW = Math.min(56, (w - labelW) / 5 - 4);
		for (int t = 1; t <= 5; t++) {
			Ui.drawCentered(g, font, "Tier " + SlayerLevels.roman(t), Ui.SMALL, x + labelW + (t - 1) * (fieldW + 4) + fieldW / 2, y, Ui.TEXT_MUTED, false);
		}
		y += 12;
		for (SlayerLevels.Slayer s : SlayerLevels.SLAYERS) {
			Ui.drawClipped(g, font, s.type(), Ui.SMALL, x, y + 4, SlayerHud.bossColor(s.type()), labelW - 6);
			for (int t = 1; t <= s.maxTier(); t++) {
				String cat = SlayerLevels.category(s, t);
				long p = CarryManager.price(cat);
				field(g, "price:" + cat, x + labelW + (t - 1) * (fieldW + 4), y, fieldW, p > 0 ? Format.fixedShort(p) : "", "–", "number",
						v -> CarryManager.setPrice(cat, parseCoins(v)), mx, my);
			}
			y += 18;
		}
		y += 8;
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.bulk_discount_2"), Ui.SEMIBOLD, x, y, Ui.CYAN);
		y += 13;
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.from"), Ui.SMALL, x, y + 4, Ui.TEXT_MUTED);
		field(g, "bulkMin", x + 16, y, 36, String.valueOf(CarryManager.bulkMin()), "", "digits", v -> {
			try {
				CarryManager.setBulk(Integer.parseInt(v.trim()), CarryManager.bulkPercent());
			} catch (NumberFormatException ignored) {}
		}, mx, my);
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.bosses_2"), Ui.SMALL, x + 58, y + 4, Ui.TEXT_MUTED);
		field(g, "bulkPercent", x + 100, y, 30, String.valueOf(CarryManager.bulkPercent()), "", "digits", v -> {
			try {
				CarryManager.setBulk(CarryManager.bulkMin(), Integer.parseInt(v.trim()));
			} catch (NumberFormatException ignored) {}
		}, mx, my);
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.discount_0_off"), Ui.SMALL, x + 136, y + 4, Ui.TEXT_MUTED);
		y += 24;
		return paragraph(g, Lang.t("hypixelslayer.carry.warnings_and_the_carry_hud"), x, y, w);
	}

	// ------------------------------------------------------------------ Historie

	private int historyPage(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
		heading(g, Lang.t("hypixelslayer.carry.history_and_earnings"), x, y);
		y += 22;
		ZoneId zone = ZoneId.systemDefault();
		long today = CarryManager.earnedSince(LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli());
		long week = CarryManager.earnedSince(LocalDate.now().minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli());
		long total = CarryManager.earnedSince(0);
		long allMillis = CarryManager.carryMillisSince(LocalDate.of(2000, 1, 1));
		int gap = 6, fw = (w - gap * 3) / 4;
		SlayerPageScreen.drawStatBox(g, font, x, y, fw, Lang.t("hypixelslayer.bank.today_2"), Format.fixedShort(today), Lang.t("hypixelslayer.carry.earned"), GREEN);
		SlayerPageScreen.drawStatBox(g, font, x + fw + gap, y, fw, Lang.t("hypixelslayer.bank.last_7_days"), Format.fixedShort(week), Lang.t("hypixelslayer.carry.earned"), GREEN);
		SlayerPageScreen.drawStatBox(g, font, x + (fw + gap) * 2, y, fw, Lang.t("hypixelslayer.bank.total"), Format.fixedShort(total),
				CarryManager.history().size() + Lang.t("hypixelslayer.carry.orders_2"), GOLD);
		SlayerPageScreen.drawStatBox(g, font, x + (fw + gap) * 3, y, fw, Lang.t("hypixelslayer.carry.coins_per_hour"),
				allMillis > 60_000 ? Format.fixedShort(total / (allMillis / 3_600_000.0)) : "–",
				allMillis > 0 ? RngMeter.hoursMinutes(allMillis / 1000.0) + Lang.t("hypixelslayer.carry.carry_time") : Lang.t("hypixelslayer.carry.while_carrying"), GOLD);
		y += SlayerPageScreen.STAT_H + 10;

		// Stammkunden
		Map<String, long[]> regulars = new LinkedHashMap<>(); // {Aufträge, Bosse, bezahlt, zuletzt}
		for (Record r : CarryManager.history()) {
			long[] v = regulars.computeIfAbsent(r.customer.toLowerCase(), k -> new long[4]);
			v[0]++;
			v[1] += r.done;
			v[3] = Math.max(v[3], r.end);
		}
		Map<String, String> names = new HashMap<>();
		for (Record r : CarryManager.history()) names.put(r.customer.toLowerCase(), r.customer);
		for (CarryManager.Payment p : CarryManager.payments()) {
			long[] v = regulars.get(p.customer.toLowerCase());
			if (v != null) v[2] += p.amount;
		}
		List<Map.Entry<String, long[]>> sorted = new ArrayList<>(regulars.entrySet());
		sorted.sort((a, b) -> Long.compare(b.getValue()[2], a.getValue()[2]));
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.regulars"), Ui.SEMIBOLD, x, y, Ui.CYAN);
		y += 13;
		int[] col = {x + 4, x + w * 45 / 100, x + w * 60 / 100, x + w * 80 / 100, x + w - 4};
		Ui.draw(g, font, "Name", Ui.SMALL, col[0], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.carry.orders"), col[1], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.csv_export.bosses"), col[2], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.carry.paid_2"), col[3], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.carry.last_2"), col[4], y, Ui.TEXT_MUTED);
		y += 11;
		g.fill(x, y, x + w, y + 1, Ui.PANEL_BORDER);
		y += 3;
		if (sorted.isEmpty()) {
			Ui.draw(g, font, Lang.t("hypixelslayer.carry.no_finished_orders_yet"), Ui.SMALL, x + 4, y, Ui.TEXT_DIM);
			y += ROW;
		}
		for (int i = 0; i < Math.min(10, sorted.size()); i++) {
			long[] v = sorted.get(i).getValue();
			Ui.draw(g, font, names.get(sorted.get(i).getKey()), Ui.SMALL, col[0], y, Ui.TEXT);
			right(g, String.valueOf(v[0]), col[1], y, Ui.TEXT_MUTED);
			right(g, String.valueOf(v[1]), col[2], y, Ui.TEXT_MUTED);
			right(g, Format.fixedShort(v[2]), col[3], y, GOLD);
			right(g, date(v[3]), col[4], y, Ui.TEXT_DIM);
			y += ROW;
		}
		y += 8;

		// Letzte Aufträge
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.recent_orders"), Ui.SEMIBOLD, x, y, Ui.CYAN);
		y += 13;
		int[] c2 = {x + 4, x + w * 22 / 100, x + w * 48 / 100, x + w * 82 / 100, x + w - 4};
		Ui.draw(g, font, Lang.t("hypixelslayer.csv_export.date"), Ui.SMALL, c2[0], y, Ui.TEXT_MUTED);
		Ui.draw(g, font, Lang.t("hypixelslayer.csv_export.customer"), Ui.SMALL, c2[1], y, Ui.TEXT_MUTED);
		Ui.draw(g, font, Lang.t("hypixelslayer.carry.order"), Ui.SMALL, c2[2], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.csv_export.amount_2"), c2[3], y, Ui.TEXT_MUTED);
		right(g, Lang.t("hypixelslayer.carry.kill"), c2[4], y, Ui.TEXT_MUTED);
		y += 11;
		g.fill(x, y, x + w, y + 1, Ui.PANEL_BORDER);
		y += 3;
		List<Record> hist = CarryManager.history();
		if (hist.isEmpty()) {
			Ui.draw(g, font, "–", Ui.SMALL, x + 4, y, Ui.TEXT_DIM);
			y += ROW;
		}
		for (int i = hist.size() - 1, n = 0; i >= 0 && n < 15; i--, n++) {
			Record r = hist.get(i);
			Ui.draw(g, font, date(r.end), Ui.SMALL, c2[0], y, Ui.TEXT_DIM);
			Ui.drawClipped(g, font, r.customer, Ui.SMALL, c2[1], y, Ui.TEXT, c2[2] - c2[1] - 4);
			Ui.drawClipped(g, font, r.done + "/" + r.amount + " " + CarryManager.shortCategory(r.category), Ui.SMALL, c2[2], y, Ui.TEXT_MUTED, c2[3] - c2[2] - 40);
			right(g, Format.fixedShort(r.total), c2[3], y, GOLD);
			right(g, r.avgKill > 0 ? SlayerTracker.seconds(r.avgKill) : "–", c2[4], y, Ui.TEXT_MUTED);
			y += ROW;
		}
		return y + 6;
	}

	// ------------------------------------------------------------------ Bausteine

	private void heading(GuiGraphicsExtractor g, String text, int x, int y) {
		Ui.draw(g, font, text, Ui.HEADING, x, y + 3, Ui.TEXT);
	}

	private int paragraph(GuiGraphicsExtractor g, String text, int x, int y, int w) {
		for (String line : Ui.wrap(font, text, Ui.SMALL, w)) {
			Ui.draw(g, font, line, Ui.SMALL, x, y, Ui.TEXT_DIM);
			y += 10;
		}
		return y;
	}

	/** Knopf; width 0 = passend zum Text. @return seine Breite */
	private int button(GuiGraphicsExtractor g, String label, int x, int y, int width, boolean enabled, boolean danger, int mx, int my, Runnable action) {
		int w = width > 0 ? width : Ui.width(font, label, Ui.SMALL) + 16;
		boolean hover = enabled && hovered(mx, my, x, y, w, 16);
		int fill = !enabled ? 0xFF1A1E25 : danger ? (hover ? 0xFFB83A48 : 0xFF8E2C37) : (hover ? 0xFF3A7BEA : Ui.BLUE);
		int border = !enabled ? Ui.TILE_BORDER : danger ? 0xFFD9505F : Ui.BLUE_BORDER;
		Ui.box(g, x, y, w, 16, 4, fill, border);
		Ui.drawCentered(g, font, label, Ui.SMALL, x + w / 2, y + 4, enabled ? Ui.TEXT : Ui.TEXT_DIM, false);
		if (hover) hot(g, x, y, w, 16, mx, my, action);
		return w;
	}

	private void smallButton(GuiGraphicsExtractor g, String label, int x, int y, int w, int mx, int my, Runnable action) {
		boolean hover = hovered(mx, my, x, y, w, 14);
		Ui.box(g, x, y, w, 14, 3, hover ? Ui.TILE_HOVER : 0xFF151A22, hover ? Ui.TILE_BORDER_HOVER : Ui.TILE_BORDER);
		Ui.drawCentered(g, font, label, Ui.SEMIBOLD, x + w / 2, y + 3, hover ? Ui.TEXT : Ui.TEXT_MUTED, false);
		if (hover) hot(g, x, y, w, 14, mx, my, action);
	}

	/** Auswahl mit "<" und ">" an den Seiten. */
	private void selector(GuiGraphicsExtractor g, String value, int x, int y, int w, int color, int mx, int my, Runnable prev, Runnable next) {
		Ui.box(g, x, y, w, 15, 4, 0xFF0A0D11, 0xFF3A4250);
		boolean lh = hovered(mx, my, x, y, 14, 15), rh = hovered(mx, my, x + w - 14, y, 14, 15);
		Ui.drawCentered(g, font, "<", Ui.SEMIBOLD, x + 7, y + 4, lh ? Ui.TEXT : Ui.TEXT_MUTED, false);
		Ui.drawCentered(g, font, ">", Ui.SEMIBOLD, x + w - 7, y + 4, rh ? Ui.TEXT : Ui.TEXT_MUTED, false);
		Ui.drawCentered(g, font, value, Ui.SMALL, x + w / 2, y + 4, color, false);
		if (lh) hot(g, x, y, 14, 15, mx, my, prev);
		if (rh) hot(g, x + w - 14, y, 14, 15, mx, my, next);
		if (hovered(mx, my, x + 14, y, w - 28, 15)) hot(g, x + 14, y, w - 28, 15, mx, my, next);
	}

	/**
	 * Eingabefeld. Beim Klick wird es aktiv; der Wert wird bei Enter, beim Klick woanders oder beim Seitenwechsel übernommen.
	 * filter: "name" (Spielername), "digits" (Ziffern), "number" (Coins wie 1.5m, auch negativ)
	 */
	private void field(GuiGraphicsExtractor g, String id, int x, int y, int w, String value, String placeholder, String filter,
					   Consumer<String> commit, int mx, int my) {
		boolean active = id.equals(focused);
		boolean hover = hovered(mx, my, x, y, w, 15);
		Ui.box(g, x, y, w, 15, 3, 0xFF0A0D11, active ? Ui.BLUE_BORDER : hover ? 0xFF4A5363 : 0xFF3A4250);
		String text = active ? buffer : value;
		if (text.isEmpty() && !active) {
			Ui.drawClipped(g, font, placeholder, Ui.SMALL, x + 4, y + 4, Ui.TEXT_DIM, w - 8);
		} else {
			// Beim Tippen das Ende zeigen
			String shown = text;
			while (!shown.isEmpty() && Ui.width(font, shown, Ui.SMALL) > w - 10) shown = shown.substring(1);
			Ui.draw(g, font, shown, Ui.SMALL, x + 4, y + 4, Ui.TEXT);
			if (active && (System.currentTimeMillis() / 500) % 2 == 0) {
				int cx = x + 5 + Ui.width(font, shown, Ui.SMALL);
				g.fill(cx, y + 3, cx + 1, y + 12, Ui.TEXT);
			}
		}
		commits.put(id, commit);
		filters.put(id, filter);
		if (hover) {
			fieldHotspots.put(id, hotspots.size());
			hotspots.add(new Ui.Hotspot(x, y, w, 15, () -> {
				if (id.equals(focused)) return;
				commitFocused();
				focused = id;
				// Coins zum Bearbeiten als Rohwert (z. B. 1500000 statt 1,50M)
				buffer = filter.equals("number") && !value.isEmpty() ? rawCoins(value) : value;
			}));
			g.requestCursor(CursorTypes.IBEAM);
		}
	}

	private static String rawCoins(String shown) {
		long v = parseCoins(shown);
		return v != 0 ? String.valueOf(v) : shown;
	}

	/** Wert eines Felds inklusive noch nicht bestätigter Eingabe. */
	private String current(String id, String value) {
		return id.equals(focused) ? buffer : value;
	}

	private void commitFocused() {
		if (focused == null) return;
		Consumer<String> c = commits.get(focused);
		String value = buffer;
		focused = null;
		if (c != null) c.accept(value);
	}

	/** "1.5m", "1,5M", "500k", "1500000", "-500k" → Coins. */
	private static long parseCoins(String s) {
		if (s == null || s.isBlank()) return 0;
		String t = s.trim().replace(" ", "");
		boolean neg = t.startsWith("-");
		if (neg) t = t.substring(1);
		// Deutsches Komma als Dezimaltrennzeichen, wenn es kein Tausenderpunkt-Format ist
		if (t.matches("\\d+,\\d+[kKmMbB]?")) t = t.replace(',', '.');
		else t = t.replace(".", t.matches("\\d{1,3}(\\.\\d{3})+") ? "" : ".");
		try {
			long v = Math.round(PurseApi.parse(t));
			return neg ? -v : v;
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private boolean confirmed(String key) {
		if (key.equals(confirm) && System.currentTimeMillis() > confirmUntil - 3500) {
			confirm = null;
			return true;
		}
		confirm = key;
		confirmUntil = System.currentTimeMillis() + 4000;
		return false;
	}

	private boolean hovered(int mx, int my, int x, int y, int w, int h) {
		return my >= top && my < bottom && Ui.inside(mx, my, x, y, w, h);
	}

	private void hot(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, Runnable action) {
		hotspots.add(new Ui.Hotspot(x, y, w, h, action));
		if (Ui.inside(mx, my, x, y, w, h)) g.requestCursor(CursorTypes.POINTING_HAND);
	}

	private void right(GuiGraphicsExtractor g, String s, int rightX, int y, int color) {
		Ui.draw(g, font, s, Ui.SMALL, rightX - Ui.width(font, s, Ui.SMALL), y, color);
	}

	private static int presenceColor(Presence p) {
		return switch (p) {
			case NEARBY -> GREEN;
			case LOBBY -> GOLD;
			case OFFLINE -> 0xFF5F6875;
		};
	}

	private static String ago(long millis) {
		long s = Math.max(0, (System.currentTimeMillis() - millis) / 1000);
		if (s < 3600) return String.format("%d:%02d", s / 60, s % 60);
		return RngMeter.hoursMinutes(s);
	}

	private static String date(long millis) {
		if (millis <= 0) return "–";
		return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(Lang.german() ? "dd.MM.yy" : "MM/dd/yy"));
	}

	private static String dateTime(long millis) {
		return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(Lang.german() ? "dd.MM.yyyy HH:mm" : "MM/dd/yyyy h:mm a"));
	}

	private boolean shift() {
		return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
	}

	// ------------------------------------------------------------------ Eingaben

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
			List<Ui.Hotspot> list = List.copyOf(hotspots);
			for (int i = 0; i < list.size(); i++) {
				Ui.Hotspot h = list.get(i);
				if (!h.contains(event.x(), event.y())) continue;
				// Erst die laufende Eingabe übernehmen (außer man klickt in genau dieses Feld), dann die Aktion
				Integer own = focused != null ? fieldHotspots.get(focused) : null;
				if (own == null || own != i) commitFocused();
				h.action().run();
				return true;
			}
			// Klick ins Leere: Eingabe übernehmen
			commitFocused();
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (focused != null) {
			switch (event.key()) {
				case InputConstants.KEY_BACKSPACE -> {
					if (!buffer.isEmpty()) buffer = buffer.substring(0, buffer.length() - 1);
				}
				case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER, InputConstants.KEY_TAB -> commitFocused();
				case InputConstants.KEY_ESCAPE -> focused = null;
				default -> {}
			}
			return true; // andere Tasten (z. B. E) sollen das Menü nicht schließen
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (focused == null) return super.charTyped(event);
		String c = event.codepointAsString();
		String filter = filters.getOrDefault(focused, "name");
		boolean ok = switch (filter) {
			case "digits" -> c.matches("\\d") && buffer.length() < 4;
			case "number" -> c.matches("[\\d.,kKmMbB-]") && buffer.length() < 14;
			default -> c.matches("[A-Za-z0-9_]") && buffer.length() < 16;
		};
		if (ok) buffer += c;
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		scroll = Math.max(0, Math.min(maxScroll, scroll - scrollY * 18));
		return true;
	}

	/** Minecraft 26.3 (SDL): getippte Zeichen kommen nur an, solange die Texteingabe eingeschaltet ist. */
	private boolean textInput = false;

	private void syncTextInput(boolean want) {
		if (want == textInput) return;
		textInput = want;
		if (want) minecraft.textInputManager().startTextInput(this);
		else minecraft.textInputManager().stopTextInput(this);
	}

	@Override
	public void removed() {
		syncTextInput(false);
		super.removed();
	}

	@Override
	public void onClose() {
		commitFocused();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
