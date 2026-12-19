package io.github.virtualplaygroundv1.hypixelslayer.client.bosshelp;

import io.github.virtualplaygroundv1.hypixelslayer.HypixelSlayer;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerConfig;
import io.github.virtualplaygroundv1.hypixelslayer.client.config.SlayerOptions;
import io.github.virtualplaygroundv1.hypixelslayer.client.slayer.RngMeter;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Debug für die Kampfvorschau: das genaue Aussehen der Slayer Waffen aus deinem Inventar ins Log ("[Waffe] ..."), damit der
 * Spieler in der Vorschau dieselben Waffen hält wie bei Hypixel. Jede Waffe wird bei jeder Änderung (z. B. Dolchmodus) neu geschrieben.
 */
public final class WeaponLog {
	private WeaponLog() {}

	/** Namen (Teile), nach denen im Inventar gesucht wird. */
	private static final String[] WATCH = {"of the Shredded", "Scorpion Foil", "Mosquito Shortbow", "Pooch Sword", "Terminator",
			"Atomsplit Katana", "Pyrochaos Dagger", "Deathripper Dagger", "Ragnarok", "Hyperion", "Florid Zombie Sword",
			"Reaper Scythe", "Overflux Power Orb"};

	/** Inventarplatz → zuletzt geschriebene Zeile. */
	private static final Map<Integer, String> logged = new HashMap<>();
	private static int ticks;

	public static void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !SlayerConfig.get(SlayerOptions.DEBUG) || ++ticks % 20 != 0) return;
		var inv = mc.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty()) continue;
			String name = s.getHoverName().getString();
			boolean watched = false;
			for (String w : WATCH) watched |= name.contains(w);
			if (!watched) continue;
			String line = describe(s);
			if (line.equals(logged.put(i, line))) continue;
			HypixelSlayer.LOGGER.info("[Waffe] Platz {}: {}", i, line);
		}
	}

	private static String describe(ItemStack s) {
		StringBuilder b = new StringBuilder("'").append(s.getHoverName().getString()).append("' Item=")
				.append(BuiltInRegistries.ITEM.getKey(s.getItem()).getPath());
		var model = s.get(DataComponents.ITEM_MODEL);
		if (model != null) b.append(" Modell=").append(model);
		var cmd = s.get(DataComponents.CUSTOM_MODEL_DATA);
		if (cmd != null) b.append(" ModellDaten=").append(cmd);
		if (s.hasFoil()) b.append(" glänzt");
		var dye = s.get(DataComponents.DYED_COLOR);
		if (dye != null) b.append(String.format(Locale.ROOT, " Farbe=#%06X", dye.rgb() & 0xFFFFFF));
		var profile = s.get(DataComponents.PROFILE);
		if (profile != null) {
			for (com.mojang.authlib.properties.Property p : profile.partialProfile().properties().get("textures")) b.append(" Textur=").append(p.value());
		}
		for (String l : RngMeter.loreLines(s)) {
			if (l.trim().startsWith("Attuned:")) b.append(" Modus=").append(l.trim().substring(8).trim());
		}
		return b.toString();
	}
}
