package com.mcextended.kraken;

import com.mcextended.enchant.ModEnchantments;
import com.mcextended.meteor.MeteorContent;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ce que lâche le Calamar géant de l'End : le livre « Terreur du Vide », le trophée « Tentacule du Calamar »,
 * beaucoup d'expérience et des richesses de l'End.
 */
public final class KrakenRewards {
	public static final int XP = 2000;
	/** Un seul calamar par monde : ces essences sont les seules du monde. */
	public static final int VOID_ESSENCES = 8;

	/** Objet, quantité minimum, quantité maximum. */
	private record Loot(Item item, int min, int max) {
	}

	private static final List<Loot> LOOT = List.of(
			new Loot(MeteorContent.ASTERITE_UPGRADE_SMITHING_TEMPLATE, 2, 2),
			new Loot(MeteorContent.ASTERITE_FRAGMENT, 4, 8),
			new Loot(Items.SHULKER_SHELL, 6, 10),
			new Loot(Items.ENDER_PEARL, 8, 16),
			new Loot(Items.DRAGON_BREATH, 3, 6));

	private KrakenRewards() {
	}

	/** Tout tombe au centre de l'île (pas dans le vide), ou aux pieds du joueur qui l'a vaincu. */
	public static void give(ServerLevel level, Vec3 center, @Nullable ServerPlayer killer) {
		Vec3 at = killer != null && killer.onGround() ? killer.position() : center;
		RandomSource random = level.getRandom();
		ExperienceOrb.award(level, at, XP);
		drop(level, at, createVoidTerrorBook(level));
		drop(level, at, new ItemStack(KrakenContent.TROPHY_ITEM));
		drop(level, at, new ItemStack(KrakenContent.VOID_ESSENCE, VOID_ESSENCES));
		for (Loot loot : LOOT) {
			drop(level, at, new ItemStack(loot.item(), loot.min() + random.nextInt(loot.max() - loot.min() + 1)));
		}
	}

	private static void drop(ServerLevel level, Vec3 at, ItemStack stack) {
		ItemEntity item = new ItemEntity(level, at.x, at.y + 0.5, at.z, stack, 0.0, 0.15, 0.0);
		item.setDefaultPickUpDelay();
		level.addFreshEntity(item);
	}

	/** Le livre légendaire (nom violet) : seul moyen d'obtenir Terreur du Vide. */
	public static ItemStack createVoidTerrorBook(ServerLevel level) {
		var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		ItemStack book = EnchantmentHelper.createBook(new EnchantmentInstance(enchantments.getOrThrow(ModEnchantments.VOID_TERROR), 1));
		book.set(DataComponents.RARITY, Rarity.EPIC);
		return book;
	}
}
