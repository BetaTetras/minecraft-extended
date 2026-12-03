package com.mcextended.cooking;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/**
 * Le calcul d'une soupe libre : on additionne la nourriture et la saturation des ingrédients (une viande crue
 * compte comme cuite), on ajoute un bonus de variété, puis on partage en 3 bols.
 */
public final class Soup {
	/** Nombre de bols servis par une marmite pleine. */
	public static final int BOWLS = 3;
	public static final int MAX_INGREDIENTS = 5;
	/** +10 % par ingrédient différent. */
	public static final float VARIETY_BONUS = 0.1F;
	/** Chaque mauvais ingrédient retire ceci à la nourriture de chaque bol. */
	public static final int BAD_PENALTY = 1;
	/** Durée de cuisson après le dernier ingrédient : 10 s. */
	public static final int COOK_TICKS = 200;

	/** Les 4 niveaux de soupe, du plus léger au plus copieux, selon la nourriture d'un bol. */
	public enum Quality {
		CLEAR_BROTH("clear_broth", 1, 3),
		SOUP("soup", 5, 6),
		THICK_SOUP("thick_soup", 9, 10),
		HEARTY_STEW("hearty_stew", 13, 14);

		public final String id;
		/** Nourriture minimale d'un bol pour atteindre ce niveau. */
		public final int minNutrition;
		/** Nourriture du bol « par défaut » (inventaire créatif). */
		public final int defaultNutrition;

		Quality(String id, int minNutrition, int defaultNutrition) {
			this.id = id;
			this.minNutrition = minNutrition;
			this.defaultNutrition = defaultNutrition;
		}

		public static Quality of(int nutrition) {
			Quality result = CLEAR_BROTH;
			for (Quality quality : values()) {
				if (nutrition >= quality.minNutrition) {
					result = quality;
				}
			}
			return result;
		}
	}

	/** Le contenu d'un bol. */
	public record Result(int nutrition, float saturation, int bad) {
		public Quality quality() {
			return Quality.of(nutrition);
		}
	}

	private Soup() {
	}

	/** Les ingrédients qui gâchent la soupe. */
	public static boolean isBad(ItemStack stack) {
		return stack.is(Items.ROTTEN_FLESH) || stack.is(Items.SPIDER_EYE) || stack.is(Items.POISONOUS_POTATO) || stack.is(Items.PUFFERFISH);
	}

	public static boolean isIngredient(ItemStack stack) {
		return !stack.isEmpty() && stack.has(DataComponents.FOOD);
	}

	/** L'ingrédient tel qu'il est une fois cuit dans la marmite (même recette que le fumoir). */
	static ItemStack cooked(ServerLevel level, ItemStack stack) {
		SingleRecipeInput input = new SingleRecipeInput(stack.copyWithCount(1));
		ItemStack result = level.recipeAccess().getRecipeFor(RecipeType.SMOKING, input, level)
				.map(holder -> holder.value().assemble(input, level.registryAccess()))
				.orElse(ItemStack.EMPTY);
		return result.has(DataComponents.FOOD) ? result : stack;
	}

	public static Result compute(ServerLevel level, List<ItemStack> ingredients) {
		int nutrition = 0;
		float saturation = 0;
		int bad = 0;
		Set<Item> distinct = new HashSet<>();
		for (ItemStack ingredient : ingredients) {
			if (isBad(ingredient)) {
				bad++;
				continue;
			}
			ItemStack cooked = cooked(level, ingredient);
			FoodProperties food = cooked.get(DataComponents.FOOD);
			if (food == null) {
				continue;
			}
			nutrition += food.nutrition();
			saturation += food.saturation();
			distinct.add(cooked.getItem());
		}
		float factor = 1.0F + VARIETY_BONUS * distinct.size();
		int perBowl = Mth.clamp(Math.round(nutrition * factor / BOWLS) - BAD_PENALTY * bad, 1, 20);
		float saturationPerBowl = Math.min(20.0F, saturation * factor / BOWLS);
		if (bad > 0) {
			saturationPerBowl = Math.max(0.0F, saturationPerBowl - BAD_PENALTY * bad);
		}
		return new Result(perBowl, Math.round(saturationPerBowl * 10) / 10.0F, bad);
	}

	/** Un bol de cette soupe. */
	public static ItemStack bowl(Result result) {
		ItemStack stack = new ItemStack(CookingContent.soupItem(result.quality()));
		stack.set(DataComponents.FOOD, new FoodProperties(result.nutrition(), result.saturation(), false));
		if (result.bad() > 0) {
			stack.set(DataComponents.CONSUMABLE, badEffects(result.bad()));
		}
		return stack;
	}

	/** 1 mauvais ingrédient : nausée ; 2 : nausée et poison ; 3 ou plus : nausée, poison et faim. */
	static Consumable badEffects(int bad) {
		List<MobEffectInstance> effects = new ArrayList<>();
		effects.add(new MobEffectInstance(MobEffects.NAUSEA, bad >= 3 ? 400 : bad == 2 ? 300 : 200, 0));
		if (bad >= 2) {
			effects.add(new MobEffectInstance(MobEffects.POISON, bad >= 3 ? 200 : 100, 0));
		}
		if (bad >= 3) {
			effects.add(new MobEffectInstance(MobEffects.HUNGER, 400, 0));
		}
		return Consumables.defaultFood().onConsume(new ApplyStatusEffectsConsumeEffect(effects)).build();
	}
}
