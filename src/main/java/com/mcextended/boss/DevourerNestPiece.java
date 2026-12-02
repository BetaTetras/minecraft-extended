package com.mcextended.boss;

import com.mcextended.ruby.RubyContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.jspecify.annotations.Nullable;

/**
 * La pièce unique du nid du Dévoreur : une grande arène souterraine (~35 blocs de large, ~13 de haut, sol
 * plat pour se battre, bords irréguliers) aux parois couvertes de minerais, avec le Dévoreur endormi au milieu.
 *
 * <p>Le jeu génère une structure tronçon par tronçon (16 × 16 blocs) : chaque tronçon ne modifie que ses
 * propres blocs. La forme du nid est donc tirée d'une « graine » enregistrée dans la pièce, pour que tous les
 * tronçons voient exactement la même poche. Le Dévoreur n'apparaît qu'une fois, dans le tronçon qui contient
 * son lit.
 */
public class DevourerNestPiece extends StructurePiece {
	private static final int RADIUS = 24;
	private static final int DOWN = 5;
	private static final int UP = 12;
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

	private final BlockPos center;
	private final long seed;

	public DevourerNestPiece(BlockPos center, long seed, int minY) {
		this(clampCenter(center, minY), seed);
	}

	private DevourerNestPiece(BlockPos center, long seed) {
		super(DevourerContent.NEST_PIECE, 0, new BoundingBox(center.getX() - RADIUS, center.getY() - DOWN, center.getZ() - RADIUS,
				center.getX() + RADIUS, center.getY() + UP, center.getZ() + RADIUS));
		this.center = center;
		this.seed = seed;
	}

	/** Relit la pièce depuis la sauvegarde du monde. */
	public DevourerNestPiece(CompoundTag tag) {
		super(DevourerContent.NEST_PIECE, tag);
		this.center = new BlockPos(tag.getIntOr("CX", 0), tag.getIntOr("CY", 0), tag.getIntOr("CZ", 0));
		this.seed = tag.getLongOr("Seed", 0L);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putInt("CX", center.getX());
		tag.putInt("CY", center.getY());
		tag.putInt("CZ", center.getZ());
		tag.putLong("Seed", seed);
	}

	/** Le nid ne doit jamais toucher la bedrock du fond du monde. */
	private static BlockPos clampCenter(BlockPos center, int minY) {
		return center.getY() + FLOOR - 1 <= minY + 2 ? center.atY(minY + 8) : center;
	}

	public BlockPos center() {
		return center;
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
			BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
		place(level, chunkBox);
	}

	/**
	 * Creuse la partie du nid comprise dans {@code area}, tapisse ses parois de minerais et, si le lit du
	 * Dévoreur est dans {@code area}, y couche le Dévoreur. Renvoie le Dévoreur posé, ou {@code null}.
	 */
	public @Nullable DevourerEntity place(WorldGenLevel level, BoundingBox area) {
		boolean[][][] air = shape();

		// Creuser (sans jamais toucher à la bedrock).
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -RADIUS; dx <= RADIUS; dx++) {
			for (int dy = -DOWN; dy <= UP; dy++) {
				for (int dz = -RADIUS; dz <= RADIUS; dz++) {
					pos.setWithOffset(center, dx, dy, dz);
					if (!air[dx + RADIUS][dy + DOWN][dz + RADIUS] || !area.isInside(pos)) {
						continue;
					}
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
					pos.setWithOffset(center, dx, dy, dz);
					if (air[dx + RADIUS][dy + DOWN][dz + RADIUS] || !touchesAir(air, dx, dy, dz) || !area.isInside(pos)) {
						continue;
					}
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
						// Un tirage propre à chaque bloc : le résultat ne dépend pas de l'ordre des tronçons.
						placeOre(level, pos.immutable(), RandomSource.create(seed ^ pos.asLong() * 0x9E3779B97F4A7C15L), air, area);
					}
				}
			}
		}

		// Le Dévoreur, endormi au milieu du nid (un seul par nid).
		BlockPos bed = center.above(FLOOR);
		if (!area.isInside(bed)) {
			return null;
		}
		DevourerEntity devourer = DevourerEntity.TYPE.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (devourer == null) {
			return null;
		}
		devourer.snapTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, RandomSource.create(seed).nextFloat() * 360.0F, 0.0F);
		devourer.setDormant(true);
		devourer.setHome(center);
		devourer.markFromNest();
		level.addFreshEntity(devourer);
		return devourer;
	}

	/**
	 * La forme du nid (vrai = air) : une grande bulle (~36 blocs de large, coupée à plat 4 blocs sous son
	 * centre : le sol fait ~32 blocs de large) et 6 bulles plus petites qui débordent sur les côtés.
	 */
	private boolean[][][] shape() {
		RandomSource random = RandomSource.create(seed);
		List<double[]> blobs = new ArrayList<>();
		blobs.add(new double[] {0, 0, 0, 17.5 + random.nextDouble() * 1.5, 9.0 + random.nextDouble(), 17.5 + random.nextDouble() * 1.5});
		for (int i = 0; i < 6; i++) {
			double r = 4.5 + random.nextDouble() * 2.5;
			blobs.add(new double[] {random.nextInt(27) - 13, random.nextInt(4) - 1, random.nextInt(27) - 13, r, r * 0.8, r});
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
		return air;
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

	private void placeOre(WorldGenLevel level, BlockPos pos, RandomSource random, boolean[][][] air, BoundingBox area) {
		float roll = random.nextFloat();
		for (OreChance chance : ORES) {
			if (roll >= chance.chance()) {
				roll -= chance.chance();
				continue;
			}
			// Un petit filon qui s'enfonce dans la paroi (sans sortir du tronçon en cours).
			BlockPos vein = pos;
			int count = 1 + random.nextInt(chance.maxVein());
			for (int i = 0; i < count; i++) {
				level.setBlock(vein, chance.ore().defaultBlockState(), Block.UPDATE_CLIENTS);
				BlockPos next = vein.relative(Direction.getRandom(random));
				int dx = next.getX() - center.getX();
				int dy = next.getY() - center.getY();
				int dz = next.getZ() - center.getZ();
				boolean inside = Math.abs(dx) <= RADIUS && dy >= -DOWN && dy <= UP && Math.abs(dz) <= RADIUS && area.isInside(next);
				if (!inside || air[dx + RADIUS][dy + DOWN][dz + RADIUS] || !level.getBlockState(next).is(BlockTags.BASE_STONE_OVERWORLD)) {
					return;
				}
				vein = next;
			}
			return;
		}
	}
}
