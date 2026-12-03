package com.mcextended.cooking;

import com.mcextended.MinecraftExtended;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** La marmite : un chaudron d'eau chauffé par en dessous, où l'on fait des soupes libres (1 à 5 aliments). */
public final class CookingContent {
	public static final Block SOUP_CAULDRON = Blocks.register(ResourceKey.create(Registries.BLOCK, MinecraftExtended.id("soup_cauldron")),
			SoupCauldronBlock::new, BlockBehaviour.Properties.ofLegacyCopy(Blocks.CAULDRON));
	public static final BlockEntityType<SoupCauldronBlockEntity> SOUP_CAULDRON_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			MinecraftExtended.id("soup_cauldron"), FabricBlockEntityTypeBuilder.create(SoupCauldronBlockEntity::new, SOUP_CAULDRON).build());

	private static final Map<Soup.Quality, Item> SOUPS = new EnumMap<>(Soup.Quality.class);

	static {
		for (Soup.Quality quality : Soup.Quality.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MinecraftExtended.id(quality.id));
			FoodProperties food = new FoodProperties.Builder().nutrition(quality.defaultNutrition).saturationModifier(0.6F).build();
			SOUPS.put(quality, Registry.register(BuiltInRegistries.ITEM, key,
					new SoupItem(new Item.Properties().stacksTo(1).food(food).usingConvertsTo(Items.BOWL).setId(key))));
		}
	}

	private CookingContent() {
	}

	public static Item soupItem(Soup.Quality quality) {
		return SOUPS.get(quality);
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries -> {
			Item previous = Items.RABBIT_STEW;
			for (Soup.Quality quality : Soup.Quality.values()) {
				entries.addAfter(previous, SOUPS.get(quality));
				previous = SOUPS.get(quality);
			}
		});
		// Un aliment dans un chaudron d'eau plein : il devient une marmite (avant que le joueur ne mange l'aliment).
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			BlockPos pos = hit.getBlockPos();
			BlockState state = level.getBlockState(pos);
			if (player.isSpectator() || player.isSecondaryUseActive() || !state.is(Blocks.WATER_CAULDRON) || !Soup.isIngredient(stack)) {
				return InteractionResult.PASS;
			}
			if (state.getValue(LayeredCauldronBlock.LEVEL) < LayeredCauldronBlock.MAX_FILL_LEVEL) {
				if (!level.isClientSide()) {
					player.displayClientMessage(net.minecraft.network.chat.Component.translatable("mcextended.soup_cauldron.not_full")
							.withStyle(net.minecraft.ChatFormatting.YELLOW), true);
				}
				return InteractionResult.FAIL;
			}
			return SoupCauldronBlock.startSoup(level, pos, player, hand, stack);
		});
	}
}
