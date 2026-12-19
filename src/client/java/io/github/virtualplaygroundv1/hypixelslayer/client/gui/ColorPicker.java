package io.github.virtualplaygroundv1.hypixelslayer.client.gui;

import io.github.virtualplaygroundv1.hypixelslayer.client.Lang;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig.Option;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.Locale;

/**
 * Kleines Fenster zum Einstellen einer Farbe: Farbkreis (Farbton + Sättigung), Helligkeits-Regler,
 * Hex-Feld und "Standard". Änderungen gelten sofort; Klick daneben oder Esc schließt es.
 */
public final class ColorPicker {
	private static final int W = 156, H = 116;
	private static final int R = 40;
	private static final int PAD = 8;

	private final Option option;
	public final int x, y;
	private float hue, sat, val;
	private String hex;
	private boolean hexFocused = false;
	/** 0 = nichts, 1 = Farbkreis, 2 = Helligkeit. */
	private int dragging = 0;

	public ColorPicker(Option option, int anchorX, int anchorY, int screenW, int screenH) {
		this.option = option;
		this.x = Math.max(4, Math.min(screenW - W - 4, anchorX));
		this.y = anchorY + H + 4 > screenH ? Math.max(4, anchorY - H - 22) : anchorY;
		Integer c = SlayerOptions.displayColor(option);
		setFromRgb(c != null ? c : 0xFFFFFF);
	}

	public Option option() {
		return option;
	}

	public boolean hexFocused() {
		return hexFocused;
	}

	private void setFromRgb(int rgb) {
		float[] hsv = rgbToHsv(rgb);
		hue = hsv[0];
		sat = hsv[1];
		val = hsv[2];
		hex = String.format(Locale.ROOT, "%06X", rgb & 0xFFFFFF);
	}

	private int rgb() {
		return hsvToRgb(hue, sat, val);
	}

	private void apply(boolean save) {
		int c = rgb();
		hex = String.format(Locale.ROOT, "%06X", c);
		SlayerOptions.setCustomColor(option, c, save);
	}

	// ------------------------------------------------------------------ Zeichnen

	public void render(GuiGraphicsExtractor g, Font font, int mx, int my) {
		g.nextStratum();
		Ui.box(g, x, y, W, H, 5, 0xF00D1015, Ui.BLUE_BORDER);

		// Farbkreis: Winkel = Farbton, Abstand zur Mitte = Sättigung
		int cx = x + PAD + R, cy = y + PAD + R;
		for (int py = -R; py < R; py++) {
			for (int px = -R; px < R; px++) {
				double d = Math.sqrt((px + 0.5) * (px + 0.5) + (py + 0.5) * (py + 0.5));
				if (d > R) continue;
				float h = (float) ((Math.atan2(py + 0.5, px + 0.5) / (2 * Math.PI) + 1) % 1);
				g.fill(cx + px, cy + py, cx + px + 1, cy + py + 1, 0xFF000000 | hsvToRgb(h, (float) (d / R), val));
			}
		}
		// Markierung der gewählten Farbe
		double a = hue * 2 * Math.PI;
		int kx = cx + (int) Math.round(Math.cos(a) * sat * R), ky = cy + (int) Math.round(Math.sin(a) * sat * R);
		g.fill(kx - 3, ky - 3, kx + 3, ky + 3, 0xFF000000);
		g.fill(kx - 2, ky - 2, kx + 2, ky + 2, 0xFFFFFFFF);
		g.fill(kx - 1, ky - 1, kx + 1, ky + 1, 0xFF000000 | rgb());

		// Helligkeit: oben volle Farbe, unten schwarz
		int bx = x + PAD + 2 * R + 10, by = y + PAD, bw = 12, bh = 2 * R;
		g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xFF3A4250);
		g.fillGradient(bx, by, bx + bw, by + bh, 0xFF000000 | hsvToRgb(hue, sat, 1f), 0xFF000000);
		int ly = by + Math.round((1 - val) * bh);
		g.fill(bx - 2, ly - 1, bx + bw + 2, ly + 1, 0xFFFFFFFF);
		Ui.drawCentered(g, font, Math.round(val * 100) + "", Ui.SMALL, bx + bw / 2, by + bh + 4, Ui.TEXT_MUTED, false);

		// Vorschau
		int sx = bx + bw + 8, sw = x + W - PAD - sx;
		Ui.box(g, sx, by, sw, 24, 3, 0xFF000000 | rgb(), 0xFF3A4250);
		Ui.drawCentered(g, font, Lang.t("hypixelslayer.color_picker.text"), Ui.SEMIBOLD, sx + sw / 2, by + 32, 0xFF000000 | rgb(), true);

		// Hex-Feld
		int hx = x + PAD, hy = y + H - PAD - 14, hw = 2 * R;
		boolean hexHover = Ui.inside(mx, my, hx, hy, hw, 14);
		Ui.box(g, hx, hy, hw, 14, 3, 0xFF0A0D11, hexFocused ? Ui.BLUE_BORDER : hexHover ? 0xFF4A5363 : 0xFF3A4250);
		String shown = "#" + hex;
		Ui.draw(g, font, shown, Ui.REGULAR, hx + 5, hy + 3, Ui.TEXT);
		if (hexFocused && (System.currentTimeMillis() / 500) % 2 == 0) {
			int caret = hx + 5 + Ui.width(font, shown, Ui.REGULAR) + 1;
			g.fill(caret, hy + 2, caret + 1, hy + 12, Ui.TEXT);
		}
		if (hexHover) g.requestCursor(CursorTypes.IBEAM);

		// Standard-Knopf
		int rx = bx - 2, rw = x + W - PAD - rx;
		boolean resetHover = Ui.inside(mx, my, rx, hy, rw, 14);
		Ui.box(g, rx, hy, rw, 14, 3, resetHover ? 0xFF161B23 : 0xFF11151B, resetHover ? Ui.BLUE_BORDER : 0xFF3A4250);
		Ui.drawCentered(g, font, Lang.t("hypixelslayer.color_picker.default"), Ui.SMALL, rx + rw / 2, hy + 3, resetHover ? Ui.TEXT : Ui.TEXT_MUTED, false);
		if (resetHover || inWheel(mx, my) || inBar(mx, my)) g.requestCursor(CursorTypes.POINTING_HAND);
	}

	// ------------------------------------------------------------------ Eingabe

	public boolean contains(double mx, double my) {
		return Ui.inside(mx, my, x, y, W, H);
	}

	private boolean inWheel(double mx, double my) {
		double dx = mx - (x + PAD + R), dy = my - (y + PAD + R);
		return dx * dx + dy * dy <= (R + 2) * (R + 2);
	}

	private boolean inBar(double mx, double my) {
		int bx = x + PAD + 2 * R + 10;
		return Ui.inside(mx, my, bx - 3, y + PAD - 2, 18, 2 * R + 4);
	}

	/** @return true = Klick gehört zum Fenster */
	public boolean mouseClicked(double mx, double my) {
		if (!contains(mx, my)) return false;
		int hy = y + H - PAD - 14;
		hexFocused = false;
		if (Ui.inside(mx, my, x + PAD, hy, 2 * R, 14)) {
			hexFocused = true;
		} else if (Ui.inside(mx, my, x + PAD + 2 * R + 8, hy, W, 14)) {
			SlayerOptions.resetColor(option);
			Integer c = SlayerOptions.displayColor(option);
			setFromRgb(c != null ? c : 0xFFFFFF);
		} else if (inWheel(mx, my)) {
			dragging = 1;
			drag(mx, my);
		} else if (inBar(mx, my)) {
			dragging = 2;
			drag(mx, my);
		}
		return true;
	}

	public boolean mouseDragged(double mx, double my) {
		if (dragging == 0) return false;
		drag(mx, my);
		return true;
	}

	public boolean mouseReleased() {
		if (dragging == 0) return false;
		dragging = 0;
		SlayerConfig.save();
		return true;
	}

	private void drag(double mx, double my) {
		if (dragging == 1) {
			double dx = mx - (x + PAD + R), dy = my - (y + PAD + R);
			hue = (float) ((Math.atan2(dy, dx) / (2 * Math.PI) + 1) % 1);
			sat = (float) Math.min(1, Math.sqrt(dx * dx + dy * dy) / R);
			// Ganz dunkle Farbe beim Wählen im Kreis wieder sichtbar machen
			if (val < 0.15f) val = 1f;
		} else {
			val = (float) Math.max(0, Math.min(1, 1 - (my - (y + PAD)) / (2.0 * R)));
		}
		apply(false);
	}

	/** @return true = Taste verbraucht; Esc schließt das Fenster über {@link #wantsClose}. */
	public boolean keyPressed(int key) {
		if (!hexFocused) return false;
		switch (key) {
			case InputConstants.KEY_BACKSPACE -> {
				if (!hex.isEmpty()) hex = hex.substring(0, hex.length() - 1);
			}
			case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> commitHex();
			case InputConstants.KEY_ESCAPE -> {
				hexFocused = false;
				setFromRgb(rgb());
			}
			default -> {}
		}
		return true;
	}

	public boolean charTyped(String c) {
		if (!hexFocused) return false;
		if (c.matches("[0-9a-fA-F]") && hex.length() < 6) {
			hex += c.toUpperCase(Locale.ROOT);
			if (hex.length() == 6) commitHex();
		}
		return true;
	}

	private void commitHex() {
		if (hex.length() == 3) hex = "" + hex.charAt(0) + hex.charAt(0) + hex.charAt(1) + hex.charAt(1) + hex.charAt(2) + hex.charAt(2);
		if (hex.length() != 6) {
			setFromRgb(rgb());
			return;
		}
		int c = Integer.parseInt(hex, 16);
		setFromRgb(c);
		SlayerOptions.setCustomColor(option, c, true);
	}

	// ------------------------------------------------------------------ Farbräume

	public static int hsvToRgb(float h, float s, float v) {
		float hh = (h - (float) Math.floor(h)) * 6f;
		int i = (int) hh % 6;
		float f = hh - (int) hh;
		float p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
		float r, g, b;
		switch (i) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
	}

	private static float[] rgbToHsv(int rgb) {
		float r = ((rgb >> 16) & 0xFF) / 255f, g = ((rgb >> 8) & 0xFF) / 255f, b = (rgb & 0xFF) / 255f;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
		float h = 0;
		if (d > 0) {
			if (max == r) h = ((g - b) / d) % 6;
			else if (max == g) h = (b - r) / d + 2;
			else h = (r - g) / d + 4;
			h /= 6;
			if (h < 0) h += 1;
		}
		return new float[] {h, max == 0 ? 0 : d / max, max};
	}
}
