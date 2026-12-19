package io.github.virtualplaygroundv1.hypixelslayer.client.profit;

import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions;
import io.github.virtualplaygroundv1.hypixelslayer.client.hud.DropAnimation;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerTracker;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Seltene Drops: Bei bestimmten Items erscheint das Item mit einer der vier Animationen aus {@link DropAnimation}
 * (Name, Seltenheit und Wert), dazu ein Sound und eine Chat-Nachricht.
 * Ausgelöst durch Hypixels Chat-Meldung "CRAZY RARE DROP! (Scythe Blade) (+109 Magic Find)".
 * Ursprüngliche Item-Liste aus Skyblocker (RareDropSpecialEffects), https://github.com/SkyblockerMod/Skyblocker,
 * seitdem auf Slayer-Drops gekürzt und erweitert. Animationen und Code sind eigen.
 */
public final class RareDropEffects {
	private RareDropEffects() {}

	private static final Pattern DROP = Pattern.compile(
			// Zwischen Zahl und "Magic Find" steht Hypixels Symbol aus der eigenen Schrift (z. B. U+E01A) oder ✯
			"^(?!.*:)(?<rarity>RARE|VERY RARE|CRAZY RARE|INSANE|PRAY TO RNGESUS|PRAY RNGESUS) DROP!\\s+\\(?(?:\\d+x )?(?<item>[^()]+?)\\)?(?:\\s+\\(\\+\\d+%?[^)]*?Magic Find\\))?$");

	/** Anzeigename im Chat → NEU-Name. */
	public static final Map<String, String> ITEMS = new LinkedHashMap<>();
	static {
		// Nur Slayer-Drops (geprüft gegen die Slayer-Liste im SkyHanni-Repo, SlayerProfitTrackerItems.json)
		// Revenant Horror
		ITEMS.put("Scythe Blade", "SCYTHE_BLADE");
		ITEMS.put("Shredded Sinew", "SHARD_OF_THE_SHREDDED");
		ITEMS.put("Severed Hand", "SEVERED_HAND");
		ITEMS.put("Warden Heart", "WARDEN_HEART");
		// Tarantula Broodfather
		ITEMS.put("Shriveled Wasp", "SHRIVELED_WASP");
		ITEMS.put("Digested Mosquito", "DIGESTED_MOSQUITO");
		ITEMS.put("Ensnared Snail", "ENSNARED_SNAIL");
		ITEMS.put("Primordial Eye", "PRIMORDIAL_EYE");
		// Sven Packmaster
		ITEMS.put("Overflux Capacitor", "OVERFLUX_CAPACITOR");
		// Neu mit Sven Tier V (SkyBlock 0.28, Dez. 2026; Wiki-Droptabelle, alle ≤ 0,15 %)
		ITEMS.put("Ever Regenerating Heart", "EVER_REGENERATING_HEART");
		ITEMS.put("Nature Spirit", "NATURE_SPIRIT");
		ITEMS.put("Pointy Eye", "POINTY_EYE");
		ITEMS.put("Soul of the Omega", "SOUL_OF_THE_OMEGA");
		ITEMS.put("Plasma Nucleus", "PLASMA_NUCLEUS");
		// Voidgloom Seraph
		ITEMS.put("Judgement Core", "JUDGEMENT_CORE");
		// Chat "CRAZY RARE DROP! (End Stone Idol)", Item-ID laut Profit-Tracker ENDSTONE_IDOL (gemessen 2026-12-10)
		ITEMS.put("End Stone Idol", "ENDSTONE_IDOL");
		// Inferno Demonlord
		ITEMS.put("High Class Archfiend Dice", "HIGH_CLASS_ARCHFIEND_DICE");
	}

	/**
	 * Dyes der Slayer-Bosse (SkyHanni-Repo) und der Monster in den Slayer-Gebieten (Hypixel-Wiki):
	 * Matcha (Revenant), Brick Red (Tarantula), Celeste (Sven), Byzantium (Voidgloom), Flame und Cyclamen (Inferno),
	 * Sangria (Riftstalker); Cyclamen auch von Spinnen der Burning Desert, Pearlescent von Monstern im End.
	 * Hypixel meldet sie mit "WOW! [MVP+] Name found a Matcha Dye #123!".
	 */
	public static final java.util.Set<String> DYES = java.util.Set.of(
			"DYE_MATCHA", "DYE_BRICK_RED", "DYE_CELESTE", "DYE_BYZANTIUM", "DYE_FLAME", "DYE_CYCLAMEN", "DYE_SANGRIA",
			"DYE_PEARLESCENT");
	private static final Pattern DYE_DROP = Pattern.compile(
			"^WOW! (?:\\[[A-Z+]+] )?(?<player>[A-Za-z0-9_]+) found (?:a|an) (?<dye>[A-Za-z ]+ Dye)(?: #[\\d,]+)?!$");

	/** Pets: "PET DROP! Phoenix (+168% ✯ Magic Find)". Wert = NEU-Name für den Preis (legendär). */
	public static final Map<String, String> PETS = Map.of("Phoenix", "PHOENIX;4");
	private static final Pattern PET_DROP = Pattern.compile("^PET DROP! (?:[A-Z]+ )?(?<pet>[^(]+?)(?:\\s+\\(.*\\))?$");

	/** Effekt wartet auf das Item im Inventar (kommt oft erst kurz nach der Chat-Meldung an). */
	private static String pendingId = null;
	private static String pendingName = null;
	private static String pendingKind = "";
	private static String pendingValue = "";
	private static int pendingTicks = 0;

	public static void onChat(String clean) {
		String line = clean.trim();
		Matcher dye = DYE_DROP.matcher(line);
		if (dye.matches()) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || !dye.group("player").equals(mc.player.getName().getString())) return;
			String name = dye.group("dye");
			String id = "DYE_" + name.substring(0, name.length() - " Dye".length()).trim().toUpperCase(java.util.Locale.ROOT).replace(' ', '_');
			if (!DYES.contains(id)) return;
			SlayerQuestApi.debug("Dye Drop: " + name + " (" + id + ")");
			trigger(id, name, "RARE DYE");
			return;
		}
		Matcher pet = PET_DROP.matcher(line);
		if (pet.matches()) {
			String name = pet.group("pet").trim();
			String id = PETS.get(name);
			if (id == null) return;
			SlayerQuestApi.debug("Pet Drop: " + name);
			trigger(id, name, "PET DROP");
			return;
		}
		Matcher m = DROP.matcher(line);
		if (!m.matches()) return;
		String name = m.group("item").trim();
		String id = ITEMS.get(name);
		if (id == null) return;
		SlayerQuestApi.debug("Seltener Drop: " + name + " (" + m.group("rarity") + ")");
		trigger(id, name, m.group("rarity") + " DROP");
	}

	/** Startet den Effekt (auch für /slayer test drop). */
	public static void trigger(String id, String name) {
		trigger(id, name, "CRAZY RARE DROP");
	}

	/** kind = Art des Drops für die Anzeige, z. B. "CRAZY RARE DROP" (wie Hypixel im Chat). */
	public static void trigger(String id, String name, String kind) {
		if (!SlayerConfig.get(SlayerOptions.RARE_DROP_EFFECTS)) return;
		double price = SkyblockItems.getPrice(id, SlayerProfitTracker.priceSource());
		String value = price > 0 ? Format.fixedShort(price) + " Coins" : "";
		if (SlayerConfig.active(SlayerOptions.RARE_DROP_CHAT)) {
			SlayerTracker.chat(Component.literal(io.github.virtualplaygroundv1.hypixelslayer.client.Lang.t("hypixelslayer.rare_drop_effects.rare_drop"))
					.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
					.append(Component.literal(name).withStyle(s -> s.withBold(false).withColor(ChatFormatting.WHITE)))
					.append(Component.literal(value.isEmpty() ? "" : " (" + Format.fixedShort(price) + ")")
							.withStyle(s -> s.withBold(false).withColor(ChatFormatting.GOLD))));
		}
		if (SlayerConfig.active(SlayerOptions.RARE_DROP_SOUND)) playSound();
		if (SlayerConfig.choice(SlayerOptions.RARE_DROP_STYLE) > 0) {
			pendingId = id;
			pendingName = name;
			pendingKind = kind;
			pendingValue = value;
			pendingTicks = 0;
		}
	}

	private static void playSound() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f));
	}

	/** Beispiele für die Vorschau in den Einstellungen: NEU-Name, Name, Seltenheit (Symbol in PREVIEW_ITEMS). */
	private static final String[][] PREVIEW = {
			{"SCYTHE_BLADE", "Scythe Blade", "LEGENDARY"},
			{"OVERFLUX_CAPACITOR", "Overflux Capacitor", "EPIC"},
			{"JUDGEMENT_CORE", "Judgement Core", "LEGENDARY"},
	};
	private static final net.minecraft.world.item.Item[] PREVIEW_ITEMS = {Items.DIAMOND_HOE, Items.REDSTONE_TORCH, Items.ENDER_EYE};
	private static int previewIndex = 0;

	/** Vorschau-Knopf in den Einstellungen: spielt Variante style mit einem Beispiel-Drop ab (Sound, falls an). */
	public static void preview(int style) {
		int i = previewIndex++ % PREVIEW.length;
		ItemStack stack = new ItemStack(PREVIEW_ITEMS[i]);
		double price = SkyblockItems.getPrice(PREVIEW[i][0], SlayerProfitTracker.priceSource());
		String value = price > 0 ? Format.fixedShort(price) + " Coins" : "";
		if (SlayerConfig.active(SlayerOptions.RARE_DROP_SOUND)) playSound();
		DropAnimation.play(style, stack, "CRAZY RARE DROP", PREVIEW[i][1], value, rarityColor(PREVIEW[i][2]));
	}

	/** Jeden Tick: Item im Inventar suchen und die Animation abspielen; nach 2 s mit Ersatz-Symbol. */
	public static void tick(Minecraft mc) {
		if (pendingId == null || mc.player == null) return;
		ItemStack stack = null;
		// Pets: Seltenheit hinter dem ";" kann abweichen, daher nur den Namen vergleichen
		String base = pendingId.contains(";") && PETS.containsValue(pendingId) ? pendingId.substring(0, pendingId.indexOf(';') + 1) : null;
		for (ItemStack s : mc.player.getInventory().getNonEquipmentItems()) {
			String id = SkyblockItems.internalName(s);
			if (id == null) continue;
			if (base != null ? id.startsWith(base) : pendingId.equals(id)) {
				stack = s.copyWithCount(1);
				break;
			}
		}
		if (stack == null && ++pendingTicks < 40) return;
		int color = stack != null ? rarityColor(stack) : 0xFFAA00;
		if (stack == null) {
			// Item ging in die Sacks oder ist nicht im Inventar: Ersatz-Symbol
			stack = new ItemStack(Items.NETHER_STAR);
		}
		SlayerQuestApi.debug("Drop Animation: " + pendingName + (pendingTicks >= 40 ? " (Ersatzsymbol)" : ""));
		DropAnimation.play(SlayerConfig.choice(SlayerOptions.RARE_DROP_STYLE), stack, pendingKind, pendingName, pendingValue, color);
		pendingId = null;
		pendingName = null;
	}

	/** Farbe der Seltenheit aus der letzten Beschreibungszeile ("LEGENDARY SWORD", "a EPIC a" nach Recombobulator). */
	private static int rarityColor(ItemStack stack) {
		java.util.List<String> lore = io.github.virtualplaygroundv1.hypixelslayer.client.slayer.RngMeter.loreLines(stack);
		for (int i = lore.size() - 1; i >= 0; i--) {
			String line = lore.get(i).trim().toUpperCase(java.util.Locale.ROOT);
			if (line.isEmpty()) continue;
			return rarityColor(line);
		}
		return 0xFFAA00;
	}

	/** Hypixel-Farben der Seltenheiten (Epic und Rare etwas heller, damit sie auf dunklem Grund lesbar sind). */
	private static int rarityColor(String line) {
		if (line.contains("DIVINE")) return 0x55FFFF;
		if (line.contains("MYTHIC")) return 0xFF55FF;
		if (line.contains("LEGENDARY")) return 0xFFAA00;
		if (line.contains("EPIC")) return 0xC75CFF;
		if (line.contains("UNCOMMON")) return 0x55FF55;
		if (line.contains("SPECIAL")) return 0xFF5555;
		if (line.contains("RARE")) return 0x6F86FF;
		if (line.contains("COMMON")) return 0xFFFFFF;
		return 0xFFAA00;
	}
}
