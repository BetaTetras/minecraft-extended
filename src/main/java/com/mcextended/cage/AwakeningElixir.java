package com.mcextended.cage;

import com.mcextended.MinecraftExtended;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import org.jspecify.annotations.Nullable;

/**
 * L'élixir d'éveil : une potion d'alambic (même fiole que les potions vanilla) qui recharge une cage récupérée.
 * Il ne se boit pas, ne devient ni potion jetable ni persistante.
 *
 * <ul>
 *   <li>I = potion étrange + éclat d'améthyste : +50, violet améthyste, nom blanc.</li>
 *   <li>II = élixir I + larme de ghast : +150, blanc nacré bleuté, nom jaune.</li>
 *   <li>III = élixir II + souffle du dragon : +500, magenta profond, nom violet clair.</li>
 * </ul>
 */
public enum AwakeningElixir {
	I(1, 50, 0x9B5FD6, Rarity.COMMON, Items.AMETHYST_SHARD),
	II(2, 150, 0xDDE9F8, Rarity.UNCOMMON, Items.GHAST_TEAR),
	III(3, 500, 0xA8137A, Rarity.EPIC, Items.DRAGON_BREATH);

	/** Numéro de l'élixir (1 à 3), aussi gardé dans la cage pour la couleur des particules. */
	public final int level;
	/** Apparitions ajoutées à la réserve. */
	public final int amount;
	/** Couleur du liquide et des particules (RVB). */
	public final int color;
	public final Rarity rarity;
	/** Ingrédient à mettre dans l'alambic pour obtenir cet élixir. */
	public final Item ingredient;
	private Holder<Potion> potion;

	AwakeningElixir(int level, int amount, int color, Rarity rarity, Item ingredient) {
		this.level = level;
		this.amount = amount;
		this.color = color;
		this.rarity = rarity;
		this.ingredient = ingredient;
	}

	static void registerPotions() {
		for (AwakeningElixir elixir : values()) {
			// Le nom sert à la traduction : item.minecraft.potion.effect.mcextended_awakening_1, etc.
			elixir.potion = Registry.registerForHolder(BuiltInRegistries.POTION, MinecraftExtended.id("awakening_" + elixir.level),
					new Potion("mcextended_awakening_" + elixir.level));
		}
	}

	public Holder<Potion> potion() {
		return potion;
	}

	public int argb() {
		return ARGB.opaque(color);
	}

	/** La potion d'où l'on part dans l'alambic pour obtenir cet élixir. */
	public Holder<Potion> base() {
		return this == I ? Potions.AWKWARD : values()[ordinal() - 1].potion;
	}

	public ItemStack createStack() {
		return PotionContents.createItemStack(Items.POTION, potion);
	}

	public static @Nullable AwakeningElixir byLevel(int level) {
		for (AwakeningElixir elixir : values()) {
			if (elixir.level == level) {
				return elixir;
			}
		}
		return null;
	}

	public static @Nullable AwakeningElixir of(@Nullable Holder<Potion> potion) {
		if (potion == null) {
			return null;
		}
		for (AwakeningElixir elixir : values()) {
			if (elixir.potion != null && potion.is(elixir.potion)) {
				return elixir;
			}
		}
		return null;
	}

	/** L'élixir porté par cet objet, quelle que soit la fiole (normale, jetable…). */
	public static @Nullable AwakeningElixir ofAny(ItemStack stack) {
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		return contents == null ? null : of(contents.potion().orElse(null));
	}

	/** L'élixir d'une fiole normale (la seule forme utilisable). */
	public static @Nullable AwakeningElixir of(ItemStack stack) {
		return stack.is(Items.POTION) ? ofAny(stack) : null;
	}

	/** L'élixir que donnerait cette potion avec cet ingrédient dans l'alambic, ou null. */
	public static @Nullable AwakeningElixir recipeResult(ItemStack input, ItemStack ingredient) {
		PotionContents contents = input.get(DataComponents.POTION_CONTENTS);
		if (contents == null || contents.potion().isEmpty()) {
			return null;
		}
		for (AwakeningElixir elixir : values()) {
			if (ingredient.is(elixir.ingredient) && contents.potion().get().is(elixir.base())) {
				return elixir;
			}
		}
		return null;
	}
}
