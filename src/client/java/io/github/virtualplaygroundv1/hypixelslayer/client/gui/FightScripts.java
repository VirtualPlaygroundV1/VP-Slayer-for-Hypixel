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
	record Seg(Kind kind, float dur, int guidePhase, String phaseKind, String nameDe, String nameEn,
			   String textDe, String textEn, float hpFrom, float hpTo, int hits, float hpMax) {
		Seg(Kind kind, float dur, int guidePhase, String phaseKind, String nameDe, String nameEn,
			String textDe, String textEn, float hpFrom, float hpTo, int hits) {
			this(kind, dur, guidePhase, phaseKind, nameDe, nameEn, textDe, textEn, hpFrom, hpTo, hits, 0f);
		}

		String name() { return Lang.t(nameDe, nameEn); }
		String text() { return Lang.t(textDe, textEn); }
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
					new Seg(Kind.SPAWN, 2.5f, 0, "damage", "Boss erscheint", "Boss spawns",
							"Der Voidgloom Seraph erscheint mit 210 Mio. Leben.", "The Voidgloom Seraph spawns with 210M health.", 210, 210, 0),
					new Seg(Kind.SHIELD, 6f, 0, "shield", "Hit Schild 1", "Hit shield 1",
							"Sofort ein Hit Schild: 100 Treffer, egal wie stark. Schnell schlagen, Terminator oder Hit Waffe in der Hand.",
							"Right away a hit shield: 100 hits, no matter how strong. Hit fast, Terminator or hit weapon in hand.", 210, 210, 100),
					new Seg(Kind.DAMAGE, 4f, 0, "damage", "Schaden", "Damage",
							"Schild weg: jetzt zählt Schaden. Bis 175 Mio. vollen Schaden machen.", "Shield is down: now damage counts. Full damage until 175M.", 210, 175, 0),
					new Seg(Kind.LASER, 9f, 1, "immune", "Laser 1", "Laser 1",
							"Bei 175 Mio. setzt er sich (in echt 8 s, hier verkürzt), dann ist er unverwundbar und schießt 12 Laser über 6 s. Über die Strahlen springen und nah bleiben.",
							"At 175M it sits down (8 s in game, shortened here), then it's invulnerable and fires 12 lasers over 6 s. Jump over the beams and stay close.", 175, 175, 0),
					new Seg(Kind.DAMAGE, 3.5f, 2, "damage", "Schaden", "Damage",
							"Nach dem Laser wieder Schaden machen, bis ⅔ Leben (140 Mio.).", "After the laser deal damage again until ⅔ health (140M).", 175, 140, 0),
					new Seg(Kind.SHIELD, 5f, 2, "shield", "Hit Schild 2", "Hit shield 2",
							"Bei ⅔ wieder 100 Treffer. Während das Schild steht, wirft er keine Beacons.", "At ⅔ again 100 hits. While the shield is up it throws no beacons.", 140, 140, 100),
					new Seg(Kind.BEACON, 7f, 2, "danger", "Beacon", "Beacon",
							"Er hält 2 s einen Beacon und wirft ihn. Sofort hinlaufen und zerstören, sonst ist er tödlich.",
							"It holds a beacon for 2 s and throws it. Run there right away and break it, otherwise it's deadly.", 140, 105, 0),
					new Seg(Kind.LASER, 8f, 3, "immune", "Laser 2", "Laser 2",
							"Bei 105 Mio. der zweite Laser. Wieder springen.", "At 105M the second laser. Jump again.", 105, 105, 0),
					new Seg(Kind.DAMAGE, 3.5f, 4, "damage", "Schaden", "Damage",
							"Schaden bis ⅓ Leben (70 Mio.).", "Damage until ⅓ health (70M).", 105, 70, 0),
					new Seg(Kind.SHIELD, 5f, 4, "shield", "Hit Schild 3", "Hit shield 3",
							"Das letzte Hit Schild bei ⅓.", "The last hit shield at ⅓.", 70, 70, 100),
					new Seg(Kind.HEADS, 7f, 4, "danger", "Köpfe", "Heads",
							"Ab ⅓ kommen alle 7 bis 8 s Köpfe. Jeden kurz ansehen und wegschlagen, nicht sammeln lassen: der Schaden verdoppelt sich mit jedem Kopf.",
							"From ⅓ heads come every 7 to 8 s. Look at each one briefly and hit it away, don't let them stack: the damage doubles with every head.", 70, 35, 0),
					new Seg(Kind.LASER, 8f, 5, "immune", "Laser 3", "Laser 3",
							"Bei 35 Mio. der letzte Laser.", "At 35M the last laser.", 35, 35, 0),
					new Seg(Kind.FINISH, 6f, 6, "damage", "Finish", "Finish",
							"Rest Leben runter. Am Ende kommt eine Todesaura, der du nicht ausweichen kannst, also vorher voll heilen.",
							"Take off the rest. At the end comes a death aura you can't dodge, so heal up fully before.", 35, 0, 0)));

	// ------------------------------------------------------------------ Revenant Horror V (Atoned Horror)

	static final Fight REV_T5 = new Fight("Revenant Horror", 5, "Revenant T5", "Atoned Horror", "zombie", 10, 1f, false,
			List.of(new Mark(3.33f, RED)),
			List.of(
					new Seg(Kind.SPAWN, 2.5f, 0, "damage", "Boss erscheint", "Boss spawns",
							"Der Atoned Horror erscheint mit 10 Mio. Leben. Nur Nahkampf: Er ist immun gegen Fähigkeitsschaden und Pfeile heilen ihn.",
							"The Atoned Horror spawns with 10M health. Melee only: it's immune to ability damage and arrows heal it.", 10, 10, 0),
					new Seg(Kind.TNT, 11f, 0, "damage", "Kampf mit TNT", "Fight with TNT",
							"Jede Sekunde ein roter Kreis unter dir, kurz danach fliegt TNT hinein. S gedrückt halten, rückwärts laufen und weiter schlagen, dann landet das TNT hinter dir. Kurz vor Ende siehst du den Fehler: Wer stehen bleibt, wird getroffen, und der Boss heilt sich um 500.000.",
							"Every second a red circle under you, shortly after TNT flies into it. Hold S, walk backwards and keep hitting, then the TNT lands behind you. Near the end you see the mistake: whoever stands still gets hit, and the boss heals 500,000.", 10, 7, 0),
					new Seg(Kind.THERMO, 8f, 1, "immune", "Thermonuclear", "Thermonuclear",
							"Etwa alle 30 s bleibt er stehen, Bedrock breitet sich aus und „Boom!“ erscheint. Nach etwa 5 s schlägt ein Blitz im Umkreis von 7 Blöcken ein, der sofort tötet. Mehr als 7 Blöcke weglaufen, danach sofort zurück.",
							"About every 30 s it stops, bedrock spreads and “Boom!” appears. After about 5 s lightning strikes within 7 blocks and kills instantly. Run more than 7 blocks away, then come straight back.", 7, 7, 0),
					new Seg(Kind.TNT, 8f, 0, "damage", "Kampf mit TNT", "Fight with TNT",
							"Wieder TNT: weiter rückwärts laufen und schlagen, bis ⅓ Leben.", "TNT again: keep walking backwards and hitting until ⅓ health.", 7, 3.33f, 0),
					new Seg(Kind.TNT_DOUBLE, 8f, 2, "danger", "Unter ⅓", "Below ⅓",
							"Ab ⅓ Leben kommt doppelt so viel TNT. Noch konsequenter in Bewegung bleiben und bei Bedarf heilen.",
							"Below ⅓ health TNT comes twice as often. Keep moving even more consistently and heal when needed.", 3.33f, 0.8f, 0),
					new Seg(Kind.FINISH, 4.5f, 2, "damage", "Finish", "Finish",
							"Rest Leben runter, dann fällt er.", "Take off the rest, then it falls.", 0.8f, 0, 0)));

	// ------------------------------------------------------------------ Tarantula Broodfather V

	static final Fight TARA_T5 = new Fight("Tarantula Broodfather", 5, "Tarantula T5", "Tarantula Broodfather V", "cave_spider", 10, 1.15f, false,
			List.of(new Mark(6.67f, GOLD), new Mark(3.33f, GOLD)),
			List.of(
					new Seg(Kind.SPAWN, 2.5f, 0, "damage", "Boss erscheint", "Boss spawns",
							"Der Broodfather erscheint mit 10 Mio. Leben. Nach dem Kill kommt noch die Conjoined Brood mit 20 Mio.",
							"The Broodfather spawns with 10M health. After the kill the Conjoined Brood follows with 20M.", 10, 10, 0),
					new Seg(Kind.BATS, 8f, 0, "damage", "Start", "Start",
							"Kampf mit Fledermäusen: Sie ziehen dir viel Leben ab und sind laut Videos die häufigste Todesursache. Schnell wegmachen (Hyperion oder Withered Bouquet of Lies). Backstab: Er springt hinter dich, deshalb Rücken an eine Wand und nicht weglaufen.",
							"Fight with bats: they drain a lot of health and are the most common cause of death according to the videos. Clear them fast (Hyperion or Withered Bouquet of Lies). Backstab: it leaps behind you, so back to a wall and don't run.", 10, 6.67f, 0),
					new Seg(Kind.EGGS, 8f, 1, "shield", "Netz ⅔", "Web ⅔",
							"Bei ⅔ springt er weg und spinnt sich ein, Teleport ist gesperrt. Über ihm hängen 4 Eiersäcke mit je 9 Treffern. Mit der Mosquito Shortbow 3 Schuss pro Sack, sonst schlüpfen Primordial Minions.",
							"At ⅔ it leaps away and webs itself in, teleporting is blocked. Above it hang 4 egg sacs with 9 hits each. With the Mosquito Shortbow 3 shots per sac, otherwise Primordial Minions hatch.", 6.67f, 6.67f, 4),
					new Seg(Kind.BATS, 6f, 2, "damage", "Mitte", "Middle",
							"Wieder Schaden und Fledermäuse wegmachen. Stehen bleiben, sonst springt er dich an.",
							"Damage and clear the bats again. Stand your ground, otherwise it leaps on you.", 6.67f, 3.33f, 0),
					new Seg(Kind.EGGS, 7f, 3, "shield", "Netz ⅓", "Web ⅓",
							"Bei ⅓ wieder 4 Eiersäcke. Rechtsklick halten und Linksklick spammen.",
							"At ⅓ again 4 egg sacs. Hold right click and spam left click.", 3.33f, 3.33f, 4),
					new Seg(Kind.DAMAGE, 4f, 3, "damage", "Rest", "Rest",
							"Rest Leben runter.", "Take off the rest.", 3.33f, 0, 0),
					new Seg(Kind.BROOD, 11f, 4, "danger", "Conjoined Brood", "Conjoined Brood",
							"Nach dem Kill ruft er die Broodmother und verschmilzt mit ihr zur Conjoined Brood: 20 Mio. Leben, doppelte Werte, nur noch Backstab und Noxious Paralysis. Leben und Heilung für diese zweite Runde aufheben.",
							"After the kill it calls the Broodmother and merges with it into the Conjoined Brood: 20M health, double stats, only Backstab and Noxious Paralysis left. Save health and healing for this second round.", 20, 0, 0, 20)));

	// ------------------------------------------------------------------ Sven Packmaster V (Packmaster Soul + 4 Alpha Chiefs)

	/** Alpha Chiefs: Name, Fell (Wolf Textur), Farbe für Texte. */
	static final String[] CHIEF_NAME = {"Warrior", "Ranger", "Explosive", "Howling"};
	static final String[] CHIEF_TEX = {"wolf_striped_angry", "wolf_chestnut_angry", "wolf_black_angry", "wolf_rusty_angry"};
	static final int[] CHIEF_COLOR = {0xFFE0C08A, 0xFFB07A48, 0xFFB0B0B0, 0xFFFF9A3C};
	static final String BOSS_WOLF_TEX = "wolf_snowy_angry";

	static final Fight SVEN_T5 = new Fight("Sven Packmaster", 5, "Sven T5", "Packmaster Soul", "wolf", 60, 1.3f, false,
			List.of(new Mark(40, GOLD), new Mark(20, RED)),
			List.of(
					new Seg(Kind.SPAWN, 2.5f, 0, "damage", "Boss erscheint", "Boss spawns",
							"Die Packmaster Soul erscheint mit 60 Mio. Leben und vier Alpha Chiefs: Warrior (hellbraun), Ranger (braun), Explosive (schwarz) und Howling (orange, weiß, schwarz).",
							"The Packmaster Soul spawns with 60M health and four Alpha Chiefs: Warrior (light brown), Ranger (brown), Explosive (black) and Howling (orange, white, black).", 60, 60, 0),
					new Seg(Kind.CHIEF, 9f, 0, "shield", "Phase 1: Chief", "Phase 1: chief",
							"Er fliegt sichtbar in einen Chief, hier den Warrior. Diesen Chief töten, dann kommt der Boss heraus und ist verwundbar. Die Mod markiert den richtigen Chief grün mit „KILL“.",
							"It visibly flies into a chief, here the Warrior. Kill that chief, then the boss comes out and is vulnerable. The mod marks the right chief green with “KILL”.", 60, 60, 0),
					new Seg(Kind.RUSH, 6f, 1, "damage", "Boss draußen", "Boss out",
							"Der Boss ist draußen: vollen Schaden machen. Achtung Spectrerush: Ein getöteter Chief stürmt auf dich zu (2.000 True Damage), seitlich ausweichen.",
							"The boss is out: deal full damage. Watch out for Spectrerush: a killed chief charges at you (2,000 true damage), dodge sideways.", 60, 50, 0),
					new Seg(Kind.CHIEF, 7f, 0, "shield", "Phase 1: Chief", "Phase 1: chief",
							"Wieder fliegt er sichtbar in einen Chief, jetzt den Ranger. Töten, dann wieder Schaden.",
							"Again it visibly flies into a chief, now the Ranger. Kill it, then damage again.", 50, 50, 1),
					new Seg(Kind.DAMAGE, 4f, 1, "damage", "Boss draußen", "Boss out",
							"Schaden bis 66 % (40 Mio.). Mit Ragnarok kann man in Phase 1 direkt in die nächste Phase springen.",
							"Damage until 66% (40M). With Ragnarok you can jump straight to the next phase in phase 1.", 50, 40, 0),
					new Seg(Kind.INVIS, 12f, 2, "shield", "Ab 66 %: unsichtbar", "From 66%: invisible",
							"Ab 66 % fliegt er unsichtbar in einen Chief. Erst nach 2 bis 6 s verrät ihn sein Angriff: Warrior springt dich an, Ranger springt zurück und spuckt, Explosive teleportiert sich, Howling macht rote Blöcke und Zähne. Hier: erst der falsche Chief (nur 20 % Schaden am Boss), dann teleportiert sich der Explosive.",
							"From 66% it flies into a chief invisibly. Only after 2 to 6 s its attack gives it away: Warrior leaps at you, Ranger jumps back and spits, Explosive teleports, Howling makes red blocks and fangs. Here: first the wrong chief (only 20% damage to the boss), then the Explosive teleports.", 40, 40, 2),
					new Seg(Kind.DAMAGE, 4f, 2, "damage", "Boss draußen", "Boss out",
							"Schaden bis 33 % (20 Mio.).", "Damage until 33% (20M).", 40, 20, 0),
					new Seg(Kind.FINAL, 10f, 3, "danger", "Ab 33 %: Endkampf", "From 33%: final fight",
							"Ab 33 % geht er in keinen Chief mehr. Er stürzt auf dich zu und läuft danach weg: dranbleiben, den Zähnen aus dem Boden ausweichen und heilen.",
							"From 33% it no longer enters a chief. It dives at you and then runs away: stay on it, dodge the fangs from the ground and heal.", 20, 0, 0)));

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
					new Seg(Kind.SPAWN, 2.5f, 0, "damage", "Boss erscheint", "Boss spawns",
							"Der Inferno Demonlord erscheint mit 150 Mio. Leben. Sein Hellion Shield lässt nur Treffer mit dem Dolch im passenden Modus durch, alles andere macht 99 % weniger Schaden.",
							"The Inferno Demonlord spawns with 150M health. Its Hellion Shield only lets hits with the dagger in the right mode through, everything else deals 99% less damage.", 150, 150, 0),
					new Seg(Kind.ATTUNE, 12f, 0, "damage", "Attunement", "Attunement",
							"Je 8 Treffer pro Attunement, immer in dieser Reihenfolge: Ashen, Spirit, Auric, Crystal, danach wieder von vorn, den ganzen Kampf über. Jedes Mal den Dolchmodus wechseln (Firedust, Kindlebane, Pyrochaos: Ashen und Auric. Twilight, Mawdredge, Deathripper: Spirit und Crystal). Wann er sich teilt, hängt von deinem Schaden ab: manchmal direkt nach den 8 Ashen Treffern, manchmal erst mitten in Spirit. Immolate macht dabei jede Sekunde True Damage, deshalb Hyperion etwa alle 5 s benutzen.",
							"8 hits per attunement, always in this order: Ashen, Spirit, Auric, Crystal, then from the start again, for the whole fight. Switch your dagger mode every time (Firedust, Kindlebane, Pyrochaos: Ashen and Auric. Twilight, Mawdredge, Deathripper: Spirit and Crystal). When it splits depends on your damage: sometimes right after the 8 Ashen hits, sometimes in the middle of Spirit. Immolate deals true damage every second, so use Hyperion about every 5 s.", 150, 100, 8),
					new Seg(Kind.DEMONS, 13f, 1, "shield", "Dämonen 1", "Demons 1",
							"Bei ⅔ teilt er sich: erst Quazii (Spirit, 8 Treffer), dann Typhoeus (Ashen, 8 Treffer). Beim Spawn Ragnarok benutzen. Quazii dreht einen Strahl (ROFLcopter), der ihn um 20 % heilt, wenn er dich trifft: ausweichen. Typhoeus hinterlässt eine Feuerspur mit 1.350 True Damage: nicht durchlaufen. Danach kommt der Boss zurück.",
							"At ⅔ it splits: first Quazii (Spirit, 8 hits), then Typhoeus (Ashen, 8 hits). Use Ragnarok when they spawn. Quazii spins a beam (ROFLcopter) that heals it by 20% if it hits you: dodge it. Typhoeus leaves a trail of fire with 1,350 true damage: don't walk through it. Then the boss comes back.", 100, 100, 0),
					new Seg(Kind.PILLAR, 10f, 2, "danger", "Feuersäule", "Fire pillar",
							"Ab jetzt wirft er Feuersäulen mit Countdown. Läuft er ab, gibt es One Shot True Damage. Die Säule mit 8 Treffern zerschlagen oder kurz vor Ablauf Withercloak benutzen und den Treffer tanken.",
							"From now on it throws fire pillars with a countdown. When it runs out you take one shot true damage. Break the pillar with 8 hits, or use Withercloak just before it runs out and tank the hit.", 100, 50, 8),
					new Seg(Kind.DEMONS, 11f, 3, "shield", "Dämonen 2", "Demons 2",
							"Bei ⅓ die letzte Teilung, jetzt andersherum: erst Typhoeus (Ashen, 8 Treffer), dann Quazii (Spirit, 8 Treffer). Jetzt auf die Sorrow Chestplate wechseln und wieder Ragnarok benutzen. Gleich danach wird es gefährlich.",
							"At ⅓ the last split, now the other way round: first Typhoeus (Ashen, 8 hits), then Quazii (Spirit, 8 hits). Switch to the Sorrow Chestplate now and use Ragnarok again. Right after this it gets dangerous.", 50, 50, 1),
					new Seg(Kind.PITS, 12f, 4, "danger", "Feuergruben", "Fire pits",
							"Ab ⅓ erscheinen Feuergruben unter dir, nach 1,5 s brennen sie (2.865 True Damage pro Sekunde). Auf einem Cheese Spot stehen, zum Beispiel mit Re-heated Gummy Polar Bear auf den kleinen Säulen im Smoldering Tomb, dann spawnen sie nicht unter dir. Hyperion alle 5 s benutzen und um die 3.000 Leben halten.",
							"From ⅓ fire pits appear under you and start burning after 1.5 s (2,865 true damage per second). Stand on a cheese spot, for example with a Re-heated Gummy Polar Bear on the small pillars in the Smoldering Tomb, then they don't spawn under you. Use Hyperion every 5 s and stay around 3,000 health.", 50, 0, 0)));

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
