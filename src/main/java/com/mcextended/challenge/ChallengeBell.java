package com.mcextended.challenge;

import com.mcextended.MinecraftExtended;
import java.util.Set;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/**
 * La cloche de défi : clic droit pour lancer le défi des 5 vagues (voir {@link com.mcextended.event.ChallengeEvent}).
 * On la trouve dans les coffres des donjons, des puits de mine abandonnés et des avant-postes de pillards.
 * Elle sert 2 fois, puis se casse.
 */
public final class ChallengeBell {
	/** Nombre de défis avant que la cloche se casse. */
	public static final int USES = 2;
	/** Chance d'en trouver une dans un coffre. */
	public static final float CHEST_CHANCE = 0.10F;
	private static final Set<ResourceKey<LootTable>> CHESTS = Set.of(
			BuiltInLootTables.SIMPLE_DUNGEON, BuiltInLootTables.ABANDONED_MINESHAFT, BuiltInLootTables.PILLAGER_OUTPOST);

	private static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM, MinecraftExtended.id("challenge_bell"));
	public static final Item ITEM = Registry.register(BuiltInRegistries.ITEM, KEY,
			new ChallengeBellItem(new Item.Properties().durability(USES).rarity(Rarity.UNCOMMON).setId(KEY)));

	private ChallengeBell() {
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.addAfter(Items.GOAT_HORN, ITEM));
		LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
			if (source.isBuiltin() && CHESTS.contains(key)) {
				builder.withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
						.when(LootItemRandomChanceCondition.randomChance(CHEST_CHANCE))
						.add(LootItem.lootTableItem(ITEM)));
			}
		});
	}

	/** À la fin d'un défi : la cloche du joueur perd une utilisation (et se casse à la deuxième). */
	public static void wearOut(ServerPlayer player) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(ITEM)) {
				stack.hurtAndBreak(1, player.level(), player, item -> { });
				return;
			}
		}
	}
}
