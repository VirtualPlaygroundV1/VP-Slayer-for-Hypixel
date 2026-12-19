package io.github.virtualplaygroundv1.hypixelslayer.client.bosshelp;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Sichtprüfung für Markierungen in der Welt (Modrinth Regel: nichts durch undurchsichtige Blöcke zeigen).
 * Ein Ziel gilt als sichtbar, wenn von deinen Augen aus mindestens einer von mehreren Punkten (Mitte, oben, unten, vier Seiten)
 * ohne undurchsichtigen Block dazwischen erreichbar ist. Das Blickfeld zählt bewusst nicht: auch Ziele hinter dir gelten als sichtbar.
 * Durchsichtige Blöcke (Glas, Laub …) blockieren nicht. Nach Sichtverlust bleibt das Ziel noch kurz sichtbar, damit nichts flackert.
 */
public final class Sight {
	private Sight() {}

	/** Weiter weg wird nichts markiert. */
	private static final double MAX_DIST = 64;
	/** So lange (ms) bleibt ein Ziel nach Sichtverlust noch sichtbar. */
	private static final long HOLD_MS = 250;
	/** Höchstens so oft (ms) wird pro Ziel neu geprüft. */
	private static final long CHECK_MS = 50;

	/** Ziel → {letzte Prüfung, zuletzt gesehen} in ms. */
	private static final Map<Object, long[]> cache = new HashMap<>();

	public static boolean entity(Entity e) {
		return check(e.getId(), e.getBoundingBox(), null);
	}

	public static boolean box(Object key, AABB box) {
		return check(key, box, null);
	}

	/** Ein Block als Ziel (Beacon, Ei): der Block selbst verdeckt sich nicht. */
	public static boolean block(BlockPos pos) {
		return check(pos.asLong(), new AABB(pos), pos);
	}

	public static void clear() {
		cache.clear();
	}

	private static boolean check(Object key, AABB box, BlockPos ignore) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return false;
		long now = System.currentTimeMillis();
		long[] c = cache.computeIfAbsent(key, k -> new long[]{0, 0});
		if (now - c[0] >= CHECK_MS) {
			c[0] = now;
			if (visibleNow(mc.level, mc.player.getEyePosition(), box, ignore)) c[1] = now;
			if (cache.size() > 512) cache.values().removeIf(v -> now - v[0] > 10_000);
		}
		return now - c[1] <= HOLD_MS;
	}

	private static boolean visibleNow(Level level, Vec3 eye, AABB box, BlockPos ignore) {
		Vec3 center = box.getCenter();
		if (eye.distanceTo(center) > MAX_DIST) return false;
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
		for (Vec3 p : points) {
			if (!blocked(level, eye, p, ignore)) return true;
		}
		return false;
	}

	/** Liegt zwischen a und b ein undurchsichtiger Block? */
	private static boolean blocked(Level level, Vec3 a, Vec3 b, BlockPos ignore) {
		return BlockGetter.traverseBlocks(a, b, level, (lvl, pos) -> {
			if (ignore != null && pos.equals(ignore)) return null;
			BlockState state = lvl.getBlockState(pos);
			if (!state.canOcclude()) return null;
			return state.getShape(lvl, pos).clip(a, b, pos) != null ? Boolean.TRUE : null;
		}, lvl -> Boolean.FALSE);
	}
}
