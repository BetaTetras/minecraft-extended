package com.mcextended.boss;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Tête du Dévoreur : trophée lâché à sa mort. Se pose au sol (tournée vers le joueur) ou sur un mur
 * (comme une tête de dragon). Alimentée en redstone, elle fait claquer ses pinces.
 */
public class DevourerHeadBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<DevourerHeadBlock> CODEC = simpleCodec(DevourerHeadBlock::new);
	public static final BooleanProperty WALL = BooleanProperty.create("wall");
	public static final BooleanProperty OPEN = BooleanProperty.create("open");
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	/** Rythme du claquement des pinces quand elle est alimentée. */
	private static final int SNAP_TICKS = 5;
	private static final VoxelShape FLOOR = Block.box(2.0, 0.0, 2.0, 14.0, 9.0, 14.0);
	private static final VoxelShape WALL_SHAPE = Block.box(2.0, 4.0, 2.0, 14.0, 13.0, 14.0);

	public DevourerHeadBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WALL, false).setValue(OPEN, false).setValue(POWERED, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, WALL, OPEN, POWERED);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction clicked = context.getClickedFace();
		boolean powered = context.getLevel().hasNeighborSignal(context.getClickedPos());
		BlockState state = defaultBlockState().setValue(POWERED, powered);
		if (clicked.getAxis().isHorizontal()) {
			// Sur un mur : la tête regarde à l'opposé du mur.
			return state.setValue(WALL, true).setValue(FACING, clicked);
		}
		return state.setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(WALL) ? WALL_SHAPE : FLOOR;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
		boolean powered = level.hasNeighborSignal(pos);
		if (powered != state.getValue(POWERED)) {
			level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
			level.scheduleTick(pos, this, 1);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(POWERED)) {
			boolean open = !state.getValue(OPEN);
			level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS);
			if (!open) {
				level.playSound(null, pos, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.BLOCKS, 0.5F, 1.4F + random.nextFloat() * 0.2F);
			}
			level.scheduleTick(pos, this, SNAP_TICKS);
		} else if (state.getValue(OPEN)) {
			level.setBlock(pos, state.setValue(OPEN, false), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}
}
