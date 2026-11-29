package com.mcextended.client;

import com.mcextended.enchant.RubyEnchanting;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;

/** Point d'entrée côté client : les fenêtres (et plus tard le HUD, les touches…). */
public class MinecraftExtendedClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(RubyEnchanting.MENU, EnchantmentScreen::new);
		DoubleJumpClient.register();
		NightOwlClient.register();
		LiftoffClient.register();
		ChargedStrikeClient.register();
		CooldownDisplay.register();
	}
}
