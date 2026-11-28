package smalllightclientbeta.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/** Fps Boost Client By SmallLighT */
public class SmallLighTClientBetaClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EspConfig.load();

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("smalllight-client-beta", "main"));
		KeyMapping openMenu = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.smalllight-client-beta.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (openMenu.consumeClick()) {
				mc.gui.setScreen(new EspScreen());
			}
			EspScanner.INSTANCE.tick(mc);
		});

		LevelRenderEvents.BEFORE_GIZMOS.register(EspRenderer::render);
	}
}
