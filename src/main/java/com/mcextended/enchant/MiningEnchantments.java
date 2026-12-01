package com.mcextended.enchant;

import com.mcextended.MinecraftExtended;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Les enchantements qui agissent quand un joueur casse un bloc : Magnétisme, Excavation, Timber et Mineur de veine. */
public final class MiningEnchantments {
	/** Timber : nombre maximum de bûches coupées d'un coup, par niveau. */
	private static final int[] TIMBER_LOGS = {16, 48, 128};
	/** Timber : jusqu'où on cherche des feuilles pour reconnaître un arbre. */
	private static final int TREE_SEARCH_LIMIT = 256;

	/** Mineur de veine : nombre maximum de blocs cassés d'un coup (le premier compris), par niveau. */
	private static final int[] VEIN_BLOCKS = {8, 16, 32};
	/** Les blocs considérés comme des minerais. */
	private static final TagKey<Block> VEIN_ORES = TagKey.create(Registries.BLOCK, MinecraftExtended.id("vein_ores"));

	/** Le joueur qui reçoit directement les objets et l'expérience des blocs en train d'être cassés. */
	private static ServerPlayer collector;
	/** Vrai pendant qu'on casse les blocs supplémentaires, pour ne pas relancer l'effet. */
	private static boolean breakingExtra;

	private MiningEnchantments() {
	}

	/** Le joueur qui attire les objets en ce moment, ou {@code null}. */
	public static ServerPlayer collector() {
		return collector;
	}

	/** Exécute {@code action} ; si l'outil a Magnétisme, ce qui tombe pendant ce temps va au joueur. */
	static <T> T collecting(ServerPlayer player, ItemStack tool, Supplier<T> action) {
		ServerPlayer previous = collector;
		if (ModEnchantments.level(tool, ModEnchantments.MAGNETISM) > 0) {
			collector = player;
		}
		try {
			return action.get();
		} finally {
			collector = previous;
		}
	}

	/** Entoure la destruction d'un bloc par un joueur (voir {@code ServerPlayerGameModeMixin}). */
	public static boolean destroyBlock(ServerPlayer player, BlockPos pos, BooleanSupplier vanilla) {
		if (breakingExtra) {
			return vanilla.getAsBoolean();
		}
		ServerLevel level = player.level();
		ItemStack tool = player.getMainHandItem();
		BlockState state = level.getBlockState(pos);
		List<BlockPos> extra = new ArrayList<>();
		// S'accroupir permet de ne casser qu'un bloc.
		if (!player.isShiftKeyDown()) {
			if (ModEnchantments.level(tool, ModEnchantments.EXCAVATION) > 0 && state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
				// La face visée se calcule avant que le bloc disparaisse.
				extra = area(level, pos, hitFace(player, pos));
			}
			int timber = ModEnchantments.level(tool, ModEnchantments.TIMBER);
			if (timber > 0 && state.is(BlockTags.LOGS)) {
				extra = tree(level, pos, state, TIMBER_LOGS[Math.min(timber, TIMBER_LOGS.length) - 1] - 1);
			}
			int vein = ModEnchantments.level(tool, ModEnchantments.VEIN_MINER);
			// Avec une pioche trop faible, la veine ne donnerait rien : on ne la détruit pas.
			if (vein > 0 && state.is(VEIN_ORES) && player.hasCorrectToolForDrops(state)) {
				extra = vein(level, pos, state, VEIN_BLOCKS[Math.min(vein, VEIN_BLOCKS.length) - 1] - 1);
			}
		}
		List<BlockPos> others = extra;
		return collecting(player, tool, () -> {
			boolean broken = vanilla.getAsBoolean();
			if (broken && !others.isEmpty()) {
				breakingExtra = true;
				try {
					for (BlockPos other : others) {
						// L'outil s'est cassé : on s'arrête.
						if (tool.isEmpty() || player.getMainHandItem() != tool) {
							break;
						}
						player.gameMode.destroyBlock(other);
					}
				} finally {
					breakingExtra = false;
				}
			}
			return broken;
		});
	}

	private static Direction hitFace(ServerPlayer player, BlockPos pos) {
		HitResult hit = player.pick(player.blockInteractionRange() + 1.0, 1.0F, false);
		if (hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK && block.getBlockPos().equals(pos)) {
			return block.getDirection();
		}
		return Direction.orderedByNearest(player)[0].getOpposite();
	}

	/** Excavation : les 8 blocs de pelle autour de {@code center}, dans le plan de la face visée. */
	private static List<BlockPos> area(ServerLevel level, BlockPos center, Direction face) {
		List<BlockPos> blocks = new ArrayList<>();
		for (int a = -1; a <= 1; a++) {
			for (int b = -1; b <= 1; b++) {
				BlockPos pos = switch (face.getAxis()) {
					case X -> center.offset(0, a, b);
					case Y -> center.offset(a, 0, b);
					case Z -> center.offset(a, b, 0);
				};
				BlockState state = level.getBlockState(pos);
				if (!pos.equals(center) && state.is(BlockTags.MINEABLE_WITH_SHOVEL) && state.getDestroySpeed(level, pos) >= 0) {
					blocks.add(pos);
				}
			}
		}
		return blocks;
	}

	/**
	 * Timber : les bûches du même type reliées à {@code start}, à sa hauteur ou au-dessus, les plus
	 * proches d'abord. Liste vide si aucune ne touche des feuilles naturelles (une construction).
	 */
	private static List<BlockPos> tree(ServerLevel level, BlockPos start, BlockState log, int max) {
		List<BlockPos> logs = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		Deque<BlockPos> queue = new ArrayDeque<>();
		seen.add(start);
		queue.add(start);
		boolean natural = false;
		while (!queue.isEmpty() && (logs.size() < max || !natural) && seen.size() < TREE_SEARCH_LIMIT) {
			BlockPos current = queue.poll();
			for (BlockPos near : BlockPos.betweenClosed(current.offset(-1, -1, -1), current.offset(1, 1, 1))) {
				BlockState state = level.getBlockState(near);
				if (state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT)) {
					natural = true;
				} else if (near.getY() >= start.getY() && state.is(log.getBlock()) && !seen.contains(near)) {
					BlockPos found = near.immutable();
					seen.add(found);
					queue.add(found);
					if (logs.size() < max) {
						logs.add(found);
					}
				}
			}
		}
		return natural ? logs : new ArrayList<>();
	}

	/** Mineur de veine : les blocs du même minerai qui touchent {@code start} (coins compris), les plus proches d'abord. */
	private static List<BlockPos> vein(ServerLevel level, BlockPos start, BlockState ore, int max) {
		String kind = oreKind(ore.getBlock());
		List<BlockPos> blocks = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		Deque<BlockPos> queue = new ArrayDeque<>();
		seen.add(start);
		queue.add(start);
		while (!queue.isEmpty() && blocks.size() < max) {
			BlockPos current = queue.poll();
			for (BlockPos near : BlockPos.betweenClosed(current.offset(-1, -1, -1), current.offset(1, 1, 1))) {
				if (blocks.size() < max && !seen.contains(near) && oreKind(level.getBlockState(near).getBlock()).equals(kind)) {
					BlockPos found = near.immutable();
					seen.add(found);
					queue.add(found);
					blocks.add(found);
				}
			}
		}
		return blocks;
	}

	/** Le minerai sans sa roche : le fer de la pierre et celui de l'ardoise des abîmes forment une même veine. */
	private static String oreKind(Block block) {
		return BuiltInRegistries.BLOCK.getKey(block).toString().replace("deepslate_", "");
	}
}
