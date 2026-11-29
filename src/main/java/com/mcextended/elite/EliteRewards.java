package com.mcextended.elite;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Butin bonus des élites, en plus du butin normal du mob. Plus le rang est haut, mieux c'est. */
public final class EliteRewards {
	private EliteRewards() {
	}

	public static void drop(ServerLevel level, Mob mob, EliteRank rank) {
		dropAt(level, mob, mob.getRandom(), rank);
	}

	/** Fait tomber le butin d'un rang aux pieds de {@code at} (un mob, ou un joueur pour les récompenses d'événement). */
	public static void dropAt(ServerLevel level, Entity at, RandomSource random, EliteRank rank) {
		int xp = switch (rank) {
			case CHARBON -> 5;
			case CUIVRE -> 10;
			case FER -> 18;
			case OR -> 30;
			case DIAMANT -> 50;
			case NETHERITE -> 100;
		};
		ExperienceOrb.award(level, at.position(), xp);

		switch (rank) {
			case CHARBON -> chance(level, at, random, 0.75, Items.COAL, 1, 3);
			case CUIVRE -> chance(level, at, random, 0.75, Items.COPPER_INGOT, 1, 3);
			case FER -> chance(level, at, random, 0.70, Items.IRON_INGOT, 1, 3);
			case OR -> {
				chance(level, at, random, 0.70, Items.GOLD_INGOT, 2, 4);
				chance(level, at, random, 0.08, Items.GOLDEN_APPLE, 1, 1);
			}
			case DIAMANT -> {
				chance(level, at, random, 0.50, Items.DIAMOND, 1, 2);
				chance(level, at, random, 0.15, Items.GOLDEN_APPLE, 1, 1);
			}
			case NETHERITE -> {
				chance(level, at, random, 0.60, Items.NETHERITE_SCRAP, 1, 2);
				chance(level, at, random, 0.80, Items.DIAMOND, 1, 3);
				chance(level, at, random, 0.05, Items.ENCHANTED_GOLDEN_APPLE, 1, 1);
			}
		}
	}

	private static void chance(ServerLevel level, Entity at, RandomSource random, double probability, Item item, int min, int max) {
		if (random.nextDouble() < probability) {
			int count = min + random.nextInt(max - min + 1);
			at.spawnAtLocation(level, new ItemStack(item, count));
		}
	}
}
