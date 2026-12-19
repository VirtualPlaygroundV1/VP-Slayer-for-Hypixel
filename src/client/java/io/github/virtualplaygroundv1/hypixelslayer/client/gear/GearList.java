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
			return Lang.t("hypixelslayer.gear_list.kind." + name().toLowerCase(java.util.Locale.ROOT));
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

		/** Gespeichertes Symbol mit Modell/Kopf-Textur (JSON), damit es auch ohne das Item richtig aussieht. */
		public String iconData;

		/** Symbol: das echte Item, wenn es dabei ist (mit Kopf-Textur), sonst das gespeicherte Symbol. */
		public ItemStack iconStack() {
			ItemStack live = Check.find(id);
			if (live != null) {
				if (iconData == null) {
					iconData = encodeIcon(live);
					if (iconData != null) save();
				}
				return live;
			}
			if (iconData != null) {
				ItemStack st = decodeIcon(iconData);
				if (st != null) return st;
			}
			Identifier key = icon == null ? null : Identifier.tryParse(icon);
			Item item = key == null ? Items.BARRIER : BuiltInRegistries.ITEM.getValue(key);
			return new ItemStack(item == null ? Items.BARRIER : item);
		}
	}

	// ------------------------------------------------------------------ Symbole speichern

	private static final Map<String, ItemStack> ICON_CACHE = new java.util.HashMap<>();

	private static <T> void copyComponent(ItemStack from, ItemStack to, net.minecraft.core.component.DataComponentType<T> type) {
		T v = from.get(type);
		if (v != null) to.set(type, v);
	}

	/**
	 * Nur das Aussehen eines Items als JSON (Item, Modell, Kopf-Textur, Farbe, Glanz). SkyBlock-Ausrüstung ist z. B.
	 * Papier mit eigenem Modell, daher reicht der Item-Name allein nicht. null, wenn es nicht geht.
	 */
	public static String encodeIcon(ItemStack stack) {
		Minecraft mc = Minecraft.getInstance();
		if (stack == null || stack.isEmpty() || mc.level == null) return null;
		try {
			ItemStack look = new ItemStack(stack.getItem());
			copyComponent(stack, look, net.minecraft.core.component.DataComponents.ITEM_MODEL);
			copyComponent(stack, look, net.minecraft.core.component.DataComponents.PROFILE);
			copyComponent(stack, look, net.minecraft.core.component.DataComponents.DYED_COLOR);
			copyComponent(stack, look, net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
			copyComponent(stack, look, net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
			var ops = mc.level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
			return ItemStack.CODEC.encodeStart(ops, look).result().map(Object::toString).orElse(null);
		} catch (Exception e) {
			return null;
		}
	}

	/** Gegenstück zu {@link #encodeIcon}; Ergebnis wird zwischengespeichert. */
	public static ItemStack decodeIcon(String json) {
		if (json == null || json.isEmpty()) return null;
		ItemStack cached = ICON_CACHE.get(json);
		if (cached != null) return cached;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return null;
		try {
			var ops = mc.level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
			ItemStack st = ItemStack.CODEC.parse(ops, com.google.gson.JsonParser.parseString(json)).result().orElse(null);
			if (st != null) ICON_CACHE.put(json, st);
			return st;
		} catch (Exception e) {
			return null;
		}
	}

	private static final class Data {
		Map<String, List<Entry>> lists = new LinkedHashMap<>();
		/** Zuletzt gesehene SkyBlock-Ausrüstung (Halskette, Umhang, Gürtel, Handschuhe): SkyBlock-ID + Minecraft-Item. */
		List<String> equipmentIds = new ArrayList<>();
		List<String> equipmentIcons = new ArrayList<>();
		List<String> equipmentNames = new ArrayList<>();
		/** 2 = Ausrüstung aus dem Menü "Equipment Sets" gelesen (ältere Daten kamen aus falschen Feldern). */
		int equipmentVersion = 0;
		/** Pet-Slots pro Slayer. */
		Map<String, PetSlots> pets = new LinkedHashMap<>();
		/** Eigene Pets aus dem Pet-Menü: Name → Symbol (JSON). */
		Map<String, String> knownPets = new java.util.TreeMap<>();
	}

	// ------------------------------------------------------------------ Pets

	/** Slayer mit Pet-Slots (ohne Vampire: im Rift gibt es keine Pets). */
	public static final List<String> PET_TYPES = TYPES.subList(0, 5);

	/** Zwei Pet-Slots: Pet-Regel beim Quest-Start (z. B. Ghoul) und beim Boss-Spawn (z. B. Golden Dragon). */
	public static final class PetSlots {
		public String quest, questIcon, boss, bossIcon;
	}

	public static PetSlots pets(String type) {
		return data.pets.computeIfAbsent(type, k -> new PetSlots());
	}

	public static void setPet(String type, boolean boss, String name) {
		PetSlots p = pets(type);
		String icon = name == null ? null : data.knownPets.get(name);
		if (boss) {
			p.boss = name;
			p.bossIcon = icon;
		} else {
			p.quest = name;
			p.questIcon = icon;
		}
		save();
	}

	/** Bekannte eigene Pets (Name → Symbol), alphabetisch. */
	public static Map<String, String> knownPets() {
		return data.knownPets;
	}

	/** Pet aus dem Pet-Menü merken (Name ohne Level). */
	public static void rememberPet(String name, ItemStack stack) {
		if (data.knownPets.containsKey(name)) return;
		String icon = encodeIcon(stack);
		data.knownPets.put(name, icon == null ? "" : icon);
		save();
	}

	/** Symbol eines Pets (aus dem Pet-Menü), Ersatz: Knochen. */
	public static ItemStack petIcon(String name, String storedIcon) {
		String s = storedIcon != null && !storedIcon.isEmpty() ? storedIcon : name == null ? null : data.knownPets.get(name);
		ItemStack st = decodeIcon(s);
		return st != null ? st : new ItemStack(Items.BONE);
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
			e.iconData = encodeIcon(f.stack());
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

	/** Symbol eines Ausrüstungs-Teils (mit Modell), Ersatz: Spielerkopf. */
	public static ItemStack equipmentStack(int i) {
		String s = equipmentIcon(i);
		if (s != null && s.startsWith("{")) {
			ItemStack st = decodeIcon(s);
			if (st != null) return st;
		}
		Identifier key = s == null || s.isEmpty() ? null : Identifier.tryParse(s);
		Item item = key == null ? Items.PLAYER_HEAD : BuiltInRegistries.ITEM.getValue(key);
		return new ItemStack(item == null ? Items.PLAYER_HEAD : item);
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
				out.add(new Found(id, equipmentName(i) != null ? equipmentName(i) : SkyblockItems.displayName(id), equipmentStack(i), Kind.EQUIPMENT));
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
			for (int i = 0; i < data.equipmentIds.size(); i++) {
				if (id.equals(data.equipmentIds.get(i))) return equipmentStack(i);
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

	/**
	 * Hypixel-Menü "(1/2) Equipment Sets" (/equipment), aufgebaut wie der Kleiderschrank: jede Spalte ist ein Set,
	 * Zeile 1-4 = Halskette, Umhang, Gürtel, Handschuhe, Zeile 5 (Slot 36-44) = Knopf des Sets. Das angelegte Set hat
	 * einen grünen Farbstoff bzw. "Equipped" im Namen. Altes Menü "Your Equipment and Stats": zweite Spalte (10/19/28/37).
	 */
	private static final int[] OLD_MENU_SLOTS = {10, 19, 28, 37};
	private static String lastDumped = "";

	public static void onContainer(AbstractContainerScreen<?> screen) {
		String title = Sidebar.clean(screen.getTitle().getString());
		if (!title.contains("Equipment")) return;
		List<Slot> slots = screen.getMenu().slots;
		dumpEquipmentMenu(title, slots);
		int[] read;
		if (title.contains("Equipment Sets")) {
			int column = -1;
			for (int c = 0; c < 9; c++) {
				int idx = 36 + c;
				if (idx >= slots.size()) break;
				ItemStack button = slots.get(idx).getItem();
				if (button.isEmpty()) continue;
				String n = Sidebar.clean(button.getHoverName().getString()).toLowerCase(java.util.Locale.ROOT);
				if (iconKey(button).contains("lime") || (n.contains("equipped") && !n.contains("unequipped"))) {
					column = c;
					break;
				}
			}
			// Kein angelegtes Set auf dieser Seite (oder Menü lädt noch): nichts ändern
			if (column < 0) return;
			read = new int[] {column, 9 + column, 18 + column, 27 + column};
		} else {
			read = OLD_MENU_SLOTS;
		}
		List<String> ids = new ArrayList<>(), icons = new ArrayList<>(), names = new ArrayList<>();
		for (int idx : read) {
			String id = SkyblockItems.internalName(idx < slots.size() ? slots.get(idx).getItem() : ItemStack.EMPTY);
			ids.add(id == null ? "" : id);
		}
		// Menü noch nicht fertig geladen (alles leer): nichts überschreiben
		if (ids.stream().allMatch(String::isEmpty) && !data.equipmentIds.isEmpty()) return;
		if (ids.equals(data.equipmentIds) && data.equipmentVersion == 2) return;
		for (int idx : read) {
			ItemStack st = idx < slots.size() ? slots.get(idx).getItem() : ItemStack.EMPTY;
			String id = SkyblockItems.internalName(st);
			String icon = id == null ? null : encodeIcon(st);
			icons.add(icon != null ? icon : st.isEmpty() || id == null ? "" : iconKey(st));
			names.add(id == null ? "" : Sidebar.clean(st.getHoverName().getString()));
		}
		data.equipmentIds = ids;
		data.equipmentIcons = icons;
		data.equipmentNames = names;
		data.equipmentVersion = 2;
		save();
		if (SlayerConfig.get(SlayerOptions.DEBUG)) HypixelSlayer.LOGGER.info("[Gear] Ausrüstung gelesen: {}", ids);
	}

	/** Debug: Aufbau des Ausrüstungs-Menüs ins Log schreiben (einmal pro Inhalt). */
	private static void dumpEquipmentMenu(String title, List<Slot> slots) {
		if (!SlayerConfig.get(SlayerOptions.DEBUG)) return;
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < Math.min(54, slots.size()); i++) {
			ItemStack st = slots.get(i).getItem();
			if (st.isEmpty() || iconKey(st).contains("glass_pane")) continue;
			sb.append("\n  Slot ").append(i).append(": ").append(Sidebar.clean(st.getHoverName().getString()))
					.append(" [").append(SkyblockItems.internalName(st)).append(", ").append(iconKey(st)).append("]");
		}
		String dump = title + sb;
		if (dump.equals(lastDumped)) return;
		lastDumped = dump;
		HypixelSlayer.LOGGER.info("[Gear] Menü '{}':{}", title, sb);
	}

	// ------------------------------------------------------------------ Warnung beim Quest-Start

	private static long checkedQuest = 0;
	/** Bis wann das Gear-Kästchen auf dem Bildschirm steht (System.currentTimeMillis). */
	private static long hudUntil = 0;
	private static String hudType = null;

	/** Session, bei der das Kästchen zuletzt kam (Start-Zeit der Profit-Session, -1 = noch keine Session bekannt). */
	private static final Map<String, Long> boxSession = new java.util.HashMap<>();

	/** Einstellung "Wann anzeigen": immer, oder nur bei der ersten Quest einer neuen Session dieses Slayers. */
	private static boolean showBoxNow(String type) {
		long start = io.github.virtualplaygroundv1.hypixelslayer.client.profit.SlayerProfitTracker.sessionStartOf(type);
		Long prev = boxSession.get(type);
		boolean newSession;
		if (prev == null) newSession = true;
		else if (prev == -1L) {
			// Erste Quest kam vor dem Session-Beginn im Tracker: diese Session gilt als schon angezeigt
			if (start != 0) boxSession.put(type, start);
			newSession = false;
		} else newSession = start != prev;
		if (newSession) boxSession.put(type, start == 0 ? -1L : start);
		return SlayerConfig.choice(SlayerOptions.GEAR_HUD_WHEN) == 0 || newSession;
	}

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
		if (SlayerConfig.get(SlayerOptions.GEAR_HUD) && showBoxNow(type)) {
			hudType = type;
			hudUntil = now + 10_000;
		}
		if (missing.isEmpty() || !SlayerConfig.get(SlayerOptions.GEAR_WARN)) return;
		List<String> names = new ArrayList<>();
		for (Entry e : missing) names.add(e.name);
		String sub = names.size() <= 2 ? String.join(", ", names) : names.get(0) + ", " + names.get(1) + " +" + (names.size() - 2);
		if (SlayerConfig.active(SlayerOptions.GEAR_WARN_POPUP)) {
			AlertHud.showImportant(Lang.t("hypixelslayer.gear_list.gear_missing"), sub,
					SlayerOptions.alertColor(SlayerOptions.GEAR_WARN_COLOR, AlertHud.COLOR_SPAWN));
		}
		SlayerTracker.chat(Component.literal(Lang.t("hypixelslayer.gear_list.missing") + String.join(", ", names)).withStyle(ChatFormatting.RED));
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
				if (d.pets == null) d.pets = new LinkedHashMap<>();
				if (d.knownPets == null) d.knownPets = new java.util.TreeMap<>();
				if (d.equipmentVersion < 2) {
					// Alte Daten stammen aus falschen Feldern des neuen Menüs: verwerfen, bis /equipment neu gelesen wird
					d.equipmentIds = new ArrayList<>();
					d.equipmentIcons = new ArrayList<>();
					d.equipmentNames = new ArrayList<>();
				}
				for (List<Entry> l : d.lists.values()) l.removeIf(e -> e == null || e.id == null);
				data = d;
			}
		} catch (Exception e) {
			HypixelSlayer.LOGGER.warn("Gear Liste konnte nicht geladen werden: {}", e.toString());
		}
	}

	public static void save() {
		try (Writer w = Files.newBufferedWriter(FILE)) {
			GSON.toJson(data, w);
		} catch (Exception e) {
			HypixelSlayer.LOGGER.warn("Gear Liste konnte nicht gespeichert werden: {}", e.toString());
		}
	}
}
