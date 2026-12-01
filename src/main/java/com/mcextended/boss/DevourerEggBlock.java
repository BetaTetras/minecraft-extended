package com.mcextended.boss;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Œuf du Dévoreur : pondu pendant le combat, il se casse en un coup. S'il n'est pas cassé, il éclot au bout
 * de 7 secondes et libère un bébé Dévoreur. Pendant la dernière seconde, il craque (bruit + particules) :
 * c'est le moment ou jamais de le casser.
 */
public class DevourerEggBlock extends Block {
	public static final MapCodec<DevourerEggBlock> CODEC = simpleCodec(DevourerEggBlock::new);
	/** 7 secondes avant l'éclosion. */
	public static final int HATCH_TICKS = 140;
	/** Il craque pendant la dernière seconde. */
	public static final int CRACK_TICKS = 20;
	/** Vrai pendant la dernière seconde avant l'éclosion. */
	public static final BooleanProperty CRACKING = BooleanProperty.create("cracking");
	private static final VoxelShape SHAPE = Block.box(5.0, 0.0, 5.0, 11.0, 10.0, 11.0);

	public DevourerEggBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(CRACKING, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CRACKING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		// Seulement quand l'œuf vient d'être pondu (pas quand il passe en « craque »).
		if (!oldState.is(this)) {
			level.scheduleTick(pos, this, HATCH_TICKS - CRACK_TICKS);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(CRACKING)) {
			// Dernière seconde : l'œuf craque.
			level.setBlock(pos, state.setValue(CRACKING, true), Block.UPDATE_CLIENTS);
			level.playSound(null, pos, SoundEvents.TURTLE_EGG_CRACK, SoundSource.HOSTILE, 1.5F, 0.6F);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 12, 0.15, 0.2, 0.15, 0.05);
			level.scheduleTick(pos, this, CRACK_TICKS);
			return;
		}
		hatch(level, pos);
	}

	/** Un œuf qui craque frémit : des petites particules en continu (côté joueur). */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(CRACKING)) {
			for (int i = 0; i < 2; i++) {
				level.addParticle(ParticleTypes.CRIMSON_SPORE, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.3 + random.nextDouble() * 0.4,
						pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0.0, 0.05, 0.0);
			}
		}
	}

	/** L'œuf éclot : il disparaît et un bébé Dévoreur en sort (le bébé est rattaché au Dévoreur qui a pondu l'œuf). */
	public static void hatch(ServerLevel level, BlockPos pos) {
		level.destroyBlock(pos, false);
		level.playSound(null, pos, SoundEvents.TURTLE_EGG_HATCH, SoundSource.HOSTILE, 1.0F, 0.6F);
		level.sendParticles(ParticleTypes.CRIMSON_SPORE, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 10, 0.2, 0.2, 0.2, 0.02);
		BabyDevourerEntity baby = BabyDevourerEntity.TYPE.create(level, EntitySpawnReason.TRIGGERED);
		if (baby != null) {
			baby.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Mth.wrapDegrees(level.random.nextFloat() * 360.0F), 0.0F);
			baby.setTarget(level.getNearestPlayer(baby.getX(), baby.getY(), baby.getZ(), 24.0, EntitySelector.NO_CREATIVE_OR_SPECTATOR));
			for (DevourerEntity mother : level.getEntitiesOfClass(DevourerEntity.class, new AABB(pos).inflate(64.0))) {
				if (mother.claimEgg(pos)) {
					baby.setOwner(mother.getUUID());
					break;
				}
			}
			level.addFreshEntity(baby);
		}
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}
}
