package com.mcextended.drink;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Ce qui fermente dans le tonneau, depuis quand, et combien de bouteilles il reste. */
public class FermentingBarrelBlockEntity extends IngredientsBlockEntity {
	/** Bouteilles servies par un tonneau. */
	public static final int BOTTLES = 3;

	private @Nullable Drink drink;
	/** Temps du monde au début de la fermentation : elle avance même quand le joueur est loin. */
	private long startedAt;
	private int bottles;

	public FermentingBarrelBlockEntity(BlockPos pos, BlockState state) {
		super(DrinkContent.BARREL_ENTITY, pos, state);
	}

	public @Nullable Drink drink() {
		return drink;
	}

	public int bottles() {
		return bottles;
	}

	/** Ferme le tonneau si les ingrédients forment une recette. */
	public boolean seal(long gameTime) {
		drink = Drink.match(Drink.Maker.BARREL, ingredients);
		if (drink == null) {
			return false;
		}
		ingredients.clear();
		startedAt = gameTime;
		bottles = BOTTLES;
		setChanged();
		return true;
	}

	/** Temps de fermentation, en ticks. */
	public long age(long gameTime) {
		return gameTime - startedAt;
	}

	/** Remplit une bouteille, ou rien si ce n'est pas encore prêt. */
	public ItemStack serve(long gameTime) {
		Fermentation quality = Fermentation.after(age(gameTime));
		if (drink == null || quality == null) {
			return ItemStack.EMPTY;
		}
		ItemStack result = DrinkContent.alcohol(drink, quality);
		if (--bottles <= 0) {
			drink = null;
		}
		setChanged();
		return result;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (drink != null) {
			output.putString("Drink", drink.id);
			output.putLong("StartedAt", startedAt);
			output.putInt("Bottles", bottles);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		String id = input.getStringOr("Drink", "");
		drink = null;
		for (Drink candidate : Drink.values()) {
			if (candidate.id.equals(id)) {
				drink = candidate;
			}
		}
		startedAt = input.getLongOr("StartedAt", 0L);
		bottles = input.getIntOr("Bottles", 0);
	}
}
