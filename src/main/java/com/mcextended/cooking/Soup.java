package com.mcextended.cooking;

import com.mcextended.MinecraftExtended;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import org.jspecify.annotations.Nullable;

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
	/** Durée de cuisson après le dernier ingrédient : 30 s. */
	public static final int COOK_TICKS = 600;

	/** Les ingrédients qui ne nourrissent pas mais vont dans une soupe (sucre, œufs, champignons…). */
	public static final TagKey<Item> EXTRA_INGREDIENTS = TagKey.create(Registries.ITEM, MinecraftExtended.id("soup_ingredients"));
	/** Effets négatifs possibles d'un ragoût suspect raté (durée en ticks). */
	private static final List<SuspiciousStewEffects.Entry> BAD_EFFECTS = List.of(
			new SuspiciousStewEffects.Entry(MobEffects.POISON, 240),
			new SuspiciousStewEffects.Entry(MobEffects.WEAKNESS, 180),
			new SuspiciousStewEffects.Entry(MobEffects.BLINDNESS, 220),
			new SuspiciousStewEffects.Entry(MobEffects.NAUSEA, 200),
			new SuspiciousStewEffects.Entry(MobEffects.HUNGER, 300),
			new SuspiciousStewEffects.Entry(MobEffects.WITHER, 160));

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

	/** Le contenu d'un bol ; {@code secret} = la recette secrète reconnue, s'il y en a une. */
	public record Result(int nutrition, float saturation, int bad, @Nullable SecretSoup secret) {
		public Quality quality() {
			return Quality.of(nutrition);
		}
	}

	private Soup() {
	}

	/** Les ingrédients qui gâchent la soupe : elle devient un ragoût suspect. */
	public static boolean isBad(ItemStack stack) {
		return stack.is(Items.ROTTEN_FLESH) || stack.is(Items.SPIDER_EYE) || stack.is(Items.POISONOUS_POTATO) || stack.is(Items.PUFFERFISH);
	}

	/** Tout ce qui se consomme (nourriture, boissons) et quelques ingrédients de cuisine. */
	public static boolean isIngredient(ItemStack stack) {
		return !stack.isEmpty() && (stack.has(DataComponents.FOOD) || stack.has(DataComponents.CONSUMABLE) || stack.is(EXTRA_INGREDIENTS));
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
			if (food != null) {
				nutrition += food.nutrition();
				saturation += food.saturation();
			}
			distinct.add(cooked.getItem());
		}
		float factor = 1.0F + VARIETY_BONUS * distinct.size();
		int perBowl = Mth.clamp(Math.round(nutrition * factor / BOWLS), 1, 20);
		float saturationPerBowl = Math.min(20.0F, saturation * factor / BOWLS);
		SecretSoup secret = bad > 0 ? null : SecretSoup.match(ingredients);
		return new Result(perBowl, Math.round(saturationPerBowl * 10) / 10.0F, bad, secret);
	}

	/**
	 * Un bol de cette soupe. Avec un seul mauvais ingrédient, c'est un ragoût suspect à effet négatif au hasard ;
	 * une recette secrète donne sa propre soupe, avec ses effets.
	 */
	public static ItemStack bowl(Result result, RandomSource random) {
		if (result.bad() > 0) {
			ItemStack stew = new ItemStack(Items.SUSPICIOUS_STEW);
			stew.set(DataComponents.SUSPICIOUS_STEW_EFFECTS, new SuspiciousStewEffects(List.of(BAD_EFFECTS.get(random.nextInt(BAD_EFFECTS.size())))));
			return stew;
		}
		ItemStack stack;
		if (result.secret() != null) {
			// Les effets de la recette sont déjà sur l'objet (voir CookingContent).
			stack = new ItemStack(CookingContent.secretSoupItem(result.secret()));
		} else {
			stack = new ItemStack(CookingContent.soupItem(result.quality()));
		}
		stack.set(DataComponents.FOOD, new FoodProperties(result.nutrition(), result.saturation(), false));
		return stack;
	}
}
