package com.mcextended.cooking;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Les recettes secrètes de l'auteur : les 5 ingrédients exacts (dans n'importe quel ordre) donnent une soupe spéciale
 * qui nourrit comme une soupe libre et donne en plus ses effets. Aucun indice dans le jeu.
 */
public enum SecretSoup {
	GRANDMA("grandma_soup", List.of(Items.CARROT, Items.POTATO, Items.POTATO, Items.BEEF, Items.BEEF),
			effect(MobEffects.REGENERATION, 30, 0)),
	MEAT("meat_soup", List.of(Items.BEEF, Items.PORKCHOP, Items.MUTTON, Items.CHICKEN, Items.CHICKEN),
			effect(MobEffects.STRENGTH, 180, 0)),
	FISH("fish_soup", List.of(Items.CARROT, Items.POTATO, Items.BEETROOT, Items.COD, Items.COD),
			effect(MobEffects.WATER_BREATHING, 300, 0), effect(MobEffects.DOLPHINS_GRACE, 60, 0)),
	SWEET("sweet_soup", List.of(Items.SUGAR, Items.EGG, Items.APPLE, Items.SWEET_BERRIES, Items.GLOW_BERRIES),
			effect(MobEffects.SPEED, 180, 0)),
	GOLDEN("golden_soup", List.of(Items.GOLDEN_CARROT, Items.GOLDEN_APPLE, Items.HONEY_BOTTLE, Items.GLISTERING_MELON_SLICE, Items.BLUE_EGG),
			effect(MobEffects.REGENERATION, 10, 1), effect(MobEffects.ABSORPTION, 120, 1)),
	/** Terre-mer-air : une viande de chaque milieu. */
	TERREMERAIR("terremerair_soup", List.of(Items.CHICKEN, Items.SALMON, Items.BEEF, Items.POTATO, Items.CARROT),
			effect(MobEffects.SPEED, 120, 0), effect(MobEffects.DOLPHINS_GRACE, 120, 0), effect(MobEffects.SLOW_FALLING, 120, 0));

	public final String id;
	private final Map<Item, Integer> recipe = new HashMap<>();
	private final List<MobEffectInstance> effects;

	SecretSoup(String id, List<Item> ingredients, MobEffectInstance... effects) {
		this.id = id;
		for (Item item : ingredients) {
			recipe.merge(item, 1, Integer::sum);
		}
		this.effects = List.of(effects);
	}

	private static MobEffectInstance effect(Holder<MobEffect> effect, int seconds, int amplifier) {
		return new MobEffectInstance(effect, seconds * 20, amplifier);
	}

	/** Une copie des effets, à donner au joueur qui boit la soupe. */
	public List<MobEffectInstance> effects() {
		return effects.stream().map(MobEffectInstance::new).toList();
	}

	/** La recette secrète qui correspond exactement à ces ingrédients, ou {@code null}. */
	public static SecretSoup match(List<ItemStack> ingredients) {
		Map<Item, Integer> counts = new HashMap<>();
		for (ItemStack stack : ingredients) {
			counts.merge(stack.getItem(), 1, Integer::sum);
		}
		for (SecretSoup soup : values()) {
			if (soup.recipe.equals(counts)) {
				return soup;
			}
		}
		return null;
	}
}
