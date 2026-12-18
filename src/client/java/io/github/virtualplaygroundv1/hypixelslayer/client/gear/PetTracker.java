package io.github.virtualplaygroundv1.hypixelslayer.client.gear;

import io.github.virtualplaygroundv1.hypixelslayer.HypixelSlayer;
import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions;
import io.github.virtualplaygroundv1.hypixelslayer.client.hud.AlertHud;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.SlayerQuestApi;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.Sidebar;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerTracker;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pet-Prüfung des Gear-Helfers. Pro Slayer gibt es zwei Pet-Slots: das Quest-Pet (Pet-Regel "beim Quest Start", z. B. Ghoul)
 * und das Boss-Pet (Pet-Regel "beim Boss Spawn", z. B. Golden Dragon). Kurz nach Quest-Start bzw. Boss-Spawn wird geprüft,
 * ob das richtige Pet draußen ist. Hypixel meldet eine Pet-Regel im Chat: "Autopet equipped your [Lvl 100] Ghoul! VIEW RULE".
 */
public final class PetTracker {
	private PetTracker() {}

	private static final Pattern AUTOPET = Pattern.compile("Autopet equipped your \\[Lvl (\\d+)] (.+?)! VIEW RULE");
	private static final Pattern SUMMON = Pattern.compile("^You summoned your (.+?)!$");
	private static final Pattern DESPAWN = Pattern.compile("^You despawned your (.+?)!$");
	private static final Pattern TAB = Pattern.compile("\\[Lvl (\\d+)] (.+)");
	private static final Pattern MENU_PET = Pattern.compile("^\\[Lvl (\\d+)] (.+)$");

	/** Wie lange nach dem Ereignis geprüft wird (die Pet-Regel braucht einen Moment). */
	private static final long CHECK_DELAY = 3_000;

	/** Pet laut Chat (Pet-Regel, Beschwören), null = unbekannt oder keins. */
	private static String chatPet = null;
	private static int chatLevel = -1;
	/** true = per Chat weggepackt (kein Pet draußen). */
	private static boolean chatNone = false;
	private static long chatAt = 0;

	private static String autopetPet = null;
	private static long autopetAt = 0;

	private static long questChecked = 0;
	private static long bossChecked = 0;
	private static long usedAutopet = 0;

	// ------------------------------------------------------------------ Aktives Pet

	public static void onChat(Component message, boolean overlay) {
		if (overlay) return;
		String text = Sidebar.clean(message.getString()).trim();
		Matcher m = AUTOPET.matcher(text);
		if (m.find()) {
			String name = m.group(2).trim();
			setChatPet(name, Integer.parseInt(m.group(1)));
			autopetPet = name;
			autopetAt = System.currentTimeMillis();
			debug("Pet Regel: " + name);
			return;
		}
		m = SUMMON.matcher(text);
		if (m.find()) {
			setChatPet(m.group(1).trim(), -1);
			return;
		}
		m = DESPAWN.matcher(text);
		if (m.find()) {
			chatPet = null;
			chatNone = true;
			chatAt = System.currentTimeMillis();
		}
	}

	private static void setChatPet(String name, int level) {
		chatPet = name;
		chatLevel = level;
		chatNone = false;
		chatAt = System.currentTimeMillis();
	}

	/** Pet aus der Tab-Liste ("[Lvl 200] Golden Dragon"), {name, level} oder null. */
	private static String[] tabPet() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getConnection() == null) return null;
		for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
			Component c = info.getTabListDisplayName();
			if (c == null) continue;
			Matcher m = TAB.matcher(Sidebar.clean(c.getString()).trim());
			if (m.find()) return new String[] {m.group(2).trim(), m.group(1)};
		}
		return null;
	}

	/** Name des Pets, das gerade draußen ist, oder null (unbekannt/keins). Chat geht vor, weil die Tab-Liste nachhinkt. */
	public static String current() {
		if (chatAt > 0 && System.currentTimeMillis() - chatAt < 5_000) return chatNone ? null : chatPet;
		String[] tab = tabPet();
		if (tab != null) return tab[0];
		return chatNone ? null : chatPet;
	}

	/** Anzeige "Golden Dragon Lvl 200" für die Profil-Seite, oder null. */
	public static String currentLabel() {
		String[] tab = tabPet();
		if (tab != null && (chatAt == 0 || System.currentTimeMillis() - chatAt >= 5_000 || same(tab[0], chatPet))) {
			return tab[0] + " Lvl " + tab[1];
		}
		if (chatNone || chatPet == null) return tab != null ? tab[0] + " Lvl " + tab[1] : null;
		return chatPet + (chatLevel > 0 ? " Lvl " + chatLevel : "");
	}

	/** Pet-Namen vergleichen, ohne Farbe, Skin-Stern und Groß-/Kleinschreibung. */
	public static boolean same(String a, String b) {
		if (a == null || b == null) return false;
		return norm(a).equals(norm(b));
	}

	private static String norm(String s) {
		return s.replaceAll("[^A-Za-z0-9' ]", "").trim().replaceAll(" +", " ").toLowerCase(Locale.ROOT);
	}

	// ------------------------------------------------------------------ Pet-Menü mitlesen

	/** Menü "(1/3) Pets" oder "Choose Pet" (Pet-Regel bearbeiten): eigene Pets mit Symbol merken. */
	public static void onContainer(AbstractContainerScreen<?> screen) {
		String title = Sidebar.clean(screen.getTitle().getString());
		if (!title.endsWith("Pets") && !title.endsWith("Choose Pet")) return;
		Minecraft mc = Minecraft.getInstance();
		for (Slot slot : screen.getMenu().slots) {
			if (mc.player != null && slot.container == mc.player.getInventory()) continue;
			ItemStack st = slot.getItem();
			if (st.isEmpty()) continue;
			Matcher m = MENU_PET.matcher(Sidebar.clean(st.getHoverName().getString()).trim());
			if (!m.find()) continue;
			GearList.rememberPet(m.group(2).trim(), st);
		}
	}

	// ------------------------------------------------------------------ Prüfung bei Quest-Start und Boss-Spawn

	public static void tick() {
		long now = System.currentTimeMillis();
		long quest = SlayerQuestApi.questStartTime;
		long boss = SlayerTracker.bossSpawnAt;
		if (quest != 0 && quest != questChecked && now - quest >= CHECK_DELAY) {
			questChecked = quest;
			// Nach einem Cocoon startet die Quest direkt mit dem Boss: dann zählt nur die Boss-Regel
			if (now - quest < 20_000 && !(boss >= quest - 1_000)) check(false, quest);
		}
		if (boss != 0 && boss != bossChecked && now - boss >= CHECK_DELAY) {
			bossChecked = boss;
			if (now - boss < 20_000) check(true, boss);
		}
	}

	private static void check(boolean bossPhase, long eventAt) {
		if (!SlayerConfig.get(SlayerOptions.GEAR_PET_WARN)) return;
		String type = GearList.currentType();
		if (type == null || !GearList.PET_TYPES.contains(type)) return;
		GearList.PetSlots slots = GearList.pets(type);
		String expected = bossPhase ? slots.boss : slots.quest;
		if (expected == null || expected.isEmpty()) return;
		// Pet-Regel kam kurz vor oder nach dem Ereignis (und wurde nicht schon für die andere Phase gezählt)
		boolean ruleFired = autopetAt >= eventAt - 6_000 && autopetAt != usedAutopet;
		if (ruleFired) usedAutopet = autopetAt;
		String active = ruleFired ? autopetPet : current();
		debug((bossPhase ? "Boss" : "Quest") + "-Pet: erwartet " + expected + ", aktiv " + active + (ruleFired ? " (Pet Regel)" : ""));
		if (same(active, expected)) return;
		if (active == null && !ruleFired && tabPet() == null && chatAt == 0) return; // Pet nicht bekannt: lieber nichts melden
		String phase = bossPhase ? Lang.t("Boss Spawn", "boss spawn") : Lang.t("Quest Start", "quest start");
		String sub = Lang.t("Kein \"" + expected + "\" aktiv", "No \"" + expected + "\" active");
		String chat = ruleFired
				? Lang.t("Falsches Pet in Pet Regel (" + phase + "): kein \"" + expected + "\" aktiv, ausgerüstet wurde " + active + ".",
						"Wrong pet in pet rule (" + phase + "): no \"" + expected + "\" active, it equipped " + active + ".")
				: Lang.t("Falsches Pet beim " + phase + ": kein \"" + expected + "\" aktiv"
								+ (active != null ? " (draußen: " + active + ")" : "") + ". Prüfe deine Pet Regel.",
						"Wrong pet at " + phase + ": no \"" + expected + "\" active" + (active != null ? " (out: " + active + ")" : "")
								+ ". Check your pet rule.");
		if (SlayerConfig.active(SlayerOptions.GEAR_PET_WARN_POPUP)) {
			AlertHud.showImportant(Lang.t("FALSCHES PET!", "WRONG PET!"), sub,
					SlayerOptions.alertColor(SlayerOptions.GEAR_PET_WARN_COLOR, AlertHud.COLOR_SPAWN_SOON));
		}
		SlayerTracker.chat(Component.literal(chat).withStyle(ChatFormatting.RED));
	}

	private static void debug(String message) {
		if (SlayerConfig.get(SlayerOptions.DEBUG)) HypixelSlayer.LOGGER.info("[Pet] {}", message);
	}
}
