package com.mcextended.enchant;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Absorption (plastron, I à III) : les explosions font 40, 60 ou 80 % de dégâts en moins et chargent le plastron.
 * Au prochain coup reçu dans les 30 s, une onde part du joueur : fort recul et 4, 6 ou 8 dégâts aux créatures
 * à moins de 4 blocs (rien pour le joueur, aucun bloc cassé). La charge est alors consommée.
 */
public final class Absorption {
	public static final int CHARGE_TICKS = 30 * 20;
	public static final double RADIUS = 4.0;

	private record Charge(long until, int level) {
	}

	private static final Map<UUID, Charge> CHARGES = new HashMap<>();

	private Absorption() {
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, base, taken, blocked) -> {
			if (target instanceof ServerPlayer player && !source.is(DamageTypeTags.IS_EXPLOSION)) {
				release(player);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> CHARGES.clear());
	}

	public static float reduction(int level) {
		return 0.2F + 0.2F * level;
	}

	public static float waveDamage(int level) {
		return 2.0F + 2.0F * level;
	}

	public static boolean isCharged(ServerPlayer player) {
		Charge charge = CHARGES.get(player.getUUID());
		return charge != null && player.level().getGameTime() <= charge.until();
	}

	/** Explosion : moins de dégâts, et le plastron se charge. */
	static float modifyDamage(LivingEntity target, DamageSource source, float amount) {
		if (!(target instanceof ServerPlayer player) || !source.is(DamageTypeTags.IS_EXPLOSION)) {
			return amount;
		}
		int level = ModEnchantments.level(player.getItemBySlot(EquipmentSlot.CHEST), ModEnchantments.ABSORPTION);
		if (level <= 0) {
			return amount;
		}
		if (!isCharged(player)) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE,
					SoundSource.PLAYERS, 1.0F, 1.2F);
			player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.0, player.getZ(),
					25, 0.4, 0.6, 0.4, 0.1);
		}
		CHARGES.put(player.getUUID(), new Charge(player.level().getGameTime() + CHARGE_TICKS, level));
		return amount * (1.0F - reduction(level));
	}

	/** Le coup suivant libère l'onde. */
	private static void release(ServerPlayer player) {
		Charge charge = CHARGES.remove(player.getUUID());
		if (charge == null || player.level().getGameTime() > charge.until() || !player.isAlive()) {
			return;
		}
		ServerLevel level = player.level();
		// Pas de « coup direct » du joueur : les enchantements de son arme ne s'en mêlent pas.
		DamageSource wave = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
				.getOrThrow(DamageTypes.PLAYER_ATTACK), null, player);
		for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RADIUS),
				other -> other != player && other.isAlive() && !other.isSpectator() && other.distanceTo(player) <= RADIUS)) {
			other.hurtServer(level, wave, waveDamage(charge.level()));
			Vec3 away = other.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
			if (away.lengthSqr() < 1.0E-4) {
				away = new Vec3(1.0, 0.0, 0.0);
			}
			away = away.normalize().scale(1.6);
			other.push(away.x, 0.5, away.z);
			other.hurtMarked = true;
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS,
				0.8F, 1.4F);
		level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 1.0, player.getZ(), 6, 1.5, 0.5, 1.5, 0.0);
	}
}
