package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.gear.GearList;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Gemeinsame Bausteine der Gear-Helfer-Seiten: Slots im Inventar-Stil mit grünem (dabei) oder rotem (fehlt) Rand. */
final class GearUi {
	private GearUi() {}

	static final int SLOT = 18;
	static final int GREEN = 0xFF4ADE80;
	static final int RED = 0xFFFF4D5E;
	static final int GOLD = 0xFFFFB547;

	/** Ring um einen Slot: 0 = keiner, 1 = grün (dabei), 2 = rot (fehlt), 3 = blau (ausgewählt). */
	static final int NONE = 0, OK = 1, MISSING = 2, SELECTED = 3;

	/**
	 * Slot mit Item. dim = Item nur als blasses Symbol (fehlt gerade). @return true, wenn die Maus darüber ist
	 * (Tooltip setzt der Aufrufer, damit er über allem liegt).
	 */
	static boolean slot(GuiGraphicsExtractor g, Font font, int x, int y, ItemStack stack, int ring, boolean dim, int mx, int my) {
		g.fill(x, y, x + SLOT, y + SLOT, 0xFF1A1F27);
		g.fill(x, y, x + SLOT, y + 1, 0xFF0B0E13);
		g.fill(x, y, x + 1, y + SLOT, 0xFF0B0E13);
		g.fill(x + 1, y + SLOT - 1, x + SLOT, y + SLOT, 0xFF3A4250);
		g.fill(x + SLOT - 1, y + 1, x + SLOT, y + SLOT, 0xFF3A4250);
		if (stack != null && !stack.isEmpty()) {
			g.item(stack, x + 1, y + 1);
			if (!dim) g.itemDecorations(font, stack, x + 1, y + 1);
			else g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0xA01A1F27);
		}
		int c = switch (ring) {
			case OK -> GREEN;
			case MISSING -> RED;
			case SELECTED -> Ui.BLUE_BORDER;
			default -> 0;
		};
		if (c != 0) outline(g, x, y, SLOT, SLOT, c);
		boolean hover = Ui.inside(mx, my, x, y, SLOT, SLOT);
		if (hover) g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x30FFFFFF);
		return hover;
	}

	static void outline(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x, y, x + w, y + 1, color);
		g.fill(x, y + h - 1, x + w, y + h, color);
		g.fill(x, y + 1, x + 1, y + h - 1, color);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	/** Kasten mit Überschrift (wie in der Profil-Ansicht). @return y unter der Überschrift */
	static int box(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String title, String right) {
		Ui.box(g, x, y, w, h, 4, 0xFF0F1319, Ui.TILE_BORDER);
		Ui.drawClipped(g, font, title, Ui.SEMIBOLD, x + 6, y + 5, Ui.CYAN, w - 12 - (right != null ? Ui.width(font, right, Ui.SMALL) + 6 : 0));
		if (right != null) Ui.draw(g, font, right, Ui.SMALL, x + w - 6 - Ui.width(font, right, Ui.SMALL), y + 6, Ui.TEXT_MUTED);
		return y + 18;
	}

	/** Kleiner Knopf. @return Breite */
	static int button(GuiGraphicsExtractor g, Font font, List<Ui.Hotspot> hotspots, String label, int x, int y, boolean primary,
					  int mx, int my, Runnable action) {
		int bw = Ui.width(font, label, Ui.SMALL) + 14;
		boolean hover = action != null && Ui.inside(mx, my, x, y, bw, 15);
		int fill = primary ? (hover ? 0xFF3A7BEA : Ui.BLUE) : (hover ? 0xFF161B23 : 0xFF11151B);
		int border = primary ? Ui.BLUE_BORDER : (hover ? Ui.BLUE_BORDER : 0xFF3A4250);
		Ui.box(g, x, y, bw, 15, 4, fill, border);
		Ui.drawCentered(g, font, label, Ui.SMALL, x + bw / 2, y + 4, action == null ? Ui.TEXT_DIM : primary || hover ? Ui.TEXT : Ui.TEXT_MUTED, false);
		if (action != null) {
			hotspots.add(new Ui.Hotspot(x, y, bw, 15, action));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
		}
		return bw;
	}

	/** Pflicht/Optional als zwei kleine Knöpfe. @return Breite */
	static int requiredToggle(GuiGraphicsExtractor g, Font font, List<Ui.Hotspot> hotspots, GearList.Entry e, int x, int y, int mx, int my) {
		String a = Lang.t("hypixelslayer.gear_list.required"), b = Lang.t("hypixelslayer.gear_list.optional");
		int wa = Ui.width(font, a, Ui.SMALL) + 10, wb = Ui.width(font, b, Ui.SMALL) + 10;
		Ui.box(g, x, y, wa + wb, 13, 3, 0xFF11151B, 0xFF3A4250);
		if (e.required) Ui.fillRounded(g, x + 1, y + 1, wa - 1, 11, 2, 0xFF5A3A0E);
		else Ui.fillRounded(g, x + wa, y + 1, wb - 1, 11, 2, 0xFF1F2733);
		Ui.drawCentered(g, font, a, Ui.SMALL, x + wa / 2, y + 3, e.required ? GOLD : Ui.TEXT_DIM, false);
		Ui.drawCentered(g, font, b, Ui.SMALL, x + wa + wb / 2, y + 3, !e.required ? Ui.TEXT : Ui.TEXT_DIM, false);
		hotspots.add(new Ui.Hotspot(x, y, wa, 13, () -> {
			e.required = true;
			GearList.save();
		}));
		hotspots.add(new Ui.Hotspot(x + wa, y, wb, 13, () -> {
			e.required = false;
			GearList.save();
		}));
		if (Ui.inside(mx, my, x, y, wa + wb, 13)) g.requestCursor(CursorTypes.POINTING_HAND);
		return wa + wb;
	}

	/** Menge "− 3 +". @return Breite */
	static int amountStepper(GuiGraphicsExtractor g, Font font, List<Ui.Hotspot> hotspots, GearList.Entry e, int x, int y, int mx, int my) {
		int w = 46;
		Ui.box(g, x, y, w, 13, 3, 0xFF0A0D11, 0xFF3A4250);
		Ui.drawCentered(g, font, "-", Ui.SEMIBOLD, x + 6, y + 2, Ui.inside(mx, my, x, y, 12, 13) ? Ui.TEXT : Ui.TEXT_MUTED, false);
		Ui.drawCentered(g, font, "+", Ui.SEMIBOLD, x + w - 6, y + 2, Ui.inside(mx, my, x + w - 12, y, 12, 13) ? Ui.TEXT : Ui.TEXT_MUTED, false);
		Ui.drawCentered(g, font, "×" + e.amount, Ui.SMALL, x + w / 2, y + 3, Ui.TEXT, false);
		hotspots.add(new Ui.Hotspot(x, y, 12, 13, () -> {
			e.amount = Math.max(1, e.amount - 1);
			GearList.save();
		}));
		hotspots.add(new Ui.Hotspot(x + w - 12, y, 12, 13, () -> {
			e.amount = Math.min(2240, e.amount + 1);
			GearList.save();
		}));
		if (Ui.inside(mx, my, x, y, w, 13)) g.requestCursor(CursorTypes.POINTING_HAND);
		return w;
	}

	/** Status-Pille "✔ Dabei" / "✘ Fehlt". @return Breite */
	static int statusPill(GuiGraphicsExtractor g, Font font, boolean ok, int x, int y) {
		String s = ok ? Lang.t("hypixelslayer.gear_list.have") : Lang.t("hypixelslayer.gear_list.missing_2");
		int w = Ui.width(font, s, Ui.SMALL) + 10;
		int c = ok ? GREEN : RED;
		Ui.box(g, x, y, w, 13, 3, (c & 0x00FFFFFF) | 0x1A000000, (c & 0x00FFFFFF) | 0x90000000);
		Ui.drawCentered(g, font, s, Ui.SMALL, x + w / 2, y + 3, c, false);
		return w;
	}

	/** Gewähltes Pet eines Slots, oder null. */
	static String petName(String type, boolean boss) {
		GearList.PetSlots p = GearList.pets(type);
		String n = boss ? p.boss : p.quest;
		return n == null || n.isEmpty() ? null : n;
	}

	/**
	 * Pet-Slot: Symbol des gewählten Pets, grüner Rand = gerade draußen, leer = "+".
	 * @return true, wenn die Maus darüber ist
	 */
	static boolean petSlot(GuiGraphicsExtractor g, Font font, int x, int y, String type, boolean boss, int mx, int my) {
		String name = petName(type, boss);
		GearList.PetSlots p = GearList.pets(type);
		ItemStack icon = name == null ? ItemStack.EMPTY : GearList.petIcon(name, boss ? p.bossIcon : p.questIcon);
		boolean out = name != null && io.github.virtualplaygroundv1.hypixelslayer.client.gear.PetTracker.same(name,
				io.github.virtualplaygroundv1.hypixelslayer.client.gear.PetTracker.current());
		boolean hover = slot(g, font, x, y, icon, out ? OK : NONE, false, mx, my);
		if (name == null) Ui.drawCentered(g, font, "+", Ui.SEMIBOLD, x + SLOT / 2, y + 5, hover ? Ui.TEXT : Ui.TEXT_DIM, false);
		if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
		return hover;
	}

	/** Tooltip-Text eines Pet-Slots. */
	static String petTooltip(String type, boolean boss) {
		String name = petName(type, boss);
		String head = GearPetPickScreen.slotName(boss) + ": " + (name != null ? name : Lang.t("hypixelslayer.gear_list.not_chosen"));
		String state = name == null ? Lang.t("hypixelslayer.gear_ui.click_to_choose")
				: io.github.virtualplaygroundv1.hypixelslayer.client.gear.PetTracker.same(name,
						io.github.virtualplaygroundv1.hypixelslayer.client.gear.PetTracker.current())
						? Lang.t("hypixelslayer.gear_ui.out_right_now") : Lang.t("hypixelslayer.gear_ui.not_out_right_now");
		return head + "\n" + GearPetPickScreen.slotHint(boss) + "\n" + state;
	}

	/** Punkt-Farbe für einen Slayer: grün = alles Pflicht dabei, rot = etwas fehlt, grau = keine Liste. */
	static int dotColor(String type) {
		if (!GearList.hasList(type)) return Ui.TEXT_DIM;
		return GearList.Check.missing(type, true).isEmpty() ? GREEN : RED;
	}
}
