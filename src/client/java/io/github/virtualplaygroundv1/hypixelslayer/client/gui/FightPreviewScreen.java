package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * PROTOTYP "Kampfvorschau": ein Slayer Kampf als animierte Nachstellung im Menü (zuerst nur Voidgloom T4).
 * Der Boss ist ein Enderman Modell, das nur zum Zeichnen auf dem Client erzeugt wird (nie in der Welt, kein Paket an den Server).
 * Effekte (Hit Schild, Laser, Beacons, Köpfe) werden als 2D Grafik darüber gezeichnet. Unten eine Zeitleiste mit Abspielen,
 * Pause, Tempo und Springen per Klick; rechts die passenden Texte aus dem Guide.
 */
public class FightPreviewScreen extends GuideBase {
	private static final int PINK = 0xFFFF6FD8, LASER = 0xFFE040FB, BEACON_CYAN = 0xFF6FF3FF, HP_RED = 0xFFFF4D5E;

	/** Ablauftyp eines Abschnitts. */
	enum Kind { SPAWN, SHIELD, DAMAGE, LASER, BEACON, HEADS, FINISH }

	/** Ein Abschnitt des Drehbuchs. */
	record Seg(Kind kind, float dur, int guidePhase, String phaseKind, String nameDe, String nameEn,
			   String textDe, String textEn, float hpFrom, float hpTo, int hits) {
		String name() { return Lang.t(nameDe, nameEn); }
		String text() { return Lang.t(textDe, textEn); }
	}

	/** Drehbuch Voidgloom Seraph IV (210 Mio. Leben). Zeiten sind verkürzt, die Reihenfolge stimmt. */
	static final List<Seg> VOID_T4 = List.of(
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
					"Take off the rest. At the end comes a death aura you can't dodge, so heal up fully before.", 35, 0, 0));

	private float time = 0f, speed = 1f;
	private boolean playing = true, draggingBar = false;
	private long lastNanos = 0L;
	private Entity boss;
	private int barX, barY, barW, barH;

	public FightPreviewScreen(Screen parent, String type, int tier) {
		super(parent, type, tier);
		// Kino und Welt nie gleichzeitig
		FightPreviewWorld.stop(false);
	}

	private List<Seg> script() {
		return "Voidgloom Seraph".equals(type) && tier == 4 ? VOID_T4 : null;
	}

	private float total(List<Seg> s) {
		float t = 0;
		for (Seg g : s) t += g.dur();
		return t;
	}

	@Override
	String title() {
		Guide.Slayer s = slayer();
		return Lang.t("Kampfvorschau", "Fight Preview") + (s != null ? " · " + s.shortName + " T" + tier : "");
	}

	@Override
	void topButtons(GuiGraphicsExtractor g, int rightX, int py, int mx, int my) {
		SlayerPageScreen.drawTopButton(g, font, hotspots, Lang.t("Kampfzeitleiste", "Fight Timeline"), rightX, py, mx, my,
				() -> minecraft.gui.setScreen(new GuideTimelineScreen(parent, type, tier, -1)));
	}

	@Override
	void onSlayerChanged() {
		time = 0;
	}

	// ------------------------------------------------------------------ Aufbau

	@Override
	void body(GuiGraphicsExtractor g, int px, int top, int pw, int ph, int mx, int my) {
		advanceClock();
		int x = px + 12, w = pw - 24, y = top + 8;
		slayerChips(g, x, y, w, mx, my);
		y += 22;
		Ui.draw(g, font, Lang.t("Stufe", "Tier"), Ui.SMALL, x, y + 3, Ui.TEXT_MUTED);
		int tw = tierPills(g, x + 32, y, mx, my);
		String proto = Lang.t("PROTOTYP · nachgestellt, Zeiten verkürzt", "PROTOTYPE · re-enacted, times shortened");
		Ui.draw(g, font, proto, Ui.SMALL, x + 32 + tw + 10, y + 3, GOLD);
		y += 22;

		List<Seg> script = script();
		if (script == null) {
			y = para(g, Lang.t("Für diesen Slayer und diese Stufe gibt es noch keine Kampfvorschau. Der Prototyp zeigt Voidgloom T4.",
					"There is no fight preview for this slayer and tier yet. The prototype shows Voidgloom T4."), Ui.REGULAR, x, y + 6, w, Ui.TEXT_MUTED);
			int bw = Ui.width(font, Lang.t("Voidgloom T4 ansehen", "Watch Voidgloom T4"), Ui.SMALL) + 16;
			boolean hover = Ui.inside(mx, my, x, y + 8, bw, 16);
			Ui.box(g, x, y + 8, bw, 16, 4, hover ? Ui.TILE_ACTIVE_HOVER : Ui.TILE_ACTIVE, Ui.BLUE_BORDER);
			Ui.drawCentered(g, font, Lang.t("Voidgloom T4 ansehen", "Watch Voidgloom T4"), Ui.SMALL, x + bw / 2, y + 12, Ui.TEXT, false);
			hotspots.add(new Ui.Hotspot(x, y + 8, bw, 16, () -> {
				type = "Voidgloom Seraph";
				tier = 4;
				time = 0;
				playing = true;
			}));
			if (hover) g.requestCursor(CursorTypes.POINTING_HAND);
			return;
		}

		float total = total(script);
		if (time > total) {
			time = total;
			playing = false;
		}
		int controlsH = 40;
		int sceneH = top + ph - 8 - controlsH - y;
		int sceneW = (w - 10) * 62 / 100;
		int infoX = x + sceneW + 10, infoW = w - sceneW - 10;

		// Aktueller Abschnitt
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

		scene(g, x, y, sceneW, sceneH, seg, u, mx, my);
		info(g, infoX, y, infoW, sceneH, seg, u);
		controls(g, x, y + sceneH + 8, w, controlsH - 8, script, total, idx, mx, my);
	}

	private void advanceClock() {
		long now = System.nanoTime();
		if (lastNanos != 0 && playing && !draggingBar) time += (now - lastNanos) / 1_000_000_000f * speed;
		lastNanos = now;
	}

	// ------------------------------------------------------------------ Szene

	private void scene(GuiGraphicsExtractor g, int x, int y, int w, int h, Seg seg, float u, int mx, int my) {
		Ui.box(g, x, y, w, h, 4, 0xFF07080C, Ui.PANEL_BORDER);
		g.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
		// Sterne im Hintergrund (das End)
		for (int i = 0; i < 40; i++) {
			int sx = x + 4 + (int) ((i * 97L) % (w - 8)), sy = y + 4 + (int) ((i * 53L) % (h / 2));
			g.fill(sx, sy, sx + 1, sy + 1, (i % 3 == 0) ? 0xFF8A7CC0 : 0xFF3A3560);
		}
		int cx = x + w / 2, floorY = y + h - 34;
		int rx = w / 2 - 18, ry = Math.max(14, rx / 4);
		ellipse(g, cx, floorY, rx + 3, ry + 2, 0xFF2A2140);
		ellipse(g, cx, floorY, rx, ry, 0xFF161126);
		ellipse(g, cx, floorY, rx * 2 / 3, ry * 2 / 3, 0xFF1C1530);

		float anim = time * 20f;
		int bossX = cx + rx / 4, bossY = floorY - 4;
		int playerX = cx - rx / 2, playerY = floorY + 6;
		float playerLift = 0f;
		boolean bossSits = false, creepy = false;
		float deathTime = 0f, bossLift = 0f;
		int scale = Math.max(18, Math.min(30, h / 6));

		switch (seg.kind()) {
			case SPAWN -> {
				// Lila Teilchen ziehen sich zusammen, dann steht der Boss da
				for (int i = 0; i < 24; i++) {
					double a = i * Math.PI * 2 / 24 + time;
					float r = (1 - u) * 60 + 6;
					int px = bossX + (int) (Math.cos(a) * r), py = bossY - 40 + (int) (Math.sin(a) * r * 0.6);
					g.fill(px, py, px + 2, py + 2, 0xFFB46CFF);
				}
			}
			case SHIELD -> {
				creepy = true;
				// "+1" Treffer über dem Boss
				int pop = (int) (time * 12) % 6;
				Ui.drawCentered(g, font, "+1", Ui.SMALL, bossX - 10 + pop * 4, bossY - 3 * scale - 6 - pop * 3, PINK, true);
				// Spieler schlägt: kleiner Schritt nach vorne
				playerX += (int) (Math.abs(Math.sin(time * 9)) * 6);
			}
			case DAMAGE -> {
				creepy = true;
				damageNumbers(g, bossX, bossY - 3 * scale, false);
				playerX += (int) (Math.abs(Math.sin(time * 7)) * 6);
			}
			case LASER -> {
				bossSits = true;
				float sitPart = 0.3f;
				if (u >= sitPart) {
					float lu = (u - sitPart) / (1 - sitPart);
					double base = lu * Math.PI * 2 * 1.5;
					int len = rx + 10;
					for (int b = 0; b < 4; b++) {
						double a = base + b * Math.PI / 2;
						beam(g, bossX, bossY - 6, a, len, ry / (float) rx, LASER);
					}
					// Spieler springt, wenn ein Strahl vorbeikommt
					double pa = Math.atan2((playerY - bossY) / (ry / (double) rx), playerX - bossX);
					double diff = 10;
					for (int b = 0; b < 4; b++) {
						double a = base + b * Math.PI / 2;
						double d = Math.abs(Math.atan2(Math.sin(a - pa), Math.cos(a - pa)));
						diff = Math.min(diff, d);
					}
					if (diff < 0.55) playerLift = (float) ((0.55 - diff) / 0.55) * 18f;
					float left = 6f * (1 - lu);
					Ui.drawCentered(g, font, String.format(Locale.ROOT, "LASER · %.1f s", left), Ui.SEMIBOLD, cx, y + 26, LASER, true);
				} else {
					float left = 8f * (1 - u / sitPart);
					Ui.drawCentered(g, font, String.format(Locale.ROOT, Lang.t("sitzt · %.1f s", "sitting · %.1f s"), left), Ui.SEMIBOLD, cx, y + 26, LASER, true);
				}
				Ui.drawCentered(g, font, Lang.t("UNVERWUNDBAR", "INVULNERABLE"), Ui.SMALL, bossX, bossY - 3 * scale - 16, LASER, true);
			}
			case BEACON -> {
				creepy = true;
				int tx = cx - rx / 3, ty = floorY + ry / 2;
				if (u < 0.28f) {
					// Er hält den Beacon über dem Kopf
					item(g, new ItemStack(Items.BEACON), bossX - 8, bossY - 3 * scale - 22, 1f);
					Ui.drawCentered(g, font, Lang.t("hält Beacon", "holding beacon"), Ui.SMALL, bossX, bossY - 3 * scale - 32, BEACON_CYAN, true);
				} else if (u < 0.42f) {
					float k = (u - 0.28f) / 0.14f;
					int bx = (int) (bossX + (tx - bossX) * k), by = (int) (bossY - 3 * scale - 22 + (ty - (bossY - 3 * scale - 22)) * k - Math.sin(k * Math.PI) * 30);
					item(g, new ItemStack(Items.BEACON), bx - 8, by - 8, 1f);
				} else if (u < 0.82f) {
					// Beacon steht, Lichtstrahl nach oben, Spieler läuft hin und zerstört ihn
					g.fill(tx - 1, y + 2, tx + 1, ty - 8, 0x806FF3FF);
					item(g, new ItemStack(Items.BEACON), tx - 8, ty - 14, 1f);
					float k = Math.min(1f, (u - 0.42f) / 0.15f);
					playerX = (int) (playerX + (tx - 14 - playerX) * k);
					playerY = (int) (playerY + (ty + 2 - playerY) * k);
					int hits = (int) Math.max(0, 5 - (u - 0.57f) / 0.25f * 5);
					if (u > 0.57f) Ui.drawCentered(g, font, Lang.t("zerstören · ", "break · ") + hits, Ui.SMALL, tx, ty - 26, BEACON_CYAN, true);
				} else {
					for (int i = 0; i < 10; i++) {
						double a = i * Math.PI / 5;
						float r = (u - 0.82f) / 0.18f * 22;
						g.fill(tx + (int) (Math.cos(a) * r), ty - 6 + (int) (Math.sin(a) * r * 0.6), tx + (int) (Math.cos(a) * r) + 2, ty - 4 + (int) (Math.sin(a) * r * 0.6), BEACON_CYAN);
					}
					playerX = tx - 14;
					playerY = ty + 2;
					damageNumbers(g, bossX, bossY - 3 * scale, true);
				}
			}
			case HEADS -> {
				creepy = true;
				damageNumbers(g, bossX, bossY - 3 * scale, true);
				// Drei Köpfe schweben, einer nach dem anderen wird weggeschlagen
				for (int i = 0; i < 3; i++) {
					float gone = 0.25f + i * 0.22f;
					if (u > gone) continue;
					double a = i * 2.1 + time * 0.8;
					int hx = cx - rx / 3 + (int) (Math.cos(a) * 34), hy = floorY - 70 + (int) (Math.sin(a * 1.3) * 10);
					item(g, FightPreviewWorld.nukekubiHead(), hx - 8, hy - 8, 1f);
					if (u > gone - 0.08f) GearUi.outline(g, hx - 10, hy - 10, 20, 20, 0xFFFFD000);
				}
				int left = 0;
				for (int i = 0; i < 3; i++) if (u <= 0.25f + i * 0.22f) left++;
				Ui.drawCentered(g, font, Lang.t("Köpfe: ", "Heads: ") + left, Ui.SEMIBOLD, cx, y + 26, 0xFFFFD000, true);
			}
			case FINISH -> {
				creepy = true;
				if (u < 0.6f) damageNumbers(g, bossX, bossY - 3 * scale, false);
				if (u > 0.55f && u < 0.8f) {
					float k = (u - 0.55f) / 0.25f;
					ellipseRing(g, bossX, bossY, (int) (k * rx), (int) (k * rx * ry / (float) rx), 0xC0B46CFF);
					Ui.drawCentered(g, font, Lang.t("TODESAURA", "DEATH AURA"), Ui.SEMIBOLD, cx, y + 26, 0xFFB46CFF, true);
				}
				if (u >= 0.8f) {
					deathTime = Math.min(20f, (u - 0.8f) / 0.12f * 20f);
					Ui.drawCentered(g, font, Lang.t("BOSS BESIEGT", "BOSS SLAIN"), Ui.SEMIBOLD, cx, y + 26, GREEN, true);
				}
			}
		}

		// Hit Schild um den Boss
		if (seg.kind() == Kind.SHIELD) {
			int hitsLeft = Math.max(0, Math.round(seg.hits() * (1 - u)));
			int pulse = (int) (Math.sin(time * 6) * 2);
			ellipseRing(g, bossX, bossY - scale, 26 + pulse, 44 + pulse, 0xA0FF6FD8);
			Ui.drawCentered(g, font, Lang.t("HIT SCHILD · ", "HIT SHIELD · ") + hitsLeft, Ui.SEMIBOLD, cx, y + 26, PINK, true);
		}

		// Boss und Spieler zeichnen (Spieler weiter vorne = später)
		if (seg.kind() != Kind.SPAWN || u > 0.55f) {
			drawBoss(g, bossX, (int) (bossY - bossLift), scale, bossSits, creepy, deathTime, anim);
		}
		drawPlayer(g, playerX, (int) (playerY - playerLift), scale, anim, seg.kind() == Kind.HEADS ? (float) Math.sin(time * 2) * 30f : 0f);

		// Lebensleiste oben
		float hp = seg.hpFrom() + (seg.hpTo() - seg.hpFrom()) * u;
		hpBar(g, x + 10, y + 8, w - 20, hp, seg.kind() == Kind.SHIELD || seg.kind() == Kind.LASER);
		g.disableScissor();
	}

	private void hpBar(GuiGraphicsExtractor g, int x, int y, int w, float hpMillions, boolean protectedNow) {
		String name = "Voidgloom Seraph IV";
		Ui.draw(g, font, name, Ui.SMALL, x, y, 0xFFC77DFF);
		String hp = hpMillions <= 0 ? "0" : String.format(Locale.ROOT, "%.0fM", hpMillions);
		Ui.draw(g, font, hp, Ui.SMALL, x + w - Ui.width(font, hp, Ui.SMALL), y, protectedNow ? PINK : HP_RED);
		int by = y + 10;
		g.fill(x, by, x + w, by + 4, 0xFF2A0F16);
		int fw = (int) (w * Math.max(0, hpMillions) / 210f);
		g.fill(x, by, x + fw, by + 4, protectedNow ? PINK : HP_RED);
		// Marken bei 175, 140, 105, 70, 35 Mio.
		for (int m : new int[] {175, 140, 105, 70, 35}) {
			int mx = x + (int) (w * m / 210f);
			g.fill(mx, by - 1, mx + 1, by + 5, m % 70 == 0 ? GOLD : LASER);
		}
	}

	private void damageNumbers(GuiGraphicsExtractor g, int x, int y, boolean slow) {
		int n = (int) (time * (slow ? 3 : 5));
		for (int i = 0; i < 3; i++) {
			int k = n - i;
			float age = (time * (slow ? 3 : 5)) - k;
			int dx = (int) ((k * 37) % 30) - 15;
			String v = String.format(Locale.ROOT, "%d,%03d,%03d", 1 + (k % 3), (k * 137) % 1000, (k * 71) % 1000);
			Ui.drawCentered(g, font, v, Ui.SMALL, x + dx, y - (int) (age * 14) - i * 2, 0xFFFFD166, true);
		}
	}

	private void beam(GuiGraphicsExtractor g, int x, int y, double angle, int len, float flatten, int color) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(1f, flatten);
		g.pose().rotate((float) angle);
		g.fill(0, -3, len, 3, (color & 0x00FFFFFF) | 0x50000000);
		g.fill(0, -1, len, 1, color);
		g.pose().popMatrix();
	}

	private void ellipse(GuiGraphicsExtractor g, int cx, int cy, int rx, int ry, int color) {
		for (int dy = -ry; dy <= ry; dy++) {
			double f = 1 - (dy * dy) / (double) (ry * ry);
			int hw = (int) (rx * Math.sqrt(Math.max(0, f)));
			g.fill(cx - hw, cy + dy, cx + hw, cy + dy + 1, color);
		}
	}

	private void ellipseRing(GuiGraphicsExtractor g, int cx, int cy, int rx, int ry, int color) {
		if (rx < 2 || ry < 2) return;
		int steps = 64;
		for (int i = 0; i < steps; i++) {
			double a = i * Math.PI * 2 / steps;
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

	private Entity boss() {
		if (boss == null && minecraft.level != null) {
			EntityType<?> t = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("enderman"));
			boss = t.create(minecraft.level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
			// Eigene negative ID: Code, der Mobs nach ID nachschlägt (z. B. die Boss Markierung), braucht eine ID. Der Server vergibt nur positive.
			if (boss != null) boss.setId(-424_242);
		}
		return boss;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static EntityRenderState state(Entity e) {
		EntityRenderer r = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
		EntityRenderState st = (EntityRenderState) r.createRenderState(e, 1f);
		st.shadowPieces.clear();
		st.outlineColor = 0;
		st.lightCoords = 0xF000F0;
		return st;
	}

	private void drawBoss(GuiGraphicsExtractor g, int footX, int footY, int scale, boolean sits, boolean creepy, float deathTime, float anim) {
		Entity e = boss();
		if (e == null) return;
		EntityRenderState st = state(e);
		if (st instanceof LivingEntityRenderState l) {
			l.bodyRot = 180f + 35f;
			l.yRot = -10f;
			l.xRot = 0f;
			l.ageInTicks = anim;
			l.deathTime = deathTime;
			fixScale(l);
		}
		if (st instanceof HumanoidRenderState hs) hs.isPassenger = sits;
		if (st instanceof EndermanRenderState es) es.isCreepy = creepy;
		drawEntity(g, st, footX, footY, scale);
	}

	private void drawPlayer(GuiGraphicsExtractor g, int footX, int footY, int scale, float anim, float headYaw) {
		if (minecraft.player == null) return;
		EntityRenderState st = state(minecraft.player);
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
		int hw = (int) (scale * 1.6f), hh = (int) (scale * h);
		int x0 = footX - hw, x1 = footX + hw, y0 = footY - hh - 4, y1 = footY + 4;
		Quaternionf rot = new Quaternionf().rotateZ((float) Math.PI);
		Quaternionf cam = new Quaternionf().rotateX(-8f * (float) Math.PI / 180f);
		rot.mul(cam);
		g.entity(st, scale, new Vector3f(0f, h / 2f, 0f), rot, cam, x0, y0, x1, y1);
	}

	// ------------------------------------------------------------------ Text rechts

	private void info(GuiGraphicsExtractor g, int x, int y, int w, int h, Seg seg, float u) {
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
			cy = labeled(g, Lang.t("Was tun:", "What to do:"), p.todo, x + 8, cy, w - 16, GREEN, Ui.TEXT) + 3;
			cy = labeled(g, Lang.t("Häufiger Fehler:", "Common mistake:"), p.mistake, x + 8, cy, w - 16, RED, Ui.TEXT) + 3;
			labeled(g, Lang.t("Mod hilft:", "Mod helps:"), p.mod, x + 8, cy, w - 16, Ui.CYAN, Ui.TEXT);
		}
	}

	// ------------------------------------------------------------------ Steuerung

	private void controls(GuiGraphicsExtractor g, int x, int y, int w, int h, List<Seg> script, float total, int current, int mx, int my) {
		// Knöpfe: Neustart, Abspielen/Pause, Tempo
		int bx = x;
		bx = button(g, bx, y, Lang.t("Neustart", "Restart"), mx, my, () -> {
			time = 0;
			playing = true;
		});
		boolean ended = time >= total;
		bx = button(g, bx, y, playing ? "Pause" : Lang.t("Abspielen", "Play"), mx, my, () -> {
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
		// Umschalten auf Weg A: Menü zu, derselbe Kampf vor dir in der Welt
		bx = button(g, bx + 6, y, Lang.t("In der Welt ansehen", "Watch in the world"), mx, my, () -> {
			FightPreviewWorld.start(script, time >= total ? 0 : time);
			minecraft.gui.setScreen(null);
		});
		String clock = String.format(Locale.ROOT, "%d:%02d / %d:%02d", (int) time / 60, (int) time % 60, (int) total / 60, (int) total % 60);
		Ui.draw(g, font, clock, Ui.SMALL, x + w - Ui.width(font, clock, Ui.SMALL), y + 3, Ui.TEXT_MUTED);

		// Zeitleiste mit farbigen Abschnitten
		barX = x;
		barY = y + 18;
		barW = w;
		barH = 12;
		float start = 0;
		for (int i = 0; i < script.size(); i++) {
			Seg s = script.get(i);
			int sx = barX + (int) (barW * start / total), ex = barX + (int) (barW * (start + s.dur()) / total) - 1;
			int c = kindColor(s.phaseKind());
			g.fill(sx, barY, ex, barY + barH, (c & 0x00FFFFFF) | (i == current ? 0x70000000 : 0x30000000));
			if (ex - sx > 26) Ui.drawClipped(g, font, s.name(), Ui.SMALL, sx + 3, barY + 2, i == current ? Ui.TEXT : c, ex - sx - 4);
			start += s.dur();
		}
		int head = barX + (int) (barW * time / total);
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
		List<Seg> s = script();
		if (s == null || barW <= 0) return;
		float k = (float) Math.max(0, Math.min(1, (mouseX - barX) / barW));
		time = k * total(s);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && script() != null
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
