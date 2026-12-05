package com.mcextended.reinforce;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * L'enclume en netherite : même forme, même orientation et même chute que l'enclume, mais elle ne s'abîme
 * jamais et ouvre la fenêtre de renforcement.
 */
public class NetheriteAnvilBlock extends AnvilBlock {
	public static final MapCodec<NetheriteAnvilBlock> CODEC = simpleCodec(NetheriteAnvilBlock::new);
	private static final Component TITLE = Component.translatable("container.mcextended.reinforce");

	public NetheriteAnvilBlock(Properties properties) {
		super(properties);
	}

	@Override
	@SuppressWarnings("unchecked")
	public MapCodec<AnvilBlock> codec() {
		return (MapCodec<AnvilBlock>) (MapCodec<?>) CODEC;
	}

	@Override
	protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
		return new SimpleMenuProvider((id, inventory, player) ->
				new ReinforceMenu(id, inventory, ContainerLevelAccess.create(level, pos)), TITLE);
	}
}
