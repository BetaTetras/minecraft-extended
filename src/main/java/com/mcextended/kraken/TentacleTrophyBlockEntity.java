package com.mcextended.kraken;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Le trophée n'a rien à retenir : son entité de bloc sert seulement à le dessiner en mouvement. */
public class TentacleTrophyBlockEntity extends BlockEntity {
	public TentacleTrophyBlockEntity(BlockPos pos, BlockState state) {
		super(KrakenContent.TROPHY_ENTITY, pos, state);
	}
}
