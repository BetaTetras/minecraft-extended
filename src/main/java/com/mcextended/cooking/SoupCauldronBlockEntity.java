package com.mcextended.cooking;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Ce qu'il y a dans la marmite : les ingrédients, l'avancée de la cuisson, puis la soupe une fois cuite. */
public class SoupCauldronBlockEntity extends BlockEntity {
	private final List<ItemStack> ingredients = new ArrayList<>();
	private int cookTime;
	private Soup.Result result;

	public SoupCauldronBlockEntity(BlockPos pos, BlockState state) {
		super(CookingContent.SOUP_CAULDRON_ENTITY, pos, state);
	}

	public List<ItemStack> ingredients() {
		return ingredients;
	}

	public Soup.Result result() {
		return result;
	}

	public int cookTime() {
		return cookTime;
	}

	public boolean isFull() {
		return ingredients.size() >= Soup.MAX_INGREDIENTS;
	}

	/** Ajoute un ingrédient ; la cuisson repart de zéro. */
	public void add(ItemStack ingredient) {
		ingredients.add(ingredient.copyWithCount(1));
		cookTime = 0;
		setChanged();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, SoupCauldronBlockEntity entity) {
		if (state.getValue(SoupCauldronBlock.COOKED) || entity.ingredients.isEmpty() || !SoupCauldronBlock.isHeated(level, pos)) {
			return;
		}
		entity.cookTime++;
		if (entity.cookTime >= Soup.COOK_TICKS) {
			entity.cook((ServerLevel) level, pos, state);
		}
		entity.setChanged();
	}

	/** Termine la cuisson : la soupe est calculée une fois pour toutes. */
	void cook(ServerLevel level, BlockPos pos, BlockState state) {
		result = Soup.compute(level, ingredients);
		level.setBlockAndUpdate(pos, state.setValue(SoupCauldronBlock.COOKED, true)
				.setValue(SoupCauldronBlock.QUALITY, result.quality().ordinal()));
		level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8F, 0.8F);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("Ingredients", ItemStack.CODEC.listOf(), ingredients);
		output.putInt("CookTime", cookTime);
		if (result != null) {
			output.putInt("Nutrition", result.nutrition());
			output.putFloat("Saturation", result.saturation());
			output.putInt("Bad", result.bad());
			if (result.secret() != null) {
				output.putString("Secret", result.secret().name());
			}
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		ingredients.clear();
		input.read("Ingredients", ItemStack.CODEC.listOf()).ifPresent(ingredients::addAll);
		cookTime = input.getIntOr("CookTime", 0);
		int nutrition = input.getIntOr("Nutrition", -1);
		result = nutrition < 0 ? null : new Soup.Result(nutrition, input.getFloatOr("Saturation", 0.0F), input.getIntOr("Bad", 0),
				secret(input.getStringOr("Secret", "")));
	}

	private static SecretSoup secret(String name) {
		for (SecretSoup soup : SecretSoup.values()) {
			if (soup.name().equals(name)) {
				return soup;
			}
		}
		return null;
	}
}
