package com.mcextended.enchant;

import com.mcextended.MinecraftExtended;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;

/** Nyctalope : vision nocturne tant que le casque est porté, avec une touche pour l'éteindre. */
public final class NightOwl {
	/** Le joueur a éteint la vision (gardé après une déconnexion ou une mort). */
	public static final AttachmentType<Boolean> OFF = AttachmentRegistry.create(
			MinecraftExtended.id("night_owl_off"),
			builder -> builder.persistent(Codec.BOOL).copyOnDeath());

	/** Message « la touche Nyctalope vient d'être pressée ». */
	public record Payload() implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(MinecraftExtended.id("toggle_night_owl"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.unit(new Payload());

		@Override
		public Type<Payload> type() {
			return TYPE;
		}
	}

	private NightOwl() {
	}

	static void register() {
		PayloadTypeRegistry.playC2S().register(Payload.TYPE, Payload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Payload.TYPE, (payload, context) -> toggle(context.player()));
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(NightOwl::update));
	}

	/** Allume ou éteint la vision ; sans le casque, la touche ne fait rien. */
	public static void toggle(ServerPlayer player) {
		if (!wears(player)) {
			return;
		}
		boolean off = !player.getAttachedOrElse(OFF, false);
		player.setAttached(OFF, off);
		player.level().playSound(null, player.blockPosition(), off ? SoundEvents.SPYGLASS_STOP_USING : SoundEvents.SPYGLASS_USE, SoundSource.PLAYERS, 0.8F, 1.0F);
		update(player);
	}

	private static boolean wears(ServerPlayer player) {
		return ModEnchantments.level(player.getItemBySlot(EquipmentSlot.HEAD), ModEnchantments.NIGHT_OWL) > 0;
	}

	private static void update(ServerPlayer player) {
		MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
		if (wears(player) && !player.getAttachedOrElse(OFF, false)) {
			// Une potion déjà active est laissée finir ; l'enchantement prend le relais ensuite.
			if (current == null) {
				player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0,
						true, false, true));
			}
		} else if (current != null && current.isInfiniteDuration() && current.isAmbient() && !current.isVisible()) {
			// Signature de notre effet : on ne retire jamais celui d'une potion ou d'une commande.
			player.removeEffect(MobEffects.NIGHT_VISION);
		}
	}
}
