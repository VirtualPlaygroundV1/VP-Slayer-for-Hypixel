package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightPreviewScreen.Kind;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightPreviewScreen.Seg;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.mojang.authlib.GameProfile;
import com.mojang.math.Transformation;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.UUID;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.List;
import java.util.Locale;

/**
 * PROTOTYP Kampfvorschau "in der Welt" (Weg A): derselbe Ablauf wie im Kino Bildschirm, aber etwa 7 Blöcke vor dem Spieler.
 * Der Boss ist ein Enderman, der NUR auf diesem Client in die Welt gesetzt wird (negative ID, nicht anklickbar, nicht schiebbar,
 * der Server erfährt nichts). Effekte über Minecrafts Gizmo System, Texte oben als HUD. Beenden: Shift gedrückt halten.
 */
public final class FightPreviewWorld {
	public static final int PUPPET_ID = -424_243;
	private static final int PINK = 0xFFFF6FD8, LASER = 0xFFE040FB, CYAN = 0xFF6FF3FF, RED = 0xFFFF4D5E, GREEN = 0xFF4ADE80,
			PURPLE = 0xFFB46CFF, YELLOW = 0xFFFFD000;

	private static boolean running;
	private static List<Seg> script;
	private static float time, total;
	private static long lastNanos;
	private static Vec3 center, toViewer, side;
	private static float bossYaw;
	private static Enderman boss;
	private static ClientLevel level;
	private static int shiftTicks, ticks;
	// Zustand des aktuellen Frames für die Modell Anpassung
	private static boolean sits, creepy, hidden;
	private static float deathTime;

	// Weitere Darsteller, ebenfalls nur auf diesem Client: Spieler, Beacon, drei Köpfe
	private static final int ACTOR_ID = -424_244, BEACON_ID = -424_245, HEAD_ID = -424_246;
	private static Actor actor;
	private static Display.ItemDisplay beaconDisplay;
	private static final Display.ItemDisplay[] headDisplays = new Display.ItemDisplay[3];
	// Sollwerte aus dem letzten Frame, angewendet im Tick
	private static Vec3 actorPos, beaconPos;
	private static boolean actorSwing;
	private static final Vec3[] headPos = new Vec3[3];

	private FightPreviewWorld() {}

	public static boolean running() {
		return running;
	}

	/** Startet die Vorschau vor dem Spieler, ab Sekunde {@code from}. */
	static void start(List<Seg> s, float from) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || s == null) return;
		stop(false);
		Vec3 look = mc.player.getViewVector(1f);
		Vec3 flat = new Vec3(look.x, 0, look.z);
		if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(0, 0, 1);
		flat = flat.normalize();
		center = mc.player.position().add(flat.scale(7));
		toViewer = flat.scale(-1);
		side = new Vec3(-toViewer.z, 0, toViewer.x);
		bossYaw = (float) Math.toDegrees(Math.atan2(toViewer.z, toViewer.x)) - 90f;

		@SuppressWarnings("unchecked")
		EntityType<Enderman> type = (EntityType<Enderman>) BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("enderman"));
		boss = new Puppet(type, mc.level);
		boss.setId(PUPPET_ID);
		boss.setNoGravity(true);
		place();
		mc.level.addEntity(boss);

		// Spieler Darsteller mit deinem Skin und einem Schwert
		actor = new Actor(mc.level, new GameProfile(UUID.randomUUID(), mc.player.getName().getString()));
		actor.setId(ACTOR_ID);
		actor.setNoGravity(true);
		ItemStack hand = mc.player.getMainHandItem();
		actor.setItemSlot(EquipmentSlot.MAINHAND, hand.isEmpty() ? new ItemStack(Items.DIAMOND_SWORD) : hand.copy());
		// Rüstung wie im Kino: deine eigene angezogene Rüstung, ohne Rüstung eine Diamantrüstung
		EquipmentSlot[] armor = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		boolean wearsArmor = false;
		for (EquipmentSlot slot : armor) wearsArmor |= !mc.player.getItemBySlot(slot).isEmpty();
		ItemStack[] fallback = {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
				new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS)};
		for (int i = 0; i < armor.length; i++) {
			actor.setItemSlot(armor[i], wearsArmor ? mc.player.getItemBySlot(armor[i]).copy() : fallback[i]);
		}
		actorPos = ghostHome();
		actor.snapTo(actorPos.x, actorPos.y, actorPos.z, yawTo(actorPos, center), 0f);
		actor.setOldPosAndRot();
		mc.level.addEntity(actor);

		// Beacon und Köpfe als echte Items (Item Displays), leer = unsichtbar
		beaconDisplay = display(mc.level, BEACON_ID, 0.9f, Display.BillboardConstraints.FIXED);
		for (int i = 0; i < 3; i++) headDisplays[i] = display(mc.level, HEAD_ID - i, 1.1f, Display.BillboardConstraints.CENTER);
		beaconPos = null;
		java.util.Arrays.fill(headPos, null);
		level = mc.level;
		script = s;
		total = 0;
		for (Seg g : s) total += g.dur();
		time = Math.max(0, Math.min(from, total - 0.1f));
		lastNanos = 0;
		shiftTicks = 0;
		running = true;
	}

	/** Beendet die Vorschau und entfernt den Boss wieder. */
	public static void stop(boolean message) {
		if (!running) return;
		running = false;
		Minecraft mc = Minecraft.getInstance();
		if (level != null && level == mc.level) {
			for (int id : new int[] {PUPPET_ID, ACTOR_ID, BEACON_ID, HEAD_ID, HEAD_ID - 1, HEAD_ID - 2}) {
				if (level.getEntity(id) != null) level.removeEntity(id, Entity.RemovalReason.DISCARDED);
			}
		}
		boss = null;
		actor = null;
		beaconDisplay = null;
		java.util.Arrays.fill(headDisplays, null);
		level = null;
		if (message && mc.player != null) {
			io.github.virtualplaygroundv1.hypixelslayer.client.slayer.SlayerTracker.chat(Component.literal(Lang.t("Kampfvorschau beendet. Du findest sie jederzeit im Slayer Guide.",
					"Fight preview ended. You can find it in the Slayer Guide at any time.")));
		}
	}

	private static void place() {
		boss.snapTo(center.x, center.y, center.z, bossYaw, 0f);
		boss.setYBodyRot(bossYaw);
		boss.setYHeadRot(bossYaw);
		boss.setOldPosAndRot();
	}

	/** Jeder Client Tick: aufräumen bei Weltwechsel, Shift zum Beenden, Boss an seinem Platz halten. */
	public static void tick() {
		if (!running) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != level || mc.player == null || boss == null) {
			running = false;
			boss = null;
			level = null;
			return;
		}
		if (mc.gui.screen() == null && mc.options.keyShift.isDown()) {
			if (++shiftTicks >= 15) {
				stop(true);
				return;
			}
		} else shiftTicks = 0;
		place();
		ticks++;
		// Spieler Darsteller: laufen (setPos, damit die Laufanimation entsteht), zum Boss schauen, beim Schlagen schwingen
		if (actor != null && actorPos != null) {
			actor.setPos(actorPos.x, actorPos.y, actorPos.z);
			float yaw = yawTo(actorPos, center);
			actor.setYRot(yaw);
			actor.setYBodyRot(yaw);
			actor.setYHeadRot(yaw);
			if (actorSwing && ticks % 5 == 0) actor.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
		}
		showItem(beaconDisplay, beaconPos, new ItemStack(Items.BEACON), ticks * 4f);
		for (int i = 0; i < 3; i++) showItem(headDisplays[i], headPos[i], nukekubiHead(), 0f);
		if (time >= total + 2f) stop(true);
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

	private static Vec3 ghostHome() {
		return center.add(toViewer.scale(3.2)).add(side.scale(1.4));
	}

	private static float yawTo(Vec3 from, Vec3 to) {
		return (float) Math.toDegrees(Math.atan2(to.z - from.z, to.x - from.x)) - 90f;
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
		if (d.getItemStack().isEmpty()) d.setItemStack(stack);
		d.snapTo(pos.x, pos.y, pos.z, yaw, 0f);
		d.setOldPosAndRot();
	}

	// ------------------------------------------------------------------ Welt

	public static void render(LevelExtractionContext ctx) {
		if (!running || center == null) return;
		long now = System.nanoTime();
		if (lastNanos != 0) time += (now - lastNanos) / 1_000_000_000f;
		lastNanos = now;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;

		int idx = 0;
		float start = 0;
		for (int i = 0; i < script.size(); i++) {
			if (time < start + script.get(i).dur() || i == script.size() - 1) {
				idx = i;
				break;
			}
			start += script.get(i).dur();
		}
		Seg seg = script.get(idx);
		float u = Math.max(0f, Math.min(1f, (time - start) / seg.dur()));
		boolean ended = time >= total;

		sits = false;
		creepy = false;
		hidden = false;
		deathTime = 0;
		Vec3 c = center;
		// Spieler Darsteller = so steht ein Spieler im echten Kampf
		Vec3 ghost = ghostHome();
		float ghostLift = 0;
		boolean swing = false;
		beaconPos = null;
		java.util.Arrays.fill(headPos, null);

		try (Gizmos.TemporaryCollection ignored = mc.levelExtractor.collectPerFrameMainThreadGizmos()) {
			Gizmos.circle(c.add(0, 0.05, 0), 6f, GizmoStyle.stroke(0x90B46CFF, 2f));
			if (!ended) {
				switch (seg.kind()) {
					case SPAWN -> {
						for (int i = 0; i < 20; i++) {
							double a = i * Math.PI * 2 / 20 + time;
							double r = (1 - u) * 4 + 0.3;
							Gizmos.point(c.add(Math.cos(a) * r, 1.5 + Math.sin(a * 2) * 0.5, Math.sin(a) * r), PURPLE, 6f);
						}
						hidden = u < 0.55f;
					}
					case SHIELD -> {
						creepy = true;
						swing = true;
						int hits = Math.max(0, Math.round(seg.hits() * (1 - u)));
						Gizmos.cuboid(new AABB(c.x - 0.7, c.y, c.z - 0.7, c.x + 0.7, c.y + 3.2, c.z + 0.7),
								GizmoStyle.strokeAndFill(PINK, 3f, 0x33FF6FD8));
						text(Lang.t("HIT SCHILD · ", "HIT SHIELD · ") + hits, c.add(0, 4.2, 0), PINK, 1.6f);
					}
					case DAMAGE -> {
						creepy = true;
						swing = true;
						damageNumbers(c, false);
					}
					case LASER -> {
						sits = true;
						float sitPart = 0.3f;
						text(Lang.t("UNVERWUNDBAR", "INVULNERABLE"), c.add(0, 3.6, 0), LASER, 1.1f);
						if (u >= sitPart) {
							float lu = (u - sitPart) / (1 - sitPart);
							double base = lu * Math.PI * 2 * 1.5;
							Vec3 from = c.add(0, 1.0, 0);
							double ga = Math.atan2(ghost.z - c.z, ghost.x - c.x), diff = 10;
							for (int b = 0; b < 4; b++) {
								double a = base + b * Math.PI / 2;
								Gizmos.line(from, from.add(Math.cos(a) * 6.5, 0, Math.sin(a) * 6.5), LASER, 7f);
								diff = Math.min(diff, Math.abs(Math.atan2(Math.sin(a - ga), Math.cos(a - ga))));
							}
							if (diff < 0.5) ghostLift = (float) ((0.5 - diff) / 0.5) * 1.1f;
							text(String.format(Locale.ROOT, "LASER · %.1f s", 6f * (1 - lu)), c.add(0, 4.4, 0), LASER, 1.6f);
						} else {
							text(String.format(Locale.ROOT, Lang.t("sitzt · %.1f s", "sitting · %.1f s"), 8f * (1 - u / sitPart)), c.add(0, 4.4, 0), LASER, 1.6f);
						}
					}
					case BEACON -> {
						creepy = true;
						Vec3 target = c.add(toViewer.scale(2.6)).add(side.scale(-1.8));
						Vec3 held = c.add(0, 3.4, 0);
						if (u < 0.28f) {
							beaconPos = held;
							text(Lang.t("hält Beacon", "holding beacon"), held.add(0, 0.9, 0), CYAN, 1.1f);
						} else if (u < 0.42f) {
							float k = (u - 0.28f) / 0.14f;
							Vec3 p = held.add(target.subtract(held).scale(k)).add(0, Math.sin(k * Math.PI) * 2, 0);
							beaconPos = p;
						} else if (u < 0.82f) {
							beaconPos = target;
							Gizmos.line(target.add(0, 0.5, 0), target.add(0, 25, 0), CYAN, 5f);
							float k = Math.min(1f, (u - 0.42f) / 0.15f);
							Vec3 stand = target.add(toViewer.scale(0.9));
							ghost = ghost.add(stand.subtract(ghost).scale(k));
							swing = u > 0.57f;
							if (u > 0.57f) {
								int hits = (int) Math.max(0, 5 - (u - 0.57f) / 0.25f * 5);
								text(Lang.t("zerstören · ", "break · ") + hits, target.add(0, 1.6, 0), CYAN, 1.3f);
							}
						} else {
							float r = (u - 0.82f) / 0.18f * 1.5f;
							for (int i = 0; i < 10; i++) {
								double a = i * Math.PI / 5;
								Gizmos.point(target.add(Math.cos(a) * r, 0.5, Math.sin(a) * r), CYAN, 6f);
							}
							ghost = target.add(toViewer.scale(0.9));
							damageNumbers(c, true);
							swing = true;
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
							boolean soon = u > gone - 0.08f;
							headPos[i] = h.add(0, -0.3, 0);
							if (soon) Gizmos.cuboid(new AABB(h.x - 0.35, h.y - 0.35, h.z - 0.35, h.x + 0.35, h.y + 0.35, h.z + 0.35), GizmoStyle.stroke(YELLOW, 2.5f));
						}
						text(Lang.t("Köpfe: ", "Heads: ") + left, c.add(0, 4.4, 0), YELLOW, 1.5f);
					}
					case FINISH -> {
						creepy = true;
						if (u < 0.6f) damageNumbers(c, false);
						swing = u < 0.55f;
						if (u > 0.55f && u < 0.8f) {
							float k = (u - 0.55f) / 0.25f;
							Gizmos.circle(c.add(0, 0.2, 0), Math.max(0.2f, k * 6f), GizmoStyle.stroke(PURPLE, 4f));
							text(Lang.t("TODESAURA", "DEATH AURA"), c.add(0, 4.4, 0), PURPLE, 1.6f);
						}
						if (u >= 0.8f) {
							deathTime = Math.min(20f, (u - 0.8f) / 0.12f * 20f);
							text(Lang.t("BOSS BESIEGT", "BOSS SLAIN"), c.add(0, 3.2, 0), GREEN, 1.8f);
						}
					}
				}
				// Lebensanzeige über dem Boss
				float hp = seg.hpFrom() + (seg.hpTo() - seg.hpFrom()) * u;
				boolean prot = seg.kind() == Kind.SHIELD || seg.kind() == Kind.LASER;
				if (!hidden && deathTime == 0) {
					text("Voidgloom Seraph IV · " + (hp <= 0 ? "0" : String.format(Locale.ROOT, "%.0fM", hp)), c.add(0, 3.25, 0), prot ? PINK : RED, 1f);
				}
			} else {
				deathTime = 20f;
			}
			// Spieler Darsteller: Sollwerte, der Tick bewegt ihn
			actorPos = ghost.add(0, ghostLift, 0);
			actorSwing = swing;
		}
	}

	private static void text(String s, Vec3 pos, int color, float scale) {
		Gizmos.billboardText(s, pos, TextGizmo.Style.forColorAndCentered(color).withScale(scale));
	}

	private static void damageNumbers(Vec3 c, boolean slow) {
		float rate = slow ? 3 : 5;
		int n = (int) (time * rate);
		for (int i = 0; i < 3; i++) {
			int k = n - i;
			float age = time * rate - k;
			double dx = ((k * 37) % 30 - 15) / 15.0;
			String v = String.format(Locale.ROOT, "%d,%03d,%03d", 1 + Math.floorMod(k, 3), Math.floorMod(k * 137, 1000), Math.floorMod(k * 71, 1000));
			text(v, c.add(side.scale(dx)).add(0, 2.6 + age * 0.5, 0), 0xFFFFD166, 0.9f);
		}
	}

	// ------------------------------------------------------------------ Modell

	/** Aus dem EntityRendererMixin: Pose des Vorschau Bosses setzen (Sitzen, Mund, Umfallen, unsichtbar beim Erscheinen). */
	public static void adjust(Entity e, EntityRenderState st) {
		if (!running) return;
		int id = e.getId();
		if (id <= ACTOR_ID && id >= HEAD_ID - 2) {
			st.nameTag = null;
			st.outlineColor = 0;
			return;
		}
		if (id != PUPPET_ID) return;
		st.nameTag = null;
		st.outlineColor = 0;
		if (st instanceof HumanoidRenderState h) h.isPassenger = sits;
		if (st instanceof EndermanRenderState en) en.isCreepy = creepy;
		if (st instanceof LivingEntityRenderState l) {
			l.deathTime = deathTime;
			if (hidden) {
				l.isInvisible = true;
				l.isInvisibleToPlayer = true;
			}
		}
	}

	// ------------------------------------------------------------------ HUD

	public static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!running || script == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null) return;
		int idx = 0;
		float start = 0;
		for (int i = 0; i < script.size(); i++) {
			if (time < start + script.get(i).dur() || i == script.size() - 1) {
				idx = i;
				break;
			}
			start += script.get(i).dur();
		}
		Seg seg = script.get(idx);
		int w = Math.min(300, g.guiWidth() - 20), x = (g.guiWidth() - w) / 2, y = 6;
		List<String> lines = Ui.wrap(mc.font, seg.text(), Ui.SMALL, w - 16);
		int h = 34 + lines.size() * 10;
		Ui.box(g, x, y, w, h, 4, 0xD00D1015, Ui.PANEL_BORDER);
		int c = GuideBase.kindColor(seg.phaseKind());
		Ui.draw(g, mc.font, Lang.t("Kampfvorschau · ", "Fight preview · ") + seg.name(), Ui.SEMIBOLD, x + 8, y + 6, c);
		String clock = String.format(Locale.ROOT, "%d:%02d / %d:%02d", (int) Math.min(time, total) / 60, (int) Math.min(time, total) % 60, (int) total / 60, (int) total % 60);
		Ui.draw(g, mc.font, clock, Ui.SMALL, x + w - 8 - Ui.width(mc.font, clock, Ui.SMALL), y + 7, Ui.TEXT_MUTED);
		int ly = y + 19;
		for (String l : lines) {
			Ui.draw(g, mc.font, l, Ui.SMALL, x + 8, ly, Ui.TEXT);
			ly += 10;
		}
		// Fortschritt
		int bx = x + 8, bw = w - 16, by = y + h - 11;
		g.fill(bx, by, bx + bw, by + 3, 0xFF1A1F27);
		g.fill(bx, by, bx + (int) (bw * Math.min(1f, time / total)), by + 3, c);
		String hint = shiftTicks > 0 ? Lang.t("Beenden …", "Ending …") : Lang.t("Shift gedrückt halten: beenden", "Hold Shift: stop");
		Ui.drawCentered(g, mc.font, hint, Ui.SMALL, g.guiWidth() / 2, y + h + 4, Ui.TEXT_MUTED, true);
	}

	/** Der Spieler Darsteller: dein Skin, nicht anklickbar, nicht schiebbar. */
	private static final class Actor extends RemotePlayer {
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

	/** Der Boss Darsteller: nicht anklickbar, nicht schiebbar, keine Kollision. */
	private static final class Puppet extends Enderman {
		Puppet(EntityType<Enderman> type, Level level) {
			super(type, level);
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
