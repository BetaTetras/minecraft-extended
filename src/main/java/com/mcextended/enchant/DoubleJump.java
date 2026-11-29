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
 * Bourrasque : le saut lui-même se fait chez le joueur (voir {@code DoubleJumpClient}), qui prévient le
 * serveur pour qu'il efface une partie de la chute.
 */
public final class DoubleJump {
	/** Hauteur de chute maximale effacée par le second saut, en blocs. */
	public static final double MAX_FALL_SAVED = 20.0;

	/** Message « je viens de faire un second saut ». */
	public record Payload() implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(MinecraftExtended.id("double_jump"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.unit(new Payload());

		@Override
		public Type<Payload> type() {
			return TYPE;
		}
	}

	private DoubleJump() {
	}

	public static boolean has(Player player) {
		return ModEnchantments.level(player.getItemBySlot(EquipmentSlot.FEET), ModEnchantments.GUST) > 0;
	}

	static void register() {
		PayloadTypeRegistry.playC2S().register(Payload.TYPE, Payload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Payload.TYPE, (payload, context) -> onServer(context.player()));
	}

	/** Côté serveur : efface jusqu'à 20 blocs de chute et montre le saut aux autres. */
	public static void onServer(ServerPlayer player) {
		if (!has(player)) {
			return;
		}
		player.fallDistance = Math.max(0.0, player.fallDistance - MAX_FALL_SAVED);
		player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 8, 0.25, 0.05, 0.25, 0.02);
		player.level().playSound(null, player.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.5F, 1.6F);
	}
}
