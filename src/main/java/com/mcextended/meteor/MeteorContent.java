package com.mcextended.meteor;

import com.mcextended.MinecraftExtended;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SmithingTemplateItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/**
 * Les météorites et l'astérite.
 *
 * <ul>
 *   <li>Blocs de la météorite : roche météorique, roche météorique brûlante (éclaire, brûle comme le magma),
 *       minerai d'astérite (très dur, au cœur de la météorite, donne 2 fragments).</li>
 *   <li>Lingot d'astérite = 4 fragments + 4 lingots d'or. On améliore l'équipement en diamant à la table de
 *       forge avec le modèle d'amélioration en astérite (trouvé dans les cités de l'End) et 1 lingot.</li>
 *   <li>Armure : entre le rubis et la netherite (durabilité 36, solidité 2,75, recul 5 % par pièce).
 *       Avec les 4 pièces : insensible au feu et à la lave. Le casque seul : vue claire sous la lave.</li>
 *   <li>Outils : les plus solides du jeu (2500), vitesse 10, épée 9, hache 10.</li>
 * </ul>
 */
public final class MeteorContent {
	public static final TagKey<Item> REPAIRS_ASTERITE = TagKey.create(Registries.ITEM, MinecraftExtended.id("repairs_asterite"));
	public static final ResourceKey<EquipmentAsset> ASTERITE_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, MinecraftExtended.id("asterite"));

	/** Outils. Netherite : 2031 / vitesse 9 / +4. Rubis : 1800 / 10 / +3,5. */
	public static final ToolMaterial TOOL_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2500, 10.0F, 5.0F, 15, REPAIRS_ASTERITE);

	/** Armure. Rubis : 35 / solidité 2,5. Netherite : 37 / 3 / recul 10 %. */
	public static final ArmorMaterial ARMOR_MATERIAL = new ArmorMaterial(36, defense(), 15, SoundEvents.ARMOR_EQUIP_NETHERITE, 2.75F, 0.05F,
			REPAIRS_ASTERITE, ASTERITE_ASSET);

	/** Chance de trouver un modèle d'amélioration dans un coffre de cité de l'End. */
	public static final float TEMPLATE_CHANCE = 0.12F;

	// --- Blocs ---
	public static final Block METEOR_ROCK = Blocks.register(blockKey("meteor_rock"),
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)
					.requiresCorrectToolForDrops().strength(3.0F, 9.0F).sound(SoundType.BASALT));
	public static final Block BURNING_METEOR_ROCK = Blocks.register(blockKey("burning_meteor_rock"), MagmaBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.NETHER).instrument(NoteBlockInstrument.BASEDRUM)
					.requiresCorrectToolForDrops().lightLevel(state -> 10).strength(3.0F, 9.0F).sound(SoundType.BASALT)
					.isValidSpawn((state, level, pos, type) -> type.fireImmune()).hasPostProcess((state, level, pos) -> true)
					.emissiveRendering((state, level, pos) -> true));
	public static final Block ASTERITE_ORE = Blocks.register(blockKey("asterite_ore"),
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).requiresCorrectToolForDrops()
					.strength(30.0F, 1200.0F).sound(SoundType.ANCIENT_DEBRIS));

	// --- Objets ---
	public static final Item METEOR_ROCK_ITEM = Items.registerBlock(METEOR_ROCK);
	public static final Item BURNING_METEOR_ROCK_ITEM = Items.registerBlock(BURNING_METEOR_ROCK);
	public static final Item ASTERITE_ORE_ITEM = Items.registerBlock(ASTERITE_ORE, new Item.Properties().fireResistant());

	public static final Item ASTERITE_FRAGMENT = item("asterite_fragment", Item::new, new Item.Properties().fireResistant());
	public static final Item ASTERITE_INGOT = item("asterite_ingot", Item::new, new Item.Properties().fireResistant());
	public static final Item ASTERITE_UPGRADE_SMITHING_TEMPLATE = item("asterite_upgrade_smithing_template", MeteorContent::template,
			new Item.Properties().rarity(Rarity.UNCOMMON));

	public static final Item ASTERITE_SWORD = item("asterite_sword", Item::new, tool().sword(TOOL_MATERIAL, 3.0F, -2.4F));
	public static final Item ASTERITE_PICKAXE = item("asterite_pickaxe", Item::new, tool().pickaxe(TOOL_MATERIAL, 1.0F, -2.8F));
	public static final Item ASTERITE_AXE = item("asterite_axe", properties -> new AxeItem(TOOL_MATERIAL, 4.0F, -3.0F, properties), tool());
	public static final Item ASTERITE_SHOVEL = item("asterite_shovel", properties -> new ShovelItem(TOOL_MATERIAL, 1.5F, -3.0F, properties), tool());
	public static final Item ASTERITE_HOE = item("asterite_hoe", properties -> new HoeItem(TOOL_MATERIAL, -5.0F, 0.0F, properties), tool());

	/** Lance : entre le rubis et la netherite pour l'élan, dégâts de l'astérite. */
	public static final Item ASTERITE_SPEAR = item("asterite_spear", Item::new,
			tool().spear(TOOL_MATERIAL, 1.1F, 1.15F, 0.45F, 2.75F, 7.0F, 5.75F, 5.1F, 9.25F, 4.6F));

	public static final Item ASTERITE_HELMET = item("asterite_helmet", Item::new, armor(ArmorType.HELMET));
	public static final Item ASTERITE_CHESTPLATE = item("asterite_chestplate", Item::new, armor(ArmorType.CHESTPLATE));
	public static final Item ASTERITE_LEGGINGS = item("asterite_leggings", Item::new, armor(ArmorType.LEGGINGS));
	public static final Item ASTERITE_BOOTS = item("asterite_boots", Item::new, armor(ArmorType.BOOTS));

	private MeteorContent() {
	}

	/** Appelé au démarrage du mod : charge cette classe (donc enregistre tout) et branche le reste. */
	public static void register() {
		MeteorFall.register();
		StarLantern.register();

		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
			entries.addAfter(Items.NETHERITE_INGOT, ASTERITE_FRAGMENT, ASTERITE_INGOT);
			entries.addAfter(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, ASTERITE_UPGRADE_SMITHING_TEMPLATE);
		});
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.NATURAL_BLOCKS).register(entries ->
				entries.addAfter(Items.ANCIENT_DEBRIS, ASTERITE_ORE_ITEM, METEOR_ROCK_ITEM, BURNING_METEOR_ROCK_ITEM));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries ->
				entries.addAfter(Items.NETHERITE_HOE, ASTERITE_SHOVEL, ASTERITE_PICKAXE, ASTERITE_AXE, ASTERITE_HOE));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register(entries -> {
			entries.addAfter(Items.NETHERITE_SWORD, ASTERITE_SWORD);
			entries.addAfter(Items.NETHERITE_AXE, ASTERITE_AXE);
			entries.addAfter(Items.NETHERITE_SPEAR, ASTERITE_SPEAR);
			entries.addAfter(Items.NETHERITE_BOOTS, ASTERITE_HELMET, ASTERITE_CHESTPLATE, ASTERITE_LEGGINGS, ASTERITE_BOOTS);
		});

		// Le modèle d'amélioration se trouve dans les coffres des cités de l'End.
		LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
			if (source.isBuiltin() && BuiltInLootTables.END_CITY_TREASURE.equals(key)) {
				builder.withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
						.when(LootItemRandomChanceCondition.randomChance(TEMPLATE_CHANCE))
						.add(LootItem.lootTableItem(ASTERITE_UPGRADE_SMITHING_TEMPLATE)));
			}
		});
	}

	// ------------------------------------------------------------------
	// Effets de l'équipement
	// ------------------------------------------------------------------

	/** Vrai si l'entité porte les 4 pièces d'armure en astérite : elle ne craint plus le feu ni la lave. */
	public static boolean hasFullSet(LivingEntity entity) {
		return entity.getItemBySlot(EquipmentSlot.HEAD).is(ASTERITE_HELMET)
				&& entity.getItemBySlot(EquipmentSlot.CHEST).is(ASTERITE_CHESTPLATE)
				&& entity.getItemBySlot(EquipmentSlot.LEGS).is(ASTERITE_LEGGINGS)
				&& entity.getItemBySlot(EquipmentSlot.FEET).is(ASTERITE_BOOTS);
	}

	/** Vrai si l'entité porte le casque en astérite : elle voit clair sous la lave. */
	public static boolean hasHelmet(LivingEntity entity) {
		return entity.getItemBySlot(EquipmentSlot.HEAD).is(ASTERITE_HELMET);
	}

	// ------------------------------------------------------------------

	private static ResourceKey<Block> blockKey(String name) {
		return ResourceKey.create(Registries.BLOCK, MinecraftExtended.id(name));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MinecraftExtended.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static Item.Properties tool() {
		return new Item.Properties().fireResistant();
	}

	private static Item.Properties armor(ArmorType type) {
		return new Item.Properties().humanoidArmor(ARMOR_MATERIAL, type).fireResistant();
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

	/** Le modèle d'amélioration : mêmes emplacements que celui de la netherite, avec ses propres textes. */
	private static Item template(Item.Properties properties) {
		Identifier slot = Identifier.withDefaultNamespace("container/slot/helmet");
		return new SmithingTemplateItem(
				Component.translatable("item.mcextended.asterite_upgrade_smithing_template.applies_to").withStyle(ChatFormatting.BLUE),
				Component.translatable("item.mcextended.asterite_upgrade_smithing_template.ingredients").withStyle(ChatFormatting.BLUE),
				Component.translatable("item.mcextended.asterite_upgrade_smithing_template.base_slot_description"),
				Component.translatable("item.mcextended.asterite_upgrade_smithing_template.additions_slot_description"),
				List.of(slot,
						Identifier.withDefaultNamespace("container/slot/sword"),
						Identifier.withDefaultNamespace("container/slot/chestplate"),
						Identifier.withDefaultNamespace("container/slot/pickaxe"),
						Identifier.withDefaultNamespace("container/slot/leggings"),
						Identifier.withDefaultNamespace("container/slot/axe"),
						Identifier.withDefaultNamespace("container/slot/boots"),
						Identifier.withDefaultNamespace("container/slot/hoe"),
						Identifier.withDefaultNamespace("container/slot/shovel"),
						Identifier.withDefaultNamespace("container/slot/spear")),
				List.of(Identifier.withDefaultNamespace("container/slot/ingot")),
				properties);
	}
}
