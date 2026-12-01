package com.mcextended.boss;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Œuf du Dévoreur : pondu pendant le combat, il se casse en un coup. S'il n'est pas cassé,
 * il éclot au bout de 3 secondes et libère un bébé Dévoreur.
 */
public class DevourerEggBlock extends Block {
	public static final MapCodec<DevourerEggBlock> CODEC = simpleCodec(DevourerEggBlock::new);
	public static final int HATCH_TICKS = 60;
	private static final VoxelShape SHAPE = Block.box(5.0, 0.0, 5.0, 11.0, 10.0, 11.0);

	public DevourerEggBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		level.scheduleTick(pos, this, HATCH_TICKS);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		hatch(level, pos);
	}

	/** L'œuf éclot : il disparaît et un bébé Dévoreur en sort. */
	public static void hatch(ServerLevel level, BlockPos pos) {
		level.destroyBlock(pos, false);
		level.playSound(null, pos, SoundEvents.TURTLE_EGG_HATCH, SoundSource.HOSTILE, 1.0F, 0.6F);
		level.sendParticles(ParticleTypes.CRIMSON_SPORE, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 10, 0.2, 0.2, 0.2, 0.02);
		BabyDevourerEntity baby = BabyDevourerEntity.TYPE.create(level, EntitySpawnReason.TRIGGERED);
		if (baby != null) {
			baby.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Mth.wrapDegrees(level.random.nextFloat() * 360.0F), 0.0F);
			baby.setTarget(level.getNearestPlayer(baby.getX(), baby.getY(), baby.getZ(), 24.0, EntitySelector.NO_CREATIVE_OR_SPECTATOR));
			level.addFreshEntity(baby);
		}
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}
}
