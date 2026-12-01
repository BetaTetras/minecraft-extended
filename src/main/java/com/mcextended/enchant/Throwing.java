package com.mcextended.enchant;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;

/**
 * Lancée (épée, hache, lance ; I à III) : accroupi, on maintient le clic droit pour bander le lancer comme un arc
 * (l'arme se lève en arrière comme un trident, on est ralenti), puis on relâche. La puissance monte jusqu'à
 * environ 1 s de charge ; sous 0,25 s, rien ne part. L'arme fait les dégâts d'un coup normal et coûte 3 de
 * durabilité. I : elle reste là où elle tombe ; II : ses enchantements s'appliquent à la cible ; III : elle
 * revient au lanceur comme un trident avec Loyauté.
 *
 * <p>La charge passe par l'utilisation d'objet du jeu (comme l'arc et le trident) : voir {@code ItemStackMixin}.
 */
public final class Throwing {
	public static final int DURABILITY_COST = 3;
	/** Vitesse d'un lancer chargé à fond. */
	public static final float SPEED = 2.5F;
	/** Petit délai entre deux lancers (utile en créatif, où l'arme reste en main). */
	public static final int COOLDOWN_TICKS = 10;
	/** Charge minimale pour lancer (0,25 s). */
	public static final int MIN_CHARGE_TICKS = 5;
	/** Durée « infinie » de l'utilisation, comme l'arc. */
	public static final int USE_DURATION = 72000;

	/**
	 * Les entités qui bandent un lancer, une liste par côté : en solo, le joueur du client et celui du serveur
	 * sont « égaux » pour Java (même numéro d'entité), il ne faut pas les mélanger.
	 */
	private static final Set<LivingEntity> CHARGING_SERVER = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
	private static final Set<LivingEntity> CHARGING_CLIENT = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

	private Throwing() {
	}

	static void register() {
		ThrownWeapon.init();
	}

	/** Accroupi, arme Lancée en main principale, pas de délai en cours : le clic droit bande un lancer. */
	public static boolean canCharge(Player player, InteractionHand hand, ItemStack weapon) {
		return hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown() && !player.isSpectator()
				&& ModEnchantments.level(weapon, ModEnchantments.THROWING) > 0 && !player.getCooldowns().isOnCooldown(weapon);
	}

	/** Début de la charge (appelé au clic droit). */
	public static void startCharge(Player player, InteractionHand hand) {
		charging(player).add(player);
		player.startUsingItem(hand);
	}

	private static Set<LivingEntity> charging(LivingEntity entity) {
		return entity.level().isClientSide() ? CHARGING_CLIENT : CHARGING_SERVER;
	}

	public static void forget(LivingEntity entity) {
		charging(entity).remove(entity);
	}

	public static boolean isCharging(LivingEntity entity) {
		return charging(entity).contains(entity);
	}

	/**
	 * Pose de lancer à l'écran : vrai aussi pour les autres joueurs (leur charge n'est pas envoyée, mais on voit
	 * qu'ils sont accroupis et utilisent une arme Lancée).
	 */
	public static boolean showsThrowPose(LivingEntity entity, ItemStack weapon) {
		return isCharging(entity) || entity.isUsingItem() && entity.isShiftKeyDown()
				&& ModEnchantments.level(weapon, ModEnchantments.THROWING) > 0;
	}

	/** Puissance (0 à 1) après {@code ticks} de charge, comme un arc : à fond vers 1 s. */
	public static float power(int ticks) {
		if (ticks < MIN_CHARGE_TICKS) {
			return 0.0F;
		}
		float seconds = ticks / 20.0F;
		return Math.min(1.0F, (seconds * seconds + seconds * 2.0F) / 3.0F);
	}

	/** Relâchement : lance l'arme si la charge est assez longue (côté serveur). */
	public static void release(LivingEntity entity, int remainingTicks) {
		forget(entity);
		float power = power(USE_DURATION - remainingTicks);
		if (power > 0.0F && entity instanceof Player player && !player.level().isClientSide()) {
			throwWeapon(player, power);
		}
	}

	/** Lancer à pleine puissance. */
	public static ThrownWeapon throwWeapon(Player player) {
		return throwWeapon(player, 1.0F);
	}

	/** Lance l'arme tenue en main ; renvoie l'arme lancée, ou {@code null} si elle s'est cassée. */
	public static ThrownWeapon throwWeapon(Player player, float power) {
		ItemStack weapon = player.getMainHandItem();
		// Les dégâts d'un coup normal : l'attribut d'attaque, arme en main (avec Force, l'armure en rubis…).
		float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
		player.getCooldowns().addCooldown(weapon, COOLDOWN_TICKS);
		weapon.hurtAndBreak(DURABILITY_COST, player, InteractionHand.MAIN_HAND);
		if (weapon.isEmpty()) {
			return null;
		}
		ThrownWeapon thrown = new ThrownWeapon(player.level(), player, weapon.copyWithCount(1), damage);
		thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, SPEED * power, 1.0F);
		if (player.hasInfiniteMaterials()) {
			thrown.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
		} else {
			weapon.shrink(1);
		}
		player.level().addFreshEntity(thrown);
		player.level().playSound(null, thrown, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
		player.awardStat(Stats.ITEM_USED.get(thrown.getItem().getItem()));
		return thrown;
	}
}
