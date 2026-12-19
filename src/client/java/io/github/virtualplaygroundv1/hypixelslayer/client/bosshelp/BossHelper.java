package io.github.virtualplaygroundv1.hypixelslayer.client.bosshelp;

import io.github.virtualplaygroundv1.hypixelslayer.HypixelSlayer;
import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.carry.CarryManager;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig.Option;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.Ui;
import io.github.virtualplaygroundv1.hypixelslayer.client.hud.AlertHud;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.Format;
import io.github.virtualplaygroundv1.hypixelslayer.client.profit.PurseApi;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.Sidebar;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerTracker;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.TimeAnalysis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Boss-Hilfen: erkennt deinen Slayer-Boss (und die deiner Party), wertet seine Phasen aus, warnt auf dem Bildschirm
 * und zeichnet Hitbox, Beacon, Eier usw. in die Welt (über Minecrafts Gizmo-System, ohne Eingriff in den Spielcode).
 *
 * Erkennung: Jeder Slayer-Boss hat ein Namensschild "[Lv377]  Atoned Horror 10M/10M❤" und ein Timer-Schild "02:57".
 * Besitzer ist der Spieler, neben dem der Boss mit fast vollem Timer auftaucht (wie beim Carry-Tracker).
 * Alle Phasen-Signale sind im Debug-Log sichtbar ("[Boss]"), damit sie im Spiel nachgemessen werden können.
 */
public final class BossHelper {
	private BossHelper() {}

	// ------------------------------------------------------------------ Daten

	public enum Type {
		REVENANT("Revenant Horror"), TARANTULA("Tarantula Broodfather"), SVEN("Sven Packmaster"),
		VOIDGLOOM("Voidgloom Seraph"), INFERNO("Inferno Demonlord"), VAMPIRE("Riftstalker Bloodfiend");

		public final String display;

		Type(String display) {
			this.display = display;
		}
	}

	/** Ein beobachteter Slayer-Boss. */
	private static final class Boss {
		int plateId;
		Type type;
		String plateName = "";
		long firstSeen;
		String owner;
		boolean ownerChecked;
		int mobId = -1;
		long curHp = -1, maxHp = -1;
		int timer = -1;
		boolean t5;
		/** Alle Schilder des Boss-Stapels (Name, Timer, Attunement …), mit " | " verbunden. */
		String stack = "";
		boolean relevant;
		/** Besitzer kam vom Schild "… SLAYER BOSS" (sicher). */
		boolean tagged;
		// Voidgloom
		boolean laser;
		long laserSince;
		long lastRiding;
		boolean wasRiding;
		/** Wie oft der Boss in der aktuellen Laser-Phase aufgestiegen ist (1 = Ansprung oder langer Ritt, 2+ = langer Ritt). */
		int ridesInPhase;
		/** Hitshield stand schon da (für "JETZT DPS!"/"JETZT MELEE!"); kam es während des Lasers, wird danach gemeldet. */
		boolean shieldShown, shieldDuringLaser;
		long rideStart;
		/** Wie lange der Boss zuletzt am Stück geritten ist (ms). */
		long lastRideMs;
		// Tarantula T5: sichtbare Spinnen, die zum Boss gehören (unten/oben, "Grumm"/"Dinnerbone")
		final Set<Integer> companions = new HashSet<>();
		boolean eggAlerted;
		// Vampire: wann die Fähigkeit zuletzt im Namensschild stand (Meldung nur beim neuen Auftreten)
		long twinSeen, maniaSeen;
		/** Vampire: Blood Ichor steht gerade (Rüstungsständer mit Ichor-Kopf). */
		boolean ichorUp;
		/** Vampire: Killer Spring steht gerade. */
		boolean springUp;
		/** Vampire Stonewrath: Clotgoyles stehen; Stonewrath zuletzt im Schild; Boss fliegt seit; Lock gemeldet. */
		boolean clotUp, lockAlerted;
		/** Wann das Schild zuletzt "ICHOR", "KILLER SPRING" bzw. "CLOTTING"/"STONEWRATH" zeigte (Fehlalarme ohne Ansage vermeiden). */
		long ichorWordAt, springWordAt, clotWordAt;
		long stoneSeen, flyStart;
		double stoneGroundY = Double.NaN;
		/** Stonewrath: Countdown im Schild ist vorbei (seit), letzte Debug-Höhe. */
		long countdownEnd, lastHeightLog;
		/** Lebende Clotgoyles (Schild-ID → Position) und Stellen, an denen einer gestorben ist (dort liegt der Kadaver). */
		final Map<Integer, Vec3> clotLast = new HashMap<>();
		final List<DeathSpot> deathSpots = new ArrayList<>();
		/** Vampire: "HEILEN!" wurde gemeldet; wieder scharf, sobald du über der Schwelle bist. */
		boolean healAlerted;
		// Revenant
		boolean boom;
		boolean enraged;
		/** Revenant: Timer-Schild "Mad 02:19" – kurz vor dem Enrage. */
		boolean mad;
		// Sven
		boolean protectedPhase;
		/** Bloodfrenzy-Stapel (Zahl vor dem Timer, z. B. "Protected (25%) 7 03:47"), -1 = unbekannt. */
		int frenzy = -1;
		/** Schadensresistenz durch Welpen in % ("Protected (50%)"), 0 = keine. */
		int protPct;
		// Sven T5: besetzter Alpha-Chief (Entity-ID des Wolfs, Name), verwundbar (Sekunden, -1 = nein)
		int possessedId = -1;
		String possessedName;
		long possessedSeen;
		long lastPossDebug;
		int lastPossessedId = -1;
		boolean killSincePoss;
		int vulnerable = -1;
		long vulnAnnounced;
		int hits = -1;
		int heads;
		// Tarantula
		int eggs;
		// Inferno
		String attunement;
		/** Attunement laut Schild gerade jetzt ("ASHEN ♨5 04:13") und Treffer bis zum nächsten Wechsel (♨-Zahl). */
		String liveAttunement;
		int attHits = -1;
		/** Dämon Quazii/Typhoeus (eigenes Schild mit eigenem Attunement, der Boss selbst ist in der Phase weg). */
		boolean demon;
		// Phasen, die pro Boss nur einmal gemeldet werden
		final Set<String> once = new HashSet<>();
		long lastDump;
	}

	private static final Map<Integer, Boss> bosses = new LinkedHashMap<>();
	/** Zusätzliche Ziele, die eingerahmt werden (Dämonen, Welpen, Spinnen): Entity-ID → Farbe. */
	private static final Map<Integer, Integer> extraTargets = new HashMap<>();
	/** Köpfe (Nukekubi): Entity-IDs. */
	private static final Set<Integer> heads = new HashSet<>();
	/** TNT: Entity-ID → Restzeit in Ticks (-1 = unbekannt). */
	private static final Map<Integer, Integer> tnt = new HashMap<>();
	/** Gelandete Beacons: Position → seit wann (ms). */
	private static final Map<BlockPos, Long> beacons = new HashMap<>();
	/** Geworfene Beacons (Rüstungsständer mit Beacon): Entity-IDs. */
	private static final Set<Integer> flyingBeacons = new HashSet<>();
	/** Eier: Entity-IDs und Block-Positionen. */
	private static final Set<Integer> eggEntities = new HashSet<>();
	private static final Set<BlockPos> eggBlocks = new HashSet<>();
	/** Feuersäulen: Entity-ID → Text ("7s 8 hits"). */
	private static final Map<Integer, String> pillars = new HashMap<>();
	/** Geworfene Beacons: Rüstungsständer-ID → Schild-ID des Voidgloom, der am nächsten war (= Werfer). */
	private static final Map<Integer, Integer> beaconThrower = new HashMap<>();
	/** Beacons des eigenen Bosses im Flug: letzte Position und wann zuletzt gesehen (dort landet der Beacon-Block). */
	private static final Map<Integer, Vec3> ownBeaconPos = new HashMap<>();
	private static final Map<Integer, Long> ownBeaconSeen = new HashMap<>();
	/** Gehaltener Dagger (für das Debug-Log seiner Beschreibung, einmal pro Item). */
	private static String loggedDagger = "";
	private static int pups = 0;
	/** Sven T5: Wolf, in dem der eigene Boss gerade steckt (-1 = keiner). */
	private static int possessedTarget = -1;
	/** Alle lebenden Chiefs deines eigenen Sven T5 (für "Andere Chiefs ausblenden"), jeden Tick neu. */
	private static final Set<Integer> ownT5Chiefs = new HashSet<>();

	/** Gemeldete Ereignisse mit Zeitpunkt (damit dieselbe Meldung nicht dauernd kommt). */
	private static final Map<String, Long> recentAlerts = new HashMap<>();

	private static int ticks = 0;
	private static final Pattern HP = Pattern.compile("([\\d.,]+[kKmMbB]?)(?:/([\\d.,]+[kKmMbB]?))?❤");
	private static final Pattern HITS = Pattern.compile("(\\d+) Hits?\\b");
	/** Timer am Zeilenende: "02:57", "Boom! 02:29", "Protected 03:53", "ASHEN ♨8 04:19". */
	private static final Pattern TIMER = Pattern.compile("(?:^|\\s)(\\d{1,2}):(\\d{2})$");
	/** Hypixel hängt an jeden Slayer-Boss "Steve's SLAYER BOSS" bzw. "Alex' SLAYER BOSS". */
	private static final Pattern OWNER_TAG = Pattern.compile("(\\w{1,16})'s? SLAYER BOSS");
	/** Attunement-Schild unter Boss bzw. Dämon: "ASHEN ♨8 04:19" (♨-Zahl = Treffer bis zum nächsten Wechsel). */
	private static final Pattern ATTUNE_LINE = Pattern.compile("^(ASHEN|SPIRIT|AURIC|CRYSTAL) ♨(\\d+)");
	private static final Pattern STRIKE = Pattern.compile("Strike using the (ASHEN|SPIRIT|AURIC|CRYSTAL) attunement");
	/**
	 * Laser-Phase (gemessen 2026-12-10, Voidgloom IV): der Boss steigt erst kurz auf (0,2–1,3 s), steigt ab und steigt
	 * 0,5–2,5 s später für ~6,5 s wieder auf. Kürzeres Reiten als LASER_HOP_MS gilt als dieser Ansprung; danach wird
	 * bis zu LASER_GAP_MS auf das lange Reiten gewartet. Nach dem langen Reiten ist die Phase sofort vorbei.
	 */
	private static final long LASER_HOP_MS = 3000;
	private static final long LASER_GAP_MS = 3500;
	/**
	 * Sven-Timer-Schild (0.28): "03:59", "13 03:49", "Protected (25%) 7 03:47", T5: "Vulnerable (5s) Protected (80%) 5 03:52".
	 * Gruppen: 1 = verwundbar (s), 2 = Resistenz %, 3 = Bloodfrenzy-Stapel. Vor der Stapel-Zahl steht ein Icon aus dem
	 * Hypixel-Ressourcenpaket (Privatbereich, gemessen U+E02F), das hier übersprungen wird.
	 */
	private static final Pattern SVEN_TIMER = Pattern.compile(
			"(?:^|\\| )(?:Vulnerable \\((\\d+)s\\) ?)?(?:Protected \\((\\d+)%\\) ?)?(?:[\\p{Co}\\p{So}]? ?(\\d{1,3}) )?\\d{1,2}:\\d{2}(?= \\||$)");
	/** Sven-Welpen bzw. T5-Alpha-Chiefs (0.28): "[Lv184]  ☠ Warrior Wolf 625k/625k❤". */
	private static final Pattern SVEN_CHIEF = Pattern.compile("(Warrior|Ranger|Howling|Explosive) Wolf");
	/** Revenant-Timer-Schild vor dem Enrage: "Mad 02:19" (eigene Zeile im Stapel). */
	private static final Pattern MAD = Pattern.compile("(?:^|\\| )Mad \\d{1,2}:\\d{2}(?= \\||$)");
	private static final Pattern PILLAR =Pattern.compile("(\\d+)s (\\d+) hits?");
	private static final String[] ATTUNEMENTS = {"ASHEN", "SPIRIT", "AURIC", "CRYSTAL"};
	private static final int FRESH_TIMER = 170;
	private static final int OWNER_RADIUS = 15;
	/** So lange (ms) hat man laut Hypixel Zeit, den Beacon zu zerstören. */
	private static final long BEACON_MS = 5_000;

	// Farben (ARGB)
	private static final int C_HITBOX = 0xFFFFFFFF;
	private static final int C_EXTRA = 0xFFFFB547;
	private static final int C_GOOD = 0xFF4ADE80;
	private static final int C_BAD = 0xFFFF4D5E;
	private static final int C_BEACON = 0xFFFF2E4D;
	private static final int C_ICHOR = 0xFFFF4D5E;
	private static final int C_SPRING = 0xFFFFB547;
	private static final int C_CLOT = 0xFFC77DFF;
	private static final int C_CADAVER = 0xFFB0B0B0;
	private static final int C_EGG = 0xFFFF8A00;
	private static final int C_HEAD = 0xFFC77DFF;
	private static final int C_TNT = 0xFFFF4D5E;

	// ------------------------------------------------------------------ Tick

	public static void tick(Minecraft mc) {
		ticks++;
		if (mc.level == null || mc.player == null) {
			clear();
			return;
		}
		long now = System.currentTimeMillis();

		// Verschwundene Bosse entfernen, bekannte aktualisieren
		Iterator<Map.Entry<Integer, Boss>> it = bosses.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Integer, Boss> e = it.next();
			Entity plate = mc.level.getEntity(e.getKey());
			if (plate == null || plate.isRemoved()) {
				Boss b = e.getValue();
				if (b.relevant) debug(b.type.display + " von " + b.owner + " verschwunden");
				it.remove();
				continue;
			}
			update(mc, plate, e.getValue(), now);
		}

		// Neue Boss-Schilder suchen (alle 4 Ticks reicht)
		if (ticks % 4 == 0) {
			for (Entity entity : mc.level.entitiesForRendering()) {
				if (bosses.containsKey(entity.getId()) || entity.distanceToSqr(mc.player) > 48 * 48) continue;
				String text = text(entity);
				Type type = typeOf(text);
				if (type == null || !(text.contains("❤") || HITS.matcher(text).find())) continue;
				Boss b = new Boss();
				b.plateId = entity.getId();
				b.type = type;
				b.firstSeen = now;
				bosses.put(entity.getId(), b);
				update(mc, entity, b, now);
				debug("Bossschild: '" + text + "' (Timer " + b.timer + " s)");
			}
		}
		assignOwnBossFallback(mc);

		// Mechaniken der relevanten Bosse
		extraTargets.clear();
		heads.clear();
		tnt.clear();
		flyingBeacons.clear();
		eggEntities.clear();
		pillars.clear();
		pups = 0;
		possessedTarget = -1;
		ichors.clear();
		springs.clear();
		clotgoyles.clear();
		cadavers.clear();
		ownT5Chiefs.clear();
		boolean anyEman = false, anyTara = false, anyInferno = false;
		for (Boss b : bosses.values()) {
			if (!b.relevant) continue;
			Entity mob = b.mobId >= 0 ? mc.level.getEntity(b.mobId) : null;
			Entity plate = mc.level.getEntity(b.plateId);
			Entity center = mob != null ? mob : plate;
			if (center == null) continue;
			switch (b.type) {
				case VOIDGLOOM -> {
					anyEman = true;
					voidgloom(mc, b, mob, center, now);
				}
				case INFERNO -> {
					anyInferno = true;
					inferno(mc, b, center);
				}
				case REVENANT -> revenant(mc, b, center);
				case SVEN -> sven(mc, b, center);
				case TARANTULA -> {
					anyTara = true;
					tarantula(mc, b, mob, center);
				}
				case VAMPIRE -> vampire(mc, b, center);
			}
			if (SlayerConfig.get(SlayerOptions.DEBUG) && now - b.lastDump > 2000) {
				b.lastDump = now;
				dump(mc, b, center);
				looks(mc, center);
			}
		}
		if (!anyEman) {
			beacons.clear();
			beaconThrower.clear();
			ownBeaconPos.clear();
			ownBeaconSeen.clear();
		}
		ownBeaconSeen.entrySet().removeIf(e -> {
			boolean old = now - e.getValue() > 15_000;
			if (old) ownBeaconPos.remove(e.getKey());
			return old;
		});
		if (beaconThrower.size() > 200) beaconThrower.clear();
		if (!anyTara) eggBlocks.clear();
		// Dagger-Zeilen nur beim Blaze – bei anderen Bossen war das nur Spam ("Waffe: kein Dagger")
		if (anyInferno && SlayerConfig.get(SlayerOptions.DEBUG)) logDagger(mc);
		recentAlerts.values().removeIf(t -> now - t > 60_000);
	}

	private static void clear() {
		bosses.clear();
		Sight.clear();
		extraTargets.clear();
		heads.clear();
		tnt.clear();
		beacons.clear();
		flyingBeacons.clear();
		eggEntities.clear();
		eggBlocks.clear();
		pillars.clear();
		beaconThrower.clear();
		ownBeaconPos.clear();
		ownBeaconSeen.clear();
	}

	/** Schild, Stapel, Leben, Timer, Besitzer und das Mob-Entity eines Bosses aktualisieren. */
	private static void update(Minecraft mc, Entity plate, Boss b, long now) {
		b.plateName = text(plate);
		if (b.plateName.contains("Atoned Horror") || b.plateName.contains("Conjoined Brood") || b.plateName.contains("Packmaster Soul")) b.t5 = true;
		String upName = b.plateName.toUpperCase(Locale.ROOT);
		b.demon = upName.contains("QUAZII") || upName.contains("TYPHOEUS");

		// Stapel: alle Schilder direkt über/unter dem Namensschild. Timer und Besitzer-Schild jeweils vom nächstgelegenen.
		AABB box = new AABB(plate.getX() - 0.8, plate.getY() - 4, plate.getZ() - 0.8, plate.getX() + 0.8, plate.getY() + 1.5, plate.getZ() + 0.8);
		StringBuilder sb = new StringBuilder(b.plateName);
		b.timer = -1;
		double timerDist = Double.MAX_VALUE, tagDist = Double.MAX_VALUE, attDist = Double.MAX_VALUE;
		String tagOwner = null;
		b.liveAttunement = null;
		b.attHits = -1;
		for (Entity e : mc.level.getEntities(plate, box)) {
			String t = text(e).trim();
			if (t.isEmpty()) continue;
			sb.append(" | ").append(t);
			double d = horizontalDistSqr(e, plate);
			// Inferno: Attunement-Schild ("SPIRIT ♨6 04:09") – jedes Mal neu, es wechselt alle paar Treffer
			Matcher am = ATTUNE_LINE.matcher(t);
			if (am.find() && d < attDist) {
				attDist = d;
				b.liveAttunement = am.group(1);
				b.attHits = Integer.parseInt(am.group(2));
			}
			Matcher m = TIMER.matcher(t);
			if (m.find() && d < timerDist) {
				timerDist = d;
				b.timer = Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
			}
			Matcher tag = OWNER_TAG.matcher(t);
			if (tag.find() && d < tagDist) {
				tagDist = d;
				tagOwner = tag.group(1);
			}
		}
		b.stack = sb.toString();
		if (tagOwner != null && !tagOwner.equalsIgnoreCase(b.owner)) {
			b.owner = tagOwner;
			b.tagged = true;
			b.ownerChecked = true;
			debug("Boss " + b.type.display + " gehört " + b.owner + " (Schild \"SLAYER BOSS\")");
		}

		Matcher hp = HP.matcher(b.plateName);
		if (hp.find()) {
			try {
				b.curHp = Math.round(PurseApi.parse(hp.group(1)));
				long max = hp.group(2) != null ? Math.round(PurseApi.parse(hp.group(2))) : b.curHp;
				if (max > b.maxHp) b.maxHp = max;
			} catch (NumberFormatException ignored) {}
		}
		Matcher hits = HITS.matcher(b.stack);
		b.hits = hits.find() ? Integer.parseInt(hits.group(1)) : -1;

		if (!b.ownerChecked) checkOwner(mc, plate, b, now);
		b.relevant = relevant(mc, b);

		// Mob unter dem Schild (neu suchen, wenn weg oder zu weit vom Schild entfernt).
		// Voidgloom: beim Laser reitet er einen Rüstungsständer und steht dabei weiter vom Schild weg – dann nicht
		// neu suchen (sonst wurde ein Laser-Guardian zum "Boss" und die Laser-Phase brach ab).
		Entity mob = b.mobId >= 0 ? mc.level.getEntity(b.mobId) : null;
		boolean alive = mob != null && !mob.isRemoved();
		double keepDist = b.type == Type.VOIDGLOOM ? 8 * 8 : 4;
		boolean keep = alive && (b.type == Type.VOIDGLOOM ? mob.distanceToSqr(plate) : horizontalDistSqr(mob, plate)) <= keepDist;
		if (!keep) {
			Entity found = findMob(mc, plate, b.type, b.demon);
			if (found != null && (mob == null || found.getId() != mob.getId())) {
				if (mob != null) debug(b.type.display + ": Mob gewechselt " + mob.getClass().getSimpleName() + " → " + found.getClass().getSimpleName());
			}
			b.mobId = found != null ? found.getId() : -1;
		}
	}

	private static void checkOwner(Minecraft mc, Entity plate, Boss b, long now) {
		if (b.timer < 0) {
			if (now - b.firstSeen > 2000) b.ownerChecked = true;
			return;
		}
		b.ownerChecked = true;
		if (b.timer < FRESH_TIMER) return;
		Player nearest = null;
		double best = Double.MAX_VALUE;
		for (Player p : mc.level.players()) {
			if (p.getUUID().version() != 4) continue;
			double d = horizontalDistSqr(p, plate);
			if (d < best) {
				best = d;
				nearest = p;
			}
		}
		if (nearest != null && best <= OWNER_RADIUS * OWNER_RADIUS) {
			b.owner = nearest.getName().getString();
			debug("Boss " + b.type.display + " gehört " + b.owner + " (" + Math.round(Math.sqrt(best)) + " m)");
		}
	}

	/** Eigener Boss läuft laut Seitenleiste, aber der Spawn wurde verpasst: nächsten passenden Boss übernehmen. */
	private static void assignOwnBossFallback(Minecraft mc) {
		if (!SlayerTracker.bossAlive() || SlayerTracker.bossName() == null) return;
		String me = mc.player.getName().getString();
		Boss best = null;
		double bestD = 15 * 15;
		for (Boss b : bosses.values()) {
			if (me.equalsIgnoreCase(b.owner)) return;
			if (b.tagged || b.owner != null || !SlayerTracker.bossName().startsWith(b.type.display)) continue;
			Entity plate = mc.level.getEntity(b.plateId);
			if (plate == null) continue;
			double d = plate.distanceToSqr(mc.player);
			if (d < bestD) {
				bestD = d;
				best = b;
			}
		}
		if (best != null) {
			best.owner = me;
			best.relevant = true;
			debug("Eigener Boss nachträglich zugeordnet: " + best.type.display);
		}
	}

	private static boolean relevant(Minecraft mc, Boss b) {
		if (b.owner == null) return false;
		if (b.owner.equalsIgnoreCase(mc.player.getName().getString())) return true;
		if (!SlayerConfig.get(SlayerOptions.BH_PARTY)) return false;
		return CarryManager.inParty(b.owner) || CarryManager.customer(b.owner) != null;
	}

	private static boolean isOwn(Boss b) {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && b.owner != null && b.owner.equalsIgnoreCase(mc.player.getName().getString());
	}

	/** Das Mob-Entity direkt unter dem Namensschild (bevorzugt die passende Mob-Art). */
	private static Entity findMob(Minecraft mc, Entity plate, Type type, boolean demon) {
		AABB box = new AABB(plate.getX() - 1.5, plate.getY() - 4.5, plate.getZ() - 1.5, plate.getX() + 1.5, plate.getY() + 0.5, plate.getZ() + 1.5);
		Entity best = null;
		double bestScore = Double.MAX_VALUE;
		// Sven T5: Boss (lila Halsband) und besetzter Chief (rotes Halsband) stehen exakt übereinander
		String plateText = type == Type.SVEN ? text(plate) : "";
		boolean wantBoss = plateText.contains("Packmaster Soul"), wantChief = SVEN_CHIEF.matcher(plateText).find();
		for (Entity e : mc.level.getEntities(plate, box)) {
			if (!(e instanceof LivingEntity) || e instanceof ArmorStand || e == mc.player) continue;
			if (e instanceof Player p && p.getUUID().version() == 4) continue; // echte Spieler, keine NPC-Bosse
			// Nur die passende Mob-Art (früher reichte notfalls jede – so wurde beim Voidgloom ein Guardian zum Boss)
			if (!matchesType(e, type, demon)) continue;
			double score = horizontalDistSqr(e, plate);
			if (e instanceof Wolf w) {
				boolean purple = w.getCollarColor() == net.minecraft.world.item.DyeColor.PURPLE;
				if (wantBoss && !purple || wantChief && purple) score += 50;
			}
			if (score < bestScore) {
				bestScore = score;
				best = e;
			}
		}
		return best;
	}

	private static boolean matchesType(Entity e, Type type, boolean demon) {
		// Inferno-Dämonen sind Wither-Skelette (gemessen: "WitherSkeleton Kopf=player_head Hand=diamond_axe")
		if (demon) return !(e instanceof Blaze);
		return switch (type) {
			case REVENANT -> e instanceof Zombie;
			case TARANTULA -> e instanceof Spider;
			case SVEN -> e instanceof Wolf;
			case VOIDGLOOM -> e instanceof EnderMan;
			case INFERNO -> e instanceof Blaze;
			case VAMPIRE -> e instanceof Player;
		};
	}

	// ------------------------------------------------------------------ Voidgloom Seraph

	private static void voidgloom(Minecraft mc, Boss b, Entity mob, Entity center, long now) {
		// Laser-Phase: der Boss sitzt auf einem Rüstungsständer und ist unverwundbar (Ablauf siehe LASER_HOP_MS).
		boolean riding = mob != null && mob.isPassenger();
		if (riding && !b.wasRiding) {
			b.rideStart = now;
			b.ridesInPhase = b.laser ? b.ridesInPhase + 1 : 1;
			debug("Laser: Boss steigt auf" + (b.laser ? " (" + (now - b.lastRiding) / 1000.0 + " s nach dem Absteigen)" : ""));
		} else if (!riding && b.wasRiding) {
			b.lastRiding = now;
			b.lastRideMs = now - b.rideStart;
			debug("Laser: Boss steigt ab nach " + b.lastRideMs / 1000.0 + " s Reiten");
			// Lange Ritte merken: bei Server-Lag dauern sie länger (gemessen 6,2–6,6 s normal, bis 9,5 s bei Lag)
			if (b.lastRideMs >= LASER_HOP_MS && b.lastRideMs < 15_000) {
				// Ohne Ansprung reitet er am Stück (gemessen 8,3 s) – das enthält die sonst übliche Ansprung-Pause
				long ride = b.ridesInPhase >= 2 ? b.lastRideMs : Math.max(LASER_HOP_MS, b.lastRideMs - LASER_HOP_GAP_MS);
				recentLongRides.add(ride);
				if (recentLongRides.size() > 5) recentLongRides.remove(0);
			}
		}
		b.wasRiding = riding;
		boolean laser = riding || (b.laser && b.lastRideMs < LASER_HOP_MS && now - b.lastRiding < LASER_GAP_MS);
		if (laser && !b.laser) {
			b.laserSince = now;
			debug("Laserphase beginnt (Fahrzeug: " + mob.getVehicle().getClass().getSimpleName() + ")");
			// Schlüssel pro Phase: der Boss hat mehrere Laser-Phasen pro Kampf (früher kam nur die erste)
			if (on(SlayerOptions.EMAN_LASER)) alert(SlayerOptions.EMAN_LASER_POPUP, "laser" + b.plateId + "_" + now, Lang.t("hypixelslayer.boss_helper.laser_phase"),
					Lang.t("hypixelslayer.boss_helper.boss_invulnerable_dodge"), SlayerOptions.alertColor(SlayerOptions.EMAN_LASER_COLOR, 0xC77DFF), true);
		} else if (!laser && b.laser) {
			debug("Laserphase vorbei nach " + (now - b.laserSince) / 1000.0 + " s (erwarteter langer Ritt " + expectedLongRide() / 1000.0 + " s)");
			if (on(SlayerOptions.EMAN_LASER) && b.curHp != 0) alert(SlayerOptions.EMAN_LASER_POPUP, "laserend" + b.plateId + "_" + now, Lang.t("hypixelslayer.boss_helper.laser_over"),
					Lang.t("hypixelslayer.boss_helper.deal_damage_again"), SlayerOptions.alertColor(SlayerOptions.EMAN_LASER_COLOR, 0x4ADE80), false);
		}
		b.laser = laser;

		if (b.hits > 0 && b.once.add("hitson")) debug("Hitshield beginnt: " + b.hits + " Treffer");
		if (b.hits <= 0 && b.once.remove("hitson")) debug("Hitshield gebrochen");

		// Phasen-Hinweis: neues Schild → "Schild zerstören", Schild weg → "Nahkampf / DPS" (während des Lasers erst danach)
		boolean shield = b.hits > 0;
		if (on(SlayerOptions.EMAN_WEAPON) && b.curHp != 0) {
			if (!shield && b.shieldShown) {
				debug("Anzeige: Nahkampf / DPS");
				alert(SlayerOptions.EMAN_WEAPON_POPUP, "dps" + b.plateId + "_" + now, Lang.t("hypixelslayer.boss_helper.melee_dps"), Lang.t("hypixelslayer.boss_helper.shield_is_down"), SlayerOptions.alertColor(SlayerOptions.EMAN_WEAPON_COLOR, 0x4ADE80), false);
			} else if (shield && !b.laser && (!b.shieldShown || b.shieldDuringLaser)) {
				debug("Anzeige: Schild zerstören (" + b.hits + " Hits)");
				alert(SlayerOptions.EMAN_WEAPON_POPUP, "melee" + b.plateId + "_" + now, Lang.t("hypixelslayer.boss_helper.shield_break"), hits(b.hits), SlayerOptions.alertColor(SlayerOptions.EMAN_WEAPON_COLOR, 0xE879F9), false);
			}
		}
		b.shieldDuringLaser = shield && b.laser;
		b.shieldShown = shield;

		// Köpfe (Nukekubi): Rüstungsständer mit Spielerkopf ohne Namen. Laut Hypixel erst ab 33 % Leben – vorher (und
		// nach dem Tod) sind es die Köpfe fremder Bosse in der Nähe.
		boolean headPhase = b.maxHp > 0 && b.curHp > 0 && b.curHp <= b.maxHp * 0.36;
		AABB area = center.getBoundingBox().inflate(16, 8, 16);
		int count = 0;
		for (Entity e : mc.level.getEntities(center, area)) {
			if (!(e instanceof ArmorStand stand)) continue;
			ItemStack head = stand.getItemBySlot(EquipmentSlot.HEAD);
			if (head.is(Items.BEACON) || stand.getMainHandItem().is(Items.BEACON)) {
				// Werfer = der Voidgloom, der beim ersten Sehen am nächsten war. Beacons fremder Bosse ignorieren.
				Integer thrower = beaconThrower.get(e.getId());
				if (thrower == null) {
					Boss nearest = nearestBoss(mc, e, Type.VOIDGLOOM);
					thrower = nearest != null ? nearest.plateId : -1;
					beaconThrower.put(e.getId(), thrower);
					debug("Beacon geworfen von " + (nearest != null ? nearest.owner : "?") + (thrower == b.plateId ? " (eigener Boss)" : ", ignoriert"));
				}
				if (thrower != b.plateId) continue;
				flyingBeacons.add(e.getId());
				ownBeaconPos.put(e.getId(), e.position());
				ownBeaconSeen.put(e.getId(), now);
				if (on(SlayerOptions.EMAN_BEACON)) alert(SlayerOptions.EMAN_BEACON_POPUP, "beaconthrow" + e.getId(), "BEACON!", Lang.t("hypixelslayer.boss_helper.beacon_incoming_break_it"), SlayerOptions.alertColor(SlayerOptions.EMAN_BEACON_COLOR, 0xFF2E4D), true);
				continue;
			}
			if (headPhase && head.is(Items.PLAYER_HEAD) && Sidebar.entityText(e).isEmpty()) {
				heads.add(e.getId());
				count++;
			}
		}
		if (count > b.heads && on(SlayerOptions.EMAN_HEADS)) {
			alert(SlayerOptions.EMAN_HEADS_POPUP, "heads" + b.plateId + "_" + count, Lang.t("hypixelslayer.boss_helper.skulls"), count + Lang.t("hypixelslayer.boss_helper.heads_to_hit"), SlayerOptions.alertColor(SlayerOptions.EMAN_HEADS_COLOR, 0xC77DFF), true);
		}
		b.heads = count;

		// Gelandete Beacons (echte Blöcke) rund um den Boss
		if (ticks % 2 == 0) {
			BlockPos c = center.blockPosition();
			Set<BlockPos> found = new HashSet<>();
			BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
			for (int dx = -14; dx <= 14; dx++) {
				for (int dz = -14; dz <= 14; dz++) {
					for (int dy = -5; dy <= 7; dy++) {
						p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
						if (mc.level.getBlockState(p).is(Blocks.BEACON)) found.add(p.immutable());
					}
				}
			}
			beacons.keySet().retainAll(found);
			for (BlockPos pos : found) {
				// Nur Beacons, die dort landen, wo zuletzt ein Beacon deines Bosses flog (fremde Beacons ignorieren)
				if (!beacons.containsKey(pos) && !nearOwnBeacon(pos)) continue;
				if (beacons.putIfAbsent(pos, now) == null) {
					debug("Beacon Block bei " + pos.toShortString());
					if (on(SlayerOptions.EMAN_BEACON)) alert(SlayerOptions.EMAN_BEACON_POPUP, "beacon" + pos.asLong(), "BEACON!", Lang.t("hypixelslayer.boss_helper.break_it_now"), SlayerOptions.alertColor(SlayerOptions.EMAN_BEACON_COLOR, 0xFF2E4D), true);
				}
			}
		}
	}

	/**
	 * Gemessen 2026-12-10: Ansprung + Pause ≈ 1,9 s, langer Ritt 6,2–6,6 s (zusammen 8,2–8,7 s). Bei Server-Lag dauert der
	 * lange Ritt länger (7–9,5 s), deshalb zählt die Restzeit mit dem Median der letzten 5 langen Ritte dieser Sitzung.
	 */
	private static final long LASER_HOP_GAP_MS = 1900;
	private static final long LASER_LONG_DEFAULT_MS = 6500;
	private static final List<Long> recentLongRides = new ArrayList<>();

	private static long expectedLongRide() {
		if (recentLongRides.isEmpty()) return LASER_LONG_DEFAULT_MS;
		List<Long> s = new ArrayList<>(recentLongRides);
		s.sort(null);
		return s.get(s.size() / 2);
	}

	/**
	 * Geschätzte Restzeit der Laser-Phase in Sekunden, -1 = "gleich vorbei" (Schätzung abgelaufen, Boss reitet noch).
	 * Im langen Ritt (zweites Aufsteigen oder schon länger als ein Ansprung) zählt sie ab dessen Beginn, sonst ab dem
	 * ersten Aufsteigen inklusive der üblichen Ansprung-Pause.
	 */
	private static double laserLeft(Boss b, long now) {
		long longRide = expectedLongRide();
		boolean inLong = b.wasRiding && (b.ridesInPhase >= 2 || now - b.rideStart > 1600);
		long left = inLong ? longRide - (now - b.rideStart) : LASER_HOP_GAP_MS + longRide - (now - b.laserSince);
		if (!inLong) left = Math.max(left, longRide);
		return left <= 0 ? -1 : left / 1000.0;
	}

	private static String laserLeftText(Boss b, long now, String fmt) {
		double left = laserLeft(b, now);
		return left < 0 ? Lang.t("hypixelslayer.boss_helper.ending") : Lang.t("hypixelslayer.boss_helper.text") + String.format(Format.locale(), fmt, left);
	}

	/** Nächster bekannte Boss dieser Art (auch fremde) zu einem Entity, gemessen am Mob, sonst am Schild. */
	private static Boss nearestBoss(Minecraft mc, Entity e, Type type) {
		Boss best = null;
		double bestD = Double.MAX_VALUE;
		for (Boss o : bosses.values()) {
			if (o.type != type || o.demon) continue;
			Entity at = o.mobId >= 0 ? mc.level.getEntity(o.mobId) : null;
			if (at == null) at = mc.level.getEntity(o.plateId);
			if (at == null) continue;
			double d = at.distanceToSqr(e);
			if (d < bestD) {
				bestD = d;
				best = o;
			}
		}
		return best;
	}

	/** Liegt dieser Beacon-Block dort, wo in den letzten 8 s ein Beacon deines Bosses geflogen ist? */
	private static boolean nearOwnBeacon(BlockPos pos) {
		long now = System.currentTimeMillis();
		Vec3 c = Vec3.atCenterOf(pos);
		for (Map.Entry<Integer, Vec3> e : ownBeaconPos.entrySet()) {
			Long seen = ownBeaconSeen.get(e.getKey());
			if (seen == null || now - seen > 8_000) continue;
			Vec3 p = e.getValue();
			double dx = p.x - c.x, dz = p.z - c.z;
			if (dx * dx + dz * dz <= 6 * 6 && Math.abs(p.y - c.y) <= 8) return true;
		}
		return false;
	}

	// ------------------------------------------------------------------ Inferno Demonlord

	/**
	 * Boss und Dämonen (Quazii, Typhoeus) tragen ein Attunement-Schild "ASHEN ♨8 04:19": die ♨-Zahl sind die Treffer bis
	 * zum nächsten Wechsel. In der Dämonen-Phase ist der Boss selbst weg – die Dämonen sind eigene Einträge mit eigenem
	 * "… SLAYER BOSS"-Schild (gemessen 2026-12-10, Inferno IV).
	 */
	private static void inferno(Minecraft mc, Boss b, Entity center) {
		boolean dead = b.maxHp > 0 && b.curHp == 0;
		if (b.liveAttunement != null && !dead) setAttunement(b, b.liveAttunement, "Schild");
		if (b.demon) {
			if (!dead && b.once.add("demon")) {
				debug("Dämon " + demonName(b) + " von " + b.owner + " (Mob " + (b.mobId >= 0 && mc.level.getEntity(b.mobId) != null
						? mc.level.getEntity(b.mobId).getClass().getSimpleName() : "nicht gefunden") + ", Attunement " + b.liveAttunement + ")");
				if (on(SlayerOptions.BLAZE_DEMONS)) {
					alert(SlayerOptions.BLAZE_DEMONS_POPUP, "demon" + b.plateId, Lang.t("hypixelslayer.boss_helper.demon") + demonName(b).toUpperCase(Locale.ROOT),
							b.liveAttunement != null ? daggerHint(mc, b.liveAttunement) : Lang.t("hypixelslayer.boss_helper.immune"), SlayerOptions.alertColor(SlayerOptions.BLAZE_DEMONS_COLOR, 0xFF4D5E), true);
				}
			}
			return;
		}

		AABB area = center.getBoundingBox().inflate(25, 10, 25);
		for (Entity e : mc.level.getEntities(center, area)) {
			String t = text(e);
			if (t.isEmpty()) continue;
			Matcher m = PILLAR.matcher(t);
			if (m.find()) {
				// Hypixel-Schild "7s 8 hits" sauber als "7 s · 8 Hits"
				String pillar = m.group(1) + " s · " + m.group(2) + Lang.t("hypixelslayer.boss_helper.hits");
				pillars.put(e.getId(), pillar);
				if (on(SlayerOptions.BLAZE_PILLAR)) alert(SlayerOptions.BLAZE_PILLAR_POPUP, "pillar" + e.getId(), Lang.t("hypixelslayer.boss_helper.fire_pillar"), pillar, SlayerOptions.alertColor(SlayerOptions.BLAZE_PILLAR_COLOR, 0xFF8A00), true);
			}
		}
	}

	private static String demonName(Boss b) {
		return b.plateName.toUpperCase(Locale.ROOT).contains("QUAZII") ? "Quazii" : "Typhoeus";
	}

	/** Lebende eigene Dämonen (für Anzeige und HUD). */
	private static List<Boss> ownDemons() {
		List<Boss> out = new ArrayList<>();
		for (Boss o : bosses.values()) {
			if (o.demon && o.relevant && isOwn(o) && o.curHp != 0) out.add(o);
		}
		return out;
	}

	private static void setAttunement(Boss b, String att, String source) {
		if (att.equals(b.attunement)) return;
		debug("Attunement: " + (b.demon ? demonName(b) + " " : "") + att + " (" + source + (b.attHits >= 0 ? ", " + b.attHits + " Hits" : "") + ")");
		b.attunement = att;
		if (!on(SlayerOptions.BLAZE_DAGGER)) return;
		String who = b.demon ? demonName(b).toUpperCase(Locale.ROOT) + " · " : "";
		if (!SlayerConfig.active(SlayerOptions.BLAZE_DAGGER_POPUP)) return;
		alertAlways(who + att, daggerHint(Minecraft.getInstance(), att), SlayerOptions.alertColor(SlayerOptions.BLAZE_DAGGER_COLOR, attColor(att)));
	}

	/** Untertitel der Attunement-Meldung: "Pyrochaos Dagger · Modus Ashen" (dein Dagger aus dem Inventar). */
	private static String daggerHint(Minecraft mc, String att) {
		String d = mc.player != null ? daggerText(mc, att).replace(Lang.t("hypixelslayer.boss_helper.switch_mode"), "") : dagger(att);
		return d + " · " + Lang.t("hypixelslayer.boss_helper.mode") + cap(att);
	}

	/**
	 * Zeile unter dem Fadenkreuz: "SPIRIT · 4 Hits" (Dämonen mit Namen davor, "IMMUN" wenn man ihn
	 * gerade nicht treffen kann).
	 */
	private static void attunementLine(Minecraft mc, Boss b, List<String> texts, List<Integer> colors) {
		String who = b.demon ? demonName(b).toUpperCase(Locale.ROOT) + ": " : "";
		String att = b.liveAttunement != null ? b.liveAttunement : b.attunement;
		if (b.liveAttunement == null && b.stack.contains("IMMUNE")) {
			texts.add(who + Lang.t("hypixelslayer.boss_helper.immune"));
			colors.add(0xFF9AA4B2);
			return;
		}
		if (att == null) return;
		// Nur Modus und Treffer, ohne Waffennamen: "SPIRIT · 4 Hits"
		StringBuilder line = new StringBuilder(who).append(att);
		if (b.attHits >= 0) line.append(" · ").append(hits(b.attHits));
		texts.add(line.toString());
		colors.add(0xFF000000 | attColor(att));
	}

	/**
	 * Passender Dagger aus deinem Inventar, z. B. "Deathripper Dagger" – mit Hinweis, wenn er im falschen Modus steht
	 * (Beschreibung "Attuned: Crystal", gemessen 2026-12-10). Ohne Dagger im Inventar: die Namen der passenden Reihe.
	 */
	private static String daggerText(Minecraft mc, String att) {
		boolean needFire = att.equals("ASHEN") || att.equals("AURIC");
		var inv = mc.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty()) continue;
			String name = s.getHoverName().getString();
			boolean fire = name.contains("Firedust") || name.contains("Kindlebane") || name.contains("Pyrochaos");
			boolean twilight = name.contains("Twilight") || name.contains("Mawdredge") || name.contains("Deathripper");
			if (needFire ? !fire : !twilight) continue;
			// Reforge (z. B. "Fabled") weglassen: nur "<Name> Dagger"
			String[] words = name.trim().split("\\s+");
			String shortName = words.length >= 2 ? words[words.length - 2] + " " + words[words.length - 1] : name;
			String mode = null;
			for (String l : io.github.virtualplaygroundv1.hypixelslayer.client.slayer.RngMeter.loreLines(s)) {
				if (l.trim().startsWith("Attuned:")) mode = l.trim().substring(8).trim().toUpperCase(Locale.ROOT);
			}
			if (mode != null && !mode.equals(att)) return shortName + Lang.t("hypixelslayer.boss_helper.switch_mode");
			return shortName;
		}
		return dagger(att);
	}

	/** Debug: Name und Beschreibung des gehaltenen Daggers einmal ins Log (um später auch den Modus prüfen zu können). */
	private static void logDagger(Minecraft mc) {
		ItemStack held = mc.player.getMainHandItem();
		String name = held.getHoverName().getString();
		boolean dagger = name.contains("Firedust") || name.contains("Kindlebane") || name.contains("Pyrochaos")
				|| name.contains("Twilight") || name.contains("Mawdredge") || name.contains("Deathripper");
		// Kurz: "Waffe: Deathripper Dagger (Modus Crystal)" bei jedem Wechsel von Waffe oder Modus
		String mode = "?";
		if (dagger) {
			for (String l : io.github.virtualplaygroundv1.hypixelslayer.client.slayer.RngMeter.loreLines(held)) {
				if (l.trim().startsWith("Attuned:")) mode = l.trim().substring(8).trim();
			}
		}
		String key = dagger ? name + " (Modus " + mode + ")" : "kein Dagger ('" + name + "')";
		if (key.equals(loggedDagger)) return;
		boolean first = loggedDagger.isEmpty();
		loggedDagger = key;
		if (!first || dagger) debug("Waffe: " + key);
	}

	/** Zuletzt ins Log geschriebene Inferno-Anzeige unter dem Fadenkreuz (nur Änderungen loggen). */
	private static String loggedInfernoLine = "";

	/** Welcher Dagger zu welcher Attunement passt (Firedust Reihe: Ashen/Auric, Twilight Reihe: Spirit/Crystal; vom Spieler bestätigt 2026-12-19). */
	private static String dagger(String att) {
		return att.equals("ASHEN") || att.equals("AURIC") ? "Firedust / Kindlebane / Pyrochaos" : "Twilight / Mawdredge / Deathripper";
	}

	private static int attColor(String att) {
		return switch (att) {
			case "ASHEN" -> 0x9AA4B2;
			case "SPIRIT" -> 0xFFFFFF;
			case "AURIC" -> 0xFFD84D;
			default -> 0x5EEAD4; // CRYSTAL
		};
	}

	// ------------------------------------------------------------------ Revenant Horror

	private static void revenant(Minecraft mc, Boss b, Entity center) {
		String up = b.stack.toUpperCase(Locale.ROOT);
		// Thermonuclear: das Timer-Schild zeigt "Boom! 02:29", der Boss lädt ~6 s auf und nimmt keinen Schaden
		boolean boom = b.stack.contains("Boom!");
		if (boom && !b.boom) {
			debug("Thermonuclear beginnt");
			if (on(SlayerOptions.REV_THERMO)) alert(SlayerOptions.REV_THERMO_POPUP, "thermo" + b.plateId + "_" + System.currentTimeMillis() / 1000, "THERMONUCLEAR!",
					Lang.t("hypixelslayer.boss_helper.explosion_get_away"), SlayerOptions.alertColor(SlayerOptions.REV_THERMO_COLOR, 0xFF4D5E), true);
		}
		b.boom = boom;
		// Gemessen 2026-12-09 (Rev T4): Timer-Schild "ENRAGED 02:13" – nur beim Wechsel melden, nicht alle 10 s erneut
		boolean enraged = up.contains("ENRAGE");
		if (enraged && !b.enraged) {
			debug("Enrage beginnt");
			if (on(SlayerOptions.REV_ENRAGE)) alert(SlayerOptions.REV_ENRAGE_POPUP, "enrage" + b.plateId + "_" + System.currentTimeMillis(), "ENRAGE!", Lang.t("hypixelslayer.boss_helper.boss_deals_more_damage"), SlayerOptions.alertColor(SlayerOptions.REV_ENRAGE_COLOR, 0xFF4D5E), true);
		}
		b.enraged = enraged;
		// Vorwarnung: gemessen 2026-12-09 stand ~6 s vor "ENRAGED" das Timer-Schild auf "Mad 02:19"
		boolean mad = !enraged && MAD.matcher(b.stack).find();
		if (mad && !b.mad) {
			debug("Mad (Enrage kommt gleich)");
			if (SlayerConfig.active(SlayerOptions.REV_ENRAGE_WARN)) alert(SlayerOptions.REV_ENRAGE_WARN_POPUP, "mad" + b.plateId + "_" + System.currentTimeMillis(),
					Lang.t("hypixelslayer.boss_helper.enrage_soon"), Lang.t("hypixelslayer.boss_helper.boss_will_deal_more_damage"), SlayerOptions.alertColor(SlayerOptions.REV_ENRAGE_WARN_COLOR, 0xFFB547), true);
		} else if (!mad && b.mad) {
			debug("Mad vorbei" + (enraged ? ", Enrage" : ""));
		}
		b.mad = mad;
		// TNT: Hypixel nutzt einen Rüstungsständer mit TNT auf dem Kopf (Explosive Assault)
		AABB area = center.getBoundingBox().inflate(16, 10, 16);
		for (Entity e : mc.level.getEntities(center, area)) {
			boolean isTnt = e instanceof PrimedTnt || (e instanceof FallingBlockEntity f && f.getBlockState().is(Blocks.TNT))
					|| (e instanceof ArmorStand s && s.getItemBySlot(EquipmentSlot.HEAD).is(Items.TNT));
			if (!isTnt) continue;
			tnt.put(e.getId(), e instanceof PrimedTnt p ? p.getFuse() : -1);
			if (on(SlayerOptions.REV_TNT) && e.distanceToSqr(mc.player) < 6 * 6) {
				alert(SlayerOptions.REV_TNT_POPUP, "tnt_" + System.currentTimeMillis() / 8000, "TNT!", Lang.t("hypixelslayer.boss_helper.dodge"), SlayerOptions.alertColor(SlayerOptions.REV_TNT_COLOR, 0xFF4D5E), true);
			}
		}
	}

	// ------------------------------------------------------------------ Sven Packmaster

	private static void sven(Minecraft mc, Boss b, Entity center) {
		// 0.28: Welpen heißen jetzt "Warrior/Ranger/Howling/Explosive Wolf" (T1–T4: Alpha Chief Pups ab 50 % HP,
		// T5: vier Alpha Chiefs von Anfang an, bis ~25 m entfernt). Jeder trägt ein eigenes "… SLAYER BOSS"-Schild.
		long now = System.currentTimeMillis();
		Entity bossMob = b.mobId >= 0 ? mc.level.getEntity(b.mobId) : null;
		// Gemessen 2026-12-08 (T5, 58 von 61 Fällen): Beim Besetzen wird der Boss unsichtbar und steht exakt (0,0 m) im
		// besetzten Chief; sein Namensschild wandert mit, d. h. der Chief-Stapel enthält dann "Packmaster Soul".
		boolean bossInvisible = bossMob != null && bossMob.isInvisible();
		AABB area = center.getBoundingBox().inflate(b.t5 ? 30 : 15, 8, b.t5 ? 30 : 15);
		StringBuilder names = new StringBuilder();
		Map<Integer, String> chiefs = new LinkedHashMap<>();
		int possessed = -1;
		String possessedName = null;
		double possessedDist = Double.MAX_VALUE;
		double nearest = Double.MAX_VALUE;
		for (Entity e : mc.level.getEntities(center, area)) {
			String t = text(e);
			Matcher cm = SVEN_CHIEF.matcher(t);
			if (!cm.find() || !t.contains("❤") || t.matches(".*\\s0/[\\d.,]+[kKmM]?❤.*")) continue;
			String stack = plateStack(mc, e);
			if (b.owner != null && !stack.contains(b.owner + "'")) continue; // Chiefs anderer Spieler
			pups++;
			if (names.length() > 0) names.append(", ");
			names.append(cm.group(1));
			Entity mob = findMob(mc, e, Type.SVEN, false);
			if (mob == null) continue;
			chiefs.put(mob.getId(), cm.group(1));
			if (b.t5 && bossMob != null) nearest = Math.min(nearest, mob.distanceTo(bossMob));
			if (!b.t5 || !bossInvisible) continue;
			// Gemessen: der besetzte Chief steht immer bei 0,0 m; Nachbarn kamen bis 0,7 m heran → eng (0,3 m) und den nächsten nehmen.
			// Das Namensschild taugt nicht als Signal: es landet auch im Stapel eines Chiefs, der nur daneben steht.
			double d = mob.distanceTo(bossMob);
			if (d < 0.3 && d < possessedDist) {
				possessed = mob.getId();
				possessedName = cm.group(1);
				possessedDist = d;
			}
		}
		// Gemessen 2026-12-08: Timer-Schild "Protected (25%) 7 03:47" = 25 % Resistenz je lebendem Welpen, 7 Bloodfrenzy;
		// T5 nach Chief-Kill "Vulnerable (5s)" – richtiger Chief ohne, falscher mit "Protected (80%)" (+5 Bloodfrenzy)
		int frenzy = -1, pct = 0, vuln = -1;
		Matcher tm = SVEN_TIMER.matcher(b.stack);
		if (tm.find()) {
			if (tm.group(1) != null) vuln = Integer.parseInt(tm.group(1));
			if (tm.group(2) != null) pct = Integer.parseInt(tm.group(2));
			frenzy = tm.group(3) != null ? Integer.parseInt(tm.group(3)) : 0;
		}
		if (frenzy != b.frenzy && frenzy >= 0) debug("Bloodfrenzy " + frenzy + (pct > 0 ? ", Resistenz " + pct + " %" : ""));
		b.frenzy = frenzy;
		String chiefKey = "chiefs:" + names;
		if (b.once.add(chiefKey)) debug("Welpen/Chiefs in der Nähe: " + (names.length() == 0 ? "keine" : names));

		if (!b.t5) {
			b.protPct = pct;
			for (int id : chiefs.keySet()) extraTargets.put(id, C_EXTRA);
		} else {
			if (b.possessedId >= 0 && possessed < 0 && now - b.lastPossDebug > 500) {
				b.lastPossDebug = now;
				debug(String.format(Locale.GERMAN, "Besetzung nicht gesehen: Boss unsichtbar=%s, nächster Chief %.2f m, seit %d ms",
						bossInvisible, nearest, now - b.possessedSeen));
			}
			svenT5(b, chiefs, possessed, possessedName, vuln, pct, now, bossInvisible);
			return;
		}
		boolean prot = pct > 0 || b.stack.contains("Protected") || pups > 0;
		if (prot && !b.protectedPhase) {
			debug("Welpenphase beginnt (" + pups + " Welpen)");
			if (on(SlayerOptions.SVEN_PUPS)) alert(SlayerOptions.SVEN_PUPS_POPUP, "pups" + b.plateId + "_" + System.currentTimeMillis() / 1000, Lang.t("hypixelslayer.boss_helper.pups"),
					Lang.t("hypixelslayer.boss_helper.kill_the_pups_boss_protected"), SlayerOptions.alertColor(SlayerOptions.SVEN_PUPS_COLOR, 0xFFB547), true);
		} else if (!prot && b.protectedPhase) {
			debug("Welpenphase vorbei");
			if (on(SlayerOptions.SVEN_PUPS)) alert(SlayerOptions.SVEN_PUPS_POPUP, "pupsend" + b.plateId + "_" + System.currentTimeMillis() / 1000, Lang.t("hypixelslayer.boss_helper.pups_gone"),
					Lang.t("hypixelslayer.boss_helper.deal_damage_again"), SlayerOptions.alertColor(SlayerOptions.SVEN_PUPS_COLOR, 0x4ADE80), false);
		}
		b.protectedPhase = prot;
	}

	/**
	 * Sven T5 (Packmaster Soul), gemessen 2026-12-08: Alle Chiefs werden ~2 s unsichtbar und tauschen die Plätze, dann
	 * springt der (unsichtbare) Boss in einen Chief. Den besetzten Chief töten → "Vulnerable (5s)", Boss nimmt Schaden.
	 * Einen anderen töten → Spectrerush, "Vulnerable (5s) Protected (80%)", +5 Bloodfrenzy. Das Leben bleibt bei 66 %
	 * und 33 % stehen, bis wieder ein besetzter Chief stirbt; ab 33 % (Polterage) wird nicht mehr besetzt.
	 */
	private static void svenT5(Boss b, Map<Integer, String> chiefs, int possessed, String possessedName, int vuln, int pct, long now,
							   boolean bossInvisible) {
		// Nach einem Kill (verwundbar) steckt der Boss in keinem Chief mehr
		if (vuln >= 0) { possessed = -1; b.killSincePoss = true; }
		if (possessed >= 0) {
			// Derselbe Chief ohne Kill dazwischen = dieselbe Besetzung (der Abstand flackert beim Teleport)
			boolean sameAsBefore = possessed == b.lastPossessedId && !b.killSincePoss;
			if (!sameAsBefore) b.killSincePoss = false;
			if (possessed != b.possessedId && !sameAsBefore) {
				debug("Besetzt: " + possessedName + " (Boss " + Format.fixedShort(b.curHp) + ")");
				b.vulnAnnounced = 0; // neue Besetzung → der nächste Kill wird wieder gemeldet
				if (on(SlayerOptions.SVEN_POSSESSED) && isOwn(b)) {
					alert(SlayerOptions.SVEN_POSSESSED_POPUP, "poss" + b.plateId + "_" + possessed, Lang.t("hypixelslayer.boss_helper.kill") + possessedName.toUpperCase(Locale.ROOT) + " WOLF",
							Lang.f("hypixelslayer.boss_helper.the_boss_is_inside_the", possessedName), SlayerOptions.alertColor(SlayerOptions.SVEN_POSSESSED_COLOR, 0x4ADE80), true);
				}
			}
			b.possessedId = possessed;
			b.lastPossessedId = possessed;
			b.possessedName = possessedName;
			b.possessedSeen = now;
		// Solange der Boss unsichtbar bleibt, steckt er noch im Chief, auch wenn der Abstand kurz größer wird
		} else if (b.possessedId >= 0 && (vuln >= 0 || (now - b.possessedSeen > 1500 && !bossInvisible) || !chiefs.containsKey(b.possessedId))) {
			debug("Besetzung beendet (" + (vuln >= 0 ? "verwundbar" : !chiefs.containsKey(b.possessedId) ? "Chief weg" : "Boss wieder sichtbar") + ")");
			b.possessedId = -1;
			b.possessedName = null;
		}
		// Das Schild "Vulnerable (5s)" flackert manchmal kurz weg – dieselbe Verwundbarkeit nur einmal melden
		if (vuln >= 0 && b.vulnerable < 0 && now - b.vulnAnnounced > 6000) {
			b.vulnAnnounced = now;
			boolean wrong = pct > 0;
			debug(wrong ? "Falscher Chief getötet: Spectrerush, Boss " + pct + " % geschützt" : "Richtiger Chief: Boss verwundbar");
			if (on(SlayerOptions.SVEN_POSSESSED) && isOwn(b)) {
				if (wrong) alert(SlayerOptions.SVEN_POSSESSED_POPUP, "wrong" + b.plateId + "_" + now / 3000, Lang.t("hypixelslayer.boss_helper.wrong_chief"),
						Lang.f("hypixelslayer.boss_helper.spectrerush_boss_protected", pct), SlayerOptions.alertColor(SlayerOptions.SVEN_POSSESSED_COLOR, 0xFF4D5E), true);
				else alert(SlayerOptions.SVEN_POSSESSED_POPUP, "vuln" + b.plateId + "_" + now / 3000, Lang.t("hypixelslayer.boss_helper.vulnerable"),
						Lang.t("hypixelslayer.boss_helper.damage_the_boss_now"), SlayerOptions.alertColor(SlayerOptions.SVEN_POSSESSED_COLOR, 0x4ADE80), true);
			}
		}
		b.vulnerable = vuln;
		b.protPct = pct;
		b.protectedPhase = false;
		if (isOwn(b)) ownT5Chiefs.addAll(chiefs.keySet());
		if (!on(SlayerOptions.SVEN_POSSESSED)) {
			for (int id : chiefs.keySet()) extraTargets.put(id, C_EXTRA);
			return;
		}
		for (int id : chiefs.keySet()) {
			extraTargets.put(id, b.possessedId < 0 ? C_EXTRA : id == b.possessedId ? C_GOOD : C_BAD);
		}
		if (b.possessedId >= 0 && isOwn(b)) possessedTarget = b.possessedId;
	}

	private static String t5PhaseText(Boss b) {
		int phase = t5Phase(b);
		String name = switch (phase) {
			case 1 -> Lang.t("hypixelslayer.boss_helper.1_3_possession");
			case 2 -> "2/3 Dematerialization";
			default -> "3/3 Polterage";
		};
		String state = b.vulnerable >= 0 ? (b.protPct > 0 ? Lang.t("hypixelslayer.boss_helper.wrong_chief_2") + b.protPct + " %"
				: Lang.t("hypixelslayer.boss_helper.vulnerable_2") + b.vulnerable + " s")
				: b.possessedName != null ? Lang.t("hypixelslayer.boss_helper.in") + b.possessedName
				: phase == 3 ? Lang.t("hypixelslayer.boss_helper.damage") : Lang.t("hypixelslayer.boss_helper.choosing_chief");
		return name + " · " + state;
	}

	/** T5-Phase aus dem Leben: 1 = über 66 %, 2 = Dematerialization (bis 33 %), 3 = Polterage. */
	private static int t5Phase(Boss b) {
		if (b.maxHp <= 0 || b.curHp < 0) return 1;
		double pct = b.curHp * 100.0 / b.maxHp;
		return pct > 66.5 ? 1 : pct > 33.5 ? 2 : 3;
	}

	/** Alle Schilder direkt über/unter einem Namensschild. */
	private static String plateStack(Minecraft mc, Entity plate) {
		AABB box = new AABB(plate.getX() - 0.8, plate.getY() - 4, plate.getZ() - 0.8, plate.getX() + 0.8, plate.getY() + 1.5, plate.getZ() + 0.8);
		StringBuilder sb = new StringBuilder(text(plate));
		for (Entity e : mc.level.getEntities(plate, box)) {
			String t = text(e).trim();
			if (!t.isEmpty()) sb.append(" | ").append(t);
		}
		return sb.toString();
	}

	// ------------------------------------------------------------------ Tarantula Broodfather

	private static void tarantula(Minecraft mc, Boss b, Entity mob, Entity center) {
		AABB area = center.getBoundingBox().inflate(16, 8, 16);
		int eggsBefore = b.eggs;
		Set<Integer> ownEggs = new HashSet<>();
		// Alle Ständer, die zu einem eigenen Ei gehören (ein Ei besteht aus 2 oder 3 Ständern nebeneinander)
		List<Entity> eggStands = new ArrayList<>();
		b.companions.clear();
		for (Entity e : mc.level.getEntities(center, area)) {
			if (e == mob) continue;
			String t = Sidebar.entityText(e);
			// T5: der Boss besteht aus mehreren Spinnen – Phase 1 zwei übereinander, Phase 2 "Grumm" und "Dinnerbone"
			// (verkehrt herum). Die sichtbaren gehören zur Markierung, das unsichtbare Treffer-Mob in der Mitte nicht.
			if (e instanceof Spider && mob != null && !e.isInvisible()) {
				String name = e.hasCustomName() && e.getCustomName() != null ? e.getCustomName().getString() : "";
				boolean twin = (name.equals("Grumm") || name.equals("Dinnerbone")) && e.distanceToSqr(mob) < 3 * 3;
				boolean stacked = horizontalDistSqr(e, mob) < 0.8 * 0.8 && Math.abs(e.getY() - mob.getY()) < 3;
				if (twin || stacked) {
					b.companions.add(e.getId());
					continue;
				}
			}
			// Kleine Spinnen in Boss-Nähe
			if (e instanceof Spider && e.distanceToSqr(center) < 10 * 10 && on(SlayerOptions.TARA_SPIDERS)) {
				extraTargets.put(e.getId(), C_EXTRA);
			}
			// Eier: Schild mit "Egg", Rüstungsständer mit Kopf. Gemessen (T5): die eigenen liegen im Ring 3–10 m um den
			// Boss. Weiter weg bzw. näher an einem fremden Tarantula = fremde Eier (die lösten falsche Meldungen aus).
			boolean egg = t.contains("Egg");
			if (!egg && e instanceof ArmorStand stand && t.isEmpty()) {
				ItemStack head = stand.getItemBySlot(EquipmentSlot.HEAD);
				egg = !head.isEmpty() && (itemId(head).contains("egg") || head.is(Items.PLAYER_HEAD));
			}
			if (!egg) continue;
			double d = e.distanceTo(center);
			if (d < 2.5 || d > 10.5 || nearestBoss(mc, e, Type.TARANTULA) != b) continue;
			// Ein Ei besteht aus 2 oder 3 Rüstungsständern dicht nebeneinander (gemessen T5: 4 Eier = 8, 9 oder 12 Ständer).
			// Liegt ein Ständer unter 0,9 Blöcken neben einem schon gefundenen (Eier liegen mindestens 1 Block auseinander), gehört er zum selben Ei und zählt nicht extra.
			boolean sameEgg = false;
			for (Entity other : eggStands) {
				if (horizontalDistSqr(e, other) < 0.9 * 0.9 && Math.abs(e.getY() - other.getY()) < 2) {
					sameEgg = true;
					break;
				}
			}
			eggStands.add(e);
			if (!sameEgg) ownEggs.add(e.getId());
		}
		eggEntities.addAll(ownEggs);
		if (ticks % 4 == 0) {
			eggBlocks.clear();
			BlockPos c = center.blockPosition();
			BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
			for (int dx = -12; dx <= 12; dx++) {
				for (int dz = -12; dz <= 12; dz++) {
					for (int dy = -4; dy <= 4; dy++) {
						p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
						BlockState s = mc.level.getBlockState(p);
						if (s.is(Blocks.TURTLE_EGG) || s.is(Blocks.DRAGON_EGG) || s.is(Blocks.SNIFFER_EGG) || s.is(Blocks.FROGSPAWN)) eggBlocks.add(p.immutable());
					}
				}
			}
		}
		int eggs = ownEggs.size() + eggBlocks.size();
		b.eggs = eggs;
		if (eggs > eggsBefore) {
			StringBuilder what = new StringBuilder();
			for (int id : ownEggs) {
				Entity e = mc.level.getEntity(id);
				if (e == null) continue;
				what.append(" | ").append(e.getClass().getSimpleName()).append(" '").append(text(e)).append("'");
				if (e instanceof LivingEntity le && !le.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) what.append(" Kopf=").append(itemId(le.getItemBySlot(EquipmentSlot.HEAD)));
				what.append(" ").append(Math.round(e.distanceTo(center))).append("m @").append(String.format(java.util.Locale.ROOT, "%.1f/%.1f/%.1f", e.getX(), e.getY(), e.getZ()));
			}
			debug("Eier: " + eggs + " (Ständer " + eggStands.size() + ", Blöcke " + eggBlocks.size() + ")" + what);
		}
		// Eine Eier-Welle hat 8–12 Eier: erst ab 4 melden (einzelne Köpfe in der Nähe sind keine Eier-Phase)
		if (eggs == 0) b.eggAlerted = false;
		if (eggs >= 4 && !b.eggAlerted && on(SlayerOptions.TARA_EGGS)) {
			b.eggAlerted = true;
			alert(SlayerOptions.TARA_EGGS_POPUP, "eggs" + b.plateId + "_" + System.currentTimeMillis(), Lang.t("hypixelslayer.boss_helper.kill_eggs"), "", SlayerOptions.alertColor(SlayerOptions.TARA_EGGS_COLOR, 0xFF8A00), true);
		}
	}

	// ------------------------------------------------------------------ Riftstalker Bloodfiend

	/** Kopf-Textur des Blood Ichor (Hash aus der textures.minecraft.net-URL, Quelle: SkyHanni-REPO Skulls.json). */
	private static final String ICHOR_TEXTURE = "c0340923a6de4825a176813d133503eff186db0896e32b6704928c2a2bf68422";
	/** Kopf-Textur der Killer Spring (SkyHanni-REPO Skulls.json, KILLER_SPRING). */
	private static final String SPRING_TEXTURE = "77f7a7bc8ac86f23ca7bf98afeb76960227e1832fe209a3026f6ceb8bde74f54";
	private static final Pattern TEXTURE_HASH = Pattern.compile("texture/([0-9a-f]+)");
	/** Rüstungsständer-ID → Kopf-Textur-Hash ("" = andere/keine), nur einmal auslesen. */
	private static final Map<Integer, String> textureCache = new HashMap<>();
	/** Blood Ichors der relevanten Bosse in diesem Tick (für Linie und Rahmen). */
	private static final List<Integer> ichors = new ArrayList<>();
	/** Killer Springs der relevanten Bosse in diesem Tick. */
	private static final List<Integer> springs = new ArrayList<>();
	/** Stonewrath: lebende Clotgoyles und Kadaver (Clotgoyle mit 0 Leben). Positiv = Körper (Spieler-NPC), negativ = -(Namensschild-ID)-1. */
	private static final List<Integer> clotgoyles = new ArrayList<>();
	private static final List<Integer> cadavers = new ArrayList<>();
	private static final Pattern CLOTGOYLE = Pattern.compile("Clotgoyle ([\\d,]+)/");
	/** Kopf-Texturen an Todesstellen, schon ins Debug-Log geschrieben (um die Kadaver-Textur später fest einzutragen). */
	private static final Set<String> loggedCadaverTex = new HashSet<>();

	private record DeathSpot(Vec3 pos, long time) {}

	/** Nächster Bloodfiend (egal wem er gehört) zu einem Objekt – so werden Ichor, Springs, Clotgoyles dem richtigen Boss zugeordnet. */
	private static Boss nearestVampire(Minecraft mc, Entity e) {
		Boss best = null;
		double bestD = Double.MAX_VALUE;
		for (Boss o : bosses.values()) {
			if (o.type != Type.VAMPIRE) continue;
			Entity c = o.mobId >= 0 ? mc.level.getEntity(o.mobId) : null;
			if (c == null) c = mc.level.getEntity(o.plateId);
			if (c == null) continue;
			double d = c.distanceToSqr(e);
			if (d < bestD) {
				bestD = d;
				best = o;
			}
		}
		return best;
	}

	private static String fmt(Vec3 v) {
		return String.format(Locale.ROOT, "%.1f %.1f %.1f", v.x, v.y, v.z);
	}
	/** Leben aus der Aktionsleiste ("20/40❤"), -1 = unbekannt. */
	private static int playerHearts = -1;
	private static long playerHeartsAt = 0;
	private static long lastActionBarLog = 0;
	private static long lastHealthLog = 0;
	private static long lastHealAlert = 0;
	private static final Pattern ACTION_HEARTS = Pattern.compile("([\\d,]+)/([\\d,]+)❤");

	/**
	 * Großer Bildschirm-Titel/Untertitel. Debug: während eines eigenen Boss-Kampfs ins Log, um z. B. die Anweisung der
	 * Vampire-Fähigkeit Impel zu messen (fehlgeschlagen = "You failed to complete an impel!", 5 ❤ Schaden).
	 */
	public static void onTitle(net.minecraft.network.chat.Component text, boolean subtitle) {
		if (text == null || !SlayerConfig.get(SlayerOptions.DEBUG)) return;
		boolean relevant = false;
		for (Boss b : bosses.values()) relevant |= b.relevant;
		if (!relevant) return;
		String clean = Sidebar.clean(text.getString()).trim();
		if (!clean.isEmpty()) debug((subtitle ? "Untertitel: '" : "Titel: '") + clean + "'");
	}

	/** Aktionsleiste (über der Hotbar): Leben des Spielers mitlesen, im Rift für die Heilen-Warnung. */
	public static void onActionBar(net.minecraft.network.chat.Component message, boolean overlay) {
		if (!overlay) return;
		String clean = Sidebar.clean(message.getString());
		Matcher m = ACTION_HEARTS.matcher(clean);
		boolean vamp = false;
		for (Boss b : bosses.values()) vamp |= b.relevant && b.type == Type.VAMPIRE;
		if (m.find()) {
			try {
				playerHearts = Integer.parseInt(m.group(1).replace(",", ""));
				playerHeartsAt = System.currentTimeMillis();
			} catch (NumberFormatException ignored) {}
		}
		// Im Vampire-Kampf die Aktionsleiste alle 10 s ins Debug-Log (um das Format im Rift zu prüfen)
		if (vamp && SlayerConfig.get(SlayerOptions.DEBUG) && System.currentTimeMillis() - lastActionBarLog > 10_000) {
			lastActionBarLog = System.currentTimeMillis();
			debug("Aktionsleiste: '" + clean + "' → Leben " + playerHearts);
		}
	}

	/** Hash der Kopf-Textur eines Items (Spielerkopf), null wenn keine. */
	private static String skullTexture(ItemStack stack) {
		if (stack.isEmpty()) return null;
		net.minecraft.world.item.component.ResolvableProfile profile = stack.get(net.minecraft.core.component.DataComponents.PROFILE);
		if (profile == null) return null;
		for (com.mojang.authlib.properties.Property p : profile.partialProfile().properties().get("textures")) {
			try {
				String json = new String(java.util.Base64.getDecoder().decode(p.value()), java.nio.charset.StandardCharsets.UTF_8);
				Matcher m = TEXTURE_HASH.matcher(json);
				if (m.find()) return m.group(1);
			} catch (IllegalArgumentException ignored) {}
		}
		return null;
	}

	/** Kopf-Textur-Hash eines Rüstungsständers ("" = keine bekannte), zwischengespeichert. */
	private static String standTexture(ArmorStand stand) {
		String cached = textureCache.get(stand.getId());
		if (cached != null) return cached;
		ItemStack head = stand.getItemBySlot(EquipmentSlot.HEAD);
		if (head.isEmpty()) return ""; // Ausrüstung kommt manchmal erst nach dem Spawn: noch nicht merken
		String hash = skullTexture(head);
		if (hash == null) hash = "";
		textureCache.put(stand.getId(), hash);
		return hash;
	}

	private static void vampire(Minecraft mc, Boss b, Entity center) {
		String up = b.stack.toUpperCase(Locale.ROOT);
		long t = System.currentTimeMillis();
		// Blood Ichor: Rüstungsständer mit Ichor-Kopf bis 20 Blöcke um den Boss. Nur das echte Ichor meldet,
		// nicht der Text "ICHOR 1.8s" im Namensschild (kam schon beim Spawn, ohne dass ein Ichor erschien, Test 2026-12-16).
		// Killer Spring: ebenso über die Kopf-Textur ("KILLER SPRING 14.6s" im Schild ist nur der Countdown)
		if (textureCache.size() > 500) textureCache.clear();
		// Test 2026-12-16 (17:28): Ichor, Clotgoyles und 6 Springs gleichzeitig gemeldet, ohne dass das eigene Schild sie ansagte
		// (vermutlich die eines fremden Bosses). Echte kamen immer mit Ansage: "CLOTTING 1.0s" vor den Clotgoyles,
		// "KILLER SPRING 14.6s" mit dem Spring. Darum nur melden, wenn das Schild es in den letzten 10 s zeigte.
		if (up.contains("ICHOR")) b.ichorWordAt = t;
		if (up.contains("KILLER SPRING")) b.springWordAt = t;
		if (up.contains("CLOTTING") || up.contains("STONEWRATH")) b.clotWordAt = t;
		// Schon erkannte bleiben erkannt, auch wenn die Ansage verschwindet
		boolean ichorAnnounced = b.ichorUp || t - b.ichorWordAt < 10_000, springAnnounced = b.springUp || t - b.springWordAt < 10_000;
		boolean clotAnnounced = b.clotUp || t - b.clotWordAt < 10_000;
		boolean ichorNow = false, springNow = false;
		b.deathSpots.removeIf(s -> t - s.time() > 40_000);
		Set<Integer> aliveNow = new HashSet<>();
		List<ArmorStand> heads = new ArrayList<>();
		for (ArmorStand stand : mc.level.getEntitiesOfClass(ArmorStand.class, center.getBoundingBox().inflate(20))) {
			String tex = standTexture(stand);
			// Ohne Ansage: weder melden noch als Kadaver-Kopf zählen
			if ((ICHOR_TEXTURE.equals(tex) && !ichorAnnounced) || (SPRING_TEXTURE.equals(tex) && !springAnnounced)) continue;
			if (ICHOR_TEXTURE.equals(tex)) {
				// Mehrere Bloodfiends nebeneinander: Ichor/Spring gehört dem nächsten Boss (Test 3: Ichor eines fremden Bosses gemeldet)
				if (nearestVampire(mc, stand) != b) continue;
				ichorNow = true;
				ichors.add(stand.getId());
			} else if (SPRING_TEXTURE.equals(tex)) {
				if (nearestVampire(mc, stand) != b) continue;
				springNow = true;
				springs.add(stand.getId());
			} else if (!tex.isEmpty()) {
				heads.add(stand);
			} else if (stand.hasCustomName() && stand.getCustomName() != null) {
				// Stonewrath #1: "Clotgoyle 70/70❤" über einem Spieler-NPC
				Matcher cm = CLOTGOYLE.matcher(Sidebar.clean(stand.getCustomName().getString()));
				if (cm.find() && nearestVampire(mc, stand) == b && clotAnnounced) {
					int hp = Integer.parseInt(cm.group(1).replace(",", ""));
					int body = clotBody(mc, stand, b.mobId);
					Entity be = mc.level.getEntity(body >= 0 ? body : -body - 1);
					Vec3 pos = be != null ? be.position() : stand.position();
					if (hp > 0) {
						clotgoyles.add(body);
						aliveNow.add(stand.getId());
						b.clotLast.put(stand.getId(), pos);
					}
				}
			}
		}
		// Gestorbene Clotgoyles (Schild weg oder 0 Leben): dort liegt danach der Kadaver
		for (Iterator<Map.Entry<Integer, Vec3>> it = b.clotLast.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<Integer, Vec3> e = it.next();
			if (aliveNow.contains(e.getKey())) continue;
			b.deathSpots.add(new DeathSpot(e.getValue(), t));
			debug("Clotgoyle tot bei " + fmt(e.getValue()));
			it.remove();
		}
		// Kadaver: Rüstungsständer mit Kopf an einer Todesstelle. Die Textur wird gelernt und ins Log geschrieben.
		for (ArmorStand stand : heads) {
			String tex = standTexture(stand);
			boolean known = false;
			{
				for (DeathSpot s : b.deathSpots) {
					if (Math.hypot(stand.getX() - s.pos().x, stand.getZ() - s.pos().z) < 1.6 && Math.abs(stand.getY() - s.pos().y) < 3) {
						known = true;
						if (loggedCadaverTex.add(tex)) debug("Kopf an Todesstelle (Kadaver?), Textur: " + tex);
						break;
					}
				}
			}
			if (known && nearestVampire(mc, stand) == b) cadavers.add(-stand.getId() - 1);
		}
		stonewrath(mc, b, up, t);
		if (ichorNow && !b.ichorUp) {
			debug("Blood Ichor erschienen (" + ichors.size() + "), Schild: " + b.stack);
			if (on(SlayerOptions.VAMP_ICHOR)) alert(SlayerOptions.VAMP_ICHOR_POPUP, "ichor" + b.plateId + "_" + t, "ICHOR!",
					Lang.t("hypixelslayer.boss_helper.ichor_spawned_follow_the_line"), SlayerOptions.alertColor(SlayerOptions.VAMP_ICHOR_COLOR, 0xFF4D5E), true);
		}
		b.ichorUp = ichorNow;
		if (springNow && !b.springUp) {
			debug("Killer Spring erschienen (" + springs.size() + "), Schild: " + b.stack);
			if (on(SlayerOptions.VAMP_SPRING)) alert(SlayerOptions.VAMP_SPRING_POPUP, "spring" + b.plateId + "_" + t, "KILLER SPRING!",
					Lang.t("hypixelslayer.boss_helper.destroy_the_spring_follow_the"), SlayerOptions.alertColor(SlayerOptions.VAMP_SPRING_COLOR, 0xFFB547), true);
		}
		b.springUp = springNow;
		// Heilen-Warnung: nur im eigenen Kampf. Im Rift steht das Leben nicht in der Aktionsleiste (Test 2026-12-16: leer),
		// sondern in der normalen Herzleiste: 2 Lebenspunkte = 1 ❤.
		int hearts = playerHearts >= 0 && t - playerHeartsAt < 3_000 ? playerHearts : (int) Math.ceil(mc.player.getHealth() / 2f);
		if (SlayerConfig.get(SlayerOptions.DEBUG) && isOwn(b) && t - lastHealthLog > 10_000) {
			lastHealthLog = t;
			debug("Leben: " + mc.player.getHealth() + " / " + mc.player.getMaxHealth() + " Lebenspunkte → " + hearts + " ❤ (Aktionsleiste " + playerHearts + ")");
		}
		if (isOwn(b) && on(SlayerOptions.VAMP_HEAL) && hearts > 0) {
			int limit = SlayerConfig.getInt(SlayerOptions.VAMP_HEAL_HEARTS);
			// Erst nach etwas Heilen (2 ❤ über der Grenze) und frühestens nach 5 s wieder melden: das Leben springt im Kampf
			// ständig um die Grenze (Test 2026-12-16: 3 Meldungen in 3 s)
			if (hearts <= limit && !b.healAlerted && t - lastHealAlert > 5_000) {
				lastHealAlert = t;
				b.healAlerted = true;
				alert(SlayerOptions.VAMP_HEAL, "heal" + b.plateId + "_" + t, Lang.t("hypixelslayer.boss_helper.heal"),
						Lang.f("hypixelslayer.boss_helper.only_left", hearts), SlayerOptions.alertColor(SlayerOptions.VAMP_HEAL_COLOR, 0xFF4D5E), true);
			} else if (hearts >= limit + 2) {
				b.healAlerted = false;
			}
		}
		// Jede Fähigkeit nur einmal pro Auftreten melden: neu ist sie, wenn sie mindestens 2 s nicht mehr im Schild stand
		// (vorher feste 6/10-s-Fenster – Mania/Twinclaws kamen dadurch doppelt, Test 2026-12-16).
		if (up.contains("TWINCLAWS")) {
			if (t - b.twinSeen > 2_000 && on(SlayerOptions.VAMP_TWINCLAWS))
				alert(SlayerOptions.VAMP_TWINCLAWS_POPUP, "twin" + b.plateId + "_" + t, "TWINCLAWS!", Lang.t("hypixelslayer.boss_helper.use_holy_ice"), SlayerOptions.alertColor(SlayerOptions.VAMP_TWINCLAWS_COLOR, 0x5EEAD4), true);
			b.twinSeen = t;
		}
		boolean stake = b.stack.contains("҉") || (b.maxHp > 0 && b.curHp > 0 && b.curHp <= b.maxHp * 0.2);
		if (stake && on(SlayerOptions.VAMP_STAKE)) alert(SlayerOptions.VAMP_STAKE_POPUP, "stake" + b.plateId, "STAKE!", Lang.t("hypixelslayer.boss_helper.finish_it_with_the_steak"), SlayerOptions.alertColor(SlayerOptions.VAMP_STAKE_COLOR, 0xFF4D5E), true);
		if (up.contains("MANIA")) {
			if (t - b.maniaSeen > 2_000 && on(SlayerOptions.VAMP_ICHOR))
				alert(SlayerOptions.VAMP_ICHOR_POPUP, "mania" + b.plateId + "_" + t, "MANIA!", Lang.t("hypixelslayer.boss_helper.boss_in_mania_careful"), SlayerOptions.alertColor(SlayerOptions.VAMP_ICHOR_COLOR, 0xFFB547), true);
			b.maniaSeen = t;
		}
	}

	/** Körper eines Clotgoyles (Spieler-NPC unter dem Namensschild); ohne Körper das Schild selbst als -(ID)-1. */
	private static int clotBody(Minecraft mc, ArmorStand stand, int bossId) {
		Player best = null;
		double bestD = 1.5;
		for (Player p : mc.level.getEntitiesOfClass(Player.class, stand.getBoundingBox().inflate(1.5, 3, 1.5))) {
			if (p == mc.player || p.getId() == bossId || p.getY() > stand.getY() + 0.5) continue;
			double d = Math.hypot(p.getX() - stand.getX(), p.getZ() - stand.getZ());
			if (d < bestD) {
				bestD = d;
				best = p;
			}
		}
		return best != null ? best.getId() : -stand.getId() - 1;
	}

	/**
	 * Stonewrath (Beschreibung im Spiel): #1 drei Clotgoyles, jeder kostet dich ein Herz, solange er lebt; getötet werden sie
	 * zu Kadavern. #2 Der Boss fliegt hoch und zielt auf dich, nach 2 s ist das Ziel fest – raus aus dem Ziel, die Explosion
	 * zerstört Kadaver darin. #3 Kurz danach belebt der Boss übrige Kadaver wieder.
	 */
	private static void stonewrath(Minecraft mc, Boss b, String up, long t) {
		if (!on(SlayerOptions.VAMP_STONEWRATH)) return;
		boolean own = isOwn(b);
		boolean clotNow = !clotgoyles.isEmpty();
		if (clotNow && !b.clotUp) {
			debug("Clotgoyles erschienen (" + clotgoyles.size() + "), Schild: " + b.stack);
			if (own) alert(SlayerOptions.VAMP_STONEWRATH_POPUP, "clot" + b.plateId + "_" + t, "CLOTGOYLES!",
					Lang.t("hypixelslayer.boss_helper.kill_them_all_each_drains"),
					SlayerOptions.alertColor(SlayerOptions.VAMP_STONEWRATH_COLOR, 0xC77DFF), true);
		}
		b.clotUp = clotNow;
		Entity mob = b.mobId >= 0 ? mc.level.getEntity(b.mobId) : null;
		if (up.contains("STONEWRATH")) {
			if (t - b.stoneSeen > 2_000) {
				// neues Auftreten: Countdown ("STONEWRATH 3.0s"), danach fliegt der Boss hoch und zielt 2 s auf dich
				debug("Stonewrath, Kadaver: " + cadavers.size() + ", Schild: " + b.stack);
				b.stoneGroundY = Double.POSITIVE_INFINITY;
				b.flyStart = 0;
				b.countdownEnd = 0;
				b.lockAlerted = false;
				if (own) alert(SlayerOptions.VAMP_STONEWRATH_POPUP, "stone" + b.plateId + "_" + t, "STONEWRATH!",
						cadavers.isEmpty() ? Lang.t("hypixelslayer.boss_helper.boss_is_about_to_aim")
								: Lang.t("hypixelslayer.boss_helper.stand_by_the_cadavers"),
						SlayerOptions.alertColor(SlayerOptions.VAMP_STONEWRATH_COLOR, 0xB0B0B0), true);
			}
			b.stoneSeen = t;
			// Boden = tiefste Höhe während des Countdowns (der kleine SPECTRAL-Sprung zählt so nicht als Abflug, Test 3)
			if (mob != null) b.stoneGroundY = Math.min(b.stoneGroundY, mob.getY());
		}
		if (Double.isNaN(b.stoneGroundY)) return;
		boolean ground = b.stoneGroundY != Double.POSITIVE_INFINITY;
		if (SlayerConfig.get(SlayerOptions.DEBUG) && mob != null && ground && t - b.lastHeightLog >= 250) {
			b.lastHeightLog = t;
			debug("Stonewrath: Bosshöhe " + String.format(Locale.ROOT, "%+.1f", mob.getY() - b.stoneGroundY)
					+ (b.countdownEnd > 0 ? " (" + (t - b.countdownEnd) + " ms nach Countdown)" : " (Countdown)"));
		}
		if (up.contains("STONEWRATH")) return;
		if (b.countdownEnd == 0) {
			b.countdownEnd = t;
			debug("Stonewrath: Countdown vorbei");
		}
		if (b.flyStart == 0) {
			boolean risen = mob != null && ground && mob.getY() > b.stoneGroundY + 2.5;
			// Ersatz, falls der Boss nicht zu sehen ist oder nicht steigt
			if (risen || t - b.countdownEnd > 1_500) {
				b.flyStart = risen ? t : b.countdownEnd + 500;
				debug("Stonewrath: Boss fliegt (" + (risen ? "Höhe" : "geschätzt") + ", " + (b.flyStart - b.countdownEnd) + " ms nach Countdown)");
			}
		}
		if (b.flyStart > 0 && !b.lockAlerted && t - b.flyStart >= 2_000) {
			b.lockAlerted = true;
			if (own) alert(SlayerOptions.VAMP_STONEWRATH_POPUP, "lock" + b.plateId + "_" + t, Lang.t("hypixelslayer.boss_helper.move"),
					Lang.t("hypixelslayer.boss_helper.target_locked_get_out_of"),
					SlayerOptions.alertColor(SlayerOptions.VAMP_STONEWRATH_COLOR, 0xB0B0B0), true);
		}
		// Höhe noch etwas weiter loggen (Explosion/Landung), dann Phase beenden
		if (t - b.countdownEnd > 8_000) b.stoneGroundY = Double.NaN;
	}

	// ------------------------------------------------------------------ Chat

	/** Chat-Signale (falls Hypixel Phasen auch im Chat meldet). */
	public static void onChat(String clean) {
		boolean any = false;
		for (Boss b : bosses.values()) any |= b.relevant;
		if (!any) return;
		// Blaze: "Strike using the ASHEN attunement on your dagger!" – nur noch als Ersatz, falls das Schild fehlt.
		// Keine "Falsche Waffe"-Meldung mehr: Hypixel schickt sie verzögert (oft nach dem Wechsel), das hat verwirrt (Test 2026-12-10).
		Matcher strike = STRIKE.matcher(clean);
		if (strike.find() && on(SlayerOptions.BLAZE_DAGGER)) {
			String att = strike.group(1);
			for (Boss b : bosses.values()) if (b.type == Type.INFERNO && isOwn(b) && b.attunement == null) setAttunement(b, att, "Chat");
		}
		// Thermonuclear und Enrage nur noch über das Timer-Schild ("Boom! 02:29", "ENRAGED 02:13"): Hypixel schreibt dazu
		// nichts in den Chat (in keinem Log gefunden), die Chat-Suche löste nur bei Spieler-Nachrichten wie "enraged" aus.
	}

	// ------------------------------------------------------------------ Meldungen

	/** "1 Hit", "4 Hits". */
	private static String hits(int n) {
		return n + (n == 1 ? " Hit" : " Hits");
	}

	private static boolean on(Option o) {
		return SlayerConfig.get(o);
	}

	/** Meldung einmal pro Schlüssel (innerhalb einer Minute). Popup der Hilfe aus → keine Meldung. */
	private static void alert(Option popup, String key, String title, String sub, int color, boolean urgent) {
		if (!SlayerConfig.active(popup)) return;
		if (recentAlerts.containsKey(key)) return;
		recentAlerts.put(key, System.currentTimeMillis());
		alertAlways(title, sub, color);
		if (urgent) debug("Meldung: " + title + ": " + sub);
	}

	private static void alertAlways(String title, String sub, int color) {
		AlertHud.show(title, sub, color);
		if (SlayerConfig.get(SlayerOptions.BH_SOUND)) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.6f));
		}
	}

	// ------------------------------------------------------------------ Anzeige unter dem Fadenkreuz

	/** Dauerhafte Hinweise unter dem Fadenkreuz (Hits, Dagger, Beacon-Countdown, Laser, Feuersäule). */
	public static void extractCenter(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.screen() != null) return;
		List<String> texts = new ArrayList<>();
		List<Integer> colors = new ArrayList<>();
		long now = System.currentTimeMillis();
		Boss b = primary();
		if (b != null) {
			if (b.type == Type.VOIDGLOOM) {
				if (on(SlayerOptions.EMAN_BEACON)) {
					for (long since : beacons.values()) {
						double left = Math.max(0, (BEACON_MS - (now - since)) / 1000.0);
						texts.add("BEACON " + String.format(Format.locale(), "%.1f s", left));
						colors.add(0xFFFF2E4D);
					}
				}
				// Genau eine Phasen-Zeile: Laser (Restzeit) > Schild (Rest-Hits) > Schaden
				String phaseLine = null;
				int phaseColor = 0;
				if (b.laser && on(SlayerOptions.EMAN_LASER)) {
					phaseLine = Lang.t("hypixelslayer.boss_helper.laser_phase_2") + laserLeftText(b, now, "%.1f s");
					phaseColor = 0xFFC77DFF;
				} else if (b.laser) {
					phaseLine = null;
				} else if (b.hits > 0 && on(SlayerOptions.EMAN_HITS)) {
					phaseLine = Lang.t("hypixelslayer.boss_helper.shield_break_2") + hits(b.hits);
					phaseColor = 0xFFE879F9;
				} else if (b.hits <= 0 && b.curHp != 0 && on(SlayerOptions.EMAN_WEAPON)) {
					phaseLine = Lang.t("hypixelslayer.boss_helper.melee_dps_2");
					phaseColor = 0xFF4ADE80;
				}
				if (phaseLine != null) {
					texts.add(phaseLine);
					colors.add(phaseColor);
				}
				if (b.heads > 0 && on(SlayerOptions.EMAN_HEADS)) {
					texts.add(b.heads + Lang.t("hypixelslayer.boss_helper.skulls_2"));
					colors.add(0xFFC77DFF);
				}
			}
			if (b.type == Type.INFERNO) {
				if (on(SlayerOptions.BLAZE_DAGGER)) {
					int from = texts.size();
					attunementLine(mc, b, texts, colors);
					// Dämonen-Phase: jeder Dämon mit eigenem Attunement
					for (Boss d : ownDemons()) if (d != b) attunementLine(mc, d, texts, colors);
					String shown = String.join(" || ", texts.subList(from, texts.size()));
					if (!shown.equals(loggedInfernoLine)) {
						loggedInfernoLine = shown;
						debug("Anzeige: " + (shown.isEmpty() ? "–" : shown));
					}
				}
				if (on(SlayerOptions.BLAZE_PILLAR)) {
					for (String p : pillars.values()) {
						texts.add(Lang.t("hypixelslayer.boss_helper.fire_pillar_2") + p);
						colors.add(0xFFFF8A00);
					}
				}
			}
			if (b.type == Type.REVENANT && b.mad && SlayerConfig.active(SlayerOptions.REV_ENRAGE_WARN)) {
				texts.add(Lang.t("hypixelslayer.boss_helper.enrage_incoming"));
				colors.add(0xFFFFB547);
			}
			if (b.type == Type.REVENANT && on(SlayerOptions.REV_THERMO) && b.boom) {
				texts.add(Lang.t("hypixelslayer.boss_helper.boom_get_away"));
				colors.add(0xFFFF4D5E);
			}
			if (b.type == Type.REVENANT && on(SlayerOptions.REV_TNT)) {
				for (int id : tnt.keySet()) {
					Entity t = mc.level.getEntity(id);
					if (t != null && t.distanceToSqr(mc.player) < 6 * 6) {
						texts.add("TNT!");
						colors.add(0xFFFF4D5E);
						break;
					}
				}
			}
			if (b.type == Type.SVEN && b.t5 && on(SlayerOptions.SVEN_POSSESSED)) {
				if (b.vulnerable >= 0) {
					texts.add(b.protPct > 0 ? Lang.t("hypixelslayer.boss_helper.wrong_chief_boss") + b.protPct + Lang.t("hypixelslayer.boss_helper.protected")
							: Lang.t("hypixelslayer.boss_helper.boss_vulnerable") + b.vulnerable + " s");
					colors.add(b.protPct > 0 ? 0xFFFF4D5E : 0xFF4ADE80);
				} else if (b.possessedName != null) {
					texts.add(Lang.t("hypixelslayer.boss_helper.kill") + b.possessedName.toUpperCase(Locale.ROOT) + " WOLF");
					colors.add(0xFF4ADE80);
				}
			}
			if (b.type == Type.SVEN && on(SlayerOptions.SVEN_PUPS) && b.protectedPhase) {
				texts.add(pups + Lang.t("hypixelslayer.boss_helper.pups_boss_protected"));
				colors.add(0xFFFFB547);
			}
			if (b.type == Type.TARANTULA && on(SlayerOptions.TARA_EGGS) && eggEntities.size() + eggBlocks.size() > 0) {
				texts.add(Lang.t("hypixelslayer.boss_helper.kill_eggs"));
				colors.add(0xFFFF8A00);
			}
			if (b.type == Type.VAMPIRE && on(SlayerOptions.VAMP_TWINCLAWS) && b.stack.toUpperCase(Locale.ROOT).contains("TWINCLAWS")) {
				texts.add("TWINCLAWS: HOLY ICE");
				colors.add(0xFF5EEAD4);
			}
		}
		int cx = g.guiWidth() / 2;
		int y = g.guiHeight() / 2 + 14;
		for (int i = 0; i < texts.size(); i++) {
			Ui.drawCentered(g, mc.font, texts.get(i), Ui.ALERT_SUB, cx, y, colors.get(i), true);
			y += 12;
		}
	}

	// ------------------------------------------------------------------ Phasen-Anzeige (HUD)

	/** Eine Zeile der Phasen-Anzeige. */
	public record Line(String label, String value, int color, boolean title) {
		public Line(String label, String value, int color) {
			this(label, value, color, false);
		}
	}

	/** Wichtigster Boss: dein eigener, sonst der nächste relevante. */
	private static Boss primary() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return null;
		Boss best = null, ownDemon = null;
		double bestD = Double.MAX_VALUE;
		for (Boss b : bosses.values()) {
			if (!b.relevant) continue;
			if (isOwn(b)) {
				// Eigener Boss zuerst; die Dämonen nur, solange der Boss selbst weg ist (bzw. tote Dämonen-Schilder gar nicht)
				if (!b.demon) return b;
				if (b.curHp != 0 && ownDemon == null) ownDemon = b;
				continue;
			}
			Entity plate = mc.level.getEntity(b.plateId);
			double d = plate != null ? plate.distanceToSqr(mc.player) : Double.MAX_VALUE;
			if (d < bestD) {
				bestD = d;
				best = b;
			}
		}
		return ownDemon != null ? ownDemon : best;
	}

	/** Dein eigener Boss (ohne Dämonen), sonst null. */
	private static Boss ownBoss() {
		for (Boss b : bosses.values()) if (b.relevant && !b.demon && isOwn(b)) return b;
		return null;
	}

	/**
	 * Aktuelle Phase deines Bosses für die Zeitanalyse. DAMAGE = angreifbar (ob du wirklich Schaden machst, prüft die
	 * Zeitanalyse über das Leben). Ohne sichtbaren Boss: Dämonen-Phase (Inferno) oder "Boss weg".
	 */
	public static TimeAnalysis.Phase ownPhase() {
		Boss b = ownBoss();
		if (b == null || b.curHp == 0) {
			return !ownDemons().isEmpty() ? TimeAnalysis.Phase.DEMONS : TimeAnalysis.Phase.GONE;
		}
		return switch (b.type) {
			case VOIDGLOOM -> b.laser ? TimeAnalysis.Phase.LASER : b.hits > 0 ? TimeAnalysis.Phase.SHIELD : TimeAnalysis.Phase.DAMAGE;
			// T5: angreifbar nur, wenn verwundbar (richtiger Chief getötet) oder in der letzten Phase (Polterage)
			case SVEN -> b.t5 ? (b.vulnerable >= 0 || t5Phase(b) == 3 ? TimeAnalysis.Phase.DAMAGE : TimeAnalysis.Phase.CHIEFS)
					: b.protectedPhase ? TimeAnalysis.Phase.PUPS : TimeAnalysis.Phase.DAMAGE;
			case TARANTULA -> b.eggs > 0 ? TimeAnalysis.Phase.EGGS : TimeAnalysis.Phase.DAMAGE;
			case REVENANT -> b.boom ? TimeAnalysis.Phase.THERMO : TimeAnalysis.Phase.DAMAGE;
			case INFERNO, VAMPIRE -> TimeAnalysis.Phase.DAMAGE;
		};
	}

	/** {Schild-ID, aktuelles Leben} deines Bosses (Leben -1 = gerade nicht ablesbar, z. B. Hitshield), sonst null. */
	public static long[] ownHp() {
		Boss b = ownBoss();
		return b == null ? null : new long[] {b.plateId, b.curHp};
	}

	public static List<Line> hudLines() {
		List<Line> out = new ArrayList<>();
		Boss b = primary();
		if (b == null) return out;
		String title = b.demon ? b.type.display + " · " + Lang.t("hypixelslayer.boss_helper.demon_2") + demonName(b) : b.type.display + (b.t5 ? " V" : "");
		if (!isOwn(b)) title += " · " + b.owner;
		out.add(new Line("", title, 0xFFE879F9, true));
		if (b.maxHp > 0 && b.curHp >= 0) {
			int pct = (int) Math.round(b.curHp * 100.0 / b.maxHp);
			out.add(new Line(Lang.t("hypixelslayer.boss_helper.health"), Format.fixedShort(b.curHp) + " / " + Format.fixedShort(b.maxHp) + " (" + pct + " %)",
					pct > 50 ? 0xFF4ADE80 : pct > 20 ? 0xFFFFB547 : 0xFFFF4D5E));
		}
		out.add(new Line("Phase: ", phase(b), 0xFFF0F3F6));
		if (b.timer >= 0) out.add(new Line(Lang.t("hypixelslayer.boss_helper.time"), String.format("%d:%02d", b.timer / 60, b.timer % 60), 0xFFF0F3F6));
		if (b.type == Type.INFERNO) {
			for (Boss d : ownDemons()) {
				if (d == b) continue;
				out.add(new Line(Lang.t("hypixelslayer.boss_helper.demon_3"), demonName(d) + (d.attunement != null ? " · " + d.attunement
						+ (d.attHits >= 0 ? " ♨" + d.attHits : "") : ""), 0xFFFF4D5E));
			}
		}
		return out;
	}

	private static String phase(Boss b) {
		long now = System.currentTimeMillis();
		return switch (b.type) {
			case VOIDGLOOM -> b.laser ? "Laser (" + laserLeftText(b, now, "%.0f s") + ")"
					: !beacons.isEmpty() ? "Beacon!"
					: b.hits > 0 ? "Hitshield (" + b.hits + ")"
					: b.heads > 0 ? Lang.t("hypixelslayer.boss_helper.skulls_3") + b.heads + ")"
					: Lang.t("hypixelslayer.boss_helper.damage");
			case INFERNO -> b.attunement != null ? b.attunement + (b.attHits >= 0 ? " · " + hits(b.attHits) : "")
					: b.demon || !ownDemons().isEmpty() ? Lang.t("hypixelslayer.boss_helper.demons")
					: Lang.t("hypixelslayer.boss_helper.damage");
			case REVENANT -> b.boom ? "Thermonuclear!" : Lang.t("hypixelslayer.boss_helper.damage");
			case SVEN -> (b.t5 ? t5PhaseText(b)
					: b.protectedPhase ? Lang.t("hypixelslayer.boss_helper.pups_2") + pups + Lang.t("hypixelslayer.boss_helper.protected_2") + b.protPct + " %"
					: Lang.t("hypixelslayer.boss_helper.damage"))
					+ (b.frenzy > 0 ? " · Bloodfrenzy " + b.frenzy : "");
			case TARANTULA -> eggEntities.size() + eggBlocks.size() > 0 ? Lang.t("hypixelslayer.boss_helper.kill_eggs_2") : Lang.t("hypixelslayer.boss_helper.damage");
			case VAMPIRE -> b.stack.toUpperCase(Locale.ROOT).contains("TWINCLAWS") ? "Twinclaws" : Lang.t("hypixelslayer.boss_helper.damage");
		};
	}

	public static List<Line> hudPreview() {
		List<Line> out = new ArrayList<>();
		out.add(new Line("", "Voidgloom Seraph IV", 0xFFE879F9, true));
		out.add(new Line(Lang.t("hypixelslayer.boss_helper.health"), "8,4M / 21,0M (40 %)", 0xFFFFB547));
		out.add(new Line("Phase: ", "Hitshield (12)", 0xFFF0F3F6));
		out.add(new Line(Lang.t("hypixelslayer.boss_helper.time"), "2:31", 0xFFF0F3F6));
		return out;
	}


	/** Markierungen (Umriss/Einfärben, siehe {@link EntityMarker}): eigener Boss grün, beim Sven T5 richtiger Chief grün, andere rot. */
	public static void updateMarks(Minecraft mc) {
		Map<Integer, Integer> marks = new HashMap<>();
		if (mc.level != null && mc.player != null) {
			if (on(SlayerOptions.BH_HIGHLIGHT)) {
				for (Boss b : bosses.values()) {
					if (!b.relevant || b.mobId < 0 || !isOwn(b) || (b.demon && b.curHp == 0)) continue;
					Entity mob = mc.level.getEntity(b.mobId);
					if (mob == null) continue;
					// Unsichtbare Treffer-Mobs nicht markieren (sonst erscheint z. B. beim Tarantula T5 eine "dritte Spinne")
					if (b.type != Type.TARANTULA || !mob.isInvisible()) marks.put(b.mobId, EntityMarker.GREEN);
					// Reiter und Reittier gehören dazu
					Entity root = mob.getRootVehicle();
					if (!(root instanceof ArmorStand) && !root.isInvisible()) marks.put(root.getId(), EntityMarker.GREEN);
					for (Entity p : root.getIndirectPassengers()) {
						if (!(p instanceof ArmorStand) && !(p instanceof Player) && !p.isInvisible()) marks.put(p.getId(), EntityMarker.GREEN);
					}
					for (int id : b.companions) marks.put(id, EntityMarker.GREEN);
				}
			}
			if (possessedTarget >= 0 && on(SlayerOptions.SVEN_POSSESSED)) {
				for (Map.Entry<Integer, Integer> e : extraTargets.entrySet()) {
					if (e.getValue() == C_BAD) marks.put(e.getKey(), EntityMarker.RED);
				}
				marks.put(possessedTarget, EntityMarker.GREEN);
			}
		}
		EntityMarker.setBossMarks(marks);
		Map<Integer, Integer> hide = new HashMap<>();
		int hideMode = SlayerConfig.choice(SlayerOptions.SVEN_HIDE_OTHERS);
		// Den ganzen Kampf über alle Chiefs ausblenden, außer dem, in dem der Boss gerade steckt
		if (hideMode > 0 && on(SlayerOptions.SVEN_POSSESSED)) {
			for (int id : ownT5Chiefs) {
				if (id != possessedTarget) hide.put(id, hideMode);
			}
		}
		EntityMarker.setHidden(hide);
	}
	// ------------------------------------------------------------------ Zeichnen in der Welt

	/** Wird nach dem Sammeln der Welt-Daten jedes Frames aufgerufen. */
	public static void render(LevelExtractionContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || bosses.isEmpty()) return;
		float partial = ctx.deltaTracker().getGameTimeDeltaPartialTick(false);
		try (Gizmos.TemporaryCollection ignored = mc.levelExtractor.collectPerFrameMainThreadGizmos()) {
			for (Boss b : bosses.values()) {
				if (!b.relevant || b.mobId < 0) continue;
				Entity mob = mc.level.getEntity(b.mobId);
				if (mob == null) continue;
				AABB box = lerpBox(mob, partial);
				if (on(SlayerOptions.BH_HITBOX)) Gizmos.cuboid(box, GizmoStyle.stroke(C_HITBOX, 2.5f));
			}
			if (on(SlayerOptions.BH_HITBOX)) {
				for (Map.Entry<Integer, Integer> e : extraTargets.entrySet()) {
					Entity t = mc.level.getEntity(e.getKey());
					if (t != null) Gizmos.cuboid(lerpBox(t, partial), GizmoStyle.stroke(e.getValue(), 2f));
				}
			}
			if (possessedTarget >= 0 && on(SlayerOptions.SVEN_POSSESSED)) {
				Entity t = mc.level.getEntity(possessedTarget);
				// Text und Linie nur bei freier Sicht (Sight). Alles mit Tiefenprüfung: nichts ist durch Blöcke zu sehen
				if (t != null && Sight.entity(t)) {
					AABB box = lerpBox(t, partial).inflate(0.1);
					Gizmos.billboardText(Lang.t("hypixelslayer.boss_helper.kill_2"), box.getCenter().add(0, 1.4, 0),
							TextGizmo.Style.forColorAndCentered(C_GOOD).withScale(1.4f));
					if (on(SlayerOptions.SVEN_TRACER)) {
						// Linie von kurz vor deinen Augen (sonst sieht man nur einen Punkt) zur Mitte des richtigen Chiefs
						Vec3 eye = mc.player.getEyePosition(partial);
						Vec3 start = eye.add(mc.player.getViewVector(partial).scale(0.6));
						Gizmos.line(start, box.getCenter(), C_GOOD, 3f);
					}
				}
			}
			// Vampire: Rahmen um den Blood Ichor und Linie von dir dorthin (wie beim Sven T5)
			if (on(SlayerOptions.VAMP_ICHOR)) {
				for (int id : ichors) {
					Entity t = mc.level.getEntity(id);
					if (t == null) continue;
					Vec3 pos = t.getPosition(partial);
					AABB box = new AABB(pos.x - 0.4, pos.y + 1.3, pos.z - 0.4, pos.x + 0.4, pos.y + 2.1, pos.z + 0.4);
					Gizmos.cuboid(box, GizmoStyle.strokeAndFill(C_ICHOR, 3f, 0x44FF4D5E));
					if (!Sight.box("ichor" + id, box)) continue;
					Gizmos.billboardText("ICHOR", box.getCenter().add(0, 0.9, 0),
							TextGizmo.Style.forColorAndCentered(C_ICHOR).withScale(1.2f));
					if (on(SlayerOptions.VAMP_ICHOR_LINE)) {
						Vec3 eye = mc.player.getEyePosition(partial);
						Vec3 start = eye.add(mc.player.getViewVector(partial).scale(0.6));
						Gizmos.line(start, box.getCenter(), C_ICHOR, 3f);
					}
				}
			}
			// Vampire: Killer Spring. Mehrere Ständer übereinander (gleiche x/z-Spalte): nur den auf Augenhöhe markieren (wie SkyHanni)
			if (on(SlayerOptions.VAMP_SPRING) && !springs.isEmpty()) {
				double eyeY = mc.player.getEyePosition(partial).y;
				Map<Long, Entity> perColumn = new HashMap<>();
				for (int id : springs) {
					Entity t = mc.level.getEntity(id);
					if (t == null) continue;
					long col = ((long) Math.floorDiv(t.getBlockX(), 2) << 32) ^ (Math.floorDiv(t.getBlockZ(), 2) & 0xFFFFFFFFL);
					Entity best = perColumn.get(col);
					if (best == null || Math.abs(t.getY() + 1.7 - eyeY) < Math.abs(best.getY() + 1.7 - eyeY)) perColumn.put(col, t);
				}
				for (Entity t : perColumn.values()) {
					Vec3 pos = t.getPosition(partial);
					AABB box = new AABB(pos.x - 0.4, pos.y + 1.3, pos.z - 0.4, pos.x + 0.4, pos.y + 2.1, pos.z + 0.4);
					Gizmos.cuboid(box, GizmoStyle.strokeAndFill(C_SPRING, 3f, 0x44FFB547));
					if (!Sight.box("spring" + t.getId(), box)) continue;
					Gizmos.billboardText("SPRING", box.getCenter().add(0, 0.9, 0),
							TextGizmo.Style.forColorAndCentered(C_SPRING).withScale(1.2f));
					if (on(SlayerOptions.VAMP_SPRING_LINE)) {
						Vec3 eye = mc.player.getEyePosition(partial);
						Vec3 start = eye.add(mc.player.getViewVector(partial).scale(0.6));
						Gizmos.line(start, box.getCenter(), C_SPRING, 3f);
					}
				}
			}
			// Vampire Stonewrath: lila Rahmen um lebende Clotgoyles, grauer um Kadaver
			if (on(SlayerOptions.VAMP_STONEWRATH)) {
				drawClot(mc, clotgoyles, C_CLOT, 0x44C77DFF, "CLOTGOYLE", partial);
				drawClot(mc, cadavers, C_CADAVER, 0x44B0B0B0, Lang.t("hypixelslayer.boss_helper.cadaver"), partial);
			}
			if (on(SlayerOptions.EMAN_BEACON)) {
				long now = System.currentTimeMillis();
				for (Map.Entry<BlockPos, Long> e : beacons.entrySet()) {
					AABB box = new AABB(e.getKey()).inflate(0.03);
					Gizmos.cuboid(box, GizmoStyle.strokeAndFill(C_BEACON, 4f, 0x66FF2E4D));
					// Strahl und Text ragen über Wände hinaus, deshalb nur bei freier Sicht auf den Beacon
					if (!Sight.block(e.getKey())) continue;
					Vec3 c = box.getCenter();
					Gizmos.line(c, c.add(0, 40, 0), C_BEACON, 6f);
					double left = Math.max(0, (BEACON_MS - (now - e.getValue())) / 1000.0);
					Gizmos.billboardText("BEACON " + String.format(Format.locale(), "%.1f", left), c.add(0, 1.2, 0),
							TextGizmo.Style.forColorAndCentered(C_BEACON).withScale(1.2f));
				}
				for (int id : flyingBeacons) {
					Entity t = mc.level.getEntity(id);
					if (t == null) continue;
					Vec3 pos = t.getPosition(partial);
					AABB box = new AABB(pos.x - 0.5, pos.y + 1.2, pos.z - 0.5, pos.x + 0.5, pos.y + 2.2, pos.z + 0.5);
					Gizmos.cuboid(box, GizmoStyle.strokeAndFill(C_BEACON, 3f, 0x44FF2E4D));
				}
			}
			if (on(SlayerOptions.EMAN_HEADS)) {
				for (int id : heads) {
					Entity t = mc.level.getEntity(id);
					if (t == null) continue;
					Vec3 pos = t.getPosition(partial);
					double top = pos.y + t.getBbHeight();
					AABB box = new AABB(pos.x - 0.35, top - 0.6, pos.z - 0.35, pos.x + 0.35, top + 0.1, pos.z + 0.35);
					Gizmos.cuboid(box, GizmoStyle.strokeAndFill(C_HEAD, 2.5f, 0x44C77DFF));
				}
			}
			if (on(SlayerOptions.REV_TNT)) {
				for (Map.Entry<Integer, Integer> e : tnt.entrySet()) {
					Entity t = mc.level.getEntity(e.getKey());
					if (t == null) continue;
					AABB box;
					if (t instanceof ArmorStand) {
						Vec3 pos = t.getPosition(partial);
						double top = pos.y + t.getBbHeight();
						box = new AABB(pos.x - 0.4, top - 0.7, pos.z - 0.4, pos.x + 0.4, top + 0.1, pos.z + 0.4);
					} else {
						box = lerpBox(t, partial).inflate(0.1);
					}
					Gizmos.cuboid(box, GizmoStyle.strokeAndFill(C_TNT, 3f, 0x55FF4D5E));
					if (e.getValue() >= 0 && Sight.box("tnt" + e.getKey(), box)) {
						Gizmos.billboardText(String.format(Format.locale(), "%.1f s", e.getValue() / 20.0), box.getCenter().add(0, 1, 0),
								TextGizmo.Style.forColorAndCentered(C_TNT));
					}
				}
			}
			if (on(SlayerOptions.TARA_EGGS)) {
				for (int id : eggEntities) {
					Entity t = mc.level.getEntity(id);
					if (t == null) continue;
					Vec3 pos = t.getPosition(partial);
					double top = pos.y + t.getBbHeight();
					AABB box = new AABB(pos.x - 0.4, top - 0.7, pos.z - 0.4, pos.x + 0.4, top + 0.1, pos.z + 0.4);
					Gizmos.cuboid(box, GizmoStyle.strokeAndFill(C_EGG, 3f, 0x55FF8A00));
					if (Sight.box("egg" + id, box)) Gizmos.billboardText(Lang.t("hypixelslayer.boss_helper.egg"), box.getCenter().add(0, 0.8, 0), TextGizmo.Style.forColorAndCentered(C_EGG));
				}
				for (BlockPos pos : eggBlocks) {
					AABB box = new AABB(pos).inflate(0.03);
					Gizmos.cuboid(box, GizmoStyle.strokeAndFill(C_EGG, 3f, 0x55FF8A00));
					if (Sight.block(pos)) Gizmos.billboardText(Lang.t("hypixelslayer.boss_helper.egg"), box.getCenter().add(0, 0.9, 0), TextGizmo.Style.forColorAndCentered(C_EGG));
				}
			}
		}
	}

	/** Rahmen + Text (+ Linie) um Clotgoyles/Kadaver; ID negativ = nur das Namensschild bekannt. */
	private static void drawClot(Minecraft mc, List<Integer> ids, int color, int fill, String label, float partial) {
		for (int id : ids) {
			boolean body = id >= 0;
			Entity t = mc.level.getEntity(body ? id : -id - 1);
			if (t == null) continue;
			AABB box;
			if (body) {
				box = lerpBox(t, partial).inflate(0.1);
			} else {
				Vec3 p = t.getPosition(partial);
				box = t.hasCustomName()
						? new AABB(p.x - 0.4, p.y - 1.9, p.z - 0.4, p.x + 0.4, p.y + 0.1, p.z + 0.4) // Namensschild über dem Körper
						: new AABB(p.x - 0.4, p.y + 1.3, p.z - 0.4, p.x + 0.4, p.y + 2.1, p.z + 0.4); // Kopf auf dem Ständer (Kadaver)
			}
			Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color, 3f, fill));
			if (!Sight.box("clot" + id, box)) continue;
			Gizmos.billboardText(label, new Vec3(box.getCenter().x, box.maxY + 0.5, box.getCenter().z),
					TextGizmo.Style.forColorAndCentered(color).withScale(1.1f));
			if (on(SlayerOptions.VAMP_STONEWRATH_LINE)) {
				Vec3 eye = mc.player.getEyePosition(partial);
				Vec3 start = eye.add(mc.player.getViewVector(partial).scale(0.6));
				Gizmos.line(start, box.getCenter(), color, 2.5f);
			}
		}
	}

	private static AABB lerpBox(Entity e, float partial) {
		return e.getBoundingBox().move(e.getPosition(partial).subtract(e.position()));
	}

	// ------------------------------------------------------------------ Hilfsfunktionen

	private static Type typeOf(String name) {
		if (name.contains("Revenant Horror") || name.contains("Atoned Horror")) return Type.REVENANT;
		if (name.contains("Tarantula Broodfather") || name.contains("Conjoined Brood")) return Type.TARANTULA;
		if (name.contains("Sven Packmaster") || name.contains("Packmaster Soul")) return Type.SVEN;
		if (name.contains("Voidgloom Seraph")) return Type.VOIDGLOOM;
		String up = name.toUpperCase(Locale.ROOT);
		if (name.contains("Inferno Demonlord") || up.contains("QUAZII") || up.contains("TYPHOEUS")) return Type.INFERNO;
		if (name.contains("Bloodfiend")) return Type.VAMPIRE;
		return null;
	}

	private static double horizontalDistSqr(Entity a, Entity b) {
		double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
		return dx * dx + dz * dz;
	}

	/** Schild-Text bereinigt, Kreis-Buchstaben (ⓆⓊⒶⓏⒾⒾ) in normale Buchstaben umgewandelt. */
	private static String text(Entity e) {
		String s = Sidebar.entityText(e).replace("\n", " ");
		StringBuilder sb = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c >= 'Ⓐ' && c <= 'Ⓩ') c = (char) ('A' + (c - 'Ⓐ'));
			else if (c >= 'ⓐ' && c <= 'ⓩ') c = (char) ('a' + (c - 'ⓐ'));
			sb.append(c);
		}
		return sb.toString();
	}

	/** Besitzer aus dem Schild "Name' SLAYER BOSS" direkt am Boss-Schild, sonst null (auch für den Carry-Tracker). */
	public static String ownerTag(Minecraft mc, Entity plate) {
		AABB box = new AABB(plate.getX() - 0.8, plate.getY() - 4, plate.getZ() - 0.8, plate.getX() + 0.8, plate.getY() + 1.5, plate.getZ() + 0.8);
		String owner = null;
		double best = Double.MAX_VALUE;
		for (Entity e : mc.level.getEntities(plate, box)) {
			Matcher m = OWNER_TAG.matcher(text(e));
			double d = horizontalDistSqr(e, plate);
			if (m.find() && d < best) {
				best = d;
				owner = m.group(1);
			}
		}
		return owner;
	}

	private static String itemId(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
	}

	private static String cap(String s) {
		return s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT);
	}

	private static void debug(String message) {
		if (SlayerConfig.get(SlayerOptions.DEBUG)) HypixelSlayer.LOGGER.info("[Boss] {}", message);
	}

	/** Debug: Mobs, deren Aussehen schon im Log steht (Entity ID). */
	private static final Map<Integer, String> loggedLooks = new HashMap<>();

	/**
	 * Debug: Aussehen von Boss und Begleitern einmal pro Mob ins Log ("[Boss] Aussehen: ..."), für die Kampfvorschau:
	 * Mob Typ, Name, Reiten, alle Ausrüstungsplätze mit Item, Name, Glanz, Lederfarbe und der vollen Kopf Textur.
	 */
	private static void looks(Minecraft mc, Entity center) {
		if (loggedLooks.size() > 2000) loggedLooks.clear();
		for (Entity e : mc.level.getEntities((Entity) null, center.getBoundingBox().inflate(10, 6, 10))) {
			// Rüstungsständer mit Spielerkopf (z. B. Tarantula Eier): jede Kopf Textur einmal ins Log
			if (e instanceof ArmorStand stand) {
				ItemStack h = stand.getItemBySlot(EquipmentSlot.HEAD);
				net.minecraft.world.item.component.ResolvableProfile pr = h.isEmpty() ? null : h.get(net.minecraft.core.component.DataComponents.PROFILE);
				if (pr != null) {
					for (com.mojang.authlib.properties.Property p : pr.partialProfile().properties().get("textures")) {
						if (loggedLooks.put(p.value().hashCode(), "") == null) debug(String.format(Locale.ROOT, "Aussehen: armor_stand Kopf %.1f m vom Boss, sichtbar=%s Textur=%s",
								e.distanceTo(center), !e.isInvisible(), p.value()));
					}
				}
				continue;
			}
			if (!(e instanceof LivingEntity le) || e instanceof ArmorStand || e instanceof Player) continue;

			StringBuilder s = new StringBuilder("Aussehen: ").append(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath())
					.append(" #").append(e.getId());
			if (e.getCustomName() != null) s.append(" Name='").append(e.getCustomName().getString()).append("'");
			if (e.isInvisible()) s.append(" unsichtbar");
			if (le.isBaby()) s.append(" Baby");
			if (e.getVehicle() != null) s.append(" reitet auf #").append(e.getVehicle().getId());
			for (Entity p : e.getPassengers()) s.append(" trägt #").append(p.getId());
			s.append(String.format(Locale.ROOT, " Größe %.2fx%.2f", e.getBbWidth(), e.getBbHeight()));
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				ItemStack it;
				try {
					it = le.getItemBySlot(slot);
				} catch (IllegalArgumentException noSlot) {
					continue;
				}
				if (it.isEmpty()) continue;
				s.append(" | ").append(slot.getName()).append("=").append(itemId(it));
				String name = it.getHoverName().getString();
				if (!name.isEmpty()) s.append(" '").append(name).append("'");
				if (it.hasFoil()) s.append(" glänzt");
				net.minecraft.world.item.component.DyedItemColor dye = it.get(net.minecraft.core.component.DataComponents.DYED_COLOR);
				if (dye != null) s.append(String.format(Locale.ROOT, " Farbe=#%06X", dye.rgb() & 0xFFFFFF));
				net.minecraft.world.item.component.ResolvableProfile profile = it.get(net.minecraft.core.component.DataComponents.PROFILE);
				if (profile != null) {
					for (com.mojang.authlib.properties.Property p : profile.partialProfile().properties().get("textures")) s.append(" Textur=").append(p.value());
				}
			}
			// Ausrüstung kommt oft erst kurz nach dem Spawn: bei jeder Änderung neu ins Log
			if (s.toString().equals(loggedLooks.put(e.getId(), s.toString()))) continue;
			debug(s.toString());
		}
	}

	/** Debug: alles rund um den Boss ins Log, damit die Phasen-Signale im Spiel nachgemessen werden können. */
	private static void dump(Minecraft mc, Boss b, Entity center) {
		Entity mob = b.mobId >= 0 ? mc.level.getEntity(b.mobId) : null;
		debug(b.type.display + " von " + b.owner + ": Mob " + (mob != null ? mob.getClass().getSimpleName()
				+ (mob.isPassenger() ? " (reitet " + mob.getVehicle().getClass().getSimpleName() + ")" : "")
				+ (mob.isInvisible() ? " (unsichtbar)" : "") : "nicht gefunden")
				+ ", Leben " + b.curHp + "/" + b.maxHp + ", Stapel: " + b.stack);
		List<String> near = new ArrayList<>();
		for (Entity e : mc.level.getEntities(center, center.getBoundingBox().inflate(12, 6, 12))) {
			if (e instanceof Player p && p.getUUID().version() == 4) continue;
			StringBuilder s = new StringBuilder(e.getClass().getSimpleName());
			String t = Sidebar.entityText(e).replace("\n", " / ");
			if (!t.isEmpty()) s.append(" '").append(t).append("'");
			if (e instanceof LivingEntity le) {
				ItemStack head = le.getItemBySlot(EquipmentSlot.HEAD), hand = le.getMainHandItem();
				if (!head.isEmpty()) s.append(" Kopf=").append(itemId(head));
				if (!hand.isEmpty()) s.append(" Hand=").append(itemId(hand));
			}
			if (e instanceof FallingBlockEntity f) s.append(" Block=").append(f.getBlockState().getBlock().getName().getString());
			if (e.isPassenger()) s.append(" reitet");
			if (e.isInvisible() && !(e instanceof ArmorStand)) s.append(" unsichtbar");
			s.append(" ").append(Math.round(e.distanceTo(center))).append("m");
			near.add(s.toString());
			if (near.size() >= 30) break;
		}
		if (!near.isEmpty()) debug("  In der Nähe: " + String.join(" | ", near));
		if (!beacons.isEmpty()) debug("  Beacons: " + beacons.keySet());
		if (!eggBlocks.isEmpty()) debug("  Eiblöcke: " + eggBlocks);
	}
}
