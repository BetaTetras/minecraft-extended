package com.mcextended.client;

import com.mcextended.enchant.Liftoff;
import com.mcextended.enchant.MegaJump;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** Méga saut : accroupi au sol 3 s (petites particules, puis un son et un message), puis saut. */
final class MegaJumpClient {
	private static int crouched;
	private static boolean wasDown;

	private MegaJumpClient() {
	}

	static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(MegaJumpClient::tick);
	}

	private static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		boolean down = client.screen == null && client.options.keyJump.isDown();
		boolean pressed = down && !wasDown;
		wasDown = down;
		if (player == null) {
			crouched = 0;
			return;
		}
		boolean charged = crouched >= MegaJump.CROUCH_TICKS;
		// Envol des élytres passe en premier s'il est prêt (les deux se chargent accroupi).
		if (client.screen != null || !client.options.keyShift.isDown() || !player.onGround() || !MegaJump.isReady(player)
				|| player.isPassenger() || player.isInWater() || player.getAbilities().flying || Liftoff.isReady(player)) {
			crouched = 0;
			return;
		}
		if (pressed && charged) {
			crouched = 0;
			// Le saut normal de ce tick garde la plus grande des deux vitesses.
			Vec3 motion = player.getDeltaMovement();
			player.setDeltaMovement(motion.x, MegaJump.speed(player), motion.z);
			ClientPlayNetworking.send(new MegaJump.Request());
			return;
		}
		crouched++;
		if (crouched < MegaJump.CROUCH_TICKS && crouched % 5 == 0) {
			// La charge monte : de plus en plus de particules aux pieds.
			for (int i = 0; i < 1 + crouched / 20; i++) {
				client.level.addParticle(ParticleTypes.POOF, player.getX() + (Math.random() - 0.5) * 0.8, player.getY() + 0.1,
						player.getZ() + (Math.random() - 0.5) * 0.8, 0.0, 0.02, 0.0);
			}
		} else if (crouched == MegaJump.CROUCH_TICKS) {
			player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.6F, 1.6F);
			player.displayClientMessage(Component.translatable("message.mcextended.mega_jump_ready"), true);
		}
	}
}
