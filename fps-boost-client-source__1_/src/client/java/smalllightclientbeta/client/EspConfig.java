package smalllightclientbeta.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Ayarlar (bellekte + config/fps-boost-client.properties dosyasında saklanır). */
public final class EspConfig {
	public static final String[] NAMES = {"Chest ESP", "Shulker ESP", "Sponge ESP", "Anchor ESP", "Spawner ESP", "Ores ESP"};
	public static final int CHEST = 0, SHULKER = 1, SPONGE = 2, ANCHOR = 3, SPAWNER = 4, ORE = 5;
	public static final int[] COLORS = {0xFF3333, 0x33FF33, 0x3399FF, 0xFFFF33, 0xFF9900, 0xAA44FF, 0x33FFFF, 0xFFFFFF};

	public static final boolean[] block = new boolean[6];
	public static final int[] blockCi = {3, 5, 3, 1, 2, 4};
	public static boolean player = false, loot = false, tracers = true;
	public static int playerCi = 0, lootCi = 4;
	public static int tracerAlpha = 160; // 0-255

	private EspConfig() { }

	public static int color(int ci) { return COLORS[Math.floorMod(ci, COLORS.length)]; }

	private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("fps-boost-client.properties"); }

	public static void load() {
		try {
			Path f = file();
			if (!Files.exists(f)) return;
			Properties p = new Properties();
			try (InputStream in = Files.newInputStream(f)) { p.load(in); }
			for (int i = 0; i < block.length; i++) {
				block[i] = Boolean.parseBoolean(p.getProperty("block" + i, "false"));
				blockCi[i] = Integer.parseInt(p.getProperty("blockCi" + i, String.valueOf(blockCi[i])));
			}
			player = Boolean.parseBoolean(p.getProperty("player", "false"));
			loot = Boolean.parseBoolean(p.getProperty("loot", "false"));
			tracers = Boolean.parseBoolean(p.getProperty("tracers", "true"));
			playerCi = Integer.parseInt(p.getProperty("playerCi", "0"));
			lootCi = Integer.parseInt(p.getProperty("lootCi", "4"));
			tracerAlpha = Integer.parseInt(p.getProperty("tracerAlpha", "160"));
		} catch (Exception ignored) { }
	}

	public static void save() {
		try {
			Properties p = new Properties();
			for (int i = 0; i < block.length; i++) {
				p.setProperty("block" + i, String.valueOf(block[i]));
				p.setProperty("blockCi" + i, String.valueOf(blockCi[i]));
			}
			p.setProperty("player", String.valueOf(player));
			p.setProperty("loot", String.valueOf(loot));
			p.setProperty("tracers", String.valueOf(tracers));
			p.setProperty("playerCi", String.valueOf(playerCi));
			p.setProperty("lootCi", String.valueOf(lootCi));
			p.setProperty("tracerAlpha", String.valueOf(tracerAlpha));
			try (OutputStream out = Files.newOutputStream(file())) { p.store(out, "Fps Boost Client By SmallLighT"); }
		} catch (Exception ignored) { }
	}
}
