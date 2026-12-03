package com.mcextended.challenge;

import com.mcextended.MinecraftExtended;
import com.mcextended.event.ChallengeKind;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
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
 * Les 3 cloches de défi (Overworld, Nether, End) : clic droit dans leur monde pour lancer le défi des 5 vagues
 * (voir {@link com.mcextended.event.ChallengeEvent}). Chacune sert 2 fois, puis se casse.
 *
 * <ul>
 *   <li>Overworld : donjons, puits de mine abandonnés, avant-postes de pillards.</li>
 *   <li>Nether : forteresses et bastions.</li>
 *   <li>End : cités de l'End.</li>
 * </ul>
 */
public final class ChallengeBell {
	/** Nombre de défis avant que la cloche se casse. */
	public static final int USES = 2;
	/** Chance d'en trouver une dans un coffre. */
	public static final float CHEST_CHANCE = 0.10F;

	private static final Map<ResourceKey<LootTable>, ChallengeKind> CHESTS = Map.of(
			BuiltInLootTables.SIMPLE_DUNGEON, ChallengeKind.OVERWORLD,
			BuiltInLootTables.ABANDONED_MINESHAFT, ChallengeKind.OVERWORLD,
			BuiltInLootTables.PILLAGER_OUTPOST, ChallengeKind.OVERWORLD,
			BuiltInLootTables.NETHER_BRIDGE, ChallengeKind.NETHER,
			BuiltInLootTables.BASTION_TREASURE, ChallengeKind.NETHER,
			BuiltInLootTables.BASTION_OTHER, ChallengeKind.NETHER,
			BuiltInLootTables.BASTION_BRIDGE, ChallengeKind.NETHER,
			BuiltInLootTables.BASTION_HOGLIN_STABLE, ChallengeKind.NETHER,
			BuiltInLootTables.END_CITY_TREASURE, ChallengeKind.END);

	private static final Map<ChallengeKind, Item> ITEMS = new EnumMap<>(ChallengeKind.class);

	public static final Item OVERWORLD = register(ChallengeKind.OVERWORLD, Rarity.UNCOMMON);
	public static final Item NETHER = register(ChallengeKind.NETHER, Rarity.RARE);
	public static final Item END = register(ChallengeKind.END, Rarity.EPIC);

	private ChallengeBell() {
	}

	private static Item register(ChallengeKind kind, Rarity rarity) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MinecraftExtended.id("challenge_bell_" + kind.suffix()));
		Item.Properties properties = new Item.Properties().durability(USES).rarity(rarity).setId(key);
		if (kind != ChallengeKind.OVERWORLD) {
			properties.fireResistant();
		}
		Item item = Registry.register(BuiltInRegistries.ITEM, key, new ChallengeBellItem(kind, properties));
		ITEMS.put(kind, item);
		return item;
	}

	public static Item item(ChallengeKind kind) {
		return ITEMS.get(kind);
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.addAfter(Items.GOAT_HORN, OVERWORLD, NETHER, END));
		LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
			ChallengeKind kind = CHESTS.get(key);
			if (source.isBuiltin() && kind != null) {
				builder.withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
						.when(LootItemRandomChanceCondition.randomChance(CHEST_CHANCE))
						.add(LootItem.lootTableItem(item(kind))));
			}
		});
	}

	/**
	 * À la fin d'un défi : la cloche du joueur perd une utilisation (et se casse à la deuxième).
	 * Si le joueur est mort, elle est peut-être déjà tombée au sol avec le reste : on la cherche autour.
	 */
	public static void wearOut(ServerPlayer player, ChallengeKind kind) {
		Item bell = item(kind);
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(bell)) {
				stack.hurtAndBreak(1, player.level(), player, item -> { });
				return;
			}
		}
		for (ItemEntity dropped : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8), e -> e.getItem().is(bell))) {
			ItemStack stack = dropped.getItem().copy();
			stack.setDamageValue(stack.getDamageValue() + 1);
			if (stack.getDamageValue() >= stack.getMaxDamage()) {
				dropped.discard();
			} else {
				dropped.setItem(stack);
			}
			return;
		}
	}
}
