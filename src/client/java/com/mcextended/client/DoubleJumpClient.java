package com.mcextended.client;

import com.mcextended.enchant.DoubleJump;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/** Bourrasque : un nouvel appui sur la touche de saut en l'air donne un second saut. */
final class DoubleJumpClient {
	private static boolean wasDown;
	private static boolean used;

	private DoubleJumpClient() {
	}

	static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(DoubleJumpClient::tick);
	}

	private static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		boolean down = client.screen == null && client.options.keyJump.isDown();
		boolean pressed = down && !wasDown;
		wasDown = down;
		if (player == null) {
			return;
		}
		if (player.onGround() || player.isInWater() || player.isInLava() || player.onClimbable()) {
			used = false;
			return;
		}
		// Pas de second saut en vol (créatif, élytres) ni assis sur une monture.
		if (pressed && !used && DoubleJump.has(player) && !player.getAbilities().mayfly && !player.isPassenger()
				&& !player.isFallFlying()
				&& !LivingEntity.canGlideUsing(player.getItemBySlot(EquipmentSlot.CHEST), EquipmentSlot.CHEST)) {
			used = true;
			player.jumpFromGround();
			ClientPlayNetworking.send(new DoubleJump.Payload());
		}
	}
}
