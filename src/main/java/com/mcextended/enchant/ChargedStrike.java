package com.mcextended.enchant;

import com.mcextended.MinecraftExtended;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Chargement : clic droit maintenu puis relâché, un coup d'épée bien plus fort. La charge monte par
 * paliers (un par niveau), on est ralenti pendant ce temps, et le moindre coup reçu l'annule. L'épée
 * prend le clic droit : la main secondaire (bouclier) ne sert plus.
 */
public final class ChargedStrike {
	/** Temps pour atteindre chaque palier, en ticks (0,5 s). */
	public static final int TICKS_PER_STAGE = 10;
	/** Marge pour le décalage entre le jeu du joueur et le serveur, en ticks. */
	private static final int TOLERANCE = 2;
	private static final Identifier SLOW_ID = MinecraftExtended.id("charged_strike_slow");

	public static final int START = 0;
	public static final int RELEASE = 1;
	public static final int ABANDON = 2;

	/** Message du joueur : début, relâchement ou abandon de la charge. */
	public record Action(int action) implements CustomPacketPayload {
		public static final Type<Action> TYPE = new Type<>(MinecraftExtended.id("charged_strike"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC =
				StreamCodec.composite(ByteBufCodecs.VAR_INT, Action::action, Action::new);

		@Override
		public Type<Action> type() {
			return TYPE;
		}
	}

	/** Message du serveur : un coup reçu a annulé la charge. */
	public record Cancelled() implements CustomPacketPayload {
		public static final Type<Cancelled> TYPE = new Type<>(MinecraftExtended.id("charged_strike_cancelled"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Cancelled> CODEC = StreamCodec.unit(new Cancelled());

		@Override
		public Type<Cancelled> type() {
			return TYPE;
		}
	}

	private record Charge(long start, ItemStack weapon) {
	}

	/** Le coup chargé prêt à partir : il ne vaut que pour l'attaque qui suit le relâchement. */
	private record Armed(long until, float multiplier) {
	}

	private static final Map<UUID, Charge> CHARGES = new HashMap<>();
	private static final Map<UUID, Armed> ARMED = new HashMap<>();

	private ChargedStrike() {
	}

	static void register() {
		PayloadTypeRegistry.playC2S().register(Action.TYPE, Action.CODEC);
		PayloadTypeRegistry.playS2C().register(Cancelled.TYPE, Cancelled.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Action.TYPE,
				(payload, context) -> receive(context.player(), payload.action()));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, base, taken, blocked) -> {
			if (!blocked && target instanceof ServerPlayer player && CHARGES.containsKey(player.getUUID())) {
				stop(player);
				ServerPlayNetworking.send(player, new Cancelled());
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(ChargedStrike::tick));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			CHARGES.clear();
			ARMED.clear();
		});
	}

	public static int level(Player player) {
		return ModEnchantments.level(player.getMainHandItem(), ModEnchantments.CHARGED_STRIKE);
	}

	/** Palier atteint (0 : pas encore prêt) après {@code held} ticks, limité par le niveau. */
	public static int stage(int held, int level) {
		return Math.min(level, held / TICKS_PER_STAGE);
	}

	/** Dégâts d'un palier : ×1,5, ×1,75 puis ×2. */
	public static float multiplier(int stage) {
		return 1.25F + 0.25F * stage;
	}

	/** Le prochain coup du joueur est-il chargé au maximum de son niveau ? */
	public static boolean isFullyCharged(Player player) {
		Armed armed = ARMED.get(player.getUUID());
		int level = level(player);
		return armed != null && level > 0 && player.level().getGameTime() <= armed.until() && armed.multiplier() >= multiplier(level) - 0.001F;
	}

	public static boolean isCharging(Player player) {
		return CHARGES.containsKey(player.getUUID());
	}

	private static void receive(ServerPlayer player, int action) {
		if (action == START) {
			if (level(player) > 0) {
				CHARGES.put(player.getUUID(), new Charge(player.level().getGameTime(), player.getMainHandItem()));
				slow(player, true);
			}
			return;
		}
		Charge charge = CHARGES.get(player.getUUID());
		stop(player);
		if (action != RELEASE || charge == null || charge.weapon() != player.getMainHandItem()) {
			return;
		}
		long now = player.level().getGameTime();
		int stage = stage((int) (now - charge.start()) + TOLERANCE, level(player));
		if (stage > 0) {
			ARMED.put(player.getUUID(), new Armed(now + TOLERANCE, multiplier(stage)));
		}
	}

	private static void tick(ServerPlayer player) {
		Charge charge = CHARGES.get(player.getUUID());
		// Changer d'arme abandonne la charge.
		if (charge != null && (charge.weapon() != player.getMainHandItem() || !player.isAlive())) {
			stop(player);
		}
	}

	private static void stop(ServerPlayer player) {
		CHARGES.remove(player.getUUID());
		slow(player, false);
	}

	private static void slow(ServerPlayer player, boolean on) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null) {
			return;
		}
		speed.removeModifier(SLOW_ID);
		if (on) {
			speed.addTransientModifier(new AttributeModifier(SLOW_ID, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	/** Applique le coup chargé à la première cible frappée (pas au balayage qui suit). */
	static float modifyDamage(DamageSource source, float amount) {
		if (ARMED.isEmpty() || !(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player) {
			return amount;
		}
		Armed armed = ARMED.remove(player.getUUID());
		return armed != null && player.level().getGameTime() <= armed.until() ? amount * armed.multiplier() : amount;
	}
}
