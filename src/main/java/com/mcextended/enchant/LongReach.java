package com.mcextended.enchant;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * Long bras : la portée en plus (attribut défini en JSON) ne sert qu'à miner. Poser un bloc, ouvrir un
 * coffre ou utiliser un objet sur un bloc garde la portée normale (voir les mixins de {@code useItemOn}).
 */
public final class LongReach {
	private LongReach() {
	}

	/** Blocs de portée ajoutés par l'outil tenu en main (0 sans Long bras). */
	public static int bonus(Player player) {
		return ModEnchantments.level(player.getMainHandItem(), ModEnchantments.LONG_REACH);
	}

	/** Vrai si le bloc n'est atteignable que grâce à Long bras : on peut le miner, pas l'utiliser. */
	public static boolean onlyReachableByMining(Player player, BlockPos pos, double margin) {
		int bonus = bonus(player);
		if (bonus <= 0) {
			return false;
		}
		double range = player.blockInteractionRange() - bonus + margin;
		return new AABB(pos).distanceToSqr(player.getEyePosition()) >= range * range;
	}
}
