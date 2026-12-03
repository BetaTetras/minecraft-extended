package com.mcextended.client;

import com.mcextended.enchant.Liftoff;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;

/** Envol : accroupi au sol une seconde, puis saut ; les élytres s'ouvrent tout en haut. */
final class LiftoffClient {
	private static int crouched;
	private static boolean wasDown;
	/** Ticks écoulés depuis le décollage, ou -1 si on ne monte pas. */
	private static int rising = -1;

	private LiftoffClient() {
	}

	static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(LiftoffClient::tick);
		ClientPlayNetworking.registerGlobalReceiver(Liftoff.Launched.TYPE, (payload, context) -> rising = 0);
	}

	private static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		boolean down = client.screen == null && client.options.keyJump.isDown();
		boolean pressed = down && !wasDown;
		wasDown = down;
		if (player == null) {
			rising = -1;
			return;
		}
		if (rising >= 0) {
			openAtTop(player);
		}
		if (client.screen != null || !client.options.keyShift.isDown() || !player.onGround() || !Liftoff.isReady(player)) {
			// Le saut peut être lu juste après avoir quitté le sol : on le prend avant de remettre à zéro.
			if (!(pressed && crouched >= Liftoff.CROUCH_TICKS)) {
				crouched = 0;
				return;
			}
		}
		if (pressed && crouched >= Liftoff.CROUCH_TICKS) {
			crouched = 0;
			ClientPlayNetworking.send(new Liftoff.Request());
		} else if (++crouched == Liftoff.CROUCH_TICKS) {
			// Prêt à décoller : un petit son, sans texte à l'écran.
			player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.6F, 1.2F);
		}
	}

	private static void openAtTop(LocalPlayer player) {
		rising++;
		if (rising > 5 && player.getDeltaMovement().y <= 0.1) {
			rising = -1;
			if (player.tryToStartFallFlying()) {
				player.connection.send(new ServerboundPlayerCommandPacket(player,
						ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
			}
		} else if (rising > 100) {
			rising = -1;
		}
	}
}
