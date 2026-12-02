package com.mcextended.enchant;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * Malédiction d'instabilité (tout objet avec durabilité) : l'objet ne s'use jamais, mais chaque utilisation
 * qui l'aurait usé a 1 chance sur 100 de le casser d'un coup.
 */
public final class Instability {
	public static final float BREAK_CHANCE = 0.01F;

	private Instability() {
	}

	/** Usure réelle à appliquer à la place de {@code change} (déjà réduite par Solidité). */
	public static int durabilityChange(ItemStack stack, ServerLevel level, int change) {
		if (change <= 0 || ModEnchantments.level(stack, ModEnchantments.INSTABILITY) <= 0) {
			return change;
		}
		// Assez d'usure pour atteindre le maximum : l'objet casse.
		return level.getRandom().nextFloat() < BREAK_CHANCE ? stack.getMaxDamage() - stack.getDamageValue() : 0;
	}
}
