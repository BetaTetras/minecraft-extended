package com.mcextended.enchant;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;

/**
 * Voracité (pioche, niveau unique) : chaque bloc de pierre ou d'ardoise des abîmes miné a 1 chance sur 4
 * de donner 1 point d'expérience. On ne l'obtient qu'avec le livre lâché par le Dévoreur des Profondeurs.
 */
public final class Voracity {
	/** Chance de gagner de l'XP pour chaque bloc de roche miné. */
	public static final float CHANCE = 0.25F;
	public static final int XP = 1;

	private Voracity() {
	}

	static void register() {
		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
			if (world instanceof ServerLevel level && !player.isCreative() && state.is(BlockTags.BASE_STONE_OVERWORLD)
					&& ModEnchantments.level(player.getMainHandItem(), ModEnchantments.VORACITY) > 0
					&& level.getRandom().nextFloat() < CHANCE) {
				ExperienceOrb.award(level, Vec3.atCenterOf(pos), XP);
			}
		});
	}
}
