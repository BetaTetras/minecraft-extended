package com.mcextended.cage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EntityType;

/**
 * Ce que garde l'objet « cage récupérée » : le monstre (fixé pour toujours), la réserve d'apparitions
 * et le dernier élixir versé (0 = aucun), pour la couleur des particules.
 */
public record CageData(EntityType<?> entity, int reserve, int elixir) {
	public static final Codec<CageData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("entity").forGetter(CageData::entity),
			Codec.INT.optionalFieldOf("reserve", 0).forGetter(CageData::reserve),
			Codec.INT.optionalFieldOf("elixir", 0).forGetter(CageData::elixir)
	).apply(instance, CageData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, CageData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.registry(Registries.ENTITY_TYPE), CageData::entity,
			ByteBufCodecs.VAR_INT, CageData::reserve,
			ByteBufCodecs.VAR_INT, CageData::elixir,
			CageData::new);
}
