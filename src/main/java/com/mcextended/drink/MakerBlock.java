package com.mcextended.drink;

import com.mcextended.cooking.SoupCauldronBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Ce que le pressoir et le tonneau ont en commun : on y met des ingrédients au clic droit, on les reprend main vide. */
abstract class MakerBlock extends HorizontalDirectionalBlock implements EntityBlock {
	protected MakerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	/** Met un ingrédient ; quand le mélange forme une boisson, son nom s'affiche (sauf celui d'un breuvage secret). */
	protected static InteractionResult insert(Drink.Maker maker, IngredientsBlockEntity entity, ItemStack stack, Level level, BlockPos pos, Player player,
			InteractionHand hand) {
		if (!level.isClientSide()) {
			if (entity.isFull()) {
				message(player, Component.translatable("mcextended.drink.full"));
				return InteractionResult.FAIL;
			}
			entity.add(stack);
			SoupCauldronBlock.consumeIngredient(player, hand, stack);
			sound(level, pos, SoundEvents.COMPOSTER_FILL);
			Drink drink = Drink.match(maker, entity.ingredients());
			if (drink != null) {
				message(player, name(drink));
			}
		}
		return InteractionResult.SUCCESS;
	}

	/** Reprend le dernier ingrédient, s'il y en a un. */
	protected static void takeBack(IngredientsBlockEntity entity, Level level, BlockPos pos, Player player) {
		ItemStack back = entity.takeBack();
		if (!back.isEmpty() && !player.getInventory().add(back)) {
			player.drop(back, false);
		}
		sound(level, pos, SoundEvents.ITEM_PICKUP);
	}

	protected static void fillBottle(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack bottle, ItemStack filled) {
		player.setItemInHand(hand, ItemUtils.createFilledResult(bottle, player, filled));
		sound(level, pos, SoundEvents.BOTTLE_FILL);
	}

	protected static Component name(Drink drink) {
		return Drink.SECRETS.contains(drink) ? Component.translatable("mcextended.drink.unknown") : DrinkContent.item(drink).getName();
	}

	protected static void sound(Level level, BlockPos pos, SoundEvent sound) {
		level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.8F, 1.0F);
	}

	/** Dans la barre d'action, jamais dans le chat. */
	protected static void message(Player player, Component text) {
		player.displayClientMessage(text.copy().withStyle(ChatFormatting.YELLOW), true);
	}
}
