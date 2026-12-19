package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightScripts.Fight;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightScripts.Kind;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightScripts.Seg;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.math.Transformation;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Brightness;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * PROTOTYP Kampfvorschau "in der Welt" (Weg A): derselbe Ablauf wie im Kino, aber etwa 7 Blöcke vor dem Spieler.
 * Alle Darsteller (Boss, Spieler, Beacon, Köpfe, TNT, Eiersäcke, Fledermäuse, Broodmother) gibt es NUR auf diesem Client:
 * negative IDs, nicht anklickbar und nicht schiebbar (LivingEntityPuppetMixin), der Server erfährt nichts.
 * Effekte über Minecrafts Gizmo System, Texte oben als HUD. Beenden: Shift gedrückt halten.
 */
public final class FightPreviewWorld {
	private static final int PINK = 0xFFFF6FD8, LASER = 0xFFE040FB, CYAN = 0xFF6FF3FF, RED = 0xFFFF4D5E, GREEN = 0xFF4ADE80,
			PURPLE = 0xFFB46CFF, YELLOW = 0xFFFFD000, BOOM = 0xFFFF8A3D, WEB = 0xFFE8E8E8;

	// IDs der Darsteller: alle in diesem Bereich (negativ, vergibt der Server nie)
	public static final int BOSS_ID = -424_243;
	private static final int ACTOR_ID = -424_244, BEACON_ID = -424_245, HEAD_ID = -424_246, TNT_ID = -424_249,
			EGG_ID = -424_252, BAT_ID = -424_256, BROOD_ID = -424_259, CHIEF_ID = -424_260, DEMON_ID = -424_264, PILLAR_ID = -424_266, TOP_ID = -424_270, ORB_ID = -424_271, TANK_ID = -424_272, LAST_ID = -424_273;

	private static boolean running;
	private static Fight fight;
	private static float time, total;
	private static long lastNanos;
	private static Vec3 center, toViewer, side;
	private static ClientLevel level;
	private static int shiftTicks, ticks;

	private static Entity boss, brood, taraTop;
	private static Actor actor;
	private static Display.ItemDisplay beacon;
	private static final Display.ItemDisplay[] heads = new Display.ItemDisplay[3], tnts = new Display.ItemDisplay[3], eggs = new Display.ItemDisplay[4];
	private static final Entity[] bats = new Entity[3];
	private static final Entity[] chiefs = new Entity[4];
	private static final Vec3[] chiefPos = new Vec3[4];
	private static final float[] chiefDeathW = new float[4];
	private static int possessed = -1, killTarget = -1, wrongChief = -1;
	// Inferno: Quazii und Typhoeus
	private static final Entity[] demons = new Entity[2];
	private static final Vec3[] demonPos = new Vec3[2];
	private static final float[] demonDeathW = new float[2];
	// Inferno: Feuersäule aus 4 Block Displays, Sollposition (Fuß) oder null
	private static final Display.ItemDisplay[] pillarBlocks = new Display.ItemDisplay[4];
	private static Vec3 pillarPos;
	// Waffe des Spielers (aus FightWeapons), Overflux Orb und Voidgloom Tank Zombies
	private static FightWeapons.Weapon actorWeapon, appliedWeapon;
	private static Display.ItemDisplay orb;
	private static Vec3 orbPos;
	private static final Entity[] tanks = new Entity[2];
	private static final Vec3[] tankPos = new Vec3[2];

	// Sollwerte aus dem letzten Frame, angewendet im Tick
	private static Vec3 bossPos, actorPos, beaconPos, broodPos;
	private static boolean actorSwing;
	private static final Vec3[] headPos = new Vec3[3], tntPos = new Vec3[3], eggPos = new Vec3[4], batPos = new Vec3[3];
	// Pose des Bosses im aktuellen Frame
	private static boolean sits, creepy, hidden, flipped;
	private static float deathTime;

	private FightPreviewWorld() {}

	public static boolean running() {
		return running;
	}

	/** Gehört dieses Mob zur Kampfvorschau? (für den Mixin: nicht anklickbar, nicht schiebbar) */
	public static boolean isPuppet(Entity e) {
		if (!running) return false;
		try {
			int id = e.getId();
			return id <= BOSS_ID && id >= LAST_ID;
		} catch (IllegalStateException noId) {
			return false;
		}
	}

	// ------------------------------------------------------------------ Start und Ende

	/** Startet die Vorschau vor dem Spieler, ab Sekunde {@code from}. */
	static void start(Fight f, float from) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || f == null) return;
		stop(false);
		fight = f;
		Vec3 look = mc.player.getViewVector(1f);
		Vec3 flat = new Vec3(look.x, 0, look.z);
		if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(0, 0, 1);
		flat = flat.normalize();
		center = mc.player.position().add(flat.scale(7));
		toViewer = flat.scale(-1);
		side = new Vec3(-toViewer.z, 0, toViewer.x);
		level = mc.level;
		running = true;

		boss = FightScripts.create(f.entity(), mc.level, BOSS_ID);
		bossPos = center;
		if (boss != null) {
			snap(boss, center, yawTo(center, home()));
			mc.level.addEntity(boss);
		}

		// Spieler Darsteller mit deinem Skin, deiner Rüstung und deinem Item in der Hand
		actor = newActor(mc.level, ACTOR_ID);
		actorPos = home();
		snap(actor, actorPos, yawTo(actorPos, center));
		mc.level.addEntity(actor);

		// Gegenstände als Item Displays (leer = unsichtbar), Fledermäuse und Broodmother als Mobs (versteckt unter dem Boden)
		beacon = display(mc.level, BEACON_ID, 0.9f, Display.BillboardConstraints.FIXED);
		for (int i = 0; i < 3; i++) heads[i] = display(mc.level, HEAD_ID - i, 1.1f, Display.BillboardConstraints.CENTER);
		for (int i = 0; i < 3; i++) tnts[i] = display(mc.level, TNT_ID - i, 0.7f, Display.BillboardConstraints.FIXED);
		for (int i = 0; i < 4; i++) eggs[i] = display(mc.level, EGG_ID - i, 1.4f, Display.BillboardConstraints.FIXED);
		if (f.entity().equals("blaze")) for (int i = 0; i < 4; i++) pillarBlocks[i] = display(mc.level, PILLAR_ID - i, 1.0f, Display.BillboardConstraints.FIXED);
		orb = display(mc.level, ORB_ID, 0.8f, Display.BillboardConstraints.CENTER);
		appliedWeapon = null;
		if (f.type().startsWith("Voidgloom")) {
			for (int i = 0; i < 2; i++) {
				tanks[i] = FightScripts.create("tank_zombie", mc.level, TANK_ID - i);
				if (tanks[i] != null) {
					snap(tanks[i], hiddenPos(), 0);
					mc.level.addEntity(tanks[i]);
				}
			}
		}
		if (f.type().startsWith("Tarantula")) {
			for (int i = 0; i < 3; i++) {
				bats[i] = FightScripts.create("bat", mc.level, BAT_ID - i);
				if (bats[i] != null) {
					snap(bats[i], hiddenPos(), 0);
					mc.level.addEntity(bats[i]);
				}
			}
			brood = FightScripts.create("cave_spider", mc.level, BROOD_ID);
			taraTop = FightScripts.create("spider", mc.level, TOP_ID);
			if (taraTop != null) {
				snap(taraTop, center.add(0, 0.75, 0), 0);
				mc.level.addEntity(taraTop);
			}
			if (brood != null) {
				snap(brood, hiddenPos(), 0);
				mc.level.addEntity(brood);
			}
		}
		if (f.entity().equals("blaze")) {
			for (int i = 0; i < 2; i++) {
				demons[i] = FightScripts.create(FightScripts.DEMON_MOB[i], mc.level, DEMON_ID - i);
				if (demons[i] != null) {
					snap(demons[i], hiddenPos(), 0);
					mc.level.addEntity(demons[i]);
				}
			}
		}
		if (f.entity().equals("wolf")) {
			for (int i = 0; i < 4; i++) {
				chiefs[i] = FightScripts.create("wolf", mc.level, CHIEF_ID - i);
				chiefPos[i] = chiefHome(i, 0);
				if (chiefs[i] != null) {
					snap(chiefs[i], chiefPos[i], yawTo(chiefPos[i], home()));
					mc.level.addEntity(chiefs[i]);
				}
			}
		}
		clearTargets();
		total = f.total();
		time = Math.max(0, Math.min(from, total - 0.1f));
		lastNanos = 0;
		shiftTicks = 0;
	}

	/** Beendet die Vorschau und entfernt alle Darsteller. */
	public static void stop(boolean message) {
		if (!running) return;
		running = false;
		Minecraft mc = Minecraft.getInstance();
		if (level != null && level == mc.level) {
			for (int id = BOSS_ID; id >= LAST_ID; id--) {
				if (level.getEntity(id) != null) level.removeEntity(id, Entity.RemovalReason.DISCARDED);
			}
		}
		boss = null;
		brood = null;
		taraTop = null;
		actor = null;
		beacon = null;
		Arrays.fill(heads, null);
		Arrays.fill(tnts, null);
		Arrays.fill(eggs, null);
		Arrays.fill(chiefs, null);
		Arrays.fill(demons, null);
		Arrays.fill(pillarBlocks, null);
		Arrays.fill(tanks, null);
		orb = null;
		Arrays.fill(bats, null);
		level = null;
		if (message && mc.player != null) {
			io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerTracker.chat(Component.literal(Lang.t("hypixelslayer.fight_preview_world.fight_preview_ended_you_can")));
		}
	}

	private static Vec3 home() {
		return center.add(toViewer.scale(3.2)).add(side.scale(1.4));
	}

	/** Sven: Platz des Chiefs i (der Explosive steht nach seinem Teleport woanders). */
	private static Vec3 chiefHome(int i, float t) {
		double[][] off = {{-2.5, -2.8}, {-2.5, 2.8}, {1.2, 3.4}, {-3.8, 0}};
		double[] o = off[i];
		if (i == 2 && fight != null) {
			float tp = FightScripts.teleportAt(fight);
			if (tp >= 0 && t >= tp) o = new double[] {1.6, -3.2};
		}
		return center.add(toViewer.scale(o[0])).add(side.scale(o[1]));
	}

	private static Vec3 hiddenPos() {
		return center.add(0, -60, 0);
	}

	private static void clearTargets() {
		bossPos = center;
		beaconPos = null;
		broodPos = null;
		Arrays.fill(headPos, null);
		Arrays.fill(tntPos, null);
		Arrays.fill(eggPos, null);
		Arrays.fill(batPos, null);
		Arrays.fill(demonPos, null);
		pillarPos = null;
		orbPos = null;
		Arrays.fill(tankPos, null);
	}

	private static float yawTo(Vec3 from, Vec3 to) {
		return (float) Math.toDegrees(Math.atan2(to.z - from.z, to.x - from.x)) - 90f;
	}

	private static void snap(Entity e, Vec3 p, float yaw) {
		e.snapTo(p.x, p.y, p.z, yaw, 0f);
		if (e instanceof net.minecraft.world.entity.LivingEntity l) {
			l.setYBodyRot(yaw);
			l.setYHeadRot(yaw);
		}
		e.setOldPosAndRot();
	}

	/** Weich bewegen (setPos), damit Laufanimationen entstehen. */
	private static void move(Entity e, Vec3 p, float yaw) {
		e.setPos(p.x, p.y, p.z);
		e.setYRot(yaw);
		if (e instanceof net.minecraft.world.entity.LivingEntity l) {
			l.setYBodyRot(yaw);
			l.setYHeadRot(yaw);
		}
	}

	private static Display.ItemDisplay display(ClientLevel lvl, int id, float scale, Display.BillboardConstraints billboard) {
		EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("item_display"));
		Display.ItemDisplay d = new Display.ItemDisplay(type, lvl);
		d.setId(id);
		d.setItemTransform(ItemDisplayContext.NONE);
		d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
		d.setBillboardConstraints(billboard);
		d.setBrightnessOverride(new Brightness(15, 15));
		d.setItemStack(ItemStack.EMPTY);
		d.snapTo(center.x, center.y - 50, center.z);
		lvl.addEntity(d);
		return d;
	}

	/** Item an Position zeigen, oder ausblenden (leeres Item), wenn pos null ist. */
	private static void showItem(Display.ItemDisplay d, Vec3 pos, ItemStack stack, float yaw) {
		if (d == null) return;
		if (pos == null) {
			if (!d.getItemStack().isEmpty()) d.setItemStack(ItemStack.EMPTY);
			return;
		}
		if (d.getItemStack().isEmpty() || !ItemStack.isSameItem(d.getItemStack(), stack)) d.setItemStack(stack);
		d.snapTo(pos.x, pos.y, pos.z, yaw, 0f);
		d.setOldPosAndRot();
	}

	// ------------------------------------------------------------------ Tick

	/** Jeder Client Tick: aufräumen bei Weltwechsel, Shift zum Beenden, Darsteller an ihre Sollpositionen. */
	public static void tick() {
		if (!running) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != level || mc.player == null) {
			running = false;
			level = null;
			return;
		}
		if (mc.gui.screen() == null && mc.options.keyShift.isDown()) {
			if (++shiftTicks >= 15) {
				stop(true);
				return;
			}
		} else shiftTicks = 0;
		ticks++;
		if (boss != null && bossPos != null) move(boss, bossPos, yawTo(bossPos, actorPos != null ? actorPos : home()));
		if (actor != null && actorPos != null) {
			actor.setPos(actorPos.x, actorPos.y, actorPos.z);
			float yaw = yawTo(actorPos, bossPos != null ? bossPos : center);
			actor.setYRot(yaw);
			actor.setYBodyRot(yaw);
			actor.setYHeadRot(yaw);
			if (actorSwing && ticks % 5 == 0) actor.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
		}
		showItem(beacon, beaconPos, new ItemStack(Items.BEACON), ticks * 4f);
		for (int i = 0; i < 3; i++) showItem(heads[i], headPos[i], nukekubiHead(), 0f);
		for (int i = 0; i < 3; i++) showItem(tnts[i], tntPos[i], new ItemStack(Items.TNT), ticks * 9f);
		for (int i = 0; i < 4; i++) showItem(eggs[i], eggPos[i], FightScripts.eggSac(), ticks * 2f);
		for (int i = 0; i < 4; i++) showItem(pillarBlocks[i], pillarPos != null ? pillarPos.add(0, 0.5 + i, 0) : null, new ItemStack(FightScripts.PILLAR_BLOCKS[i]), 0f);
		if (pillarPos != null) {
			// Flammen an den Kanten der Säule, wie im Spiel
			for (int k = 0; k < 3; k++) {
				double fx = pillarPos.x + (mc.level.getRandom().nextBoolean() ? 0.55 : -0.55), fz = pillarPos.z + (mc.level.getRandom().nextDouble() - 0.5) * 1.1;
				mc.level.addParticle(ParticleTypes.FLAME, fx, pillarPos.y + mc.level.getRandom().nextDouble() * 3.8, fz, 0, 0.04, 0);
			}
		}
		for (int i = 0; i < 3; i++) {
			if (bats[i] == null) continue;
			Vec3 p = batPos[i] != null ? batPos[i] : hiddenPos();
			move(bats[i], p, ticks * 12f + i * 120);
		}
		if (brood != null) move(brood, broodPos != null ? broodPos : hiddenPos(), yawTo(broodPos != null ? broodPos : hiddenPos(), bossPos));
		// Tarantula: die große Spinne reitet auf der Höhlenspinne (1,5×: 0,75 Blöcke hoch)
		if (taraTop != null && bossPos != null) move(taraTop, bossPos.add(0, 0.75, 0), yawTo(bossPos, actorPos != null ? actorPos : home()));
		for (int i = 0; i < 4; i++) {
			if (chiefs[i] == null || chiefPos[i] == null) continue;
			move(chiefs[i], chiefPos[i], yawTo(chiefPos[i], actorPos != null ? actorPos : home()));
		}
		for (int i = 0; i < 2; i++) {
			if (demons[i] == null) continue;
			Vec3 p = demonPos[i] != null ? demonPos[i] : hiddenPos();
			move(demons[i], p, yawTo(p, actorPos != null ? actorPos : home()));
		}
		// Waffe des Spielers je Phase (nur bei einem Wechsel neu setzen)
		if (actor != null && actorWeapon != null && actorWeapon != appliedWeapon) {
			actor.setItemSlot(EquipmentSlot.MAINHAND, FightWeapons.stack(actorWeapon));
			appliedWeapon = actorWeapon;
		}
		showItem(orb, orbPos, FightWeapons.stack(FightWeapons.Weapon.ORB), ticks * 3f);
		for (int i = 0; i < 2; i++) {
			if (tanks[i] == null) continue;
			Vec3 p = tankPos[i] != null ? tankPos[i] : hiddenPos();
			move(tanks[i], p, yawTo(p, bossPos != null ? bossPos : center));
			if (tankPos[i] != null && ticks % 6 == i * 3 && tanks[i] instanceof net.minecraft.world.entity.LivingEntity le) le.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
		}
		if (time >= total + 2f) stop(true);
	}

	// ------------------------------------------------------------------ Welt

	public static void render(LevelExtractionContext ctx) {
		if (!running || center == null || fight == null) return;
		long now = System.nanoTime();
		if (lastNanos != 0) time += (now - lastNanos) / 1_000_000_000f;
		lastNanos = now;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;

		int idx = fight.indexAt(time);
		Seg seg = fight.segs().get(idx);
		float u = Math.max(0f, Math.min(1f, (time - fight.startOf(idx)) / seg.dur()));
		boolean ended = time >= total;

		sits = false;
		creepy = false;
		hidden = false;
		deathTime = 0;
		flipped = false;
		clearTargets();
		Vec3 c = center;
		Vec3 player = home();
		float lift = 0;
		boolean swing = false;
		String name = fight.bossName();
		boolean sven = fight.entity().equals("wolf");
		possessed = -1;
		killTarget = -1;
		wrongChief = -1;
		Arrays.fill(demonDeathW, -1f);
		if (sven) {
			for (int i = 0; i < 4; i++) {
				chiefPos[i] = chiefHome(i, time);
				chiefDeathW[i] = FightScripts.chiefDeath(fight, time, i);
			}
		}

		try (Gizmos.TemporaryCollection ignored = mc.levelExtractor.collectPerFrameMainThreadGizmos()) {
			int ring = fight.type().equals("Voidgloom Seraph") ? 0x90B46CFF : fight.type().startsWith("Tarantula") ? 0x90B9C46A : fight.type().startsWith("Sven") ? 0x90D7DCE3 : 0x90E46F5B;
			Gizmos.circle(c.add(0, 0.05, 0), 6f, GizmoStyle.stroke(ring, 2f));
			if (ended) {
				deathTime = 20f;
			} else {
				switch (seg.kind()) {
					case SPAWN -> {
						for (int i = 0; i < 20; i++) {
							double a = i * Math.PI * 2 / 20 + time;
							double r = (1 - u) * 4 + 0.3;
							Gizmos.point(c.add(Math.cos(a) * r, 1.5 + Math.sin(a * 2) * 0.5, Math.sin(a) * r), ring | 0xFF000000, 6f);
						}
						hidden = u < 0.55f;
					}
					case SHIELD -> {
						creepy = true;
						swing = true;
						int hits = Math.max(0, Math.round(seg.hits() * (1 - u)));
						Gizmos.cuboid(new AABB(c.x - 0.7, c.y, c.z - 0.7, c.x + 0.7, c.y + 3.2, c.z + 0.7), GizmoStyle.strokeAndFill(PINK, 3f, 0x33FF6FD8));
						text(Lang.t("hypixelslayer.fight_preview.hit_shield") + hits, c.add(0, 4.2, 0), PINK, 1.6f);
					}
					case DAMAGE -> {
						creepy = true;
						swing = true;
						damageNumbers(c, false);
					}
					case LASER -> {
						sits = true;
						float sitPart = 0.3f;
						text(Lang.t("hypixelslayer.fight_preview.invulnerable"), c.add(0, 3.6, 0), LASER, 1.1f);
						if (u >= sitPart) {
							float lu = (u - sitPart) / (1 - sitPart);
							double base = lu * Math.PI * 2 * 1.5;
							Vec3 from = c.add(0, 1.0, 0);
							double ga = Math.atan2(player.z - c.z, player.x - c.x), diff = 10;
							for (int b = 0; b < 4; b++) {
								double a = base + b * Math.PI / 2;
								Gizmos.line(from, from.add(Math.cos(a) * 6.5, 0, Math.sin(a) * 6.5), LASER, 7f);
								diff = Math.min(diff, Math.abs(Math.atan2(Math.sin(a - ga), Math.cos(a - ga))));
							}
							if (diff < 0.5) lift = (float) ((0.5 - diff) / 0.5) * 1.1f;
							text(String.format(Locale.ROOT, "LASER · %.1f s", 6f * (1 - lu)), c.add(0, 4.4, 0), LASER, 1.6f);
						} else {
							text(String.format(Locale.ROOT, Lang.t("hypixelslayer.fight_preview.sitting_1f_s"), 8f * (1 - u / sitPart)), c.add(0, 4.4, 0), LASER, 1.6f);
						}
					}
					case BEACON -> {
						creepy = true;
						Vec3 target = c.add(toViewer.scale(2.6)).add(side.scale(-1.8));
						Vec3 held = c.add(0, 3.4, 0);
						if (u < 0.28f) {
							beaconPos = held;
							text(Lang.t("hypixelslayer.fight_preview.holding_beacon"), held.add(0, 0.9, 0), CYAN, 1.1f);
						} else if (u < 0.42f) {
							float k = (u - 0.28f) / 0.14f;
							beaconPos = held.add(target.subtract(held).scale(k)).add(0, Math.sin(k * Math.PI) * 2, 0);
						} else if (u < 0.82f) {
							beaconPos = target;
							Gizmos.line(target.add(0, 0.5, 0), target.add(0, 25, 0), CYAN, 5f);
							float k = Math.min(1f, (u - 0.42f) / 0.15f);
							Vec3 stand = target.add(toViewer.scale(0.9));
							player = player.add(stand.subtract(player).scale(k));
							swing = u > 0.57f;
							if (u > 0.57f) {
								int hits = (int) Math.max(0, 5 - (u - 0.57f) / 0.25f * 5);
								text(Lang.t("hypixelslayer.fight_preview.break") + hits, target.add(0, 1.6, 0), CYAN, 1.3f);
							}
						} else {
							burst(target.add(0, 0.5, 0), (u - 0.82f) / 0.18f * 1.5f, CYAN);
							player = target.add(toViewer.scale(0.9));
							swing = true;
							damageNumbers(c, true);
						}
					}
					case HEADS -> {
						creepy = true;
						swing = true;
						damageNumbers(c, true);
						int left = 0;
						for (int i = 0; i < 3; i++) {
							float gone = 0.25f + i * 0.22f;
							if (u > gone) continue;
							left++;
							double a = i * 2.1 + time * 0.8;
							Vec3 h = c.add(toViewer.scale(1.5)).add(Math.cos(a) * 2, 2.2 + Math.sin(a * 1.3) * 0.4, Math.sin(a) * 2);
							headPos[i] = h.add(0, -0.3, 0);
							if (u > gone - 0.08f) Gizmos.cuboid(new AABB(h.x - 0.35, h.y - 0.35, h.z - 0.35, h.x + 0.35, h.y + 0.35, h.z + 0.35), GizmoStyle.stroke(YELLOW, 2.5f));
						}
						text(Lang.t("hypixelslayer.fight_preview.heads") + left, c.add(0, 4.4, 0), YELLOW, 1.5f);
					}
					case FINISH -> {
						creepy = true;
						swing = u < 0.55f;
						if (u < 0.6f) damageNumbers(c, false);
						if (fight.deathAura() && u > 0.55f && u < 0.8f) {
							float k = (u - 0.55f) / 0.25f;
							Gizmos.circle(c.add(0, 0.2, 0), Math.max(0.2f, k * 6f), GizmoStyle.stroke(PURPLE, 4f));
							text(Lang.t("hypixelslayer.fight_preview.death_aura"), c.add(0, 4.4, 0), PURPLE, 1.6f);
						}
						if (u >= 0.8f) {
							deathTime = Math.min(20f, (u - 0.8f) / 0.12f * 20f);
							text(Lang.t("hypixelslayer.fight_preview.boss_slain"), c.add(0, 3.2, 0), GREEN, 1.8f);
						}
					}
					case TNT, TNT_DOUBLE -> {
						creepy = true;
						boolean dbl = seg.kind() == Kind.TNT_DOUBLE;
						float every = dbl ? 0.5f : 1f, flight = 0.8f;
						boolean mistake = !dbl && seg.hpFrom() >= 9.9f && u > 0.72f && u < 0.88f;
						float stopAt = time - (u - 0.72f) * seg.dur();
						float orbit = mistake ? stopAt : time;
						player = orbitPos(orbit);
						swing = true;
						damageNumbers(c, dbl);
						for (int k = 0; k < 3; k++) {
							float drop = (float) Math.floor(time / every) * every - k * every;
							float age = time - drop;
							if (age < 0 || age > flight + 0.35f) continue;
							Vec3 target = orbitPos(mistake ? stopAt : drop);
							Gizmos.circle(target.add(0, 0.05, 0), 1.4f, GizmoStyle.stroke(RED, 3f));
							if (age < flight) {
								float q = age / flight;
								Vec3 from = c.add(0, 2.5, 0);
								tntPos[k] = from.add(target.subtract(from).scale(q)).add(0, Math.sin(q * Math.PI) * 2, 0);
							} else {
								burst(target.add(0, 0.4, 0), (age - flight) / 0.35f * 1.6f, BOOM);
							}
						}
						if (mistake) {
							text(Lang.t("hypixelslayer.fight_preview.mistake_stood_still"), player.add(0, 2.5, 0), RED, 1.1f);
							if (u > 0.8f) text(Lang.t("hypixelslayer.fight_preview_world.500_000_healed"), c.add(0, 3.7, 0), GREEN, 1.3f);
						}
						text(dbl ? Lang.t("hypixelslayer.fight_preview.double_tnt") : Lang.t("hypixelslayer.fight_preview.walk_backwards"), c.add(0, 4.4, 0), dbl ? RED : BOOM, 1.5f);
					}
					case THERMO -> {
						float grow = Math.min(1f, u / 0.6f);
						for (float r = 0.5f; r <= 7f * grow; r += 0.7f) Gizmos.circle(c.add(0, 0.06, 0), r, GizmoStyle.stroke(0xFF3A3A40, 4f));
						Gizmos.circle(c.add(0, 0.08, 0), 7f, GizmoStyle.stroke(RED, 3f));
						Vec3 dir = home().subtract(c).normalize();
						Vec3 out = c.add(dir.scale(9.2));
						if (u < 0.35f) player = home().add(out.subtract(home()).scale(Math.min(1f, u / 0.25f)));
						else if (u < 0.85f) player = out;
						else player = out.add(home().subtract(out).scale((u - 0.85f) / 0.15f));
						if (u < 0.75f) {
							text("Boom!", c.add(0, 3.4, 0), BOOM, 1.8f);
							text(String.format(Locale.ROOT, "BOOM! · %.1f s", 5f * (1 - u / 0.75f)), c.add(0, 4.4, 0), BOOM, 1.5f);
						} else if (u < 0.85f) {
							for (int i = 0; i < 7; i++) {
								double a = i * 0.9 + time * 3;
								Vec3 p = c.add(Math.cos(a) * 5 * ((i % 3 + 1) / 3.0), 0, Math.sin(a) * 5 * ((i % 3 + 1) / 3.0));
								Gizmos.line(p, p.add(0, 18, 0), 0xFFFFF59D, 6f);
							}
							Gizmos.circle(c.add(0, 0.2, 0), 7f, GizmoStyle.stroke(0xFFFFF59D, 6f));
							text(Lang.t("hypixelslayer.fight_preview.lightning"), c.add(0, 4.4, 0), 0xFFFFF59D, 1.8f);
						} else {
							text(Lang.t("hypixelslayer.fight_preview.back_to_the_boss"), c.add(0, 4.4, 0), GREEN, 1.4f);
						}
						text(Lang.t("hypixelslayer.fight_preview.7_blocks"), c.add(dir.scale(7)).add(0, 0.6, 0), RED, 1f);
					}
					case BATS -> {
						swing = true;
						damageNumbers(c, false);
						boolean backstab = u > 0.55f && u < 0.72f;
						if (backstab) {
							Vec3 away = player.subtract(c).normalize();
							bossPos = player.add(away.scale(1.6));
							text("BACKSTAB", c.add(0, 4.4, 0), RED, 1.6f);
							text(Lang.t("hypixelslayer.fight_preview.leaps_behind_you"), bossPos.add(0, 2.2, 0), RED, 1f);
						} else {
							text(Lang.t("hypixelslayer.fight_preview.clear_the_bats"), c.add(0, 4.4, 0), 0xFFC9A0FF, 1.4f);
						}
						int alive = u < 0.4f ? 3 : u < 0.5f ? 2 : u < 0.9f ? 1 : 0;
						for (int i = 0; i < alive; i++) {
							double a = time * 2.2 + i * 2.1;
							batPos[i] = player.add(Math.cos(a) * 1.6, 2.2 + Math.sin(a * 1.7) * 0.4, Math.sin(a) * 1.6);
						}
					}
					case EGGS -> {
						Vec3 back = c.subtract(toViewer.scale(2.2 * Math.min(1f, u / 0.12f)));
						bossPos = back;
						for (int i = 0; i < 8; i++) {
							double a = i * Math.PI / 4;
							Gizmos.line(back.add(0, 1, 0), back.add(Math.cos(a) * 2.2, 0.1, Math.sin(a) * 2.2), WEB, 2f);
						}
						int sacs = seg.hits();
						float per = 0.8f / sacs;
						int done = 0;
						for (int i = 0; i < sacs; i++) {
							Vec3 sp = back.add(side.scale((i - (sacs - 1) / 2.0) * 0.9)).add(0, 2.6 + (i % 2) * 0.3, 0);
							float startShot = 0.15f + i * per;
							if (u > startShot + per) {
								done++;
								continue;
							}
							eggPos[i] = sp;
							if (u > startShot) {
								swing = false;
								int shots = 3 - (int) ((u - startShot) / per * 3);
								Vec3 eye = player.add(0, 1.5, 0);
								float k = ((u - startShot) / per * 3) % 1f;
								Gizmos.line(eye, eye.add(sp.add(0, 0.4, 0).subtract(eye).scale(k)), 0xFFDDDDDD, 3f);
								Gizmos.cuboid(new AABB(sp.x - 0.45, sp.y - 0.05, sp.z - 0.45, sp.x + 0.45, sp.y + 0.85, sp.z + 0.45), GizmoStyle.stroke(YELLOW, 2f));
								text(String.valueOf(Math.max(1, shots)), sp.add(0, 1.2, 0), 0xFFB9C46A, 1.2f);
							}
						}
						text(Lang.t("hypixelslayer.fight_preview.egg_sacs") + (sacs - done) + Lang.t("hypixelslayer.fight_preview.no_teleport"), c.add(0, 4.4, 0), 0xFFB9C46A, 1.4f);
					}
					case BROOD -> {
						if (u < 0.3f) {
							float k = u / 0.3f;
							Vec3 startP = c.add(side.scale(-6)).add(toViewer.scale(-1));
							broodPos = startP.add(c.add(side.scale(-1)).subtract(startP).scale(k));
							text(Lang.t("hypixelslayer.fight_preview.broodmother_comes"), c.add(0, 4.4, 0), RED, 1.5f);
						} else if (u < 0.38f) {
							burst(c.add(0, 1, 0), (u - 0.3f) / 0.08f * 3f, RED);
							name = "Conjoined Brood";
							flipped = true;
						} else {
							name = "Conjoined Brood";
							flipped = true;
							swing = u < 0.9f;
							if (u < 0.9f) damageNumbers(c, false);
							text(Lang.t("hypixelslayer.fight_preview.conjoined_brood_double_stats"), c.add(0, 4.4, 0), RED, 1.4f);
							if (u >= 0.9f) {
								deathTime = Math.min(20f, (u - 0.9f) / 0.08f * 20f);
								text(Lang.t("hypixelslayer.fight_preview.boss_slain"), c.add(0, 3.2, 0), GREEN, 1.8f);
							}
						}
						if (u < 0.3f) name = fight.bossName();
					}
					case CHIEF -> {
						int i = seg.hits();
						Vec3 tp = chiefPos[i];
						Vec3 stand = tp.add(home().subtract(tp).normalize().scale(1.4));
						String cn = FightScripts.CHIEF_NAME[i];
						if (u < 0.25f) {
							float k = u / 0.25f;
							bossPos = c.add(tp.subtract(c).scale(k)).add(0, Math.sin(k * Math.PI) * 1.5, 0);
							Gizmos.line(c.add(0, 1, 0), bossPos.add(0, 1, 0), PURPLE, 4f);
							text(Lang.t("hypixelslayer.fight_preview.flies_into_the") + cn, c.add(0, 4.4, 0), PURPLE, 1.4f);
						} else if (u < 0.75f) {
							hidden = true;
							bossPos = tp;
							possessed = i;
							killTarget = i;
							float k = Math.min(1f, (u - 0.25f) / 0.15f);
							player = player.add(stand.subtract(player).scale(k));
							swing = k >= 1f;
							text(Lang.t("hypixelslayer.fight_preview.kill_the_chief") + cn, c.add(0, 4.4, 0), GREEN, 1.4f);
						} else {
							if (u < 0.8f) burst(tp.add(0, 0.8, 0), (u - 0.75f) / 0.05f * 1.5f, PURPLE);
							float back = Math.max(0f, (u - 0.85f) / 0.15f);
							bossPos = tp.add(c.subtract(tp).scale(back));
							player = stand.add(home().subtract(stand).scale(back));
							text(Lang.t("hypixelslayer.fight_preview.boss_comes_out"), c.add(0, 4.4, 0), GREEN, 1.4f);
						}
					}
					case RUSH -> {
						swing = true;
						damageNumbers(c, false);
						if (u > 0.4f && u < 0.72f) {
							int i = seg.hits();
							float k = (u - 0.4f) / 0.32f;
							Vec3 from = chiefHome(i, time), to = player.add(player.subtract(from).normalize().scale(2.5));
							chiefPos[i] = from.add(to.subtract(from).scale(k));
							chiefDeathW[i] = -1f;
							player = player.add(side.scale(Math.sin(Math.min(1f, k * 1.6f) * Math.PI) * 1.4));
							text(Lang.t("hypixelslayer.fight_preview.spectrerush_dodge_sideways"), c.add(0, 4.4, 0), RED, 1.4f);
						} else {
							text(Lang.t("hypixelslayer.fight_preview.full_damage"), c.add(0, 4.4, 0), GREEN, 1.4f);
						}
					}
					case INVIS -> {
						int target = seg.hits(), wrong = 3;
						hidden = u < 0.8f;
						Vec3 wrongStand = chiefPos[wrong].add(home().subtract(chiefPos[wrong]).normalize().scale(1.4));
						Vec3 tp = chiefPos[target];
						Vec3 targetStand = tp.add(home().subtract(tp).normalize().scale(1.4));
						if (u < 0.22f) {
							text(String.format(Locale.ROOT, Lang.t("hypixelslayer.fight_preview.which_chief_wait_1f_s"), 4f * (1 - u / 0.22f)), c.add(0, 4.4, 0), PURPLE, 1.4f);
						} else if (u < 0.4f) {
							float k = Math.min(1f, (u - 0.22f) / 0.08f);
							player = player.add(wrongStand.subtract(player).scale(k));
							swing = k >= 1f;
							wrongChief = wrong;
							text(Lang.t("hypixelslayer.fight_preview.wrong_chief_only_20_damage"), c.add(0, 4.4, 0), RED, 1.4f);
						} else if (u < 0.8f) {
							if (u < 0.48f) burst(tp.add(0, 0.8, 0), (u - 0.4f) / 0.08f * 1.8f, PURPLE);
							killTarget = target;
							possessed = target;
							float k = Math.min(1f, Math.max(0f, (u - 0.48f) / 0.1f));
							player = wrongStand.add(targetStand.subtract(wrongStand).scale(k));
							swing = k >= 1f;
							text(Lang.t("hypixelslayer.fight_preview.teleport_it_s_the_explosive"), c.add(0, 4.4, 0), GREEN, 1.4f);
						} else {
							float back = Math.max(0f, (u - 0.88f) / 0.12f);
							bossPos = tp.add(c.subtract(tp).scale(back));
							player = targetStand.add(home().subtract(targetStand).scale(back));
							text(Lang.t("hypixelslayer.fight_preview.boss_comes_out"), c.add(0, 4.4, 0), GREEN, 1.4f);
						}
					}
					case FINAL -> {
						Vec3 far = c.subtract(toViewer.scale(4.5)).add(side.scale(2));
						Vec3 chase = far.add(home().subtract(far).normalize().scale(1.6));
						if (u < 0.18f) {
							float k = u / 0.18f;
							bossPos = c.add(player.subtract(c).scale(k * 0.8));
							text(Lang.t("hypixelslayer.fight_preview.dives_at_you"), c.add(0, 4.4, 0), RED, 1.5f);
						} else if (u < 0.5f) {
							float k = (u - 0.18f) / 0.32f;
							Vec3 near = c.add(player.subtract(c).scale(0.8));
							bossPos = near.add(far.subtract(near).scale(Math.min(1f, k * 1.5f)));
							player = player.add(chase.subtract(player).scale(k));
							for (int i = 0; i < 5; i++) {
								double a = i * 1.26 + time * 2;
								Vec3 f0 = player.add(Math.cos(a) * 1.2, 0, Math.sin(a) * 1.2);
								Gizmos.line(f0, f0.add(0, 0.9, 0), 0xFFF0F0F0, 5f);
								Gizmos.circle(f0.add(0, 0.05, 0), 0.4f, GizmoStyle.stroke(RED, 2f));
							}
							text(Lang.t("hypixelslayer.fight_preview.fangs_from_the_ground_stay"), c.add(0, 4.4, 0), RED, 1.3f);
						} else {
							bossPos = far;
							player = chase;
							swing = u < 0.85f;
							if (u < 0.85f) damageNumbers(far, false);
							if (u >= 0.85f) {
								deathTime = Math.min(20f, (u - 0.85f) / 0.1f * 20f);
								text(Lang.t("hypixelslayer.fight_preview.boss_slain"), far.add(0, 2.6, 0), GREEN, 1.8f);
							} else {
								text(Lang.t("hypixelslayer.fight_preview.full_damage"), c.add(0, 4.4, 0), GREEN, 1.4f);
							}
						}
					}
					case ATTUNE -> {
						swing = true;
						damageNumbers(c, false);
						text(Lang.t("hypixelslayer.fight_preview.follow_the_dagger_mode"), c.add(0, 4.4, 0), BOOM, 1.4f);
						if (time % 1f < 0.3f) text("Immolate", player.add(0, 2.2, 0), RED, 0.9f);
					}
					case DEMONS -> {
						boolean last = seg.hits() == 1;
						hidden = u < 0.9f;
						int slot = FightScripts.demonSlot(u), d = slot < 0 ? -1 : FightScripts.demonOf(seg, slot);
						if (u < 0.12f) {
							burst(c.add(0, 1, 0), u / 0.12f * 3f, BOOM);
							text(last ? Lang.t("hypixelslayer.fight_preview.last_split_sorrow_chestplate_ragnarok")
									: Lang.t("hypixelslayer.fight_preview.splits_use_ragnarok"), c.add(0, 4.4, 0), BOOM, 1.4f);
						} else if (d < 0) {
							burst(c.add(0, 1, 0), (u - 0.9f) / 0.1f * 2.5f, BOOM);
							text(Lang.t("hypixelslayer.fight_preview.boss_comes_back"), c.add(0, 4.4, 0), GREEN, 1.4f);
						} else {
							demonDeathW[d] = FightScripts.demonDeath(u, slot);
							boolean alive = demonDeathW[d] < 0;
							Vec3 dp = c;
							if (d == 0) {
								if (alive) {
									double base = time * 2.4;
									Vec3 from = c.add(0, 1.2, 0);
									double ga = Math.atan2(player.z - c.z, player.x - c.x), diff = 10;
									for (int b = 0; b < 2; b++) {
										double a = base + b * Math.PI;
										Gizmos.line(from, from.add(Math.cos(a) * 6, 0, Math.sin(a) * 6), BOOM, 7f);
										diff = Math.min(diff, Math.abs(Math.atan2(Math.sin(a - ga), Math.cos(a - ga))));
									}
									if (diff < 0.5) lift = (float) ((0.5 - diff) / 0.5) * 1.1f;
								}
								text(Lang.t("hypixelslayer.fight_preview.quazii_dodge_the_beam_it"), c.add(0, 4.4, 0), BOOM, 1.4f);
							} else {
								float local = (u - FightScripts.slotStart(slot)) / 0.4f;
								dp = c.add(side.scale(Math.sin(local * Math.PI * 2) * 2.6));
								for (int k = 1; k <= 12; k++) {
									float lt = Math.max(0f, local - k * 0.025f);
									Vec3 tp = c.add(side.scale(Math.sin(lt * Math.PI * 2) * 2.6)).add(0, 0.1, 0);
									Gizmos.point(tp, k % 2 == 0 ? BOOM : 0xFFFFD166, 9f);
									Gizmos.line(tp, tp.add(0, 0.5 + Math.sin(time * 18 + k) * 0.15, 0), BOOM, 4f);
								}
								text(Lang.t("hypixelslayer.fight_preview.typhoeus_don_t_walk_through"), c.add(0, 4.4, 0), BOOM, 1.4f);
							}
							demonPos[d] = dp;
							if (alive) {
								swing = true;
								damageNumbers(dp, false);
								int att = FightScripts.DEMON_ATT[d];
								text(FightScripts.DEMON_NAME[d] + " · " + FightScripts.ATT[att] + " · " + FightScripts.demonHits(u, slot) + (FightScripts.demonHits(u, slot) == 1 ? " Hit" : " Hits"), dp.add(0, 3.0, 0), FightScripts.ATT_COLOR[att], 1.2f);
							}
						}
					}
					case PILLAR -> {
						Vec3 target = c.add(toViewer.scale(2.6)).add(side.scale(-1.8));
						Vec3 stand = target.add(toViewer.scale(0.9));
						if (u < 0.15f) {
							float k = u / 0.15f;
							Vec3 from = c.add(0, 2.2, 0);
							burst(from.add(target.subtract(from).scale(k)).add(0, Math.sin(k * Math.PI) * 2, 0), 0.3f, BOOM);
							swing = true;
							damageNumbers(c, false);
							text(Lang.t("hypixelslayer.fight_preview.throws_fire_pillar"), c.add(0, 4.4, 0), BOOM, 1.4f);
						} else if (u < 0.72f) {
							pillarPos = target;
							int secs = (int) Math.ceil(7 * (1 - (u - 0.15f) / 0.85f));
							float k = Math.min(1f, (u - 0.15f) / 0.12f);
							player = player.add(stand.subtract(player).scale(k));
							int hits = 8;
							if (u > 0.27f) {
								hits = Math.max(1, 8 - (int) ((u - 0.27f) / 0.45f * 8));
								swing = true;
							}
							text(secs + " s · " + hits + (hits == 1 ? " Hit" : " Hits"), target.add(0, 4.6, 0), BOOM, 1.3f);
							text(Lang.t("hypixelslayer.fight_preview.fire_pillar_break_it"), c.add(0, 4.4, 0), BOOM, 1.4f);
						} else {
							if (u < 0.8f) burst(target.add(0, 1.2, 0), (u - 0.72f) / 0.08f * 2f, BOOM);
							float back = Math.min(1f, (u - 0.72f) / 0.1f);
							player = stand.add(home().subtract(stand).scale(back));
							swing = true;
							damageNumbers(c, false);
							text(Lang.t("hypixelslayer.fight_preview.pillar_gone_full_damage"), c.add(0, 4.4, 0), GREEN, 1.4f);
						}
					}
					case PITS -> {
						Gizmos.cuboid(new AABB(player.x - 0.5, player.y, player.z - 0.5, player.x + 0.5, player.y + 0.5, player.z + 0.5),
								GizmoStyle.strokeAndFill(0xFF8A7360, 2f, 0x995A4636));
						Vec3 spot = player;
						lift = 0.5f;
						if (u >= 0.85f) {
							deathTime = Math.min(20f, (u - 0.85f) / 0.1f * 20f);
							text(Lang.t("hypixelslayer.fight_preview.boss_slain"), c.add(0, 3.2, 0), GREEN, 1.8f);
						} else {
							swing = true;
							damageNumbers(c, false);
							float cycle = 2.5f;
							for (int i = 0; i < 3; i++) {
								float t = time + i * 0.8f;
								int round = (int) Math.floor(t / cycle);
								float ph = t - round * cycle;
								double a = i * 2.1 + round * 1.3;
								Vec3 pit = spot.add(Math.cos(a) * 2.4, 0.06, Math.sin(a) * 2.4);
								if (ph < 1.5f) Gizmos.circle(pit, 0.9f, GizmoStyle.stroke(RED, 3f));
								else {
									for (float r = 0.2f; r <= 0.9f; r += 0.23f) Gizmos.circle(pit, r, GizmoStyle.stroke(BOOM, 4f));
									Gizmos.line(pit, pit.add(0, 0.8 + Math.sin(time * 20 + i) * 0.2, 0), 0xFFFFD166, 5f);
								}
							}
							if (time % 5f < 0.7f) {
								Gizmos.circle(spot.add(0, 1.0, 0), 1.0f, GizmoStyle.stroke(0xFFFFD166, 4f));
								text("Wither Impact", spot.add(0, 2.7, 0), 0xFFFFD166, 1.1f);
							}
							text(Lang.t("hypixelslayer.fight_preview.fire_pits_stay_on_the"), c.add(0, 4.4, 0), BOOM, 1.4f);
						}
					}
				}
				// Waffe des Spielers, Overflux Orb, Heilen, Voidgloom Tank Zombies und Pfeile, Dolch mit Modus
				actorWeapon = FightWeapons.at(fight, seg, u, time);
				if (idx > 0) {
					orbPos = home().add(side.scale(-1.4)).add(0, 2.3 + Math.sin(time * 2) * 0.08, 0);
					Gizmos.circle(home().add(side.scale(-1.4)).add(0, 0.05, 0), 1.6f, GizmoStyle.stroke(0x80FFD166, 2f));
				} else if (u > 0.5f) {
					text(Lang.t("hypixelslayer.fight_preview.place_overflux_power_orb"), player.add(0, 2.6, 0), 0xFFFFD166, 1.0f);
				}
				if (FightWeapons.healing(fight, seg, u)) {
					text(Lang.t("hypixelslayer.fight_preview.florid_zombie_sword_heal"), player.add(0, 2.6, 0), GREEN, 1.1f);
					for (int i = 0; i < 6; i++) {
						double a = time * 3 + i;
						Gizmos.point(player.add(Math.cos(a) * 0.6, 0.5 + (i * 0.3 + time) % 1.8, Math.sin(a) * 0.6), GREEN, 7f);
					}
				}
				if (seg.kind() == Kind.SHIELD && fight.type().startsWith("Voidgloom")) {
					float tu = FightWeapons.tankUntil();
					if (u > tu * 0.5f) {
						tankPos[0] = c.add(side.scale(1.3)).add(toViewer.scale(0.9));
						tankPos[1] = c.add(side.scale(-1.3)).add(toViewer.scale(0.9));
					}
					if (u < tu) {
						text(Lang.t("hypixelslayer.fight_preview.reaper_scythe_summon_tank_zombies"), player.add(0, 2.6, 0), 0xFF7CFC9A, 1.1f);
					} else {
						Vec3 eye = player.add(0, 1.5, 0);
						for (int k = 0; k < 3; k++) {
							float q = (time * 3 + k / 3f) % 1f;
							Vec3 tgt = c.add(side.scale((k - 1) * 0.35)).add(0, 1.6, 0);
							Vec3 tip = eye.add(tgt.subtract(eye).scale(q));
							Gizmos.line(tip, eye.add(tgt.subtract(eye).scale(Math.max(0, q - 0.12))), 0xFFE8E8E8, 3f);
						}
						text("Terminator", player.add(0, 2.6, 0), 0xFFFFD166, 1.0f);
					}
				}
				if (actorWeapon == FightWeapons.Weapon.PYROCHAOS || actorWeapon == FightWeapons.Weapon.DEATHRIPPER) {
					int mode = -1;
					int ds = seg.kind() == Kind.DEMONS ? FightScripts.demonSlot(u) : -1;
					if (ds >= 0) mode = FightScripts.DEMON_ATT[FightScripts.demonOf(seg, ds)];
					else {
						int[] ba = FightScripts.bossAttunement(fight, time);
						if (ba != null) mode = ba[0];
					}
					if (mode >= 0) {
						String dn = actorWeapon == FightWeapons.Weapon.PYROCHAOS ? "Pyrochaos" : "Deathripper";
						text(dn + " · " + FightScripts.ATT[mode], player.add(0, 3.0, 0), FightScripts.ATT_COLOR[mode], 0.9f);
					}
				}
				// Inferno: Attunement läuft den ganzen Kampf über weiter (Ashen, Spirit, Auric, Crystal, dann wieder von vorn)
				int[] att = FightScripts.bossAttunement(fight, time);
				if (att != null && !hidden) {
					int col = FightScripts.ATT_COLOR[att[0]];
					Gizmos.circle(bossPos.add(0, 0.1, 0), 1.3f + (float) Math.sin(time * 6) * 0.1f, GizmoStyle.stroke(col, 4f));
					text(FightScripts.ATT[att[0]] + " · " + att[1] + (att[1] == 1 ? " Hit" : " Hits"), bossPos.add(0, 3.4, 0), col, 1.5f);
					if (att[1] == 8 && time > 3f) text(Lang.t("hypixelslayer.fight_preview.switch_mode"), player.add(0, 2.6, 0), col, 1.1f);
				}
				// Sven: Chief Namen und Markierungen (wie die echte Bosshilfe: grüner Rahmen und KILL)
				if (sven) {
					for (int i = 0; i < 4; i++) {
						if (chiefDeathW[i] >= 0) continue;
						Vec3 p = chiefPos[i];
						text(FightScripts.CHIEF_NAME[i], p.add(0, 1.5, 0), FightScripts.CHIEF_COLOR[i], 1f);
						AABB box = new AABB(p.x - 0.5, p.y, p.z - 0.5, p.x + 0.5, p.y + 1.0, p.z + 0.5);
						if (possessed == i) Gizmos.circle(p.add(0, 0.05, 0), 1.0f, GizmoStyle.stroke(PURPLE, 3f));
						if (killTarget == i) {
							Gizmos.cuboid(box, GizmoStyle.stroke(GREEN, 3f));
							text("KILL", p.add(0, 2.0, 0), GREEN, 1.5f);
						}
						if (wrongChief == i) Gizmos.cuboid(box, GizmoStyle.stroke(RED, 3f));
					}
				}
				// Lebensanzeige über dem Boss
				float hp = seg.hpFrom() + (seg.hpTo() - seg.hpFrom()) * u;
				boolean prot = seg.kind() == Kind.SHIELD || seg.kind() == Kind.LASER || seg.kind() == Kind.THERMO || seg.kind() == Kind.EGGS || seg.kind() == Kind.DEMONS;
				if (!hidden && deathTime == 0) {
					String v = hp <= 0 ? "0" : hp >= 10 ? String.format(Locale.ROOT, "%.0fM", hp) : String.format(Locale.ROOT, "%.1fM", hp);
					text(name + " · " + v, bossPos.add(0, fight.entity().equals("wolf") ? 1.7 : fight.entity().equals("blaze") || fight.entity().equals("cave_spider") ? 2.6 : 3.25, 0), prot ? PINK : RED, 1f);
				}
			}
		}
		actorPos = player.add(0, lift, 0);
		actorSwing = swing && !ended;
	}

	/** Revenant: Position auf dem Kreis um den Boss (der Spieler läuft rückwärts im Kreis). */
	private static Vec3 orbitPos(float t) {
		double base = Math.atan2(home().z - center.z, home().x - center.x);
		double a = base + t * 0.6;
		return center.add(Math.cos(a) * 3.5, 0, Math.sin(a) * 3.5);
	}

	private static void text(String s, Vec3 pos, int color, float scale) {
		Gizmos.billboardText(s, pos, TextGizmo.Style.forColorAndCentered(color).withScale(scale));
	}

	private static void burst(Vec3 c, float r, int color) {
		for (int i = 0; i < 10; i++) {
			double a = i * Math.PI / 5;
			Gizmos.point(c.add(Math.cos(a) * r, Math.sin(a * 2) * 0.3, Math.sin(a) * r), color, 6f);
		}
	}

	private static void damageNumbers(Vec3 c, boolean slow) {
		float rate = slow ? 3 : 5;
		int n = (int) (time * rate);
		for (int i = 0; i < 3; i++) {
			int k = n - i;
			float age = time * rate - k;
			double dx = (Math.floorMod(k * 37, 30) - 15) / 15.0;
			String v = String.format(Locale.ROOT, "%d,%03d,%03d", 1 + Math.floorMod(k, 3), Math.floorMod(k * 137, 1000), Math.floorMod(k * 71, 1000));
			text(v, c.add(side.scale(dx)).add(0, 2.6 + age * 0.5, 0), 0xFFFFD166, 0.9f);
		}
	}

	// ------------------------------------------------------------------ Modelle

	/** Aus dem EntityRendererMixin: Namensschilder der Darsteller aus, Pose des Bosses (Sitzen, Mund, Umfallen, unsichtbar beim Erscheinen). */
	public static void adjust(Entity e, EntityRenderState st) {
		if (!isPuppet(e)) return;
		st.nameTag = null;
		st.outlineColor = 0;
		int id = e.getId();
		if (id <= CHIEF_ID && id > CHIEF_ID - 4) {
			int i = CHIEF_ID - id;
			if (st instanceof net.minecraft.client.renderer.entity.state.WolfRenderState w) {
				w.texture = FightScripts.wolfTexture(FightScripts.CHIEF_TEX[i]);
				w.isAngry = true;
			}
			if (st instanceof LivingEntityRenderState l) l.deathTime = Math.max(0, chiefDeathW[i]);
			return;
		}
		if (id <= DEMON_ID && id > DEMON_ID - 2) {
			if (st instanceof LivingEntityRenderState l) l.deathTime = Math.max(0, demonDeathW[DEMON_ID - id]);
			return;
		}
		if (id != BOSS_ID && id != TOP_ID) return;
		if (st instanceof net.minecraft.client.renderer.entity.state.WolfRenderState w) {
			w.texture = FightScripts.wolfTexture(FightScripts.BOSS_WOLF_TEX);
			w.isAngry = true;
		}
		if (st instanceof HumanoidRenderState h) h.isPassenger = sits;
		if (st instanceof EndermanRenderState en) en.isCreepy = creepy;
		if (st instanceof LivingEntityRenderState l) {
			l.deathTime = deathTime;
			l.isUpsideDown = flipped;
			if (hidden) {
				l.isInvisible = true;
				l.isInvisibleToPlayer = true;
			}
		}
	}

	/**
	 * Kopf mit der echten Nukekubi Textur. Wert aus SkyHanni-REPO (MIT), constants/Skulls.json, Eintrag "MOB_NUKEKUBI".
	 * Die Textur selbst lädt Minecraft wie jeden Spielerkopf von textures.minecraft.net.
	 */
	private static final String NUKEKUBI_TEXTURE = "eyJ0aW1lc3RhbXAiOjE1MzQ5NjM0MzU5NjIsInByb2ZpbGVJZCI6ImQzNGFhMmI4MzFkYTRkMjY5NjU1ZTMzYzE0M2YwOTZjIiwicHJvZmlsZU5hbWUiOiJFbmRlckRyYWdvbiIsInNpZ25hdHVyZVJlcXVpcmVkIjp0cnVlLCJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZWIwNzU5NGUyZGYyNzM5MjFhNzdjMTAxZDBiZmRmYTExMTVhYmVkNWI5YjIwMjllYjQ5NmNlYmE5YmRiYjRiMyJ9fX0=";
	private static ItemStack nukekubi;

	static ItemStack nukekubiHead() {
		if (nukekubi == null) {
			ItemStack s = new ItemStack(Items.PLAYER_HEAD);
			PropertyMap props = new PropertyMap(com.google.common.collect.ImmutableMultimap.of("textures", new Property("textures", NUKEKUBI_TEXTURE)));
			s.set(DataComponents.PROFILE, ResolvableProfile.createResolved(
					new GameProfile(UUID.fromString("d34aa2b8-31da-4d26-9655-e33c143f096c"), "Nukekubi", props)));
			nukekubi = s;
		}
		return nukekubi.copy();
	}

	// ------------------------------------------------------------------ HUD

	public static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!running || fight == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null) return;
		Seg seg = fight.segs().get(fight.indexAt(time));
		int w = Math.min(300, g.guiWidth() - 20), x = (g.guiWidth() - w) / 2, y = 6;
		List<String> lines = Ui.wrap(mc.font, seg.text(), Ui.SMALL, w - 16);
		int h = 34 + lines.size() * 10;
		Ui.box(g, x, y, w, h, 4, 0xD00D1015, Ui.PANEL_BORDER);
		int c = GuideBase.kindColor(seg.phaseKind());
		Ui.draw(g, mc.font, Lang.t("hypixelslayer.fight_preview_world.fight_preview") + fight.label() + " · " + seg.name(), Ui.SEMIBOLD, x + 8, y + 6, c);
		float shown = Math.min(time, total);
		String clock = String.format(Locale.ROOT, "%d:%02d / %d:%02d", (int) shown / 60, (int) shown % 60, (int) total / 60, (int) total % 60);
		Ui.draw(g, mc.font, clock, Ui.SMALL, x + w - 8 - Ui.width(mc.font, clock, Ui.SMALL), y + 7, Ui.TEXT_MUTED);
		int ly = y + 19;
		for (String l : lines) {
			Ui.draw(g, mc.font, l, Ui.SMALL, x + 8, ly, Ui.TEXT);
			ly += 10;
		}
		int bx = x + 8, bw = w - 16, by = y + h - 11;
		g.fill(bx, by, bx + bw, by + 3, 0xFF1A1F27);
		g.fill(bx, by, bx + (int) (bw * Math.min(1f, time / total)), by + 3, c);
		String hint = shiftTicks > 0 ? Lang.t("hypixelslayer.fight_preview_world.ending") : Lang.t("hypixelslayer.fight_preview_world.hold_shift_stop");
		Ui.drawCentered(g, mc.font, hint, Ui.SMALL, g.guiWidth() / 2, y + h + 4, Ui.TEXT_MUTED, true);
	}

	/** Der Spieler Darsteller: dein Skin, nicht anklickbar, nicht schiebbar. */
	/** Spieler Darsteller mit deinem Skin und deiner Rüstung (ohne Rüstung: Diamant); die Waffe setzt die Vorschau je Phase. */
	static Actor newActor(ClientLevel lvl, int id) {
		Minecraft mc = Minecraft.getInstance();
		Actor a = new Actor(lvl, new GameProfile(UUID.randomUUID(), mc.player.getName().getString()));
		a.setId(id);
		a.setNoGravity(true);
		EquipmentSlot[] armor = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		boolean wearsArmor = false;
		for (EquipmentSlot slot : armor) wearsArmor |= !mc.player.getItemBySlot(slot).isEmpty();
		ItemStack[] fallback = {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
				new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS)};
		for (int i = 0; i < armor.length; i++) a.setItemSlot(armor[i], wearsArmor ? mc.player.getItemBySlot(armor[i]).copy() : fallback[i]);
		a.setItemSlot(EquipmentSlot.MAINHAND, FightWeapons.stack(FightWeapons.Weapon.ORB));
		return a;
	}

	static final class Actor extends RemotePlayer {
		Actor(ClientLevel level, GameProfile profile) {
			super(level, profile);
		}

		@Override
		public PlayerSkin getSkin() {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null ? mc.player.getSkin() : super.getSkin();
		}

		@Override
		public boolean isPickable() {
			return false;
		}

		@Override
		public boolean isPushable() {
			return false;
		}

		@Override
		public boolean canBeCollidedWith(Entity other) {
			return false;
		}
	}
}
