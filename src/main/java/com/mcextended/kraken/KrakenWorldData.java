package com.mcextended.kraken;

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
 * Ce que le monde retient des îles du Calamar géant : le calamar a-t-il déjà été placé (un seul par monde),
 * et quelles îles ont déjà été visitées (repérées par le centre de leur plateforme).
 */
public class KrakenWorldData extends SavedData {
	public static final Codec<KrakenWorldData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.BOOL.optionalFieldOf("kraken_placed", false).forGetter(data -> data.placed),
			Codec.BOOL.optionalFieldOf("kraken_defeated", false).forGetter(data -> data.defeated),
			Codec.LONG.listOf().optionalFieldOf("islands", List.of()).forGetter(data -> new ArrayList<>(data.islands))
	).apply(instance, KrakenWorldData::new));

	public static final SavedDataType<KrakenWorldData> TYPE = new SavedDataType<>("mcextended_calamar_geant", KrakenWorldData::new, CODEC,
			DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	private boolean placed;
	private boolean defeated;
	private final Set<Long> islands = new HashSet<>();

	public KrakenWorldData() {
	}

	private KrakenWorldData(boolean placed, boolean defeated, List<Long> islands) {
		this.placed = placed;
		this.defeated = defeated;
		this.islands.addAll(islands);
	}

	public static KrakenWorldData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	public boolean placed() {
		return placed;
	}

	public void setPlaced() {
		placed = true;
		setDirty();
	}

	public boolean defeated() {
		return defeated;
	}

	public void setDefeated() {
		defeated = true;
		setDirty();
	}

	/** Vrai la première fois seulement pour une île donnée. */
	public boolean claim(BlockPos center) {
		boolean added = islands.add(center.asLong());
		if (added) {
			setDirty();
		}
		return added;
	}
}
