package com.mcextended.knight;

import com.mcextended.MinecraftExtended;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Où se trouvent les choses dans un arc en ruine, une fois tourné et posé dans le monde.
 *
 * <p>Repères dans le fichier de structure (25 de large, 33 de long) : les couches 0 à 3 sont les fondations
 * (sous le sol), le sol de l'arène est la couche 2 et on y marche en couche 3. L'enclume abîmée est au centre
 * (12, 3, 16) ; l'intérieur de l'arène va de (1, 3, 7) à (23, 3, 25), entre le petit muret qui en fait le tour.
 */
public record ArcLayout(BlockPos origin, Rotation rotation, Identifier template) {
	public static final Identifier WHOLE = MinecraftExtended.id("ruined_arc_boss");
	/** Les 3 arcs détruits (sans chevalier : une épée en rubis plantée dans l'enclume à la place). */
	public static final List<Identifier> BROKEN = List.of(
			MinecraftExtended.id("ruined_arc_2"), MinecraftExtended.id("ruined_arc_3"), MinecraftExtended.id("ruined_arc_4"));
	/** Les couches 0 à 3 du fichier sont sous la surface. */
	public static final int BURIED = 3;
	private static final BlockPos PIVOT = new BlockPos(12, 0, 16);
	private static final BlockPos ANVIL = new BlockPos(12, 3, 16);
	/** Le chevalier attend à genoux devant l'enclume, tourné vers l'entrée nord. */
	private static final BlockPos KNEEL = new BlockPos(12, 3, 13);
	private static final BlockPos NORTH = new BlockPos(12, 3, 7);
	private static final BlockPos ARENA_MIN = new BlockPos(1, 3, 7);
	private static final BlockPos ARENA_MAX = new BlockPos(23, 3, 25);

	public static StructurePlaceSettings settings(Rotation rotation) {
		// L'air du fichier est ignoré : sinon les couches enterrées creuseraient des trous autour des fondations.
		// L'air au-dessus du sol est remis à la main ({@link #clearAbove}).
		return new StructurePlaceSettings()
				.setRotation(rotation)
				.setMirror(Mirror.NONE)
				.setRotationPivot(PIVOT)
				.addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR)
				.setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
	}

	public StructurePlaceSettings settings() {
		return settings(rotation);
	}

	public boolean whole() {
		return WHOLE.equals(template);
	}

	public BlockPos at(BlockPos relative) {
		return origin.offset(StructureTemplate.calculateRelativePosition(settings(), relative));
	}

	public BlockPos anvil() {
		return at(ANVIL);
	}

	public BlockPos kneel() {
		return at(KNEEL);
	}

	/** Vers où le chevalier regarde en attendant (l'entrée nord de l'arc). */
	public BlockPos facing() {
		return at(NORTH);
	}

	/** Coin bas (x, z les plus petits) de l'intérieur de l'arène, à la hauteur où l'on marche. */
	public BlockPos arenaMin() {
		BlockPos a = at(ARENA_MIN);
		BlockPos b = at(ARENA_MAX);
		return new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()));
	}

	public BlockPos arenaMax() {
		BlockPos a = at(ARENA_MIN);
		BlockPos b = at(ARENA_MAX);
		return new BlockPos(Math.max(a.getX(), b.getX()), a.getY(), Math.max(a.getZ(), b.getZ()));
	}

	public static Identifier pick(RandomSource random) {
		// Un arc sur quatre est entier.
		int roll = random.nextInt(4);
		return roll == 0 ? WHOLE : BROKEN.get(roll - 1);
	}
}
