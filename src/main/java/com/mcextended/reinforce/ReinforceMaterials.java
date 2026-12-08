package com.mcextended.reinforce;

import com.mcextended.capture.SoulOrb;
import com.mcextended.meteor.MeteorContent;
import com.mcextended.ruby.RubyContent;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Repairable;

/**
 * Le matériau d'un renforcement (1 unité) et son coût en niveaux d'XP.
 *
 * <p>Le matériau est celui qui répare l'objet à l'enclume. Pour un objet qui n'en a pas, c'est la ressource de
 * sa recette : ficelle (arc, arbalète, cannes), éclat de prismarine (trident), fer (cisailles, briquet)…
 */
public final class ReinforceMaterials {
	/** Objets sans matériau de réparation clair (ou dont on veut un autre matériau). */
	private static final Map<Item, Item> RECIPE_MATERIAL = Map.ofEntries(
			Map.entry(Items.BOW, Items.STRING),
			Map.entry(Items.CROSSBOW, Items.STRING),
			Map.entry(Items.FISHING_ROD, Items.STRING),
			Map.entry(Items.CARROT_ON_A_STICK, Items.STRING),
			Map.entry(Items.WARPED_FUNGUS_ON_A_STICK, Items.STRING),
			Map.entry(Items.ELYTRA, Items.PHANTOM_MEMBRANE),
			Map.entry(Items.TRIDENT, Items.PRISMARINE_SHARD),
			Map.entry(Items.SHEARS, Items.IRON_INGOT),
			Map.entry(Items.FLINT_AND_STEEL, Items.IRON_INGOT),
			Map.entry(Items.BRUSH, Items.COPPER_INGOT),
			Map.entry(SoulOrb.ITEM, Items.AMETHYST_SHARD));

	/** Matériau d'un objet du mod ou d'un autre mod qu'on ne connaît pas. */
	private static final Item FALLBACK = Items.IRON_INGOT;

	private ReinforceMaterials() {
	}

	/** Un objet peut être renforcé s'il a de la durabilité. */
	public static boolean canReinforce(ItemStack stack) {
		return !stack.isEmpty() && stack.has(DataComponents.MAX_DAMAGE);
	}

	/** Le matériau qui convient pour cet objet. */
	public static boolean isMaterialFor(ItemStack item, ItemStack material) {
		if (!canReinforce(item) || material.isEmpty()) {
			return false;
		}
		Item fixed = RECIPE_MATERIAL.get(item.getItem());
		if (fixed != null) {
			return material.is(fixed);
		}
		Repairable repairable = item.get(DataComponents.REPAIRABLE);
		return repairable != null ? repairable.isValidRepairItem(material) : material.is(FALLBACK);
	}

	/** Le nom du matériau à afficher dans la fenêtre (le premier, s'il y en a plusieurs). */
	public static Component materialName(ItemStack item) {
		Item fixed = RECIPE_MATERIAL.get(item.getItem());
		if (fixed != null) {
			return fixed.getName();
		}
		Repairable repairable = item.get(DataComponents.REPAIRABLE);
		if (repairable == null) {
			return FALLBACK.getName();
		}
		HolderSet<Item> items = repairable.items();
		if (items.size() == 0) {
			return FALLBACK.getName();
		}
		Holder<Item> first = items.get(0);
		Component name = first.value().getName();
		return items.size() > 1 ? Component.translatable("mcextended.reinforce.material_or_other", name) : name;
	}

	/** Coût en niveaux : fer, chaîne, or, cuivre 3 ; diamant 5 ; rubis et astérite 8 ; netherite 10 ; le reste 2. */
	public static int xpCost(ItemStack material) {
		if (material.is(Items.NETHERITE_INGOT)) {
			return 10;
		}
		if (material.is(RubyContent.RUBY) || material.is(MeteorContent.ASTERITE_INGOT)) {
			return 8;
		}
		if (material.is(Items.DIAMOND)) {
			return 5;
		}
		if (material.is(Items.IRON_INGOT) || material.is(Items.GOLD_INGOT) || material.is(Items.COPPER_INGOT)) {
			return 3;
		}
		return 2;
	}
}
