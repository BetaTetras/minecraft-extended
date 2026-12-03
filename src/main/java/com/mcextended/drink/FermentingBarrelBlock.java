package com.mcextended.drink;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Le tonneau de fermentation : 4 ingrédients, un seau d'eau pour le fermer, puis il faut attendre. */
public class FermentingBarrelBlock extends MakerBlock {
	public static final MapCodec<FermentingBarrelBlock> CODEC = simpleCodec(FermentingBarrelBlock::new);
	/** Fermé : ça fermente, ou c'est prêt à servir. */
	public static final BooleanProperty SEALED = BooleanProperty.create("sealed");

	public FermentingBarrelBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(SEALED, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(SEALED);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof FermentingBarrelBlockEntity entity)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		boolean sealed = state.getValue(SEALED);
		if (stack.is(Items.GLASS_BOTTLE)) {
			if (!level.isClientSide()) {
				ItemStack result = entity.serve(level.getGameTime());
				if (result.isEmpty()) {
					message(player, status(entity, level));
					return InteractionResult.FAIL;
				}
				fillBottle(level, pos, player, hand, stack, result);
				if (entity.drink() == null) {
					level.setBlockAndUpdate(pos, state.setValue(SEALED, false));
				}
			}
			return InteractionResult.SUCCESS;
		}
		if (stack.is(Items.WATER_BUCKET)) {
			// Toujours géré ici : le seau ne doit pas se vider par terre.
			if (!level.isClientSide()) {
				if (!sealed && entity.seal(level.getGameTime())) {
					player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
					level.setBlockAndUpdate(pos, state.setValue(SEALED, true));
					sound(level, pos, SoundEvents.BUCKET_EMPTY);
				} else if (!entity.ingredients().isEmpty()) {
					message(player, Component.translatable("mcextended.drink.wrong"));
					return InteractionResult.FAIL;
				}
				message(player, status(entity, level));
			}
			return InteractionResult.SUCCESS;
		}
		return !sealed && Drink.isIngredient(Drink.Maker.BARREL, stack)
				? insert(Drink.Maker.BARREL, entity, stack, level, pos, player, hand) : InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof FermentingBarrelBlockEntity entity)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			if (entity.ingredients().isEmpty()) {
				message(player, status(entity, level));
			} else {
				takeBack(entity, level, pos, player);
			}
		}
		return InteractionResult.SUCCESS;
	}

	/** Où en est le tonneau : vide, en fermentation (avec le pourcentage) ou prêt (avec la qualité). */
	private static Component status(FermentingBarrelBlockEntity entity, Level level) {
		if (entity.drink() == null) {
			return Component.translatable("mcextended.drink.barrel.empty");
		}
		long age = entity.age(level.getGameTime());
		Fermentation quality = Fermentation.after(age);
		if (quality == null) {
			return Component.translatable("mcextended.drink.barrel.fermenting", name(entity.drink()), age * 100 / Fermentation.DAY);
		}
		return Component.translatable("mcextended.drink.barrel.ready", name(entity.drink()),
				Component.translatable("mcextended.drink.quality." + quality.id), entity.bottles());
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(SEALED) && random.nextInt(6) == 0) {
			level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 1.02,
					pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0.0, 0.02, 0.0);
		}
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FermentingBarrelBlockEntity(pos, state);
	}
}
