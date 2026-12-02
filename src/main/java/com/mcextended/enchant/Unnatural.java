package com.mcextended.enchant;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Contre nature (arc, niveau unique) : les flèches vont tout droit, sans gravité, sur 40 blocs ; ensuite elles
 * retombent normalement. Elles font 15 % de dégâts en moins.
 */
public final class Unnatural {
	public static final double STRAIGHT_DISTANCE = 40.0;
	public static final float DAMAGE_FACTOR = 0.85F;

	/** Point de départ des flèches encore « en ligne droite » (côté serveur seulement). */
	private static final Map<AbstractArrow, Vec3> STARTS = new WeakHashMap<>();

	private Unnatural() {
	}

	public static boolean has(ItemStack weapon) {
		return weapon != null && ModEnchantments.level(weapon, ModEnchantments.UNNATURAL) > 0;
	}

	/** À chaque tick d'une flèche, côté serveur (la gravité coupée est envoyée au client). */
	public static void tick(AbstractArrow arrow, boolean inGround) {
		if (arrow.level().isClientSide() || arrow instanceof ThrownWeapon) {
			return;
		}
		Vec3 start = STARTS.get(arrow);
		if (start == null) {
			if (arrow.tickCount > 1 || !has(arrow.getWeaponItem())) {
				return;
			}
			start = arrow.position();
			STARTS.put(arrow, start);
			arrow.setNoGravity(true);
		}
		// Plantée, ou 40 blocs parcourus : la gravité revient.
		if (inGround || arrow.position().distanceToSqr(start) > STRAIGHT_DISTANCE * STRAIGHT_DISTANCE) {
			arrow.setNoGravity(false);
			STARTS.remove(arrow);
		}
	}

	static float modifyDamage(net.minecraft.world.damagesource.DamageSource source, float amount) {
		if (source.getDirectEntity() instanceof AbstractArrow arrow && !(arrow instanceof ThrownWeapon) && has(arrow.getWeaponItem())) {
			return amount * DAMAGE_FACTOR;
		}
		return amount;
	}
}
