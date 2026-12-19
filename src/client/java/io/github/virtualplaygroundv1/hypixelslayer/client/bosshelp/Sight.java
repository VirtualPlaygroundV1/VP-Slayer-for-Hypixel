package io.github.virtualplaygroundv1.hypixelslayer.client.bosshelp;

import io.github.virtualplaygroundv1.hypixelslayer.HypixelSlayer;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Sichtprüfung für Markierungen in der Welt (Modrinth Regel: nichts durch undurchsichtige Blöcke zeigen).
 * Ein Ziel gilt als sichtbar, wenn von deinen Augen aus mindestens einer von mehreren Punkten (Mitte, oben, unten, vier Seiten)
 * ohne undurchsichtigen Block dazwischen erreichbar ist. Das Blickfeld zählt bewusst nicht: auch Ziele hinter dir gelten als sichtbar.
 * Durchsichtige Blöcke (Glas, Laub …) blockieren nicht. Nach Sichtverlust bleibt das Ziel noch kurz sichtbar, damit nichts flackert.
 * Mit "Debug Log" an wird jeder Wechsel sichtbar/verdeckt mit Grund ins Log geschrieben ("[Sicht] ...").
 */
public final class Sight {
	private Sight() {}

	/** Weiter weg wird nichts markiert. */
	private static final double MAX_DIST = 64;
	/** So lange (ms) bleibt ein Ziel nach Sichtverlust noch sichtbar. */
	private static final long HOLD_MS = 250;
	/** Höchstens so oft (ms) wird pro Ziel neu geprüft. */
	private static final long CHECK_MS = 50;

	private static final class Entry {
		long checked, seen;
		/** Zuletzt gemeldeter Zustand (für das Debug Log), null = noch nie gemeldet. */
		Boolean shown;
		/** Grund der letzten Prüfung, z. B. "verdeckt durch stone bei 12, 70, -3". */
		String reason = "";
		double dist;
	}

	private static final Map<Object, Entry> cache = new HashMap<>();

	public static boolean entity(Entity e) {
		return check(e.getId(), e.getBoundingBox(), null, () -> e.getName().getString() + " #" + e.getId());
	}

	public static boolean box(Object key, AABB box) {
		return check(key, box, null, () -> String.valueOf(key));
	}

	/** Ein Block als Ziel (Beacon, Ei): der Block selbst verdeckt sich nicht. */
	public static boolean block(BlockPos pos) {
		return check(pos.asLong(), new AABB(pos), pos, () -> "Block " + pos.toShortString());
	}

	public static void clear() {
		cache.clear();
	}

	private static boolean check(Object key, AABB box, BlockPos ignore, java.util.function.Supplier<String> label) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return false;
		long now = System.currentTimeMillis();
		Entry c = cache.computeIfAbsent(key, k -> new Entry());
		if (now - c.checked >= CHECK_MS) {
			c.checked = now;
			if (visibleNow(mc.level, mc.player.getEyePosition(), box, ignore, c)) c.seen = now;
			if (cache.size() > 512) cache.values().removeIf(v -> now - v.checked > 10_000);
		}
		boolean shown = now - c.seen <= HOLD_MS;
		if (c.shown == null || c.shown != shown) {
			c.shown = shown;
			if (SlayerConfig.get(SlayerOptions.DEBUG)) {
				HypixelSlayer.LOGGER.info("[Sicht] {} {} ({} Blöcke{})", label.get(), shown ? "sichtbar" : "verdeckt",
						String.format(Locale.ROOT, "%.1f", c.dist), shown || c.reason.isEmpty() ? "" : ", " + c.reason);
			}
		}
		return shown;
	}

	private static boolean visibleNow(Level level, Vec3 eye, AABB box, BlockPos ignore, Entry c) {
		Vec3 center = box.getCenter();
		c.dist = eye.distanceTo(center);
		if (c.dist > MAX_DIST) {
			c.reason = "zu weit";
			return false;
		}
		double ix = Math.min(0.1, box.getXsize() / 4), iy = Math.min(0.1, box.getYsize() / 4), iz = Math.min(0.1, box.getZsize() / 4);
		double cy = center.y;
		Vec3[] points = {
				center,
				new Vec3(center.x, box.maxY - iy, center.z),
				new Vec3(center.x, box.minY + iy, center.z),
				new Vec3(box.minX + ix, cy, box.minZ + iz),
				new Vec3(box.maxX - ix, cy, box.minZ + iz),
				new Vec3(box.minX + ix, cy, box.maxZ - iz),
				new Vec3(box.maxX - ix, cy, box.maxZ - iz),
		};
		BlockPos firstBlocker = null;
		for (Vec3 p : points) {
			BlockPos hit = blocker(level, eye, p, ignore);
			if (hit == null) {
				c.reason = "";
				return true;
			}
			if (firstBlocker == null) firstBlocker = hit;
		}
		c.reason = "verdeckt durch " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(firstBlocker).getBlock()).getPath()
				+ " bei " + firstBlocker.toShortString();
		return false;
	}

	/** Erster undurchsichtiger Block zwischen a und b, oder null = freie Sicht. */
	private static BlockPos blocker(Level level, Vec3 a, Vec3 b, BlockPos ignore) {
		return BlockGetter.traverseBlocks(a, b, level, (lvl, pos) -> {
			if (ignore != null && pos.equals(ignore)) return null;
			BlockState state = lvl.getBlockState(pos);
			if (!state.canOcclude()) return null;
			return state.getShape(lvl, pos).clip(a, b, pos) != null ? pos.immutable() : null;
		}, lvl -> null);
	}
}
