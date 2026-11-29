package com.mcextended.enchant;

import com.mcextended.MinecraftExtended;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** La table d'enchantement en rubis : bloc, objet et fenêtre. */
public final class RubyEnchanting {
	public static final Block TABLE = Blocks.register(
			ResourceKey.create(Registries.BLOCK, MinecraftExtended.id("ruby_enchanting_table")),
			RubyEnchantingTableBlock::new,
			BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE).mapColor(MapColor.COLOR_RED));
	public static final Item TABLE_ITEM = Items.registerBlock(TABLE);

	public static final MenuType<EnchantmentMenu> MENU = Registry.register(BuiltInRegistries.MENU,
			MinecraftExtended.id("ruby_enchantment"),
			new MenuType<EnchantmentMenu>(RubyEnchantmentMenu::new, FeatureFlags.VANILLA_SET));

	private RubyEnchanting() {
	}

	public static void register() {
		// Le livre animé au-dessus de la table vient de l'entité de bloc du jeu.
		((FabricBlockEntityType) BlockEntityType.ENCHANTING_TABLE).addSupportedBlock(TABLE);
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
				.register(entries -> entries.addAfter(Items.ENCHANTING_TABLE, TABLE_ITEM));
		ModEnchantments.register();
	}
}
