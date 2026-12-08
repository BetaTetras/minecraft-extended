package com.mcextended.drink;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Le pressoir : des fruits, puis une bouteille vide, et la boisson est prête tout de suite. */
public class PressBlock extends MakerBlock {
	public static final MapCodec<PressBlock> CODEC = simpleCodec(PressBlock::new);

	public PressBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof PressBlockEntity entity)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (stack.is(Items.GLASS_BOTTLE)) {
			if (!level.isClientSide()) {
				ItemStack result = entity.press();
				if (result.isEmpty()) {
					message(player, Component.translatable(entity.ingredients().isEmpty() ? "mcextended.drink.press.empty" : "mcextended.drink.wrong"));
					return InteractionResult.FAIL;
				}
				fillBottle(level, pos, player, hand, stack, result);
				sound(level, pos, SoundEvents.PISTON_CONTRACT);
			}
			return InteractionResult.SUCCESS;
		}
		return Drink.isIngredient(Drink.Maker.PRESS, stack)
				? insert(Drink.Maker.PRESS, entity, stack, level, pos, player, hand) : InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof PressBlockEntity entity)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			if (entity.ingredients().isEmpty()) {
				message(player, Component.translatable("mcextended.drink.press.empty"));
			} else {
				takeBack(entity, level, pos, player);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new PressBlockEntity(pos, state);
	}
}
