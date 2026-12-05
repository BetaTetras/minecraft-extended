package com.mcextended.client;

import com.mcextended.reinforce.SecretPowers;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Les secrets qui déplacent le joueur, appliqués chez lui comme le vol avec des fusées :
 * <ul>
 *   <li>Aile d'ange (élytres) : en vol plané, maintenir la touche « avancer » pousse comme une fusée sans fin ;</li>
 *   <li>Propulseur (bottes) : en l'air, maintenir « sauter » fait monter (3 s de vol, rechargé en touchant le sol).
 *       La poussée ne démarre qu'après quelques ticks en l'air, pour qu'un saut normal, Bourrasque (nouvel appui en
 *       l'air) et Méga saut (jamais freiné) marchent comme avant.</li>
 * </ul>
 */
final class SecretPowersClient {
	/** Ticks en l'air avant que le Propulseur puisse pousser. */
	static final int JETPACK_DELAY = 6;

	private static int fuel = SecretPowers.JETPACK_TICKS;
	private static int airTicks;

	private SecretPowersClient() {
	}

	static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(SecretPowersClient::tick);
	}

	/** Carburant restant du Propulseur, en ticks (tests). */
	static int fuel() {
		return fuel;
	}

	private static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null) {
			return;
		}
		boolean free = client.screen == null;
		if (player.isFallFlying() && free && client.options.keyUp.isDown() && SecretPowers.hasAngelWing(player)) {
			SecretPowers.angelBoost(player);
			ClientPlayNetworking.send(new SecretPowers.Boost());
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
