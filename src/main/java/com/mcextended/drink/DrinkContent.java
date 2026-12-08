package com.mcextended.drink;

import com.mcextended.MinecraftExtended;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Les boissons, le tonneau de fermentation et le pressoir. */
public final class DrinkContent {
	/** Qualité d'un alcool. */
	public static final DataComponentType<Fermentation> QUALITY = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MinecraftExtended.id("fermentation"),
			DataComponentType.<Fermentation>builder().persistent(Fermentation.CODEC).networkSynchronized(Fermentation.STREAM_CODEC).build());
	/** Fruits d'un smoothie. */
	public static final DataComponentType<List<SmoothieFruit>> FRUITS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MinecraftExtended.id("smoothie_fruits"),
			DataComponentType.<List<SmoothieFruit>>builder().persistent(SmoothieFruit.CODEC.listOf())
					.networkSynchronized(SmoothieFruit.STREAM_CODEC.apply(ByteBufCodecs.list())).build());

	public static final Block BARREL = Blocks.register(ResourceKey.create(Registries.BLOCK, MinecraftExtended.id("fermenting_barrel")),
			FermentingBarrelBlock::new, wood());
	public static final Block PRESS = Blocks.register(ResourceKey.create(Registries.BLOCK, MinecraftExtended.id("press")),
			PressBlock::new, wood().noOcclusion());
	public static final Item BARREL_ITEM = Items.registerBlock(BARREL, new Item.Properties());
	public static final Item PRESS_ITEM = Items.registerBlock(PRESS, new Item.Properties());
	public static final BlockEntityType<FermentingBarrelBlockEntity> BARREL_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			MinecraftExtended.id("fermenting_barrel"), FabricBlockEntityTypeBuilder.create(FermentingBarrelBlockEntity::new, BARREL).build());
	public static final BlockEntityType<PressBlockEntity> PRESS_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			MinecraftExtended.id("press"), FabricBlockEntityTypeBuilder.create(PressBlockEntity::new, PRESS).build());

	private static final Map<Drink, Item> ITEMS = new EnumMap<>(Drink.class);

	static {
		for (Drink drink : Drink.values()) {
			Item.Properties properties = new Item.Properties().stacksTo(16).usingConvertsTo(Items.GLASS_BOTTLE)
					.component(DataComponents.CONSUMABLE, Consumables.defaultDrink().build());
			if (drink == Drink.APPLE_JUICE || drink == Drink.SMOOTHIE) {
				properties.component(DataComponents.FOOD, new FoodProperties.Builder().nutrition(6).saturationModifier(0.6F).alwaysEdible().build());
			}
			if (Drink.SECRETS.contains(drink)) {
				properties.rarity(Rarity.UNCOMMON);
			}
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MinecraftExtended.id(drink.id));
			ITEMS.put(drink, Registry.register(BuiltInRegistries.ITEM, key, new DrinkItem(drink, properties.setId(key))));
		}
	}

	private DrinkContent() {
	}

	private static BlockBehaviour.Properties wood() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD);
	}

	public static Item item(Drink drink) {
		return ITEMS.get(drink);
	}

	/** Une bouteille d'alcool de cette qualité. */
	public static ItemStack alcohol(Drink drink, Fermentation quality) {
		ItemStack stack = new ItemStack(item(drink));
		stack.set(QUALITY, quality);
		return stack;
	}

	/** Un smoothie : il nourrit autant que ses fruits et garde leurs effets. */
	public static ItemStack smoothie(List<SmoothieFruit> fruits) {
		ItemStack stack = new ItemStack(item(Drink.SMOOTHIE));
		int nutrition = 0;
		float saturation = 0.0F;
		for (SmoothieFruit fruit : fruits) {
			FoodProperties food = new ItemStack(fruit.item).get(DataComponents.FOOD);
			if (food != null) {
				nutrition += food.nutrition();
				saturation += food.saturation();
			}
		}
		stack.set(FRUITS, fruits);
		stack.set(DataComponents.FOOD, new FoodProperties(Math.min(20, nutrition), Math.min(20.0F, saturation), true));
		return stack;
	}

	public static void register() {
		Drunkenness.register();
		Fizz.register();
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries -> {
			for (Drink drink : Drink.values()) {
				if (drink.maker == Drink.Maker.BARREL) {
					for (Fermentation quality : Fermentation.values()) {
						entries.accept(alcohol(drink, quality));
					}
				} else if (drink == Drink.SMOOTHIE) {
					entries.accept(smoothie(List.of(SmoothieFruit.APPLE, SmoothieFruit.MELON, SmoothieFruit.SWEET_BERRIES, SmoothieFruit.GLOW_BERRIES)));
				} else {
					entries.accept(item(drink));
				}
			}
		});
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.addAfter(Items.BARREL, BARREL_ITEM, PRESS_ITEM));
	}
}
