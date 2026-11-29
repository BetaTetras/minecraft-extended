package com.mcextended.ruby;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Place de petits filons de rubis (1 ou 2 blocs) uniquement :
 * <ul>
 *   <li>dans de la deepslate (pas de pierre, pas de tuf) ;</li>
 *   <li>sur une paroi visible ;</li>
 *   <li>d'une grande grotte (au moins 120 blocs d'air dans un cube de 7×7×7 devant la paroi).</li>
 * </ul>
 * Les tunnels étroits et la roche pleine n'en contiennent jamais : il faut explorer les grandes cavernes.
 */
public class CaveRubyOreFeature extends Feature<NoneFeatureConfiguration> {
	private static final int CAVE_RADIUS = 3;
	private static final int MIN_CAVE_AIR = 120;

	public CaveRubyOreFeature(Codec<NoneFeatureConfiguration> codec) {
		super(codec);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
		WorldGenLevel level = context.level();
		RandomSource random = context.random();
		BlockPos origin = context.origin();
		for (int attempt = 0; attempt < 16; attempt++) {
			BlockPos pos = origin.offset(random.nextInt(11) - 5, random.nextInt(11) - 5, random.nextInt(11) - 5);
			if (!level.getBlockState(pos).is(Blocks.DEEPSLATE)) {
				continue;
			}
			BlockPos air = exposedAir(level, pos);
			if (air == null || !isLargeCave(level, air)) {
				continue;
			}
			placeVein(level, pos, 1 + random.nextInt(2), random);
			return true;
		}
		return false;
	}

	private static BlockPos exposedAir(WorldGenLevel level, BlockPos pos) {
		for (Direction direction : Direction.values()) {
			BlockPos next = pos.relative(direction);
			if (level.getBlockState(next).isAir()) {
				return next;
			}
		}
		return null;
	}

	private static boolean isLargeCave(WorldGenLevel level, BlockPos center) {
		int air = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-CAVE_RADIUS, -CAVE_RADIUS, -CAVE_RADIUS), center.offset(CAVE_RADIUS, CAVE_RADIUS, CAVE_RADIUS))) {
			if (level.getBlockState(pos).isAir() && ++air >= MIN_CAVE_AIR) {
				return true;
			}
		}
		return false;
	}

	private static void placeVein(WorldGenLevel level, BlockPos start, int size, RandomSource random) {
		BlockPos pos = start;
		for (int i = 0; i < size; i++) {
			level.setBlock(pos, RubyContent.DEEPSLATE_RUBY_ORE.defaultBlockState(), Block.UPDATE_CLIENTS);
			BlockPos next = null;
			for (int tries = 0; tries < 6 && next == null; tries++) {
				BlockPos candidate = pos.relative(Direction.getRandom(random));
				if (level.getBlockState(candidate).is(Blocks.DEEPSLATE)) {
					next = candidate;
				}
			}
			if (next == null) {
				return;
			}
			pos = next;
		}
	}
}
