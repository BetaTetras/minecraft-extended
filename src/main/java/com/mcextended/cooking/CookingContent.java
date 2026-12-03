package com.mcextended.cooking;

import com.mcextended.MinecraftExtended;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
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
	private static final Map<SecretSoup, Item> SECRET_SOUPS = new EnumMap<>(SecretSoup.class);

	static {
		for (Soup.Quality quality : Soup.Quality.values()) {
			FoodProperties food = new FoodProperties.Builder().nutrition(quality.defaultNutrition).saturationModifier(0.6F).build();
			SOUPS.put(quality, soup(quality.id, new Item.Properties().food(food)));
		}
		// Les soupes secrètes portent leurs effets ; leur nourriture est celle de la soupe cuite (posée sur chaque bol).
		for (SecretSoup secret : SecretSoup.values()) {
			FoodProperties food = new FoodProperties.Builder().nutrition(10).saturationModifier(0.6F).build();
			SECRET_SOUPS.put(secret, soup(secret.id, new Item.Properties().rarity(Rarity.UNCOMMON)
					.food(food, Consumables.defaultFood().onConsume(new ApplyStatusEffectsConsumeEffect(secret.effects())).build())));
		}
	}

	private CookingContent() {
	}

	private static Item soup(String name, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MinecraftExtended.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new SoupItem(properties.stacksTo(1).usingConvertsTo(Items.BOWL).setId(key)));
	}

	public static Item soupItem(Soup.Quality quality) {
		return SOUPS.get(quality);
	}

	public static Item secretSoupItem(SecretSoup secret) {
		return SECRET_SOUPS.get(secret);
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries -> {
			Item previous = Items.RABBIT_STEW;
			for (Soup.Quality quality : Soup.Quality.values()) {
				entries.addAfter(previous, SOUPS.get(quality));
				previous = SOUPS.get(quality);
			}
			for (SecretSoup secret : SecretSoup.values()) {
				entries.addAfter(previous, SECRET_SOUPS.get(secret));
				previous = SECRET_SOUPS.get(secret);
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
					player.displayClientMessage(Component.translatable("mcextended.soup_cauldron.not_full").withStyle(ChatFormatting.YELLOW), true);
				}
				return InteractionResult.FAIL;
			}
			return SoupCauldronBlock.startSoup(level, pos, player, hand, stack);
		});
	}
}
