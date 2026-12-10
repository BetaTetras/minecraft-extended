package com.mcextended.kraken;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Le Calamar géant de l'End : enregistrement, règle de l'arène (pas de blocs posés pendant le combat) et
 * île de test ronde.
 */
public final class KrakenContent {
	private KrakenContent() {
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(KrakenEntity.TYPE, KrakenEntity.createAttributes());
		// Ni pont ni pilier pendant le combat : on reste sur l'île.
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world instanceof ServerLevel level && player.getItemInHand(hand).getItem() instanceof BlockItem && fighting(level, player) != null) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
	}

	/** Le calamar réveillé contre lequel ce joueur se bat en ce moment, s'il y en a un. */
	public static @Nullable KrakenEntity fighting(ServerLevel level, Player player) {
		for (KrakenEntity kraken : level.getEntitiesOfClass(KrakenEntity.class, player.getBoundingBox().inflate(32.0))) {
			if (kraken.isAwake() && kraken.fighters().contains(player)) {
				return kraken;
			}
		}
		return null;
	}

	/**
	 * Pose une île de test ronde (10 blocs de diamètre, dessous arrondi) dont le dessus est le bloc {@code top},
	 * avec le calamar endormi dessous. Le vide autour est dégagé.
	 */
	public static @Nullable KrakenEntity placeTestIsland(ServerLevel level, BlockPos top) {
		int radius = (int) KrakenEntity.PLATFORM_RADIUS;
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState endStone = Blocks.END_STONE.defaultBlockState();
		BlockState bricks = Blocks.END_STONE_BRICKS.defaultBlockState();
		double r = radius - 0.01;
		for (int dx = -radius - 3; dx <= radius + 3; dx++) {
			for (int dz = -radius - 3; dz <= radius + 3; dz++) {
				double d = Math.sqrt((dx + 0.5) * (dx + 0.5) + (dz + 0.5) * (dz + 0.5));
				for (int dy = -radius; dy <= 12; dy++) {
					BlockPos pos = top.offset(dx, dy, dz);
					BlockState state = air;
					if (dy <= 0 && d <= r) {
						// Le dessous en demi-sphère.
						double depth = Math.sqrt(Math.max(0.0, r * r - d * d));
						if (-dy <= depth) {
							state = dy == 0 ? (d < 2.0 ? bricks : endStone) : endStone;
						}
					}
					level.setBlock(pos, state, Block.UPDATE_CLIENTS);
				}
			}
		}
		KrakenEntity kraken = KrakenEntity.TYPE.create(level, EntitySpawnReason.COMMAND);
		if (kraken == null) {
			return null;
		}
		kraken.setHome(top);
		level.addFreshEntity(kraken);
		return kraken;
	}
}
