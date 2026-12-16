package io.github.virtualplaygroundv1.hypixelslayer.client.hud;

import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions;
import io.github.virtualplaygroundv1.hypixelslayer.client.gui.Ui;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Zeigt kurze Meldungen in mittelgroßer Schrift in der Bildschirmmitte an
 * (kleiner als ein normaler Minecraft-Titel). Bis zu {@link #SLOTS} Meldungen gleichzeitig, untereinander:
 * Platz 1 direkt über dem Fadenkreuz, weitere darüber. Ist ein Platz frei, kommt die neue Meldung dorthin;
 * sind alle belegt, ersetzt sie die älteste normale Meldung.
 */
public final class AlertHud {
	private AlertHud() {}

	private static final int SLOTS = 3;
	private static final int FADE_IN = 4;
	private static final int FADE_OUT = 8;
	/** Wichtige Meldungen (teure Drops, neue Bestzeit) bleiben so viele Ticks länger stehen. */
	private static final int IMPORTANT_EXTRA = 40;
	/** Abstand zwischen großer Zeile (z. B. "Mob cocooned!") und Unterzeile (z. B. Mob-Name). */
	private static final int SUBTITLE_GAP = 20;
	/** Höhe eines Platzes (Titel + Unterzeile). */
	private static final int SLOT_HEIGHT = 40;
	private static final int SUBTITLE_COLOR = 0xD6DEE8;

	// Farben der Meldungen
	public static final int COLOR_SPAWN_SOON = 0xFFB547; // Bernstein
	public static final int COLOR_SPAWN = 0xFF4D5E;      // Korallrot
	public static final int COLOR_KILL = 0x4ADE80;       // Grün
	public static final int COLOR_COCOON = 0xC77DFF;     // Violett

	/** Wartende Meldungen verfallen nach so vielen Ticks (sonst käme z. B. "Boss gespawnt!" viel zu spät). */
	private static final int QUEUE_MAX_AGE = 100;

	private record Alert(String title, String subtitle, int color, boolean important, long createdTick) {}

	private static final class Slot {
		Alert alert;
		int ticksLeft;
		int total;
		long startTick;

		boolean free() {
			return alert == null || ticksLeft <= 0;
		}
	}

	private static final Slot[] slots = new Slot[SLOTS];
	static {
		for (int i = 0; i < SLOTS; i++) slots[i] = new Slot();
	}
	private static long tickCount = 0;
	private static final java.util.ArrayDeque<Alert> queue = new java.util.ArrayDeque<>();

	/** Normale Meldung: nimmt einen freien Platz, sonst den der ältesten normalen Meldung. */
	public static void show(String newTitle, String newSubtitle, int newColor) {
		add(new Alert(newTitle, newSubtitle, newColor & 0xFFFFFF, false, tickCount));
	}

	/**
	 * Wichtige Meldung (teurer Drop, neue Bestzeit): wird nie von einer anderen Meldung verdrängt.
	 * Sind alle Plätze mit wichtigen Meldungen belegt, wartet sie.
	 */
	public static void showImportant(String newTitle, String newSubtitle, int newColor) {
		add(new Alert(newTitle, newSubtitle, newColor & 0xFFFFFF, true, tickCount));
	}

	private static void add(Alert alert) {
		// Dieselbe Meldung steht schon da: nur neu starten statt doppelt anzeigen
		for (Slot s : slots) {
			if (!s.free() && s.alert.title().equals(alert.title()) && java.util.Objects.equals(s.alert.subtitle(), alert.subtitle())) {
				display(s, alert.important() || s.alert.important() ? alert : s.alert);
				return;
			}
		}
		Slot target = null;
		for (Slot s : slots) {
			if (s.free()) {
				target = s;
				break;
			}
		}
		if (target == null) {
			// Älteste normale Meldung ersetzen
			for (Slot s : slots) {
				if (!s.alert.important() && (target == null || s.startTick < target.startTick)) target = s;
			}
		}
		if (target == null) {
			queue.addLast(alert);
			return;
		}
		display(target, alert);
	}

	private static void display(Slot slot, Alert alert) {
		int stay = (int) Math.round(SlayerOptions.alertSeconds() * 20) + (alert.important() ? IMPORTANT_EXTRA : 0);
		slot.alert = alert;
		slot.total = Math.max(FADE_IN + FADE_OUT + 4, stay);
		slot.ticksLeft = slot.total;
		slot.startTick = tickCount;
	}

	public static void tick() {
		tickCount++;
		for (Slot s : slots) if (s.ticksLeft > 0) s.ticksLeft--;
		if (queue.isEmpty()) return;
		for (Slot s : slots) {
			if (!s.free()) continue;
			// Nächste wartende Meldung, wichtige zuerst; zu alte normale verwerfen
			Alert next = null;
			for (Alert a : queue) if (a.important()) { next = a; break; }
			if (next == null) {
				while (!queue.isEmpty() && tickCount - queue.peekFirst().createdTick() > QUEUE_MAX_AGE) queue.pollFirst();
				next = queue.peekFirst();
			}
			if (next == null) return;
			queue.remove(next);
			display(s, next);
		}
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		int cx = g.guiWidth() / 2;
		// Die große TTF-Schrift ragt deutlich über ihre y-Position hinaus, daher etwas tiefer ansetzen.
		int base = g.guiHeight() / 2 - 58;
		// Auf kleinen Bildschirmen alles nach unten schieben, damit der oberste Platz sichtbar bleibt
		int top = base - (SLOTS - 1) * SLOT_HEIGHT;
		if (top < 12) base += 12 - top;
		float partial = delta.getGameTimeDeltaPartialTick(false);

		for (int i = 0; i < SLOTS; i++) {
			Slot s = slots[i];
			if (s.free()) continue;
			float t = s.ticksLeft - partial;
			float alpha;
			if (t > s.total - FADE_IN) alpha = (s.total - t) / FADE_IN;
			else if (t < FADE_OUT) alpha = t / FADE_OUT;
			else alpha = 1f;
			int a = Math.max(8, Math.min(255, (int) (alpha * 255)));
			int y = base - i * SLOT_HEIGHT;
			// Ui.drawCentered wählt automatisch Mod- oder Texturepaket-Schrift
			Ui.drawCentered(g, font, s.alert.title(), Ui.ALERT, cx, y, (a << 24) | s.alert.color(), true);
			String subtitle = s.alert.subtitle();
			if (subtitle != null && !subtitle.isEmpty()) {
				Ui.drawCentered(g, font, subtitle, Ui.ALERT_SUB, cx, y + SUBTITLE_GAP, (a << 24) | SUBTITLE_COLOR, true);
			}
		}
	}
}
