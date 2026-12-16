package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions;
import io.github.virtualplaygroundv1.hypixelslayer.client.gear.GearList;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Gear-Helfer, Unterseite B: die Liste als Slots wie im Inventar. Grüner Rand = dabei, roter Rand = fehlt.
 * Slot anklicken = rechts bearbeiten, "+"-Slot = Item aus dem Inventar hinzufügen.
 */
public class GearGridScreen extends Screen {
	private static final int TOP_BAR = 26;

	private final Screen parent;
	private final List<Ui.Hotspot> hotspots = new ArrayList<>();
	private String type;
	private GearList.Entry selected = null;

	public GearGridScreen(Screen parent, String type) {
		super(Component.literal("Gear"));
		this.parent = parent;
		this.type = type;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hotspots.clear();
		List<GearList.Entry> list = GearList.list(type);
		if (selected != null && !list.contains(selected)) selected = null;

		int pw = Math.min(width - 20, 500), ph = Math.min(height - 16, 300);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		Ui.box(g, px, py, pw, ph, 6, Ui.PANEL, Ui.PANEL_BORDER);

		// Obere Leiste
		boolean backHover = Ui.inside(mx, my, px + 6, py + 5, 16, 16);
		Ui.draw(g, font, "<", Ui.SEMIBOLD, px + 11, py + 9, backHover ? Ui.TEXT : Ui.TEXT_MUTED);
		hotspots.add(new Ui.Hotspot(px + 6, py + 5, 16, 16, this::onClose));
		Ui.draw(g, font, Lang.t("Gear-Raster bearbeiten", "Edit Gear Grid"), Ui.SEMIBOLD, px + 28, py + 9, Ui.CYAN);
		SlayerPageScreen.drawTopButton(g, font, hotspots, Lang.t("Listen-Ansicht", "List View"), px + pw - 28, py, mx, my,
				() -> minecraft.gui.setScreen(new GearListScreen(parent, type)));
		boolean closeHover = Ui.inside(mx, my, px + pw - 20, py + 5, 14, 16);
		Ui.draw(g, font, "x", Ui.SEMIBOLD, px + pw - 16, py + 9, closeHover ? Ui.TEXT : Ui.TEXT_MUTED);
		hotspots.add(new Ui.Hotspot(px + pw - 20, py + 5, 14, 16, () -> minecraft.gui.setScreen(null)));
		g.fill(px + 1, py + TOP_BAR, px + pw - 1, py + TOP_BAR + 1, Ui.PANEL_BORDER);

		// Slayer-Auswahl als Chips
		int chx = px + 10, chy = py + TOP_BAR + 7;
		for (SlayerHistoryScreen.SlayerEntry e : SlayerHistoryScreen.SLAYERS) {
			boolean sel = e.type().equals(type);
			int w = Ui.width(font, e.shortName(), Ui.SMALL) + 22;
			if (chx + w > px + pw - 10) break;
			boolean hover = Ui.inside(mx, my, chx, chy, w, 15);
			Ui.box(g, chx, chy, w, 15, 4, sel ? Ui.TILE_ACTIVE : hover ? 0xFF161B23 : Ui.TILE, sel ? Ui.TILE_ACTIVE_BORDER : hover ? Ui.TILE_BORDER_HOVER : Ui.TILE_BORDER);
			Ui.fillRounded(g, chx + 6, chy + 5, 5, 5, 2, GearUi.dotColor(e.type()));
			Ui.draw(g, font, e.shortName(), Ui.SMALL, chx + 15, chy + 4, sel ? Ui.TEXT : Ui.TEXT_MUTED);
			String t = e.type();
			hotspots.add(new Ui.Hotspot(chx, chy, w, 15, () -> {
				type = t;
				selected = null;
			}));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			chx += w + 4;
		}

		// Links: Gruppen als Slot-Reihen
		int detailW = 150;
		int gx = px + 12, gy = chy + 24;
		int gw = pw - 24 - detailW - 12;
		int perRow = Math.max(4, Math.min(9, gw / GearUi.SLOT));
		ItemStack hoverStack = null;
		for (GearList.Kind kind : GearList.Kind.values()) {
			List<GearList.Entry> part = new ArrayList<>();
			for (GearList.Entry e : list) if (e.kind == kind) part.add(e);
			int have = 0;
			for (GearList.Entry e : part) if (GearList.Check.present(e)) have++;
			Ui.draw(g, font, kind.label(), Ui.SEMIBOLD, gx, gy, Ui.CYAN);
			if (!part.isEmpty()) Ui.draw(g, font, have + " / " + part.size(), Ui.SMALL, gx + Ui.width(font, kind.label(), Ui.SEMIBOLD) + 6, gy + 1,
					have == part.size() ? GearUi.GREEN : GearUi.RED);
			gy += 11;
			int i = 0;
			for (GearList.Entry e : part) {
				int sx = gx + (i % perRow) * GearUi.SLOT, sy = gy + (i / perRow) * GearUi.SLOT;
				boolean ok = GearList.Check.present(e);
				ItemStack icon = e.iconStack();
				int ring = e == selected ? GearUi.SELECTED : ok ? GearUi.OK : GearUi.MISSING;
				if (GearUi.slot(g, font, sx, sy, icon, ring, !ok, mx, my)) {
					hoverStack = icon;
					g.requestCursor(CursorTypes.POINTING_HAND);
				}
				if (e.amount > 1) Ui.draw(g, font, "×" + e.amount, Ui.SMALL, sx + 2, sy + 1, ok ? Ui.TEXT : GearUi.RED);
				hotspots.add(new Ui.Hotspot(sx, sy, GearUi.SLOT, GearUi.SLOT, () -> selected = e));
				i++;
			}
			// "+"-Slot: Item dieser Art hinzufügen
			int sx = gx + (i % perRow) * GearUi.SLOT, sy = gy + (i / perRow) * GearUi.SLOT;
			GearUi.slot(g, font, sx, sy, ItemStack.EMPTY, GearUi.NONE, false, mx, my);
			boolean plusHover = Ui.inside(mx, my, sx, sy, GearUi.SLOT, GearUi.SLOT);
			Ui.drawCentered(g, font, "+", Ui.SEMIBOLD, sx + GearUi.SLOT / 2, sy + 5, plusHover ? Ui.TEXT : Ui.TEXT_DIM, false);
			hotspots.add(new Ui.Hotspot(sx, sy, GearUi.SLOT, GearUi.SLOT, () -> minecraft.gui.setScreen(new GearPickScreen(this, type, kind))));
			if (plusHover) g.requestCursor(CursorTypes.POINTING_HAND);
			gy += ((i / perRow) + 1) * GearUi.SLOT + 8;
		}
		// Pets: Quest-Pet und Boss-Pet (nicht im Rift)
		String hoverText = null;
		if (GearList.PET_TYPES.contains(type)) {
			Ui.draw(g, font, "Pets", Ui.SEMIBOLD, gx, gy, Ui.CYAN);
			gy += 11;
			for (int b = 0; b < 2; b++) {
				boolean boss = b == 1;
				int sx = gx + b * (GearUi.SLOT + 30);
				if (GearUi.petSlot(g, font, sx, gy, type, boss, mx, my)) hoverText = GearUi.petTooltip(type, boss);
				Ui.draw(g, font, boss ? "Boss" : "Quest", Ui.SMALL, sx + GearUi.SLOT + 3, gy + 5, Ui.TEXT_DIM);
				hotspots.add(new Ui.Hotspot(sx, gy, GearUi.SLOT, GearUi.SLOT, () -> minecraft.gui.setScreen(new GearPetPickScreen(this, type, boss))));
			}
			gy += GearUi.SLOT + 8;
		}
		// Legende
		int ly = Math.min(gy, py + ph - 48);
		int lx = gx;
		lx = legend(g, lx, ly, GearUi.GREEN, Lang.t("dabei", "there"));
		lx = legend(g, lx, ly, GearUi.RED, Lang.t("fehlt", "missing"));
		Ui.draw(g, font, Lang.t("+ = Item hinzufügen", "+ = add item"), Ui.SMALL, lx, ly, Ui.TEXT_DIM);

		// Rechts: ausgewähltes Item
		int dx = px + pw - 12 - detailW, dy = chy + 24, dh = py + ph - 40 - dy;
		Ui.box(g, dx, dy, detailW, dh, 4, 0xFF0F1319, Ui.TILE_BORDER);
		if (selected == null) {
			List<String> lines = Ui.wrap(font, Lang.t("Klick einen Slot an, um das Item zu bearbeiten, oder \"+\", um eins hinzuzufügen.",
					"Click a slot to edit the item, or \"+\" to add one."), Ui.SMALL, detailW - 16);
			int ty = dy + 8;
			for (String l : lines) {
				Ui.draw(g, font, l, Ui.SMALL, dx + 8, ty, Ui.TEXT_MUTED);
				ty += 10;
			}
		} else {
			GearList.Entry e = selected;
			int ty = dy + 8;
			List<String> name = Ui.wrap(font, e.name, Ui.SEMIBOLD, detailW - 16);
			for (int k = 0; k < Math.min(2, name.size()); k++) {
				Ui.draw(g, font, name.get(k), Ui.SEMIBOLD, dx + 8, ty, Ui.TEXT);
				ty += 11;
			}
			boolean ok = GearList.Check.present(e);
			GearUi.statusPill(g, font, ok, dx + 8, ty + 2);
			Ui.draw(g, font, GearList.Check.count(e.id) + " / " + e.amount, Ui.SMALL, dx + 8 + Ui.width(font, ok ? "✔ Dabei" : "✘ Fehlt", Ui.SMALL) + 18, ty + 5, Ui.TEXT_MUTED);
			ty += 22;
			Ui.draw(g, font, Lang.t("Gebraucht", "Needed"), Ui.SMALL, dx + 8, ty, Ui.TEXT_MUTED);
			GearUi.requiredToggle(g, font, hotspots, e, dx + 8, ty + 10, mx, my);
			ty += 28;
			Ui.draw(g, font, Lang.t("Menge (mindestens)", "Amount (at least)"), Ui.SMALL, dx + 8, ty, Ui.TEXT_MUTED);
			GearUi.amountStepper(g, font, hotspots, e, dx + 8, ty + 10, mx, my);
			ty += 28;
			Ui.draw(g, font, Lang.t("Art", "Type"), Ui.SMALL, dx + 8, ty, Ui.TEXT_MUTED);
			int kx = dx + 8, ky = ty + 10;
			for (GearList.Kind k : GearList.Kind.values()) {
				int bw = Ui.width(font, k.label(), Ui.SMALL) + 8;
				if (kx + bw > dx + detailW - 8) {
					kx = dx + 8;
					ky += 15;
				}
				boolean sel = e.kind == k, hover = Ui.inside(mx, my, kx, ky, bw, 13);
				Ui.box(g, kx, ky, bw, 13, 3, sel ? Ui.TILE_ACTIVE : 0xFF11151B, sel || hover ? Ui.BLUE_BORDER : 0xFF3A4250);
				Ui.drawCentered(g, font, k.label(), Ui.SMALL, kx + bw / 2, ky + 3, sel ? Ui.TEXT : Ui.TEXT_MUTED, false);
				hotspots.add(new Ui.Hotspot(kx, ky, bw, 13, () -> {
					e.kind = k;
					GearList.save();
				}));
				if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
				kx += bw + 4;
			}
			GearUi.button(g, font, hotspots, Lang.t("Entfernen", "Remove"), dx + 8, dy + dh - 22, false, mx, my, () -> {
				GearList.remove(type, e);
				selected = null;
			});
		}

		// Fußleiste
		int fy = py + ph - 24;
		g.fill(px + 1, fy - 6, px + pw - 1, fy - 5, Ui.PANEL_BORDER);
		GearUi.button(g, font, hotspots, Lang.t("Aktuelles Inventar übernehmen", "Take current inventory"), px + 12, fy, false, mx, my,
				() -> GearList.takeCurrentInventory(type));
		boolean warn = SlayerConfig.get(SlayerOptions.GEAR_WARN);
		String wl = Lang.t("Warnung beim Quest-Start", "Warning at quest start");
		int tx = px + pw - 12 - 22;
		Ui.toggle(g, tx, fy + 1, warn, Ui.inside(mx, my, tx, fy, 22, 14));
		Ui.draw(g, font, wl, Ui.SMALL, tx - 6 - Ui.width(font, wl, Ui.SMALL), fy + 4, Ui.TEXT_MUTED);
		hotspots.add(new Ui.Hotspot(tx - 6 - Ui.width(font, wl, Ui.SMALL), fy, 28 + Ui.width(font, wl, Ui.SMALL), 15,
				() -> SlayerConfig.set(SlayerOptions.GEAR_WARN, !SlayerConfig.get(SlayerOptions.GEAR_WARN))));

		if (hoverStack != null && !hoverStack.isEmpty()) g.setTooltipForNextFrame(font, hoverStack, mx, my);
		else if (hoverText != null) {
			List<Component> lines = new ArrayList<>();
			for (String l : hoverText.split("\n")) lines.add(Component.literal(l));
			g.setComponentTooltipForNextFrame(font, lines, mx, my);
		}
	}

	private int legend(GuiGraphicsExtractor g, int x, int y, int color, String label) {
		GearUi.outline(g, x, y, 8, 8, color);
		Ui.draw(g, font, label, Ui.SMALL, x + 11, y, Ui.TEXT_MUTED);
		return x + 11 + Ui.width(font, label, Ui.SMALL) + 10;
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
