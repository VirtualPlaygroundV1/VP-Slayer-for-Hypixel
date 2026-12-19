package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.gear.GearList;
import io.github.virtualplaygroundv1.hypixelslayer.client.gear.PetTracker;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * "Pet wählen" für einen der zwei Pet-Slots (Quest-Pet / Boss-Pet). Zur Auswahl stehen die eigenen Pets, die die Mod im
 * Pet-Menü (/pets) gesehen hat, und das Pet, das gerade draußen ist.
 */
public class GearPetPickScreen extends Screen {
	private static final int COLS = 12;

	private final Screen parent;
	private final String type;
	private final boolean boss;
	private final List<Ui.Hotspot> hotspots = new ArrayList<>();
	private int scrollRows = 0;
	private int maxScrollRows = 0;

	public GearPetPickScreen(Screen parent, String type, boolean boss) {
		super(Component.literal("Pet"));
		this.parent = parent;
		this.type = type;
		this.boss = boss;
	}

	/** Name des Slots, z. B. "Quest Pet". */
	static String slotName(boolean boss) {
		return boss ? Lang.t("hypixelslayer.gear_pet_pick.boss_pet") : Lang.t("hypixelslayer.gear_pet_pick.quest_pet");
	}

	/** Erklärung des Slots (wann die Pet-Regel greift). */
	static String slotHint(boolean boss) {
		return boss ? Lang.t("hypixelslayer.gear_pet_pick.pet_rule_at_boss_spawn")
				: Lang.t("hypixelslayer.gear_pet_pick.pet_rule_at_quest_start");
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hotspots.clear();
		int pw = COLS * GearUi.SLOT + 20, ph = 228;
		pw = Math.max(pw, 260);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		Ui.box(g, px, py, pw, ph, 6, Ui.PANEL, Ui.BLUE_BORDER);
		Ui.drawClipped(g, font, Lang.t("hypixelslayer.gear_pet_pick.choose_pet") + slotName(boss) + " · " + type.split(" ")[0],
				Ui.SEMIBOLD, px + 10, py + 9, Ui.CYAN, pw - 20);
		Ui.drawClipped(g, font, slotHint(boss), Ui.SMALL, px + 10, py + 22, Ui.TEXT_MUTED, pw - 20);

		GearList.PetSlots slots = GearList.pets(type);
		String chosen = boss ? slots.boss : slots.quest;
		String active = PetTracker.current();

		// Aktives Pet übernehmen
		int y = py + 36;
		String takeLabel = active != null ? Lang.t("hypixelslayer.gear_pet_pick.take_active_pet") + active
				: Lang.t("hypixelslayer.gear_pet_pick.no_active_pet_detected");
		GearUi.button(g, font, hotspots, takeLabel, px + 10, y, true, mx, my, active == null ? null : () -> choose(active));
		y += 22;

		// Bekannte Pets
		List<String> names = new ArrayList<>(GearList.knownPets().keySet());
		names.sort(String.CASE_INSENSITIVE_ORDER);
		Ui.draw(g, font, Lang.t("hypixelslayer.gear_pet_pick.your_pets") + (names.isEmpty() ? "" : " (" + names.size() + ")"), Ui.SMALL, px + 10, y, Ui.TEXT_MUTED);
		y += 11;
		int gridTop = y, visibleRows = 6;
		String hoverName = null;
		if (names.isEmpty()) {
			List<String> lines = Ui.wrap(font, Lang.t("hypixelslayer.gear_pet_pick.no_pets_known_yet_open"), Ui.SMALL, pw - 20);
			for (String l : lines) {
				Ui.draw(g, font, l, Ui.SMALL, px + 10, y, Ui.TEXT_DIM);
				y += 10;
			}
		} else {
			int rows = (names.size() + COLS - 1) / COLS;
			maxScrollRows = Math.max(0, rows - visibleRows);
			scrollRows = Math.max(0, Math.min(maxScrollRows, scrollRows));
			for (int i = scrollRows * COLS; i < names.size() && i < (scrollRows + visibleRows) * COLS; i++) {
				String n = names.get(i);
				int k = i - scrollRows * COLS;
				int sx = px + 10 + (k % COLS) * GearUi.SLOT, sy = gridTop + (k / COLS) * GearUi.SLOT;
				ItemStack icon = GearList.petIcon(n, null);
				int ring = PetTracker.same(n, chosen) ? GearUi.SELECTED : PetTracker.same(n, active) ? GearUi.OK : GearUi.NONE;
				if (GearUi.slot(g, font, sx, sy, icon, ring, false, mx, my)) {
					hoverName = n;
					g.requestCursor(CursorTypes.POINTING_HAND);
				}
				hotspots.add(new Ui.Hotspot(sx, sy, GearUi.SLOT, GearUi.SLOT, () -> choose(n)));
			}
			if (maxScrollRows > 0) {
				int trackH = visibleRows * GearUi.SLOT;
				int barH = Math.max(12, trackH * visibleRows / rows);
				int barY = gridTop + (int) ((trackH - barH) * (scrollRows / (double) maxScrollRows));
				Ui.fillRounded(g, px + pw - 7, barY, 3, barH, 1, 0xFF3A4250);
			}
			Ui.draw(g, font, Lang.t("hypixelslayer.gear_pet_pick.blue_chosen_green_out_right"), Ui.SMALL,
					px + 10, gridTop + visibleRows * GearUi.SLOT + 4, Ui.TEXT_DIM);
		}

		// Knöpfe
		int by = py + ph - 24;
		String cancel = Lang.t("hypixelslayer.gear_pet_pick.cancel");
		int cancelW = Ui.width(font, cancel, Ui.SMALL) + 14;
		GearUi.button(g, font, hotspots, cancel, px + pw - 10 - cancelW, by, false, mx, my, this::onClose);
		GearUi.button(g, font, hotspots, Lang.t("hypixelslayer.gear_pet_pick.clear_slot"), px + 10, by, false, mx, my, chosen == null ? null : () -> choose(null));

		if (hoverName != null) g.setComponentTooltipForNextFrame(font, List.of(Component.literal(hoverName)), mx, my);
	}

	private void choose(String name) {
		GearList.setPet(type, boss, name);
		onClose();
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
		scrollRows = Math.max(0, Math.min(maxScrollRows, scrollRows - (int) Math.signum(scrollY)));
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
