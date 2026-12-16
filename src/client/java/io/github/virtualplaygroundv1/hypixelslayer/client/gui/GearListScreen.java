package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions;
import io.github.virtualplaygroundv1.hypixelslayer.client.gear.GearList;
import io.github.virtualplaygroundv1.hypixelslayer.client.hud.SlayerHud;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Gear-Helfer, Unterseite A: die Liste eines Slayers bearbeiten (Slayer links, Liste rechts). */
public class GearListScreen extends Screen {
	private static final int TOP_BAR = 26;
	private static final int SIDEBAR = 112;

	private final Screen parent;
	private final List<Ui.Hotspot> hotspots = new ArrayList<>();
	private String type;
	private double scroll = 0;
	private int maxScroll = 0;

	public GearListScreen(Screen parent, String type) {
		super(Component.literal("Gear"));
		this.parent = parent;
		this.type = type;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hotspots.clear();
		int pw = Math.min(width - 20, 500), ph = Math.min(height - 16, 310);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		Ui.box(g, px, py, pw, ph, 6, Ui.PANEL, Ui.PANEL_BORDER);

		// Obere Leiste
		boolean backHover = Ui.inside(mx, my, px + 6, py + 5, 16, 16);
		Ui.draw(g, font, "<", Ui.SEMIBOLD, px + 11, py + 9, backHover ? Ui.TEXT : Ui.TEXT_MUTED);
		hotspots.add(new Ui.Hotspot(px + 6, py + 5, 16, 16, this::onClose));
		Ui.draw(g, font, Lang.t("Gear-Liste bearbeiten", "Edit Gear List"), Ui.SEMIBOLD, px + 28, py + 9, Ui.CYAN);
		SlayerPageScreen.drawTopButton(g, font, hotspots, Lang.t("Raster-Ansicht", "Grid View"), px + pw - 28, py, mx, my,
				() -> minecraft.gui.setScreen(new GearGridScreen(parent, type)));
		boolean closeHover = Ui.inside(mx, my, px + pw - 20, py + 5, 14, 16);
		Ui.draw(g, font, "x", Ui.SEMIBOLD, px + pw - 16, py + 9, closeHover ? Ui.TEXT : Ui.TEXT_MUTED);
		hotspots.add(new Ui.Hotspot(px + pw - 20, py + 5, 14, 16, () -> minecraft.gui.setScreen(null)));
		g.fill(px + 1, py + TOP_BAR, px + pw - 1, py + TOP_BAR + 1, Ui.PANEL_BORDER);

		// Slayer links mit Punkt: grün = alles dabei, rot = etwas fehlt, grau = keine Liste
		g.fill(px + 1, py + TOP_BAR + 1, px + SIDEBAR, py + ph - 3, Ui.SIDEBAR);
		g.fill(px + SIDEBAR, py + TOP_BAR + 1, px + SIDEBAR + 1, py + ph - 1, Ui.PANEL_BORDER);
		int sy = py + TOP_BAR + 6;
		for (SlayerHistoryScreen.SlayerEntry e : SlayerHistoryScreen.SLAYERS) {
			boolean sel = e.type().equals(type);
			boolean hover = Ui.inside(mx, my, px + 5, sy, SIDEBAR - 10, 22);
			if (sel) Ui.box(g, px + 5, sy, SIDEBAR - 10, 22, 3, 0xFF16243A, Ui.TILE_ACTIVE_BORDER);
			else if (hover) Ui.fillRounded(g, px + 5, sy, SIDEBAR - 10, 22, 3, 0xFF161B23);
			g.item(new ItemStack(e.icon()), px + 9, sy + 3);
			Ui.draw(g, font, e.shortName(), Ui.REGULAR, px + 29, sy + 4, sel || hover ? Ui.TEXT : Ui.TEXT_MUTED);
			int n = GearList.list(e.type()).size();
			Ui.draw(g, font, n == 0 ? Lang.t("keine Liste", "no list") : n + " Items", Ui.SMALL, px + 29, sy + 13, Ui.TEXT_DIM);
			Ui.fillRounded(g, px + SIDEBAR - 16, sy + 8, 6, 6, 3, GearUi.dotColor(e.type()));
			String t = e.type();
			hotspots.add(new Ui.Hotspot(px + 5, sy, SIDEBAR - 10, 22, () -> {
				type = t;
				scroll = 0;
			}));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			sy += 25;
		}

		// Inhalt
		int cx = px + SIDEBAR + 10, cw = pw - SIDEBAR - 22;
		int top = py + TOP_BAR + 1, footH = 26, bottom = py + ph - footH;
		List<GearList.Entry> list = GearList.list(type);
		int present = GearList.Check.presentCount(type);
		g.enableScissor(px + SIDEBAR + 1, top, px + pw - 1, bottom);
		int y = top + 8 - (int) scroll;
		Ui.draw(g, font, type, Ui.HEADING, cx, y + 3, SlayerHud.bossColor(type));
		if (!list.isEmpty()) {
			boolean all = GearList.Check.missing(type, true).isEmpty();
			String pill = present + " / " + list.size() + Lang.t(" dabei", " there");
			int c = all ? GearUi.GREEN : GearUi.RED;
			Ui.pill(g, font, pill, cx + cw - Ui.width(font, pill, Ui.SMALL) - 12, y + 4, (c & 0xFFFFFF) | 0x1A000000, (c & 0xFFFFFF) | 0x90000000, c);
		}
		y += 26;
		ItemStack hoverStack = null;
		if (list.isEmpty()) {
			Ui.drawClipped(g, font, Lang.t("Noch keine Liste. Füge Items aus deinem Inventar hinzu oder übernimm dein aktuelles Inventar.",
					"No list yet. Add items from your inventory or take over your current inventory."), Ui.REGULAR, cx, y, Ui.TEXT_MUTED, cw);
			y += 14;
		}
		for (GearList.Kind kind : GearList.Kind.values()) {
			List<GearList.Entry> part = new ArrayList<>();
			for (GearList.Entry e : list) if (e.kind == kind) part.add(e);
			if (part.isEmpty()) continue;
			Ui.draw(g, font, kind.label(), Ui.SEMIBOLD, cx, y, Ui.CYAN);
			y += 11;
			g.fill(cx, y, cx + cw, y + 1, Ui.PANEL_BORDER);
			y += 4;
			for (GearList.Entry e : part) {
				boolean ok = GearList.Check.present(e);
				int rowH = 22;
				int hotspotsBefore = hotspots.size();
				boolean rowHover = my >= top && my < bottom && Ui.inside(mx, my, cx - 2, y - 2, cw + 4, rowH);
				if (rowHover) Ui.fillRounded(g, cx - 2, y - 2, cw + 4, rowH, 3, 0xFF11151B);
				ItemStack icon = e.iconStack();
				if (GearUi.slot(g, font, cx, y, icon, ok ? GearUi.OK : GearUi.MISSING, !ok, mx, my) && my >= top && my < bottom) hoverStack = icon;
				// Rechts: Entfernen, Status, Menge, Pflicht/Optional
				int rx = cx + cw - 10;
				boolean delHover = Ui.inside(mx, my, rx - 2, y + 2, 12, 14) && my >= top && my < bottom;
				Ui.draw(g, font, "✕", Ui.SMALL, rx, y + 5, delHover ? GearUi.RED : Ui.TEXT_DIM);
				hotspots.add(new Ui.Hotspot(rx - 2, y + 2, 12, 14, () -> GearList.remove(type, e)));
				if (delHover) g.requestCursor(CursorTypes.POINTING_HAND);
				String st = ok ? Lang.t("✔ Dabei", "✔ Have") : Lang.t("✘ Fehlt", "✘ Missing");
				int sw = Ui.width(font, st, Ui.SMALL) + 10;
				rx -= 8 + sw;
				GearUi.statusPill(g, font, ok, rx, y + 3);
				rx -= 6 + 46;
				GearUi.amountStepper(g, font, hotspots, e, rx, y + 3, mx, my);
				String a = Lang.t("Pflicht", "Required"), b = Lang.t("Optional", "Optional");
				int tw = Ui.width(font, a, Ui.SMALL) + Ui.width(font, b, Ui.SMALL) + 20;
				rx -= 6 + tw;
				GearUi.requiredToggle(g, font, hotspots, e, rx, y + 3, mx, my);
				int count = GearList.Check.count(e.id);
				Ui.drawClipped(g, font, e.name, Ui.REGULAR, cx + 24, y + 1, ok ? Ui.TEXT : Ui.TEXT_MUTED, rx - cx - 30);
				String info = count == 0 ? Lang.t("nicht dabei", "not with you") : Lang.t("dabei: ", "with you: ") + count + (e.amount > 1 ? " / " + e.amount : "");
				Ui.drawClipped(g, font, info, Ui.SMALL, cx + 24, y + 11, ok ? Ui.TEXT_DIM : GearUi.RED, rx - cx - 30);
				// Zeile außerhalb des sichtbaren Bereichs: nicht anklickbar
				if (y + rowH < top || y > bottom) hotspots.subList(hotspotsBefore, hotspots.size()).clear();
				y += rowH + 2;
			}
			y += 6;
		}
		// Pets: Quest-Pet und Boss-Pet (nicht im Rift)
		String hoverText = null;
		if (GearList.PET_TYPES.contains(type)) {
			Ui.draw(g, font, "Pets", Ui.SEMIBOLD, cx, y, Ui.CYAN);
			y += 11;
			g.fill(cx, y, cx + cw, y + 1, Ui.PANEL_BORDER);
			y += 4;
			String active = io.github.virtualplaygroundv1.hypixelslayer.client.gear.PetTracker.current();
			for (int b = 0; b < 2; b++) {
				boolean boss = b == 1;
				int rowH = 22;
				int hotspotsBefore = hotspots.size();
				boolean visible = my >= top && my < bottom;
				if (visible && Ui.inside(mx, my, cx - 2, y - 2, cw + 4, rowH)) Ui.fillRounded(g, cx - 2, y - 2, cw + 4, rowH, 3, 0xFF11151B);
				String name = GearUi.petName(type, boss);
				if (GearUi.petSlot(g, font, cx, y, type, boss, mx, my) && visible) hoverText = GearUi.petTooltip(type, boss);
				hotspots.add(new Ui.Hotspot(cx, y, GearUi.SLOT, GearUi.SLOT, () -> minecraft.gui.setScreen(new GearPetPickScreen(this, type, boss))));
				int rx = cx + cw - 10;
				if (name != null) {
					boolean delHover = Ui.inside(mx, my, rx - 2, y + 2, 12, 14) && visible;
					Ui.draw(g, font, "✕", Ui.SMALL, rx, y + 5, delHover ? GearUi.RED : Ui.TEXT_DIM);
					hotspots.add(new Ui.Hotspot(rx - 2, y + 2, 12, 14, () -> GearList.setPet(type, boss, null)));
					if (delHover) g.requestCursor(CursorTypes.POINTING_HAND);
				}
				String choose = Lang.t("Pet wählen", "Choose pet");
				int bw = Ui.width(font, choose, Ui.SMALL) + 14;
				rx -= 8 + bw;
				GearUi.button(g, font, hotspots, choose, rx, y + 2, false, mx, my,
						() -> minecraft.gui.setScreen(new GearPetPickScreen(this, type, boss)));
				String title = GearPetPickScreen.slotName(boss) + ": " + (name != null ? name : Lang.t("nicht gewählt", "not chosen"));
				Ui.drawClipped(g, font, title, Ui.REGULAR, cx + 24, y + 1, name != null ? Ui.TEXT : Ui.TEXT_MUTED, rx - cx - 30);
				boolean out = name != null && io.github.virtualplaygroundv1.hypixelslayer.client.gear.PetTracker.same(name, active);
				String info = GearPetPickScreen.slotHint(boss) + (out ? Lang.t(" · gerade draußen", " · out right now") : "");
				Ui.drawClipped(g, font, info, Ui.SMALL, cx + 24, y + 11, out ? GearUi.GREEN : Ui.TEXT_DIM, rx - cx - 30);
				if (y + rowH < top || y > bottom) hotspots.subList(hotspotsBefore, hotspots.size()).clear();
				y += rowH + 2;
			}
			y += 6;
		}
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

		// Fußleiste
		int fy = py + ph - footH + 4;
		g.fill(px + SIDEBAR + 1, fy - 5, px + pw - 1, fy - 4, Ui.PANEL_BORDER);
		int fx = cx;
		fx += GearUi.button(g, font, hotspots, Lang.t("+ Item aus Inventar", "+ Item from inventory"), fx, fy, true, mx, my,
				() -> minecraft.gui.setScreen(new GearPickScreen(this, type, null))) + 6;
		GearUi.button(g, font, hotspots, Lang.t("Aktuelles Inventar übernehmen", "Take current inventory"), fx, fy, false, mx, my,
				() -> GearList.takeCurrentInventory(type));
		boolean warn = SlayerConfig.get(SlayerOptions.GEAR_WARN);
		String wl = Lang.t("Warnung", "Warning");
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
