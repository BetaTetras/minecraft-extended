package com.mcextended.drink;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/** La qualité d'un alcool, selon le temps passé dans le tonneau. */
public enum Fermentation implements StringRepresentable {
	YOUNG("young", 1, 1.0F, 0),
	GOOD("good", 3, 1.5F, 0),
	AGED("aged", 7, 2.0F, 1);

	public static final Codec<Fermentation> CODEC = StringRepresentable.fromEnum(Fermentation::values);
	public static final StreamCodec<ByteBuf, Fermentation> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[i], Fermentation::ordinal);
	public static final int DAY = 24000;

	public final String id;
	/** Jours de jeu nécessaires (un jour = 20 minutes). */
	public final int days;
	/** Multiplie la durée des effets. */
	public final float duration;
	/** Niveaux d'effet en plus. */
	public final int bonus;

	Fermentation(String id, int days, float duration, int bonus) {
		this.id = id;
		this.days = days;
		this.duration = duration;
		this.bonus = bonus;
	}

	/** La qualité atteinte après ce temps, ou {@code null} si ce n'est pas encore buvable. */
	public static @Nullable Fermentation after(long ticks) {
		Fermentation result = null;
		for (Fermentation quality : values()) {
			if (ticks >= (long) quality.days * DAY) {
				result = quality;
			}
		}
		return result;
	}

	@Override
	public String getSerializedName() {
		return id;
	}
}
