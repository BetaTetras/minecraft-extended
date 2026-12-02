package com.mcextended.client;

import com.mcextended.enchant.NightOwl;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/** Nyctalope : la touche (N par défaut, modifiable dans les commandes) allume ou éteint la vision. */
final class NightOwlClient {
	private NightOwlClient() {
	}

	static void register() {
		KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.mcextended.night_vision",
				InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, KeyMapping.Category.GAMEPLAY));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (key.consumeClick()) {
				if (client.player != null) {
					ClientPlayNetworking.send(new NightOwl.Payload());
				}
			}
		});
	}
}
