package com.mcextended.knight;

import java.util.Set;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** La pièce unique d'un arc en ruine : un des 4 fichiers de structure, tourné au hasard. */
public class RuinedArcPiece extends TemplateStructurePiece {
	/** Les cases d'air (au-dessus du sol) de chaque fichier, dans son propre repère. */
	private static final Map<Identifier, Set<BlockPos>> AIR = new ConcurrentHashMap<>();

	public RuinedArcPiece(StructureTemplateManager manager, Identifier template, BlockPos origin, Rotation rotation) {
		super(KnightContent.ARC_PIECE, 0, manager, template, template.toString(), ArcLayout.settings(rotation), origin);
	}

	public RuinedArcPiece(StructureTemplateManager manager, CompoundTag tag) {
		super(KnightContent.ARC_PIECE, tag, manager, id -> ArcLayout.settings(tag.read("Rot", Rotation.LEGACY_CODEC).orElse(Rotation.NONE)));
	}

	public ArcLayout layout() {
		return new ArcLayout(templatePosition, placeSettings.getRotation(), makeTemplateLocation());
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
		tag.store("Rot", Rotation.LEGACY_CODEC, placeSettings.getRotation());
	}

	@Override
	protected void handleDataMarker(String marker, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box,
			ChunkPos chunkPos, BlockPos pivot) {
		super.postProcess(level, structures, generator, random, box, chunkPos, pivot);
		clearAbove(level, template, placeSettings, templatePosition, makeTemplateLocation(), box);
	}

	/** Profondeur maximale (en blocs) des fondations ajoutées sous le socle quand le terrain descend. */
	private static final int MAX_SUPPORT = 12;

	/**
	 * Vide l'herbe, les arbres et la terre qui gênent, mais seulement dans l'arène (au-dessus du dallage) et dans
	 * les deux entrées : le terrain autour de l'arc n'est jamais creusé.
	 */
	public static void clearAbove(LevelAccessor level, StructureTemplate template, StructurePlaceSettings settings, BlockPos origin,
			Identifier id, BoundingBox box) {
		Set<BlockPos> air = AIR.computeIfAbsent(id, key -> {
			Set<BlockPos> found = new HashSet<>();
			for (StructureTemplate.StructureBlockInfo info : template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.AIR, false)) {
				if (inArena(info.pos())) {
					found.add(info.pos().immutable());
				}
			}
			return found;
		});
		for (BlockPos relative : air) {
			BlockPos pos = origin.offset(StructureTemplate.calculateRelativePosition(settings, relative));
			if (box.isInside(pos) && !level.getBlockState(pos).isAir()) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		}
		supportBelow(level, template, settings, origin, box);
	}

	/** L'intérieur de l'arène (au-dessus du dallage) et les deux entrées avec leurs marches. */
	static boolean inArena(BlockPos p) {
		boolean interior = p.getX() >= 1 && p.getX() <= 23 && p.getZ() >= 7 && p.getZ() <= 25 && p.getY() >= 3;
		boolean entrance = p.getX() >= 10 && p.getX() <= 14 && (p.getZ() <= 6 || p.getZ() >= 26) && p.getY() >= 1;
		return interior || entrance;
	}

	/** Comble le vide sous le socle (terrain en pente) : l'arc ne flotte jamais. */
	private static void supportBelow(LevelAccessor level, StructureTemplate template, StructurePlaceSettings settings, BlockPos origin,
			BoundingBox box) {
		var size = template.getSize();
		for (int x = 0; x < size.getX(); x++) {
			for (int z = 0; z < size.getZ(); z++) {
				BlockPos base = origin.offset(StructureTemplate.calculateRelativePosition(settings, new BlockPos(x, 0, z)));
				if (!box.isInside(base) || level.getBlockState(base).isAir() || level.getBlockState(base).canBeReplaced()) {
					continue;
				}
				for (int dy = 1; dy <= MAX_SUPPORT; dy++) {
					BlockPos below = base.below(dy);
					var state = level.getBlockState(below);
					if (!state.isAir() && !state.canBeReplaced()) {
						break;
					}
					level.setBlock(below, (dy == 1 ? Blocks.STONE_BRICKS : Blocks.COBBLESTONE).defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		}
	}
}
