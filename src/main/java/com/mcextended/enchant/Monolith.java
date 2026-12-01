package com.mcextended.enchant;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Monolithe (toutes les pièces d'armure, I à III) : accroupi, on reçoit 15, 30 ou 45 % de dégâts en moins par
 * pièce. Les pièces s'additionnent, jusqu'à 60 % au total. Rien contre le vide ni /kill.
 */
public final class Monolith {
	public static final float REDUCTION_PER_LEVEL = 0.15F;
	public static final float MAX_REDUCTION = 0.6F;

	private Monolith() {
	}

	/** Réduction totale (0 à 0,6) pour ce joueur, s'il est accroupi. */
	public static float reduction(LivingEntity entity) {
		if (!(entity instanceof Player player) || !player.isShiftKeyDown()) {
			return 0.0F;
		}
		int levels = 0;
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (slot.isArmor()) {
				levels += ModEnchantments.level(player.getItemBySlot(slot), ModEnchantments.MONOLITH);
			}
		}
		return Math.min(MAX_REDUCTION, REDUCTION_PER_LEVEL * levels);
	}

	static float modifyDamage(LivingEntity target, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return amount;
		}
		return amount * (1.0F - reduction(target));
	}
}
