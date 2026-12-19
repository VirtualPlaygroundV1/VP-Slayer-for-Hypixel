package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightScripts.Fight;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightScripts.Kind;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightScripts.Mark;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.FightScripts.Seg;
import io.github.virtualplaygroundv1.hypixelslayer.client.guide.Guide;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * PROTOTYP "Kampfvorschau": ein Slayer Kampf als animierte Nachstellung im Menü (Kino). Bosse und Effekte nach den
 * Drehbüchern in {@link FightScripts}. Die Modelle werden nur zum Zeichnen auf dem Client erzeugt (nie in der Welt).
 * Unten Zeitleiste mit Abspielen, Pause, Tempo und Springen; rechts die Texte aus dem Guide; Knopf "In der Welt ansehen".
 */
public class FightPreviewScreen extends GuideBase {
	private static final int PINK = 0xFFFF6FD8, LASER = 0xFFE040FB, BEACON_CYAN = 0xFF6FF3FF, HP_RED = 0xFFFF4D5E,
			BOOM = 0xFFFF8A3D, WEB = 0xFFE8E8E8, EGG = 0xFFB9C46A;
	/** Vorschau Modelle im Menü: eigene negative IDs (die Boss Markierung fragt die ID ab). */
	private static final int GUI_ID = -424_200;

	private float time = 0f, speed = 1f;
	private boolean playing = true, draggingBar = false;
	private long lastNanos = 0L;
	private final Map<String, Entity> models = new HashMap<>();
	private int barX, barY, barW, barH;

	public FightPreviewScreen(Screen parent, String type, int tier) {
		super(parent, type, tier);
		// Kino und Welt nie gleichzeitig
		FightPreviewWorld.stop(false);
	}

	private Fight fight() {
		return FightScripts.find(type, tier);
	}

	@Override
	String title() {
		Guide.Slayer s = slayer();
		return Lang.t("hypixelslayer.fight_preview.fight_preview") + (s != null ? " · " + s.shortName + " T" + tier : "");
	}

	@Override
	void topButtons(GuiGraphicsExtractor g, int rightX, int py, int mx, int my) {
		SlayerPageScreen.drawTopButton(g, font, hotspots, Lang.t("hypixelslayer.fight_preview.fight_timeline"), rightX, py, mx, my,
				() -> minecraft.gui.setScreen(new GuideTimelineScreen(parent, type, tier, -1)));
	}

	@Override
	void onSlayerChanged() {
		time = 0;
		playing = true;
	}

	// ------------------------------------------------------------------ Aufbau

	@Override
	void body(GuiGraphicsExtractor g, int px, int top, int pw, int ph, int mx, int my) {
		advanceClock();
		int x = px + 12, w = pw - 24, y = top + 8;
		slayerChips(g, x, y, w, mx, my);
		y += 22;
		Ui.draw(g, font, Lang.t("hypixelslayer.fight_preview.tier"), Ui.SMALL, x, y + 3, Ui.TEXT_MUTED);
		int tw = tierPills(g, x + 32, y, mx, my);
		Ui.draw(g, font, Lang.t("hypixelslayer.fight_preview.prototype_re_enacted_times_shortened"), Ui.SMALL, x + 32 + tw + 10, y + 3, GOLD);
		y += 22;

		Fight f = fight();
		if (f == null) {
			y = para(g, Lang.t("hypixelslayer.fight_preview.there_is_no_fight_preview"), Ui.REGULAR, x, y + 6, w, Ui.TEXT_MUTED);
			int bx = x;
			for (Fight a : FightScripts.ALL) {
				String l = a.label();
				int bw = Ui.width(font, l, Ui.SMALL) + 16;
				boolean hover = Ui.inside(mx, my, bx, y + 8, bw, 16);
				Ui.box(g, bx, y + 8, bw, 16, 4, hover ? Ui.TILE_ACTIVE_HOVER : Ui.TILE_ACTIVE, Ui.BLUE_BORDER);
				Ui.drawCentered(g, font, l, Ui.SMALL, bx + bw / 2, y + 12, Ui.TEXT, false);
				hotspots.add(new Ui.Hotspot(bx, y + 8, bw, 16, () -> {
					type = a.type();
					tier = a.tier();
					time = 0;
					playing = true;
				}));
				if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
				bx += bw + 6;
			}
			return;
		}

		float total = f.total();
		if (time > total) {
			time = total;
			playing = false;
		}
		int controlsH = 40;
		int sceneH = top + ph - 8 - controlsH - y;
		int sceneW = (w - 10) * 62 / 100;
		int infoX = x + sceneW + 10, infoW = w - sceneW - 10;

		int idx = f.indexAt(time);
		Seg seg = f.segs().get(idx);
		float u = Math.max(0f, Math.min(1f, (time - f.startOf(idx)) / seg.dur()));

		scene(g, f, x, y, sceneW, sceneH, seg, u, time >= total);
		info(g, infoX, y, infoW, sceneH, seg);
		controls(g, f, x, y + sceneH + 8, w, controlsH - 8, idx, mx, my);
	}

	private void advanceClock() {
		long now = System.nanoTime();
		if (lastNanos != 0 && playing && !draggingBar) time += (now - lastNanos) / 1_000_000_000f * speed;
		lastNanos = now;
	}

	// ------------------------------------------------------------------ Szene

	/** Zustand eines Frames: wo stehen Boss und Spieler, welche Pose. */
	private static final class Frame {
		int bossX, bossY, playerX, playerY;
		float playerLift, playerHeadYaw;
		boolean sits, creepy, bossHidden;
		float deathTime;
		String bossName;
		// Sven: vier Alpha Chiefs
		final int[] chiefX = new int[4], chiefY = new int[4];
		final float[] chiefDeath = new float[4];
		int possessed = -1, killTarget = -1, wrong = -1;
		// Inferno: aktiver Dämon (-1 = keiner), Position und Todesanimation
		int demon = -1, demonX, demonY;
		float demonDeath = -1f;
		// Tarantula: Conjoined Brood (Grumm und Dinnerbone stehen auf dem Kopf)
		boolean flipped;
		// Voidgloom: Tank Zombies am Boss
		boolean tanks;
	}

	private void chiefHome(int i, Fight f, int cx, int floorY, int rx, int ry, Frame fr) {
		float[][] off = {{-0.08f, -0.55f}, {0.8f, -0.35f}, {0.62f, 0.45f}, {0.3f, -0.85f}};
		float[] o = off[i];
		if (i == 2) {
			float tp = FightScripts.teleportAt(f);
			if (tp >= 0 && time >= tp) o = new float[] {0.02f, 0.62f};
		}
		fr.chiefX[i] = cx + (int) (o[0] * rx);
		fr.chiefY[i] = floorY + (int) (o[1] * ry);
		fr.chiefDeath[i] = FightScripts.chiefDeath(f, time, i);
	}

	private void drawChiefs(GuiGraphicsExtractor g, Frame fr, int scale, float anim) {
		Integer[] order = {0, 1, 2, 3};
		java.util.Arrays.sort(order, (a, b) -> Integer.compare(fr.chiefY[a], fr.chiefY[b]));
		int s = Math.max(14, (int) (scale * 0.85f));
		for (int i : order) {
			float death = fr.chiefDeath[i];
			drawModel(g, "wolf", GUI_ID - 30 - i, fr.chiefX[i], fr.chiefY[i], s, 180f + (fr.chiefX[i] > fr.playerX ? 55f : -55f), 0f, anim, st -> {
				if (st instanceof net.minecraft.client.renderer.entity.state.WolfRenderState w) {
					w.texture = FightScripts.wolfTexture(FightScripts.CHIEF_TEX[i]);
					w.isAngry = true;
				}
				if (st instanceof LivingEntityRenderState l) l.deathTime = Math.max(0, death);
			});
			int top = fr.chiefY[i] - (int) (s * 1.1f);
			if (death < 0) Ui.drawCentered(g, font, FightScripts.CHIEF_NAME[i], Ui.SMALL, fr.chiefX[i], top - 10, FightScripts.CHIEF_COLOR[i], true);
			if (fr.possessed == i && death < 0) ellipseRing(g, fr.chiefX[i], fr.chiefY[i] - s / 2, s + 4, s / 2 + 6, 0xC0B46CFF);
			if (fr.killTarget == i && death < 0) {
				GearUi.outline(g, fr.chiefX[i] - s, top - 2, s * 2, (int) (s * 1.2f) + 4, GREEN);
				Ui.drawCentered(g, font, "KILL", Ui.SEMIBOLD, fr.chiefX[i], top - 22, GREEN, true);
			}
			if (fr.wrong == i && death < 0) GearUi.outline(g, fr.chiefX[i] - s, top - 2, s * 2, (int) (s * 1.2f) + 4, HP_RED);
		}
	}

	private void scene(GuiGraphicsExtractor g, Fight f, int x, int y, int w, int h, Seg seg, float u, boolean ended) {
		Ui.box(g, x, y, w, h, 4, 0xFF07080C, Ui.PANEL_BORDER);
		g.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
		boolean end = f.type().equals("Voidgloom Seraph");
		for (int i = 0; i < 40; i++) {
			int sx = x + 4 + (int) ((i * 97L) % (w - 8)), sy = y + 4 + (int) ((i * 53L) % (h / 2));
			g.fill(sx, sy, sx + 1, sy + 1, end ? ((i % 3 == 0) ? 0xFF8A7CC0 : 0xFF3A3560) : ((i % 3 == 0) ? 0xFF6E7A8A : 0xFF2A313B));
		}
		int cx = x + w / 2, floorY = y + h - 34;
		int rx = w / 2 - 18, ry = Math.max(14, rx / 4);
		boolean tara = f.type().startsWith("Tarantula"), inferno = f.type().startsWith("Inferno");
		int rim = end ? 0xFF2A2140 : tara ? 0xFF24301E : inferno ? 0xFF3A1A12 : 0xFF2B2620;
		int floor = end ? 0xFF161126 : tara ? 0xFF141A10 : inferno ? 0xFF1E0E0A : 0xFF181512;
		ellipse(g, cx, floorY, rx + 3, ry + 2, rim);
		ellipse(g, cx, floorY, rx, ry, floor);
		float blocks = rx / 9f; // Pixel pro Block in der Breite
		int base = Math.max(18, Math.min(30, h / 6));
		int scale = (int) (base * f.guiScale());

		Frame fr = new Frame();
		fr.bossX = cx + rx / 4;
		fr.bossY = floorY - 4;
		fr.playerX = cx - rx / 2;
		fr.playerY = floorY + 6;
		fr.bossName = f.bossName();
		float anim = time * 20f;

		boolean sven = f.entity().equals("wolf");
		if (sven) for (int i = 0; i < 4; i++) chiefHome(i, f, cx, floorY, rx, ry, fr);
		if (ended) fr.deathTime = 20f;
		else {
			effects(g, f, seg, u, fr, x, y, cx, floorY, rx, ry, blocks, scale);
			attunementOverlay(g, f, fr, scale);
			weaponExtras(g, f, seg, u, fr, cx, y, scale);
		}

		if (sven) drawChiefs(g, fr, scale, anim);
		if (!fr.bossHidden) drawBoss(g, f, fr, scale, anim);
		if (fr.demon >= 0) drawDemon(g, fr, scale, anim);
		if (fr.tanks) {
			int ts = Math.max(14, (int) (base * 0.95f));
			for (int i = 0; i < 2; i++) drawModel(g, "tank_zombie", GUI_ID - 70 - i, fr.bossX + (i == 0 ? -34 : 30), fr.bossY + 10, ts, 180f + (i == 0 ? 60f : -20f), 0f, anim, null);
		}
		drawPlayer(g, fr.playerX, (int) (fr.playerY - fr.playerLift), base, anim, fr.playerHeadYaw);

		float hp = ended ? 0 : seg.hpFrom() + (seg.hpTo() - seg.hpFrom()) * u;
		float max = seg.hpMax() > 0 ? seg.hpMax() : f.maxHp();
		boolean prot = seg.kind() == Kind.SHIELD || seg.kind() == Kind.LASER || seg.kind() == Kind.THERMO || seg.kind() == Kind.EGGS || seg.kind() == Kind.DEMONS;
		hpBar(g, f, fr.bossName, x + 10, y + 8, w - 20, hp, max, prot, seg.hpMax() > 0);
		g.disableScissor();
	}

	private void effects(GuiGraphicsExtractor g, Fight f, Seg seg, float u, Frame fr, int x, int y,
						 int cx, int floorY, int rx, int ry, float blocks, int scale) {
		int top = fr.bossY - 3 * scale;
		switch (seg.kind()) {
			case SPAWN -> {
				for (int i = 0; i < 24; i++) {
					double a = i * Math.PI * 2 / 24 + time;
					float r = (1 - u) * 60 + 6;
					int px = fr.bossX + (int) (Math.cos(a) * r), py = fr.bossY - 40 + (int) (Math.sin(a) * r * 0.6);
					g.fill(px, py, px + 2, py + 2, f.type().equals("Voidgloom Seraph") ? 0xFFB46CFF : f.type().startsWith("Inferno") ? BOOM : 0xFF7A8A99);
				}
				fr.bossHidden = u < 0.55f;
			}
			case SHIELD -> {
				fr.creepy = true;
				int pop = (int) (time * 12) % 6;
				Ui.drawCentered(g, font, "+1", Ui.SMALL, fr.bossX - 10 + pop * 4, top - 6 - pop * 3, PINK, true);
				fr.playerX += (int) (Math.abs(Math.sin(time * 9)) * 6);
				int hitsLeft = Math.max(0, Math.round(seg.hits() * (1 - u)));
				int pulse = (int) (Math.sin(time * 6) * 2);
				ellipseRing(g, fr.bossX, fr.bossY - scale, 26 + pulse, 44 + pulse, 0xA0FF6FD8);
				caption(g, Lang.t("hypixelslayer.fight_preview.hit_shield") + hitsLeft, cx, y, PINK);
			}
			case DAMAGE -> {
				fr.creepy = true;
				damageNumbers(g, fr.bossX, top, false);
				fr.playerX += (int) (Math.abs(Math.sin(time * 7)) * 6);
			}
			case LASER -> laser(g, u, fr, cx, y, rx, ry, top);
			case BEACON -> beacon(g, u, fr, cx, floorY, rx, ry, top);
			case HEADS -> heads(g, u, fr, cx, y, floorY, rx, top);
			case FINISH -> {
				fr.creepy = true;
				if (u < 0.6f) damageNumbers(g, fr.bossX, top, false);
				if (f.deathAura() && u > 0.55f && u < 0.8f) {
					float k = (u - 0.55f) / 0.25f;
					ellipseRing(g, fr.bossX, fr.bossY, (int) (k * rx), (int) (k * ry), 0xC0B46CFF);
					caption(g, Lang.t("hypixelslayer.fight_preview.death_aura"), cx, y, 0xFFB46CFF);
				}
				if (u >= 0.8f) {
					fr.deathTime = Math.min(20f, (u - 0.8f) / 0.12f * 20f);
					caption(g, Lang.t("hypixelslayer.fight_preview.boss_slain"), cx, y, GREEN);
				}
			}
			case TNT, TNT_DOUBLE -> tnt(g, seg, u, fr, cx, y, rx, ry, blocks, top);
			case THERMO -> thermo(g, u, fr, cx, y, rx, ry, blocks, top);
			case BATS -> bats(g, u, fr, cx, y, scale, top);
			case EGGS -> eggs(g, seg, u, fr, cx, y, rx, top, scale);
			case BROOD -> brood(g, u, fr, x, cx, y, top, scale);
			case CHIEF -> chief(g, seg, u, fr, cx, y);
			case RUSH -> rush(g, seg, u, fr, cx, y, top);
			case INVIS -> invis(g, seg, u, fr, cx, y);
			case FINAL -> finalFight(g, u, fr, cx, y, rx, top);
			case ATTUNE -> attune(g, fr, cx, y, top);
			case DEMONS -> demons(g, seg, u, fr, cx, y, rx, ry, top);
			case PILLAR -> pillar(g, u, fr, cx, floorY, y, rx, ry, top);
			case PITS -> pits(g, u, fr, cx, y, top);
		}
	}

	/** Sven Phase 1: Boss fliegt sichtbar in Chief i, Spieler tötet ihn, Boss kommt heraus. */
	private void chief(GuiGraphicsExtractor g, Seg seg, float u, Frame fr, int cx, int y) {
		int i = seg.hits();
		int tx = fr.chiefX[i], ty = fr.chiefY[i];
		int homeX = fr.playerX, homeY = fr.playerY, bossHomeX = fr.bossX, bossHomeY = fr.bossY;
		String name = FightScripts.CHIEF_NAME[i];
		if (u < 0.25f) {
			float k = u / 0.25f;
			fr.bossX = (int) (bossHomeX + (tx - bossHomeX) * k);
			fr.bossY = (int) (bossHomeY + (ty - bossHomeY) * k);
			beam(g, bossHomeX, bossHomeY - 20, Math.atan2(ty - bossHomeY, tx - bossHomeX), (int) (Math.hypot(tx - bossHomeX, ty - bossHomeY) * k), 1f, 0xFFB46CFF);
			caption(g, Lang.t("hypixelslayer.fight_preview.flies_into_the") + name, cx, y, 0xFFB46CFF);
		} else if (u < 0.75f) {
			fr.bossHidden = true;
			fr.possessed = i;
			fr.killTarget = i;
			float k = Math.min(1f, (u - 0.25f) / 0.15f);
			fr.playerX = (int) (homeX + (tx - 26 - homeX) * k);
			fr.playerY = (int) (homeY + (ty + 4 - homeY) * k);
			if (k >= 1f) fr.playerX += (int) (Math.abs(Math.sin(time * 9)) * 5);
			caption(g, Lang.t("hypixelslayer.fight_preview.kill_the_chief") + name, cx, y, GREEN);
		} else {
			if (u < 0.8f) burst(g, tx, ty - 14, (u - 0.75f) / 0.05f * 24, 0xFFB46CFF);
			float back = Math.max(0f, (u - 0.85f) / 0.15f);
			fr.bossX = (int) (tx + (bossHomeX - tx) * back);
			fr.bossY = (int) (ty + (bossHomeY - ty) * back);
			fr.playerX = (int) (tx - 26 + (homeX - (tx - 26)) * back);
			fr.playerY = (int) (ty + 4 + (homeY - (ty + 4)) * back);
			caption(g, Lang.t("hypixelslayer.fight_preview.boss_comes_out"), cx, y, GREEN);
		}
	}

	/** Sven: Schaden am Boss, dazwischen Spectrerush eines getöteten Chiefs. */
	private void rush(GuiGraphicsExtractor g, Seg seg, float u, Frame fr, int cx, int y, int top) {
		damageNumbers(g, fr.bossX, top, false);
		fr.playerX += (int) (Math.abs(Math.sin(time * 7)) * 6);
		if (u > 0.4f && u < 0.72f) {
			int i = seg.hits();
			float k = (u - 0.4f) / 0.32f;
			int sx = fr.chiefX[i], sy = fr.chiefY[i];
			int ex = fr.playerX - 40, ey = fr.playerY + 6;
			fr.chiefX[i] = (int) (sx + (ex - sx) * k);
			fr.chiefY[i] = (int) (sy + (ey - sy) * k);
			fr.chiefDeath[i] = -1f;
			fr.playerY += (int) (Math.sin(Math.min(1f, k * 1.6f) * Math.PI) * 10);
			caption(g, Lang.t("hypixelslayer.fight_preview.spectrerush_dodge_sideways"), cx, y, HP_RED);
		} else {
			caption(g, Lang.t("hypixelslayer.fight_preview.full_damage"), cx, y, GREEN);
		}
	}

	/** Sven ab 66 %: unsichtbar, erst falscher Chief, dann verrät sich der Explosive durch Teleport. */
	private void invis(GuiGraphicsExtractor g, Seg seg, float u, Frame fr, int cx, int y) {
		int target = seg.hits(), wrong = 3;
		int homeX = fr.playerX, homeY = fr.playerY;
		fr.bossHidden = u < 0.8f;
		if (u < 0.22f) {
			caption(g, String.format(Locale.ROOT, Lang.t("hypixelslayer.fight_preview.which_chief_wait_1f_s"), 4f * (1 - u / 0.22f)), cx, y, 0xFFB46CFF);
		} else if (u < 0.4f) {
			float k = Math.min(1f, (u - 0.22f) / 0.08f);
			fr.playerX = (int) (homeX + (fr.chiefX[wrong] - 24 - homeX) * k);
			fr.playerY = (int) (homeY + (fr.chiefY[wrong] + 4 - homeY) * k);
			fr.wrong = wrong;
			caption(g, Lang.t("hypixelslayer.fight_preview.wrong_chief_only_20_damage"), cx, y, HP_RED);
		} else if (u < 0.8f) {
			if (u < 0.48f) burst(g, fr.chiefX[target], fr.chiefY[target] - 12, (u - 0.4f) / 0.08f * 26, 0xFFB46CFF);
			fr.killTarget = target;
			fr.possessed = target;
			float k = Math.min(1f, (u - 0.48f) / 0.1f);
			int fromX = fr.chiefX[wrong] - 24, fromY = fr.chiefY[wrong] + 4;
			fr.playerX = u < 0.48f ? fromX : (int) (fromX + (fr.chiefX[target] - 26 - fromX) * k);
			fr.playerY = u < 0.48f ? fromY : (int) (fromY + (fr.chiefY[target] + 4 - fromY) * k);
			caption(g, Lang.t("hypixelslayer.fight_preview.teleport_it_s_the_explosive"), cx, y, GREEN);
		} else {
			float back = Math.max(0f, (u - 0.88f) / 0.12f);
			int tx = fr.chiefX[target], ty = fr.chiefY[target];
			int bossHomeX = fr.bossX, bossHomeY = fr.bossY;
			fr.bossX = (int) (tx + (bossHomeX - tx) * back);
			fr.bossY = (int) (ty + (bossHomeY - ty) * back);
			fr.playerX = (int) (tx - 26 + (homeX - (tx - 26)) * back);
			fr.playerY = (int) (ty + 4 + (homeY - (ty + 4)) * back);
			caption(g, Lang.t("hypixelslayer.fight_preview.boss_comes_out"), cx, y, GREEN);
		}
	}

	/** Sven ab 33 %: stürzt auf dich zu, läuft weg, Zähne aus dem Boden, dann fällt er. */
	private void finalFight(GuiGraphicsExtractor g, float u, Frame fr, int cx, int y, int rx, int top) {
		int bossHomeX = fr.bossX, homeX = fr.playerX;
		if (u < 0.18f) {
			float k = u / 0.18f;
			fr.bossX = (int) (bossHomeX + (fr.playerX + 24 - bossHomeX) * k);
			caption(g, Lang.t("hypixelslayer.fight_preview.dives_at_you"), cx, y, HP_RED);
		} else if (u < 0.5f) {
			float k = (u - 0.18f) / 0.32f;
			int far = cx + (int) (rx * 0.8f);
			fr.bossX = (int) (fr.playerX + 24 + (far - (fr.playerX + 24)) * Math.min(1f, k * 1.5f));
			fr.playerX = (int) (homeX + (far - 30 - homeX) * k);
			for (int i = 0; i < 4; i++) {
				int fx = fr.playerX - 14 + i * 9 + (int) (Math.sin(time * 5 + i) * 3), fy = fr.playerY + 2;
				g.fill(fx, fy - 8, fx + 2, fy, 0xFFF0F0F0);
				g.fill(fx - 3, fy - 1, fx + 5, fy, 0xFFFF4D5E);
			}
			caption(g, Lang.t("hypixelslayer.fight_preview.fangs_from_the_ground_stay"), cx, y, HP_RED);
		} else {
			int far = cx + (int) (rx * 0.8f);
			fr.bossX = far;
			fr.playerX = far - 30 + (int) (Math.abs(Math.sin(time * 7)) * 5);
			if (u < 0.85f) damageNumbers(g, fr.bossX, top, false);
			if (u >= 0.85f) {
				fr.deathTime = Math.min(20f, (u - 0.85f) / 0.1f * 20f);
				caption(g, Lang.t("hypixelslayer.fight_preview.boss_slain"), cx, y, GREEN);
			} else {
				caption(g, Lang.t("hypixelslayer.fight_preview.full_damage"), cx, y, GREEN);
			}
		}
	}

	private void laser(GuiGraphicsExtractor g, float u, Frame fr, int cx, int y, int rx, int ry, int top) {
		fr.sits = true;
		float sitPart = 0.3f;
		if (u >= sitPart) {
			float lu = (u - sitPart) / (1 - sitPart);
			double base = lu * Math.PI * 2 * 1.5;
			for (int b = 0; b < 4; b++) beam(g, fr.bossX, fr.bossY - 6, base + b * Math.PI / 2, rx + 10, ry / (float) rx, LASER);
			double pa = Math.atan2((fr.playerY - fr.bossY) / (ry / (double) rx), fr.playerX - fr.bossX), diff = 10;
			for (int b = 0; b < 4; b++) {
				double a = base + b * Math.PI / 2;
				diff = Math.min(diff, Math.abs(Math.atan2(Math.sin(a - pa), Math.cos(a - pa))));
			}
			if (diff < 0.55) fr.playerLift = (float) ((0.55 - diff) / 0.55) * 18f;
			caption(g, String.format(Locale.ROOT, "LASER · %.1f s", 6f * (1 - lu)), cx, y, LASER);
		} else {
			caption(g, String.format(Locale.ROOT, Lang.t("hypixelslayer.fight_preview.sitting_1f_s"), 8f * (1 - u / sitPart)), cx, y, LASER);
		}
		Ui.drawCentered(g, font, Lang.t("hypixelslayer.fight_preview.invulnerable"), Ui.SMALL, fr.bossX, top - 16, LASER, true);
	}

	private void beacon(GuiGraphicsExtractor g, float u, Frame fr, int cx, int floorY, int rx, int ry, int top) {
		fr.creepy = true;
		int tx = cx - rx / 3, ty = floorY + ry / 2;
		if (u < 0.28f) {
			item(g, new ItemStack(Items.BEACON), fr.bossX - 8, top - 22, 1f);
			Ui.drawCentered(g, font, Lang.t("hypixelslayer.fight_preview.holding_beacon"), Ui.SMALL, fr.bossX, top - 32, BEACON_CYAN, true);
		} else if (u < 0.42f) {
			float k = (u - 0.28f) / 0.14f;
			int bx = (int) (fr.bossX + (tx - fr.bossX) * k), by = (int) (top - 22 + (ty - (top - 22)) * k - Math.sin(k * Math.PI) * 30);
			item(g, new ItemStack(Items.BEACON), bx - 8, by - 8, 1f);
		} else if (u < 0.82f) {
			g.fill(tx - 1, top - 60, tx + 1, ty - 8, 0x806FF3FF);
			item(g, new ItemStack(Items.BEACON), tx - 8, ty - 14, 1f);
			float k = Math.min(1f, (u - 0.42f) / 0.15f);
			fr.playerX = (int) (fr.playerX + (tx - 14 - fr.playerX) * k);
			fr.playerY = (int) (fr.playerY + (ty + 2 - fr.playerY) * k);
			if (u > 0.57f) {
				int hits = (int) Math.max(0, 5 - (u - 0.57f) / 0.25f * 5);
				Ui.drawCentered(g, font, Lang.t("hypixelslayer.fight_preview.break") + hits, Ui.SMALL, tx, ty - 26, BEACON_CYAN, true);
			}
		} else {
			burst(g, tx, ty - 6, (u - 0.82f) / 0.18f * 22, BEACON_CYAN);
			fr.playerX = tx - 14;
			fr.playerY = ty + 2;
			damageNumbers(g, fr.bossX, top, true);
		}
	}

	private void heads(GuiGraphicsExtractor g, float u, Frame fr, int cx, int y, int floorY, int rx, int top) {
		fr.creepy = true;
		damageNumbers(g, fr.bossX, top, true);
		int left = 0;
		for (int i = 0; i < 3; i++) {
			float gone = 0.25f + i * 0.22f;
			if (u > gone) continue;
			left++;
			double a = i * 2.1 + time * 0.8;
			int hx = cx - rx / 3 + (int) (Math.cos(a) * 34), hy = floorY - 70 + (int) (Math.sin(a * 1.3) * 10);
			item(g, FightPreviewWorld.nukekubiHead(), hx - 8, hy - 8, 1f);
			if (u > gone - 0.08f) GearUi.outline(g, hx - 10, hy - 10, 20, 20, 0xFFFFD000);
		}
		fr.playerHeadYaw = (float) Math.sin(time * 2) * 30f;
		caption(g, Lang.t("hypixelslayer.fight_preview.heads") + left, cx, y, 0xFFFFD000);
	}

	/** Revenant: der Spieler läuft rückwärts im Kreis um den Boss, TNT landet dort, wo er gerade war. */
	private void tnt(GuiGraphicsExtractor g, Seg seg, float u, Frame fr, int cx, int y, int rx, int ry, float blocks, int top) {
		fr.creepy = true;
		boolean dbl = seg.kind() == Kind.TNT_DOUBLE;
		float every = dbl ? 0.5f : 1f, flight = 0.8f;
		boolean mistake = !dbl && seg.hpFrom() >= 9.9f && u > 0.72f && u < 0.88f;
		float stopAt = time - (u - 0.72f) * seg.dur();
		float orbit = mistake ? stopAt : time;
		int r = (int) (3.2f * blocks);
		double ang = Math.PI * 0.8 + orbit * 0.9;
		fr.playerX = fr.bossX + (int) (Math.cos(ang) * r);
		fr.playerY = fr.bossY + 8 + (int) (Math.sin(ang) * r * ry / (float) rx);
		damageNumbers(g, fr.bossX, top, dbl);
		for (int k = 0; k < 3; k++) {
			float drop = (float) Math.floor(time / every) * every - k * every;
			float age = time - drop;
			if (age < 0 || age > flight + 0.35f) continue;
			double a0 = Math.PI * 0.8 + (mistake ? stopAt : drop) * 0.9;
			int tx = fr.bossX + (int) (Math.cos(a0) * r), ty = fr.bossY + 8 + (int) (Math.sin(a0) * r * ry / (float) rx);
			int rad = (int) (1.4f * blocks);
			ellipseRing(g, tx, ty, rad, Math.max(3, rad * ry / rx), 0xC0FF4D5E);
			if (age < flight) {
				float q = age / flight;
				int ix = (int) (fr.bossX + (tx - fr.bossX) * q), iy = (int) (top + (ty - top) * q - Math.sin(q * Math.PI) * 25);
				item(g, new ItemStack(Items.TNT), ix - 6, iy - 6, 0.75f);
			} else {
				burst(g, tx, ty - 4, (age - flight) / 0.35f * 18, BOOM);
			}
		}
		if (mistake) {
			Ui.drawCentered(g, font, Lang.t("hypixelslayer.fight_preview.mistake_stood_still"), Ui.SMALL, fr.playerX, fr.playerY - 62, HP_RED, true);
			if (u > 0.8f) Ui.drawCentered(g, font, Lang.t("hypixelslayer.fight_preview.500_000_healed"), Ui.SEMIBOLD, fr.bossX, top - 16, GREEN, true);
		}
		caption(g, dbl ? Lang.t("hypixelslayer.fight_preview.double_tnt") : Lang.t("hypixelslayer.fight_preview.walk_backwards"), cx, y, dbl ? HP_RED : BOOM);
	}

	/** Revenant Thermonuclear: Bedrock breitet sich aus, Spieler läuft raus, Blitz, Spieler kommt zurück. */
	private void thermo(GuiGraphicsExtractor g, float u, Frame fr, int cx, int y, int rx, int ry, float blocks, int top) {
		float grow = Math.min(1f, u / 0.6f);
		int r7 = (int) (7 * blocks), r7y = Math.max(3, r7 * ry / rx);
		ellipse(g, fr.bossX, fr.bossY + 8, (int) (r7 * grow), (int) (r7y * grow), 0xFF2E2E33);
		ellipseRing(g, fr.bossX, fr.bossY + 8, r7, r7y, 0x90FF4D5E);
		int outX = Math.max(fr.bossX - (int) (8.5f * blocks), cx - rx + 8);
		int homeX = fr.playerX;
		if (u < 0.35f) fr.playerX = (int) (homeX + (outX - homeX) * Math.min(1f, u / 0.25f));
		else if (u < 0.85f) fr.playerX = outX;
		else fr.playerX = (int) (outX + (homeX - outX) * ((u - 0.85f) / 0.15f));
		if (u < 0.75f) {
			caption(g, String.format(Locale.ROOT, "BOOM! · %.1f s", 5f * (1 - u / 0.75f)), cx, y, BOOM);
			Ui.drawCentered(g, font, "Boom!", Ui.SEMIBOLD, fr.bossX, top - 14, BOOM, true);
		} else if (u < 0.85f) {
			for (int i = 0; i < 6; i++) {
				double a = i * 1.05 + time;
				int lx = fr.bossX + (int) (Math.cos(a) * r7 * 0.7), ly = fr.bossY + 8 + (int) (Math.sin(a) * r7y * 0.7);
				g.fill(lx, y + 20, lx + 2, ly, 0xFFFFF59D);
			}
			ellipseRing(g, fr.bossX, fr.bossY + 8, r7, r7y, 0xFFFFF59D);
			caption(g, Lang.t("hypixelslayer.fight_preview.lightning"), cx, y, 0xFFFFF59D);
		} else {
			caption(g, Lang.t("hypixelslayer.fight_preview.back_to_the_boss"), cx, y, GREEN);
		}
		Ui.drawCentered(g, font, Lang.t("hypixelslayer.fight_preview.7_blocks"), Ui.SMALL, fr.bossX - r7 + 22, fr.bossY + 8 + r7y - 2, HP_RED, true);
	}

	/** Tarantula: Fledermäuse um den Spieler, einmal Backstab. */
	private void bats(GuiGraphicsExtractor g, float u, Frame fr, int cx, int y, int scale, int top) {
		damageNumbers(g, fr.bossX, top, false);
		fr.playerX += (int) (Math.abs(Math.sin(time * 7)) * 6);
		boolean backstab = u > 0.55f && u < 0.72f;
		if (backstab) {
			fr.bossX = fr.playerX - 34;
			caption(g, "BACKSTAB", cx, y, HP_RED);
			Ui.drawCentered(g, font, Lang.t("hypixelslayer.fight_preview.leaps_behind_you"), Ui.SMALL, fr.bossX, top - 6, HP_RED, true);
		} else {
			caption(g, Lang.t("hypixelslayer.fight_preview.clear_the_bats"), cx, y, 0xFFC9A0FF);
		}
		int alive = u < 0.4f ? 3 : u < 0.5f ? 2 : u < 0.9f ? 1 : 0;
		for (int i = 0; i < alive; i++) {
			double a = time * 2.2 + i * 2.1;
			int bx = fr.playerX + (int) (Math.cos(a) * 26), by = fr.playerY - 50 + (int) (Math.sin(a * 1.7) * 10);
			drawModel(g, "bat", GUI_ID - 10 - i, bx, by, Math.max(10, scale / 2), 180f + (float) Math.toDegrees(a), 0f, time * 20f, null);
		}
	}

	/** Tarantula Eiersäcke: Boss springt zurück, Netz, 4 Säcke, Spieler schießt drei Pfeile pro Sack. */
	private void eggs(GuiGraphicsExtractor g, Seg seg, float u, Frame fr, int cx, int y, int rx, int top, int scale) {
		fr.bossX += (int) (Math.min(1f, u / 0.12f) * rx / 5f);
		int webTop = top - 4;
		for (int i = 0; i < 7; i++) {
			double a = Math.PI + i * Math.PI / 6;
			beam(g, fr.bossX, fr.bossY - scale, a, 40, 1f, (WEB & 0x00FFFFFF) | 0xA0000000);
		}
		int sacs = seg.hits();
		float per = 0.8f / sacs;
		int done = 0;
		for (int i = 0; i < sacs; i++) {
			int sx = fr.bossX - 36 + i * 24, sy = webTop - 26 - (i % 2) * 6;
			float startShot = 0.15f + i * per;
			if (u > startShot + per) {
				done++;
				continue;
			}
			item(g, FightScripts.eggSac(), sx - 10, sy - 10, 1.25f);
			if (u > startShot) {
				int shots = 3 - (int) ((u - startShot) / per * 3);
				int ax = fr.playerX + 6, ay = fr.playerY - 30;
				double ang = Math.atan2(sy - ay, sx - ax);
				int len = (int) Math.hypot(sx - ax, sy - ay);
				float k = ((u - startShot) / per * 3) % 1f;
				beam(g, ax, ay, ang, (int) (len * k), 1f, 0xFFDDDDDD);
				Ui.drawCentered(g, font, String.valueOf(Math.max(1, shots)), Ui.SMALL, sx, sy - 16, EGG, true);
				GearUi.outline(g, sx - 10, sy - 10, 20, 20, 0xFFFFD000);
			}
		}
		caption(g, Lang.t("hypixelslayer.fight_preview.egg_sacs") + (sacs - done) + Lang.t("hypixelslayer.fight_preview.no_teleport"), cx, y, EGG);
	}

	/** Tarantula: Broodmother kommt dazu, beide verschmelzen zur Conjoined Brood, dann der zweite Kampf. */
	private void brood(GuiGraphicsExtractor g, float u, Frame fr, int x, int cx, int y, int top, int scale) {
		if (u < 0.3f) {
			float k = u / 0.3f;
			int mx = (int) (x + 10 + (fr.bossX - 20 - (x + 10)) * k);
			drawModel(g, "cave_spider", GUI_ID - 20, mx, fr.bossY, scale, 180f + 70f, 0f, time * 20f, null);
			caption(g, Lang.t("hypixelslayer.fight_preview.broodmother_comes"), cx, y, HP_RED);
			fr.bossName = "Tarantula Broodfather V";
		} else if (u < 0.38f) {
			burst(g, fr.bossX, fr.bossY - 10, (u - 0.3f) / 0.08f * 40, HP_RED);
			fr.bossName = "Conjoined Brood";
			fr.flipped = true;
		} else {
			fr.bossName = "Conjoined Brood";
			fr.flipped = true;
			if (u < 0.9f) damageNumbers(g, fr.bossX, top, false);
			fr.playerX += (int) (Math.abs(Math.sin(time * 7)) * 6);
			caption(g, Lang.t("hypixelslayer.fight_preview.conjoined_brood_double_stats"), cx, y, HP_RED);
			if (u >= 0.9f) {
				fr.deathTime = Math.min(20f, (u - 0.9f) / 0.08f * 20f);
				caption(g, Lang.t("hypixelslayer.fight_preview.boss_slain"), cx, y + 12, GREEN);
			}
		}
	}

	/** Inferno: Attunement wechselt alle 8 Treffer (Ashen, Spirit, Auric, Crystal), der Spieler wechselt den Dolchmodus. */
	private void attune(GuiGraphicsExtractor g, Frame fr, int cx, int y, int top) {
		damageNumbers(g, fr.bossX, top, false);
		fr.playerX += (int) (Math.abs(Math.sin(time * 9)) * 6);
		caption(g, Lang.t("hypixelslayer.fight_preview.follow_the_dagger_mode"), cx, y, BOOM);
		// Immolate: jede Sekunde True Damage
		if (time % 1f < 0.3f) Ui.drawCentered(g, font, "Immolate", Ui.SMALL, fr.playerX + 16, fr.playerY - 52, HP_RED, true);
	}

	/** Inferno: Attunement Ring und "ASHEN · 5 Hits" über dem Boss, läuft den ganzen Kampf über weiter (nach Crystal wieder Ashen). */
	private void attunementOverlay(GuiGraphicsExtractor g, Fight f, Frame fr, int scale) {
		int[] att = FightScripts.bossAttunement(f, time);
		if (att == null || fr.bossHidden) return;
		int col = FightScripts.ATT_COLOR[att[0]];
		int pulse = (int) (Math.sin(time * 6) * 2);
		ellipseRing(g, fr.bossX, fr.bossY - scale, 24 + pulse, 40 + pulse, (col & 0x00FFFFFF) | 0xB0000000);
		Ui.drawCentered(g, font, FightScripts.ATT[att[0]] + " · " + att[1] + (att[1] == 1 ? " Hit" : " Hits"), Ui.SEMIBOLD,
				fr.bossX, fr.bossY - 3 * scale - 18, col, true);
		if (att[1] == 8 && time > 3f) Ui.drawCentered(g, font, Lang.t("hypixelslayer.fight_preview.switch_mode"), Ui.SMALL, fr.playerX, fr.playerY - 66, col, true);
	}

	/** Inferno: der Boss teilt sich, erst Quazii mit drehendem Strahl, dann Typhoeus mit Feuerspur, dann kommt der Boss zurück. */
	private void demons(GuiGraphicsExtractor g, Seg seg, float u, Frame fr, int cx, int y, int rx, int ry, int top) {
		boolean last = seg.hits() == 1;
		fr.bossHidden = u < 0.9f;
		if (u < 0.12f) {
			burst(g, fr.bossX, fr.bossY - 20, u / 0.12f * 40, BOOM);
			caption(g, last ? Lang.t("hypixelslayer.fight_preview.last_split_sorrow_chestplate_ragnarok")
					: Lang.t("hypixelslayer.fight_preview.splits_use_ragnarok"), cx, y, BOOM);
			return;
		}
		int slot = FightScripts.demonSlot(u), d = slot < 0 ? -1 : FightScripts.demonOf(seg, slot);
		if (d < 0) {
			burst(g, fr.bossX, fr.bossY - 20, (u - 0.9f) / 0.1f * 30, BOOM);
			caption(g, Lang.t("hypixelslayer.fight_preview.boss_comes_back"), cx, y, GREEN);
			return;
		}
		fr.demon = d;
		fr.demonDeath = FightScripts.demonDeath(u, slot);
		fr.demonX = fr.bossX;
		fr.demonY = fr.bossY;
		boolean alive = fr.demonDeath < 0;
		if (d == 0) {
			if (alive) {
				double base = time * 2.4;
				for (int b = 0; b < 2; b++) beam(g, fr.demonX, fr.demonY - 14, base + b * Math.PI, rx, ry / (float) rx, BOOM);
				double pa = Math.atan2((fr.playerY - fr.demonY) / (ry / (double) rx), fr.playerX - fr.demonX), diff = 10;
				for (int b = 0; b < 2; b++) {
					double a = base + b * Math.PI;
					diff = Math.min(diff, Math.abs(Math.atan2(Math.sin(a - pa), Math.cos(a - pa))));
				}
				if (diff < 0.5) fr.playerLift = (float) ((0.5 - diff) / 0.5) * 18f;
			}
			caption(g, Lang.t("hypixelslayer.fight_preview.quazii_dodge_the_beam_it"), cx, y, BOOM);
		} else {
			float local = (u - FightScripts.slotStart(slot)) / 0.4f;
			fr.demonX = fr.bossX - (int) (Math.sin(local * Math.PI * 2) * rx * 0.45);
			for (int k = 1; k <= 12; k++) {
				float lt = Math.max(0f, local - k * 0.025f);
				int tx = fr.bossX - (int) (Math.sin(lt * Math.PI * 2) * rx * 0.45);
				int flick = (int) (Math.sin(time * 18 + k) * 2);
				g.fill(tx - 3, fr.demonY - 2 + flick, tx + 3, fr.demonY + 3, k % 2 == 0 ? BOOM : 0xFFFFD166);
			}
			caption(g, Lang.t("hypixelslayer.fight_preview.typhoeus_don_t_walk_through"), cx, y, BOOM);
		}
		if (alive) {
			damageNumbers(g, fr.demonX, top, false);
			fr.playerX += (int) (Math.abs(Math.sin(time * 9)) * 6);
			int att = FightScripts.DEMON_ATT[d];
			Ui.drawCentered(g, font, FightScripts.DEMON_NAME[d] + " · " + FightScripts.ATT[att] + " · " + FightScripts.demonHits(u, slot) + (FightScripts.demonHits(u, slot) == 1 ? " Hit" : " Hits"), Ui.SMALL, fr.demonX, top - 6, FightScripts.ATT_COLOR[att], true);
		}
	}

	/** Inferno: Feuersäule mit Countdown, der Spieler läuft hin und zerschlägt sie mit 8 Treffern. */
	private void pillar(GuiGraphicsExtractor g, float u, Frame fr, int cx, int floorY, int y, int rx, int ry, int top) {
		int tx = cx - rx / 3, ty = floorY + ry / 2;
		int homeX = fr.playerX, homeY = fr.playerY;
		if (u < 0.15f) {
			float k = u / 0.15f;
			int bx = (int) (fr.bossX + (tx - fr.bossX) * k), by = (int) (top + (ty - top) * k - Math.sin(k * Math.PI) * 30);
			burst(g, bx, by, 4, BOOM);
			damageNumbers(g, fr.bossX, top, false);
			caption(g, Lang.t("hypixelslayer.fight_preview.throws_fire_pillar"), cx, y, BOOM);
			return;
		}
		if (u < 0.72f) {
			// Feuersäule wie im Spiel: 4 Blöcke Terrakotta (unten braun, rot, orange, oben gelb) mit Flammen
			int bs = 18, hgt = 4 * bs;
			for (int i = 0; i < 4; i++) item(g, new ItemStack(FightScripts.PILLAR_BLOCKS[i]), tx - bs / 2, ty - (i + 1) * bs, bs / 16f);
			for (int k = 0; k < 6; k++) {
				int fx = tx + (k % 2 == 0 ? -bs / 2 - 2 : bs / 2), fh = 6 + (int) (Math.abs(Math.sin(time * 14 + k)) * 8);
				int fy = ty - (k / 2) * 14 - 2;
				g.fill(fx, fy - fh, fx + 2, fy, k % 3 == 0 ? 0xFFFFD166 : BOOM);
			}
			int secs = (int) Math.ceil(7 * (1 - (u - 0.15f) / 0.85f));
			float k = Math.min(1f, (u - 0.15f) / 0.12f);
			fr.playerX = (int) (homeX + (tx - 18 - homeX) * k);
			fr.playerY = (int) (homeY + (ty + 2 - homeY) * k);
			int hits = 8;
			if (u > 0.27f) {
				hits = Math.max(1, 8 - (int) ((u - 0.27f) / 0.45f * 8));
				fr.playerX += (int) (Math.abs(Math.sin(time * 9)) * 4);
			}
			Ui.drawCentered(g, font, secs + " s · " + hits + (hits == 1 ? " Hit" : " Hits"), Ui.SMALL, tx, ty - hgt - 14, BOOM, true);
			caption(g, Lang.t("hypixelslayer.fight_preview.fire_pillar_break_it"), cx, y, BOOM);
		} else {
			if (u < 0.8f) burst(g, tx, ty - 20, (u - 0.72f) / 0.08f * 26, BOOM);
			float back = Math.min(1f, (u - 0.72f) / 0.1f);
			fr.playerX = (int) (tx - 18 + (homeX - (tx - 18)) * back);
			fr.playerY = (int) (ty + 2 + (homeY - (ty + 2)) * back);
			damageNumbers(g, fr.bossX, top, false);
			caption(g, Lang.t("hypixelslayer.fight_preview.pillar_gone_full_damage"), cx, y, GREEN);
		}
	}

	/** Inferno ab ⅓: Feuergruben rund um den Spieler, der auf einem Cheese Spot steht, Hyperion alle 5 s. */
	private void pits(GuiGraphicsExtractor g, float u, Frame fr, int cx, int y, int top) {
		int sx = fr.playerX, sy = fr.playerY;
		g.fill(sx - 10, sy - 6, sx + 10, sy + 2, 0xFF5A4636);
		g.fill(sx - 10, sy - 6, sx + 10, sy - 5, 0xFF8A7360);
		fr.playerLift = 6;
		if (u >= 0.85f) {
			fr.deathTime = Math.min(20f, (u - 0.85f) / 0.1f * 20f);
			caption(g, Lang.t("hypixelslayer.fight_preview.boss_slain"), cx, y, GREEN);
			return;
		}
		damageNumbers(g, fr.bossX, top, false);
		float cycle = 2.5f;
		for (int i = 0; i < 3; i++) {
			float t = time + i * 0.8f;
			int round = (int) Math.floor(t / cycle);
			float ph = t - round * cycle;
			double a = i * 2.1 + round * 1.3;
			int px = sx + (int) (Math.cos(a) * 36), py = sy + 8 + (int) (Math.sin(a) * 9);
			if (ph < 1.5f) ellipseRing(g, px, py, 12, 4, 0xC0FF4D5E);
			else {
				ellipse(g, px, py, 12, 4, BOOM);
				int flick = (int) (Math.sin(time * 20 + i) * 2);
				g.fill(px - 2, py - 10 + flick, px + 2, py, 0xFFFFD166);
			}
		}
		if (time % 5f < 0.7f) {
			ellipseRing(g, sx, sy - 30, 18, 32, 0xC0FFD166);
			Ui.drawCentered(g, font, "Wither Impact", Ui.SMALL, sx, sy - 72, 0xFFFFD166, true);
		}
		caption(g, Lang.t("hypixelslayer.fight_preview.fire_pits_stay_on_the"), cx, y, BOOM);
	}

	private void drawDemon(GuiGraphicsExtractor g, Frame fr, int scale, float anim) {
		drawModel(g, FightScripts.DEMON_MOB[fr.demon], GUI_ID - 40 - fr.demon, fr.demonX, fr.demonY, Math.max(14, (int) (scale * 0.85f)),
				180f + 35f, -10f, anim, st -> {
					if (st instanceof LivingEntityRenderState l) l.deathTime = Math.max(0, fr.demonDeath);
				});
	}

	private void caption(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
		Ui.drawCentered(g, font, s, Ui.SEMIBOLD, cx, y + 26, color, true);
	}

	private void hpBar(GuiGraphicsExtractor g, Fight f, String name, int x, int y, int w, float hp, float max, boolean prot, boolean second) {
		Ui.draw(g, font, name, Ui.SMALL, x, y, kindColor("immune"));
		String v = hp <= 0 ? "0" : hp >= 10 ? String.format(Locale.ROOT, "%.0fM", hp) : String.format(Locale.ROOT, "%.1fM", hp);
		Ui.draw(g, font, v, Ui.SMALL, x + w - Ui.width(font, v, Ui.SMALL), y, prot ? PINK : HP_RED);
		int by = y + 10;
		g.fill(x, by, x + w, by + 4, 0xFF2A0F16);
		g.fill(x, by, x + (int) (w * Math.max(0, Math.min(hp, max)) / max), by + 4, prot ? PINK : HP_RED);
		if (!second) {
			for (Mark m : f.marks()) {
				int mx = x + (int) (w * m.hp() / max);
				g.fill(mx, by - 1, mx + 1, by + 5, m.color());
			}
		}
	}

	private void damageNumbers(GuiGraphicsExtractor g, int x, int y, boolean slow) {
		int n = (int) (time * (slow ? 3 : 5));
		for (int i = 0; i < 3; i++) {
			int k = n - i;
			float age = (time * (slow ? 3 : 5)) - k;
			int dx = Math.floorMod(k * 37, 30) - 15;
			String v = String.format(Locale.ROOT, "%d,%03d,%03d", 1 + Math.floorMod(k, 3), Math.floorMod(k * 137, 1000), Math.floorMod(k * 71, 1000));
			Ui.drawCentered(g, font, v, Ui.SMALL, x + dx, y - (int) (age * 14) - i * 2, 0xFFFFD166, true);
		}
	}

	private void burst(GuiGraphicsExtractor g, int x, int y, float r, int color) {
		for (int i = 0; i < 10; i++) {
			double a = i * Math.PI / 5;
			int px = x + (int) (Math.cos(a) * r), py = y + (int) (Math.sin(a) * r * 0.6);
			g.fill(px, py, px + 2, py + 2, color);
		}
	}

	private void beam(GuiGraphicsExtractor g, int x, int y, double angle, int len, float flatten, int color) {
		if (len <= 0) return;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(1f, flatten);
		g.pose().rotate((float) angle);
		g.fill(0, -3, len, 3, (color & 0x00FFFFFF) | 0x50000000);
		g.fill(0, -1, len, 1, color);
		g.pose().popMatrix();
	}

	private void ellipse(GuiGraphicsExtractor g, int cx, int cy, int rx, int ry, int color) {
		if (rx < 1 || ry < 1) return;
		for (int dy = -ry; dy <= ry; dy++) {
			double f = 1 - (dy * dy) / (double) (ry * ry);
			int hw = (int) (rx * Math.sqrt(Math.max(0, f)));
			g.fill(cx - hw, cy + dy, cx + hw, cy + dy + 1, color);
		}
	}

	private void ellipseRing(GuiGraphicsExtractor g, int cx, int cy, int rx, int ry, int color) {
		if (rx < 2 || ry < 2) return;
		for (int i = 0; i < 64; i++) {
			double a = i * Math.PI * 2 / 64;
			int px = cx + (int) (Math.cos(a) * rx), py = cy + (int) (Math.sin(a) * ry);
			g.fill(px, py, px + 2, py + 2, color);
		}
	}

	private void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float s) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(s, s);
		g.item(stack, 0, 0);
		g.pose().popMatrix();
	}

	// ------------------------------------------------------------------ Modelle

	private Entity model(String id, int entityId) {
		return models.computeIfAbsent(id + entityId, k -> FightScripts.create(id, minecraft.level, entityId));
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static EntityRenderState state(Entity e) {
		EntityRenderer r = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
		EntityRenderState st = (EntityRenderState) r.createRenderState(e, 1f);
		st.shadowPieces.clear();
		st.outlineColor = 0;
		st.lightCoords = 0xF000F0;
		st.nameTag = null;
		return st;
	}

	private void drawBoss(GuiGraphicsExtractor g, Fight f, Frame fr, int scale, float anim) {
		// Tarantula wie bei Hypixel: Höhlenspinne unten, große Spinne reitet oben; als Conjoined Brood beide verkehrt herum
		if (f.type().startsWith("Tarantula")) {
			drawModel(g, "spider", GUI_ID - 50, fr.bossX, fr.bossY - (int) (scale * 0.5f), scale, 180f + 35f, -10f, anim, st -> {
				if (st instanceof LivingEntityRenderState l) {
					l.deathTime = fr.deathTime;
					l.isUpsideDown = fr.flipped;
				}
			});
		}
		drawModel(g, f.entity(), GUI_ID, fr.bossX, fr.bossY, scale, 180f + 35f, -10f, anim, st -> {
			if (st instanceof LivingEntityRenderState l) {
				l.deathTime = fr.deathTime;
				l.isUpsideDown = fr.flipped;
			}
			if (st instanceof HumanoidRenderState hs) hs.isPassenger = fr.sits;
			if (st instanceof EndermanRenderState es) es.isCreepy = fr.creepy;
			if (st instanceof net.minecraft.client.renderer.entity.state.WolfRenderState w) {
				w.texture = FightScripts.wolfTexture(FightScripts.BOSS_WOLF_TEX);
				w.isAngry = true;
			}
		});
	}

	private void drawModel(GuiGraphicsExtractor g, String id, int entityId, int footX, int footY, int scale, float bodyRot, float headYaw,
						   float anim, java.util.function.Consumer<EntityRenderState> tweak) {
		Entity e = model(id, entityId);
		if (e == null) return;
		EntityRenderState st = state(e);
		if (st instanceof LivingEntityRenderState l) {
			l.bodyRot = bodyRot;
			l.yRot = headYaw;
			l.xRot = 0f;
			l.ageInTicks = anim;
			l.deathTime = 0f;
			fixScale(l);
		}
		if (tweak != null) tweak.accept(st);
		drawEntity(g, st, footX, footY, scale);
	}

	/** Spieler Darsteller im Film (dein Skin und deine Rüstung) und die Waffe, die er gerade hält. */
	private FightPreviewWorld.Actor cinemaActor;
	private FightWeapons.Weapon cinemaWeapon, cinemaApplied;

	/** Waffe je Phase, Overflux Orb, Heilen, Voidgloom Tank Zombies und Pfeile, Dolch mit Modus. */
	private void weaponExtras(GuiGraphicsExtractor g, Fight f, Seg seg, float u, Frame fr, int cx, int y, int scale) {
		cinemaWeapon = FightWeapons.at(f, seg, u, time);
		int idx = f.indexAt(time);
		int ox = fr.playerX - 34, oy = fr.playerY - 74;
		if (idx > 0) {
			int bob = (int) (Math.sin(time * 2) * 2);
			ellipseRing(g, ox, fr.playerY + 4, 16, 5, 0x80FFD166);
			item(g, FightWeapons.stack(FightWeapons.Weapon.ORB), ox - 8, oy + bob, 1f);
		} else if (u > 0.5f) {
			Ui.drawCentered(g, font, Lang.t("hypixelslayer.fight_preview.place_overflux_power_orb"), Ui.SMALL, fr.playerX, fr.playerY - 66, 0xFFFFD166, true);
		}
		if (FightWeapons.healing(f, seg, u)) {
			Ui.drawCentered(g, font, Lang.t("hypixelslayer.fight_preview.florid_zombie_sword_heal"), Ui.SMALL, fr.playerX, fr.playerY - 66, GREEN, true);
			for (int i = 0; i < 6; i++) {
				int px = fr.playerX - 12 + i * 5, py = fr.playerY - 10 - (int) ((time * 30 + i * 9) % 40);
				g.fill(px, py, px + 2, py + 2, GREEN);
			}
		}
		if (seg.kind() == Kind.SHIELD && f.type().startsWith("Voidgloom")) {
			float tu = FightWeapons.tankUntil();
			fr.tanks = u > tu * 0.5f;
			if (u < tu) {
				Ui.drawCentered(g, font, Lang.t("hypixelslayer.fight_preview.reaper_scythe_summon_tank_zombies"), Ui.SMALL, fr.playerX, fr.playerY - 66, 0xFF7CFC9A, true);
			} else {
				int ex = fr.playerX + 6, ey = fr.playerY - 34, tx = fr.bossX, ty = fr.bossY - scale * 2;
				for (int k = 0; k < 3; k++) {
					float q = (time * 3 + k / 3f) % 1f;
					int ax = (int) (ex + (tx - ex) * q), ay = (int) (ey + (ty + (k - 1) * 6 - ey) * q);
					beam(g, ax, ay, Math.atan2(ty - ey, tx - ex), 10, 1f, 0xFFE8E8E8);
				}
				Ui.drawCentered(g, font, "Terminator", Ui.SMALL, fr.playerX, fr.playerY - 66, 0xFFFFD166, true);
			}
		}
		if (cinemaWeapon == FightWeapons.Weapon.PYROCHAOS || cinemaWeapon == FightWeapons.Weapon.DEATHRIPPER) {
			int mode = -1;
			int ds = seg.kind() == Kind.DEMONS ? FightScripts.demonSlot(u) : -1;
			if (ds >= 0) mode = FightScripts.DEMON_ATT[FightScripts.demonOf(seg, ds)];
			else {
				int[] ba = FightScripts.bossAttunement(f, time);
				if (ba != null) mode = ba[0];
			}
			if (mode >= 0) {
				String dn = cinemaWeapon == FightWeapons.Weapon.PYROCHAOS ? "Pyrochaos" : "Deathripper";
				Ui.drawCentered(g, font, dn + " · " + FightScripts.ATT[mode], Ui.SMALL, fr.playerX, fr.playerY - 78, FightScripts.ATT_COLOR[mode], true);
			}
		}
	}

	private void drawPlayer(GuiGraphicsExtractor g, int footX, int footY, int scale, float anim, float headYaw) {
		if (minecraft.player == null || minecraft.level == null) return;
		if (cinemaActor == null || cinemaActor.level() != minecraft.level) {
			cinemaActor = FightPreviewWorld.newActor(minecraft.level, GUI_ID - 60);
			cinemaApplied = null;
		}
		if (cinemaWeapon != null && cinemaWeapon != cinemaApplied) {
			cinemaActor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, FightWeapons.stack(cinemaWeapon));
			cinemaApplied = cinemaWeapon;
		}
		EntityRenderState st = state(cinemaActor);
		if (st instanceof LivingEntityRenderState l) {
			l.bodyRot = 180f - 40f;
			l.yRot = headYaw;
			l.xRot = 0f;
			l.ageInTicks = anim;
			l.deathTime = 0f;
			fixScale(l);
		}
		drawEntity(g, st, footX, footY, scale);
	}

	private static void fixScale(LivingEntityRenderState l) {
		if (l.scale > 0) {
			l.boundingBoxWidth /= l.scale;
			l.boundingBoxHeight /= l.scale;
			l.scale = 1f;
		}
	}

	/** Zeichnet ein Modell so, dass seine Füße bei (footX, footY) stehen. */
	private static void drawEntity(GuiGraphicsExtractor g, EntityRenderState st, int footX, int footY, int scale) {
		float h = st.boundingBoxHeight;
		int hw = (int) (scale * Math.max(1.6f, st.boundingBoxWidth)), hh = (int) (scale * h);
		// Rand oben und unten gleich groß (die Mitte bleibt, also auch die Füße): sonst schneidet der Rahmen Köpfe, Helme und Waffen ab
		int pad = (int) (scale * 0.9f) + 8;
		int x0 = footX - hw - pad / 2, x1 = footX + hw + pad / 2, y0 = footY - hh - 4 - pad, y1 = footY + 4 + pad;
		Quaternionf rot = new Quaternionf().rotateZ((float) Math.PI);
		Quaternionf cam = new Quaternionf().rotateX(-8f * (float) Math.PI / 180f);
		rot.mul(cam);
		g.entity(st, scale, new Vector3f(0f, h / 2f, 0f), rot, cam, x0, y0, x1, y1);
	}

	// ------------------------------------------------------------------ Text rechts

	private void info(GuiGraphicsExtractor g, int x, int y, int w, int h, Seg seg) {
		int c = kindColor(seg.phaseKind());
		Ui.box(g, x, y, w, h, 4, (c & 0x00FFFFFF) | 0x14000000, (c & 0x00FFFFFF) | 0x70000000);
		int cy = y + 7;
		Ui.draw(g, font, seg.name(), Ui.SEMIBOLD, x + 8, cy, c);
		cy += 13;
		Ui.draw(g, font, kindLabel(seg.phaseKind()), Ui.SMALL, x + 8, cy, Ui.TEXT_MUTED);
		cy += 13;
		cy = para(g, seg.text(), Ui.SMALL, x + 8, cy, w - 16, Ui.TEXT) + 6;
		Guide.Tier t = tierData();
		if (t != null && seg.guidePhase() >= 0 && seg.guidePhase() < t.phases.size()) {
			Guide.Phase p = t.phases.get(seg.guidePhase());
			cy = labeled(g, Lang.t("hypixelslayer.fight_preview.what_to_do"), p.todo, x + 8, cy, w - 16, GREEN, Ui.TEXT) + 3;
			cy = labeled(g, Lang.t("hypixelslayer.fight_preview.common_mistake"), p.mistake, x + 8, cy, w - 16, RED, Ui.TEXT) + 3;
			labeled(g, Lang.t("hypixelslayer.fight_preview.mod_helps"), p.mod, x + 8, cy, w - 16, Ui.CYAN, Ui.TEXT);
		}
	}

	// ------------------------------------------------------------------ Steuerung

	private void controls(GuiGraphicsExtractor g, Fight f, int x, int y, int w, int h, int current, int mx, int my) {
		float total = f.total();
		int bx = x;
		bx = button(g, bx, y, Lang.t("hypixelslayer.fight_preview.restart"), mx, my, () -> {
			time = 0;
			playing = true;
		});
		boolean ended = time >= total;
		bx = button(g, bx, y, playing ? "Pause" : Lang.t("hypixelslayer.fight_preview.play"), mx, my, () -> {
			if (ended) time = 0;
			playing = !playing || ended;
		});
		for (float s : new float[] {0.5f, 1f, 2f}) {
			String l = (s == 0.5f ? "0,5" : String.valueOf((int) s)) + "×";
			boolean sel = speed == s;
			int bw = Ui.width(font, l, Ui.SMALL) + 10;
			boolean hover = Ui.inside(mx, my, bx, y, bw, 14);
			Ui.box(g, bx, y, bw, 14, 3, sel ? Ui.TILE_ACTIVE : hover ? Ui.TILE_HOVER : 0xFF0B0E13, sel ? Ui.BLUE_BORDER : Ui.TILE_BORDER);
			Ui.drawCentered(g, font, l, Ui.SMALL, bx + bw / 2, y + 3, sel ? Ui.TEXT : Ui.TEXT_MUTED, false);
			float ss = s;
			hotspots.add(new Ui.Hotspot(bx, y, bw, 14, () -> speed = ss));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			bx += bw + 3;
		}
		// Umschalten auf die Vorschau in der Welt: Menü zu, derselbe Kampf vor dir
		button(g, bx + 6, y, Lang.t("hypixelslayer.fight_preview.watch_in_the_world"), mx, my, () -> {
			FightPreviewWorld.start(f, time >= total ? 0 : time);
			minecraft.gui.setScreen(null);
		});
		String clock = String.format(Locale.ROOT, "%d:%02d / %d:%02d", (int) time / 60, (int) time % 60, (int) total / 60, (int) total % 60);
		Ui.draw(g, font, clock, Ui.SMALL, x + w - Ui.width(font, clock, Ui.SMALL), y + 3, Ui.TEXT_MUTED);

		barX = x;
		barY = y + 18;
		barW = w;
		barH = 12;
		float start = 0;
		List<Seg> segs = f.segs();
		for (int i = 0; i < segs.size(); i++) {
			Seg s = segs.get(i);
			int sx = barX + (int) (barW * start / total), ex = barX + (int) (barW * (start + s.dur()) / total) - 1;
			int c = kindColor(s.phaseKind());
			g.fill(sx, barY, ex, barY + barH, (c & 0x00FFFFFF) | (i == current ? 0x70000000 : 0x30000000));
			if (ex - sx > 26) Ui.drawClipped(g, font, s.name(), Ui.SMALL, sx + 3, barY + 2, i == current ? Ui.TEXT : c, ex - sx - 4);
			start += s.dur();
		}
		int head = barX + (int) (barW * Math.min(time, total) / total);
		g.fill(head - 1, barY - 2, head + 1, barY + barH + 2, Ui.TEXT);
		if (Ui.inside(mx, my, barX, barY, barW, barH)) g.requestCursor(CursorTypes.POINTING_HAND);
	}

	private int button(GuiGraphicsExtractor g, int x, int y, String label, int mx, int my, Runnable action) {
		int bw = Math.max(20, Ui.width(font, label, Ui.SMALL) + 10);
		boolean hover = Ui.inside(mx, my, x, y, bw, 14);
		Ui.box(g, x, y, bw, 14, 3, hover ? Ui.TILE_HOVER : Ui.TILE, hover ? Ui.TILE_BORDER_HOVER : Ui.TILE_BORDER);
		Ui.drawCentered(g, font, label, Ui.SMALL, x + bw / 2, y + 3, Ui.TEXT, false);
		hotspots.add(new Ui.Hotspot(x, y, bw, 14, action));
		if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
		return x + bw + 3;
	}

	private void seek(double mouseX) {
		Fight f = fight();
		if (f == null || barW <= 0) return;
		float k = (float) Math.max(0, Math.min(1, (mouseX - barX) / barW));
		time = k * f.total();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && fight() != null
				&& Ui.inside((int) event.x(), (int) event.y(), barX, barY - 2, barW, barH + 4)) {
			draggingBar = true;
			seek(event.x());
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (draggingBar) {
			seek(event.x());
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		draggingBar = false;
		return super.mouseReleased(event);
	}
}
