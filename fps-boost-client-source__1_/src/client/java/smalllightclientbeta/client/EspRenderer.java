package smalllightclientbeta.client;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Çizim, oyunun kendi render olayında (BEFORE_GIZMOS) yapılır: kamera/fare o karenin KESİN değerleridir,
 * bu yüzden şeritler crosshair'e kilitli kalır (JS sürümündeki gecikme burada yok).
 */
final class EspRenderer {
	private EspRenderer() { }

	private static int argb(int rgb) { return 0xFF000000 | rgb; }

	static void render(LevelRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;

		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.levelState().cameraRenderState.pos;
		Entity ce = mc.getCameraEntity();
		if (ce == null) ce = mc.player;
		Vec3 fwd = ce.getViewVector(pt);
		if (mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT) fwd = fwd.scale(-1.0);
		Vec3 start = cam.add(fwd.scale(0.6)); // tam crosshair'in önü
		int ta = EspConfig.tracerAlpha << 24;

		// ---- bloklar (sınırsız) ----
		EspScanner.Hit[] hits = EspScanner.INSTANCE.snapshot();
		GizmoStyle[] styles = new GizmoStyle[EspConfig.block.length];
		for (int i = 0; i < styles.length; i++) styles[i] = GizmoStyle.stroke(argb(EspConfig.color(EspConfig.blockCi[i])), 2.0f);
		for (EspScanner.Hit h : hits) {
			if (!EspConfig.block[h.cat]) continue;
			Gizmos.cuboid(h.box, styles[h.cat]).setAlwaysOnTop();
			if (EspConfig.tracers) Gizmos.line(start, h.center, ta | EspConfig.color(EspConfig.blockCi[h.cat])).setAlwaysOnTop();
		}

		// ---- oyuncu / loot ----
		if (EspConfig.player || EspConfig.loot) {
			GizmoStyle ps = GizmoStyle.stroke(argb(EspConfig.color(EspConfig.playerCi)), 2.0f);
			GizmoStyle ls = GizmoStyle.stroke(argb(EspConfig.color(EspConfig.lootCi)), 2.0f);
			for (Entity e : level.entitiesForRendering()) {
				if (e == mc.player) continue;
				boolean isPlayer = e instanceof Player, isItem = e instanceof ItemEntity;
				if (!(isPlayer && EspConfig.player) && !(isItem && EspConfig.loot)) continue;
				Vec3 p = e.getPosition(pt);
				double w = Math.max(e.getBbWidth(), 0.3) / 2.0, hgt = Math.max(e.getBbHeight(), 0.3);
				AABB box = new AABB(p.x - w, p.y, p.z - w, p.x + w, p.y + hgt, p.z + w);
				int rgb = EspConfig.color(isPlayer ? EspConfig.playerCi : EspConfig.lootCi);
				Gizmos.cuboid(box, isPlayer ? ps : ls).setAlwaysOnTop();
				if (EspConfig.tracers) Gizmos.line(start, new Vec3(p.x, p.y + hgt / 2.0, p.z), ta | rgb).setAlwaysOnTop();
			}
		}
	}
}
