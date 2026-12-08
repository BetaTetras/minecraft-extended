package com.mcextended.drink;

import com.mcextended.MinecraftExtended;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Eau gazeuse de l'End : un clic droit dans le vide, main vide ou avec une bouteille vide, fait un petit saut de téléportation. */
public final class Fizz {
	/** Distance d'un saut, en blocs. */
	public static final double RANGE = 5.0;
	private static final int COOLDOWN_TICKS = 20;
	private static final AttachmentType<Long> READY_AT = AttachmentRegistry.create(MinecraftExtended.id("fizz_ready_at"));

	/** Message « je veux sauter ». */
	public record Request() implements CustomPacketPayload {
		public static final Type<Request> TYPE = new Type<>(MinecraftExtended.id("fizz"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.unit(new Request());

		@Override
		public Type<Request> type() {
			return TYPE;
		}
	}

	private Fizz() {
	}

	static void register() {
		PayloadTypeRegistry.playC2S().register(Request.TYPE, Request.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Request.TYPE, (payload, context) -> jump(context.player()));
	}

	public static boolean canJump(Player player) {
		ItemStack held = player.getMainHandItem();
		return player.hasEffect(DrinkEffects.FIZZY) && (held.isEmpty() || held.is(Items.GLASS_BOTTLE)) && !player.isPassenger() && !player.isSpectator();
	}

	/** Téléporte le joueur là où il regarde, sans traverser les murs. */
	public static boolean jump(ServerPlayer player) {
		ServerLevel level = player.level();
		long now = level.getGameTime();
		if (!player.isAlive() || !canJump(player) || now < player.getAttachedOrElse(READY_AT, 0L)) {
			return false;
		}
		Vec3 from = player.position();
		Vec3 look = player.getLookAngle();
		Vec3 target = null;
		for (double distance = 0.5; distance <= RANGE; distance += 0.5) {
			Vec3 next = from.add(look.scale(distance));
			if (!level.noCollision(player, player.getBoundingBox().move(next.subtract(from)))) {
				break;
			}
			target = next;
		}
		if (target == null) {
			return false;
		}
		player.setAttached(READY_AT, now + COOLDOWN_TICKS);
		level.sendParticles(ParticleTypes.PORTAL, from.x, from.y + 1.0, from.z, 20, 0.3, 0.6, 0.3, 0.2);
		player.teleportTo(target.x, target.y, target.z);
		player.resetFallDistance();
		level.sendParticles(ParticleTypes.BUBBLE_POP, target.x, target.y + 1.0, target.z, 15, 0.3, 0.6, 0.3, 0.05);
		level.playSound(null, target.x, target.y, target.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.6F, 1.5F);
		return true;
	}
}
