package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightScripts.Fight;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightScripts.Kind;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightScripts.Seg;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumMap;
import java.util.Map;

/**
 * Waffen des Spieler Darstellers in der Kampfvorschau, mit dem Aussehen wie bei Hypixel (gemessen 2026-12-19, Debug "[Waffe]"):
 * Grund Item, Hypixel Modell (item_model) und Glanz. Gibt es das Hypixel Modell im Spiel nicht (z. B. ohne Hypixels Paket),
 * bleibt das Grund Item. Welche Waffe wann: vom Spieler festgelegt (siehe Memory fight-preview-weapons-plan).
 */
final class FightWeapons {
	private FightWeapons() {}

	enum Weapon {
		HALBERD(Items.DIAMOND_SWORD, "slayer/zombie/weapons/halberd_of_the_shredded", true),
		// Scorpion Foil und Ragnarock nicht gemessen: Grund Item aus dem NEU Repo, Modell geschätzt (fällt sonst auf das Grund Item zurück)
		SCORPION_FOIL(Items.WOODEN_SWORD, "slayer/spider/weapons/scorpion_foil", true),
		MOSQUITO(Items.BOW, "slayer/spider/weapons/mosquito_shortbow", true),
		POOCH(Items.GOLDEN_SWORD, "slayer/wolf/weapons/pooch_sword", true),
		TERMINATOR(Items.BOW, "slayer/enderman/weapons/terminator", true),
		ATOMSPLIT(Items.BLAZE_ROD, "slayer/enderman/weapons/katanas/atomsplit_katana", true),
		PYROCHAOS(Items.STONE_SWORD, "slayer/blaze/swords/pyrochaos_dagger", true),
		DEATHRIPPER(Items.IRON_SWORD, "slayer/blaze/swords/deathripper_dagger", true),
		RAGNAROCK(Items.GOLDEN_SWORD, "uncategorized/ragnarock_axe", true),
		HYPERION(Items.IRON_SWORD, "uncategorized/hyperion", true),
		FLORID(Items.GOLDEN_SWORD, "uncategorized/florid_zombie_sword", false),
		REAPER(Items.DIAMOND_HOE, "slayer/zombie/weapons/reaper_scythe", false),
		ORB(Items.PLAYER_HEAD, null, false);

		final Item base;
		final String model;
		final boolean glint;

		Weapon(Item base, String model, boolean glint) {
			this.base = base;
			this.model = model;
			this.glint = glint;
		}
	}

	private static final String ORB_HEAD = "ewogICJ0aW1lc3RhbXAiIDogMTcwODY4ODA2MjE4OCwKICAicHJvZmlsZUlkIiA6ICIzNzRhZGZlMjkyOWI0ZDBiODJmYmVjNTg2ZTI5ODk4YyIsCiAgInByb2ZpbGVOYW1lIiA6ICJfR2xvenpfIiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzIwZGU1ZTg5NzQ5NDAzNzU5MzRkMzJmNzFjOTFhZDJkNTcyOGQzOGU1MTY0N2RjYzhmMzkyMDZjMDk5YTU0YzIiCiAgICB9CiAgfQp9";

	private static final Map<Weapon, ItemStack> cache = new EnumMap<>(Weapon.class);

	static ItemStack stack(Weapon w) {
		return cache.computeIfAbsent(w, FightWeapons::build).copy();
	}

	private static ItemStack build(Weapon w) {
		if (w == Weapon.ORB) return FightScripts.head(ORB_HEAD, "Overflux Power Orb");
		ItemStack s = new ItemStack(w.base);
		if (w.glint) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		Identifier model = Identifier.fromNamespaceAndPath("hypixel_skyblock", "item/" + w.model);
		if (modelExists(model)) s.set(DataComponents.ITEM_MODEL, model);
		return s;
	}

	/** Gibt es dieses Item Modell im Spiel? (sonst würde Minecraft das lila schwarze Fehlermodell zeigen) */
	private static boolean modelExists(Identifier id) {
		var mm = Minecraft.getInstance().getModelManager();
		return mm.getItemModel(id) != mm.getItemModel(Identifier.fromNamespaceAndPath("hypixelslayer", "missing_model_probe"));
	}

	/** Neu laden, z. B. nachdem Hypixels Paket geladen wurde. */
	static void reset() {
		cache.clear();
	}

	/** Heilen mit dem Florid Zombie Sword: in diesem Abschnitt bei diesem Anteil (wenig Leben). */
	static boolean healing(Fight f, Seg seg, float u) {
		if (u < 0.3f || u > 0.42f) return false;
		return switch (seg.kind()) {
			case TNT_DOUBLE, FINAL, HEADS -> true;
			case BATS -> seg.guidePhase() == 2;
			case PITS -> false; // Inferno: dort Hyperion (Wither Impact)
			default -> false;
		};
	}

	/** Welche Waffe der Spieler zur Zeit t im Abschnitt seg (Anteil u) in der Hand hält. */
	static Weapon at(Fight f, Seg seg, float u, float t) {
		// Zu Beginn jedes Kampfes: Overflux Power Orb setzen
		if (seg.kind() == Kind.SPAWN) return Weapon.ORB;
		if (healing(f, seg, u)) return Weapon.FLORID;
		String type = f.type();
		if (type.startsWith("Revenant")) return Weapon.HALBERD;
		if (type.startsWith("Tarantula")) return seg.kind() == Kind.EGGS ? Weapon.MOSQUITO : Weapon.SCORPION_FOIL;
		if (type.startsWith("Sven")) return Weapon.POOCH;
		if (type.startsWith("Voidgloom")) {
			// Hit Schild: erst mit der Reaper Scythe die Tank Zombies rufen, dann mit dem Terminator schießen
			if (seg.kind() == Kind.SHIELD) return u < tankUntil() ? Weapon.REAPER : Weapon.TERMINATOR;
			return Weapon.ATOMSPLIT;
		}
		if (type.startsWith("Inferno")) {
			// Hyperion alle 5 s (Wither Impact) in den Feuergruben
			if (seg.kind() == Kind.PITS && t % 5f < 0.7f && u < 0.85f) return Weapon.HYPERION;
			if (seg.kind() == Kind.DEMONS) {
				if (u < 0.12f) return Weapon.RAGNAROCK;
				int slot = FightScripts.demonSlot(u);
				if (slot < 0) return Weapon.PYROCHAOS;
				return dagger(FightScripts.DEMON_ATT[FightScripts.demonOf(seg, slot)]);
			}
			int[] att = FightScripts.bossAttunement(f, t);
			return att != null ? dagger(att[0]) : Weapon.PYROCHAOS;
		}
		return Weapon.HYPERION;
	}

	/** Pyrochaos für Ashen und Auric, Deathripper für Spirit und Crystal (vom Spieler bestätigt). */
	static Weapon dagger(int att) {
		return att == 0 || att == 2 ? Weapon.PYROCHAOS : Weapon.DEATHRIPPER;
	}

	/** Voidgloom Hit Schild: bis zu diesem Anteil die Reaper Scythe (Tank Zombies rufen), danach Terminator. */
	static float tankUntil() {
		return 0.25f;
	}
}
