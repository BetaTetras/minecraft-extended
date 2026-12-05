package com.mcextended.reinforce;

import com.mcextended.MinecraftExtended;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Le renforcement : l'enclume en netherite, sa fenêtre et le composant posé sur les objets renforcés.
 * Les effets s'ajoutent à l'objet par {@code ReinforceItemStackMixin} (durabilité et attributs).
 */
public final class ReinforceContent {
	/** Grade, effets tirés et progression du secret d'un objet renforcé. */
	public static final DataComponentType<Reinforcement> REINFORCEMENT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			MinecraftExtended.id("reinforcement"),
			DataComponentType.<Reinforcement>builder().persistent(Reinforcement.CODEC).networkSynchronized(Reinforcement.STREAM_CODEC).build());

	public static final Block NETHERITE_ANVIL = Blocks.register(
			ResourceKey.create(Registries.BLOCK, MinecraftExtended.id("netherite_anvil")),
			NetheriteAnvilBlock::new,
			BlockBehaviour.Properties.ofFullCopy(Blocks.ANVIL).mapColor(MapColor.COLOR_BLACK));
	public static final Item NETHERITE_ANVIL_ITEM = Items.registerBlock(NETHERITE_ANVIL, new Item.Properties().fireResistant());

	public static final MenuType<ReinforceMenu> MENU = Registry.register(BuiltInRegistries.MENU,
			MinecraftExtended.id("reinforce"), new MenuType<>(ReinforceMenu::new, FeatureFlags.VANILLA_SET));

	private ReinforceContent() {
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
				.register(entries -> entries.addAfter(Items.ANVIL, NETHERITE_ANVIL_ITEM));
		ReinforceFeedback.register();
		ReinforceCommands.register();
		SecretPowers.register();
	}

	/** Pose un renforcement sur l'objet (remplace l'ancien). L'usure ne dépasse jamais la nouvelle durabilité. */
	public static void apply(ItemStack stack, Reinforcement reinforcement) {
		stack.set(REINFORCEMENT, reinforcement);
		int max = stack.getMaxDamage();
		if (stack.getDamageValue() >= max) {
			stack.setDamageValue(max - 1);
		}
	}
}
