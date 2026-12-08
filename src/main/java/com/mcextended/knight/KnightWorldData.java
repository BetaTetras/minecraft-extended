package com.mcextended.knight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Ce que le monde retient des arcs en ruine : le Chevalier déchu a-t-il déjà été placé (un seul par monde),
 * et quels arcs ont déjà reçu leur chevalier ou leur épée (repérés par la position de leur enclume).
 */
public class KnightWorldData extends SavedData {
	public static final Codec<KnightWorldData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.BOOL.optionalFieldOf("knight_placed", false).forGetter(data -> data.knightPlaced),
			Codec.BOOL.optionalFieldOf("knight_defeated", false).forGetter(data -> data.knightDefeated),
			Codec.LONG.listOf().optionalFieldOf("arcs", List.of()).forGetter(data -> new ArrayList<>(data.arcs))
	).apply(instance, KnightWorldData::new));

	public static final SavedDataType<KnightWorldData> TYPE = new SavedDataType<>("mcextended_chevalier_dechu", KnightWorldData::new, CODEC,
			DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	private boolean knightPlaced;
	private boolean knightDefeated;
	private final Set<Long> arcs = new HashSet<>();

	public KnightWorldData() {
	}

	private KnightWorldData(boolean knightPlaced, boolean knightDefeated, List<Long> arcs) {
		this.knightPlaced = knightPlaced;
		this.knightDefeated = knightDefeated;
		this.arcs.addAll(arcs);
	}

	public static KnightWorldData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	public boolean knightPlaced() {
		return knightPlaced;
	}

	public void setKnightPlaced(boolean placed) {
		knightPlaced = placed;
		setDirty();
	}

	public boolean knightDefeated() {
		return knightDefeated;
	}

	public void setKnightDefeated() {
		knightDefeated = true;
		setDirty();
	}

	/** Vrai la première fois seulement pour un arc donné. */
	public boolean claim(BlockPos anvil) {
		boolean added = arcs.add(anvil.asLong());
		if (added) {
			setDirty();
		}
		return added;
	}
}
