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
		// Posé sur le point le plus bas de son emprise : le côté en pente est dégagé (l'air du fichier vide le terrain).
		int lowest = Integer.MAX_VALUE;
		int[][] points = {{box.minX(), box.minZ()}, {box.maxX(), box.minZ()}, {box.minX(), box.maxZ()}, {box.maxX(), box.maxZ()},
				{(box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2}};
		for (int[] p : points) {
			lowest = Math.min(lowest, context.chunkGenerator().getFirstOccupiedHeight(p[0], p[1], Heightmap.Types.WORLD_SURFACE_WG,
					context.heightAccessor(), context.randomState()));
		}
		if (lowest < context.chunkGenerator().getSeaLevel()) {
			return Optional.empty();
		}
		// lowest = le bloc de surface : la couche 3 du fichier (le muret) prend sa place.
		BlockPos origin = start.atY(lowest - ArcLayout.BURIED);
		return Optional.of(new GenerationStub(origin, builder ->
				builder.addPiece(new RuinedArcPiece(context.structureTemplateManager(), template, origin, rotation))));
	}

	@Override
	public StructureType<?> type() {
		return KnightContent.ARC_STRUCTURE;
	}
}
