package com.mcextended.drink;

import com.mcextended.meteor.MeteorContent;
import com.mcextended.ruby.RubyContent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import org.jspecify.annotations.Nullable;

/** Toutes les boissons : où elles se font, leurs ingrédients exacts (dans n'importe quel ordre), leurs effets. */
public enum Drink {
	// Alcools : 4 ingrédients + un seau d'eau dans le tonneau.
	MEAD("mead", 1, four(Items.HONEY_BOTTLE), effect(MobEffects.REGENERATION, 15)),
	BERRY_LIQUOR("berry_liquor", 1, four(Items.SWEET_BERRIES), effect(MobEffects.SPEED, 90), effect(MobEffects.JUMP_BOOST, 90)),
	WHEAT_VODKA("wheat_vodka", 2, four(Items.WHEAT), effect(MobEffects.RESISTANCE, 60)),
	CIDER("cider", 1, four(Items.APPLE), effect(MobEffects.ABSORPTION, 120)),
	GLOW_WINE("glow_wine", 1, four(Items.GLOW_BERRIES), effect(MobEffects.NIGHT_VISION, 300)),
	GROG("grog", 1, four(Items.SUGAR_CANE), effect(DrinkEffects.WARMTH, 180)),
	NETHER_LIQUEUR("nether_liqueur", 2, List.of(Items.NETHER_WART, Items.NETHER_WART, Items.NETHER_WART, Items.MAGMA_CREAM),
			effect(MobEffects.FIRE_RESISTANCE, 180)),
	// Breuvages secrets.
	STAR_SAP("star_sap", 1, List.of(MeteorContent.ASTERITE_FRAGMENT, Items.HONEY_BOTTLE, Items.GLOW_BERRIES, Items.GLOW_BERRIES),
			effect(MobEffects.SLOW_FALLING, 45), new MobEffectInstance(MobEffects.JUMP_BOOST, 45 * 20, 1)),
	BLOOD_MOON("blood_moon", 1, List.of(RubyContent.RUBY, Items.NETHER_WART, Items.SWEET_BERRIES, Items.SWEET_BERRIES)),
	TRACKER_EYE("tracker_eye", 1, List.of(Items.SPIDER_EYE, Items.AMETHYST_SHARD, Items.WHEAT, Items.WHEAT)),
	EMBER_BREATH("ember_breath", 2, List.of(Items.BLAZE_POWDER, Items.GUNPOWDER, Items.POTATO, Items.POTATO)),

	// Boissons froides : pressoir.
	APPLE_JUICE("apple_juice", Maker.PRESS, List.of(Items.APPLE, Items.APPLE)),
	MELON_JUICE("melon_juice", Maker.PRESS, List.of(Items.MELON_SLICE, Items.MELON_SLICE, Items.MELON_SLICE), effect(DrinkEffects.SLOW_HUNGER, 120)),
	GOLDEN_CARROT_JUICE("golden_carrot_juice", Maker.PRESS, List.of(Items.GOLDEN_CARROT, Items.CARROT), effect(MobEffects.NIGHT_VISION, 60)),
	CACTUS_LEMONADE("cactus_lemonade", Maker.PRESS, List.of(Items.CACTUS, Items.CACTUS, Items.SUGAR), effect(MobEffects.FIRE_RESISTANCE, 20)),
	KELP_MILK("kelp_milk", Maker.PRESS, List.of(Items.KELP, Items.KELP, Items.KELP), effect(MobEffects.WATER_BREATHING, 60)),
	/** {@code POTION} = une bouteille d'eau (voir {@link #isIngredient}). */
	END_SODA("end_soda", Maker.PRESS, List.of(Items.CHORUS_FRUIT, Items.CHORUS_FRUIT, Items.POTION), effect(DrinkEffects.FIZZY, 30)),
	/** Mélange libre : pas de recette, voir {@link SmoothieFruit}. */
	SMOOTHIE("smoothie", Maker.PRESS, List.of()),

	// Boissons chaudes : marmite.
	HOT_CHOCOLATE("hot_chocolate", Maker.CAULDRON, List.of(Items.COCOA_BEANS, Items.MILK_BUCKET, Items.SUGAR), effect(DrinkEffects.WARMTH, 300)),
	HERBAL_TEA("herbal_tea", Maker.CAULDRON, List.of(Items.DANDELION, Items.DANDELION, Items.SUGAR)),
	COFFEE("coffee", Maker.CAULDRON, List.of(Items.COCOA_BEANS, Items.COCOA_BEANS, Items.COCOA_BEANS), effect(MobEffects.HASTE, 90)),
	GLOW_INFUSION("glow_infusion", Maker.CAULDRON, List.of(Items.GLOW_BERRIES, Items.GLOW_BERRIES, Items.SUGAR), effect(MobEffects.NIGHT_VISION, 120)),
	HONEY_SYRUP("honey_syrup", Maker.CAULDRON, List.of(Items.HONEY_BOTTLE, Items.HONEY_BOTTLE, Items.SUGAR)),
	CHOCOLATE_MILK("chocolate_milk", Maker.CAULDRON, List.of(Items.COCOA_BEANS, Items.MILK_BUCKET));

	/** L'endroit où se fait une boisson. */
	public enum Maker { BARREL, PRESS, CAULDRON }

	public static final Set<Drink> SECRETS = Set.of(STAR_SAP, BLOOD_MOON, TRACKER_EYE, EMBER_BREATH);
	/** Les effets qui gagnent un niveau quand l'alcool est vieilli (les autres durent 3 fois plus longtemps). */
	private static final Set<Holder<MobEffect>> LEVELED = Set.of(MobEffects.REGENERATION, MobEffects.SPEED, MobEffects.JUMP_BOOST,
			MobEffects.RESISTANCE, MobEffects.ABSORPTION);

	public final String id;
	public final Maker maker;
	/** Niveaux d'ivresse ajoutés par un verre. */
	public final int alcohol;
	private final Map<Item, Integer> recipe;
	private final List<MobEffectInstance> effects;

	Drink(String id, int alcohol, List<Item> ingredients, MobEffectInstance... effects) {
		this(id, Maker.BARREL, alcohol, ingredients, effects);
	}

	Drink(String id, Maker maker, List<Item> ingredients, MobEffectInstance... effects) {
		this(id, maker, 0, ingredients, effects);
	}

	Drink(String id, Maker maker, int alcohol, List<Item> ingredients, MobEffectInstance... effects) {
		this.id = id;
		this.maker = maker;
		this.alcohol = alcohol;
		this.recipe = count(ingredients);
		this.effects = List.of(effects);
	}

	private static List<Item> four(Item item) {
		return Collections.nCopies(4, item);
	}

	private static Map<Item, Integer> count(List<Item> items) {
		Map<Item, Integer> counts = new HashMap<>();
		items.forEach(item -> counts.merge(item, 1, Integer::sum));
		return counts;
	}

	private static MobEffectInstance effect(Holder<MobEffect> effect, int seconds) {
		return new MobEffectInstance(effect, seconds * 20);
	}

	/** Les effets d'un verre de cette qualité ({@code YOUNG} pour les boissons sans alcool). */
	public List<MobEffectInstance> effects(Fermentation quality) {
		List<MobEffectInstance> result = new ArrayList<>();
		for (MobEffectInstance base : effects) {
			boolean leveled = LEVELED.contains(base.getEffect());
			float duration = quality == Fermentation.AGED && !leveled ? 3.0F : quality.duration;
			result.add(new MobEffectInstance(base.getEffect(), Math.round(base.getDuration() * duration),
					base.getAmplifier() + (leveled ? quality.bonus : 0)));
		}
		return result;
	}

	/** Vrai si cet objet entre dans au moins une recette de cet appareil. */
	public static boolean isIngredient(Maker maker, ItemStack stack) {
		if (stack.is(Items.POTION) && !stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) {
			return false;
		}
		for (Drink drink : values()) {
			if (drink.maker == maker && drink.recipe.containsKey(stack.getItem())) {
				return true;
			}
		}
		return maker == Maker.PRESS && SmoothieFruit.of(stack) != null;
	}

	/** La boisson faite avec exactement ces ingrédients, ou {@code null}. */
	public static @Nullable Drink match(Maker maker, List<ItemStack> ingredients) {
		if (ingredients.isEmpty()) {
			return null;
		}
		Map<Item, Integer> counts = count(ingredients.stream().map(ItemStack::getItem).toList());
		for (Drink drink : values()) {
			if (drink.maker == maker && drink.recipe.equals(counts)) {
				return drink;
			}
		}
		return maker == Maker.PRESS && SmoothieFruit.mix(ingredients) != null ? SMOOTHIE : null;
	}
}
