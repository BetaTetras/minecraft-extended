package com.mcextended.enchant;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Affinité aérienne (élytres, I à III) : environ 10, 20 ou 30 % de vitesse en plus en vol plané.
 *
 * <p>Le jeu freine le vol plané de 1 % par tick à l'horizontale ; on freine un peu moins, ce qui relève la
 * vitesse de croisière de 10 % par niveau sans accélération soudaine. Le calcul tourne côté client (c'est
 * lui qui déplace le joueur).
 */
public final class AirAffinity {
	public static final float BONUS_PER_LEVEL = 0.1F;
	/** Freinage horizontal du jeu en vol plané (vitesse gardée à chaque tick). */
	private static final double VANILLA_DRAG = 0.99;

	private AirAffinity() {
	}

	/** Vitesse gardée en plus à chaque tick pour ce niveau. */
	public static double extraKept(int level) {
		double bonus = BONUS_PER_LEVEL * level;
		// Vitesse de croisière ∝ 1 / (1 - freinage) : on divise la perte par (1 + bonus).
		return (1.0 - VANILLA_DRAG) * bonus / (1.0 + bonus);
	}

	/** {@code before} : la vitesse juste avant le freinage du jeu ; {@code result} : après. */
	public static Vec3 adjust(LivingEntity entity, Vec3 before, Vec3 result) {
		int level = ModEnchantments.level(entity.getItemBySlot(EquipmentSlot.CHEST), ModEnchantments.AIR_AFFINITY);
		if (level <= 0) {
			return result;
		}
		double extra = extraKept(level);
		return result.add(before.x * extra, 0.0, before.z * extra);
	}
}
