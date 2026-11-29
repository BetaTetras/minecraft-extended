package com.mcextended.enchant;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Ricochet : après avoir touché, le projectile repart vers un autre monstre proche. Une flèche (arc ou
 * arbalète) laisse partir une flèche de rebond ; le trident enchaîne lui-même les cibles.
 */
public final class Ricochet {
	/** Distance maximale d'un rebond, en blocs. */
	private static final double RANGE = 8.0;
	/** Part des dégâts conservée à chaque rebond. */
	public static final float DAMAGE_KEPT = 0.75F;
	private static final double SPEED = 1.8;
	/** Une flèche de rebond qui rate sa cible disparaît après ce délai, en ticks. */
	private static final int LIFETIME = 100;

	/** Les projectiles en train de rebondir. Non sauvegardé : un rebond dure moins d'une seconde. */
	private static final Map<AbstractArrow, Bounce> BOUNCES = new WeakHashMap<>();
	/** Les flèches qui ont déjà lancé leur chaîne : une seule par flèche, même avec Perforation. */
	private static final Set<AbstractArrow> STARTED = Collections.newSetFromMap(new WeakHashMap<>());

	private record Bounce(int remaining, float damage, Set<UUID> hit) {
	}

	private Ricochet() {
	}

	/** Les dégâts d'un rebond remplacent ceux calculés par le jeu. */
	public static float damage(AbstractArrow arrow, float vanilla) {
		Bounce bounce = BOUNCES.get(arrow);
		return bounce == null ? vanilla : bounce.damage();
	}

	/** Un rebond ne retouche pas un ennemi déjà touché par la chaîne. */
	public static boolean alreadyHit(AbstractArrow arrow, Entity entity) {
		// Appelé aussi chez le joueur, sur un autre fil : on ne lit la table que côté serveur.
		if (arrow.level().isClientSide()) {
			return false;
		}
		Bounce bounce = BOUNCES.get(arrow);
		return bounce != null && bounce.hit().contains(entity.getUUID());
	}

	public static void tick(AbstractArrow arrow) {
		if (!arrow.level().isClientSide() && arrow.tickCount > LIFETIME && !(arrow instanceof ThrownTrident)
				&& BOUNCES.containsKey(arrow)) {
			arrow.discard();
		}
	}

	/** Une flèche (arc ou arbalète) a blessé ou tué {@code target} : une flèche de rebond en repart. */
	public static void onArrowHit(AbstractArrow arrow, Entity target, float damage) {
		if (!(arrow.level() instanceof ServerLevel level) || !(target instanceof LivingEntity victim)
				|| STARTED.contains(arrow)) {
			return;
		}
		Bounce bounce = chain(arrow);
		if (bounce == null) {
			return;
		}
		bounce.hit().add(target.getUUID());
		Vec3 from = target.getBoundingBox().getCenter();
		LivingEntity next = nextTarget(level, victim, bounce.hit());
		if (next == null) {
			return;
		}
		Arrow bounced = new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
		bounced.setOwner(arrow.getOwner());
		bounced.pickup = AbstractArrow.Pickup.DISALLOWED;
		aim(bounced, from, next);
		STARTED.add(arrow);
		BOUNCES.put(bounced, new Bounce(bounce.remaining() - 1, damage * DAMAGE_KEPT, bounce.hit()));
		level.addFreshEntity(bounced);
	}

	/**
	 * Le trident a blessé {@code target} : s'il lui reste un rebond et une cible, il repart lui-même.
	 *
	 * @return vrai s'il repart ; sinon le jeu continue (il tombe, ou revient avec Loyauté).
	 */
	public static boolean onTridentHit(ThrownTrident trident, Entity target, float damage) {
		if (!(trident.level() instanceof ServerLevel level) || !(target instanceof LivingEntity victim)) {
			return false;
		}
		Bounce bounce = chain(trident);
		if (bounce == null) {
			return false;
		}
		bounce.hit().add(target.getUUID());
		LivingEntity next = nextTarget(level, victim, bounce.hit());
		if (next == null) {
			return false;
		}
		BOUNCES.put(trident, new Bounce(bounce.remaining() - 1, damage * DAMAGE_KEPT, bounce.hit()));
		aim(trident, trident.position(), next);
		trident.needsSync = true;
		return true;
	}

	/** La chaîne en cours, ou une nouvelle selon l'arme ; {@code null} s'il ne reste aucun rebond. */
	private static Bounce chain(AbstractArrow projectile) {
		Bounce bounce = BOUNCES.get(projectile);
		if (bounce == null) {
			ItemStack weapon = projectile.getWeaponItem();
			int level = weapon == null ? 0 : ModEnchantments.level(weapon, ModEnchantments.RICOCHET);
			bounce = new Bounce(level, 0, new HashSet<>());
		}
		return bounce.remaining() > 0 ? bounce : null;
	}

	/** Le monstre le plus proche de {@code from}, à portée, visible et pas encore touché. */
	private static LivingEntity nextTarget(ServerLevel level, LivingEntity from, Set<UUID> hit) {
		return level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(RANGE),
						other -> other instanceof Enemy && other.isAlive() && !hit.contains(other.getUUID())
								&& other.distanceToSqr(from) <= RANGE * RANGE && from.hasLineOfSight(other))
				.stream()
				.min(Comparator.comparingDouble(other -> other.distanceToSqr(from)))
				.orElse(null);
	}

	private static void aim(AbstractArrow projectile, Vec3 from, LivingEntity target) {
		Vec3 aim = target.getBoundingBox().getCenter().subtract(from);
		double ticks = aim.length() / SPEED;
		// Vise un peu plus haut pour compenser la chute du projectile (0,05 bloc par tick²).
		projectile.shoot(aim.x, aim.y + 0.025 * ticks * ticks, aim.z, (float) SPEED, 0.0F);
	}
}
