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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Envol : accroupi au sol puis saut, les élytres propulsent leur porteur vers le haut. La touche est lue
 * chez le joueur (voir {@code LiftoffClient}) ; le serveur vérifie, fait payer et lance.
 */
public final class Liftoff {
	/** Temps à rester accroupi avant de sauter, en ticks (1 s). */
	public static final int CROUCH_TICKS = 20;
	/** Durabilité consommée par envol, sans réduction par Solidité. */
	public static final int DURABILITY_COST = 30;
	/** Vitesse verticale de départ par niveau : environ 15, 25 et 35 blocs de haut. */
	private static final double[] SPEED = {1.67, 2.28, 2.8};

	/** Message du joueur « je saute après m'être accroupi ». */
	public record Request() implements CustomPacketPayload {
		public static final Type<Request> TYPE = new Type<>(MinecraftExtended.id("liftoff_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.unit(new Request());

		@Override
		public Type<Request> type() {
			return TYPE;
		}
	}

	/** Réponse du serveur « tu décolles » : le jeu du joueur ouvrira les élytres en haut. */
	public record Launched() implements CustomPacketPayload {
		public static final Type<Launched> TYPE = new Type<>(MinecraftExtended.id("liftoff_launched"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Launched> CODEC = StreamCodec.unit(new Launched());

		@Override
		public Type<Launched> type() {
			return TYPE;
		}
	}

	private Liftoff() {
	}

	static void register() {
		PayloadTypeRegistry.playC2S().register(Request.TYPE, Request.CODEC);
		PayloadTypeRegistry.playS2C().register(Launched.TYPE, Launched.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Request.TYPE, (payload, context) -> launch(context.player()));
	}

	/** Vrai si les élytres portées peuvent lancer le joueur maintenant (hors position). */
	public static boolean isReady(Player player) {
		ItemStack elytra = player.getItemBySlot(EquipmentSlot.CHEST);
		return ModEnchantments.level(elytra, ModEnchantments.LIFTOFF) > 0
				&& Cooldowns.LIFTOFF.remaining(player) == 0
				// Il doit rester de quoi planer après avoir payé.
				&& (player.hasInfiniteMaterials() || elytra.getMaxDamage() - elytra.getDamageValue() > DURABILITY_COST + 1);
	}

	public static boolean launch(ServerPlayer player) {
		if (!isReady(player) || !player.onGround() || player.isPassenger() || player.isInWater()
				|| player.getAbilities().flying) {
			return false;
		}
		ItemStack elytra = player.getItemBySlot(EquipmentSlot.CHEST);
		int level = ModEnchantments.level(elytra, ModEnchantments.LIFTOFF);
		if (!player.hasInfiniteMaterials()) {
			elytra.setDamageValue(elytra.getDamageValue() + DURABILITY_COST);
		}
		Cooldowns.LIFTOFF.start(player);
		ServerPlayNetworking.send(player, new Launched());
		Vec3 motion = player.getDeltaMovement();
		player.setDeltaMovement(motion.x, SPEED[Math.min(level, SPEED.length) - 1], motion.z);
		player.hurtMarked = true;
		player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 30, 0.5, 0.1, 0.5, 0.05);
		player.level().playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 0.8F);
		return true;
	}
}
