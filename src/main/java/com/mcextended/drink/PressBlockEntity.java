package com.mcextended.drink;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Les fruits posés dans le pressoir. */
public class PressBlockEntity extends IngredientsBlockEntity {
	public PressBlockEntity(BlockPos pos, BlockState state) {
		super(DrinkContent.PRESS_ENTITY, pos, state);
	}

	/** Presse tout : la boisson obtenue, ou rien si le mélange ne va pas (les ingrédients restent alors). */
	public ItemStack press() {
		Drink drink = Drink.match(Drink.Maker.PRESS, ingredients);
		if (drink == null) {
			return ItemStack.EMPTY;
		}
		ItemStack result = drink == Drink.SMOOTHIE ? DrinkContent.smoothie(SmoothieFruit.mix(ingredients)) : new ItemStack(DrinkContent.item(drink));
		ingredients.clear();
		setChanged();
		return result;
	}
}
