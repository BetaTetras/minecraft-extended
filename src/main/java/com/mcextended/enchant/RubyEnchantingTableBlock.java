package com.mcextended.enchant;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Comme la table du jeu (livre, bibliothèques, particules), mais ouvre la fenêtre en rubis. */
public class RubyEnchantingTableBlock extends EnchantingTableBlock {
	public RubyEnchantingTableBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
		if (!(level.getBlockEntity(pos) instanceof EnchantingTableBlockEntity table)) {
			return null;
		}
		Component title = table.getCustomName() != null
				? table.getCustomName() : Component.translatable("container.enchant");
		return new SimpleMenuProvider((id, inventory, player) ->
				new RubyEnchantmentMenu(id, inventory, ContainerLevelAccess.create(level, pos)), title);
	}
}
