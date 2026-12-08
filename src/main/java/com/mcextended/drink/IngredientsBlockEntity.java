package com.mcextended.drink;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Un appareil où l'on met jusqu'à 4 ingrédients (pressoir, tonneau). */
abstract class IngredientsBlockEntity extends BlockEntity {
	private static final int MAX_INGREDIENTS = 4;

	protected final List<ItemStack> ingredients = new ArrayList<>();

	protected IngredientsBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	public List<ItemStack> ingredients() {
		return ingredients;
	}

	public boolean isFull() {
		return ingredients.size() >= MAX_INGREDIENTS;
	}

	public void add(ItemStack ingredient) {
		ingredients.add(ingredient.copyWithCount(1));
		setChanged();
	}

	/** Reprend le dernier ingrédient. Un liquide versé (miel, eau) est perdu : son récipient a déjà été rendu. */
	public ItemStack takeBack() {
		ItemStack last = ingredients.removeLast();
		setChanged();
		return last.has(DataComponents.USE_REMAINDER) ? ItemStack.EMPTY : last;
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		while (level != null && !ingredients.isEmpty()) {
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), takeBack());
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("Ingredients", ItemStack.CODEC.listOf(), ingredients);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		ingredients.clear();
		input.read("Ingredients", ItemStack.CODEC.listOf()).ifPresent(ingredients::addAll);
	}
}
