package com.mcextended.kraken;

import com.mcextended.MinecraftExtended;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * L'île du Calamar géant (fichier {@code structure/ile_calamar.nbt}, dessinée par l'auteur) : une petite île
 * flottante avec une plateforme ronde de 21 blocs de diamètre posée sur des piliers.
 */
public class KrakenIslandPiece extends TemplateStructurePiece {
	public static final Identifier TEMPLATE = MinecraftExtended.id("ile_calamar");
	/** Le bloc central du sol de la plateforme, dans le repère du fichier. */
	public static final BlockPos FLOOR_CENTER = new BlockPos(15, 27, 14);
	/** Rayon de la plateforme (21 blocs de diamètre). */
	public static final double RADIUS = 10.0;

	public KrakenIslandPiece(StructureTemplateManager manager, BlockPos origin) {
		super(KrakenContent.ISLAND_PIECE, 0, manager, TEMPLATE, TEMPLATE.toString(), settings(), origin);
	}

	public KrakenIslandPiece(StructureTemplateManager manager, CompoundTag tag) {
		super(KrakenContent.ISLAND_PIECE, tag, manager, id -> settings());
	}

	/** L'air du fichier est ignoré (l'île flotte dans le vide, il n'y a rien à creuser). */
	public static StructurePlaceSettings settings() {
		return new StructurePlaceSettings().setRotation(Rotation.NONE).setMirror(Mirror.NONE)
				.addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
	}

	/** Le bloc central du sol de la plateforme, dans le monde. */
	public BlockPos floorCenter() {
		return templatePosition.offset(FLOOR_CENTER);
	}

	@Override
	protected void handleDataMarker(String marker, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
	}
}
