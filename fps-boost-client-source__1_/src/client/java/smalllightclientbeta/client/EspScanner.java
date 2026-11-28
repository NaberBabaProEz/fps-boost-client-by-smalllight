package smalllightclientbeta.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.function.Predicate;

/**
 * SINIRSIZ blok tarayıcı: yüklü TÜM chunk'lar, dünyanın tüm yüksekliği.
 * Ana thread'de, her tick'te küçük bir zaman bütçesiyle çalışır (thread sorunu yok). Yakın chunk'tan uzağa doğru taranır.
 */
final class EspScanner {
	static final EspScanner INSTANCE = new EspScanner();

	static final class ChunkRes {
		final ArrayList<Hit> hits = new ArrayList<>();
		int hash;
	}

	static final class Hit {
		final BlockPos pos;
		final int cat;
		final AABB box;
		final Vec3 center;
		final ChunkRes owner;

		Hit(BlockPos pos, int cat, ChunkRes owner) {
			this.pos = pos;
			this.cat = cat;
			this.owner = owner;
			this.box = new AABB(pos);
			this.center = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
		}
	}

	private static final Hit[] NONE = new Hit[0];

	private final HashMap<Long, ChunkRes> map = new HashMap<>();
	private final IdentityHashMap<Block, Integer> cache = new IdentityHashMap<>();
	private final Predicate<BlockState> wanted = st -> {
		int c = classify(st);
		return c >= 0 && EspConfig.block[c];
	};

	private int[] ocx = new int[0], ocz = new int[0];
	private int idx = 0, verifyPtr = 0;
	private long sweepAt = 0, pubAt = 0;
	private String sig = "";
	private boolean dirty = false;
	private ClientLevel lastLevel = null;
	private volatile Hit[] snapshot = NONE;

	private EspScanner() { }

	Hit[] snapshot() { return snapshot; }

	private static long key(int cx, int cz) { return ((long) cx << 32) ^ (cz & 0xffffffffL); }

	/** 0 chest, 1 shulker, 2 sponge, 3 anchor, 4 spawner, 5 ore, -1 ilgisiz */
	int classify(BlockState st) {
		Block b = st.getBlock();
		Integer c = cache.get(b);
		if (c != null) return c;
		int r = -1;
		if (b instanceof ChestBlock || b instanceof BarrelBlock || b instanceof EnderChestBlock) r = EspConfig.CHEST;
		else if (b instanceof ShulkerBoxBlock) r = EspConfig.SHULKER;
		else if (b == Blocks.SPONGE || b == Blocks.WET_SPONGE) r = EspConfig.SPONGE;
		else if (b == Blocks.RESPAWN_ANCHOR) r = EspConfig.ANCHOR;
		else if (b == Blocks.SPAWNER) r = EspConfig.SPAWNER;
		else {
			String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
			if (path.endsWith("_ore") || path.equals("ancient_debris")) r = EspConfig.ORE;
		}
		cache.put(b, r);
		return r;
	}

	private void reset() {
		map.clear();
		order(new int[0], new int[0]);
		snapshot = NONE;
		dirty = false;
		sig = "";
		sweepAt = 0;
	}

	private void order(int[] x, int[] z) { ocx = x; ocz = z; idx = 0; }

	private String sigOf() {
		StringBuilder sb = new StringBuilder();
		for (boolean b : EspConfig.block) sb.append(b ? '1' : '0');
		return sb.toString();
	}

	void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		LocalPlayer me = mc.player;
		if (level == null || me == null) { if (lastLevel != null) { reset(); lastLevel = null; } return; }
		if (level != lastLevel) { reset(); lastLevel = level; }

		boolean any = false;
		for (boolean b : EspConfig.block) any |= b;
		if (!any) { if (!map.isEmpty() || snapshot.length > 0) reset(); return; }

		String s = sigOf();
		if (!s.equals(sig)) { sig = s; map.clear(); order(new int[0], new int[0]); sweepAt = 0; dirty = true; }

		long now = System.currentTimeMillis();
		if (idx >= ocx.length) {
			if (now - sweepAt < 1500) { verify(level); publish(now); return; }
			startSweep(mc, level, me);
		}
		long t0 = System.nanoTime();
		while (idx < ocx.length) {
			scanChunk(level, ocx[idx], ocz[idx]);
			idx++;
			if (System.nanoTime() - t0 > 6_000_000L) break;
		}
		if (idx >= ocx.length) sweepAt = now;
		verify(level);
		publish(now);
	}

	private void startSweep(Minecraft mc, ClientLevel level, LocalPlayer me) {
		int rd = mc.options.renderDistance().get() + 1;
		BlockPos bp = me.blockPosition();
		int pcx = bp.getX() >> 4, pcz = bp.getZ() >> 4;
		ArrayList<int[]> list = new ArrayList<>();
		for (int dx = -rd; dx <= rd; dx++) {
			for (int dz = -rd; dz <= rd; dz++) {
				if (level.hasChunk(pcx + dx, pcz + dz)) list.add(new int[]{pcx + dx, pcz + dz, dx * dx + dz * dz});
			}
		}
		list.sort((a, b) -> Integer.compare(a[2], b[2]));
		int[] x = new int[list.size()], z = new int[list.size()];
		HashSet<Long> keep = new HashSet<>();
		for (int i = 0; i < x.length; i++) { x[i] = list.get(i)[0]; z[i] = list.get(i)[1]; keep.add(key(x[i], z[i])); }
		if (map.keySet().removeIf(k -> !keep.contains(k))) dirty = true;
		order(x, z);
	}

	private void scanChunk(ClientLevel level, int cx, int cz) {
		long k = key(cx, cz);
		if (!level.hasChunk(cx, cz)) { if (map.remove(k) != null) dirty = true; return; }
		LevelChunk chunk = level.getChunk(cx, cz);
		ChunkRes res = new ChunkRes();
		LevelChunkSection[] secs = chunk.getSections();
		int minSec = chunk.getMinSectionY();
		int h = 0;
		for (int i = 0; i < secs.length; i++) {
			LevelChunkSection sec = secs[i];
			if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(wanted)) continue;
			int by = (minSec + i) << 4;
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						int c = classify(sec.getBlockState(x, y, z));
						if (c < 0 || !EspConfig.block[c]) continue;
						BlockPos p = new BlockPos((cx << 4) + x, by + y, (cz << 4) + z);
						res.hits.add(new Hit(p, c, res));
						h = h * 31 + (int) p.asLong();
					}
				}
			}
		}
		res.hash = h * 31 + res.hits.size();
		ChunkRes old = map.get(k);
		if (old == null || old.hash != res.hash) {
			if (old != null || !res.hits.isEmpty()) { map.put(k, res); dirty = true; }
		}
	}

	/** Kırılan / değişen blokları tick başına 64 adet kontrol eder (hayalet kutu kalmasın). */
	private void verify(ClientLevel level) {
		Hit[] snap = snapshot;
		if (snap.length == 0) return;
		for (int n = 0; n < 64; n++) {
			if (verifyPtr >= snap.length) verifyPtr = 0;
			Hit h = snap[verifyPtr++];
			int c = classify(level.getBlockState(h.pos));
			if (c != h.cat || !EspConfig.block[c]) {
				if (h.owner.hits.remove(h)) { h.owner.hash = -1; dirty = true; }
			}
		}
	}

	private void publish(long now) {
		if (!dirty || now - pubAt < 150) return;
		pubAt = now;
		dirty = false;
		int total = 0;
		for (ChunkRes r : map.values()) total += r.hits.size();
		Hit[] out = new Hit[total];
		int i = 0;
		for (ChunkRes r : map.values()) for (Hit h : r.hits) out[i++] = h;
		snapshot = out;
		if (verifyPtr >= out.length) verifyPtr = 0;
	}
}
