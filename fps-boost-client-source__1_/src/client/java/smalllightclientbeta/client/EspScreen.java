package smalllightclientbeta.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

/** Basit ayar menüsü (Sağ Shift). */
public final class EspScreen extends Screen {
	public EspScreen() {
		super(Component.literal("Fps Boost Client"));
	}

	private static String onOff(String label, boolean on) { return label + (on ? " [ON]" : " [OFF]"); }
	private static String hex(int ci) { return String.format("Color #%06X", EspConfig.color(ci)); }

	private void row(int y, String label, BooleanSupplier on, Runnable toggle, IntSupplier ci, Runnable nextColor) {
		int left = this.width / 2 - 155;
		this.addRenderableWidget(Button.builder(Component.literal(onOff(label, on.getAsBoolean())), b -> {
			toggle.run();
			b.setMessage(Component.literal(onOff(label, on.getAsBoolean())));
			EspConfig.save();
		}).pos(left, y).size(190, 20).build());
		if (ci != null) {
			this.addRenderableWidget(Button.builder(Component.literal(hex(ci.getAsInt())), b -> {
				nextColor.run();
				b.setMessage(Component.literal(hex(ci.getAsInt())));
				EspConfig.save();
			}).pos(left + 195, y).size(115, 20).build());
		}
	}

	@Override
	protected void init() {
		int y = 24;
		for (int i = 0; i < EspConfig.block.length; i++) {
			final int k = i;
			row(y, EspConfig.NAMES[i], () -> EspConfig.block[k], () -> EspConfig.block[k] = !EspConfig.block[k],
				() -> EspConfig.blockCi[k], () -> EspConfig.blockCi[k] = (EspConfig.blockCi[k] + 1) % EspConfig.COLORS.length);
			y += 24;
		}
		row(y, "Player ESP", () -> EspConfig.player, () -> EspConfig.player = !EspConfig.player,
			() -> EspConfig.playerCi, () -> EspConfig.playerCi = (EspConfig.playerCi + 1) % EspConfig.COLORS.length);
		y += 24;
		row(y, "Loot ESP", () -> EspConfig.loot, () -> EspConfig.loot = !EspConfig.loot,
			() -> EspConfig.lootCi, () -> EspConfig.lootCi = (EspConfig.lootCi + 1) % EspConfig.COLORS.length);
		y += 24;
		row(y, "Tracers", () -> EspConfig.tracers, () -> EspConfig.tracers = !EspConfig.tracers, null, null);
		int left = this.width / 2 - 155;
		this.addRenderableWidget(Button.builder(Component.literal("Opacity " + EspConfig.tracerAlpha), b -> {
			EspConfig.tracerAlpha = EspConfig.tracerAlpha >= 255 ? 30 : Math.min(255, EspConfig.tracerAlpha + 25);
			b.setMessage(Component.literal("Opacity " + EspConfig.tracerAlpha));
			EspConfig.save();
		}).pos(left + 195, y).size(115, 20).build());
		y += 30;
		this.addRenderableWidget(Button.builder(Component.literal("Close"), b -> this.onClose())
			.pos(this.width / 2 - 60, y).size(120, 20).build());
	}
}
