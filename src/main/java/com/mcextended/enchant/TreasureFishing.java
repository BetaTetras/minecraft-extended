package com.mcextended.enchant;

import com.mcextended.ruby.RubyContent;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Pêche au trésor (canne à pêche, I à III) : 5, 10 ou 15 % de chance que la prise soit remplacée par un trésor
 * du mod (rubis, livre d'un enchantement de la table en rubis, éclat d'écho). Chaque trésor use la canne de 5
 * points en plus.
 */
public final class TreasureFishing {
	public static final float CHANCE_PER_LEVEL = 0.05F;
	public static final int EXTRA_DURABILITY = 5;

	private TreasureFishing() {
	}

	static void register() {
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			if (!table.is(BuiltInLootTables.FISHING)
					|| !(context.getOptionalParameter(LootContextParams.TOOL) instanceof ItemStack rod)
					|| !(context.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof FishingHook hook)
					|| !(hook.getPlayerOwner() instanceof ServerPlayer player)) {
				return;
			}
			int level = ModEnchantments.level(rod, ModEnchantments.TREASURE_FISHING);
			if (level <= 0 || context.getRandom().nextFloat() >= CHANCE_PER_LEVEL * level) {
				return;
			}
			drops.clear();
			drops.add(treasure(context.getLevel(), context.getRandom()));
			InteractionHand hand = player.getMainHandItem() == rod ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
			rod.hurtAndBreak(EXTRA_DURABILITY, player, hand);
		});
	}

	/** Un trésor au hasard, un tiers de chance chacun. */
	public static ItemStack treasure(ServerLevel level, RandomSource random) {
		return switch (random.nextInt(3)) {
			case 0 -> new ItemStack(RubyContent.RUBY);
			case 1 -> new ItemStack(Items.ECHO_SHARD);
			default -> book(level, random);
		};
	}

	/** Un livre d'un enchantement de la table en rubis, à un niveau au hasard. */
	private static ItemStack book(ServerLevel level, RandomSource random) {
		Holder<Enchantment> enchantment = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.getRandomElementOf(ModEnchantments.RUBY_TABLE, random).orElse(null);
		if (enchantment == null) {
			return new ItemStack(RubyContent.RUBY);
		}
		int max = enchantment.value().getMaxLevel();
		return EnchantmentHelper.createBook(new EnchantmentInstance(enchantment, 1 + random.nextInt(max)));
	}

	/** Les objets que ce lot peut donner (pour les tests). */
	public static boolean isTreasure(ItemStack stack) {
		return stack.is(RubyContent.RUBY) || stack.is(Items.ECHO_SHARD) || stack.is(Items.ENCHANTED_BOOK);
	}
}
