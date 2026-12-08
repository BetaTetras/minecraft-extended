package com.mcextended.cage;

import com.mcextended.MinecraftExtended;
import java.util.List;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.registry.FabricBrewingRecipeRegistryBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Le générateur récupérable.
 *
 * <ul>
 *   <li>Un générateur de monstres cassé avec une pioche Toucher de soie tombe en « cage récupérée » : le monstre
 *       est fixé pour toujours (un œuf n'y change rien).</li>
 *   <li>Reposée, la cage a une réserve d'apparitions (0 au départ, 500 au plus) : chaque monstre en retire 1,
 *       à 0 elle s'éteint. On la recharge avec l'élixir d'éveil. Les générateurs naturels restent infinis.</li>
 *   <li>Ses monstres ne deviennent jamais élites (comme pour tous les générateurs).</li>
 * </ul>
 */
public final class CageContent {
	public static final int MAX_RESERVE = 500;
	/** Étiquette posée sur les monstres sortis d'une cage récupérée. */
	public static final String SPAWNED_TAG = "mcextended.recovered_spawner";

	public static final DataComponentType<CageData> CAGE_DATA = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			MinecraftExtended.id("recovered_spawner"),
			DataComponentType.<CageData>builder().persistent(CageData.CODEC).networkSynchronized(CageData.STREAM_CODEC).build());

	public static final Block RECOVERED_SPAWNER = Blocks.register(ResourceKey.create(Registries.BLOCK, MinecraftExtended.id("recovered_spawner")),
			RecoveredSpawnerBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.SPAWNER).noLootTable());
	public static final BlockEntityType<RecoveredSpawnerBlockEntity> BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			MinecraftExtended.id("recovered_spawner"),
			FabricBlockEntityTypeBuilder.create(RecoveredSpawnerBlockEntity::new, RECOVERED_SPAWNER).build());
	public static final Item ITEM = Items.registerBlock(RECOVERED_SPAWNER, RecoveredSpawnerItem::new, new Item.Properties().rarity(Rarity.RARE));

	private CageContent() {
	}

	public static void register() {
		AwakeningElixir.registerPotions();

		FabricBrewingRecipeRegistryBuilder.BUILD.register(builder -> {
			for (AwakeningElixir elixir : AwakeningElixir.values()) {
				builder.addMix(elixir.base(), elixir.ingredient, elixir.potion());
			}
		});

		// Toucher de soie : le générateur (naturel ou récupéré) tombe en cage récupérée.
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (level.isClientSide() || player.isCreative() || !player.hasCorrectToolForDrops(state)
					|| !hasSilkTouch(level, player.getMainHandItem())) {
				return;
			}
			ItemStack drop = null;
			if (state.is(Blocks.SPAWNER) && blockEntity instanceof SpawnerBlockEntity spawner) {
				Entity display = spawner.getSpawner().getOrCreateDisplayEntity(level, pos);
				if (display != null) {
					drop = cageStack(display.getType(), 0, 0);
				}
			} else if (state.is(RECOVERED_SPAWNER) && blockEntity instanceof RecoveredSpawnerBlockEntity cage && cage.entityType() != null) {
				drop = cageStack(cage.entityType(), cage.reserve(), cage.elixir());
			}
			if (drop != null) {
				Block.popResource(level, pos, drop);
			}
		});

		// L'élixir ne se boit pas : il ne sert qu'à recharger une cage.
		UseItemCallback.EVENT.register((player, level, hand) ->
				AwakeningElixir.of(player.getItemInHand(hand)) != null ? InteractionResult.FAIL : InteractionResult.PASS);

		// Le menu créatif crée aussi des fioles jetables, persistantes et des flèches pour chaque potion : on les retire.
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries -> {
			removeOtherForms(entries.getDisplayStacks());
			removeOtherForms(entries.getSearchTabStacks());
		});
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register(entries -> {
			removeOtherForms(entries.getDisplayStacks());
			removeOtherForms(entries.getSearchTabStacks());
		});
	}

	private static void removeOtherForms(List<ItemStack> stacks) {
		stacks.removeIf(stack -> !stack.is(Items.POTION) && AwakeningElixir.ofAny(stack) != null);
	}

	static boolean hasSilkTouch(Level level, ItemStack tool) {
		return EnchantmentHelper.getItemEnchantmentLevel(
				level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), tool) > 0;
	}

	/** Une cage récupérée qui contient ce monstre, avec cette réserve et la couleur de cet élixir. */
	public static ItemStack cageStack(EntityType<?> entity, int reserve, int elixir) {
		ItemStack stack = new ItemStack(ITEM);
		stack.set(CAGE_DATA, new CageData(entity, reserve, elixir));
		// Le modèle de l'objet : allumé si la réserve n'est pas vide, éteint sinon.
		stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(reserve > 0), List.of(), List.of()));
		return stack;
	}
}
