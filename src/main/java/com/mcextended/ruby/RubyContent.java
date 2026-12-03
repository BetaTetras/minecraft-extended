package com.mcextended.ruby;

import com.mcextended.MinecraftExtended;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.material.MapColor;

/**
 * Le rubis : plus rare que le diamant, uniquement dans la deepslate, sur les parois des grandes grottes.
 *
 * <ul>
 *   <li>Armure : entre le diamant et la netherite (même protection, solidité 2,5, durabilité 35),
 *       sans les bonus de la netherite (pas de résistance au recul, brûle dans la lave),
 *       mais bien plus facile à enchanter (25 au lieu de 10) et +0,75 de dégâts d'attaque par pièce
 *       (+3 avec l'armure complète, l'équivalent de Force I).</li>
 *   <li>Outils : moins solides que la netherite (1800 au lieu de 2031) mais plus rapides (10 au lieu de 9),
 *       et la pioche casse la deepslate, la deepslate taillée et le tuf en un seul coup.</li>
 * </ul>
 */
public final class RubyContent {
	public static final TagKey<Item> REPAIRS_RUBY = TagKey.create(Registries.ITEM, MinecraftExtended.id("repairs_ruby"));
	public static final ResourceKey<EquipmentAsset> RUBY_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, MinecraftExtended.id("ruby"));

	/** Outils. Diamant : 1561 / vitesse 8 / +3 dégâts. Netherite : 2031 / 9 / +4. */
	public static final ToolMaterial TOOL_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 1800, 10.0F, 3.5F, 15, REPAIRS_RUBY);

	/** Vitesse de la pioche en rubis sur la deepslate : de quoi la casser en un coup (il faut 90). */
	public static final float DEEPSLATE_SPEED = 100.0F;

	/** Armure. Diamant : durabilité 33, solidité 2, enchantabilité 10. Netherite : 37, 3, 15 (+ recul). */
	public static final ArmorMaterial ARMOR_MATERIAL = new ArmorMaterial(35, defense(), 25, SoundEvents.ARMOR_EQUIP_DIAMOND, 2.5F, 0.0F, REPAIRS_RUBY, RUBY_ASSET);

	/** Bonus de dégâts d'attaque par pièce d'armure (+3 pour l'armure complète, comme Force I). */
	public static final double STRENGTH_PER_PIECE = 0.75;

	// --- Blocs ---
	public static final Block DEEPSLATE_RUBY_ORE = Blocks.register(blockKey("deepslate_ruby_ore"),
			properties -> new DropExperienceBlock(UniformInt.of(4, 8), properties),
			BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE).strength(5.0F, 3.0F));
	public static final Block RUBY_BLOCK = Blocks.register(blockKey("ruby_block"),
			BlockBehaviour.Properties.ofFullCopy(Blocks.DIAMOND_BLOCK).mapColor(MapColor.COLOR_RED));

	// --- Objets ---
	public static final Item RUBY = item("ruby", Item::new, new Item.Properties());
	public static final Item DEEPSLATE_RUBY_ORE_ITEM = Items.registerBlock(DEEPSLATE_RUBY_ORE);
	public static final Item RUBY_BLOCK_ITEM = Items.registerBlock(RUBY_BLOCK);

	public static final Item RUBY_SWORD = item("ruby_sword", Item::new, new Item.Properties().sword(TOOL_MATERIAL, 3.0F, -2.4F));
	public static final Item RUBY_PICKAXE = item("ruby_pickaxe", Item::new,
			new Item.Properties().pickaxe(TOOL_MATERIAL, 1.0F, -2.8F).component(DataComponents.TOOL, pickaxeTool()));
	public static final Item RUBY_AXE = item("ruby_axe", properties -> new AxeItem(TOOL_MATERIAL, 5.0F, -3.0F, properties), new Item.Properties());
	public static final Item RUBY_SHOVEL = item("ruby_shovel", properties -> new ShovelItem(TOOL_MATERIAL, 1.5F, -3.0F, properties), new Item.Properties());
	public static final Item RUBY_HOE = item("ruby_hoe", properties -> new HoeItem(TOOL_MATERIAL, -3.5F, 0.0F, properties), new Item.Properties());

	/** Lance (comme celles de la 1.21.11). Diamant : 1,05 / ×1,075 ; netherite : 1,15 / ×1,2. Le rubis frappe plus vite. */
	public static final Item RUBY_SPEAR = item("ruby_spear", Item::new,
			new Item.Properties().spear(TOOL_MATERIAL, 0.95F, 1.1F, 0.45F, 2.75F, 7.25F, 6.0F, 5.1F, 9.5F, 4.6F));

	public static final Item RUBY_HELMET = item("ruby_helmet", Item::new, armor(ArmorType.HELMET));
	public static final Item RUBY_CHESTPLATE = item("ruby_chestplate", Item::new, armor(ArmorType.CHESTPLATE));
	public static final Item RUBY_LEGGINGS = item("ruby_leggings", Item::new, armor(ArmorType.LEGGINGS));
	public static final Item RUBY_BOOTS = item("ruby_boots", Item::new, armor(ArmorType.BOOTS));

	// --- Génération ---
	public static final Feature<NoneFeatureConfiguration> CAVE_RUBY_ORE = Registry.register(BuiltInRegistries.FEATURE,
			MinecraftExtended.id("cave_ruby_ore"), new CaveRubyOreFeature(NoneFeatureConfiguration.CODEC));
	public static final ResourceKey<PlacedFeature> RUBY_ORE_PLACED = ResourceKey.create(Registries.PLACED_FEATURE, MinecraftExtended.id("ruby_ore"));

	private RubyContent() {
	}

	/** Appelé au démarrage du mod : charge cette classe (donc enregistre tout) et branche le reste. */
	public static void register() {
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, RUBY_ORE_PLACED);

		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(entries -> entries.addAfter(Items.DIAMOND, RUBY));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.NATURAL_BLOCKS).register(entries -> entries.addAfter(Items.DEEPSLATE_DIAMOND_ORE, DEEPSLATE_RUBY_ORE_ITEM));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.BUILDING_BLOCKS).register(entries -> entries.addAfter(Items.DIAMOND_BLOCK, RUBY_BLOCK_ITEM));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries ->
				entries.addAfter(Items.DIAMOND_HOE, RUBY_SHOVEL, RUBY_PICKAXE, RUBY_AXE, RUBY_HOE));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register(entries -> {
			entries.addAfter(Items.DIAMOND_SWORD, RUBY_SWORD);
			entries.addAfter(Items.DIAMOND_AXE, RUBY_AXE);
			entries.addAfter(Items.DIAMOND_SPEAR, RUBY_SPEAR);
			entries.addAfter(Items.DIAMOND_BOOTS, RUBY_HELMET, RUBY_CHESTPLATE, RUBY_LEGGINGS, RUBY_BOOTS);
		});
	}

	// ------------------------------------------------------------------

	private static ResourceKey<Block> blockKey(String name) {
		return ResourceKey.create(Registries.BLOCK, MinecraftExtended.id(name));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MinecraftExtended.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static Map<ArmorType, Integer> defense() {
		Map<ArmorType, Integer> defense = new EnumMap<>(ArmorType.class);
		defense.put(ArmorType.BOOTS, 3);
		defense.put(ArmorType.LEGGINGS, 6);
		defense.put(ArmorType.CHESTPLATE, 8);
		defense.put(ArmorType.HELMET, 3);
		defense.put(ArmorType.BODY, 11);
		return defense;
	}

	/** Les pièces d'armure : protection, solidité, et le bonus de force du rubis. */
	private static Item.Properties armor(ArmorType type) {
		EquipmentSlotGroup slot = EquipmentSlotGroup.bySlot(type.getSlot());
		Identifier armorId = Identifier.withDefaultNamespace("armor." + type.getName());
		ItemAttributeModifiers attributes = ItemAttributeModifiers.builder()
				.add(Attributes.ARMOR, new AttributeModifier(armorId, ARMOR_MATERIAL.defense().get(type), AttributeModifier.Operation.ADD_VALUE), slot)
				.add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(armorId, ARMOR_MATERIAL.toughness(), AttributeModifier.Operation.ADD_VALUE), slot)
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(MinecraftExtended.id("ruby_strength." + type.getName()), STRENGTH_PER_PIECE,
						AttributeModifier.Operation.ADD_VALUE), slot)
				.build();
		return new Item.Properties().humanoidArmor(ARMOR_MATERIAL, type).attributes(attributes);
	}

	/** La pioche en rubis : comme une pioche normale, mais la deepslate (et le tuf) tombe en un coup. */
	private static Tool pickaxeTool() {
		HolderGetter<Block> blocks = BuiltInRegistries.acquireBootstrapRegistrationLookup(BuiltInRegistries.BLOCK);
		HolderSet<Block> deepslate = HolderSet.direct(Block::builtInRegistryHolder, Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF);
		return new Tool(List.of(
				Tool.Rule.deniesDrops(blocks.getOrThrow(TOOL_MATERIAL.incorrectBlocksForDrops())),
				Tool.Rule.minesAndDrops(deepslate, DEEPSLATE_SPEED),
				Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_PICKAXE), TOOL_MATERIAL.speed())),
				1.0F, 1, true);
	}
}
