package com.mcextended.drink;

import com.mcextended.MinecraftExtended;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;

/**
 * L'ivresse d'un joueur. Niveau 2 : l'écran tangue (voir {@code DrinkClient}) et les tirs sont moins précis
 * (voir {@code ProjectileMixin}) ; niveau 3 et plus : Nausée et Lenteur. Elle disparaît à la mort.
 */
public final class Drunkenness {
	public static final int MAX = 6;
	/** Temps pour perdre un niveau : 1 minute. */
	public static final int SOBER_TICKS = 60 * 20;
	/** Niveau à partir duquel l'écran tangue et la visée se dégrade. */
	public static final int DIZZY = 2;
	/** Niveau à partir duquel on a Nausée et Lenteur. */
	public static final int SICK = 3;

	/** Le niveau, et le temps du monde où il baissera. */
	private record State(int level, long soberAt) {
		static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.INT.fieldOf("level").forGetter(State::level),
				Codec.LONG.fieldOf("sober_at").forGetter(State::soberAt)).apply(instance, State::new));
	}

	private static final AttachmentType<State> STATE = AttachmentRegistry.createPersistent(MinecraftExtended.id("drunkenness"), State.CODEC);

	/** Envoie son niveau d'ivresse au joueur. */
	public record Sync(int level) implements CustomPacketPayload {
		public static final Type<Sync> TYPE = new Type<>(MinecraftExtended.id("drunkenness"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Sync::level, Sync::new);

		@Override
		public Type<Sync> type() {
			return TYPE;
		}
	}

	private Drunkenness() {
	}

	static void register() {
		PayloadTypeRegistry.playS2C().register(Sync.TYPE, Sync.CODEC);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.getPlayer()));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> sync(newPlayer));
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(Drunkenness::tick));
	}

	public static int level(Entity entity) {
		State state = entity.getAttached(STATE);
		return state == null ? 0 : state.level;
	}

	/** Ajoute (ou retire) des niveaux d'ivresse ; le prochain niveau se perd dans 1 minute. */
	public static void add(ServerPlayer player, int levels) {
		set(player, level(player) + levels, player.level().getGameTime() + SOBER_TICKS);
	}

	private static void set(ServerPlayer player, int level, long soberAt) {
		int before = level(player);
		int after = Mth.clamp(level, 0, MAX);
		player.setAttached(STATE, after == 0 ? null : new State(after, soberAt));
		if (after != before) {
			sync(player);
		}
	}

	private static void sync(ServerPlayer player) {
		ServerPlayNetworking.send(player, new Sync(level(player)));
	}

	private static void tick(ServerPlayer player) {
		State state = player.getAttached(STATE);
		if (state == null) {
			return;
		}
		if (player.level().getGameTime() >= state.soberAt) {
			set(player, state.level - 1, state.soberAt + SOBER_TICKS);
		}
		int level = level(player);
		if (level >= SICK && player.isAlive() && player.tickCount % 20 == 0) {
			player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0, false, false, true));
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, level >= SICK + 2 ? 1 : 0, false, false, true));
		}
	}

	/** Dispersion ajoutée aux projectiles tirés (un arc a déjà 1). */
	public static float spread(Entity shooter) {
		int level = level(shooter);
		return level < DIZZY ? 0.0F : 4.0F + 2.0F * (level - DIZZY);
	}
}
