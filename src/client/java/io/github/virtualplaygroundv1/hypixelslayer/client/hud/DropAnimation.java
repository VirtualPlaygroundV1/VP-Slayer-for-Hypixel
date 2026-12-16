package io.github.virtualplaygroundv1.hypixelslayer.client.hud;

import io.github.virtualplaygroundv1.hypixelslayer.client.gui.SlayerSettingsScreen;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.Ui;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.util.Random;

/**
 * Animation bei seltenen Drops, vier Varianten (Einstellung "Animation", Vorschau in den Einstellungen):
 * 1 = A Aufploppen mit Strahlen, 2 = B Lichtsäule, 3 = C Einschlag, 4 = D Banner oben rechts.
 * Jede dauert {@link #DURATION} ms; Farbe = Seltenheit des Items.
 */
public final class DropAnimation {
	private DropAnimation() {}

	public static final long DURATION = 3600;
	private static final int SPARKS = 16;
	private static final int COINS = 0xFFD84D;
	private static final float TAU = (float) (Math.PI * 2);

	private record Drop(ItemStack stack, String kind, String name, String value, int color, int style, long start,
						float[] sx, float[] sy, float[] sd) {}

	private static Drop current;

	/** Startet die Animation (style 0 = aus). Ein neuer Drop ersetzt einen laufenden. */
	public static void play(int style, ItemStack stack, String kind, String name, String value, int color) {
		if (style < 1 || style > 4) return;
		Random r = new Random();
		float[] sx = new float[SPARKS], sy = new float[SPARKS], sd = new float[SPARKS];
		for (int i = 0; i < SPARKS; i++) {
			if (style == 2) {
				// Lichtsäule: Funken steigen nach oben
				sx[i] = (r.nextFloat() - 0.5f) * 50;
				sy[i] = -(60 + r.nextFloat() * 80);
				sd[i] = 0.35f + r.nextFloat() * 0.6f;
			} else {
				float a = i / (float) SPARKS * TAU + r.nextFloat() * 0.3f;
				float d = 50 + r.nextFloat() * 60;
				sx[i] = (float) Math.cos(a) * d;
				sy[i] = (float) Math.sin(a) * d;
				sd[i] = 0.05f + r.nextFloat() * 0.15f + (style == 3 ? 0.32f : 0f);
			}
		}
		current = new Drop(stack.copyWithCount(1), kind, name, value, color & 0xFFFFFF, style, System.currentTimeMillis(), sx, sy, sd);
	}

	/** HUD-Ebene. In den Einstellungen zeichnet der Bildschirm die Vorschau selbst (über dem Menü). */
	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (Minecraft.getInstance().gui.screen() instanceof SlayerSettingsScreen) return;
		render(g);
	}

	public static void render(GuiGraphicsExtractor g) {
		Drop d = current;
		if (d == null) return;
		long el = System.currentTimeMillis() - d.start();
		if (el >= DURATION) {
			current = null;
			return;
		}
		float p = el / (float) DURATION;
		float t = el / 1000f;
		switch (d.style()) {
			case 1 -> rays(g, d, p, t);
			case 2 -> pillar(g, d, p, t);
			case 3 -> impact(g, d, p, t);
			default -> banner(g, d, p, t);
		}
	}

	// ------------------------------------------------------------------ A: Aufploppen mit Strahlen

	private static void rays(GuiGraphicsExtractor g, Drop d, float p, float t) {
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() * 0.36f;
		float out = 1 - seg(p, 0.8f, 1f);

		float rayAlpha, rayScale;
		if (p < 0.12f) { float k = easeOut(seg(p, 0, 0.12f)); rayAlpha = k; rayScale = lerp(0.2f, 1.05f, k); }
		else if (p < 0.8f) { rayAlpha = lerp(1f, 0.9f, seg(p, 0.12f, 0.8f)); rayScale = lerp(1.05f, 1f, seg(p, 0.12f, 0.2f)); }
		else { rayAlpha = 0.9f * out; rayScale = lerp(1f, 0.6f, seg(p, 0.8f, 1f)); }
		starburst(g, cx, cy, 66 * rayScale, t * TAU / 9f, d.color(), rayAlpha);

		float haloA = p < 0.1f ? seg(p, 0, 0.1f) : p < 0.8f ? lerp(1f, 0.85f, seg(p, 0.1f, 0.8f)) : 0.85f * out;
		float haloS = p < 0.1f ? lerp(0.3f, 1.25f, seg(p, 0, 0.1f)) : p < 0.2f ? lerp(1.25f, 1f, seg(p, 0.1f, 0.2f)) : lerp(1f, 0.6f, seg(p, 0.8f, 1f));
		glow(g, cx, cy, 30 * haloS, 30 * haloS, d.color(), haloA);

		float s;
		if (p < 0.11f) s = lerp(0f, 1.35f, easeOut(seg(p, 0, 0.11f)));
		else if (p < 0.19f) s = lerp(1.35f, 1f, seg(p, 0.11f, 0.19f));
		else s = lerp(1f, 0.4f, seg(p, 0.8f, 1f));
		float bob = p > 0.19f && p < 0.8f ? (float) Math.sin((t - 0.68f) * TAU / 1.4f) * 2.5f : 0;
		item(g, d.stack(), cx, cy - bob, 3.2f * s, 3.2f * s);

		sparks(g, d, cx, cy, t, 1.1f);
		float la = seg(p, 0.14f, 0.24f) * out;
		label(g, d, cx, cy + 30 + (1 - seg(p, 0.14f, 0.24f)) * 8, la, 1f);
	}

	// ------------------------------------------------------------------ B: Lichtsäule

	private static void pillar(GuiGraphicsExtractor g, Drop d, float p, float t) {
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() * 0.36f;
		float out = 1 - seg(p, 0.8f, 1f);

		// Säule wächst von oben bis zum Item, wird kurz breiter und zieht sich am Ende zusammen
		float grow = easeOut(seg(p, 0, 0.09f));
		float wf = p < 0.14f ? lerp(1f, 1.5f, seg(p, 0.09f, 0.14f)) : p < 0.22f ? lerp(1.5f, 1f, seg(p, 0.14f, 0.22f))
				: p < 0.78f ? lerp(1f, 0.8f, seg(p, 0.22f, 0.78f)) : lerp(0.8f, 0.1f, seg(p, 0.78f, 1f));
		float pa = p < 0.78f ? lerp(1f, 0.85f, seg(p, 0.22f, 0.78f)) : 0.85f * (1 - seg(p, 0.78f, 1f));
		int bottom = Math.round((cy + 12) * grow);
		int strips = 9;
		float total = 28 * wf, sw = total / strips;
		for (int k = 0; k < strips; k++) {
			float prof = Math.max(0, 1 - Math.abs(k - (strips - 1) / 2f) / ((strips - 1) / 2f + 0.5f));
			int col = k == strips / 2 ? lighten(d.color(), 0.55f) : d.color();
			int x0 = Math.round(cx - total / 2 + k * sw), x1 = Math.round(cx - total / 2 + (k + 1) * sw);
			if (x1 <= x0) x1 = x0 + 1;
			g.fillGradient(x0, 0, x1, bottom, argb(col, 0), argb(col, pa * prof * 0.8f));
		}

		float ha = p < 0.08f ? 0 : p < 0.14f ? seg(p, 0.08f, 0.14f) : p < 0.8f ? 0.8f : 0.8f * out;
		glow(g, cx, cy + 16, 44, 12, d.color(), ha);

		if (p >= 0.09f) {
			float y, s;
			if (p < 0.2f) { float k = easeOut(seg(p, 0.09f, 0.2f)); y = lerp(cy + 20, cy - 6, k); s = lerp(0.6f, 1.15f, k); }
			else if (p < 0.28f) { float k = seg(p, 0.2f, 0.28f); y = lerp(cy - 6, cy, k); s = lerp(1.15f, 1f, k); }
			else if (p < 0.8f) { y = cy - (float) Math.abs(Math.sin((t - 1.0f) * TAU / 2.4f)) * 4; s = 1f; }
			else { float k = easeIn(seg(p, 0.8f, 1f)); y = lerp(cy, cy - 70, k); s = lerp(1f, 0.3f, k); }
			item(g, d.stack(), cx, y, 3.2f * s, 3.2f * s);
		}

		sparks(g, d, cx, cy, t, 1.6f);
		float pl = p - 0.15f / 3.6f;
		label(g, d, cx, cy + 30 + (1 - seg(pl, 0.14f, 0.24f)) * 8, seg(pl, 0.14f, 0.24f) * out, 1f);
	}

	// ------------------------------------------------------------------ C: Einschlag

	private static void impact(GuiGraphicsExtractor g, Drop d, float p, float t) {
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() * 0.36f;
		float out = 1 - seg(p, 0.8f, 1f);

		// Kurzes Wackeln nach dem Einschlag (nur die Animation, nicht die Kamera)
		g.pose().pushMatrix();
		if (p > 0.09f && p < 0.19f) {
			float amp = 4 * (1 - seg(p, 0.09f, 0.19f));
			g.pose().translate((float) Math.sin(t * 90) * amp, (float) Math.cos(t * 77) * amp);
		}

		for (int j = 0; j < 2; j++) {
			float pr = seg(p, 0.09f + j * 0.028f, 0.3f + j * 0.028f);
			if (pr > 0 && pr < 1) ring(g, cx, cy, lerp(6, 80, easeOut(pr)), 3, d.color(), 1 - pr);
		}
		float ha = p < 0.08f ? 0 : p < 0.11f ? seg(p, 0.08f, 0.11f) : p < 0.8f ? lerp(1f, 0.8f, seg(p, 0.11f, 0.8f)) : 0.8f * out;
		float hs = p < 0.11f ? 1.5f : p < 0.22f ? lerp(1.5f, 1f, seg(p, 0.11f, 0.22f)) : lerp(1f, 0.5f, seg(p, 0.8f, 1f));
		glow(g, cx, cy, 30 * hs, 30 * hs, d.color(), ha);

		float y = cy, sx, sy;
		if (p < 0.09f) { y = lerp(-24, cy, easeIn(seg(p, 0, 0.09f))); sx = sy = 1.1f; }
		else if (p < 0.12f) { float k = seg(p, 0.09f, 0.12f); sx = lerp(1.1f, 1.35f, k); sy = lerp(1.1f, 0.75f, k); y = cy + 4 * k; }
		else if (p < 0.17f) { float k = seg(p, 0.12f, 0.17f); sx = lerp(1.35f, 0.95f, k); sy = lerp(0.75f, 1.08f, k); y = cy + 4 - 6 * k; }
		else if (p < 0.22f) { float k = seg(p, 0.17f, 0.22f); sx = lerp(0.95f, 1f, k); sy = lerp(1.08f, 1f, k); y = cy - 2 + 2 * k; }
		else { sx = sy = lerp(1f, 0.4f, seg(p, 0.8f, 1f)); }
		item(g, d.stack(), cx, y, 3.2f * sx, 3.2f * sy);

		sparks(g, d, cx, cy, t, 0.9f);
		float k = seg(p, 0.12f, 0.18f);
		label(g, d, cx, cy + 30, k * out, lerp(1.7f, 1f, easeOut(k)));
		g.pose().popMatrix();
	}

	// ------------------------------------------------------------------ D: Banner oben rechts

	private static void banner(GuiGraphicsExtractor g, Drop d, float p, float t) {
		Font font = Minecraft.getInstance().font;
		int w = g.guiWidth();
		int bw = Math.round(Math.min(w * 0.42f, 200)), bh = 38;
		float tx = w - bw - 8;
		float x;
		if (p < 0.1f) x = lerp(w + 10, tx - 5, easeOut(seg(p, 0, 0.1f)));
		else if (p < 0.15f) x = lerp(tx - 5, tx, seg(p, 0.1f, 0.15f));
		else if (p < 0.86f) x = tx;
		else x = lerp(tx, w + 10, easeIn(seg(p, 0.86f, 1f)));
		int bx = Math.round(x), by = 8;

		Ui.fillRounded(g, bx - 2, by - 2, bw + 4, bh + 4, 7, argb(d.color(), 0.16f));
		Ui.box(g, bx, by, bw, bh, 5, 0xEE0C0F14, argb(d.color(), 0.75f));

		// Item mit kleinem drehendem Schein
		float icx = bx + 20, icy = by + bh / 2f;
		g.enableScissor(bx + 1, by + 1, bx + bw - 1, by + bh - 1);
		starburst(g, icx, icy, 22, t * TAU / 7f, d.color(), 0.8f);
		g.disableScissor();
		float pop = p < 0.1f ? 0 : p < 0.18f ? lerp(0, 1.3f, easeOut(seg(p, 0.1f, 0.18f))) : p < 0.24f ? lerp(1.3f, 1f, seg(p, 0.18f, 0.24f)) : 1f;
		item(g, d.stack(), icx, icy, 1.4f * pop, 1.4f * pop);

		int textX = bx + 40, maxW = bw - 46;
		Ui.drawClipped(g, font, d.kind(), Ui.SMALL, textX, by + 4, 0xFF000000 | d.color(), maxW);
		Ui.drawClipped(g, font, d.name(), Ui.SEMIBOLD, textX, by + 14, 0xFF000000 | d.color(), maxW);
		if (!d.value().isEmpty()) Ui.drawClipped(g, font, d.value(), Ui.SMALL, textX, by + 26, 0xFF000000 | COINS, maxW);

		// Glanz läuft einmal über das Banner
		float ps = seg(p, 0.16f, 0.36f);
		if (ps > 0 && ps < 1) {
			g.enableScissor(bx + 1, by + 1, bx + bw - 1, by + bh - 1);
			float sx = bx - 0.4f * bw + ps * 1.6f * bw;
			for (int k = 0; k < 6; k++) {
				float prof = 1 - Math.abs(k - 2.5f) / 3f;
				int x0 = Math.round(sx + k * 4);
				g.fill(x0, by, x0 + 4, by + bh, argb(0xFFFFFF, 0.2f * prof));
			}
			g.disableScissor();
		}
	}

	// ------------------------------------------------------------------ Bausteine

	/** Name, Art und Wert unter dem Item, zentriert um cx. */
	private static void label(GuiGraphicsExtractor g, Drop d, float cx, float y, float alpha, float scale) {
		if (alpha < 0.03f) return;
		Font font = Minecraft.getInstance().font;
		g.pose().pushMatrix();
		g.pose().translate(cx, y);
		g.pose().scale(scale, scale);
		Ui.drawCentered(g, font, d.kind(), Ui.SMALL, 0, 0, argb(d.color(), alpha), true);
		// Die große Schrift ragt über ihre y-Position hinaus: genug Abstand zur Zeile darüber
		Ui.drawCentered(g, font, d.name(), Ui.TITLE, 0, 18, argb(d.color(), alpha), true);
		if (!d.value().isEmpty()) Ui.drawCentered(g, font, d.value(), Ui.REGULAR, 0, 40, argb(COINS, alpha), true);
		g.pose().popMatrix();
	}

	private static void item(GuiGraphicsExtractor g, ItemStack stack, float cx, float cy, float sx, float sy) {
		if (sx < 0.02f || sy < 0.02f) return;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(sx, sy);
		g.item(stack, -8, -8);
		g.pose().popMatrix();
	}

	/** 16 Strahlen, innen hell, nach außen durchsichtig, um rot gedreht. */
	private static void starburst(GuiGraphicsExtractor g, float cx, float cy, float radius, float rot, int color, float alpha) {
		if (alpha < 0.02f || radius < 2) return;
		int n = 16;
		int half = Math.max(1, Math.round(radius * 0.08f));
		for (int i = 0; i < n; i++) {
			g.pose().pushMatrix();
			g.pose().translate(cx, cy);
			g.pose().rotate(rot + i * TAU / n);
			g.fillGradient(-half, -Math.round(radius), half, 0, argb(color, 0), argb(color, alpha * 0.55f));
			g.pose().popMatrix();
		}
	}

	/** Weiches Leuchten aus übereinanderliegenden Kreisen (bzw. Ellipsen). */
	private static void glow(GuiGraphicsExtractor g, float cx, float cy, float rx, float ry, int color, float alpha) {
		if (alpha < 0.02f) return;
		for (int k = 0; k < 6; k++) {
			float f = 1f - k / 6f;
			int w = Math.round(rx * 2 * f), h = Math.round(ry * 2 * f);
			if (w < 2 || h < 2) continue;
			Ui.fillRounded(g, Math.round(cx - w / 2f), Math.round(cy - h / 2f), w, h, Math.min(w, h) / 2, argb(color, alpha * 0.14f));
		}
		int w = Math.round(rx * 0.5f), h = Math.round(ry * 0.5f);
		if (w >= 2 && h >= 2) Ui.fillRounded(g, Math.round(cx - w / 2f), Math.round(cy - h / 2f), w, h, Math.min(w, h) / 2, argb(lighten(color, 0.6f), alpha * 0.35f));
	}

	/** Ring aus kurzen Stücken (Druckwelle). */
	private static void ring(GuiGraphicsExtractor g, float cx, float cy, float radius, float thick, int color, float alpha) {
		int n = 48;
		float seg = TAU * radius / n + 1.5f;
		int c = argb(color, alpha);
		for (int i = 0; i < n; i++) {
			g.pose().pushMatrix();
			g.pose().translate(cx, cy);
			g.pose().rotate(i * TAU / n);
			g.fill(Math.round(radius - thick / 2), Math.round(-seg / 2), Math.round(radius + thick / 2), Math.round(seg / 2), c);
			g.pose().popMatrix();
		}
	}

	private static void sparks(GuiGraphicsExtractor g, Drop d, float cx, float cy, float t, float life) {
		for (int i = 0; i < SPARKS; i++) {
			float k = (t - d.sd()[i]) / life;
			if (k <= 0 || k >= 1) continue;
			float e = easeOut(k);
			float size = 3 * (1 - 0.7f * k);
			float x = cx + d.sx()[i] * e, y = cy + d.sy()[i] * e;
			g.fill(Math.round(x - size / 2), Math.round(y - size / 2), Math.round(x + size / 2), Math.round(y + size / 2), argb(d.color(), 1 - k));
		}
	}

	// ------------------------------------------------------------------ Mathe

	private static float seg(float p, float a, float b) {
		return Math.max(0, Math.min(1, (p - a) / (b - a)));
	}

	private static float lerp(float a, float b, float k) {
		return a + (b - a) * k;
	}

	private static float easeOut(float k) {
		float r = 1 - k;
		return 1 - r * r * r;
	}

	private static float easeIn(float k) {
		return k * k * k;
	}

	private static int argb(int rgb, float alpha) {
		int a = Math.round(Math.max(0, Math.min(1, alpha)) * 255);
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	/** Mischt die Farbe mit Weiß (amount 0 = unverändert, 1 = weiß). */
	private static int lighten(int rgb, float amount) {
		int r = (rgb >> 16) & 0xFF, gr = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
		r += Math.round((255 - r) * amount);
		gr += Math.round((255 - gr) * amount);
		b += Math.round((255 - b) * amount);
		return (r << 16) | (gr << 8) | b;
	}
}
