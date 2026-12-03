package com.mcextended.client;

import com.mcextended.drink.Drunkenness;
import com.mcextended.drink.Fizz;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.HitResult;

/** Boissons côté client : l'écran qui tangue quand on est ivre, et les petits sauts de l'eau gazeuse de l'End. */
public final class DrinkClient {
	private static int drunkenness;
	private static float sway;
	private static float previousSway;
	private static int ticks;
	private static boolean wasDown;

	private DrinkClient() {
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Drunkenness.Sync.TYPE, (payload, context) -> drunkenness = payload.level());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> drunkenness = 0);
		ClientTickEvents.END_CLIENT_TICK.register(DrinkClient::tick);
	}

	/** Le niveau d'ivresse reçu du serveur. */
	public static int drunkenness() {
		return drunkenness;
	}

	private static void tick(Minecraft client) {
		boolean down = client.screen == null && client.options.keyUse.isDown();
		boolean pressed = down && !wasDown;
		wasDown = down;
		if (pressed && client.player != null && Fizz.canJump(client.player) && client.player.getOffhandItem().isEmpty()
				&& (client.hitResult == null || client.hitResult.getType() == HitResult.Type.MISS)) {
			ClientPlayNetworking.send(new Fizz.Request());
		}
		if (!client.isPaused()) {
			ticks++;
			previousSway = sway;
			// L'amplitude, en degrés, change en douceur.
			float target = drunkenness < Drunkenness.DIZZY ? 0.0F : 2.0F + (drunkenness - Drunkenness.DIZZY);
			sway = Mth.approach(sway, target, 0.05F);
		}
	}

	/** Penche la vue ; respecte l'option d'accessibilité « Effets de distorsion ». */
	public static void sway(PoseStack pose, float partialTick) {
		float amount = Mth.lerp(partialTick, previousSway, sway) * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
		if (amount > 0.0F) {
			float time = ticks + partialTick;
			pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.06F) * amount));
			pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(time * 0.037F) * amount * 0.5F));
		}
	}
}
