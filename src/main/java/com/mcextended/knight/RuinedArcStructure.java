package com.mcextended.knight;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * La structure « arc en ruine » ({@code mcextended:arc_en_ruine}), en surface dans les plaines, forêts et
 * collines. Rareté proche d'un temple du désert : voir {@code structure_set/arc_en_ruine.json}.
 * Un arc sur quatre est entier ; seul le premier arc entier découvert dans le monde abrite le Chevalier déchu.
 */
public class RuinedArcStructure extends Structure {
	public static final MapCodec<RuinedArcStructure> CODEC = simpleCodec(RuinedArcStructure::new);

	/** Écart de hauteur maximal (en blocs) sur l'emprise de l'arc. */
	private static final int MAX_SLOPE = 6;

	public RuinedArcStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		WorldgenRandom random = context.random();
		Rotation rotation = Rotation.getRandom(random);
		Identifier template = ArcLayout.pick(random);
		BlockPos start = new BlockPos(context.chunkPos().getMinBlockX(), 0, context.chunkPos().getMinBlockZ());
		RuinedArcPiece probe = new RuinedArcPiece(context.structureTemplateManager(), template, start, rotation);
		BoundingBox box = probe.getBoundingBox();
		// Posé à la hauteur médiane de son emprise : la couche 0 du fichier (le pied du socle et des marches)
		// remplace le bloc de surface. Le terrain trop accidenté est refusé (l'arc creuserait la colline).
		int[][] points = {{box.minX(), box.minZ()}, {box.maxX(), box.minZ()}, {box.minX(), box.maxZ()}, {box.maxX(), box.maxZ()},
				{(box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2},
				{(box.minX() + box.maxX()) / 2, box.minZ()}, {(box.minX() + box.maxX()) / 2, box.maxZ()},
				{box.minX(), (box.minZ() + box.maxZ()) / 2}, {box.maxX(), (box.minZ() + box.maxZ()) / 2}};
		int[] heights = new int[points.length];
		for (int i = 0; i < points.length; i++) {
			heights[i] = context.chunkGenerator().getFirstOccupiedHeight(points[i][0], points[i][1], Heightmap.Types.WORLD_SURFACE_WG,
					context.heightAccessor(), context.randomState());
		}
		java.util.Arrays.sort(heights);
		int ground = heights[heights.length / 2];
		if (heights[0] < context.chunkGenerator().getSeaLevel() || heights[heights.length - 1] - heights[0] > MAX_SLOPE) {
			return Optional.empty();
		}
		BlockPos origin = start.atY(ground);
		return Optional.of(new GenerationStub(origin, builder ->
				builder.addPiece(new RuinedArcPiece(context.structureTemplateManager(), template, origin, rotation))));
	}

	@Override
	public StructureType<?> type() {
		return KnightContent.ARC_STRUCTURE;
	}
}
