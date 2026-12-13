package de.melonengolemm.chatmacros;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ChatMacrosClient implements ClientModInitializer {
	public static final String MOD_ID = "chatmacros";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static final KeyMapping.Category CATEGORY =
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

	private static KeyMapping openKey;

	public static KeyMapping openKey() {
		return openKey;
	}

	@Override
	public void onInitializeClient() {
		MacroConfig.load();

		// Taste unter Optionen -> Steuerung -> Tastenbelegung -> "Chat Macros" einstellbar.
		openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.chatmacros.open", InputConstants.KEY_K, CATEGORY));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openKey.consumeClick()) {
				if (client.gui.screen() == null && client.player != null) {
					client.gui.setScreen(new MacroScreen());
				}
			}
			MacroManager.tick(client);
		});

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> MacroManager.onDisconnect());

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "overlay"),
				(graphics, deltaTracker) -> MacroOverlay.render(graphics));
	}
}
