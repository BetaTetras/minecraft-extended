package com.mcextended.reinforce;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Les objets auxquels un effet peut aller. Un même objet peut être de plusieurs types (la hache : arme et outil). */
public enum EffectCategory {
	/** Tout objet qui a de la durabilité. */
	ALL,
	/** Épées, haches, lances, masse, trident. */
	WEAPON,
	/** Arc, arbalète, trident. */
	RANGED,
	/** Pioches, pelles, haches, houes, cisailles. */
	TOOL,
	/** Casques, plastrons, jambières, bottes (pas les élytres). */
	ARMOR;

	public boolean matches(ItemStack stack) {
		return switch (this) {
			case ALL -> true;
			case WEAPON -> stack.is(ItemTags.WEAPON_ENCHANTABLE) || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES)
					|| stack.is(ItemTags.SPEARS) || stack.is(Items.MACE) || stack.is(Items.TRIDENT);
			case RANGED -> stack.is(ItemTags.BOW_ENCHANTABLE) || stack.is(ItemTags.CROSSBOW_ENCHANTABLE) || stack.is(Items.TRIDENT);
			case TOOL -> stack.is(ItemTags.MINING_ENCHANTABLE);
			case ARMOR -> stack.is(ItemTags.ARMOR_ENCHANTABLE);
		};
	}
}
