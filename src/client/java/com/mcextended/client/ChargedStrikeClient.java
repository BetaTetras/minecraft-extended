package com.mcextended.client;

import com.mcextended.enchant.ChargedStrike;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Chargement : clic droit maintenu pour charger, le coup part au relâchement. Les coffres, portes et
 * villageois gardent la priorité sur le clic droit.
 */
public final class ChargedStrikeClient {
	/** Vitesse à laquelle l'arme remonte, par tick (complètement en 0,2 s). */
	private static final float RAISE_PER_TICK = 0.25F;

	private static boolean charging;
	private static boolean cancelled;
	private static int ticks;
	private static ItemStack weapon = ItemStack.EMPTY;
	/** Hauteur de l'arme affichée (0 à 1), au tick précédent et à ce tick, pour un mouvement fluide. */
	private static float lastDrop;
	private static float drop;

	private ChargedStrikeClient() {
	}

	static void register() {
		UseItemCallback.EVENT.register((player, level, hand) -> level.isClientSide() && press(player, hand)
				? InteractionResult.CONSUME : InteractionResult.PASS);
		ClientTickEvents.END_CLIENT_TICK.register(ChargedStrikeClient::tick);
		ClientPlayNetworking.registerGlobalReceiver(ChargedStrike.Cancelled.TYPE, (payload, context) -> {
			if (charging) {
				cancelled = true;
				context.player().playSound(SoundEvents.SHIELD_BREAK.value(), 0.5F, 1.4F);
			}
		});
	}

	/** Clic droit avec l'épée en main principale : commence la charge et prend le clic. */
	private static boolean press(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || ChargedStrike.level(player) <= 0) {
			return false;
		}
		if (!charging) {
			charging = true;
			cancelled = false;
			ticks = 0;
			weapon = player.getMainHandItem();
			ClientPlayNetworking.send(new ChargedStrike.Action(ChargedStrike.START));
		}
		return true;
	}

	/** Pendant la charge, le clic gauche ne frappe pas. */
	public static boolean isCharging() {
		return charging;
	}

	/** De combien baisser l'arme à l'écran, de 0 (normal) à 1 (charge au maximum). */
	public static float drop(float partialTick) {
		return Mth.lerp(partialTick, lastDrop, drop);
	}

	private static void tick(Minecraft client) {
		lastDrop = drop;
		LocalPlayer player = client.player;
		if (charging) {
			if (player == null) {
				charging = false;
			} else if (client.screen != null || !ItemStack.isSameItemSameComponents(player.getMainHandItem(), weapon)) {
				charging = false;
				ClientPlayNetworking.send(new ChargedStrike.Action(ChargedStrike.ABANDON));
			} else if (!client.options.keyUse.isDown()) {
				release(client, player);
			} else if (!cancelled) {
				progress(player);
			}
		}
		// L'arme descend à vitesse constante jusqu'au dernier palier, puis reste en bas. Elle remonte
		// dès que la charge est relâchée ou annulée par un coup.
		if (charging && !cancelled && player != null) {
			int full = ChargedStrike.level(player) * ChargedStrike.TICKS_PER_STAGE;
			drop = full > 0 ? Math.min(1.0F, ticks / (float) full) : 0.0F;
		} else {
			drop = Math.max(0.0F, drop - RAISE_PER_TICK);
		}
	}

	private static void progress(LocalPlayer player) {
		int level = ChargedStrike.level(player);
		int before = ChargedStrike.stage(ticks, level);
		int stage = ChargedStrike.stage(++ticks, level);
		// Un son plus aigu à chaque palier atteint.
		if (stage > before) {
			player.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.7F, 0.7F + 0.3F * stage);
		}
	}

	private static void release(Minecraft client, LocalPlayer player) {
		charging = false;
		// Une charge annulée par un coup reçu est perdue ; relâcher avant le premier palier ne fait rien.
		if (cancelled) {
			return;
		}
		if (ChargedStrike.stage(ticks, ChargedStrike.level(player)) <= 0) {
			ClientPlayNetworking.send(new ChargedStrike.Action(ChargedStrike.ABANDON));
			return;
		}
		ClientPlayNetworking.send(new ChargedStrike.Action(ChargedStrike.RELEASE));
		if (client.hitResult instanceof EntityHitResult hit) {
			client.gameMode.attack(player, hit.getEntity());
		}
		player.swing(InteractionHand.MAIN_HAND);
	}
}
