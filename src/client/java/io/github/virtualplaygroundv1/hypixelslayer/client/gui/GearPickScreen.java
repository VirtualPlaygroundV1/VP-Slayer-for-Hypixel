package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.gear.GearList;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SkyblockItems;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.Sidebar;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** "Item hinzufügen": ein Item aus dem eigenen Inventar anklicken, Pflicht/Optional, Art und Menge wählen. */
public class GearPickScreen extends Screen {
	private final Screen parent;
	private final String type;
	private final List<Ui.Hotspot> hotspots = new ArrayList<>();
	private ItemStack picked = ItemStack.EMPTY;
	private String pickedId = null;
	private final GearList.Entry draft = new GearList.Entry();

	public GearPickScreen(Screen parent, String type, GearList.Kind preset) {
		super(Component.literal("Gear"));
		this.parent = parent;
		this.type = type;
		if (preset != null) draft.kind = preset;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hotspots.clear();
		int pw = 9 * GearUi.SLOT + 24 + 150, ph = 236;
		int px = (width - pw) / 2, py = (height - ph) / 2;
		Ui.box(g, px, py, pw, ph, 6, Ui.PANEL, Ui.BLUE_BORDER);
		Ui.draw(g, font, Lang.t("Item hinzufügen · ", "Add item · ") + type, Ui.SEMIBOLD, px + 10, py + 9, Ui.CYAN);
		Ui.drawClipped(g, font, Lang.t("Klick ein Item aus deinem Inventar an. Erkannt wird die SkyBlock-ID, Reforge und Enchants sind egal.",
				"Click an item from your inventory. It is recognized by its SkyBlock ID; reforge and enchants don't matter."),
				Ui.SMALL, px + 10, py + 22, Ui.TEXT_MUTED, pw - 20);

		ItemStack hoverStack = null;
		int gx = px + 10, gy = py + 40;
		// Rüstung
		Ui.draw(g, font, Lang.t("Rüstung", "Armor"), Ui.SMALL, gx, gy, Ui.TEXT_MUTED);
		EquipmentSlot[] armor = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		for (int i = 0; i < 4; i++) {
			ItemStack st = minecraft.player.getItemBySlot(armor[i]);
			if (pickSlot(g, gx + i * GearUi.SLOT, gy + 10, st, GearList.Kind.ARMOR, mx, my)) hoverStack = st;
		}
		// Inventar und Hotbar
		List<ItemStack> inv = minecraft.player.getInventory().getNonEquipmentItems();
		int iy = gy + 34;
		Ui.draw(g, font, Lang.t("Inventar", "Inventory"), Ui.SMALL, gx, iy, Ui.TEXT_MUTED);
		for (int i = 9; i < 36 && i < inv.size(); i++) {
			int col = (i - 9) % 9, row = (i - 9) / 9;
			ItemStack st = inv.get(i);
			if (pickSlot(g, gx + col * GearUi.SLOT, iy + 10 + row * GearUi.SLOT, st, GearList.Kind.CONSUMABLE, mx, my)) hoverStack = st;
		}
		int hy = iy + 10 + 3 * GearUi.SLOT + 4;
		for (int i = 0; i < 9 && i < inv.size(); i++) {
			ItemStack st = inv.get(i);
			if (pickSlot(g, gx + i * GearUi.SLOT, hy, st, GearList.Kind.WEAPON, mx, my)) hoverStack = st;
		}
		Ui.draw(g, font, Lang.t("Hotbar", "Hotbar"), Ui.SMALL, gx, hy + GearUi.SLOT + 3, Ui.TEXT_DIM);

		// Rechts: Auswahl
		int rx = gx + 9 * GearUi.SLOT + 14, rw = px + pw - 10 - rx;
		int ry = gy;
		Ui.draw(g, font, Lang.t("Gewählt", "Selected"), Ui.SMALL, rx, ry, Ui.TEXT_MUTED);
		ry += 11;
		if (pickedId == null) {
			Ui.drawClipped(g, font, Lang.t("noch nichts", "nothing yet"), Ui.REGULAR, rx, ry, Ui.TEXT_DIM, rw);
		} else {
			GearUi.slot(g, font, rx, ry - 2, picked, GearUi.SELECTED, false, mx, my);
			List<String> lines = Ui.wrap(font, draft.name, Ui.REGULAR, rw - 24);
			for (int i = 0; i < Math.min(2, lines.size()); i++) Ui.draw(g, font, lines.get(i), Ui.REGULAR, rx + 22, ry + i * 10, Ui.TEXT);
		}
		ry += 26;
		Ui.draw(g, font, Lang.t("Gebraucht", "Needed"), Ui.SMALL, rx, ry, Ui.TEXT_MUTED);
		GearUi.requiredToggle(g, font, hotspots, draft, rx, ry + 10, mx, my);
		ry += 30;
		Ui.draw(g, font, Lang.t("Art", "Type"), Ui.SMALL, rx, ry, Ui.TEXT_MUTED);
		int kx = rx, ky = ry + 10;
		for (GearList.Kind k : GearList.Kind.values()) {
			String label = k.label();
			int bw = Ui.width(font, label, Ui.SMALL) + 10;
			if (kx + bw > rx + rw) {
				kx = rx;
				ky += 15;
			}
			boolean sel = draft.kind == k;
			boolean hover = Ui.inside(mx, my, kx, ky, bw, 13);
			Ui.box(g, kx, ky, bw, 13, 3, sel ? Ui.TILE_ACTIVE : 0xFF11151B, sel || hover ? Ui.BLUE_BORDER : 0xFF3A4250);
			Ui.drawCentered(g, font, label, Ui.SMALL, kx + bw / 2, ky + 3, sel ? Ui.TEXT : Ui.TEXT_MUTED, false);
			hotspots.add(new Ui.Hotspot(kx, ky, bw, 13, () -> draft.kind = k));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			kx += bw + 4;
		}
		ry = ky + 22;
		Ui.draw(g, font, Lang.t("Menge (mindestens)", "Amount (at least)"), Ui.SMALL, rx, ry, Ui.TEXT_MUTED);
		GearUi.amountStepper(g, font, hotspots, draft, rx, ry + 10, mx, my);

		// Knöpfe
		int by = py + ph - 24;
		String add = Lang.t("Hinzufügen", "Add");
		int addW = Ui.width(font, add, Ui.SMALL) + 14;
		GearUi.button(g, font, hotspots, add, px + pw - 10 - addW, by, true, mx, my, pickedId == null ? null : () -> {
			GearList.Entry e = new GearList.Entry(pickedId, draft.name, GearList.iconKey(picked), draft.kind);
			e.iconData = GearList.encodeIcon(picked);
			e.required = draft.required;
			e.amount = draft.amount;
			GearList.add(type, e);
			onClose();
		});
		String cancel = Lang.t("Abbrechen", "Cancel");
		int cancelW = Ui.width(font, cancel, Ui.SMALL) + 14;
		GearUi.button(g, font, hotspots, cancel, px + pw - 10 - addW - 6 - cancelW, by, false, mx, my, this::onClose);

		if (hoverStack != null && !hoverStack.isEmpty()) g.setTooltipForNextFrame(font, hoverStack, mx, my);
	}

	/** Slot im Inventar-Raster; anklickbar, wenn es ein SkyBlock-Item ist. @return Maus darüber */
	private boolean pickSlot(GuiGraphicsExtractor g, int x, int y, ItemStack st, GearList.Kind guess, int mx, int my) {
		String id = SkyblockItems.internalName(st);
		boolean usable = id != null && !id.equals("SKYBLOCK_MENU");
		boolean sel = usable && id.equals(pickedId);
		boolean hover = GearUi.slot(g, font, x, y, st, sel ? GearUi.SELECTED : GearUi.NONE, !usable && !st.isEmpty(), mx, my);
		if (usable) {
			hotspots.add(new Ui.Hotspot(x, y, GearUi.SLOT, GearUi.SLOT, () -> {
				picked = st.copy();
				pickedId = id;
				draft.name = Sidebar.clean(st.getHoverName().getString());
				GearList.Kind k = guess;
				if (st.has(net.minecraft.core.component.DataComponents.EQUIPPABLE)) k = GearList.Kind.ARMOR;
				draft.kind = k;
				draft.required = k != GearList.Kind.CONSUMABLE;
				draft.amount = k == GearList.Kind.CONSUMABLE ? Math.max(1, st.getCount()) : 1;
			}));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
		}
		return hover;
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
