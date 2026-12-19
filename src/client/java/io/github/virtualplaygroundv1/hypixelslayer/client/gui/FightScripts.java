package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Drehbücher der Kampfvorschau: Ablauf pro Boss und Stufe, Zeiten verkürzt, Reihenfolge wie im echten Kampf.
 * Wird vom Kino Bildschirm (FightPreviewScreen) und von der Vorschau in der Welt (FightPreviewWorld) gemeinsam genutzt.
 */
final class FightScripts {
	private FightScripts() {}

	/** Art eines Abschnitts, bestimmt die Effekte. */
	enum Kind { SPAWN, SHIELD, DAMAGE, LASER, BEACON, HEADS, FINISH, TNT, TNT_DOUBLE, THERMO, BATS, EGGS, BROOD, CHIEF, RUSH, INVIS, FINAL, ATTUNE, DEMONS, PILLAR, PITS }

	/** Ein Abschnitt des Drehbuchs. hpMax = 0: Leben des Bosses aus dem Kampf. */
	record Seg(Kind kind, float dur, int guidePhase, String phaseKind, String textKey, float hpFrom, float hpTo, int hits, float hpMax) {
		Seg(Kind kind, float dur, int guidePhase, String phaseKind, String textKey, float hpFrom, float hpTo, int hits) {
			this(kind, dur, guidePhase, phaseKind, textKey, hpFrom, hpTo, hits, 0f);
		}

		/** Name und Text aus den Sprachdateien (textKey + ".name" / ".text"). */
		String name() { return Lang.t(textKey + ".name"); }
		String text() { return Lang.t(textKey + ".text"); }
	}

	/** Markierung auf der Lebensleiste (Mio. Leben). */
	record Mark(float hp, int color) {}

	/** Ein ganzer Kampf. */
	record Fight(String type, int tier, String label, String bossName, String entity, float maxHp, float guiScale,
				 boolean deathAura, List<Mark> marks, List<Seg> segs) {
		float total() {
			float t = 0;
			for (Seg s : segs) t += s.dur();
			return t;
		}

		/** Index des Abschnitts zur Zeit t. */
		int indexAt(float t) {
			float start = 0;
			for (int i = 0; i < segs.size(); i++) {
				if (t < start + segs.get(i).dur() || i == segs.size() - 1) return i;
				start += segs.get(i).dur();
			}
			return segs.size() - 1;
		}

		/** Startzeit des Abschnitts i. */
		float startOf(int i) {
			float start = 0;
			for (int k = 0; k < i; k++) start += segs.get(k).dur();
			return start;
		}
	}

	static final int GOLD = 0xFFFFB547, LASER = 0xFFE040FB, RED = 0xFFFF4D5E;

	// ------------------------------------------------------------------ Voidgloom Seraph IV

	static final Fight VOID_T4 = new Fight("Voidgloom Seraph", 4, "Voidgloom T4", "Voidgloom Seraph IV", "enderman", 210, 1f, true,
			List.of(new Mark(175, LASER), new Mark(140, GOLD), new Mark(105, LASER), new Mark(70, GOLD), new Mark(35, LASER)),
			List.of(
					new Seg(Kind.SPAWN, 2.5f, 0, "damage", "hypixelslayer.preview.void_t4.0", 210, 210, 0),
					new Seg(Kind.SHIELD, 6f, 0, "shield", "hypixelslayer.preview.void_t4.1", 210, 210, 100),
					new Seg(Kind.DAMAGE, 4f, 0, "damage", "hypixelslayer.preview.void_t4.2", 210, 175, 0),
					new Seg(Kind.LASER, 9f, 1, "immune", "hypixelslayer.preview.void_t4.3", 175, 175, 0),
					new Seg(Kind.DAMAGE, 3.5f, 2, "damage", "hypixelslayer.preview.void_t4.4", 175, 140, 0),
					new Seg(Kind.SHIELD, 5f, 2, "shield", "hypixelslayer.preview.void_t4.5", 140, 140, 100),
					new Seg(Kind.BEACON, 7f, 2, "danger", "hypixelslayer.preview.void_t4.6", 140, 105, 0),
					new Seg(Kind.LASER, 8f, 3, "immune", "hypixelslayer.preview.void_t4.7", 105, 105, 0),
					new Seg(Kind.DAMAGE, 3.5f, 4, "damage", "hypixelslayer.preview.void_t4.8", 105, 70, 0),
					new Seg(Kind.SHIELD, 5f, 4, "shield", "hypixelslayer.preview.void_t4.9", 70, 70, 100),
					new Seg(Kind.HEADS, 7f, 4, "danger", "hypixelslayer.preview.void_t4.10", 70, 35, 0),
					new Seg(Kind.LASER, 8f, 5, "immune", "hypixelslayer.preview.void_t4.11", 35, 35, 0),
					new Seg(Kind.FINISH, 6f, 6, "damage", "hypixelslayer.preview.void_t4.12", 35, 0, 0)));

	// ------------------------------------------------------------------ Revenant Horror V (Atoned Horror)

	static final Fight REV_T5 = new Fight("Revenant Horror", 5, "Revenant T5", "Atoned Horror", "zombie", 10, 1f, false,
			List.of(new Mark(3.33f, RED)),
			List.of(
					new Seg(Kind.SPAWN, 2.5f, 0, "damage", "hypixelslayer.preview.rev_t5.0", 10, 10, 0),
					new Seg(Kind.TNT, 11f, 0, "damage", "hypixelslayer.preview.rev_t5.1", 10, 7, 0),
					new Seg(Kind.THERMO, 8f, 1, "immune", "hypixelslayer.preview.rev_t5.2", 7, 7, 0),
					new Seg(Kind.TNT, 8f, 0, "damage", "hypixelslayer.preview.rev_t5.3", 7, 3.33f, 0),
					new Seg(Kind.TNT_DOUBLE, 8f, 2, "danger", "hypixelslayer.preview.rev_t5.4", 3.33f, 0.8f, 0),
					new Seg(Kind.FINISH, 4.5f, 2, "damage", "hypixelslayer.preview.rev_t5.5", 0.8f, 0, 0)));

	// ------------------------------------------------------------------ Tarantula Broodfather V

	static final Fight TARA_T5 = new Fight("Tarantula Broodfather", 5, "Tarantula T5", "Tarantula Broodfather V", "cave_spider", 10, 1.15f, false,
			List.of(new Mark(6.67f, GOLD), new Mark(3.33f, GOLD)),
			List.of(
					new Seg(Kind.SPAWN, 2.5f, 0, "damage", "hypixelslayer.preview.tara_t5.0", 10, 10, 0),
					new Seg(Kind.BATS, 8f, 0, "damage", "hypixelslayer.preview.tara_t5.1", 10, 6.67f, 0),
					new Seg(Kind.EGGS, 8f, 1, "shield", "hypixelslayer.preview.tara_t5.2", 6.67f, 6.67f, 4),
					new Seg(Kind.BATS, 6f, 2, "damage", "hypixelslayer.preview.tara_t5.3", 6.67f, 3.33f, 0),
					new Seg(Kind.EGGS, 7f, 3, "shield", "hypixelslayer.preview.tara_t5.4", 3.33f, 3.33f, 4),
					new Seg(Kind.DAMAGE, 4f, 3, "damage", "hypixelslayer.preview.tara_t5.5", 3.33f, 0, 0),
					new Seg(Kind.BROOD, 11f, 4, "danger", "hypixelslayer.preview.tara_t5.6", 20, 0, 0, 20)));

	// ------------------------------------------------------------------ Sven Packmaster V (Packmaster Soul + 4 Alpha Chiefs)

	/** Alpha Chiefs: Name, Fell (Wolf Textur), Farbe für Texte. */
	static final String[] CHIEF_NAME = {"Warrior", "Ranger", "Explosive", "Howling"};
	static final String[] CHIEF_TEX = {"wolf_striped_angry", "wolf_chestnut_angry", "wolf_black_angry", "wolf_rusty_angry"};
	static final int[] CHIEF_COLOR = {0xFFE0C08A, 0xFFB07A48, 0xFFB0B0B0, 0xFFFF9A3C};
	static final String BOSS_WOLF_TEX = "wolf_snowy_angry";

	static final Fight SVEN_T5 = new Fight("Sven Packmaster", 5, "Sven T5", "Packmaster Soul", "wolf", 60, 1.3f, false,
			List.of(new Mark(40, GOLD), new Mark(20, RED)),
			List.of(
					new Seg(Kind.SPAWN, 2.5f, 0, "damage", "hypixelslayer.preview.sven_t5.0", 60, 60, 0),
					new Seg(Kind.CHIEF, 9f, 0, "shield", "hypixelslayer.preview.sven_t5.1", 60, 60, 0),
					new Seg(Kind.RUSH, 6f, 1, "damage", "hypixelslayer.preview.sven_t5.2", 60, 50, 0),
					new Seg(Kind.CHIEF, 7f, 0, "shield", "hypixelslayer.preview.sven_t5.3", 50, 50, 1),
					new Seg(Kind.DAMAGE, 4f, 1, "damage", "hypixelslayer.preview.sven_t5.4", 50, 40, 0),
					new Seg(Kind.INVIS, 12f, 2, "shield", "hypixelslayer.preview.sven_t5.5", 40, 40, 2),
					new Seg(Kind.DAMAGE, 4f, 2, "damage", "hypixelslayer.preview.sven_t5.6", 40, 20, 0),
					new Seg(Kind.FINAL, 10f, 3, "danger", "hypixelslayer.preview.sven_t5.7", 20, 0, 0)));

	// ------------------------------------------------------------------ Inferno Demonlord IV

	/** Attunements in der Reihenfolge des Bosses, mit Farben wie in der Bosshilfe. */
	static final String[] ATT = {"ASHEN", "SPIRIT", "AURIC", "CRYSTAL"};
	static final int[] ATT_COLOR = {0xFF9AA4B2, 0xFFFFFFFF, 0xFFFFD84D, 0xFF5EEAD4};
	/** Dämonen: Name, Mob, Attunement (Index in ATT). */
	static final String[] DEMON_NAME = {"Quazii", "Typhoeus"};
	static final String[] DEMON_MOB = {"wither_skeleton", "zombified_piglin"};
	static final int[] DEMON_ATT = {1, 0};
	/** Feuersäule wie im Spiel (aus dem Video gemessen): 4 Blöcke Terrakotta, von unten nach oben braun, rot, orange, gelb. */
	static final net.minecraft.world.item.Item[] PILLAR_BLOCKS = java.util.stream.Stream.of("brown_terracotta", "red_terracotta", "orange_terracotta", "yellow_terracotta")
			.map(id -> BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id))).toArray(net.minecraft.world.item.Item[]::new);

	static final Fight INFERNO_T4 = new Fight("Inferno Demonlord", 4, "Inferno T4", "Inferno Demonlord IV", "blaze", 150, 1.15f, false,
			List.of(new Mark(100, GOLD), new Mark(50, GOLD)),
			List.of(
					new Seg(Kind.SPAWN, 2.5f, 0, "damage", "hypixelslayer.preview.inferno_t4.0", 150, 150, 0),
					new Seg(Kind.ATTUNE, 12f, 0, "damage", "hypixelslayer.preview.inferno_t4.1", 150, 100, 8),
					new Seg(Kind.DEMONS, 13f, 1, "shield", "hypixelslayer.preview.inferno_t4.2", 100, 100, 0),
					new Seg(Kind.PILLAR, 10f, 2, "danger", "hypixelslayer.preview.inferno_t4.3", 100, 50, 8),
					new Seg(Kind.DEMONS, 11f, 3, "shield", "hypixelslayer.preview.inferno_t4.4", 50, 50, 1),
					new Seg(Kind.PITS, 12f, 4, "danger", "hypixelslayer.preview.inferno_t4.5", 50, 0, 0)));

	/** Inferno: so viele Treffer pro Sekunde am Boss (8 Treffer in 3 s). */
	static final float BOSS_HITS_PER_S = 8f / 3f;

	/** Inferno: Sekunden, in denen der Spieler im Abschnitt s bis zum Anteil u auf den Boss schlägt. */
	private static float hitTime(Seg s, float u) {
		return switch (s.kind()) {
			case ATTUNE -> u * s.dur();
			// Feuersäule: am Anfang (Wurf) und nach dem Zerschlagen am Boss
			case PILLAR -> (Math.min(u, 0.15f) + Math.max(0f, u - 0.72f)) * s.dur();
			case PITS -> Math.min(u, 0.85f) * s.dur();
			default -> 0f;
		};
	}

	/**
	 * Inferno: Attunement des Bosses zur Zeit t als {Index in ATT, restliche Treffer}, oder null (kein Inferno, Boss gerade
	 * nicht angreifbar). Läuft über den ganzen Kampf weiter: nach Crystal wieder Ashen, Spirit, Auric, Crystal.
	 */
	static int[] bossAttunement(Fight f, float t) {
		if (!f.type().startsWith("Inferno")) return null;
		float hitSeconds = 0, start = 0;
		Seg current = null;
		float cu = 0;
		for (Seg s : f.segs()) {
			if (t < start + s.dur()) {
				current = s;
				cu = Math.max(0f, (t - start) / s.dur());
				hitSeconds += hitTime(s, cu);
				break;
			}
			hitSeconds += hitTime(s, 1f);
			start += s.dur();
		}
		boolean hitting = current != null && switch (current.kind()) {
			case ATTUNE -> true;
			case PILLAR -> cu < 0.15f || cu >= 0.72f;
			case PITS -> cu < 0.85f;
			default -> false;
		};
		if (!hitting) return null;
		int hits = (int) (hitSeconds * BOSS_HITS_PER_S);
		return new int[] {(hits / 8) % 4, 8 - hits % 8};
	}

	/** Inferno: welcher Dämon gerade dran ist (0 = erster, 1 = zweiter, -1 = keiner) zum Anteil u im Dämonen Abschnitt. */
	static int demonSlot(float u) {
		if (u < 0.12f || u >= 0.9f) return -1;
		return u < 0.5f ? 0 : 1;
	}

	/**
	 * Welcher Dämon in diesem Platz kommt (0 Quazii, 1 Typhoeus). Erste Teilung: erst Quazii (Spirit), dann Typhoeus (Ashen).
	 * Zweite Teilung andersherum: erst Typhoeus, dann Quazii (vom Spieler bestätigt 2026-12-19).
	 */
	static int demonOf(Seg s, int slot) {
		return s.hits() == 1 ? 1 - slot : slot;
	}

	static float slotStart(int slot) {
		return slot == 0 ? 0.12f : 0.5f;
	}

	static float slotDieAt(int slot) {
		return slot == 0 ? 0.44f : 0.84f;
	}

	/** Inferno: Todesanimation (0 bis 20) des Dämons im Platz slot zum Anteil u, -1 = lebt. */
	static float demonDeath(float u, int slot) {
		float dieAt = slotDieAt(slot);
		return u >= dieAt ? Math.min(20f, (u - dieAt) / 0.06f * 20f) : -1f;
	}

	/** Inferno: restliche Treffer (8 bis 1) am Dämon im Platz slot. */
	static int demonHits(float u, int slot) {
		float k = (u - slotStart(slot)) / (slotDieAt(slot) - slotStart(slot));
		return Math.max(1, 8 - (int) (Math.max(0f, k) * 8));
	}

	/** Todesanimation (0 bis 20) des Chiefs i zur Zeit t, -1 = lebt noch. */
	static float chiefDeath(Fight f, float t, int i) {
		float start = 0;
		for (Seg s : f.segs()) {
			if ((s.kind() == Kind.CHIEF || s.kind() == Kind.INVIS) && s.hits() == i) {
				float dieAt = start + s.dur() * (s.kind() == Kind.CHIEF ? 0.75f : 0.8f);
				return t >= dieAt ? Math.min(20f, (t - dieAt) * 40f) : -1f;
			}
			start += s.dur();
		}
		return -1f;
	}

	/** Zeitpunkt, zu dem sich der Explosive teleportiert (absolut), -1 = nie. */
	static float teleportAt(Fight f) {
		float start = 0;
		for (Seg s : f.segs()) {
			if (s.kind() == Kind.INVIS) return start + s.dur() * 0.42f;
			start += s.dur();
		}
		return -1f;
	}

	static Identifier wolfTexture(String name) {
		return Identifier.withDefaultNamespace("textures/entity/wolf/" + name + ".png");
	}

	static final List<Fight> ALL = List.of(VOID_T4, REV_T5, TARA_T5, SVEN_T5, INFERNO_T4);

	static Fight find(String type, int tier) {
		for (Fight f : ALL) if (f.type().equals(type) && f.tier() == tier) return f;
		return null;
	}

	// ------------------------------------------------------------------ Aussehen wie bei Hypixel
	// Gemessen im Spiel am 2026-12-19 (Debug Log "Aussehen:"): Kopf Texturen, Ausrüstung, Glanz, Lederfarben und Größen.

	private static final String REV_HEAD = "ewogICJ0aW1lc3RhbXAiIDogMTYwODU2NTQ2MzMyMywKICAicHJvZmlsZUlkIiA6ICJmNzg4YzU5ZGY2MzU0M2MxOGMzY2M5YjczMzM4NGZlNSIsCiAgInByb2ZpbGVOYW1lIiA6ICJCd2VlZjY5IiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzJiMGFhZDJmNGYwNmQyZTBjYTgzYzU0NjI0NjAwNjVmYzRhMGQzMDkzYWI2N2M1NjRhNWFlNWQ4OWRiZjAyYjQiCiAgICB9CiAgfQp9";
	private static final String QUAZII_HEAD = "ewogICJ0aW1lc3RhbXAiIDogMTU4ODE3NzgxODc4MywKICAicHJvZmlsZUlkIiA6ICIzMDQzZjNkOTliMGY0MDI2OTQwNzcyZDNkZDE2MjRiYiIsCiAgInByb2ZpbGVOYW1lIiA6ICJERU1PTjMxOCIsCiAgInNpZ25hdHVyZVJlcXVpcmVkIiA6IHRydWUsCiAgInRleHR1cmVzIiA6IHsKICAgICJTS0lOIiA6IHsKICAgICAgInVybCIgOiAiaHR0cDovL3RleHR1cmVzLm1pbmVjcmFmdC5uZXQvdGV4dHVyZS8xNmNhMTQ1YmE0MzViMzc1Zjc2M2ZmNTNiNGNlMDRiMmEwYzg3M2U4ZmY1NDdlOGIxNGIzOTJmZGU2ZmJmZDk0IgogICAgfQogIH0KfQ==";
	private static final String TYPHOEUS_HEAD = "ewogICJ0aW1lc3RhbXAiIDogMTYzMzk2MDM1MDkxNywKICAicHJvZmlsZUlkIiA6ICIzYTNmNzhkZmExZjQ0OTllYjE5NjlmYzlkOTEwZGYwYyIsCiAgInByb2ZpbGVOYW1lIiA6ICJOb19jcmVyYXIiLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZTJmMjk5NDVhYTUzY2Q5NWEwOTc4YTYyZWYxYThjMTk3ODgwMzM5NWE4YWQ1YzA5MjFkOWNiZTVlMTk2YmI4YiIKICAgIH0KICB9Cn0=";

	/** Tarantula Eiersack: Kopf auf unsichtbaren Rüstungsständern (gemessen 2026-12-19, 3 Ständer pro Ei). */
	private static final String EGG_HEAD = "eyJ0aW1lc3RhbXAiOjE1ODMxMjMyODkwNTMsInByb2ZpbGVJZCI6IjkxZjA0ZmU5MGYzNjQzYjU4ZjIwZTMzNzVmODZkMzllIiwicHJvZmlsZU5hbWUiOiJTdG9ybVN0b3JteSIsInNpZ25hdHVyZVJlcXVpcmVkIjp0cnVlLCJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNGNlYjBlZDhmYzIyNzJiM2QzZDgyMDY3NmQ1MmEzOGU3YjJlOGRhOGM2ODdhMjMzZTBkYWJhYTE2YzBlOTZkZiJ9fX0=";
	private static ItemStack eggSac;

	static ItemStack eggSac() {
		if (eggSac == null) eggSac = head(EGG_HEAD, "Egg Sac");
		return eggSac.copy();
	}

	/** Spielerkopf mit einer Textur (Minecraft lädt sie von textures.minecraft.net). */
	static ItemStack head(String texture, String name) {
		ItemStack s = new ItemStack(Items.PLAYER_HEAD);
		com.mojang.authlib.properties.PropertyMap props = new com.mojang.authlib.properties.PropertyMap(
				com.google.common.collect.ImmutableMultimap.of("textures", new com.mojang.authlib.properties.Property("textures", texture)));
		s.set(net.minecraft.core.component.DataComponents.PROFILE, net.minecraft.world.item.component.ResolvableProfile.createResolved(
				new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(texture.getBytes(java.nio.charset.StandardCharsets.UTF_8)), name, props)));
		return s;
	}

	/** Item mit Verzauberungsglanz und optional Lederfarbe (rgb, -1 = keine). */
	private static ItemStack item(net.minecraft.world.item.Item it, boolean glint, int rgb) {
		ItemStack s = new ItemStack(it);
		if (glint) s.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		if (rgb >= 0) s.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(rgb));
		return s;
	}

	private static void scale(LivingEntity l, double s) {
		var a = l.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
		if (a != null) a.setBaseValue(s);
	}

	/** Mob über die Registry erzeugen (gleich in 26.2 und 26.3), mit Aussehen und Größe wie bei Hypixel. */
	static Entity create(String id, Level level, int entityId) {
		if (level == null) return null;
		// "tank_zombie": Voidgloom Hit Schild Helfer (Reaper Scythe), ein normaler Zombie ohne die Rev Ausrüstung
		EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(id.equals("tank_zombie") ? "zombie" : id));
		Entity e = type.create(level, EntitySpawnReason.LOAD);
		if (e == null) return null;
		e.setId(entityId);
		e.setNoGravity(true);
		if (!(e instanceof LivingEntity l)) return e;
		switch (id) {
			// Atoned Horror (Rev T5): 1,25×, eigener Kopf, Diamant Brust, weißes Leder, Eisenschwert, alles glänzt
			case "zombie" -> {
				scale(l, 1.25);
				l.setItemSlot(EquipmentSlot.HEAD, head(REV_HEAD, "Atoned Horror"));
				l.setItemSlot(EquipmentSlot.CHEST, item(Items.DIAMOND_CHESTPLATE, true, -1));
				l.setItemSlot(EquipmentSlot.LEGS, item(Items.LEATHER_LEGGINGS, true, 0xFFFFFF));
				l.setItemSlot(EquipmentSlot.FEET, item(Items.LEATHER_BOOTS, true, 0xFFFFFF));
				l.setItemSlot(EquipmentSlot.MAINHAND, item(Items.IRON_SWORD, true, -1));
			}
			// Quazii: 1,25×, eigener Kopf, Kettenhemd, Diamantstiefel, Diamantaxt (glänzt)
			case "wither_skeleton" -> {
				scale(l, 1.25);
				l.setItemSlot(EquipmentSlot.HEAD, head(QUAZII_HEAD, "Quazii"));
				l.setItemSlot(EquipmentSlot.CHEST, item(Items.CHAINMAIL_CHESTPLATE, false, -1));
				l.setItemSlot(EquipmentSlot.FEET, item(Items.DIAMOND_BOOTS, false, -1));
				l.setItemSlot(EquipmentSlot.MAINHAND, item(Items.DIAMOND_AXE, true, -1));
			}
			// Typhoeus: 1,25×, eigener Kopf, Kettenhemd, dunkelrote Lederhose, Eisenstiefel, Lohenrute (glänzt)
			case "zombified_piglin" -> {
				scale(l, 1.25);
				l.setItemSlot(EquipmentSlot.HEAD, head(TYPHOEUS_HEAD, "Typhoeus"));
				l.setItemSlot(EquipmentSlot.CHEST, item(Items.CHAINMAIL_CHESTPLATE, false, -1));
				l.setItemSlot(EquipmentSlot.LEGS, item(Items.LEATHER_LEGGINGS, false, 0x600800));
				l.setItemSlot(EquipmentSlot.FEET, item(Items.IRON_BOOTS, false, -1));
				l.setItemSlot(EquipmentSlot.MAINHAND, item(Items.BLAZE_ROD, true, -1));
			}
			// Inferno Demonlord und Tarantula Spinnen: 1,5×
			case "blaze", "spider", "cave_spider" -> scale(l, 1.5);
			default -> {}
		}
		return e;
	}
}
