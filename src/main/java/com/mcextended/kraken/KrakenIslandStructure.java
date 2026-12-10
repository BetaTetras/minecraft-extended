package com.mcextended.kraken;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * La structure « île du Calamar géant » ({@code mcextended:ile_calamar}) : dans les îles extérieures de l'End,
 * au-dessus du vide (jamais collée à une autre île). Rare : voir {@code structure_set/ile_calamar.json}.
 * Seule la première île découverte dans le monde abrite le calamar.
 */
public class KrakenIslandStructure extends Structure {
	public static final MapCodec<KrakenIslandStructure> CODEC = simpleCodec(KrakenIslandStructure::new);

	/** Hauteur du sol de la plateforme. */
	public static final int FLOOR_Y = 64;
	/** L'île fait 31 × 30 blocs : on vérifie qu'il n'y a que du vide sous toute son emprise (et un peu autour). */
	private static final int[][] PROBES = {{15, 14}, {-4, -4}, {34, -4}, {-4, 33}, {34, 33}, {15, -4}, {15, 33}, {-4, 14}, {34, 14}};

	public KrakenIslandStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int x0 = context.chunkPos().getMinBlockX();
		int z0 = context.chunkPos().getMinBlockZ();
		int empty = context.heightAccessor().getMinY();
		for (int[] probe : PROBES) {
			int height = context.chunkGenerator().getFirstOccupiedHeight(x0 + probe[0], z0 + probe[1], Heightmap.Types.WORLD_SURFACE_WG,
					context.heightAccessor(), context.randomState());
			if (height > empty + 1) {
				return Optional.empty();
			}
		}
		BlockPos origin = new BlockPos(x0, FLOOR_Y - KrakenIslandPiece.FLOOR_CENTER.getY(), z0);
		return Optional.of(new GenerationStub(origin, builder ->
				builder.addPiece(new KrakenIslandPiece(context.structureTemplateManager(), origin))));
	}

	@Override
	public StructureType<?> type() {
		return KrakenContent.ISLAND_STRUCTURE;
	}
}
