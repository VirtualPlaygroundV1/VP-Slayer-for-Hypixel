package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.gear.GearList;
import io.github.virtualplaygroundv1.hypixelslayer.client.hud.SlayerHud;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.Format;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.PurseApi;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SkyblockItems;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SlayerProfitTracker;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.KillStats;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.MayorInfo;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.RngMeter;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.Sidebar;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerLevels;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerTracker;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Gear-Helfer, Hauptseite (Profil-Ansicht): Spielerfigur, Rüstung, Ausrüstung, Inventar, Session, Slayer-Level,
 * Gear-Liste mit Check (grün = dabei, rot = fehlt), Hotbar, Bestzeiten pro Tier, Drops und Knöpfe.
 * Ein Klick auf einen Slayer bei den Leveln wählt, welcher Slayer unten gezeigt wird.
 */
public class GearProfileScreen extends Screen {
	private static final int TOP = 24, PAD = 8, GAP = 6;

	private final Screen parent;
	private final List<Ui.Hotspot> hotspots = new ArrayList<>();
	private String type;
	private ItemStack hoverStack;
	private String hoverText;

	public GearProfileScreen(Screen parent) {
		super(Component.literal("Gear"));
		this.parent = parent;
		type = GearList.currentType();
		if (type == null) {
			for (String t : GearList.TYPES) if (type == null && GearList.hasList(t)) type = t;
		}
		if (type == null) type = GearList.TYPES.getFirst();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hotspots.clear();
		hoverStack = null;
		hoverText = null;

		int pw = Math.min(width - 16, 540), ph = Math.min(height - 12, 330);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		Ui.box(g, px, py, pw, ph, 6, Ui.PANEL, Ui.PANEL_BORDER);
		if (minecraft.player == null) {
			// Aus dem Titelbildschirm (Mod Menu) geöffnet: kein Spieler, kein Inventar
			boolean backHover = Ui.inside(mx, my, px + 6, py + 4, 16, 16);
			Ui.draw(g, font, "<", Ui.SEMIBOLD, px + 11, py + 8, backHover ? Ui.TEXT : Ui.TEXT_MUTED);
			hotspots.add(new Ui.Hotspot(px + 6, py + 4, 16, 16, this::onClose));
			Ui.drawCentered(g, font, Lang.t("hypixelslayer.gear_profile.the_gear_helper_needs_a"),
					Ui.REGULAR, px + pw / 2, py + ph / 2 - 4, Ui.TEXT_MUTED, false);
			return;
		}
		topBar(g, px, py, pw, mx, my);

		int x0 = px + PAD, y0 = py + TOP + PAD, w = pw - 2 * PAD;
		int h1 = 100, h2 = 96;
		int h3 = Math.max(60, py + ph - PAD - (y0 + h1 + GAP + h2 + GAP));

		// Reihe 1: Figur, Rüstung, Ausrüstung, Inventar, Session
		int modelW = 56, colW = 26, invW = 9 * GearUi.SLOT + 12;
		int x = x0;
		model(g, x, y0, modelW, h1, mx, my);
		x += modelW + GAP;
		armor(g, x, y0, colW, h1, mx, my);
		x += colW + GAP;
		equipment(g, x, y0, colW, h1, mx, my);
		x += colW + GAP;
		inventory(g, x, y0, invW, h1, mx, my);
		x += invW + GAP;
		session(g, x, y0, x0 + w - x, h1);

		// Reihe 2: Slayer-Level, Gear-Liste, Hotbar
		int y1 = y0 + h1 + GAP;
		int lvlW = 124, hotW = 3 * GearUi.SLOT + 12;
		levels(g, x0, y1, lvlW, h2, mx, my);
		gearList(g, x0 + lvlW + GAP, y1, w - lvlW - hotW - 2 * GAP, h2, mx, my);
		hotbar(g, x0 + w - hotW, y1, hotW, h2, mx, my);

		// Reihe 3: Bestzeiten, Drops, Knöpfe
		int y2 = y1 + h2 + GAP;
		int tierW = Math.min(250, w / 2), actW = 86;
		tiers(g, x0, y2, tierW, h3);
		drops(g, x0 + tierW + GAP, y2, w - tierW - actW - 2 * GAP, h3);
		actions(g, x0 + w - actW, y2, actW, h3, mx, my);

		if (hoverStack != null && !hoverStack.isEmpty()) g.setTooltipForNextFrame(font, hoverStack, mx, my);
		else if (hoverText != null) {
			List<Component> lines = new ArrayList<>();
			for (String l : hoverText.split("\n")) lines.add(Component.literal(l));
			g.setComponentTooltipForNextFrame(font, lines, mx, my);
		}
	}

	// ------------------------------------------------------------------ Kopfzeile

	private void topBar(GuiGraphicsExtractor g, int px, int py, int pw, int mx, int my) {
		Ui.fillRoundedTop(g, px + 1, py + 1, pw - 2, TOP - 1, 5, Ui.HEADER_TOP);
		g.fill(px + 1, py + TOP, px + pw - 1, py + TOP + 1, Ui.PANEL_BORDER);
		boolean backHover = Ui.inside(mx, my, px + 6, py + 4, 16, 16);
		Ui.draw(g, font, "<", Ui.SEMIBOLD, px + 11, py + 8, backHover ? Ui.TEXT : Ui.TEXT_MUTED);
		hotspots.add(new Ui.Hotspot(px + 6, py + 4, 16, 16, this::onClose));
		String name = minecraft.player != null ? minecraft.player.getName().getString() : "";
		Ui.draw(g, font, name, Ui.SEMIBOLD, px + 28, py + 8, Ui.CYAN);
		int nx = px + 28 + Ui.width(font, name, Ui.SEMIBOLD) + 8;
		String quest = SlayerProfitTracker.hasCategory() && SlayerTracker.questVisible()
				? Lang.t("hypixelslayer.gear_profile.quest") + SlayerProfitTracker.category() : Lang.t("hypixelslayer.gear_profile.no_quest");
		Ui.draw(g, font, quest, Ui.SMALL, nx, py + 9, SlayerTracker.questVisible() ? GearUi.GOLD : Ui.TEXT_DIM);

		boolean closeHover = Ui.inside(mx, my, px + pw - 20, py + 4, 14, 16);
		Ui.draw(g, font, "x", Ui.SEMIBOLD, px + pw - 16, py + 8, closeHover ? Ui.TEXT : Ui.TEXT_MUTED);
		hotspots.add(new Ui.Hotspot(px + pw - 20, py + 4, 14, 16, () -> minecraft.gui.setScreen(null)));
		int bx = SlayerPageScreen.drawTopButton(g, font, hotspots, Lang.t("hypixelslayer.gear_profile.edit_grid"), px + pw - 26, py - 1, mx, my,
				() -> minecraft.gui.setScreen(new GearGridScreen(this, type)));
		SlayerPageScreen.drawTopButton(g, font, hotspots, Lang.t("hypixelslayer.gear_profile.edit_list"), bx - 5, py - 1, mx, my,
				() -> minecraft.gui.setScreen(new GearListScreen(this, type)));
	}

	// ------------------------------------------------------------------ Reihe 1

	private void model(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
		Ui.box(g, x, y, w, h, 4, 0xFF0F1319, Ui.TILE_BORDER);
		if (minecraft.player == null) return;
		InventoryScreen.extractEntityInInventoryFollowsMouse(g, x + 2, y + 2, x + w - 2, y + h - 2, 36, 0.0625f, mx, my, minecraft.player);
	}

	private void armor(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
		Ui.box(g, x, y, w, h, 4, 0xFF0F1319, Ui.TILE_BORDER);
		Set<String> ids = listIds();
		// Fehlende Rüstungsteile der Liste zeigen sich rot in leeren Slots
		Deque<GearList.Entry> missingArmor = new ArrayDeque<>();
		for (GearList.Entry e : GearList.Check.missing(type, false)) if (e.kind == GearList.Kind.ARMOR) missingArmor.add(e);
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		for (int i = 0; i < 4; i++) {
			int sx = x + (w - GearUi.SLOT) / 2, sy = y + 8 + i * (GearUi.SLOT + 2);
			ItemStack st = minecraft.player.getItemBySlot(slots[i]);
			String id = SkyblockItems.internalName(st);
			if (!st.isEmpty()) {
				if (GearUi.slot(g, font, sx, sy, st, id != null && ids.contains(id) ? GearUi.OK : GearUi.NONE, false, mx, my)) hoverStack = st;
			} else if (!missingArmor.isEmpty()) {
				GearList.Entry e = missingArmor.poll();
				ItemStack icon = e.iconStack();
				if (GearUi.slot(g, font, sx, sy, icon, GearUi.MISSING, true, mx, my)) hoverText = Lang.t("hypixelslayer.gear_profile.missing") + e.name;
			} else {
				GearUi.slot(g, font, sx, sy, ItemStack.EMPTY, GearUi.NONE, false, mx, my);
			}
		}
		Ui.drawCentered(g, font, Lang.t("hypixelslayer.gear_profile.armor"), Ui.SMALL, x + w / 2, y + h - 12, Ui.TEXT_DIM, false);
	}

	private void equipment(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
		Ui.box(g, x, y, w, h, 4, 0xFF0F1319, Ui.TILE_BORDER);
		Set<String> ids = listIds();
		List<String> eq = GearList.equipmentIds();
		for (int i = 0; i < 4; i++) {
			int sx = x + (w - GearUi.SLOT) / 2, sy = y + 8 + i * (GearUi.SLOT + 2);
			String id = i < eq.size() ? eq.get(i) : null;
			if (id == null || id.isEmpty()) {
				boolean hover = GearUi.slot(g, font, sx, sy, ItemStack.EMPTY, GearUi.NONE, false, mx, my);
				if (eq.isEmpty()) {
					Ui.drawCentered(g, font, "?", Ui.SMALL, sx + 9, sy + 5, Ui.TEXT_DIM, false);
					if (hover) hoverText = Lang.t("hypixelslayer.gear_profile.equipment_unknown_open_the_equipment");
				}
				continue;
			}
			ItemStack icon = GearList.equipmentStack(i);
			if (GearUi.slot(g, font, sx, sy, icon, ids.contains(id) ? GearUi.OK : GearUi.NONE, false, mx, my)) {
				String n = GearList.equipmentName(i);
				hoverText = n != null && !n.isEmpty() ? n : SkyblockItems.displayName(id);
			}
		}
		Ui.drawCentered(g, font, Lang.t("hypixelslayer.gear_profile.equip"), Ui.SMALL, x + w / 2, y + h - 12, Ui.TEXT_DIM, false);
	}

	private void inventory(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
		List<GearList.Entry> list = GearList.list(type);
		int have = GearList.Check.presentCount(type);
		String right = list.isEmpty() ? null : "✔ " + have + " · ✘ " + (list.size() - have);
		int cy = GearUi.box(g, font, x, y, w, h, Lang.t("hypixelslayer.gear_pick.inventory"), right);
		Set<String> ids = listIds();
		List<ItemStack> inv = minecraft.player.getInventory().getNonEquipmentItems();
		for (int i = 9; i < 36 && i < inv.size(); i++) {
			int sx = x + 6 + ((i - 9) % 9) * GearUi.SLOT, sy = cy + ((i - 9) / 9) * GearUi.SLOT;
			invSlot(g, sx, sy, inv.get(i), ids, mx, my);
		}
		int hy = cy + 3 * GearUi.SLOT + 3;
		for (int i = 0; i < 9 && i < inv.size(); i++) invSlot(g, x + 6 + i * GearUi.SLOT, hy, inv.get(i), ids, mx, my);
	}

	private void invSlot(GuiGraphicsExtractor g, int x, int y, ItemStack st, Set<String> ids, int mx, int my) {
		String id = SkyblockItems.internalName(st);
		if (GearUi.slot(g, font, x, y, st, id != null && ids.contains(id) ? GearUi.OK : GearUi.NONE, false, mx, my) && !st.isEmpty()) hoverStack = st;
	}

	private void session(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int cy = GearUi.box(g, font, x, y, w, h, Lang.t("hypixelslayer.gear_profile.pet_session"), null);
		String pet = io.github.virtualplaygroundv1.hypixelslayer.client.gear.PetTracker.currentLabel();
		cy = kv(g, x, cy, w, "Pet", pet != null ? pet : Lang.t("hypixelslayer.gear_profile.unknown"), pet != null ? GearUi.GOLD : Ui.TEXT_DIM);
		if (SlayerProfitTracker.hasCategory()) {
			SlayerProfitTracker.Data d = SlayerProfitTracker.session();
			String cat = SlayerProfitTracker.category();
			double profit = SlayerProfitTracker.profit(d, SlayerProfitTracker.priceSource(), cat);
			double hours = d.getTotalUptime() / 3_600_000.0;
			String unit = SlayerProfitTracker.unit(cat);
			cy = kv(g, x, cy, w, Lang.t("hypixelslayer.gear_profile.bosses_session"), String.valueOf(d.slayerCompletedCount), Ui.TEXT);
			cy = kv(g, x, cy, w, Lang.t("hypixelslayer.gear_profile.profit_session"), (profit >= 0 ? "+" : "") + Format.fixedShort(profit) + unit,
					profit >= 0 ? GearUi.GREEN : GearUi.RED);
			cy = kv(g, x, cy, w, Lang.t("hypixelslayer.gear_profile.profit_h"), hours > 0.01 ? Format.fixedShort(profit / hours) + unit : "–", GearUi.GREEN);
		} else {
			cy = kv(g, x, cy, w, Lang.t("hypixelslayer.gear_profile.session"), Lang.t("hypixelslayer.gear_profile.no_quest_2"), Ui.TEXT_DIM);
		}
		RngMeter.Meter m = RngMeter.meter(type);
		String rng = "–";
		if (m != null && m.hasGoal() && m.goalNeeded > 0 && m.storedXp >= 0) {
			rng = m.goalName + " " + Math.min(100, Math.round(m.storedXp * 100.0 / m.goalNeeded)) + " %";
		}
		cy = kv(g, x, cy, w, "RNG", rng, Ui.CYAN);
		String mayor = PurseApi.inRift() ? null : MayorInfo.hudText();
		kv(g, x, cy, w, "Aatrox", mayor != null ? Lang.t("hypixelslayer.gear_profile.in_office") : Lang.t("hypixelslayer.gear_profile.not_in_office"), mayor != null ? GearUi.GREEN : Ui.TEXT_DIM);
	}

	private int kv(GuiGraphicsExtractor g, int x, int y, int w, String label, String value, int color) {
		Ui.draw(g, font, label, Ui.SMALL, x + 6, y, Ui.TEXT_MUTED);
		int lw = Ui.width(font, label, Ui.SMALL);
		int vw = Math.min(Ui.width(font, value, Ui.SMALL), w - 18 - lw);
		Ui.drawClipped(g, font, value, Ui.SMALL, x + w - 6 - vw, y, color, w - 18 - lw);
		return y + 12;
	}

	// ------------------------------------------------------------------ Reihe 2

	private void levels(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
		int cy = GearUi.box(g, font, x, y, w, h, Lang.t("hypixelslayer.gear_profile.slayer_levels"), null);
		for (SlayerLevels.Slayer s : SlayerLevels.SLAYERS) {
			SlayerLevels.State st = SlayerLevels.state(s.type());
			boolean sel = s.type().equals(type);
			boolean hover = Ui.inside(mx, my, x + 3, cy - 1, w - 6, 12);
			if (sel) Ui.fillRounded(g, x + 3, cy - 1, w - 6, 12, 2, Ui.TILE_ACTIVE);
			else if (hover) Ui.fillRounded(g, x + 3, cy - 1, w - 6, 12, 2, 0xFF161B23);
			Ui.fillRounded(g, x + 6, cy + 3, 4, 4, 2, GearUi.dotColor(s.type()));
			String shortName = s.type().split(" ")[0];
			Ui.draw(g, font, shortName, Ui.SMALL, x + 13, cy + 1, sel ? Ui.TEXT : Ui.TEXT_MUTED);
			String lvl = st.level < 0 ? "?" : String.valueOf(st.level);
			Ui.draw(g, font, lvl, Ui.SMALL, x + w - 8 - Ui.width(font, lvl, Ui.SMALL), cy + 1, sel ? GearUi.GOLD : Ui.TEXT);
			// Fortschritt bis zum nächsten Level
			double frac = 0;
			long total = st.totalXp(s);
			if (st.maxed(s)) frac = 1;
			else if (st.level >= 0 && total >= 0) {
				long lo = s.xpFor(st.level), hi = s.xpFor(st.level + 1);
				frac = hi > lo ? (total - lo) / (double) (hi - lo) : 0;
			}
			int bx = x + 62, bw = w - 62 - 22;
			g.fill(bx, cy + 4, bx + bw, cy + 6, 0xFF1A202A);
			g.fill(bx, cy + 4, bx + (int) Math.round(bw * Math.max(0, Math.min(1, frac))), cy + 6, sel ? GearUi.GOLD : Ui.BLUE_BORDER);
			String t = s.type();
			hotspots.add(new Ui.Hotspot(x + 3, cy - 1, w - 6, 12, () -> type = t));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			cy += 12;
		}
	}

	private void gearList(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
		List<GearList.Entry> list = GearList.list(type);
		int have = GearList.Check.presentCount(type);
		String shortName = type.split(" ")[0];
		int cy = GearUi.box(g, font, x, y, w, h, Lang.t("hypixelslayer.gear_profile.gear_list") + shortName,
				list.isEmpty() ? null : have + " / " + list.size());
		if (list.isEmpty()) {
			List<String> lines = Ui.wrap(font, Lang.t("hypixelslayer.gear_profile.no_list_for_this_slayer"), Ui.SMALL, w - 12);
			for (String l : lines) {
				Ui.draw(g, font, l, Ui.SMALL, x + 6, cy, Ui.TEXT_MUTED);
				cy += 10;
			}
			GearUi.button(g, font, hotspots, Lang.t("hypixelslayer.gear_profile.create_list"), x + 6, cy + 4, true, mx, my,
					() -> minecraft.gui.setScreen(new GearListScreen(this, type)));
			return;
		}
		// Gruppen nebeneinander: Überschrift, darunter die Slots (grün = dabei, rot = fehlt)
		int gx = x + 6, gy = cy;
		for (GearList.Kind kind : GearList.Kind.values()) {
			List<GearList.Entry> part = new ArrayList<>();
			for (GearList.Entry e : list) if (e.kind == kind) part.add(e);
			if (part.isEmpty()) continue;
			int perRow = Math.min(part.size(), 6);
			int gw = Math.max(Ui.width(font, kind.label(), Ui.SMALL), perRow * GearUi.SLOT);
			if (gx + gw > x + w - 6 && gx > x + 6) {
				gx = x + 6;
				gy += 12 + 2 * GearUi.SLOT;
			}
			Ui.draw(g, font, kind.label(), Ui.SMALL, gx, gy, Ui.TEXT_MUTED);
			for (int i = 0; i < part.size(); i++) {
				GearList.Entry e = part.get(i);
				boolean ok = GearList.Check.present(e);
				int sx = gx + (i % perRow) * GearUi.SLOT, sy = gy + 10 + (i / perRow) * GearUi.SLOT;
				if (sy + GearUi.SLOT > y + h - 16) break;
				ItemStack icon = e.iconStack();
				if (GearUi.slot(g, font, sx, sy, icon, ok ? GearUi.OK : GearUi.MISSING, !ok, mx, my)) {
					if (ok) hoverStack = icon;
					else hoverText = Lang.t("hypixelslayer.gear_profile.missing") + e.name + (e.amount > 1 ? " ×" + e.amount : "")
							+ (e.required ? "" : Lang.t("hypixelslayer.gear_profile.optional"));
				}
			}
			gx += gw + 10;
		}
		// Pets: Quest-Pet und Boss-Pet (grüner Rand = gerade draußen)
		if (GearList.PET_TYPES.contains(type)) {
			int gw = Math.max(Ui.width(font, "Pets", Ui.SMALL), 2 * GearUi.SLOT);
			if (gx + gw > x + w - 6 && gx > x + 6) {
				gx = x + 6;
				gy += 12 + 2 * GearUi.SLOT;
			}
			if (gy + 10 + GearUi.SLOT <= y + h - 16) {
				Ui.draw(g, font, "Pets", Ui.SMALL, gx, gy, Ui.TEXT_MUTED);
				for (int b = 0; b < 2; b++) {
					boolean boss = b == 1;
					int sx = gx + b * GearUi.SLOT;
					if (GearUi.petSlot(g, font, sx, gy + 10, type, boss, mx, my)) hoverText = GearUi.petTooltip(type, boss);
					hotspots.add(new Ui.Hotspot(sx, gy + 10, GearUi.SLOT, GearUi.SLOT,
							() -> minecraft.gui.setScreen(new GearPetPickScreen(this, type, boss))));
				}
			}
		}
		// Fußzeile: was fehlt
		List<GearList.Entry> missing = GearList.Check.missing(type, false);
		int fy = y + h - 15;
		String edit = Lang.t("hypixelslayer.gear_profile.edit");
		int ew = Ui.width(font, edit, Ui.SMALL) + 14;
		GearUi.button(g, font, hotspots, edit, x + w - 6 - ew, fy - 2, false, mx, my, () -> minecraft.gui.setScreen(new GearListScreen(this, type)));
		if (missing.isEmpty()) {
			Ui.draw(g, font, Lang.t("hypixelslayer.gear_profile.everything_there"), Ui.SMALL, x + 6, fy + 2, GearUi.GREEN);
		} else {
			List<String> names = new ArrayList<>();
			for (GearList.Entry e : missing) names.add(e.name);
			Ui.drawClipped(g, font, Lang.t("hypixelslayer.gear_profile.missing") + String.join(", ", names), Ui.SMALL, x + 6, fy + 2, GearUi.RED, w - 18 - ew);
		}
	}

	private void hotbar(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
		int cy = GearUi.box(g, font, x, y, w, h, Lang.t("hypixelslayer.gear_pick.hotbar"), null);
		Set<String> ids = listIds();
		List<ItemStack> inv = minecraft.player.getInventory().getNonEquipmentItems();
		for (int i = 0; i < 9 && i < inv.size(); i++) invSlot(g, x + 6 + (i % 3) * GearUi.SLOT, cy + (i / 3) * GearUi.SLOT, inv.get(i), ids, mx, my);
	}

	// ------------------------------------------------------------------ Reihe 3

	private void tiers(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		String shortName = type.split(" ")[0];
		int cy = GearUi.box(g, font, x, y, w, h, shortName + Lang.t("hypixelslayer.gear_profile.best_time_and_kills"), null);
		List<Map.Entry<String, KillStats.Stats>> rows = new ArrayList<>(KillStats.forType(type));
		rows.sort((a, b) -> Integer.compare(KillStats.tier(a.getKey()), KillStats.tier(b.getKey())));
		if (rows.isEmpty()) {
			Ui.draw(g, font, Lang.t("hypixelslayer.gear_profile.no_kills_measured_yet"), Ui.SMALL, x + 6, cy, Ui.TEXT_DIM);
			return;
		}
		int colW = (w - 12) / 2;
		int[] cols = {0, 22, 62, 102};
		for (int half = 0; half < 2; half++) {
			int hx = x + 6 + half * colW;
			Ui.draw(g, font, "Tier", Ui.SMALL, hx + cols[0], cy, Ui.TEXT_DIM);
			Ui.draw(g, font, Lang.t("hypixelslayer.gear_profile.best"), Ui.SMALL, hx + cols[1], cy, Ui.TEXT_DIM);
			Ui.draw(g, font, "Ø", Ui.SMALL, hx + cols[2], cy, Ui.TEXT_DIM);
			Ui.draw(g, font, "Kills", Ui.SMALL, hx + cols[3], cy, Ui.TEXT_DIM);
		}
		int perHalf = (rows.size() + 1) / 2;
		for (int i = 0; i < rows.size(); i++) {
			int half = i / perHalf, row = i % perHalf;
			int hx = x + 6 + half * colW, ry = cy + 11 + row * 10;
			if (ry > y + h - 10) continue;
			KillStats.Stats s = rows.get(i).getValue();
			int tier = KillStats.tier(rows.get(i).getKey());
			Ui.draw(g, font, "T" + tier, Ui.SMALL, hx + cols[0], ry, GearUi.GOLD);
			Ui.draw(g, font, s.best > 0 ? SlayerTracker.seconds(s.best) : "–", Ui.SMALL, hx + cols[1], ry, GearUi.GREEN);
			Ui.draw(g, font, s.average() > 0 ? SlayerTracker.seconds(s.average()) : "–", Ui.SMALL, hx + cols[2], ry, Ui.TEXT);
			Ui.draw(g, font, String.valueOf(s.count), Ui.SMALL, hx + cols[3], ry, Ui.TEXT);
		}
	}

	private void drops(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int cy = GearUi.box(g, font, x, y, w, h, Lang.t("hypixelslayer.gear_profile.drops_session"), null);
		if (!SlayerProfitTracker.hasCategory()) {
			Ui.draw(g, font, Lang.t("hypixelslayer.gear_profile.no_session"), Ui.SMALL, x + 6, cy, Ui.TEXT_DIM);
			return;
		}
		String cat = SlayerProfitTracker.category();
		SlayerProfitTracker.Data d = SlayerProfitTracker.session();
		List<Map.Entry<String, SlayerProfitTracker.TrackedItem>> items = new ArrayList<>(d.items.entrySet());
		items.removeIf(e -> e.getValue().hidden || e.getValue().totalAmount <= 0);
		items.sort((a, b) -> Double.compare(
				SlayerProfitTracker.itemValue(b.getKey(), b.getValue().totalAmount, SlayerProfitTracker.priceSource(), cat),
				SlayerProfitTracker.itemValue(a.getKey(), a.getValue().totalAmount, SlayerProfitTracker.priceSource(), cat)));
		if (items.isEmpty()) {
			Ui.draw(g, font, Lang.t("hypixelslayer.gear_profile.no_drops_yet"), Ui.SMALL, x + 6, cy, Ui.TEXT_DIM);
			return;
		}
		for (Map.Entry<String, SlayerProfitTracker.TrackedItem> e : items) {
			if (cy > y + h - 11) break;
			cy = kv(g, x, cy, w, SkyblockItems.displayName(e.getKey()), e.getValue().totalAmount + "×", Ui.TEXT);
		}
	}

	private void actions(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
		int cy = GearUi.box(g, font, x, y, w, h, Lang.t("hypixelslayer.gear_profile.open"), null);
		String[] labels = {Lang.t("hypixelslayer.gear_profile.kill_times"), Lang.t("hypixelslayer.gear_profile.history"), Lang.t("hypixelslayer.gear_profile.settings")};
		Runnable[] acts = {
				() -> minecraft.gui.setScreen(new SlayerKillStatsScreen(this)),
				() -> minecraft.gui.setScreen(new SlayerHistoryScreen(this)),
				() -> minecraft.gui.setScreen(new SlayerSettingsScreen(this, "Meldungen"))};
		for (int i = 0; i < labels.length; i++) {
			if (cy + 15 > y + h - 2) break;
			boolean hover = Ui.inside(mx, my, x + 5, cy, w - 10, 14);
			Ui.box(g, x + 5, cy, w - 10, 14, 3, hover ? 0xFF161B23 : 0xFF11151B, hover ? Ui.BLUE_BORDER : 0xFF3A4250);
			Ui.drawCentered(g, font, labels[i], Ui.SMALL, x + w / 2, cy + 3, hover ? Ui.TEXT : Ui.TEXT_MUTED, false);
			hotspots.add(new Ui.Hotspot(x + 5, cy, w - 10, 14, acts[i]));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			cy += 17;
		}
	}

	// ------------------------------------------------------------------ Hilfen

	private Set<String> listIds() {
		Set<String> ids = new HashSet<>();
		for (GearList.Entry e : GearList.list(type)) ids.add(e.id);
		return ids;
	}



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
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
