package com.mcextended.enchant;

import com.mcextended.MinecraftExtended;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * Méga saut : accroupi au sol 3 s, puis saut. Le saut se fait chez le joueur (voir {@code MegaJumpClient}),
 * qui prévient le serveur : il lance la recharge et évite les dégâts de chute du saut lui-même.
 */
public final class MegaJump {
	/** Temps à rester accroupi avant de sauter, en ticks (3 s). */
	public static final int CROUCH_TICKS = 60;
	/** Vitesse verticale de départ : environ 2 et 3 blocs de plus qu'un saut normal (1,25 bloc). */
	private static final double[] SPEED = {0.72, 0.83};

	/** Message « je fais un méga saut ». */
	public record Request() implements CustomPacketPayload {
		public static final Type<Request> TYPE = new Type<>(MinecraftExtended.id("mega_jump"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.unit(new Request());

		@Override
		public Type<Request> type() {
			return TYPE;
		}
	}

	private MegaJump() {
	}

	static void register() {
		PayloadTypeRegistry.playC2S().register(Request.TYPE, Request.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Request.TYPE, (payload, context) -> onServer(context.player()));
	}

	public static int level(Player player) {
		return ModEnchantments.level(player.getItemBySlot(EquipmentSlot.FEET), ModEnchantments.MEGA_JUMP);
	}

	/** Vrai si les bottes portées peuvent faire un méga saut maintenant (hors position). */
	public static boolean isReady(Player player) {
		return level(player) > 0 && Cooldowns.MEGA_JUMP.remaining(player) == 0;
	}

	/** Vitesse verticale du saut pour ce joueur. */
	public static double speed(Player player) {
		return SPEED[Math.min(level(player), SPEED.length) - 1];
	}

	/** Côté serveur : recharge, pas de dégâts de chute sous la hauteur de départ, effets. */
	public static boolean onServer(ServerPlayer player) {
		if (!isReady(player)) {
			return false;
		}
		Cooldowns.MEGA_JUMP.start(player);
		// Comme une charge de vent : seule une chute plus bas que le point de départ fait mal.
		player.currentImpulseImpactPos = player.position();
		player.setIgnoreFallDamageFromCurrentImpulse(true);
		player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 20, 0.4, 0.05, 0.4, 0.05);
		player.level().playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
		return true;
	}
}
