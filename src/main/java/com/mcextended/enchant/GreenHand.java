package com.mcextended.enchant;

import java.util.List;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Green Hand : clic droit sur une culture mûre pour récolter et replanter toute la zone. */
public final class GreenHand {
	private GreenHand() {
	}

	static void register() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> use(player, level, hand, hit.getBlockPos()));
	}

	/** Le niveau donne le rayon : I = 3×3, II = 5×5, III = 7×7. */
	public static InteractionResult use(Player player, Level level, InteractionHand hand, BlockPos center) {
		ItemStack hoe = player.getItemInHand(hand);
		int radius = ModEnchantments.level(hoe, ModEnchantments.GREEN_HAND);
		if (radius <= 0 || player.isSpectator() || !isMature(level.getBlockState(center))) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
			MiningEnchantments.collecting(serverPlayer, hoe, () -> {
				// La culture visée d'abord, au cas où la houe se casse.
				harvest(serverLevel, serverPlayer, hand, hoe, center);
				for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, 0, -radius), center.offset(radius, 0, radius))) {
					if (hoe.isEmpty()) {
						break;
					}
					harvest(serverLevel, serverPlayer, hand, hoe, pos.immutable());
				}
				return null;
			});
		}
		return InteractionResult.SUCCESS;
	}

	private static boolean isMature(BlockState state) {
		if (state.getBlock() instanceof CropBlock crop) {
			return crop.isMaxAge(state);
		}
		return state.is(Blocks.NETHER_WART) && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE;
	}

	private static void harvest(ServerLevel level, ServerPlayer player, InteractionHand hand, ItemStack hoe, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!isMature(state) || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, Direction.UP, hoe)) {
			return;
		}
		List<ItemStack> drops = Block.getDrops(state, level, pos, null, player, hoe);
		Item seed = state.getBlock().asItem();
		// Une graine sert à replanter : prise dans la récolte, sinon dans l'inventaire.
		boolean replant = takeOne(drops, seed) || takeOne(player.getInventory().getNonEquipmentItems(), seed)
				|| player.isCreative();
		BlockState next = Blocks.AIR.defaultBlockState();
		if (replant) {
			next = state.getBlock() instanceof CropBlock crop ? crop.getStateForAge(0) : Blocks.NETHER_WART.defaultBlockState();
		}
		// Particules et son d'un bloc cassé.
		level.levelEvent(2001, pos, Block.getId(state));
		level.setBlockAndUpdate(pos, next);
		drops.forEach(drop -> Block.popResource(level, pos, drop));
		hoe.hurtAndBreak(1, player, hand.asEquipmentSlot());
	}

	private static boolean takeOne(List<ItemStack> stacks, Item item) {
		for (ItemStack stack : stacks) {
			if (!stack.isEmpty() && stack.is(item)) {
				stack.shrink(1);
				return true;
			}
		}
		return false;
	}
}
