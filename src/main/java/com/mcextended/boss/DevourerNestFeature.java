package com.mcextended.boss;

import com.mcextended.ruby.RubyContent;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.jspecify.annotations.Nullable;

/**
 * Le nid du Dévoreur : une grosse poche d'air souterraine (~20 blocs de large, forme irrégulière)
 * aux parois couvertes de minerais, avec le Dévoreur endormi au milieu.
 *
 * <p>La rareté et la profondeur (sous la couche 0) sont réglées dans
 * {@code data/mcextended/worldgen/placed_feature/devourer_nest.json} (1 chance sur 4 000 par tronçon de
 * 16 × 16 blocs : environ un nid tous les 1 000 blocs).
 *
 * <p>Le nid tient dans un rayon de 13 blocs autour de son centre : la génération ne déborde jamais
 * au-delà des tronçons voisins.
 */
public class DevourerNestFeature extends Feature<NoneFeatureConfiguration> {
	private static final int RADIUS = 13;
	private static final int DOWN = 5;
	private static final int UP = 10;
	/** Le sol du nid est plat, 4 blocs sous le centre. */
	private static final int FLOOR = -4;

	/** « Génération ×2 » : ces minerais sont deux fois plus fréquents que sur une paroi de grotte normale. */
	private static final float DOUBLED = 2.0F;

	/** Chance qu'un bloc de paroi devienne ce minerai. */
	private record OreChance(Block ore, float chance, int maxVein) {
	}

	private static final List<OreChance> ORES = List.of(
			// Doublés.
			new OreChance(Blocks.DEEPSLATE_COAL_ORE, 0.010F * DOUBLED, 3),
			new OreChance(Blocks.DEEPSLATE_IRON_ORE, 0.015F * DOUBLED, 3),
			new OreChance(Blocks.DEEPSLATE_COPPER_ORE, 0.010F * DOUBLED, 3),
			new OreChance(Blocks.DEEPSLATE_REDSTONE_ORE, 0.010F * DOUBLED, 3),
			new OreChance(Blocks.DEEPSLATE_GOLD_ORE, 0.005F * DOUBLED, 2),
			new OreChance(Blocks.DEEPSLATE_LAPIS_ORE, 0.004F * DOUBLED, 2),
			// Densité normale.
			new OreChance(Blocks.DEEPSLATE_DIAMOND_ORE, 0.003F, 1),
			new OreChance(Blocks.DEEPSLATE_EMERALD_ORE, 0.001F, 1),
			new OreChance(RubyContent.DEEPSLATE_RUBY_ORE, 0.0015F, 1));

	public DevourerNestFeature(Codec<NoneFeatureConfiguration> codec) {
		super(codec);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
		return generate(context.level(), context.origin(), context.random()) != null;
	}

	/** Creuse le nid autour de {@code origin}, le tapisse de minerais et y couche le Dévoreur. Renvoie le Dévoreur. */
	public static @Nullable DevourerEntity generate(WorldGenLevel level, BlockPos origin, RandomSource random) {
		BlockPos center = origin;
		if (center.getY() + FLOOR - 1 <= level.getMinY() + 2) {
			center = center.atY(level.getMinY() + 8);
		}

		// La forme : une grande bulle aplatie et 5 bulles plus petites qui la débordent.
		List<double[]> blobs = new ArrayList<>();
		blobs.add(new double[] {0, 0, 0, 9.0 + random.nextDouble() * 1.5, 5.0 + random.nextDouble() * 1.5, 9.0 + random.nextDouble() * 1.5});
		for (int i = 0; i < 5; i++) {
			double r = 3.5 + random.nextDouble() * 2.0;
			blobs.add(new double[] {random.nextInt(13) - 6, random.nextInt(4) - 1, random.nextInt(13) - 6, r, r * 0.8, r});
		}

		int size = RADIUS * 2 + 1;
		boolean[][][] air = new boolean[size][DOWN + UP + 1][size];
		for (int dx = -RADIUS; dx <= RADIUS; dx++) {
			for (int dy = FLOOR; dy <= UP; dy++) {
				for (int dz = -RADIUS; dz <= RADIUS; dz++) {
					double rough = random.nextDouble() * 0.15;
					for (double[] b : blobs) {
						double x = (dx - b[0]) / b[3];
						double y = (dy - b[1]) / b[4];
						double z = (dz - b[2]) / b[5];
						if (x * x + y * y + z * z <= 1.0 - rough) {
							air[dx + RADIUS][dy + DOWN][dz + RADIUS] = true;
							break;
						}
					}
				}
			}
		}

		// Creuser (sans jamais toucher à la bedrock).
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -RADIUS; dx <= RADIUS; dx++) {
			for (int dy = -DOWN; dy <= UP; dy++) {
				for (int dz = -RADIUS; dz <= RADIUS; dz++) {
					if (!air[dx + RADIUS][dy + DOWN][dz + RADIUS]) {
						continue;
					}
					pos.setWithOffset(center, dx, dy, dz);
					BlockState state = level.getBlockState(pos);
					if (!state.is(Blocks.BEDROCK) && !state.hasBlockEntity()) {
						level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
		}

		// Les parois : on bouche l'eau et la lave, et on sème les minerais.
		for (int dx = -RADIUS; dx <= RADIUS; dx++) {
			for (int dy = -DOWN; dy <= UP; dy++) {
				for (int dz = -RADIUS; dz <= RADIUS; dz++) {
					if (air[dx + RADIUS][dy + DOWN][dz + RADIUS] || !touchesAir(air, dx, dy, dz)) {
						continue;
					}
					pos.setWithOffset(center, dx, dy, dz);
					BlockState state = level.getBlockState(pos);
					if (!state.getFluidState().isEmpty()) {
						level.setBlock(pos, Blocks.DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
						state = Blocks.DEEPSLATE.defaultBlockState();
					}
					if (dy == FLOOR - 1 && !state.isSolid()) {
						// Un sol solide sous le Dévoreur.
						level.setBlock(pos, Blocks.DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
						state = Blocks.DEEPSLATE.defaultBlockState();
					}
					if (state.is(BlockTags.BASE_STONE_OVERWORLD)) {
						placeOre(level, pos.immutable(), random, air, center);
					}
				}
			}
		}

		// Le Dévoreur, endormi au milieu du nid.
		BlockPos bed = center.above(FLOOR);
		DevourerEntity devourer = DevourerEntity.TYPE.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (devourer == null) {
			return null;
		}
		devourer.snapTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
		devourer.setDormant(true);
		devourer.setHome(center);
		level.addFreshEntity(devourer);
		return devourer;
	}

	private static boolean touchesAir(boolean[][][] air, int dx, int dy, int dz) {
		for (Direction direction : Direction.values()) {
			int x = dx + direction.getStepX() + RADIUS;
			int y = dy + direction.getStepY() + DOWN;
			int z = dz + direction.getStepZ() + RADIUS;
			if (x >= 0 && y >= 0 && z >= 0 && x < air.length && y < air[0].length && z < air.length && air[x][y][z]) {
				return true;
			}
		}
		return false;
	}

	private static void placeOre(WorldGenLevel level, BlockPos pos, RandomSource random, boolean[][][] air, BlockPos center) {
		float roll = random.nextFloat();
		for (OreChance chance : ORES) {
			if (roll >= chance.chance()) {
				roll -= chance.chance();
				continue;
			}
			// Un petit filon qui s'enfonce dans la paroi.
			BlockPos vein = pos;
			int count = 1 + random.nextInt(chance.maxVein());
			for (int i = 0; i < count; i++) {
				level.setBlock(vein, chance.ore().defaultBlockState(), Block.UPDATE_CLIENTS);
				BlockPos next = vein.relative(Direction.getRandom(random));
				int dx = next.getX() - center.getX();
				int dy = next.getY() - center.getY();
				int dz = next.getZ() - center.getZ();
				boolean inside = Math.abs(dx) <= RADIUS && dy >= -DOWN && dy <= UP && Math.abs(dz) <= RADIUS;
				if (!inside || air[dx + RADIUS][dy + DOWN][dz + RADIUS] || !level.getBlockState(next).is(BlockTags.BASE_STONE_OVERWORLD)) {
					return;
				}
				vein = next;
			}
			return;
		}
	}
}
