package com.mcextended.enchant;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;

/** Gourmet (casque, I à III) : la nourriture rassasie 20, 40 ou 60 % de plus (faim et saturation). */
public final class Gourmet {
	public static final float BONUS_PER_LEVEL = 0.2F;

	private Gourmet() {
	}

	/** La nourriture telle que ce joueur la mange. */
	public static FoodProperties apply(Player player, FoodProperties food) {
		int level = ModEnchantments.level(player.getItemBySlot(EquipmentSlot.HEAD), ModEnchantments.GOURMET);
		if (level <= 0) {
			return food;
		}
		float factor = 1.0F + BONUS_PER_LEVEL * level;
		return new FoodProperties(Math.round(food.nutrition() * factor), food.saturation() * factor, food.canAlwaysEat());
	}
}
