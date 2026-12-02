package com.mcextended.enchant;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * Gourmandise (plastron, I à II) : blessé, chaque point d'expérience ramassé soigne 0,5 ou 1 PV au lieu d'aller
 * dans la barre. L'expérience qui soigne est perdue ; à vie pleine, elle va dans la barre.
 */
public final class Gluttony {
	public static final float HEAL_PER_LEVEL = 0.5F;

	private Gluttony() {
	}

	/** Soigne avec l'expérience reçue ; renvoie les points qui restent pour la barre. */
	public static int heal(Player player, int points) {
		int level = ModEnchantments.level(player.getItemBySlot(EquipmentSlot.CHEST), ModEnchantments.GLUTTONY);
		float missing = player.getMaxHealth() - player.getHealth();
		if (level <= 0 || points <= 0 || missing <= 0.0F || !player.isAlive()) {
			return points;
		}
		float perPoint = HEAL_PER_LEVEL * level;
		int used = Math.min(points, (int) Math.ceil(missing / perPoint));
		player.heal(used * perPoint);
		return points - used;
	}

	/** Donne de l'expérience au joueur en passant par Gourmandise. */
	public static void give(Player player, int points) {
		int left = heal(player, points);
		if (left > 0) {
			player.giveExperiencePoints(left);
		}
	}
}
