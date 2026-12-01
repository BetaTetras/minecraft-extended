package com.mcextended.boss;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * La structure « nid du Dévoreur » ({@code mcextended:nid_devoreur}), trouvable avec
 * {@code /locate structure mcextended:nid_devoreur}.
 *
 * <p>Où et combien : {@code data/mcextended/worldgen/structure_set/nid_devoreur.json} (une case de
 * 64 × 64 tronçons, soit 1 024 blocs, contient un nid) et le tag de biomes
 * {@code has_structure/nid_devoreur} (tout l'Overworld). Le centre du nid est entre les couches -48 et -14 (son sol est 4 blocs plus bas).
 */
public class DevourerNestStructure extends Structure {
	public static final MapCodec<DevourerNestStructure> CODEC = simpleCodec(DevourerNestStructure::new);

	private static final int MIN_Y = -48;
	private static final int MAX_Y = -14;

	public DevourerNestStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		WorldgenRandom random = context.random();
		int y = MIN_Y + random.nextInt(MAX_Y - MIN_Y + 1);
		BlockPos center = new BlockPos(context.chunkPos().getBlockX(8), y, context.chunkPos().getBlockZ(8));
		long seed = random.nextLong();
		int minY = context.heightAccessor().getMinY();
		return Optional.of(new GenerationStub(center, builder -> builder.addPiece(new DevourerNestPiece(center, seed, minY))));
	}

	@Override
	public StructureType<?> type() {
		return DevourerContent.NEST_STRUCTURE;
	}
}
