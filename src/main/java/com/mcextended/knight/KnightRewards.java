package com.mcextended.knight;

import com.mcextended.enchant.ModEnchantments;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

/** Ce que lâche le Chevalier déchu : le livre légendaire « L'âme spectrale » et beaucoup d'expérience. */
public final class KnightRewards {
	public static final int XP = 1000;

	private KnightRewards() {
	}

	public static void give(ServerLevel level, FallenKnightEntity knight, ServerPlayer killer) {
		Entity receiver = killer != null ? killer : knight;
		ExperienceOrb.award(level, receiver.position(), XP);
		receiver.spawnAtLocation(level, createSpectralSoulBook(level));
		if (killer != null) {
			level.playSound(null, killer.getX(), killer.getY(), killer.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
		}
	}

	/** Le livre légendaire (nom violet) : seul moyen d'obtenir L'âme spectrale. */
	public static ItemStack createSpectralSoulBook(ServerLevel level) {
		var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		ItemStack book = EnchantmentHelper.createBook(new EnchantmentInstance(enchantments.getOrThrow(ModEnchantments.SPECTRAL_SOUL), 1));
		book.set(DataComponents.RARITY, Rarity.EPIC);
		return book;
	}
}
