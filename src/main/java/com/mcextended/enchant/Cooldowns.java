package com.mcextended.enchant;

import com.mcextended.MinecraftExtended;
import com.mojang.serialization.Codec;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Les temps de recharge des enchantements. Pour chacun, on garde sur le joueur le temps du monde à partir
 * duquel la capacité est de nouveau prête ; il est envoyé à son jeu pour l'afficher sur les objets.
 */
public final class Cooldowns {
	public record Cooldown(ResourceKey<Enchantment> enchantment, AttachmentType<Long> readyAt, int ticks) {
		/** Ticks restants avant de pouvoir réutiliser la capacité (0 : prête). */
		public long remaining(Player player) {
			long left = player.getAttachedOrElse(this.readyAt, 0L) - player.level().getGameTime();
			return Math.max(0L, Math.min(left, this.ticks));
		}

		public void start(Player player) {
			player.setAttached(this.readyAt, player.level().getGameTime() + this.ticks);
		}
	}

	public static final Cooldown SECOND_WIND = create(ModEnchantments.SECOND_WIND, "second_wind_ready_at", 5 * 60 * 20);
	public static final Cooldown RESONANCE = create(ModEnchantments.RESONANCE, "resonance_ready_at", 15 * 20);
	public static final Cooldown LIFTOFF = create(ModEnchantments.LIFTOFF, "liftoff_ready_at", 5 * 20);

	public static final Cooldown MEGA_JUMP = create(ModEnchantments.MEGA_JUMP, "mega_jump_ready_at", 10 * 20);
	public static final Cooldown HOT_AIR = create(ModEnchantments.HOT_AIR, "hot_air_ready_at", 5 * 60 * 20);

	public static final Cooldown VOID_TERROR = create(ModEnchantments.VOID_TERROR, "void_terror_ready_at", 10 * 60 * 20);

	public static final List<Cooldown> ALL = List.of(SECOND_WIND, RESONANCE, LIFTOFF, MEGA_JUMP, HOT_AIR, VOID_TERROR);

	private Cooldowns() {
	}

	/** Charge la classe au démarrage, des deux côtés, pour enregistrer les données. */
	static void register() {
	}

	private static Cooldown create(ResourceKey<Enchantment> enchantment, String name, int ticks) {
		// Gardé après une déconnexion ou une mort : on ne saute pas une recharge.
		AttachmentType<Long> readyAt = AttachmentRegistry.create(MinecraftExtended.id(name),
				builder -> builder.persistent(Codec.LONG).copyOnDeath()
						.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));
		return new Cooldown(enchantment, readyAt, ticks);
	}
}
