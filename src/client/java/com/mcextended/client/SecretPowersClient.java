package com.mcextended.client;

import com.mcextended.reinforce.SecretPowers;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

/**
 * Les secrets qui déplacent le joueur, appliqués chez lui comme le vol avec des fusées :
 * <ul>
 *   <li>Aile d'ange (élytres) : en vol plané, maintenir « avancer » pousse comme une fusée sans fin, maintenir
 *       « reculer » freine doucement ;</li>
 *   <li>Propulseur (bottes) : en l'air, maintenir « sauter » fait monter (3 s de vol, rechargé en touchant le sol).
 *       La poussée ne démarre qu'après quelques ticks en l'air, pour qu'un saut normal, Bourrasque (nouvel appui en
 *       l'air) et Méga saut (jamais freiné) marchent comme avant. Le temps de vol restant s'affiche en barre rouge à
 *       la place de la barre d'XP tant que la réserve n'est pas pleine.</li>
 * </ul>
 */
public final class SecretPowersClient {
	/** Ticks en l'air avant que le Propulseur puisse pousser. */
	static final int JETPACK_DELAY = 6;

	private static int fuel = SecretPowers.JETPACK_TICKS;
	private static int airTicks;

	private SecretPowersClient() {
	}

	static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(SecretPowersClient::tick);
		HudElementRegistry.replaceElement(VanillaHudElements.INFO_BAR, vanilla -> (graphics, delta) -> {
			if (showsJetpackBar()) {
				renderJetpackBar(graphics);
			} else {
				vanilla.render(graphics, delta);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.EXPERIENCE_LEVEL, vanilla -> (graphics, delta) -> {
			if (!showsJetpackBar()) {
				vanilla.render(graphics, delta);
			}
		});
	}

	/** Carburant restant du Propulseur, en ticks (tests). */
	public static int fuel() {
		return fuel;
	}

	/** La barre rouge du Propulseur remplace-t-elle la barre d'XP ? (bottes portées et réserve pas pleine) */
	public static boolean showsJetpackBar() {
		Minecraft client = Minecraft.getInstance();
		return client.player != null && fuel < SecretPowers.JETPACK_TICKS && SecretPowers.hasJetpack(client.player)
				&& !client.player.isSpectator() && !client.options.hideGui;
	}

	/** Au même endroit que la barre d'XP (182 × 5), qui se vide au fil des 3 s de vol. */
	private static void renderJetpackBar(GuiGraphics graphics) {
		int left = graphics.guiWidth() / 2 - 91;
		int top = graphics.guiHeight() - 29;
		int filled = Math.round(182.0F * fuel / SecretPowers.JETPACK_TICKS);
		graphics.fill(left - 1, top - 1, left + 183, top + 6, 0xFF1A0505);
		graphics.fill(left, top, left + 182, top + 5, 0xFF4A1010);
		if (filled > 0) {
			graphics.fill(left, top, left + filled, top + 5, 0xFFD42020);
			graphics.fill(left, top, left + filled, top + 1, 0xFFFF6A5A);
		}
	}

	private static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null) {
			return;
		}
		boolean free = client.screen == null;
		if (player.isFallFlying() && free && SecretPowers.hasAngelWing(player)) {
			if (client.options.keyUp.isDown()) {
				SecretPowers.angelBoost(player);
				ClientPlayNetworking.send(new SecretPowers.Boost());
			} else if (client.options.keyDown.isDown()) {
				SecretPowers.angelBrake(player);
			}
		}
		if (player.onGround()) {
			fuel = SecretPowers.JETPACK_TICKS;
			airTicks = 0;
			return;
		}
		if (player.isInWater() || player.isInLava() || player.onClimbable()) {
			airTicks = 0;
			return;
		}
		airTicks++;
		if (free && client.options.keyJump.isDown() && airTicks >= JETPACK_DELAY && fuel > 0 && SecretPowers.hasJetpack(player)
				&& !player.isFallFlying() && !player.getAbilities().flying && !player.isPassenger()
				&& SecretPowers.jetpackThrust(player)) {
			fuel--;
			ClientPlayNetworking.send(new SecretPowers.Thrust());
		}
	}
}
