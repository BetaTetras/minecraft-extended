package com.mcextended.enchant;

import com.mcextended.boss.DevourerEntity;
import com.mcextended.knight.FallenKnightEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.enchantment.Enchantable;
import net.minecraft.world.phys.Vec3;

/**
 * Parade : bloquer au tout dernier moment renvoie le projectile à son tireur, ou étourdit l'attaquant.
 */
public final class Parry {
	/** La parade réussit si le coup arrive dans les premiers 0,15 s de blocage, en ticks. */
	public static final int WINDOW_TICKS = 3;
	/** Durée de l'étourdissement par niveau, en ticks (1 s) ; moitié moins sur les boss. */
	public static final int STUN_TICKS_PER_LEVEL = 20;

	/** Les créatures étourdies et la fin de leur étourdissement. Non sauvegardé : il dure 2 s au plus. */
	private static final Map<LivingEntity, Long> STUNNED = new WeakHashMap<>();

	private Parry() {
	}

	static void register() {
		// La table en rubis a besoin que ces objets soient enchantables (la table normale les ignore).
		DefaultItemComponentEvents.MODIFY.register(context -> {
			context.modify(Items.SHIELD, builder -> builder.set(DataComponents.ENCHANTABLE, new Enchantable(10)));
			context.modify(Items.ELYTRA, builder -> builder.set(DataComponents.ENCHANTABLE, new Enchantable(10)));
		});
		// Une créature étourdie ne peut blesser personne au contact.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((target, source, amount) ->
				!(source.getDirectEntity() instanceof LivingEntity attacker && isStunned(attacker)));
	}

	/** Niveau de Parade si le joueur vient tout juste de lever son bouclier, sinon 0. */
	private static int timedLevel(ServerPlayer player) {
		ItemStack shield = player.getItemBlockingWith();
		if (shield == null) {
			return 0;
		}
		BlocksAttacks blocking = shield.get(DataComponents.BLOCKS_ATTACKS);
		if (blocking == null || player.getTicksUsingItem() >= blocking.blockDelayTicks() + WINDOW_TICKS) {
			return 0;
		}
		return ModEnchantments.level(shield, ModEnchantments.PARRY);
	}

	/** Le bouclier vient de bloquer un coup porté directement par {@code attacker}. */
	public static void onBlocked(ServerPlayer player, LivingEntity attacker) {
		int level = timedLevel(player);
		if (level <= 0) {
			return;
		}
		int ticks = STUN_TICKS_PER_LEVEL * level;
		if (isBoss(attacker)) {
			ticks /= 2;
		}
		stun(attacker, ticks);
		feedback(player);
	}

	/**
	 * Un projectile arrive sur le joueur : s'il pare à temps et lui fait face, le projectile repart vers
	 * son tireur.
	 */
	public static boolean tryReflect(ServerPlayer player, Projectile projectile) {
		Vec3 motion = projectile.getDeltaMovement();
		Vec3 look = player.getViewVector(1.0F);
		if (timedLevel(player) <= 0 || motion.dot(look) >= 0) {
			return false;
		}
		Entity shooter = projectile.getOwner();
		Vec3 from = player.getEyePosition().add(look.scale(1.2));
		Vec3 direction = shooter != null && shooter != player && shooter.level() == player.level()
				? shooter.getBoundingBox().getCenter().subtract(from)
				: motion.reverse();
		double speed = Math.max(motion.length(), 1.2);
		// Vise un peu plus haut pour compenser la chute d'une flèche (0,05 bloc par tick²).
		double ticks = direction.length() / speed;
		double lift = projectile instanceof AbstractArrow ? 0.025 * ticks * ticks : 0;
		projectile.setPos(from.x, from.y, from.z);
		projectile.setDeltaMovement(direction.add(0, lift, 0).normalize().scale(speed));
		// Le trident garde son propriétaire, pour que Loyauté le ramène à la bonne personne.
		if (projectile instanceof AbstractArrow arrow && !(arrow instanceof ThrownTrident)) {
			AbstractArrow.Pickup pickup = arrow.pickup;
			arrow.setOwner(player);
			arrow.pickup = pickup;
		} else if (!(projectile instanceof ThrownTrident)) {
			projectile.setOwner(player);
		}
		projectile.needsSync = true;
		projectile.hurtMarked = true;
		feedback(player);
		return true;
	}

	public static boolean isStunned(LivingEntity entity) {
		if (STUNNED.isEmpty() || entity.level().isClientSide()) {
			return false;
		}
		Long until = STUNNED.get(entity);
		return until != null && entity.level().getGameTime() < until;
	}

	/** Remplace un tour d'intelligence artificielle : la créature reste sur place. */
	public static void holdStill(Mob mob) {
		mob.getNavigation().stop();
		mob.setXxa(0.0F);
		mob.setZza(0.0F);
		mob.setJumping(false);
		if (mob instanceof Creeper creeper) {
			creeper.setSwellDir(-1);
		}
	}

	/** Étourdit une créature pendant {@code ticks} (moitié moins pour un boss). Sert aussi à la flèche en astérite. */
	public static void stunFor(LivingEntity target, int ticks) {
		stun(target, isBoss(target) ? ticks / 2 : ticks);
	}

	private static void stun(LivingEntity target, int ticks) {
		if (target instanceof Mob) {
			STUNNED.put(target, target.level().getGameTime() + ticks);
		} else {
			// Un autre joueur : on ne peut pas le figer, il est fortement ralenti et affaibli.
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 4));
			target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 4));
		}
		if (target.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getEyeY() + 0.4, target.getZ(), 20, 0.3, 0.1, 0.3, 0.1);
		}
	}

	private static boolean isBoss(LivingEntity entity) {
		return entity instanceof WitherBoss || entity instanceof EnderDragon || entity instanceof Warden
				|| entity instanceof DevourerEntity || entity instanceof FallenKnightEntity;
	}

	private static void feedback(ServerPlayer player) {
		player.level().playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 1.8F);
	}
}
