package io.github.virtualplaygroundv1.hypixelslayer.client.gear;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import io.github.virtualplaygroundv1.hypixelslayer.HypixelSlayer;
import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions;
import io.github.virtualplaygroundv1.hypixelslayer.client.hud.AlertHud;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SkyblockItems;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SlayerQuestApi;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.Sidebar;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerTracker;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Slayer-Gear-Helfer: pro Slayer eine Liste mit Items, die man dabeihaben will (Pflicht oder Optional).
 * Geprüft werden Inventar, Hotbar, angelegte Rüstung und die SkyBlock-Ausrüstung (Halskette, Umhang, Gürtel,
 * Handschuhe), sobald man das Ausrüstungs-Menü einmal geöffnet hat. Gespeichert in config/hypixelslayer_gear.json.
 */
public final class GearList {
	private GearList() {}

	/** Die sechs Slayer in der Reihenfolge des Menüs (Name wie in SlayerLevels). */
	public static final List<String> TYPES = List.of("Revenant Horror", "Tarantula Broodfather", "Sven Packmaster",
			"Voidgloom Seraph", "Inferno Demonlord", "Riftstalker Bloodfiend");

	public enum Kind {
		WEAPON("Waffen", "Weapons"), ARMOR("Rüstung", "Armor"), EQUIPMENT("Ausrüstung", "Equipment"), CONSUMABLE("Verbrauch", "Consumables");

		private final String de, en;

		Kind(String de, String en) {
			this.de = de;
			this.en = en;
		}

		public String label() {
			return Lang.t(de, en);
		}
	}

	/** Ein Eintrag der Liste. */
	public static final class Entry {
		/** SkyBlock-ID (z. B. "PYROCHAOS_DAGGER"). */
		public String id;
		public String name;
		/** Minecraft-Item fürs Symbol, wenn das Item gerade nicht dabei ist (z. B. "minecraft:golden_sword"). */
		public String icon;
		public boolean required = true;
		public Kind kind = Kind.CONSUMABLE;
		public int amount = 1;

		public Entry() {}

		public Entry(String id, String name, String icon, Kind kind) {
			this.id = id;
			this.name = name;
			this.icon = icon;
			this.kind = kind;
		}

		/** Symbol: das echte Item, wenn es dabei ist (mit Kopf-Textur), sonst das gespeicherte Minecraft-Item. */
		public ItemStack iconStack() {
			ItemStack live = Check.find(id);
			if (live != null) return live;
			Identifier key = icon == null ? null : Identifier.tryParse(icon);
			Item item = key == null ? Items.BARRIER : BuiltInRegistries.ITEM.getValue(key);
			return new ItemStack(item == null ? Items.BARRIER : item);
		}
	}

	private static final class Data {
		Map<String, List<Entry>> lists = new LinkedHashMap<>();
		/** Zuletzt gesehene SkyBlock-Ausrüstung (Halskette, Umhang, Gürtel, Handschuhe): SkyBlock-ID + Minecraft-Item. */
		List<String> equipmentIds = new ArrayList<>();
		List<String> equipmentIcons = new ArrayList<>();
		List<String> equipmentNames = new ArrayList<>();
	}

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hypixelslayer_gear.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Data data = new Data();

	public static List<Entry> list(String type) {
		return data.lists.computeIfAbsent(type, k -> new ArrayList<>());
	}

	public static boolean hasList(String type) {
		List<Entry> l = data.lists.get(type);
		return l != null && !l.isEmpty();
	}

	public static void add(String type, Entry e) {
		List<Entry> l = list(type);
		for (Entry o : l) {
			if (o.id.equals(e.id)) return;
		}
		l.add(e);
		save();
	}

	public static void remove(String type, Entry e) {
		list(type).remove(e);
		save();
	}

	/** Liste aus dem aktuellen Inventar füllen (Hotbar = Waffen, Rüstung, Ausrüstung, Rest = Verbrauch). Vorhandene bleiben. */
	public static int takeCurrentInventory(String type) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return 0;
		int added = 0;
		List<Entry> l = list(type);
		for (Check.Found f : Check.all()) {
			boolean known = false;
			for (Entry o : l) known |= o.id.equals(f.id());
			if (known) continue;
			Entry e = new Entry(f.id(), f.name(), iconKey(f.stack()), f.kind());
			e.required = f.kind() != Kind.CONSUMABLE;
			l.add(e);
			added++;
		}
		save();
		return added;
	}

	public static String iconKey(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
	}

	public static List<String> equipmentIds() {
		return data.equipmentIds;
	}

	public static String equipmentIcon(int i) {
		return i < data.equipmentIcons.size() ? data.equipmentIcons.get(i) : null;
	}

	public static String equipmentName(int i) {
		return i < data.equipmentNames.size() ? data.equipmentNames.get(i) : null;
	}

	// ------------------------------------------------------------------ Prüfung

	/** Was gerade dabei ist und was fehlt. */
	public static final class Check {
		private Check() {}

		public record Found(String id, String name, ItemStack stack, Kind kind) {}

		/** Alle SkyBlock-Items, die gerade dabei sind (Hotbar, Inventar, Rüstung) plus die gemerkte Ausrüstung. */
		public static List<Found> all() {
			List<Found> out = new ArrayList<>();
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) return out;
			EquipmentSlot[] armor = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
			for (EquipmentSlot s : armor) add(out, mc.player.getItemBySlot(s), Kind.ARMOR);
			List<ItemStack> inv = mc.player.getInventory().getNonEquipmentItems();
			for (int i = 0; i < inv.size(); i++) add(out, inv.get(i), i < 9 ? Kind.WEAPON : Kind.CONSUMABLE);
			for (int i = 0; i < data.equipmentIds.size(); i++) {
				String id = data.equipmentIds.get(i);
				if (id == null || id.isEmpty()) continue;
				Identifier key = Identifier.tryParse(equipmentIcon(i) == null ? "" : equipmentIcon(i));
				Item item = key == null ? Items.PLAYER_HEAD : BuiltInRegistries.ITEM.getValue(key);
				out.add(new Found(id, equipmentName(i) != null ? equipmentName(i) : SkyblockItems.displayName(id), new ItemStack(item), Kind.EQUIPMENT));
			}
			return out;
		}

		private static void add(List<Found> out, ItemStack stack, Kind kind) {
			String id = SkyblockItems.internalName(stack);
			if (id == null || id.equals("SKYBLOCK_MENU")) return;
			// Rüstungsteile in der Hotbar/im Inventar trotzdem als Rüstung einordnen
			if (kind != Kind.ARMOR && stack.has(net.minecraft.core.component.DataComponents.EQUIPPABLE)) kind = Kind.ARMOR;
			out.add(new Found(id, Sidebar.clean(stack.getHoverName().getString()), stack, kind));
		}

		/** Wie oft ein Item gerade dabei ist (Stapelgröße zählt). */
		public static int count(String id) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || id == null) return 0;
			int n = 0;
			for (EquipmentSlot s : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				ItemStack st = mc.player.getItemBySlot(s);
				if (id.equals(SkyblockItems.internalName(st))) n += st.getCount();
			}
			for (ItemStack st : mc.player.getInventory().getNonEquipmentItems()) {
				if (id.equals(SkyblockItems.internalName(st))) n += st.getCount();
			}
			for (String e : data.equipmentIds) if (id.equals(e)) n++;
			return n;
		}

		/** Das echte Item (für das Symbol), oder null. */
		public static ItemStack find(String id) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || id == null) return null;
			for (EquipmentSlot s : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				ItemStack st = mc.player.getItemBySlot(s);
				if (id.equals(SkyblockItems.internalName(st))) return st;
			}
			for (ItemStack st : mc.player.getInventory().getNonEquipmentItems()) {
				if (id.equals(SkyblockItems.internalName(st))) return st;
			}
			return null;
		}

		public static boolean present(Entry e) {
			return count(e.id) >= Math.max(1, e.amount);
		}

		public static int presentCount(String type) {
			int n = 0;
			for (Entry e : list(type)) if (present(e)) n++;
			return n;
		}

		public static List<Entry> missing(String type, boolean requiredOnly) {
			List<Entry> out = new ArrayList<>();
			for (Entry e : list(type)) if ((!requiredOnly || e.required) && !present(e)) out.add(e);
			return out;
		}
	}

	// ------------------------------------------------------------------ Ausrüstungs-Menü mitlesen

	/** Hypixel-Menü "Your Equipment and Stats": Halskette, Umhang, Gürtel, Handschuhe stehen in der zweiten Spalte. */
	private static final int[] EQUIPMENT_SLOTS = {10, 19, 28, 37};

	public static void onContainer(AbstractContainerScreen<?> screen) {
		String title = Sidebar.clean(screen.getTitle().getString());
		if (!title.contains("Equipment")) return;
		List<String> ids = new ArrayList<>(), icons = new ArrayList<>(), names = new ArrayList<>();
		List<Slot> slots = screen.getMenu().slots;
		for (int idx : EQUIPMENT_SLOTS) {
			ItemStack st = idx < slots.size() ? slots.get(idx).getItem() : ItemStack.EMPTY;
			String id = SkyblockItems.internalName(st);
			ids.add(id == null ? "" : id);
			icons.add(st.isEmpty() ? "" : iconKey(st));
			names.add(id == null ? "" : Sidebar.clean(st.getHoverName().getString()));
		}
		if (ids.equals(data.equipmentIds)) return;
		// Menü noch nicht fertig geladen (alles leer): nichts überschreiben
		if (ids.stream().allMatch(String::isEmpty) && !data.equipmentIds.isEmpty()) return;
		data.equipmentIds = ids;
		data.equipmentIcons = icons;
		data.equipmentNames = names;
		save();
	}

	// ------------------------------------------------------------------ Warnung beim Quest-Start

	private static long checkedQuest = 0;
	/** Bis wann das Gear-Kästchen auf dem Bildschirm steht (System.currentTimeMillis). */
	private static long hudUntil = 0;
	private static String hudType = null;

	public static String hudType() {
		return System.currentTimeMillis() < hudUntil ? hudType : null;
	}

	/** Slayer der laufenden Quest (Name wie in TYPES), oder null. */
	public static String currentType() {
		SlayerQuestApi.SlayerType t = SlayerQuestApi.activeType;
		if (t == null) return null;
		return switch (t) {
			case REVENANT -> TYPES.get(0);
			case TARANTULA -> TYPES.get(1);
			case SVEN -> TYPES.get(2);
			case VOID -> TYPES.get(3);
			case INFERNO -> TYPES.get(4);
			case VAMPIRE -> TYPES.get(5);
		};
	}

	public static void tick() {
		long start = SlayerQuestApi.questStartTime;
		if (start == 0 || start == checkedQuest) return;
		long now = System.currentTimeMillis();
		// Kurz warten, bis die Seitenleiste den Slayer der neuen Quest zeigt
		if (now - start < 1_500) return;
		checkedQuest = start;
		if (now - start > 15_000) return;
		String type = currentType();
		if (type == null || !hasList(type)) return;
		List<Entry> missing = Check.missing(type, true);
		if (SlayerConfig.get(SlayerOptions.GEAR_HUD)) {
			hudType = type;
			hudUntil = now + 10_000;
		}
		if (missing.isEmpty() || !SlayerConfig.get(SlayerOptions.GEAR_WARN)) return;
		List<String> names = new ArrayList<>();
		for (Entry e : missing) names.add(e.name);
		String sub = names.size() <= 2 ? String.join(", ", names) : names.get(0) + ", " + names.get(1) + " +" + (names.size() - 2);
		if (SlayerConfig.active(SlayerOptions.GEAR_WARN_POPUP)) {
			AlertHud.showImportant(Lang.t("AUSRÜSTUNG FEHLT!", "GEAR MISSING!"), sub,
					SlayerOptions.alertColor(SlayerOptions.GEAR_WARN_COLOR, AlertHud.COLOR_SPAWN));
		}
		SlayerTracker.chat(Component.literal(Lang.t("Es fehlt: ", "Missing: ") + String.join(", ", names)).withStyle(ChatFormatting.RED));
	}

	// ------------------------------------------------------------------ Speichern

	public static void load() {
		if (!Files.exists(FILE)) return;
		try (Reader r = Files.newBufferedReader(FILE)) {
			Data d = GSON.fromJson(r, new TypeToken<Data>() {}.getType());
			if (d != null) {
				if (d.lists == null) d.lists = new LinkedHashMap<>();
				if (d.equipmentIds == null) d.equipmentIds = new ArrayList<>();
				if (d.equipmentIcons == null) d.equipmentIcons = new ArrayList<>();
				if (d.equipmentNames == null) d.equipmentNames = new ArrayList<>();
				for (List<Entry> l : d.lists.values()) l.removeIf(e -> e == null || e.id == null);
				data = d;
			}
		} catch (Exception e) {
			HypixelSlayer.LOGGER.warn("Gear-Liste konnte nicht geladen werden: {}", e.toString());
		}
	}

	public static void save() {
		try (Writer w = Files.newBufferedWriter(FILE)) {
			GSON.toJson(data, w);
		} catch (Exception e) {
			HypixelSlayer.LOGGER.warn("Gear-Liste konnte nicht gespeichert werden: {}", e.toString());
		}
	}
}
